package com.macerce.switchguard.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EwelinkCounterTest {
    private val h = 3_600_000L

    @Test
    fun sameMonthDifferenceIsSpreadOverTheGap() {
        val r = EwelinkCounter.readings(EwelinkCounter.Mark(0, 330, 5), EwelinkCounter.Mark(h, 339, 5))
        assertEquals(6, r.size)
        assertEquals(0.09, r.sumOf { it.kwh }, 1e-9)
        assertEquals(h, r.last().time)
        // Rapor hesabı: dilimler toplamı sayaç farkına eşit.
        assertEquals(0.09, EnergyMath.kwh(EnergyCounter.samples(r), 0, h), 1e-9)
    }

    @Test
    fun monthRolloverOrResetCountsNewValue() {
        assertEquals(0.05, EwelinkCounter.readings(EwelinkCounter.Mark(0, 900, 5), EwelinkCounter.Mark(h, 5, 6)).sumOf { it.kwh }, 1e-9)
        assertEquals(0.02, EwelinkCounter.readings(EwelinkCounter.Mark(0, 900, 5), EwelinkCounter.Mark(h, 2, 5)).sumOf { it.kwh }, 1e-9)
    }

    @Test
    fun firstReadingAndNoChangeWriteNothing() {
        assertTrue(EwelinkCounter.readings(null, EwelinkCounter.Mark(h, 339, 5)).isEmpty())
        assertTrue(EwelinkCounter.readings(EwelinkCounter.Mark(0, 339, 5), EwelinkCounter.Mark(h, 339, 5)).isEmpty())
    }

    @Test
    fun parsesNumberOrTextAndRoundTrips() {
        assertEquals(339L, EwelinkCounter.raw(JSONObject("""{"monthKwh":339}""")))
        assertEquals(12L, EwelinkCounter.raw(JSONObject("""{"monthKwh":"12"}""")))
        assertEquals(null, EwelinkCounter.raw(JSONObject("""{"power":5}""")))
        val marks = mapOf("a" to EwelinkCounter.Mark(1, 2, 3))
        assertEquals(marks, EwelinkCounter.fromJson(EwelinkCounter.toJson(marks)))
    }
}
