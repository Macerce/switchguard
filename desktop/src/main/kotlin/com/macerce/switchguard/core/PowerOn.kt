package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject

/** Elektrik kesilip gelince rölenin alacağı durum (cihazın kendi ayarı; telefon kapalıyken de geçerli). */
enum class PowerOn { ON, OFF, STAY }

/**
 * Cihazdaki "elektrik gelince" ayarını okur/yazar. Saf; ağ işi çağıranda.
 *
 * eWeLink: tek kanallılarda `"startup":"on|off|stay"`, kanal dizili (`switches`) cihazlarda
 * `"configure":[{"startup":"off","outlet":0},…]`. Tuya: `relay_status` (cihaz geneli; değerler
 * `power_off/power_on/last`, bazı modellerde `0/1/2` ya da `memory`).
 * Ayarı bildirmeyen cihazda null döner: arayüz bölümü hiç göstermez.
 */
object PowerOnSetting {

    const val TUYA_CODE = "relay_status"

    /** Kanal → ayar. eWeLink ham parametrelerinden. */
    fun parseEwelink(params: JSONObject): Map<Int, PowerOn>? {
        params.optJSONArray("configure")?.let { arr ->
            val out = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val v = fromEwelink(o.optString("startup")) ?: return@mapNotNull null
                o.optInt("outlet", 0) to v
            }.toMap()
            if (out.isNotEmpty()) return out.toSortedMap()
        }
        return fromEwelink(params.optString("startup"))?.let { mapOf(0 to it) }
    }

    /**
     * [channel] kanalını [value] yapan yazılacak parametre. Kanal dizisi olan cihazda dizinin tamamı yazılır
     * (diğer kanallar ve tanınmayan alanlar korunur); güncel parametrelerle çağrılmalı.
     */
    fun ewelinkPatch(params: JSONObject, channel: Int, value: PowerOn): JSONObject {
        val arr = params.optJSONArray("configure")
        if (arr == null || arr.length() == 0) return JSONObject().put("startup", toEwelink(value))
        val out = JSONArray()
        var found = false
        for (i in 0 until arr.length()) {
            val o = JSONObject(arr.optJSONObject(i)?.toString() ?: continue)
            if (o.optInt("outlet", 0) == channel) {
                o.put("startup", toEwelink(value))
                found = true
            }
            out.put(o)
        }
        if (!found) out.put(JSONObject().put("startup", toEwelink(value)).put("outlet", channel))
        return JSONObject().put("configure", out)
    }

    fun fromEwelink(s: String): PowerOn? = when (s) {
        "on" -> PowerOn.ON
        "off" -> PowerOn.OFF
        "stay" -> PowerOn.STAY
        else -> null
    }

    fun toEwelink(v: PowerOn) = when (v) {
        PowerOn.ON -> "on"
        PowerOn.OFF -> "off"
        PowerOn.STAY -> "stay"
    }

    /** Tuya durum değeri (kod → değer haritasından `relay_status`). */
    fun fromTuya(raw: Any?): PowerOn? = when (raw?.toString()?.lowercase()) {
        "power_on", "on", "1" -> PowerOn.ON
        "power_off", "off", "0" -> PowerOn.OFF
        "last", "memory", "2" -> PowerOn.STAY
        else -> null
    }

    /** Cihazın kullandığı yazımla ([current]: şu anki ham değer) Tuya değeri. */
    fun toTuya(v: PowerOn, current: Any?): String {
        val c = current?.toString()?.lowercase().orEmpty()
        return when {
            c in setOf("0", "1", "2") -> when (v) { PowerOn.OFF -> "0"; PowerOn.ON -> "1"; PowerOn.STAY -> "2" }
            c in setOf("on", "off", "memory") -> when (v) { PowerOn.OFF -> "off"; PowerOn.ON -> "on"; PowerOn.STAY -> "memory" }
            else -> when (v) { PowerOn.OFF -> "power_off"; PowerOn.ON -> "power_on"; PowerOn.STAY -> "last" }
        }
    }
}
