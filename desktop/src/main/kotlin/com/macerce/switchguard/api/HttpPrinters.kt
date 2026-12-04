package com.macerce.switchguard.api

import com.macerce.switchguard.core.LanFound
import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.core.MoonrakerProtocol
import com.macerce.switchguard.core.OctoPrintProtocol
import com.macerce.switchguard.core.PrinterCommand
import com.macerce.switchguard.core.PrinterInfo
import com.macerce.switchguard.core.PrusaLinkProtocol
import com.macerce.switchguard.core.ShellyAuth
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/** Adresten kararlı kimlik: "octoprint-192-168-1-20". */
private fun hostId(prefix: String, host: String) =
    prefix + "-" + host.substringAfter("://").trimEnd('/').replace(Regex("[^A-Za-z0-9]+"), "-").lowercase()

/** OctoPrint: anahtar (Ayarlar > Uygulama anahtarları ya da API) `X-Api-Key` başlığıyla. mDNS `_octoprint._tcp`. */
object OctoPrintLan : HttpPrinterLan(LocalDevice.BRAND_OCTOPRINT) {
    override val mdnsType: String = "_octoprint._tcp"

    private fun key(c: ShellyAuth.Credentials?) = c?.password?.let { mapOf("X-Api-Key" to it) }.orEmpty()

    override fun probe(host: String, cred: ShellyAuth.Credentials?, quickly: Boolean): LanFound? {
        val b = base(host)
        val id = hostId("octoprint", host)
        val c = cred ?: cred(id)
        if (c == null) {
            val page = get("$b/", quickly = quickly, keepErrorBody = true)
            if (page.body?.contains("octoprint", ignoreCase = true) != true) return null
            return LanFound(id, brand, host, "OctoPrint", 0, supported = false, locked = true)
        }
        val r = get("$b/api/version", key(c), quickly = quickly, keepErrorBody = true)
        if (r.code == 401 || r.code == 403) return LanFound(id, brand, host, "OctoPrint", 0, supported = false, locked = true, wrongPassword = true)
        val v = r.body?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        if (!v.has("api") && !v.has("server")) return null
        return LanFound(id, brand, host, v.optString("text", "OctoPrint"), 0, supported = true, credentials = c)
    }

    override fun readFrom(d: LocalDevice, base: String, cred: ShellyAuth.Credentials?, remote: Boolean): PrinterInfo? {
        val job = get("$base/api/job", key(cred))
        if (job.code == 0 || job.code == 401 || job.code == 403) return null
        // Yazıcı OctoPrint'e bağlı değilse /api/printer 409 döner: iş bilgisi yine okunur.
        val printer = get("$base/api/printer?exclude=sd", key(cred))
        return OctoPrintProtocol.info(printer.body, job.body, remote)
    }

    override fun commandTo(d: LocalDevice, base: String, c: PrinterCommand, cred: ShellyAuth.Credentials?): Boolean {
        val (method, path, body) = OctoPrintProtocol.command(c) ?: return false
        return send(method, base + path, body, key(cred)).code in 200..299
    }
}

/**
 * Moonraker (Klipper; Mainsail/Fluidd'in arka ucu). Adres Mainsail'in adresi (80) ya da doğrudan 7125 olabilir.
 * Anahtar isteğe bağlı (`X-Api-Key`). mDNS `_moonraker._tcp`.
 */
object MoonrakerLan : HttpPrinterLan(LocalDevice.BRAND_MOONRAKER) {
    override val mdnsType: String = "_moonraker._tcp"

    /** Dosya → dilimleyicinin tahmini süresi (her dosya için bir kez sorulur). */
    private val estimates = ConcurrentHashMap<String, Double>()
    private val lightPins = ConcurrentHashMap<String, String>()

    private fun key(c: ShellyAuth.Credentials?) = c?.password?.takeIf { it.isNotEmpty() }?.let { mapOf("X-Api-Key" to it) }.orEmpty()

    override fun probe(host: String, cred: ShellyAuth.Credentials?, quickly: Boolean): LanFound? {
        // Yalnız IP yazıldıysa önce olduğu gibi (Mainsail/Fluidd 80), sonra Moonraker'ın kendi portu (7125).
        val candidates = if ("://" in host || ':' in host) listOf(host) else listOf(host, "$host:7125")
        for (h in candidates) {
            val id = hostId("moonraker", h)
            val c = cred ?: cred(id)
            val r = get("${base(h)}/server/info", key(c), quickly = quickly, keepErrorBody = true)
            if (r.code == 401 || r.code == 403) {
                if (r.body?.contains("moonraker", ignoreCase = true) == false && r.body.isNotEmpty() && !r.body.trimStart().startsWith("{")) continue
                return LanFound(id, brand, h, "Klipper", 0, supported = false, locked = true, wrongPassword = c != null)
            }
            val o = r.body?.let { runCatching { JSONObject(it).optJSONObject("result") }.getOrNull() } ?: continue
            if (!o.has("klippy_state") && !o.has("moonraker_version")) continue
            val info = get("${base(h)}/printer/info", key(c)).body?.let { runCatching { JSONObject(it).optJSONObject("result") }.getOrNull() }
            val name = info?.optString("hostname")?.takeIf { it.isNotEmpty() }
            return LanFound(id, brand, h, "Klipper", 0, supported = true, credentials = c, name = name?.let { "Klipper · $it" })
        }
        return null
    }

    override fun readFrom(d: LocalDevice, base: String, cred: ShellyAuth.Credentials?, remote: Boolean): PrinterInfo? {
        val body = get(base + MoonrakerProtocol.QUERY, key(cred)).body ?: return null
        MoonrakerProtocol.lightPin(body)?.let { lightPins[d.id] = it }
        val file = runCatching { JSONObject(body).optJSONObject("result")?.optJSONObject("status")?.optJSONObject("print_stats")?.optString("filename") }.getOrNull()
        val est = file?.takeIf { it.isNotEmpty() }?.let { f ->
            estimates[f] ?: get("$base/server/files/metadata?filename=" + java.net.URLEncoder.encode(f, "UTF-8"), key(cred)).body
                ?.let(MoonrakerProtocol::estimate)?.also { estimates[f] = it }
        }
        return MoonrakerProtocol.info(body, est, remote)
    }

    override fun commandTo(d: LocalDevice, base: String, c: PrinterCommand, cred: ShellyAuth.Credentials?): Boolean {
        val path = MoonrakerProtocol.command(c, lightPins[d.id]) ?: return false
        return send("POST", base + path, "", key(cred)).code in 200..299
    }
}

/**
 * PrusaLink (MK4, MINI, XL, Core One): Digest kimlik doğrulaması (kullanıcı "maker", şifre yazıcının ekranında:
 * Ayarlar > Ağ > PrusaLink). Kullanıcı adı boş bırakılırsa şifre `X-Api-Key` olarak gider (eski sürümler).
 */
object PrusaLinkLan : HttpPrinterLan(LocalDevice.BRAND_PRUSALINK) {
    private val challenges = ConcurrentHashMap<String, ShellyAuth.Challenge>()
    private val jobIds = ConcurrentHashMap<String, Long>()
    private var nc = 0

    /** Kimlik doğrulamalı istek: (kod, gövde). Digest sorgusu adres başına saklanır, 401'de yenilenir. */
    private fun call(method: String, url: String, c: ShellyAuth.Credentials?, quickly: Boolean = false): Res {
        fun build(ch: ShellyAuth.Challenge?): Request {
            val b = Request.Builder().url(url)
            if (method == "GET") b.get() else b.method(method, if (method == "DELETE") null else "".toRequestBody("application/json".toMediaType()))
            if (c != null) {
                if (c.user.isEmpty()) b.header("X-Api-Key", c.password)
                else if (ch != null) {
                    val uri = url.substringAfter("://").let { s -> s.indexOf('/').let { if (it < 0) "/" else s.substring(it) } }
                    b.header("Authorization", ShellyAuth.digestHeader(c, ch, method, uri, ++nc, java.util.UUID.randomUUID().toString().take(16)))
                }
            }
            return b.build()
        }
        val key = url.substringBefore("/api/")
        val client = if (quickly) quick else http
        return runCatching {
            var resp = client.newCall(build(challenges[key])).execute()
            if (resp.code == 401 && c != null && c.user.isNotEmpty()) {
                val ch = ShellyAuth.parseChallenge(resp.header("WWW-Authenticate"))
                resp.close()
                if (ch != null) { challenges[key] = ch; resp = client.newCall(build(ch)).execute() }
            }
            resp.use { r -> Res(r.code, r.body?.string()) }
        }.getOrElse { Res(0, null) }
    }

    override fun probe(host: String, cred: ShellyAuth.Credentials?, quickly: Boolean): LanFound? {
        val b = base(host)
        val fallbackId = hostId("prusa", host)
        val c = cred ?: cred(fallbackId)
        val r = call("GET", "$b/api/version", c, quickly)
        if (r.code == 401) {
            val page = get("$b/", quickly = quickly, keepErrorBody = true)
            if (page.code != 401 && page.body?.contains("prusa", ignoreCase = true) != true) return null
            return LanFound(fallbackId, brand, host, "PrusaLink", 0, supported = false, locked = true, wrongPassword = c != null)
        }
        val v = r.body?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        if (!v.has("api") && !v.has("server")) return null
        val info = call("GET", "$b/api/v1/info", c).body?.let { runCatching { JSONObject(it) }.getOrNull() }
        val name = info?.optString("name")?.takeIf { it.isNotEmpty() } ?: v.optString("hostname").takeIf { it.isNotEmpty() }
        return LanFound(fallbackId, brand, host, v.optString("text", "PrusaLink"), 0, supported = true, credentials = c, name = name?.let { "Prusa · $it" })
    }

    override fun readFrom(d: LocalDevice, base: String, cred: ShellyAuth.Credentials?, remote: Boolean): PrinterInfo? {
        val status = call("GET", "$base/api/v1/status", cred).body ?: return null
        val id = PrusaLinkProtocol.jobId(status)
        if (id != null) jobIds[d.id] = id else jobIds.remove(d.id)
        val job = if (id != null) call("GET", "$base/api/v1/job", cred).body else null
        return PrusaLinkProtocol.info(status, job, remote)
    }

    override fun commandTo(d: LocalDevice, base: String, c: PrinterCommand, cred: ShellyAuth.Credentials?): Boolean {
        val (method, path) = PrusaLinkProtocol.command(c, jobIds[d.id]) ?: return false
        return call(method, base + path, cred).code in 200..299
    }
}
