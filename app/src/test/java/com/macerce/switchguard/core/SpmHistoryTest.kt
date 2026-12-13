package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpmHistoryTest {
    private fun hex(vararg days: String) = (days.toList() + List(SpmHistory.DAYS - days.size) { "0000" }).joinToString("")

    @Test
    fun parsesLikeEwelink() {
        val d = SpmHistory.parse(hex("0105", "0a50", "0000"))!!
        assertEquals(1.05, d[0], 1e-9)
        assertEquals(10.50, d[1], 1e-9)
        assertEquals(0.0, d[2], 1e-9)
        assertNull(SpmHistory.parse("0105"))
    }

    @Test
    fun firstSyncBackfillsWholeDaysAndToday() {
        val now = SpmHistory.dayStart(System.currentTimeMillis(), 0) + 6 * 3_600_000L
        val days = SpmHistory.parse(hex("0030", "0240"))!!
        val r = SpmHistory.readings(days, now, emptyMap(), null)
        assertEquals(2.70, r.readings.sumOf { it.kwh }, 1e-9)
        val yStart = SpmHistory.dayStart(now, 1)
        assertTrue(r.readings.all { it.time >= yStart && it.time <= now })
        assertEquals(2.40, EnergyMath.kwh(EnergyCounter.samples(r.readings), yStart, SpmHistory.dayStart(now, 0)), 1e-6)
    }

    @Test
    fun laterSyncAddsOnlyTheIncreaseAfterLastSync() {
        val today = SpmHistory.dayStart(System.currentTimeMillis(), 0)
        val first = SpmHistory.readings(SpmHistory.parse(hex("0030"))!!, today + 3_600_000L, emptyMap(), null)
        val second = SpmHistory.readings(SpmHistory.parse(hex("0050"))!!, today + 2 * 3_600_000L, first.recorded, today + 3_600_000L)
        assertEquals(0.20, second.readings.sumOf { it.kwh }, 1e-9)
        assertTrue(second.readings.all { it.time >= today + 3_600_000L })
        // Değişiklik yoksa yazılmaz.
        assertTrue(SpmHistory.readings(SpmHistory.parse(hex("0050"))!!, today + 3 * 3_600_000L, second.recorded, today + 2 * 3_600_000L).readings.isEmpty())
    }

    /** İnceleme 13 Ara, bulgu 6: 00.05'teki ilk eşitlemede bugünün enerjisi düne taşmaz. */
    @Test
    fun firstSyncJustAfterMidnightStaysInToday() {
        val midnight = SpmHistory.dayStart(System.currentTimeMillis(), 0)
        val now = midnight + 5 * 60_000L
        val r = SpmHistory.readings(SpmHistory.parse(hex("0005"))!!, now, emptyMap(), null)
        val samples = EnergyCounter.samples(r.readings)
        assertEquals(0.0, EnergyMath.kwh(samples, midnight - 3_600_000L, midnight), 1e-9)
        assertEquals(0.05, EnergyMath.kwh(samples, midnight, now), 1e-9)
    }

    /** Aralıktan önceki kayıt dahil edilince iki günün toplamı birleşik rapora eşit. */
    @Test
    fun previousReadingBoundsFirstSlice() {
        val m = 60_000L
        val midnight = 24 * 60 * m
        val data = listOf(CounterReading(midnight - m, 0.01), CounterReading(midnight + m, 0.02))
        fun energy(from: Long, to: Long): Double {
            val prev = data.lastOrNull { it.time < from }
            val inRange = data.filter { it.time >= from && it.time < to + EnergyCounter.WINDOW_MS }
            return EnergyMath.kwh(EnergyCounter.samples(listOfNotNull(prev) + inRange), from, to)
        }
        assertEquals(energy(0, 2 * midnight), energy(0, midnight) + energy(midnight, 2 * midnight), 1e-9)
        assertEquals(0.03, energy(0, 2 * midnight), 1e-9)
    }
}
