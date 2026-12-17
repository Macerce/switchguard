package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerWarningTest {
    private val spec = PowerWarningSpec("motor", true, 1500.0, 1, "isik", 1, 3 + 2, 7, 30, alarm = true, stopWhenNormal = true)

    @Test
    fun dongu_ve_iki_kural_kurulur() {
        val r = PowerWarning.build(spec, "x", "c", "on", "off")
        assertEquals(listOf(CycleStep(5, mapOf("isik/1" to true)), CycleStep(7, mapOf("isik/1" to false))), r.cycle.steps)
        assertEquals(30, r.cycle.repeat); assertEquals(CyclePreset.BLINK, r.cycle.preset); assertTrue(r.cycle.valid)
        val (warn, stop) = r.rules
        assertEquals(Trigger(TriggerKind.POWER_ABOVE, "motor", minutes = 1, watts = 1500.0), warn.trigger)
        assertEquals(AutoAction(ActionKind.START_CYCLE, r.cycle.id), warn.action)
        assertEquals(listOf(AutoAction(ActionKind.ALARM)), warn.extraActions)
        assertEquals(AutomationTab.AUTOMATIONS, AutomationTab.tabOf(warn))
        assertEquals(TriggerKind.POWER_BELOW, stop.trigger.kind); assertEquals(AutoAction(ActionKind.STOP_CYCLE, r.cycle.id), stop.action)
    }

    @Test
    fun alarmsiz_ve_durdurmasiz() {
        val r = PowerWarning.build(spec.copy(above = false, alarm = false, stopWhenNormal = false), "x", "c", "on", "off")
        assertEquals(1, r.rules.size)
        assertEquals(TriggerKind.POWER_BELOW, r.rules[0].trigger.kind)
        assertEquals(AutoAction(ActionKind.START_CYCLE, r.cycle.id), r.rules[0].action)
        // Sonsuz yanıp sönme ancak normale dönünce durdurma açıkken kabul edilir.
        assertFalse(spec.copy(repeat = 0, stopWhenNormal = false).valid)
        assertFalse(spec.copy(onSeconds = 2).valid)
    }
}
