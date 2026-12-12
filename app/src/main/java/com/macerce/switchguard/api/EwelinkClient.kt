package com.macerce.switchguard.api

import android.net.Uri
import com.macerce.switchguard.core.ControlRoute
import com.macerce.switchguard.core.DeviceParser
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.Signer
import com.macerce.switchguard.core.TokenRefresh
import com.macerce.switchguard.data.Store
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/** eWeLink API bir hata kodu döndürdü (internet sorunu değil). */
open class ApiException(val code: Int, message: String) : Exception("eWeLink $code: $message")

/** Cihaz "yalnız yerel ağ" yolunda ama yerel ağda bulunamadı ya da yanıt vermedi (buluta düşülmez). */
class LanUnreachableException(deviceId: String) : IOException("LAN unreachable: $deviceId")

/** Token geçersiz ve yenilenemedi; kullanıcı yeniden giriş yapmalı. */
class AuthException(code: Int, message: String) : ApiException(code, message)

/**
 * eWeLink (CoolKit v2) HTTP istemcisi. Tüm çağrılar bloklayıcıdır; ana thread'den çağırmayın.
 * İnternet sorunlarında [IOException], API hatalarında [ApiException] fırlatır.
 */
class EwelinkClient(private val store: Store) {

    /** OAuth giriş sayfasının adresi. İmza "{appId}_{seq}" üzerinden hesaplanır. */
    fun buildLoginUrl(state: String): String {
        val seq = System.currentTimeMillis().toString()
        return Uri.parse(OAUTH_PAGE).buildUpon()
            .appendQueryParameter("clientId", store.appId)
            .appendQueryParameter("redirectUrl", store.redirectUrl)
            .appendQueryParameter("grantType", "authorization_code")
            .appendQueryParameter("state", state)
            .appendQueryParameter("nonce", randomNonce())
            .appendQueryParameter("seq", seq)
            .appendQueryParameter("showQRCode", "false")
            .appendQueryParameter("authorization", Signer.sign("${store.appId}_$seq", store.appSecret))
            .build().toString()
    }

    /** Giriş sonrası dönen tek kullanımlık kodu token'a çevirir, kaydeder ve profili çeker. */
    fun exchangeCode(code: String, region: String) {
        store.region = region
        val body = JSONObject()
            .put("code", code)
            .put("redirectUrl", store.redirectUrl)
            .put("grantType", "authorization_code")
        saveTokens(postSigned("/v2/user/oauth/token", body))
        store.sessionLost = false
        runCatching { loadProfile() }
    }

    /** Kullanıcının apikey'ini (WebSocket için gerekli) ve e-postasını kaydeder. */
    fun loadProfile() {
        val data = withTokenRetry { authed("GET", "/v2/user/profile", null) }
        val user = JSONObject(data).optJSONObject("data")?.optJSONObject("user") ?: return
        user.optString("apikey").takeIf { it.isNotEmpty() }?.let { store.userApiKey = it }
        user.optString("email").takeIf { it.isNotEmpty() }?.let { store.accountEmail = it }
    }

    /** Profil yolu kapalıysa (407) ve cihazlar paylaşılmışsa apikey'i ev listesinden alır (bkz. DeviceParser.familyApiKey). */
    fun loadFamilyApiKey() {
        val body = withTokenRetry { authed("GET", "/v2/family", null) }
        DeviceParser.familyApiKey(body)?.let { store.userApiKey = it }
    }

    fun getDevices(): List<DeviceSnapshot> {
        val body = withTokenRetry { authed("GET", "/v2/device/thing?num=0", null) }
        if (store.userApiKey.isEmpty()) DeviceParser.ownApiKey(body)?.let { store.userApiKey = it }
        runCatching {
            val keys = DeviceParser.deviceKeys(body)
            if (keys.isNotEmpty() && keys != store.lanKeys) store.lanKeys = keys
            EwelinkLan.setKeys(keys.ifEmpty { store.lanKeys })
        }
        runCatching { DeviceParser.deviceApiKeys(body).takeIf { it.isNotEmpty() }?.let { deviceApiKeys = it } }
        return DeviceParser.parseThingList(body).also { list ->
            EwelinkLan.setParents(list.mapNotNull { d -> d.parentId?.let { d.id to it } }.toMap())
        }
    }

    /** Cihazı açar/kapatır. Çok kanallı cihazlarda [channel] 0'dan başlar. */
    fun setSwitch(device: DeviceSnapshot, channel: Int, on: Boolean) {
        // Kontrol yolu cihaz başına (bkz. ControlRoute): Otomatik = önce yerel ağ, olmazsa bulut; Yalnız yerel ağ =
        // buluta hiç gitmez; Yalnız bulut = yerel ağ denenmez.
        when (store.routeOf(device.id)) {
            ControlRoute.CLOUD -> Unit
            ControlRoute.AUTO -> if (EwelinkLan.trySwitch(device, channel, on)) return
            ControlRoute.LAN -> if (EwelinkLan.trySwitch(device, channel, on)) return else throw LanUnreachableException(device.id)
        }
        val value = if (on) "on" else "off"
        val array = JSONObject().put("switches", JSONArray().put(JSONObject().put("switch", value).put("outlet", channel)))
        if (device.parentId != null) return setSubDeviceSwitch(device, channel, on, array)
        if (device.usesSwitchArray) return setParams(device.id, array)
        try {
            setParams(device.id, JSONObject().put("switch", value))
        } catch (e: ApiException) {
            // Bilinmeyen tek röleli bir model düz `switch`i reddetti (4002): diziyle tekrar denenir.
            if (e.code != PARAMS_REJECTED) throw e
            setParams(device.id, array)
        }
    }

    /**
     * Alt cihaz (SPM-4Relay): bulut komutu ana birime iletir, röle çalışır ama onay beklerken çoğu zaman 4002
     * ("控制失败") döner (5 Ara 2026, SPM fw 1.3.0). 4002'de cihazın durumu okunur: kanal istenen durumdaysa
     * komut başarılı sayılır (yoksa yeniden denensin diye hata kalır).
     */
    private fun setSubDeviceSwitch(device: DeviceSnapshot, channel: Int, on: Boolean, array: JSONObject) {
        try {
            setParams(device.id, array)
        } catch (e: ApiException) {
            if (e.code != PARAMS_REJECTED) throw e
            val now = runCatching { DeviceParser.parseSwitches(getDeviceParams(device.id))[channel] }.getOrNull()
            if (now != on) throw e
        }
    }

    /** Cihaza parametre yazar (durum, zamanlayıcı vb.). */
    fun setParams(deviceId: String, params: JSONObject) {
        val body = JSONObject().put("type", 1).put("id", deviceId).put("params", params)
        withTokenRetry { authed("POST", "/v2/device/thing/status", body.toString()) }
    }

    /** Tek cihazın güncel ham parametreleri (zamanlayıcılar dahil). */
    fun getDeviceParams(deviceId: String): JSONObject {
        val body = JSONObject().put("thingList", JSONArray().put(JSONObject().put("itemType", 1).put("id", deviceId)))
        val text = withTokenRetry { authed("POST", "/v2/device/thing", body.toString()) }
        return DeviceParser.parseSingleParams(text) ?: JSONObject()
    }

    fun setTimers(deviceId: String, timers: JSONArray) = setParams(deviceId, JSONObject().put("timers", timers))

    /**
     * Enerji ölçen cihazdan [seconds] saniye boyunca canlı güç göndermesini ister.
     * POW R2 ve POWR316/POWR320D (uiid 190) düz sayı bekler; nesne biçimini 4002 ile reddeder (POWR316 fw 1.2.0
     * ile denendi, 4 Ara 2026). DualR3/SPM gibi diğerleri nesne biçimi bekler; bilinmeyen bir model nesneyi
     * reddederse düz sayıyla tekrar denenir.
     */
    fun requestLiveEnergy(device: DeviceSnapshot, seconds: Int = 120) {
        if (requestLiveEnergyOverSocket(device, seconds)) return
        val plain = JSONObject().put("uiActive", seconds)
        if (device.uiid in PLAIN_UI_ACTIVE_UIIDS || device.id in plainLearned) return setParams(device.id, plain)
        if (device.uiid in PER_OUTLET_UI_ACTIVE_UIIDS) return requestPerOutlet(device, seconds)
        try {
            setParams(device.id, JSONObject().put("uiActive", JSONObject().put("all", 1).put("time", seconds)))
            objectLearned += device.id
        } catch (e: ApiException) {
            if (e.code != PARAMS_REJECTED) throw e
            setParams(device.id, plain)
            plainLearned += device.id
        }
    }

    /**
     * eWeLink uygulamasının yolu (12 Ara 2026, uygulama 5.30.0 incelendi: UiActiveManager `{"uiActive":60}` iletisini
     * WebSocket'ten 50 sn'de bir yeniler; cihaz ölçümü kendisi, değiştikçe birkaç saniyede bir gönderir). REST istek
     * sınırına sayılmaz. Biçimi bilinmeyen model ilk kez REST'le istenir (4002 yanıtından biçim öğrenilir), sonra WS.
     * Döner: WebSocket'ten gönderildi mi.
     */
    fun requestLiveEnergyOverSocket(device: DeviceSnapshot, seconds: Int): Boolean {
        val ws = socket ?: return false
        if (!ws.ready || device.parentId != null) return false
        val apikey = deviceApiKeys[device.id] ?: return false
        val payloads = when {
            device.uiid in PLAIN_UI_ACTIVE_UIIDS || device.id in plainLearned -> listOf(JSONObject().put("uiActive", seconds))
            device.uiid in PER_OUTLET_UI_ACTIVE_UIIDS -> return false
            device.id in objectLearned -> listOf(JSONObject().put("uiActive", JSONObject().put("all", 1).put("time", seconds)))
            else -> return false
        }
        return payloads.all { ws.sendUpdate(apikey, device.id, it) }
    }

    /**
     * SPM-4Relay "all" isteğine yalnız 1. kanalın ölçümüyle yanıt verir (actPow_00; 4 Ara 2026, fw 1.3.0); eWeLink de
     * kanalları ayrı ayrı ister. Açık kanallar (hiçbiri açık değilse hepsi) tek tek istenir.
     */
    private fun requestPerOutlet(device: DeviceSnapshot, seconds: Int) {
        val channels = device.switches.filterValues { it }.keys.ifEmpty { device.switches.keys.ifEmpty { setOf(0, 1, 2, 3) } }
        var failure: Exception? = null
        var sent = 0
        for (outlet in channels.sorted()) {
            try {
                setParams(device.id, JSONObject().put("uiActive", JSONObject().put("outlet", outlet).put("time", seconds)))
                sent++
            } catch (e: ApiException) {
                failure = e
            }
        }
        if (sent == 0) failure?.let { throw it }
    }

    /** WebSocket sunucusunun adresini döndürür: wss://domain:port/api/ws */
    fun dispatchWebSocketUrl(): String {
        val tld = if (store.region == "cn") "cn" else "cc"
        val req = Request.Builder().url("https://${store.region}-dispa.coolkit.$tld/dispatch/app").build()
        val json = http.newCall(req).execute().use { JSONObject(it.body!!.string()) }
        val domain = json.optString("domain").ifEmpty { throw ApiException(json.optInt("error", -1), "dispatch") }
        return "wss://$domain:${json.optInt("port", 443)}/api/ws"
    }

    private fun <T> withTokenRetry(call: () -> T): T {
        sentToken.remove()
        return try {
            call()
        } catch (e: ApiException) {
            if (e.code !in TOKEN_ERRORS) throw e
            // İsteğin gerçekten gönderdiği token: başka bir istek bu arada yenilediyse tekrar yenilenmez.
            val used = sentToken.get() ?: store.accessToken
            // Servis ve ekran aynı anda hata alabilir: yalnızca biri yeniler (bkz. TokenRefresh).
            tokens.refreshIfStale(used, { store.accessToken }) { refresh() }
            call()
        }
    }

    private fun refresh() {
        if (store.refreshToken.isEmpty()) throw AuthException(401, "no session")
        try {
            saveTokens(postSigned("/v2/user/refresh", JSONObject().put("rt", store.refreshToken)))
        } catch (e: ApiException) {
            // Sunucunun geçici hatası oturumu bitirmez; sonraki senkron yeniden dener.
            if (TokenRefresh.isTransient(e.code)) throw e
            // eWeLink her hesap + App ID için tek oturum tutar: başka cihazda giriş, bu refresh token'ı da iptal eder.
            store.logout()
            store.sessionLost = true
            throw AuthException(e.code, "session expired")
        }
    }

    private fun saveTokens(data: JSONObject) {
        // OAuth yanıtı accessToken/refreshToken, refresh yanıtı at/rt alan adlarını kullanır.
        val at = data.optString("accessToken").ifEmpty { data.optString("at") }
        val rt = data.optString("refreshToken").ifEmpty { data.optString("rt") }
        if (at.isEmpty()) throw ApiException(-1, "no token in response")
        store.accessToken = at
        if (rt.isNotEmpty()) store.refreshToken = rt
        data.optJSONObject("user")?.optString("apikey")?.takeIf { it.isNotEmpty() }?.let { store.userApiKey = it }
    }

    private fun postSigned(path: String, body: JSONObject): JSONObject {
        // İmza, gönderilen string'in birebir aynısı üzerinden hesaplanmalı.
        val raw = body.toString()
        val text = send("POST", path, raw, "Sign " + Signer.sign(raw, store.appSecret))
        return checkResponse(text).optJSONObject("data") ?: JSONObject()
    }

    private fun authed(method: String, path: String, body: String?): String {
        val token = store.accessToken
        if (token.isEmpty()) throw AuthException(401, "not logged in")
        sentToken.set(token)
        val text = send(method, path, body, "Bearer $token")
        checkResponse(text)
        return text
    }

    private fun checkResponse(text: String): JSONObject {
        val json = runCatching { JSONObject(text) }.getOrElse { throw IOException("invalid response") }
        val error = json.optInt("error", -1)
        if (error != 0) throw ApiException(error, json.optString("msg"))
        return json
    }

    private fun send(method: String, path: String, body: String?, authorization: String): String {
        val request = Request.Builder()
            .url(host(store.region) + path)
            .header("X-CK-Appid", store.appId)
            .header("Authorization", authorization)
            .method(method, body?.toRequestBody(JSON))
            .build()
        return http.newCall(request).execute().use { it.body?.string() ?: throw IOException("HTTP ${it.code}") }
    }

    companion object {
        const val OAUTH_PAGE = "https://c2ccdn.coolkit.cc/oauth/index.html"
        private val TOKEN_ERRORS = setOf(401, 402)
        /** Cihaz gönderilen parametre biçimini kabul etmedi. */
        private const val PARAMS_REJECTED = 4002
        /** `uiActive` değerini düz saniye olarak bekleyen modeller (POW R2, POWR316/POWR320D). */
        private val PLAIN_UI_ACTIVE_UIIDS = setOf(32, 190)
        /** Canlı ölçümü kanal kanal isteyen modeller: SPM-4Relay (130). */
        private val PER_OUTLET_UI_ACTIVE_UIIDS = setOf(130)
        /** Servisin eWeLink WebSocket'i (canlı güç isteği bunun üzerinden gider); servis yokken null. */
        @Volatile var socket: EwelinkSocket? = null
        /** Cihaz kimliği → cihazın apikey'i (WebSocket komutu için); cihaz listesi her alındığında yenilenir. */
        @Volatile var deviceApiKeys: Map<String, String> = emptyMap()
        /** REST yanıtından öğrenilen `uiActive` biçimi (süreç içinde): düz sayı / nesne kabul eden cihazlar. */
        private val plainLearned = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        private val objectLearned = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        /** Uygulama genelinde tek: farklı EwelinkClient örnekleri de aynı kilidi kullanır. */
        private val tokens = TokenRefresh()
        /** Bu thread'in son isteğinde kullanılan access token (bkz. withTokenRetry). */
        private val sentToken = ThreadLocal<String>()
        private val JSON = "application/json".toMediaType()
        private val random = SecureRandom()

        /** Uygulama genelinde tek bağlantı havuzu; WebSocket de bunu kullanır. */
        val http: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            // Tek bir istek (yeniden denemeler, yönlendirmeler dahil) en çok 30 sn sürsün; kötü ağda takılmasın.
            // WebSocket istemcileri bunu callTimeout(0) ile kapatır (uzun ömürlü bağlantı kesilmesin).
            .callTimeout(30, TimeUnit.SECONDS)
            .build()

        fun host(region: String) =
            if (region == "cn") "https://cn-apia.coolkit.cn" else "https://$region-apia.coolkit.cc"

        fun randomNonce(): String {
            val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
            return (1..8).map { chars[random.nextInt(chars.length)] }.joinToString("")
        }
    }
}
