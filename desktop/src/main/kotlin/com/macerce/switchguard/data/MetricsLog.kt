package com.macerce.switchguard.data

import com.macerce.switchguard.core.CounterReading
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.EnergyCounter
import com.macerce.switchguard.core.EnergyBucket
import com.macerce.switchguard.core.EnergyMath
import com.macerce.switchguard.core.EnergyPeriod
import com.macerce.switchguard.core.EnergyReport
import com.macerce.switchguard.core.EnergySummary
import com.macerce.switchguard.core.EnergyWatch
import com.macerce.switchguard.core.Standby
import com.macerce.switchguard.core.Tariff
import com.macerce.switchguard.core.PowerSample
import com.macerce.switchguard.core.SensorHistory
import com.macerce.switchguard.core.SensorKind
import com.macerce.switchguard.core.SensorRange
import com.macerce.switchguard.core.SensorSample
import com.macerce.switchguard.core.SensorStats
import com.macerce.switchguard.core.StateSample
import com.macerce.switchguard.core.Usage
import com.macerce.switchguard.core.UsageMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager

/**
 * Güç ölçümleri ve kanal durum geçişleri (SQLite, [file]). Enerji (kWh) ve günlük özet bundan hesaplanır.
 * Yalnızca izleme açıkken kayıt yapılır; [KEEP_DAYS] günden eski kayıtlar silinir.
 * Şema telefondakiyle (sürüm 1) aynıdır. Dosya başına tek bağlantı açılır; yöntemler birbirini bekletir.
 * Kullanım bitince [close] çağrılır.
 */
class MetricsLog(file: Path) : AutoCloseable {

    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    /** cihaz → son yazılan ölçüm; gereksiz satır yazmamak için. */
    private val lastPower = mutableMapOf<String, PowerSample>()
    /** "cihaz/sensör" → son yazılan sensör ölçümü. */
    private val lastSensor = mutableMapOf<String, SensorSample>()

    private val db: Connection = open(file)

    /**
     * Yeni durumları kaydeder: değişen kanallar ve güç ölçümleri.
     * Güç, değer belirgin değiştiğinde ya da en geç [POWER_EVERY_MS]'de bir yazılır.
     */
    @Synchronized
    fun record(previous: Map<String, DeviceSnapshot>, current: List<DeviceSnapshot>, now: Long = System.currentTimeMillis()) {
        var changed = false
        db.autoCommit = false
        try {
            db.prepareStatement("INSERT INTO state(ts, device_id, channel, is_on) VALUES (?, ?, ?, ?)").use { state ->
                db.prepareStatement("INSERT INTO power(ts, device_id, watts) VALUES (?, ?, ?)").use { power ->
                    for (d in current) {
                        val before = previous[d.id]
                        for ((ch, on) in d.switches) {
                            if (before?.switches?.get(ch) == on) continue
                            state.setLong(1, now); state.setString(2, d.id); state.setInt(3, ch); state.setInt(4, if (on) 1 else 0)
                            state.executeUpdate()
                            changed = true
                        }
                        // Çevrimdışı cihazın son değeri bayattır; 0 W yazılır ki enerji birikmesin.
                        val watts = if (d.online) d.power else if (d.hasEnergy) 0.0 else null
                        if (watts != null && shouldWritePower(d.id, watts, now)) {
                            power.setLong(1, now); power.setString(2, d.id); power.setDouble(3, watts)
                            power.executeUpdate()
                            lastPower[d.id] = PowerSample(now, watts)
                            changed = true
                        }
                    }
                }
            }
            // Sensör değerleri (telefon 2.30.6): yalnız çevrimiçiyken (eski değer yeniden yazılmasın).
            db.prepareStatement("INSERT INTO sensor(ts, device_id, kind, value) VALUES (?, ?, ?, ?)").use { sensor ->
                for (d in current) {
                    if (!d.online) continue
                    for ((kind, value) in d.sensors) {
                        if (!SensorHistory.recordable(kind)) continue
                        val key = "${d.id}/${kind.name}"
                        if (!SensorHistory.shouldWrite(kind, lastSensor[key], value, now)) continue
                        sensor.setLong(1, now); sensor.setString(2, d.id); sensor.setString(3, kind.name); sensor.setDouble(4, value)
                        sensor.executeUpdate()
                        lastSensor[key] = SensorSample(now, value)
                        changed = true
                    }
                }
            }
            db.commit()
        } catch (e: Throwable) {
            runCatching { db.rollback() }
            throw e
        } finally {
            db.autoCommit = true
        }
        if (changed) _version.value++
    }

    private fun shouldWritePower(id: String, watts: Double, now: Long): Boolean {
        val last = lastPower[id] ?: return true
        if (now - last.time >= POWER_EVERY_MS) return true
        val diff = kotlin.math.abs(watts - last.watts)
        return now - last.time >= 5_000 && diff >= maxOf(5.0, last.watts * 0.05)
    }

    @Synchronized
    fun powerSamples(deviceId: String, from: Long, to: Long): List<PowerSample> {
        // Aralıktan hemen önceki ölçüm de gerekir: başlangıçtaki güç onunla bilinir.
        val before = db.prepareStatement("SELECT ts, watts FROM power WHERE device_id=? AND ts<? ORDER BY ts DESC LIMIT 1").use { ps ->
            ps.setString(1, deviceId); ps.setLong(2, from)
            ps.executeQuery().use { rs -> if (rs.next()) PowerSample(rs.getLong(1), rs.getDouble(2)) else null }
        }
        val list = db.prepareStatement("SELECT ts, watts FROM power WHERE device_id=? AND ts>=? AND ts<? ORDER BY ts").use { ps ->
            ps.setString(1, deviceId); ps.setLong(2, from); ps.setLong(3, to)
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(PowerSample(rs.getLong(1), rs.getDouble(2))) } }
        }
        return listOfNotNull(before) + list
    }

    @Synchronized
    fun sensorSamples(deviceId: String, kind: SensorKind, from: Long, to: Long): List<SensorSample> =
        db.prepareStatement("SELECT ts, value FROM sensor WHERE device_id=? AND kind=? AND ts>=? AND ts<? ORDER BY ts").use { ps ->
            ps.setString(1, deviceId); ps.setString(2, kind.name); ps.setLong(3, from); ps.setLong(4, to)
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(SensorSample(rs.getLong(1), rs.getDouble(2))) } }
        }

    /** Son [range] için sensör özeti; kayıt yoksa null. */
    fun sensorStats(deviceId: String, kind: SensorKind, range: SensorRange, now: Long = System.currentTimeMillis()): SensorStats? {
        val from = now - range.ms
        return SensorHistory.stats(sensorSamples(deviceId, kind, from, now + 1), from, now + 1, range.buckets)
    }

    // ------------------------------------------------------------ cihaz sayacı (telefon 2.59.0)

    /** Sayaç bildirimlerini ekler (aynı an iki kez yazılmaz) ve buluttan [syncedUntil]'e kadar alındığını kaydeder. */
    @Synchronized
    fun addCounter(deviceId: String, readings: List<CounterReading>, syncedUntil: Long) {
        var added = 0
        val auto = db.autoCommit
        db.autoCommit = false
        try {
            db.prepareStatement("INSERT OR IGNORE INTO counter(ts, device_id, kwh) VALUES(?,?,?)").use { ps ->
                for (r in readings) {
                    ps.setLong(1, r.time); ps.setString(2, deviceId); ps.setDouble(3, r.kwh)
                    added += ps.executeUpdate()
                }
            }
            db.prepareStatement("INSERT OR REPLACE INTO counter_sync(device_id, until) VALUES(?,?)").use { ps ->
                ps.setString(1, deviceId); ps.setLong(2, syncedUntil)
                ps.executeUpdate()
            }
            db.commit()
        } catch (e: Throwable) {
            db.rollback()
            throw e
        } finally {
            db.autoCommit = auto
        }
        if (added > 0) _version.value++
    }

    /** Sayaç kayıtları buluttan en son nereye kadar alındı; hiç alınmadıysa null. */
    @Synchronized
    fun counterSyncedUntil(deviceId: String): Long? =
        db.prepareStatement("SELECT until FROM counter_sync WHERE device_id=?").use { ps ->
            ps.setString(1, deviceId)
            ps.executeQuery().use { rs -> if (rs.next()) rs.getLong(1) else null }
        }

    /** Sayaçla hesabın başladığı an; cihazın sayaç kaydı yoksa null (enerji watt ölçümlerinden hesaplanır). */
    @Synchronized
    fun counterEra(deviceId: String): Long? =
        db.prepareStatement("SELECT MIN(ts) FROM counter WHERE device_id=?").use { ps ->
            ps.setString(1, deviceId)
            ps.executeQuery().use { rs -> if (rs.next()) rs.getLong(1).takeUnless { rs.wasNull() }?.let(EnergyCounter::eraStart) else null }
        }

    /**
     * [from, to) aralığının sayaç kayıtları + aralıktan önceki son kayıt: ilk kaydın dilimi önceki kayıtta başlar,
     * böylece aynı dilim ayrı gün raporlarında ve birleşik raporda aynı hesaplanır.
     */
    @Synchronized
    private fun counterReadings(deviceId: String, from: Long, to: Long): List<CounterReading> {
        val prev = db.prepareStatement("SELECT ts, kwh FROM counter WHERE device_id=? AND ts<? ORDER BY ts DESC LIMIT 1").use { ps ->
            ps.setString(1, deviceId); ps.setLong(2, from)
            ps.executeQuery().use { rs -> if (rs.next()) CounterReading(rs.getLong(1), rs.getDouble(2)) else null }
        }
        val inRange = db.prepareStatement("SELECT ts, kwh FROM counter WHERE device_id=? AND ts>=? AND ts<? ORDER BY ts").use { ps ->
            ps.setString(1, deviceId); ps.setLong(2, from); ps.setLong(3, to)
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(CounterReading(rs.getLong(1), rs.getDouble(2))) } }
        }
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
    @Synchronized
    fun firstPowerTime(deviceId: String): Long? {
        val power = db.prepareStatement("SELECT MIN(ts) FROM power WHERE device_id=?").use { ps ->
            ps.setString(1, deviceId)
            ps.executeQuery().use { rs -> if (rs.next()) rs.getLong(1).takeUnless { rs.wasNull() } else null }
        }
        return listOfNotNull(power, counterEra(deviceId)).minOrNull()
    }

    /** Son [days] günün saatlik dilimleri (bekleme tüketimi için). */
    fun hourly(deviceId: String, now: Long = System.currentTimeMillis(), days: Int = 7): List<EnergyBucket> =
        (1..days).flatMap { d -> summary(deviceId, EnergyPeriod.DAY, EnergyWatch.dayStart(now, -d), now).buckets }

    fun standby(deviceId: String, now: Long = System.currentTimeMillis()) = Standby.baseline(hourly(deviceId, now))

    /**
     * Aralıktaki güç ölçümü sayısı: izlemenin o gün ne kadar açık olduğunun ölçüsü (bkz. EnergyWatch.MIN_SAMPLES).
     * Aralığın tamamı cihaz sayacıyla kapsanıyorsa veri eksiksizdir: sınır yok sayılır.
     */
    @Synchronized
    fun sampleCount(deviceId: String, from: Long, to: Long): Int =
        if (counterEra(deviceId)?.let { it <= from } == true) Int.MAX_VALUE else db.prepareStatement("SELECT COUNT(*) FROM power WHERE device_id=? AND ts>=? AND ts<?").use { ps ->
            ps.setString(1, deviceId); ps.setLong(2, from); ps.setLong(3, to)
            ps.executeQuery().use { if (it.next()) it.getInt(1) else 0 }
        }

    @Synchronized
    fun usage(deviceId: String, channel: Int, from: Long, to: Long): Usage {
        val initial = db.prepareStatement("SELECT is_on FROM state WHERE device_id=? AND channel=? AND ts<? ORDER BY ts DESC LIMIT 1").use { ps ->
            ps.setString(1, deviceId); ps.setInt(2, channel); ps.setLong(3, from)
            ps.executeQuery().use { rs -> if (rs.next()) rs.getInt(1) == 1 else null }
        }
        val samples = db.prepareStatement("SELECT ts, is_on FROM state WHERE device_id=? AND channel=? AND ts>=? AND ts<? ORDER BY ts").use { ps ->
            ps.setString(1, deviceId); ps.setInt(2, channel); ps.setLong(3, from); ps.setLong(4, to)
            ps.executeQuery().use { rs -> buildList { while (rs.next()) add(StateSample(rs.getLong(1), rs.getInt(2) == 1)) } }
        }
        return UsageMath.usage(initial, samples, from, to)
    }

    /** Kayıt var mı (hiç ölçüm yoksa "veri yok" gösterilir). */
    @Synchronized
    fun hasPowerData(deviceId: String): Boolean =
        db.prepareStatement("SELECT 1 FROM power WHERE device_id=? UNION ALL SELECT 1 FROM counter WHERE device_id=? LIMIT 1").use { ps ->
            ps.setString(1, deviceId); ps.setString(2, deviceId)
            ps.executeQuery().use { it.next() }
        }

    @Synchronized
    fun prune(now: Long = System.currentTimeMillis()) {
        val cutoff = now - KEEP_DAYS * 86_400_000L
        for (table in listOf("power", "state", "sensor", "counter")) {
            db.prepareStatement("DELETE FROM $table WHERE ts<?").use { ps ->
                ps.setLong(1, cutoff)
                ps.executeUpdate()
            }
        }
    }

    @Synchronized
    fun clear() {
        db.createStatement().use { st -> st.executeUpdate("DELETE FROM power"); st.executeUpdate("DELETE FROM state"); st.executeUpdate("DELETE FROM sensor"); st.executeUpdate("DELETE FROM counter"); st.executeUpdate("DELETE FROM counter_sync") }
        lastPower.clear()
        lastSensor.clear()
        _version.value++
    }

    /** Bağlantıyı kapatır (Windows açık dosyayı silemez/taşıyamaz); sonrasında başka yöntem çağrılmaz. */
    @Synchronized
    override fun close() = db.close()

    companion object {
        const val POWER_EVERY_MS = 60_000L
        const val KEEP_DAYS = 400
        /** 3 = cihaz sayacı tabloları (telefon metrics.db sürüm 3 ile aynı). */
        private const val SCHEMA_VERSION = 3

        private fun open(file: Path): Connection {
            val abs = file.toAbsolutePath()
            Files.createDirectories(abs.parent)
            val db = DriverManager.getConnection("jdbc:sqlite:$abs")
            try {
                db.createStatement().use { st ->
                    st.execute("PRAGMA journal_mode=WAL")
                    st.executeUpdate("CREATE TABLE IF NOT EXISTS power(ts INTEGER NOT NULL, device_id TEXT NOT NULL, watts REAL NOT NULL)")
                    st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_power ON power(device_id, ts)")
                    st.executeUpdate("CREATE TABLE IF NOT EXISTS state(ts INTEGER NOT NULL, device_id TEXT NOT NULL, channel INTEGER NOT NULL, is_on INTEGER NOT NULL)")
                    st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_state ON state(device_id, channel, ts)")
                    st.executeUpdate("CREATE TABLE IF NOT EXISTS sensor(ts INTEGER NOT NULL, device_id TEXT NOT NULL, kind TEXT NOT NULL, value REAL NOT NULL)")
                    st.executeUpdate("CREATE INDEX IF NOT EXISTS idx_sensor ON sensor(device_id, kind, ts)")
                    st.executeUpdate("CREATE TABLE IF NOT EXISTS counter(ts INTEGER NOT NULL, device_id TEXT NOT NULL, kwh REAL NOT NULL, PRIMARY KEY(device_id, ts))")
                    st.executeUpdate("CREATE TABLE IF NOT EXISTS counter_sync(device_id TEXT PRIMARY KEY, until INTEGER NOT NULL)")
                    if (st.executeQuery("PRAGMA user_version").use { it.next() && it.getInt(1) < SCHEMA_VERSION }) st.execute("PRAGMA user_version=$SCHEMA_VERSION")
                }
            } catch (e: Throwable) {
                db.close()
                throw e
            }
            return db
        }
    }
}
