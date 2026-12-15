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

    private val bambuReport = """{"print":{"gcode_state":"RUNNING","mc_percent":45,"mc_remaining_time":30,"nozzle_temper":220.5,
        "bed_temper":60,"subtask_name":"parca.3mf","command":"push_status","sequence_id":"1","result":"success",
        "lights_report":[{"node":"chamber_light","mode":"on"}],"hms":[{"attr":1,"code":2}]}}"""
    private val bambuBind = """{"message":"success","devices":[{"dev_id":"01S00A","name":"P1S","online":true,"print_status":"RUNNING",
        "dev_model_name":"C12","dev_access_code":"12345678"}]}"""
    private val octo = """{"state":{"text":"Printing","flags":{"printing":true,"paused":false}},
        "temperature":{"tool0":{"actual":210,"target":210},"bed":{"actual":60,"target":60}}}"""
    private val octoJob = """{"job":{"file":{"name":"a.gcode"},"estimatedPrintTime":3600},"progress":{"completion":50.5,"printTimeLeft":1800}}"""
    private val moonraker = """{"result":{"status":{"print_stats":{"state":"printing","filename":"a.gcode","print_duration":100},
        "display_status":{"progress":0.5},"extruder":{"temperature":210,"target":210},"heater_bed":{"temperature":60},
        "output_pin caselight":{"value":1}}}}"""
    private val prusa = """{"printer":{"state":"PRINTING","temp_nozzle":215,"target_nozzle":215,"temp_bed":60},
        "job":{"id":12,"progress":40,"time_remaining":600}}"""
    private val sdcp = """{"Status":{"CurrentStatus":[1],"PrintInfo":{"Status":1,"CurrentLayer":5,"TotalLayer":100,"Filename":"a.ctb",
        "Progress":5},"TempOfNozzle":210,"TempOfHotbed":60},"MainboardID":"abc","Topic":"sdcp/status/abc"}"""
    private val creality = """{"nozzleTemp":"210","bedTemp0":"60","printProgress":40,"state":1,"printFileName":"a.gcode",
        "printLeftTime":600,"model":"K1"}"""

    private val onvifProbe = """<?xml version="1.0"?><s:Envelope><s:Body><d:ProbeMatches><d:ProbeMatch>
        <a:EndpointReference><a:Address>urn:uuid:1</a:Address></a:EndpointReference>
        <d:Scopes>onvif://www.onvif.org/name/Cam onvif://www.onvif.org/hardware/X</d:Scopes>
        <d:XAddrs>http://192.168.1.10/onvif/device_service</d:XAddrs></d:ProbeMatch></d:ProbeMatches></s:Body></s:Envelope>"""
    private val onvifProfiles = """<trt:GetProfilesResponse><trt:Profiles token="p1"><tt:Name>Main</tt:Name>
        <tt:Resolution><tt:Width>1920</tt:Width><tt:Height>1080</tt:Height></tt:Resolution></trt:Profiles></trt:GetProfilesResponse>"""

    // ---------- Testler ----------

    @Test fun ewelinkCloudAndLan() {
        // Bulut cevabı JSON değilse ya da "data" yoksa istisna bilerek: boş liste dönse tüm cihazlar "kayboldu" sanılır,
        // çağıran "yenileme başarısız" sayar. Ama listedeki tek bozuk cihaz tüm listeyi düşürmemeli.
        for (s in inputsFrom(ewelinkThings).filter(::isJsonObject)) {
            if (JSONObject(s).optJSONObject("data") != null) check("DeviceParser.parseThingList", s) { DeviceParser.parseThingList(s) }
            check("DeviceParser.parseSingleParams", s) { DeviceParser.parseSingleParams(s) }
        }
        for (s in inputsFrom(ewelinkWs)) check("WsMessages.parse", s) { WsMessages.parse(s) }
        for (o in objects(ewelinkParams)) {
            check("DeviceParser.parseSwitches", o) { DeviceParser.parseSwitches(o) }
            check("PowerOnSetting.parseEwelink", o) { PowerOnSetting.parseEwelink(o) }
            for (uiid in listOf(0, 1, 5, 32, 126, 130, 181, 190, 15, 102, -1)) {
                check("EnergyParser.parse", o) { EnergyParser.parse(uiid, o) }
                check("Sensors.parse", o) { Sensors.parse(uiid, o) }
            }
        }
        check("DeviceParser.parseSwitches(null)", null) { DeviceParser.parseSwitches(null) }
        for (o in objects(ewelinkParams)) check("DeviceTimers.parse", o) { DeviceTimers.parse(o.optJSONArray("timers"), 180) }
        val txtKeys = listOf("id", "seq", "data1", "data2", "data3", "data4", "iv", "encrypt", "type")
        repeat(3000) {
            val txt = txtKeys.filter { rnd.nextBoolean() }.associateWith { hostile[rnd.nextInt(hostile.size)].take(500) }
            check("LanProtocol.parseTxt", txt) { LanProtocol.parseTxt(txt, if (rnd.nextBoolean()) "devicekey" else null) }
        }
        for (s in hostile) check("LanProtocol.isOk", s) { LanProtocol.isOk(s) }
        for (s in inputsFrom("""{"d":[1,2,3]}""")) check("SpmHistory.parse", s) { SpmHistory.parse(s) }
        for (s in hostile + listOf("00", "0", "zz", "0001020304")) check("SpmHistory.parse(hex)", s) { SpmHistory.parse(s) }
        report()
    }

    @Test fun oneBrokenDeviceDoesNotHideOthers() {
        val good = JSONObject(ewelinkThings).getJSONObject("data").getJSONArray("thingList").getJSONObject(0)
        val list = JSONArray().put(JSONObject.NULL).put("bozuk").put(good)
        val body = JSONObject().put("error", 0).put("data", JSONObject().put("thingList", list)).toString()
        val devices = DeviceParser.parseThingList(body)
        org.junit.Assert.assertEquals(listOf("1000abcdef"), devices.map { it.id })
        val params = JSONObject().put("switches", JSONArray().put(JSONObject.NULL).put(JSONObject().put("switch", "on").put("outlet", 1)))
        org.junit.Assert.assertEquals(mapOf(1 to true), DeviceParser.parseSwitches(params))
    }

    @Test fun shellyTasmotaTapoKasaHueEsphome() {
        for (s in inputsFrom(shellyInfo)) check("ShellyProtocol.parseInfo", s) { ShellyProtocol.parseInfo(s) }
        for (s in inputsFrom(shellyWs, shelly2)) check("ShellyProtocol.parseWsFrame", s) { ShellyProtocol.parseWsFrame(s) }
        for (s in inputsFrom(shelly2, shelly1)) for (gen in 1..3) for (ch in listOf(0, 1, 2, 4)) {
            check("ShellyProtocol.parseStatus", s) { ShellyProtocol.parseStatus(gen, s, ch) }
        }
        for (s in hostile + listOf("Digest realm=\"a\", nonce=\"b\", algorithm=SHA-256", "Basic realm=x")) {
            check("ShellyAuth.parseChallenge", s) { ShellyAuth.parseChallenge(s) }
            check("HttpDigest.parse", s) { HttpDigest.parse(s) }
        }
        for (s in inputsFrom(tasmota)) {
            check("TasmotaProtocol.parseInfo", s) { TasmotaProtocol.parseInfo(s) }
            for (ch in listOf(0, 1, 2, 8)) check("TasmotaProtocol.parseStatus", s) { TasmotaProtocol.parseStatus(s, ch) }
        }
        for (s in inputsFrom(tapo)) {
            check("TapoProtocol.parseInfo", s) { TapoProtocol.parseInfo(s) }
            check("TapoProtocol.parsePower", s) { TapoProtocol.parsePower(s) }
        }
        for (s in inputsFrom(kasa)) {
            check("KasaProtocol.parseInfo", s) { KasaProtocol.parseInfo(s) }
            for (ch in listOf(0, 1, 2, 6)) check("KasaProtocol.parseStatus", s) { KasaProtocol.parseStatus(s, ch) }
        }
        for (s in inputsFrom(hueConfig)) check("HueProtocol.parseConfig", s) { HueProtocol.parseConfig(s) }
        for (s in inputsFrom(hueLights)) check("HueProtocol.parseLights", s) { HueProtocol.parseLights(s) }
        for (s in inputsFrom(huePair)) check("HueProtocol.parsePair", s) { HueProtocol.parsePair(s) }
        for (s in hostile) check("HueProtocol.parseExtra", s) { HueProtocol.parseExtra(s) }
        for (s in inputsFrom(esphome)) {
            check("EsphomeProtocol.parseOn", s) { EsphomeProtocol.parseOn(s) }
            check("EsphomeProtocol.parseValue", s) { EsphomeProtocol.parseValue(s) }
            check("EsphomeProtocol.parseEvents", s) { EsphomeProtocol.parseEvents("event: state\ndata: $s\n\n") }
            check("EsphomeProtocol.entitiesFromJson", s) { EsphomeProtocol.entitiesFromJson(s) }
        }
        for (s in hostile + esphomeEvents) check("EsphomeProtocol.parseEvents", s) { EsphomeProtocol.parseEvents(s) }
        report()
    }

    @Test fun tuyaCloudAndLocal() {
        for (s in inputsFrom(tuyaDps)) check("TuyaLocalProtocol.dps", s) { TuyaLocalProtocol.dps(s) }
        for (o in objects(tuyaDps)) {
            val values: Map<String, Any?> = o.optJSONObject("dps")?.let { d -> d.keys().asSequence().associateWith { d.opt(it) } } ?: emptyMap()
            val named = values.mapKeys { (k, _) -> listOf("switch_1", "cur_power", "cur_voltage", "cur_current", "va_temperature", "relay_status", "phase_a")[k.length % 7] }
            check("TuyaParser.sensors", named) { TuyaParser.sensors(named, mapOf("cur_power" to 1, "va_temperature" to -3)) }
            check("TuyaParser.phases", named) { TuyaParser.phases(named) }
            for (v in values.values) check("TuyaParser.phase", v) { TuyaParser.phase(v) }
        }
        for (s in hostile + listOf("CPwAAA==", "AAAA", "////")) check("TuyaParser.phase(str)", s) { TuyaParser.phase(s) }
        // Yerel ağ çerçeveleri: rastgele bayt, kesik çerçeve, doğru önekli çöp.
        val prefix55 = byteArrayOf(0, 0, 0x55, 0xAA.toByte())
        val prefix66 = byteArrayOf(0, 0, 0x66, 0x99.toByte())
        for (version in TuyaLocalProtocol.Version.entries) {
            val session = TuyaLocalProtocol.Session(version, "0123456789abcdef")
            repeat(4000) {
                val body = randomBytes(rnd.nextInt(0, 200))
                val buf = when (it % 3) { 0 -> body; 1 -> prefix55 + body; else -> prefix66 + body }
                check("TuyaLocalProtocol.Session.unpack($version)", buf.size) {
                    var off = 0
                    var guard = 0
                    var rest = buf
                    while (rest.isNotEmpty() && guard++ < 1000) {
                        val (_, used) = session.unpack(rest) ?: break
                        if (used <= 0) error("unpack ilerlemedi (sonsuz döngü)")
                        off += used
                        rest = buf.copyOfRange(minOf(off, buf.size), buf.size)
                    }
                }
                check("TuyaLocalProtocol.frameLength", buf.size) { TuyaLocalProtocol.frameLength(buf, buf.size) }
                check("TuyaLocalProtocol.decodeUdp", buf.size) { TuyaLocalProtocol.decodeUdp(buf) }
            }
        }
        for (s in hostile) check("TuyaLocalProtocol.Version.parse", s) { TuyaLocalProtocol.Version.parse(s) }
        report()
    }

    @Test fun homeAssistant() {
        for (s in inputsFrom(haState)) {
            check("HaProtocol.parseState", s) { HaProtocol.parseState(s) }
            check("HaRegistry.parseState", s) { HaRegistry.parseState(s) }
        }
        for (s in inputsFrom("[$haState]")) {
            check("HaProtocol.parseStates", s) { HaProtocol.parseStates(s) }
            check("HaRegistry.parseStates", s) { HaRegistry.parseStates(s) }
            check("HaRegistry.parseAreas", s) { HaRegistry.parseAreas(s) }
            check("HaRegistry.parseDevices", s) { HaRegistry.parseDevices(s) }
            check("HaRegistry.parseEntities", s) { HaRegistry.parseEntities(s) }
        }
        for (s in inputsFrom(haWs, haResult)) {
            check("HaProtocol.parseWs", s) { HaProtocol.parseWs(s) }
            check("HaProtocol.parseWsBatch", s) { HaProtocol.parseWsBatch(s) }
        }
        for (s in inputsFrom(haHistory)) check("HaRegistry.parseHistory", s) { HaRegistry.parseHistory(s) }
        for (s in inputsFrom(haFlow)) {
            check("HaFlow.parseStep", s) { HaFlow.parseStep("shelly", 200, s) }
            check("HaFlow.parseDiscovered", s) { HaFlow.parseDiscovered(s) }
            check("HaFlow.parseIntegrations", s) { HaFlow.parseIntegrations(s) }
            check("HaFlow.parseEntries", s) { HaFlow.parseEntries(s) }
            check("HaFlow.parseTranslations", s) { HaFlow.parseTranslations(s) }
            check("HaForm.parseSchema", s) { HaForm.parseSchema(runCatching { JSONObject(s).optJSONArray("data_schema") }.getOrNull()) }
        }
        for (code in listOf(0, 400, 500)) for (s in hostile) check("HaFlow.parseStep($code)", s) { HaFlow.parseStep("x", code, s) }
        for (s in inputsFrom(haServices)) check("HaServices.parse", s) { HaServices.parse(s) }
        report()
    }

    @Test fun printersCamerasTelegramAndOthers() {
        val bambuState = JSONObject()
        for (o in objects(bambuReport)) {
            check("BambuProtocol.merge", o) { BambuProtocol.merge(bambuState, o) }
            check("BambuProtocol.commandResult", o) { BambuProtocol.commandResult(o) }
            check("BambuProtocol.info", o) { BambuProtocol.info(o, "01S00A") }
            check("BambuProtocol.info(merged)", o) { BambuProtocol.info(bambuState, "") }
        }
        for (s in inputsFrom(bambuBind)) check("BambuProtocol.parseBind", s) { BambuProtocol.parseBind(s) }
        for (s in hostile) {
            check("BambuProtocol.parseAnnounce", s) { BambuProtocol.parseAnnounce(s) }
            check("SdcpProtocol.parseAnnounce", s) { SdcpProtocol.parseAnnounce(s) }
            for (code in listOf(200, 400)) check("BambuProtocol.parseLogin", s) { BambuProtocol.parseLogin(code, s) }
        }
        for (s in inputsFrom(octo)) check("OctoPrintProtocol.info", s) { OctoPrintProtocol.info(s, octoJob) }
        for (s in inputsFrom(octoJob)) check("OctoPrintProtocol.info(job)", s) { OctoPrintProtocol.info(octo, s) }
        for (s in inputsFrom(moonraker)) {
            check("MoonrakerProtocol.info", s) { MoonrakerProtocol.info(s) }
            check("MoonrakerProtocol.lightPin", s) { MoonrakerProtocol.lightPin(s) }
            check("MoonrakerProtocol.estimate", s) { MoonrakerProtocol.estimate(s) }
        }
        for (s in inputsFrom(prusa)) {
            check("PrusaLinkProtocol.info", s) { PrusaLinkProtocol.info(s, s) }
            check("PrusaLinkProtocol.jobId", s) { PrusaLinkProtocol.jobId(s) }
        }
        for (s in inputsFrom(sdcp)) check("SdcpProtocol.status", s) { SdcpProtocol.status(s)?.let { SdcpProtocol.info(it) } }
        for (o in objects(sdcp)) check("SdcpProtocol.info", o) { SdcpProtocol.info(o) }
        for (o in objects(creality)) check("CrealityProtocol.info", o) { CrealityProtocol.info(o) }

        for (s in hostile + onvifProbe + onvifProfiles + onvifProbe.take(120) + onvifProfiles.take(90)) {
            check("Onvif.parseProbeMatch", s) { Onvif.parseProbeMatch(s) }
            check("Onvif.parseInfo", s) { Onvif.parseInfo(s) }
            check("Onvif.parseCaps", s) { Onvif.parseCaps(s) }
            check("Onvif.parseProfiles", s) { Onvif.parseProfiles(s) }
            check("Onvif.parseUri", s) { Onvif.parseUri(s) }
            check("Onvif.parseFault", s) { Onvif.parseFault(s) }
        }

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

    @Test fun mqttAndLineReaders() {
        repeat(5000) {
            val bytes = randomBytes(rnd.nextInt(0, 64))
            check("Mqtt.read", bytes.size) {
                try {
                    val p = Mqtt.read(ByteArrayInputStream(bytes), 1024)
                    Mqtt.parsePublish(p)
                    Mqtt.connackCode(p)
                } catch (_: IOException) { /* kesik akış: bağlantı yeniden kurulur, beklenen */
                } catch (_: IllegalStateException) { /* bozuk uzunluk: BambuLan yakalar, yeniden bağlanır */ }
            }
            check("BoundedLine.read", bytes.size) { BoundedLine.read(ByteArrayInputStream(bytes), 16) }
        }
        // Rastgele başlıklı PUBLISH paketleri doğrudan.
        repeat(3000) {
            val p = Mqtt.Packet(3, rnd.nextInt(0, 16), randomBytes(rnd.nextInt(0, 40)))
            check("Mqtt.parsePublish", p.body.size) { Mqtt.parsePublish(p) }
        }
        report()
    }
}
