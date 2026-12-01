package com.macerce.switchguard.core

/**
 * Tuya prizlerinde gücün yakından izlenmesi. Güç değeri normalde bulutun mesaj servisinden gelir; mesajlar
 * gelmiyorsa (bu cihazda anlık güncellemeler kapalı, aynı anahtarlarla bağlı başka bir cihaz mesajları alıyor,
 * bağlantı kopuk) durum 5–15 dakikada bir okunur ve ör. ~10 dakika çalışan bir pompanın gücü ya hiç görünmez ya da
 * tek bir değerde donar. Bu sınıf o durumda hangi cihazın ne sıklıkla doğrudan sorgulanacağına karar verir.
 *
 * Tuya'nın ücretsiz kotası ayda ~26 bin istektir; bu yüzden:
 *  - Mesaj servisi canlıyken HİÇ sorgulanmaz: bulut, prizin bildirdiği her değeri zaten mesajla gönderir; sorgu yeni
 *    bir şey getirmez (priz buluta yalnız güç belirgin değişince bildirir).
 *  - Uygulama öndeyken açık ve güç ölçen her Tuya cihazı [FRONT_MS]'de, arka planda [ACTIVE_W] üstü çeken cihaz
 *    [BACKGROUND_MS]'de bir; her çalışmada en çok [RUN_CAP_MS] (güç [ACTIVE_W] altına inince ya da kapanınca sıfırlanır).
 *  - Ayda en çok [MONTHLY_BUDGET] istek. Sayaç "yyyyMM:sayı" biçiminde [load]/[save] ile saklanır (yeniden
 *    başlatmada sıfırlanmasın).
 */
class TuyaPowerWatch(
    private val load: () -> String? = { null },
    private val save: (String) -> Unit = {},
) {
    /** Cihaz → yakın izlemenin başladığı an (çalışma başı). */
    private val runStart = mutableMapOf<String, Long>()
    private var lastPollAt: Long? = null

    /** [now] anında sorgulanacak cihazlar (boşsa sorgu yok) ve bir sonraki kontrol için önerilen gecikme. */
    data class Plan(val ids: List<String>, val nextInMs: Long?)

    /**
     * [feedLive]: mesaj servisi açık ve mesajlar bu cihaza geliyor (sessiz yedek değil). [month]: bu ay ("yyyyMM"),
     * kota sayacı için.
     */
    fun plan(devices: List<DeviceSnapshot>, now: Long, appInFront: Boolean, feedLive: Boolean, month: String, local: Set<String> = emptySet()): Plan {
        // Yerel ağdan okunan cihaz buluttan sorgulanmaz (kota harcanmaz, değer zaten daha taze).
        val candidates = devices.filter { it.cloud == Cloud.TUYA && it.id !in local && it.online && it.hasEnergy && it.switches.values.any { on -> on } }
        val active = candidates.filter { (it.power ?: 0.0) >= ACTIVE_W }
        // Çalışma bitti (kapandı, düştü, gitti): bir sonraki çalışmada süre baştan başlar.
        runStart.keys.retainAll(active.map { it.id }.toSet())
        active.forEach { runStart.putIfAbsent(it.id, now) }
        if (feedLive || used(month) >= MONTHLY_BUDGET) return Plan(emptyList(), null)
        val running = active.filter { now - runStart.getValue(it.id) < RUN_CAP_MS }.map { it.id }
        // Öndeyken çekmeyen (ör. yeni açılmış) prizler de okunur: çalışmaya başladığı görülsün.
        val ids = if (appInFront) running + candidates.filter { it.id !in runStart }.map { it.id } else running
        if (ids.isEmpty()) return Plan(emptyList(), null)
        val every = if (appInFront) FRONT_MS else BACKGROUND_MS
        val last = lastPollAt
        if (last != null && now - last < every) return Plan(emptyList(), every - (now - last))
        lastPollAt = now
        return Plan(ids, every)
    }

    /** Bir sorgu yapıldı (başarılı ya da değil): bu ayın sayacına yazılır. */
    fun spent(month: String) {
        save("$month:${used(month) + 1}")
    }

    /** Bu ay yakın izlemeye harcanan istek sayısı. */
    fun used(month: String): Int {
        val raw = load() ?: return 0
        val parts = raw.split(':')
        return if (parts.getOrNull(0) == month) parts.getOrNull(1)?.toIntOrNull() ?: 0 else 0
    }

    /** Cihaz az önce açıldı (uygulamadan, kuraldan ya da mesajla): gücü hemen izlenmeye başlansın. */
    fun kick() {
        lastPollAt = null
    }

    companion object {
        const val ACTIVE_W = 20.0
        const val FRONT_MS = 30_000L
        const val BACKGROUND_MS = 60_000L
        const val RUN_CAP_MS = 15 * 60_000L
        const val MONTHLY_BUDGET = 3_000

        /** Kota ayı ("yyyyMM", yerel saat). */
        fun monthOf(wall: Long): String = java.text.SimpleDateFormat("yyyyMM", java.util.Locale.ROOT).format(java.util.Date(wall))
    }
}
