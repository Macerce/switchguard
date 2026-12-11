package com.macerce.switchguard.core

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePowerTest {
    private val powOn = DeviceSnapshot("pow", "POWR316", online = true, switches = mapOf(0 to true), power = 6.0)
    private val powOff = DeviceSnapshot("off", "Pompa", online = true, switches = mapOf(0 to false), power = 0.0)
    private val tuya = DeviceSnapshot("tuya", "Priz", online = true, switches = mapOf(0 to true), power = 50.0, cloud = Cloud.TUYA)
    private val byId = listOf(powOn, powOff, tuya).associateBy { it.id }

    private fun rule(trigger: Trigger, conditions: List<Condition> = emptyList(), enabled: Boolean = true) =
        Automation("r", "Kural", enabled, trigger, AutoAction(ActionKind.ALARM), conditions = conditions)

    @Test fun powerTriggerOnEwelinkDeviceIsKeptLive() {
        val ids = LivePower.watched(listOf(rule(Trigger(TriggerKind.POWER_BELOW, "pow", watts = 5.0))), byId).map { it.id }
        assertEquals(listOf("pow"), ids)
    }

    @Test fun offDevicesTuyaAndDisabledRulesAreNot() {
        val rules = listOf(
            rule(Trigger(TriggerKind.POWER_ABOVE, "off", watts = 5.0)),
            rule(Trigger(TriggerKind.POWER_ABOVE, "tuya", watts = 5.0)),
            rule(Trigger(TriggerKind.POWER_ABOVE, "pow", watts = 5.0), enabled = false),
        )
        assertTrue(LivePower.watched(rules, byId).isEmpty())
    }

    @Test fun powerConditionAndWidgetCount() {
        val r = rule(Trigger(TriggerKind.TURNED_ON, "off"), listOf(Condition(ConditionKind.POWER_ABOVE, "pow", value = 100.0)))
        assertEquals(listOf("pow"), LivePower.watched(listOf(r), byId).map { it.id })
        assertEquals(listOf("pow"), LivePower.watched(emptyList(), byId, shown = setOf("pow", "off", "tuya")).map { it.id })
    }

    @Test fun freshness() {
        assertTrue(LivePower.isFresh(tuya))
        val d = powOn.copy(id = "fresh-test")
        assertFalse(LivePower.isFresh(d, 1_000_000))
        LivePower.seen(d.id, 1_000_000)
        assertTrue(LivePower.isFresh(d, 1_000_000 + LivePower.FRESH_MS - 1))
        assertFalse(LivePower.isFresh(d, 1_000_000 + LivePower.FRESH_MS))
    }

    @Test fun pickerDaysToLocalRange() {
        val ist = TimeZone.getTimeZone("Europe/Istanbul")
        val utc = TimeZone.getTimeZone("UTC")
        fun utcDay(y: Int, m: Int, d: Int) = Calendar.getInstance(utc).apply { clear(); set(y, m - 1, d) }.timeInMillis
        fun local(y: Int, m: Int, d: Int) = Calendar.getInstance(ist).apply { clear(); set(y, m - 1, d) }.timeInMillis
        assertEquals(local(2026, 12, 1) to local(2026, 12, 12), EnergyRange.fromPicker(utcDay(2026, 12, 1), utcDay(2026, 12, 11), ist))
        assertEquals(local(2026, 12, 5) to local(2026, 12, 6), EnergyRange.fromPicker(utcDay(2026, 12, 5), utcDay(2026, 12, 5), ist))
        assertEquals(utcDay(2026, 12, 11), EnergyRange.toPickerDay(local(2026, 12, 11) + 23 * 3_600_000L, ist))
    }

    @Test fun customRangeSummary() {
        val utc = TimeZone.getTimeZone("UTC")
        val day = 86_400_000L
        val from = 20 * day
        val samples = listOf(PowerSample(from, 100.0), PowerSample(from + day, 100.0), PowerSample(from + 2 * day, 100.0))
        val r = EnergyReport.summarizeRange(from, from + 3 * day, samples, now = from + 10 * day, zone = utc, maxGapMs = day)
        assertEquals(EnergyPeriod.MONTH, r.period)
        assertEquals(3, r.buckets.size)
        assertEquals(7.2, r.kwh, 1e-9)
        val one = EnergyReport.summarizeRange(from, from + day, samples, now = from + 10 * day, zone = utc, maxGapMs = day)
        assertEquals(EnergyPeriod.DAY, one.period)
        assertEquals(24, one.buckets.size)
    }
}
