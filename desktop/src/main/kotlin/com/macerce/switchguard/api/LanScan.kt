package com.macerce.switchguard.api

import java.net.DatagramSocket
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.Inet4Address
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Telefonun bağlı olduğu Wi-Fi'nin /24 alt ağını (ör. 192.168.1.1–254) tarar; her adreste [probe] çağrılır.
 * mDNS yayınlamayan cihazlar (Tasmota) için. ~254 kısa istek, 48 paralel: birkaç saniye sürer.
 */
object LanScan {
    /**
     * Bilgisayarın yerel ağdaki IPv4 adresi ("192.168.1.23"); yoksa null. Masaüstü: varsayılan yolun arayüzü
     * (UDP "bağlan" paket göndermez), olmazsa ayakta olan ilk özel (site-local) IPv4 adresi.
     */
    @Suppress("UNUSED_PARAMETER")
    fun wifiAddress(context: Context): String? = runCatching {
        DatagramSocket().use { s ->
            s.connect(InetAddress.getByName("192.0.2.1"), 9)
            (s.localAddress as? Inet4Address)?.takeIf { it.isSiteLocalAddress }?.hostAddress
        }
    }.getOrNull() ?: runCatching {
        NetworkInterface.getNetworkInterfaces().asSequence()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .flatMap { it.inetAddresses.asSequence() }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
    }.getOrNull()

    /** /24 adresleri (telefonun kendisi hariç). */
    fun hostsOf(address: String): List<String> {
        val parts = address.split('.')
        if (parts.size != 4) return emptyList()
        val prefix = parts.take(3).joinToString(".")
        return (1..254).map { "$prefix.$it" }.filter { it != address }
    }

    /** Bloklayıcı. [onProgress]: 0..100. Bulunan sayısını döner; Wi-Fi yoksa -1. */
    fun scan(context: Context, probe: (String) -> Boolean, onProgress: (Int) -> Unit = {}): Int {
        val me = wifiAddress(context) ?: return -1
        val hosts = hostsOf(me)
        val pool = Executors.newFixedThreadPool(48)
        val done = AtomicInteger(0)
        val hits = AtomicInteger(0)
        hosts.forEach { h ->
            pool.execute {
                if (runCatching { probe(h) }.getOrDefault(false)) hits.incrementAndGet()
                onProgress(done.incrementAndGet() * 100 / hosts.size)
            }
        }
        pool.shutdown()
        pool.awaitTermination(60, TimeUnit.SECONDS)
        return hits.get()
    }
}
