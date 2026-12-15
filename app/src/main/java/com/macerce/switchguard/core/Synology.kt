package com.macerce.switchguard.core

import org.json.JSONObject
import java.net.URLEncoder

/**
 * Synology Surveillance Station Web API: oturum (SYNO.API.Auth), kamera listesi, canlı RTSP adresi
 * (Camera.GetLiveViewPath) ve kayıtlar (Recording.List + Recording.Download MP4). Saf işlevler: ağ yok, test edilebilir.
 * Kamera kanalı = Surveillance Station kamera kimliği ([CameraConfig.channel]); kullanıcı/parola DSM hesabı.
 */
object Synology {
    data class Cam(val id: Int, val name: String)
    data class Rec(val id: Long, val startMs: Long, val endMs: Long, val mountId: Int)

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    /** NAS kök adresi; 5001/443 HTTPS. */
    fun base(host: String, port: Int): String {
        val https = port == 5001 || port == 443
        val scheme = if (https) "https" else "http"
        val def = if (https) 443 else 80
        return "$scheme://${host.trim()}" + if (port == def) "" else ":$port"
    }

    fun loginUrl(base: String, user: String, pass: String) =
        "$base/webapi/auth.cgi?api=SYNO.API.Auth&method=login&version=6&account=${enc(user)}&passwd=${enc(pass)}" +
            "&session=SurveillanceStation&format=sid"

    fun camerasUrl(base: String, sid: String) =
        "$base/webapi/entry.cgi?api=SYNO.SurveillanceStation.Camera&method=List&version=9&_sid=${enc(sid)}"

    fun liveViewUrl(base: String, camId: Int, sid: String) =
        "$base/webapi/entry.cgi?api=SYNO.SurveillanceStation.Camera&method=GetLiveViewPath&version=9&idList=$camId&_sid=${enc(sid)}"

    fun recordingsUrl(base: String, camId: Int, fromMs: Long, toMs: Long, offset: Int, sid: String) =
        "$base/webapi/entry.cgi?api=SYNO.SurveillanceStation.Recording&method=List&version=6&cameraIds=$camId" +
            "&fromTime=${fromMs / 1000}&toTime=${toMs / 1000}&offset=$offset&limit=$PAGE&_sid=${enc(sid)}"

    /** Kaydın [offsetMs]'ten başlayan MP4 akışı (adres .mp4 ile biter: oynatıcı dosya olarak açar). */
    fun downloadUrl(base: String, r: Rec, offsetMs: Long, sid: String) =
        "$base/webapi/entry.cgi/rec${r.id}.mp4?api=SYNO.SurveillanceStation.Recording&method=Download&version=6&id=${r.id}" +
            "&mountId=${r.mountId}&offsetTimeMs=${offsetMs.coerceAtLeast(0)}&_sid=${enc(sid)}"

    const val PAGE = 200

    /** API hatası; [code] Synology hata kodu. */
    class ApiException(val code: Int) : Exception(message(code))

    /** Oturum süresi doldu / geçersiz: yeniden giriş gerekir. */
    fun sessionExpired(code: Int) = code in setOf(105, 106, 107, 119)

    fun message(code: Int): String = when (code) {
        400 -> "Synology: wrong user name or password"
        401 -> "Synology: account disabled"
        402 -> "Synology: account has no Surveillance Station permission"
        403, 404, 406 -> "Synology: 2-step verification is on — use a separate account without it"
        407 -> "Synology: IP address blocked"
        105 -> "Synology: permission denied"
        117 -> "Synology: no Surveillance Station permission"
        else -> "Synology API $code"
    }

    private fun data(json: String): JSONObject {
        val o = JSONObject(json)
        if (!o.optBoolean("success")) throw ApiException(o.optJSONObject("error")?.optInt("code") ?: -1)
        return o.optJSONObject("data") ?: JSONObject()
    }

    fun parseSid(json: String): String = data(json).optString("sid").ifEmpty { throw ApiException(-1) }

    fun parseCameras(json: String): List<Cam> {
        val a = data(json).optJSONArray("cameras") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            if (o.optBoolean("deleted")) return@mapNotNull null
            val id = o.optInt("id", -1).takeIf { it >= 0 } ?: return@mapNotNull null
            Cam(id, o.optString("newName").ifBlank { o.optString("name") }.ifBlank { "Camera $id" })
        }
    }

    /** GetLiveViewPath yanıtından [camId]'nin RTSP adresi (kimlik + akış anahtarı gömülü). */
    fun parseRtsp(json: String, camId: Int): String? {
        val d = JSONObject(json).also { if (!it.optBoolean("success")) throw ApiException(it.optJSONObject("error")?.optInt("code") ?: -1) }
        val a = d.optJSONArray("data") ?: return null
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            if (o.optInt("id", -1) == camId) return o.optString("rtspPath").takeIf { it.startsWith("rtsp") }
        }
        return null
    }

    /** Kayıtlar ve toplam sayı. Sürüme göre dizi "recordings" ya da "events"; saatler UTC saniye. */
    fun parseRecordings(json: String): Pair<List<Rec>, Int> {
        val d = data(json)
        val a = d.optJSONArray("recordings") ?: d.optJSONArray("events")
        val list = if (a == null) emptyList() else (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val s = o.optLong("startTime", 0) * 1000
            val e = o.optLong("stopTime", 0) * 1000
            if (s <= 0 || e <= s) return@mapNotNull null
            Rec(o.optLong("id"), s, e, o.optInt("mountId", 0))
        }
        return list to d.optInt("total", list.size)
    }

    /** [ms]'yi içeren kayıt; yoksa ondan sonraki ilk kayıt. */
    fun pick(recs: List<Rec>, ms: Long): Rec? =
        recs.firstOrNull { ms >= it.startMs && ms < it.endMs } ?: recs.filter { it.startMs > ms }.minByOrNull { it.startMs }

    fun segments(recs: List<Rec>): List<RecSegment> = CameraPlayback.merge(recs.map { RecSegment(it.startMs, it.endMs) })
}
