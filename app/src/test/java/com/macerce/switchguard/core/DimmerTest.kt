package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DimmerTest {
    @Test
    fun ewelinkD1() {
        val params = JSONObject("""{"switch":"on","brightness":37,"mode":0}""")
        assertEquals("brightness" to 37, Dimmer.ewelinkLevel(params))
        val cmd = Dimmer.ewelinkCommand(44, "brightness", 80)
        assertEquals(80, cmd.getInt("brightness"))
        assertEquals("on", cmd.getString("switch"))
        assertEquals(0, cmd.getInt("mode"))
        assertFalse(Dimmer.ewelinkCommand(1, "brightness", 80).has("mode"))
        assertEquals(10, Dimmer.ewelinkCommand(36, "bright", 3).getInt("bright"))
        assertNull(Dimmer.ewelinkLevel(JSONObject("""{"switch":"on"}""")))
        // Liste ve anlık ileti
        val body = """{"data":{"thingList":[{"itemData":{"deviceid":"d1","name":"Dimmer","online":true,"extra":{"uiid":44},"params":{"switch":"off","brightness":55}}}]}}"""
        val d = DeviceParser.parseThingList(body).single()
        assertEquals(55, d.brightness)
        assertEquals("brightness", d.levelKey)
        assertTrue(d.dimmable)
        val after = WsMessages.apply(d, WsEvent.Update("d1", online = null, switches = mapOf(0 to true), params = JSONObject("""{"switch":"on","brightness":70}""")))
        assertEquals(70, after.brightness)
        val back = DeviceParser.snapshotsFromJson(DeviceParser.snapshotsToJson(listOf(after))).single()
        assertEquals(70, back.brightness)
        assertEquals("brightness", back.levelKey)
        // Dimmer olmayan priz
        val plug = DeviceParser.parseThingList("""{"data":{"thingList":[{"itemData":{"deviceid":"p","name":"Priz","extra":{"uiid":1},"params":{"switch":"on"}}}]}}""").single()
        assertFalse(plug.dimmable)
    }

    @Test
    fun tuyaRangesFromSpecAndDefaults() {
        val spec = JSONObject().put("status", JSONArray().put(JSONObject().put("code", "bright_value_v2").put("values", """{"min":10,"max":1000,"scale":0,"step":1}"""))
            .put(JSONObject().put("code", "bright_value").put("values", """{"min":25,"max":255,"scale":0,"step":1}""")))
        val scales = TuyaParser.scales(spec)
        assertEquals(10 to 1000, Dimmer.tuyaRange("bright_value_v2", scales))
        assertEquals(25 to 255, Dimmer.tuyaRange("bright_value", emptyMap()))
        assertEquals(10 to 1000, Dimmer.tuyaRange("bright_value_1", emptyMap()))
        assertEquals(50, Dimmer.tuyaPct(500, 10 to 1000))
        assertEquals(100, Dimmer.tuyaPct(255, 25 to 255))
        assertEquals(1, Dimmer.tuyaPct(10, 10 to 1000))
        assertEquals(500, Dimmer.tuyaValue(50, 10 to 1000))
        assertEquals(25, Dimmer.tuyaValue(1, 25 to 255))
        assertEquals(1000, Dimmer.tuyaValue(100, 10 to 1000))
    }

    @Test
    fun tuyaDimmerSnapshot() {
        val device = JSONObject("""{"id":"t1","name":"Salon dimmer","isOnline":true}""")
        val status = JSONArray("""[{"code":"switch_led_1","value":true},{"code":"bright_value_1","value":250},{"code":"led_type_1","value":"led"}]""")
        val d = TuyaParser.snapshot(device, status, emptyMap())
        assertEquals(mapOf(0 to "switch_led_1"), d.switchCodes)
        assertEquals(mapOf(0 to true), d.switches)
        assertEquals(25, d.brightness)
        assertEquals("bright_value_1", d.levelKey)
        val after = TuyaParser.apply(d, mapOf("bright_value_1" to 1000), emptyMap())
        assertEquals(100, after.brightness)
        // Başka bir DP gelince parlaklık korunur
        assertEquals(100, TuyaParser.apply(after, mapOf("switch_led_1" to false), emptyMap()).brightness)
        // Dimmer olmayan priz
        val plug = TuyaParser.snapshot(JSONObject("""{"id":"p","name":"Priz","isOnline":true}"""), JSONArray("""[{"code":"switch_1","value":true}]"""), emptyMap())
        assertNull(plug.brightness)
    }

    @Test
    fun newlyAddedLanDeviceDoesNotRaiseFalseSwitchChange() {
        val d = LocalDevice("ha-light.bed_light", "Bed", brand = LocalDevice.BRAND_HA, extra = "light.bed_light")
        val added = d.snapshot(null, null)
        assertTrue(added.switches.isEmpty())
        val firstRead = d.snapshot(LocalReading(mapOf(0 to true)), added)
        assertEquals(mapOf(0 to true), firstRead.switches)
        val changes = ChangeDetector.detect(mapOf(d.id to added), mapOf(d.id to firstRead), setOf(d.id))
        assertTrue(changes.none { it is Change.Switch })
        // Sonra gerçek değişim yine algılanır.
        val off = d.snapshot(LocalReading(mapOf(0 to false)), firstRead)
        assertEquals(1, ChangeDetector.detect(mapOf(d.id to firstRead), mapOf(d.id to off), setOf(d.id)).count { it is Change.Switch })
    }

    @Test
    fun homeAssistantLight() {
        val on = HaProtocol.parseState("""{"entity_id":"light.bed_light","state":"on","attributes":{"friendly_name":"Bed Light","brightness":128,"supported_color_modes":["brightness"]}}""")!!
        assertEquals(50, on.brightness)
        assertTrue(on.dimmable)
        assertEquals(50, on.reading()!!.level)
        val off = HaProtocol.parseState("""{"entity_id":"light.bed_light","state":"off","attributes":{"brightness":null,"supported_color_modes":["brightness"]}}""")!!
        assertNull(off.brightness)
        assertTrue(off.dimmable)
        val onOff = HaProtocol.parseState("""{"entity_id":"light.x","state":"on","attributes":{"supported_color_modes":["onoff"]}}""")!!
        assertFalse(onOff.dimmable)
        // Kart: kapalıyken son bilinen seviye kalır, hiç bilinmiyorsa %100.
        val local = LocalDevice("ha-light.bed_light", "Bed", brand = LocalDevice.BRAND_HA, extra = "light.bed_light")
        val first = local.snapshot(off.reading(), null)
        assertEquals(100, first.brightness)
        val lit = local.snapshot(on.reading(), first)
        assertEquals(50, lit.brightness)
        assertEquals(50, local.snapshot(off.reading(), lit).brightness)
        val sw = LocalDevice("ha-switch.p", "P", brand = LocalDevice.BRAND_HA, extra = "switch.p")
        assertNull(sw.snapshot(LocalReading(mapOf(0 to true)), null).brightness)
    }
}
