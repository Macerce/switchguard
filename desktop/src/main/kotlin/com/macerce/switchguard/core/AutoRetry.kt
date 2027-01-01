package com.macerce.switchguard.core

/**
 * Otomasyonun cihaza ulaşamayan aç/kapa komutları. Cihaz tam o anda buluttan kısa süre
 * koptuysa (eWeLink 4002 "控制失败") komut kaybolmasın diye artan aralıklarla yeniden
 * denenir; cihaz yeniden bağlanınca beklemeden denenir.
 * Aynı cihaz/kanala yeni bir otomasyon komutu gelirse eskisinin yerini alır.
 */
class AutoRetry(private val delaysMs: List<Long> = DEFAULT_DELAYS_MS) {
    /** [attempt]: sıradaki deneme kaçıncı (ilk gönderim 1). */
    data class Pending(
        val automation: String, val deviceId: String, val channel: Int, val on: Boolean,
        val attempt: Int, val dueAt: Long,
        /** Bu komutun geçmişteki tek kaydı (gönderim, denemeler ve sonuç aynı satırda); 0 = yok. */
        val logId: Long = 0L,
    )

    private val pending = LinkedHashMap<Pair<String, Int>, Pending>()

    /** Cihaz/kanal başına son gönderimin sıra numarası: geç gelen eski sonuç yenisini ezmesin. */
    private val latest = HashMap<Pair<String, Int>, Long>()
    private var seq = 0L

    /**
     * Yeni gönderim başlıyor: bekleyen denemeyi bırakır ve bu gönderimin belirtecini döndürür.
     * Sonuç geldiğinde [isCurrent] ile hâlâ en yeni komut olup olmadığına bakılır.
     */
    fun begin(deviceId: String, channel: Int): Long {
        val key = deviceId to channel
        pending.remove(key)
        val token = ++seq
        latest[key] = token
        return token
    }

    /** [token] bu cihaz/kanalın en son gönderimi mi (arada daha yeni bir komut gelmediyse true). */
    fun isCurrent(deviceId: String, channel: Int, token: Long): Boolean = latest[deviceId to channel] == token

    /** [failedAttempt]. deneme başarısız oldu: yeniden denenecekse true, denemeler bittiyse false. */
    fun failed(
        automation: String, deviceId: String, channel: Int, on: Boolean, failedAttempt: Int, now: Long,
        token: Long? = null, logId: Long = 0L,
    ): Boolean {
        val key = deviceId to channel
        // Bu arada aynı cihaz/kanala daha yeni bir komut gitti: eskisini yeniden deneme.
        if (token != null && latest[key] != token) return false
        val delay = delaysMs.getOrNull(failedAttempt - 1)
        if (delay == null) {
            pending.remove(key)
            return false
        }
        pending[key] = Pending(automation, deviceId, channel, on, failedAttempt + 1, now + delay, logId)
        return true
    }

    /** Bekleyen denemeye geçmiş kaydını bağlar (ilk hatada kayıt sonradan açılır). */
    fun attachLog(deviceId: String, channel: Int, logId: Long) {
        val key = deviceId to channel
        pending[key]?.let { pending[key] = it.copy(logId = logId) }
    }

    /** Bu cihaz/kanal için bekleyen deneme (yoksa null). */
    fun pendingFor(deviceId: String, channel: Int): Pending? = pending[deviceId to channel]

    /** Bu cihaz/kanal için bekleyen denemeyi bırakır (komut gitti ya da yerine yenisi geliyor). */
    fun cancel(deviceId: String, channel: Int) {
        pending.remove(deviceId to channel)
        latest.remove(deviceId to channel)
    }

    /** Cihaz yeniden bağlandı: bekleyen denemeleri hemen yapılacak hale getirir. */
    fun cameOnline(deviceId: String, now: Long): Boolean {
        var any = false
        for (entry in pending.entries) if (entry.value.deviceId == deviceId && entry.value.dueAt > now) {
            entry.setValue(entry.value.copy(dueAt = now))
            any = true
        }
        return any
    }

    /** Vakti gelen denemeleri listeden çıkarıp döndürür. */
    fun due(now: Long): List<Pending> {
        val ready = pending.values.filter { it.dueAt <= now }
        ready.forEach { pending.remove(it.deviceId to it.channel) }
        return ready
    }

    fun nextDueAt(): Long? = pending.values.minOfOrNull { it.dueAt }

    companion object {
        /** İlk gönderimden sonra 4 deneme daha: toplam ~6,5 dakika. */
        val DEFAULT_DELAYS_MS = listOf(30_000L, 60_000L, 120_000L, 180_000L)
    }
}
