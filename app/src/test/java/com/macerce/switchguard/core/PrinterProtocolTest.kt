package com.macerce.switchguard.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class PrinterProtocolTest {
    private val now = 1_765_000_000_000L

    @Test
    fun bambuFullReportThenDelta() {
        val st = JSONObject()
        val full = """{"print":{"gcode_state":"RUNNING","mc_percent":42,"mc_remaining_time":83,"nozzle_temper":219.8,
            "nozzle_target_temper":220,"bed_temper":59.9,"bed_target_temper":60,"chamber_temper":34,"layer_num":120,"total_layer_num":300,
            "subtask_name":"Benchy.gcode.3mf","spd_lvl":2,"spd_mag":100,"cooling_fan_speed":"15","big_fan1_speed":"0","big_fan2_speed":"10",
            "gcode_start_time":"${now / 1000 - 3600}","print_error":0,"hms":[],
            "lights_report":[{"node":"chamber_light","mode":"on"}]}}"""
        assertTrue(BambuProtocol.merge(st, JSONObject(full)))
        val i = BambuProtocol.info(st, "00M09A000000000", now)
        assertEquals(PrintState.PRINTING, i.state)
        assertEquals(42.0, i.progress!!, 0.0)
        assertEquals(83 * 60L, i.remainingSec)
        assertEquals(3600L, i.elapsedSec)
        assertEquals("Benchy", i.file)
        assertEquals(34.0, i.chamber!!, 0.0)
        assertEquals(100, i.fans[PrinterFan.PART])
        assertEquals(2, i.speedLevel)
        assertEquals(true, i.light)
        assertNull(i.error)
        // P1 yalnız değişeni yollar: diğer alanlar korunur.
        BambuProtocol.merge(st, JSONObject("""{"print":{"mc_percent":43,"nozzle_temper":220.4}}"""))
        val j = BambuProtocol.info(st, "00M09A000000000", now)
        assertEquals(43.0, j.progress!!, 0.0)
        assertEquals(59.9, j.bed!!, 0.0)
        val sensors = j.sensors()
        assertEquals(220.4, sensors[SensorKind.NOZZLE_TEMP]!!, 0.0)
        assertEquals(1.0, sensors[SensorKind.PRINTING]!!, 0.0)
        assertEquals(83.0, sensors[SensorKind.PRINT_REMAINING]!!, 0.0)
    }

    @Test
    fun bambuP1HasNoChamberAndCancelIsNotError() {
        val st = JSONObject("""{"gcode_state":"FAILED","print_error":50348044,"chamber_temper":5}""")
        val i = BambuProtocol.info(st, "01P00A000000000", now)
        assertEquals(PrintState.CANCELLED, i.state)
        assertNull(i.chamber)
        assertNull(i.error)
        val f = BambuProtocol.info(JSONObject("""{"gcode_state":"FAILED","print_error":50364437}"""), "01P00A000000000", now)
        assertEquals(PrintState.FAILED, f.state)
        assertEquals("0300_8015", f.error)
        assertFalse(f.sensors().containsKey(SensorKind.PRINT_PROGRESS))
    }

    @Test
    fun bambuH2dPackedTemps() {
        val packed = (300L shl 16) or 250L
        val st = JSONObject("""{"gcode_state":"IDLE","device":{"extruder":{"info":[{"id":0,"temp":$packed}]},"ctc":{"info":{"temp":${(0L shl 16) or 40L}}}}}""")
        val i = BambuProtocol.info(st, "0948AB000000000", now)
        assertEquals(250.0, i.nozzle!!, 0.0)
        assertEquals(300.0, i.nozzleTarget!!, 0.0)
        assertEquals(40.0, i.chamber!!, 0.0)
    }

    @Test
    fun bambuCommandsAndSsdp() {
        assertEquals("pause", JSONObject(BambuProtocol.command(PrinterCommand(PrinterControl.PAUSE))!!).getJSONObject("print").getString("command"))
        val light = JSONObject(BambuProtocol.command(PrinterCommand(PrinterControl.LIGHT, 0))!!).getJSONObject("system")
        assertEquals("off", light.getString("led_mode"))
        assertEquals("3", JSONObject(BambuProtocol.command(PrinterCommand(PrinterControl.SPEED, 3))!!).getJSONObject("print").getString("param"))
        assertEquals("pushall", JSONObject(BambuProtocol.pushAll()).getJSONObject("pushing").getString("command"))
        val a = BambuProtocol.parseAnnounce(
            "NOTIFY * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nLocation: 192.168.1.44\r\nNT: urn:bambulab-com:device:3dprinter:1\r\n" +
                "USN: 01S00C123456789\r\nDevModel.bbl: C11\r\nDevName.bbl: Atolye P1P\r\n\r\n",
        )!!
        assertEquals("01S00C123456789", a.serial)
        assertEquals("192.168.1.44", a.host)
        assertEquals("P1P", a.model)
        assertEquals("Atolye P1P", a.name)
        assertNull(BambuProtocol.parseAnnounce("NOTIFY * HTTP/1.1\r\nNT: upnp:rootdevice\r\nUSN: x\r\nLocation: http://192.168.1.2/\r\n"))
    }

    @Test
    fun bambuCloudParsing() {
        val list = BambuProtocol.parseBind("""{"message":"success","devices":[{"dev_id":"00M09A1","name":"X1C","online":true,"dev_product_name":"X1 Carbon","dev_access_code":"12345678"}]}""")
        assertEquals(1, list.size)
        assertEquals("12345678", list[0].accessCode)
        assertTrue(BambuProtocol.parseLogin(200, """{"accessToken":"abc","expiresIn":7776000}""") is BambuProtocol.Login.Ok)
        assertEquals(BambuProtocol.Login.NeedCode, BambuProtocol.parseLogin(200, """{"accessToken":"","loginType":"verifyCode"}"""))
        assertEquals(BambuProtocol.Login.NeedTfa, BambuProtocol.parseLogin(200, """{"loginType":"tfa","tfaKey":"k"}"""))
        assertTrue(BambuProtocol.parseLogin(403, "<html>cf</html>") is BambuProtocol.Login.Failed)
    }

    @Test
    fun octoPrint() {
        val printer = """{"state":{"text":"Printing","flags":{"operational":true,"printing":true,"paused":false}},
            "temperature":{"tool0":{"actual":214.8,"target":215.0},"bed":{"actual":60.1,"target":60.0}}}"""
        val job = """{"job":{"file":{"name":"vazo.gcode","display":"Vazo.gcode"}},"progress":{"completion":12.5,"printTime":600,"printTimeLeft":4200},"state":"Printing"}"""
        val i = OctoPrintProtocol.info(printer, job)!!
        assertEquals(PrintState.PRINTING, i.state)
        assertEquals("Vazo", i.file)
        assertEquals(4200L, i.remainingSec)
        assertEquals(214.8, i.nozzle!!, 0.0)
        // Bitti: bağlı ama iş %100.
        val done = OctoPrintProtocol.info("""{"state":{"flags":{"operational":true}}}""", """{"progress":{"completion":100.0},"state":"Operational"}""")!!
        assertEquals(PrintState.FINISHED, done.state)
        assertEquals("/api/printer/bed", OctoPrintProtocol.command(PrinterCommand(PrinterControl.BED_TEMP, 70))!!.second)
        assertNull(OctoPrintProtocol.command(PrinterCommand(PrinterControl.LIGHT, 1)))
    }

    @Test
    fun moonraker() {
        val body = """{"result":{"status":{"print_stats":{"state":"printing","filename":"dir/kutu.gcode","print_duration":1200,"total_duration":1300,
            "info":{"current_layer":10,"total_layer":50}},"virtual_sdcard":{"progress":0.25},"extruder":{"temperature":240.2,"target":240},
            "heater_bed":{"temperature":80,"target":80},"fan":{"speed":0.5},"gcode_move":{"speed_factor":1.2},"output_pin caselight":{"value":1.0}}}}"""
        val i = MoonrakerProtocol.info(body, estimate = 5000.0)!!
        assertEquals(PrintState.PRINTING, i.state)
        assertEquals(25.0, i.progress!!, 0.001)
        assertEquals(3800L, i.remainingSec)
        assertEquals("kutu", i.file)
        assertEquals(50, i.fans[PrinterFan.PART])
        assertEquals(120, i.speedPct)
        assertEquals(true, i.light)
        assertTrue(PrinterControl.LIGHT in i.controls)
        // Tahmin yoksa ilerlemeden: 1200 / 0.25 - 1200 = 3600.
        assertEquals(3600L, MoonrakerProtocol.info(body)!!.remainingSec)
        assertEquals("caselight", MoonrakerProtocol.lightPin(body))
        assertEquals("/printer/gcode/script?script=SET_PIN%20PIN%3Dcaselight%20VALUE%3D0", MoonrakerProtocol.command(PrinterCommand(PrinterControl.LIGHT, 0), "caselight"))
        assertEquals(5000.0, MoonrakerProtocol.estimate("""{"result":{"estimated_time":5000}}""")!!, 0.0)
    }

    @Test
    fun prusaLink() {
        val s = """{"job":{"id":271,"progress":44.0,"time_remaining":3000,"time_printing":2400},
            "printer":{"state":"PRINTING","temp_nozzle":215.0,"target_nozzle":215.0,"temp_bed":60.0,"target_bed":60.0,"speed":100}}"""
        val i = PrusaLinkProtocol.info(s, """{"file":{"display_name":"klips.bgcode"}}""")!!
        assertEquals(PrintState.PRINTING, i.state)
        assertEquals("klips", i.file)
        assertEquals(271L, PrusaLinkProtocol.jobId(s))
        assertEquals("PUT" to "/api/v1/job/271/pause", PrusaLinkProtocol.command(PrinterCommand(PrinterControl.PAUSE), 271))
        assertNull(PrusaLinkProtocol.command(PrinterCommand(PrinterControl.STOP), null))
    }

    @Test
    fun elegooSdcp() {
        val a = SdcpProtocol.parseAnnounce("""{"Id":"x","Data":{"Name":"CC","MachineName":"Centauri Carbon","BrandName":"ELEGOO","MainboardIP":"192.168.1.60","MainboardID":"abc123"}}""")!!
        assertEquals("abc123", a.id)
        assertEquals("ELEGOO Centauri Carbon", a.model)
        val st = SdcpProtocol.status("""{"Status":{"TempOfNozzle":220,"TempTargetNozzle":220,"TempOfHotbed":60,"TempOfBox":30,
            "PrintInfo":{"Status":13,"CurrentLayer":5,"TotalLayer":100,"CurrentTicks":600,"TotalTicks":6000,"Filename":"a.gcode","Progress":10},
            "LightStatus":{"SecondLight":1}},"Topic":"sdcp/status/abc123"}""")!!
        val i = SdcpProtocol.info(st)
        assertEquals(PrintState.PRINTING, i.state)
        assertEquals(5400L, i.remainingSec)
        assertEquals(true, i.light)
        val req = JSONObject(SdcpProtocol.command("abc123", PrinterCommand(PrinterControl.PAUSE))!!)
        assertEquals(129, req.getJSONObject("Data").getInt("Cmd"))
        assertEquals("sdcp/request/abc123", req.getString("Topic"))
    }

    @Test
    fun creality() {
        val s = JSONObject("""{"nozzleTemp":"210.50","targetNozzleTemp":210,"bedTemp0":"55.0","targetBedTemp0":55,"state":1,"printProgress":30,
            "printJobTime":900,"printLeftTime":2100,"printFileName":"/usr/data/printer_data/gcodes/kedi.gcode","layer":20,"TotalLayer":80,"lightSw":0}""")
        assertTrue(CrealityProtocol.isStatus(s))
        val i = CrealityProtocol.info(s)
        assertEquals(PrintState.PRINTING, i.state)
        assertEquals(210.5, i.nozzle!!, 0.0)
        assertEquals("kedi", i.file)
        assertEquals(false, i.light)
        assertEquals(1, JSONObject(CrealityProtocol.command(PrinterCommand(PrinterControl.STOP))).getJSONObject("params").getInt("stop"))
        assertEquals(60, JSONObject(CrealityProtocol.command(PrinterCommand(PrinterControl.BED_TEMP, 60))).getJSONObject("params").getJSONObject("bedTempControl").getInt("val"))
    }

    @Test
    fun mqttCodecRoundTrip() {
        val c = Mqtt.connect("sg_1", "bblp", "12345678")
        assertEquals(0x10, c[0].toInt() and 0xFF)
        val p = Mqtt.read(ByteArrayInputStream(c))
        assertEquals(Mqtt.CONNECT, p.type)
        // Uzun yük: kalan uzunluk birden çok baytla kodlanır.
        val payload = "x".repeat(20_000)
        val pub = Mqtt.read(ByteArrayInputStream(Mqtt.publish("device/SN/report", payload)))
        val (topic, msg) = Mqtt.parsePublish(pub)!!
        assertEquals("device/SN/report", topic)
        assertEquals(20_000, msg.length)
        val ack = Mqtt.read(ByteArrayInputStream(byteArrayOf(0x20, 2, 0, 5)))
        assertEquals(5, Mqtt.connackCode(ack))
        val sub = Mqtt.subscribe(1, listOf("a/b"))
        assertEquals(0x82, sub[0].toInt() and 0xFF)
    }

    @Test
    fun trackerRecordsJobs() {
        val printing = PrinterInfo(PrintState.PRINTING, progress = 10.0, elapsedSec = 60, file = "a")
        val s1 = PrintTracker.step("p", null, printing, now)
        assertNotNull(s1.next)
        assertEquals(now - 60_000, s1.next!!.start)
        val s2 = PrintTracker.step("p", s1.next, printing.copy(state = PrintState.PAUSED), now + 1000)
        assertEquals(PrintState.PAUSED, s2.notify)
        // Görünmüyor: iş açık kalır.
        assertEquals(s2.next, PrintTracker.step("p", s2.next, null, now + 2000).next)
        val s3 = PrintTracker.step("p", s2.next, PrinterInfo(PrintState.FINISHED, progress = 100.0), now + 3_600_000)
        assertNull(s3.next)
        assertEquals(PrintState.FINISHED, s3.finished!!.result)
        assertEquals(3660L, s3.finished!!.seconds)
        // Boşa döndü, %100 değil: iptal sayılır.
        val s4 = PrintTracker.step("p", s1.next, PrinterInfo(PrintState.IDLE, progress = 40.0), now + 10_000)
        assertEquals(PrintState.CANCELLED, s4.finished!!.result)
        val json = PrintJob.listToJson(listOf(s3.finished!!, s4.finished!!))
        val back = PrintJob.listFromJson(json)
        assertEquals(2, back.size)
        val stats = PrintTracker.stats(back)
        assertEquals(1, stats.finished)
        assertEquals(3660L, stats.longestSec)
    }
}
