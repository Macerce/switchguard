package com.macerce.switchguard.data

import com.macerce.switchguard.core.BusyGuard
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.desktop.i18n.Strings
import com.macerce.switchguard.ui.PhoneShim

/**
 * [BusyGuard]'ın uygulamadaki verisi: süren döngü ve kurallar, cihaz başına iki ayar. Telefondaki `data/BusyState.kt`;
 * masaüstünde [Store] ve [RuntimeState] dışarıdan verilir (motor, testler), arayüz `context` alan biçimleri kullanır.
 */
class BusyState(private val store: Store, private val runtime: RuntimeState) {
    /** İzleme kapalıyken döngü ve kurallar yürümez: kalmış kayıtlar sayılmaz. */
    fun work(): Map<String, List<BusyGuard.Work>> {
        if (!store.monitoringEnabled) return emptyMap()
        val scripts = runtime.scriptRuns
        val runs = store.cycleRuns
        if (runs.isEmpty() && scripts.isEmpty()) return emptyMap()
        val rules = if (scripts.isEmpty()) emptyList() else store.engineAutomations()
        return BusyGuard.running(store.cycles, runs, rules, scripts, store.scenes, store.groups)
    }

    /** Elle aç/kapa sorulacaksa süren işlerin adları (bkz. [BusyGuard.ask]). */
    fun ask(deviceId: String, channel: Int?, on: Boolean): List<String> {
        val work = work()
        if (work.isEmpty()) return emptyList()
        return BusyGuard.ask(deviceId, channel, on, work, store.busyAskOff, store.bulkKeep, store.groups, store.snapshots.associateBy { it.id })
    }

    /** Aç/kapa düğmesinin göndereceği durum; gruplarda korunan üyeler hesaba katılır (bkz. [BusyGuard.groupTarget]). */
    fun target(deviceId: String, wanted: Boolean): Boolean {
        if (wanted || store.bulkKeep.isEmpty()) return wanted
        val group = store.groups.firstOrNull { it.deviceId == deviceId } ?: return wanted
        return BusyGuard.groupTarget(group, wanted, work(), store.bulkKeep, store.snapshots.associateBy { it.id })
    }

    /** Toplu işlemin hedeflerini ayırır: dokunulacaklar ve süren işi olduğu için olduğu gibi bırakılanlar. */
    fun split(
        targets: List<Pair<DeviceSnapshot, Int>>, source: String? = null, before: Long = Long.MAX_VALUE,
    ): Pair<List<Pair<DeviceSnapshot, Int>>, List<BusyGuard.Kept>> {
        val keep = store.bulkKeep
        if (keep.isEmpty()) return targets to emptyList()
        val work = work()
        val kept = targets.mapNotNull { (d, ch) -> BusyGuard.kept(d.id, ch, work, keep, source, before)?.let { BusyGuard.Kept(d, ch, it) } }
        val skip = kept.map { it.device.id to it.channel }.toSet()
        return targets.filterNot { (d, ch) -> (d.id to ch) in skip } to kept
    }

    companion object {
        private val ui get() = PhoneShim.graph.let { BusyState(it.store, it.runtime) }

        @Suppress("UNUSED_PARAMETER")
        fun ask(context: Any?, deviceId: String, channel: Int?, on: Boolean): List<String> = ui.ask(deviceId, channel, on)

        @Suppress("UNUSED_PARAMETER")
        fun target(context: Any?, deviceId: String, wanted: Boolean): Boolean = ui.target(deviceId, wanted)

        fun text(strings: Strings, k: BusyGuard.Kept): String {
            val name = if (k.device.isMultiChannel) strings.eventStrings().labels.channel(k.device.name, k.channel + 1) else k.device.name
            return strings.format("busy_kept", name, k.work.name)
        }
    }
}
