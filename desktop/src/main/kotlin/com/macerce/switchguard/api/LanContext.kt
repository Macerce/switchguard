package com.macerce.switchguard.api

import com.macerce.switchguard.desktop.Log
import java.net.InetAddress
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import javax.jmdns.JmDNS

/**
 * Masaüstü: telefondan kopyalanan yerel ağ istemcileri `start(context, …)` imzasını korur; Windows'ta bağlam
 * gerekmez, yerine [LanContext] geçilir. Böylece dosyalar telefondakiyle aynı kalır (bkz. SYNC.md).
 */
object LanContext

typealias Context = LanContext

/**
 * Ortak mDNS örneği (JmDNS; telefondaki NsdManager karşılığı). Yerel ağ adresine bağlanır; kullanan kalmayınca kapanır.
 * Bütün çağrılar [io] iş parçacığında yapılır (JmDNS.create birkaç yüz ms bloklar).
 */
internal object Mdns {
    private const val TAG = "Mdns"
    val io: ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(r, "mdns").apply { isDaemon = true } }
    private var dns: JmDNS? = null
    private var users = 0

    /** "_ewelink._tcp" → "_ewelink._tcp.local." */
    fun fq(type: String): String = type.trimEnd('.').let { if (it.endsWith(".local")) "$it." else "$it.local." }

    /** Yalnız [io] üzerinde. */
    fun acquire(): JmDNS? {
        if (dns == null) {
            val addr = LanScan.wifiAddress(LanContext)?.let { runCatching { InetAddress.getByName(it) }.getOrNull() }
            dns = runCatching { JmDNS.create(addr, "switchguard") }
                .onSuccess { Log.i(TAG, "mDNS on ${addr?.hostAddress ?: "default"}") }
                .onFailure { Log.w(TAG, "mDNS start failed", it) }
                .getOrNull()
        }
        if (dns != null) users++
        return dns
    }

    /** Yalnız [io] üzerinde. */
    fun release() {
        if (users > 0 && --users == 0) {
            val d = dns
            dns = null
            Thread({ runCatching { d?.close() } }, "mdns-close").apply { isDaemon = true }.start()
        }
    }
}
