package com.macerce.switchguard.data

import com.macerce.switchguard.core.AutomationTraces
import com.macerce.switchguard.core.TraceEntry
import com.macerce.switchguard.core.TraceStep
import com.macerce.switchguard.desktop.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Kural izleri ([AutomationTraces]): bellekte tutulur, arayüz [flow]'u izler. Diske seyrek yazılır (15 sn içindeki
 * değişiklikler tek yazımda; `traces.json`). Yedeğe girmez. Masaüstü: telefondaki SharedPreferences yerine dosya,
 * [init] AppGraph'ta veri klasörüyle bir kez çağrılır.
 */
object TraceLog {
    private const val SAVE_DELAY_MS = 15_000L

    private val state = MutableStateFlow<List<TraceEntry>>(emptyList())
    val flow: StateFlow<List<TraceEntry>> get() = state

    @Volatile private var file: Path? = null
    @Volatile private var scheduled = false
    private val writer = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "trace-write").apply { isDaemon = true } }

    fun init(dir: Path) {
        synchronized(this) {
            if (file != null) return
            val f = dir.resolve("traces.json")
            file = f
            state.value = runCatching { if (Files.exists(f)) AutomationTraces.fromJson(Files.readString(f, UTF_8)) else emptyList() }
                .getOrDefault(emptyList())
        }
    }

    /** Telefondaki imzalar (taşınan arayüz kodu için); bağlam yok sayılır. */
    fun init(context: Any?) = Unit
    fun clear(context: Any?, automationId: String) = clear(automationId)
    fun prune(context: Any?, ids: Set<String>) = prune(ids)

    @Synchronized
    fun record(e: TraceEntry) {
        state.value = AutomationTraces.add(state.value, e)
        saveSoon()
    }

    @Synchronized
    fun step(automationId: String, s: TraceStep) {
        state.value = AutomationTraces.step(state.value, automationId, s)
        saveSoon()
    }

    /** Silinen kuralların izlerini atar. */
    @Synchronized
    fun prune(ids: Set<String>) {
        val next = AutomationTraces.prune(state.value, ids)
        if (next.size != state.value.size) { state.value = next; saveSoon() }
    }

    @Synchronized
    fun clear(automationId: String) {
        state.value = state.value.filterNot { it.automationId == automationId }
        saveSoon()
    }

    /** İlk değişiklikten 15 sn sonra bir kez yazılır (sürekli değişiklik yazımı ertelemez). */
    private fun saveSoon() {
        if (scheduled) return
        scheduled = true
        writer.schedule({ scheduled = false; write() }, SAVE_DELAY_MS, TimeUnit.MILLISECONDS)
    }

    /** Hemen yazar (uygulama kapanırken). */
    fun flush() {
        scheduled = false
        write()
    }

    private fun write() {
        val f = file ?: return
        val json = synchronized(this) { AutomationTraces.toJson(state.value) }
        runCatching {
            val tmp = f.resolveSibling("traces.json.tmp")
            Files.writeString(tmp, json, UTF_8)
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING)
        }.onFailure { Log.w("TraceLog", "write failed", it) }
    }
}
