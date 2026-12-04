package com.macerce.switchguard.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shelly yerel WebSocket olayları, RPC kimlik doğrulama, i4 ve düğme tetikleyicisi. */
class ShellyButtonTest {

    @Test
    fun parsesButtonEvents() {
        val frame = """{"src":"shellyplusi4-a8032ab12345","dst":"switchguard-1","method":"NotifyEvent","params":{"ts":1700000000.1,
            "events":[{"component":"input:0","id":0,"event":"double_push","ts":1700000000.1},
                      {"component":"input:2","id":2,"event":"long_push","ts":1700000000.1},
                      {"component":"input:1","id":1,"event":"btn_down","ts":1700000000.1},
                      {"component":"sys","event":"scheduled_restart"}]}}"""
        val f = ShellyProtocol.parseWsFrame(frame)
        assertEquals(ShellyProtocol.WsFrame.Events(listOf(0 to ButtonPress.DOUBLE, 2 to ButtonPress.LONG)), f)
    }

    @Test
    fun recognisesStatusAuthAndOther() {
        assertEquals(ShellyProtocol.WsFrame.Status, ShellyProtocol.parseWsFrame("""{"method":"NotifyStatus","params":{"switch:0":{"output":true}}}"""))
        val auth = ShellyProtocol.parseWsFrame("""{"id":1,"error":{"code":401,"message":"{\"auth_type\": \"digest\", \"nonce\": 1625038776, \"nc\": 1, \"realm\": \"shellypro4pm-f008d1d8b8b8\", \"algorithm\": \"SHA-256\"}"}}""")
        assertTrue(auth is ShellyProtocol.WsFrame.AuthRequired)
        assertEquals(ShellyProtocol.WsFrame.Other, ShellyProtocol.parseWsFrame("""{"id":1,"result":{"id":"x"}}"""))
        assertEquals(ShellyProtocol.WsFrame.Other, ShellyProtocol.parseWsFrame("not json"))
    }

    @Test
    fun rpcAuthMatchesShellyFormula() {
        val challenge = """{"auth_type":"digest","nonce":1625038776,"nc":1,"realm":"shellypro4pm-f008d1d8b8b8","algorithm":"SHA-256"}"""
        val a = ShellyAuth.rpcAuth(ShellyAuth.Credentials("admin", "secret"), challenge, "abc")
        assertNotNull(a!!)
        fun h(x: String) = java.security.MessageDigest.getInstance("SHA-256").digest(x.toByteArray()).joinToString("") { "%02x".format(it) }
        val ha1 = h("admin:shellypro4pm-f008d1d8b8b8:secret")
        val ha2 = h("dummy_method:dummy_uri")
        assertEquals(h("$ha1:1625038776:1:abc:auth:$ha2"), a.getString("response"))
        assertEquals("admin", a.getString("username"))
        assertEquals(1625038776L, a.getLong("nonce"))
        val frame = JSONObject(ShellyProtocol.rpcFrame(2, "sg", "Shelly.GetDeviceInfo", a))
        assertEquals("sg", frame.getString("src"))
        assertTrue(frame.has("auth"))
    }

    @Test
    fun inputOnlyDeviceIsReadable() {
        val i4 = """{"input:0":{"id":0,"state":null},"input:1":{"id":1,"state":null},"sys":{}}"""
        assertEquals(2, ShellyProtocol.inputsOf(i4))
        assertEquals(LocalReading(emptyMap()), ShellyProtocol.parseStatus(2, i4, 0))
    }

    @Test
    fun shellyServiceAcceptsAnyName() {
        assertEquals("_shelly._tcp", ShellyProtocol.SHELLY_SERVICE)
    }

    @Test
    fun buttonRuleFiresOnMatchingInputAndPressWithoutThrottle() {
        val engine = AutomationEngine()
        val dbl = Automation("b1", "Çift", true, Trigger(TriggerKind.BUTTON_PRESS, "shelly-a1", channel = 1, minutes = ButtonPress.DOUBLE.ordinal), AutoAction(ActionKind.TURN_OFF, "lamp"))
        val single = Automation("b2", "Tek", true, Trigger(TriggerKind.BUTTON_PRESS, "shelly-a1", channel = 1, minutes = ButtonPress.SINGLE.ordinal), AutoAction(ActionKind.TOGGLE, "lamp"))
        val all = listOf(dbl, single)
        assertEquals(listOf(dbl), engine.onButton("shelly-a1", 1, ButtonPress.DOUBLE, emptyMap(), all, 1_000))
        assertEquals(emptyList<Automation>(), engine.onButton("shelly-a1", 0, ButtonPress.DOUBLE, emptyMap(), all, 2_000))
        assertEquals(emptyList<Automation>(), engine.onButton("shelly-b2", 1, ButtonPress.DOUBLE, emptyMap(), all, 3_000))
        // Art arda iki tek basış: ikisi de çalışır (10 sn sınırı düğmeye uygulanmaz).
        assertEquals(listOf(single), engine.onButton("shelly-a1", 1, ButtonPress.SINGLE, emptyMap(), all, 4_000))
        assertEquals(listOf(single), engine.onButton("shelly-a1", 1, ButtonPress.SINGLE, emptyMap(), all, 5_000))
    }

    @Test
    fun buttonTriggerSurvivesJson() {
        val t = Trigger(TriggerKind.BUTTON_PRESS, "shelly-a1", channel = 3, minutes = ButtonPress.LONG.ordinal)
        assertEquals(t, Automation.triggerFromJson(Automation.triggerToJson(t)))
    }
}
