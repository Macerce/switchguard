package com.macerce.switchguard.api

import com.macerce.switchguard.desktop.Log
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.LanProtocol
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.Inet4Address
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceInfo
import javax.jmdns.ServiceListener

/**
 * eWeLink cihazlarını yerel ağda (mDNS) bulur, TXT duyurularından durumlarını okur ve komutu buluta uğramadan
 * doğrudan cihaza gönderir (bkz. [LanProtocol]). Yalnızca izleme açıkken ve ayar açıksa çalışır.
 * Masaüstü: telefondaki NsdManager yerine JmDNS ([Mdns]); TXT güncellemesi gelmese de bilinen cihazlar
 * [RERESOLVE_MS]'de bir yeniden okunur.
 */
object EwelinkLan {
    private const val TAG = "EwelinkLan"
    private const val RERESOLVE_MS = 30_000L
    private val TYPE = Mdns.fq(LanProtocol.SERVICE_TYPE)

    /** Yerel ağda görülen cihaz. */
    /** [decoded]: duyurunun içeriği okunabildi (şifresiz DIY kipi ya da anahtarı bilinen hesap cihazı). */
    data class Entry(val host: String, val port: Int, val seq: Long, val switches: Map<Int, Boolean>, val seenAt: Long, val decoded: Boolean = true)

    private val entries = ConcurrentHashMap<String, Entry>()
    /** mDNS servis adı → cihaz kimliği (servis kaybolunca kaydı silmek için). */
    private val serviceIds = ConcurrentHashMap<String, String>()
    @Volatile private var keys: Map<String, String> = emptyMap()
    @Volatile private var onAnnounce: ((String, Map<Int, Boolean>) -> Unit)? = null

    /** Duyuruda güç/gerilim/akım ölçümü geldi (cihaz, params). */
    @Volatile var onParams: ((String, org.json.JSONObject) -> Unit)? = null
    private val POWER_KEYS = setOf("power", "voltage", "current")
    /** Bir cihaz yerel ağda ilk kez görülünce ya da kaybolunca (yerel ağdan eklenen cihazların çevrimiçi durumu). */
    @Volatile var onPresence: ((String) -> Unit)? = null

    @Volatile private var listener: ServiceListener? = null
    private var dns: JmDNS? = null
    private val known = ConcurrentHashMap.newKeySet<String>()
    @Volatile private var reresolveThread: Thread? = null

    private val http = OkHttpClient.Builder()
        .connectTimeout(2, TimeUnit.SECONDS).readTimeout(3, TimeUnit.SECONDS).writeTimeout(3, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false).build()

    /** Yerel ağda bulunan cihaz sayısı (ayarlar ekranı için). */
    val count: Int get() = entries.size

    fun entry(deviceId: String): Entry? = entries[deviceId]

    /** Yerel ağda şu an görülen bütün cihazlar (ekleme penceresi için). */
    fun all(): Map<String, Entry> = HashMap(entries)

    val running: Boolean get() = listener != null

    /** Cihaz anahtarları (buluttan gelen devicekey). Şifreli duyurular bunlarla çözülür. */
    fun setKeys(map: Map<String, String>) {
        keys = map
    }

    /** Alt cihaz → ana birim (SPM-4Relay → SPM-Main): alt cihazın duyurusu ana birimin anahtarıyla da denenir. */
    @Volatile private var parents: Map<String, String> = emptyMap()

    fun setParents(map: Map<String, String>) {
        parents = map
    }

    /** Duyurusu ana birimin anahtarıyla çözülen alt cihazlar. */
    private val parentKeyed = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    private fun keyOf(id: String): String? = if (id in parentKeyed) parents[id]?.let { keys[it] } else keys[id]

    /**
     * Keşfi başlatır. [listener]: bir cihazın anahtar durumu yerel ağdan okununca (yalnızca yeni duyuruda) çağrılır;
     * herhangi bir thread'den gelebilir.
     */
    @Suppress("UNUSED_PARAMETER")
    fun start(context: Context, listener: (deviceId: String, switches: Map<Int, Boolean>) -> Unit) {
        onAnnounce = listener
        Mdns.io.execute {
            if (this.listener != null) return@execute
            val d = Mdns.acquire() ?: return@execute
            val l = object : ServiceListener {
                override fun serviceAdded(e: ServiceEvent) {
                    known.add(e.name)
                    e.dns.requestServiceInfo(e.type, e.name, 3000)
                }
                override fun serviceRemoved(e: ServiceEvent) = lost(e.name)
                override fun serviceResolved(e: ServiceEvent) = read(e.name, e.info)
            }
            dns = d
            this.listener = l
            d.addServiceListener(TYPE, l)
            reresolveThread = Thread({ reresolveLoop(d) }, "ewelink-lan").apply { isDaemon = true; start() }
        }
    }

    fun stop() {
        onAnnounce = null
        Mdns.io.execute {
            val l = listener ?: return@execute
            listener = null
            reresolveThread?.interrupt()
            reresolveThread = null
            runCatching { dns?.removeServiceListener(TYPE, l) }
            dns = null
            known.clear()
            entries.clear()
            serviceIds.clear()
            Mdns.release()
        }
    }

    private fun reresolveLoop(d: JmDNS) {
        try {
            while (listener != null) {
                Thread.sleep(RERESOLVE_MS)
                for (name in known.toList()) {
                    if (listener == null) return
                    runCatching { d.getServiceInfo(TYPE, name, 1500) }.getOrNull()?.let { read(name, it) }
                }
            }
        } catch (_: InterruptedException) {
        }
    }

    private fun lost(serviceName: String) {
        known.remove(serviceName)
        serviceIds.remove(serviceName)?.let { id -> entries.remove(id); onPresence?.invoke(id) }
    }

    private fun read(serviceName: String, info: ServiceInfo) {
        if (listener == null) return
        val txt = buildMap {
            val names = info.propertyNames
            while (names.hasMoreElements()) {
                val k = names.nextElement()
                put(k, info.getPropertyString(k).orEmpty())
            }
        }
        val id = txt["id"] ?: return
        var announce = LanProtocol.parseTxt(txt, keys[id]) ?: return
        val parentKey = parents[id]?.let { keys[it] }
        if (announce.params == null && parentKey != null) {
            LanProtocol.parseTxt(txt, parentKey)?.takeIf { it.params != null }?.let { announce = it; parentKeyed += id }
        }
        val address = info.inet4Addresses.firstOrNull() ?: info.inetAddresses.firstOrNull() ?: return
        val host = address.hostAddress?.let { if (address is Inet4Address) it else "[${it.substringBefore('%')}]" } ?: return
        known.add(serviceName)
        serviceIds[serviceName] = id
        val previous = entries[id]
        val switches = com.macerce.switchguard.core.DeviceParser.parseSwitches(announce.params)
        if (previous == null && announce.params == null) Log.i(TAG, "seen $id undecoded txt=${txt.keys} encrypt=${txt["encrypt"]} dataLen=${(1..4).sumOf { txt["data$it"]?.length ?: 0 }}")
        if (previous == null) Log.i(TAG, "seen $id at $host key=${keys.containsKey(id)} decoded=${announce.params != null} channels=${switches.size} fields=${announce.params?.keys()?.asSequence()?.toList()}")
        entries[id] = Entry(host, info.port.takeIf { it > 0 } ?: LanProtocol.DEFAULT_PORT, announce.seq,
            switches.ifEmpty { previous?.switches.orEmpty() }, System.currentTimeMillis(), announce.params != null)
        if (previous == null) onPresence?.invoke(id)
        if (switches.isNotEmpty() && (previous == null || previous.seq != announce.seq || previous.switches != switches)) {
            onAnnounce?.invoke(id, switches)
        }
        // Güç ölçen modeller duyuruya ölçümü de koyar (bulut iletisiyle aynı biçim): yerelden işlenir.
        val p = announce.params
        if (p != null && (previous == null || previous.seq != announce.seq) && p.keys().asSequence().any { it in POWER_KEYS || it.startsWith("actPow_") }) {
            onParams?.invoke(id, p)
        }
    }

    /**
     * Komutu yerel ağdan dener. Döner: cihaz kabul etti mi. Cihaz yerel ağda görülmediyse ya da yanıt vermediyse
     * false (çağıran buluta düşer). Bloklayıcıdır; ana thread'den çağırmayın.
     */
    fun trySwitch(device: DeviceSnapshot, channel: Int, on: Boolean): Boolean {
        val parent = device.parentId
        if (parent != null) return trySubDevice(device, parent, channel, on)
        val e = entries[device.id] ?: return false
        val cmd = LanProtocol.switchCommand(device.id, keys[device.id], channel, on, multi = device.usesSwitchArray || channel > 0)
        return post(device.id, e, cmd).also { ok -> if (ok) entries[device.id] = e.copy(switches = e.switches + (channel to on)) }
    }

    /**
     * Alt cihaz (SPM-4Relay): kendi duyurusu varsa önce kendi adresine, olmazsa ana birime (SPM-Main) subDevId ile.
     */
    private fun trySubDevice(device: DeviceSnapshot, parent: String, channel: Int, on: Boolean): Boolean {
        entries[device.id]?.let { e ->
            val cmd = LanProtocol.switchCommand(device.id, keyOf(device.id), channel, on, multi = true, subDevId = device.id)
            if (post(device.id, e, cmd)) return true
        }
        val e = entries[parent] ?: return false
        return post(device.id, e, LanProtocol.switchCommand(parent, keys[parent], channel, on, multi = true, subDevId = device.id))
    }

    private fun post(deviceId: String, e: Entry, cmd: LanProtocol.Command): Boolean {
        val req = Request.Builder().url("http://${e.host}:${e.port}${cmd.path}")
            .post(cmd.body.toRequestBody("application/json".toMediaType())).build()
        val started = System.currentTimeMillis()
        return runCatching {
            http.newCall(req).execute().use { r ->
                val text = r.body?.string().orEmpty()
                (r.isSuccessful && LanProtocol.isOk(text)).also { ok ->
                    Log.i(TAG, "LAN switch $deviceId via ${e.host} ok=$ok http=${r.code} ${System.currentTimeMillis() - started} ms" + if (ok) "" else " body=${text.take(80)}")
                }
            }
        }
            .onFailure { Log.w(TAG, "LAN switch failed for $deviceId via ${e.host}: ${it.javaClass.simpleName}") }
            .getOrDefault(false)
    }
}
