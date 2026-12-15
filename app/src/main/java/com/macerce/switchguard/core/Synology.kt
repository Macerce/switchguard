package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest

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

    /**
     * Canlı MJPEG adresi (VideoStreaming, HTTP üzerinden): QuickConnect aktarma sunucusundan da geçer. NAS'ın yazdığı
     * sunucu kısmı [base] ile değiştirilir, oturum eklenir.
     */
    fun parseMjpeg(json: String, camId: Int, base: String, sid: String): String? {
        val a = JSONObject(json).optJSONArray("data") ?: return null
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            if (o.optInt("id", -1) != camId) continue
            val p = o.optString("mjpegHttpPath").takeIf { it.startsWith("http") } ?: return null
            val path = p.substringAfter("://").let { r -> r.substring(r.indexOf('/').coerceAtLeast(0)) }.replace("\"", "%22")
            return "$base$path&_sid=$sid"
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

    // --- QuickConnect (Synology'nin uzaktan erişim hizmeti; belgesiz, tersine mühendislikle bilinen protokol) ---

    /** QuickConnect kimliği mi: "kimlik", "quickconnect.to/kimlik" ya da "kimlik.quickconnect.to"; IP/alan adı değilse. */
    fun qcId(host: String): String? {
        var h = host.trim().removePrefix("https://").removePrefix("http://").trimEnd('/')
        h = h.substringAfter("quickconnect.to/", h).removeSuffix(".quickconnect.to")
        return h.takeIf { Regex("^[A-Za-z][A-Za-z0-9-]{1,62}$").matches(it) }
    }

    const val QC_GLOBAL = "https://global.quickconnect.to/Serv.php"

    /** Synology uygulamalarının (DS cam) kullandığı servis kimlikleri. */
    const val QC_HTTPS = "dsm_https"
    const val QC_HTTP = "dsm"

    /** get_server_info / request_tunnel istek gövdesi (DS cam ile aynı: tek nesne, servis başına bir istek). */
    fun qcBody(id: String, command: String, svc: String, location: String = ""): String = JSONObject()
        .put("version", 1).put("command", command).put("serverID", id).put("id", svc).apply {
            if (command == "request_tunnel") put("location", location).put("platform", "Android") else put("get_ca_fingerprints", true)
        }.toString()

    /** Genel sunucu bu kimliği bölge sunucusuna yönlendirdiyse (errno≠0 + "sites") o sunucuların adları. */
    fun qcSites(json: String): List<String> = runCatching {
        val o = JSONObject(json)
        if (o.optInt("errno", -1) == 0) return emptyList()
        val a = o.optJSONArray("sites") ?: return emptyList()
        (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

    /** Denenecek adres; [lan] yerel ağdaysa RTSP de doğrudan çalışır, [relay] Synology aktarma sunucusu. */
    data class QcCand(val base: String, val lan: Boolean = false, val relay: Boolean = false, val tlsName: String? = null)

    class QcInfo(val serverId: String, val cands: List<QcCand>, val controlHost: String?)

    private fun lanIp(ip: String) = Regex("^(10\\.|192\\.168\\.|172\\.(1[6-9]|2\\d|3[01])\\.|127\\.)").containsMatchIn(ip)

    private fun objs(json: String): List<JSONObject> {
        val t = json.trim()
        val out = if (t.startsWith("{")) listOf(JSONObject(t)) else JSONArray(t).let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) } }
        if (out.none { it.optInt("errno", -1) == 0 }) throw IllegalStateException("QuickConnect: " +
            (out.firstOrNull()?.let { "errno ${it.optInt("errno")}" } ?: "empty"))
        return out.filter { it.optInt("errno", -1) == 0 }
    }

    /** get_server_info yanıtından aday adresler, öncelik sırasıyla (önce yerel ağ, sonra alan adları, sonra dış IP). */
    fun parseQcInfo(json: String): QcInfo {
        val list = objs(json)
        val http = list.firstOrNull { it.optJSONObject("service")?.optString("id") == QC_HTTP }
            ?: list.firstOrNull { it.optJSONObject("service")?.optInt("port") == 5000 } ?: list.last()
        val https = list.firstOrNull { it != http } ?: http
        val srv = http.optJSONObject("server") ?: JSONObject()
        fun ports(o: JSONObject): List<Int> {
            val s = o.optJSONObject("service") ?: return emptyList()
            return listOf(s.optInt("port"), s.optInt("ext_port")).filter { it > 0 }.distinct()
        }
        val hp = ports(http).ifEmpty { listOf(5000) }
        val sp = ports(https).ifEmpty { listOf(5001) }
        val lan = ArrayList<QcCand>(); val names = ArrayList<QcCand>(); val wan = ArrayList<QcCand>()
        // Sertifika IP adresine uymayacağından IP adaylarında http (5000) kullanılır.
        fun ip(ip: String, isLan: Boolean) {
            if (ip.isBlank() || ip == "0.0.0.0") return
            if (isLan) lan += QcCand("http://$ip:${hp.first()}", lan = true)
            else hp.forEach { p -> wan += QcCand("http://$ip:$p") }
        }
        val sd = http.optJSONObject("smartdns") ?: https.optJSONObject("smartdns")
        sd?.optJSONArray("lan")?.let { a -> for (i in 0 until a.length()) a.optString(i).takeIf { !it.startsWith("syn4-") && it.isNotBlank() }?.let { h ->
            sp.firstOrNull()?.let { p -> lan += QcCand("https://$h:$p", lan = true) } } }
        srv.optJSONArray("interface")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.optString("ip")?.let { ip(it, lanIp(it)) } }
        for (n in listOf(srv.optString("fqdn"), srv.optString("ddns"), sd?.optString("host").orEmpty()))
            if (n.isNotBlank() && n != "NULL") sp.forEach { p -> names += QcCand("https://$n:$p") }
        srv.optJSONObject("external")?.optString("ip")?.let { ip(it, false) }
        val ctl = (http.optJSONObject("env") ?: https.optJSONObject("env"))?.optString("control_host")?.takeIf { it.isNotBlank() }
        // Aktarma bilgisi çoğu zaman ilk yanıtta gelir (relay_dn/relay_port, ör. kimlik.de8.quickconnect.to:2443): ayrı tünel isteği gerekmez.
        val id = srv.optString("serverID")
        val relay = ArrayList<QcCand>()
        relay += parseQcTunnel(JSONArray().put(https).toString(), qcIdOf(https) ?: "", https = true)
        relay += parseQcTunnel(JSONArray().put(http).toString(), qcIdOf(http) ?: "", https = false)
        return QcInfo(id, (lan + names + wan + relay.filter { !it.base.contains("://.") }).distinctBy { it.base }, ctl)
    }

    /** Yanıttaki aktarma adının ilk etiketi (kimlik.bölge.quickconnect.to → kimlik). */
    private fun qcIdOf(o: JSONObject): String? = o.optJSONObject("service")?.optString("relay_dn")
        ?.takeIf { it.endsWith(".quickconnect.to") && it.count { ch -> ch == '.' } == 3 }?.substringBefore('.')

    /** request_tunnel yanıtından aktarma adresleri. IP'ye bağlanırken sertifika [QcCand.tlsName] adına göre doğrulanır. */
    fun parseQcTunnel(json: String, id: String, https: Boolean = true): List<QcCand> {
        val out = ArrayList<QcCand>()
        for (o in objs(json)) {
            val s = o.optJSONObject("service") ?: continue
            val ip = s.optString("relay_ip"); val port = s.optInt("relay_port"); val dn = s.optString("relay_dn").takeIf { it.isNotBlank() && it != "NULL" }
            val region = o.optJSONObject("env")?.optString("relay_region").orEmpty()
            // Önce sertifikası adla eşleşen (tarayıcının kullandığı kimlik.bölge.quickconnect.to) adresler: video oynatıcı da bağlanabilsin.
            if (!https) { if (ip.isNotBlank() && port > 0) out += QcCand("http://$ip:$port", relay = true); continue }
            Regex("^([a-z]+)r(\\d+)\\.").find(dn.orEmpty())?.let { m -> out += QcCand("https://$id.${m.groupValues[1]}${m.groupValues[2]}.quickconnect.to", relay = true) }
            if (region.isNotBlank()) out += QcCand("https://$id.$region.quickconnect.to", relay = true)
            dn?.let { if (port > 0) out += QcCand("https://$it:$port", relay = true) }
            if (ip.isNotBlank() && port > 0) out += QcCand("https://$ip:$port", relay = true, tlsName = dn)
        }
        return out.distinctBy { it.base }
    }

    fun pingUrl(base: String) = "$base/webman/pingpong.cgi?action=cors&quickconnect=true"

    /** pingpong yanıtı bu NAS'tan mı: ezid = md5(serverID). */
    fun pingOk(json: String, serverId: String): Boolean = runCatching {
        val o = JSONObject(json)
        val md5 = MessageDigest.getInstance("MD5").digest(serverId.toByteArray()).joinToString("") { "%02x".format(it) }
        o.optBoolean("success") && (serverId.isBlank() || o.optString("ezid").equals(md5, ignoreCase = true))
    }.getOrDefault(false)

    /** Anlık görüntü (aktarma sunucusundan RTSP geçmediğinde canlı izleme bununla, saniyede bir kare). */
    fun snapshotUrl(base: String, camId: Int, sid: String) =
        "$base/webapi/entry.cgi?api=SYNO.SurveillanceStation.Camera&method=GetSnapshot&version=9&id=$camId&profileType=1&_sid=$sid"
}
