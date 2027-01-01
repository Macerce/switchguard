package com.macerce.switchguard.core

import java.util.Calendar

/**
 * SPM-4Relay (uiid 130) kanal başına son 180 günün günlük enerjisini kendisi tutar. eWeLink uygulaması gibi
 * `{"getKwh_0N":2}` WebSocket'ten (cihazın apikey'iyle) gönderilince yanıtın `config.kwhHistories_0N` alanında
 * 720 karakter gelir: gün başına 4 karakter, 0. gün bugün. Değer eWeLink'teki gibi okunur: ilk 2 karakter onaltılık
 * tam kısım, son 2 karakter ondalık kısım ("0105" = 1,05 kWh). (12 Ara 2026, SPM fw 1.3.0, eWeLink 5.30.0 incelendi.)
 *
 * Günlük toplamlar [EnergyCounter] kayıtlarına çevrilir: bir günün yeni artışı, o günün son eşitlemeden sonraki
 * kısmına (bugün için şimdiye kadar) 10 dk'lık parçalarla yayılır; hiç eşitlenmemiş günler tüm güne yayılır.
 */
object SpmHistory {
    const val DAYS = 180
    const val CHANNELS = 4
    /** SPM-4Relay röle birimi. */
    const val UIID = 130
    /** 0,01 kWh altındaki fark yuvarlama payıdır, yazılmaz. */
    private const val EPS = 0.005

    /** Kanalın ayrı sayaç kimliği (rapor/sayaç tablosunda); cihaz kimliği kanalların toplamıdır. */
    fun meterId(deviceId: String, channel: Int) = "$deviceId#$channel"

    fun parse(hex: String?): List<Double>? {
        if (hex == null || hex.length != DAYS * 4) return null
        return (0 until DAYS).map { i ->
            val s = hex.substring(i * 4, i * 4 + 4)
            val whole = s.substring(0, 2).toIntOrNull(16) ?: return null
            val frac = s.substring(2, 4).takeWhile { it.isDigit() }
            if (frac.isEmpty()) whole.toDouble() else "$whole.$frac".toDouble()
        }
    }

    fun sum(channels: List<List<Double>>): List<Double> = (0 until DAYS).map { i -> channels.sumOf { it.getOrElse(i) { 0.0 } } }

    /** [now]'dan geriye [index] gün önceki yerel günün başlangıcı. */
    fun dayStart(now: Long, index: Int): Long = Calendar.getInstance().run {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        add(Calendar.DAY_OF_MONTH, -index)
        timeInMillis
    }

    data class Result(val readings: List<CounterReading>, val recorded: Map<Long, Double>)

    /**
     * [days]: günlük toplamlar (0 = bugün). [recorded]: gün başı → şimdiye dek sayaca yazılan kWh. [lastSync]: son
     * eşitleme anı (ilk eşitlemede null). Döner: yeni kayıtlar ve güncellenmiş [recorded] (yalnız son [DAYS] gün).
     */
    fun readings(days: List<Double>, now: Long, recorded: Map<Long, Double>, lastSync: Long?, window: Long = EnergyCounter.WINDOW_MS): Result {
        val out = mutableListOf<CounterReading>()
        val next = HashMap<Long, Double>()
        for (i in days.indices.reversed()) {
            val start = dayStart(now, i)
            val end = if (i == 0) now else dayStart(now, i - 1)
            val total = days[i]
            val before = recorded[start] ?: 0.0
            next[start] = maxOf(before, total)
            val delta = total - before
            if (delta < EPS) continue
            val from = maxOf(start, lastSync ?: start)
            // Son eşitlemeden önce kapanmış günde sonradan görülen artış: o günün kayıtlarıyla çakışmasın diye atlanır.
            if (from >= end) continue
            val span = end - from
            val parts = ((span + window - 1) / window).toInt().coerceAtLeast(1)
            // Dilimin gerçek başlangıcı: 0 kWh'lik sınır kaydı. Kısa dilim (ör. 00.05'te ilk eşitleme) önceki
            // [window] kadar geriye, yani önceki güne yayılmasın (inceleme 13 Ara, bulgu 6).
            out += CounterReading(from, 0.0)
            for (p in 1..parts) out += CounterReading(from + span * p / parts, delta / parts)
        }
        return Result(out, next)
    }
}
