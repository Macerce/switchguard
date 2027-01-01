package com.macerce.switchguard.core

import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Tuya kilit/kamera fotoğraflarının şifresini çözer. Bulut dosyası ya düz JPEG'dir (FF D8 ile başlar) ya da Tuya'nın
 * şifreli biçimindedir: 64 baytlık başlık (4..20 arası 16 bayt IV), ardından AES-128-CBC ile şifrelenmiş JPEG; anahtar
 * yanıttaki 16 karakterlik `file_key` (UTF-8). Son blokta dolgu tutmazsa dolgusuz çözülüp JPEG sonu (FF D9) kırpılır.
 */
object TuyaMediaCrypto {
    const val HEADER = 64

    fun isJpeg(bytes: ByteArray): Boolean = bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()

    /** Çözülmüş JPEG; çözülemezse null. */
    fun decrypt(bytes: ByteArray, key: String?): ByteArray? {
        if (isJpeg(bytes)) return bytes
        val k = key?.toByteArray(Charsets.UTF_8)?.takeIf { it.size == 16 || it.size == 24 || it.size == 32 } ?: return null
        if (bytes.size <= HEADER) return null
        val iv = bytes.copyOfRange(4, 20)
        val body = bytes.copyOfRange(HEADER, bytes.size)
        runCatching { cipher("AES/CBC/PKCS5Padding", k, iv).doFinal(body) }.getOrNull()?.takeIf(::isJpeg)?.let { return it }
        // Dolgu tutmadı: blok hizasına kırpıp dolgusuz çöz, JPEG sonunda kes.
        val aligned = body.size - body.size % 16
        if (aligned <= 0) return null
        val plain = runCatching { cipher("AES/CBC/NoPadding", k, iv).doFinal(body, 0, aligned) }.getOrNull() ?: return null
        if (!isJpeg(plain)) return null
        val end = lastEoi(plain)
        return if (end > 0) plain.copyOfRange(0, end) else plain
    }

    /** Test ve araçlar için: [jpeg]'i Tuya biçiminde şifreler (64 bayt başlık, IV 4..20). */
    fun encrypt(jpeg: ByteArray, key: String, iv: ByteArray): ByteArray {
        require(iv.size == 16)
        val header = ByteArray(HEADER)
        iv.copyInto(header, 4)
        return header + cipher("AES/CBC/PKCS5Padding", key.toByteArray(Charsets.UTF_8), iv, Cipher.ENCRYPT_MODE).doFinal(jpeg)
    }

    private fun lastEoi(b: ByteArray): Int {
        for (i in b.size - 2 downTo 2) if (b[i] == 0xFF.toByte() && b[i + 1] == 0xD9.toByte()) return i + 2
        return -1
    }

    private fun cipher(transform: String, key: ByteArray, iv: ByteArray, mode: Int = Cipher.DECRYPT_MODE): Cipher =
        Cipher.getInstance(transform).apply { init(mode, SecretKeySpec(key, "AES"), IvParameterSpec(iv)) }
}
