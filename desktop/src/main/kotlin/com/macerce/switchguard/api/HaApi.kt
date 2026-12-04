package com.macerce.switchguard.api

import com.macerce.switchguard.core.HaProtocol
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Home Assistant paneli için istekler (cihaz listesi, varlık durumları, geçmiş, servisler, entegrasyon kurulumu).
 * Adres [HaLan.base] ile seçilir (yerel önce, sonra dış adres); anahtar bağlı sunucununki. Hepsi bloklayıcıdır:
 * ana thread'den çağırmayın. Hata [IOException] fırlatır (mesajı kullanıcıya gösterilebilir).
 */
object HaApi {
    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    }

    private fun server(): Pair<String, String> {
        val s = HaLan.server ?: throw IOException("Home Assistant not connected")
        val base = HaLan.base()?.ifEmpty { null } ?: throw IOException("Home Assistant unreachable")
        return base to s.token
    }

    /** HTTP sonucu (hata kodları da döner: kurulum adımlarında 400 = geçersiz girdi). */
    class Res(val code: Int, val body: String)

    fun rest(method: String, path: String, body: JSONObject? = null): Res {
        val (base, token) = server()
        val rb = body?.toString()?.toRequestBody("application/json".toMediaType())
            ?: if (method == "POST") "{}".toRequestBody("application/json".toMediaType()) else null
        val req = Request.Builder().url(base + path).header("Authorization", "Bearer $token").method(method, rb).build()
        return try {
            http.newCall(req).execute().use { r -> Res(r.code, r.body?.string().orEmpty()) }
        } catch (e: IOException) {
            HaLan.forgetRoute()
            throw e
        }
    }

    private fun ok(r: Res): String {
        if (r.code == 401) throw IOException("401: access token rejected")
        if (r.code !in 200..299) throw IOException("HTTP ${r.code}: ${r.body.take(200)}")
        return r.body
    }

    fun get(path: String): String = ok(rest("GET", path))

    /**
     * WebSocket komutları (tek bağlantıda sırayla). Döner: her komutun `result`'ı (JSON metni). Başarısız komut
     * [IOException] fırlatır.
     */
    fun ws(vararg commands: JSONObject, timeoutSec: Long = 30): List<String> {
        val (base, token) = server()
        val results = arrayOfNulls<String>(commands.size)
        var error: String? = null
        val done = CountDownLatch(1)
        val listener = object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val msgs = runCatching {
                    val t = text.trimStart()
                    if (t.startsWith("[")) JSONArray(t).let { a -> (0 until a.length()).map { a.getJSONObject(it) } } else listOf(JSONObject(t))
                }.getOrDefault(emptyList())
                for (m in msgs) when (m.optString("type")) {
                    "auth_required" -> webSocket.send(JSONObject().put("type", "auth").put("access_token", token).toString())
                    "auth_ok" -> commands.forEachIndexed { i, c -> webSocket.send(JSONObject(c.toString()).put("id", i + 1).toString()) }
                    "auth_invalid" -> { error = "401: access token rejected"; done.countDown() }
                    "result" -> {
                        val i = m.optInt("id") - 1
                        if (i !in commands.indices) continue
                        if (!m.optBoolean("success")) {
                            error = m.optJSONObject("error")?.let { "${it.optString("code")}: ${it.optString("message")}" } ?: "error"
                            done.countDown()
                        } else {
                            results[i] = m.opt("result")?.toString() ?: "null"
                            if (results.all { it != null }) done.countDown()
                        }
                    }
                }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { error = error ?: (t.message ?: "connection failed"); done.countDown() }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { error = error ?: "closed $code"; done.countDown() }
        }
        val socket = http.newWebSocket(Request.Builder().url(HaProtocol.wsUrl(base)).build(), listener)
        val finished = done.await(timeoutSec, TimeUnit.SECONDS)
        socket.close(1000, null)
        error?.let { throw IOException(it) }
        if (!finished) throw IOException("timeout")
        return results.map { it ?: "null" }
    }

    fun cmd(type: String, vararg extra: Pair<String, Any?>): JSONObject =
        JSONObject().put("type", type).also { o -> extra.forEach { (k, v) -> o.put(k, v ?: JSONObject.NULL) } }

    /** Kayıtlar + durumlar: alanlar, cihazlar, varlıklar (WS) ve `/api/states`. */
    fun registry(): List<String> {
        val r = ws(cmd("config/area_registry/list"), cmd("config/device_registry/list"), cmd("config/entity_registry/list"))
        return r + get("/api/states")
    }

    /** Dil koduna göre çeviriler ([category]: config, selector, services, title ...). */
    fun translations(language: String, category: String, integrations: Collection<String>? = null, configFlow: Boolean = false): String {
        val c = cmd("frontend/get_translations", "language" to language, "category" to category)
        if (integrations != null) c.put("integration", JSONArray(integrations.toList()))
        if (configFlow) c.put("config_flow", true)
        return ws(c).single()
    }

    /** Son [hours] saatin durum geçmişi (yalnız durum, öznitelik yok). */
    fun history(entityId: String, hours: Int = 24): String {
        val from = java.time.Instant.now().minusSeconds(hours * 3600L).toString()
        return get("/api/history/period/$from?filter_entity_id=$entityId&minimal_response&no_attributes&significant_changes_only=0")
    }

    fun callService(domain: String, service: String, body: JSONObject): Res = rest("POST", "/api/services/$domain/$service", body)

    // ---- Entegrasyon kurulumu
    fun flowStart(handler: String): Res = rest("POST", "/api/config/config_entries/flow", JSONObject().put("handler", handler).put("show_advanced_options", false))
    fun flowStep(flowId: String, input: JSONObject): Res = rest("POST", "/api/config/config_entries/flow/$flowId", input)
    fun flowGet(flowId: String): Res = rest("GET", "/api/config/config_entries/flow/$flowId")
    fun flowAbort(flowId: String): Res = rest("DELETE", "/api/config/config_entries/flow/$flowId")
}
