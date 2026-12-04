package com.macerce.switchguard.api

import android.content.Context
import android.util.Log
import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.core.LocalReading
import com.macerce.switchguard.core.ShellyAuth
import com.macerce.switchguard.core.ShellyProtocol
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import com.macerce.switchguard.core.ButtonPress
import com.macerce.switchguard.core.FirmwareUpdates
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Shelly cihazlarını yerel ağda bulur (mDNS `_http._tcp` adı "shelly…", ve Gen2+'nın `_shelly._tcp`'si adından
 * bağımsız), eklenenleri birkaç saniyede bir yoklar ve aç/kapa komutunu doğrudan cihaza gönderir (bkz. [ShellyProtocol]).
 * Gen2+ cihazlara ayrıca yerel WebSocket açılır: düğme olayları ([onButton]) ve durum değişikliği anında gelir
 * (değişiklik bildirilince hemen yoklanır). Bulut ve hesap gerekmez. IP değişirse mDNS'ten yeni adres öğrenilir.
 */
object ShellyLan {
    private const val TAG = "ShellyLan"
    private const val POLL_MS = 5_000L
    /** Arka arkaya bu kadar yanıtsız yoklamadan sonra çevrimdışı sayılır (tek kayıp paket alarm çaldırmasın). */
    private const val MISSES_OFFLINE = 3

    /**
     * Ağda bulunan ve tanınan Shelly. [supported]: rölesi var ve (şifreliyse) şifre doğrulandı, eklenebilir.
     * [credentials]: şifreli cihazda doğrulanan giriş bilgisi; [wrongPassword]: denenen şifreyi cihaz reddetti.
     */
    data class Found(
        val host: String, val info: ShellyProtocol.Info, val supported: Boolean,
        val credentials: ShellyAuth.Credentials? = null, val wrongPassword: Boolean = false,
    ) {
        /** Şifreli ve geçerli şifre henüz yok: eklemek için şifre sorulur. */
        val locked: Boolean get() = info.auth && credentials == null
    }

    /** Shelly Gen2 Digest sorgusu adres başına saklanır: her istekte iki tur (401 + yeniden) olmasın. */
    private class Digest(val challenge: ShellyAuth.Challenge) { val nc = AtomicInteger(0) }
    private val digests = ConcurrentHashMap<String, Digest>()
    private val random = SecureRandom()
    @Volatile private var credentials: Map<String, ShellyAuth.Credentials> = emptyMap()

    /** Kayıtlı şifreler (Store.shellyAuth); izleme başlarken ve şifre eklenince verilir. */
    fun setCredentials(map: Map<String, ShellyAuth.Credentials>) { credentials = map }

    private val found = ConcurrentHashMap<String, Found>()
    private val readings = ConcurrentHashMap<String, LocalReading>()
    private val misses = ConcurrentHashMap<String, Int>()
    @Volatile private var devices: List<LocalDevice> = emptyList()
    @Volatile private var onChange: (() -> Unit)? = null
    @Volatile private var onButton: ((deviceId: String, input: Int, press: ButtonPress) -> Unit)? = null

    private val io = Executors.newScheduledThreadPool(2)
    private var poll: ScheduledFuture<*>? = null
    private var browser: MdnsBrowser? = null
    private var browser2: MdnsBrowser? = null

    private val http = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS).readTimeout(3, TimeUnit.SECONDS)
        // Shelly (özellikle Gen1) bağlantıyı yanıttan sonra kapatabilir: havuzdaki bayat bağlantıda yeniden dene.
        .retryOnConnectionFailure(true).build()

    fun all(): Map<String, Found> = HashMap(found)
    fun reading(id: String): LocalReading? = readings[id]

    /** Cihazın şu anki adresi: mDNS'te görüldüyse oradan, değilse eklenirken kaydedilen IP. */
    fun host(device: LocalDevice): String? = found[device.id]?.host ?: device.ip

    /** Ağda arama (ekleme penceresi ve izleme). Çağrı birden fazla kez yapılabilir. */
    @Synchronized
    fun startDiscovery(context: Context) {
        val b = browser ?: MdnsBrowser("_http._tcp", ShellyProtocol::isShellyServiceName, onFound = { _, host -> onSeen(host) })
            .also { browser = it }
        b.start(context)
        val b2 = browser2 ?: MdnsBrowser(ShellyProtocol.SHELLY_SERVICE, { true }, onFound = { _, host -> onSeen(host) })
            .also { browser2 = it }
        b2.start(context)
    }

    /** Aynı cihaz iki hizmetten de duyurulur: adres başına kısa sürede bir kez yoklanır. */
    private val probedAt = ConcurrentHashMap<String, Long>()

    private fun onSeen(host: String) {
        val now = System.currentTimeMillis()
        val last = probedAt.put(host, now)
        if (last != null && now - last < 5_000) return
        io.execute {
            probe(host)?.let { f ->
                val moved = found.put(f.info.id, f)?.host != host
                onChange?.invoke()
                if (moved) syncSockets()
            }
        }
    }

    /** İzleme: [list]'teki Shelly'leri yoklar; durum değişince ya da cihaz görünüp kaybolunca [listener]. */
    @Synchronized
    fun start(
        context: Context, list: List<LocalDevice>, listener: () -> Unit,
        button: ((deviceId: String, input: Int, press: ButtonPress) -> Unit)? = null,
    ) {
        devices = list.filter { it.isShelly }
        onChange = listener
        onButton = button
        if (devices.isEmpty()) { stop(); return }
        startDiscovery(context)
        if (poll == null) poll = io.scheduleWithFixedDelay({ pollAll() }, 0, POLL_MS, TimeUnit.MILLISECONDS)
        io.execute { syncSockets() }
    }

    @Synchronized
    fun stop() {
        poll?.cancel(false)
        poll = null
        browser?.stop()
        browser = null
        browser2?.stop()
        browser2 = null
        onChange = null
        onButton = null
        devices = emptyList()
        closeSockets()
        readings.clear()
        misses.clear()
    }

    /** Ekleme penceresi kapanınca: izleme Shelly yoklamıyorsa aramayı da durdur. */
    @Synchronized
    fun stopDiscoveryIfIdle() {
        if (poll == null) { browser?.stop(); browser = null; browser2?.stop(); browser2 = null }
    }

    /** Bir yoklama turu (bilinen sonuç da hemen ekrana gitsin diye anında komuttan sonra da çağrılır). */
    fun pollNow() = io.execute { pollAll() }

    private fun pollAll() {
        var changed = false
        for (d in devices) {
            val host = host(d) ?: continue
            val r = get(host, ShellyProtocol.statusPath(d.gen), d.gen, credentials[d.id]).body?.let { ShellyProtocol.parseStatus(d.gen, it, d.channels) }
            if (r != null) {
                misses.remove(d.id)
                if (readings.put(d.id, r) != r) changed = true
            } else {
                val n = (misses[d.id] ?: 0) + 1
                misses[d.id] = n
                if (n >= MISSES_OFFLINE && readings.remove(d.id) != null) {
                    changed = true
                    Log.i(TAG, "${d.id} unreachable at $host")
                }
            }
        }
        if (changed) onChange?.invoke()
        if (devices.any { it.gen >= 2 }) syncSockets()
    }

    /**
     * Verilen adreste Shelly var mı (IP ile ekleme ve mDNS'ten bulunan). Bloklayıcı; ana thread'den çağırmayın.
     * Şifreliyse [cred] (yoksa kayıtlı şifre) ile durum okunarak şifre doğrulanır. Gen2'de kanal sayısı durumdan
     * sayılır; ölçen/ölçmeyen ayrımı yoklamada anlaşılır.
     */
    fun probe(host: String, cred: ShellyAuth.Credentials? = null): Found? {
        val info = get(host, "/shelly", 0, null).body?.let(ShellyProtocol::parseInfo) ?: return null
        val c = if (info.auth) cred ?: credentials[info.id] else null
        if (info.auth && c == null) return Found(host, info, supported = false)
        val status = get(host, ShellyProtocol.statusPath(info.gen), info.gen, c)
        if (info.auth && status.code == 401) return Found(host, info, supported = false, wrongPassword = cred != null)
        val full = if (info.gen >= 2) info.copy(channels = status.body?.let(ShellyProtocol::channelsOf) ?: 0) else info
        val ok = !info.auth || status.body != null
        // Rölesiz ölçer/sensör (EM, PM Mini, Add-on, H&T) de eklenir: durumda okunacak bir şey varsa.
        val readable = full.channels > 0 || status.body?.let { ShellyProtocol.parseStatus(info.gen, it, 0) } != null
        return Found(host, full, supported = ok && readable, credentials = c.takeIf { ok })
    }

    /**
     * Gen2+ Shelly'nin kendi Wi-Fi erişim noktasını ev ağı üzerinden kapatır (kurulumdan sonra açık kalmasın).
     * Döner: cihaz kabul etti mi. Bloklayıcı.
     */
    fun disableAp(host: String, gen: Int, cred: ShellyAuth.Credentials? = null): Boolean {
        val r = get(host, ShellyProtocol.apOffPath(), gen, cred).body ?: return false
        if (r.contains("\"code\"")) return false
        if (ShellyProtocol.restartRequired(r)) get(host, ShellyProtocol.rebootPath(gen), gen, cred)
        Log.i(TAG, "AP disabled at $host")
        return true
    }

    // ------------------------------------------------ Yerel WebSocket (Gen2+)

    /** Cihaz başına açık bağlantı; [host] değişince yeniden açılır. */
    private class Sock(val host: String, val ws: WebSocket) {
        @Volatile var authTried = false
        @Volatile var alive = false
    }
    private val sockets = ConcurrentHashMap<String, Sock>()
    /** Kopan bağlantının yeniden deneme beklemesi (ms); her kopuşta ikiye katlanır, en çok 5 dk. */
    private val backoff = ConcurrentHashMap<String, Long>()
    private val retryAt = ConcurrentHashMap<String, Long>()
    private val clientId = "switchguard-" + java.lang.Long.toHexString(random.nextLong() and 0xffffffL)
    private val wsHttp by lazy { http.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).pingInterval(30, TimeUnit.SECONDS).build() }
    private const val BACKOFF_MIN_MS = 10_000L
    private const val BACKOFF_MAX_MS = 300_000L

    /** Açık bağlantılar izlenen Gen2+ cihazlarla eşitlenir (yoklama turunda da çağrılır: kopanlar yeniden açılır). */
    @Synchronized
    private fun syncSockets() {
        val want = devices.filter { it.gen >= 2 }.associateBy { it.id }
        for ((id, s) in sockets) if (id !in want || host(want.getValue(id)) != s.host) {
            sockets.remove(id)
            runCatching { s.ws.close(1000, null) }
        }
        val now = System.currentTimeMillis()
        for ((id, d) in want) {
            if (sockets.containsKey(id)) continue
            if ((retryAt[id] ?: 0) > now) continue
            val host = host(d) ?: continue
            open(id, host)
        }
    }

    private fun open(id: String, host: String) {
        lateinit var sock: Sock
        val ws = wsHttp.newWebSocket(Request.Builder().url("ws://$host/rpc").build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                // Bildirimlerin gelmesi için geçerli "src" ile bir istek; şifreliyse 401 döner, aşağıda yanıtlanır.
                webSocket.send(ShellyProtocol.rpcFrame(1, clientId, "Shelly.GetDeviceInfo"))
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (sockets[id] !== sock) return
                when (val f = ShellyProtocol.parseWsFrame(text)) {
                    is ShellyProtocol.WsFrame.AuthRequired -> {
                        val cred = credentials[id]
                        if (cred == null || sock.authTried) { Log.i(TAG, "$id websocket: auth failed"); webSocket.close(1000, null); return }
                        sock.authTried = true
                        val cnonce = java.lang.Long.toHexString(random.nextLong())
                        val auth = ShellyAuth.rpcAuth(cred, f.challenge, cnonce) ?: return
                        webSocket.send(ShellyProtocol.rpcFrame(2, clientId, "Shelly.GetDeviceInfo", auth))
                    }
                    is ShellyProtocol.WsFrame.Events -> {
                        markAlive(sock)
                        if (f.updating) { Log.i(TAG, "$id firmware update"); FirmwareUpdates.mark(id) }
                        f.presses.forEach { (input, press) ->
                            Log.i(TAG, "$id input:$input ${press.shelly}")
                            onButton?.invoke(id, input, press)
                        }
                    }
                    ShellyProtocol.WsFrame.Status -> { markAlive(sock); pollSoon() }
                    ShellyProtocol.WsFrame.Other -> markAlive(sock)
                }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = dropped(id, sock)
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = dropped(id, sock)
        })
        sock = Sock(host, ws)
        sockets[id] = sock
    }

    private fun markAlive(s: Sock) {
        if (s.alive) return
        s.alive = true
        sockets.entries.firstOrNull { it.value === s }?.key?.let { backoff.remove(it) }
    }

    private fun dropped(id: String, s: Sock) {
        if (!sockets.remove(id, s)) return
        val wait = if (s.alive) BACKOFF_MIN_MS else ((backoff[id] ?: (BACKOFF_MIN_MS / 2)) * 2).coerceAtMost(BACKOFF_MAX_MS)
        backoff[id] = wait
        retryAt[id] = System.currentTimeMillis() + wait
    }

    @Synchronized
    private fun closeSockets() {
        sockets.values.forEach { runCatching { it.ws.close(1000, null) } }
        sockets.clear()
        backoff.clear()
        retryAt.clear()
    }

    /** NotifyStatus art arda gelir (güç her saniye değişebilir): en çok saniyede bir yoklama. */
    @Volatile private var pollQueued = false
    private fun pollSoon() {
        if (pollQueued) return
        pollQueued = true
        io.schedule({ pollQueued = false; pollAll() }, 300, TimeUnit.MILLISECONDS)
    }

    /** Döner: cihaz kabul etti mi. Bloklayıcı. */
    fun trySwitch(device: LocalDevice, channel: Int, on: Boolean): Boolean {
        val host = host(device) ?: return false
        val ok = get(host, ShellyProtocol.switchPath(device.gen, channel, on), device.gen, credentials[device.id]).body?.let { ShellyProtocol.isSwitchOk(device.gen, it, on) } == true
        Log.i(TAG, "switch ${device.id} ch=$channel on=$on ok=$ok")
        if (ok) {
            readings[device.id]?.let { readings[device.id] = it.copy(switches = it.switches + (channel to on)) }
            pollNow()
        }
        return ok
    }

    /** HTTP sonucu: [code] 0 = ulaşılamadı; [body] yalnızca başarılı yanıtta. */
    private class Res(val code: Int, val body: String?)

    /**
     * GET; [cred] varsa kimlik doğrulamalı. Gen1 Basic başlığı ilk istekte gider. Gen2 Digest: bilinen sorgu varsa
     * ilk istekte kullanılır; 401 gelirse (yeni ya da süresi dolmuş nonce) sorgu yenilenip bir kez daha denenir.
     */
    private fun get(host: String, path: String, gen: Int, cred: ShellyAuth.Credentials?): Res = runCatching {
        fun call(auth: String?): Pair<Res, String?> {
            val b = Request.Builder().url("http://$host$path")
            if (auth != null) b.header("Authorization", auth)
            return http.newCall(b.build()).execute().use { r ->
                Res(r.code, if (r.isSuccessful) r.body?.string() else null) to r.header("WWW-Authenticate")
            }
        }
        if (cred == null) return@runCatching call(null).first
        if (gen <= 1) return@runCatching call(ShellyAuth.basicHeader(cred)).first
        val known = digests[host]
        val (first, challenge) = call(known?.let { digestFor(it, cred, path) })
        if (first.code != 401) return@runCatching first
        val fresh = ShellyAuth.parseChallenge(challenge)?.let(::Digest) ?: return@runCatching first
        digests[host] = fresh
        call(digestFor(fresh, cred, path)).first
    }.getOrElse { Res(0, null) }

    private fun digestFor(d: Digest, cred: ShellyAuth.Credentials, uri: String): String {
        val cnonce = ByteArray(8).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        // Gen2'de kullanıcı adı her zaman "admin".
        return ShellyAuth.digestHeader(cred.copy(user = ShellyAuth.DEFAULT_USER), d.challenge, "GET", uri, d.nc.incrementAndGet(), cnonce)
    }
}
