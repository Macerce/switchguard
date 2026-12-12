package com.macerce.switchguard.core

import org.json.JSONObject
import java.util.Calendar

/**
 * eWeLink güç ölçerlerin kendi enerji sayacı (POWR3/POWR316: `monthKwh`, 0,01 kWh birimli; ay başında sıfırlanır).
 * Cihaz harcadığı enerjiyi uygulamadan bağımsız sayar ve değeri bulut kaydında tutar (12 Ara 2026, POWR316 fw 1.2.0:
 * dayKwh 9 = 0,09 kWh, monthKwh 339 = 3,39 kWh). Uygulama arka plandayken canlı güç istenmediğinden watt ölçümleri
 * seyrekleşir; rapor bu sayaçtan hesaplanırsa günlük/haftalık/aylık/yıllık toplam doğru kalır.
 *
 * İki okuma arasındaki fark, [EnergyCounter] kayıtlarına çevrilir: aralık [EnergyCounter.WINDOW_MS]'lik parçalara
 * eşit bölünür (raporun mevcut sayaç hesabı her kaydı kendinden önceki en çok o kadar süreye yayar).
 */
object EwelinkCounter {
    /** Bir sayaç okuması: [raw] = monthKwh (0,01 kWh), [month] = okumanın yerel takvim ayı (yyyy*12+ay). */
    data class Mark(val time: Long, val raw: Long, val month: Int)

    const val UNIT_KWH = 0.01

    /** Aradaki süre bundan uzunsa fark yayılmaz, tek kayıt olarak son [EnergyCounter.WINDOW_MS]'e yazılmaz; atlanır. */
    const val MAX_GAP_MS = 7 * 24 * 3_600_000L

    fun raw(params: JSONObject?): Long? {
        val v = params?.opt("monthKwh") ?: return null
        return when (v) {
            is Number -> v.toLong()
            is String -> v.trim().toLongOrNull()
            else -> null
        }?.takeIf { it >= 0 }
    }

    fun monthOf(time: Long): Int = Calendar.getInstance().run { timeInMillis = time; get(Calendar.YEAR) * 12 + get(Calendar.MONTH) }

    fun mark(params: JSONObject?, time: Long): Mark? = raw(params)?.let { Mark(time, it, monthOf(time)) }

    /**
     * [prev]'den [now]'a harcanan enerji. Aynı ayda fark; ay değiştiyse ya da sayaç sıfırlandıysa (küçüldüyse) yeni
     * değerin tamamı (önceki ayın son okumadan sonraki küsuru bilinemez, saatlik okumayla en çok ~1 saatlik pay).
     */
    fun readings(prev: Mark?, now: Mark, window: Long = EnergyCounter.WINDOW_MS): List<CounterReading> {
        if (prev == null || now.time <= prev.time) return emptyList()
        val delta = if (now.month == prev.month && now.raw >= prev.raw) now.raw - prev.raw else now.raw
        if (delta <= 0) return emptyList()
        val gap = now.time - prev.time
        if (gap > MAX_GAP_MS) return emptyList()
        val parts = ((gap + window - 1) / window).toInt().coerceAtLeast(1)
        val kwh = delta * UNIT_KWH / parts
        return (1..parts).map { i -> CounterReading(prev.time + gap * i / parts, kwh) }
    }

    fun toJson(marks: Map<String, Mark>): String = JSONObject().apply {
        for ((id, m) in marks) put(id, org.json.JSONArray().put(m.time).put(m.raw).put(m.month))
    }.toString()

    fun fromJson(text: String?): Map<String, Mark> {
        val o = runCatching { JSONObject(text ?: return emptyMap()) }.getOrNull() ?: return emptyMap()
        return o.keys().asSequence().mapNotNull { id ->
            o.optJSONArray(id)?.takeIf { it.length() == 3 }?.let { id to Mark(it.getLong(0), it.getLong(1), it.getInt(2)) }
        }.toMap()
    }
}
