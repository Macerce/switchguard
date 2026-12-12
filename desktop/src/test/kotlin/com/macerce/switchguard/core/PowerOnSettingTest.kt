package com.macerce.switchguard.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PowerOnSettingTest {

    @Test fun singleChannelStartup() {
        val p = JSONObject("""{"switch":"on","startup":"off"}""")
        assertEquals(mapOf(0 to PowerOn.OFF), PowerOnSetting.parseEwelink(p))
        assertEquals("""{"startup":"stay"}""", PowerOnSetting.ewelinkPatch(p, 0, PowerOn.STAY).toString())
    }

    @Test fun configureArrayKeepsOtherChannels() {
        val p = JSONObject("""{"configure":[{"startup":"off","outlet":0},{"startup":"on","outlet":1,"x":5}]}""")
        assertEquals(mapOf(0 to PowerOn.OFF, 1 to PowerOn.ON), PowerOnSetting.parseEwelink(p))
        val patch = PowerOnSetting.ewelinkPatch(p, 0, PowerOn.STAY)
        assertEquals(mapOf(0 to PowerOn.STAY, 1 to PowerOn.ON), PowerOnSetting.parseEwelink(patch))
        assertEquals(5, patch.getJSONArray("configure").getJSONObject(1).getInt("x"))
    }

    @Test fun unsupportedDeviceIsNull() {
        assertNull(PowerOnSetting.parseEwelink(JSONObject("""{"switch":"on"}""")))
        assertNull(PowerOnSetting.parseEwelink(JSONObject("""{"configure":[]}""")))
    }

    @Test fun tuyaKeepsDeviceSpelling() {
        assertEquals(PowerOn.STAY, PowerOnSetting.fromTuya("last"))
        assertEquals(PowerOn.ON, PowerOnSetting.fromTuya("1"))
        assertEquals("2", PowerOnSetting.toTuya(PowerOn.STAY, "0"))
        assertEquals("memory", PowerOnSetting.toTuya(PowerOn.STAY, "off"))
        assertEquals("power_on", PowerOnSetting.toTuya(PowerOn.ON, "power_off"))
    }
}
