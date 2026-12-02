package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacesCamerasAccessTest {
    // ---- Mekânlar ----

    @Test fun siteJsonRoundTrip() {
        val s = Site("s1", "Ev", SiteKind.HOME,
            rooms = listOf(PlanRoom("a1", 0f, 0f, 4f, 3f, RoomStyle.TILE)),
            doors = listOf(PlanDoor(2f, 0f, false, 1.2f)),
            pins = listOf(PlanPin("dev1", 1.5f, 1.5f), PlanPin("cam:x", 3f, 2f)))
        val back = Site.listFromJson(Site.listToJson(listOf(s)))
        assertEquals(listOf(s), back)
    }

    @Test fun roomsSnapToGridAndMinimumSize() {
        val s = Site("s", "x").putRoom(PlanRoom("a", 0.3f, 1.26f, 0.2f, 3.7f))
        val r = s.room("a")!!
        assertEquals(0.5f, r.x); assertEquals(1.5f, r.y); assertEquals(Site.MIN_SIZE, r.w); assertEquals(3.5f, r.h)
    }

    @Test fun doorTogglesOnNearestWall() {
        val s = Site("s", "x").putRoom(PlanRoom("a", 0f, 0f, 4f, 4f))
        val withDoor = s.toggleDoorNear(2f, 0.2f)
        assertEquals(1, withDoor.doors.size)
        val d = withDoor.doors[0]
        assertFalse(d.vertical); assertEquals(0f, d.y); assertEquals(2f, d.x)
        assertTrue(withDoor.toggleDoorNear(2f, 0.1f).doors.isEmpty())
        // Duvardan uzak dokunuş kapı eklemez.
        assertTrue(s.toggleDoorNear(2f, 2f).doors.isEmpty())
    }

    @Test fun removingRoomDropsItsPinsAndPruneDropsDeletedAreas() {
        val s = Site("s", "x").putRoom(PlanRoom("a", 0f, 0f, 4f, 4f)).putRoom(PlanRoom("b", 4f, 0f, 4f, 4f))
            .putPin("d1", 1f, 1f).putPin("d2", 5f, 1f)
        val r = s.removeRoom("a")
        assertEquals(listOf("d2"), r.pins.map { it.deviceId })
        assertEquals(listOf("b"), Site.prune(listOf(s), setOf("b"))[0].areaIds)
    }

    @Test fun rotateFourTimesIsIdentity() {
        val s = Site("s", "x", rooms = listOf(PlanRoom("a", 0f, 0f, 6f, 4f), PlanRoom("b", 6f, 0f, 2f, 4f)),
            doors = listOf(PlanDoor(6f, 2f, true)), pins = listOf(PlanPin("d", 1f, 1f)))
        val once = s.rotated()
        assertEquals(4f, once.room("a")!!.w); assertEquals(6f, once.room("a")!!.h)
        assertTrue(once.doors[0].vertical.not())
        assertEquals(s, s.rotated().rotated().rotated().rotated())
    }

    @Test fun templatesBuildAreasWithoutOverlap() {
        for (t in listOf(SiteTemplates.HOME, SiteTemplates.WORK)) {
            var n = 0
            val (site, cats) = SiteTemplates.build(t, Site("s", "x"), { it }, { "id${n++}" })
            assertEquals(t.rooms.size, cats.size)
            assertEquals(t.rooms.size, site.rooms.size)
            for (a in site.rooms) for (b in site.rooms) if (a !== b) {
                val ov = overlap(a.x, a.right, b.x, b.right) * overlap(a.y, a.bottom, b.y, b.bottom)
                assertEquals("${a.areaId}/${b.areaId}", 0f, ov)
            }
            assertTrue(site.doors.isNotEmpty())
        }
    }

    @Test fun styleGuessFromName() {
        assertEquals(RoomStyle.GRASS, Site.styleFor("Arka bahçe"))
        assertEquals(RoomStyle.PAVED, Site.styleFor("Otopark"))
        assertEquals(RoomStyle.CONCRETE, Site.styleFor("Depo"))
        assertEquals(RoomStyle.TILE, Site.styleFor("Kitchen"))
        assertEquals(RoomStyle.ROOM, Site.styleFor("Ali'nin odası"))
    }

    // ---- Kameralar ----

    private fun cam(brand: CameraBrand, ch: Int = 1) = CameraConfig("c", "Kapı", brand, "192.168.1.20", user = "admin", channel = ch)

    @Test fun brandRtspTemplates() {
        assertEquals("rtsp://admin:p%40ss@192.168.1.20:554/Streaming/Channels/101", CameraUrls.rtsp(cam(CameraBrand.HIKVISION), "p@ss", StreamQuality.MAIN))
        assertEquals("rtsp://admin:x@192.168.1.20:554/Streaming/Channels/302", CameraUrls.rtsp(cam(CameraBrand.HIKVISION, 3), "x", StreamQuality.SUB))
        assertEquals("rtsp://admin:x@192.168.1.20:554/cam/realmonitor?channel=2&subtype=1", CameraUrls.rtsp(cam(CameraBrand.DAHUA, 2), "x", StreamQuality.SUB))
        assertEquals("rtsp://admin:x@192.168.1.20:554/h264Preview_01_main", CameraUrls.rtsp(cam(CameraBrand.REOLINK), "x", StreamQuality.MAIN))
        assertEquals("rtsp://admin:x@192.168.1.20:554/stream2", CameraUrls.rtsp(cam(CameraBrand.TAPO), "x", StreamQuality.SUB))
        assertEquals("rtsp://admin:x@192.168.1.20:554/unicast/c1/s0/live", CameraUrls.rtsp(cam(CameraBrand.UNIVIEW), "x", StreamQuality.MAIN))
    }

    @Test fun remoteAddressReplacesHostAndPorts() {
        val c = cam(CameraBrand.HIKVISION).copy(remoteHost = "ev.example.net", remoteRtspPort = 8554, remoteHttpPort = 8080)
        assertEquals("rtsp://admin:x@ev.example.net:8554/Streaming/Channels/101", CameraUrls.rtsp(c, "x", StreamQuality.MAIN, remote = true))
        assertEquals("http://ev.example.net:8080/ISAPI/Streaming/channels/101/picture", CameraUrls.snapshot(c, "x", remote = true))
        val o = CameraConfig("o", "o", CameraBrand.ONVIF, "10.0.0.5", user = "u", url = "rtsp://10.0.0.5:554/onvif1", remoteHost = "100.64.1.2")
        assertEquals("rtsp://u:pw@100.64.1.2:554/onvif1", CameraUrls.rtsp(o, "pw", StreamQuality.MAIN, remote = true))
        assertEquals("rtsp://u:pw@10.0.0.5:554/onvif1", CameraUrls.rtsp(o, "pw", StreamQuality.MAIN, remote = false))
    }

    @Test fun withAuthDoesNotDuplicateAndMaskHides() {
        assertEquals("rtsp://a:b@h/x", CameraUrls.withAuth("rtsp://a:b@h/x", "u", "p"))
        assertEquals("rtsp://u:p@h:554/x?y=1", CameraUrls.withAuth("rtsp://h:554/x?y=1", "u", "p"))
        assertEquals("rtsp://u:•••@h/x", CameraUrls.masked("rtsp://u:secret@h/x"))
    }

    @Test fun cameraJsonRoundTrip() {
        val c = cam(CameraBrand.ONVIF).copy(url = "rtsp://x", ptz = true, ptzUrl = "http://h/onvif/ptz", remoteHost = "r", remoteRtspPort = 1)
        assertEquals(listOf(c), CameraConfig.listFromJson(CameraConfig.listToJson(listOf(c))))
    }

    @Test fun onvifParsing() {
        val probe = """<SOAP-ENV:Envelope><SOAP-ENV:Body><d:ProbeMatches><d:ProbeMatch><d:Scopes>onvif://www.onvif.org/name/IPC%20Bahce onvif://www.onvif.org/hardware/DS-2CD</d:Scopes>
            <d:XAddrs>http://[fe80::1]/onvif/device_service http://192.168.1.64/onvif/device_service</d:XAddrs></d:ProbeMatch></d:ProbeMatches></SOAP-ENV:Body></SOAP-ENV:Envelope>"""
        val f = Onvif.parseProbeMatch(probe).single()
        assertEquals("192.168.1.64", f.host); assertEquals("IPC Bahce", f.name)
        val profiles = """<trt:GetProfilesResponse><trt:Profiles token="Profile_1" fixed="true"><tt:Name>main</tt:Name><tt:VideoEncoderConfiguration><tt:Resolution><tt:Width>2560</tt:Width><tt:Height>1440</tt:Height></tt:Resolution></tt:VideoEncoderConfiguration><tt:PTZConfiguration token="ptz0"/></trt:Profiles>
            <trt:Profiles token="Profile_2"><tt:Name>sub</tt:Name><tt:Resolution><tt:Width>640</tt:Width><tt:Height>360</tt:Height></tt:Resolution></trt:Profiles></trt:GetProfilesResponse>"""
        val ps = Onvif.parseProfiles(profiles)
        assertEquals(2, ps.size)
        assertEquals("Profile_1", Onvif.pick(ps, true)!!.token)
        assertTrue(Onvif.pick(ps, true)!!.hasPtz)
        assertEquals("Profile_2", Onvif.pick(ps, false)!!.token)
        assertEquals("rtsp://h/a?b=1&c=2", Onvif.parseUri("<trt:MediaUri><tt:Uri>rtsp://h/a?b=1&amp;c=2</tt:Uri></trt:MediaUri>"))
        val caps = "<tds:Capabilities><tt:Media><tt:XAddr>http://h/onvif/Media</tt:XAddr></tt:Media><tt:PTZ><tt:XAddr>http://h/onvif/PTZ</tt:XAddr></tt:PTZ></tds:Capabilities>"
        assertEquals("http://h/onvif/Media" to "http://h/onvif/PTZ", Onvif.parseCaps(caps))
        assertNotNull(Onvif.parseFault("<s:Fault><s:Reason><s:Text>Sender not Authorized</s:Text></s:Reason></s:Fault>"))
        assertNull(Onvif.parseFault(caps))
    }

    @Test fun onvifPasswordDigest() {
        // Bilinen örnek: nonce "LKqI6G/AikKCQrN0zqZFlg==", created "2010-09-16T07:50:45Z", parola "userpassword".
        val nonce = java.util.Base64.getDecoder().decode("LKqI6G/AikKCQrN0zqZFlg==")
        val created = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'").apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.parse("2010-09-16T07:50:45Z")!!
        val header = Onvif.security("user", "userpassword", created, nonce)
        assertTrue(header, header.contains("tuOSpGlFlIXsozq4HFNeeGeFLEI="))
    }

    @Test fun httpDigestRfcExample() {
        // RFC 2617 3.5 örneği.
        val ch = HttpDigest.parse("""Digest realm="testrealm@host.com", qop="auth,auth-int", nonce="dcd98b7102dd2f0e8b11d0f600bfb0c093", opaque="5ccc069c403ebaf9f0171e9517f40e41"""")!!
        val auth = HttpDigest.authorization(ch, "GET", "/dir/index.html", "Mufasa", "Circle Of Life", "0a4f113b")
        assertTrue(auth, auth.contains("response=\"6629fae49393a05397450978507c4ef1\""))
        assertNull(HttpDigest.parse("Basic realm=\"x\""))
    }

    // ---- Kapı / panjur ----

    @Test fun shutterPlanAndPosition() {
        assertNull(AccessLogic.plan(50, 50, 20))
        val up = AccessLogic.plan(0, 50, 20)!!
        assertTrue(up.up); assertEquals(10f, up.seconds, 0.01f)
        // Uca giderken %10 fazla çalışır.
        assertEquals(20f * 0.5f + 2f, AccessLogic.plan(50, 0, 20)!!.seconds, 0.01f)
        assertEquals(75, AccessLogic.positionAfter(50, true, 5_000, 20))
        assertEquals(0, AccessLogic.positionAfter(10, false, 60_000, 20))
    }

    @Test fun accessStateFromSensorAndOffline() {
        val a = AccessDevice("g", "Garaj", AccessKind.GARAGE_DOOR, RelayRef("r1"), sensor = "s1")
        val relay = DeviceSnapshot("r1", "R", true, mapOf(0 to false))
        val open = DeviceSnapshot("s1", "S", true, emptyMap(), sensors = mapOf(SensorKind.DOOR to 1.0))
        assertEquals(AccessState.OPEN, AccessLogic.state(a, mapOf("r1" to relay, "s1" to open), false))
        assertEquals(AccessState.CLOSED, AccessLogic.state(a, mapOf("r1" to relay, "s1" to open.copy(sensors = mapOf(SensorKind.DOOR to 0.0))), false))
        assertEquals(AccessState.OFFLINE, AccessLogic.state(a, mapOf("r1" to relay.copy(online = false)), false))
        assertEquals(AccessState.MOVING, AccessLogic.state(a, mapOf("r1" to relay), true))
        assertEquals(listOf(a), AccessDevice.listFromJson(AccessDevice.listToJson(listOf(a))))
    }
}
