package com.macerce.switchguard.core

/** Takip eden cihaz ne zaman kapanır. */
enum class FollowOff {
    /** Kaynak kapanınca (isteğe bağlı gecikmeyle). */
    WITH_SOURCE,
    /** Açıldıktan belirli süre sonra (kaynak açık kalsa da). */
    AFTER_ON,
    /** Hiç kapatma. */
    NEVER,
}

/**
 * "Bu cihaz açılınca şunu da aç, kapanınca onu da kapat" kuralının sade tanımı.
 * [offSeconds]: [FollowOff.WITH_SOURCE]'ta kapatma gecikmesi (0 = hemen), [FollowOff.AFTER_ON]'da açık kalma süresi.
 */
data class FollowSpec(
    val source: String,
    val sourceChannel: Int = 0,
    val target: String,
    val targetChannel: Int = 0,
    val turnOn: Boolean = true,
    val off: FollowOff = FollowOff.WITH_SOURCE,
    val offSeconds: Int = 0,
) {
    val valid get() = source.isNotEmpty() && target.isNotEmpty() && !(source == target && sourceChannel == targetChannel) &&
        (turnOn || off == FollowOff.WITH_SOURCE) && (off != FollowOff.AFTER_ON || offSeconds > 0)
}

/**
 * [FollowSpec] ile sıradan bir [Automation] arasında çeviri. Kural motoru değişmez: açılma ve kapanma iki tetikleyici,
 * hangisinin başlattığına göre "eğer" bloğu. Kural yeniden tetiklenince öncekini iptal eder ([RunMode.RESTART]):
 * kapatma gecikmesi sürerken kaynak yeniden açılırsa bekleyen kapatma düşer.
 */
object FollowRule {
    fun build(spec: FollowSpec, id: String, name: String, enabled: Boolean = true): Automation {
        val on = AutoAction(ActionKind.TURN_ON, spec.target, spec.targetChannel)
        val off = AutoAction(ActionKind.TURN_OFF, spec.target, spec.targetChannel)
        val delay = AutoAction(ActionKind.DELAY, seconds = spec.offSeconds)
        val onTrig = Trigger(TriggerKind.TURNED_ON, spec.source, spec.sourceChannel)
        val offTrig = Trigger(TriggerKind.TURNED_OFF, spec.source, spec.sourceChannel)
        fun offSteps() = if (spec.offSeconds > 0) listOf(delay, off) else listOf(off)
        val base = Automation(id, name, enabled, onTrig, on, mode = RunMode.RESTART)
        return when {
            spec.turnOn && spec.off == FollowOff.WITH_SOURCE -> base.copy(
                extraTriggers = listOf(offTrig),
                action = AutoAction(
                    ActionKind.IF,
                    cond = CondSet(listOf(Condition(ConditionKind.TRIGGERED_BY, "", channel = 0))),
                    then = listOf(on),
                    otherwise = offSteps(),
                ),
            )
            spec.turnOn && spec.off == FollowOff.AFTER_ON -> base.copy(extraActions = listOf(delay, off))
            spec.turnOn -> base
            else -> {
                val steps = offSteps()
                base.copy(trigger = offTrig, action = steps.first(), extraActions = steps.drop(1))
            }
        }
    }

    /** Kural bu ekranın kurduğu biçimdeyse tanımı; değilse (elle düzenlenmiş, koşul eklenmiş) null. */
    fun parse(a: Automation): FollowSpec? {
        if (a.conditions.isNotEmpty() || a.window != null || a.presence != null || a.delayMinutes > 0 || a.loopGuard > 0) return null
        val t = a.trigger
        if (t.kind != TriggerKind.TURNED_ON && t.kind != TriggerKind.TURNED_OFF) return null
        if (a.extraTriggers.size > 1) return null
        val steps = a.allActions
        fun device(x: AutoAction, kind: ActionKind) = x.kind == kind && x.waitMinutes == 0 && x.deviceId.isNotEmpty()
        fun offPart(list: List<AutoAction>): Pair<AutoAction, Int>? = when {
            list.size == 1 && device(list[0], ActionKind.TURN_OFF) -> list[0] to 0
            list.size == 2 && list[0].kind == ActionKind.DELAY && list[0].seconds > 0 && device(list[1], ActionKind.TURN_OFF) -> list[1] to list[0].seconds
            else -> null
        }
        fun spec(target: AutoAction, turnOn: Boolean, off: FollowOff, sec: Int) =
            FollowSpec(t.deviceId, t.channel, target.deviceId, target.channel, turnOn, off, sec).takeIf { it.valid }

        if (a.extraTriggers.size == 1) {
            val o = a.extraTriggers[0]
            if (t.kind != TriggerKind.TURNED_ON || o.kind != TriggerKind.TURNED_OFF || o.deviceId != t.deviceId || o.channel != t.channel) return null
            val x = steps.singleOrNull() ?: return null
            val c = x.cond?.items?.singleOrNull()
            if (x.kind != ActionKind.IF || c == null || c.kind != ConditionKind.TRIGGERED_BY || c.channel != 0 || c.negate) return null
            val on = x.then.singleOrNull()?.takeIf { device(it, ActionKind.TURN_ON) } ?: return null
            val (off, sec) = offPart(x.otherwise) ?: return null
            if (off.deviceId != on.deviceId || off.channel != on.channel) return null
            return spec(on, true, FollowOff.WITH_SOURCE, sec)
        }
        if (t.kind == TriggerKind.TURNED_OFF) {
            val (off, sec) = offPart(steps) ?: return null
            return spec(off, false, FollowOff.WITH_SOURCE, sec)
        }
        val on = steps.first().takeIf { device(it, ActionKind.TURN_ON) } ?: return null
        if (steps.size == 1) return spec(on, true, FollowOff.NEVER, 0)
        val (off, sec) = offPart(steps.drop(1)) ?: return null
        if (sec == 0 || off.deviceId != on.deviceId || off.channel != on.channel) return null
        return spec(on, true, FollowOff.AFTER_ON, sec)
    }
}
