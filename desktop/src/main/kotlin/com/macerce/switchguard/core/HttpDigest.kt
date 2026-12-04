package com.macerce.switchguard.core

import java.security.MessageDigest

/**
 * HTTP Digest kimlik doğrulaması (RFC 7616; MD5 ve SHA-256, qop=auth). Kameraların anlık görüntü ve CGI uçları
 * çoğunlukla bunu ister. Saf işlev: başlıktan yanıtı üretir.
 */
object HttpDigest {
    /** `WWW-Authenticate: Digest ...` başlığının alanları. */
    fun parse(header: String): Map<String, String>? {
        if (!header.trim().startsWith("Digest", ignoreCase = true)) return null
        val out = mutableMapOf<String, String>()
        Regex("(\\w+)=(?:\"([^\"]*)\"|([^,\\s]+))").findAll(header.trim().substring(6)).forEach { m ->
            out[m.groupValues[1].lowercase()] = m.groupValues[2].ifEmpty { m.groupValues[3] }
        }
        return out.takeIf { "nonce" in it }
    }

    fun authorization(challenge: Map<String, String>, method: String, uri: String, user: String, pass: String, cnonce: String, nc: Int = 1): String {
        val algo = challenge["algorithm"] ?: "MD5"
        val hashName = if (algo.startsWith("SHA-256", ignoreCase = true)) "SHA-256" else "MD5"
        fun h(s: String) = MessageDigest.getInstance(hashName).digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        val realm = challenge["realm"].orEmpty()
        val nonce = challenge["nonce"].orEmpty()
        var ha1 = h("$user:$realm:$pass")
        if (algo.endsWith("-sess", ignoreCase = true)) ha1 = h("$ha1:$nonce:$cnonce")
        val ha2 = h("$method:$uri")
        val qop = challenge["qop"]?.split(',')?.map { it.trim() }?.firstOrNull { it == "auth" }
        val ncs = "%08x".format(nc)
        val response = if (qop != null) h("$ha1:$nonce:$ncs:$cnonce:$qop:$ha2") else h("$ha1:$nonce:$ha2")
        return buildString {
            append("Digest username=\"$user\", realm=\"$realm\", nonce=\"$nonce\", uri=\"$uri\", response=\"$response\"")
            append(", algorithm=$algo")
            challenge["opaque"]?.let { append(", opaque=\"$it\"") }
            if (qop != null) append(", qop=$qop, nc=$ncs, cnonce=\"$cnonce\"")
        }
    }
}
