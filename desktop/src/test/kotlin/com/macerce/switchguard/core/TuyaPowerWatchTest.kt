package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TuyaPowerWatchTest {
    private val pump = DeviceSnapshot("p", "Pompa", online = true, switches = mapOf(0 to true), cloud = Cloud.TUYA, power = 1800.0)
    private val idle = pump.copy(id = "i", power = 0.0)

    @Test
    fun appInFrontPollsEveryOnPlugEveryThreeSeconds() {
        val w = TuyaPowerWatch()
        val p = w.plan(listOf(pump, idle, pump.copy(id = "off", switches = mapOf(0 to false))), 0, appInFront = true)
        assertEquals(listOf("p", "i"), p.ids)
        assertEquals(3_000L, p.nextInMs)
        val early = w.plan(listOf(pump), 1_000, appInFront = true)
        assertTrue(early.ids.isEmpty())
        assertEquals(2_000L, early.nextInMs)
        assertEquals(listOf("p"), w.plan(listOf(pump), 3_000, appInFront = true).ids)
    }

    @Test
    fun backgroundPollsOnlyDrawingPlugsAndStopsAfterCap() {
        val w = TuyaPowerWatch()
        assertEquals(listOf("p"), w.plan(listOf(pump, idle), 0, appInFront = false).ids)
        assertTrue(w.plan(listOf(pump), TuyaPowerWatch.RUN_CAP_MS, appInFront = false).ids.isEmpty())
        // Pompa durdu, sonra yeniden çalıştı: süre baştan.
        w.plan(listOf(pump.copy(power = 0.0)), TuyaPowerWatch.RUN_CAP_MS + 10_000, appInFront = false)
        assertEquals(listOf("p"), w.plan(listOf(pump), TuyaPowerWatch.RUN_CAP_MS + 20_000, appInFront = false).ids)
    }

    @Test
    fun nothingToWatchMeansNoTimer() {
        val p = TuyaPowerWatch().plan(listOf(idle), 0, appInFront = false)
        assertTrue(p.ids.isEmpty())
        assertNull(p.nextInMs)
    }
}
