package com.macerce.switchguard.api

import android.content.Context
import android.net.wifi.WifiManager
import android.util.Log
import com.macerce.switchguard.core.BambuProtocol
import com.macerce.switchguard.core.LanFound
import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.core.Mqtt
import com.macerce.switchguard.core.PrinterCommand
import com.macerce.switchguard.core.PrinterInfo
import com.macerce.switchguard.core.ShellyAuth
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Tek bir MQTT bağlantısı (TLS, 8883). Kendi iş parçacığında okur; konu/yük [onMessage]'a gider. Kopunca [alive] false
 * olur, yeniden bağlanmayı sahibi yapar.
 */
class MqttLink(
    private val host: String, private val port: Int, private val user: String, private val password: String,
    private val factory: SSLSocketFactory, private val topics: List<String>,
    private val onMessage: (String, String) -> Unit, private val onConnected: (MqttLink) -> Unit = {},
) {
    @Volatile var alive = true
        private set
    @Volatile var connected = false
        private set
    /** CONNACK dönüş kodu (0 kabul; 4/5 şifre hatalı/yetkisiz); bağlanılamadıysa -1. */
    @Volatile var refused = -1
        private set
    val startedAt = System.currentTimeMillis()
    @Volatile private var socket: Socket? = null
    @Volatile private var out: OutputStream? = null

    fun start(): MqttLink {
        Thread({ run() }, "mqtt-$host").apply { isDaemon = true }.start()
        return this
    }

    private fun run() {
        try {
            // apply içinde "port" Socket.port'a (0) çözülür: dışarıda kur.
            val raw = Socket()
            raw.connect(InetSocketAddress(host, port), 5000)
            raw.soTimeout = 75_000
            val s = factory.createSocket(raw, host, port, true) as SSLSocket
            socket = s
            s.startHandshake()
            val o = s.outputStream
            out = o
            val input = java.io.BufferedInputStream(s.inputStream)
            write(Mqtt.connect("sg_" + java.util.UUID.randomUUID().toString().take(12), user, password))
            val ack = Mqtt.read(input)
            refused = Mqtt.connackCode(ack)
            if (refused != 0) { Log.w(TAG, "$host connack=$refused"); return }
            if (topics.isNotEmpty()) write(Mqtt.subscribe(1, topics))
            connected = true
            onConnected(this)
            var lastPing = System.currentTimeMillis()
            s.soTimeout = 5_000
            while (alive) {
                val p = try { Mqtt.read(input) } catch (_: java.net.SocketTimeoutException) { null }
                if (p != null) Mqtt.parsePublish(p)?.let { (t, m) -> runCatching { onMessage(t, m) } }
                if (System.currentTimeMillis() - lastPing > 30_000) { write(Mqtt.ping()); lastPing = System.currentTimeMillis() }
            }
        } catch (e: Exception) {
            if (alive) Log.i(TAG, "$host closed: ${e.javaClass.simpleName} ${e.message}")
        } finally {
            connected = false
            alive = false
            runCatching { socket?.close() }
        }
    }

    @Synchronized private fun write(b: ByteArray) { out?.let { it.write(b); it.flush() } }

    fun publish(topic: String, payload: String): Boolean =
        connected && runCatching { write(Mqtt.publish(topic, payload)) }.isSuccess

    fun close() {
        alive = false
        runCatching { write(Mqtt.disconnect()) }
        runCatching { socket?.close() }
    }

    companion object { private const val TAG = "MqttLink" }
}

/**
 * Bambu Lab yazıcıları. İki yol, aynı anda kullanılabilir:
 *  - Yerel ağ: yazıcının kendi MQTT sunucusu (TLS 8883, kullanıcı "bblp", şifre = ekrandaki erişim kodu). En hızlısı;
 *    "LAN Only" kipinde de çalışır. Keşif: yazıcının UDP 2021/1990 SSDP duyuruları.
 *  - Bulut (uzaktan): Bambu hesabıyla giriş ([BambuCloud]); evden uzaktayken de sıcaklık, ilerleme ve süreler gelir.
 *    Komutların bulut üzerinden kabulü yazıcının yazılımına bağlıdır (reddedilirse yalnız izleme).
 * Hangi yoldan gelirse gelsin rapor aynı birikmiş duruma işlenir; komut önce yerel bağlantıdan gider.
 */
object BambuLan : PrinterLan(LocalDevice.BRAND_BAMBU) {
    const val CLOUD = "bambu-cloud"
    private const val NO_HOST = "cloud"

    private val states = ConcurrentHashMap<String, JSONObject>()
    private val lastSeen = ConcurrentHashMap<String, Long>()
    private val lastRemote = ConcurrentHashMap<String, Boolean>()
    private val lastPushAll = ConcurrentHashMap<String, Long>()
    private val lan = ConcurrentHashMap<String, MqttLink>()
    @Volatile private var cloud: MqttLink? = null
    @Volatile private var cloudKey: String? = null

    override fun host(d: LocalDevice): String = found[d.id]?.host?.takeIf { it.isNotEmpty() } ?: d.ip ?: NO_HOST
    override fun seenHost(d: LocalDevice): String? = if (lastRemote[d.id] == true) "Bambu Cloud" else host(d).takeIf { it != NO_HOST }

    /** Kayıtlı bulut hesabı: (bölge, uid, anahtar). */
    private fun account(): Triple<String, String, String>? = cred(CLOUD)?.let { c ->
        val parts = c.user.split('|')
        if (parts.size >= 2 && c.password.isNotEmpty()) Triple(parts[0], parts[1], c.password) else null
    }

    private fun onReport(serial: String, payload: String, remote: Boolean) {
        val o = runCatching { JSONObject(payload) }.getOrNull() ?: return
        BambuProtocol.commandResult(o)?.let { (cmd, ok) -> if (!ok) Log.w(tag, "$serial rejected $cmd (${if (remote) "cloud" else "lan"})") }
        val st = states.getOrPut(serial) { JSONObject() }
        val changed = synchronized(st) { BambuProtocol.merge(st, o) }
        if (changed) { lastSeen[serial] = System.currentTimeMillis(); lastRemote[serial] = remote }
    }

    private fun serialOf(topic: String) = topic.removePrefix("device/").substringBefore('/')

    private fun ensureLan(d: LocalDevice, host: String, cred: ShellyAuth.Credentials?) {
        if (host == NO_HOST || cred == null) return
        val cur = lan[d.id]
        if (cur != null && (cur.alive || System.currentTimeMillis() - cur.startedAt < 20_000)) return
        cur?.close()
        lan[d.id] = MqttLink(host, BambuProtocol.PORT, BambuProtocol.LAN_USER, cred.password, trustAllFactory,
            listOf("device/${d.id}/report"), onMessage = { t, m -> onReport(serialOf(t), m, remote = false) },
            onConnected = { it.publish("device/${d.id}/request", BambuProtocol.pushAll()) }).start()
    }

    private fun ensureCloud() {
        val acc = account() ?: run { cloud?.close(); cloud = null; return }
        val serials = watched().map { it.id }.sorted()
        if (serials.isEmpty()) return
        val key = acc.toString() + serials
        val cur = cloud
        if (cur != null && cloudKey == key && (cur.alive || System.currentTimeMillis() - cur.startedAt < 30_000)) return
        // Anahtar geçersizse (5) sık denenip hesabı kilitletmesin.
        if (cur != null && cloudKey == key && cur.refused in 4..5 && System.currentTimeMillis() - cur.startedAt < 600_000) return
        cur?.close()
        cloudKey = key
        cloud = MqttLink(BambuCloud.mqttHost(acc.first), BambuProtocol.PORT, "u_${acc.second}", acc.third,
            SSLSocketFactory.getDefault() as SSLSocketFactory, serials.map { "device/$it/report" },
            onMessage = { t, m -> onReport(serialOf(t), m, remote = true) },
            onConnected = { link -> serials.forEach { link.publish("device/$it/request", BambuProtocol.pushAll()) } }).start()
    }

    override fun onStarted() { io.execute { runCatching { ensureCloud() } } }

    override fun readPrinter(d: LocalDevice, host: String, cred: ShellyAuth.Credentials?): PrinterInfo? {
        ensureLan(d, host, cred)
        ensureCloud()
        val now = System.currentTimeMillis()
        val seen = lastSeen[d.id] ?: 0L
        // P1/A1 yalnız değişeni yollar: uzun sessizlikte tam durum istenir (en çok dakikada bir).
        if (now - seen > 30_000 && now - (lastPushAll[d.id] ?: 0L) > 60_000) {
            lastPushAll[d.id] = now
            val req = "device/${d.id}/request"
            lan[d.id]?.publish(req, BambuProtocol.pushAll()) == true || cloud?.publish(req, BambuProtocol.pushAll()) == true
        }
        if (now - seen > 90_000) return null
        val st = states[d.id] ?: return null
        return synchronized(st) { BambuProtocol.info(st, d.id, now, remote = lastRemote[d.id] == true) }
    }

    override fun command(d: LocalDevice, host: String, c: PrinterCommand, cred: ShellyAuth.Credentials?): Boolean {
        val payload = BambuProtocol.command(c) ?: return false
        val topic = "device/${d.id}/request"
        return lan[d.id]?.publish(topic, payload) == true || cloud?.publish(topic, payload) == true
    }

    override fun onStopped() {
        lan.values.forEach { it.close() }
        lan.clear()
        cloud?.close(); cloud = null; cloudKey = null
    }

    /** Hesap değişti (giriş / çıkış): bulut bağlantısı yeniden kurulur. */
    fun accountChanged() { io.execute { cloud?.close(); cloud = null; cloudKey = null; runCatching { ensureCloud() } } }

    /**
     * Adresteki yazıcı: TLS sertifikasının adı (CN) yazıcının seri numarasıdır. Erişim kodu yoksa kilitli döner;
     * kod verilirse MQTT girişiyle doğrulanır.
     */
    override fun probe(host: String, cred: ShellyAuth.Credentials?, quickly: Boolean): LanFound? {
        val serial = runCatching {
            val raw = Socket().apply { connect(InetSocketAddress(host, BambuProtocol.PORT), if (quickly) 600 else 2500); soTimeout = 4000 }
            (trustAllFactory.createSocket(raw, host, BambuProtocol.PORT, true) as SSLSocket).use { s ->
                s.startHandshake()
                val cert = s.session.peerCertificates.firstOrNull() as? java.security.cert.X509Certificate
                cert?.subjectX500Principal?.name?.split(',')?.map { it.trim() }?.firstOrNull { it.startsWith("CN=") }?.removePrefix("CN=")
            }
        }.getOrNull()?.takeIf { it.length >= 8 } ?: return null
        val model = found[serial]?.model ?: BambuProtocol.model(serial)
        val name = found[serial]?.name
        val c = cred ?: cred(serial) ?: found[serial]?.credentials
            ?: return LanFound(serial, brand, host, model, 0, supported = false, locked = true, name = name)
        val link = MqttLink(host, BambuProtocol.PORT, BambuProtocol.LAN_USER, c.password, trustAllFactory, emptyList(), { _, _ -> }).start()
        val until = System.currentTimeMillis() + 6000
        while (System.currentTimeMillis() < until && link.alive && !link.connected) Thread.sleep(100)
        val ok = link.connected
        val refused = link.refused
        link.close()
        return when {
            ok -> LanFound(serial, brand, host, model, 0, supported = true, credentials = ShellyAuth.Credentials(BambuProtocol.LAN_USER, c.password), name = name)
            refused in 4..5 -> LanFound(serial, brand, host, model, 0, supported = false, locked = true, wrongPassword = true, name = name)
            else -> null
        }
    }

    // --- SSDP keşfi ---
    @Volatile private var listening = false
    private var lock: WifiManager.MulticastLock? = null

    override fun startDiscovery(context: Context) {
        if (listening) return
        listening = true
        runCatching {
            lock = context.applicationContext.getSystemService(WifiManager::class.java)?.createMulticastLock("switchguard-bambu")?.apply {
                setReferenceCounted(false); acquire()
            }
        }
        for (port in listOf(2021, 1990)) Thread({ listen(port) }, "bambu-ssdp-$port").apply { isDaemon = true }.start()
    }

    private fun listen(port: Int) {
        runCatching {
            MulticastSocket(null).use { sock ->
                sock.reuseAddress = true
                sock.bind(InetSocketAddress(port))
                runCatching { @Suppress("DEPRECATION") sock.joinGroup(InetAddress.getByName("239.255.255.250")) }
                sock.soTimeout = 1000
                val buf = ByteArray(2048)
                while (listening) {
                    val p = DatagramPacket(buf, buf.size)
                    try { sock.receive(p) } catch (_: java.net.SocketTimeoutException) { continue }
                    BambuProtocol.parseAnnounce(String(p.data, 0, p.length))?.let { a ->
                        val prev = found[a.serial]
                        if (prev?.host != a.host) remember(
                            (prev ?: LanFound(a.serial, brand, a.host, a.model, 0, supported = false, locked = cred(a.serial) == null, name = a.name))
                                .copy(host = a.host, name = prev?.name ?: a.name)
                        )
                    }
                }
            }
        }.onFailure { Log.i(tag, "ssdp $port: ${it.message}") }
    }

    override fun onDiscoveryStop() {
        listening = false
        runCatching { lock?.release() }
        lock = null
    }
}

/**
 * Bambu Lab bulut hesabı: giriş (şifre, gerekirse e-postaya gelen kod), kullanıcı kimliği ve yazıcı listesi.
 * Uç noktalar Bambu Studio / OrcaSlicer'ın kullandıklarıdır. Bölge: "global" ya da "cn".
 */
object BambuCloud {
    private val http = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
    private val json = "application/json".toMediaType()

    fun apiHost(region: String) = if (region == "cn") "https://api.bambulab.cn" else "https://api.bambulab.com"
    fun mqttHost(region: String) = if (region == "cn") "cn.mqtt.bambulab.com" else "us.mqtt.bambulab.com"

    private fun req(url: String, token: String? = null) = Request.Builder().url(url)
        .header("User-Agent", "bambu_network_agent/01.09.05.01")
        .header("X-BBL-Client-Name", "OrcaSlicer").header("X-BBL-Client-Type", "slicer").header("X-BBL-Client-Version", "01.09.05.51")
        .header("Accept", "application/json")
        .also { if (token != null) it.header("Authorization", "Bearer $token") }

    private fun post(url: String, body: JSONObject): Pair<Int, String?> = runCatching {
        http.newCall(req(url).post(body.toString().toRequestBody(json)).build()).execute().use { it.code to it.body?.string() }
    }.getOrElse { 0 to null }

    private fun get(url: String, token: String): String? = runCatching {
        http.newCall(req(url, token).get().build()).execute().use { if (it.isSuccessful) it.body?.string() else null }
    }.getOrNull()

    /** Bloklayıcı. [code] verilirse e-posta koduyla giriş. */
    fun login(region: String, email: String, password: String?, code: String?): BambuProtocol.Login {
        val body = JSONObject().put("account", email)
        if (code != null) body.put("code", code) else body.put("password", password ?: "").put("apiError", "")
        val (status, text) = post("${apiHost(region)}/v1/user-service/user/login", body)
        if (status == 0) return BambuProtocol.Login.Failed(null)
        return BambuProtocol.parseLogin(status, text)
    }

    fun sendCode(region: String, email: String): Boolean =
        post("${apiHost(region)}/v1/user-service/user/sendemail/code", JSONObject().put("email", email).put("type", "codeLogin")).first in 200..299

    fun uid(region: String, token: String): String? =
        get("${apiHost(region)}/v1/design-user-service/my/preference", token)?.let { runCatching { JSONObject(it).get("uid").toString() }.getOrNull() }

    fun printers(region: String, token: String): List<BambuProtocol.CloudPrinter>? =
        get("${apiHost(region)}/v1/iot-service/api/user/bind", token)?.let(BambuProtocol::parseBind)
}
