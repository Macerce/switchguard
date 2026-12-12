package com.macerce.switchguard.api

import com.macerce.switchguard.core.ServerClock
import com.macerce.switchguard.core.CounterReading
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.EnergyCounter
import com.macerce.switchguard.core.TuyaParser
import com.macerce.switchguard.core.TuyaSign
import com.macerce.switchguard.data.Store
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

/** Tuya API bir hata kodu döndürdü. */
open class TuyaException(val code: Int, message: String) : Exception("Tuya $code: $message")

/** Access ID / Secret yanlış ya da proje silinmiş: kullanıcı bilgileri düzeltmeli. */
class TuyaAuthException(code: Int, message: String) : TuyaException(code, message)

/** Ücretsiz deneme süresi (IoT Core) dolmuş ya da kota bitmiş: platformdan uzatılmalı. */
class TuyaExpiredException(code: Int, message: String) : TuyaException(code, message)

/**
 * Tuya Cloud (OpenAPI) istemcisi; kullanıcının kendi Cloud projesinin Access ID / Secret'ı ile çalışır.
 * Tüm çağrılar bloklayıcıdır. Ücretsiz planın aylık API kotası sınırlı olduğundan (≈26 bin) çağrılar
 * toplu yapılır: liste + tek seferde tüm durumlar; ürün tanımı her ürün için bir kez.
 */
class TuyaClient(private val store: Store) {

    /** Son yanıttaki Tuya sunucu saati (ms). */
    @Volatile var lastServerTime = 0L
        private set

    /**
     * Son [getDevices]'ın durumları okumaya başladığı an (Tuya saatiyle). Bundan eski mesaj servisi
     * olayları zaten okunan duruma dahildir; telefonun saatine güvenilmez.
     */
    @Volatile var syncServerTime = 0L
        private set

    /** Bilgileri doğrular; bağlı cihaz sayısını döndürür. */
    fun test(): Int {
        store.tuyaToken = ""
        return getDevices().size
    }

    fun getDevices(): List<DeviceSnapshot> {
        val devices = listDevices()
        syncServerTime = lastServerTime
        if (devices.isEmpty()) return emptyList()
        val statusById = mutableMapOf<String, JSONArray>()
        for (chunk in devices.map { it.getString("id") }.chunked(20)) {
            val result = get("/v1.0/iot-03/devices/status?device_ids=${chunk.joinToString(",")}").optJSONArray("result") ?: continue
            for (i in 0 until result.length()) {
                val o = result.getJSONObject(i)
                statusById[o.getString("id")] = o.optJSONArray("status") ?: JSONArray()
            }
        }
        val scales = store.tuyaScales.toMutableMap()
        var scalesChanged = false
        val out = devices.map { d ->
            val pid = d.optString("productId")
            if (pid.isNotEmpty() && pid !in scales) {
                scales[pid] = runCatching {
                    TuyaParser.scales(get("/v1.0/iot-03/devices/${d.getString("id")}/specification").getJSONObject("result"))
                }.getOrDefault(emptyMap())
                scalesChanged = true
            }
            TuyaParser.snapshot(d, statusById[d.getString("id")] ?: JSONArray(), scales[pid].orEmpty())
        }
        if (scalesChanged) store.tuyaScales = scales
        return out
    }

    /**
     * Seçili cihazların buluttaki son durumu (cihazın en son bildirdiği gerçek değerler): cihaz → kod → değer.
     * Liste/ürün tanımı okunmaz; 20'şerli tek istek.
     */
    fun getStatus(ids: List<String>): Map<String, Map<String, Any?>> {
        val out = mutableMapOf<String, Map<String, Any?>>()
        for (chunk in ids.chunked(20)) {
            val result = get("/v1.0/iot-03/devices/status?device_ids=${chunk.joinToString(",")}").optJSONArray("result") ?: continue
            for (i in 0 until result.length()) {
                val o = result.getJSONObject(i)
                val status = o.optJSONArray("status") ?: continue
                out[o.getString("id")] = (0 until status.length()).associate { j ->
                    val st = status.getJSONObject(j)
                    st.getString("code") to st.opt("value")
                }
            }
        }
        return out
    }

    /**
     * Cihazın kendi enerji sayacı (add_ele) bildirimleri, buluttaki cihaz kayıtlarından [from]–[to] arası (en çok
     * 7 gün geriye; Tuya ücretsiz saklama süresi). Sayacı olmayan cihazda boş liste.
     */
    fun counterReadings(deviceId: String, from: Long, to: Long): List<CounterReading> {
        val scale = scalesFor(deviceId)["add_ele"]
        val out = mutableListOf<CounterReading>()
        var rowKey: String? = null
        repeat(MAX_LOG_PAGES) {
            val path = "/v2.0/cloud/thing/$deviceId/report-logs?codes=add_ele&end_time=$to" +
                (rowKey?.let { "&last_row_key=$it" } ?: "") + "&size=$LOG_PAGE&start_time=$from"
            val result = get(path).optJSONObject("result") ?: return out
            val logs = result.optJSONArray("logs") ?: JSONArray()
            for (i in 0 until logs.length()) {
                val l = logs.getJSONObject(i)
                if (l.optString("code") != "add_ele") continue
                val raw = l.opt("value")?.toString()?.toDoubleOrNull() ?: continue
                out += CounterReading(l.getLong("event_time"), EnergyCounter.kwh(raw, scale))
            }
            rowKey = result.optString("last_row_key").ifEmpty { null }
            if (!result.optBoolean("has_more") || rowKey == null) return out
        }
        return out
    }

    /** Mesaj servisinden gelen değerleri ölçeklemek için ürün tanımı (önbellekten). */
    fun scalesFor(deviceId: String, productIdHint: String? = null): Map<String, Int> =
        store.tuyaScales[productIdHint ?: productIds[deviceId]].orEmpty()

    /** Dimmer parlaklığı (%): cihaz da açılır. Aralık ürün tanımından (bkz. Dimmer). */
    fun setLevel(device: DeviceSnapshot, pct: Int) {
        val code = device.levelKey ?: throw TuyaException(-1, "no brightness code")
        val value = com.macerce.switchguard.core.Dimmer.tuyaValue(pct, com.macerce.switchguard.core.Dimmer.tuyaRange(code, scalesFor(device.id)))
        val commands = JSONArray()
        device.switchCodes[0]?.let { commands.put(JSONObject().put("code", it).put("value", true)) }
        commands.put(JSONObject().put("code", code).put("value", value))
        call("POST", "/v1.0/iot-03/devices/${device.id}/commands", JSONObject().put("commands", commands).toString())
    }

    fun setSwitch(device: DeviceSnapshot, channel: Int, on: Boolean) {
        val code = device.switchCodes[channel] ?: throw TuyaException(-1, "no switch code for channel $channel")
        val body = JSONObject().put("commands", JSONArray().put(JSONObject().put("code", code).put("value", on)))
        call("POST", "/v1.0/iot-03/devices/${device.id}/commands", body.toString())
    }

    /** Tek bir standart koda değer yazar (ör. `relay_status`). */
    fun setCode(deviceId: String, code: String, value: Any) {
        val body = JSONObject().put("commands", JSONArray().put(JSONObject().put("code", code).put("value", value)))
        call("POST", "/v1.0/iot-03/devices/$deviceId/commands", body.toString())
    }

    /**
     * Yerel ağ bağlantısı için cihazın yerel anahtarı ve DP kimliği → kod eşlemesi (2 istek; çağıran önbelleğe alır).
     * Anahtar yoksa null.
     */
    fun localInfo(deviceId: String): Pair<String, Map<String, String>>? {
        val key = get("/v2.0/cloud/thing/$deviceId").optJSONObject("result")?.optString("local_key").orEmpty()
        if (key.length != 16) return null
        val props = get("/v2.0/cloud/thing/$deviceId/shadow/properties").optJSONObject("result")?.optJSONArray("properties") ?: JSONArray()
        val codes = (0 until props.length()).mapNotNull { i ->
            val p = props.getJSONObject(i)
            val id = p.optInt("dp_id", -1)
            val code = p.optString("code")
            if (id < 0 || code.isEmpty()) null else id.toString() to code
        }.toMap()
        return key to codes
    }

    /** "Cihaz verisini kopyala" için ham durum. */
    fun rawProperties(deviceId: String): JSONObject = get("/v2.0/cloud/thing/$deviceId/shadow/properties")

    // ---------------------------------------------------------------- iç

    private fun listDevices(): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        var lastId: String? = null
        while (true) {
            // Sorgu anahtarları imza için alfabetik sırada olmalı.
            val path = "/v2.0/cloud/thing/device?" + (lastId?.let { "last_id=$it&" } ?: "") + "page_size=$PAGE"
            val result = get(path).optJSONArray("result") ?: break
            for (i in 0 until result.length()) out += result.getJSONObject(i)
            if (result.length() < PAGE || out.size >= MAX_DEVICES) break
            lastId = out.last().getString("id")
        }
        out.forEach { productIds[it.getString("id")] = it.optString("productId") }
        return out
    }

    private fun get(path: String) = call("GET", path, null)

    private fun call(method: String, path: String, body: String?): JSONObject {
        val json = send(method, path, body, token())
        if (json.optInt("code") in TOKEN_ERRORS) {
            store.tuyaToken = ""
            return check(send(method, path, body, token()))
        }
        return check(json)
    }

    private fun token(): String {
        val cached = store.tuyaToken
        if (cached.isNotEmpty() && System.currentTimeMillis() < store.tuyaTokenExpiry) return cached
        val result = check(send("GET", "/v1.0/token?grant_type=1", null, "")).getJSONObject("result")
        store.tuyaToken = result.getString("access_token")
        store.tuyaTokenExpiry = System.currentTimeMillis() + result.optLong("expire_time", 7200) * 1000 - 60_000
        return store.tuyaToken
    }

    private fun check(json: JSONObject): JSONObject {
        if (json.optBoolean("success")) return json
        val code = json.optInt("code", -1)
        val msg = json.optString("msg")
        throw when {
            code in AUTH_ERRORS -> TuyaAuthException(code, msg)
            code in EXPIRED_ERRORS || msg.contains("expired", ignoreCase = true) -> TuyaExpiredException(code, msg)
            else -> TuyaException(code, msg)
        }
    }

    private fun send(method: String, path: String, body: String?, token: String, retryClock: Boolean = true): JSONObject {
        // İmza sunucu saatine göre düzeltilmiş zamanla atılır (saati yanlış TV kutusu).
        val sentAt = System.currentTimeMillis()
        val t = clock.now(sentAt).toString()
        val nonce = UUID.randomUUID().toString().replace("-", "")
        val sign = TuyaSign.sign(store.tuyaAccessId, store.tuyaSecret, token, t, nonce, method, body.orEmpty(), path)
        val request = Request.Builder()
            .url(apiHost(store.tuyaRegion) + path)
            .header("client_id", store.tuyaAccessId)
            .header("sign", sign)
            .header("t", t)
            .header("nonce", nonce)
            .header("sign_method", "HMAC-SHA256")
            .apply { if (token.isNotEmpty()) header("access_token", token) }
            .method(method, body?.toRequestBody(JSON))
            .build()
        val text = EwelinkClient.http.newCall(request).execute().use { it.body?.string() ?: throw IOException("HTTP ${it.code}") }
        val json = runCatching { JSONObject(text) }.getOrElse { throw IOException("invalid response") }
        json.optLong("t").takeIf { it > 0 }?.let {
            lastServerTime = it
            clock.observe(it, sentAt, System.currentTimeMillis())
        }
        // 1013: istek zamanı geçersiz. Fark bu yanıttan güncellendi; bir kez yeniden dene.
        if (retryClock && json.optInt("code") == TIME_INVALID) return send(method, path, body, token, retryClock = false)
        return json
    }

    companion object {
        private const val PAGE = 20
        private const val MAX_DEVICES = 200
        private val JSON = "application/json".toMediaType()
        /** 1010: token geçersiz, 1011: token süresi doldu. */
        private val TOKEN_ERRORS = setOf(1010, 1011)
        /** 1004: imza yanlış (Secret hatalı), 1005: client_id yanlış, 2009: proje/istemci yok. */
        private val AUTH_ERRORS = setOf(1004, 1005, 2009)
        /** 1013: istek zamanı (t) sunucu saatinden çok farklı. */
        private const val TIME_INVALID = 1013

        /** Sunucu ile cihaz saati arasındaki fark; tüm TuyaClient örnekleri paylaşır (her işlem yeni örnek açar). */
        val clock = ServerClock()

        /** Deneme planı bitti / yetki yok. */
        private val EXPIRED_ERRORS = setOf(28841002, 28841004, 28841101)

        /** Cihaz → ürün kimliği; mesaj servisinden gelen değerleri doğru ölçeklemek için. */
        private const val LOG_PAGE = 100
        private const val MAX_LOG_PAGES = 20
        private val productIds = java.util.concurrent.ConcurrentHashMap<String, String>()

        val REGIONS = listOf("eu", "us", "cn", "in")

        fun apiHost(region: String) = when (region) {
            "us" -> "https://openapi.tuyaus.com"
            "cn" -> "https://openapi.tuyacn.com"
            "in" -> "https://openapi.tuyain.com"
            else -> "https://openapi.tuyaeu.com"
        }

        fun pulsarHost(region: String) = when (region) {
            "us" -> "wss://mqe.tuyaus.com:8285/"
            "cn" -> "wss://mqe.tuyacn.com:8285/"
            "in" -> "wss://mqe.tuyain.com:8285/"
            else -> "wss://mqe.tuyaeu.com:8285/"
        }
    }
}
