package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Test

class EnergyCounterTest {
    private val min = 60_000L

    @Test
    fun pumpRunTotalsExactlyTheCounter() {
        // Gerçek kayıt (1 Ara 18:42–18:52 pompa): 18:46:18'de 105, 18:56:18'de 160 (0,001 kWh).
        val t0 = 1_000_000_000L
        val readings = listOf(CounterReading(t0 + 10 * min, 0.160), CounterReading(t0, 0.105))
        val s = EnergyCounter.samples(readings)
        assertEquals(0.265, EnergyMath.kwh(s, t0 - 60 * min, t0 + 60 * min), 1e-9)
        // Yarısı aralığın içinde: ilk bildirim [t0-10dk, t0) aralığına yayılır.
        assertEquals(0.105 / 2, EnergyMath.kwh(s, t0 - 5 * min, t0), 1e-9)
    }

    @Test
    fun longIdleGapDoesNotSpreadOverHours() {
        val t0 = 1_000_000_000L
        val s = EnergyCounter.samples(listOf(CounterReading(t0, 0.1), CounterReading(t0 + 6 * 60 * min, 0.2)))
        // İkinci bildirim 6 saat sonra: yalnız son 10 dakikaya yayılır.
        assertEquals(0.0, EnergyMath.kwh(s, t0 + min, t0 + 6 * 60 * min - 10 * min), 1e-9)
        assertEquals(0.3, EnergyMath.kwh(s, t0 - 60 * min, t0 + 7 * 60 * min), 1e-9)
    }

    @Test
    fun scaleDefaultsToThousandths() {
        assertEquals(0.16, EnergyCounter.kwh(160.0, null), 1e-12)
        assertEquals(1.6, EnergyCounter.kwh(160.0, 2), 1e-12)
    }
}
