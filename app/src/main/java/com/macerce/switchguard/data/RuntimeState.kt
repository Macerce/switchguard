package com.macerce.switchguard.data

import android.content.Context
import android.content.SharedPreferences

/**
 * İzleme servisinin yeniden başlatmalarda korunması gereken iç durumu. [Store]'dan ayrı dosyada tutulur:
 * Store'a her yazma arayüzü yeniden çizer, bu bilgiler ise sık değişir ve arayüzü ilgilendirmez.
 * Değeri değişmeyen yazmalar diske gitmez (SharedPreferences fark yoksa yazmaz).
 */
class RuntimeState private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("switchguard_runtime", Context.MODE_PRIVATE)

    private fun put(block: SharedPreferences.Editor.() -> Unit) = prefs.edit().apply(block).apply()

    /** Süresi dolmamış "kopma" beklemeleri ([com.macerce.switchguard.core.OfflineGrace.toJson]). */
    var grace: String?
        get() = prefs.getString("grace", null)
        set(v) = put { putString("grace", v) }

    /** Otomasyon motorunun durumu ([com.macerce.switchguard.core.AutomationEngine.saveState]). */
    var automationState: String?
        get() = prefs.getString("automation", null)
        set(v) = put { putString("automation", v) }

    /** Hatırlatma bekleyen alarmlar ([com.macerce.switchguard.core.AlarmReminders.toJson]). */
    var reminders: String?
        get() = prefs.getString("reminders", null)
        set(v) = put { putString("reminders", v) }

    /** Servisin son "canlıyım" işareti (duvar saati, ms); kesinti tespiti için. */
    var lastAliveAt: Long
        get() = prefs.getLong("aliveAt", 0)
        set(v) = put { putLong("aliveAt", v) }

    /** İzleme kullanıcı tarafından kapatıldı (beklenmedik kapanma değil). */
    var cleanStop: Boolean
        get() = prefs.getBoolean("cleanStop", true)
        set(v) = put { putBoolean("cleanStop", v) }

    /** Alarm için yükseltilmeden önceki alarm ses seviyesi; -1 = yükseltilmedi. */
    var savedAlarmVolume: Int
        get() = prefs.getInt("savedAlarmVolume", -1)
        set(v) = put { putInt("savedAlarmVolume", v) }

    /** Çalan alarmın ilk olayının zamanı (tepki süresi için); 0 = alarm yok. */
    var alarmStartedAt: Long
        get() = prefs.getLong("alarmStartedAt", 0)
        set(v) = put { putLong("alarmStartedAt", v) }

    /** Çalan alarm yalnızca sessiz test alarmından oluşuyor: ses ve titreşim yok (gerçek bir olay gelince kalkar). */
    var silentAlarm: Boolean
        get() = prefs.getBoolean("silentAlarm", false)
        set(v) = put { putBoolean("silentAlarm", v) }

    /** Çalan alarmdaki ilk gerçek (test olmayan) olayın zamanı; ikinci kişiye haber verme buna göre. 0 = yok. */
    var realAlarmAt: Long
        get() = prefs.getLong("realAlarmAt", 0)
        set(v) = put { putLong("realAlarmAt", v) }

    /** Haber verilen alarmın [realAlarmAt] değeri: aynı alarm için ikinci kez gönderilmez. */
    var escalatedFor: Long
        get() = prefs.getLong("escalatedFor", 0)
        set(v) = put { putLong("escalatedFor", v) }

    /** "İzleme durdu" uyarısının son gösterildiği an; bekçi her dakika denerken uyarı tekrar tekrar çalmasın. */
    var stoppedWarnedAt: Long
        get() = prefs.getLong("stoppedWarnedAt", 0)
        set(v) = put { putLong("stoppedWarnedAt", v) }

    /** Elektrik kesintisi algılamanın durumu ([com.macerce.switchguard.core.OutageWatch.toJson]). */
    var outage: String?
        get() = prefs.getString("outage", null)
        set(v) = put { putString("outage", v) }

    /** Bu kurulumun kısa kimliği: aynı botu kullanan cihazlar "Gördüm" düğmesinin kime ait olduğunu bilsin. Yedeğe girmez. */
    val installTag: String
        get() = prefs.getString("installTag", null) ?: java.util.UUID.randomUUID().toString().take(8).also { tag -> put { putString("installTag", tag) } }

    /** Telegram: onaylanan son güncelleme (getUpdates offset) ve işlenen en büyük güncelleme numarası. */
    var tgOffset: Long
        get() = prefs.getLong("tgOffset", 0)
        set(v) = put { putLong("tgOffset", v) }
    var tgHandled: Long
        get() = prefs.getLong("tgHandled", 0)
        set(v) = put { putLong("tgHandled", v) }

    /** Bekçi (gönderen): sabitlenen mesajın sohbeti ve numarası; 0 = henüz yok. */
    var beatChat: Long
        get() = prefs.getLong("beatChat", 0)
        set(v) = put { putLong("beatChat", v) }
    var beatMessage: Long
        get() = prefs.getLong("beatMessage", 0)
        set(v) = put { putLong("beatMessage", v) }
    /** Bekçi (denetleyen): diğer cihazın son sinyali ve sessizlik alarmı verildi mi. */
    var watchLastBeat: Long
        get() = prefs.getLong("watchBeat", 0)
        set(v) = put { putLong("watchBeat", v) }
    var watchAlarmed: Boolean
        get() = prefs.getBoolean("watchAlarmed", false)
        set(v) = put { putBoolean("watchAlarmed", v) }

    /** Tüketim: anormallik denetiminin yapıldığı gün (gün başlangıcı, ms) ve bütçe uyarısı verilen ay ("2026-10"). */
    var energyCheckedDay: Long
        get() = prefs.getLong("energyDay", 0)
        set(v) = put { putLong("energyDay", v) }
    var budgetWarnedMonth: String
        get() = prefs.getString("budgetMonth", "")!!
        set(v) = put { putString("budgetMonth", v) }

    /** Şarjın kesildiği an (şarjdan kesinti algılama); 0 = şarjda. */
    var chargerLostAt: Long
        get() = prefs.getLong("chargerLost", 0)
        set(v) = put { putLong("chargerLost", v) }
    /** Kuralların beklemeli ek eylemleri (vakti gelince çalıştırılır; servis yeniden başlasa da kaybolmaz). */
    /** Tuya güç yakın izlemesinin bu ayki istek sayacı ("yyyyMM:sayı"; bkz. TuyaPowerWatch). */
    /** eWeLink sayaç okumaları (bkz. EwelinkCounter.toJson). */
    var ewelinkCounterMarks: String?
        get() = prefs.getString("ewelinkCounterMarks", null)
        set(v) = put { putString("ewelinkCounterMarks", v) }

    /** Cihazın çevrimdışı olduğu an (cihaz kimliği → zaman); geri gelince silinir. Cihazlar ekranındaki uyarı için. */
    var offlineSince: Map<String, Long>
        get() = runCatching {
            val o = org.json.JSONObject(prefs.getString("offlineSince", null) ?: return emptyMap())
            o.keys().asSequence().associateWith { o.getLong(it) }
        }.getOrDefault(emptyMap())
        set(v) = put { putString("offlineSince", org.json.JSONObject(v).toString()) }

    /** [deviceId] çevrimdışı oldu ([at]) ya da geri geldi ([at] null). */
    fun markOffline(deviceId: String, at: Long?) {
        val cur = offlineSince
        val next = if (at == null) cur - deviceId else if (deviceId in cur) cur else cur + (deviceId to at)
        if (next != cur) offlineSince = next
    }

    /** SPM günlük geçmiş eşitlemesi: cihaz → {sync, days{gün başı: kWh}} (bkz. SpmHistory). */
    var spmHistory: String?
        get() = prefs.getString("spmHistory", null)
        set(v) = put { putString("spmHistory", v) }

    var tuyaPowerBudget: String?
        get() = prefs.getString("tuyaPowerBudget", null)
        set(v) = put { putString("tuyaPowerBudget", v) }

    var actionSteps: List<com.macerce.switchguard.core.ActionSteps.Due>
        get() = com.macerce.switchguard.core.ActionSteps.fromJson(prefs.getString("actionSteps", null))
        set(v) = put { putString("actionSteps", com.macerce.switchguard.core.ActionSteps.toJson(v)) }
    /**
     * Kuralların süren çalışmaları (beklemedeki adımlar, "şu olana kadar bekle", sıradakiler). İlk okunuşta 2.54 ve
     * öncesinin [actionSteps] kaydı bu biçime çevrilir.
     */
    var scriptRuns: List<com.macerce.switchguard.core.ScriptRunner.Run>
        get() {
            val raw = prefs.getString("scriptRuns", null)
            if (raw != null) return com.macerce.switchguard.core.ScriptRunner.fromJson(raw)
            return com.macerce.switchguard.core.ScriptRunner.fromLegacy(actionSteps)
        }
        set(v) = put { putString("scriptRuns", com.macerce.switchguard.core.ScriptRunner.toJson(v)); remove("actionSteps") }
    /** Kural kimliği → o kuralın "durumu hatırla" eylemiyle kaydettiği kanal durumları ("geri getir" bunlara döner). */
    var savedStates: Map<String, List<com.macerce.switchguard.core.SceneAction>>
        get() = runCatching {
            val o = org.json.JSONObject(prefs.getString("savedStates", "{}")!!)
            o.keys().asSequence().associateWith { com.macerce.switchguard.core.StateSnapshot.fromJson(o.getString(it)) }
        }.getOrDefault(emptyMap())
        set(v) = put {
            putString("savedStates", org.json.JSONObject().apply { v.forEach { (k, list) -> put(k, com.macerce.switchguard.core.StateSnapshot.toJson(list)) } }.toString())
        }
    /** Saatli sohbet şablonlarının son çalıştığı an (şablon kimliği → zaman). */
    var templateRuns: Map<String, Long>
        get() = runCatching { org.json.JSONObject(prefs.getString("templateRuns", "{}")!!).let { o -> o.keys().asSequence().associateWith { o.getLong(it) } } }.getOrDefault(emptyMap())
        set(v) = put { putString("templateRuns", org.json.JSONObject(v).toString()) }
    /** Son okunan dış sıcaklık (°C): düzenleyicide "şu an 12 °C" için. */
    var outdoorTemp: Double?
        get() = prefs.getString("outdoorTemp", null)?.toDoubleOrNull()
        set(v) = put { putString("outdoorTemp", v?.toString()) }

    /** Kademeli haber: çalan alarm için haber verilen ve vazgeçilen (kalıcı hata) sohbetler. */
    var escalatedChats: Set<Long>
        get() = prefs.getString("escalatedChats", "")!!.split(',').mapNotNull { it.toLongOrNull() }.toSet()
        set(v) = put { putString("escalatedChats", v.joinToString(",")) }
    /** Çalan alarmda kritik kategoriden olay var: alarmın [realAlarmAt] anı; 0 = yok. */
    var criticalAlarmFor: Long
        get() = prefs.getLong("criticalAlarmFor", 0)
        set(v) = put { putLong("criticalAlarmFor", v) }
    /** Kritik alarm için aranmayı bitiren kişiler (deneme hakkı doldu ya da aranamadı). */
    var calledChats: Set<Long>
        get() = prefs.getString("calledChats", "")!!.split(',').mapNotNull { it.toLongOrNull() }.toSet()
        set(v) = put { putString("calledChats", v.joinToString(",")) }
    /** Telefonla aranan kişiler: kişi → (kaçıncı arama, son arama anı). */
    var phoneCalls: Map<Long, Pair<Int, Long>>
        get() = prefs.getString("phoneCalls", "")!!.split(',').mapNotNull { e ->
            e.split(':').takeIf { it.size == 3 }?.let { (id, n, at) -> id.toLongOrNull()?.let { it to (n.toInt() to at.toLong()) } }
        }.toMap()
        set(v) = put { putString("phoneCalls", v.entries.joinToString(",") { (id, p) -> "$id:${p.first}:${p.second}" }) }
    /** Tatil modunun bittiği bildirilen tatil (bitiş anı). */
    var vacationEndNotified: Long
        get() = prefs.getLong("vacationEnd", 0)
        set(v) = put { putLong("vacationEnd", v) }

    /** Kullanıcı izlemeyi kapatınca bekleyen işler de iptal olur. */
    fun clearEngine() = put { remove("grace"); remove("automation"); remove("reminders"); remove("outage") }

    companion object {
        @Volatile private var instance: RuntimeState? = null
        fun get(context: Context): RuntimeState =
            instance ?: synchronized(this) { instance ?: RuntimeState(context).also { instance = it } }
    }
}
