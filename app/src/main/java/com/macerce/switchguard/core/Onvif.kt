package com.macerce.switchguard.core

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * ONVIF (Profile S) için SOAP iletileri ve yanıt ayrıştırma. Ağ yok: [com.macerce.switchguard.api.CameraNet] gönderir.
 * Ayrıştırma ad alanı önekinden bağımsız (tt:, trt:, ns2: ...) düzenli ifadelerle yapılır.
 */
object Onvif {
    const val DISCOVERY_ADDR = "239.255.255.250"
    const val DISCOVERY_PORT = 3702

    data class Profile(val token: String, val name: String, val width: Int, val height: Int, val hasPtz: Boolean)
    data class Info(val manufacturer: String, val model: String, val firmware: String)
    data class Found(val xaddr: String, val host: String, val scopes: String) {
        /** Kapsamlardaki ad/donanım (onvif://www.onvif.org/name/..., hardware/...). */
        val name: String get() = scope("name") ?: scope("hardware") ?: host
        private fun scope(key: String) = Regex("onvif://www\\.onvif\\.org/$key/([^\\s]+)").find(scopes)?.groupValues?.get(1)
            ?.let { java.net.URLDecoder.decode(it, "UTF-8") }
    }

    fun probe(messageId: String = UUID.randomUUID().toString()): String = """<?xml version="1.0" encoding="UTF-8"?>
<e:Envelope xmlns:e="http://www.w3.org/2003/05/soap-envelope" xmlns:w="http://schemas.xmlsoap.org/ws/2004/08/addressing" xmlns:d="http://schemas.xmlsoap.org/ws/2005/04/discovery" xmlns:dn="http://www.onvif.org/ver10/network/wsdl">
<e:Header><w:MessageID>uuid:$messageId</w:MessageID><w:To e:mustUnderstand="true">urn:schemas-xmlsoap-org:ws:2005:04:discovery</w:To><w:Action e:mustUnderstand="true">http://schemas.xmlsoap.org/ws/2005/04/discovery/Probe</w:Action></e:Header>
<e:Body><d:Probe><d:Types>dn:NetworkVideoTransmitter</d:Types></d:Probe></e:Body></e:Envelope>"""

    /** WS-Discovery ProbeMatch yanıtından aygıt hizmeti adresleri. */
    fun parseProbeMatch(xml: String): List<Found> {
        val xaddrs = tag(xml, "XAddrs")?.split(Regex("\\s+"))?.filter { it.startsWith("http") }.orEmpty()
        val scopes = tag(xml, "Scopes").orEmpty()
        // IPv4 adresli olanı yeğle (bazıları IPv6/link-local da verir).
        val best = xaddrs.firstOrNull { Regex("://\\d+\\.\\d+\\.\\d+\\.\\d+").containsMatchIn(it) } ?: xaddrs.firstOrNull() ?: return emptyList()
        val host = Regex("://([^/:]+)").find(best)?.groupValues?.get(1) ?: return emptyList()
        return listOf(Found(best, host, scopes))
    }

    /** WS-Security UsernameToken (PasswordDigest = Base64(SHA1(nonce + created + parola))). */
    fun security(user: String, pass: String, now: Date = Date(), nonce: ByteArray = UUID.randomUUID().toString().toByteArray().copyOf(16)): String {
        if (user.isEmpty()) return ""
        val created = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(now)
        val sha = MessageDigest.getInstance("SHA-1").apply { update(nonce); update(created.toByteArray()); update(pass.toByteArray()) }.digest()
        val b64 = Base64.getEncoder()
        return """<s:Header><Security s:mustUnderstand="1" xmlns="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-secext-1.0.xsd"><UsernameToken><Username>${esc(user)}</Username><Password Type="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-username-token-profile-1.0#PasswordDigest">${b64.encodeToString(sha)}</Password><Nonce EncodingType="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-soap-message-security-1.0#Base64Binary">${b64.encodeToString(nonce)}</Nonce><Created xmlns="http://docs.oasis-open.org/wss/2004/01/oasis-200401-wss-wssecurity-utility-1.0.xsd">$created</Created></UsernameToken></Security></s:Header>"""
    }

    fun envelope(header: String, body: String) =
        """<?xml version="1.0" encoding="UTF-8"?><s:Envelope xmlns:s="http://www.w3.org/2003/05/soap-envelope" xmlns:tds="http://www.onvif.org/ver10/device/wsdl" xmlns:trt="http://www.onvif.org/ver10/media/wsdl" xmlns:tt="http://www.onvif.org/ver10/schema" xmlns:tptz="http://www.onvif.org/ver20/ptz/wsdl" xmlns:trc="http://www.onvif.org/ver10/recording/wsdl" xmlns:trp="http://www.onvif.org/ver10/replay/wsdl">$header<s:Body>$body</s:Body></s:Envelope>"""

    const val GET_INFO = "<tds:GetDeviceInformation/>"
    const val GET_CAPS = "<tds:GetCapabilities><tds:Category>All</tds:Category></tds:GetCapabilities>"
    const val GET_PROFILES = "<trt:GetProfiles/>"
    fun getStreamUri(token: String) =
        "<trt:GetStreamUri><trt:StreamSetup><tt:Stream>RTP-Unicast</tt:Stream><tt:Transport><tt:Protocol>RTSP</tt:Protocol></tt:Transport></trt:StreamSetup><trt:ProfileToken>${esc(token)}</trt:ProfileToken></trt:GetStreamUri>"
    fun getSnapshotUri(token: String) = "<trt:GetSnapshotUri><trt:ProfileToken>${esc(token)}</trt:ProfileToken></trt:GetSnapshotUri>"

    /** PTZ sürekli hareket: [pan]/[tilt]/[zoom] -1..1. */
    fun continuousMove(token: String, pan: Float, tilt: Float, zoom: Float) =
        "<tptz:ContinuousMove><tptz:ProfileToken>${esc(token)}</tptz:ProfileToken><tptz:Velocity>" +
            "<tt:PanTilt x=\"$pan\" y=\"$tilt\"/><tt:Zoom x=\"$zoom\"/></tptz:Velocity></tptz:ContinuousMove>"
    fun stop(token: String) = "<tptz:Stop><tptz:ProfileToken>${esc(token)}</tptz:ProfileToken><tptz:PanTilt>true</tptz:PanTilt><tptz:Zoom>true</tptz:Zoom></tptz:Stop>"

    // --- Profile G: kayıttan izleme ---
    const val GET_RECORDINGS = "<trc:GetRecordings/>"
    fun getReplayUri(recordingToken: String) =
        "<trp:GetReplayUri><trp:StreamSetup><tt:Stream>RTP-Unicast</tt:Stream><tt:Transport><tt:Protocol>RTSP</tt:Protocol></tt:Transport></trp:StreamSetup>" +
            "<trp:RecordingToken>${esc(recordingToken)}</trp:RecordingToken></trp:GetReplayUri>"

    /** GetCapabilities içinde bir hizmetin (Replay, Recording, Search…) adresi. */
    fun parseXaddr(xml: String, section: String): String? =
        Regex("<(?:\\w+:)?$section\\b[^>]*>(.*?)</(?:\\w+:)?$section>", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)?.let { tag(it, "XAddr") }

    /** GetRecordings: kayıt simgeleri (NVR'de genelde kanal başına bir kayıt). */
    fun parseRecordingTokens(xml: String): List<String> =
        Regex("<(?:\\w+:)?RecordingToken>(.*?)</(?:\\w+:)?RecordingToken>", RegexOption.DOT_MATCHES_ALL).findAll(xml).map { it.groupValues[1].trim() }.toList()

    fun parseInfo(xml: String) = Info(tag(xml, "Manufacturer").orEmpty(), tag(xml, "Model").orEmpty(), tag(xml, "FirmwareVersion").orEmpty())

    /** GetCapabilities: Media ve PTZ hizmet adresleri. */
    fun parseCaps(xml: String): Pair<String?, String?> {
        fun xaddrIn(section: String) = Regex("<(?:\\w+:)?$section\\b[^>]*>(.*?)</(?:\\w+:)?$section>", RegexOption.DOT_MATCHES_ALL)
            .find(xml)?.groupValues?.get(1)?.let { tag(it, "XAddr") }
        return xaddrIn("Media") to xaddrIn("PTZ")
    }

    fun parseProfiles(xml: String): List<Profile> =
        Regex("<(?:\\w+:)?Profiles\\b([^>]*)>(.*?)</(?:\\w+:)?Profiles>", RegexOption.DOT_MATCHES_ALL).findAll(xml).mapNotNull { m ->
            val token = Regex("token=\"([^\"]+)\"").find(m.groupValues[1])?.groupValues?.get(1) ?: return@mapNotNull null
            val body = m.groupValues[2]
            Profile(
                token = token,
                name = tag(body, "Name") ?: token,
                width = tag(body, "Width")?.toIntOrNull() ?: 0,
                height = tag(body, "Height")?.toIntOrNull() ?: 0,
                hasPtz = Regex("<(?:\\w+:)?PTZConfiguration\\b").containsMatchIn(body),
            )
        }.toList()

    fun parseUri(xml: String): String? = tag(xml, "Uri")?.replace("&amp;", "&")

    fun parseFault(xml: String): String? = if (Regex("<(?:\\w+:)?Fault\\b").containsMatchIn(xml)) (tag(xml, "Text") ?: tag(xml, "Value") ?: "SOAP fault") else null

    /** Ana akış en yüksek çözünürlüklü, alt akış en düşük çözünürlüklü profil. */
    fun pick(profiles: List<Profile>, main: Boolean): Profile? =
        if (main) profiles.maxByOrNull { it.width * it.height } else profiles.minByOrNull { it.width * it.height }

    private fun tag(xml: String, name: String): String? =
        Regex("<(?:\\w+:)?$name\\b[^>]*>(.*?)</(?:\\w+:)?$name>", RegexOption.DOT_MATCHES_ALL).find(xml)?.groupValues?.get(1)?.trim()

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
