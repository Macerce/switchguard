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
import com.macerce.switchguard.core.Synology
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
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
    private val base = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS)
        .hostnameVerifier { host, session ->
            // QuickConnect aktarma sunucusuna IP ile bağlanırken sertifika sunucunun adına göre doğrulanır.
            val def = javax.net.ssl.HttpsURLConnection.getDefaultHostnameVerifier()
            def.verify(host, session) || qcTlsNames[host]?.let { def.verify(it, session) } == true
        }.build()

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
                CameraBrand.SYNOLOGY -> return@runCatching Synology.segments(synoRecordings(c, pass, fromMs, toMs))
                else -> throw UnsupportedOperationException("search")
            }
            CameraPlayback.merge(out)
        }
    }

    /**
     * MJPEG akışı (multipart/x-mixed-replace): her JPEG karesi (FFD8…FFD9) sırayla yayılır. Okuma süresi sınırsız;
     * akış biter ya da koparsa hata fırlatır (çağıran yeniden bağlanır).
     */
    fun mjpeg(url: String, maxPx: Int = 1280): kotlinx.coroutines.flow.Flow<Bitmap> = kotlinx.coroutines.flow.flow {
        val http = base.newBuilder().readTimeout(15, TimeUnit.SECONDS).build()
        http.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
            val ct = r.header("Content-Type").orEmpty()
            if (ct.startsWith("application/json") || ct.startsWith("text/")) throw IllegalStateException("not a stream: ${r.body?.string()?.take(120)}")
            val inp = java.io.BufferedInputStream(r.body!!.byteStream(), 64 * 1024)
            val buf = java.io.ByteArrayOutputStream(256 * 1024)
            var prev = -1; var inFrame = false
            while (true) {
                val b = inp.read()
                if (b < 0) throw IllegalStateException("stream ended")
                if (!inFrame) {
                    if (prev == 0xFF && b == 0xD8) { inFrame = true; buf.reset(); buf.write(0xFF); buf.write(0xD8) }
                } else {
                    buf.write(b)
                    if (prev == 0xFF && b == 0xD9) {
                        inFrame = false
                        decodeScaled(buf.toByteArray(), maxPx)?.let { emit(it) }
                    } else if (buf.size() > 8 * 1024 * 1024) inFrame = false
                }
                prev = b
            }
        }
    }.flowOn(Dispatchers.IO)

    // --- Synology Surveillance Station ---

    private data class SynoSession(val sid: String, val at: Long)
    private val synoSessions = ConcurrentHashMap<String, SynoSession>()
    private val synoHttp: OkHttpClient by lazy { base.newBuilder().readTimeout(20, TimeUnit.SECONDS).build() }

    /** Kullanılacak QuickConnect kimliği: adres alanında ya da (uzaktayken) uzak adres alanında. */
    private fun synoQc(c: CameraConfig, remote: Boolean): String? =
        Synology.qcId(c.host) ?: if (remote) Synology.qcId(c.remoteHost) else null

    private fun synoBase(c: CameraConfig, remote: Boolean): String {
        synoQc(c, remote)?.let { return qcResolve(it).base }
        val host = if (remote && c.remoteHost.isNotBlank()) c.remoteHost else c.host
        val port = if (remote && c.remoteHttpPort > 0) c.remoteHttpPort else c.httpPort
        return Synology.base(host, port)
    }

    // QuickConnect: kimlik Synology'nin sunucusunda çözülür; ulaşılan ilk adres (yerel ağ > alan adı > dış IP > aktarma) 10 dk saklanır.
    private val qcCache = ConcurrentHashMap<String, Pair<Long, Synology.QcCand>>()
    /** Aktarma sunucusunun IP'si → sertifikadaki ad (IP'ye bağlanırken sertifika bu ada göre doğrulanır). */
    private val qcTlsNames = ConcurrentHashMap<String, String>()
    private val qcHttp: OkHttpClient by lazy { synoHttp.newBuilder().connectTimeout(4, TimeUnit.SECONDS).build() }

    private fun qcPost(url: String, body: String): String = qcHttp.newCall(Request.Builder().url(url)
        .post(body.toRequestBody("application/json".toMediaType())).build()).execute().use { r ->
        if (!r.isSuccessful) throw IllegalStateException("QuickConnect HTTP ${r.code}")
        r.body?.string().orEmpty()
    }

    /** Adaylardan bu NAS'a ait olduğunu doğrulayan (pingpong) en öncelikli olan; hepsi paralel, en çok ~4 sn. */
    private fun qcProbe(cands: List<Synology.QcCand>, serverId: String): Synology.QcCand? {
        if (cands.isEmpty()) return null
        val ok = arrayOfNulls<Synology.QcCand>(cands.size)
        val threads = cands.mapIndexed { i, c ->
            Thread {
                runCatching {
                    c.tlsName?.let { n -> Regex("://([^:/]+)").find(c.base)?.groupValues?.get(1)?.let { qcTlsNames[it] = n } }
                    val body = qcHttp.newCall(Request.Builder().url(Synology.pingUrl(c.base)).build()).execute().use { it.body?.string().orEmpty() }
                    if (Synology.pingOk(body, serverId)) ok[i] = c
                }
            }.also { it.isDaemon = true; it.start() }
        }
        val until = System.currentTimeMillis() + 4_500
        for ((i, t) in threads.withIndex()) {
            t.join((until - System.currentTimeMillis()).coerceAtLeast(1))
            // Daha öncelikli adaylar yanıt verdi/düştü: ilk başarılıyı al.
            if ((0..i).all { !threads[it].isAlive }) ok.slice(0..i).firstOrNull { it != null }?.let { return it }
        }
        return ok.firstOrNull { it != null }
    }

    private fun qcResolve(id: String): Synology.QcCand {
        qcCache[id.lowercase()]?.let { (t, c) -> if (System.currentTimeMillis() - t < 10 * 60_000L) return c }
        // DS cam gibi: servis başına get_server_info; genel sunucu bölge sunucularına yönlendirebilir ("sites").
        var last: Throwable? = null
        fun query(svc: String): String? {
            val body = Synology.qcBody(id, "get_server_info", svc)
            return runCatching {
                val r = qcPost(Synology.QC_GLOBAL, body)
                val sites = Synology.qcSites(r)
                if (sites.isEmpty()) r else sites.firstNotNullOfOrNull { site ->
                    runCatching { qcPost("https://$site/Serv.php", body) }.getOrNull()?.takeIf { Synology.qcSites(it).isEmpty() }
                } ?: r
            }.onFailure { last = it }.getOrNull()
        }
        val raw = listOfNotNull(query(Synology.QC_HTTPS), query(Synology.QC_HTTP))
        val info = runCatching { Synology.parseQcInfo(raw.joinToString(",", "[", "]")) }
            .getOrElse { throw IllegalStateException("QuickConnect: ${last?.message ?: it.message}") }
        val found = qcProbe(info.cands, info.serverId) ?: run {
            // Aktarma: tünel isteği bölge kontrol sunucusuna (DS cam), olmazsa genel sunucuya.
            val ctl = listOfNotNull(info.controlHost?.let { "https://$it/Serv.php" }, Synology.QC_GLOBAL).distinct()
            val country = java.util.Locale.getDefault().country.lowercase()
            val relays = listOf(Synology.QC_HTTPS to true, Synology.QC_HTTP to false).flatMap { (svc, https) ->
                ctl.firstNotNullOfOrNull { u ->
                    runCatching { Synology.parseQcTunnel(qcPost(u, Synology.qcBody(id, "request_tunnel", svc, country)), id, https) }.getOrNull()?.takeIf { it.isNotEmpty() }
                }.orEmpty()
            }
            qcProbe(relays, info.serverId)
        } ?: throw IllegalStateException("QuickConnect: NAS \"$id\" unreachable")
        qcCache[id.lowercase()] = System.currentTimeMillis() to found
        return found
    }

    private fun synoGet(url: String): String = synoHttp.newCall(Request.Builder().url(url).build()).execute().use { r ->
        if (!r.isSuccessful) throw IllegalStateException("HTTP ${r.code}")
        r.body?.string().orEmpty()
    }

    /** Oturum kimliği (15 dk önbellek); [fresh] ise yeniden giriş. */
    private fun synoSid(base: String, user: String, pass: String, fresh: Boolean = false): String {
        val key = "$base|$user"
        if (!fresh) synoSessions[key]?.let { if (System.currentTimeMillis() - it.at < 15 * 60_000L) return it.sid }
        val sid = Synology.parseSid(synoGet(Synology.loginUrl(base, user, pass)))
        synoSessions[key] = SynoSession(sid, System.currentTimeMillis())
        return sid
    }

    /** Oturumlu istek; oturum düşmüşse bir kez yeniden girip dener. */
    private fun <T> synoCall(base: String, user: String, pass: String, block: (sid: String) -> T): T = try {
        block(synoSid(base, user, pass))
    } catch (e: Synology.ApiException) {
        if (!Synology.sessionExpired(e.code)) throw e
        block(synoSid(base, user, pass, fresh = true))
    }

    /** NAS'taki Surveillance Station kameraları (toplu ekleme için). */
    suspend fun synoCameras(host: String, httpPort: Int, user: String, pass: String, remoteHost: String = ""): Result<List<Synology.Cam>> = withContext(Dispatchers.IO) {
        synoCamerasAt(host, httpPort, user, pass).recoverCatching { e ->
            if (remoteHost.isBlank() || e is Synology.ApiException) throw e
            synoCamerasAt(remoteHost, httpPort, user, pass).getOrThrow()
        }
    }

    private suspend fun synoCamerasAt(host: String, httpPort: Int, user: String, pass: String): Result<List<Synology.Cam>> = withContext(Dispatchers.IO) {
        runCatching {
            val b = Synology.qcId(host)?.let { qcResolve(it).base } ?: Synology.base(host, httpPort)
            synoCall(b, user, pass) { sid -> Synology.parseCameras(synoGet(Synology.camerasUrl(b, sid))) }
        }
    }

    /** Canlı RTSP adresi (NAS'ın verdiği akış anahtarlı adres); uzaktan izlemede sunucu kısmı dış adresle değişir. */
    suspend fun synoLive(c: CameraConfig, pass: String, remote: Boolean): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val b = synoBase(c, remote)
            val u = synoCall(b, c.user, pass) { sid -> Synology.parseRtsp(synoGet(Synology.liveViewUrl(b, c.channel, sid)), c.channel) }
                ?: throw IllegalStateException("Synology: camera ${c.channel} not found")
            synoQc(c, remote)?.let { id ->
                val qc = qcResolve(id)
                // QuickConnect: yerel ağda RTSP doğrudan NAS'a; dışarıdan RTSP geçmez: HTTP üzerinden MJPEG akışı
                // (aktarma sunucusundan geçer), o da yoksa saniyede bir anlık görüntü.
                if (!qc.lan) {
                    val sid = synoSid(b, c.user, pass)
                    return@runCatching runCatching { Synology.parseMjpeg(synoGet(Synology.liveViewUrl(b, c.channel, sid)), c.channel, b, sid) }.getOrNull()
                        ?: Synology.snapshotUrl(b, c.channel, sid)
                }
                val host = Regex("://([^:/]+)").find(b)?.groupValues?.get(1) ?: return@runCatching u
                val m = Regex("(rtsp://(?:[^@/]*@)?)[^:/]+").find(u) ?: return@runCatching u
                return@runCatching u.replaceRange(m.range, m.groupValues[1] + host)
            }
            if (!(remote && c.remoteHost.isNotBlank())) return@runCatching u
            // Dış adrese taşırken NAS'ın gömdüğü kimlik (kullanıcı:akış anahtarı) korunur.
            val auth = Regex("://([^@/]*@)").find(u)?.groupValues?.get(1).orEmpty()
            CameraUrls.rebase(u, c.remoteHost.trim(), if (c.remoteRtspPort > 0) c.remoteRtspPort else c.rtspPort, true).replaceFirst("://", "://$auth")
        }
    }

    private fun synoRecordings(c: CameraConfig, pass: String, fromMs: Long, toMs: Long, remote: Boolean = false): List<Synology.Rec> {
        val b = synoBase(c, remote)
        return synoCall(b, c.user, pass) { sid ->
            val out = ArrayList<Synology.Rec>()
            var offset = 0
            repeat(20) {
                val (page, total) = Synology.parseRecordings(synoGet(Synology.recordingsUrl(b, c.channel, fromMs, toMs, offset, sid)))
                out += page; offset += page.size
                if (page.isEmpty() || offset >= total) return@synoCall out
            }
            out
        }
    }

    /** Oynatılacak Synology kaydı: MP4 adresi, gerçek başlangıç (boşluktaysa sonraki kaydın başı) ve kaydın sonu. */
    data class SynoClip(val url: String, val startMs: Long, val endMs: Long)

    /** Synology kayıt oynatma: [fromMs] anını içeren (yoksa sonraki) kayıt. */
    suspend fun synoPlayback(c: CameraConfig, pass: String, fromMs: Long): Result<SynoClip> = withContext(Dispatchers.IO) {
        runCatching {
            val remote = useRemote(c)
            val recs = synoRecordings(c, pass, fromMs - 2 * 3_600_000L, fromMs + 6 * 3_600_000L, remote)
            val r = Synology.pick(recs, fromMs) ?: throw NoSuchElementException("no recording")
            val b = synoBase(c, remote)
            val sid = synoSid(b, c.user, pass)
            val start = maxOf(fromMs, r.startMs)
            SynoClip(Synology.downloadUrl(b, r, start - r.startMs, sid), start, r.endMs)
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

    /**
     * Ağ değişimi (Wi-Fi bağlandı/koptu, mobil veriye geçildi): rota/QuickConnect/oturum önbellekleri silinir ve
     * [netGen] artar; açık kamera görüntüleri buna bakıp yeniden bağlanır (evde yerel adres, dışarıda uzak adres).
     */
    val netGen = kotlinx.coroutines.flow.MutableStateFlow(0)
    @Volatile private var netWatching = false
    @Volatile private var defaultNet: android.net.Network? = null
    fun watchNetwork(context: Context) {
        if (netWatching) return
        synchronized(this) {
            if (netWatching) return
            netWatching = true
            val cm = context.applicationContext.getSystemService(android.net.ConnectivityManager::class.java) ?: return
            defaultNet = cm.activeNetwork
            fun changed() { routeCache.clear(); subCache.clear(); qcCache.clear(); synoSessions.clear(); netGen.value++ }
            cm.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) { if (network != defaultNet) { defaultNet = network; changed() } }
                override fun onLost(network: android.net.Network) { if (network == defaultNet) { defaultNet = null; changed() } }
            })
        }
    }

    fun forgetRoute(id: String) { routeCache.remove(id); subCache.remove(id); replayCache.remove(id); synoSessions.clear(); qcCache.clear() }

    private fun portOf(url: String) = Regex("://(?:[^@/]*@)?[^/:]+:(\\d+)").find(url)?.groupValues?.get(1)?.toIntOrNull()

    fun reachable(host: String, port: Int, timeoutMs: Int): Boolean = runCatching {
        Socket().use { it.connect(InetSocketAddress(host, port), timeoutMs) }
        true
    }.getOrDefault(false)
}
