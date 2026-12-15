package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class SynologyTest {
    @Test fun sidAndErrors() {
        assertEquals("abc", Synology.parseSid("""{"data":{"sid":"abc"},"success":true}"""))
        val e = runCatching { Synology.parseSid("""{"error":{"code":400},"success":false}""") }.exceptionOrNull()
        assertTrue(e is Synology.ApiException && e.code == 400)
    }

    @Test fun cameras() {
        val l = Synology.parseCameras("""{"data":{"cameras":[{"id":3,"newName":"Bahçe"},{"id":4,"name":"Kapı"},{"id":5,"newName":"X","deleted":true}]},"success":true}""")
        assertEquals(listOf(Synology.Cam(3, "Bahçe"), Synology.Cam(4, "Kapı")), l)
    }

    @Test fun liveRtsp() {
        val j = """{"data":[{"id":14,"rtspPath":"rtsp://admin:k1@10.0.0.9:554/Sms=14.unicast"},{"id":15,"rtspPath":"rtsp://admin:k2@10.0.0.9:554/Sms=15.unicast"}],"success":true}"""
        assertEquals("rtsp://admin:k2@10.0.0.9:554/Sms=15.unicast", Synology.parseRtsp(j, 15))
        assertNull(Synology.parseRtsp(j, 16))
    }

    @Test fun recordingsBothShapes() {
        val (a, t) = Synology.parseRecordings("""{"data":{"total":2,"recordings":[{"id":1,"startTime":1000,"stopTime":1600},{"id":2,"startTime":1600,"stopTime":2200,"mountId":3}]},"success":true}""")
        assertEquals(2, t)
        assertEquals(Synology.Rec(2, 1_600_000, 2_200_000, 3), a[1])
        val (b, _) = Synology.parseRecordings("""{"data":{"events":[{"id":9,"startTime":5,"stopTime":9}],"total":1},"success":true}""")
        assertEquals(1, b.size)
        assertEquals(listOf(RecSegment(1_000_000, 2_200_000)), Synology.segments(a))
    }

    @Test fun pickAndUrl() {
        val recs = listOf(Synology.Rec(1, 1000, 2000, 0), Synology.Rec(2, 5000, 6000, 0))
        assertEquals(1L, Synology.pick(recs, 1500)?.id)
        assertEquals(2L, Synology.pick(recs, 3000)?.id)
        assertNull(Synology.pick(recs, 7000))
        val u = Synology.downloadUrl("http://nas:5000", recs[1], 1234, "s i")
        assertTrue(u.startsWith("http://nas:5000/webapi/entry.cgi/rec2.mp4?"))
        assertTrue(u.contains("offsetTimeMs=1234") && u.contains("_sid=s%20i"))
        assertEquals("https://nas", Synology.base("nas", 443))
        assertEquals("https://nas:5001", Synology.base("nas", 5001))
    }

    @Test fun rtspFallbackPath() {
        val c = CameraConfig("x", "c", CameraBrand.SYNOLOGY, "10.0.0.9", user = "u", channel = 7)
        assertEquals("rtsp://u:p@10.0.0.9:554/Sms=7.unicast", CameraUrls.rtsp(c, "p", StreamQuality.MAIN))
        assertTrue(CameraPlayback.supported(c) && CameraPlayback.searchable(c))
    }

    @Test fun quickConnectId() {
        assertEquals("myhome", Synology.qcId("myhome"))
        assertEquals("myhome", Synology.qcId("https://quickconnect.to/myhome/"))
        assertEquals("my-home", Synology.qcId("my-home.quickconnect.to"))
        assertEquals(null, Synology.qcId("192.168.1.20"))
        assertEquals(null, Synology.qcId("nas.example.com"))
        val body = Synology.qcBody("myhome", "get_server_info", Synology.QC_HTTPS)
        assertTrue(body.contains("\"serverID\":\"myhome\"") && body.contains("\"id\":\"dsm_https\""))
        assertTrue(Synology.qcBody("myhome", "request_tunnel", Synology.QC_HTTP, "tr").contains("\"location\":\"tr\""))
        assertEquals(listOf("tw1.quickconnect.to"), Synology.qcSites("""{"errno":4,"suberrno":2,"sites":["tw1.quickconnect.to"]}"""))
        assertEquals(emptyList<String>(), Synology.qcSites("""{"errno":0}"""))
    }

    @Test fun quickConnectInfoAndTunnel() {
        val info = Synology.parseQcInfo("""[
          {"command":"get_server_info","errno":0,"env":{"control_host":"usc.quickconnect.to","relay_region":"us"},
           "server":{"serverID":"123456","ddns":"NULL","fqdn":"nas.example.com","external":{"ip":"88.1.2.3"},
             "interface":[{"ip":"192.168.1.20"},{"ip":"169.254.1.1"}]},
           "service":{"port":5001,"ext_port":50551}},
          {"command":"get_server_info","errno":0,"server":{"serverID":"123456","ddns":"NULL","fqdn":"nas.example.com",
             "external":{"ip":"88.1.2.3"},"interface":[{"ip":"192.168.1.20"}]},
           "service":{"port":5000,"ext_port":50550}}]""")
        assertEquals("123456", info.serverId)
        assertEquals("usc.quickconnect.to", info.controlHost)
        assertEquals(Synology.QcCand("http://192.168.1.20:5000", lan = true), info.cands.first())
        assertTrue(info.cands.any { it.base == "https://nas.example.com:50551" })
        assertTrue(info.cands.any { it.base == "http://88.1.2.3:50550" })
        val relay = Synology.parseQcTunnel("""[{"errno":0,"env":{"relay_region":"us"},
            "service":{"relay_ip":"89.187.18.191","relay_port":2905,"relay_dn":"usr5.a.b.quickconnect.to"}}]""", "myhome")
        assertEquals("https://myhome.us5.quickconnect.to", relay.first().base)
        assertTrue(relay.all { it.relay })
        assertTrue(relay.any { it.base == "https://89.187.18.191:2905" && it.tlsName == "usr5.a.b.quickconnect.to" })
        assertThrows(IllegalStateException::class.java) { Synology.parseQcInfo("""[{"errno":4},{"errno":4}]""") }
    }

    @Test fun quickConnectHttpRelayAndMjpeg() {
        val r = Synology.parseQcTunnel("""{"errno":0,"service":{"relay_ip":"1.2.3.4","relay_port":2906,"relay_dn":"usr5.a.quickconnect.to"}}""", "x", https = false)
        assertEquals(listOf(Synology.QcCand("http://1.2.3.4:2906", relay = true)), r)
        val live = """{"success":true,"data":[{"id":14,"mjpegHttpPath":"http://10.13.13.9:5000/webapi/entry.cgi?api=SYNO.SurveillanceStation.VideoStreaming&version=1&method=Stream&format=mjpeg&cameraId=14&StmKey=\"faaa\""}]}"""
        assertEquals("https://x.us5.quickconnect.to/webapi/entry.cgi?api=SYNO.SurveillanceStation.VideoStreaming&version=1&method=Stream&format=mjpeg&cameraId=14&StmKey=%22faaa%22&_sid=S",
            Synology.parseMjpeg(live, 14, "https://x.us5.quickconnect.to", "S"))
        assertNull(Synology.parseMjpeg(live, 15, "b", "S"))
    }

    @Test fun quickConnectRelayInServerInfo() {
        // Gerçek yanıt biçimi (kısaltılmış): aktarma adı ve portu get_server_info içinde.
        fun o(port: Int, relay: Int) = """{"errno":0,"env":{"control_host":"dec.quickconnect.to","relay_region":"de8"},
            "server":{"serverID":"089291515","ddns":"NULL","fqdn":"NULL","external":{"ip":"5.27.31.23"},"interface":[{"ip":"192.168.1.172"}]},
            "service":{"port":$port,"ext_port":0,"relay_ip":"macerce.de8.quickconnect.to","relay_dn":"macerce.de8.quickconnect.to","relay_port":$relay},
            "smartdns":{"host":"MACERCE.direct.quickconnect.to","lan":["192-168-1-172.MACERCE.direct.quickconnect.to"]}}"""
        val info = Synology.parseQcInfo("[${o(5001, 2443)},${o(5000, 2080)}]")
        assertEquals("089291515", info.serverId)
        assertEquals(Synology.QcCand("http://192.168.1.172:5000", lan = true), info.cands.first { !it.base.startsWith("https://192-") })
        val relays = info.cands.filter { it.relay }.map { it.base }
        assertEquals("https://macerce.de8.quickconnect.to", relays.first())
        assertTrue("https://macerce.de8.quickconnect.to:2443" in relays && "http://macerce.de8.quickconnect.to:2080" in relays)
        assertTrue(info.cands.indexOfFirst { it.relay } > info.cands.indexOfFirst { it.base == "http://5.27.31.23:5000" })
    }

    @Test fun quickConnectPing() {
        // md5("123456") = e10adc3949ba59abbe56e057f20f883e
        assertTrue(Synology.pingOk("""{"success":true,"ezid":"e10adc3949ba59abbe56e057f20f883e"}""", "123456"))
        assertTrue(!Synology.pingOk("""{"success":true,"ezid":"00"}""", "123456"))
        assertTrue(!Synology.pingOk("<html>", "123456"))
    }
}
