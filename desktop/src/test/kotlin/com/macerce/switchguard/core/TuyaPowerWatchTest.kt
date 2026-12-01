package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TuyaPowerWatchTest {
    private val pump = DeviceSnapshot("p", "Pompa", online = true, switches = mapOf(0 to true), cloud = Cloud.TUYA, power = 1800.0)
    private val idle = pump.copy(id = "i", power = 0.0)
    private val m = "202612"

    private fun watch(): Pair<TuyaPowerWatch, () -> String?> {
        var stored: String? = null
        return TuyaPowerWatch({ stored }, { stored = it }) to { stored }
    }

    @Test
    fun liveMessageFeedMeansNoPolling() {
        val (w, _) = watch()
        val p = w.plan(listOf(pump, idle), 0, appInFront = true, feedLive = true, month = m)
        assertTrue(p.ids.isEmpty())
        assertNull(p.nextInMs)
    }

    @Test
    fun appInFrontPollsOnPlugsEveryThirtySeconds() {
        val (w, _) = watch()
        val p = w.plan(listOf(pump, idle, pump.copy(id = "off", switches = mapOf(0 to false))), 0, appInFront = true, feedLive = false, month = m)
        assertEquals(setOf("p", "i"), p.ids.toSet())
        assertEquals(30_000L, p.nextInMs)
        val early = w.plan(listOf(pump), 10_000, appInFront = true, feedLive = false, month = m)
        assertTrue(early.ids.isEmpty())
        assertEquals(20_000L, early.nextInMs)
        assertEquals(listOf("p"), w.plan(listOf(pump), 30_000, appInFront = true, feedLive = false, month = m).ids)
    }

    @Test
    fun runCapAppliesInFrontToo() {
        val (w, _) = watch()
        w.plan(listOf(pump), 0, appInFront = true, feedLive = false, month = m)
        // Sürekli açık bir cihaz pencere açık kaldıkça sonsuza dek sorgulanmaz.
        assertTrue(w.plan(listOf(pump), TuyaPowerWatch.RUN_CAP_MS, appInFront = true, feedLive = false, month = m).ids.isEmpty())
    }

    @Test
    fun backgroundPollsOnlyDrawingPlugsAndStopsAfterCap() {
        val (w, _) = watch()
        assertEquals(listOf("p"), w.plan(listOf(pump, idle), 0, appInFront = false, feedLive = false, month = m).ids)
        assertTrue(w.plan(listOf(pump), TuyaPowerWatch.RUN_CAP_MS, appInFront = false, feedLive = false, month = m).ids.isEmpty())
        // Pompa durdu, sonra yeniden çalıştı: süre baştan.
        w.plan(listOf(pump.copy(power = 0.0)), TuyaPowerWatch.RUN_CAP_MS + 60_000, appInFront = false, feedLive = false, month = m)
        assertEquals(listOf("p"), w.plan(listOf(pump), TuyaPowerWatch.RUN_CAP_MS + 120_000, appInFront = false, feedLive = false, month = m).ids)
    }

    @Test
    fun monthlyBudgetStopsPollingAndResetsNextMonth() {
        val (w, stored) = watch()
        repeat(TuyaPowerWatch.MONTHLY_BUDGET) { w.spent(m) }
        assertEquals("$m:${TuyaPowerWatch.MONTHLY_BUDGET}", stored())
        assertTrue(w.plan(listOf(pump), 0, appInFront = true, feedLive = false, month = m).ids.isEmpty())
        assertEquals(listOf("p"), w.plan(listOf(pump), 0, appInFront = true, feedLive = false, month = "202701").ids)
    }

    @Test
    fun nothingToWatchMeansNoTimer() {
        val (w, _) = watch()
        val p = w.plan(listOf(idle), 0, appInFront = false, feedLive = false, month = m)
        assertTrue(p.ids.isEmpty())
        assertNull(p.nextInMs)
    }
}
