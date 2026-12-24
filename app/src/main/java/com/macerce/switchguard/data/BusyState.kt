package com.macerce.switchguard.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.macerce.switchguard.R
import com.macerce.switchguard.core.BusyGuard
import com.macerce.switchguard.core.DeviceSnapshot

/** [BusyGuard]'ın uygulamadaki verisi: süren döngü ve kurallar, cihaz başına iki ayar. */
object BusyState {
    /** İzleme kapalıyken döngü ve kurallar yürümez: kalmış kayıtlar sayılmaz. */
    fun work(context: Context): Map<String, List<BusyGuard.Work>> {
        val store = Store.get(context)
        if (!store.monitoringEnabled) return emptyMap()
        val scripts = RuntimeState.get(context).scriptRuns
        val runs = store.cycleRuns
        if (runs.isEmpty() && scripts.isEmpty()) return emptyMap()
        val rules = if (scripts.isEmpty()) emptyList() else store.engineAutomations()
        return BusyGuard.running(store.cycles, runs, rules, scripts, store.scenes, store.groups)
    }

    /** Elle aç/kapa sorulacaksa süren işlerin adları (bkz. [BusyGuard.ask]). */
    fun ask(context: Context, deviceId: String, channel: Int?, on: Boolean): List<String> {
        val work = work(context)
        if (work.isEmpty()) return emptyList()
        val store = Store.get(context)
        return BusyGuard.ask(deviceId, channel, on, work, store.busyAskOff, store.bulkKeep, store.groups, store.snapshots.associateBy { it.id })
    }

    /** Aç/kapa düğmesinin göndereceği durum; gruplarda korunan üyeler hesaba katılır (bkz. [BusyGuard.groupTarget]). */
    fun target(context: Context, deviceId: String, wanted: Boolean): Boolean {
        val store = Store.get(context)
        if (wanted || store.bulkKeep.isEmpty()) return wanted
        val group = store.groups.firstOrNull { it.deviceId == deviceId } ?: return wanted
        return BusyGuard.groupTarget(group, wanted, work(context), store.bulkKeep, store.snapshots.associateBy { it.id })
    }

    /** Toplu işlemin hedeflerini ayırır: dokunulacaklar ve süren işi olduğu için olduğu gibi bırakılanlar. */
    fun split(
        context: Context, targets: List<Pair<DeviceSnapshot, Int>>, source: String? = null, before: Long = Long.MAX_VALUE,
    ): Pair<List<Pair<DeviceSnapshot, Int>>, List<BusyGuard.Kept>> {
        val keep = Store.get(context).bulkKeep
        if (keep.isEmpty()) return targets to emptyList()
        val work = work(context)
        val kept = targets.mapNotNull { (d, ch) -> BusyGuard.kept(d.id, ch, work, keep, source, before)?.let { BusyGuard.Kept(d, ch, it) } }
        val skip = kept.map { it.device.id to it.channel }.toSet()
        return targets.filterNot { (d, ch) -> (d.id to ch) in skip } to kept
    }

    fun text(context: Context, k: BusyGuard.Kept): String {
        val name = if (k.device.isMultiChannel) EventLog.strings(context).labels.channel(k.device.name, k.channel + 1) else k.device.name
        return context.getString(R.string.busy_kept, name, k.work.name)
    }

    /** Dokunulmayan cihazlar geçmişe yazılır; [toast]: kullanıcı işlemi ekrandan yaptıysa kısa bilgi de çıkar. */
    fun note(context: Context, kept: List<BusyGuard.Kept>, toast: Boolean) {
        if (kept.isEmpty()) return
        val log = EventLog.get(context)
        kept.forEach { log.add(it.device.id, it.device.name, EventKind.AUTOMATION, text(context, it), "") }
        if (toast) Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, kept.joinToString("\n") { text(context, it) }, Toast.LENGTH_LONG).show()
        }
    }
}
