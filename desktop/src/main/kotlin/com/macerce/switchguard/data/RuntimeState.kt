package com.macerce.switchguard.data

import com.macerce.switchguard.desktop.Log
import org.json.JSONObject
import java.io.IOException
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/**
 * İzleme motorunun yeniden başlatmalarda korunması gereken iç durumu: telefondaki `data/RuntimeState`'in karşılığı
 * (aynı alan adları). [Store]'dan ayrı dosyada ([file], `runtime.json`) tutulur: Store'a her yazma arayüzü yeniden
 * çizer, bu bilgiler ise sık değişir ve arayüzü ilgilendirmez. Değeri değişmeyen yazmalar diske gitmez.
 *
 * Masaüstü farkları: telefondaki `savedAlarmVolume` (sistem alarm sesi) ve `stoppedWarnedAt` (servis bekçisi) yok;
 * günlük özetin zamanlaması ([summarySentFor], [summaryKey]) burada (telefonda AlarmManager).
 * Dosya okunamaz ya da bozuksa boş başlanır: bu bilgiler kaybolsa da en kötü ihtimalle bir bekleme baştan başlar.
 */
class RuntimeState(private val file: Path) {
    private val lock = Any()
    private val root: JSONObject = load()

    private fun load(): JSONObject = try {
        JSONObject(String(Files.readAllBytes(file), UTF_8))
    } catch (_: NoSuchFileException) {
        JSONObject()
    } catch (e: Exception) {
        Log.w(TAG, "could not read $file ($e); starting empty")
        JSONObject()
    }

    private fun persist() {
        val tmp = file.resolveSibling("${file.fileName}.tmp")
        try {
            Files.createDirectories(file.toAbsolutePath().parent)
            Files.write(tmp, root.toString().toByteArray(UTF_8))
            try {
                Files.move(tmp, file, ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp, file, REPLACE_EXISTING)
            }
        } catch (e: IOException) {
            Log.w(TAG, "could not write $file: $e")
            runCatching { Files.deleteIfExists(tmp) }
        }
    }

    /** [value] null ise anahtar silinir. Değer aynıysa diske yazılmaz. */
    private fun set(key: String, value: Any?) = synchronized(lock) {
        val old = if (root.has(key)) root.get(key) else null
        // Metin olarak karşılaştır: dosyadan okunan küçük sayı Integer, yazılan Long olabilir.
        if (old?.toString() == value?.toString()) return@synchronized
        if (value == null) root.remove(key) else root.put(key, value)
        persist()
    }

    private fun str(key: String): String? = synchronized(lock) { if (root.has(key)) root.optString(key) else null }
    private fun long(key: String): Long = synchronized(lock) { root.optLong(key, 0) }

    /** Süresi dolmamış "kopma" beklemeleri ([com.macerce.switchguard.core.OfflineGrace.toJson]). */
    var grace: String?
        get() = str("grace")
        set(v) = set("grace", v)

    /** Otomasyon motorunun durumu ([com.macerce.switchguard.core.AutomationEngine.saveState]). */
    var automationState: String?
        get() = str("automation")
        set(v) = set("automation", v)

    /** Hatırlatma bekleyen alarmlar ([com.macerce.switchguard.core.AlarmReminders.toJson]). */
    var reminders: String?
        get() = str("reminders")
        set(v) = set("reminders", v)

    /** Motorun son "canlıyım" işareti (duvar saati, ms); kesinti tespiti için. */
    var lastAliveAt: Long
        get() = long("aliveAt")
        set(v) = set("aliveAt", v)

    /** İzleme kullanıcı tarafından kapatıldı (beklenmedik kapanma değil). */
    var cleanStop: Boolean
        get() = synchronized(lock) { root.optBoolean("cleanStop", true) }
        set(v) = set("cleanStop", v)

    /** Çalan alarmın ilk olayının zamanı (tepki süresi için); 0 = alarm yok. */
    var alarmStartedAt: Long
        get() = long("alarmStartedAt")
        set(v) = set("alarmStartedAt", v)

    /** Çalan alarm yalnızca sessiz test alarmından oluşuyor: ses yok (gerçek bir olay gelince kalkar). */
    var silentAlarm: Boolean
        get() = synchronized(lock) { root.optBoolean("silentAlarm", false) }
        set(v) = set("silentAlarm", v)

    /** Çalan alarmdaki ilk gerçek (test olmayan) olayın zamanı; ikinci kişiye haber verme buna göre. 0 = yok. */
    var realAlarmAt: Long
        get() = long("realAlarmAt")
        set(v) = set("realAlarmAt", v)

    /** Haber verilen alarmın [realAlarmAt] değeri: aynı alarm için ikinci kez gönderilmez. */
    var escalatedFor: Long
        get() = long("escalatedFor")
        set(v) = set("escalatedFor", v)

    /** Masaüstü: gönderilen son günlük özetin zamanı (bkz. `MonitorEngine.checkSummary`). */
    var summarySentFor: Long
        get() = long("summarySentFor")
        set(v) = set("summarySentFor", v)

    /** Tuya güç yakın izlemesinin bu ayki istek sayacı ("yyyyMM:sayı"; bkz. TuyaPowerWatch). */
    /** eWeLink sayaç okumaları (bkz. EwelinkCounter.toJson; telefon 2.77). */
    var ewelinkCounterMarks: String?
        get() = str("ewelinkCounterMarks")
        set(v) = set("ewelinkCounterMarks", v)

    /** SPM günlük geçmiş eşitlemesi: sayaç kimliği → {sync, days} (bkz. SpmHistory; telefon 2.78). */
    var spmHistory: String?
        get() = str("spmHistory")
        set(v) = set("spmHistory", v)

    var tuyaPowerBudget: String?
        get() = str("tuyaPowerBudget")
        set(v) = set("tuyaPowerBudget", v)

    /** Masaüstü: özet ayarının son görülen hali ("off" / "on/<dakika>"); değişince o anki özet atlanır. */
    var summaryKey: String?
        get() = str("summaryKey")
        set(v) = set("summaryKey", v)

    private fun bool(key: String, def: Boolean = false): Boolean = synchronized(lock) { root.optBoolean(key, def) }

    /** Elektrik kesintisi algılamanın durumu ([com.macerce.switchguard.core.OutageWatch.toJson]). */
    var outage: String?
        get() = str("outage")
        set(v) = set("outage", v)

    /** Bu kurulumun kısa kimliği: aynı botu kullanan cihazlar "Gördüm" düğmesinin kime ait olduğunu bilsin. Yedeğe girmez. */
    val installTag: String
        get() = str("installTag") ?: java.util.UUID.randomUUID().toString().take(8).also { set("installTag", it) }

    /** Telegram: onaylanan son güncelleme (getUpdates offset) ve işlenen en büyük güncelleme numarası. */
    var tgOffset: Long
        get() = long("tgOffset")
        set(v) = set("tgOffset", v)

    /** Cihazın çevrimdışı olduğu an (cihaz kimliği → zaman); geri gelince silinir. Cihazlar ekranındaki uyarı için. */
    var offlineSince: Map<String, Long>
        get() = runCatching {
            val o = JSONObject(str("offlineSince") ?: return emptyMap())
            o.keys().asSequence().associateWith { o.getLong(it) }
        }.getOrDefault(emptyMap())
        set(v) = set("offlineSince", JSONObject(v).toString())

    /** [deviceId] çevrimdışı oldu ([at]) ya da geri geldi ([at] null). */
    fun markOffline(deviceId: String, at: Long?) {
        val cur = offlineSince
        val next = if (at == null) cur - deviceId else if (deviceId in cur) cur else cur + (deviceId to at)
        if (next != cur) offlineSince = next
    }

    /** Kuralların beklemeli ek eylemleri (vakti gelince çalıştırılır; uygulama yeniden açılsa da kaybolmaz). */
    var actionSteps: List<com.macerce.switchguard.core.ActionSteps.Due>
        get() = com.macerce.switchguard.core.ActionSteps.fromJson(str("actionSteps"))
        set(v) = set("actionSteps", com.macerce.switchguard.core.ActionSteps.toJson(v))
    /**
     * Kuralların süren çalışmaları (beklemedeki adımlar, "şu olana kadar bekle", sıradakiler). İlk okunuşta 0.18 ve
     * öncesinin [actionSteps] kaydı bu biçime çevrilir.
     */
    var scriptRuns: List<com.macerce.switchguard.core.ScriptRunner.Run>
        get() {
            val raw = str("scriptRuns")
            if (raw != null) return com.macerce.switchguard.core.ScriptRunner.fromJson(raw)
            return com.macerce.switchguard.core.ScriptRunner.fromLegacy(actionSteps)
        }
        set(v) = synchronized(lock) {
            root.remove("actionSteps")
            set("scriptRuns", com.macerce.switchguard.core.ScriptRunner.toJson(v))
        }
    /** Kural kimliği → o kuralın "durumu hatırla" eylemiyle kaydettiği kanal durumları ("geri getir" bunlara döner). */
    var savedStates: Map<String, List<com.macerce.switchguard.core.SceneAction>>
        get() = runCatching {
            val o = JSONObject(str("savedStates") ?: "{}")
            o.keys().asSequence().associateWith { com.macerce.switchguard.core.StateSnapshot.fromJson(o.getString(it)) }
        }.getOrDefault(emptyMap())
        set(v) = set("savedStates", JSONObject().apply { v.forEach { (k, list) -> put(k, com.macerce.switchguard.core.StateSnapshot.toJson(list)) } }.toString())
    var tgHandled: Long
        get() = long("tgHandled")
        set(v) = set("tgHandled", v)

    /** Bekçi (gönderen): sabitlenen mesajın sohbeti ve numarası; 0 = henüz yok. */
    var beatChat: Long
        get() = long("beatChat")
        set(v) = set("beatChat", v)
    var beatMessage: Long
        get() = long("beatMessage")
        set(v) = set("beatMessage", v)
    /** Bekçi (denetleyen): diğer cihazın son sinyali ve sessizlik alarmı verildi mi. */
    var watchLastBeat: Long
        get() = long("watchBeat")
        set(v) = set("watchBeat", v)
    var watchAlarmed: Boolean
        get() = bool("watchAlarmed")
        set(v) = set("watchAlarmed", v)

    /** Tüketim: anormallik denetiminin yapıldığı gün (gün başlangıcı, ms) ve bütçe uyarısı verilen ay ("2026-10"). */
    var energyCheckedDay: Long
        get() = long("energyDay")
        set(v) = set("energyDay", v)
    var budgetWarnedMonth: String
        get() = str("budgetMonth") ?: ""
        set(v) = set("budgetMonth", v)

    /** Masaüstü: AC gücünün kesildiği an (dizüstü şarjdan kesinti algılama); 0 = prizde. */
    var chargerLostAt: Long
        get() = long("chargerLost")
        set(v) = set("chargerLost", v)
    /** Saatli sohbet şablonlarının son çalıştığı an (şablon kimliği → zaman). */
    var templateRuns: Map<String, Long>
        get() = runCatching { JSONObject(str("templateRuns") ?: "{}").let { o -> o.keys().asSequence().associateWith { o.getLong(it) } } }.getOrDefault(emptyMap())
        set(v) = set("templateRuns", JSONObject(v).toString())
    /** Son okunan dış sıcaklık (°C): düzenleyicide "şu an 12 °C" için. */
    var outdoorTemp: Double?
        get() = str("outdoorTemp")?.toDoubleOrNull()
        set(v) = set("outdoorTemp", v?.toString())

    /** Kademeli haber: çalan alarm için haber verilen ve vazgeçilen (kalıcı hata) sohbetler. */
    var escalatedChats: Set<Long>
        get() = (str("escalatedChats") ?: "").split(',').mapNotNull { it.toLongOrNull() }.toSet()
        set(v) = set("escalatedChats", v.joinToString(","))
    /** Tatil modunun bittiği bildirilen tatil (bitiş anı). */
    var vacationEndNotified: Long
        get() = long("vacationEnd")
        set(v) = set("vacationEnd", v)

    /** Masaüstü: gönderilen son haftalık raporun zamanı (telefonda AlarmManager). */
    var weeklySentFor: Long
        get() = long("weeklySentFor")
        set(v) = set("weeklySentFor", v)

    /** Kullanıcı izlemeyi kapatınca bekleyen işler de iptal olur. */
    fun clearEngine() = synchronized(lock) {
        val had = listOf("grace", "automation", "reminders", "outage").filter { root.has(it) }
        if (had.isEmpty()) return@synchronized
        had.forEach { root.remove(it) }
        persist()
    }

    private companion object {
        const val TAG = "RuntimeState"
    }
}
