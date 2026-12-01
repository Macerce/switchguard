package com.macerce.switchguard.core

import org.json.JSONObject

/**
 * Bir cihazın yerel ağda arandığı yer: [network] Wi-Fi adı (SSID; null = her ağda aranır) ve isteğe bağlı sabit
 * [ip] (cihaz duyurusu görülmezse doğrudan bu adrese bağlanılır). Telefon/PC başka bir ağdayken cihaz hiç aranmaz
 * ve ona yerel komut gönderilmez: aynı IP'deki başka ağın cihazına yanlışlıkla komut gitmez.
 *
 * Yerel eklenen cihazlarda bu bilgi [LocalDevice.network]/[LocalDevice.ip]'de, buluttan gelen ama yerelden okunan
 * cihazlarda (Tuya) ayrı bir eşlemede (cihaz kimliği → [NetworkPin]) durur.
 */
data class NetworkPin(val network: String? = null, val ip: String? = null) {
    val isEmpty: Boolean get() = network == null && ip == null

    /** Bu cihaz şu anki ağda aranabilir mi (bkz. [allows]). */
    fun allows(current: String?): Boolean = allows(network, current)

    companion object {
        /**
         * [network] boşsa her ağda; şu anki ağın adı bilinmiyorsa ([current] null: Ethernet, konum izni yok) yine
         * aranır (yanlışlıkla kapatmamak için). Adlar büyük/küçük harf ve baştaki/sondaki boşluk gözetmeden karşılaştırılır.
         */
        fun allows(network: String?, current: String?): Boolean {
            val want = cleanNetwork(network) ?: return true
            val now = cleanNetwork(current) ?: return true
            return want.equals(now, ignoreCase = true)
        }

        /** Kullanıcının yazdığı ağ adı: boşluklar ve tırnaklar atılır, en çok 32 karakter (SSID sınırı); boşsa null. */
        fun cleanNetwork(s: String?): String? = s?.trim()?.removeSurrounding("\"")?.trim()?.take(32)?.ifEmpty { null }

        /** Kullanıcının yazdığı adres: boşsa null. Geçerliliği [isValidHost] ile denetlenir. */
        fun cleanIp(s: String?): String? = s?.trim()?.ifEmpty { null }

        /**
         * IPv4 adresi (0–255 dört bölüm), IPv6 adresi ya da ana bilgisayar adı (ör. priz.local); isteğe bağlı ":port".
         * Boş geçerlidir (adres yok).
         */
        fun isValidHost(s: String?): Boolean {
            var v = cleanIp(s) ?: return true
            if (v.length > 253) return false
            if (v.count { it == ':' } >= 2) {
                // IPv6 (köşeli parantezli ya da değil, kapsam kimliği %wlan0 olabilir).
                val core = v.removePrefix("[").substringBefore("]").substringBefore('%')
                return core.isNotEmpty() && core.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' || it == ':' || it == '.' }
            }
            if (':' in v) {
                val port = v.substringAfter(':')
                if (port.isEmpty() || !port.all(Char::isDigit) || port.length > 5 || port.toInt() !in 1..65535) return false
                v = v.substringBefore(':')
            }
            val parts = v.split('.')
            if (parts.size == 4 && parts.all { p -> p.isNotEmpty() && p.all(Char::isDigit) }) {
                return parts.all { p -> p.length <= 3 && p.toInt() in 0..255 }
            }
            // Tamamen rakam ve noktadan oluşan ama 4 bölüm olmayan yazım yanlış IP'dir.
            if (v.all { it.isDigit() || it == '.' }) return false
            return parts.all { p -> p.isNotEmpty() && p.length <= 63 && p.all { it.isLetterOrDigit() || it == '-' } && !p.startsWith('-') && !p.endsWith('-') }
        }

        fun mapToJson(map: Map<String, NetworkPin>): String = JSONObject().apply {
            map.forEach { (id, p) ->
                if (!p.isEmpty) put(id, JSONObject().put("network", p.network ?: JSONObject.NULL).put("ip", p.ip ?: JSONObject.NULL))
            }
        }.toString()

        /** Bozuk kayıtlar atlanır. */
        fun mapFromJson(json: String?): Map<String, NetworkPin> {
            if (json.isNullOrEmpty()) return emptyMap()
            val o = runCatching { JSONObject(json) }.getOrNull() ?: return emptyMap()
            return o.keys().asSequence().mapNotNull { id ->
                val e = o.optJSONObject(id) ?: return@mapNotNull null
                fun str(k: String) = if (e.isNull(k)) null else e.optString(k).ifEmpty { null }
                val p = NetworkPin(cleanNetwork(str("network")), cleanIp(str("ip")))
                if (p.isEmpty) null else id to p
            }.toMap()
        }
    }
}
