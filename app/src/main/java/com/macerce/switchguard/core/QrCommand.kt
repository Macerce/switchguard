package com.macerce.switchguard.core

import org.json.JSONObject
import java.security.MessageDigest
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * QR komutu: duvara/kapıya yapıştırılan QR okutulunca tek bir iş yapılır (cihazı aç/kapat/değiştir, sahne, döngü,
 * evde/dışarıda). İçerik bir bağlantıdır: `https://switchguardapp.com/q#1.<gövde>.<imza>`; telefonun
 * kendi kamerası da açar (App Link), uygulama içi tarayıcı da. Sitenin sunucusuna `#` sonrası hiç gitmez.
 *
 * Gövde = base64url(JSON). İmza = bu kurulumun gizli anahtarıyla HMAC-SHA256 (ilk 12 bayt). İmzası tutan kod bu
 * telefonda üretilmiştir (ya da yedekten aynı anahtar gelmiştir): sormadan çalışır. Tutmayan ya da imzasız kod
 * (başka telefonda üretilmiş, elle yazılmış) önce ne yapacağını gösterip onay ister. Hesap/token bilgisi yoktur. Saf.
 */
object QrCommand {
    const val HOST = "switchguardapp.com"
    /** Eski site adresi: 2.87.3 öncesinde basılmış kodlar çalışmaya devam etsin. */
    const val OLD_HOST = "switchguard.macerce.workers.dev"
    const val PATH = "/q"
    const val SCHEME = "switchguard"
    const val NEXT_SCHEME = "switchguard-next"
    private const val VERSION = "1"
    private const val SIG_BYTES = 12
    private const val MAX_LEN = 1500

    /** DEVICE: cihaz ya da grup (kanal). ACCESS: kilit/kapı/garaj/bariyer/panjur (Erişim). */
    enum class Kind(val code: String) { DEVICE("d"), SCENE("s"), CYCLE("c"), PRESENCE("p"), ACCESS("a"), RULE("r") }

    /**
     * Cihaz: ON/OFF/TOGGLE, LEVEL = parlaklık [Command.value] % (dimmer). Döngü: ON başlat, OFF durdur, TOGGLE
     * çalışıyorsa durdur. Evde/dışarıda: ON dışarıdayım, OFF evdeyim, TOGGLE tersi. Erişim: ON aç (kilitte darbe),
     * OFF kapat (garaj/panjur), TOGGLE garajda tek darbe, LEVEL panjuru [Command.value] %'ye, STOP panjuru durdur.
     * Sahne: yalnız ON. Otomasyon (kural): RUN şimdi çalıştır (tetikleyici/koşul atlanır), ON etkinleştir, OFF devre
     * dışı bırak, TOGGLE tersine.
     */
    enum class Op(val code: String) { ON("on"), OFF("off"), TOGGLE("t"), LEVEL("l"), STOP("x"), RUN("r") }

    /** [id]: cihaz/grup, sahne, döngü, erişim ya da kural kimliği (evde/dışarıda için boş). [name]: başka telefonda ada göre eşlemek ve göstermek için. */
    data class Command(val kind: Kind, val op: Op, val id: String = "", val channel: Int = 0, val name: String = "", val value: Int = 0)

    /** Bu tür için anlamlı işlemler (oluşturma ekranı ve çözümleme bunu kullanır). [dimmable]/[shutter]/[garage] hedefe göre. */
    fun ops(kind: Kind, dimmable: Boolean = false, shutter: Boolean = false, garage: Boolean = false): List<Op> = when (kind) {
        Kind.DEVICE -> listOf(Op.ON, Op.OFF, Op.TOGGLE) + if (dimmable) listOf(Op.LEVEL) else emptyList()
        Kind.SCENE -> listOf(Op.ON)
        Kind.RULE -> listOf(Op.RUN, Op.ON, Op.OFF, Op.TOGGLE)
        Kind.CYCLE, Kind.PRESENCE -> listOf(Op.ON, Op.OFF, Op.TOGGLE)
        Kind.ACCESS -> when {
            shutter -> listOf(Op.ON, Op.OFF, Op.LEVEL, Op.STOP)
            garage -> listOf(Op.TOGGLE, Op.ON, Op.OFF)
            else -> listOf(Op.ON)
        }
    }

    data class Parsed(val command: Command, val trusted: Boolean)

    fun body(c: Command): String {
        val o = JSONObject().put("k", c.kind.code).put("a", c.op.code)
        if (c.id.isNotEmpty()) o.put("i", c.id)
        if (c.channel != 0) o.put("c", c.channel)
        if (c.name.isNotEmpty()) o.put("n", c.name.take(60))
        if (c.op == Op.LEVEL) o.put("v", c.value.coerceIn(0, 100))
        return b64(o.toString().toByteArray(Charsets.UTF_8))
    }

    /** QR'a yazılacak bağlantı. Aynı komut + aynı anahtar her zaman aynı bağlantıyı verir (yeniden basılabilir). */
    fun link(c: Command, key: ByteArray): String {
        val body = body(c)
        return "https://$HOST$PATH#$VERSION.$body.${sign(body, key)}"
    }

    fun sign(body: String, key: ByteArray): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return b64(mac.doFinal("$VERSION.$body".toByteArray(Charsets.UTF_8)).copyOf(SIG_BYTES))
    }

    /**
     * Okunan metni çözer: https bağlantısı (yalnız [HOST] ve [OLD_HOST]), `switchguard://q#…` ya da yalnız `1.<gövde>.<imza>`.
     * [key] null ise hiçbir kod güvenilir sayılmaz. Bizim kodumuz değilse ya da bozuksa null.
     */
    fun parse(text: String, key: ByteArray?): Parsed? = runCatching {
        val t = text.trim()
        if (t.length > MAX_LEN) return null
        val fragment = when {
            listOf(HOST, OLD_HOST).any { h ->
                t.startsWith("https://$h$PATH#") || t.startsWith("http://$h$PATH#") || t.startsWith("https://$h$PATH/#")
            } -> t.substringAfter('#')
            t.startsWith("$SCHEME://q#") || t.startsWith("$NEXT_SCHEME://q#") -> t.substringAfter('#')
            t.startsWith("$VERSION.") -> t
            else -> return null
        }
        val parts = fragment.split('.')
        if (parts.size !in 2..3 || parts[0] != VERSION) return null
        val body = parts[1]
        val sig = parts.getOrNull(2).orEmpty()
        val o = JSONObject(String(Base64.getUrlDecoder().decode(body), Charsets.UTF_8))
        val kind = Kind.entries.firstOrNull { it.code == o.optString("k") } ?: return null
        val op = Op.entries.firstOrNull { it.code == o.optString("a") } ?: return null
        val id = o.optString("i").take(200)
        if (kind != Kind.PRESENCE && id.isEmpty()) return null
        val channel = o.optInt("c", 0).coerceIn(0, 63)
        if (op !in ops(kind, dimmable = true, shutter = true, garage = true)) return null
        val cmd = Command(kind, op, id, channel, o.optString("n").take(60), if (op == Op.LEVEL) o.optInt("v", 0).coerceIn(0, 100) else 0)
        val trusted = key != null && sig.isNotEmpty() &&
            MessageDigest.isEqual(sig.toByteArray(), sign(body, key).toByteArray())
        Parsed(cmd, trusted)
    }.getOrNull()

    private fun b64(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}
