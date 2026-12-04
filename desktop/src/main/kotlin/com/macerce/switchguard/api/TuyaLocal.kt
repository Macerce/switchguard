package com.macerce.switchguard.api

import com.macerce.switchguard.desktop.Log
import com.macerce.switchguard.core.TuyaLocalProtocol
import com.macerce.switchguard.core.TuyaLocalProtocol.Version
import java.io.IOException
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap

/**
 * Tuya cihazlarına yerel ağdan bağlanır (bulut ve API kotası harcamadan): UDP 6666/6667 duyurularından cihazın
 * IP'si ve protokol sürümü öğrenilir, cihaz başına kalıcı bir TCP bağlantısı açılır. Cihaz değişiklikleri kendisi
 * iter; güç ölçen prizlerde ölçüm de istenir: uygulama öndeyken [FAST_MS], arkada güç çekerken [SLOW_MS] aralıkla.
 *
 * Yerel anahtar ve DP kimlik → kod eşlemesi buluttan bir kez alınır (çağıran sağlar, bkz. [Device]).
 * Bloklayıcı işler kendi iş parçacıklarında; dinleyici o iş parçacıklarından çağrılır.
 */
object TuyaLocal {
    private const val TAG = "TuyaLocal"
    const val FAST_MS = 5_000L
    const val SLOW_MS = 30_000L
    private const val QUERY_MS = 30_000L
    private const val HEARTBEAT_MS = 10_000L
    private const val SILENT_MS = 45_000L
    private const val CONNECT_TIMEOUT_MS = 5_000
    private val GUESSES = listOf("3.3", "3.4", "3.5")

    /** [dpCodes]: DP kimliği ("19") → durum kodu ("cur_power"). [refreshDps]: ölçümü istenecek DP'ler. */
    data class Device(val id: String, val key: String, val dpCodes: Map<String, String>) {
        val refreshDps: List<Int> = dpCodes.filterValues { it in MEASURED }.keys.mapNotNull { it.toIntOrNull() }.sorted()
    }

    interface Listener {
        /** Cihazdan gelen değerler, durum koduna çevrilmiş ("switch_1" → true, "cur_power" → 17867). */
        fun onValues(deviceId: String, values: Map<String, Any?>)
        /** Yerel bağlantı kuruldu / koptu. */
        fun onLink(deviceId: String, up: Boolean)
        /** Cihaz anahtarı tutmuyor (yeniden eşleştirilmiş olabilir): çağıran buluttan yenisini almalı. */
        fun onKeyProblem(deviceId: String)
    }

    private val MEASURED = setOf("cur_power", "cur_current", "cur_voltage")

    @Volatile private var running = false
    @Volatile private var devices: Map<String, Device> = emptyMap()
    @Volatile private var listener: Listener? = null
    /** Uygulama önde mi (sık ölçüm). */
    @Volatile var fast: () -> Boolean = { false }
    /** Cihazın bilinen gücü (W); arka planda yalnız çeken prizlerin ölçümü istenir. */
    @Volatile var powerOf: (String) -> Double = { 0.0 }

    private val seen = ConcurrentHashMap<String, TuyaLocalProtocol.Announce>()
    private val links = ConcurrentHashMap<String, Link>()
    private val unsupported = ConcurrentHashMap.newKeySet<String>()
    /** "device22" sorgusu isteyen cihazlar ([TuyaLocalProtocol.query22]). */
    private val device22 = ConcurrentHashMap.newKeySet<String>()
    private val udp = mutableListOf<DatagramSocket>()
    private var release: (() -> Unit)? = null

    fun isLive(deviceId: String): Boolean = links[deviceId]?.live == true
    fun liveIds(): Set<String> = links.filterValues { it.live }.keys.toSet()
    fun announced(deviceId: String): TuyaLocalProtocol.Announce? = seen[deviceId]

    /** Kullanıcının yazdığı sabit adresler (cihaz → IP). */
    @Volatile private var pinned: Map<String, String> = emptyMap()
    /** Bu çalışmada UDP duyurusu gerçekten alınan cihazlar (duyuru sabit adresten önce gelir). */
    private val heard = ConcurrentHashMap.newKeySet<String>()

    /**
     * Bağlanılacak adres: bu çalışmada duyulan adres > kullanıcının sabit IP'si > daha önce görülen adres. Sabit IP'de
     * protokol sürümü bilinmiyorsa (cihaz hiç duyulmadıysa) sürümler sırayla denenir ([GUESSES]); duyuru gelince
     * doğrusuna geçilir.
     */
    private fun address(id: String): TuyaLocalProtocol.Announce? {
        val s = seen[id]
        if (s != null && id in heard) return s
        val ip = pinned[id] ?: return s
        return TuyaLocalProtocol.Announce(id, ip, s?.version ?: GUESSES[(guess[id] ?: 0) % GUESSES.size])
    }

    /** Sürümü tahmin edilen cihaz (sabit IP, hiç duyulmadı): anahtar hatası sürüm hatası olabilir. */
    private fun guessed(id: String): Boolean = pinned[id] != null && seen[id] == null
    private val guess = ConcurrentHashMap<String, Int>()

    /** Sabit adresleri günceller; değişen cihazın bağlantısı yeni adresle yeniden kurulur. */
    fun pin(map: Map<String, String>) {
        val before = pinned.keys.union(map.keys).associateWith { address(it) }
        pinned = map
        before.forEach { (id, old) -> if (address(id) != old) { links.remove(id)?.close(); if (id in devices) ensureLink(id) } }
    }

    /** Yeni ya da IP'si değişen duyuru (kalıcı saklamak için; UDP portu alınamazsa son bilinen adresle bağlanılır). */
    @Volatile var onSeen: ((TuyaLocalProtocol.Announce) -> Unit)? = null

    /** Daha önce görülen adresler (uygulama yeniden açıldığında duyuruyu beklemeden bağlanmak için). */
    fun seed(list: Collection<TuyaLocalProtocol.Announce>) {
        list.forEach { seen.putIfAbsent(it.deviceId, it) }
    }

    /**
     * Başlatır ya da izlenen cihazları günceller. [lock]: Android'de Wi-Fi yayınlarını almak için çoklu yayın kilidi
     * (döndürdüğü işlev kilidi bırakır); masaüstünde null.
     */
    @Synchronized
    fun start(list: Collection<Device>, l: Listener, lock: (() -> (() -> Unit))? = null) {
        devices = list.associateBy { it.id }
        listener = l
        if (!running) {
            running = true
            release = runCatching { lock?.invoke() }.getOrNull()
            for (port in listOf(TuyaLocalProtocol.UDP_PORT_PLAIN, TuyaLocalProtocol.UDP_PORT_ENCRYPTED)) listen(port)
        }
        links.keys.filter { it !in devices }.forEach { links.remove(it)?.close() }
        devices.keys.forEach(::ensureLink)
    }

    @Synchronized
    fun stop() {
        if (!running) return
        running = false
        devices = emptyMap()
        heard.clear()
        links.values.forEach { it.close() }
        links.clear()
        synchronized(udp) { udp.forEach { runCatching { it.close() } }; udp.clear() }
        runCatching { release?.invoke() }
        release = null
    }

    private fun ensureLink(id: String) {
        if (!running || id in unsupported || address(id) == null) return
        links.compute(id) { _, old -> old?.takeIf { it.isAlive } ?: Link(id).also { it.start() } }
    }

    private fun listen(port: Int) {
        val socket = runCatching {
            DatagramSocket(null).apply { reuseAddress = true; broadcast = true; soTimeout = 2_000; bind(InetSocketAddress(port)) }
        }.getOrElse {
            Log.w(TAG, "UDP $port bind failed: ${it.message}")
            return
        }
        synchronized(udp) { udp += socket }
        Thread({
            val buf = ByteArray(2048)
            while (running && !socket.isClosed) {
                val p = DatagramPacket(buf, buf.size)
                try {
                    socket.receive(p)
                } catch (_: SocketTimeoutException) {
                    continue
                } catch (e: IOException) {
                    if (running) Log.w(TAG, "UDP $port: ${e.message}")
                    break
                }
                val a = TuyaLocalProtocol.decodeUdp(buf.copyOf(p.length)) ?: continue
                val stored = seen[a.deviceId]
                val using = address(a.deviceId)
                seen[a.deviceId] = a
                heard += a.deviceId
                if (stored == null || stored.ip != a.ip || stored.version != a.version) {
                    Log.i(TAG, "seen ${a.deviceId} at ${a.ip} v${a.version} watched=${a.deviceId in devices}")
                    runCatching { onSeen?.invoke(a) }
                }
                // Bağlantı başka adres ya da sürümle kurulduysa (eski kayıt, sabit IP, varsayılan 3.3) duyurulana geçilir.
                if (using != null && (using.ip != a.ip || using.version != a.version)) links.remove(a.deviceId)?.close()
                if (a.deviceId in devices) ensureLink(a.deviceId)
            }
        }, "tuya-udp-$port").apply { isDaemon = true }.start()
    }

    /** Bir cihazın kalıcı bağlantısı; koparsa artan beklemeyle yeniden dener. */
    private class Link(val id: String) : Thread("tuya-local-$id") {
        @Volatile var live = false
        @Volatile private var closed = false
        @Volatile private var socket: Socket? = null

        init { isDaemon = true }

        fun close() {
            closed = true
            runCatching { socket?.close() }
            interrupt()
        }

        override fun run() {
            var backoff = 5_000L
            while (running && !closed) {
                val d = devices[id] ?: break
                val a = address(id) ?: break
                val version = Version.parse(a.version)
                if (version == null) {
                    Log.i(TAG, "$id: protocol ${a.version} not supported")
                    unsupported += id
                    break
                }
                try {
                    session(d, a.ip, version)
                    backoff = 5_000L
                } catch (e: UnsupportedDevice) {
                    if (version == TuyaLocalProtocol.Version.V33 && id !in device22) {
                        // Eski 3.3 cihaz: "device22" sorgusuyla hemen yeniden denenir.
                        Log.i(TAG, "$id: device answers 'data unvalid', switching to device22 query")
                        device22 += id
                        backoff = 1_000L
                    } else if (guessed(id) && !live) {
                        guess[id] = (guess[id] ?: 0) + 1
                    } else {
                        Log.i(TAG, "$id: device22 query rejected too, not supported")
                        unsupported += id
                        break
                    }
                } catch (e: BadKey) {
                    if (guessed(id)) {
                        // Sabit IP'de sürüm tahmini tutmadı: sıradaki sürüm denenir (anahtar yenilenmez).
                        guess[id] = (guess[id] ?: 0) + 1
                        Log.i(TAG, "$id: v${a.version} rejected at pinned ${a.ip}, trying next version")
                        backoff = 5_000L
                    } else {
                        Log.w(TAG, "$id: local key rejected")
                        listener?.onKeyProblem(id)
                        backoff = 60_000L
                    }
                } catch (e: Exception) {
                    if (!closed) Log.w(TAG, "$id: ${e.javaClass.simpleName} ${e.message}")
                    // Sürümü tahmin edilen cihaz hiç yanıt vermediyse sıradaki sürüm denenir.
                    if (guessed(id) && !live) guess[id] = (guess[id] ?: 0) + 1
                }
                if (live) { live = false; listener?.onLink(id, false) }
                runCatching { socket?.close() }
                if (closed || !running) break
                try { sleep(backoff) } catch (_: InterruptedException) { break }
                backoff = (backoff * 2).coerceAtMost(60_000L)
            }
            if (live) { live = false; listener?.onLink(id, false) }
            links.remove(id, this)
        }

        private fun session(d: Device, ip: String, version: Version) {
            val s = Socket()
            socket = s
            s.connect(InetSocketAddress(ip, TuyaLocalProtocol.PORT), CONNECT_TIMEOUT_MS)
            s.soTimeout = 1_000
            s.tcpNoDelay = true
            val out = s.getOutputStream()
            val reader = Reader(s.getInputStream())
            val session = TuyaLocalProtocol.Session(version, d.key)
            fun send(p: Pair<Int, ByteArray>) { out.write(session.pack(p.first, p.second)); out.flush() }
            if (session.needsNegotiation) {
                out.write(session.negotiationStart()); out.flush()
                val reply = reader.next(session, 5_000) ?: throw BadKey()
                val finish = session.negotiationFinish(reply) ?: throw BadKey()
                out.write(finish); out.flush()
            }
            fun query() = send(
            if (d.id in device22) TuyaLocalProtocol.query22(d.id, d.dpCodes.keys) else TuyaLocalProtocol.query(version, d.id)
            )
            query()
            var lastQuery = System.currentTimeMillis()
            var lastRefresh = 0L
            var lastBeat = lastQuery
            var lastRx = lastQuery
            var gotAny = false
            var undecodable = 0
            while (running && !closed && devices.containsKey(d.id)) {
                val m = reader.next(session, 1_000)
                val now = System.currentTimeMillis()
                if (m != null) {
                    lastRx = now
                    val dps = TuyaLocalProtocol.dps(m.text)
                    if (dps === TuyaLocalProtocol.UNSUPPORTED) throw UnsupportedDevice()
                    // 3.3'te yanlış anahtarla şifre "çözülür" ama JSON çıkmaz.
                    if (dps == null && m.payload.isNotEmpty() && m.payload[0] != '{'.code.toByte() && !gotAny && ++undecodable >= 2) throw BadKey()
                    if (!dps.isNullOrEmpty()) {
                        if (!live) { live = true; listener?.onLink(d.id, true) }
                        gotAny = true
                        val values = dps.mapNotNull { (k, v) -> d.dpCodes[k]?.let { it to v } }.toMap()
                        if (values.isNotEmpty()) listener?.onValues(d.id, values)
                    }
                } else if (reader.garbled && !gotAny) {
                    // 3.3: çerçeve doğru ama şifre çözülmedi = anahtar yanlış.
                    throw BadKey()
                }
                val every = when {
                    fast() -> FAST_MS
                    powerOf(d.id) >= 20.0 -> SLOW_MS
                    else -> 0L
                }
                if (every > 0 && d.refreshDps.isNotEmpty() && now - lastRefresh >= every) {
                    send(TuyaLocalProtocol.updateDps(d.refreshDps)); lastRefresh = now
                }
                if (now - lastQuery >= QUERY_MS) { query(); lastQuery = now }
                if (now - lastBeat >= HEARTBEAT_MS) { send(TuyaLocalProtocol.heartbeat(d.id)); lastBeat = now }
                if (now - lastRx > SILENT_MS) throw IOException("no reply for ${SILENT_MS / 1000}s")
            }
        }
    }

    /** Akıştan çerçeve toplar. */
    private class Reader(private val input: InputStream) {
        private var buf = ByteArray(8192)
        private var len = 0
        /** Son çerçeve sağlamdı ama içeriği çözülemedi. */
        var garbled = false
            private set

        fun next(session: TuyaLocalProtocol.Session, waitMs: Long): TuyaLocalProtocol.Message? {
            val until = System.currentTimeMillis() + waitMs
            while (true) {
                while (len > 0) {
                    val r = session.unpack(buf, len) ?: break
                    val (msg, used) = r
                    System.arraycopy(buf, used, buf, 0, len - used)
                    len -= used
                    garbled = msg == null && used > 20
                    if (msg != null) return msg
                    if (garbled) return null
                }
                if (System.currentTimeMillis() >= until) return null
                if (len == buf.size) buf = buf.copyOf(buf.size * 2)
                val n = try {
                    input.read(buf, len, buf.size - len)
                } catch (_: SocketTimeoutException) {
                    if (System.currentTimeMillis() >= until) return null else continue
                }
                if (n < 0) throw IOException("closed by device")
                len += n
            }
        }
    }

    private class BadKey : IOException("bad key")
    private class UnsupportedDevice : IOException("unsupported")
}
