package com.macerce.switchguard.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Kayıtlı bir zaman aralığı (zaman çizelgesinde dolu gösterilir). */
data class RecSegment(val startMs: Long, val endMs: Long)

/**
 * Kayıttan izleme: kameranın hafıza kartı ya da bağlı olduğu DVR/NVR/NAS kaydı. Marka şablonları (Hikvision, Dahua,
 * Uniview RTSP oynatma adresleri), ONVIF Profile G (adres çalışma anında kameradan alınır) ve kullanıcının yazdığı
 * şablon ([CameraConfig.playbackUrl]). Saf işlevler: ağ yok, test edilebilir.
 *
 * Saatler: Hikvision ve Dahua adreslerindeki saat cihazın yerel saatidir (telefonla aynı saat diliminde varsayılır);
 * Uniview ve ONVIF UTC kullanır.
 */
object CameraPlayback {
    /** Bu kamera için kayıt adresi kurulabilir mi. */
    fun supported(c: CameraConfig): Boolean =
        c.playbackUrl.isNotBlank() || c.brand in setOf(CameraBrand.HIKVISION, CameraBrand.DAHUA, CameraBrand.UNIVIEW, CameraBrand.ONVIF, CameraBrand.SYNOLOGY)

    /** Kayıt aranabilir mi (zaman çizelgesinde dolu/boş aralıklar). */
    fun searchable(c: CameraConfig): Boolean = c.playbackUrl.isBlank() && c.brand in setOf(CameraBrand.HIKVISION, CameraBrand.DAHUA, CameraBrand.SYNOLOGY)

    /**
     * [startMs]–[endMs] arası kaydın RTSP adresi (kimlik gömülü). ONVIF'te null: adres GetReplayUri ile alınır.
     */
    fun url(c: CameraConfig, pass: String, startMs: Long, endMs: Long, remote: Boolean = false, tz: TimeZone = TimeZone.getDefault()): String? {
        val useRemote = remote && c.remoteHost.isNotBlank()
        val host = if (useRemote) c.remoteHost.trim() else c.host.trim()
        val port = if (useRemote && c.remoteRtspPort > 0) c.remoteRtspPort else c.rtspPort
        if (c.playbackUrl.isNotBlank()) {
            val filled = fill(c.playbackUrl.trim(), startMs, endMs, tz)
            return CameraUrls.withAuth(if (c.host.isNotBlank()) CameraUrls.rebase(filled, host, port, useRemote) else filled, c.user, pass)
        }
        val base = "rtsp://" + CameraUrls.auth(c.user, pass) + "$host:$port"
        val ch = c.channel
        return when (c.brand) {
            CameraBrand.HIKVISION -> "$base/Streaming/tracks/${ch}01?starttime=${fmt(startMs, HIK, tz)}&endtime=${fmt(endMs, HIK, tz)}"
            CameraBrand.DAHUA -> "$base/cam/playback?channel=$ch&subtype=0&starttime=${fmt(startMs, DAHUA_URL, tz)}&endtime=${fmt(endMs, DAHUA_URL, tz)}"
            CameraBrand.UNIVIEW -> "$base/c$ch/b${startMs / 1000}/e${endMs / 1000}/replay/"
            else -> null
        }
    }

    /**
     * Kullanıcı şablonundaki yer tutucular: {start} {end} (yyyyMMdd'T'HHmmss'Z', yerel saat), {start_utc} {end_utc},
     * {start_epoch} {end_epoch} (saniye), {start:DESEN} {end:DESEN} (Java tarih deseni, yerel saat).
     */
    fun fill(template: String, startMs: Long, endMs: Long, tz: TimeZone = TimeZone.getDefault()): String {
        val utc = TimeZone.getTimeZone("UTC")
        var s = template
            .replace("{start}", fmt(startMs, HIK, tz)).replace("{end}", fmt(endMs, HIK, tz))
            .replace("{start_utc}", fmt(startMs, HIK, utc)).replace("{end_utc}", fmt(endMs, HIK, utc))
            .replace("{start_epoch}", (startMs / 1000).toString()).replace("{end_epoch}", (endMs / 1000).toString())
        s = Regex("\\{(start|end):([^}]+)\\}").replace(s) { m ->
            runCatching { fmt(if (m.groupValues[1] == "start") startMs else endMs, m.groupValues[2], tz) }.getOrDefault(m.value)
        }
        return s
    }

    /** ONVIF oynatma (RTSP PLAY "Range: clock=") başlangıcı, UTC. */
    fun onvifClock(ms: Long): String = fmt(ms, HIK, TimeZone.getTimeZone("UTC"))

    // --- Hikvision ISAPI kayıt arama ---

    fun hikSearchBody(channel: Int, startMs: Long, endMs: Long, position: Int, id: String, tz: TimeZone = TimeZone.getDefault()): String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?><CMSearchDescription><searchID>$id</searchID>" +
            "<trackList><trackID>${channel}01</trackID></trackList><timeSpanList><timeSpan>" +
            "<startTime>${fmt(startMs, ISO_Z, tz)}</startTime><endTime>${fmt(endMs, ISO_Z, tz)}</endTime>" +
            "</timeSpan></timeSpanList><maxResults>100</maxResults><searchResultPostion>$position</searchResultPostion>" +
            "<metadataList><metadataDescriptor>//recordType.meta.std-cgi.com</metadataDescriptor></metadataList></CMSearchDescription>"

    /** Sonuç: aralıklar ve "daha var mı" (responseStatusStrg MORE). */
    fun parseHikSearch(xml: String, tz: TimeZone = TimeZone.getDefault()): Pair<List<RecSegment>, Boolean> {
        val segs = Regex("<(?:\\w+:)?timeSpan>(.*?)</(?:\\w+:)?timeSpan>", RegexOption.DOT_MATCHES_ALL).findAll(xml).mapNotNull { m ->
            val body = m.groupValues[1]
            val s = tag(body, "startTime")?.let { parseIso(it, tz) } ?: return@mapNotNull null
            val e = tag(body, "endTime")?.let { parseIso(it, tz) } ?: return@mapNotNull null
            if (e > s) RecSegment(s, e) else null
        }.toList()
        val more = tag(xml, "responseStatusStrg")?.equals("MORE", ignoreCase = true) == true
        return segs to more
    }

    /**
     * ISO saat. Sonu "Z" ise Hikvision'da çoğunlukla cihazın yerel saatidir: [tz] ile okunur. "+03:00" gibi
     * fark yazılıysa o kullanılır.
     */
    fun parseIso(s: String, tz: TimeZone = TimeZone.getDefault()): Long? {
        val t = s.trim()
        val m = Regex("^(\\d{4}-\\d{2}-\\d{2})[T ](\\d{2}:\\d{2}:\\d{2})(?:\\.\\d+)?(Z|[+-]\\d{2}:?\\d{2})?$").find(t) ?: return null
        val base = m.groupValues[1] + "T" + m.groupValues[2]
        val off = m.groupValues[3]
        return runCatching {
            if (off.isEmpty() || off == "Z") SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = tz }.parse(base)!!.time
            else SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).parse(base + off.replace(":", ""))!!.time
        }.getOrNull()
    }

    // --- Dahua mediaFileFind.cgi ---

    fun dahuaTime(ms: Long, tz: TimeZone = TimeZone.getDefault()): String = fmt(ms, "yyyy-MM-dd HH:mm:ss", tz)

    /** findNextFile yanıtı (items[n].StartTime=..., items[n].EndTime=...). */
    fun parseDahuaFind(text: String, tz: TimeZone = TimeZone.getDefault()): List<RecSegment> {
        val start = HashMap<Int, Long>()
        val end = HashMap<Int, Long>()
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).apply { timeZone = tz }
        for (line in text.lineSequence()) {
            val m = Regex("^items\\[(\\d+)]\\.(StartTime|EndTime)=(.+)$").find(line.trim()) ?: continue
            val t = runCatching { df.parse(m.groupValues[3].trim())!!.time }.getOrNull() ?: continue
            val i = m.groupValues[1].toInt()
            if (m.groupValues[2] == "StartTime") start[i] = t else end[i] = t
        }
        return start.keys.sorted().mapNotNull { i -> end[i]?.takeIf { it > start[i]!! }?.let { RecSegment(start[i]!!, it) } }
    }

    fun dahuaFoundCount(text: String): Int = Regex("found=(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    /** Üst üste binen ya da [gapMs]'den yakın aralıkları birleştirir. */
    fun merge(segments: List<RecSegment>, gapMs: Long = 2_000): List<RecSegment> {
        val out = ArrayList<RecSegment>()
        for (s in segments.sortedBy { it.startMs }) {
            val last = out.lastOrNull()
            if (last != null && s.startMs <= last.endMs + gapMs) out[out.size - 1] = RecSegment(last.startMs, maxOf(last.endMs, s.endMs))
            else out += s
        }
        return out
    }

    /** [ms] kayıtlı mı; değilse sonraki kaydın başı (yoksa null). Kayıt boşluklarını atlamak için. */
    fun nextRecorded(segments: List<RecSegment>, ms: Long): Long? {
        for (s in segments.sortedBy { it.startMs }) {
            if (ms in s.startMs until s.endMs) return ms
            if (s.startMs > ms) return s.startMs
        }
        return null
    }

    private const val HIK = "yyyyMMdd'T'HHmmss'Z'"
    private const val ISO_Z = "yyyy-MM-dd'T'HH:mm:ss'Z'"
    private const val DAHUA_URL = "yyyy_MM_dd_HH_mm_ss"

    private fun fmt(ms: Long, pattern: String, tz: TimeZone): String =
        SimpleDateFormat(pattern, Locale.US).apply { timeZone = tz }.format(Date(ms))

    private fun tag(xml: String, name: String): String? =
        Regex("<(?:\\w+:)?$name\\b[^>]*>(.*?)</(?:\\w+:)?$name>", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)?.trim()
}
