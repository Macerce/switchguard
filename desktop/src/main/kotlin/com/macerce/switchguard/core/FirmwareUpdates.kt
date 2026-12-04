package com.macerce.switchguard.core

import java.util.concurrent.ConcurrentHashMap

/**
 * Yazılım güncellemesi yapan cihazlar. Güncellemede cihaz yeniden başlar ve bir-iki dakika çevrimdışı görünür: bu
 * sürede gelen "çevrimdışı" olayı alarm çaldırmaz, en çok [WINDOW_MS] bekletilir; cihaz bu sürede dönerse hiç olay
 * yazılmaz, dönmezse olay yine verilir. Şimdilik Shelly Gen2+ (yerel WebSocket "ota_begin" / "ota_progress") bildirir.
 */
object FirmwareUpdates {
    const val WINDOW_MS = 10 * 60_000L

    private val until = ConcurrentHashMap<String, Long>()

    fun mark(deviceId: String, now: Long = System.currentTimeMillis()) { until[deviceId] = now + WINDOW_MS }

    /** Güncelleme süresinin bittiği an; güncellemede değilse null. */
    fun updatingUntil(deviceId: String, now: Long = System.currentTimeMillis()): Long? {
        val u = until[deviceId] ?: return null
        if (u <= now) { until.remove(deviceId, u); return null }
        return u
    }

    fun clear() = until.clear()
}
