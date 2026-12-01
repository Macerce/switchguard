package com.macerce.switchguard.core

/**
 * Tuya prizlerinde gücün yakından izlenmesi. Güç değeri normalde yalnızca bulutun mesaj servisinden gelir; mesajlar
 * gelmezse (aynı anahtarlarla bağlı başka bir cihaz mesajları alıyor, bağlantı yoklama kipinde) durum 5–15 dakikada
 * bir okunur ve ör. ~10 dakika çalışan bir pompanın gücü ya hiç görünmez ya da tek bir değerde donar.
 *
 * Bu sınıf hangi cihazın ne sıklıkla doğrudan sorgulanacağına karar verir (API kotası için sınırlı):
 *  - Uygulama öndeyken: açık ve güç ölçen her Tuya cihazı [FRONT_MS]'de bir.
 *  - Arka planda: açık ve [ACTIVE_W] üstü çeken cihaz [BACKGROUND_MS]'de bir, en çok [RUN_CAP_MS] boyunca
 *    (sürekli açık bir cihaz kotayı tüketmesin). Güç [ACTIVE_W] altına inince ya da kapanınca süre sıfırlanır.
 */
class TuyaPowerWatch {
    /** Cihaz → yakın izlemenin başladığı an (çalışma başı). */
    private val runStart = mutableMapOf<String, Long>()
    private var lastPollAt: Long? = null

    /** [now] anında sorgulanacak cihazlar (boşsa sorgu yok) ve bir sonraki kontrol için önerilen gecikme. */
    data class Plan(val ids: List<String>, val nextInMs: Long?)

    fun plan(devices: List<DeviceSnapshot>, now: Long, appInFront: Boolean): Plan {
        val candidates = devices.filter { it.cloud == Cloud.TUYA && it.online && it.hasEnergy && it.switches.values.any { on -> on } }
        val active = candidates.filter { (it.power ?: 0.0) >= ACTIVE_W }
        // Çalışma bitti (kapandı, düştü, gitti): bir sonraki çalışmada süre baştan başlar.
        runStart.keys.retainAll(active.map { it.id }.toSet())
        active.forEach { runStart.putIfAbsent(it.id, now) }
        val ids = if (appInFront) candidates.map { it.id }
        else active.filter { now - runStart.getValue(it.id) < RUN_CAP_MS }.map { it.id }
        if (ids.isEmpty()) return Plan(emptyList(), null)
        val every = if (appInFront) FRONT_MS else BACKGROUND_MS
        val last = lastPollAt
        if (last != null && now - last < every) return Plan(emptyList(), every - (now - last))
        lastPollAt = now
        return Plan(ids, every)
    }

    /** Cihaz az önce açıldı (uygulamadan, kuraldan ya da mesajla): gücü hemen izlenmeye başlansın. */
    fun kick() {
        lastPollAt = null
    }

    companion object {
        const val ACTIVE_W = 20.0
        const val FRONT_MS = 3_000L
        const val BACKGROUND_MS = 10_000L
        const val RUN_CAP_MS = 30 * 60_000L
    }
}
