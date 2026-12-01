package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkPinTest {
    @Test
    fun emptyNetworkIsSearchedEverywhere() {
        assertTrue(NetworkPin.allows(null, "Club_Shark"))
        assertTrue(NetworkPin.allows("  ", "Club_Shark"))
        assertTrue(NetworkPin.allows(null, null))
    }

    @Test
    fun matchingIgnoresCaseSpacesAndQuotes() {
        assertTrue(NetworkPin.allows("Shark_iot", "Shark_iot"))
        assertTrue(NetworkPin.allows(" shark_IOT ", "\"Shark_iot\""))
        assertFalse(NetworkPin.allows("Shark_iot", "Club_Shark"))
        assertFalse(NetworkPin.allows("Shark_iot", "Xiaomi_A56F"))
    }

    @Test
    fun unknownCurrentNetworkStillSearches() {
        // Ethernet ya da konum izni yokken ad okunamaz: cihaz yanlışlıkla devre dışı kalmasın.
        assertTrue(NetworkPin.allows("Shark_iot", null))
        assertTrue(NetworkPin.allows("Shark_iot", ""))
    }

    @Test
    fun hostValidation() {
        listOf("", "192.168.10.158", "10.0.0.1", "priz.local", "my-plug", "192.168.1.5:8081", "fe80::1%wlan0", "[fe80::1]").forEach {
            assertTrue(it, NetworkPin.isValidHost(it))
        }
        listOf("192.168.1.256", "192.168.1", "1.2.3.4.5", "a b", "-bad.local", "192.168.1.5:0", "192.168.1.5:99999", ":80", "x..y").forEach {
            assertFalse(it, NetworkPin.isValidHost(it))
        }
    }

    @Test
    fun cleaning() {
        assertNull(NetworkPin.cleanNetwork("   "))
        assertEquals("Shark_iot", NetworkPin.cleanNetwork(" \"Shark_iot\" "))
        assertEquals(32, NetworkPin.cleanNetwork("x".repeat(40))!!.length)
        assertNull(NetworkPin.cleanIp(" "))
    }

    @Test
    fun mapRoundTripDropsEmpty() {
        val map = mapOf("a" to NetworkPin("Shark_iot", "192.168.10.158"), "b" to NetworkPin("Club_Shark", null), "c" to NetworkPin())
        val back = NetworkPin.mapFromJson(NetworkPin.mapToJson(map))
        assertEquals(map - "c", back)
        assertEquals(emptyMap<String, NetworkPin>(), NetworkPin.mapFromJson("bozuk"))
    }

    @Test
    fun localDeviceKeepsNetworkAndHaIsAlwaysSearchable() {
        val d = LocalDevice("t1", "Priz", ssid = "Shark_iot", ip = "192.168.10.20", brand = LocalDevice.BRAND_TASMOTA, network = "Shark_iot")
        val back = LocalDevice.listFromJson(LocalDevice.listToJson(listOf(d))).single()
        assertEquals(d, back)
        assertFalse(back.searchable("Club_Shark"))
        assertTrue(back.searchable("Shark_iot"))
        // Eski kayıt (network yok): her ağda.
        val old = LocalDevice.listFromJson("""[{"id":"x","name":"n","ssid":"Shark_iot","brand":"tasmota"}]""").single()
        assertNull(old.network)
        assertTrue(old.searchable("Club_Shark"))
        val ha = LocalDevice("ha:switch.p", "P", brand = LocalDevice.BRAND_HA, network = "Shark_iot")
        assertTrue(ha.searchable("Club_Shark"))
    }
}
