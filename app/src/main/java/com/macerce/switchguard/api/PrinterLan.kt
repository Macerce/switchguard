package com.macerce.switchguard.api

import android.annotation.SuppressLint
import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.core.LocalReading
import com.macerce.switchguard.core.PrinterCommand
import com.macerce.switchguard.core.PrinterInfo
import com.macerce.switchguard.core.ShellyAuth
import com.macerce.switchguard.data.PrintLog
import org.json.JSONObject
import java.security.cert.X509Certificate
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * 3D yazıcıların ortak tabanı: okunan [PrinterInfo] sensörlere çevrilir (geçmiş grafiği, uyarı, otomasyon) ve baskı
 * geçmişine ([PrintLog]) işlenir. Rölesi yoktur ([switch] false); kontroller [tryCommand] ile gider.
 */
abstract class PrinterLan(brand: String) : PolledLan(brand) {

    final override fun read(d: LocalDevice, host: String, cred: ShellyAuth.Credentials?): LocalReading? {
        val info = runCatching { readPrinter(d, host, cred) }.onFailure { android.util.Log.w(tag, "read ${d.id}", it) }.getOrNull()
        PrintLog.observe(d, info)
        return info?.let { LocalReading(emptyMap(), sensors = it.sensors(), printer = it) }
    }

    protected abstract fun readPrinter(d: LocalDevice, host: String, cred: ShellyAuth.Credentials?): PrinterInfo?

    final override fun switch(d: LocalDevice, host: String, channel: Int, on: Boolean, cred: ShellyAuth.Credentials?): Boolean = false

    protected abstract fun command(d: LocalDevice, host: String, c: PrinterCommand, cred: ShellyAuth.Credentials?): Boolean

    /** Bloklayıcı. Kabul edilirse bir yoklama turu başlar. */
    fun tryCommand(d: LocalDevice, c: PrinterCommand): Boolean {
        val host = host(d) ?: return false
        val ok = runCatching { command(d, host, c, cred(d.id)) }.getOrDefault(false)
        android.util.Log.i(tag, "command ${d.id} $c ok=$ok")
        if (ok) io.schedule({ pollNow() }, 1500, java.util.concurrent.TimeUnit.MILLISECONDS)
        return ok
    }

    companion object {
        /** Cihazın dış (uzaktan erişim) adresi: [LocalDevice.extra] içindeki "remote". */
        fun remoteOf(d: LocalDevice): String? = extraJson(d.extra).optString("remote").trim().takeIf { it.isNotEmpty() }

        fun extraJson(extra: String): JSONObject = runCatching { JSONObject(extra) }.getOrElse { JSONObject() }

        fun withRemote(d: LocalDevice, remote: String?): LocalDevice {
            val o = extraJson(d.extra)
            if (remote.isNullOrBlank()) o.remove("remote") else o.put("remote", remote.trim().trimEnd('/'))
            return d.copy(extra = o.toString())
        }

        /** Yazıcıların kendinden imzalı sertifikası için (yalnız yerel ağ bağlantılarında kullanılır). */
        val trustAll: X509TrustManager = @SuppressLint("CustomX509TrustManager") object : X509TrustManager {
            @SuppressLint("TrustAllX509TrustManager") override fun checkClientTrusted(c: Array<out X509Certificate>?, a: String?) {}
            @SuppressLint("TrustAllX509TrustManager") override fun checkServerTrusted(c: Array<out X509Certificate>?, a: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }

        val trustAllFactory: SSLSocketFactory by lazy {
            SSLContext.getInstance("TLS").apply { init(null, arrayOf<TrustManager>(trustAll), null) }.socketFactory
        }
    }
}

/**
 * HTTP ile konuşan yazıcılar (OctoPrint, Moonraker, PrusaLink). Adres IP ("192.168.1.20", "192.168.1.20:7125") ya da
 * tam adres ("https://yazici.ornek.ts.net") olabilir. Yerel adres yanıt vermezse cihazın dış adresi ([remoteOf]) denenir;
 * böylece evden uzaktayken de (Tailscale, Cloudflare Tunnel, OctoEverywhere, port yönlendirme) izlenir.
 */
abstract class HttpPrinterLan(brand: String) : PrinterLan(brand) {
    /** Cihaz → son yanıt veren adres (komutlar oraya gider). */
    private val via = java.util.concurrent.ConcurrentHashMap<String, String>()

    override fun host(d: LocalDevice): String? = found[d.id]?.host ?: d.ip ?: remoteOf(d)

    fun base(host: String): String = if ("://" in host) host.trimEnd('/') else "http://$host"

    protected abstract fun readFrom(d: LocalDevice, base: String, cred: ShellyAuth.Credentials?, remote: Boolean): PrinterInfo?

    protected abstract fun commandTo(d: LocalDevice, base: String, c: PrinterCommand, cred: ShellyAuth.Credentials?): Boolean

    final override fun readPrinter(d: LocalDevice, host: String, cred: ShellyAuth.Credentials?): PrinterInfo? {
        val local = base(host)
        val remote = remoteOf(d)?.let(::base)?.takeIf { it != local }
        // Son başarılı adres önce denenir (evden uzaktayken yerel adres her seferinde zaman aşımı beklemesin).
        val order = listOfNotNull(via[d.id], local, remote).distinct()
        for (b in order) {
            val info = runCatching { readFrom(d, b, cred, remote = b == remote) }.getOrNull()
            if (info != null) { via[d.id] = b; return info }
        }
        via.remove(d.id)
        return null
    }

    final override fun command(d: LocalDevice, host: String, c: PrinterCommand, cred: ShellyAuth.Credentials?): Boolean =
        commandTo(d, via[d.id] ?: base(host), c, cred)

    override fun seenHost(d: LocalDevice): String? = via[d.id]?.removePrefix("http://") ?: host(d)
}
