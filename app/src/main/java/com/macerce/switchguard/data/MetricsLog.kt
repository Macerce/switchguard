package com.macerce.switchguard.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.macerce.switchguard.core.CounterReading
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.EnergyCounter
import com.macerce.switchguard.core.EnergyMath
import com.macerce.switchguard.core.EnergyPeriod
import com.macerce.switchguard.core.EnergyReport
import com.macerce.switchguard.core.EnergySummary
import com.macerce.switchguard.core.PowerSample
import com.macerce.switchguard.core.SensorHistory
import com.macerce.switchguard.core.SensorKind
import com.macerce.switchguard.core.SensorRange
import com.macerce.switchguard.core.SensorSample
import com.macerce.switchguard.core.SensorStats
import com.macerce.switchguard.core.StateSample
import com.macerce.switchguard.core.Tariff
import com.macerce.switchguard.core.Usage
import com.macerce.switchguard.core.UsageMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Güç ölçümleri ve kanal durum geçişleri (SQLite). Enerji (kWh) ve günlük özet bundan hesaplanır.
 * Yalnızca izleme açıkken kayıt yapılır; [KEEP_DAYS] günden eski kayıtlar silinir.
 */
class MetricsLog private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "metrics.db", null, 3) {

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    /** cihaz → son yazılan ölçüm; gereksiz satır yazmamak için. */
    private val lastPower = mutableMapOf<String, PowerSample>()
    /** "cihaz/sensör" → son yazılan sensör ölçümü. */
    private val lastSensor = mutableMapOf<String, SensorSample>()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE power(ts INTEGER NOT NULL, device_id TEXT NOT NULL, watts REAL NOT NULL)")
        db.execSQL("CREATE INDEX idx_power ON power(device_id, ts)")
        db.execSQL("CREATE TABLE state(ts INTEGER NOT NULL, device_id TEXT NOT NULL, channel INTEGER NOT NULL, is_on INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX idx_state ON state(device_id, channel, ts)")
        createSensorTable(db)
        createCounterTables(db)
    }

    /** Sürüm 3 (2.59.0): cihazın kendi enerji sayacı (Tuya add_ele) ve buluttan en son nereye kadar alındığı. */
    private fun createCounterTables(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS counter(ts INTEGER NOT NULL, device_id TEXT NOT NULL, kwh REAL NOT NULL, PRIMARY KEY(device_id, ts))")
        db.execSQL("CREATE TABLE IF NOT EXISTS counter_sync(device_id TEXT PRIMARY KEY, until INTEGER NOT NULL)")
    }

    /** Sürüm 2 (2.30.6): sıcaklık/nem/ışık/pil geçmişi. */
    private fun createSensorTable(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS sensor(ts INTEGER NOT NULL, device_id TEXT NOT NULL, kind TEXT NOT NULL, value REAL NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_sensor ON sensor(device_id, kind, ts)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createSensorTable(db)
        if (oldVersion < 3) createCounterTables(db)
    }

    /**
     * Yeni durumları kaydeder: değişen kanallar ve güç ölçümleri.
     * Güç, değer belirgin değiştiğinde ya da en geç [POWER_EVERY_MS]'de bir yazılır.
     */
    @Synchronized
    fun record(previous: Map<String, DeviceSnapshot>, current: List<DeviceSnapshot>, now: Long = System.currentTimeMillis()) {
        var changed = false
        writableDatabase.apply {
            beginTransaction()
            try {
                for (d in current) {
                    val before = previous[d.id]
                    for ((ch, on) in d.switches) {
                        if (before?.switches?.get(ch) == on) continue
                        insert("state", null, ContentValues().apply {
                            put("ts", now); put("device_id", d.id); put("channel", ch); put("is_on", if (on) 1 else 0)
                        })
                        changed = true
                    }
                    // Çevrimdışı cihazın son değeri bayattır; 0 W yazılır ki enerji birikmesin.
                    val watts = if (d.online) d.power else if (d.hasEnergy) 0.0 else null
                    if (watts != null && shouldWritePower(d.id, watts, now)) {
                        insert("power", null, ContentValues().apply {
                            put("ts", now); put("device_id", d.id); put("watts", watts)
                        })
                        lastPower[d.id] = PowerSample(now, watts)
                        changed = true
                    }
                    // Sensör değerleri: yalnız çevrimiçiyken (eski değer yeniden yazılmasın).
                    if (d.online) for ((kind, value) in d.sensors) {
                        if (!SensorHistory.recordable(kind)) continue
                        val key = "${d.id}/${kind.name}"
                        if (!SensorHistory.shouldWrite(kind, lastSensor[key], value, now)) continue
                        insert("sensor", null, ContentValues().apply {
                            put("ts", now); put("device_id", d.id); put("kind", kind.name); put("value", value)
                        })
                        lastSensor[key] = SensorSample(now, value)
                        changed = true
                    }
                }
                setTransactionSuccessful()
            } finally {
                endTransaction()
            }
        }
        if (changed) _version.value++
    }

    private fun shouldWritePower(id: String, watts: Double, now: Long): Boolean {
        val last = lastPower[id] ?: return true
        if (now - last.time >= POWER_EVERY_MS) return true
        val diff = kotlin.math.abs(watts - last.watts)
        return now - last.time >= 5_000 && diff >= maxOf(5.0, last.watts * 0.05)
    }

    fun powerSamples(deviceId: String, from: Long, to: Long): List<PowerSample> {
        // Aralıktan hemen önceki ölçüm de gerekir: başlangıçtaki güç onunla bilinir.
        val before = readableDatabase.rawQuery(
            "SELECT ts, watts FROM power WHERE device_id=? AND ts<? ORDER BY ts DESC LIMIT 1",
            arrayOf(deviceId, from.toString()),
        ).use { c -> if (c.moveToFirst()) PowerSample(c.getLong(0), c.getDouble(1)) else null }
        val list = readableDatabase.rawQuery(
            "SELECT ts, watts FROM power WHERE device_id=? AND ts>=? AND ts<? ORDER BY ts",
            arrayOf(deviceId, from.toString(), to.toString()),
        ).use { c -> buildList { while (c.moveToNext()) add(PowerSample(c.getLong(0), c.getDouble(1))) } }
        return listOfNotNull(before) + list
    }

    fun sensorSamples(deviceId: String, kind: SensorKind, from: Long, to: Long): List<SensorSample> = readableDatabase.rawQuery(
        "SELECT ts, value FROM sensor WHERE device_id=? AND kind=? AND ts>=? AND ts<? ORDER BY ts",
        arrayOf(deviceId, kind.name, from.toString(), to.toString()),
    ).use { c -> buildList { while (c.moveToNext()) add(SensorSample(c.getLong(0), c.getDouble(1))) } }

    /** Son [range] için sensör özeti; kayıt yoksa null. */
    fun sensorStats(deviceId: String, kind: SensorKind, range: SensorRange, now: Long = System.currentTimeMillis()): SensorStats? {
        val from = now - range.ms
        return SensorHistory.stats(sensorSamples(deviceId, kind, from, now + 1), from, now + 1, range.buckets)
    }

    // ------------------------------------------------------------ cihaz sayacı

    /** Sayaç bildirimlerini ekler (aynı an iki kez yazılmaz) ve buluttan [syncedUntil]'e kadar alındığını kaydeder. */
    @Synchronized
    fun addCounter(deviceId: String, readings: List<CounterReading>, syncedUntil: Long) {
        var added = 0
        writableDatabase.apply {
            beginTransaction()
            try {
                for (r in readings) {
                    val row = insertWithOnConflict("counter", null, ContentValues().apply {
                        put("ts", r.time); put("device_id", deviceId); put("kwh", r.kwh)
                    }, SQLiteDatabase.CONFLICT_IGNORE)
                    if (row != -1L) added++
                }
                insertWithOnConflict("counter_sync", null, ContentValues().apply {
                    put("device_id", deviceId); put("until", syncedUntil)
                }, SQLiteDatabase.CONFLICT_REPLACE)
                setTransactionSuccessful()
            } finally {
                endTransaction()
            }
        }
        if (added > 0) _version.value++
    }

    /** Sayaç kayıtları buluttan en son nereye kadar alındı; hiç alınmadıysa null. */
    fun counterSyncedUntil(deviceId: String): Long? = readableDatabase.rawQuery(
        "SELECT until FROM counter_sync WHERE device_id=?", arrayOf(deviceId),
    ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }

    /** Sayaçla hesabın başladığı an; cihazın sayaç kaydı yoksa null (enerji watt ölçümlerinden hesaplanır). */
    fun counterEra(deviceId: String): Long? = readableDatabase.rawQuery(
        "SELECT MIN(ts) FROM counter WHERE device_id=?", arrayOf(deviceId),
    ).use { c -> if (c.moveToFirst() && !c.isNull(0)) EnergyCounter.eraStart(c.getLong(0)) else null }

    /**
     * [from, to) aralığının sayaç kayıtları + aralıktan önceki son kayıt: ilk kaydın dilimi önceki kayıtta başlar,
     * böylece aynı dilim ayrı gün raporlarında ve birleşik raporda aynı hesaplanır (inceleme 13 Ara, bulgu 6).
     */
    private fun counterReadings(deviceId: String, from: Long, to: Long): List<CounterReading> {
        val db = readableDatabase
        val prev = db.rawQuery(
            "SELECT ts, kwh FROM counter WHERE device_id=? AND ts<? ORDER BY ts DESC LIMIT 1",
            arrayOf(deviceId, from.toString()),
        ).use { c -> if (c.moveToFirst()) CounterReading(c.getLong(0), c.getDouble(1)) else null }
        val inRange = db.rawQuery(
            "SELECT ts, kwh FROM counter WHERE device_id=? AND ts>=? AND ts<? ORDER BY ts",
            arrayOf(deviceId, from.toString(), to.toString()),
        ).use { c -> buildList { while (c.moveToNext()) add(CounterReading(c.getLong(0), c.getDouble(1))) } }
        return listOfNotNull(prev) + inRange
    }

    /**
     * Enerji hesabının girdisi. Sayacı olan cihazda sayaç dönemi sayaçtan (eşdeğer güç dilimleri), öncesi watt
     * ölçümlerinden gelir; sayacı olmayan cihazda yalnız watt ölçümleri.
     */
    private fun energySamples(deviceId: String, from: Long, to: Long, era: Long? = counterEra(deviceId)): List<PowerSample> {
        if (era == null) return powerSamples(deviceId, from, to)
        val power = if (from < era) powerSamples(deviceId, from, minOf(to, era)) + PowerSample(era, 0.0) else emptyList()
        if (to <= era) return power
        // Aralığın sonundan sonraki bildirim de aralığın son dakikalarını kapsayabilir.
        val counter = EnergyCounter.samples(counterReadings(deviceId, maxOf(from, era), to + EnergyCounter.WINDOW_MS))
        return (power + counter).sortedBy { it.time }
    }

    fun kwh(deviceId: String, from: Long, to: Long): Double = EnergyMath.kwh(energySamples(deviceId, from, to), from, to)

    /**
     * [anchor] anını içeren gün/ay/yıl için dilim dilim tüketim raporu. Sayaçlı cihazda kWh ve maliyet sayaçtan,
     * en yüksek güç gerçek watt ölçümlerinden; sayaç dönemi boyunca cihaz kesintisiz ölçtüğü için tamamı kapsanmış sayılır.
     */
    fun summary(
        deviceId: String, period: EnergyPeriod, anchor: Long, now: Long = System.currentTimeMillis(), tariff: Tariff? = null,
    ): EnergySummary {
        val (from, to) = EnergyReport.range(period, anchor)
        return mergedSummary(deviceId, from, to, now, tariff) { samples, t -> EnergyReport.summarize(period, anchor, samples, now, tariff = t) }
    }

    /** Özel aralığın raporu (dışa aktarma), [summary] ile aynı sayaç/ölçüm birleştirmesiyle. */
    fun summaryRange(deviceId: String, from: Long, to: Long, now: Long = System.currentTimeMillis(), tariff: Tariff? = null): EnergySummary =
        mergedSummary(deviceId, from, to, now, tariff) { samples, t -> EnergyReport.summarizeRange(from, to, samples, now, tariff = t) }

    private fun mergedSummary(
        deviceId: String, from: Long, to: Long, now: Long, tariff: Tariff?, make: (List<PowerSample>, Tariff?) -> EnergySummary,
    ): EnergySummary {
        val era = counterEra(deviceId)
        val energy = make(energySamples(deviceId, from, minOf(to, now), era), tariff)
        if (era == null) return energy
        val watts = powerSamples(deviceId, from, minOf(to, now))
        val measured = make(watts, null)
        // Sayaçla doğrulanmış süre: sayaç dönemi başından son eşitlemeye kadar (sonrası henüz eksik veri).
        val verified = minOf(now, counterSyncedUntil(deviceId) ?: now)
        return energy.copy(buckets = energy.buckets.mapIndexed { i, b ->
            if (b.end <= era) return@mapIndexed b
            val peak = measured.buckets[i]
            // Geçişten önce yalnız gerçekten ölçülen süre, sonra yalnız sayaçla doğrulanan süre (bulgu 7: 90 dk/60 dk olmasın).
            val counted = (minOf(b.end, verified) - maxOf(b.start, era)).coerceAtLeast(0)
            val before = if (b.start < era) EnergyReport.coveredMs(watts, b.start, minOf(b.end, era, now)) else 0L
            val covered = (counted + before).coerceAtMost((minOf(b.end, now) - b.start).coerceAtLeast(0))
            b.copy(
                coveredMs = covered,
                avgWatts = if (covered > 0) b.kwh * 1000 * 3_600_000.0 / covered else null,
                peakWatts = peak.peakWatts, peakAt = peak.peakAt,
            )
        })
    }

    /** [from, to) aralığının tahmini maliyeti. */
    fun cost(deviceId: String, from: Long, to: Long, tariff: Tariff): Double =
        if (!tariff.hasPrice) 0.0 else tariff.cost(energySamples(deviceId, from, to), from, to)

    /** En eski ölçümün zamanı (raporda geriye gitme sınırı); kayıt yoksa null. */
    fun firstPowerTime(deviceId: String): Long? {
        val power = readableDatabase.rawQuery(
            "SELECT MIN(ts) FROM power WHERE device_id=?", arrayOf(deviceId),
        ).use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null }
        return listOfNotNull(power, counterEra(deviceId)).minOrNull()
    }

    fun usage(deviceId: String, channel: Int, from: Long, to: Long): Usage {
        val args = arrayOf(deviceId, channel.toString(), from.toString())
        val initial = readableDatabase.rawQuery(
            "SELECT is_on FROM state WHERE device_id=? AND channel=? AND ts<? ORDER BY ts DESC LIMIT 1", args,
        ).use { c -> if (c.moveToFirst()) c.getInt(0) == 1 else null }
        val samples = readableDatabase.rawQuery(
            "SELECT ts, is_on FROM state WHERE device_id=? AND channel=? AND ts>=? AND ts<? ORDER BY ts",
            args + to.toString(),
        ).use { c -> buildList { while (c.moveToNext()) add(StateSample(c.getLong(0), c.getInt(1) == 1)) } }
        return UsageMath.usage(initial, samples, from, to)
    }

    /** Son [days] günün saatlik dilimleri (bekleme tüketimi için). */
    fun hourly(deviceId: String, now: Long = System.currentTimeMillis(), days: Int = 7): List<com.macerce.switchguard.core.EnergyBucket> =
        (1..days).flatMap { d -> summary(deviceId, EnergyPeriod.DAY, com.macerce.switchguard.core.EnergyWatch.dayStart(now, -d), now).buckets }

    fun standby(deviceId: String, now: Long = System.currentTimeMillis()) = com.macerce.switchguard.core.Standby.baseline(hourly(deviceId, now))

    /**
     * Aralıktaki güç ölçümü sayısı: izlemenin o gün ne kadar açık olduğunun ölçüsü (bkz. EnergyWatch.MIN_SAMPLES).
     * Aralığın tamamı cihaz sayacıyla kapsanıyorsa veri eksiksizdir: sınır yok sayılır.
     */
    fun sampleCount(deviceId: String, from: Long, to: Long): Int =
        if (counterEra(deviceId)?.let { it <= from } == true) Int.MAX_VALUE else readableDatabase.rawQuery(
        "SELECT COUNT(*) FROM power WHERE device_id=? AND ts>=? AND ts<?", arrayOf(deviceId, from.toString(), to.toString()),
    ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    /** Kayıt var mı (hiç ölçüm yoksa "veri yok" gösterilir). */
    fun hasPowerData(deviceId: String): Boolean = readableDatabase.rawQuery(
        "SELECT 1 FROM power WHERE device_id=? UNION ALL SELECT 1 FROM counter WHERE device_id=? LIMIT 1", arrayOf(deviceId, deviceId),
    ).use { it.moveToFirst() }

    fun prune(now: Long = System.currentTimeMillis()) {
        val cutoff = (now - KEEP_DAYS * 86_400_000L).toString()
        writableDatabase.apply {
            delete("power", "ts<?", arrayOf(cutoff))
            delete("state", "ts<?", arrayOf(cutoff))
            delete("sensor", "ts<?", arrayOf(cutoff))
            delete("counter", "ts<?", arrayOf(cutoff))
        }
    }

    fun clear() {
        writableDatabase.apply { delete("power", null, null); delete("state", null, null); delete("sensor", null, null); delete("counter", null, null); delete("counter_sync", null, null) }
        lastPower.clear()
        lastSensor.clear()
        _version.value++
    }

    companion object {
        const val POWER_EVERY_MS = 60_000L
        const val KEEP_DAYS = 400

        @Volatile private var instance: MetricsLog? = null
        fun get(context: Context): MetricsLog =
            instance ?: synchronized(this) { instance ?: MetricsLog(context).also { instance = it } }
    }
}
