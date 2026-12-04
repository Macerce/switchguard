package com.macerce.switchguard.core

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream

/**
 * MQTT 3.1.1'in Bambu Lab için gereken alt kümesi (CONNECT, SUBSCRIBE, QoS 0 PUBLISH, PING). Kütüphane yerine
 * birkaç paket yeterli: yazıcı yalnız QoS 0 rapor yollar. Paket biçimi OASIS MQTT 3.1.1 belgesinden.
 */
object Mqtt {
    const val CONNECT = 1
    const val CONNACK = 2
    const val PUBLISH = 3
    const val SUBSCRIBE = 8
    const val SUBACK = 9
    const val PINGREQ = 12
    const val PINGRESP = 13
    const val DISCONNECT = 14

    class Packet(val type: Int, val flags: Int, val body: ByteArray)

    private fun utf8(out: ByteArrayOutputStream, s: String) {
        val b = s.toByteArray(Charsets.UTF_8)
        out.write(b.size shr 8); out.write(b.size and 0xFF); out.write(b)
    }

    private fun frame(header: Int, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(header)
        var len = body.size
        do {
            var digit = len % 128
            len /= 128
            if (len > 0) digit = digit or 0x80
            out.write(digit)
        } while (len > 0)
        out.write(body)
        return out.toByteArray()
    }

    fun connect(clientId: String, user: String?, password: String?, keepAliveSec: Int = 60): ByteArray {
        val b = ByteArrayOutputStream()
        utf8(b, "MQTT"); b.write(4)
        var flags = 0x02 // temiz oturum
        if (user != null) flags = flags or 0x80
        if (password != null) flags = flags or 0x40
        b.write(flags)
        b.write(keepAliveSec shr 8); b.write(keepAliveSec and 0xFF)
        utf8(b, clientId)
        user?.let { utf8(b, it) }
        password?.let { utf8(b, it) }
        return frame(CONNECT shl 4, b.toByteArray())
    }

    fun subscribe(packetId: Int, topics: List<String>): ByteArray {
        val b = ByteArrayOutputStream()
        b.write(packetId shr 8); b.write(packetId and 0xFF)
        topics.forEach { utf8(b, it); b.write(0) }
        return frame((SUBSCRIBE shl 4) or 0x02, b.toByteArray())
    }

    fun publish(topic: String, payload: String): ByteArray {
        val b = ByteArrayOutputStream()
        utf8(b, topic)
        b.write(payload.toByteArray(Charsets.UTF_8))
        return frame(PUBLISH shl 4, b.toByteArray())
    }

    fun ping(): ByteArray = byteArrayOf((PINGREQ shl 4).toByte(), 0)
    fun disconnect(): ByteArray = byteArrayOf((DISCONNECT shl 4).toByte(), 0)

    /** Bir paket okur (bloklayıcı). [maxLen] üstü uzunluk bozuk akış sayılır. */
    fun read(input: InputStream, maxLen: Int = 4 shl 20): Packet {
        val h = input.read()
        if (h < 0) throw EOFException()
        var mult = 1
        var len = 0
        var i = 0
        while (true) {
            val d = input.read()
            if (d < 0) throw EOFException()
            len += (d and 0x7F) * mult
            if (d and 0x80 == 0) break
            mult *= 128
            if (++i >= 4) throw IllegalStateException("bad length")
        }
        if (len > maxLen) throw IllegalStateException("packet too large: $len")
        val body = ByteArray(len)
        var off = 0
        while (off < len) {
            val n = input.read(body, off, len - off)
            if (n < 0) throw EOFException()
            off += n
        }
        return Packet(h shr 4, h and 0x0F, body)
    }

    /** CONNACK dönüş kodu (0 = kabul; 4 = kullanıcı/şifre hatalı; 5 = yetkisiz). */
    fun connackCode(p: Packet): Int = if (p.type == CONNACK && p.body.size >= 2) p.body[1].toInt() and 0xFF else -1

    /** PUBLISH paketinin (konu, yük); QoS > 0 ise paket kimliği atlanır. */
    fun parsePublish(p: Packet): Pair<String, String>? {
        if (p.type != PUBLISH || p.body.size < 2) return null
        val tl = ((p.body[0].toInt() and 0xFF) shl 8) or (p.body[1].toInt() and 0xFF)
        if (2 + tl > p.body.size) return null
        val topic = String(p.body, 2, tl, Charsets.UTF_8)
        var off = 2 + tl
        if ((p.flags shr 1) and 0x03 > 0) off += 2
        if (off > p.body.size) return null
        return topic to String(p.body, off, p.body.size - off, Charsets.UTF_8)
    }
}
