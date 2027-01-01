package com.macerce.switchguard.core

/**
 * Kural provası: kaydetmeden önce seçilen bir anda kuralın ne yapacağını gösterir; hiçbir komut gönderilmez.
 * Koşullar o anki cihaz durumlarıyla değerlendirilir, eylemler zaman çizelgesine dizilir ("EĞER" dalı da o anki
 * durumlarla seçilir) ve aynı cihaz/kanala ters komut veren diğer kurallar olası çakışma olarak listelenir.
 */
object RuleRehearsal {
    /**
     * Çizelgedeki adım. [at]: çalışacağı an; [uncertain]: önceki bir "şu olana kadar bekle" yüzünden zamanı kesin değil.
     */
    data class Step(val at: Long, val action: AutoAction, val uncertain: Boolean = false)

    /** Aynı cihaz/kanala ters komut veren başka bir kural. */
    data class Conflict(val rule: Automation, val deviceId: String, val channel: Int, val on: Boolean)

    data class Result(val verdict: Verdict, val steps: List<Step>, val conflicts: List<Conflict>) {
        /** Kural bu anda çalışır mı (saat aralığı, koşullar, evde/dışarıda). */
        val runs: Boolean get() = verdict.ok
    }

    /** Çizelgenin en çok adım sayısı (tekrar bloklarında sonsuz liste olmasın). */
    const val MAX_STEPS = 50

    /**
     * [rule]'u [at] anında, [triggerIndex]. tetikleyiciyle tetiklenmiş say. [devices]: cihazların şu anki durumu;
     * [others]: çakışma için bakılacak diğer kurallar.
     */
    fun run(
        rule: Automation,
        devices: Map<String, DeviceSnapshot>,
        at: Long,
        others: List<Automation> = emptyList(),
        away: Boolean? = null,
        dark: Boolean? = null,
        triggerIndex: Int = 0,
    ): Result {
        val ctx = CondCtx(now = at, away = away, dark = dark, triggerIndex = triggerIndex)
        val verdict = rule.verdict(devices, ctx)
        val steps = mutableListOf<Step>()
        var t = at + rule.delayMinutes * 60_000L
        var uncertain = false
        var stopped = false

        fun walk(list: List<AutoAction>) {
            for (a in list) {
                if (stopped || steps.size >= MAX_STEPS) return
                t += a.waitMinutes * 60_000L
                when (a.kind) {
                    ActionKind.DELAY -> t += a.seconds * 1000L
                    ActionKind.WAIT_UNTIL -> {
                        // Koşul şimdiden sağlanıyorsa beklemez; yoksa sonrası kesin değil.
                        val met = a.cond?.let { c -> c.combine(c.each(devices, ctx.copy(now = t))) } ?: true
                        if (!met) uncertain = true
                        steps += Step(t, a, uncertain)
                    }
                    ActionKind.IF -> {
                        val ok = a.cond?.let { c -> c.combine(c.each(devices, ctx.copy(now = t))) } ?: true
                        walk(if (ok) a.then else a.otherwise)
                    }
                    ActionKind.REPEAT -> {
                        steps += Step(t, a, uncertain)
                        walk(a.then)
                    }
                    ActionKind.STOP -> {
                        steps += Step(t, a, uncertain)
                        stopped = true
                    }
                    else -> steps += Step(t, a, uncertain)
                }
            }
        }
        walk(rule.allActions)

        val baseId = Automation.ruleKey(rule.id)
        val mine = steps.mapNotNull { s -> switchTarget(s.action)?.let { (d, ch, on) -> Triple(d, ch, on) } }.toSet()
        val conflicts = mutableListOf<Conflict>()
        for (o in others) {
            if (!o.enabled || Automation.ruleKey(o.id) == baseId) continue
            for (x in o.flatActions) {
                val (d, ch, on) = switchTarget(x) ?: continue
                if (mine.any { it.first == d && it.second == ch && it.third != on }) {
                    conflicts += Conflict(o, d, ch, on)
                    break
                }
            }
        }
        return Result(verdict, steps, conflicts)
    }

    /** Aç/kapa adımının hedefi (cihaz, kanal, açık mı); başka tür adımda null. */
    private fun switchTarget(a: AutoAction): Triple<String, Int, Boolean>? = when (a.kind) {
        ActionKind.TURN_ON -> Triple(a.deviceId, a.channel, true)
        ActionKind.TURN_OFF -> Triple(a.deviceId, a.channel, false)
        else -> null
    }
}
