package com.macerce.switchguard.desktop.engine

import com.macerce.switchguard.api.ApiException
import com.macerce.switchguard.api.AuthException
import com.macerce.switchguard.api.EwelinkSocket
import com.macerce.switchguard.api.TelegramException
import com.macerce.switchguard.api.TuyaAuthException
import com.macerce.switchguard.api.TuyaExpiredException
import com.macerce.switchguard.api.TuyaSocket
import com.macerce.switchguard.api.TelegramClient
import com.macerce.switchguard.api.HookClient
import com.macerce.switchguard.api.EwelinkLan
import com.macerce.switchguard.api.LanContext
import com.macerce.switchguard.api.LocalLan
import com.macerce.switchguard.api.ShellyLan
import com.macerce.switchguard.core.AutoAction
import com.macerce.switchguard.core.ConfirmOff
import com.macerce.switchguard.core.DeviceCategory
import com.macerce.switchguard.core.Helper
import com.macerce.switchguard.core.Helpers
import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.core.LoopGuard
import com.macerce.switchguard.core.RouteMerge
import com.macerce.switchguard.core.RunPolicy
import com.macerce.switchguard.core.ScriptRunner
import com.macerce.switchguard.core.SendTarget
import com.macerce.switchguard.core.StateSnapshot
import com.macerce.switchguard.core.StepResult
import com.macerce.switchguard.core.TextTemplate
import com.macerce.switchguard.core.TraceEntry
import com.macerce.switchguard.core.TraceOutcome
import com.macerce.switchguard.core.TraceStep
import com.macerce.switchguard.data.TraceLog
import com.macerce.switchguard.core.AlertHooks
import com.macerce.switchguard.core.Heartbeat
import com.macerce.switchguard.core.TelegramAuth
import com.macerce.switchguard.core.TuyaListenerCheck
import com.macerce.switchguard.core.ActionKind
import com.macerce.switchguard.core.Cycle
import com.macerce.switchguard.core.CycleEngine
import com.macerce.switchguard.core.CycleEventKind
import com.macerce.switchguard.core.CycleResult
import com.macerce.switchguard.core.CycleRun
import com.macerce.switchguard.core.CycleTarget
import com.macerce.switchguard.core.AlarmReminders
import com.macerce.switchguard.core.AlertAction
import com.macerce.switchguard.core.AutoRetry
import com.macerce.switchguard.core.Automation
import com.macerce.switchguard.core.AutomationEngine
import com.macerce.switchguard.core.BlindWatch
import com.macerce.switchguard.core.Change
import com.macerce.switchguard.core.ChangeDetector
import com.macerce.switchguard.core.ChatCommand
import com.macerce.switchguard.core.ChatTemplate
import com.macerce.switchguard.core.ChangeLabels
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.Demo
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.DeviceRules
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.DurationText
import com.macerce.switchguard.core.Escalation
import com.macerce.switchguard.core.EventArgs
import com.macerce.switchguard.core.EventStrings
import com.macerce.switchguard.core.EnergyWatch
import com.macerce.switchguard.core.Environment
import com.macerce.switchguard.core.OutageWatch
import com.macerce.switchguard.core.ReportDoc
import com.macerce.switchguard.core.Scene
import com.macerce.switchguard.core.TelegramBot
import com.macerce.switchguard.core.Watchdog
import com.macerce.switchguard.core.MonitorGap
import com.macerce.switchguard.core.OfflineGrace
import com.macerce.switchguard.core.RuleEngine
import com.macerce.switchguard.core.TokenRefresh
import com.macerce.switchguard.core.TuyaEvent
import com.macerce.switchguard.core.TuyaParser
import com.macerce.switchguard.core.TuyaPowerWatch
import com.macerce.switchguard.core.WsEvent
import com.macerce.switchguard.core.WsMessages
import com.macerce.switchguard.core.toArgs
import com.macerce.switchguard.data.ConnState
import com.macerce.switchguard.data.EventKind
import com.macerce.switchguard.data.EventLog
import com.macerce.switchguard.data.LiveState
import com.macerce.switchguard.data.MetricsLog
import com.macerce.switchguard.data.RuntimeState
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.desktop.Log
import com.macerce.switchguard.desktop.i18n.Strings
import java.io.IOException
import java.text.DateFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Date

/**
 * Cihazları izleyen motor: telefondaki `app/.../service/MonitorService.kt`'in masaüstü karşılığı. Yöntemler
 * telefondakiyle aynı adları ve sırayı taşır, yan yana karşılaştırılabilsin diye.
 *
 * Kaynaklar: WebSocket (anlık), periyodik HTTP senkronu (kaçan olaylar için), WebSocket
 * kullanılamazsa HTTP sorgulama. Tüm mantık tek bir iş parçacığında ([scheduler]) çalışır.
 * eWeLink ve Tuya birbirinden bağımsız iki kaynaktır; cihaz listeleri [Cloud]'a göre birleştirilir.
 *
 * Telefondan farklar: Android'e bağlı kısımlar (ön plan servisi, AlarmManager tick'i, ağ geri çağrısı, günlük
 * özet) yok; bildirim/alarm ekranı/uyanık tutma [host] üzerinden. Masaüstüne özgü: Tuya anlık bağlantısı
 * yalnızca `store.tuyaLive` açıkken kurulur; bilgisayar uyuyup uyandığında (duvar saati iki tick arasında
 * [SLEEP_GAP_MS]'den fazla ilerlediyse) bağlantılar baştan kurulur ve iki bulut hemen senkronlanır. Olay geçmişine
 * yazma hatası ölümcül değildir: alarm/bildirim önce verilir, geçmiş sonra ve yalnızca [record] ile yazılır.
 * Telegram gönderimleri [telegramRunner]'da (telefonda ayrı "telegram" iş parçacığı): yavaş bağlantı izlemeyi bekletmesin.
 */
class MonitorEngine(
    private val store: Store,
    private val log: EventLog,
    private val metrics: MetricsLog,
    /** Yeniden başlatmalarda korunan iç durum (`runtime.json`; telefondaki `RuntimeState`). */
    private val runtime: RuntimeState,
    /** Her çağrıda o anki dil; dil değişince yeni metinler hemen kullanılır (telefonda onConfigurationChanged). */
    private val strings: () -> Strings,
    private val host: MonitorHost,
    private val sources: Sources,
    private val clock: Clock = SystemClock,
    private val scheduler: Scheduler = ExecutorScheduler("monitor"),
    /** Telegram gönderimlerini çalıştırır (testlerde aynı iş parçacığında). */
    private val telegramRunner: (() -> Unit) -> Unit = { TELEGRAM.execute(it) },
    /** Masaüstü: bilgisayar prizde mi (dizüstü AC gücü); bilinmiyorsa null. Telefondaki şarj yayınının karşılığı. */
    private val onAcPower: () -> Boolean? = { com.macerce.switchguard.desktop.platform.PowerSource.onAc() },
) {
    private val client: EwelinkApi = sources.ewelink
    private val socket: EwelinkLive by lazy { sources.ewelinkLive(socketListener) }
    private val eventStrings: EventStrings get() = strings().eventStrings()
    private val labels: ChangeLabels get() = eventStrings.labels
    private var automations = newEngine()

    /** Kural motoru; tetiklenişler kural izine yazılır. */
    private fun newEngine() = AutomationEngine().also { e ->
        e.onTrace = { TraceLog.record(it) }
        e.onLockout = { onLoopLockout(it) }
        // Tek kipte önceki çalışması sürüyorsa (ya da sıra/aynı anda sınırı doluysa) yeni tetikleniş yok sayılır.
        e.busy = { a -> runDecision(a) == RunPolicy.Decision.SKIP }
        // Geçmiş istatistiği koşulu: sensör geçmişi veritabanından.
        e.history = { id, k, from, to -> runCatching { metrics.sensorSamples(id, k, from, to) }.getOrDefault(emptyList()) }
    }

    /**
     * Döngü koruması: kural bir saatte çok kez çalıştı. Kuralın süren adımları iptal, kural kapatılır, alarm çalar.
     * Yalnız kuralın KENDİSİNİN açıp kapattığı cihazlar kapatılıp kapalı bırakılır ([LoopGuard]); kuralı başlatan
     * cihaza ve kapatırken onay istenen ya da kritik cihazlara dokunulmaz.
     */
    private fun onLoopLockout(unit: Automation) {
        val baseId = Automation.baseId(unit.id)
        val rule = store.automations.firstOrNull { it.id == baseId } ?: unit
        runtime.scriptRuns = runtime.scriptRuns.filterNot { Automation.baseId(it.automationId) == baseId }
        automations.cancelPending(baseId)
        store.saveAutomation(rule.copy(enabled = false))
        val byId = store.snapshots.associateBy { it.id }
        val plan = LoopGuard.plan(rule.flatActions, byId, store.groups, store.scenes) { id -> id in store.confirmOff || isCritical(id) }
        plan.turnOff.forEach { (d, ch) -> sendAutomationSwitch(rule.name, d, ch, on = false, attempt = 1, logSuccess = true) }
        val off = plan.offDevices.joinToString(", ") { it.name }
        var text = if (off.isNotEmpty()) strings().format("loop_guard_alarm", rule.name, rule.loopGuard, off)
        else strings().format("loop_guard_alarm_none", rule.name, rule.loopGuard)
        if (plan.kept.isNotEmpty()) text += " " + strings().format("loop_guard_kept", plan.kept.joinToString(", ") { it.name })
        val first = plan.offDevices.firstOrNull()
        addAlarm(text, store.rulesFor(first?.id.orEmpty()).soundUri)
        record(first?.id.orEmpty(), first?.name ?: rule.name, EventKind.AUTOMATION, text, AlertAction.ALARM.name)
    }

    private fun isCritical(deviceId: String) = store.categoryOf(deviceId) == DeviceCategory.CRITICAL

    private val chatRunner = ChatRunner(
        store, metrics, runtime, log, strings, clock::wall,
        switchNow = { d, ch, on -> if (DeviceGroup.isGroup(d.id)) controlGroupNow(d.id, on) else controlNow(d, ch, on) },
        sceneNow = { scene, by -> sceneNow(scene, by) },
        awayNow = ::awayNow,
        cycleNow = { id, start -> cycleButton(id, start, strings()["chat_title"]) },
    )

    /** Süren döngü/kural koruması (telefon 2.88): toplu işlemler korunan cihaza dokunmaz. */
    private val busyState = com.macerce.switchguard.data.BusyState(store, runtime)

    private fun busyText(k: com.macerce.switchguard.core.BusyGuard.Kept) = com.macerce.switchguard.data.BusyState.text(strings(), k)

    /** Dokunulmayan cihazlar geçmişe yazılır; [toast]: kullanıcı işlemi ekrandan yaptıysa bildirim de çıkar. */
    private fun noteKept(kept: List<com.macerce.switchguard.core.BusyGuard.Kept>, toast: Boolean) {
        if (kept.isEmpty()) return
        kept.forEach { record(it.device.id, it.device.name, EventKind.AUTOMATION, busyText(it), "") }
        if (toast) host.notify(kept.joinToString("\n") { busyText(it) }, null)
    }

    private val blindWatch = BlindWatch()
    /** Kapatılan ama sürmekte olan alarmların hatırlatmaları (bkz. [checkReminders]). */
    private var reminders = AlarmReminders()

    /** Başlarken diskteki kayıttan yüklenir (bkz. [restoreRuntime]). */
    private var grace = OfflineGrace()
    private var outage = OutageWatch()
    private val retries = AutoRetry()
    /** İzleme açık mı. Arayüz iş parçacığından da okunur. */
    @Volatile var running = false
        private set
    private var authFailed = false
    private var wsUnsupported = false
    /** Anlık bağlantının neden kurulamadığı; periyodik senkron bu açıklamayı silmesin diye saklanır. */
    private var wsIssue = ""
    private var reconnectAttempt = 0
    private var nextReconnectAt = 0L
    private var lastSyncAt = 0L
    /** Anlık bağlantı canlıyken üst üste başarısız senkron sayısı (bkz. [retrySyncSoon]). */
    private var syncRetryAttempt = 0
    /** Kanal gücü izlenen cihazlar: son canlı enerji isteği, son gelen kanal gücü, "veri yok" uyarısı verildi mi. */
    private val liveEnergyRequestedAt = mutableMapOf<String, Long>()
    private val channelPowerSeenAt = mutableMapOf<String, Long>()
    private val powerStaleWarned = mutableSetOf<String>()

    private val tuya: TuyaApi = sources.tuya
    private val tuyaSocket: TuyaLive by lazy { sources.tuyaLive(tuyaListener) }
    private var tuyaIssue = ""
    private var tuyaReconnectAttempt = 0
    private var tuyaNextConnectAt = 0L
    private var lastTuyaSyncAt = 0L
    private var tuyaSyncRetryAttempt = 0
    /** Bilgiler hatalı ya da deneme süresi bitmiş: kota harcamamak için seyrek denenir. */
    private var tuyaBlocked = false
    private var tuyaWarned = false
    /** Bu bilgisayar Tuya mesajlarının sessiz yedeği mi (mesajlar aynı anahtarları kullanan başka cihaza gidiyor). */
    private val tuyaFailover = TuyaListenerCheck()
    /** Tuya mesaj servisi en son ne zaman hazır oldu (clock.elapsed); kapalıyken 0. */
    private var tuyaReadySince = 0L

    /** Demo: gücü düşürülmüş kanallar (cihaz → kanallar) ve son dalgalanma zamanı. */
    private val demoStalled = mutableMapOf<String, MutableSet<Int>>()
    private var lastDemoJitterAt = 0L

    /** Kaynakların ayrı ayrı durumu; ekrana ikisinin kötüsü yansır (bkz. [publishState]). */
    private var ewState: Pair<ConnState, String>? = null
    private var tuyaState: Pair<ConnState, String>? = null

    /** Masaüstü: bir önceki tick'in duvar saati (uyku algılama, bkz. [sleptFor]); 0 = bu çalışmada henüz tick yok. */
    private var lastTickWall = 0L
    private var lastTickAwake = 0L

    /**
     * Masaüstü: döngünün kuşağı. Telefonda servis durunca `onDestroy` döngüyü kaldırır; burada motor yaşamaya devam
     * ettiğinden, durdurma anında çalışmakta olan döngü kendini yeniden kurabilir. Her başlatma yeni kuşak açar,
     * eski kuşağın döngüsü sırası gelince kendiliğinden biter (iki döngü birden çalışmaz).
     */
    private var loopGeneration = 0

    init {
        // İş parçacığının ilk işi: sonraki hiçbir senkron/kayıt, diskteki bekleyen işlerin üstüne yazamasın.
        scheduler.post { restoreRuntime() }
    }

    // ---------------------------------------------------------------- komutlar (telefonda onStartCommand eylemleri)

    /** `ACTION_START`. */
    fun start() = startMonitoring()

    /** `ACTION_STOP`: izlemeyi kapatır (`monitoringEnabled` = false); alarm susar, bilgisayar uyuyabilir. */
    fun stop() = stopMonitoring()

    /**
     * `ACTION_DISMISS`. Masaüstü: yalnızca kullanıcının gördüğü [lines] kapatılır (ses ve pencere arayüz tarafında
     * zaten kapandı, bkz. `AppGraph.dismissAlarm`). Tıklamayla bu iş arasında gelen yeni satır kaybolmaz: kalırsa
     * alarm onunla yeniden gösterilir.
     */
    fun dismissAlarm(lines: List<String>) {
        scheduler.post {
            if (store.pendingAlarm.isEmpty()) return@post
            val pending = store.pendingAlarm
            val rest = if (pending.take(lines.size) == lines) pending.drop(lines.size)
                else pending.toMutableList().apply { lines.forEach { remove(it) } }
            if (lines.isNotEmpty() && pending.isNotEmpty()) logDismissal(lines.size)
            store.pendingAlarm = rest
            if (rest.isEmpty()) {
                // Gerçek bir alarm kapatıldı: ntfy / webhook'a kısa haber.
                if (runtime.realAlarmAt != 0L) sendHooks(AlertHooks.Event.DISMISSED, strings()["hooks_dismissed"])
                reminders.onDismiss(clock.wall())
                persistRuntime()
                runtime.silentAlarm = false
                endEscalation()
                host.stopAlarm()
            } else {
                // Masaüstü: kapatırken yeni satır geldi; alarm o satırla sürer, tepki süresi ondan sayılır.
                runtime.alarmStartedAt = clock.wall()
                host.showAlarm(rest, null, silent = runtime.silentAlarm)
            }
        }
    }

    /**
     * `ACTION_TEST`: izleme kapalıyken de çalışır, izlemeyi başlatmaz. [silent]: ses olmadan (yalnızca pencere);
     * [delayMs] sonra çalar (en çok [MAX_TEST_DELAY_MS]). Test alarmı kimseye Telegram mesajı göndermez.
     */
    fun testAlarm(silent: Boolean = false, delayMs: Long = 0) {
        scheduler.postDelayed(delayMs.coerceIn(0, MAX_TEST_DELAY_MS)) {
            addAlarm(strings()[if (silent) "test_alarm_line_silent" else "test_alarm_line"], silent = silent, test = true)
            record("", strings()["app_name"], EventKind.TEST, eventStrings.test, AlertAction.ALARM.name, EventArgs.Test)
        }
    }

    /**
     * Ayarlar → Günlük özet → "Bugünün özetini şimdi göster" (telefondaki `Actions.summaryLines`): bugünün özet
     * satırları, arayüz bir pencerede gösterir (bildirim gönderilmez). [onResult] motor iş parçacığında: kayıt yoksa null.
     */
    fun summaryPreview(onResult: (List<String>?) -> Unit) {
        scheduler.post {
            val lines = runCatching { DailySummary.build(store, metrics, strings(), clock.wall()) }
                .onFailure { Log.w(TAG, "summary failed", it) }.getOrNull()
            onResult(lines)
        }
    }

    /**
     * Bugünün raporu (telefondaki `Actions.dailyDoc`): önizleme penceresi ve PDF için. [onResult] motor iş parçacığında.
     */
    fun dailyDoc(onResult: (ReportDoc?) -> Unit) {
        scheduler.post {
            onResult(runCatching { Reports.daily(store, metrics, log, strings(), clock.wall()) }.onFailure { Log.w(TAG, "daily doc failed", it) }.getOrNull())
        }
    }

    /** Son 7 günün raporu (Uyarılar → Akıllı uyarılar → Haftalık rapor → Şimdi göster). */
    fun weeklyDoc(onResult: (ReportDoc?) -> Unit) {
        scheduler.post {
            onResult(runCatching { Reports.weekly(store, metrics, log, strings(), clock.wall()) }.onFailure { Log.w(TAG, "weekly doc failed", it) }.getOrNull())
        }
    }

    /**
     * Sahneyi çalıştırır (telefondaki `Actions.runScene`): her cihaz/kanal sırayla, çevrimdışı ya da bulunamayan atlanır.
     * Sonuç geçmişe yazılır; [onResult] (değişen, değişmeyen) motor iş parçacığında.
     */
    fun runScene(scene: Scene, by: String? = null, onResult: (Int, Int) -> Unit = { _, _ -> }) {
        scheduler.post {
            val (ok, failed) = sceneNow(scene, by)
            onResult(ok, failed)
        }
    }

    /** Sahnelerin listesi değişince motor iş parçacığında yazılır. */
    fun saveScene(scene: Scene) = scheduler.post { store.saveScene(scene) }
    fun deleteScene(id: String) = scheduler.post { store.deleteScene(id) }

    /** Döngü kaydı / silme / düğmeyle başlat-durdur (arayüzden); silinen süren döngü önce durdurulur ki bitiş eylemi uygulansın. */
    fun saveCycle(cycle: Cycle) = scheduler.post { store.saveCycle(cycle) }
    fun deleteCycle(id: String) = scheduler.post {
        if (id in store.cycleRuns) cycleButton(id, start = false)
        store.deleteCycle(id)
    }
    fun cycleNow(id: String, start: Boolean) = scheduler.post { cycleButton(id, start) }

    /** Grupların listesi değişince motor iş parçacığında yazılır. */
    fun saveGroup(group: DeviceGroup) = scheduler.post { store.saveGroup(group) }

    /** Kuralı elle çalıştırır ("Şimdi çalıştır", bekleme ekranı): tetikleyici ve koşullar atlanır. */
    fun runRule(id: String) = scheduler.post { runRuleNow(id) }

    /**
     * Yardımcıların (sanal anahtar, sayaç, zamanlayıcı) tek değiştirme yolu (telefondaki HelperControl): uygulama,
     * bekleme ekranı, kural ve süre dolumu buradan geçer. İzleme açıksa kurallar sanal cihaz değişimi olarak görür.
     */
    fun updateHelpers(transform: (List<Helper>) -> List<Helper>) = scheduler.post { helpersNow(transform) }

    private fun helpersNow(transform: (List<Helper>) -> List<Helper>) {
        val old = store.helpers
        val new = transform(old)
        if (new == old) return
        store.helpers = new
        if (!running) return
        val wall = clock.wall()
        val prev = store.rulesSnapshots(store.snapshots, old).associateBy { it.id }
        val cur = store.rulesSnapshots(store.snapshots, new).associateBy { it.id }
        runAutomations(automations.onStates(prev, cur, store.engineAutomations(), wall, env()))
        persistRuntime()
    }

    /** Yerel ağdan eklenen cihazlar, kontrol yolları, Shelly/HA bilgileri ya da yerel ağ ayarı değişti. */
    fun lanChanged() = scheduler.post { restartLan(); tuyaLocalTick() }
    fun deleteGroup(id: String) = scheduler.post { store.deleteGroup(id) }

    /**
     * Uygulama içi sohbet (telefondaki `ChatRunner.answer`): mesaj komuta çevrilip yürütülür, yanıt [onResult]'a
     * motor iş parçacığında verilir; anlaşılmadıysa null.
     */
    fun chat(text: String, by: String?, onResult: (String?) -> Unit) = chatReply(text, by) { onResult(it?.text) }

    /**
     * [chat] gibi; yanıt bir soruysa ([ChatRunner.Reply.ask]: hangi kanal, emin misiniz) sesli kullanımda dinleme
     * yeniden açılır. Komut olarak anlaşılmayan mesaj bekleyen sorunun yanıtı olabilir ("iki", "evet").
     */
    fun chatReply(text: String, by: String?, onResult: (ChatRunner.Reply?) -> Unit) {
        scheduler.post {
            val intent = ChatCommand.parse(text) ?: chatRunner.followUp(text, by) ?: return@post onResult(null)
            chatNow(intent, by, control = true) { onResult(ChatRunner.Reply(it, ask = chatRunner.asking(by))) }
        }
    }

    /** Sohbet şablonlarının listesi değişince motor iş parçacığında yazılır. */
    fun saveChatTemplates(list: List<ChatTemplate>) = scheduler.post { ChatRunner.saveTemplates(store, strings(), list) }

    /** Şablon kullanıldı: en çok kullanılanlar başa gelir. */
    fun countTemplateUse(id: String) = scheduler.post { ChatRunner.countUse(store, id) }

    /** Evde / Dışarıda (telefondaki `Actions.setAway`): değişiklik geçmişe yazılır. */
    fun setAway(away: Boolean, by: String? = null) = scheduler.post { awayNow(away, by) }

    /** Tatil modu: [until] bitiş anı, 0 = kapat. */
    fun setVacation(until: Long) = scheduler.post {
        store.vacationUntil = until
        if (until > 0) runtime.vacationEndNotified = 0
    }

    /** `ACTION_DEMO`: [op] = [DEMO_TOGGLE] / [DEMO_ONLINE] / [DEMO_POWER]. */
    fun demo(op: String, deviceId: String, channel: Int = 0) {
        // Simülasyon gerçek akıştan geçsin diye izleme kapalıysa önce açılır.
        startMonitoring()
        scheduler.post { demoSimulate(op, deviceId, channel) }
    }

    /**
     * Masaüstü: kartta "İzle" / "Kurallar" değişikliği. Motor iş parçacığında, **o anki** kurala uygulanır (`spec.md` §4:
     * arayüz yalnızca motora gönderir). Bütün kural değil değişikliğin kendisi gönderilir: motor meşgulken art arda
     * yapılan değişiklikler (ör. "İzleniyor"u kapatıp hemen kural penceresinde bir olay seçmek) birbirini ezmez.
     */
    fun updateRules(deviceId: String, change: (DeviceRules) -> DeviceRules) {
        scheduler.post { store.setRules(deviceId, change(store.rulesFor(deviceId))) }
    }

    /** Otomasyonlar ekranından ekleme/değiştirme: motor iş parçacığında yazılır (`spec.md` §4). */
    fun saveAutomation(a: Automation) {
        scheduler.post { store.saveAutomation(a) }
    }

    /** Otomasyonlar ekranından silme: motor iş parçacığında. */
    fun deleteAutomation(id: String) {
        scheduler.post { store.deleteAutomation(id) }
    }

    /**
     * Demo cihazlarını açar/kapatır (telefondaki `Actions.enableDemo` / `disableDemo`), motor iş parçacığında: anlık
     * görüntülerin okuma-yazmasıyla yarışmaz. Kapatınca izlenecek hesap kalmadıysa izleme de durur.
     */
    fun setDemo(on: Boolean, names: Demo.Names) {
        scheduler.post {
            if (on) {
                // Yeniden açılan demo cihazları varsayılan durumla gelir: özetler eski son durumu sürdürmesin.
                val previous = store.snapshots.associateBy { it.id }
                store.enableDemo(names)
                recordMetrics(previous, store.snapshots)
            } else {
                store.disableDemo()
                if (store.monitoringEnabled && !store.hasAnyAccount) stopMonitoring()
            }
        }
    }

    /** `ACTION_SYNC`. */
    fun syncNow() {
        // Yenile / Buluttan al: eWeLink listesi, Tuya durumları ve prizlerin sayaç kayıtları (telefon 2.60.0).
        if (running) scheduler.post {
            sync()
            if (store.hasTuya) {
                syncTuya(discoverShared = true)
                tuyaCounterTick(clock.elapsed(), force = true)
            }
        }
    }

    /** `ACTION_RESTART` (giriş/ayar değişince): hata durumlarını sıfırla ve yeniden bağlan; izlemeyi de başlatır. */
    fun restart() {
        scheduler.post {
            authFailed = false
            wsUnsupported = false
            host.clearWarning()
            reconnectNow()
            resetTuya()
        }
        startMonitoring()
    }

    /**
     * Cihazı uygulamadan açar/kapatır (telefondaki `Actions.setSwitch`). Bu değişiklik alarm çaldırmaz, geçmişe
     * "uygulamadan" diye yazılır. Sonuç [onResult]'a motor iş parçacığında verilir (hata yoksa null).
     */
    fun control(deviceId: String, channel: Int, on: Boolean, onResult: (Throwable?) -> Unit = {}) {
        scheduler.post {
            val result = runCatching {
                if (DeviceGroup.isGroup(deviceId)) return@runCatching controlGroupNow(deviceId, on)
                val device = store.snapshots.firstOrNull { it.id == deviceId }
                    ?: throw IllegalArgumentException("unknown device $deviceId")
                controlNow(device, channel, on)
            }
            onResult(result.exceptionOrNull())
        }
    }

    private fun controlNow(device: DeviceSnapshot, channel: Int, on: Boolean) {
        LiveState.expected.expect(device.id, channel, on, clock.wall())
        // Demo cihazına komut gitmez; yeni durumu onControlled uygular.
        if (device.cloud != Cloud.DEMO) controlSwitch(device, channel, on)
        if (running) {
            onControlled(device.id, channel, on)
        } else {
            // İzleme kapalı: durumu doğrudan güncelle. Metrik de yazılır: yoksa günlük özet ve grafikler
            // cihazı son kaydedilen durumda (ör. bütün gün açık) sanır.
            val previous = store.snapshots.associateBy { it.id }
            val next = store.snapshots.map {
                if (it.id == device.id) Demo.recompute(it.copy(switches = it.switches + (channel to on))) else it
            }
            store.snapshots = next
            recordMetrics(previous, next)
        }
    }

    /**
     * Grubun bütün üyelerini açar ya da kapatır (telefondaki `Actions.setGroup`): zaten öyle olan ve çevrimdışı üyeler
     * atlanır. Hiçbiri değiştirilemediyse ilk hata fırlatılır; biri bile değiştiyse başarılı sayılır.
     */
    private fun controlGroupNow(groupDeviceId: String, on: Boolean) {
        val group = store.groups.firstOrNull { it.deviceId == groupDeviceId } ?: throw IllegalArgumentException(strings()["group_missing"])
        // Süren döngüsü/kuralı korunan üyelere dokunulmaz.
        val (targets, kept) = busyState.split(group.targets(store.snapshots.associateBy { it.id }, on))
        noteKept(kept, toast = true)
        val errors = targets.map { (d, ch) -> runCatching { controlNow(d, ch, on) } }
        if (errors.isNotEmpty() && errors.none { it.isSuccess }) throw errors.first().exceptionOrNull()!!
    }

    /**
     * Uygulamadan çıkış (telefondaki `onDestroy`): `monitoringEnabled`'a ve kapatılmamış alarma dokunmaz, bir
     * sonraki açılışta izleme ve alarm geri gelir. Bağlantılar kapanır, alarm susar, uyanık tutma bırakılır.
     */
    fun shutdown() {
        running = false
        // Kuyruğu boşaltma: stopMonitoring'in temizlik işleri henüz çalışmamış olabilir.
        // shutdown zamanı gelmiş işleri çalıştırır, ileri tarihli (tick vb.) olanları atar.
        scheduler.post {
            stopLan()
            socket.close()
            tuyaSocket.close()
            host.stopAlarm()
            applyWakeMode()
        }
        scheduler.shutdown()
        if (LiveState.connection.value.state != ConnState.STOPPED) LiveState.setConnection(ConnState.STOPPED)
    }

    // ---------------------------------------------------------------- yaşam döngüsü

    private fun startMonitoring() {
        store.monitoringEnabled = true
        // Demo açıkken güncellemeyle gelen yeni demo cihazları (sensörler) da eklensin.
        runCatching { store.addMissingDemoDevices(strings().demoNames()) }
        if (running) {
            scheduler.post { applyWakeMode() }
            return
        }
        running = true
        scheduler.post {
            try {
                applyWakeMode()
                // Bu çalışma başladı: bundan sonra beklenmedik bir kapanma "kesinti" sayılır.
                runtime.cleanStop = false
                heartbeat(clock.wall(), force = true)
                // Kapatılmamış alarm varsa (ör. bilgisayar yeniden başladı) geri getir.
                store.pendingAlarm.takeIf { it.isNotEmpty() }?.let { host.showAlarm(it, null, silent = runtime.silentAlarm) }
                setState(ConnState.CONNECTING)
                runCatching { metrics.prune(clock.wall()) }.onFailure { Log.w(TAG, "metrics prune failed; continuing", it) }
                lastTickWall = 0
                sync()
                reconnectNow()
                restartLan()
                tuyaTick(clock.elapsed())
            } finally {
                // Telefonda buradaki bir hata süreci çökertir ve servis yeniden başlar; burada döngü yine kurulsun.
                startLoop()
            }
        }
    }

    private fun stopMonitoring() {
        // Kullanıcının kendi kapatması: sonraki açılışta "kesinti" sayılmasın.
        runtime.cleanStop = true
        store.monitoringEnabled = false
        running = false
        LiveState.setConnection(ConnState.STOPPED)
        scheduler.cancelAll()
        scheduler.post {
            loopGeneration++
            stopLan()
            socket.close()
            tuyaSocket.close()
            store.pendingAlarm = emptyList()
            runtime.alarmStartedAt = 0
            runtime.silentAlarm = false
            endEscalation()
            runtime.clearEngine()
            grace = OfflineGrace()
            outage = OutageWatch()
            // Bekçi: diğer cihaz "izleme kapatıldı"yı görsün, sessizlik alarmı vermesin.
            if (store.watchdogMode == Store.WATCHDOG_SEND) sendBeat(clock.wall(), stopped = true)
            automations = newEngine()
            reminders = AlarmReminders()
            host.clearBlind()
            host.stopAlarm()
            // Kaydırılamayan oturum uyarısı izleme kapatılınca asılı kalmasın.
            host.clearWarning()
            applyWakeMode()
            // Telefonda durum bildirimi ön plan servisiyle birlikte kalkar; burada tepsi "durdu"yu gösterir.
            host.statusChanged(ConnState.STOPPED, strings()["state_stopped"])
        }
    }

    /** "Her zaman uyanık" modu: açıksa bilgisayar izleme süresince uyumaz, yerel döngü hiç durmaz. */
    private fun applyWakeMode() {
        host.keepAwake(running && store.alwaysAwake)
    }

    // ---------------------------------------------------------------- zamanlama

    /** Telefondaki `loop`: [LOOP_MS]'de bir [tick]. */
    private fun startLoop() {
        val generation = ++loopGeneration
        lateinit var loop: () -> Unit
        loop = {
            if (generation == loopGeneration) {
                // tick hata verse de döngü sürsün (telefonda süreç çöker ve servis yeniden başlar).
                try {
                    tick()
                } finally {
                    scheduler.postDelayed(LOOP_MS, loop)
                }
            }
        }
        scheduler.post(loop)
    }

    private fun tick() {
        // Alarm sürüyor ama pencere kapanmış/arkada kalmışsa yeniden öne getir.
        if (store.pendingAlarm.isNotEmpty()) host.ensureAlarmVisible()
        if (!running) return
        val now = clock.elapsed()
        val wall = clock.wall()
        val slept = sleptFor(wall)
        checkNetwork()

        grace.due(wall).forEach { dispatch(it, store.rulesFor(it.deviceId).actionFor(it.eventType)) }
        checkOutage(wall)
        templateTick(wall)
        cycleTick(wall)
        runAutomations(automations.onTick(store.snapshotsForRules.associateBy { it.id }, store.engineAutomations(), wall, env()))
        retryTick(wall)
        // Kuralların bekleyen adımları ve zamanlayıcılar.
        runsTick(wall)
        helperTick(wall)
        weatherTick(wall)
        // Uykuda süresi dolan bekletmeler ve süreli otomasyonlar yukarıda, uyumadan önceki son bilinen durumla
        // değerlendirildi (telefondaki sıra); taze durum ancak şimdi okunur. Önce okunsaydı uyku boyunca çevrimdışı
        // kalıp uyanınca dönmüş cihaz "kısa kopma" sayılır, alarm hiç çalmazdı.
        if (slept > 0) resyncAfterSleep(slept)
        tuyaTick(now)
        demoTick(wall)
        checkReminders(wall)
        checkEscalation(wall)
        checkVacation(wall)
        pollTelegram(wall)
        watchdogTick(wall)
        energyTick(wall)
        chargerTick(wall)
        checkSecrets()
        persistRuntime()
        heartbeat(wall)
        heartbeatUrlTick(wall)
        checkBlind(wall)
        checkSummary(wall)
        checkWeekly(wall)

        if (authFailed || !store.isLoggedIn) return
        keepChannelPowerLive(wall)
        ewelinkCounterTick(wall)
        socket.sendPingIfDue(wall)
        if (socket.isStale(wall)) {
            socket.close()
            scheduleReconnect()
        }
        if (!socket.ready && !wsUnsupported && now >= nextReconnectAt && nextReconnectAt != 0L) {
            reconnectNow()
        }
        val syncEvery = if (socket.ready) RESYNC_MS else store.pollIntervalSec * 1000L
        if (now - lastSyncAt >= syncEvery) sync()

        grace.nextDueAt()?.let { due -> scheduler.postDelayed((due - wall).coerceAtLeast(0) + 50) { tick() } }
    }

    /**
     * Masaüstü: iki tick arasında bilgisayarın uyuduğu süre (ms); uyumadıysa 0. Uyku = duvar saati boşluğu − uyanık
     * geçen süre ([Clock.awake]); [SLEEP_GAP_MS]'den uzunsa sayılır. Böylece uzun süren bir bulut çağrısı (motor
     * tıkalı, bilgisayar uyanık) uyku sayılmaz; uyku bir çağrının ortasında olsa da ölçülür. Küçük ya da geriye
     * atlamalar (NTP düzeltmesi, saati geri alma) yok sayılır.
     */
    private fun sleptFor(wall: Long): Long {
        val last = lastTickWall
        val lastAwake = lastTickAwake
        val awake = clock.awake()
        lastTickWall = wall
        lastTickAwake = awake
        if (last == 0L) return 0
        val slept = (wall - last) - (awake - lastAwake)
        return if (slept > SLEEP_GAP_MS) slept else 0
    }

    /**
     * Masaüstü: uykudan sonra bağlantılar kopmuş, olaylar kaçmış olabilir. Bağlantılar baştan kurulur, iki bulut
     * hemen senkronlanır; [SLEEP_LOG_MS] ve üstü uykular geçmişe yazılır.
     */
    private fun resyncAfterSleep(gap: Long) {
        if (gap >= SLEEP_LOG_MS) {
            val s = strings()
            record("", s["app_name"], EventKind.SYSTEM, s.format("desktop_slept", gap / 60_000), "")
        }
        Log.i(TAG, "wall clock jumped ${gap / 1000}s between ticks (sleep?): reconnecting and syncing")
        reconnectNow()
        resetTuya()
        sync()
    }

    // ---------------------------------------------------------------- WebSocket

    private val socketListener = object : EwelinkSocket.Listener {
        override fun onReady() = scheduler.post {
            reconnectAttempt = 0
            nextReconnectAt = 0
            wsIssue = ""
            // Bağlantı yokken kaçan değişiklikleri yakala.
            sync()
            requestSpmHistory()
        }

        override fun onEvent(event: WsEvent) = scheduler.post {
            if (event is WsEvent.Update) applyUpdate(event)
            if (event is WsEvent.Config) applySpmHistory(event)
        }

        override fun onClosed(reason: String, fatal: Boolean) = scheduler.post {
            if (!running) return@post
            Log.w(TAG, "WebSocket closed: $reason (fatal=$fatal)")
            if (fatal) {
                wsUnsupported = true
                wsIssue = "${strings()["detail_ws_unsupported"]} ($reason)"
                setState(ConnState.POLLING, wsIssue)
            } else {
                scheduleReconnect()
                wsIssue = "${strings()["detail_reconnecting"]} ($reason)"
                if (!authFailed) setState(ConnState.POLLING, wsIssue)
            }
        }

        override fun onAuthRejected() = scheduler.post {
            if (!running) return@post
            // 5 dk'lık senkronu bekleme: HTTP isteği token'ı yeniler ya da oturumun düştüğünü hemen ortaya çıkarır.
            sync()
            if (!authFailed) scheduleReconnect()
        }
    }

    private fun reconnectNow() {
        if (!running || authFailed || wsUnsupported || !store.isLoggedIn) return
        nextReconnectAt = 0
        try {
            if (store.userApiKey.isEmpty()) {
                // Profil yolu bazı App ID'lere kapalı (407); o zaman apikey cihaz listesinden, o da yoksa (yalnız
                // paylaşılan cihazlar) ev listesinden alınır.
                try { client.loadProfile() } catch (e: ApiException) { Log.w(TAG, "profile unavailable: ${e.message}") }
                if (store.userApiKey.isEmpty()) client.getDevices()
                if (store.userApiKey.isEmpty()) {
                    try { client.loadFamilyApiKey() } catch (e: ApiException) { Log.w(TAG, "family unavailable: ${e.message}") }
                }
            }
            if (store.userApiKey.isEmpty()) {
                wsUnsupported = true
                wsIssue = "${strings()["detail_ws_unsupported"]} (no apikey)"
                Log.w(TAG, "WebSocket unavailable: no apikey")
                setState(ConnState.POLLING, wsIssue)
                return
            }
            socket.connect()
        } catch (e: AuthException) {
            onAuthFailed()
        } catch (e: Exception) {
            Log.w(TAG, "WebSocket connect failed", e)
            wsIssue = "${strings()["detail_reconnecting"]} (${e.javaClass.simpleName}: ${e.message})"
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        val delays = longArrayOf(5_000, 15_000, 30_000, 60_000, 120_000)
        nextReconnectAt = clock.elapsed() + delays[reconnectAttempt.coerceAtMost(delays.size - 1)]
        reconnectAttempt++
        scheduler.postDelayed(nextReconnectAt - clock.elapsed() + 50) { tick() }
    }

    // ---------------------------------------------------------------- durum işleme

    /** HTTP ile tam liste çekip farkları işler. */
    private fun sync() {
        lastSyncAt = clock.elapsed()
        if (!store.isLoggedIn) {
            // Yalnızca Tuya kullanılıyorsa eWeLink'in girişsiz olması hata değildir.
            if (store.hasTuya || store.demoMode) {
                ewState = null
                if (store.snapshots.any { it.cloud == Cloud.EWELINK }) replaceCloud(Cloud.EWELINK, emptyList())
            } else onAuthFailed()
            return
        }
        try {
            replaceCloud(Cloud.EWELINK, client.getDevices())
            syncRetryAttempt = 0
            if (authFailed) {
                authFailed = false
                host.clearWarning()
            }
            if (socket.ready) setState(ConnState.LIVE, synced = true)
            else setState(ConnState.POLLING, wsIssue, synced = true)
        } catch (e: AuthException) {
            onAuthFailed()
        } catch (e: IOException) {
            // Anlık bağlantı canlıyken tek bir HTTP hatası izlemeyi durdurmaz (bkz. retrySyncSoon).
            if (socket.ready) retrySyncSoon(e)
            // Bilgisayarın interneti yok: cihaz "offline" sayılmaz, sadece durum güncellenir.
            else setState(ConnState.NO_INTERNET)
        } catch (e: ApiException) {
            if (socket.ready && TokenRefresh.isTransient(e.code)) retrySyncSoon(e)
            else setState(ConnState.ERROR, strings().format("detail_api_error", e.code))
        } catch (e: Exception) {
            setState(ConnState.ERROR, e.message.orEmpty())
        }
    }

    /**
     * Anlık bağlantı (WebSocket) canlıyken HTTP senkronu düştü (ör. ağ değişiminde tek bir zaman aşımı). İzleme sürüyor,
     * olaylar WebSocket'ten geliyor: durum "internet yok"a çevrilmez (kullanıcı izlemenin koptuğunu sanır ve bir sonraki
     * olağan senkron 5 dk sonradır), senkron [SYNC_RETRY_MS] aralıklarıyla yeniden denenir. Bağlantı gerçekten koptuysa
     * WebSocket de düşer (ping/bayatlık denetimi) ve durum oradan güncellenir.
     */
    private fun retrySyncSoon(cause: Exception) {
        val delay = SYNC_RETRY_MS[syncRetryAttempt.coerceAtMost(SYNC_RETRY_MS.size - 1)]
        syncRetryAttempt++
        Log.w(TAG, "eWeLink sync failed while live (${cause.javaClass.simpleName}); retrying in ${delay / 1000}s")
        scheduler.postDelayed(delay) { if (running && socket.ready) sync() }
    }

    /**
     * Uygulamadan gönderilen aç/kapa komutu başarılı olunca çağrılır. Bulut, cihazın yeni durumunu
     * ancak cihaz geri bildirdikten sonra (≈1-2 sn) döndürdüğünden hemen senkron yapmak eski durumu
     * geri yazar. Bu yüzden yeni durum hemen uygulanır, bulutla karşılaştırma gecikmeli yapılır.
     */
    private fun onControlled(deviceId: String, channel: Int, on: Boolean) {
        if (Demo.isDemo(deviceId)) {
            scheduler.post { demoUpdate(deviceId) { it.copy(switches = it.switches + (channel to on)) } }
            return
        }
        scheduler.post { applyUpdate(WsEvent.Update(deviceId, online = null, switches = mapOf(channel to on)), fromCloud = false) }
        val cloud = store.snapshots.firstOrNull { it.id == deviceId }?.cloud
        // Yerel ağdan eklenen cihazın bulutta karşılığı yok: doğrulama yerel ağ duyurusundan gelir.
        if (cloud == Cloud.LAN || cloud == Cloud.HELPER) return
        val isTuya = cloud == Cloud.TUYA
        scheduler.postDelayed(CONFIRM_DELAY_MS) {
            if (!running) return@postDelayed
            // Tuya'da sonuç mesaj servisinden gelir; kota harcamamak için yalnızca o yoksa sorgulanır.
            if (!isTuya) sync() else if (!tuyaSocket.ready) syncTuya()
        }
    }

    /** Cihazın bağlı olduğu buluta aç/kapa komutu gönderir. */
    private fun controlSwitch(device: DeviceSnapshot, channel: Int, on: Boolean) {
        when (device.cloud) {
            Cloud.TUYA -> tuya.setSwitch(device, channel, on)
            Cloud.EWELINK -> {
                client.setSwitch(device, channel, on)
                // Alt cihazın (SPM-4Relay) durum değişikliği bulutun anlık mesajıyla gelmiyor: gönderilen (ve
                // doğrulanan) durum hemen karta işlenir.
                if (device.parentId != null) scheduler.post { applyUpdate(WsEvent.Update(device.id, null, mapOf(channel to on)), fromCloud = false) }
            }
            Cloud.DEMO -> scheduler.post { demoUpdate(device.id) { it.copy(switches = it.switches + (channel to on)) } }
            Cloud.LAN -> if (!LocalLan.trySwitch(device, store.localDevices.firstOrNull { it.id == device.id }, channel, on)) {
                throw IOException(strings()["lan_unreachable"])
            }
            // Yardımcılar buraya gelmez (executeHelper); gelirse yalnız yerel değer değişir.
            Cloud.HELPER -> helpersNow { list -> list.map { if (it.deviceId == device.id) Helpers.switch(it, on, clock.wall()) else it } }
        }
    }

    // ---------------------------------------------------------------- Demo

    /** Demo cihazını değiştirir; güç değerleri anahtarlara göre yeniden hesaplanır ve değişiklik gerçek akıştan geçer. */
    private fun demoUpdate(deviceId: String, change: (DeviceSnapshot) -> DeviceSnapshot) {
        val list = store.snapshots
        val before = list.firstOrNull { it.id == deviceId && it.cloud == Cloud.DEMO } ?: return
        val changed = change(before)
        // Kapanan kanalın "güç düştü" durumu sıfırlanır; tekrar açılınca normal çalışır.
        demoStalled[deviceId]?.retainAll { changed.switches[it] == true }
        val after = Demo.recompute(changed, demoStalled[deviceId].orEmpty())
        if (after == before) return
        process(list.map { if (it.id == after.id) after else it })
        publishState(synced = true)
    }

    /**
     * Arayüzdeki simülasyon düğmeleri. Bunlar "dışarıdan" olmuş sayılır (biri cihazı kapattı, elektrik
     * kesildi...), bu yüzden kurallara göre alarm çalar; uygulamadan yapılan aç/kapa ise alarm çaldırmaz.
     */
    private fun demoSimulate(op: String, deviceId: String, channel: Int) {
        if (!store.demoMode) return
        when (op) {
            DEMO_TOGGLE -> demoUpdate(deviceId) { it.copy(switches = it.switches + (channel to (it.switches[channel] != true))) }
            DEMO_ONLINE -> demoUpdate(deviceId) { it.copy(online = !it.online) }
            DEMO_POWER -> {
                val set = demoStalled.getOrPut(deviceId) { mutableSetOf() }
                if (!set.add(channel)) set.remove(channel)
                demoUpdate(deviceId) { it }
                // Kanal gücü otomasyonu süre dolunca tick'te tetiklenir.
                runAutomations(emptyList())
            }
        }
    }

    /** Ölçülen değerler gerçek cihazdaki gibi dakikada bir hafifçe oynasın (grafikler de dolsun). */
    private fun demoTick(wall: Long) {
        if (!store.demoMode || wall - lastDemoJitterAt < DEMO_JITTER_MS) return
        lastDemoJitterAt = wall
        val random = kotlin.random.Random(wall)
        val list = store.snapshots
        if (list.none { it.cloud == Cloud.DEMO && (it.hasEnergy || it.hasSensors) }) return
        process(list.map {
            if (it.cloud == Cloud.DEMO && it.online) Demo.recompute(it, demoStalled[it.id].orEmpty(), random) else it
        })
    }

    /** Bir bulutun cihazlarını yenileriyle değiştirip farkları işler; diğer bulutun cihazlarına dokunmaz. */
    private fun replaceCloud(cloud: Cloud, devices: List<DeviceSnapshot>) {
        if (cloud == Cloud.EWELINK) scheduler.post { requestSpmHistory() }
        // Yoklamayla gelen eWeLink listesi: yerel ağın yetkili olduğu cihazlarda anahtarlar yerel ağdan kalır.
        val merged = if (cloud != Cloud.EWELINK || !store.lanControl) devices else devices.map { d ->
            RouteMerge.apply(d, EwelinkLan.entry(d.id)?.switches, store.routeOf(d.id), socket.ready)
        }
        process(store.snapshots.filter { it.cloud != cloud } + merged)
    }

    // ---------------------------------------------------------------- yerel ağ

    /** Yerel ağ keşfi ve yoklamalı markalar: izleme açıkken çalışır (bkz. [EwelinkLan], [LocalLan]). */
    private fun restartLan() {
        // Kullanıcının başka bir Wi-Fi'ye bağladığı cihazlar bu ağda aranmaz (bkz. NetworkPin).
        lanNetwork = com.macerce.switchguard.ui.WindowsWifi.cached()
        val locals = store.localDevices.filter { it.searchable(lanNetwork) }
        val shelly = locals.filter { it.isShelly }
        if (running && shelly.isNotEmpty()) {
            ShellyLan.setCredentials(store.shellyAuth)
            ShellyLan.start(LanContext, shelly, { scheduler.post { refreshLocal() } }) { id, input, press ->
                scheduler.post { onButton(id, input, press) }
            }
        } else ShellyLan.stop()
        com.macerce.switchguard.api.HaLan.server = store.haServer
        com.macerce.switchguard.api.HaLan.onButton = if (running) { id, input, press -> scheduler.post { onButton(id, input, press) } } else null
        if (running) LocalLan.startDrivers(LanContext, locals, store.shellyAuth) { scheduler.post { refreshLocal() } }
        else LocalLan.stopDrivers()
        val sonoff = locals.any { it.isSonoff }
        if (!running || !(store.lanControl && store.isLoggedIn) && !sonoff) {
            EwelinkLan.onPresence = null
            EwelinkLan.stop()
            return
        }
        EwelinkLan.setKeys(store.lanKeys)
        EwelinkLan.onPresence = { scheduler.post { refreshLocal() } }
        EwelinkLan.onParams = { id, params -> scheduler.post { applyLanParams(id, params) } }
        EwelinkLan.start(LanContext) { id, switches -> scheduler.post { applyLan(id, switches) } }
        refreshLocal()
    }

    /** [restartLan]'ın gördüğü Wi-Fi adı. */
    @Volatile private var lanNetwork: String? = null
    private var netCheckAt = 0L

    /** Wi-Fi adı değişti mi (15 sn'de bir; netsh arka planda): değiştiyse yerel aramalar yeni ağa göre kurulur. */
    private fun checkNetwork() {
        val now = clock.wall()
        if (now - netCheckAt < NET_CHECK_MS) return
        netCheckAt = now
        TUYA_IO.execute {
            val name = com.macerce.switchguard.ui.WindowsWifi.refresh()
            scheduler.post {
                if (running && name != lanNetwork) {
                    Log.i(TAG, "network ${lanNetwork ?: "-"} -> ${name ?: "-"}")
                    restartLan()
                    tuyaLocalTick()
                }
            }
        }
    }

    private fun stopLan() {
        EwelinkLan.onPresence = null
        EwelinkLan.stop()
        com.macerce.switchguard.api.TuyaLocal.stop()
        ShellyLan.stop()
        LocalLan.stopDrivers()
    }

    /** Yerel ağdan eklenen cihazların kartları: görülen çevrimiçi, kaybolan çevrimdışı (bkz. [LocalDevice.merge]). */
    private fun refreshLocal() {
        if (!running) return
        val list = store.snapshots
        val next = LocalDevice.merge(list, store.localDevices) { if (LocalLan.searchable(it)) LocalLan.reading(it) else null }
        if (next != list) process(next)
    }

    /**
     * Yerel ağdan gelen anahtar durumu; yalnızca yerel ağ bu cihaz için yetkiliyse işlenir (bkz. [RouteMerge]):
     * "Yalnız yerel ağ" cihazlarda her zaman, "Otomatik"te bulut anlık bağlantısı kopukken.
     */
    /** eWeLink cihazının yerel duyurusundaki güç ölçümü (anahtar durumuna dokunmaz). */
    private fun applyLanParams(deviceId: String, params: org.json.JSONObject) {
        if (!running) return
        ewelinkCounterMark(deviceId, params)
        val list = store.snapshots
        val before = list.firstOrNull { it.id == deviceId && it.cloud == Cloud.EWELINK } ?: return
        channelPowerSeenAt[deviceId] = clock.wall()
        com.macerce.switchguard.core.LivePower.seen(deviceId)
        val after = WsMessages.apply(before, WsEvent.Update(deviceId, online = null, switches = emptyMap(), params = params))
        if (after != before) process(list.map { if (it.id == after.id) after else it })
    }

    private fun applyLan(deviceId: String, switches: Map<Int, Boolean>) {
        if (!running) return
        val list = store.snapshots
        val before = list.firstOrNull { it.id == deviceId && (it.cloud == Cloud.EWELINK || it.cloud == Cloud.LAN) } ?: return
        if (before.cloud == Cloud.EWELINK && !RouteMerge.acceptLan(store.routeOf(deviceId), socket.ready)) return
        val after = WsMessages.apply(before, WsEvent.Update(deviceId, online = null, switches = switches))
        if (after == before) return
        process(list.map { if (it.id == after.id) after else it })
    }

    /** [fromCloud] false: uygulamanın kendi komutunun yerel yansıması (yerel ağ yetkili olsa da uygulanır). */
    private fun applyUpdate(update: WsEvent.Update, fromCloud: Boolean = true) {
        if (fromCloud) ewelinkCounterMark(update.deviceId, update.params)
        // Kanal gücü (SPM/DualR3: actPow_N) ya da tek kanallı güç ölçerde toplam güç geldi.
        if (update.params?.keys()?.asSequence()?.any { it.startsWith("actPow_") || it == "power" } == true) {
            channelPowerSeenAt[update.deviceId] = clock.wall()
            com.macerce.switchguard.core.LivePower.seen(update.deviceId)
            powerStaleWarned.remove(update.deviceId)
        }
        val list = store.snapshots
        val before = list.firstOrNull { it.id == update.deviceId } ?: return
        // Yerel ağın yetkili olduğu cihazda bulutun anahtar değerleri yok sayılır (güç/sensör işlenir).
        // Cihaz yerel ağda yanıt verirken bulutun "çevrimdışı" demesi de yok sayılır.
        val lanAuth = fromCloud && before.cloud == Cloud.EWELINK && store.lanControl &&
            !RouteMerge.acceptCloudSwitches(store.routeOf(update.deviceId), EwelinkLan.entry(update.deviceId) != null, socket.ready)
        val routed = if (lanAuth) update.copy(switches = emptyMap(), online = update.online?.takeIf { it }) else update
        val after = WsMessages.apply(before, routed)
        if (after == before) return
        process(list.map { if (it.id == after.id) after else it })
        setState(ConnState.LIVE, synced = true)
    }

    // ---------------------------------------------------------------- Tuya

    private val tuyaListener = object : TuyaSocket.Listener {
        override fun onReady() = scheduler.post {
            if (!running) return@post
            tuyaReconnectAttempt = 0
            tuyaNextConnectAt = 0
            tuyaIssue = ""
            tuyaReadySince = clock.elapsed()
            // Bağlantı yokken olanları yakala; biriken eski mesajlar bu okumadan eski sayılıp atlanır.
            syncTuya()
        }

        override fun onEvent(event: TuyaEvent) = scheduler.post {
            if (!running) return@post
            tuyaFailover.onEvent()
            applyTuya(event)
        }

        override fun onClosed(reason: String, rejected: Boolean) = scheduler.post {
            if (!running || !store.hasTuya) return@post
            Log.w(TAG, "Tuya message service closed: $reason (rejected=$rejected)")
            tuyaReadySince = 0
            tuyaIssue = strings()[if (rejected) "tuya_ws_rejected" else "detail_reconnecting"] + " ($reason)"
            scheduleTuyaReconnect(rejected)
            if (!tuyaBlocked) setTuyaState(ConnState.POLLING, tuyaIssue)
        }
    }

    private fun tuyaTick(now: Long) {
        if (!store.hasTuya) {
            if (tuyaState != null || tuyaSocket.ready) {
                tuyaSocket.close()
                tuyaState = null
                publishState()
            }
            return
        }
        // Masaüstü: Tuya anlık bağlantısı ayarla açılır (kapalıysa telefonun bağlantısını çalmasın; yalnızca sorgulama).
        if (store.tuyaLive && !tuyaBlocked && !tuyaSocket.ready && now >= tuyaNextConnectAt) {
            // Bağlanma sürerken tekrar denenmesin; sonuç onReady/onClosed ile gelir.
            tuyaNextConnectAt = now + TUYA_CONNECT_TIMEOUT_MS
            tuyaSocket.connect()
        }
        val every = when {
            tuyaBlocked -> TUYA_BLOCKED_MS
            // Sessiz yedekte soket açık ama mesaj gelmiyor: yoklama gibi davranılır.
            tuyaSocket.ready && !tuyaFailover.standby -> TUYA_RESYNC_MS
            else -> TUYA_POLL_MS
        }
        if (lastTuyaSyncAt == 0L || now - lastTuyaSyncAt >= every) syncTuya()
        tuyaPowerTick(now)
        tuyaCounterTick(now)
        tuyaLocalTick()
    }

    // -------- Tuya yerel ağ (telefon 2.61.0)

    private val tuyaLocalAskedAt = mutableMapOf<String, Long>()
    private var tuyaLocalInfoBusy = false

    private val tuyaLocalListener = object : com.macerce.switchguard.api.TuyaLocal.Listener {
        override fun onValues(deviceId: String, values: Map<String, Any?>) = scheduler.post { applyTuyaLocal(deviceId, values) }
        override fun onLink(deviceId: String, up: Boolean) {
            Log.i(TAG, "Tuya local $deviceId ${if (up) "up" else "down"}")
        }
        override fun onKeyProblem(deviceId: String) = scheduler.post {
            store.tuyaLocalKeys = store.tuyaLocalKeys - deviceId
            // Hemen değil, 15 dk sonra yeniden istenir: anahtar gerçekten yanlışsa her dakika bulut sorgusu olmasın.
            val wall = clock.wall()
            if (wall - (tuyaLocalAskedAt[deviceId] ?: 0L) >= TUYA_LOCAL_KEY_RETRY_MS) tuyaLocalAskedAt[deviceId] = wall - TUYA_LOCAL_INFO_MS + TUYA_LOCAL_KEY_RETRY_MS
        }
    }

    /** Enerji ölçen Tuya cihazlarına yerel ağdan bağlanır (Ayarlar → İzleme → Yerel ağ kontrolü). */
    private fun tuyaLocalTick() {
        val local = com.macerce.switchguard.api.TuyaLocal
        if (!running || !store.hasTuya || !store.lanControl) { local.stop(); return }
        // Kullanıcı prizin ağını yazdıysa başka ağda aranmaz; sabit IP'si varsa duyuru beklenmeden ona bağlanılır.
        val pins = store.devicePins
        val net = com.macerce.switchguard.ui.WindowsWifi.cached()
        val energy = store.snapshots.filter { it.cloud == Cloud.TUYA && it.hasEnergy && pins[it.id]?.allows(net) != false }
        val keys = store.tuyaLocalKeys
        val codes = store.tuyaDpCodes
        val wall = clock.wall()
        val missing = energy.filter { (it.id !in keys || it.id !in codes) && wall - (tuyaLocalAskedAt[it.id] ?: 0L) >= TUYA_LOCAL_INFO_MS }
        if (missing.isNotEmpty() && !tuyaLocalInfoBusy && !tuyaBlocked) {
            tuyaLocalInfoBusy = true
            missing.forEach { tuyaLocalAskedAt[it.id] = wall }
            TUYA_IO.execute {
                val got = missing.mapNotNull { d -> runCatching { tuya.localInfo(d.id) }.onFailure { Log.w(TAG, "Tuya local key for ${d.id}: ${it.message}") }.getOrNull()?.let { d.id to it } }
                scheduler.post {
                    tuyaLocalInfoBusy = false
                    if (got.isNotEmpty()) {
                        store.tuyaLocalKeys = store.tuyaLocalKeys + got.associate { (id, info) -> id to info.first }
                        store.tuyaDpCodes = store.tuyaDpCodes + got.associate { (id, info) -> id to info.second }
                        tuyaLocalTick()
                    }
                }
            }
        }
        val devices = energy.mapNotNull { d ->
            val k = keys[d.id] ?: return@mapNotNull null
            val c = codes[d.id] ?: return@mapNotNull null
            com.macerce.switchguard.api.TuyaLocal.Device(d.id, k, c)
        }
        if (devices.isEmpty()) { local.stop(); return }
        local.fast = { appInFront }
        local.powerOf = { id -> store.snapshots.firstOrNull { it.id == id }?.power ?: 0.0 }
        local.seed(store.tuyaLocalSeen.mapNotNull { (id, v) ->
            v.split('|').takeIf { it.size == 2 }?.let { com.macerce.switchguard.core.TuyaLocalProtocol.Announce(id, it[0], it[1]) }
        })
        local.pin(energy.mapNotNull { d -> pins[d.id]?.ip?.let { d.id to it } }.toMap())
        local.onSeen = { a -> scheduler.post { store.tuyaLocalSeen = store.tuyaLocalSeen + (a.deviceId to "${a.ip}|${a.version}") } }
        local.start(devices, tuyaLocalListener, null)
    }

    /** Yerel ağdan gelen Tuya değerleri (durum koduyla). */
    private fun applyTuyaLocal(deviceId: String, values: Map<String, Any?>) {
        if (!running) return
        val list = store.snapshots
        val before = list.firstOrNull { it.id == deviceId && it.cloud == Cloud.TUYA } ?: return
        val after = TuyaParser.apply(before.copy(online = true), values, tuya.scalesFor(deviceId))
        if (after == before) return
        process(list.map { if (it.id == after.id) after else it })
    }

    // -------- Tuya güç ve sayaç (telefon 2.58.1 / 2.59.0)

    /** Açık Tuya prizlerinin gücünü yakından izler; bkz. [TuyaPowerWatch]. Ağ işi [TUYA_IO]'da, sonuç motor kuyruğunda. */
    private val tuyaPower = TuyaPowerWatch({ runtime.tuyaPowerBudget }, { runtime.tuyaPowerBudget = it })
    private var tuyaPowerBusy = false
    /** Kurulu en son zamanlayıcı; eskileri (iptal edilemez) çalışınca kendini atlar. */
    private var tuyaPowerGen = 0

    private fun tuyaPowerTick(now: Long) {
        if (!running || !store.hasTuya || tuyaBlocked || tuyaPowerBusy) return
        val month = TuyaPowerWatch.monthOf(clock.wall())
        // Mesajlar bu cihaza geliyorsa sorgu yeni bir şey getirmez (kota boşa gider).
        val feedLive = store.tuyaLive && tuyaSocket.ready && !tuyaFailover.standby
        val plan = tuyaPower.plan(store.snapshots, now, appInFront, feedLive, month, com.macerce.switchguard.api.TuyaLocal.liveIds())
        val gen = ++tuyaPowerGen
        plan.nextInMs?.let { delay -> scheduler.postDelayed(delay) { if (gen == tuyaPowerGen) tuyaPowerTick(clock.elapsed()) } }
        if (plan.ids.isEmpty()) return
        tuyaPowerBusy = true
        TUYA_IO.execute {
            val result = runCatching { tuya.getStatus(plan.ids) }
            scheduler.post {
                tuyaPowerBusy = false
                repeat((plan.ids.size + 19) / 20) { tuyaPower.spent(month) }
                if (!running || !store.hasTuya) return@post
                result.onFailure { Log.w(TAG, "Tuya power poll failed: ${it.message}") }
                result.getOrNull()?.let { values ->
                    var changed = false
                    val updated = store.snapshots.map { d ->
                        val v = values[d.id]
                        if (d.cloud != Cloud.TUYA || v == null) d
                        else TuyaParser.apply(d, v, tuya.scalesFor(d.id)).also { if (it != d) changed = true }
                    }
                    if (changed) process(updated)
                }
                tuyaPowerTick(clock.elapsed())
            }
        }
    }

    /** Ana pencere öne geldi: mesajlar gelmiyorsa açık prizlerin gücü hemen okunsun, sayaç kayıtları tazelensin. */
    fun onAppFront() = scheduler.post {
        if (!running) return@post
        tuyaPower.kick()
        tuyaPowerTick(clock.elapsed())
        tuyaCounterTick(clock.elapsed(), soon = true)
    }

    /** Cihaz sayacı (add_ele) kayıtlarının buluttan en son ne zaman alındığı (elapsed). */
    private var tuyaCounterAt = 0L
    private var tuyaCounterBusy = false

    /**
     * Enerji ölçen Tuya cihazlarının sayaç bildirimlerini bulut cihaz günlüğünden alır (saatte bir; pencere açılınca
     * 5 dakikadan eskiyse hemen). Raporlar bunlarla hesaplanır; bilgisayarın o sırada açık olup olmadığı önemsizdir.
     */
    // ------------------------------------------------ eWeLink cihaz sayaçları (telefon 2.77–2.78)

    /** eWeLink güç ölçerlerin son sayaç okumaları (bkz. [com.macerce.switchguard.core.EwelinkCounter]); motor thread'inde. */
    private val ewelinkMarks: MutableMap<String, com.macerce.switchguard.core.EwelinkCounter.Mark> by lazy {
        com.macerce.switchguard.core.EwelinkCounter.fromJson(runtime.ewelinkCounterMarks).toMutableMap()
    }
    private var ewelinkCounterAt = 0L
    private var ewelinkCounterBusy = false

    /** Cihazın enerji sayacı okundu (bulut iletisi, yerel duyuru ya da saatlik sorgu): aradaki tüketim sayaç kaydı olur. */
    private fun ewelinkCounterMark(deviceId: String, params: org.json.JSONObject?, time: Long = clock.wall()) {
        val mark = com.macerce.switchguard.core.EwelinkCounter.mark(params, time) ?: return
        val prev = ewelinkMarks[deviceId]
        if (prev != null && time <= prev.time) return
        if (prev != null && prev.raw == mark.raw && prev.month == mark.month && time - prev.time < EWELINK_COUNTER_MS) return
        val readings = com.macerce.switchguard.core.EwelinkCounter.readings(prev, mark)
        ewelinkMarks[deviceId] = mark
        runtime.ewelinkCounterMarks = com.macerce.switchguard.core.EwelinkCounter.toJson(ewelinkMarks)
        // Tüketim olmasa da okuma, sayacın bu ana kadar doğrulandığını kaydeder (rapor kapsaması).
        if (readings.isNotEmpty() || prev != null) metrics.addCounter(deviceId, readings, time)
    }

    /** eWeLink güç ölçerlerin sayacı saatte bir buluttan okunur (pencere gizliyken canlı güç istenmez). */
    private fun ewelinkCounterTick(wall: Long) {
        if (ewelinkCounterBusy || authFailed || !store.isLoggedIn) return
        if (ewelinkCounterAt != 0L && wall - ewelinkCounterAt < EWELINK_COUNTER_MS) return
        val ids = store.snapshots.filter { it.cloud == Cloud.EWELINK && it.hasEnergy && it.online && it.parentId == null }.map { it.id }
        ewelinkCounterAt = wall
        requestSpmHistory()
        if (ids.isEmpty()) return
        ewelinkCounterBusy = true
        EWELINK_IO.execute {
            val read = ids.mapNotNull { id ->
                runCatching { id to client.getDeviceParams(id) }.onFailure { Log.w(TAG, "eWeLink counter read failed for $id: ${it.message}") }.getOrNull()
            }
            scheduler.post {
                ewelinkCounterBusy = false
                val now = clock.wall()
                for ((id, params) in read) ewelinkCounterMark(id, params, now)
            }
        }
    }

    /** SPM günlük geçmiş isteği: cihaz → kanal yanıtları (4'ü de gelince işlenir). */
    private val spmRound = HashMap<String, Array<String?>>()
    private var spmRequestedAt = 0L

    /** SPM-4Relay'lerden 180 günlük günlük enerji geçmişini ister (bkz. [com.macerce.switchguard.core.SpmHistory]). */
    private fun requestSpmHistory() {
        val now = clock.wall()
        if (!socket.ready || now - spmRequestedAt < 10 * 60_000L) return
        // SPM-Main'e 32 röle birimi (128 kanal) bağlanabilir; apikey'ler cihaz listesiyle gelir.
        val units = store.snapshots.filter {
            it.cloud == Cloud.EWELINK && it.uiid == com.macerce.switchguard.core.SpmHistory.UIID && it.online &&
                com.macerce.switchguard.api.EwelinkClient.deviceApiKeys.containsKey(it.id)
        }
        if (units.isEmpty()) return
        spmRequestedAt = now
        // Ana birim art arda gelen istekleri kaçırıyor: kanallar 1,5 sn, birimler 8 sn arayla; yanıtsız kanal 30 sn sonra yeniden.
        units.forEachIndexed { i, d ->
            spmRound[d.id] = arrayOfNulls(com.macerce.switchguard.core.SpmHistory.CHANNELS)
            val base = i * 8_000L
            for (ch in 0 until com.macerce.switchguard.core.SpmHistory.CHANNELS) {
                scheduler.postDelayed(base + ch * 1_500L) { sendSpmRequest(d.id, ch) }
                scheduler.postDelayed(base + 30_000L + ch * 1_500L) { if (spmRound[d.id]?.get(ch) == null) sendSpmRequest(d.id, ch) }
            }
        }
    }

    private fun sendSpmRequest(deviceId: String, channel: Int) {
        if (!socket.ready || spmRound[deviceId] == null) return
        val apikey = com.macerce.switchguard.api.EwelinkClient.deviceApiKeys[deviceId] ?: return
        socket.sendUpdate(apikey, deviceId, org.json.JSONObject().put("getKwh_0$channel", 2))
    }

    private fun applySpmHistory(event: WsEvent.Config) {
        val round = spmRound[event.deviceId] ?: return
        var got = false
        for (ch in round.indices) event.config.optString("kwhHistories_0$ch").takeIf { it.isNotEmpty() }?.let { round[ch] = it; got = true }
        if (!got || round.any { it == null }) return
        spmRound.remove(event.deviceId)
        val channels = round.map { com.macerce.switchguard.core.SpmHistory.parse(it) ?: return }
        val now = clock.wall()
        val all = org.json.JSONObject(runtime.spmHistory ?: "{}")
        // Toplam cihaz kimliğine, her kanal kendi sayaç kimliğine ("id#kanal") yazılır.
        val meters = listOf(event.deviceId to com.macerce.switchguard.core.SpmHistory.sum(channels)) +
            channels.mapIndexed { ch, days -> com.macerce.switchguard.core.SpmHistory.meterId(event.deviceId, ch) to days }
        for ((meter, days) in meters) {
            val mine = all.optJSONObject(meter)
            val recorded = HashMap<Long, Double>()
            mine?.optJSONObject("days")?.let { o -> for (k in o.keys()) k.toLongOrNull()?.let { recorded[it] = o.optDouble(k) } }
            val lastSync = mine?.optLong("sync")?.takeIf { it > 0 }
            val result = com.macerce.switchguard.core.SpmHistory.readings(days, now, recorded, lastSync)
            metrics.addCounter(meter, result.readings, now)
            val daysJson = org.json.JSONObject()
            for ((k, v) in result.recorded) if (v > 0) daysJson.put(k.toString(), v)
            all.put(meter, org.json.JSONObject().put("sync", now).put("days", daysJson))
            if (meter == event.deviceId) Log.w(TAG, "SPM history $meter: today=${days[0]} kWh, ${result.readings.size} rows")
        }
        runtime.spmHistory = all.toString()
    }

    private fun tuyaCounterTick(now: Long, soon: Boolean = false, force: Boolean = false) {
        if (tuyaBlocked || tuyaCounterBusy || !store.hasTuya) return
        val every = when {
            force -> TUYA_COUNTER_FORCE_MS
            soon -> TUYA_COUNTER_SOON_MS
            else -> TUYA_COUNTER_MS
        }
        if (tuyaCounterAt != 0L && now - tuyaCounterAt < every) return
        val ids = store.snapshots.filter { it.cloud == Cloud.TUYA && it.hasEnergy }.map { it.id }
        if (ids.isEmpty()) return
        tuyaCounterAt = now
        tuyaCounterBusy = true
        TUYA_IO.execute {
            try {
                for (id in ids) {
                    runCatching {
                        val wall = clock.wall()
                        val oldest = wall - TUYA_LOG_KEEP_MS
                        // Bulut kayıtları birkaç saniye geç düşebilir: biraz geriden başlanır, aynı kayıt iki kez yazılmaz.
                        val from = maxOf(oldest, (metrics.counterSyncedUntil(id) ?: oldest) - TUYA_COUNTER_OVERLAP_MS)
                        metrics.addCounter(id, tuya.counterReadings(id, from, wall), wall)
                    }.onFailure { Log.w(TAG, "Tuya counter sync failed for $id: ${it.message}") }
                }
            } finally {
                scheduler.post { tuyaCounterBusy = false }
            }
        }
    }

    private fun scheduleTuyaReconnect(rejected: Boolean) {
        val delays = longArrayOf(5_000, 15_000, 30_000, 60_000, 120_000, 300_000)
        val delay = if (rejected) TUYA_BLOCKED_MS else delays[tuyaReconnectAttempt.coerceAtMost(delays.size - 1)]
        tuyaReconnectAttempt++
        tuyaNextConnectAt = clock.elapsed() + delay
        scheduler.postDelayed(delay + 50) { tick() }
    }

    /** Bilgiler değişti ya da kullanıcı yeniden denedi: baştan bağlan. */
    private fun resetTuya() {
        tuyaSocket.close()
        tuyaBlocked = false
        tuyaWarned = false
        tuyaReconnectAttempt = 0
        tuyaNextConnectAt = 0
        tuyaReadySince = 0
        tuyaFailover.reset()
        lastTuyaSyncAt = 0
        tuyaTick(clock.elapsed())
    }

    private fun syncTuya(discoverShared: Boolean = false) {
        val previousSync = lastTuyaSyncAt
        lastTuyaSyncAt = clock.elapsed()
        if (!store.hasTuya) return
        try {
            val fetched = if (discoverShared) tuya.getDevices(discoverShared = true) else tuya.getDevices()
            // Soket önceki senkrondan beri hep açıktıysa, senkronun bulduğu her aç/kapa ya da bağlantı değişikliği
            // soketten gelmiş olmalıydı; gelmediyse mesajlar başka bir cihaza gidiyor (Failover, telefon 2.35).
            if (tuyaSocket.ready && previousSync != 0L && tuyaReadySince in 1..previousSync) {
                val known = store.snapshots.filter { it.cloud == Cloud.TUYA }
                if (tuyaFailover.onSync(TuyaListenerCheck.missed(known, fetched.filterNot { tuya.isShared(it.id) }))) {
                    Log.w(TAG, "Tuya: changes found only by sync; another device seems to receive the messages")
                    host.notify(strings()["tuya_standby_notice"], null)
                }
            }
            // Kilit: son açma yöntemi senkronda kaybolmasın; senkronda değişen alarm/zil değeri olaydır (ilk yükleme değil).
            val knownTuya = store.snapshots.filter { it.cloud == Cloud.TUYA }
            val carried = com.macerce.switchguard.core.TuyaLock.carry(knownTuya, fetched)
            val knownById = knownTuya.associateBy { it.id }
            replaceCloud(Cloud.TUYA, carried)
            carried.forEach { d -> lockAlerts(d, com.macerce.switchguard.core.TuyaLockEvents.sync(knownById[d.id]?.lock, d.lock)) }
            tuyaSyncRetryAttempt = 0
            tuyaBlocked = false
            tuyaWarned = false
            when {
                tuyaSocket.ready && tuyaFailover.standby -> setTuyaState(ConnState.POLLING, strings()["tuya_standby_detail"], synced = true)
                tuyaSocket.ready -> setTuyaState(ConnState.LIVE, synced = true)
                else -> setTuyaState(ConnState.POLLING, tuyaIssue, synced = true)
            }
        } catch (e: TuyaExpiredException) {
            onTuyaBlocked(strings()["tuya_expired"])
        } catch (e: TuyaAuthException) {
            onTuyaBlocked(strings()["tuya_auth_error"])
        } catch (e: IOException) {
            // Mesaj servisi canlıyken tek bir HTTP hatası izlemeyi durdurmaz (bkz. retrySyncSoon).
            if (tuyaSocket.ready) retryTuyaSyncSoon(e) else setTuyaState(ConnState.NO_INTERNET)
        } catch (e: Exception) {
            Log.w(TAG, "Tuya sync failed", e)
            setTuyaState(ConnState.ERROR, e.message.orEmpty())
        }
    }

    /** [retrySyncSoon]'un Tuya karşılığı: mesaj servisi canlıyken başarısız senkron kısa aralıklarla yeniden denenir. */
    private fun retryTuyaSyncSoon(cause: Exception) {
        val delay = SYNC_RETRY_MS[tuyaSyncRetryAttempt.coerceAtMost(SYNC_RETRY_MS.size - 1)]
        tuyaSyncRetryAttempt++
        Log.w(TAG, "Tuya sync failed while live (${cause.javaClass.simpleName}); retrying in ${delay / 1000}s")
        scheduler.postDelayed(delay) { if (running && tuyaSocket.ready) syncTuya() }
    }

    /** İzleme fiilen durdu: durumu göster, bir kez bildirim ver. */
    private fun onTuyaBlocked(text: String) {
        tuyaBlocked = true
        tuyaSocket.close()
        setTuyaState(ConnState.ERROR, text)
        if (!tuyaWarned) {
            tuyaWarned = true
            host.notify(text, null)
        }
    }

    private fun applyTuya(event: TuyaEvent) {
        // Bağlantı kopukken biriken ve son okumadan eski olaylar zaten okunan duruma dahildir.
        if (event.time != 0L && event.time < tuya.syncServerTime) return
        val list = store.snapshots
        val before = list.firstOrNull { it.id == event.deviceId && it.cloud == Cloud.TUYA } ?: return
        val after = when (event) {
            is TuyaEvent.Properties -> TuyaParser.apply(before, event.values, tuya.scalesFor(event.deviceId))
            is TuyaEvent.Online -> before.copy(online = event.online)
        }
        // Canlı ileti: kilidin alarm/zil/açma talebi (ilk görülüşte değil; bkz. TuyaLockEvents).
        val lockEvents = if (event is TuyaEvent.Properties) com.macerce.switchguard.core.TuyaLockEvents.live(before.lock, event.values) else emptyList()
        if (after == before && lockEvents.isEmpty()) return
        if (after != before) process(list.map { if (it.id == after.id) after else it })
        lockAlerts(after, lockEvents)
        if (after.switches != before.switches) tuyaPower.kick()
        setTuyaState(ConnState.LIVE, synced = true)
    }

    /** Kilit olayları (telefondaki MonitorService.lockAlerts): günlük + bildirim; kritik olan cihaz izleniyorsa alarm. */
    private fun lockAlerts(device: DeviceSnapshot, events: List<com.macerce.switchguard.core.LockEvent>) {
        if (events.isEmpty()) return
        val monitored = device.id in store.monitoredIds()
        for (e in events) {
            val text = com.macerce.switchguard.ui.lockEventText(com.macerce.switchguard.ui.DesktopContext, e, device.name)
            val critical = e.severity == com.macerce.switchguard.core.LockSeverity.CRITICAL
            runCatching { log.add(device.id, device.name, EventKind.LOCK, text, if (critical && monitored) AlertAction.ALARM.name else AlertAction.NOTIFY.name) }
            if (critical && monitored) host.showAlarm(listOf(text), null) else host.notify(text, null, title = device.name)
        }
    }

    private fun process(current: List<DeviceSnapshot>) {
        val wall = clock.wall()
        // Bekleme süresi dolmuş kopmalar önce verilir: cihaz bu arada geri geldiyse (uygulama kapalıydı, tick
        // gecikti) sıra "koptu → geldi" olur, uzun kopma "kısa kopma" sayılıp yutulmaz.
        grace.due(wall).forEach { dispatch(it, store.rulesFor(it.deviceId).actionFor(it.eventType)) }
        val previous = store.snapshots.associateBy { it.id }
        // Otomasyonlar grupları da cihaz sayar: grubun durumu üyelerinden türetilir.
        val helpers = store.helpers
        val previousAuto = store.rulesSnapshots(store.snapshots, helpers).associateBy { it.id }
        store.snapshots = current
        runCatching { metrics.record(previous, current, wall) }.onFailure { Log.w(TAG, "metrics write failed; continuing", it) }
        val changes = ChangeDetector.detect(previous, current.associateBy { it.id }, store.monitoredIds())
        changes.forEach(::handle)
        runAutomations(automations.onStates(previousAuto, store.rulesSnapshots(current, helpers).associateBy { it.id }, store.engineAutomations(current), wall, env()))
        persistRuntime()
        heartbeat(wall)
    }

    /** Anlık görüntü değişikliğini ölçüm günlüğüne yazar; yazılamazsa yalnızca günlüğe not düşülür. */
    private fun recordMetrics(previous: Map<String, DeviceSnapshot>, current: List<DeviceSnapshot>) {
        runCatching { metrics.record(previous, current, clock.wall()) }.onFailure { Log.w(TAG, "metrics write failed; continuing", it) }
    }

    /** Önceki çalışmadan kalan bekleyen işleri yükler; motor kurulurken iş parçacığının ilk işi olarak çalışır. */
    private fun restoreRuntime() {
        grace = OfflineGrace.fromJson(runtime.grace)
        outage = OutageWatch.fromJson(runtime.outage)
        automations.restore(runtime.automationState, store.engineAutomations())
        reminders = AlarmReminders.fromJson(runtime.reminders)
        if (store.monitoringEnabled) reportGap(clock.wall())
    }

    /**
     * Önceki çalışma beklenmedik şekilde bittiyse (bilgisayar kapandı, uygulama kapatıldı ya da çöktü) aradaki
     * süreyi geçmişe yazar ve bildirir: o sürede olan değişiklikler kaçırılmış olabilir.
     */
    private fun reportGap(wall: Long) {
        MonitorGap.detect(runtime.lastAliveAt, runtime.cleanStop, wall)?.let { (from, to) ->
            val args = EventArgs.MonitorGap(from, to)
            val s = strings()
            val text = args.render(s["app_name"], eventStrings)
            Log.w(TAG, "monitoring gap ${(to - from) / 1000}s")
            host.notify(text, null, title = s["notif_monitor_title"])
            record("", s["app_name"], EventKind.MONITOR_GAP, text, AlertAction.NOTIFY.name, args)
        }
    }

    private var secretsWarned = false

    /** Kayıtlı anahtarlar bu bilgisayarda çözülemedi (ör. ayarlar başka bilgisayardan kopyalandı): bir kez söylenir. */
    private fun checkSecrets() {
        if (secretsWarned || !store.secretsUnreadable) return
        secretsWarned = true
        Log.w(TAG, "stored secrets can't be decrypted")
        val s = strings()
        host.notify(s["desktop_secrets_unreadable"], null, title = s["notif_monitor_title"])
    }

    /** İzleme uzun süre kör kalınca (internet/bulut/oturum) bir kez uyarır, düzelince bildirir. */
    private fun checkBlind(wall: Long) {
        val connection = LiveState.connection.value
        val blind = connection.state in BLIND_STATES
        val s = strings()
        when (val signal = blindWatch.update(blind, wall, store.blindAlertMin * 60_000L)) {
            is BlindWatch.Signal.Blind -> {
                val args = EventArgs.MonitorBlind(signal.since)
                val text = args.render(s["app_name"], eventStrings)
                // Oturum düşmesinin kendi kalıcı uyarısı zaten var; ikinci uyarı gürültü olur.
                if (connection.state != ConnState.AUTH_ERROR) {
                    host.monitorBlind(listOf(text, connection.detail, s["desktop_blind_hint"]).filter { it.isNotEmpty() }.joinToString("\n"))
                }
                record("", s["app_name"], EventKind.MONITOR_BLIND, text, AlertAction.NOTIFY.name, args)
            }
            is BlindWatch.Signal.Recovered -> {
                val args = EventArgs.MonitorRestored(signal.from, signal.to)
                val text = args.render(s["app_name"], eventStrings)
                host.clearBlind()
                host.notify(text, null, title = s["notif_monitor_title"])
                record("", s["app_name"], EventKind.MONITOR_BLIND, text, AlertAction.NOTIFY.name, args)
            }
            null -> Unit
        }
    }

    /**
     * Masaüstü: günlük özet (telefonda AlarmManager + SummaryReceiver). Özet saati geçtiyse ve o zamanın özeti
     * gönderilmediyse gönderilir; bilgisayar o saatte uyuyorduysa uyanınca en çok [DailySummary.LATE_MS] geç. Ayar
     * değişince o anki zaman gönderilmiş sayılır: telefondaki gibi saat bugün geçtiyse ilk özet yarın gelir.
     */
    private fun checkSummary(wall: Long) {
        val key = if (store.dailySummaryEnabled) "on/${store.dailySummaryMinute}" else "off"
        val due = DailySummary.dueAt(wall, store.dailySummaryMinute)
        if (runtime.summaryKey != key) {
            runtime.summaryKey = key
            runtime.summarySentFor = due
            return
        }
        if (!store.dailySummaryEnabled || runtime.summarySentFor >= due) return
        runtime.summarySentFor = due
        if (wall - due > DailySummary.LATE_MS) return
        val lines = runCatching { DailySummary.build(store, metrics, strings(), wall) }
            .onFailure { Log.w(TAG, "summary failed", it) }.getOrNull() ?: return
        host.notify(lines.joinToString("\n"), null, title = strings()["summary_title"])
    }

    private var lastHeartbeatAt = 0L

    /** "Canlıyım" işareti; diske dakikada en çok bir kez yazılır. */
    private fun heartbeat(wall: Long, force: Boolean = false) {
        if (!force && wall - lastHeartbeatAt < HEARTBEAT_MS) return
        lastHeartbeatAt = wall
        runtime.lastAliveAt = wall
    }

    /** Uygulama beklenmedik şekilde kapanırsa kaldığı yerden devam edebilsin. */
    private fun persistRuntime() {
        runtime.grace = grace.toJson()
        runtime.outage = outage.toJson()
        runtime.automationState = automations.saveState()
        runtime.reminders = reminders.toJson()
    }

    // ---------------------------------------------------------------- otomasyon

    /**
     * SPM gibi cihazlar kanal gücünü yalnızca istenince (uiActive) ve kısa süre gönderir. Kanal gücü
     * otomasyonunun kanalı açıkken istek yenilenir. Veri uzun süre gelmezse bir kez uyarılır; aksi halde
     * son değer ekranda donar ve güç düşmesi hiç fark edilmez.
     */
    private fun keepChannelPowerLive(wall: Long) {
        val byId = store.snapshots.associateBy { it.id }
        // Tuya prizleri gücü kendiliğinden bildirir; istek yalnızca eWeLink için (bkz. [LivePower], telefon 2.75).
        val rules = store.engineAutomations()
        // Pencere öndeyken cihaz listesi / bekleme ekranı görünür: açık güç ölçerlerin gücü de canlı istenir
        // (telefonda ana ekran ve widget'lar). Pencere gizliyken yalnız gücü okuyan kurallar için.
        val shown = if (!appInFront && !standbyShown) emptySet() else byId.values.filter { it.hasEnergy }.map { it.id }.toSet()
        val watched = com.macerce.switchguard.core.LivePower.watched(rules, byId, shown)
        val ids = watched.map { it.id }.toSet()
        // "Veri gelmiyor" uyarısı yalnız gücü okuyan kural varsa.
        val ruleIds = if (shown.isEmpty()) ids else com.macerce.switchguard.core.LivePower.watched(rules, byId).map { it.id }.toSet()
        // Kanal kapanınca sıfırlanır; tekrar açılınca veri beklemesi baştan başlar.
        liveEnergyRequestedAt.keys.retainAll(ids)
        powerStaleWarned.retainAll(ids)
        for (d in watched) {
            val requested = liveEnergyRequestedAt[d.id]
            // WebSocket hazırken eWeLink uygulaması gibi 60 sn'lik istek 50 sn'de bir (istek sınırına sayılmaz); değilse REST.
            val refresh = if (socket.ready) LIVE_ENERGY_WS_REFRESH_MS else LIVE_ENERGY_REFRESH_MS
            if (requested == null || wall - requested >= refresh) {
                if (requested == null) channelPowerSeenAt[d.id] = wall
                liveEnergyRequestedAt[d.id] = wall
                try {
                    client.requestLiveEnergy(d, if (socket.ready) LIVE_ENERGY_WS_SECONDS else LIVE_ENERGY_SECONDS)
                } catch (e: Exception) {
                    Log.w(TAG, "uiActive failed for ${d.id}", e)
                }
            }
            val seen = channelPowerSeenAt[d.id] ?: wall
            if (d.id in ruleIds && wall - seen >= POWER_STALE_MS && powerStaleWarned.add(d.id)) {
                val text = EventArgs.PowerStale.render(d.name, eventStrings)
                Log.w(TAG, "no channel power from ${d.id} for ${(wall - seen) / 1000}s")
                host.notify(text, null)
                record(d.id, d.name, EventKind.AUTOMATION, text, AlertAction.NOTIFY.name, EventArgs.PowerStale)
            }
        }
    }

    /** Canlılık adresine son istek (bellekte; uygulama yeniden açılınca hemen bir istek gider). */
    private var heartbeatUrlAt = 0L

    /** İzleme sağlıklıyken (canlı ya da yoklamada) dış canlılık adresine düzenli GET; durursa dış servis haber verir. */
    private fun heartbeatUrlTick(wall: Long) {
        val url = store.heartbeatUrl
        val healthy = running && LiveState.connection.value.state in setOf(ConnState.LIVE, ConnState.POLLING)
        if (!Heartbeat.due(heartbeatUrlAt, wall, store.heartbeatMin, healthy, url)) return
        heartbeatUrlAt = wall
        HOOKS.execute { runCatching { HookClient.ping(url) }.onFailure { Log.w(TAG, "heartbeat url failed: ${it.message}") } }
    }

    /** Alarmı ntfy / webhook ile de bildir (gerçek alarm başlayınca ve kapatılınca); ayrı iş parçacığında. */
    private fun sendHooks(event: AlertHooks.Event, text: String) {
        val ntfy = store.ntfyUrl
        val hook = store.webhookUrl
        if (!Heartbeat.isValidUrl(ntfy) && !Heartbeat.isValidUrl(hook)) return
        val device = deviceName()
        val now = clock.wall()
        HOOKS.execute {
            if (Heartbeat.isValidUrl(ntfy)) runCatching { HookClient.ntfy(ntfy, text, event, device) }.onFailure { Log.w(TAG, "ntfy failed: ${it.message}") }
            if (Heartbeat.isValidUrl(hook)) runCatching { HookClient.webhook(hook, AlertHooks.webhookJson(event, device, text, now)) }
                .onFailure { Log.w(TAG, "webhook failed: ${it.message}") }
        }
    }

    /** Fiziksel düğmeye basıldı (Shelly girişi / HA olayı): o düğmenin kuralları. */
    private fun onButton(deviceId: String, input: Int, press: com.macerce.switchguard.core.ButtonPress) {
        val now = clock.wall()
        runAutomations(automations.onButton(deviceId, input, press, store.snapshotsForRules.associateBy { it.id }, store.engineAutomations(), now, env()))
    }

    private fun runAutomations(fired: List<Automation>) {
        fired.forEach { startRule(it) }
        // Sessizlik uyarısı verilmiş sensörden yeniden veri geliyor: geçmişe tek kayıt (cihaz başına).
        automations.drainSilenceRecovered().map { it.trigger.deviceId }.distinct().forEach { id ->
            val d = store.snapshots.firstOrNull { it.id == id } ?: return@forEach
            record(d.id, d.name, EventKind.AUTOMATION, EventArgs.SensorDataBack.render(d.name, eventStrings), AlertAction.NOTIFY.name, EventArgs.SensorDataBack)
        }
        // Bekleyen adımlar ve "şu olana kadar bekle" (durum değişmiş olabilir).
        runsTick(clock.wall())
        // Süre dolumu, gecikmeli eylem, bekleyen adım, zamanlayıcı ya da saatli şablon varsa tam vaktinde uyan.
        val due = listOfNotNull(
            automations.nextDueAt(store.snapshotsForRules.associateBy { it.id }, store.engineAutomations(), env(), clock.wall()),
            ChatTemplate.nextAt(store.chatTemplates.orEmpty(), runtime.templateRuns, clock.wall()),
            runtime.scriptRuns.filter { !it.queued && it.resumeAt > 0 }.minOfOrNull { it.resumeAt },
            Helpers.nextDueAt(store.helpers),
        ).minOrNull() ?: return
        scheduler.postDelayed((due - clock.wall()).coerceAtLeast(0) + 50) { tick() }
    }

    // ---------------------------------------------------------------- kural çalışmaları

    private var runSeq = 0L
    private fun newRunId() = "${clock.wall()}-${runSeq++}"

    /** Kuralın süren/sıradaki çalışmalarına göre yeni tetiklenişin akıbeti (tetikleyici kopyaları birlikte sayılır). */
    private fun runDecision(a: Automation): RunPolicy.Decision {
        val key = Automation.ruleKey(a.id)
        val mine = runtime.scriptRuns.filter { Automation.ruleKey(it.automationId) == key }
        return RunPolicy.decide(a.mode, a.maxRuns, mine.count { !it.queued }, mine.count { it.queued })
    }

    /** Kural tetiklendi ya da elle başlatıldı: kipine göre başlat, sıraya al ya da yok say. */
    private fun startRule(a: Automation, triggerIndex: Int? = a.triggerIndex, depth: Int = 0) {
        val now = clock.wall()
        val key = Automation.ruleKey(a.id)
        val run = ScriptRunner.start(a, now, newRunId(), triggerIndex, depth)
        when (runDecision(a)) {
            RunPolicy.Decision.SKIP -> {
                TraceLog.record(TraceEntry(Automation.baseId(a.id), now, TraceOutcome.BUSY, trigger = a.triggerIndex))
                return
            }
            RunPolicy.Decision.QUEUE -> {
                runtime.scriptRuns = runtime.scriptRuns + run.copy(queued = true)
                return
            }
            RunPolicy.Decision.START_CANCEL_OTHERS -> runtime.scriptRuns = runtime.scriptRuns.filterNot { Automation.ruleKey(it.automationId) == key }
            RunPolicy.Decision.START -> Unit
        }
        advanceRun(a, run, now)
    }

    /** Elle çalıştır: tetikleyici ve koşullar atlanır. */
    private fun runRuleNow(id: String, depth: Int = 0) {
        val a = store.engineAutomations().firstOrNull { it.id == id } ?: store.automations.firstOrNull { it.id == id } ?: return
        TraceLog.record(TraceEntry(Automation.baseId(a.id), clock.wall(), TraceOutcome.MANUAL))
        startRule(a, triggerIndex = null, depth = depth)
        persistRuntime()
    }

    /** Çalışmayı ilerletir ve çıkan eylemleri uygular; bittiyse sıradaki çalışmayı başlatır. */
    private fun advanceRun(a: Automation, run: ScriptRunner.Run, now: Long = clock.wall()) {
        val devices = store.snapshotsForRules.associateBy { it.id }
        val ctx = automations.condCtx(now, run.triggerIndex)
        val res = ScriptRunner.advance(a, run, now) { set -> set.ok(devices, ctx) }
        // Önce kayıt: eylemler (başka kural, yardımcı) çalışma listesini değiştirebilir.
        runtime.scriptRuns = runtime.scriptRuns.filterNot { it.id == run.id } + listOfNotNull(res.run)
        for (o in res.out) when (o) {
            is ScriptRunner.Out.Do -> execute(a.copy(action = o.action), o.step)
            is ScriptRunner.Out.Start -> {
                traceStep(a, o.step, StepResult.DONE)
                // Sıra karışmasın: başka kural bir sonraki turda başlar.
                scheduler.post { runRuleNow(o.automationId, o.depth) }
            }
            is ScriptRunner.Out.Note -> traceStep(a, o.step, o.result)
        }
        if (res.run == null) startQueued(a)
    }

    /** Kuralın süren çalışması kalmadıysa sıradakini başlatır. */
    private fun startQueued(a: Automation) {
        val key = Automation.ruleKey(a.id)
        val runs = runtime.scriptRuns
        if (runs.any { Automation.ruleKey(it.automationId) == key && !it.queued }) return
        val next = runs.firstOrNull { Automation.ruleKey(it.automationId) == key && it.queued } ?: return
        val now = clock.wall()
        val started = next.copy(queued = false, startedAt = now)
        runtime.scriptRuns = runs.map { if (it.id == next.id) started else it }
        val rule = store.engineAutomations().firstOrNull { it.id == next.automationId } ?: return
        advanceRun(rule, started, now)
    }

    /** Vakti gelen beklemeler ve koşul beklemeleri; kapatılan ya da silinen kuralın çalışması atılır. */
    private fun runsTick(wall: Long) {
        val runs = runtime.scriptRuns
        if (runs.isEmpty()) return
        val byId = store.engineAutomations().associateBy { it.id }
        val base = store.automations.associateBy { it.id }
        fun ruleOf(id: String) = byId[id] ?: base[id]
        val gone = runs.filter { r -> ruleOf(r.automationId)?.enabled != true }
        if (gone.isNotEmpty()) runtime.scriptRuns = runs - gone.toSet()
        val ready = (runs - gone.toSet()).filter { !it.queued && (it.waitingForCondition || it.resumeAt in 1..wall) }
        for (r in ready.sortedBy { it.resumeAt }) {
            val a = ruleOf(r.automationId) ?: continue
            // Bu arada başka bir eylem çalışmayı iptal etmiş olabilir.
            val current = runtime.scriptRuns.firstOrNull { it.id == r.id } ?: continue
            advanceRun(a, current, wall)
        }
    }

    /** Süresi dolan zamanlayıcılar kapanır ("bitti" tetikleyicisi). */
    private fun helperTick(wall: Long) {
        val list = store.helpers
        if (Helpers.expire(list, wall) !== list) helpersNow { Helpers.expire(it, wall) }
    }

    /** Kural izine eylem sonucu ([step] 0 = ilk eylem). */
    private fun traceStep(a: Automation, step: Int, result: StepResult, error: String = "") =
        TraceLog.step(Automation.baseId(a.id), TraceStep(step, result, clock.wall(), error))

    private fun execute(a: Automation, step: Int = 0) {
        fun logMissing(deviceId: String = "") {
            val args = EventArgs.AutoMissing(a.name)
            record(deviceId, a.name, EventKind.AUTOMATION, args.render(a.name, eventStrings), "", args)
            traceStep(a, step, StepResult.MISSING)
        }
        val act = a.action
        when (act.kind) {
            ActionKind.TURN_ON, ActionKind.TURN_OFF, ActionKind.TOGGLE -> {
                if (Helpers.isHelper(act.deviceId)) return executeHelper(a, step)
                if (DeviceGroup.isGroup(act.deviceId)) {
                    val on = when (act.kind) {
                        ActionKind.TURN_ON -> true
                        ActionKind.TURN_OFF -> false
                        // Grubu değiştir: üyelerden biri açıksa hepsini kapat, değilse hepsini aç.
                        else -> store.snapshotsWithGroups.firstOrNull { it.id == act.deviceId }?.switches?.values?.any { it } != true
                    }
                    return executeGroup(a, on, step)
                }
                val target = store.snapshots.firstOrNull { it.id == act.deviceId } ?: return logMissing(act.deviceId)
                val on = when (act.kind) {
                    ActionKind.TURN_ON -> true
                    ActionKind.TURN_OFF -> false
                    else -> target.switches[act.channel] != true
                }
                val sent = sendAutomationSwitch(a.name, target, act.channel, on, attempt = 1, logSuccess = true)
                traceStep(a, step, if (sent) StepResult.DONE else StepResult.FAILED)
            }
            ActionKind.SET_LEVEL -> {
                val target = store.snapshots.firstOrNull { it.id == act.deviceId } ?: return logMissing(act.deviceId)
                val local = store.localDevices.firstOrNull { it.id == target.id }
                LiveState.expected.expect(target.id, act.channel, true, clock.wall())
                val ok = runCatching { LocalLan.trySetLevel(local, act.channel, act.level, act.color) }.getOrDefault(false)
                traceStep(a, step, if (ok) StepResult.DONE else StepResult.FAILED)
                if (ok) record(target.id, target.name, EventKind.AUTOMATION, strings().format("step_level_done", a.name, levelText(act)), "")
                else host.notify(strings().format("step_level_failed", a.name, target.name), null)
            }
            ActionKind.COUNTER_ADD, ActionKind.COUNTER_SET -> {
                if (!Helpers.isHelper(act.deviceId)) return logMissing(act.deviceId)
                executeHelper(a, step)
            }
            ActionKind.START_CYCLE, ActionKind.STOP_CYCLE -> {
                if (!cycleButton(act.deviceId, act.kind == ActionKind.START_CYCLE, a.name)) logMissing()
                else traceStep(a, step, StepResult.DONE)
            }
            ActionKind.RUN_SCENE -> {
                if (ChatTemplate.isTemplate(act.deviceId)) {
                    runTemplate(act.deviceId.removePrefix(ChatTemplate.PREFIX))
                    return traceStep(a, step, StepResult.DONE)
                }
                val scene = store.scenes.firstOrNull { it.id == act.deviceId } ?: return logMissing()
                val (ok, bad) = sceneNow(scene, a.name, Automation.baseId(a.id))
                traceStep(a, step, if (bad == 0) StepResult.DONE else StepResult.FAILED, if (bad == 0) "" else "$ok/${ok + bad}")
            }
            ActionKind.SAVE_STATE -> {
                // Yalnız seçilen cihaz ya da sahnenin cihazları; hedef boşsa hiçbir şey kaydedilmez (asla "tüm hesap").
                val target = act.deviceId
                val only = store.scenes.firstOrNull { it.id == target }?.actions?.map { it.deviceId }?.toSet()
                    ?: setOf(target).takeIf { target.isNotEmpty() && store.snapshots.any { it.id == target } }
                    ?: return logMissing(target)
                val saved = StateSnapshot.capture(store.snapshots, only) { DeviceGroup.isGroup(it) || DeviceCategory.isCategory(it) }
                // Her kuralın kendi kaydı: "geri getir" yalnız aynı kuralın hatırladığına döner.
                runtime.savedStates = runtime.savedStates + (Automation.baseId(a.id) to saved)
                traceStep(a, step, StepResult.DONE, saved.size.toString())
            }
            ActionKind.RESTORE_STATE -> {
                val saved = runtime.savedStates[Automation.baseId(a.id)] ?: runtime.savedStates[a.id]
                if (saved.isNullOrEmpty()) return logMissing()
                val changes = StateSnapshot.changes(saved, store.snapshots.associateBy { it.id })
                if (changes.isEmpty()) return traceStep(a, step, StepResult.DONE, "0")
                val (ok, bad) = sceneNow(Scene("saved-state", a.name, changes), a.name, Automation.baseId(a.id))
                traceStep(a, step, if (bad == 0) StepResult.DONE else StepResult.FAILED, "$ok/${ok + bad}")
            }
            ActionKind.ALARM, ActionKind.NOTIFY -> {
                val source = store.snapshotsForRules.firstOrNull { it.id == a.trigger.deviceId }
                val args = EventArgs.AutoAlert(a.name, source?.name)
                val custom = act.text.takeIf { it.isNotBlank() }?.let { TextTemplate.render(it, templateVars(a, source)) }
                val text = custom ?: args.render(source?.name ?: a.name, eventStrings)
                val action = if (act.kind == ActionKind.ALARM) AlertAction.ALARM else AlertAction.NOTIFY
                val rules = store.rulesFor(a.trigger.deviceId)
                val effective = RuleEngine.effective(action, quiet = quietNow(), critical = store.bypassesQuiet(a.trigger.deviceId) ||
                    // Duman, gaz, CO, arıza: sessiz saatte de alarm.
                    (a.trigger.kind == com.macerce.switchguard.core.TriggerKind.SENSOR_ACTIVE && a.trigger.sensor?.safety == true))
                val sound = rules.soundUri
                // Masaüstü: önce uyarı, sonra geçmiş (bkz. [record]).
                when (effective) {
                    AlertAction.ALARM -> addAlarm(text, sound)
                    AlertAction.NOTIFY -> host.notify(text, sound)
                    AlertAction.IGNORE -> Unit
                }
                record(a.trigger.deviceId, source?.name ?: a.name, EventKind.AUTOMATION, text, effective.name, if (custom == null) args else null)
                traceStep(a, step, if (effective == AlertAction.IGNORE) StepResult.SILENCED else StepResult.DONE)
            }
            ActionKind.SEND -> executeSend(a, step)
            // Akış adımları ScriptRunner'da işlenir; buraya gelmez.
            ActionKind.DELAY, ActionKind.WAIT_UNTIL, ActionKind.IF, ActionKind.REPEAT, ActionKind.STOP, ActionKind.RUN_AUTOMATION -> Unit
        }
    }

    /** Bildirim/gönderim metnindeki yer tutucuların değerleri. */
    private fun templateVars(a: Automation, source: DeviceSnapshot?): TextTemplate.Vars {
        val t = a.trigger
        val value = when {
            source == null -> ""
            t.kind.usesChannelPower -> source.channelPowerOf(t.channel)?.let { formatWattsPlain(it) }
            t.kind.usesWatts -> source.power?.let { formatWattsPlain(it) }
            t.kind.usesSensorValue -> t.sensor?.let { k -> source.sensors[k]?.let { com.macerce.switchguard.desktop.ui.automations.formatSensor(k, it) } }
            t.kind.usesTemp -> runtime.outdoorTemp?.let { plainNumber(it) + " °C" }
            else -> null
        }.orEmpty()
        val now = Date(clock.wall())
        return TextTemplate.Vars(
            rule = a.name,
            device = source?.name.orEmpty(),
            value = value,
            time = DateFormat.getTimeInstance(DateFormat.SHORT).format(now),
            date = DateFormat.getDateInstance(DateFormat.SHORT).format(now),
        )
    }

    private fun plainNumber(v: Double): String = if (v == Math.floor(v)) v.toLong().toString() else String.format("%.1f", v)

    private fun formatWattsPlain(w: Double) = Math.round(w).toString() + " W"

    private fun levelText(act: AutoAction): String = listOfNotNull(
        act.level?.let { "$it%" },
        act.color?.let { String.format("#%06X", it and 0xFFFFFF) },
    ).joinToString(" · ")

    /** ntfy / webhook / Telegram'a kural metni. Ayarlı değilse adım "yok" sayılır. */
    private fun executeSend(a: Automation, step: Int) {
        val act = a.action
        val target = runCatching { SendTarget.valueOf(act.deviceId) }.getOrNull()
        val source = store.snapshotsForRules.firstOrNull { it.id == a.trigger.deviceId }
        val text = TextTemplate.render(act.text.ifBlank { a.name }, templateVars(a, source))
        val ntfy = store.ntfyUrl
        val hook = store.webhookUrl
        val ready = when (target) {
            SendTarget.NTFY -> Heartbeat.isValidUrl(ntfy)
            SendTarget.WEBHOOK -> Heartbeat.isValidUrl(hook)
            SendTarget.TELEGRAM -> store.telegramToken.isNotEmpty() && store.telegramRecipients.isNotEmpty()
            null -> false
        }
        if (!ready) return traceStep(a, step, StepResult.MISSING)
        val device = deviceName()
        val now = clock.wall()
        HOOKS.execute {
            val error = runCatching {
                when (target) {
                    SendTarget.NTFY -> HookClient.ntfy(ntfy, text, AlertHooks.Event.RULE, device)
                    SendTarget.WEBHOOK -> HookClient.webhook(hook, AlertHooks.webhookJson(AlertHooks.Event.RULE, device, text, now))
                    SendTarget.TELEGRAM -> store.telegramRecipients.forEach { r -> TelegramClient.send(store.telegramToken, r.id, text) }
                    null -> Unit
                }
            }.exceptionOrNull()
            scheduler.post { traceStep(a, step, if (error == null) StepResult.DONE else StepResult.FAILED, error?.message.orEmpty()) }
        }
        record(source?.id.orEmpty(), source?.name ?: a.name, EventKind.AUTOMATION, strings().format("step_send_log", a.name, text), "")
    }

    /** Yardımcıya aç/kapat/değiştir ya da sayaç eylemi (ağ yok: hemen). */
    private fun executeHelper(a: Automation, step: Int) {
        val act = a.action
        val now = clock.wall()
        if (store.helpers.none { it.deviceId == act.deviceId }) {
            val args = EventArgs.AutoMissing(a.name)
            record(act.deviceId, a.name, EventKind.AUTOMATION, args.render(a.name, eventStrings), "", args)
            return traceStep(a, step, StepResult.MISSING)
        }
        helpersNow { list ->
            list.map { h ->
                if (h.deviceId != act.deviceId) h else when (act.kind) {
                    ActionKind.TURN_ON -> Helpers.switch(h, true, now)
                    ActionKind.TURN_OFF -> Helpers.switch(h, false, now)
                    ActionKind.TOGGLE -> Helpers.switch(h, !h.on, now)
                    ActionKind.COUNTER_ADD -> Helpers.count(h, add = act.count)
                    ActionKind.COUNTER_SET -> Helpers.count(h, set = act.count)
                    else -> h
                }
            }
        }
        traceStep(a, step, StepResult.DONE)
    }

    /**
     * Otomasyonun grup eylemi: değişmesi gereken her üyeye komut gider. Hepsi giderse grup adıyla
     * tek satır yazılır; gidemeyen her üye kendi adıyla ayrı kayda düşer ve yeniden denenir.
     */
    private fun executeGroup(a: Automation, on: Boolean, step: Int = 0) {
        val group = store.groups.firstOrNull { it.deviceId == a.action.deviceId }
        if (group == null) {
            val args = EventArgs.AutoMissing(a.name)
            record(a.action.deviceId, a.name, EventKind.AUTOMATION, args.render(a.name, eventStrings), "", args)
            traceStep(a, step, StepResult.MISSING)
            return
        }
        var allSent = true
        val (targets, kept) = busyState.split(group.targets(store.snapshots.associateBy { it.id }, on), Automation.baseId(a.id))
        noteKept(kept, toast = false)
        for ((device, channel) in targets) {
            if (!sendAutomationSwitch(a.name, device, channel, on, attempt = 1, logSuccess = false)) allSent = false
        }
        traceStep(a, step, if (allSent) StepResult.DONE else StepResult.FAILED)
        if (allSent) {
            val args = EventArgs.AutoSwitch(a.name, 0, false, on)
            record(group.deviceId, group.name, EventKind.AUTOMATION, args.render(group.name, eventStrings), "", args)
        }
    }

    /**
     * Otomasyonun tek cihaz/kanal komutu. Gidemezse cihazın kendi adıyla kayda düşer ve [AutoRetry]
     * ile yeniden denenir; denemeler bitince "açılmadı/kapanmadı" bildirimi verilir.
     */
    private fun sendAutomationSwitch(
        automation: String, device: DeviceSnapshot, channel: Int, on: Boolean, attempt: Int, logSuccess: Boolean, logId: Long = 0L,
    ): Boolean {
        val token = retries.begin(device.id, channel)
        val args = EventArgs.AutoSwitch(automation, channel, device.isMultiChannel, on, attempt = attempt)
        // Komut takibi: aynı komutun denemeleri ve sonucu geçmişte tek satırda güncellenir.
        fun track(a: EventArgs.AutoSwitch, action: String): Long = runCatching {
            val text = a.render(device.name, eventStrings)
            if (logId > 0 && log.update(logId, text, a, clock.wall(), action)) logId
            else log.add(device.id, device.name, EventKind.AUTOMATION, text, action, a)
        }.onFailure { Log.w(TAG, "event history write failed (automation, device '${device.id}'); continuing", it) }.getOrDefault(0L)
        return try {
            // Otomasyonun yaptığı değişiklik alarm çaldırmasın.
            LiveState.expected.expect(device.id, channel, on, clock.wall())
            controlSwitch(device, channel, on)
            if (logSuccess || attempt > 1) track(args, "")
            true
        } catch (e: Exception) {
            val error = e.message.orEmpty()
            Log.w(TAG, "automation \"$automation\": ${device.name} (${device.id}) ch$channel -> ${if (on) "ON" else "OFF"} " +
                "attempt $attempt failed, online=${device.online}: $error", e)
            val retrying = retries.failed(automation, device.id, channel, on, attempt, clock.wall(), token, logId)
            val failedArgs = args.copy(error = error, retrying = retrying)
            val text = failedArgs.render(device.name, eventStrings)
            // Masaüstü: önce uyarı, sonra geçmiş (bkz. [record]).
            if (retrying) scheduleRetry() else host.notify(text, null)
            val id = track(failedArgs, if (retrying) "" else AlertAction.NOTIFY.name)
            if (retrying) retries.attachLog(device.id, channel, id)
            false
        }
    }

    /** Vakti gelen otomasyon yeniden denemeleri; cihaz bu arada istenen duruma geldiyse deneme bırakılır. */
    private fun retryTick(wall: Long) {
        if (!running) return
        for (p in retries.due(wall)) {
            val device = store.snapshots.firstOrNull { it.id == p.deviceId } ?: continue
            if (device.switches[p.channel] == p.on) continue
            sendAutomationSwitch(p.automation, device, p.channel, p.on, p.attempt, logSuccess = true, logId = p.logId)
        }
    }

    /** Kullanıcı geçmişten bekleyen yeniden denemeyi iptal etti (kayıt arayüzde güncellenir). */
    fun cancelRetry(deviceId: String, channel: Int) = scheduler.post { retries.cancel(deviceId, channel) }

    /** Sıradaki denemeyi zamanında yapar (döngü [LOOP_MS]'de bir de bakar; fazladan uyanma zararsızdır). */
    private fun scheduleRetry() {
        val due = retries.nextDueAt() ?: return
        scheduler.postDelayed((due - clock.wall()).coerceAtLeast(0) + 50) { retryTick(clock.wall()) }
    }

    private fun handle(change: Change) {
        val wall = clock.wall()
        if (change is Change.Connection) runtime.markOffline(change.deviceId, if (change.to) null else wall)
        // Komutu gidemeyen cihaz geri geldi: beklemeden yeniden dene.
        if (change is Change.Connection && change.to && retries.cameOnline(change.deviceId, wall)) {
            scheduler.post { retryTick(clock.wall()) }
        }
        if (change is Change.Switch) cycleManualCheck(change)
        if (LiveState.expected.consume(change, wall)) {
            // Döngünün yaptığı aç/kapa ayrı satır olmaz; döngünün tek satırlık özetine sayılır.
            if (!(change is Change.Switch && cycleCaused(change, wall))) {
                record(change.deviceId, change.name, EventKind.USER, change.describe(labels), "", change.toArgs())
            }
            return
        }
        val action = store.rulesFor(change.deviceId).actionFor(change.eventType)

        if (change is Change.Connection) {
            // Yazılım güncellemesinde yeniden başlama: güncelleme süresi boyunca bekletilir (dönerse olay yazılmaz).
            val updateWait = com.macerce.switchguard.core.FirmwareUpdates.updatingUntil(change.deviceId, wall)?.let { it - wall } ?: 0L
            val waitMs = maxOf(store.offlineGraceSec * 1000L, updateWait)
            if (!change.to && waitMs > 0 && action != AlertAction.IGNORE) {
                grace.hold(change, wall, waitMs)
                scheduler.postDelayed(waitMs + 50) { tick() }
                return
            }
            if (change.to && grace.cameBack(change.deviceId, wall)) {
                record(change.deviceId, change.name, EventKind.SHORT_DROP, eventStrings.shortDrop(change.name), AlertAction.IGNORE.name, EventArgs.ShortDrop)
                return
            }
            if (change.to) when (val o = outage.onOnline(change.deviceId, wall)) {
                // Kesinti kararı beklenirken geri geldi: kopma ve dönüş olağan yoldan.
                is OutageWatch.Online.Release -> deliver(o.held.change, o.held.action)
                is OutageWatch.Online.Restored -> {
                    onPowerRestored(o.from, o.to)
                    deliverQuietly(change)
                    return
                }
                OutageWatch.Online.Absorbed -> {
                    deliverQuietly(change)
                    return
                }
                OutageWatch.Online.Pass -> Unit
            }
        }
        dispatch(change, action)
    }

    /**
     * Kopmalar kesinti algılaması için bekletilsin mi. Bilgisayar cihazlarla aynı elektrikte ve prizdeyse elektrik
     * vardır: bekletmeden hemen alarm (90 sn gecikme olmaz).
     */
    private fun outageDetectNow(): Boolean =
        store.outageDetect && !(store.samePower && onAcPower() == true)

    /** Kopmalar önce elektrik kesintisi algılamasından geçer (bkz. [OutageWatch]). */
    private fun dispatch(change: Change, action: AlertAction) {
        if (change is Change.Connection && !change.to) {
            val wall = clock.wall()
            when (val o = outage.offer(change, action, wall, store.monitoredIds().size, outageDetectNow())) {
                is OutageWatch.Offer.Hold -> {
                    scheduler.postDelayed((o.dueAt - wall).coerceAtLeast(0) + 50) { tick() }
                    return
                }
                OutageWatch.Offer.Absorbed -> {
                    deliverQuietly(change)
                    return
                }
                OutageWatch.Offer.Pass -> Unit
            }
        }
        deliver(change, action)
    }

    private fun deliver(change: Change, action: AlertAction) {
        val rules = store.rulesFor(change.deviceId)
        val effective = RuleEngine.effective(action, quiet = quietNow(), critical = store.bypassesQuiet(change.deviceId))
        val text = change.describe(labels)
        val sound = rules.soundUri
        // Masaüstü: önce uyarı, sonra geçmiş (bkz. [record]).
        when (effective) {
            AlertAction.ALARM -> {
                addAlarm(text, sound)
                // Hatırlatma kapalıyken kayıt tutulmaz: sonradan açılınca eski olaylar birden çalmasın.
                if (store.reminderMin > 0) reminders.onAlarm(change, clock.wall())
            }
            AlertAction.NOTIFY -> host.notify(text, sound)
            AlertAction.IGNORE -> Unit
        }
        record(change.deviceId, change.name, change.eventType.name, text, effective.name, change.toArgs())
    }

    /**
     * Alarmı kapatılmış ama düzelmemiş durumlar için hatırlatma (Ayarlar → Alarm). Sessiz saatlerde kritik
     * olmayan cihazın hatırlatması bildirime düşer; o durumda sayaç hemen yeniden kurulur.
     */
    private fun checkReminders(wall: Long) {
        val interval = store.reminderMin * 60_000L
        val monitored = store.monitoredIds()
        // Cihaz izlenmiyorsa ya da o olayın kuralı artık alarm değilse hatırlatma düşer.
        val due = reminders.due(
            store.snapshots.associateBy { it.id }, wall, interval, alarmActive = store.pendingAlarm.isNotEmpty(),
            stillAlarmed = { c -> c.deviceId in monitored && store.rulesFor(c.deviceId).actionFor(c.eventType) == AlertAction.ALARM },
        )
        if (due.isEmpty()) return
        val quiet = quietNow()
        for (r in due) {
            val args = EventArgs.Reminder.of(r)
            val text = args.render(r.change.name, eventStrings)
            val rules = store.rulesFor(r.change.deviceId)
            val effective = RuleEngine.effective(AlertAction.ALARM, quiet, store.bypassesQuiet(r.change.deviceId))
            if (effective == AlertAction.ALARM) addAlarm(text, rules.soundUri) else host.notify(text, rules.soundUri)
            record(r.change.deviceId, r.change.name, EventKind.REMINDER, text, effective.name, args)
        }
        // Hiç alarm çalmadıysa (hepsi bildirime düştü) kapatılacak bir şey yok: hatırlatmalar yeniden kurulur.
        if (store.pendingAlarm.isEmpty()) reminders.onDismiss(wall)
    }

    /**
     * Masaüstü: olayı geçmişe yazar; yazılamazsa (disk dolu, dosya başka programda kilitli, bozuk veritabanı)
     * yalnızca günlüğe not düşülür. Telefonda `SQLiteDatabase.insert` hatayı yutar (-1 döner); burada JDBC fırlatır.
     * Geçmiş hatası alarmı/bildirimi, aynı partideki diğer değişiklikleri, otomasyonları ya da uyku sonrası
     * senkronu asla engellememeli: anlık görüntüler [process]'te önceden kaydedildiği için kaçan değişiklik bir daha
     * fark edilmez. Bu yüzden motor geçmişe yalnızca bu yöntemle yazar ve uyarıyı her zaman önce verir.
     */
    private fun record(deviceId: String, deviceName: String, kind: String, text: String, action: String, args: EventArgs? = null) {
        runCatching { log.add(deviceId, deviceName, kind, text, action, args) }
            .onFailure { Log.w(TAG, "event history write failed ($kind, device '$deviceId'); continuing", it) }
    }

    /**
     * [sound]: olayın cihazına özel ses (yoksa genel ses). [silent]: sessiz test alarmı. Alarm ancak yalnızca sessiz
     * testlerden oluşuyorsa sessiz kalır: gerçek bir olay gelince ses başlar, çalan alarma eklenen sessiz test onu susturmaz.
     */
    private fun addAlarm(text: String, sound: String? = null, silent: Boolean = false, test: Boolean = false) {
        val now = clock.wall()
        if (store.pendingAlarm.isEmpty()) {
            runtime.alarmStartedAt = now
            runtime.silentAlarm = silent
        } else if (!silent) runtime.silentAlarm = false
        // İkinci kişiye haber verme ilk gerçek olaydan sayılır; test alarmı kimseye mesaj göndermez.
        if (!test && runtime.realAlarmAt == 0L) {
            runtime.realAlarmAt = now
            val first = Escalation.firstDelay(store.telegramRecipients, store.telegramStages, store.escalateMin)
            if (store.escalationReady && first != null) scheduler.postDelayed(first * 60_000L + 50) { tick() }
        }
        // ntfy / webhook: test alarmı göndermez.
        if (!test) sendHooks(AlertHooks.Event.ALARM, text)
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(now))
        store.pendingAlarm = store.pendingAlarm + "$time  $text"
        host.showAlarm(store.pendingAlarm, sound, silent = runtime.silentAlarm)
    }

    /** Gönderilemeyen haber vermenin geçmişe yazıldığı alarm: her denemede tekrar yazılmasın. */
    private var escalationFailureLoggedFor = 0L
    private var escalationRetryAt = 0L
    /** Gönderim sürüyor: bir sonraki tick aynı mesajı ikinci kez göndermesin. */
    private var escalationInFlight = false

    /**
     * Kademeli haber verme: alarm kişinin bekleme süresi ([Store.stageFor]) içinde kapatılmazsa o kişiye Telegram mesajı
     * gider (alarm başına kişi başı bir kez). "Gördüm" ya da kapatma sonraki kademeleri iptal eder. Gönderilemezse
     * (internet yok) dakikada bir yeniden denenir; kalıcı hata alan kişi bu alarm için atlanır.
     * Ağ işi [telegramRunner]'da: yavaş bağlantı izlemeyi (cihaz olaylarını) bekletmesin.
     */
    private fun checkEscalation(wall: Long) {
        if (escalationInFlight || store.pendingAlarm.isEmpty() || !store.escalationReady || wall < escalationRetryAt) return
        val at = runtime.realAlarmAt
        val all = store.telegramRecipients
        val done = runtime.escalatedChats
        val due = Escalation.dueRecipients(all, store.telegramStages, store.escalateMin, at, done, wall)
        if (due.isEmpty()) return
        val minutes = ((wall - at) / 60_000L).toInt().coerceAtLeast(1)
        val s = strings()
        // Önceki kademede haber verilenler mesajda yazılır: kişi tek başına olmadığını bilsin.
        val earlier = all.filter { it.id in done }.map { it.name }
        // İlk dakikada (hemen haber verilecek kişiler) "1 dakikadır" yerine "çalıyor" yazılır.
        val header = (if (wall - at < 60_000L) s["tg_alarm_header_now"] else s.format("tg_alarm_header", minutes)) +
            (if (earlier.isNotEmpty()) "\n" + s.format("tg_alarm_earlier", earlier.joinToString(", ")) else "")
        val text = Escalation.message(header = header, lines = store.pendingAlarm, footer = s.format("tg_footer", deviceName()))
        val token = store.telegramToken
        // "Gördüm" düğmesi: kişi alarmı üstlenir, bilgisayardaki alarm susar.
        val button = TelegramBot.button(s["tg_ack_button"], TelegramBot.ackData(runtime.installTag, at))
        escalationInFlight = true
        telegramRunner {
            val sent = mutableListOf<Long>()
            val gaveUp = mutableListOf<Long>()
            var error: Exception? = null
            for (r in due) {
                try {
                    sources.telegram.send(token, r.id, text, markup = button)
                    sent += r.id
                } catch (e: Exception) {
                    Log.w(TAG, "telegram send failed", e)
                    error = e
                    if (e is TelegramException && e.code in PERMANENT_TELEGRAM_ERRORS) gaveUp += r.id
                }
            }
            scheduler.post { onEscalationSent(at, minutes, sent, gaveUp, due.size, error, wall) }
        }
    }

    private fun onEscalationSent(at: Long, minutes: Int, sent: List<Long>, gaveUp: List<Long>, tried: Int, error: Exception?, wall: Long) {
        escalationInFlight = false
        val name = strings()["app_name"]
        if (runtime.realAlarmAt == at) runtime.escalatedChats = runtime.escalatedChats + sent + gaveUp
        if (sent.isNotEmpty()) {
            val args = EventArgs.Escalation(sent.size, minutes)
            record("", name, EventKind.ESCALATION, args.render(name, eventStrings), "", args)
            // Gönderim sürerken alarm kapatıldıysa "kapatıldı" mesajı hemen ardından gider.
            if (runtime.realAlarmAt == at) runtime.escalatedFor = at else sendDismissed(at, sent.toSet())
        }
        if (sent.size + gaveUp.size < tried) escalationRetryAt = wall + ESCALATION_RETRY_MS
        if (sent.isEmpty() && escalationFailureLoggedFor != at) {
            escalationFailureLoggedFor = at
            val args = EventArgs.Escalation(0, minutes, error?.let(::telegramError))
            record("", name, EventKind.ESCALATION, args.render(name, eventStrings), "", args)
        }
    }

    /** Alarm bitti: haber verilenlere kapatıldığı da bildirilir. */
    private fun endEscalation() {
        val at = runtime.realAlarmAt
        if (at != 0L && runtime.escalatedFor == at) sendDismissed(at, runtime.escalatedChats)
        runtime.realAlarmAt = 0
        runtime.escalatedFor = 0
        runtime.escalatedChats = emptySet()
    }

    /** "Alarm kapatıldı" mesajı (yalnızca haber verilenlere); yanıt beklenmez, gönderilemezse önemsizdir. */
    private fun sendDismissed(at: Long, chats: Set<Long>) {
        if (!store.escalationReady || chats.isEmpty()) return
        val now = clock.wall()
        val s = strings()
        val text = s.format("tg_dismissed", s.time(now), DurationText.format(now - at, s.durations()))
        val token = store.telegramToken
        telegramRunner { chats.forEach { id -> runCatching { sources.telegram.send(token, id, text) } } }
    }

    private fun telegramError(e: Exception): String {
        val s = strings()
        return when {
            e is TelegramException && e.code == 401 -> s["tg_err_token"]
            e is TelegramException && e.code == 403 -> s["tg_err_blocked"]
            e is TelegramException && e.code == 400 -> s["tg_err_chat"]
            e is TelegramException -> e.message.orEmpty()
            else -> s["state_no_internet"]
        }
    }

    /** Masaüstü: mesajın altındaki gönderen cihaz = bilgisayarın adı (telefonda cihaz adı / model). */
    private fun deviceName(): String =
        System.getenv("COMPUTERNAME")?.takeIf { it.isNotBlank() }
            ?: runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "PC"

    /**
     * Telegram'dan üstlenilen alarm (telefondaki `dismissAlarm(byTelegram)`): bütün satırlar kapanır; kişilere "kapatıldı"
     * yerine üstlenme mesajı gider ve kapatma ayrıca kaydedilmez (üstlenme kaydı yeter).
     */
    private fun dismissByTelegram() {
        if (store.pendingAlarm.isNotEmpty()) {
            runtime.alarmStartedAt = 0
            reminders.onDismiss(clock.wall())
            persistRuntime()
        }
        store.pendingAlarm = emptyList()
        runtime.silentAlarm = false
        runtime.escalatedFor = 0
        endEscalation()
        host.stopAlarm()
    }

    // ---------------------------------------------------------------- sahne ve evde/dışarıda

    /** Süren döngüsü/kuralı korunan cihazlara dokunulmaz ve sayılmaz; [source] = sahneyi çalıştıran kural (kendininkini korumaz). */
    private fun sceneNow(scene: Scene, by: String?, source: String? = null): Pair<Int, Int> {
        var ok = 0
        var failed = 0
        val known = store.snapshots.associateBy { it.id }
        val (_, kept) = busyState.split(scene.actions.mapNotNull { a -> known[a.deviceId]?.let { it to a.channel } }, source)
        noteKept(kept.filter { k -> scene.actions.any { it.deviceId == k.device.id && it.channel == k.channel && k.device.switches[k.channel] != it.on } }, toast = by == null)
        val skip = kept.map { it.device.id to it.channel }.toSet()
        for (a in scene.actions) {
            if ((a.deviceId to a.channel) in skip) continue
            val device = store.snapshots.firstOrNull { it.id == a.deviceId }
            if (device == null || !device.online) {
                failed++
                continue
            }
            try {
                LiveState.expected.expect(device.id, a.channel, a.on, clock.wall())
                if (device.cloud != Cloud.DEMO) controlSwitch(device, a.channel, a.on)
                if (running) onControlled(device.id, a.channel, a.on) else {
                    val previous = store.snapshots.associateBy { it.id }
                    val next = store.snapshots.map { if (it.id == device.id) Demo.recompute(it.copy(switches = it.switches + (a.channel to a.on))) else it }
                    store.snapshots = next
                    recordMetrics(previous, next)
                }
                ok++
            } catch (e: Exception) {
                Log.w(TAG, "scene ${scene.name}: ${device.id} failed", e)
                failed++
            }
        }
        val app = strings()["app_name"]
        val args = EventArgs.SceneRun(scene.name, ok, failed, by)
        record("", app, EventKind.SCENE, args.render(app, eventStrings), "", args)
        return ok to failed
    }

    private fun awayNow(away: Boolean, by: String?) {
        if (store.awayMode == away) return
        store.awayMode = away
        val app = strings()["app_name"]
        val args = EventArgs.Presence(away, by)
        record("", app, EventKind.PRESENCE, args.render(app, eventStrings), "", args)
    }

    // ---------------------------------------------------------------- elektrik kesintisi

    private fun checkOutage(wall: Long) {
        val monitored = store.monitoredIds()
        val offline = store.snapshots.filter { it.id in monitored && !it.online }.map { it.id }.toSet()
        when (val v = outage.due(wall, offline, monitored)) {
            is OutageWatch.Verdict.Release -> v.held.forEach { deliver(it.change, it.action) }
            is OutageWatch.Verdict.Outage -> onOutage(v.held, monitored.size)
            null -> Unit
        }
    }

    /** İzlenen cihazların hepsi koptu: tek olay, en güçlü kuralın eylemiyle (kritik cihaz varsa sessiz saati deler). */
    private fun onOutage(held: List<OutageWatch.Held>, devices: Int) {
        val wall = clock.wall()
        held.forEach { deliverQuietly(it.change) }
        val critical = held.any { store.bypassesQuiet(it.change.deviceId) }
        val effective = RuleEngine.effective(OutageWatch.strongest(held), quiet = quietNow(), critical = critical)
        val app = strings()["app_name"]
        val args = EventArgs.Outage(devices)
        val text = args.render(app, eventStrings)
        Log.w(TAG, "power outage: ${held.size} devices dropped together")
        val sound = held.firstNotNullOfOrNull { store.rulesFor(it.change.deviceId).soundUri }
        when (effective) {
            AlertAction.ALARM -> {
                addAlarm(text, sound)
                if (store.reminderMin > 0) held.forEach { reminders.onAlarm(it.change, wall) }
            }
            AlertAction.NOTIFY -> host.notify(text, sound)
            AlertAction.IGNORE -> Unit
        }
        record("", app, EventKind.OUTAGE, text, effective.name, args)
        if (effective != AlertAction.IGNORE) forward("⚡ $text")
    }

    private fun onPowerRestored(from: Long, to: Long) {
        val app = strings()["app_name"]
        val args = EventArgs.OutageEnded(from, to)
        val text = args.render(app, eventStrings)
        host.notify(text, null)
        record("", app, EventKind.OUTAGE, text, AlertAction.NOTIFY.name, args)
        forward("🔌 $text")
    }

    /** Kesintinin parçası olan değişiklik: alarm/bildirim olmadan yalnızca geçmişe. */
    private fun deliverQuietly(change: Change) =
        record(change.deviceId, change.name, change.eventType.name, change.describe(labels), AlertAction.IGNORE.name, change.toArgs())

    // ---------------------------------------------------------------- Telegram: bildirim, komutlar, "Gördüm"

    /** Akıllı uyarıları (kesinti, tüketim, bekçi) Telegram'daki kişilere de yazar; yanıt beklenmez. */
    private fun forward(text: String, always: Boolean = false) {
        if (!store.escalationReady || !(always || store.telegramForward)) return
        val token = store.telegramToken
        val recipients = store.telegramRecipients
        val footer = strings().format("tg_footer", deviceName())
        telegramRunner { recipients.forEach { r -> runCatching { sources.telegram.send(token, r.id, "$text\n\n$footer") } } }
    }

    private fun reply(chatId: Long, text: String) {
        val token = store.telegramToken
        val footer = "— ${deviceName()}"
        telegramRunner { runCatching { sources.telegram.send(token, chatId, "$text\n\n$footer") } }
    }

    private var tgPollAt = 0L
    private var tgPolling = false

    /**
     * Telegram'a yazılan komutlar ve "Gördüm" düğmesi kısa aralıklarla yoklanır (sürekli açık bağlantı yok). Komutlar
     * kapalıysa yalnızca haber verilmiş bir alarm sürerken (düğme için) yoklanır.
     */
    private fun pollTelegram(wall: Long) {
        if (tgPolling || wall < tgPollAt || !store.escalationReady) return
        val waitingAck = runtime.realAlarmAt != 0L && runtime.escalatedFor == runtime.realAlarmAt
        if (!store.telegramCommands && !waitingAck) return
        tgPollAt = wall + TG_POLL_MS
        tgPolling = true
        val token = store.telegramToken
        val offset = runtime.tgOffset
        telegramRunner {
            val result = runCatching { sources.telegram.updates(token, offset) }
            scheduler.post {
                tgPolling = false
                result.onSuccess { onTelegramUpdates(it) }.onFailure { e ->
                    // Anahtar geçersiz: her 15 sn'de denemenin anlamı yok.
                    if (e is TelegramException && e.code == 401) tgPollAt = clock.wall() + TG_BLOCKED_MS
                    else Log.w(TAG, "telegram poll failed: ${e.javaClass.simpleName}")
                }
            }
        }
    }

    private fun onTelegramUpdates(json: String) {
        val now = clock.wall()
        val updates = runCatching { TelegramBot.parseUpdates(json) }.getOrDefault(emptyList())
        runtime.tgOffset = TelegramBot.confirmOffset(updates, now, runtime.tgOffset)
        runCatching { Escalation.chatsFromUpdates(json) }.getOrNull()?.let { seen ->
            TelegramClient.seenChats = (TelegramClient.seenChats + seen).associateBy { it.id }.values.toList()
        }
        val allowed = store.telegramRecipients.map { it.id }.toSet()
        var handled = runtime.tgHandled
        var senders = store.telegramSenders
        for (u in updates.sortedBy { it.id }) {
            if (u.id <= handled) continue
            handled = u.id
            // Yalnızca haber verilecek kişiler (ve gruplar) komut verebilir.
            if (u.chatId !in allowed) continue
            // Gruplarda yazanlar hatırlanır: Ayarlar'da "kim kontrol edebilir" listesinde seçilebilsinler.
            senders = TelegramAuth.rememberSender(senders, u.chatId, u.fromId, u.from)
            if (u.callbackData != null) onTelegramButton(u)
            else if (store.telegramCommands) u.text?.let { onTelegramText(u, it, now) }
        }
        runtime.tgHandled = handled
        if (senders != store.telegramSenders) store.telegramSenders = senders
    }

    /** Bu güncellemeyi yazan kişi cihazları kontrol edebilir mi (grupta yalnızca seçilen kişiler). */
    private fun telegramControl(u: TelegramBot.Update): Boolean =
        TelegramAuth.canControl(store.telegramRecipients.firstOrNull { it.id == u.chatId }, u.fromId, store.telegramControl)

    /** Kontrol izni yoksa yanıt: aç/kapa tümden kapalı mı, yoksa bu kişiye/bu gruba mı kapalı. */
    private fun controlRefusal(): String = strings()[if (store.telegramControl) "tg_control_not_allowed" else "tg_control_off"]

    /** "Gördüm" düğmesi: alarm bu bilgisayarınsa ve hâlâ sürüyorsa üstlenilir, alarm susar. */
    private fun onTelegramButton(u: TelegramBot.Update) {
        val (tag, at) = TelegramBot.parseAck(u.callbackData) ?: return
        // Aynı botu kullanan başka cihazın alarmı: yanıtı o verir.
        if (tag != runtime.installTag) return
        val ok = store.pendingAlarm.isNotEmpty() && runtime.realAlarmAt == at
        if (ok) ackAlarm(u.from)
        val answer = strings()[if (ok) "tg_ack_done" else "tg_ack_stale"]
        val token = store.telegramToken
        telegramRunner {
            runCatching { sources.telegram.answerCallback(token, u.callbackId.orEmpty(), answer) }
            runCatching { sources.telegram.removeButtons(token, u.chatId, u.messageId) }
        }
    }

    /** Alarmı Telegram'dan üstlenen kişi: alarm kapanır, herkese kimin ilgilendiği yazılır. */
    private fun ackAlarm(who: String) {
        val now = clock.wall()
        val s = strings()
        val app = s["app_name"]
        val name = who.ifEmpty { s["tg_someone"] }
        val args = EventArgs.TelegramAck(name, now - runtime.realAlarmAt)
        val text = args.render(app, eventStrings)
        record("", app, EventKind.TELEGRAM, text, "", args)
        dismissByTelegram()
        host.notify(text, null)
        forward("✅ $text", always = true)
    }

    /**
     * Telegram mesajı: "/" komutları ve serbest yazı ("salon ve mutfağı kapat", "klima kaç watt", "kaç derece").
     * Anlaşılmayan serbest yazıya yalnızca özel sohbette yanıt verilir (grupta herkesin konuşması yanıtlanmasın).
     */
    private fun onTelegramText(u: TelegramBot.Update, text: String, now: Long) {
        val age = now - u.date
        val key = TelegramAuth.pendingKey(u.chatId, u.fromId)
        val intent = ChatCommand.parse(text) ?: chatRunner.followUp(text, u.from, key)
        if (intent == null) {
            if (u.chatId > 0 && age <= TelegramBot.STATUS_MAX_AGE_MS) reply(u.chatId, strings()["chat_not_understood"])
            return
        }
        when (intent) {
            is ChatCommand.Intent.Status -> if (intent.query.isBlank()) return onTelegramCommand(u, TelegramBot.Command.Status, now)
            ChatCommand.Intent.Help -> return onTelegramCommand(u, TelegramBot.Command.Help, now)
            ChatCommand.Intent.Ack -> return onTelegramCommand(u, TelegramBot.Command.Ack, now)
            is ChatCommand.Intent.SetPresence -> return onTelegramCommand(u, TelegramBot.Command.SetPresence(intent.away), now)
            is ChatCommand.Intent.RunScene -> return onTelegramCommand(u, TelegramBot.Command.RunScene(intent.query), now)
            is ChatCommand.Intent.Switch -> return onTelegramSwitch(u, intent, age)
            else -> Unit
        }
        // Durumu değiştiren komutlar (süreli, hepsini, onay, döngü) 2 dk, sorular 10 dk eski olabilir.
        if (age > TelegramAuth.maxAge(intent)) {
            if (TelegramAuth.changesState(intent)) reply(u.chatId, strings()["tg_cmd_too_old"])
            return
        }
        chatNow(intent, u.from, telegramControl(u), key) { reply(u.chatId, it) }
    }

    /** Birden çok hedefli aç/kapat ("/ac salon, mutfak", "bütün ışıkları kapat"); her cihaz kendi yanıtını verir. */
    private fun onTelegramSwitch(u: TelegramBot.Update, intent: ChatCommand.Intent.Switch, age: Long) {
        val s = strings()
        if (age > TelegramBot.SWITCH_MAX_AGE_MS) return reply(u.chatId, s["tg_cmd_too_old"])
        if (!telegramControl(u)) return reply(u.chatId, controlRefusal())
        if (intent.targets.all { it.isBlank() }) return reply(u.chatId, s[if (intent.on) "tg_usage_on" else "tg_usage_off"])
        val devices = store.snapshotsWithGroups
        fun one(d: DeviceSnapshot, ch: Int) =
            if (DeviceGroup.isGroup(d.id)) telegramGroupSwitch(u, d, intent.on) else telegramSwitch(u, d, ch, intent.on)
        for (target in intent.targets) {
            when (val t = ChatCommand.resolve(target, devices)) {
                is ChatCommand.Target.One -> one(t.device, t.channel)
                is ChatCommand.Target.Many -> t.devices.forEach { d ->
                    if (DeviceGroup.isGroup(d.id)) one(d, 0) else d.switches.keys.sorted().forEach { ch ->
                        val kept = if (t.devices.size > 1) busyState.split(listOf(d to ch)).second else emptyList()
                        if (kept.isEmpty()) one(d, ch) else reply(u.chatId, "🔁 " + busyText(kept.first()))
                    }
                }
                is ChatCommand.Target.NeedChannel -> reply(u.chatId, s.format("tg_need_channel", t.device.name, t.device.switches.size))
                is ChatCommand.Target.Ambiguous -> reply(u.chatId, s.format("tg_ambiguous", t.names.joinToString(", ")))
                ChatCommand.Target.NotFound -> reply(u.chatId, s.format("tg_not_found", target))
            }
        }
    }

    private fun onTelegramCommand(u: TelegramBot.Update, cmd: TelegramBot.Command, now: Long) {
        val s = strings()
        val age = now - u.date
        when (cmd) {
            TelegramBot.Command.Status -> if (age <= TelegramBot.STATUS_MAX_AGE_MS) reply(u.chatId, statusText())
            TelegramBot.Command.Help -> if (age <= TelegramBot.STATUS_MAX_AGE_MS) reply(u.chatId, s["tg_help"])
            is TelegramBot.Command.SetPresence -> {
                // Evde/dışarıda kuralları değiştirir: aç/kapa gibi kısa yaş sınırı.
                if (age > TelegramBot.SWITCH_MAX_AGE_MS) return reply(u.chatId, s["tg_cmd_too_old"])
                awayNow(cmd.away, by = u.from.ifEmpty { s["tg_someone"] })
                reply(u.chatId, s[if (cmd.away) "tg_presence_away" else "tg_presence_home"])
            }
            is TelegramBot.Command.RunScene -> {
                if (age > TelegramBot.SWITCH_MAX_AGE_MS) return reply(u.chatId, s["tg_cmd_too_old"])
                if (!telegramControl(u)) return reply(u.chatId, controlRefusal())
                val scenes = store.scenes
                val scene = Scene.find(cmd.query, scenes)
                    ?: return reply(u.chatId, s.format("tg_scene_not_found", cmd.query, scenes.joinToString(", ") { it.name }.ifEmpty { "—" }))
                val who = u.from.ifEmpty { s["tg_someone"] }
                val (ok, failed) = sceneNow(scene, "Telegram ($who)")
                reply(u.chatId, s.format("tg_scene_done", scene.name, ok, failed))
            }
            TelegramBot.Command.Ack -> {
                if (age > TelegramBot.STATUS_MAX_AGE_MS) return
                if (store.pendingAlarm.isNotEmpty() && runtime.realAlarmAt != 0L) ackAlarm(u.from)
                else reply(u.chatId, s["tg_no_alarm"])
            }
            is TelegramBot.Command.Switch -> {
                if (age > TelegramBot.SWITCH_MAX_AGE_MS) return reply(u.chatId, s["tg_cmd_too_old"])
                if (!telegramControl(u)) return reply(u.chatId, controlRefusal())
                if (cmd.query.isBlank()) return reply(u.chatId, s[if (cmd.on) "tg_usage_on" else "tg_usage_off"])
                // Gruplar da adıyla bulunur ("/ac bahçe").
                when (val m = TelegramBot.match(cmd.query, store.snapshotsWithGroups)) {
                    is TelegramBot.Match.Found ->
                        if (DeviceGroup.isGroup(m.device.id)) telegramGroupSwitch(u, m.device, cmd.on)
                        else telegramSwitch(u, m.device, m.channel, cmd.on)
                    is TelegramBot.Match.NeedChannel -> reply(u.chatId, s.format("tg_need_channel", m.device.name, m.device.switches.size))
                    is TelegramBot.Match.Ambiguous -> reply(u.chatId, s.format("tg_ambiguous", m.names.joinToString(", ")))
                    TelegramBot.Match.NotFound -> reply(u.chatId, s.format("tg_not_found", cmd.query))
                }
            }
        }
    }

    private fun telegramSwitch(u: TelegramBot.Update, device: DeviceSnapshot, channel: Int, on: Boolean) {
        val who = u.from.ifEmpty { strings()["tg_someone"] }
        val args = EventArgs.TelegramSwitch(who, channel, device.isMultiChannel, on)
        try {
            if (!device.online) throw IOException(labels.offline)
            // Uzaktan yapılan değişiklik alarm çaldırmasın (uygulamadan aç/kapa gibi).
            LiveState.expected.expect(device.id, channel, on, clock.wall())
            if (device.cloud != Cloud.DEMO) controlSwitch(device, channel, on)
            if (running) onControlled(device.id, channel, on)
            record(device.id, device.name, EventKind.TELEGRAM, args.render(device.name, eventStrings), "", args)
            val label = if (device.isMultiChannel) labels.channel(device.name, channel + 1) else device.name
            reply(u.chatId, "✅ $label: ${if (on) labels.on else labels.off}")
        } catch (e: Exception) {
            val failed = args.copy(error = e.message.orEmpty())
            record(device.id, device.name, EventKind.TELEGRAM, failed.render(device.name, eventStrings), AlertAction.NOTIFY.name, failed)
            reply(u.chatId, "⚠️ " + failed.render(device.name, eventStrings))
        }
    }

    /** Telegram'dan grup aç/kapa: değişmesi gereken her üyeye komut gider; geçmişe grup adıyla tek satır yazılır. */
    private fun telegramGroupSwitch(u: TelegramBot.Update, groupDevice: DeviceSnapshot, on: Boolean) {
        val s = strings()
        val who = u.from.ifEmpty { s["tg_someone"] }
        val args = EventArgs.TelegramSwitch(who, 0, false, on)
        val group = store.groups.firstOrNull { it.deviceId == groupDevice.id } ?: return reply(u.chatId, s["group_missing"])
        try {
            if (!groupDevice.online) throw IOException(labels.offline)
            val (targets, kept) = busyState.split(group.targets(store.snapshots.associateBy { it.id }, on))
            noteKept(kept, toast = false)
            for ((device, channel) in targets) {
                // Uzaktan yapılan değişiklik alarm çaldırmasın (uygulamadan aç/kapa gibi).
                LiveState.expected.expect(device.id, channel, on, clock.wall())
                if (device.cloud != Cloud.DEMO) controlSwitch(device, channel, on)
                if (running) onControlled(device.id, channel, on)
            }
            record(group.deviceId, group.name, EventKind.TELEGRAM, args.render(group.name, eventStrings), "", args)
            reply(u.chatId, s.format("tg_group_done", group.name, if (on) labels.on else labels.off, targets.size) + kept.joinToString("") { "\n🔁 " + busyText(it) })
        } catch (e: Exception) {
            val failed = args.copy(error = e.message.orEmpty())
            record(group.deviceId, group.name, EventKind.TELEGRAM, failed.render(group.name, eventStrings), AlertAction.NOTIFY.name, failed)
            reply(u.chatId, "⚠️ " + failed.render(group.name, eventStrings))
        }
    }

    /** /durum yanıtı: izleme ve alarm durumu, cihazlar (açık/kapalı, güç, çevrimdışı). */
    private fun statusText(): String {
        val s = strings()
        val connection = LiveState.connection.value.state
        val alarm = store.pendingAlarm
        return buildString {
            append("📊 ").append(s["tg_status_title"]).append('\n')
            append(s.format("tg_status_monitoring", s[stateTitle(connection)])).append('\n')
            append(if (alarm.isEmpty()) s["tg_status_no_alarm"] else s.plural("tg_status_alarm", alarm.size, alarm.size)).append('\n')
            if (outage.active) {
                val since = DurationText.format(clock.wall() - outage.since, s.durations())
                append("⚡ ").append(s.format("tg_status_outage", since)).append('\n')
            }
            append('\n')
            for (d in store.snapshots.take(MAX_STATUS_DEVICES)) {
                if (!d.online) {
                    append("🔴 ").append(d.name).append(": ").append(labels.offline).append('\n')
                    continue
                }
                val switches = d.switches.toSortedMap().entries.joinToString(" · ") { (ch, on) ->
                    (if (d.isMultiChannel) "${ch + 1}: " else "") + if (on) labels.on else labels.off
                }
                append(if (d.switches.values.any { it }) "🟢 " else "⚪ ").append(d.name).append(": ").append(switches)
                d.power?.let { append(" · ").append(String.format(s.locale, "%.0f W", it)) }
                append('\n')
            }
            if (store.snapshots.isEmpty()) append(s["no_devices"]).append('\n')
            val byId = store.snapshots.associateBy { it.id }
            val groups = store.groups
            if (groups.isNotEmpty()) append('\n').append(s["groups_title"]).append('\n')
            for (g in groups) {
                val (onCount, total) = g.counts(byId)
                append(if (onCount > 0) "🟢 " else "⚪ ").append(g.name).append(": ")
                    .append(s.format("channels_on_short", onCount, total)).append('\n')
            }
            if (store.telegramControl) append('\n').append(s["tg_status_hint"])
        }.trimEnd().take(MAX_TG_CHARS)
    }

    private fun stateTitle(state: ConnState): String = when (state) {
        ConnState.LIVE -> "tg_state_live"
        ConnState.POLLING -> "tg_state_polling"
        ConnState.CONNECTING -> "state_connecting"
        ConnState.NO_INTERNET -> "state_no_internet"
        ConnState.AUTH_ERROR -> "state_auth_error"
        ConnState.ERROR -> "state_error"
        ConnState.STOPPED -> "state_stopped"
    }

    // ---------------------------------------------------------------- bekçi

    private var beatAt = 0L
    private var watchCheckAt = 0L
    private var watchdogBusy = false

    /** Sinyalin yazıldığı sohbet: haber verilecek ilk kişi (grup değil, kişi tercih edilir). */
    private fun beatChat(): Long? = store.telegramRecipients.let { list -> (list.firstOrNull { it.id > 0 } ?: list.firstOrNull())?.id }

    private fun watchdogTick(wall: Long) {
        if (watchdogBusy || !store.escalationReady) return
        when (store.watchdogMode) {
            Store.WATCHDOG_SEND -> if (wall - beatAt >= Watchdog.BEAT_MS) sendBeat(wall, stopped = false)
            Store.WATCHDOG_WATCH -> if (wall - watchCheckAt >= Watchdog.CHECK_MS) checkWatched(wall)
        }
    }

    /**
     * Sabit mesajı günceller ("🟢 çalışıyor · son sinyal 14:05"); mesaj yoksa ya da silinmişse yenisini gönderip sabitler.
     * Gönderim [telegramRunner]'da; durum doğrudan [runtime]'a yazılır (izleme durdurulurken de çalışsın).
     */
    private fun sendBeat(wall: Long, stopped: Boolean) {
        if (!store.escalationReady) return
        val chat = beatChat() ?: return
        beatAt = wall
        val s = strings()
        val head = if (stopped) "${Watchdog.STOPPED} ${s["wd_beat_stopped"]}" else "${Watchdog.RUNNING} ${s["wd_beat_running"]}"
        val text = "$head\n${deviceName()}\n${s.format("wd_beat_at", s.time(wall))}"
        val token = store.telegramToken
        val known = runtime.beatMessage.takeIf { runtime.beatChat == chat } ?: 0L
        watchdogBusy = !stopped
        telegramRunner {
            var id = known
            if (id != 0L) {
                try {
                    sources.telegram.edit(token, chat, id, text)
                } catch (e: TelegramException) {
                    // Mesaj silinmiş: yenisi gönderilir. "Değişmedi" hatası önemsiz.
                    if (e.code == 400 && e.message?.contains("not modified") != true) id = 0
                } catch (e: Exception) {
                    Log.w(TAG, "heartbeat edit failed: ${e.javaClass.simpleName}")
                }
            }
            if (id == 0L && !stopped) {
                runCatching {
                    id = sources.telegram.send(token, chat, text, silent = true)
                    sources.telegram.pin(token, chat, id)
                }.onFailure { Log.w(TAG, "heartbeat send failed: ${it.javaClass.simpleName}") }
            }
            if (id != 0L) {
                runtime.beatChat = chat
                runtime.beatMessage = id
            }
            if (!stopped) scheduler.post { watchdogBusy = false }
        }
    }

    /** Diğer cihazın sabit mesajına bakar; [Store.watchdogMin] dakikadır güncellenmediyse alarm. */
    private fun checkWatched(wall: Long) {
        val chat = beatChat() ?: return
        watchCheckAt = wall
        watchdogBusy = true
        val token = store.telegramToken
        telegramRunner {
            val seen = runCatching { Watchdog.read(sources.telegram.chat(token, chat)) }
            scheduler.post {
                watchdogBusy = false
                // Okunamadıysa (internet yok) bir şey söylenemez; kör kalma uyarısı zaten bunu kapsar.
                seen.onSuccess { onWatchedSeen(it, clock.wall()) }
            }
        }
    }

    private fun onWatchedSeen(seen: Watchdog.Seen, now: Long) {
        val app = strings()["app_name"]
        when (seen) {
            is Watchdog.Seen.Beat -> {
                if (Watchdog.silent(seen.at, now, store.watchdogMin * 60_000L)) {
                    if (!runtime.watchAlarmed) {
                        runtime.watchAlarmed = true
                        val args = EventArgs.Watchdog(seen.name, lost = true, silentMs = now - seen.at)
                        val text = args.render(app, eventStrings)
                        val effective = RuleEngine.effective(AlertAction.ALARM, quiet = quietNow(), critical = false)
                        if (effective == AlertAction.ALARM) addAlarm(text) else host.notify(text, null)
                        record("", app, EventKind.WATCHDOG, text, effective.name, args)
                        forward("🚨 $text", always = true)
                    }
                } else if (runtime.watchAlarmed) {
                    runtime.watchAlarmed = false
                    val args = EventArgs.Watchdog(seen.name, lost = false, silentMs = (seen.at - runtime.watchLastBeat).coerceAtLeast(0))
                    val text = args.render(app, eventStrings)
                    host.notify(text, null)
                    record("", app, EventKind.WATCHDOG, text, AlertAction.NOTIFY.name, args)
                    forward("✅ $text", always = true)
                }
                if (!runtime.watchAlarmed) runtime.watchLastBeat = seen.at
            }
            // Kullanıcı diğer cihazda izlemeyi kapattı: sessizlik beklenen durum.
            is Watchdog.Seen.Stopped -> runtime.watchAlarmed = false
            Watchdog.Seen.None -> Unit
        }
    }

    // ---------------------------------------------------------------- tatil

    /** Tatil bitince bir kez: bildirim, geçmiş ve Telegram. */
    private fun checkVacation(wall: Long) {
        val until = store.vacationUntil
        if (until == 0L || wall < until || runtime.vacationEndNotified == until) return
        runtime.vacationEndNotified = until
        store.vacationUntil = 0
        val app = strings()["app_name"]
        val args = EventArgs.Presence(away = store.awayMode, by = null, vacationEnded = true)
        val text = args.render(app, eventStrings)
        host.notify(text, null)
        record("", app, EventKind.PRESENCE, text, AlertAction.NOTIFY.name, args)
        forward("🏠 $text")
    }

    // ---------------------------------------------------------------- hava ve konum

    private var weatherAt = 0L
    private var weatherBusy = false

    private fun env() = Environment(store.latitude, store.longitude, runtime.outdoorTemp, away = store.isAway(clock.wall()))

    /**
     * Alarmın bildirime düştüğü an: sessiz saatler ya da (seçildiyse) evdeyken. Tatilde ikisi de geçersiz: ev boş,
     * her alarm çalsın. Kritik cihazlar her durumda çalar ([RuleEngine.effective]).
     */
    private fun quietNow(): Boolean {
        val wall = clock.wall()
        if (store.onVacation(wall)) return false
        return store.quietHours.contains(minuteOfDay()) || (store.softenAtHome && !store.isAway(wall))
    }

    // ---------------------------------------------------------------- sohbet ve şablonlar

    /**
     * Sohbet komutunu yürütür; yanıt [onResult]'a motor iş parçacığında. Dış sıcaklık ağdan [telegramRunner]'da
     * okunur (telefonda sohbet her soruda anlık okur), motor beklemez.
     */
    private fun chatNow(intent: ChatCommand.Intent, by: String?, control: Boolean, pendingKey: String? = null, askBusy: Boolean = true, onResult: (String) -> Unit) {
        val lat = store.latitude
        val lon = store.longitude
        if (intent == ChatCommand.Intent.Briefing) {
            // Brifing günün havasıyla başlar: ağdan okunur, motor beklemez.
            if (lat == null || lon == null) return onResult(chatRunner.run(intent, by, control, pendingKey = pendingKey))
            telegramRunner {
                val today = runCatching { sources.weatherToday(lat, lon) }.getOrNull()
                scheduler.post {
                    if (today != null) runtime.outdoorTemp = today.temp
                    onResult(chatRunner.run(intent, by, control, today, pendingKey))
                }
            }
            return
        }
        if (intent != ChatCommand.Intent.Temperature) return onResult(chatRunner.run(intent, by, control, pendingKey = pendingKey, askBusy = askBusy))
        if (lat == null || lon == null) return onResult(chatRunner.temperature(null))
        telegramRunner {
            val fresh = runCatching { sources.weather(lat, lon) }.getOrNull()
            scheduler.post {
                if (fresh != null) runtime.outdoorTemp = fresh
                onResult(chatRunner.temperature(fresh))
            }
        }
    }

    // ---------------------------------------------------------------- Döngüler

    /** "cihaz/kanal" → açık mı (gruplar dahil). */
    private fun cycleStates(): Map<String, Boolean> = buildMap {
        for (d in store.snapshotsWithGroups) for ((ch, on) in d.switches) put("${d.id}/$ch", on)
    }

    private fun cycleTick(wall: Long) {
        val cycles = store.cycles
        val runs = store.cycleRuns
        if (cycles.isEmpty() && runs.isEmpty()) return
        applyCycles(CycleEngine.tick(cycles, runs, store.cycleDone, cycleStates(), wall, store.isAway(wall)), runs, null)
    }

    /** Döngüyü düğmeyle ya da otomasyonla ([by] = otomasyon adı) başlatır / durdurur; döngü yoksa false. */
    private fun cycleButton(id: String, start: Boolean, by: String? = null): Boolean {
        val c = store.cycles.firstOrNull { it.id == id } ?: return false
        val runs = store.cycleRuns
        val wall = clock.wall()
        val result = if (start) CycleEngine.start(c, runs, store.cycleDone, cycleStates(), wall)
            else CycleEngine.stop(c, runs, store.cycleDone)
        applyCycles(result, runs, by ?: strings()["cycle_by_button"])
        return true
    }

    private fun cycleManualCheck(change: Change.Switch) {
        val runs = store.cycleRuns
        if (runs.isEmpty()) return
        val groupIds = store.groups.filter { g -> g.members.any { it.deviceId == change.deviceId && it.channel == change.channel } }
            .map { it.deviceId }.toSet()
        val result = CycleEngine.manualChange(store.cycles, runs, store.cycleDone,
            CycleTarget(change.deviceId, change.channel), groupIds, change.to)
        if (result.runs != runs) applyCycles(result, runs, null)
    }

    /** Süren döngünün geçmişteki tek satırı: kayıt kimliği, başlama anı, gönderilen aç/kapa sayısı. */
    private data class CycleLogRow(val rowId: Long, val from: Long, val switches: Int)
    private val cycleLogRows = mutableMapOf<String, CycleLogRow>()
    /** Döngünün gönderdiği komutlar ("cihaz/kanal" → durum, son geçerlilik): gelen değişiklik geçmişe ayrıca yazılmaz. */
    private val cycleSent = mutableMapOf<String, Pair<Boolean, Long>>()

    private fun cycleCaused(change: Change.Switch, now: Long): Boolean {
        val key = "${change.deviceId}/${change.channel}"
        val sent = cycleSent[key] ?: return false
        if (sent.second < now) { cycleSent.remove(key); return false }
        return sent.first == change.to
    }

    /** Döngünün geçmiş satırını yazar ya da yeniler: başlayınca bir satır, sürerken ve bitince aynı satır güncellenir. */
    private fun logCycle(cycle: com.macerce.switchguard.core.Cycle, kind: String, by: String?, sent: Int, now: Long) {
        val row = cycleLogRows[cycle.id]
        val id = CYCLE_LOG_PREFIX + cycle.id
        if (kind == CycleEventKind.STARTED.name || row == null) {
            if (kind != CycleEventKind.STARTED.name && row == null && sent == 0) {
                // Satırı bilinmeyen (uygulama yeniden başladı) döngünün bitişi: eskisi gibi tek kayıt.
                val args = EventArgs.CycleState(cycle.name, kind, by)
                record(id, cycle.name, EventKind.AUTOMATION, args.render(cycle.name, eventStrings), "", args)
                return
            }
            val args = EventArgs.CycleState(cycle.name, if (kind == CycleEventKind.STARTED.name) "RUNNING" else kind, by, now, now, sent)
            val rowId = runCatching { log.add(id, cycle.name, EventKind.AUTOMATION, args.render(cycle.name, eventStrings), "", args, now) }
                .onFailure { Log.w(TAG, "event history write failed (cycle); continuing", it) }.getOrDefault(-1L)
            if ((kind == CycleEventKind.STARTED.name || kind == "RUNNING") && rowId > 0) cycleLogRows[cycle.id] = CycleLogRow(rowId, now, sent)
            return
        }
        val next = row.copy(switches = row.switches + sent)
        val running = kind == "RUNNING"
        val args = EventArgs.CycleState(cycle.name, kind, by, next.from, now, next.switches)
        val ok = runCatching { log.update(row.rowId, args.render(cycle.name, eventStrings), args, now) }.getOrDefault(false)
        if (running && ok) cycleLogRows[cycle.id] = next else cycleLogRows.remove(cycle.id)
        if (!ok && running) logCycle(cycle, "RUNNING", by, next.switches, now)
    }

    private fun applyCycles(r: CycleResult, before: Map<String, CycleRun>, by: String?) {
        if (r.runs != before) store.cycleRuns = r.runs
        if (r.done != store.cycleDone) store.cycleDone = r.done
        // Süreli sesli/yazılı komutların tek kullanımlık döngüleri bitince listeden kalkar.
        for (e in r.events) {
            if (e.kind != CycleEventKind.STARTED && e.cycle.id.startsWith(ChatRunner.ONCE_PREFIX)) store.deleteCycle(e.cycle.id)
        }
        val now = clock.wall()
        val sentBy = r.commands.groupingBy { it.cycle.id }.eachCount()
        val ended = r.events.filter { it.kind != CycleEventKind.STARTED }.map { it.cycle.id }.toSet()
        for (e in r.events) if (e.kind == CycleEventKind.STARTED) logCycle(e.cycle, e.kind.name, by, sentBy[e.cycle.id] ?: 0, now)
        // Süren döngülerin satırı her geçişte güncellenir (aç/kapa sayısı, son saat).
        for (c in r.commands.map { it.cycle }.distinctBy { it.id }) {
            if (c.id in ended || r.events.any { it.cycle.id == c.id && it.kind == CycleEventKind.STARTED }) continue
            logCycle(c, "RUNNING", null, sentBy[c.id] ?: 0, now)
        }
        for (e in r.events) if (e.kind != CycleEventKind.STARTED) logCycle(e.cycle, e.kind.name, by, sentBy[e.cycle.id] ?: 0, now)
        // "Döngü başlayınca / bitince" kuralları: bu işlem bitince (iç içe döngü başlatma durumu bozmasın).
        if (r.events.isNotEmpty()) scheduler.post {
            val wall = clock.wall()
            for (e in r.events) {
                runAutomations(automations.onCycle(e.cycle.id, e.kind == CycleEventKind.STARTED,
                    store.snapshotsForRules.associateBy { it.id }, store.engineAutomations(), wall, env()))
            }
        }
        val byId = store.snapshots.associateBy { it.id }
        val until = now + CYCLE_SENT_MS
        for (cmd in r.commands) {
            if (DeviceGroup.isGroup(cmd.target.deviceId)) {
                val group = store.groups.firstOrNull { it.deviceId == cmd.target.deviceId } ?: continue
                val started = (r.runs[cmd.cycle.id] ?: before[cmd.cycle.id])?.startedAt ?: now
                val (targets, kept) = busyState.split(group.targets(byId, cmd.on), cmd.cycle.id, started)
                // Yalnız başlarken yazılır: kısa adımlı döngü geçmişi doldurmasın.
                if (r.events.any { it.cycle.id == cmd.cycle.id && it.kind == CycleEventKind.STARTED }) noteKept(kept, toast = false)
                for ((device, channel) in targets) {
                    cycleSent["${device.id}/$channel"] = cmd.on to until
                    sendAutomationSwitch(cmd.cycle.name, device, channel, cmd.on, attempt = 1, logSuccess = false)
                }
            } else {
                val device = byId[cmd.target.deviceId] ?: continue
                cycleSent["${device.id}/${cmd.target.channel}"] = cmd.on to until
                sendAutomationSwitch(cmd.cycle.name, device, cmd.target.channel, cmd.on, attempt = 1, logSuccess = false)
            }
        }
        // Sıradaki adımda uyan (telefonda handler.removeCallbacks; burada fazladan uyanma zararsız).
        val due = CycleEngine.nextDueAt(store.cycles, r.runs, clock.wall()) ?: return
        scheduler.postDelayed((due - clock.wall()).coerceAtLeast(0) + 50) { if (running) cycleTick(clock.wall()) }
    }

    /** Saati gelen sohbet şablonları. */
    private fun templateTick(wall: Long) {
        val list = store.chatTemplates ?: return
        val (due, runs) = ChatTemplate.due(list, runtime.templateRuns, wall)
        if (runs != runtime.templateRuns) runtime.templateRuns = runs
        due.forEach { runTemplate(it.id) }
    }

    /** Şablonun mesajını sohbetteki gibi yürütür; sonuç geçmişe yazılır, yanlışsa bildirilir. */
    private fun runTemplate(id: String) {
        val t = store.chatTemplates.orEmpty().firstOrNull { it.id == id } ?: return
        val s = strings()
        fun done(answer: String) {
            val text = s.format("chat_template_ran", t.name, answer)
            val failed = "⚠️" in answer || answer == s["chat_not_understood"]
            if (failed) host.notify(text, null)
            record("", t.name, EventKind.AUTOMATION, text, if (failed) AlertAction.NOTIFY.name else "")
        }
        val intent = ChatCommand.parse(t.text) ?: return done(s["chat_not_understood"])
        runCatching { chatNow(intent, t.name, control = true, askBusy = false, onResult = ::done) }.onFailure { done("⚠️ " + it.message.orEmpty()) }
    }

    /** Sıcaklık kuralı varsa yarım saatte bir dış sıcaklığı okur (Open-Meteo); okunamazsa son değer kalır. */
    private fun weatherTick(wall: Long) {
        if (weatherBusy || wall < weatherAt) return
        val lat = store.latitude ?: return
        val lon = store.longitude ?: return
        if (store.engineAutomations().none { a -> a.enabled && (a.trigger.kind.usesTemp || a.conditions.any { it.kind.usesTemp }) }) return
        weatherAt = wall + WEATHER_MS
        weatherBusy = true
        telegramRunner {
            val t = runCatching { sources.weather(lat, lon) }
            scheduler.post {
                weatherBusy = false
                t.onSuccess {
                    runtime.outdoorTemp = it
                    runAutomations(automations.onTick(store.snapshotsForRules.associateBy { d -> d.id }, store.engineAutomations(), clock.wall(), env()))
                }.onFailure {
                    Log.w(TAG, "weather failed: ${it.javaClass.simpleName}")
                    weatherAt = clock.wall() + WEATHER_RETRY_MS
                }
            }
        }
    }

    // ---------------------------------------------------------------- prizden kesinti (masaüstü: AC gücü)

    /** AC gücünün kesildiği ilk an (doğrulama bekliyor); 0 = yok. */
    private var acLostSince = 0L

    /**
     * Telefondaki şarj yayınının karşılığı: dizüstü prizdeyse AC gücünün kesilmesi elektriğin kesildiğini gösterir
     * (internet de gitse). Windows olay göndermez, her tick'te bakılır; bir dakika sonra hâlâ pildeyse kesinti sayılır.
     */
    private fun chargerTick(wall: Long) {
        val ac = onAcPower() ?: return
        val app = strings()["app_name"]
        if (ac) {
            acLostSince = 0
            val lost = runtime.chargerLostAt
            if (lost == 0L) return
            runtime.chargerLostAt = 0
            val args = EventArgs.Charger(lost = false, ms = wall - lost)
            val text = args.render(app, eventStrings)
            host.notify(text, null)
            record("", app, EventKind.OUTAGE, text, AlertAction.NOTIFY.name, args)
            forward("🔌 $text", always = true)
            return
        }
        if (!store.chargerOutage || runtime.chargerLostAt != 0L) return
        if (acLostSince == 0L) {
            acLostSince = wall
            scheduler.postDelayed(CHARGER_CONFIRM_MS + 50) { tick() }
            return
        }
        if (wall - acLostSince < CHARGER_CONFIRM_MS) return
        runtime.chargerLostAt = acLostSince
        val args = EventArgs.Charger(lost = true, ms = 0)
        val text = args.render(app, eventStrings)
        Log.w(TAG, "AC power lost: possible power outage")
        host.notify(text, null)
        record("", app, EventKind.OUTAGE, text, AlertAction.NOTIFY.name, args)
        forward("⚡ $text", always = true)
    }

    // ---------------------------------------------------------------- tüketim

    private var energyCheckAt = 0L

    /** Yarım saatte bir: aylık bütçe; günde bir (gece yarısından sonra): dünkü anormal tüketim. */
    private fun energyTick(wall: Long) {
        if (wall < energyCheckAt) return
        energyCheckAt = wall + ENERGY_CHECK_MS
        val monitored = store.monitoredIds()
        val devices = store.snapshots.filter { it.hasEnergy && it.id in monitored }
        if (devices.isEmpty()) return
        runCatching { checkBudget(devices, wall) }.onFailure { Log.w(TAG, "budget check failed", it) }
        runCatching { checkAnomalies(devices, wall) }.onFailure { Log.w(TAG, "energy check failed", it) }
    }

    private fun checkBudget(devices: List<DeviceSnapshot>, wall: Long) {
        val budget = store.monthlyBudget
        val month = EnergyWatch.monthKey(wall)
        if (budget <= 0 || runtime.budgetWarnedMonth == month) return
        val from = EnergyWatch.startOfMonth(wall)
        // Her cihaz kendi fiyatıyla (yoksa varsayılanla); fiyatı olmayan cihaz maliyete girmez.
        val cost = devices.sumOf { d -> metrics.cost(d.id, from, wall, store.tariffFor(d.id)) }
        if (!EnergyWatch.budgetExceeded(cost, budget)) return
        runtime.budgetWarnedMonth = month
        val app = strings()["app_name"]
        val args = EventArgs.Budget(cost, budget)
        val text = args.render(app, eventStrings)
        host.notify(text, null)
        record("", app, EventKind.ENERGY, text, AlertAction.NOTIFY.name, args)
        forward("💸 $text")
    }

    private fun checkAnomalies(devices: List<DeviceSnapshot>, wall: Long) {
        val today = EnergyWatch.dayStart(wall)
        if (!store.energyAnomaly || runtime.energyCheckedDay == today || wall - today < ENERGY_DAY_DELAY_MS) return
        runtime.energyCheckedDay = today
        val yesterday = EnergyWatch.dayStart(wall, -1)
        for (d in devices) {
            // Yalnızca izlemenin günün çoğunda açık olduğu günler karşılaştırılır.
            val days = (1..EnergyWatch.HISTORY_DAYS + 1).map { i -> EnergyWatch.dayStart(wall, -i) to EnergyWatch.dayStart(wall, -i + 1) }
                .filter { (from, to) -> metrics.sampleCount(d.id, from, to) >= EnergyWatch.MIN_SAMPLES }
            val last = days.firstOrNull()?.takeIf { it.first == yesterday } ?: continue
            val history = days.drop(1).map { (from, to) -> metrics.kwh(d.id, from, to) }
            val a = EnergyWatch.anomaly(metrics.kwh(d.id, last.first, last.second), history) ?: continue
            val args = EventArgs.EnergyAnomaly(a.high, a.kwh, a.average)
            val text = args.render(d.name, eventStrings)
            host.notify(text, null)
            record(d.id, d.name, EventKind.ENERGY, text, AlertAction.NOTIFY.name, args)
            forward("📈 $text")
        }
    }

    // ---------------------------------------------------------------- haftalık rapor

    /**
     * Masaüstü: haftalık rapor (telefonda AlarmManager + WeeklyReceiver). Pazartesi 09:00; tatildeyken her gün 09:00 son
     * günün raporu. Bilgisayar o saatte uyuyorduysa uyanınca en çok [DailySummary.LATE_MS] geç; ayar yeni açıldıysa
     * geçmiş zaman gönderilmiş sayılır.
     */
    private fun checkWeekly(wall: Long) {
        val vacation = store.onVacation(wall)
        val due = Reports.weeklyDueAt(wall, daily = vacation)
        if (!store.weeklyReport && !vacation) {
            runtime.weeklySentFor = due
            return
        }
        if (runtime.weeklySentFor == 0L) runtime.weeklySentFor = due
        if (runtime.weeklySentFor >= due) return
        runtime.weeklySentFor = due
        if (wall - due > DailySummary.LATE_MS) return
        val doc = runCatching { Reports.weekly(store, metrics, log, strings(), wall, days = if (vacation) 1 else 7) }
            .onFailure { Log.w(TAG, "weekly report failed", it) }.getOrNull() ?: return
        host.notify(Reports.notificationLines(doc).joinToString("\n"), null, title = doc.title)
        if (store.escalationReady && (store.telegramForward || vacation)) {
            val s = strings()
            val text = com.macerce.switchguard.core.ReportText.telegramHtml(doc, s["report_actions_title"], s["report_what_to_do_short"])
            val token = store.telegramToken
            val recipients = store.telegramRecipients
            telegramRunner { recipients.forEach { r -> runCatching { sources.telegram.send(token, r.id, text, html = true) } } }
        }
    }

    /** Alarmın kapatılması geçmişe yazılır: kaç olay vardı ve ne kadar sürede kapatıldı (tepki süresi). */
    private fun logDismissal(count: Int) {
        val now = clock.wall()
        val started = runtime.alarmStartedAt.takeIf { it in 1..now } ?: now
        val args = EventArgs.AlarmDismissed(count, now - started)
        val name = strings()["app_name"]
        record("", name, EventKind.DISMISSED, args.render(name, eventStrings), "", args)
        runtime.alarmStartedAt = 0
    }

    private fun onAuthFailed() {
        socket.close()
        setState(ConnState.AUTH_ERROR)
        if (!authFailed) {
            authFailed = true
            if (store.sessionLost) {
                host.sessionLost(strings()["session_lost_body"], strings()["session_lost_tip"])
            } else {
                host.sessionLost(strings()["warn_session_expired"], "")
            }
        }
    }

    /** eWeLink kaynağının durumu. */
    private fun setState(state: ConnState, detail: String = "", synced: Boolean = false) {
        ewState = state to detail
        publishState(synced)
    }

    private fun setTuyaState(state: ConnState, detail: String = "", synced: Boolean = false) {
        tuyaState = state to detail
        publishState(synced)
    }

    /** Kullanılan kaynakların en kötü durumunu gösterir; Tuya'dan geliyorsa açıklamaya "Tuya" eklenir. */
    private fun publishState(synced: Boolean = false) {
        // Durdurulduktan sonra biten bir istek durumu geri getirmesin.
        if (!running) return
        val ew = ewState.takeIf { store.isLoggedIn || (!store.hasTuya && !store.demoMode) }
        val tu = tuyaState.takeIf { store.hasTuya }
        // Demo her zaman "canlı"; gerçek bir kaynak da varsa onun durumu baskın gelir.
        val demo = (ConnState.LIVE to "").takeIf { store.demoMode }
        val worst = listOfNotNull(ew, tu, demo).maxByOrNull { SEVERITY.indexOf(it.first) }
        val state = worst?.first ?: ConnState.CONNECTING
        val detail = when {
            worst == null -> ""
            worst === tu && ew != null -> listOf("Tuya", worst.second).filter { it.isNotEmpty() }.joinToString(": ")
            else -> worst.second
        }
        LiveState.setConnection(state, detail, synced)
        val count = store.monitoredIds().size
        val s = strings()
        val text = when (state) {
            ConnState.LIVE -> s.plural("status_live", count, count)
            ConnState.POLLING -> s.plural("status_polling", count, count, store.pollIntervalSec)
            ConnState.CONNECTING -> s["state_connecting"]
            ConnState.NO_INTERNET -> s["state_no_internet"]
            ConnState.AUTH_ERROR -> s["state_auth_error"]
            ConnState.ERROR -> s["state_error"] + " " + detail
            ConnState.STOPPED -> s["state_stopped"]
        }
        host.statusChanged(state, text)
    }

    /** Sistem saat dilimine göre günün dakikası; duvar saati [clock]'tan (testler sabitleyebilsin). */
    private fun minuteOfDay(): Int =
        Instant.ofEpochMilli(clock.wall()).atZone(ZoneId.systemDefault()).let { it.hour * 60 + it.minute }

    companion object {
        /** Geçmişte döngü kayıtlarının cihaz kimliği öneki (telefondaki MonitorService.CYCLE_LOG_PREFIX). */
        const val CYCLE_LOG_PREFIX = "cycle:"
        /** Döngü komutunun cihazdan dönen değişikliği bu süre içinde gelirse geçmişe ayrıca yazılmaz. */
        const val CYCLE_SENT_MS = 2 * 60_000L
        /** Demo simülasyonu: [demo]'nun `op` değerleri (telefondakilerle aynı). */
        const val DEMO_TOGGLE = "toggle"
        const val DEMO_ONLINE = "online"
        const val DEMO_POWER = "power"
        private const val DEMO_JITTER_MS = 60_000L

        private const val TAG = "SwitchGuard"
        private const val LIVE_ENERGY_REFRESH_MS = 90_000L
        private const val LIVE_ENERGY_SECONDS = 120
        private const val LIVE_ENERGY_WS_REFRESH_MS = 50_000L
        private const val LIVE_ENERGY_WS_SECONDS = 60
        private const val EWELINK_COUNTER_MS = 60 * 60_000L
        private val EWELINK_IO = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "ewelink-io").apply { isDaemon = true } }
        private const val POWER_STALE_MS = 5 * 60_000L
        private const val LOOP_MS = 15_000L
        private const val HEARTBEAT_MS = 60_000L
        /** Cihazların durumunun alınamadığı durumlar. */
        private val BLIND_STATES = setOf(ConnState.CONNECTING, ConnState.NO_INTERNET, ConnState.ERROR, ConnState.AUTH_ERROR)
        private const val RESYNC_MS = 5 * 60_000L
        /** Anlık bağlantı canlıyken başarısız senkronun yeniden deneme aralıkları (sonuncusu tekrarlanır). */
        private val SYNC_RETRY_MS = longArrayOf(15_000, 30_000, 60_000, 120_000)
        private const val ESCALATION_RETRY_MS = 60_000L
        private const val TG_POLL_MS = 15_000L
        private const val CHARGER_CONFIRM_MS = 60_000L
        private const val WEATHER_MS = 30 * 60_000L
        private const val WEATHER_RETRY_MS = 5 * 60_000L
        private const val TG_BLOCKED_MS = 30 * 60_000L
        private const val MAX_STATUS_DEVICES = 40
        private const val MAX_TG_CHARS = 3900
        private const val ENERGY_CHECK_MS = 30 * 60_000L
        /** Dünkü tüketim gece yarısından bu kadar sonra değerlendirilir (son ölçümler yazılsın). */
        private const val ENERGY_DAY_DELAY_MS = 30 * 60_000L
        /** Yeniden denemenin işe yaramayacağı Telegram hataları: 400 sohbet yok, 401 anahtar geçersiz, 403 bot engellendi. */
        private val PERMANENT_TELEGRAM_ERRORS = setOf(400, 401, 403)
        const val MAX_TEST_DELAY_MS = 60_000L

        /**
         * Telegram gönderimleri. Süreç boyunca tek ve hiç kapatılmaz: izleme durdurulurken kuyruğa giren
         * "alarm kapatıldı" mesajı da gidebilsin.
         */
        private val TELEGRAM = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "telegram").apply { isDaemon = true } }
        /** Canlılık adresi, ntfy ve webhook istekleri: yavaş bir adres Telegram'ı ya da izlemeyi bekletmesin. */
        private val HOOKS = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "hooks").apply { isDaemon = true } }
        private const val CONFIRM_DELAY_MS = 5_000L
        /**
         * Tuya ücretsiz planı ayda ≈26 bin API çağrısı verir; her senkron 2 çağrı.
         * Mesaj servisi açıkken 15 dk'da bir (≈6 bin/ay), değilse 5 dk'da bir (≈17 bin/ay).
         */
        private const val TUYA_RESYNC_MS = 15 * 60_000L
        private const val TUYA_POLL_MS = 5 * 60_000L
        private const val TUYA_COUNTER_MS = 60 * 60_000L
        private const val TUYA_COUNTER_SOON_MS = 15 * 60_000L
        private const val TUYA_LOCAL_INFO_MS = 6 * 60 * 60_000L
        private const val TUYA_LOCAL_KEY_RETRY_MS = 15 * 60_000L
        private const val NET_CHECK_MS = 15_000L
        /** Kullanıcı "Yenile / Buluttan al" dedi: art arda basmalarda kota harcanmasın. */
        private const val TUYA_COUNTER_FORCE_MS = 60_000L
        private const val TUYA_COUNTER_OVERLAP_MS = 30 * 60_000L
        /** Tuya cihaz kayıtlarını ücretsiz 7 gün saklar; bir dakika pay bırakılır. */
        private const val TUYA_LOG_KEEP_MS = 7 * 86_400_000L - 60_000L
        /** Tuya güç/sayaç okumaları motoru bekletmesin. */
        private val TUYA_IO = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "tuya-io").apply { isDaemon = true } }

        /** Ana pencere görünür ve simge durumunda değil (telefondaki AlarmActivity.appInFront karşılığı). */
        @Volatile var appInFront = false
        /** Bekleme ekranı açık (anlık güç ve cihaz widget'ları görünür; eWeLink gücü canlı istenir). */
        @Volatile var standbyShown = false
        private const val TUYA_BLOCKED_MS = 30 * 60_000L
        private const val TUYA_CONNECT_TIMEOUT_MS = 60_000L
        /** Masaüstü: iki tick arasında duvar saati bundan fazla ilerlediyse bilgisayar uyumuştur. */
        private const val SLEEP_GAP_MS = 60_000L
        /** Masaüstü: bu ve daha uzun uykular geçmişe yazılır. */
        private const val SLEEP_LOG_MS = 2 * 60_000L
        private val SEVERITY = listOf(
            ConnState.LIVE, ConnState.POLLING, ConnState.CONNECTING,
            ConnState.NO_INTERNET, ConnState.ERROR, ConnState.AUTH_ERROR,
        )
    }
}
