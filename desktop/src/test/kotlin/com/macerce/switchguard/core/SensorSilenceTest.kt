package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.81.0: sensör sessizlik uyarısı (X süredir veri yok) ve SensorAlerts kaydı. */
class SensorSilenceTest {

    private fun dev(temp: Double, online: Boolean = true) =
        DeviceSnapshot("s1", "Salon", online, emptyMap(), sensors = mapOf(SensorKind.TEMPERATURE to temp, SensorKind.HUMIDITY to 50.0))

    private val rule = Automation("r1", "Sessiz", true, Trigger(TriggerKind.SENSOR_SILENT, "s1", minutes = 120), AutoAction(ActionKind.NOTIFY))
    private val h = 3_600_000L

    @Test
    fun firesOnceAfterSilenceAndRearmsWhenDataReturns() {
        val e = AutomationEngine()
        val t0 = 1_000_000_000L
        e.onStates(emptyMap(), mapOf("s1" to dev(21.0)), listOf(rule), t0)
        // Aynı değer gelmeye devam ediyor: 1 saatte henüz değil.
        assertTrue(e.onStates(mapOf("s1" to dev(21.0)), mapOf("s1" to dev(21.0)), listOf(rule), t0 + h).isEmpty())
        assertEquals(t0 + 2 * h, e.nextDueAt(mapOf("s1" to dev(21.0)), listOf(rule), now = t0 + h))
        // 2 saat dolunca bir kez.
        assertEquals(listOf("r1"), e.onTick(mapOf("s1" to dev(21.0)), listOf(rule), t0 + 2 * h).map { it.id })
        assertTrue(e.onTick(mapOf("s1" to dev(21.0)), listOf(rule), t0 + 3 * h).isEmpty())
        // Değer değişti: "yeniden veri geliyor" ve kural yeniden kurulur.
        e.onStates(mapOf("s1" to dev(21.0)), mapOf("s1" to dev(21.4)), listOf(rule), t0 + 4 * h)
        assertEquals(listOf("r1"), e.drainSilenceRecovered().map { it.id })
        assertTrue(e.drainSilenceRecovered().isEmpty())
        assertEquals(listOf("r1"), e.onTick(mapOf("s1" to dev(21.4)), listOf(rule), t0 + 6 * h).map { it.id })
    }

    @Test
    fun offlineDeviceDoesNotFireAndComingBackRestartsTheClock() {
        val e = AutomationEngine()
        val t0 = 2_000_000_000L
        e.onStates(emptyMap(), mapOf("s1" to dev(21.0)), listOf(rule), t0)
        e.onStates(mapOf("s1" to dev(21.0)), mapOf("s1" to dev(21.0, online = false)), listOf(rule), t0 + h)
        // Çevrimdışı: bağlantı uyarısı ayrı, sessizlik tetiklenmez.
        assertTrue(e.onTick(mapOf("s1" to dev(21.0, online = false)), listOf(rule), t0 + 3 * h).isEmpty())
        // Geri geldi: süre baştan.
        e.onStates(mapOf("s1" to dev(21.0, online = false)), mapOf("s1" to dev(21.0)), listOf(rule), t0 + 4 * h)
        assertTrue(e.onTick(mapOf("s1" to dev(21.0)), listOf(rule), t0 + 5 * h).isEmpty())
        assertEquals(listOf("r1"), e.onTick(mapOf("s1" to dev(21.0)), listOf(rule), t0 + 6 * h).map { it.id })
    }

    @Test
    fun sensorAlertsSilentRecordAndDefaults() {
        val a = SensorAlerts.silent("s1", "Salon", 1440, ActionKind.ALARM)!!
        assertEquals(SensorAlerts.silentId("s1"), a.id)
        assertEquals(TriggerKind.SENSOR_SILENT, a.trigger.kind)
        assertEquals(1440, SensorAlerts.minutesOf(listOf(a), a.id))
        assertEquals(null, SensorAlerts.silent("s1", "Salon", 60, null))
        // JSON gidiş-dönüş.
        assertEquals(a.trigger, Automation.triggerFromJson(Automation.triggerToJson(a.trigger)))
        assertEquals(120, SensorAlerts.defaultSilentMinutes(dev(20.0)))
        val door = DeviceSnapshot("k", "Kapı", true, emptyMap(), sensors = mapOf(SensorKind.DOOR to 0.0))
        assertEquals(1440, SensorAlerts.defaultSilentMinutes(door))
    }
}
