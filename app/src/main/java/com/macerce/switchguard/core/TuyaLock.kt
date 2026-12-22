package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Tuya ürün tanımındaki (specification / things model) bir komut ya da durum: kod, tip ve değer aralığı.
 * Tipler Tuya'nın adlarıyla: Boolean, Integer, Enum, String, Json, Raw, Bitmap (model biçimindeki bool/value/enum
 * karşılıkları da kabul edilir).
 */
data class TuyaFunction(
    val code: String,
    val type: String,
    val min: Long? = null,
    val max: Long? = null,
    val step: Long? = null,
    val scale: Int = 0,
    val unit: String = "",
    val range: List<String> = emptyList(),
) {
    val isBoolean: Boolean get() = type.equals("Boolean", true) || type.equals("bool", true)
    val isInteger: Boolean get() = type.equals("Integer", true) || type.equals("value", true)
    val isEnum: Boolean get() = type.equals("Enum", true)

    fun toJson(): JSONObject = JSONObject().put("code", code).put("type", type).apply {
        min?.let { put("min", it) }
        max?.let { put("max", it) }
        step?.let { put("step", it) }
        if (scale != 0) put("scale", scale)
        if (unit.isNotEmpty()) put("unit", unit)
        if (range.isNotEmpty()) put("range", JSONArray(range))
    }

    companion object {
        /** specification öğesi `{code, type, values}` (values çoğu zaman metin içinde JSON) ya da kendi [toJson] biçimi. */
        fun parse(o: JSONObject): TuyaFunction? {
            val code = o.optString("code").takeIf { it.isNotEmpty() } ?: return null
            val values: JSONObject = when (val v = o.opt("values")) {
                is JSONObject -> v
                is String -> runCatching { JSONObject(v) }.getOrDefault(JSONObject())
                else -> o
            }
            return TuyaFunction(
                code = code,
                type = o.optString("type").ifEmpty { values.optString("type") },
                min = values.longOrNull("min"),
                max = values.longOrNull("max"),
                step = values.longOrNull("step"),
                scale = values.optInt("scale", 0),
                unit = values.optString("unit"),
                range = values.optJSONArray("range")?.let { r -> (0 until r.length()).map { r.optString(it) } }.orEmpty(),
            )
        }

        internal fun JSONObject.longOrNull(key: String): Long? =
            if (has(key)) opt(key)?.toString()?.toDoubleOrNull()?.toLong() else null
    }
}

/** Tuya ürün tanımı: yazılabilir [functions] (komut kümesi) ve okunur [status] (durum kümesi). */
data class TuyaSpec(
    val category: String = "",
    val functions: Map<String, TuyaFunction> = emptyMap(),
    val status: Map<String, TuyaFunction> = emptyMap(),
) {
    val isEmpty: Boolean get() = functions.isEmpty() && status.isEmpty()
    fun has(code: String): Boolean = code in functions || code in status
    fun writable(code: String): Boolean = code in functions

    /** Eksik kodlar [other]'dan tamamlanır (önce bu tanım geçerli). */
    fun merge(other: TuyaSpec): TuyaSpec = TuyaSpec(
        category = category.ifEmpty { other.category },
        functions = other.functions + functions,
        status = other.status + status,
    )

    fun toJson(): String = JSONObject()
        .put("category", category)
        .put("functions", JSONArray(functions.values.map { it.toJson() }))
        .put("status", JSONArray(status.values.map { it.toJson() }))
        .toString()

    companion object {
        /** `/v1.0/iot-03/devices/{id}/specification` yanıtı (ya da yalnız `result`, ya da [toJson] çıktısı). */
        fun parse(json: JSONObject): TuyaSpec {
            val r = json.optJSONObject("result") ?: json
            fun list(key: String): Map<String, TuyaFunction> {
                val a = r.optJSONArray(key) ?: return emptyMap()
                return (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(TuyaFunction::parse) }.associateBy { it.code }
            }
            return TuyaSpec(r.optString("category"), list("functions"), list("status"))
        }

        fun parse(text: String?): TuyaSpec? = text?.let { runCatching { parse(JSONObject(it)) }.getOrNull() }

        /**
         * `/v2.0/cloud/thing/{id}/model` yanıtı: `result.model` metin içinde JSON, `services[].properties[]` her biri
         * `{code, accessMode: rw|ro|wr, typeSpec:{type, min, max, step, scale, unit, range}}`. Yazılabilen (rw, wr)
         * özellik komut, okunabilen (rw, ro) özellik durum sayılır.
         */
        fun fromModel(json: JSONObject): TuyaSpec {
            val r = json.optJSONObject("result") ?: json
            val model = when (val m = r.opt("model")) {
                is JSONObject -> m
                is String -> runCatching { JSONObject(m) }.getOrNull()
                else -> null
            } ?: r
            val functions = linkedMapOf<String, TuyaFunction>()
            val status = linkedMapOf<String, TuyaFunction>()
            val services = model.optJSONArray("services") ?: JSONArray()
            for (i in 0 until services.length()) {
                val props = services.optJSONObject(i)?.optJSONArray("properties") ?: continue
                for (j in 0 until props.length()) {
                    val p = props.optJSONObject(j) ?: continue
                    val code = p.optString("code").takeIf { it.isNotEmpty() } ?: continue
                    val ts = p.optJSONObject("typeSpec") ?: JSONObject()
                    val f = TuyaFunction.parse(JSONObject(ts.toString()).put("code", code).put("type", modelType(ts.optString("type"))))
                        ?: continue
                    val mode = p.optString("accessMode", "rw").lowercase()
                    if ('w' in mode) functions[code] = f
                    if ('r' in mode) status[code] = f
                }
            }
            return TuyaSpec(r.optString("category"), functions, status)
        }

        private fun modelType(t: String): String = when (t.lowercase()) {
            "bool" -> "Boolean"
            "value" -> "Integer"
            "enum" -> "Enum"
            "string" -> "String"
            "raw" -> "Raw"
            "bitmap" -> "Bitmap"
            else -> t
        }
    }
}

/**
 * Bir Tuya kilidinin buluttan taranan yetenekleri. Hiçbir özellik tek modele sabitlenmez: ekran yalnız burada olanı
 * gösterir (ör. `photo_again` olmayan kilitte fotoğraf düğmesi çıkmaz).
 */
data class TuyaLockCapabilities(
    /** Uzaktan açma (Smart Lock Open Service bileti) desteklenir. */
    val remoteUnlock: Boolean,
    /** Uzaktan kilitleme için yazılacak DP: enforce_lock_up > manual_lock > yazılabilir lock_motor_state; yoksa null. */
    val lockCode: String?,
    /** Anlık fotoğraf çekme (`photo_again`). */
    val photo: Boolean,
    /** Kilit fotoğraf/video kapağı bildirir (`initiative_message` ya da fotoğraf modu). */
    val media: Boolean,
    /** Canlı görüntü talebi (`video_request_realtime`); yalnız bilgi olarak. */
    val videoRequest: Boolean,
    /** HLS / RTSP canlı video akışı desteklenir (ör. `videolock` veya medya bildiren kameralı kilit). */
    val liveVideo: Boolean = false,
    /** Kapıdan uzaktan açma talebi (`unlock_request`). */
    val unlockRequest: Boolean,
    /** Ekranda gösterilecek yazılabilir ayarlar ([TuyaLock.SETTING_CODES] sırasıyla). */
    val settings: List<TuyaFunction>,
    /** Kilidin bildirdiği açma yöntemleri (unlock_* durum kodları). */
    val unlockMethods: List<String>,
    /** Kilidin bildirdiği durum/sensör kodları ([TuyaLock.SENSOR_CODES] içinden). */
    val sensors: Set<String>,
) {
    companion object {
        fun of(spec: TuyaSpec, category: String?): TuyaLockCapabilities {
            val cat = category ?: spec.category
            val lockCategory = TuyaLock.isLockCategory(cat)
            val lockCode = TuyaLock.LOCK_CODES.firstOrNull { spec.writable(it) }
            val liveVideo = cat.equals("videolock", true) ||
                spec.category.equals("videolock", true) ||
                spec.has("video_request_realtime") ||
                spec.has("initiative_message")
            return TuyaLockCapabilities(
                remoteUnlock = lockCategory || TuyaLock.REMOTE_CODES.any { spec.has(it) },
                lockCode = lockCode,
                photo = spec.writable("photo_again"),
                media = spec.has("initiative_message") || spec.has("photo_again") || spec.has("photo_mode"),
                videoRequest = spec.has("video_request_realtime"),
                liveVideo = liveVideo,
                unlockRequest = spec.has("unlock_request"),
                settings = TuyaLock.SETTING_CODES.mapNotNull { spec.functions[it] }
                    .filter { it.isBoolean || it.isEnum || it.isInteger },
                unlockMethods = TuyaLock.METHOD_CODES.filter { spec.has(it) },
                sensors = TuyaLock.SENSOR_CODES.filterTo(linkedSetOf()) { spec.has(it) },
            )
        }
    }
}

/**
 * Kilidin son bildirdiği değerler (yalnız [TuyaLock.STATE_CODES]; metin olarak) ve uygulamanın gördüğü son açılış.
 * `lock_motor_state`: true = kilit açık (dil içeride), false = kilitli.
 */
data class TuyaLockState(
    val values: Map<String, String> = emptyMap(),
    /** Son açma yönteminin kodu (unlock_fingerprint ...); yalnız canlı olaydan ya da geçmişten. */
    val lastMethod: String? = null,
    val lastMethodAt: Long = 0,
) {
    private fun bool(code: String): Boolean? = values[code]?.lowercase()?.let { if (it == "true") true else if (it == "false") false else null }

    val unlocked: Boolean? get() = bool("lock_motor_state")
    /** Kapı kanadı: true açık, false kapalı, null bilinmiyor. */
    val doorOpen: Boolean? get() = when (values["closed_opened"]?.lowercase()) {
        "open", "opened" -> true
        "closed", "close" -> false
        else -> null
    }
    val reverseLock: Boolean? get() = bool("reverse_lock")
    val antiLockOutside: Boolean? get() = bool("anti_lock_outside")
    val battery: Int?
        get() = listOf("residual_electricity", "battery_percentage").firstNotNullOfOrNull { values[it]?.toDoubleOrNull() }
            ?.takeIf { it in 0.0..100.0 }?.toInt()
            ?: when (values["battery_state"]?.lowercase()) {
                "high" -> 100
                "middle", "medium" -> 50
                "low" -> 10
                "poweroff" -> 0
                else -> null
            }
    /** Kapıdan uzaktan açma talebinin kalan süresi (sn); talep yoksa null. */
    val unlockRequest: Int? get() = values["unlock_request"]?.toDoubleOrNull()?.toInt()?.takeIf { it > 0 }
    /** Kilit uyku kipinde (bulut komutunu ancak uyandırılınca alır). */
    val sleeping: Boolean get() = values["link_mode"]?.lowercase() == "sleep"
    val alarm: String? get() = values["alarm_lock"]

    /** Gelen DP değerlerini uygular; açma yöntemi kodu geldiyse [lastMethod] güncellenir ([now] > 0 ise). */
    fun apply(incoming: Map<String, Any?>, now: Long): TuyaLockState {
        val fresh = TuyaLock.stateValues(incoming)
        if (fresh.isEmpty()) return this
        val method = if (now > 0) TuyaLock.METHOD_CODES.firstOrNull { it in fresh } else null
        return copy(
            values = values + fresh,
            lastMethod = method ?: lastMethod,
            lastMethodAt = if (method != null) now else lastMethodAt,
        )
    }

    fun toJson(): JSONObject = JSONObject().put("v", JSONObject(values)).apply {
        lastMethod?.let { put("m", it); put("t", lastMethodAt) }
    }

    companion object {
        fun fromJson(o: JSONObject?): TuyaLockState? {
            o ?: return null
            val v = o.optJSONObject("v") ?: JSONObject()
            return TuyaLockState(
                values = v.keys().asSequence().associateWith { v.optString(it) },
                lastMethod = o.optString("m").ifEmpty { null },
                lastMethodAt = o.optLong("t", 0),
            )
        }
    }
}

/** Kilit olayının önemi: kritik (zorlama, hatalı deneme ...) ya da bilgi (zil, düşük pil ...). */
enum class LockSeverity { CRITICAL, INFO }

/** Kilitten gelen bildirime değer olay. [code]: DP kodu, [value]: değeri (alarm_lock için olay adı). */
data class LockEvent(val code: String, val value: String, val severity: LockSeverity) {
    /** Alarm adı: alarm_lock değeri ya da DP kodu (hijack, doorbell, unlock_request). */
    val name: String get() = if (code == "alarm_lock") value else code
}

/**
 * Sahte alarm korumalı olay çıkarımı. Tuya kilitleri `alarm_lock`'ta son olayı kalıcı tutar (boştayken `stay_alarm`
 * ya da `wrong_finger` kalır), bazı modellerde `doorbell` true takılı kalır. Bu yüzden:
 * - İlk yükleme (önceki durum yok) hiçbir zaman olay üretmez.
 * - Canlı (mesaj servisi) iletisi: iletide gelen alarm/zil/talep değerleri olaydır (aynı değer tekrar gelse de).
 * - Senkron: yalnız önceki bilinen değerden farklılaşan değer olaydır.
 */
object TuyaLockEvents {
    private val CRITICAL = setOf("hijack", "pry", "shock", "too_hot", "wrong_finger", "wrong_password", "wrong_card", "wrong_face",
        "wrong_hand", "wrong_finger_vein", "wrong_fingervein")
    private val QUIET = setOf("", "normal", "none", "null", "false", "0")

    fun severity(name: String): LockSeverity =
        if (name.lowercase() in CRITICAL || name.lowercase().startsWith("wrong_")) LockSeverity.CRITICAL else LockSeverity.INFO

    /** Canlı ileti [values] için olaylar; [before] null ise (ilk görülüş) boş. */
    fun live(before: TuyaLockState?, values: Map<String, Any?>): List<LockEvent> {
        if (before == null) return emptyList()
        return collect(values.mapValues { it.value?.toString().orEmpty() }) { true }
    }

    /** Senkronla gelen [after] için olaylar: yalnız [before]'da bilinen ve değişen değerler. */
    fun sync(before: TuyaLockState?, after: TuyaLockState?): List<LockEvent> {
        if (before == null || after == null) return emptyList()
        return collect(after.values) { code -> code in before.values && before.values[code] != after.values[code] }
    }

    private fun collect(values: Map<String, String>, changed: (String) -> Boolean): List<LockEvent> {
        val out = mutableListOf<LockEvent>()
        values["alarm_lock"]?.let { v -> if (v.lowercase() !in QUIET && changed("alarm_lock")) out += LockEvent("alarm_lock", v, severity(v)) }
        if (values["hijack"]?.lowercase() == "true" && changed("hijack")) out += LockEvent("hijack", "true", LockSeverity.CRITICAL)
        if (values["doorbell"]?.lowercase() == "true" && changed("doorbell")) out += LockEvent("doorbell", "true", LockSeverity.INFO)
        values["unlock_request"]?.toDoubleOrNull()?.takeIf { it > 0 && changed("unlock_request") }?.let {
            out += LockEvent("unlock_request", it.toInt().toString(), LockSeverity.INFO)
        }
        if (values["open_inside"]?.lowercase().let { it != null && it !in QUIET } && changed("open_inside")) {
            out += LockEvent("open_inside", values["open_inside"].orEmpty(), LockSeverity.INFO)
        }
        return out
    }
}

/** Kapı geçmişindeki bir kayıt (açılış, alarm, kilitleme). [media]: kayda bağlı fotoğraflar. */
data class LockRecord(
    val time: Long,
    val code: String,
    val value: String,
    val user: String? = null,
    val media: List<LockMediaRef> = emptyList(),
) {
    val method: LockMethod get() = LockMethod.of(code, value)
}

/** Kilit fotoğrafı: imzalı adres + anahtar, ya da kova/yol (imzalı adres ayrıca istenmeli). */
data class LockMediaRef(val url: String? = null, val key: String? = null, val bucket: String? = null, val path: String? = null)

/** Bir fotoğraf yakalaması: zamanı (ms; bilinmiyorsa 0), dosyaları ve buluttan gelen döndürme açısı (0/90/180/270). */
data class LockCapture(val time: Long, val files: List<LockMediaRef>, val angle: Int = 0)

/** Açma yöntemi ve kapı olaylarının ekrandaki etiketi. */
enum class LockMethod {
    FINGERPRINT, PASSWORD, TEMPORARY, DYNAMIC, CARD, FACE, HAND, FINGER_VEIN, BLE, KEY, REMOTE, DOUBLE, INSIDE, LOCKED,
    UNLOCKED, DOORBELL, ALARM, OTHER;

    companion object {
        fun of(code: String, value: String = ""): LockMethod = when (code) {
            "unlock_fingerprint" -> FINGERPRINT
            "unlock_password" -> PASSWORD
            "unlock_temporary", "unlock_offline_pd" -> TEMPORARY
            "unlock_dynamic" -> DYNAMIC
            "unlock_card" -> CARD
            "unlock_face" -> FACE
            "unlock_hand" -> HAND
            "unlock_finger_vein" -> FINGER_VEIN
            "unlock_ble" -> BLE
            "unlock_key" -> KEY
            "unlock_app", "unlock_phone_remote", "unlock_voice_remote", "remote_no_dp_key", "remote_no_pd_setkey", "unlock_remote" -> REMOTE
            "unlock_double_kit", "unlock_double" -> DOUBLE
            "open_inside" -> INSIDE
            "manual_lock", "enforce_lock_up" -> LOCKED
            "lock_motor_state" -> if (value.equals("false", true)) LOCKED else UNLOCKED
            "doorbell" -> DOORBELL
            "alarm_lock", "hijack" -> ALARM
            else -> OTHER
        }
    }
}

object TuyaLock {
    /** Kilit kategorileri (Tuya standart kategori kodları; `mc` kapı/pencere denetleyicisi). */
    val CATEGORIES = setOf("ms", "jtmspro", "videolock", "mk", "mc", "gyms", "hotelms", "jtmsbh", "photolock", "bxx", "ms_category")

    /** Kategorisi bilinmese de kilit olduğunu gösteren durum kodları. */
    private val SIGNATURE = setOf("lock_motor_state", "alarm_lock", "unlock_fingerprint", "unlock_password", "unlock_card",
        "unlock_app", "unlock_request", "remote_no_dp_key", "hijack", "reverse_lock", "unlock_face", "unlock_temporary")

    val REMOTE_CODES = listOf("remote_no_dp_key", "remote_no_pd_setkey", "unlock_app", "unlock_phone_remote", "unlock_request")
    val LOCK_CODES = listOf("enforce_lock_up", "manual_lock", "lock_motor_state")
    val SETTING_CODES = listOf("automatic_lock", "auto_lock_time", "autolock_delay_level", "photo_mode", "beep_volume",
        "sound_mode", "language", "do_not_disturb", "dormant_switch", "link_mode", "message", "rtc_lock", "special_function",
        "special_control")
    val METHOD_CODES = listOf("unlock_fingerprint", "unlock_password", "unlock_temporary", "unlock_dynamic", "unlock_card",
        "unlock_face", "unlock_hand", "unlock_finger_vein", "unlock_ble", "unlock_key", "unlock_app", "unlock_phone_remote",
        "unlock_voice_remote", "unlock_double_kit", "unlock_offline_pd", "unlock_remote")
    val SENSOR_CODES = listOf("lock_motor_state", "closed_opened", "reverse_lock", "anti_lock_outside", "open_inside", "doorbell",
        "hijack", "alarm_lock", "residual_electricity", "battery_percentage", "battery_state", "unlock_request", "alarm_request",
        "alarm_unlock_request", "initiative_message", "link_mode")

    /** [TuyaLockState]'te tutulan kodlar: durum + açma yöntemleri + ayarların son değerleri. */
    val STATE_CODES: Set<String> = (SENSOR_CODES + METHOD_CODES + SETTING_CODES + listOf("manual_lock", "enforce_lock_up")).toSet() -
        setOf("initiative_message")

    /** Geçmiş yedeği (report-logs) için okunan kodlar; Tuya bir istekte en çok 20 kod kabul eder. */
    val HISTORY_CODES = listOf("unlock_fingerprint", "unlock_password", "unlock_temporary", "unlock_dynamic", "unlock_card",
        "unlock_face", "unlock_hand", "unlock_finger_vein", "unlock_ble", "unlock_key", "unlock_app", "unlock_phone_remote",
        "unlock_double_kit", "open_inside", "lock_motor_state", "manual_lock", "alarm_lock", "hijack", "doorbell", "unlock_request")

    fun isLockCategory(category: String?): Boolean = category != null && category.lowercase() in CATEGORIES

    /** Ad kilit diyor mu ("Ön kapı kilidi", "SmartLock", "DLOCK-3"). */
    fun nameSaysLock(name: String): Boolean = DeviceKinds.words(name).any { w ->
        w.startsWith("kilit") || w.startsWith("kilid") || w.startsWith("lock") || w.startsWith("smartlock") || w.startsWith("dlock") ||
            w.endsWith("lock")
    }

    /** Tuya cihazı kilit mi: kategori, kilit durum kodları ya da ad. */
    fun isLock(device: DeviceSnapshot): Boolean =
        device.cloud == Cloud.TUYA && (isLockCategory(device.category) || device.lock != null)

    fun looksLikeLock(category: String?, codes: Collection<String>): Boolean = isLockCategory(category) || codes.any { it in SIGNATURE }

    /** [values] içinden kilit durumunda tutulacaklar, metin olarak. */
    fun stateValues(values: Map<String, Any?>): Map<String, String> =
        values.filterKeys { it in STATE_CODES }.filterValues { it != null && it != JSONObject.NULL }.mapValues { it.value.toString() }

    /** Senkronla yeniden kurulan anlık görüntülere eski kilit bilgisinden (son açma yöntemi) taşınır. */
    fun carry(known: List<DeviceSnapshot>, fetched: List<DeviceSnapshot>): List<DeviceSnapshot> {
        val old = known.associateBy { it.id }
        return fetched.map { d ->
            val prev = old[d.id]?.lock
            val now = d.lock
            if (prev?.lastMethod == null || now == null || now.lastMethodAt >= prev.lastMethodAt) d
            else d.copy(lock = now.copy(lastMethod = prev.lastMethod, lastMethodAt = prev.lastMethodAt))
        }
    }
}

/** Kapı geçmişi ve fotoğraf yanıtlarının çözümlenmesi (alan adları sürüme göre değiştiğinden hoşgörülü). */
object TuyaLockHistory {
    /** Yanıtta kayıt dizisini bulur: result dizi ya da result.{logs|records|list|data|history}. */
    fun items(json: JSONObject?): JSONArray {
        val r = json?.opt("result") ?: json
        if (r is JSONArray) return r
        val o = r as? JSONObject ?: return JSONArray()
        for (k in listOf("logs", "records", "list", "data", "history", "devices_logs")) o.optJSONArray(k)?.let { return it }
        return JSONArray()
    }

    /**
     * Smart Lock `open-logs` / `alarm-logs`: `{status:{code,value} | status:[...], update_time, nick_name,
     * media_infos:[{file_url,file_key}]}`. Zaman saniye gelirse ms'ye çevrilir.
     */
    fun parseLockLogs(json: JSONObject?): List<LockRecord> {
        val a = items(json)
        val out = mutableListOf<LockRecord>()
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val statuses = when (val s = o.opt("status")) {
                is JSONArray -> (0 until s.length()).mapNotNull { s.optJSONObject(it) }
                is JSONObject -> listOf(s)
                else -> listOf(o)
            }
            val time = ms(o.optLong("update_time", 0).takeIf { it > 0 } ?: o.optLong("event_time", 0).takeIf { it > 0 } ?: o.optLong("time", 0))
            val user = o.optString("nick_name").ifEmpty { o.optString("user_name") }.ifEmpty { null }
            val media = mediaList(o.optJSONArray("media_infos") ?: o.optJSONArray("media_info_list") ?: o.optJSONArray("medias"))
            for (s in statuses) {
                val code = s.optString("code").ifEmpty { s.optString("dp_code") }.takeIf { it.isNotEmpty() } ?: continue
                out += LockRecord(time, code, s.opt("value")?.toString().orEmpty(), user, media)
            }
        }
        return out
    }

    /** `report-logs` (v2.0) ve `/v1.0/devices/{id}/logs`: `{code, value, event_time}`. */
    fun parseReportLogs(json: JSONObject?): List<LockRecord> {
        val a = items(json)
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val code = o.optString("code").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            LockRecord(ms(o.optLong("event_time", 0).takeIf { it > 0 } ?: o.optLong("update_time", 0)), code, o.opt("value")?.toString().orEmpty())
        }
    }

    /** Geçmiş: yeniden eskiye, aynı an + kod + değer tekrarı ayıklanmış, sessiz değerler (false, normal) atılmış. */
    fun merge(vararg lists: List<LockRecord>): List<LockRecord> =
        lists.flatMap { it }
            .filterNot { r -> r.code != "lock_motor_state" && r.value.lowercase() in setOf("false", "normal", "", "0") && r.code !in TuyaLock.METHOD_CODES }
            .distinctBy { Triple(it.time / 1000, it.code, it.value) }
            .sortedByDescending { it.time }

    /** `latest/media/url` yanıtı: `{file_url, file_key, time?, angle?}` ya da bunların dizisi. */
    fun parseLatestMedia(json: JSONObject?): LockCapture? {
        val r = json?.opt("result") ?: json
        val list = when (r) {
            is JSONArray -> (0 until r.length()).mapNotNull { r.optJSONObject(it) }
            is JSONObject -> listOf(r)
            else -> emptyList()
        }
        val refs = list.mapNotNull { o ->
            val url = o.optString("file_url").ifEmpty { o.optString("url") }.ifEmpty { null } ?: return@mapNotNull null
            LockMediaRef(url = url, key = o.optString("file_key").ifEmpty { null })
        }
        if (refs.isEmpty()) return null
        val time = list.firstNotNullOfOrNull { o -> listOf("time", "event_time", "upload_time", "create_time").firstNotNullOfOrNull { k -> o.optLong(k, 0).takeIf { it > 0 } } }
        val rawAngle = list.firstNotNullOfOrNull { o -> if (o.has("angle") && !o.isNull("angle")) o.optInt("angle", 0) else null } ?: 0
        return LockCapture(ms(time ?: 0), refs, angle = normalizeAngle(rawAngle))
    }

    /** Açıyı 0..359 arasına çeker; 90'ın katıysa doğrudan 0/90/180/270 döner. */
    fun normalizeAngle(angle: Int): Int = ((angle % 360) + 360) % 360

    /**
     * `initiative_message`: düz JSON ya da Base64 içinde JSON;
     * `{"v":"5.0","cmd":"door_lock_video_cover","type":"image","time":..,"files":[[kova, yol, anahtar, son geçerlilik]]}`.
     * Şifreli biçim (`files` = `{data,keyId,iv}`) çözülemez: dosyasız ama zamanlı yakalama döner.
     */
    fun parseInitiative(raw: Any?): LockCapture? {
        val text = raw?.toString()?.trim()?.takeIf { it.isNotEmpty() && it != "null" } ?: return null
        val json = runCatching { JSONObject(text) }.getOrNull()
            ?: runCatching { JSONObject(String(java.util.Base64.getDecoder().decode(text), Charsets.UTF_8)) }.getOrNull()
            ?: return null
        val time = ms(json.optLong("time", 0).takeIf { it > 0 } ?: json.optLong("t", 0))
        val refs = mutableListOf<LockMediaRef>()
        json.optJSONArray("files")?.let { files ->
            for (i in 0 until files.length()) {
                when (val f = files.opt(i)) {
                    is JSONArray -> if (f.length() >= 2) refs += LockMediaRef(
                        bucket = f.optString(0).ifEmpty { null },
                        path = f.optString(1).ifEmpty { null },
                        key = f.optString(2).ifEmpty { null },
                    )
                    is JSONObject -> f.optString("file_url").ifEmpty { f.optString("url") }.takeIf { it.startsWith("http") }?.let {
                        refs += LockMediaRef(url = it, key = f.optString("file_key").ifEmpty { f.optString("key") }.ifEmpty { null })
                    }
                }
            }
        }
        if (time == 0L && refs.isEmpty()) return null
        return LockCapture(time, refs)
    }

    private fun mediaList(a: JSONArray?): List<LockMediaRef> {
        a ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val url = o.optString("file_url").ifEmpty { null } ?: return@mapNotNull null
            LockMediaRef(url = url, key = o.optString("file_key").ifEmpty { null })
        }
    }

    /** Saniye cinsinden gelen zamanı ms'ye çevirir. */
    fun ms(t: Long): Long = if (t in 1 until 100_000_000_000L) t * 1000 else t
}
