package com.macerce.switchguard.api

import android.content.Context
import com.macerce.switchguard.core.CrealityProtocol
import com.macerce.switchguard.core.LanFound
import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.core.PJ
import com.macerce.switchguard.core.PrinterCommand
import com.macerce.switchguard.core.PrinterInfo
import com.macerce.switchguard.core.SdcpProtocol
import com.macerce.switchguard.core.ShellyAuth
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * WebSocket ile durum yollayan yazıcılar (Elegoo SDCP, Creality). Cihaz başına kalıcı bağlantı tutulur; gelen kısmi
 * iletiler birikmiş duruma işlenir. Son ileti [FRESH_MS]'den eskiyse yazıcı görünmüyor sayılır.
 */
abstract class WsPrinterLan(brand: String) : PrinterLan(brand) {
    protected class Link(val host: String) {
        @Volatile var ws: WebSocket? = null
        val state = JSONObject()
        @Volatile var lastMsg = 0L
        @Volatile var openedAt = 0L
        @Volatile var closed = false
    }

    private val links = ConcurrentHashMap<String, Link>()
    private val wsClient: OkHttpClient by lazy { http.newBuilder().readTimeout(0, TimeUnit.MILLISECONDS).pingInterval(20, TimeUnit.SECONDS).build() }

    protected abstract fun wsUrl(host: String): String
    /** İleti durumu güncelledi mi (birikmiş [state]'e işler). */
    protected abstract fun absorb(text: String, state: JSONObject): Boolean
    /** Bağlanınca ve her yoklamada gönderilen (durum isteği / canlılık). */
    protected abstract fun poke(d: LocalDevice?, mainboard: String?): String?
    protected abstract fun toInfo(d: LocalDevice, state: JSONObject): PrinterInfo?
    protected abstract fun commandText(d: LocalDevice, c: PrinterCommand): String?

    /** Elegoo'da isteklerin hedefi (anakart kimliği); Creality'de null. */
    protected open fun mainboard(d: LocalDevice): String? = null

    private fun open(key: String, host: String, d: LocalDevice?): Link {
        val link = Link(host)
        link.openedAt = System.currentTimeMillis()
        link.ws = wsClient.newWebSocket(Request.Builder().url(wsUrl(host)).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                poke(d, d?.let(::mainboard))?.let(webSocket::send)
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                val changed = synchronized(link.state) { runCatching { absorb(text, link.state) }.getOrDefault(false) }
                if (changed) link.lastMsg = System.currentTimeMillis()
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { link.closed = true }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { link.closed = true }
        })
        links[key] = link
        return link
    }

    private fun linkFor(d: LocalDevice, host: String): Link {
        val cur = links[d.id]
        if (cur != null && cur.host == host && !cur.closed) return cur
        // Kopan bağlantı en çok 15 sn'de bir yeniden kurulur.
        if (cur != null && cur.host == host && System.currentTimeMillis() - cur.openedAt < 15_000) return cur
        cur?.ws?.cancel()
        return open(d.id, host, d)
    }

    override fun readPrinter(d: LocalDevice, host: String, cred: ShellyAuth.Credentials?): PrinterInfo? {
        val link = linkFor(d, host)
        if (!link.closed) poke(d, mainboard(d))?.let { link.ws?.send(it) }
        // Yeni bağlantıda ilk ileti biraz bekletilir.
        if (link.lastMsg == 0L) repeat(30) { if (link.lastMsg == 0L && !link.closed) Thread.sleep(100) }
        if (System.currentTimeMillis() - link.lastMsg > FRESH_MS) return null
        return synchronized(link.state) { toInfo(d, link.state) }
    }

    override fun command(d: LocalDevice, host: String, c: PrinterCommand, cred: ShellyAuth.Credentials?): Boolean {
        val text = commandText(d, c) ?: return false
        val link = links[d.id]?.takeIf { !it.closed } ?: return false
        return link.ws?.send(text) == true
    }

    /** Geçici bağlantıyla yazıcıyı dener: [wait] ms içinde durum gelirse birikmiş durum, yoksa null. */
    protected fun peek(host: String, wait: Long): JSONObject? {
        val key = "probe@$host"
        val link = open(key, host, null)
        val until = System.currentTimeMillis() + wait
        while (System.currentTimeMillis() < until && link.lastMsg == 0L && !link.closed) Thread.sleep(100)
        link.ws?.close(1000, null)
        links.remove(key)
        return if (link.lastMsg > 0) synchronized(link.state) { JSONObject(link.state.toString()) } else null
    }

    override fun onStopped() {
        links.values.forEach { it.ws?.cancel() }
        links.clear()
    }

    companion object {
        const val FRESH_MS = 30_000L
    }
}

/**
 * Elegoo (Centauri Carbon, Saturn 3/4 Ultra, Mars 5 Ultra ...) SDCP v3. Keşif: UDP 3000'e "M99999" yayını, yazıcı
 * JSON'la yanıt verir. Şifre yok.
 */
object ElegooLan : WsPrinterLan(LocalDevice.BRAND_ELEGOO) {
    @Volatile private var discovering = false

    override fun wsUrl(host: String) = "ws://$host:${SdcpProtocol.WS_PORT}/websocket"

    override fun absorb(text: String, state: JSONObject): Boolean {
        val s = SdcpProtocol.status(text) ?: return false
        PJ.deepMerge(state, s)
        return true
    }

    override fun poke(d: LocalDevice?, mainboard: String?): String? = mainboard?.let { SdcpProtocol.request(it, SdcpProtocol.CMD_STATUS) }

    override fun mainboard(d: LocalDevice): String = d.id

    override fun toInfo(d: LocalDevice, state: JSONObject): PrinterInfo = SdcpProtocol.info(state)

    override fun commandText(d: LocalDevice, c: PrinterCommand): String? = SdcpProtocol.command(d.id, c)

    /** Yayınla sorar; [target] verilirse yalnız o adrese. Yanıtlar listeye girer. */
    fun ask(target: String?, waitMs: Int): List<LanFound> {
        val out = mutableListOf<LanFound>()
        runCatching {
            DatagramSocket().use { sock ->
                sock.broadcast = true
                sock.soTimeout = 400
                val msg = SdcpProtocol.DISCOVER.toByteArray()
                sock.send(DatagramPacket(msg, msg.size, InetAddress.getByName(target ?: "255.255.255.255"), SdcpProtocol.UDP_PORT))
                val buf = ByteArray(4096)
                val until = System.currentTimeMillis() + waitMs
                while (System.currentTimeMillis() < until) {
                    val p = DatagramPacket(buf, buf.size)
                    try { sock.receive(p) } catch (_: java.net.SocketTimeoutException) { continue }
                    SdcpProtocol.parseAnnounce(String(p.data, 0, p.length))?.let { a ->
                        out += LanFound(a.id, brand, a.host, a.model, 0, supported = true, name = a.name)
                    }
                }
            }
        }
        return out
    }

    override fun probe(host: String, cred: ShellyAuth.Credentials?, quickly: Boolean): LanFound? =
        ask(host, if (quickly) 700 else 2000).firstOrNull()

    override fun startDiscovery(context: Context) {
        if (discovering) return
        discovering = true
        io.execute {
            var n = 0
            while (discovering && n++ < 40) {
                ask(null, 2500).forEach(::remember)
                Thread.sleep(5000)
            }
            discovering = false
        }
    }

    override fun onDiscoveryStop() { discovering = false }
}

/** Creality fabrika yazılımı (K1, K1C, K1 Max, K2 Plus, Hi, Ender-3 V3): `ws://<ip>:9999`, şifre yok. IP ya da tarama. */
object CrealityLan : WsPrinterLan(LocalDevice.BRAND_CREALITY) {
    override fun wsUrl(host: String) = "ws://$host:${CrealityProtocol.WS_PORT}"

    override fun absorb(text: String, state: JSONObject): Boolean {
        val o = runCatching { JSONObject(text) }.getOrNull() ?: return false
        if (!CrealityProtocol.isStatus(o) && state.length() == 0) return false
        PJ.deepMerge(state, o)
        return true
    }

    private var beat = 0
    override fun poke(d: LocalDevice?, mainboard: String?): String =
        if (d == null || beat++ % 6 == 0) CrealityProtocol.REQUEST_ALL else CrealityProtocol.HEARTBEAT

    override fun toInfo(d: LocalDevice, state: JSONObject): PrinterInfo = CrealityProtocol.info(state)

    override fun commandText(d: LocalDevice, c: PrinterCommand): String = CrealityProtocol.command(c)

    override fun probe(host: String, cred: ShellyAuth.Credentials?, quickly: Boolean): LanFound? {
        // Tarama: önce port açık mı (WebSocket kurmak pahalı).
        val open = runCatching {
            java.net.Socket().use { it.connect(InetSocketAddress(host, CrealityProtocol.WS_PORT), if (quickly) 500 else 2000) }
        }.isSuccess
        if (!open) return null
        val s = peek(host, if (quickly) 1500 else 4000) ?: return null
        if (!CrealityProtocol.isStatus(s)) return null
        val model = PJ.str(s, "model") ?: "Creality"
        val id = "creality-" + (PJ.str(s, "hostname") ?: host).replace(Regex("[^A-Za-z0-9]+"), "-").lowercase()
        return LanFound(id, brand, host, if (model.startsWith("Creality", true)) model else "Creality $model", 0, supported = true, name = PJ.str(s, "hostname"))
    }
}
