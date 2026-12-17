package com.macerce.switchguard.core

/**
 * "Güç anormal → alarm + uyarı ışığı": bir cihazın gücü eşiği aşınca (ya da altına inince) alarm çalar ve bir ışık
 * aç/kapa döngüsüyle yanıp söner; isteğe bağlı ikinci kural güç normale dönünce döngüyü durdurur. Kurulunca sıradan
 * bir döngü ve kurallardır: süreler Döngüler'den, eşik Kurallar'dan sonradan değiştirilir. Saf.
 */
data class PowerWarningSpec(
    val source: String,
    /** true: eşiğin üstüne çıkınca; false: altına inince. */
    val above: Boolean,
    val watts: Double,
    /** Kısa sıçramalar sayılmasın: güç en az bu kadar dakika öyle kalmalı (0 = hemen). */
    val holdMinutes: Int,
    val light: String,
    val lightChannel: Int,
    val onSeconds: Int,
    val offSeconds: Int,
    /** Kaç kez yanıp sönsün; 0 = durdurulana kadar. */
    val repeat: Int,
    val alarm: Boolean,
    val stopWhenNormal: Boolean,
) {
    val valid get() = source.isNotEmpty() && light.isNotEmpty() && watts > 0 &&
        onSeconds >= Cycle.MIN_STEP_SECONDS && offSeconds >= Cycle.MIN_STEP_SECONDS && (repeat > 0 || stopWhenNormal)
}

object PowerWarning {
    class Result(val cycle: Cycle, val rules: List<Automation>)

    fun build(spec: PowerWarningSpec, id: String, cycleName: String, ruleName: String, stopName: String): Result {
        val target = CycleTarget(spec.light, spec.lightChannel)
        val (steps, _, _) = CycleEngine.Presets.blink(listOf(target), spec.onSeconds, spec.offSeconds, spec.repeat)
        val cycle = Cycle(
            id = "pw-$id", name = cycleName, targets = listOf(target), steps = steps, repeat = spec.repeat,
            end = CycleEnd.OFF, preset = CyclePreset.BLINK,
        )
        val start = AutoAction(ActionKind.START_CYCLE, cycle.id)
        val warn = Automation(
            id = "pw-$id-on", name = ruleName, enabled = true,
            trigger = Trigger(if (spec.above) TriggerKind.POWER_ABOVE else TriggerKind.POWER_BELOW, spec.source, minutes = spec.holdMinutes, watts = spec.watts),
            // Döngü ilk eylem: kural Otomasyon sekmesinde durur ve orada bütün adımlarıyla düzenlenir; alarm hemen ardından.
            action = start,
            extraActions = if (spec.alarm) listOf(AutoAction(ActionKind.ALARM)) else emptyList(),
        )
        val stop = Automation(
            id = "pw-$id-off", name = stopName, enabled = true,
            trigger = Trigger(if (spec.above) TriggerKind.POWER_BELOW else TriggerKind.POWER_ABOVE, spec.source, watts = spec.watts),
            action = AutoAction(ActionKind.STOP_CYCLE, cycle.id),
        )
        return Result(cycle, if (spec.stopWhenNormal) listOf(warn, stop) else listOf(warn))
    }
}
