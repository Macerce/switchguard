package com.macerce.switchguard.core

import org.json.JSONObject

/**
 * Cihaz kartındaki geri sayım: bir cihazı kendiliğinden açacak/kapatacak en yakın iş (bekleyen kural adımı,
 * "şu kadar dakikadır açık" kuralı, süren döngünün sonraki adımı). Saf: veriler dışarıdan verilir.
 * Yalnız cihazın şu anki durumunu gerçekten değiştirecek işler sayılır (zaten kapalı cihaza "kapanacak" denmez).
 */
object PendingChanges {
    /** [at] anında [channel] kanalı [on] olacak; [source] = kuralın ya da döngünün adı. */
    data class Change(val at: Long, val channel: Int, val on: Boolean, val source: String)

    /** Cihaz kimliği → en yakın değişiklik. */
    fun compute(
        automations: List<Automation>,
        engineState: String?,
        scriptRuns: List<ScriptRunner.Run>,
        cycles: List<Cycle>,
        cycleRuns: Map<String, CycleRun>,
        groups: List<DeviceGroup>,
        devices: Map<String, DeviceSnapshot>,
        now: Long,
    ): Map<String, Change> {
        val best = mutableMapOf<String, Change>()
        val byId = automations.associateBy { it.id }
        val groupById = groups.associateBy { it.deviceId }

        fun offer(deviceId: String, channel: Int, on: Boolean?, at: Long, source: String) {
            if (at <= now) return
            val g = groupById[deviceId]
            if (g != null) {
                g.members.forEach { offer(it.deviceId, it.channel, on, at, source) }
                return
            }
            val d = devices[deviceId] ?: return
            val current = d.switches[channel] ?: return
            val target = on ?: !current
            if (target == current) return
            val old = best[deviceId]
            if (old == null || at < old.at) best[deviceId] = Change(at, channel, target, source)
        }

        /** Akış adımına kadarki cihaz eylemleri [at] anında uygulanır. */
        fun offerSteps(steps: List<AutoAction>, at: Long, source: String) {
            for (x in steps) {
                if (x.kind.isFlow || x.waitMinutes > 0) break
                when (x.kind) {
                    ActionKind.TURN_ON -> offer(x.deviceId, x.channel, true, at, source)
                    ActionKind.TURN_OFF -> offer(x.deviceId, x.channel, false, at, source)
                    ActionKind.TOGGLE -> offer(x.deviceId, x.channel, null, at, source)
                    else -> Unit
                }
            }
        }

        fun rule(id: String): Automation? = byId[id] ?: Automation.baseId(id).let { b -> byId[b] ?: automations.firstOrNull { Automation.baseId(it.id) == b } }

        // Kural adımlarında süren bekleme ("5 dk bekle, sonra kapat").
        for (run in scriptRuns) {
            if (run.queued || run.resumeAt <= now || run.waitingForCondition || run.frames.isEmpty()) continue
            val a = rule(run.automationId) ?: continue
            if (!a.enabled) continue
            val top = run.frames.size - 1
            val f = run.frames[top]
            val list = ScriptRunner.listAt(a, run.frames, top) ?: continue
            val step = list.getOrNull(f.index) ?: continue
            // Bekleme adımındaysa ondan sonrakiler; eski biçimde adımın kendi ön beklemesi ise adımın kendisi.
            val next = if (step.kind == ActionKind.DELAY) list.drop(f.index + 1) else list.drop(f.index).let { l -> listOf(l.first().copy(waitMinutes = 0)) + l.drop(1) }
            offerSteps(next, run.resumeAt, a.name)
        }

        val state = engineState?.let { runCatching { JSONObject(it) }.getOrNull() }
        // Eski biçim gecikmeli eylem (kuralın "şu kadar sonra" süresi).
        state?.optJSONArray("pending")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val a = rule(p.optString("id")) ?: continue
                if (a.enabled) offerSteps(a.allActions, p.optLong("due"), a.name)
            }
        }
        // "Şu kadar dakikadır açık/kapalı kalınca" kuralları: durum değiştiği an + süre.
        val since = state?.optJSONObject("since")
        val fired = state?.optJSONArray("durFired")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() }.orEmpty()
        if (since != null) {
            for (a in automations) {
                val t = a.trigger
                if (!a.enabled || !t.kind.usesMinutes || t.minutes <= 0) continue
                val key = "${t.deviceId}/${t.channel}"
                if ("$key#${a.id}" in fired || !since.has(key)) continue
                val on = devices[t.deviceId]?.switches?.get(t.channel) ?: continue
                if (on != (t.kind == TriggerKind.STAYED_ON)) continue
                val at = since.optLong(key) + t.minutes * 60_000L + a.delayMinutes * 60_000L
                if (a.window != null && !a.window.contains(at)) continue
                offerSteps(a.allActions, at, a.name)
            }
        }
        // Süren döngülerin sonraki adımı ya da bitişi.
        val cycleById = cycles.associateBy { it.id }
        for ((id, run) in cycleRuns) {
            val c = cycleById[id] ?: continue
            if (c.steps.isEmpty()) continue
            val windowEnd = run.windowEnd.takeIf { it > 0 && it < run.stepEndsAt }
            val last = c.repeat > 0 && run.round >= c.repeat - 1 && run.step >= c.steps.size - 1
            val at = windowEnd ?: run.stepEndsAt
            if (last || windowEnd != null) {
                for (t in c.targets) {
                    val on = when (c.end) {
                        CycleEnd.OFF -> false
                        CycleEnd.ON -> true
                        CycleEnd.RESTORE -> run.before[t.key] ?: continue
                        CycleEnd.KEEP -> continue
                    }
                    offer(t.deviceId, t.channel, on, at, c.name)
                }
            } else {
                val states = c.steps[(run.step + 1) % c.steps.size].states
                for (t in c.targets) states[t.key]?.let { offer(t.deviceId, t.channel, it, at, c.name) }
            }
        }
        return best
    }
}
