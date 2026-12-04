package com.macerce.switchguard.core

import org.json.JSONObject
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.CRC32
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Tuya yerel ağ protokolü (TCP 6668, sürüm 3.3 / 3.4 / 3.5) ve UDP keşif duyuruları. Ağ işi yok; yalnız paketleme,
 * şifreleme ve çözme. Davranış açık kaynak tinytuya 1.21 (message_helper / XenonDevice) ile aynıdır; testler onun
 * ürettiği paketlerle bayt bayt karşılaştırır (TuyaLocalProtocolTest).
 *
 *  - 3.3: 0x55AA çerçeve, AES-ECB (yerel anahtar), CRC32. Komut dışı çerçevelerde "3.3"+12 baytlık başlık şifrenin önünde.
 *  - 3.4: 0x55AA çerçeve, oturum anahtarıyla AES-ECB, HMAC-SHA256; başlık şifrenin içinde.
 *  - 3.5: 0x6699 çerçeve, oturum anahtarıyla AES-GCM (AAD = çerçeve başlığı); başlık şifrenin içinde.
 * 3.4/3.5'te önce oturum anahtarı kararlaştırılır: istemci nonce'u → cihaz nonce'u + HMAC → istemci HMAC'i;
 * anahtar = yerel anahtarla şifrelenmiş (nonce1 XOR nonce2).
 */
object TuyaLocalProtocol {
    const val PORT = 6668
    const val UDP_PORT_PLAIN = 6666
    const val UDP_PORT_ENCRYPTED = 6667

    const val SESS_KEY_NEG_START = 0x03
    const val SESS_KEY_NEG_RESP = 0x04
    const val SESS_KEY_NEG_FINISH = 0x05
    const val CONTROL = 0x07
    const val STATUS = 0x08
    const val HEART_BEAT = 0x09
    const val DP_QUERY = 0x0a
    const val CONTROL_NEW = 0x0d
    const val DP_QUERY_NEW = 0x10
    const val UPDATEDPS = 0x12

    private const val PREFIX_55AA = 0x000055AA
    private const val SUFFIX_55AA = 0x0000AA55
    private const val PREFIX_6699 = 0x00006699
    private const val SUFFIX_6699 = 0x00009966
    /** Bu komutlara sürüm başlığı eklenmez (tinytuya NO_PROTOCOL_HEADER_CMDS). */
    private val NO_HEADER = setOf(DP_QUERY, DP_QUERY_NEW, UPDATEDPS, HEART_BEAT, SESS_KEY_NEG_START, SESS_KEY_NEG_RESP, SESS_KEY_NEG_FINISH, 0x40)
    private const val MAX_PAYLOAD = 64 * 1024

    /** UDP duyurularının sabit anahtarı: md5("yGAdlopoPVldABfn"). */
    val UDP_KEY: ByteArray = MessageDigest.getInstance("MD5").digest("yGAdlopoPVldABfn".toByteArray())

    enum class Version(val text: String) {
        V33("3.3"), V34("3.4"), V35("3.5");
        val header: ByteArray get() = text.toByteArray() + ByteArray(12)
        companion object {
            /** Duyurudaki "version"; 3.1/3.2 desteklenmez (3.2 = 3.3 gibi davranır). */
            fun parse(v: String?): Version? = when (v?.trim()) {
                "3.2", "3.3" -> V33
                "3.4" -> V34
                "3.5" -> V35
                else -> null
            }
        }
    }

    /** Çözülmüş bir çerçeve: komut ve (şifresi açılmış, sürüm başlığı atılmış) yük. */
    class Message(val seq: Int, val cmd: Int, val payload: ByteArray) {
        val text: String get() = String(payload, Charsets.UTF_8)
    }

    /** Bir cihaz bağlantısının şifreleme durumu. [localKey]: buluttan alınan 16 karakterlik yerel anahtar. */
    class Session(val version: Version, localKey: String) {
        val realKey: ByteArray = localKey.toByteArray(Charsets.UTF_8)
        /** 3.3'te yerel anahtar; 3.4/3.5'te kararlaştırmadan sonra oturum anahtarı. */
        var key: ByteArray = realKey
            private set
        var seq = 1
        private var localNonce = ByteArray(0)

        val needsNegotiation: Boolean get() = version != Version.V33

        /** [plain] yükü bu oturumun kurallarıyla şifreleyip çerçeveler. [iv] yalnız testler için (3.5). */
        fun pack(cmd: Int, plain: ByteArray, iv: ByteArray? = null): ByteArray {
            val s = seq++
            return when (version) {
                Version.V33 -> {
                    val enc = ecb(key, plain, encrypt = true)
                    pack55aa(s, cmd, if (cmd in NO_HEADER) enc else version.header + enc, hmacKey = null)
                }
                Version.V34 -> {
                    val raw = if (cmd in NO_HEADER) plain else version.header + plain
                    pack55aa(s, cmd, ecb(key, raw, encrypt = true), hmacKey = key)
                }
                Version.V35 -> pack6699(s, cmd, if (cmd in NO_HEADER) plain else version.header + plain, key, iv ?: randomBytes(12))
            }
        }

        /** Oturum anahtarı kararlaştırmanın ilk adımı. [nonce] yalnız testler için. */
        fun negotiationStart(nonce: ByteArray = randomBytes(16), iv: ByteArray? = null): ByteArray {
            localNonce = nonce
            key = realKey
            return pack(SESS_KEY_NEG_START, nonce, iv)
        }

        /**
         * Cihazın yanıtını ([reply], çözülmüş) doğrular; doğruysa gönderilecek son adımı döndürür ve oturum anahtarını
         * kurar. Yanlış anahtar ya da beklenmeyen yanıtta null.
         */
        fun negotiationFinish(reply: Message, iv: ByteArray? = null): ByteArray? {
            if (reply.cmd != SESS_KEY_NEG_RESP || reply.payload.size < 48) return null
            val remote = reply.payload.copyOfRange(0, 16)
            if (!hmac(realKey, localNonce).contentEquals(reply.payload.copyOfRange(16, 48))) return null
            val finish = pack(SESS_KEY_NEG_FINISH, hmac(realKey, remote), iv)
            val x = ByteArray(16) { (localNonce[it].toInt() xor remote[it].toInt()).toByte() }
            key = when (version) {
                Version.V34 -> ecb(realKey, x, encrypt = true, pad = false)
                else -> gcmEncrypt(realKey, localNonce.copyOfRange(0, 12), x, aad = null).copyOfRange(0, 16)
            }
            return finish
        }

        /**
         * [buf]'un başındaki tam çerçeveyi çözer. Döner: (mesaj, tüketilen bayt) — çerçeve eksikse null; bozuk/çözülemez
         * çerçevede mesaj null, tüketilen > 0 (atlanır).
         */
        fun unpack(buf: ByteArray, len: Int = buf.size): Pair<Message?, Int>? {
            val start = findPrefix(buf, len)
            if (start < 0) return if (len > 3) null to (len - 3) else null
            if (start > 0) return null to start
            val total = frameLength(buf, len) ?: return null
            // Bozuk başlık: önekin ötesine geçip yeniden eşleşilir.
            if (total < 0) return null to 4
            if (total > len) return null
            val frame = buf.copyOfRange(0, total)
            val msg = runCatching { decode(frame) }.getOrNull()
            return msg to total
        }

        private fun decode(f: ByteArray): Message? {
            val bb = ByteBuffer.wrap(f)
            return if (bb.getInt(0) == PREFIX_6699) {
                val seq = bb.getInt(6); val cmd = bb.getInt(10); val len = bb.getInt(14)
                val iv = f.copyOfRange(18, 30)
                val ctTag = f.copyOfRange(30, 18 + len)
                var plain = gcmDecrypt(key, iv, ctTag, aad = f.copyOfRange(4, 18)) ?: return null
                // Cihazdan gelen 3.5 iletilerinde düz metnin başında 4 baytlık dönüş kodu var.
                if (plain.size >= 4) plain = plain.copyOfRange(4, plain.size)
                Message(seq, cmd, stripHeader(plain))
            } else {
                val seq = bb.getInt(4); val cmd = bb.getInt(8); val len = bb.getInt(12)
                val endLen = if (version == Version.V33) 8 else 36
                val body = f.copyOfRange(16, 16 + len - endLen)
                val check = f.copyOfRange(16 + len - endLen, 16 + len - 4)
                val signed = f.copyOfRange(0, 16 + len - endLen)
                val ok = if (version == Version.V33) ByteBuffer.wrap(check).int == crc32(signed) else hmac(key, signed).contentEquals(check)
                if (!ok) return null
                // Dönüş kodu (cihazdan gelen her iletide).
                var payload = if (body.size >= 4) body.copyOfRange(4, body.size) else ByteArray(0)
                if (payload.isEmpty()) return Message(seq, cmd, payload)
                payload = when (version) {
                    Version.V33 -> {
                        val p = if (startsWith(payload, version.text.toByteArray())) payload.copyOfRange(15, payload.size) else payload
                        if (p.size % 16 != 0) return Message(seq, cmd, p)
                        ecb(key, p, encrypt = false)
                    }
                    else -> stripHeader(ecb(key, payload, encrypt = false))
                }
                Message(seq, cmd, payload)
            }
        }

        private fun stripHeader(p: ByteArray): ByteArray =
            if (p.size >= 15 && p[0] == '3'.code.toByte() && p[1] == '.'.code.toByte()) p.copyOfRange(15, p.size) else p
    }

    // ------------------------------------------------------------ istek yükleri

    /** DP sorgusu: 3.3'te DP_QUERY + kimlik, 3.4/3.5'te DP_QUERY_NEW + "{}". */
    fun query(version: Version, deviceId: String, nowSec: Long = System.currentTimeMillis() / 1000): Pair<Int, ByteArray> =
        if (version == Version.V33) DP_QUERY to """{"gwId":"$deviceId","devId":"$deviceId","uid":"$deviceId","t":"$nowSec"}""".toByteArray()
        else DP_QUERY_NEW to "{}".toByteArray()

    /**
     * "device22" (22 karakterli kimlikli eski 3.3 cihazlar): DP_QUERY'ye "data unvalid" der; sorgu CONTROL_NEW komutuyla
     * ve istenen DP'ler adlandırılarak yapılır (tinytuya "device22" yükü). DP listesi boşsa 1. DP istenir.
     */
    fun query22(deviceId: String, dps: Collection<String>, nowSec: Long = System.currentTimeMillis() / 1000): Pair<Int, ByteArray> {
        val req = JSONObject().apply { (dps.ifEmpty { listOf("1") }).sortedBy { it.toIntOrNull() ?: 0 }.forEach { put(it, JSONObject.NULL) } }
        val body = JSONObject().put("devId", deviceId).put("uid", deviceId).put("t", nowSec.toString()).put("dps", req)
        return CONTROL_NEW to body.toString().toByteArray()
    }

    /** Cihazdan seçili DP'leri (güç/akım/gerilim) yeniden ölçüp göndermesini ister. */
    fun updateDps(dps: List<Int>): Pair<Int, ByteArray> = UPDATEDPS to """{"dpId":[${dps.joinToString(",")}]}""".toByteArray()

    fun heartbeat(deviceId: String): Pair<Int, ByteArray> = HEART_BEAT to """{"gwId":"$deviceId","devId":"$deviceId"}""".toByteArray()

    /**
     * Yanıttaki DP değerleri ("dps" ya da 3.4+ "data.dps"); DP yoksa null. "data unvalid" yanıtı (22 karakterli eski
     * cihazlar) [UNSUPPORTED] döner.
     */
    fun dps(text: String): Map<String, Any?>? {
        if (text.contains("data unvalid")) return UNSUPPORTED
        val o = runCatching { JSONObject(text.trim().trimEnd('\u0000')) }.getOrNull() ?: return null
        val d = o.optJSONObject("dps") ?: o.optJSONObject("data")?.optJSONObject("dps") ?: return null
        return d.keys().asSequence().associateWith { k -> d.opt(k).takeUnless { it == JSONObject.NULL } }
    }

    val UNSUPPORTED: Map<String, Any?> = mapOf("__unsupported" to true)

    // ------------------------------------------------------------ UDP keşfi

    data class Announce(val deviceId: String, val ip: String, val version: String)

    /** 6666/6667 duyurusunu çözer (3.1 açık, 3.3/3.4 ECB, 3.5 GCM). */
    fun decodeUdp(data: ByteArray): Announce? {
        val text = runCatching { udpText(data) }.getOrNull() ?: return null
        val o = runCatching { JSONObject(text.trimEnd('\u0000')) }.getOrNull() ?: return null
        val id = o.optString("gwId").ifEmpty { o.optString("devId") }.ifEmpty { return null }
        val ip = o.optString("ip").ifEmpty { return null }
        return Announce(id, ip, o.optString("version"))
    }

    private fun udpText(d: ByteArray): String? {
        val bb = ByteBuffer.wrap(d)
        if (d.size >= 4 && bb.getInt(0) == PREFIX_6699) {
            val len = bb.getInt(14)
            var p = gcmDecrypt(UDP_KEY, d.copyOfRange(18, 30), d.copyOfRange(30, 18 + len), d.copyOfRange(4, 18)) ?: return null
            if (p.isNotEmpty() && p[0] != '{'.code.toByte() && p.size > 4 && p[4] == '{'.code.toByte()) p = p.copyOfRange(4, p.size)
            return String(p, Charsets.UTF_8)
        }
        if (d.size >= 28 && bb.getInt(0) == PREFIX_55AA) {
            val len = bb.getInt(12)
            val p = d.copyOfRange(20, 16 + len - 8)
            if (p.isNotEmpty() && p[0] == '{'.code.toByte()) return String(p, Charsets.UTF_8)
            return String(ecb(UDP_KEY, p, encrypt = false), Charsets.UTF_8)
        }
        return String(ecb(UDP_KEY, d, encrypt = false), Charsets.UTF_8)
    }

    // ------------------------------------------------------------ çerçeve ve şifre yardımcıları

    /** Tamponun başındaki çerçevenin toplam uzunluğu; başlık eksikse null, bozuk başlıkta -1. */
    fun frameLength(buf: ByteArray, len: Int): Int? {
        if (len < 18) return null
        val bb = ByteBuffer.wrap(buf)
        return when (bb.getInt(0)) {
            PREFIX_55AA -> bb.getInt(12).let { if (it in 8..MAX_PAYLOAD) 16 + it else -1 }
            PREFIX_6699 -> bb.getInt(14).let { if (it in 28..MAX_PAYLOAD) 18 + it + 4 else -1 }
            else -> -1
        }
    }

    private fun findPrefix(buf: ByteArray, len: Int): Int {
        for (i in 0..len - 4) {
            if (buf[i] == 0.toByte() && buf[i + 1] == 0.toByte() &&
                ((buf[i + 2] == 0x55.toByte() && buf[i + 3] == 0xAA.toByte()) || (buf[i + 2] == 0x66.toByte() && buf[i + 3] == 0x99.toByte()))
            ) return i
        }
        return -1
    }

    private fun pack55aa(seq: Int, cmd: Int, payload: ByteArray, hmacKey: ByteArray?): ByteArray {
        val endLen = if (hmacKey != null) 36 else 8
        val head = ByteBuffer.allocate(16).putInt(PREFIX_55AA).putInt(seq).putInt(cmd).putInt(payload.size + endLen).array()
        val signed = head + payload
        val check = if (hmacKey != null) hmac(hmacKey, signed) else ByteBuffer.allocate(4).putInt(crc32(signed)).array()
        return signed + check + ByteBuffer.allocate(4).putInt(SUFFIX_55AA).array()
    }

    private fun pack6699(seq: Int, cmd: Int, plain: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        val head = ByteBuffer.allocate(18).putInt(PREFIX_6699).putShort(0).putInt(seq).putInt(cmd).putInt(12 + plain.size + 16).array()
        val ctTag = gcmEncrypt(key, iv, plain, aad = head.copyOfRange(4, 18))
        return head + iv + ctTag + ByteBuffer.allocate(4).putInt(SUFFIX_6699).array()
    }

    private fun crc32(b: ByteArray): Int = CRC32().apply { update(b) }.value.toInt()

    fun hmac(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(data)

    private fun ecb(key: ByteArray, data: ByteArray, encrypt: Boolean, pad: Boolean = true): ByteArray {
        val c = Cipher.getInstance(if (pad) "AES/ECB/PKCS5Padding" else "AES/ECB/NoPadding")
        c.init(if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
        if (encrypt || !pad) return c.doFinal(data)
        // Çözerken dolgu doğrulanmaz (tinytuya verify_padding=False): bazı cihazlar bozuk dolgu yollar.
        val raw = Cipher.getInstance("AES/ECB/NoPadding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES")) }.doFinal(data)
        val n = raw.lastOrNull()?.toInt()?.and(0xff) ?: 0
        return if (n in 1..16 && n <= raw.size) raw.copyOfRange(0, raw.size - n) else raw
    }

    /** Döner: şifreli metin + 16 baytlık etiket. */
    private fun gcmEncrypt(key: ByteArray, iv: ByteArray, plain: ByteArray, aad: ByteArray?): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        if (aad != null) c.updateAAD(aad)
        return c.doFinal(plain)
    }

    private fun gcmDecrypt(key: ByteArray, iv: ByteArray, ctTag: ByteArray, aad: ByteArray?): ByteArray? = runCatching {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        if (aad != null) c.updateAAD(aad)
        c.doFinal(ctTag)
    }.getOrNull()

    private fun startsWith(a: ByteArray, p: ByteArray) = a.size >= p.size && p.indices.all { a[it] == p[it] }

    private fun randomBytes(n: Int) = ByteArray(n).also { java.security.SecureRandom().nextBytes(it) }
}
