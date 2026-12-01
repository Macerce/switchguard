package com.macerce.switchguard.core

/** Cihazın kendi enerji sayacından bir bildirim: [time] anında, bir önceki bildirimden beri harcanan [kwh]. */
data class CounterReading(val time: Long, val kwh: Double)

/**
 * Cihaz sayacıyla enerji (Tuya "add_ele"). Priz harcadığı enerjiyi kendisi ölçer ve tüketim sürerken yaklaşık
 * [WINDOW_MS]'de bir "son bildirimden beri şu kadar" diye gönderir. Uygulamanın o sırada dinleyip dinlemediğinden
 * bağımsızdır: kaçan bildirimler buluttaki cihaz kayıtlarından sonradan alınır. Böylece günlük/haftalık rapor,
 * anlık watt okumalarının seyrekliğinden etkilenmez.
 *
 * Raporun mevcut hesabı (ölçüm × süre) değişmesin diye bildirimler eşdeğer güç dilimlerine çevrilir: her bildirim,
 * kendinden önceki en çok [WINDOW_MS]'lik aralığa eşit yayılır, sonra 0 W. Dilimlerin toplamı sayacın toplamına
 * birebir eşittir; yalnızca saat içindeki dağılım yaklaşıktır.
 */
object EnergyCounter {
    const val WINDOW_MS = 10 * 60_000L

    /** Ölçeklenmemiş sayaç değeri → kWh (Tuya add_ele genellikle 0,001 kWh birimli, scale 3). */
    fun kwh(raw: Double, scale: Int?): Double = raw / Math.pow(10.0, (scale ?: DEFAULT_SCALE).toDouble())
    const val DEFAULT_SCALE = 3

    /** Sayaçla hesabın başladığı an: ilk bildirimin kapsadığı aralığın başı. */
    fun eraStart(firstReading: Long): Long = firstReading - WINDOW_MS

    fun samples(readings: List<CounterReading>, window: Long = WINDOW_MS): List<PowerSample> {
        val out = mutableListOf<PowerSample>()
        var prev = Long.MIN_VALUE
        for (r in readings.sortedBy { it.time }) {
            val start = maxOf(prev, r.time - window)
            prev = r.time
            if (r.kwh <= 0 || r.time <= start) continue
            val watts = r.kwh * 1000 * 3_600_000.0 / (r.time - start)
            // Bir önceki dilimin bittiği anda yenisi başlıyor: aradaki 0 W gereksiz.
            if (out.lastOrNull()?.let { it.time == start && it.watts == 0.0 } == true) out.removeAt(out.size - 1)
            out += PowerSample(start, watts)
            out += PowerSample(r.time, 0.0)
        }
        return out
    }
}
