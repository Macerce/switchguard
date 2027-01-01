package com.macerce.switchguard.api

import com.macerce.switchguard.core.LockCapture
import com.macerce.switchguard.core.LockMediaRef
import com.macerce.switchguard.core.LockRecord
import com.macerce.switchguard.core.TuyaLock
import com.macerce.switchguard.core.TuyaLockCapabilities
import com.macerce.switchguard.core.TuyaLockHistory
import com.macerce.switchguard.core.TuyaMediaCrypto
import com.macerce.switchguard.core.TuyaSpec
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/** İmzalı Tuya OpenAPI çağrısı: başarısız yanıtta [TuyaException] atar. */
fun interface TuyaTransport {
    fun call(method: String, path: String, body: String?): JSONObject
}

/** Projede "Smart Lock Open Service" API'si abone değil (28841101 / 28841106). */
class TuyaLockServiceException(code: Int, message: String) : TuyaException(code, message)

/** Kilit çevrimdışı ya da uyku kipinde: komut ancak kilit uyandırılınca gider. */
class TuyaLockAsleepException(code: Int, message: String) : TuyaException(code, message)

/** Bu kilit modeli istenen özelliği desteklemiyor (ör. 2009 / 115029). */
class TuyaLockUnsupportedException(code: Int, message: String) : TuyaException(code, message)

/** Süreli misafir şifresi. Zamanlar ms. */
data class TuyaTempPassword(val id: String, val name: String, val effective: Long, val invalid: Long, val phase: Int)

/** Kapı geçmişi ve hangi kaynaktan geldiği ([lockService] false: Smart Lock Open Service yok, DP kayıtlarından). */
data class LockHistoryResult(val records: List<LockRecord>, val lockService: Boolean)

/**
 * Tuya akıllı kilit işlemleri: ürün tanımı tarama, uzaktan açma (iki adımlı bilet), kilitleme, anlık fotoğraf,
 * şifreli fotoğraf indirme, kapı geçmişi, ayarlar ve geçici/dinamik şifreler. Bütün çağrılar bloklayıcıdır.
 * [download]: imzalı adresten ham bayt (yetkisiz düz GET). [accessSecret]: geçici şifre bileti anahtarını çözmek için.
 */
class TuyaLockApi(
    private val transport: TuyaTransport,
    private val accessSecret: String = "",
    private val download: (String) -> ByteArray = { throw java.io.IOException("download unavailable") },
) {
    // ------------------------------------------------------------ yetenek taraması

    /** Ürün tanımı: önce iot-03 specification, komut listesi boşsa things model ile tamamlanır. */
    fun specification(deviceId: String): TuyaSpec {
        val primary = runCatching { TuyaSpec.parse(get("/v1.0/iot-03/devices/$deviceId/specification")) }
        val spec = primary.getOrNull()
        if (spec != null && spec.functions.isNotEmpty()) return spec
        val model = runCatching { TuyaSpec.fromModel(get("/v2.0/cloud/thing/$deviceId/model")) }.getOrNull()
        return when {
            spec != null && model != null -> spec.merge(model)
            spec != null -> spec
            model != null -> model
            else -> throw primary.exceptionOrNull() ?: TuyaException(-1, "specification unavailable")
        }
    }

    fun capabilities(deviceId: String, category: String?): Pair<TuyaSpec, TuyaLockCapabilities> {
        val spec = specification(deviceId)
        return spec to TuyaLockCapabilities.of(spec, category)
    }

    // ------------------------------------------------------------ aç / kilitle

    /**
     * Uzaktan açma: `password-ticket` → `ticket_id`, sonra şifresiz açma. Yol sürüme göre değiştiğinden 1108 (uri path
     * invalid) dönerse sıradaki denenir: v1.1 open-door → v1.0 open-door → smart-lock door-operate.
     */
    fun unlock(deviceId: String) {
        val ticket = ticket(deviceId).optString("ticket_id").takeIf { it.isNotEmpty() }
            ?: throw TuyaException(-1, "no ticket_id")
        val body = JSONObject().put("ticket_id", ticket).toString()
        val attempts = listOf(
            "/v1.1/devices/$deviceId/door-lock/password-free/open-door" to body,
            "/v1.0/devices/$deviceId/door-lock/password-free/open-door" to body,
            "/v1.0/smart-lock/devices/$deviceId/password-free/door-operate" to JSONObject().put("ticket_id", ticket).put("open", true).toString(),
        )
        var last: TuyaException? = null
        for ((path, b) in attempts) {
            try {
                val r = post(path, b)
                if (r.opt("result") == false) throw TuyaException(-1, "unlock refused")
                return
            } catch (e: TuyaException) {
                if (e.code != PATH_INVALID) throw e
                last = e
            }
        }
        throw last ?: TuyaException(PATH_INVALID, "uri path invalid")
    }

    /**
     * Uzaktan kilitleme:
     * - `remoteUnlock` destekleniyorsa önce Smart Lock Open Service üzerinden bilet + `password-free/door-operate`
     *   (`{"ticket_id":...,"open":false}`) denenir (ör. `SmartLock_Wbrl` DP komutunu yok sayıp bu yolu kullanır).
     * - Servis/yol yoksa veya desteklenmiyorsa ve kilidin taranan kilit DP'si varsa (`enforce_lock_up` / `manual_lock`
     *   / `lock_motor_state`) DP komutuna düşer. Uyku/çevrimdışı hatası doğrudan yükseltilir.
     */
    fun lock(deviceId: String, caps: TuyaLockCapabilities): String {
        if (caps.remoteUnlock) {
            try {
                val ticketId = smartLockTicket(deviceId).optString("ticket_id").takeIf { it.isNotEmpty() }
                    ?: throw TuyaException(-1, "no ticket_id")
                val body = JSONObject().put("ticket_id", ticketId).put("open", false).toString()
                val r = post("/v1.0/smart-lock/devices/$deviceId/password-free/door-operate", body)
                if (r.opt("result") == false) throw TuyaException(-1, "lock refused")
                return DOOR_OPERATE_CLOSE
            } catch (e: TuyaLockAsleepException) {
                throw e
            } catch (e: TuyaException) {
                val code = caps.lockCode ?: throw e
                command(deviceId, code, code != "lock_motor_state")
                return code
            }
        }
        val code = caps.lockCode ?: throw TuyaLockUnsupportedException(-1, "lock command not supported")
        command(deviceId, code, code != "lock_motor_state")
        return code
    }

    /** Canlı video akış adresi (`type`: `hls` | `rtsp`). Yetki yoksa [TuyaLockServiceException], desteklenmiyorsa [TuyaLockUnsupportedException]. */
    fun liveStreamUrl(deviceId: String, type: String = "hls"): String {
        val body = JSONObject().put("type", type).toString()
        val url = post("/v1.0/devices/$deviceId/stream/actions/allocate", body)
            .optJSONObject("result")?.optString("url").orEmpty()
        if (url.isBlank()) throw TuyaLockUnsupportedException(-1, "no stream url")
        return url
    }

    /** Tek DP komutu (ayarlar, fotoğraf). */
    fun command(deviceId: String, code: String, value: Any) {
        val commands = JSONArray().put(JSONObject().put("code", code).put("value", value))
        post("/v1.0/iot-03/devices/$deviceId/commands", JSONObject().put("commands", commands).toString())
    }

    fun takePhoto(deviceId: String) = command(deviceId, "photo_again", true)

    // ------------------------------------------------------------ fotoğraf

    /**
     * Son fotoğraf: Smart Lock Open Service'in imzalı adresi (`latest/media/url`). Servis abone değilse
     * [TuyaLockServiceException]; adres yoksa son `initiative_message` (yalnız zaman + kova/yol) döner.
     */
    fun latestCapture(deviceId: String): LockCapture? {
        val signed = try {
            TuyaLockHistory.parseLatestMedia(get("/v1.0/devices/$deviceId/door-lock/latest/media/url?file_type=3"))
        } catch (e: TuyaLockServiceException) {
            throw e
        } catch (e: TuyaException) {
            null
        }
        if (signed != null) return signed
        return initiativeCapture(deviceId)
    }

    /** Durum gölgesindeki son `initiative_message` (imzasız; zamanı ve dosya yolu için). */
    fun initiativeCapture(deviceId: String): LockCapture? {
        val props = runCatching { get("/v2.0/cloud/thing/$deviceId/shadow/properties?codes=initiative_message") }.getOrNull()
        val list = props?.optJSONObject("result")?.optJSONArray("properties") ?: JSONArray()
        for (i in 0 until list.length()) {
            val p = list.optJSONObject(i) ?: continue
            if (p.optString("code") == "initiative_message") TuyaLockHistory.parseInitiative(p.opt("value"))?.let { return it }
        }
        return null
    }

    /** İmzalı adresten indirip çözer; çözülemezse null. */
    fun image(ref: LockMediaRef): ByteArray? {
        val url = ref.url ?: return null
        return TuyaMediaCrypto.decrypt(download(url), ref.key)
    }

    // ------------------------------------------------------------ geçmiş

    /**
     * Kapı geçmişi [from]–[to] (ms): Smart Lock Open Service varsa open-logs + alarm-logs; abone değilse (ya da yol
     * yoksa) mevcut abonelikle çalışan DP kayıtlarına (report-logs + device logs) düşer.
     */
    fun history(deviceId: String, from: Long, to: Long, size: Int = 50): LockHistoryResult {
        try {
            val open = TuyaLockHistory.parseLockLogs(
                get("/v1.1/devices/$deviceId/door-lock/open-logs?end_time=$to&page_no=1&page_size=$size&start_time=$from"),
            )
            val alarms = runCatching {
                TuyaLockHistory.parseLockLogs(
                    get("/v1.1/devices/$deviceId/door-lock/alarm-logs?end_time=$to&page_no=1&page_size=$size&start_time=$from"),
                )
            }.getOrDefault(emptyList())
            return LockHistoryResult(TuyaLockHistory.merge(open, alarms), lockService = true)
        } catch (e: TuyaException) {
            if (e !is TuyaLockServiceException && e !is TuyaLockUnsupportedException && e.code !in HISTORY_FALLBACK_CODES) throw e
        }
        val codes = TuyaLock.HISTORY_CODES.joinToString(",")
        val report = runCatching {
            TuyaLockHistory.parseReportLogs(
                get("/v2.0/cloud/thing/$deviceId/report-logs?codes=$codes&end_time=$to&size=$size&start_time=$from"),
            )
        }
        val logs = runCatching {
            TuyaLockHistory.parseReportLogs(
                get("/v1.0/devices/$deviceId/logs?end_time=$to&size=$size&start_time=$from&type=7"),
            )
        }
        if (report.isFailure && logs.isFailure) throw report.exceptionOrNull()!!
        return LockHistoryResult(TuyaLockHistory.merge(report.getOrDefault(emptyList()), logs.getOrDefault(emptyList())), lockService = false)
    }

    // ------------------------------------------------------------ şifreler

    /** Tek kullanımlık (≈5 dk) dinamik şifre. */
    fun dynamicPassword(deviceId: String): String {
        val r = get("/v1.0/devices/$deviceId/door-lock/dynamic-password").opt("result")
        return (r as? JSONObject)?.optString("dynamic_password")?.ifEmpty { null } ?: r?.toString().orEmpty()
    }

    fun tempPasswords(deviceId: String): List<TuyaTempPassword> {
        val a = TuyaLockHistory.items(get("/v1.0/devices/$deviceId/door-lock/temp-passwords?valid=true"))
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            TuyaTempPassword(
                id = o.opt("id")?.toString().orEmpty().ifEmpty { return@mapNotNull null },
                name = o.optString("name"),
                effective = TuyaLockHistory.ms(o.optLong("effective_time", 0)),
                invalid = TuyaLockHistory.ms(o.optLong("invalid_time", 0)),
                phase = o.optInt("phase", 0),
            )
        }
    }

    /**
     * Süreli misafir şifresi oluşturur: bilet alınır, `ticket_key` Access Secret ile AES-ECB çözülür, PIN bu anahtarla
     * AES-128-ECB şifrelenip onaltılık gönderilir. [from]/[to] ms. Dönüş: şifre kimliği.
     */
    fun createTempPassword(deviceId: String, name: String, pin: String, from: Long, to: Long): String {
        require(pin.length in 6..10 && pin.all { it.isDigit() }) { "PIN must be 6–10 digits" }
        val t = ticket(deviceId)
        val key = decryptTicketKey(t.optString("ticket_key"), accessSecret)
        val body = JSONObject()
            .put("name", name)
            .put("password", encryptPin(pin, key))
            .put("effective_time", from / 1000)
            .put("invalid_time", to / 1000)
            .put("password_type", "ticket")
            .put("ticket_id", t.optString("ticket_id"))
            .put("type", 0)
        val r = post("/v1.0/devices/$deviceId/door-lock/temp-password", body.toString()).opt("result")
        return (r as? JSONObject)?.opt("id")?.toString() ?: r?.toString().orEmpty()
    }

    fun deleteTempPassword(deviceId: String, passwordId: String) {
        transportCall("DELETE", "/v1.0/devices/$deviceId/door-lock/temp-passwords/$passwordId", null)
    }

    // ------------------------------------------------------------ iç

    private fun ticket(deviceId: String): JSONObject = try {
        post("/v1.0/devices/$deviceId/door-lock/password-ticket", "{}").optJSONObject("result") ?: JSONObject()
    } catch (e: TuyaException) {
        if (e.code != PATH_INVALID) throw e
        post("/v1.0/smart-lock/devices/$deviceId/password-ticket", "{}").optJSONObject("result") ?: JSONObject()
    }

    private fun smartLockTicket(deviceId: String): JSONObject = try {
        post("/v1.0/smart-lock/devices/$deviceId/password-ticket", "{}").optJSONObject("result") ?: JSONObject()
    } catch (e: TuyaException) {
        if (e.code != PATH_INVALID) throw e
        post("/v1.0/devices/$deviceId/door-lock/password-ticket", "{}").optJSONObject("result") ?: JSONObject()
    }

    private fun get(path: String) = transportCall("GET", path, null)
    private fun post(path: String, body: String) = transportCall("POST", path, body)

    private fun transportCall(method: String, path: String, body: String?): JSONObject = try {
        transport.call(method, path, body)
    } catch (e: TuyaLockServiceException) {
        throw e
    } catch (e: TuyaLockAsleepException) {
        throw e
    } catch (e: TuyaLockUnsupportedException) {
        throw e
    } catch (e: TuyaException) {
        throw classify(e)
    }

    companion object {
        const val DOOR_OPERATE_CLOSE = "door_operate_close"
        /** 1108: uri path invalid (bu sürümde yol yok). */
        const val PATH_INVALID = 1108
        /** Smart Lock Open Service abone değil. */
        val NOT_SUBSCRIBED = setOf(28841101, 28841106)
        /** Cihaz çevrimdışı / yanıt vermiyor (1109 parametre hatası olabilir; yalnızca metinde offline/sleep geçerse). */
        val OFFLINE = setOf(2001, 28841105)
        /** Model desteklemiyor (2009: not support this device, 115029: device not supports). */
        val UNSUPPORTED = setOf(2009, 115029)
        /** Geçmiş open-logs yedek düşme kodları. */
        val HISTORY_FALLBACK_CODES = setOf(PATH_INVALID, 501, 1109)

        fun classify(e: TuyaException): TuyaException {
            val msg = e.message.orEmpty()
            return when {
                e.code in NOT_SUBSCRIBED || msg.contains("not subscribed", true) -> TuyaLockServiceException(e.code, msg)
                e.code in OFFLINE || msg.contains("offline", true) || msg.contains("sleep", true) -> TuyaLockAsleepException(e.code, msg)
                e.code in UNSUPPORTED || msg.contains("not support", true) -> TuyaLockUnsupportedException(e.code, msg)
                else -> e
            }
        }

        /** `ticket_key` (onaltılık, Access Secret anahtarlı AES-ECB) → asıl 16 baytlık anahtar. */
        fun decryptTicketKey(ticketKeyHex: String, secret: String): ByteArray {
            val c = Cipher.getInstance("AES/ECB/PKCS5Padding")
            c.init(Cipher.DECRYPT_MODE, SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "AES"))
            return c.doFinal(hex(ticketKeyHex))
        }

        /** PIN'i bilet anahtarıyla AES-128-ECB şifreler (onaltılık, büyük harf). */
        fun encryptPin(pin: String, key: ByteArray): String {
            val c = Cipher.getInstance("AES/ECB/PKCS5Padding")
            c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.copyOf(16), "AES"))
            return c.doFinal(pin.toByteArray(Charsets.UTF_8)).joinToString("") { "%02X".format(Locale.ROOT, it) }
        }

        fun hex(s: String): ByteArray = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }
}
