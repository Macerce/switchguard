package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
}
