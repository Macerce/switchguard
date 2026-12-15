package androidx.media3.exoplayer.rtsp

import androidx.media3.common.C
import org.junit.Assert.assertEquals
import org.junit.Test

/** Kameraların standart dışı Range değerleri canlı yayını durdurmamalı (Uniview "npt=0Z-"). */
class RtspSessionTimingLenientTest {

    private fun parse(s: String) = RtspSessionTiming.parseTiming(s)

    @Test fun standardValues() {
        assertEquals(0L, parse("npt=0-").startTimeMs)
        assertEquals(C.TIME_UNSET, parse("npt=0.000-").stopTimeMs)
        assertEquals(10_000L, parse("npt=0-10").stopTimeMs)
        assertEquals(0L, parse("npt=now-").startTimeMs)
        assertEquals(0L, parse("npt:0.0-").startTimeMs)
    }

    @Test fun nonStandardValuesAreLive() {
        for (s in listOf("npt=0Z-", "npt=0.000Z-", " npt = 0 - ", "clock=20261215T203800Z-", "npt=-", "", "garbage", "npt=5-1")) {
            val t = parse(s)
            assertEquals("start for '$s'", true, t.startTimeMs >= 0)
            assertEquals("stop for '$s'", C.TIME_UNSET, t.stopTimeMs)
        }
    }
}
