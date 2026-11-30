package com.macerce.switchguard.api

import java.net.Inet4Address
import javax.jmdns.JmDNS
import javax.jmdns.ServiceEvent
import javax.jmdns.ServiceListener

/**
 * Yerel ağda bir mDNS servis türünü arar ve bulunanların IPv4 adresini verir (Shelly, ESPHome, Hue …).
 * [accept]: servis adına göre süzgeç. Masaüstü: JmDNS ([Mdns]); geri çağrılar mDNS iş parçacığından gelir.
 */
class MdnsBrowser(
    serviceType: String,
    private val accept: (String) -> Boolean,
    private val onFound: (name: String, host: String) -> Unit,
    private val onLost: (name: String) -> Unit = {},
) {
    private val type = Mdns.fq(serviceType)
    @Volatile private var listener: ServiceListener? = null
    private var dns: JmDNS? = null

    val running: Boolean get() = listener != null

    @Suppress("UNUSED_PARAMETER")
    fun start(context: Context) = Mdns.io.execute {
        if (listener != null) return@execute
        val d = Mdns.acquire() ?: return@execute
        val l = object : ServiceListener {
            override fun serviceAdded(e: ServiceEvent) {
                if (accept(e.name)) e.dns.requestServiceInfo(e.type, e.name, 3000)
            }
            override fun serviceRemoved(e: ServiceEvent) {
                if (accept(e.name)) onLost(e.name)
            }
            override fun serviceResolved(e: ServiceEvent) {
                if (!accept(e.name)) return
                val host = e.info.inet4Addresses.firstOrNull { it is Inet4Address }?.hostAddress ?: return
                onFound(e.name, host)
            }
        }
        dns = d
        listener = l
        d.addServiceListener(type, l)
    }

    fun stop() = Mdns.io.execute {
        val l = listener ?: return@execute
        listener = null
        runCatching { dns?.removeServiceListener(type, l) }
        dns = null
        Mdns.release()
    }
}
