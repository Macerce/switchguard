package com.macerce.switchguard.data

import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.core.PrintJob
import com.macerce.switchguard.core.PrintState
import com.macerce.switchguard.core.PrintTracker
import com.macerce.switchguard.core.PrinterInfo
import com.macerce.switchguard.desktop.Log
import com.macerce.switchguard.desktop.i18n.Strings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * 3D yazıcıların baskı geçmişi (telefondaki PrintLog'un masaüstü karşılığı): her biten iş saklanır, baskı
 * bitince / başarısız olunca / duraklayınca bildirim gönderilir. Masaüstü: SharedPreferences yerine
 * `print_log.json`; [init] AppGraph'ta veri klasörü, metinler ve bildirim yoluyla bir kez çağrılır.
 * Genel API telefondakiyle aynı (bağlam parametreleri yok sayılır), böylece taşınan arayüz değişmeden derlenir.
 */
object PrintLog {
    private const val MAX = 300

    @Volatile private var file: Path? = null
    @Volatile private var strings: (() -> Strings)? = null
    @Volatile private var notifier: ((title: String, text: String) -> Unit)? = null
    private var jobsJson: String? = null
    private var activeJson: String = "{}"
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    fun init(dir: Path, strings: () -> Strings, notify: (title: String, text: String) -> Unit) = synchronized(this) {
        this.strings = strings
        this.notifier = notify
        if (file != null) return@synchronized
        val f = dir.resolve("print_log.json")
        file = f
        runCatching {
            if (Files.exists(f)) {
                val o = JSONObject(Files.readString(f, UTF_8))
                jobsJson = o.optString("jobs").ifEmpty { null }
                activeJson = o.optString("active", "{}").ifEmpty { "{}" }
            }
        }.onFailure { Log.w("PrintLog", "read failed", it) }
    }

    /** Telefondaki `init(context)` çağrısının karşılığı (LocalLan): masaüstünde AppGraph kurar, burada iş yok. */
    @Suppress("UNUSED_PARAMETER")
    fun init(context: Any?) = Unit

    private fun save() {
        val f = file ?: return
        runCatching {
            val tmp = f.resolveSibling("print_log.json.tmp")
            Files.writeString(tmp, JSONObject().put("jobs", jobsJson ?: "[]").put("active", activeJson).toString(), UTF_8)
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }.onFailure { Log.w("PrintLog", "write failed", it) }
    }

    @Suppress("UNUSED_PARAMETER")
    fun jobs(context: Any?, device: String? = null): List<PrintJob> = synchronized(this) {
        PrintJob.listFromJson(jobsJson).filter { device == null || it.device == device }.sortedByDescending { it.end }
    }

    /** Sürmekte olan iş (başlangıç zamanı için). */
    @Suppress("UNUSED_PARAMETER")
    fun active(context: Any?, device: String): PrintTracker.Active? = synchronized(this) {
        PrintTracker.Active.fromJson(runCatching { JSONObject(activeJson).optJSONObject(device) }.getOrNull())
    }

    fun clear(context: Any?, device: String) = synchronized(this) {
        jobsJson = PrintJob.listToJson(jobs(context).filter { it.device != device })
        save()
        _version.value++
    }

    /** Sürücüler her okumada çağırır (yazıcı görünmüyorsa [info] null). */
    fun observe(d: LocalDevice, info: PrinterInfo?) {
        if (file == null || info == null) return
        synchronized(this) {
            val active = runCatching { JSONObject(activeJson) }.getOrElse { JSONObject() }
            val prev = PrintTracker.Active.fromJson(active.optJSONObject(d.id))
            val step = PrintTracker.step(d.id, prev, info, System.currentTimeMillis())
            if (step.next == prev) return
            if (step.next == null) active.remove(d.id) else active.put(d.id, step.next.toJson())
            activeJson = active.toString()
            step.finished?.let { job -> jobsJson = PrintJob.listToJson((listOf(job) + jobs(null)).take(MAX)) }
            save()
            if (step.finished != null || (prev == null) != (step.next == null)) _version.value++
            step.notify?.let { notify(d, it, step.finished, info) }
        }
    }

    private fun notify(d: LocalDevice, state: PrintState, job: PrintJob?, info: PrinterInfo) {
        val s = strings?.invoke() ?: return
        runCatching {
            val file = job?.file ?: info.file ?: d.name
            val text = when (state) {
                PrintState.FINISHED -> s.format("print_notify_done", file, formatDuration(null, job?.seconds ?: 0))
                PrintState.FAILED -> s.format("print_notify_failed", file) + (info.error?.let { " · $it" } ?: "")
                PrintState.CANCELLED -> s.format("print_notify_cancelled", file)
                PrintState.PAUSED -> s.format("print_notify_paused", file) + (info.error?.let { " · $it" } ?: "")
                else -> return
            }
            notifier?.invoke(d.name, text)
        }.onFailure { Log.w("PrintLog", "notify failed", it) }
    }

    /** "2 sa 05 dk" / "12 dk". */
    @Suppress("UNUSED_PARAMETER")
    fun formatDuration(c: Any?, sec: Long): String {
        val s = strings?.invoke() ?: return "${(sec + 30) / 60} min"
        val m = (sec + 30) / 60
        return if (m >= 60) s.format("duration_hm", (m / 60).toInt(), (m % 60).toInt()) else s.format("duration_m", m.toInt())
    }
}
