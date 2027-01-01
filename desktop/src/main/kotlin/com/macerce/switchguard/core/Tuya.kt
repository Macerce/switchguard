package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Tuya Cloud (OpenAPI) imzası: HMAC-SHA256, büyük harf onaltılık. */
object TuyaSign {
    fun sha256Hex(body: String): String =
        MessageDigest.getInstance("SHA-256").digest(body.toByteArray()).joinToString("") { "%02x".format(it) }

    /**
     * [token] token alma isteğinde boştur. [path] sorgu dizesi dahil, anahtarları alfabetik sıralı olmalı.
     */
    fun sign(clientId: String, secret: String, token: String, t: String, nonce: String, method: String, body: String, path: String): String {
        val stringToSign = "$method\n${sha256Hex(body)}\n\n$path"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(), "HmacSHA256"))
        return mac.doFinal((clientId + token + t + nonce + stringToSign).toByteArray())
            .joinToString("") { "%02X".format(it) }
    }

    /** Sorgu parametrelerini anahtara göre alfabetik sıralar (`1004 sign invalid` hatasını önler). */
    fun canonicalPath(path: String): String {
        val qIdx = path.indexOf('?')
        if (qIdx < 0 || qIdx == path.lastIndex) return path
        val base = path.substring(0, qIdx)
        val sorted = path.substring(qIdx + 1)
            .split('&')
            .filter { it.isNotEmpty() }
            .sortedBy { it.substringBefore('=') }
            .joinToString("&")
        return if (sorted.isEmpty()) base else "$base?$sorted"
    }

    /** Mesaj servisi (Pulsar) WebSocket parolası. */
    fun pulsarPassword(clientId: String, secret: String): String = md5(clientId + md5(secret)).substring(8, 24)

    private fun md5(s: String) = MessageDigest.getInstance("MD5").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}

/**
 * Tuya veri noktalarını (DP) [DeviceSnapshot]'a çevirir. Ölçek (scale) ürün tanımından gelir:
 * gerçek değer = ham / 10^scale. Tanım yoksa yaygın priz değerleri varsayılır.
 */
object TuyaParser {
    private val SWITCH_CODE = Regex("^switch_(\\d)$")
    private val DEFAULT_SCALES = mapOf("cur_power" to 1, "cur_voltage" to 1, "cur_current" to 0)

    /** Kanal no → DP kodu. "switch_1..8" → 0..7, yoksa "switch", o da yoksa lamba "switch_led". */
    fun switchCodes(codes: Collection<String>): Map<Int, String> {
        val numbered = codes.mapNotNull { c -> SWITCH_CODE.find(c)?.let { it.groupValues[1].toInt() - 1 to c } }
            .filter { it.first in 0..7 }.toMap()
        return when {
            numbered.isNotEmpty() -> numbered.toSortedMap()
            "switch" in codes -> mapOf(0 to "switch")
            "switch_led" in codes -> mapOf(0 to "switch_led")
            // Tek kanallı dimmer modülü (tgq): anahtarı "switch_led_1".
            "switch_led_1" in codes -> mapOf(0 to "switch_led_1")
            else -> emptyMap()
        }
    }

    /** Ürün tanımındaki ("specification") status listesinden DP kodu → scale. */
    fun scales(specification: JSONObject): Map<String, Int> {
        val out = mutableMapOf<String, Int>()
        val status = specification.optJSONArray("status") ?: return out
        for (i in 0 until status.length()) {
            val s = status.getJSONObject(i)
            val values = runCatching { JSONObject(s.optString("values", "{}")) }.getOrNull() ?: continue
            if (values.has("scale")) out[s.getString("code")] = values.getInt("scale")
            // Parlaklık kodlarının aralığı (yüzdeye çevirmek için), bkz. Dimmer.
            val code = s.optString("code")
            if (code in Dimmer.TUYA_CODES) {
                if (values.has("min")) out[Dimmer.rangeKey(code, "min")] = values.optInt("min")
                if (values.has("max")) out[Dimmer.rangeKey(code, "max")] = values.optInt("max")
            }
        }
        return out
    }

    /** Ürün kimliği: v2.0 (`productId`) ya da v1.0 (`product_id`). */
    fun productId(device: JSONObject): String =
        device.optString("productId").ifEmpty { device.optString("product_id") }

    /**
     * [device]: /v2.0/cloud/thing/device ya da /v1.0/users/{uid}/devices listesindeki bir öğe;
     * [status]: o cihazın {code, value} listesi.
     */
    fun snapshot(device: JSONObject, status: JSONArray, scales: Map<String, Int>): DeviceSnapshot {
        val values = (0 until status.length()).associate { i ->
            val s = status.getJSONObject(i)
            s.getString("code") to s.opt("value")
        }
        val codes = switchCodes(values.keys)
        val name = device.optString("customName")
            .ifBlank { device.optString("custom_name") }
            .ifBlank { device.optString("name") }
            .ifBlank { device.getString("id") }
        val online = when {
            device.has("isOnline") -> device.optBoolean("isOnline", false)
            device.has("is_online") -> device.optBoolean("is_online", false)
            else -> device.optBoolean("online", false)
        }
        val base = DeviceSnapshot(
            id = device.getString("id"),
            name = name,
            online = online,
            switches = emptyMap(),
            cloud = Cloud.TUYA,
            switchCodes = codes,
            category = device.optString("category").ifEmpty { null },
            // İlk yükleme: açma yöntemi kodları kalıcı son değerdir, "son açılış" sayılmaz (now = 0).
            lock = if (TuyaLock.looksLikeLock(device.optString("category"), values.keys)) TuyaLockState().apply(values, now = 0) else null,
        )
        return apply(base, values, scales, now = 0)
    }

    /** Gelen DP değerlerini (tam liste ya da mesaj servisindeki değişenler) uygular. */
    fun apply(before: DeviceSnapshot, values: Map<String, Any?>, scales: Map<String, Int>, now: Long = System.currentTimeMillis()): DeviceSnapshot {
        val switches = before.switches.toMutableMap()
        for ((channel, code) in before.switchCodes) {
            (values[code] as? Boolean)?.let { switches[channel] = it }
        }
        fun scaled(code: String): Double? {
            val raw = (values[code] as? Number)?.toDouble() ?: return null
            return raw / Math.pow(10.0, (scales[code] ?: DEFAULT_SCALES[code] ?: 0).toDouble())
        }
        // Dimmer: gelen değerlerde parlaklık kodu varsa yüzdeye çevrilir (yalnız tek kanallı parlaklık).
        val levelCode = before.levelKey?.takeIf { it in values } ?: Dimmer.tuyaCode(values.keys)
        val level = levelCode?.let { c -> (values[c] as? Number)?.let { Dimmer.tuyaPct(it, Dimmer.tuyaRange(c, scales)) } }
        val ph = phases(values)
        return before.copy(
            brightness = level ?: before.brightness,
            levelKey = if (level != null) levelCode else before.levelKey,
            switches = switches.toSortedMap(),
            power = scaled("cur_power") ?: ph?.power ?: before.power,
            voltage = scaled("cur_voltage") ?: ph?.voltage ?: before.voltage,
            // cur_current mA cinsinden gelir.
            current = scaled("cur_current")?.let { it / 1000.0 } ?: ph?.current ?: before.current,
            // Mesaj servisindeki iletiler kısmidir: yalnız gelen sensör değerleri öncekilerin üstüne yazılır.
            sensors = before.sensors + sensors(values, scales),
            lock = before.lock?.apply(values, now)
                ?: if (TuyaLock.looksLikeLock(before.category, values.keys)) TuyaLockState().apply(values, now) else null,
        )
    }

    /** Ürün tanımında ölçeği olmayan sensör kodlarının olağan ölçeği (sıcaklık onda bir derece). */
    private val SENSOR_DEFAULT_SCALES = mapOf("va_temperature" to 1, "temp_current" to 1)

    /**
     * Tuya standart durum kodlarından sensör değerleri (Tuya Standard Status Set; sıcaklık-nem wsdcg, kapı mcs,
     * su sj, hareket pir kategorileri). Sayısal değerler ürün tanımındaki ölçekle bölünür. Yalnızca gelen kodlar döner.
     * Kaynak: developer.tuya.com "Standard Status Set" sayfaları (va_temperature, va_humidity, battery_percentage,
     * battery_state, doorcontact_state, watersensor_state, pir).
     */
    fun sensors(values: Map<String, Any?>, scales: Map<String, Int>): Map<SensorKind, Double> {
        fun number(code: String): Double? {
            val raw = (values[code] as? Number)?.toDouble() ?: (values[code] as? String)?.toDoubleOrNull() ?: return null
            val scale = scales[code] ?: SENSOR_DEFAULT_SCALES[code] ?: 0
            return raw / Math.pow(10.0, scale.toDouble())
        }
        fun text(code: String): String? = values[code]?.toString()?.lowercase()
        val out = linkedMapOf<SensorKind, Double>()
        listOf("va_temperature", "temp_current").firstNotNullOfOrNull(::number)
            ?.takeIf { it > -60 && it < 150 }?.let { out[SensorKind.TEMPERATURE] = Math.round(it * 10) / 10.0 }
        listOf("va_humidity", "humidity_value").firstNotNullOfOrNull(::number)
            // Ölçeği tanımda olmayan ürün onda bir gönderiyor olabilir (535 = %53,5).
            ?.let { if (it > 100 && it <= 1000) it / 10 else it }
            ?.takeIf { it in 0.0..100.0 }?.let { out[SensorKind.HUMIDITY] = Math.round(it * 10) / 10.0 }
        val battery = listOf("battery_percentage", "va_battery", "residual_electricity")
            .firstNotNullOfOrNull(::number)?.takeIf { it in 0.0..100.0 }
            ?: when (text("battery_state")) {
                "high" -> 100.0
                "middle", "medium" -> 50.0
                "low" -> 10.0
                "poweroff" -> 0.0
                else -> null
            }
        battery?.let { out[SensorKind.BATTERY] = it }
        number("illuminance_value")?.takeIf { it >= 0 }?.let { out[SensorKind.ILLUMINANCE] = it }
        val door = (values["doorcontact_state"] as? Boolean)?.let { if (it) 1.0 else 0.0 }
            ?: when (text("closed_opened")) {
                "open", "opened", "true", "1" -> 1.0
                "closed", "close", "false", "0" -> 0.0
                else -> null
            }
            ?: (values["lock_motor_state"] as? Boolean)?.let { if (it) 1.0 else 0.0 }
        door?.let { out[SensorKind.DOOR] = it }
        when (text("watersensor_state")) {
            "alarm", "water_leak_sensor", "1" -> out[SensorKind.WATER] = 1.0
            "normal", "2" -> out[SensorKind.WATER] = 0.0
        }
        when (text("pir") ?: text("pir_state") ?: text("presence_state")) {
            "pir", "presence" -> out[SensorKind.MOTION] = 1.0
            "none" -> out[SensorKind.MOTION] = 0.0
        }
        // Duman (ywbj), gaz (rqbj, jwbj metan, jqbj formaldehit, co2bj), CO (cobj); çoklu dedektör (dgnbj) hepsini yollar.
        fun alarm(vararg codes: String): Double? {
            var seen: Double? = null
            for (c in codes) when (text(c)) {
                "alarm", "1", "true" -> return 1.0
                "normal", "2", "0", "false" -> seen = 0.0
            }
            return seen
        }
        alarm("smoke_sensor_status", "smoke_sensor_state")?.let { out[SensorKind.SMOKE] = it }
        alarm("gas_sensor_status", "gas_sensor_state", "ch4_sensor_state", "ch4_sensor_status", "ch2o_state", "co2_state")?.let { out[SensorKind.GAS] = it }
        alarm("co_status", "co_state")?.let { out[SensorKind.CO] = it }
        // Kesici/sayaç arıza bit eşlemi (dlq, zndb: short_circuit_alarm, leakagecurr_alarm, ov_pwr ...): 0 dışı = arıza.
        (values["fault"] as? Number)?.let { out[SensorKind.FAULT] = if (it.toLong() != 0L) 1.0 else 0.0 }
        return out
    }

    /** Bir fazın ölçümü: gerilim (V), akım (A), güç (W). */
    data class Phase(val voltage: Double?, val current: Double?, val power: Double?)

    /**
     * Üç fazlı sayaç/kesici (zndb, dlq) `phase_a/b/c` değeri: ya JSON (`{"electricCurrent":A,"power":kW,"voltage":V}`)
     * ya da base64 8 bayt (gerilim 2B ÷10 V, akım 3B ÷1000 A, güç 3B ÷1000 kW; büyük uçlu). Diğer biçimler null.
     * Kaynak: HA Tuya / tuya-device-handlers raw_data_model.
     */
    fun phase(raw: Any?): Phase? {
        val text = (raw as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (text.startsWith("{")) return runCatching {
            val o = JSONObject(text)
            fun n(k: String) = o.opt(k)?.toString()?.toDoubleOrNull()
            Phase(n("voltage"), n("electricCurrent"), n("power")?.let { it * 1000 })
        }.getOrNull()
        val b = runCatching { java.util.Base64.getDecoder().decode(text) }.getOrNull() ?: return null
        if (b.size != 8) return null
        fun u(from: Int, len: Int): Long = (from until from + len).fold(0L) { acc, i -> (acc shl 8) or (b[i].toLong() and 0xff) }
        return Phase(u(0, 2) / 10.0, u(2, 3) / 1000.0, u(5, 3).toDouble())
    }

    /** Fazlardan toplam güç (W), toplam akım (A) ve A fazı gerilimi; faz verisi yoksa null. */
    fun phases(values: Map<String, Any?>): Phase? {
        val list = listOf("phase_a", "phase_b", "phase_c").mapNotNull { phase(values[it]) }
        if (list.isEmpty()) return null
        fun sum(f: (Phase) -> Double?) = list.mapNotNull(f).takeIf { it.isNotEmpty() }?.sum()
        return Phase(list.first().voltage, sum { it.current }, sum { it.power })
    }
}

/** Mesaj servisinden (Pulsar) gelen ve çözülmüş bir olay. */
sealed class TuyaEvent {
    abstract val deviceId: String
    /** Olayın Tuya'daki zamanı (ms); bağlantı kopukken biriken eski mesajları ayıklamak için. */
    abstract val time: Long
    data class Properties(override val deviceId: String, val values: Map<String, Any?>, override val time: Long = 0) : TuyaEvent()
    data class Online(override val deviceId: String, val online: Boolean, override val time: Long = 0) : TuyaEvent()
}

object TuyaMessages {
    /** Pulsar çerçevesinin kimliği (onaylamak için) ve çözülmüş olay (tanınmıyorsa null). */
    data class Frame(val messageId: String, val event: TuyaEvent?)

    fun decode(frame: String, secret: String): Frame {
        val msg = JSONObject(frame)
        val messageId = msg.getString("messageId")
        val outer = JSONObject(String(Base64.getDecoder().decode(msg.getString("payload"))))
        val mode = outer.optString("encryptMode").ifEmpty { msg.optJSONObject("properties")?.optString("em").orEmpty() }
        val inner = JSONObject(decrypt(outer.getString("data"), secret, mode))
        val data = inner.optJSONObject("bizData") ?: return Frame(messageId, null)
        val devId = data.optString("devId").ifEmpty { return Frame(messageId, null) }
        val time = inner.optLong("ts", data.optLong("time", 0))
        val event = when (inner.optString("bizCode")) {
            "devicePropertyMessage" -> {
                val props = data.optJSONArray("properties") ?: JSONArray()
                TuyaEvent.Properties(devId, (0 until props.length()).associate { i ->
                    val p = props.getJSONObject(i)
                    p.getString("code") to p.opt("value")
                }, time)
            }
            "deviceOnline" -> TuyaEvent.Online(devId, true, time)
            "deviceOffline" -> TuyaEvent.Online(devId, false, time)
            else -> null
        }
        return Frame(messageId, event)
    }

    /** Anahtar: Access Secret'ın 8..24 arası. AES-GCM'de ilk 12 bayt IV, sonda 16 baytlık etiket. */
    fun decrypt(data: String, secret: String, mode: String): String {
        val raw = Base64.getDecoder().decode(data)
        val key = SecretKeySpec(secret.substring(8, 24).toByteArray(), "AES")
        return if (mode.contains("gcm", ignoreCase = true)) {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, raw, 0, 12))
            String(c.doFinal(raw, 12, raw.size - 12))
        } else {
            val c = Cipher.getInstance("AES/ECB/PKCS5Padding")
            c.init(Cipher.DECRYPT_MODE, key)
            String(c.doFinal(raw))
        }
    }
}
