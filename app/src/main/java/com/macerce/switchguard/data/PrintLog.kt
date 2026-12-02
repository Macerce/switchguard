package com.macerce.switchguard.data

import android.content.Context
import android.util.Log
import com.macerce.switchguard.R
import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.core.PrintJob
import com.macerce.switchguard.core.PrintState
import com.macerce.switchguard.core.PrintTracker
import com.macerce.switchguard.core.PrinterInfo
import com.macerce.switchguard.service.Notifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

/**
 * 3D yazıcıların baskı geçmişi ("çalışma zamanları"): her biten iş (dosya, başlangıç, bitiş, sonuç) saklanır, baskı
 * bitince / başarısız olunca / duraklayınca bildirim gönderilir. Kayıtlar ayrı bir tercih dosyasında, en çok [MAX] iş.
 */
object PrintLog {
    private const val PREFS = "print_log"
    private const val MAX = 300

    @Volatile private var app: Context? = null
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    fun init(context: Context) { if (app == null) app = context.applicationContext }

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun jobs(context: Context, device: String? = null): List<PrintJob> =
        PrintJob.listFromJson(prefs(context).getString("jobs", null)).filter { device == null || it.device == device }.sortedByDescending { it.end }

    /** Sürmekte olan iş (başlangıç zamanı için). */
    fun active(context: Context, device: String): PrintTracker.Active? =
        PrintTracker.Active.fromJson(runCatching { JSONObject(prefs(context).getString("active", "{}")!!).optJSONObject(device) }.getOrNull())

    fun clear(context: Context, device: String) = synchronized(this) {
        val p = prefs(context)
        p.edit().putString("jobs", PrintJob.listToJson(jobs(context).filter { it.device != device })).apply()
        _version.value++
    }

    /** Sürücüler her okumada çağırır (yazıcı görünmüyorsa [info] null). */
    fun observe(d: LocalDevice, info: PrinterInfo?) {
        val c = app ?: return
        if (info == null) return
        synchronized(this) {
            val p = prefs(c)
            val active = runCatching { JSONObject(p.getString("active", "{}")!!) }.getOrElse { JSONObject() }
            val prev = PrintTracker.Active.fromJson(active.optJSONObject(d.id))
            val step = PrintTracker.step(d.id, prev, info, System.currentTimeMillis())
            if (step.next == prev) return
            if (step.next == null) active.remove(d.id) else active.put(d.id, step.next.toJson())
            val e = p.edit().putString("active", active.toString())
            step.finished?.let { job ->
                val list = (listOf(job) + jobs(c)).take(MAX)
                e.putString("jobs", PrintJob.listToJson(list))
            }
            e.apply()
            if (step.finished != null || (prev == null) != (step.next == null)) _version.value++
            step.notify?.let { notify(c, d, it, step.finished, info) }
        }
    }

    private fun notify(c: Context, d: LocalDevice, state: PrintState, job: PrintJob?, info: PrinterInfo) {
        runCatching {
            val file = job?.file ?: info.file ?: d.name
            val text = when (state) {
                PrintState.FINISHED -> c.getString(R.string.print_notify_done, file, formatDuration(c, job?.seconds ?: 0))
                PrintState.FAILED -> c.getString(R.string.print_notify_failed, file) + (info.error?.let { " · $it" } ?: "")
                PrintState.CANCELLED -> c.getString(R.string.print_notify_cancelled, file)
                PrintState.PAUSED -> c.getString(R.string.print_notify_paused, file) + (info.error?.let { " · $it" } ?: "")
                else -> return
            }
            Notifier(c, Store.get(c)).notifyEvent(text, title = d.name, key = "print-${d.id}")
        }.onFailure { Log.w("PrintLog", "notify failed", it) }
    }

    /** "2 sa 05 dk" / "12 dk". */
    fun formatDuration(c: Context, sec: Long): String {
        val m = (sec + 30) / 60
        return if (m >= 60) c.getString(R.string.duration_hm, (m / 60).toInt(), (m % 60).toInt()) else c.getString(R.string.duration_m, m.toInt())
    }
}
