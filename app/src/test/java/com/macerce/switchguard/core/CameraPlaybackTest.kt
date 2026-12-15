package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class CameraPlaybackTest {
    private val ist = TimeZone.getTimeZone("Europe/Istanbul")
    private fun t(s: String) = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = ist }.parse(s)!!.time
    private val start = t("2026-12-15 10:15:00")
    private val end = t("2026-12-15 11:15:00")
    private fun cam(brand: CameraBrand, ch: Int = 1) = CameraConfig("x", "Kapı", brand, "192.168.1.64", user = "admin", channel = ch)

    @Test fun hikvisionTracksUrlUsesLocalTime() {
        assertEquals(
            "rtsp://admin:p%20w@192.168.1.64:554/Streaming/tracks/301?starttime=20261215T101500Z&endtime=20261215T111500Z",
            CameraPlayback.url(cam(CameraBrand.HIKVISION, 3), "p w", start, end, tz = ist),
        )
    }

    @Test fun dahuaAndUniviewUrls() {
        assertEquals(
            "rtsp://admin:x@192.168.1.64:554/cam/playback?channel=2&subtype=0&starttime=2026_12_15_10_15_00&endtime=2026_12_15_11_15_00",
            CameraPlayback.url(cam(CameraBrand.DAHUA, 2), "x", start, end, tz = ist),
        )
        assertEquals("rtsp://admin:x@192.168.1.64:554/c1/b${start / 1000}/e${end / 1000}/replay/", CameraPlayback.url(cam(CameraBrand.UNIVIEW), "x", start, end, tz = ist))
    }

    @Test fun remoteAddressUsedForPlayback() {
        val c = cam(CameraBrand.UNIVIEW).copy(remoteHost = "ev.example.net", remoteRtspPort = 8554)
        assertTrue(CameraPlayback.url(c, "x", start, end, remote = true, tz = ist)!!.startsWith("rtsp://admin:x@ev.example.net:8554/c1/"))
    }

    @Test fun customTemplateForNas() {
        val c = cam(CameraBrand.CUSTOM).copy(playbackUrl = "rtsp://nas.local:554/rec?ch=1&from={start:yyyy-MM-dd HH:mm:ss}&b={start_epoch}&e={end}")
        assertEquals("rtsp://admin:x@nas.local:554/rec?ch=1&from=2026-12-15 10:15:00&b=${start / 1000}&e=20261215T111500Z", CameraPlayback.url(c, "x", start, end, tz = ist))
        assertTrue(CameraPlayback.supported(c))
        assertFalse(CameraPlayback.searchable(c))
    }

    @Test fun supportMatrix() {
        assertTrue(CameraPlayback.supported(cam(CameraBrand.ONVIF)))
        assertNull(CameraPlayback.url(cam(CameraBrand.ONVIF), "", start, end))
        assertFalse(CameraPlayback.supported(cam(CameraBrand.TAPO)))
        assertTrue(CameraPlayback.searchable(cam(CameraBrand.HIKVISION)))
        assertEquals("20261215T071500Z", CameraPlayback.onvifClock(start))
    }

    @Test fun hikSearchParsingWithPaging() {
        val xml = """<CMSearchResult><responseStatusStrg>MORE</responseStatusStrg><matchList>
            <searchMatchItem><timeSpan><startTime>2026-12-15T10:00:00Z</startTime><endTime>2026-12-15T10:30:00Z</endTime></timeSpan></searchMatchItem>
            <searchMatchItem><timeSpan><startTime>2026-12-15T10:30:01+03:00</startTime><endTime>2026-12-15T11:00:00+03:00</endTime></timeSpan></searchMatchItem>
            </matchList></CMSearchResult>"""
        val (segs, more) = CameraPlayback.parseHikSearch(xml, ist)
        assertTrue(more)
        assertEquals(listOf(RecSegment(t("2026-12-15 10:00:00"), t("2026-12-15 10:30:00")), RecSegment(t("2026-12-15 10:30:01"), t("2026-12-15 11:00:00"))), segs)
        assertEquals(listOf(RecSegment(t("2026-12-15 10:00:00"), t("2026-12-15 11:00:00"))), CameraPlayback.merge(segs))
        assertTrue(CameraPlayback.hikSearchBody(2, start, end, 40, "ID", ist).contains("<trackID>201</trackID>"))
    }

    @Test fun dahuaFindParsing() {
        val text = "found=2\r\nitems[0].Channel=0\r\nitems[0].StartTime=2026-12-15 08:00:00\r\nitems[0].EndTime=2026-12-15 09:00:00\r\n" +
            "items[1].StartTime=2026-12-15 12:00:00\r\nitems[1].EndTime=2026-12-15 12:30:00\r\n"
        val segs = CameraPlayback.parseDahuaFind(text, ist)
        assertEquals(2, CameraPlayback.dahuaFoundCount(text))
        assertEquals(RecSegment(t("2026-12-15 12:00:00"), t("2026-12-15 12:30:00")), segs[1])
        assertEquals(t("2026-12-15 08:30:00"), CameraPlayback.nextRecorded(segs, t("2026-12-15 08:30:00")))
        assertEquals(t("2026-12-15 12:00:00"), CameraPlayback.nextRecorded(segs, t("2026-12-15 10:00:00")))
        assertNull(CameraPlayback.nextRecorded(segs, t("2026-12-15 13:00:00")))
    }

    @Test fun onvifReplayParsing() {
        val caps = "<tt:Extension><tt:Recording><tt:XAddr>http://ip/onvif/recording</tt:XAddr></tt:Recording><tt:Replay><tt:XAddr>http://ip/onvif/replay</tt:XAddr></tt:Replay></tt:Extension>"
        assertEquals("http://ip/onvif/replay", Onvif.parseXaddr(caps, "Replay"))
        assertEquals("http://ip/onvif/recording", Onvif.parseXaddr(caps, "Recording"))
        val recs = "<trc:RecordingItem><tt:RecordingToken>REC_1</tt:RecordingToken></trc:RecordingItem><trc:RecordingItem><tt:RecordingToken>REC_2</tt:RecordingToken></trc:RecordingItem>"
        assertEquals(listOf("REC_1", "REC_2"), Onvif.parseRecordingTokens(recs))
    }

    @Test fun folderAndTemplateSurviveJson() {
        val c = cam(CameraBrand.HIKVISION, 5).copy(group = "Depo NVR", playbackUrl = "rtsp://x/{start}")
        val back = CameraConfig.listFromJson(CameraConfig.listToJson(listOf(c))).single()
        assertEquals("Depo NVR", back.group)
        assertEquals("rtsp://x/{start}", back.playbackUrl)
        assertEquals(5, back.channel)
    }
}
