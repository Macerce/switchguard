package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Desteklenen kamera aileleri. Yalnızca görüntüyü başka uygulamalara veren (RTSP/ONVIF/yerel HTTP) kameralar:
 * yalnız kendi bulut uygulamasıyla çalışanlar bilerek yok. [rtspPort]/[httpPort] varsayılanlar; kullanıcı değiştirebilir.
 */
enum class CameraBrand(val label: String, val rtspPort: Int = 554, val httpPort: Int = 80, val multiChannel: Boolean = true) {
    ONVIF("ONVIF", 554, 80),
    HIKVISION("Hikvision / HiLook / Annke", 554, 80),
    DAHUA("Dahua / Amcrest / Lorex", 554, 80),
    REOLINK("Reolink", 554, 80),
    AXIS("Axis", 554, 80),
    UNIVIEW("Uniview", 554, 80),
    HANWHA("Hanwha Wisenet", 554, 80),
    TAPO("TP-Link Tapo / VIGI", 554, 80, multiChannel = false),
    FOSCAM("Foscam", 88, 88, multiChannel = false),
    EZVIZ_LAN("EZVIZ (LAN RTSP)", 554, 80, multiChannel = false),
    /** Synology NAS Surveillance Station: kanal = SS kamera kimliği, kimlik = DSM hesabı, HTTP portu DSM (5000/5001). */
    SYNOLOGY("Synology Surveillance Station", 554, 5000),
    /** Kullanıcının yazdığı tam adres (rtsp://, rtsps://, http(s) MJPEG). */
    CUSTOM("RTSP / URL", 554, 80, multiChannel = false),
}

/**
 * Bir kamera. [host] yerel adres; [remoteHost] dışarıdan erişim (DDNS, port yönlendirme, Tailscale/VPN adresi) —
 * yerel adrese ulaşılamazsa o denenir. Parola ayrı ve şifreli saklanır (Store.cameraPass).
 */
data class CameraConfig(
    val id: String,
    val name: String,
    val brand: CameraBrand,
    val host: String,
    val rtspPort: Int = brand.rtspPort,
    val httpPort: Int = brand.httpPort,
    val user: String = "",
    val channel: Int = 1,
    /** CUSTOM'da tam adres; ONVIF'te keşfedilen akış adresi (önbellek). */
    val url: String = "",
    /** ONVIF: anlık görüntü adresi (önbellek) ve PTZ için profil. */
    val snapshotUrl: String = "",
    val profile: String = "",
    /** ONVIF aygıt hizmeti adresi (http://ip/onvif/device_service). */
    val onvifUrl: String = "",
    val ptz: Boolean = false,
    /** ONVIF PTZ hizmet adresi (yoksa aygıt hizmeti denenir). */
    val ptzUrl: String = "",
    val remoteHost: String = "",
    val remoteRtspPort: Int = 0,
    val remoteHttpPort: Int = 0,
    /** Kayıttan izleme adresi şablonu (NAS ya da listede olmayan kayıt cihazı); boşsa marka şablonu. Bkz. CameraPlayback.fill. */
    val playbackUrl: String = "",
    /** Klasör: aynı kayıt cihazından (NVR/DVR) toplu eklenen kameralar ya da kullanıcının grubu. Boşsa klasörsüz. */
    val group: String = "",
) {
    val deviceId: String get() = PREFIX + id

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("brand", brand.name).put("host", host)
        .put("rtsp", rtspPort).put("http", httpPort).put("user", user).put("ch", channel)
        .put("url", url).put("snap", snapshotUrl).put("profile", profile).put("onvif", onvifUrl).put("ptz", ptz).put("ptzu", ptzUrl)
        .put("rhost", remoteHost).put("rrtsp", remoteRtspPort).put("rhttp", remoteHttpPort)
        .put("pbu", playbackUrl).put("grp", group)

    companion object {
        const val PREFIX = "cam:"
        fun isCamera(deviceId: String) = deviceId.startsWith(PREFIX)

        fun fromJson(o: JSONObject): CameraConfig {
            val brand = runCatching { CameraBrand.valueOf(o.optString("brand")) }.getOrDefault(CameraBrand.CUSTOM)
            return CameraConfig(
                id = o.getString("id"), name = o.optString("name"), brand = brand, host = o.optString("host"),
                rtspPort = o.optInt("rtsp", brand.rtspPort), httpPort = o.optInt("http", brand.httpPort), user = o.optString("user"),
                channel = o.optInt("ch", 1).coerceAtLeast(1), url = o.optString("url"), snapshotUrl = o.optString("snap"),
                profile = o.optString("profile"), onvifUrl = o.optString("onvif"), ptz = o.optBoolean("ptz"), ptzUrl = o.optString("ptzu"),
                remoteHost = o.optString("rhost"), remoteRtspPort = o.optInt("rrtsp"), remoteHttpPort = o.optInt("rhttp"),
                playbackUrl = o.optString("pbu"), group = o.optString("grp"),
            )
        }

        fun listToJson(list: List<CameraConfig>) = JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(json: String?): List<CameraConfig> {
            if (json.isNullOrEmpty()) return emptyList()
            return runCatching {
                val a = JSONArray(json)
                (0 until a.length()).mapNotNull { runCatching { fromJson(a.getJSONObject(it)) }.getOrNull() }
            }.getOrDefault(emptyList())
        }
    }
}

/** Akışın kalitesi: ana (yüksek çözünürlük) ya da alt akış (ızgara ve mobil veri için). */
enum class StreamQuality { MAIN, SUB }

/** Marka şablonlarından RTSP ve anlık görüntü adresleri. Saf işlevler: ağ yok, test edilebilir. */
object CameraUrls {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    /** "kullanıcı:parola@" (kullanıcı yoksa boş). */
    fun auth(user: String, pass: String): String = if (user.isNotEmpty()) "${enc(user)}:${enc(pass)}@" else ""

    /** Kameranın HTTP kök adresi (ISAPI/CGI istekleri için). */
    fun httpBase(c: CameraConfig, remote: Boolean = false): String {
        val host = if (remote && c.remoteHost.isNotBlank()) c.remoteHost.trim() else c.host.trim()
        val port = if (remote && c.remoteHttpPort > 0) c.remoteHttpPort else c.httpPort
        return "http://$host" + if (port == 80) "" else ":$port"
    }

    /** Kimlik bilgisi gömülü RTSP adresi; [remote] ise dış adres ve portlar kullanılır. */
    fun rtsp(c: CameraConfig, pass: String, q: StreamQuality, remote: Boolean = false): String {
        val host = if (remote && c.remoteHost.isNotBlank()) c.remoteHost.trim() else c.host.trim()
        val port = if (remote && c.remoteRtspPort > 0) c.remoteRtspPort else c.rtspPort
        val auth = if (c.user.isNotEmpty()) "${enc(c.user)}:${enc(pass)}@" else ""
        val ch = c.channel
        val main = q == StreamQuality.MAIN
        val path = when (c.brand) {
            CameraBrand.HIKVISION -> "/Streaming/Channels/${ch}0${if (main) 1 else 2}"
            CameraBrand.DAHUA -> "/cam/realmonitor?channel=$ch&subtype=${if (main) 0 else 1}"
            CameraBrand.REOLINK -> "/h264Preview_%02d_%s".format(ch, if (main) "main" else "sub")
            CameraBrand.AXIS -> "/axis-media/media.amp?camera=$ch" + if (main) "" else "&resolution=640x360"
            CameraBrand.UNIVIEW -> "/unicast/c$ch/s${if (main) 0 else 1}/live"
            CameraBrand.HANWHA -> "/profile${if (main) 2 else 3}/media.smp"
            CameraBrand.TAPO -> if (main) "/stream1" else "/stream2"
            CameraBrand.FOSCAM -> if (main) "/videoMain" else "/videoSub"
            CameraBrand.EZVIZ_LAN -> "/h264/ch$ch/${if (main) "main" else "sub"}/av_stream"
            // Yedek yol: asıl adres (akış anahtarlı) CameraNet.synoLive ile NAS'tan alınır.
            CameraBrand.SYNOLOGY -> "/Sms=$ch.unicast"
            CameraBrand.ONVIF, CameraBrand.CUSTOM -> return withAuth(rebase(c.url, host, port, remote && c.remoteHost.isNotBlank()), c.user, pass)
        }
        return "rtsp://$auth$host:$port$path"
    }

    /** HTTP anlık görüntü adresi (kimlik doğrulama ayrıca: çoğu Digest ister); yoksa null. */
    fun snapshot(c: CameraConfig, pass: String, remote: Boolean = false): String? {
        val host = if (remote && c.remoteHost.isNotBlank()) c.remoteHost.trim() else c.host.trim()
        val port = if (remote && c.remoteHttpPort > 0) c.remoteHttpPort else c.httpPort
        val base = httpBase(c, remote)
        val ch = c.channel
        return when (c.brand) {
            CameraBrand.HIKVISION -> "$base/ISAPI/Streaming/channels/${ch}01/picture"
            CameraBrand.DAHUA -> "$base/cgi-bin/snapshot.cgi?channel=$ch"
            CameraBrand.REOLINK -> "$base/cgi-bin/api.cgi?cmd=Snap&channel=${ch - 1}&rs=sg&user=${enc(c.user)}&password=${enc(pass)}"
            CameraBrand.AXIS -> "$base/axis-cgi/jpg/image.cgi?camera=$ch"
            CameraBrand.UNIVIEW -> "$base/LAPI/V1.0/Channels/${ch - 1}/Media/Video/Streams/0/Snapshot"
            CameraBrand.HANWHA -> "$base/stw-cgi/video.cgi?msubmenu=snapshot&action=view"
            CameraBrand.FOSCAM -> "$base/cgi-bin/CGIProxy.fcgi?cmd=snapPicture2&usr=${enc(c.user)}&pwd=${enc(pass)}"
            CameraBrand.ONVIF -> c.snapshotUrl.takeIf { it.isNotBlank() }?.let { rebase(it, host, port, remote && c.remoteHost.isNotBlank()) }
            CameraBrand.CUSTOM -> c.snapshotUrl.takeIf { it.isNotBlank() }
            CameraBrand.TAPO, CameraBrand.EZVIZ_LAN, CameraBrand.SYNOLOGY -> null
        }
    }

    /** Adres dışarıdan açılıyorsa sunucu kısmı dış adresle değiştirilir; yol ve sorgu aynı kalır. */
    fun rebase(url: String, host: String, port: Int, replace: Boolean): String {
        if (!replace || url.isBlank()) return url
        val m = Regex("^([a-zA-Z]+)://(?:[^@/]*@)?([^/:?]+)(?::(\\d+))?(.*)$").find(url) ?: return url
        val scheme = m.groupValues[1]
        return "$scheme://$host:$port${m.groupValues[4]}"
    }

    /** Adreste kimlik yoksa ekler (rtsp/http). */
    fun withAuth(url: String, user: String, pass: String): String {
        if (url.isBlank() || user.isEmpty()) return url
        val i = url.indexOf("://")
        if (i < 0) return url
        val rest = url.substring(i + 3)
        val hostEnd = rest.indexOfFirst { it == '/' || it == '?' }.let { if (it < 0) rest.length else it }
        if ('@' in rest.substring(0, hostEnd)) return url
        return url.substring(0, i + 3) + "${enc(user)}:${enc(pass)}@" + rest
    }

    /** Kullanıcıya gösterilecek adres: parola gizli. */
    fun masked(url: String): String = url.replace(Regex("://([^:@/]+):[^@/]*@"), "://$1:•••@")
}
