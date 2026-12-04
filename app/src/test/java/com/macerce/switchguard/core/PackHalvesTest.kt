package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Test

/** Küçük harf = yarım kart, büyük harf = geniş kart. */
class PackHalvesTest {
    private fun pack(s: String) = DeviceLayout.packHalves(s.toList()) { it.isUpperCase() }.joinToString("")

    @Test
    fun alreadyPairedStaysTheSame() {
        assertEquals("abCd", pack("abCd"))
        assertEquals("ABa", pack("ABa"))
        assertEquals("", pack(""))
    }

    @Test
    fun wideCardWaitsUntilOpenRowIsFilled() {
        assertEquals("adC", pack("aCd"))
        assertEquals("acDb", pack("aDcb"))
        assertEquals("acBDe", pack("aBDce"))
    }

    @Test
    fun loneHalfWithoutPartnerKeepsOrder() {
        assertEquals("aBC", pack("aBC"))
    }
}
