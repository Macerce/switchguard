package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import kotlin.random.Random

/**
 * Dayanıklılık testi: cihazlardan / ağdan gelen veriyi okuyan her ayrıştırıcıya bozuk, yarım, yanlış tipte ve
 * rastgele veri verilir. Hiçbiri istisna fırlatmamalı (fırlatırsa izleme servisi ya da ekran çökebilir).
 * Hatalar tek tek değil, hepsi birden raporlanır.
 */
class GarbageInputTest {

    private val failures = mutableListOf<String>()

    private fun check(name: String, input: Any?, block: () -> Unit) {
        try {
            block()
        } catch (e: Throwable) {
            if (failures.count { it.startsWith("$name:") } < 3) {
                val shown = input.toString().replace("\n", " ").take(160)
                failures += "$name: ${e.javaClass.simpleName}: ${e.message?.take(120)}  ← girdi: $shown"
            }
        }
    }

    private fun report() = assertTrue("Çöken ayrıştırıcılar (${failures.size}):\n" + failures.joinToString("\n"), failures.isEmpty())

    // ---------- Girdi üreticileri ----------

    private val rnd = Random(20261215)

    private val hostile: List<String> = listOf(
        "", " ", "\n", "null", "true", "0", "-1", "1e309", "NaN", "\"x\"", "{", "}", "[", "]", "{}", "[]", "{\"a\":}",
        "{\"a\":1,}", "[1,2,", "\u0000\u0001\u0002", "ğüşİöç✓😀", "<xml>", "<a><b>", "</>", "<Uri>", "\\", "\"",
        "{\"id\":null}", "{\"params\":null}", "{\"data\":\"\"}", "[[[[[[[[[[[[[[[[[[[[",
        "[".repeat(5000) + "]".repeat(5000), "{\"a\":".repeat(3000) + "1" + "}".repeat(3000),
        "x".repeat(200_000), "9".repeat(400), "-" + "9".repeat(400),
        "/ack 1", "/", "/start@", "a:b:c:d", "sen:", "dev:", "dev:x:y", "dev::", "1.2.3.x", "v", "...",
        "Digest ", "Digest realm=", "Digest realm=\"a", "Digest nonce=\"\"\"\"",
    ) + List(40) { String(CharArray(rnd.nextInt(1, 300)) { rnd.nextInt(0, 0x2FFF).toChar() }) }

    private val badValues: List<Any> = listOf(
        JSONObject.NULL, "", "abc", "on", "-1", 0, -1, Int.MAX_VALUE, Long.MIN_VALUE, 1e308, -1e308, 0.5, true, false,
        JSONObject(), JSONArray(), JSONArray().put(JSONObject.NULL), JSONObject().put("x", JSONArray()),
    )

    /** [seed] içindeki her değeri her kötü değerle tek tek değiştirir, her anahtarı bir kez siler. */
    private fun mutations(seed: String): List<String> {
        val out = mutableListOf<String>()
        fun walk(root: () -> Any, path: List<Any>) {
            val node = path.fold(root()) { cur, k -> if (cur is JSONObject) cur.get(k as String) else (cur as JSONArray).get(k as Int) }
            val children: List<Any> = when (node) {
                is JSONObject -> node.keys().asSequence().toList()
                is JSONArray -> (0 until node.length()).toList()
                else -> return
            }
            for (k in children) {
                for (v in badValues + listOf("__REMOVE__")) {
                    val r = root()
                    val parent = path.fold(r) { cur, p -> if (cur is JSONObject) cur.get(p as String) else (cur as JSONArray).get(p as Int) }
                    when (parent) {
                        is JSONObject -> if (v == "__REMOVE__") parent.remove(k as String) else parent.put(k as String, v)
                        is JSONArray -> if (v == "__REMOVE__") parent.remove(k as Int) else parent.put(k as Int, v)
                    }
                    out += r.toString()
                }
                walk(root, path + k)
            }
        }
        walk({ if (seed.trimStart().startsWith("[")) JSONArray(seed) else JSONObject(seed) }, emptyList())
        // Kesilmiş hâller: ağdan yarım gelen paket.
        for (cut in listOf(1, seed.length / 3, seed.length / 2, seed.length - 1)) out += seed.take(cut)
        return out
    }

    private fun inputsFrom(vararg seeds: String): List<String> = hostile + seeds.toList() + seeds.flatMap(::mutations)

    private fun objects(vararg seeds: String): List<JSONObject> =
        (seeds.toList() + seeds.flatMap(::mutations)).mapNotNull { runCatching { JSONObject(it) }.getOrNull() } +
            JSONObject() + JSONObject().put("x", 1)

    private fun isJsonObject(s: String) = runCatching { JSONObject(s) }.isSuccess

    private fun randomBytes(n: Int) = ByteArray(n) { rnd.nextInt().toByte() }

    // ---------- Örnek (gerçek biçimli) veriler ----------

    private val ewelinkParams = """{"switch":"on","switches":[{"switch":"on","outlet":0},{"switch":"off","outlet":1}],
        "power":"12.5","voltage":"230.1","current":"0.05","actPow_00":1250,"voltage_00":23010,"current_00":5,
        "temperature":"23.4","humidity":"55","currentTemperature":"24.1","currentHumidity":"40",
        "startup":"stay","configure":[{"startup":"on","outlet":0}],"pulse":"off","pulseWidth":500,
        "timers":[{"mId":"1","type":"once","at":"2026-12-15T10:00:00.000Z","enabled":1,"do":{"switch":"on"}}]}"""

    private val ewelinkThings = """{"error":0,"data":{"thingList":[{"itemType":1,"itemData":{"deviceid":"1000abcdef",
        "name":"Havuz","online":true,"extra":{"uiid":126},"params":$ewelinkParams,"devicekey":"k","productModel":"POWR316"}}]}}"""

    private val ewelinkWs = """{"action":"update","deviceid":"1000abcdef","params":{"switch":"off","power":"0"}}"""

    private val shelly2 = """{"switch:0":{"id":0,"output":true,"apower":12.3,"voltage":229.8,"current":0.06,
        "aenergy":{"total":1234.5},"temperature":{"tC":40.1}},"switch:1":{"id":1,"output":false},
        "sys":{"mac":"AABBCCDDEEFF"},"input:0":{"state":true}}"""

    private val shelly1 = """{"relays":[{"ison":true,"has_timer":false},{"ison":false}],"meters":[{"power":10.5,"total":100}],
        "temperature":40.2,"wifi_sta":{"rssi":-60}}"""

    private val shellyInfo = """{"id":"shellyplus1pm-aabbcc","mac":"AABBCC","model":"SNSW-001P16EU","gen":2,"app":"Plus1PM",
        "auth_en":false,"num_outputs":1,"type":"SHSW-25","fw_id":"1.0"}"""

    private val shellyWs = """{"src":"shellyplus1pm-aabbcc","method":"NotifyStatus","params":{"ts":1.7E9,"switch:0":{"output":true}}}"""

    private val tasmota = """{"StatusSTS":{"POWER":"ON","POWER1":"ON","POWER2":"OFF"},"StatusSNS":{"ENERGY":{"Power":12,
        "Voltage":230,"Current":0.05,"Total":1.5}},"Status":{"DeviceName":"Tas","FriendlyName":["a","b"],"Topic":"t"},
        "StatusNET":{"Mac":"AA:BB"},"StatusFWR":{"Version":"13.0"}}"""

    private val tapo = """{"error_code":0,"result":{"device_id":"x","device_on":true,"model":"P110","nickname":"dGVzdA==",
        "mac":"AA-BB","current_power":12000,"device_info":{"device_on":true}}}"""

    private val kasa = """{"system":{"get_sysinfo":{"alias":"Kasa","deviceId":"abc","model":"HS110","relay_state":1,"mac":"AA",
        "children":[{"id":"00","alias":"c1","state":1},{"id":"01","alias":"c2","state":0}]}},
        "emeter":{"get_realtime":{"power_mw":12000,"voltage_mv":230000,"current_ma":50,"power":12}}}"""

    private val hueConfig = """{"name":"Hue","bridgeid":"001788FFFE","modelid":"BSB002","apiversion":"1.60.0","mac":"aa:bb"}"""
    private val hueLights = """{"1":{"state":{"on":true,"bri":254,"reachable":true},"name":"Lamba","type":"Extended color light",
        "uniqueid":"00:17:88"},"2":{"state":{"on":false},"name":"L2"}}"""
    private val huePair = """[{"success":{"username":"abc"}},{"error":{"type":101,"description":"link button not pressed"}}]"""

    private val esphome = """{"id":"switch-role_1","state":"ON","value":true,"name":"Röle 1","domain":"switch"}"""
    private val esphomeEvents = "event: state\ndata: $esphome\n\nevent: state\ndata: {\"id\":\"sensor-power\",\"value\":12.5,\"state\":\"12.5 W\"}\n\n"

    private val haState = """{"entity_id":"switch.salon","state":"on","attributes":{"friendly_name":"Salon","unit_of_measurement":"W",
        "device_class":"power"},"last_changed":"2026-12-15T10:00:00+00:00"}"""
    private val haWs = """{"id":1,"type":"event","event":{"event_type":"state_changed","data":{"entity_id":"switch.salon",
        "new_state":$haState,"old_state":null}}}"""
    private val haResult = """{"id":2,"type":"result","success":true,"result":[$haState]}"""
    private val haHistory = """[[{"entity_id":"sensor.power","state":"12.5","last_changed":"2026-12-15T10:00:00+00:00"},
        {"state":"unavailable","last_changed":"2026-12-15T11:00:00+00:00"}]]"""
    private val haFlow = """{"type":"form","flow_id":"abc","handler":"shelly","step_id":"user",
        "data_schema":[{"name":"host","type":"string","required":true},{"name":"port","type":"integer","default":80},
        {"name":"mode","type":"select","options":[["a","A"],["b","B"]]}],"errors":{"base":"cannot_connect"}}"""
    private val haServices = """[{"domain":"light","services":{"turn_on":{"name":"Aç","fields":{"brightness":{"selector":{"number":{}}}}}}}]"""

    private val telegram = """{"ok":true,"result":[{"update_id":5,"message":{"message_id":1,"chat":{"id":123,"type":"private"},
        "from":{"id":123,"first_name":"A"},"text":"/durum"}},{"update_id":6,"callback_query":{"id":"q","data":"ack:abc:1700000000",
        "message":{"chat":{"id":123}},"from":{"id":123}}}]}"""

    private val tuyaDps = """{"devId":"bf123","dps":{"1":true,"2":false,"18":120,"19":250,"20":2300},"t":1700000000}"""

    @Test fun telegramAndOthers() {
        for (s in inputsFrom(telegram).filter(::isJsonObject)) check("TelegramBot.parseUpdates", s) { TelegramBot.parseUpdates(s) }
        for (s in hostile + listOf("/durum", "/ac Havuz", "/kapat", "ack:x:1", "ack::", "ack:a:b")) {
            check("TelegramBot.parseCommand", s) { TelegramBot.parseCommand(s) }
            check("TelegramBot.parseAck", s) { TelegramBot.parseAck(s) }
            check("ChatCommand.parse", s) { ChatCommand.parse(s) }
            check("UpdateCheck.parse", s) { UpdateCheck.parse(s) }
            check("StandbyGrid.parse", s) { StandbyGrid.parse(s) }
            check("StandbyGrid.parseDevice", s) { StandbyGrid.parseDevice(s) }
            check("StandbyControl.parse", s) { StandbyControl.parse(s) }
            check("QrCommand.parse", s) { QrCommand.parse(s, null) }
            check("QrCommand.parse(key)", s) { QrCommand.parse(s, ByteArray(32)) }
            check("RuleShare.decode", s) { RuleShare.decode(s, emptyMap()) }
            check("EwelinkRegion.parse", s) { EwelinkRegion.parse(s) }
        }
        report()
    }

    @Test fun lineReaders() {
        repeat(5000) {
            val bytes = randomBytes(rnd.nextInt(0, 64))
            check("BoundedLine.read", bytes.size) { BoundedLine.read(ByteArrayInputStream(bytes), 16) }
        }
        report()
    }
}
