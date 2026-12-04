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

    @Test
    fun channelViewCarriesOneChannelAndSendsArray() {
        val spm = DeviceSnapshot("ab4", "4 Röle", true, mapOf(0 to true, 1 to false, 2 to false, 3 to false), uiid = 130,
            channelPower = mapOf(0 to 750.0, 1 to 0.0))
        val v = spm.channelView(0, "Havuz motoru 1")
        assertEquals(mapOf(0 to true), v.switches)
        assertEquals(750.0, v.power!!, 0.0)
        assertEquals(false, v.isMultiChannel)
        assertEquals(true, v.usesSwitchArray)
        assertEquals(false, DeviceLayout(split = setOf("ab4")).isLarge(v))
        assertEquals(setOf("ab4"), DeviceLayout.fromJson(DeviceLayout(split = setOf("ab4")).toJson()).split)
    }
}
