package com.macerce.switchguard.api

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.wifi.WifiManager
import com.macerce.switchguard.core.CameraBrand
import com.macerce.switchguard.core.CameraConfig
import com.macerce.switchguard.core.CameraPlayback
import com.macerce.switchguard.core.RecSegment
import com.macerce.switchguard.core.CameraUrls
import com.macerce.switchguard.core.HttpDigest
import com.macerce.switchguard.core.Onvif
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Authenticator
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Kameralarla ağ işleri: ONVIF keşfi ve kurulumu, anlık görüntü (Digest/Basic), PTZ, yerel/uzak seçimi. */
object CameraNet {
    private val base = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()

    /** Kimlik doğrulayıcı: önce Digest (kameraların çoğu), olmazsa Basic. Aynı isteği bir kez yeniden dener. */
    private fun client(user: String, pass: String): OkHttpClient {
        if (user.isEmpty()) return base
        return base.newBuilder().authenticator(object : Authenticator {
            override fun authenticate(route: Route?, response: Response): Request? {
                if (response.request.header("Authorization") != null) return null
                val headers = response.headers("WWW-Authenticate")
                val digest = headers.firstNotNullOfOrNull { HttpDigest.parse(it) }
                val req = response.request
                val auth = if (digest != null) {
                    val uri = req.url.encodedPath + (req.url.encodedQuery?.let { "?$it" } ?: "")
                    HttpDigest.authorization(digest, req.method, uri, user, pass, UUID.randomUUID().toString().replace("-", "").take(16))
                } else Credentials.basic(user, pass)
                return req.newBuilder().header("Authorization", auth).build()
            }
        }).build()
    }

    /** Ağdaki ONVIF kameraları (WS-Discovery, [timeoutMs] boyunca yanıt toplar). */
    suspend fun discover(context: Context, timeoutMs: Int = 3500): List<Onvif.Found> = withContext(Dispatchers.IO) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = runCatching { wifi?.createMulticastLock("switchguard-onvif")?.apply { setReferenceCounted(false); acquire() } }.getOrNull()
        val found = LinkedHashMap<String, Onvif.Found>()
        try {
            MulticastSocket(null).use { sock ->
                sock.reuseAddress = true
                sock.bind(InetSocketAddress(0))
                sock.soTimeout = 500
                val msg = Onvif.probe().toByteArray()
                val group = InetAddress.getByName(Onvif.DISCOVERY_ADDR)
                repeat(2) { sock.send(DatagramPacket(msg, msg.size, group, Onvif.DISCOVERY_PORT)) }
                val buf = ByteArray(65_000)
                val end = System.currentTimeMillis() + timeoutMs
                while (System.currentTimeMillis() < end) {
                    val p = DatagramPacket(buf, buf.size)
                    try { sock.receive(p) } catch (_: SocketTimeoutException) { continue }
                    Onvif.parseProbeMatch(String(p.data, 0, p.length)).forEach { found.putIfAbsent(it.host, it) }
                }
            }
        } finally { runCatching { lock?.release() } }
        found.values.toList()
    }

    private fun soap(url: String, body: String, user: String, pass: String): String {
        val env = Onvif.envelope(Onvif.security(user, pass), body)
        val req = Request.Builder().url(url).post(env.toRequestBody("application/soap+xml; charset=utf-8".toMediaType())).build()
        // Bazı kameralar WS-Security'yi değil HTTP Digest'i ister: istemci 401'de onu da dener.
        client(user, pass).newCall(req).execute().use { r ->
            val text = r.body?.string().orEmpty()
            Onvif.parseFault(text)?.let { throw IllegalStateException(it) }
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
            return text
        }
    }

    /**
     * ONVIF kamerayı kurar: hizmet adresleri, profiller, akış ve anlık görüntü adresleri. [c].onvifUrl boşsa
     * http://host[:httpPort]/onvif/device_service varsayılır.
     */
    suspend fun setupOnvif(c: CameraConfig, pass: String): Result<CameraConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val device = c.onvifUrl.ifBlank { "http://${c.host}" + (if (c.httpPort == 80) "" else ":${c.httpPort}") + "/onvif/device_service" }
            val (media, ptz) = runCatching { Onvif.parseCaps(soap(device, Onvif.GET_CAPS, c.user, pass)) }.getOrDefault(null to null)
            val mediaUrl = media ?: device
            val profiles = Onvif.parseProfiles(soap(mediaUrl, Onvif.GET_PROFILES, c.user, pass))
            val main = Onvif.pick(profiles, main = true) ?: throw IllegalStateException("no media profile")
            val stream = Onvif.parseUri(soap(mediaUrl, Onvif.getStreamUri(main.token), c.user, pass)) ?: throw IllegalStateException("no stream uri")
            val snap = runCatching { Onvif.parseUri(soap(mediaUrl, Onvif.getSnapshotUri(main.token), c.user, pass)) }.getOrNull()
            val info = runCatching { Onvif.parseInfo(soap(device, Onvif.GET_INFO, c.user, pass)) }.getOrNull()
            c.copy(
                onvifUrl = device, url = stream, snapshotUrl = snap.orEmpty(), profile = main.token,
                ptz = ptz != null && main.hasPtz, ptzUrl = ptz.orEmpty(),
                name = c.name.ifBlank { listOfNotNull(info?.manufacturer, info?.model).joinToString(" ").ifBlank { c.host } },
            )
        }
    }

    /** ONVIF alt akış adresi (ızgarada daha az veri için); bulunamazsa ana akış. Profil listesi önbelleklenir. */
    private val subCache = ConcurrentHashMap<String, String>()
    suspend fun onvifSubStream(c: CameraConfig, pass: String): String? = withContext(Dispatchers.IO) {
        subCache[c.id]?.let { return@withContext it }
        runCatching {
            val (media, _) = runCatching { Onvif.parseCaps(soap(c.onvifUrl, Onvif.GET_CAPS, c.user, pass)) }.getOrDefault(null to null)
            val mediaUrl = media ?: c.onvifUrl
            val sub = Onvif.pick(Onvif.parseProfiles(soap(mediaUrl, Onvif.GET_PROFILES, c.user, pass)), main = false) ?: return@runCatching null
            Onvif.parseUri(soap(mediaUrl, Onvif.getStreamUri(sub.token), c.user, pass))
        }.getOrNull()?.also { subCache[c.id] = it }
    }

    suspend fun ptzMove(c: CameraConfig, pass: String, pan: Float, tilt: Float, zoom: Float) = withContext(Dispatchers.IO) {
        runCatching { soap(c.ptzUrl.ifBlank { c.onvifUrl }, Onvif.continuousMove(c.profile, pan, tilt, zoom), c.user, pass) }
    }

    suspend fun ptzStop(c: CameraConfig, pass: String) = withContext(Dispatchers.IO) {
        runCatching { soap(c.ptzUrl.ifBlank { c.onvifUrl }, Onvif.stop(c.profile), c.user, pass) }
    }

    /**
     * Anlık görüntü (JPEG); adres yoksa ya da alınamazsa hata. Kare, uzun kenarı [maxPx]'i geçmeyecek
     * şekilde inSampleSize ile küçültülerek çözülür (4K kamera tam boyutta ~33 MB tutar).
     */
    suspend fun snapshot(c: CameraConfig, pass: String, remote: Boolean, maxPx: Int = 1920): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val url = CameraUrls.snapshot(c, pass, remote) ?: throw IllegalStateException("no snapshot url")
            // Adrese gömülü kimlik OkHttp'de çalışmaz: ayıklayıp doğrulayıcıya ver.
            val clean = url.replace(Regex("://[^@/]*@"), "://")
            client(c.user, pass).newCall(Request.Builder().url(clean).build()).execute().use { r ->
                if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
                val bytes = r.body?.bytes() ?: throw IllegalStateException("empty")
                decodeScaled(bytes, maxPx) ?: throw IllegalStateException("not an image")
            }
        }
    }

    /** Önce boyutu okur, sonra uzun kenarı [maxPx]'e sığacak en büyük 2'nin kuvvetiyle küçülterek çözer. */
    internal fun decodeScaled(bytes: ByteArray, maxPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxPx) }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    internal fun sampleSize(w: Int, h: Int, maxPx: Int): Int {
        var s = 1
        val long = maxOf(w, h)
        if (long <= 0 || maxPx <= 0) return 1
        while (long / (s * 2) >= maxPx) s *= 2
        return s
    }

    /**
     * Kayıtlı aralıklar ([fromMs]–[toMs]): Hikvision ISAPI ve Dahua mediaFileFind. Diğer markalarda hata
     * (zaman çizelgesi "bilinmiyor" gösterir; oynatma yine denenebilir).
     */
    suspend fun recordings(c: CameraConfig, pass: String, fromMs: Long, toMs: Long): Result<List<RecSegment>> = withContext(Dispatchers.IO) {
        runCatching {
            val base = CameraUrls.httpBase(c, useRemote(c))
            val http = client(c.user, pass)
            val out = ArrayList<RecSegment>()
            when (c.brand) {
                CameraBrand.HIKVISION -> {
                    var pos = 0
                    val id = UUID.randomUUID().toString().uppercase()
                    repeat(10) {
                        val body = CameraPlayback.hikSearchBody(c.channel, fromMs, toMs, pos, id)
                        val req = Request.Builder().url("$base/ISAPI/ContentMgmt/search").post(body.toRequestBody("application/xml".toMediaType())).build()
                        val xml = http.newCall(req).execute().use { r -> if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}"); r.body?.string().orEmpty() }
                        val (segs, more) = CameraPlayback.parseHikSearch(xml)
                        out += segs; pos += segs.size
                        if (!more || segs.isEmpty()) return@runCatching CameraPlayback.merge(out)
                    }
                }
                CameraBrand.DAHUA -> {
                    fun get(q: String): String = http.newCall(Request.Builder().url("$base/cgi-bin/mediaFileFind.cgi?$q").build()).execute()
                        .use { r -> if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}"); r.body?.string().orEmpty() }
                    val obj = Regex("result=(\\d+)").find(get("action=factory.create"))?.groupValues?.get(1) ?: throw IllegalStateException("find")
                    try {
                        val enc = { s: String -> java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20") }
                        get("action=findFile&object=$obj&condition.Channel=${c.channel}&condition.StartTime=${enc(CameraPlayback.dahuaTime(fromMs))}" +
                            "&condition.EndTime=${enc(CameraPlayback.dahuaTime(toMs))}")
                        var page = 0
                        while (page++ < 20) {
                            val t = get("action=findNextFile&object=$obj&count=100")
                            out += CameraPlayback.parseDahuaFind(t)
                            if (CameraPlayback.dahuaFoundCount(t) < 100) break
                        }
                    } finally {
                        runCatching { get("action=close&object=$obj") }; runCatching { get("action=destroy&object=$obj") }
                    }
                }
                else -> throw UnsupportedOperationException("search")
            }
            CameraPlayback.merge(out)
        }
    }

    /** ONVIF Profile G kayıt adresi (GetCapabilities → GetRecordings → GetReplayUri); kanal sırasına göre kayıt seçilir. */
    private val replayCache = ConcurrentHashMap<String, String>()
    suspend fun onvifReplayUri(c: CameraConfig, pass: String): Result<String> = withContext(Dispatchers.IO) {
        replayCache[c.id]?.let { return@withContext Result.success(it) }
        runCatching {
            val device = c.onvifUrl.ifBlank { CameraUrls.httpBase(c) + "/onvif/device_service" }
            val caps = soap(device, Onvif.GET_CAPS, c.user, pass)
            val replay = Onvif.parseXaddr(caps, "Replay") ?: throw IllegalStateException("ONVIF Profile G (replay) yok")
            val recording = Onvif.parseXaddr(caps, "Recording") ?: device
            val tokens = Onvif.parseRecordingTokens(soap(recording, Onvif.GET_RECORDINGS, c.user, pass)).distinct()
            if (tokens.isEmpty()) throw IllegalStateException("kayıt yok")
            val token = tokens[(c.channel - 1).coerceIn(0, tokens.size - 1)]
            Onvif.parseUri(soap(replay, Onvif.getReplayUri(token), c.user, pass)) ?: throw IllegalStateException("no replay uri")
        }.onSuccess { replayCache[c.id] = it }
    }

    /** Yerel adrese kısa sürede bağlanılamıyorsa ve dış adres tanımlıysa uzaktan izlenir. Sonuç 60 sn önbellekte. */
    private val routeCache = ConcurrentHashMap<String, Pair<Long, Boolean>>()
    suspend fun useRemote(c: CameraConfig): Boolean = withContext(Dispatchers.IO) {
        if (c.remoteHost.isBlank()) return@withContext false
        if (c.host.isBlank()) return@withContext true
        routeCache[c.id]?.let { (t, v) -> if (System.currentTimeMillis() - t < 60_000) return@withContext v }
        val port = if (c.brand == CameraBrand.CUSTOM) portOf(c.url) ?: c.rtspPort else c.rtspPort
        val local = reachable(c.host, port, 1500)
        (!local).also { routeCache[c.id] = System.currentTimeMillis() to it }
    }

    fun forgetRoute(id: String) { routeCache.remove(id); subCache.remove(id); replayCache.remove(id) }

    private fun portOf(url: String) = Regex("://(?:[^@/]*@)?[^/:]+:(\\d+)").find(url)?.groupValues?.get(1)?.toIntOrNull()

    fun reachable(host: String, port: Int, timeoutMs: Int): Boolean = runCatching {
        Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
        true
    }.getOrDefault(false)
}
