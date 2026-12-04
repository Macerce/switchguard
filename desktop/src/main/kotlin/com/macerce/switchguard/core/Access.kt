package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/** Kapı/geçiş türü. Hepsi mevcut rölelerle sürülür (marka fark etmez). */
enum class AccessKind {
    /** Elektrikli kilit / kapı otomatiği: "Aç" kısa bir darbe verir. */
    DOOR_LOCK,
    /** Garaj kapısı: tek düğmeli kumanda (darbe aç/kapa) ya da ayrı aç/kapat röleleri. */
    GARAGE_DOOR,
    /** Bahçe/site kapısı, otopark bariyeri. */
    GATE,
    /** Otomatik panjur / perde / kepenk: yukarı ve aşağı iki röle, süreyle konum tahmini. */
    SHUTTER,
}

/** Bir rölenin kanalı. */
data class RelayRef(val deviceId: String, val channel: Int = 0) {
    fun toJson(): JSONObject = JSONObject().put("d", deviceId).put("c", channel)
    companion object {
        fun fromJson(o: JSONObject?): RelayRef? = o?.optString("d")?.takeIf { it.isNotEmpty() }?.let { RelayRef(it, o.optInt("c")) }
    }
}

/**
 * Bir kapı, kilit, garaj kapısı ya da panjur. [open]: kilitte/tek düğmeli kumandada tek röle; panjurda yukarı rölesi.
 * [close]: panjurda aşağı rölesi; garajda ayrı kapat rölesi (yoksa [open] darbe ile hem açar hem kapatır).
 * [pulseSec]: röle açılıp bu kadar sonra kapanır (0 = cihaz kendisi kapatır, ör. eWeLink "inching").
 * [travelSec]: panjurun tam açılma/kapanma süresi; konum buna göre tahmin edilir. [sensor]: kapı/kontak sensörü.
 */
data class AccessDevice(
    val id: String,
    val name: String,
    val kind: AccessKind,
    val open: RelayRef?,
    val close: RelayRef? = null,
    val pulseSec: Float = 1f,
    val travelSec: Int = 25,
    val sensor: String? = null,
    /** Açmadan önce onay iste (kilit ve garajda varsayılan açık). */
    val confirm: Boolean = kind != AccessKind.SHUTTER,
) {
    val deviceId: String get() = PREFIX + id
    val relays: List<RelayRef> get() = listOfNotNull(open, close)

    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("kind", kind.name)
        .put("open", open?.toJson()).put("close", close?.toJson()).put("pulse", pulseSec.toDouble())
        .put("travel", travelSec).put("sensor", sensor ?: "").put("confirm", confirm)

    companion object {
        const val PREFIX = "acc:"
        fun isAccess(id: String) = id.startsWith(PREFIX)

        fun fromJson(o: JSONObject): AccessDevice {
            val kind = runCatching { AccessKind.valueOf(o.optString("kind")) }.getOrDefault(AccessKind.DOOR_LOCK)
            return AccessDevice(
                o.getString("id"), o.optString("name"), kind, RelayRef.fromJson(o.optJSONObject("open")), RelayRef.fromJson(o.optJSONObject("close")),
                o.optDouble("pulse", 1.0).toFloat().coerceIn(0f, 30f), o.optInt("travel", 25).coerceIn(3, 300),
                o.optString("sensor").ifEmpty { null }, o.optBoolean("confirm", kind != AccessKind.SHUTTER),
            )
        }

        fun listToJson(list: List<AccessDevice>) = JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()
        fun listFromJson(json: String?): List<AccessDevice> {
            if (json.isNullOrEmpty()) return emptyList()
            return runCatching {
                val a = JSONArray(json)
                (0 until a.length()).mapNotNull { runCatching { fromJson(a.getJSONObject(it)) }.getOrNull() }
            }.getOrDefault(emptyList())
        }
    }
}

/** Kapının görünen durumu. */
enum class AccessState { OPEN, CLOSED, MOVING, UNKNOWN, OFFLINE }

object AccessLogic {
    /** Sensör (kontak: etkin = açık) varsa ondan; yoksa bilinmiyor. Röle çevrimdışıysa çevrimdışı. */
    fun state(a: AccessDevice, devices: Map<String, DeviceSnapshot>, moving: Boolean): AccessState {
        if (a.relays.any { devices[it.deviceId]?.online == false }) return AccessState.OFFLINE
        if (moving) return AccessState.MOVING
        val s = a.sensor?.let { devices[it] } ?: return AccessState.UNKNOWN
        return when (s.sensorActive(SensorKind.DOOR)) {
            true -> AccessState.OPEN
            false -> AccessState.CLOSED
            null -> AccessState.UNKNOWN
        }
    }

    /**
     * Panjur hareket planı: hangi röle kaç saniye çalışacak. [from]/[to] konum (0 kapalı, 100 açık).
     * Uçlara (0/100) giderken süre %10 uzatılır ki tahmin kaysa da tam açılsın/kapansın.
     */
    data class Move(val up: Boolean, val seconds: Float)

    fun plan(from: Int, to: Int, travelSec: Int): Move? {
        if (from == to) return null
        val up = to > from
        var sec = abs(to - from) / 100f * travelSec
        if (to == 0 || to == 100) sec += travelSec * 0.1f
        return Move(up, sec)
    }

    /** Hareket [elapsedMs] sonra durdurulursa yeni konum. */
    fun positionAfter(from: Int, up: Boolean, elapsedMs: Long, travelSec: Int): Int {
        val delta = (elapsedMs / 1000f / travelSec * 100f).roundToInt()
        return (if (up) from + delta else from - delta).coerceIn(0, 100)
    }
}
