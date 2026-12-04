package com.macerce.switchguard.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.66.0: HA düğme olayları, güncellemede çevrimdışı bekletme, Tuya güvenlik sensörleri/faz/device22, eğilim, geçmiş koşulu, erişim yolu. */
class Research266Test {

    private fun dev(id: String = "d1", sensors: Map<SensorKind, Double> = emptyMap(), cloud: Cloud = Cloud.EWELINK, online: Boolean = true) =
        DeviceSnapshot(id, id, online, emptyMap(), cloud = cloud, sensors = sensors)

    @Test
    fun haEventTypesMapToPresses() {
        assertEquals(ButtonPress.SINGLE, HaProtocol.buttonPress("single_press"))
        assertEquals(ButtonPress.DOUBLE, HaProtocol.buttonPress("double_press"))
        assertEquals(ButtonPress.TRIPLE, HaProtocol.buttonPress("triple_press"))
        assertEquals(ButtonPress.LONG, HaProtocol.buttonPress("long_press"))
        // Hue: bir basışta initial_press + short_release gelir; yalnız biri sayılır.
        assertNull(HaProtocol.buttonPress("initial_press"))
        assertEquals(ButtonPress.SINGLE, HaProtocol.buttonPress("short_release"))
        assertNull(HaProtocol.buttonPress("long_release"))
        assertNull(HaProtocol.buttonPress("repeat"))
        assertEquals(ButtonPress.SINGLE, HaProtocol.buttonPress("ring"))
    }

    @Test
    fun haEventStateChangeIsPressOnlyWhenNew() {
        fun msg(old: String?, new: String) = HaProtocol.parseWs(
            """{"type":"event","event":{"data":{"entity_id":"event.hall_button",
              "old_state":${old?.let { "{\"state\":\"$it\"}" } ?: "null"},
              "new_state":{"entity_id":"event.hall_button","state":"$new","attributes":{"event_type":"double_press","friendly_name":"Hall"}}}}}"""
        ) as HaProtocol.WsMessage.StateChanged
        assertEquals(ButtonPress.DOUBLE, HaProtocol.pressOf(msg("2026-12-04T10:00:00", "2026-12-04T10:05:00")))
        // HA yeniden başlarken: unavailable → eski damga, olay değil.
        assertNull(HaProtocol.pressOf(msg("unavailable", "2026-12-04T10:05:00")))
        assertNull(HaProtocol.pressOf(msg(null, "2026-12-04T10:05:00")))
        assertTrue(HaProtocol.parseState("""{"entity_id":"event.x","state":"2026","attributes":{}}""")!!.listable)
    }

    @Test
    fun shellyOtaEventMarksUpdate() {
        val f = ShellyProtocol.parseWsFrame("""{"method":"NotifyEvent","params":{"events":[{"component":"sys","event":"ota_progress","progress_percent":40}]}}""")
        assertEquals(ShellyProtocol.WsFrame.Events(emptyList(), updating = true), f)
        FirmwareUpdates.clear()
        FirmwareUpdates.mark("s1", 1_000)
        assertEquals(1_000 + FirmwareUpdates.WINDOW_MS, FirmwareUpdates.updatingUntil("s1", 2_000))
        assertNull(FirmwareUpdates.updatingUntil("s1", 1_000 + FirmwareUpdates.WINDOW_MS))
    }

    @Test
    fun tuyaSafetySensorsAndFault() {
        val s = TuyaParser.sensors(mapOf("smoke_sensor_status" to "alarm", "gas_sensor_state" to "2", "co_state" to "1", "fault" to 4), emptyMap())
        assertEquals(1.0, s[SensorKind.SMOKE])
        assertEquals(0.0, s[SensorKind.GAS])
        assertEquals(1.0, s[SensorKind.CO])
        assertEquals(1.0, s[SensorKind.FAULT])
        assertEquals(0.0, TuyaParser.sensors(mapOf("fault" to 0), emptyMap())[SensorKind.FAULT])
        assertTrue(SensorKind.SMOKE.safety && SensorKind.SMOKE.binary)
    }

    @Test
    fun tuyaPhaseDecoding() {
        // 230,0 V (2300), 1,500 A (1500), 345 W (0,345 kW = 345).
        val bytes = byteArrayOf(0x08, 0xFC.toByte(), 0x00, 0x05, 0xDC.toByte(), 0x00, 0x01, 0x59)
        val b64 = java.util.Base64.getEncoder().encodeToString(bytes)
        val p = TuyaParser.phase(b64)!!
        assertEquals(230.0, p.voltage!!, 1e-9)
        assertEquals(1.5, p.current!!, 1e-9)
        assertEquals(345.0, p.power!!, 1e-9)
        val json = TuyaParser.phase("""{"electricCurrent":2.0,"power":0.5,"voltage":231.0}""")!!
        assertEquals(500.0, json.power!!, 1e-9)
        val all = TuyaParser.phases(mapOf("phase_a" to b64, "phase_b" to b64))!!
        assertEquals(690.0, all.power!!, 1e-9)
        assertEquals(3.0, all.current!!, 1e-9)
        assertNull(TuyaParser.phase("AAAA"))
    }

    @Test
    fun device22QueryNamesDps() {
        val (cmd, body) = TuyaLocalProtocol.query22("abc", listOf("2", "1"), 100)
        assertEquals(TuyaLocalProtocol.CONTROL_NEW, cmd)
        val o = JSONObject(String(body))
        assertEquals("abc", o.getString("devId"))
        assertTrue(o.getJSONObject("dps").has("1") && o.getJSONObject("dps").has("2"))
        assertTrue(JSONObject(String(TuyaLocalProtocol.query22("x", emptyList(), 1).second)).getJSONObject("dps").has("1"))
    }

    @Test
    fun trendTriggerFiresOnceOnFastRise() {
        val engine = AutomationEngine()
        val rule = Automation("t1", "Dondurucu", true, Trigger(TriggerKind.SENSOR_RISING, "f", watts = 3.0, minutes = 30, sensor = SensorKind.TEMPERATURE), AutoAction(ActionKind.ALARM))
        var prev = mapOf("f" to dev("f", mapOf(SensorKind.TEMPERATURE to -18.0)))
        val fired = mutableListOf<Long>()
        // 5 dakikada bir +0,5 °C = saatte 6 °C.
        for (i in 0..8) {
            val now = i * 300_000L
            val cur = mapOf("f" to dev("f", mapOf(SensorKind.TEMPERATURE to -18.0 + i * 0.5)))
            if (engine.onStates(prev, cur, listOf(rule), now).isNotEmpty()) fired += now
            prev = cur
        }
        assertEquals(listOf(900_000L), fired) // yarım pencere (15 dk) dolunca bir kez
    }

    @Test
    fun trendIgnoresSlowChange() {
        val engine = AutomationEngine()
        val rule = Automation("t2", "Nem", true, Trigger(TriggerKind.SENSOR_RISING, "h", watts = 10.0, sensor = SensorKind.HUMIDITY), AutoAction(ActionKind.NOTIFY))
        var prev = mapOf("h" to dev("h", mapOf(SensorKind.HUMIDITY to 50.0)))
        for (i in 0..12) {
            val cur = mapOf("h" to dev("h", mapOf(SensorKind.HUMIDITY to 50.0 + i * 0.2)))
            assertTrue(engine.onStates(prev, cur, listOf(rule), i * 300_000L).isEmpty())
            prev = cur
        }
    }

    @Test
    fun historyStatCondition() {
        val samples = listOf(SensorSample(1_000, 60.0), SensorSample(2_000, 80.0), SensorSample(3_000, 70.0))
        val ctx = CondCtx(now = 3_600_000, history = { id, k, from, to ->
            if (id == "s" && k == SensorKind.HUMIDITY) samples.filter { it.time in from until to } else emptyList()
        })
        val devices = mapOf("s" to dev("s"))
        fun c(kind: ConditionKind, stat: HistoryStat, v: Double) = Condition(kind, "s", value = v, sensor = SensorKind.HUMIDITY, hours = 1, stat = stat.ordinal)
        assertTrue(c(ConditionKind.STAT_ABOVE, HistoryStat.AVG, 69.0).holds(devices, ctx))
        assertFalse(c(ConditionKind.STAT_ABOVE, HistoryStat.AVG, 71.0).holds(devices, ctx))
        assertTrue(c(ConditionKind.STAT_BELOW, HistoryStat.MIN, 61.0).holds(devices, ctx))
        assertTrue(c(ConditionKind.STAT_ABOVE, HistoryStat.MAX, 79.0).holds(devices, ctx))
        // Geçmiş yoksa bilinmiyor: sağlanmamış (değil'de de).
        assertFalse(c(ConditionKind.STAT_ABOVE, HistoryStat.AVG, 0.0).holds(devices, CondCtx(now = 3_600_000)))
        assertFalse(c(ConditionKind.STAT_ABOVE, HistoryStat.AVG, 0.0).copy(negate = true).holds(devices, CondCtx(now = 3_600_000)))
        val round = CondSet.condFromJson(CondSet.condToJson(c(ConditionKind.STAT_BELOW, HistoryStat.MAX, 5.0).copy(hours = 24)))
        assertEquals(24, round.hours)
        assertEquals(HistoryStat.MAX.ordinal, round.stat)
    }

    @Test
    fun reachOfDevices() {
        assertEquals(Reach.BOTH, Reach.of(dev(cloud = Cloud.EWELINK)))
        assertEquals(Reach.CLOUD, Reach.of(dev(cloud = Cloud.EWELINK), route = ControlRoute.CLOUD))
        assertEquals(Reach.CLOUD, Reach.of(dev(cloud = Cloud.TUYA)))
        assertEquals(Reach.BOTH, Reach.of(dev(cloud = Cloud.TUYA), tuyaLocalKey = true))
        val shelly = LocalDevice("s", "S", brand = LocalDevice.BRAND_SHELLY)
        assertEquals(Reach.LOCAL, Reach.of(dev("s", cloud = Cloud.LAN), shelly))
        val ha = LocalDevice("ha-switch.x", "X", brand = LocalDevice.BRAND_HA)
        assertEquals(Reach.LOCAL, Reach.of(dev("ha-switch.x", cloud = Cloud.LAN), ha))
        assertEquals(Reach.BOTH, Reach.of(dev("ha-switch.x", cloud = Cloud.LAN), ha, haRemote = true))
        assertNull(Reach.of(dev(cloud = Cloud.HELPER)))
        assertFalse(Reach.LOCAL.away)
        assertFalse(Reach.CLOUD.offlineAtHome)
    }
}
