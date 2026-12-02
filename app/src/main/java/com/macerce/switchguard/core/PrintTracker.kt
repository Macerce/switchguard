package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject

/** Biten bir baskı işi ("çalışma zamanları" listesi). [printSec]: işin başından sonuna geçen süre. */
data class PrintJob(
    val device: String,
    val file: String?,
    val start: Long,
    val end: Long,
    val result: PrintState,
) {
    val seconds: Long get() = ((end - start) / 1000).coerceAtLeast(0)

    fun toJson(): JSONObject = JSONObject().put("d", device).put("f", file ?: JSONObject.NULL).put("s", start).put("e", end).put("r", result.name)

    companion object {
        fun fromJson(o: JSONObject): PrintJob? = runCatching {
            PrintJob(o.getString("d"), o.optString("f").takeIf { !o.isNull("f") && it.isNotEmpty() }, o.getLong("s"), o.getLong("e"), PrintState.valueOf(o.getString("r")))
        }.getOrNull()

        fun listToJson(list: List<PrintJob>): String = JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()
        fun listFromJson(json: String?): List<PrintJob> {
            val arr = runCatching { JSONArray(json ?: "") }.getOrNull() ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::fromJson) }
        }
    }
}

/** Yazıcı başına toplamlar. */
data class PrintStats(val jobs: Int, val finished: Int, val totalSec: Long, val longestSec: Long)

/**
 * Baskı işlerini durum geçişlerinden çıkarır: iş başlayınca [Active] açılır, iş bitince (tamamlandı / başarısız /
 * iptal) [PrintJob] üretilir ve bildirim için sonucu döner. Yazıcı görünmüyorsa (null) iş açık kalır.
 */
object PrintTracker {
    data class Active(val file: String?, val start: Long, val state: PrintState) {
        fun toJson(): JSONObject = JSONObject().put("f", file ?: JSONObject.NULL).put("s", start).put("st", state.name)

        companion object {
            fun fromJson(o: JSONObject?): Active? = o?.let {
                runCatching { Active(it.optString("f").takeIf { f -> !it.isNull("f") && f.isNotEmpty() }, it.getLong("s"), PrintState.valueOf(it.getString("st"))) }.getOrNull()
            }
        }
    }

    /** [notify]: bildirilecek geçiş (FINISHED, FAILED, CANCELLED, PAUSED); yoksa null. */
    data class Step(val next: Active?, val finished: PrintJob?, val notify: PrintState?)

    fun step(device: String, prev: Active?, info: PrinterInfo?, now: Long): Step {
        if (info == null) return Step(prev, null, null)
        if (info.state.active) {
            if (prev == null) {
                val start = now - (info.elapsedSec ?: 0L).coerceAtLeast(0) * 1000
                return Step(Active(info.file, start, info.state), null, null)
            }
            val paused = info.state == PrintState.PAUSED && prev.state != PrintState.PAUSED
            return Step(prev.copy(state = info.state, file = info.file ?: prev.file), null, if (paused) PrintState.PAUSED else null)
        }
        if (prev == null) return Step(null, null, null)
        val result = when (info.state) {
            PrintState.FINISHED, PrintState.FAILED, PrintState.CANCELLED -> info.state
            else -> if ((info.progress ?: 0.0) >= 99.0) PrintState.FINISHED else PrintState.CANCELLED
        }
        return Step(null, PrintJob(device, prev.file ?: info.file, prev.start, now, result), result)
    }

    fun stats(jobs: List<PrintJob>): PrintStats =
        PrintStats(jobs.size, jobs.count { it.result == PrintState.FINISHED }, jobs.sumOf { it.seconds }, jobs.maxOfOrNull { it.seconds } ?: 0)
}
