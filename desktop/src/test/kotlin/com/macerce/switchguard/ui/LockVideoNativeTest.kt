package com.macerce.switchguard.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/** Kapı kilidi canlı görüntüsünün FFmpeg yerel kitaplıkları Windows x64'te yüklenir; ulaşılamayan adres bağlantı hatası verir (çökme değil). */
class LockVideoNativeTest {
    @Test
    fun ffmpegLoadsAndFailsCleanlyOnUnreachableStream() {
        val version = org.bytedeco.ffmpeg.global.avutil.av_version_info().string
        assertTrue(version, version.isNotBlank())
        val g = org.bytedeco.javacv.FFmpegFrameGrabber("rtsp://127.0.0.1:1/none").apply {
            setOption("rtsp_transport", "tcp")
            setOption("timeout", "1000000")
        }
        val err = runCatching { g.start() }.exceptionOrNull()
        runCatching { g.release() }
        assertTrue("expected connection error, got $err", err is org.bytedeco.javacv.FFmpegFrameGrabber.Exception)
    }
}
