package com.macerce.switchguard.service

import com.macerce.switchguard.core.FirmwareUpdates
import com.macerce.switchguard.core.StepResult
import com.macerce.switchguard.core.TraceStep
import com.macerce.switchguard.core.StateSnapshot
import com.macerce.switchguard.core.ConfirmOff
import com.macerce.switchguard.api.HookClient
import com.macerce.switchguard.core.Heartbeat
import com.macerce.switchguard.core.AlertHooks
import com.macerce.switchguard.core.LoopGuard
import com.macerce.switchguard.core.RunPolicy
import com.macerce.switchguard.core.ScriptRunner
import com.macerce.switchguard.core.Helper
import com.macerce.switchguard.core.Helpers
import com.macerce.switchguard.core.TextTemplate
import com.macerce.switchguard.core.SendTarget
import com.macerce.switchguard.core.AutoAction
import com.macerce.switchguard.core.TraceEntry
import com.macerce.switchguard.core.TraceOutcome
import com.macerce.switchguard.core.TelegramAuth
import com.macerce.switchguard.core.TuyaListenerCheck
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.macerce.switchguard.R
import com.macerce.switchguard.api.ApiException
import com.macerce.switchguard.api.AuthException
import com.macerce.switchguard.api.EwelinkClient
import com.macerce.switchguard.api.EwelinkLan
import com.macerce.switchguard.api.EwelinkSocket
import com.macerce.switchguard.api.WeatherClient
import com.macerce.switchguard.core.RouteMerge
import com.macerce.switchguard.core.WakeScheduler
import com.macerce.switchguard.core.Environment
import com.macerce.switchguard.api.TelegramClient
import com.macerce.switchguard.api.TelegramException
import com.macerce.switchguard.api.TuyaAuthException
import com.macerce.switchguard.api.TuyaClient
import com.macerce.switchguard.api.TuyaExpiredException
import com.macerce.switchguard.api.TuyaSocket
import com.macerce.switchguard.core.ActionKind
import com.macerce.switchguard.core.AlarmReminders
import com.macerce.switchguard.core.AlertAction
import com.macerce.switchguard.core.AppLanguage
import com.macerce.switchguard.core.AutoRetry
import com.macerce.switchguard.core.CycleEngine
import com.macerce.switchguard.core.CycleEventKind
import com.macerce.switchguard.core.CycleResult
import com.macerce.switchguard.core.CycleRun
import com.macerce.switchguard.core.CycleTarget
import com.macerce.switchguard.core.Automation
import com.macerce.switchguard.core.AutomationEngine
import com.macerce.switchguard.core.BlindWatch
import com.macerce.switchguard.core.Change
import com.macerce.switchguard.core.ChangeDetector
import com.macerce.switchguard.core.ChangeLabels
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.Demo
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.DurationText
import com.macerce.switchguard.core.CallMode
import com.macerce.switchguard.core.DeviceCategory
import com.macerce.switchguard.core.Escalation
import com.macerce.switchguard.core.Recipient
import com.macerce.switchguard.core.EventArgs
import com.macerce.switchguard.core.EventStrings
import com.macerce.switchguard.core.EnergyWatch
import com.macerce.switchguard.core.MonitorGap
import com.macerce.switchguard.core.OfflineGrace
import com.macerce.switchguard.core.OutageWatch
import com.macerce.switchguard.core.TelegramBot
import com.macerce.switchguard.core.ChatCommand
import com.macerce.switchguard.core.ChatTemplate
import com.macerce.switchguard.core.Watchdog
import com.macerce.switchguard.core.RuleEngine
import com.macerce.switchguard.core.Scene
import com.macerce.switchguard.core.DeviceGroup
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
import com.macerce.switchguard.ui.Actions
import com.macerce.switchguard.ui.AlarmActivity
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

/**
 * Cihazları izleyen foreground service.
 *
 * Kaynaklar: WebSocket (anlık), periyodik HTTP senkronu (kaçan olaylar için), WebSocket
 * kullanılamazsa HTTP sorgulama. Tüm mantık tek bir worker thread'de çalışır.
 * eWeLink ve Tuya birbirinden bağımsız iki kaynaktır; cihaz listeleri [Cloud]'a göre birleştirilir.
 *
 * Zamanlama: telefon uyanıkken [handler] döngüsü, uyurken AlarmManager "tick"i aynı [tick]'i çağırır.
 */
class MonitorService : Service() {
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(AppLanguage.wrap(newBase))


    private lateinit var store: Store
    private lateinit var log: EventLog
    private lateinit var client: EwelinkClient
    private lateinit var notifier: Notifier
    private lateinit var socket: EwelinkSocket
    private lateinit var worker: HandlerThread
    private lateinit var handler: Handler
    private lateinit var strings: EventStrings
    private val labels: ChangeLabels get() = strings.labels
    private lateinit var metrics: MetricsLog
    private lateinit var runtime: RuntimeState
    private var automations = newEngine()

    /** Kural motoru; tetiklenişler kural izine yazılır. */
    private fun newEngine() = AutomationEngine().also { e ->
        e.onTrace = { com.macerce.switchguard.data.TraceLog.record(this, it) }
        e.onLockout = { onLoopLockout(it) }
        // Tek kipte önceki çalışması sürüyorsa (ya da sıra/aynı anda sınırı doluysa) yeni tetikleniş yok sayılır.
        e.busy = { a -> runDecision(a) == RunPolicy.Decision.SKIP }
        // Geçmiş istatistiği koşulu: sensör geçmişi veritabanından.
        e.history = { id, k, from, to -> runCatching { MetricsLog.get(this).sensorSamples(id, k, from, to) }.getOrDefault(emptyList()) }
    }

    /**
     * Döngü koruması: kural bir saatte çok kez çalıştı. Kuralın süren adımları (ör. "geri getir") iptal, kural kapatılır,
     * alarm çalar. Yalnız kuralın KENDİSİNİN açıp kapattığı cihazlar kapatılıp kapalı bırakılır ([LoopGuard]); kuralı
     * başlatan cihaza (ör. "dondurucunun gücü düştü") ve kapatırken onay istenen ya da kritik cihazlara dokunulmaz.
     * Kullanıcı cihazları kontrol edip kuralı yeniden açar.
     */
    private fun onLoopLockout(unit: Automation) {
        val baseId = Automation.baseId(unit.id)
        val rule = store.automations.firstOrNull { it.id == baseId } ?: unit
        runtime.scriptRuns = runtime.scriptRuns.filterNot { Automation.baseId(it.automationId) == baseId }
        automations.cancelPending(baseId)
        // Kategori ya da ek tetikleyici kopyası değil, kuralın kendisi kapatılır.
        store.saveAutomation(rule.copy(enabled = false))
        val byId = store.snapshots.associateBy { it.id }
        val plan = LoopGuard.plan(rule.flatActions, byId, store.groups, store.scenes) { id -> id in store.confirmOff || isCritical(id) }
        plan.turnOff.forEach { (d, ch) -> sendAutomationSwitch(rule.name, d, ch, on = false, attempt = 1, logSuccess = true) }
        val off = plan.offDevices.joinToString(", ") { it.name }
        var text = if (off.isNotEmpty()) getString(R.string.loop_guard_alarm, rule.name, rule.loopGuard, off)
        else getString(R.string.loop_guard_alarm_none, rule.name, rule.loopGuard)
        if (plan.kept.isNotEmpty()) text += " " + getString(R.string.loop_guard_kept, plan.kept.joinToString(", ") { it.name })
        val first = plan.offDevices.firstOrNull()
        log.add(first?.id.orEmpty(), first?.name ?: rule.name, EventKind.AUTOMATION, text, AlertAction.ALARM.name)
        addAlarm(text, store.rulesFor(first?.id.orEmpty()).soundUri, critical = true)
    }

    private val blindWatch = BlindWatch()
    /** Kapatılan ama sürmekte olan alarmların hatırlatmaları (bkz. [checkReminders]). */
    private var reminders = AlarmReminders()

    /** Başlarken diskteki kayıttan yüklenir (bkz. [restoreRuntime]). */
    private var grace = OfflineGrace()
    private var outage = OutageWatch()
    private val retries = AutoRetry()
    private val retryRunnable = Runnable { retryTick(System.currentTimeMillis()) }
    private var running = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var authFailed = false
    private var wsUnsupported = false
    /** Anlık bağlantının neden kurulamadığı; periyodik senkron bu açıklamayı silmesin diye saklanır. */
    private var wsIssue = ""
    private var reconnectAttempt = 0
    private var nextReconnectAt = 0L
    private var lastSyncAt = 0L
    /** Anlık bağlantı canlıyken üst üste başarısız senkron sayısı (bkz. [retrySyncSoon]). */
    private var syncRetryAttempt = 0
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    /** Kanal gücü izlenen cihazlar: son canlı enerji isteği, son gelen kanal gücü, "veri yok" uyarısı verildi mi. */
    private val liveEnergyRequestedAt = mutableMapOf<String, Long>()
    private val channelPowerSeenAt = mutableMapOf<String, Long>()
    private val powerStaleWarned = mutableSetOf<String>()

    private lateinit var tuya: TuyaClient
    private lateinit var tuyaSocket: TuyaSocket
    private var tuyaIssue = ""
    private var tuyaReconnectAttempt = 0
    private var tuyaNextConnectAt = 0L
    private var lastTuyaSyncAt = 0L
    private var tuyaSyncRetryAttempt = 0
    /** Bilgiler hatalı ya da deneme süresi bitmiş: kota harcamamak için seyrek denenir. */
    private var tuyaBlocked = false
    /** Bu cihaz Tuya mesajlarının sessiz yedeği mi (mesajlar aynı anahtarları kullanan başka cihaza gidiyor). */
    private val tuyaFailover = TuyaListenerCheck()
    /** Tuya mesaj servisi en son ne zaman hazır oldu (elapsedRealtime); kapalıyken 0. */
    private var tuyaReadySince = 0L
    private var tuyaWarned = false

    /** Demo: gücü düşürülmüş kanallar (cihaz → kanallar) ve son dalgalanma zamanı. */
    private val demoStalled = mutableMapOf<String, MutableSet<Int>>()
    private var lastDemoJitterAt = 0L

    /** Kaynakların ayrı ayrı durumu; ekrana ikisinin kötüsü yansır (bkz. [publishState]). */
    private var ewState: Pair<ConnState, String>? = null
    private var tuyaState: Pair<ConnState, String>? = null

    /**
     * Tek uyanma: birçok yerden istenen "şu vakitte tick()" birikmez; yalnızca en erken vakit için tek bir gönderi
     * durur ([WakeScheduler]). 15 sn'lik [loop], [retryRunnable] ve [cycleRunnable] zaten tekil.
     */
    private val wake = WakeScheduler()
    private val tickRunnable = Runnable {
        wake.fired()
        tick()
    }

    /** [delayMs] sonra tick(); daha erken bir uyanma kuruluysa yeni gönderi eklenmez. */
    private fun wakeIn(delayMs: Long) {
        val at = SystemClock.uptimeMillis() + delayMs.coerceAtLeast(0)
        // Kaldır-kur ikilisi yalnızca izleme thread'inde yapılsın (başka thread'den gelirse oraya aktarılır).
        if (Looper.myLooper() != handler.looper) {
            handler.post { wakeIn(at - SystemClock.uptimeMillis()) }
            return
        }
        if (wake.request(at)) {
            handler.removeCallbacks(tickRunnable)
            handler.postAtTime(tickRunnable, at)
        }
    }

    /**
     * Ağ işleri izleme thread'ini bekletmesin (kötü ağda tek istek 30 sn sürebilir; bu sırada gelen olaylar ve alarmlar
     * kuyrukta beklerdi). Senkronlar ve bağlantı kurma [syncIo]'da, cihaz komutları [commands]'ta çalışır; sonuçlar
     * handler'a gönderilir, durum yalnızca izleme thread'inde değişir. [commands] tek thread'li: aynı cihaza aynı anda
     * iki komut gitmez ve komutlar uzun bir senkronu beklemez.
     */
    private val syncIo = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "monitor-sync").apply { isDaemon = true } }
    private val commands = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "monitor-cmd").apply { isDaemon = true } }
    /** Sürmekte olan senkron ya da bağlanma: üst üste binmesin. */
    private var ewSyncBusy = false
    private var tuyaSyncBusy = false
    private var reconnectBusy = false

    private val loop = object : Runnable {
        override fun run() {
            tick()
            handler.postDelayed(this, LOOP_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = Store.get(this)
        log = EventLog.get(this)
        metrics = MetricsLog.get(this)
        runtime = RuntimeState.get(this)
        client = EwelinkClient(store)
        notifier = Notifier(this, store)
        strings = EventLog.strings(this)
        worker = HandlerThread("monitor").also { it.start() }
        handler = Handler(worker.looper)
        socket = EwelinkSocket(store, socketListener)
        EwelinkClient.socket = socket
        tuya = TuyaClient(store)
        tuyaSocket = TuyaSocket(store, tuyaListener)
        instance = this
        // İşçi thread'inin ilk işi: sonraki hiçbir senkron/kayıt, diskteki bekleyen işlerin üstüne yazamasın.
        handler.post { restoreRuntime() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoring()
                return START_NOT_STICKY
            }
            ACTION_DISMISS -> {
                handler.post { dismissAlarm() }
                // Süreç ölmüş ve servis yalnızca bu kapatma için yeniden doğmuş olabilir: izleme açıksa kapanmak
                // yerine devam etsin (bildirim düğmesinden gelen başlatmaya Android izin verir).
                if (!running) {
                    if (store.monitoringEnabled) {
                        runCatching { startMonitoring() }.onFailure {
                            Log.w(TAG, "could not resume monitoring after dismiss", it)
                            stopSelf()
                        }
                    } else stopSelf()
                }
                return if (running) START_STICKY else START_NOT_STICKY
            }
            ACTION_TEST -> {
                val silent = intent.getBooleanExtra(EXTRA_SILENT, false)
                // Gecikme, telefonu kilitleyip alarm ekranının kilit ekranında açıldığını görmek için.
                val delay = intent.getLongExtra(EXTRA_DELAY_MS, 0).coerceIn(0, MAX_TEST_DELAY_MS)
                handler.postDelayed({
                    log.add("", getString(R.string.app_name), EventKind.TEST, strings.test, AlertAction.ALARM.name, EventArgs.Test)
                    addAlarm(getString(if (silent) R.string.test_alarm_line_silent else R.string.test_alarm_line), silent = silent, test = true)
                }, delay)
                return if (running) START_STICKY else START_NOT_STICKY
            }
            ACTION_DEMO -> {
                val op = intent.getStringExtra(EXTRA_DEMO_OP).orEmpty()
                val id = intent.getStringExtra(EXTRA_DEVICE).orEmpty()
                val channel = intent.getIntExtra(EXTRA_CHANNEL, 0)
                // Simülasyon gerçek akıştan geçsin diye izleme kapalıysa önce açılır.
                startMonitoring()
                handler.post { demoSimulate(op, id, channel) }
                return START_STICKY
            }
            ACTION_SYNC -> {
                // Yenile / Buluttan al: eWeLink listesi, Tuya durumları ve prizlerin sayaç kayıtları.
                if (running) handler.post {
                    sync()
                    ewelinkCounterTick(System.currentTimeMillis(), force = true)
                    if (store.hasTuya) {
                        if (!tuyaSyncBusy) syncTuya(discoverShared = true)
                        tuyaCounterTick(SystemClock.elapsedRealtime(), force = true)
                    }
                }
                return START_STICKY
            }
            ACTION_CANCEL_RETRY -> {
                // Kullanıcı geçmişten bekleyen yeniden denemeyi iptal etti (kayıt arayüzde güncellendi).
                val dev = intent.getStringExtra(EXTRA_DEVICE).orEmpty()
                val ch = intent.getIntExtra(EXTRA_CHANNEL, 0)
                if (running) handler.post { retries.cancel(dev, ch); scheduleRetry() }
                return START_STICKY
            }
            ACTION_RUN_RULE -> {
                val id = intent.getStringExtra(EXTRA_RULE).orEmpty()
                startMonitoring()
                handler.post { runRuleNow(id) }
                return START_STICKY
            }
            ACTION_CYCLE -> {
                val id = intent.getStringExtra(EXTRA_CYCLE).orEmpty()
                val start = intent.getBooleanExtra(EXTRA_CYCLE_START, true)
                startMonitoring()
                val delete = intent.getBooleanExtra(EXTRA_CYCLE_DELETE, false)
                handler.post {
                    cycleButton(id, start)
                    // Silinecek döngü önce durdurulur ki bitiş eylemi (ör. hepsini kapat) uygulansın.
                    if (delete) store.deleteCycle(id)
                }
                return START_STICKY
            }
            ACTION_ZONE -> {
                val zoneId = intent.getStringExtra(EXTRA_ZONE).orEmpty()
                val entered = intent.getBooleanExtra(EXTRA_ENTERED, true)
                // İzleme kapatıldıysa bölge kuralları da çalışmaz (öteki otomasyonlar gibi).
                if (!running && !store.monitoringEnabled) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startMonitoring()
                handler.post { onZone(zoneId, entered) }
                return START_STICKY
            }
            ACTION_NETWORK_PINS -> handler.post {
                if (running) { restartLan(); tuyaLocalTick() }
            }
            ACTION_RESTART -> handler.post {
                restartLan()
                authFailed = false
                wsUnsupported = false
                notifier.clearWarning()
                reconnectNow()
                resetTuya()
            }
        }
        startMonitoring()
        return START_STICKY
    }

    // ---------------------------------------------------------------- yaşam döngüsü

    private fun startMonitoring() {
        store.monitoringEnabled = true
        // Demo açıkken güncellemeyle gelen yeni demo cihazları (sensörler) da eklensin.
        runCatching { com.macerce.switchguard.ui.Actions.addMissingDemoDevices(this) }
        val status = notifier.statusNotification(getString(R.string.app_name), getString(R.string.state_connecting))
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Notifier.ID_STATUS, status, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifier.ID_STATUS, status)
        }
        if (running) {
            handler.post { applyWakeMode() }
            return
        }
        running = true
        notifier.clearMonitoringStopped()
        registerNetworkCallback()
        registerPowerReceiver()
        handler.post {
            applyWakeMode()
            // Bu çalışma başladı: bundan sonra beklenmedik bir kapanma "kesinti" sayılır.
            runtime.cleanStop = false
            heartbeat(System.currentTimeMillis(), force = true)
            // Kapatılmamış alarm varsa (ör. telefon yeniden başladı) geri getir; yoksa önceki çalışmada
            // yükseltilip geri alınamamış alarm sesini eski seviyesine döndür.
            store.pendingAlarm.takeIf { it.isNotEmpty() }?.let { notifier.showAlarm(it, silent = runtime.silentAlarm) }
                ?: notifier.restoreAlarmVolume()
            setState(ConnState.CONNECTING)
            runCatching { metrics.prune() }
            SummaryScheduler.schedule(this)
            WeeklyScheduler.schedule(this)
            ZoneWatcher.sync(this)
            sync()
            reconnectNow()
            restartLan()
            tuyaTick(SystemClock.elapsedRealtime())
            handler.post(loop)
        }
        scheduleAlarmTick()
    }

    private fun stopMonitoring() {
        // Kullanıcının kendi kapatması: sonraki açılışta "kesinti" sayılmasın.
        runtime.cleanStop = true
        store.monitoringEnabled = false
        running = false
        LiveState.setConnection(ConnState.STOPPED)
        handler.removeCallbacksAndMessages(null)
        wake.reset()
        EwelinkLan.stop()
        com.macerce.switchguard.api.TuyaLocal.stop()
        com.macerce.switchguard.api.ShellyLan.stop()
        com.macerce.switchguard.api.LocalLan.stopDrivers()
        handler.post {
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
            if (store.watchdogMode == Store.WATCHDOG_SEND) sendBeat(System.currentTimeMillis(), stopped = true)
            automations = newEngine()
            reminders = AlarmReminders()
            notifier.clearBlind()
            notifier.stopAlarm()
            // Kaydırılamayan oturum uyarısı izleme kapatılınca asılı kalmasın.
            notifier.clearWarning()
            StatusSurfaces.refresh(this)
        }
        cancelAlarmTick()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        com.macerce.switchguard.data.TraceLog.flush()
        Store.get(this).flushSnapshots()
        instance = null
        if (EwelinkClient.socket === socket) EwelinkClient.socket = null
        running = false
        networkCallback?.let { getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it) }
        powerReceiver?.let { runCatching { unregisterReceiver(it) } }
        powerReceiver = null
        // İzleme hâlâ açıksa bekçi tick'i kalır: servisi yeniden başlatacak olan odur.
        if (!store.monitoringEnabled) cancelAlarmTick()
        // Kuyruğu boşaltma: stopMonitoring'in temizlik işleri henüz çalışmamış olabilir.
        // quitSafely zamanı gelmiş işleri çalıştırır, ileri tarihli (tick vb.) olanları atar.
        handler.removeCallbacks(loop)
        handler.removeCallbacks(tickRunnable)
        wake.reset()
        EwelinkLan.stop()
        com.macerce.switchguard.api.TuyaLocal.stop()
        com.macerce.switchguard.api.ShellyLan.stop()
        com.macerce.switchguard.api.LocalLan.stopDrivers()
        handler.post {
            socket.close()
            tuyaSocket.close()
            notifier.stopAlarm()
        }
        worker.quitSafely()
        syncIo.shutdownNow()
        commands.shutdown()
        wakeLock?.release()
        wakeLock = null
        if (LiveState.connection.value.state != ConnState.STOPPED) LiveState.setConnection(ConnState.STOPPED)
        // İzleme kullanıcı kapatmadan bittiyse widget "canlı" görünmeye devam etmesin.
        StatusSurfaces.refresh(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** "Her zaman uyanık" modu: açıksa işlemci uyanık tutulur, yerel döngü hiç durmaz. */
    @SuppressLint("WakelockTimeout") // Bilinçli ve kullanıcı seçimi: izleme süresince tutulur.
    private fun applyWakeMode() {
        if (store.alwaysAwake && wakeLock == null) {
            wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "switchguard:monitor")
                .apply { setReferenceCounted(false); acquire() }
        } else if (!store.alwaysAwake) {
            wakeLock?.release()
            wakeLock = null
        }
    }

    // ---------------------------------------------------------------- zamanlama

    private fun tick() {
        // TV: alarm sürüyor ama ekranı kapanmış/arkada kalmışsa yeniden öne getir.
        if (store.pendingAlarm.isNotEmpty()) AlarmActivity.ensureShown(this)
        if (!running) return
        val now = SystemClock.elapsedRealtime()
        val wall = System.currentTimeMillis()

        grace.due(wall).forEach { dispatch(it, store.rulesFor(it.deviceId).actionFor(it.eventType)) }
        checkOutage(wall)
        templateTick(wall)
        cycleTick(wall)
        runAutomations(automations.onTick(store.snapshotsForRules.associateBy { it.id }, store.engineAutomations(), wall, env()))
        retryTick(wall)
        // Kuralların bekleyen adımları ve zamanlayıcılar.
        runsTick(wall)
        helperTick(wall)
        heartbeatTick(wall)
        weatherTick(wall)
        tuyaTick(now)
        demoTick(wall)
        checkReminders(wall)
        checkEscalation(wall)
        checkCalls(wall)
        checkVacation(wall)
        pollTelegram(wall)
        watchdogTick(wall)
        energyTick(wall)
        checkSecrets()
        persistRuntime()
        heartbeat(wall)
        checkBlind(wall)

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

        grace.nextDueAt()?.let { due -> wakeIn((due - wall).coerceAtLeast(0) + 50) }
    }

    /** İzleme fiilen çalışıyor mu (örnek var ama durdurulmuş olabilir). */
    val isMonitoring: Boolean get() = running

    /** AlarmManager tick'i: telefon uyurken de heartbeat ve senkron devam etsin. */
    fun onAlarmTick() {
        if (!running) return
        // tick bitene kadar işlemci uyumasın (kısa ve zaman aşımlı).
        val wl = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "switchguard:tick")
        wl.acquire(20_000)
        handler.post {
            try { tick() } finally { if (wl.isHeld) wl.release() }
        }
        scheduleAlarmTick()
    }

    private fun scheduleAlarmTick() = scheduleTick(this)

    private fun cancelAlarmTick() = getSystemService(AlarmManager::class.java).cancel(tickPendingIntent(this))

    private fun registerNetworkCallback() {
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                handler.post {
                    if (running && !socket.ready) reconnectNow()
                    if (running && store.hasTuya && !tuyaSocket.ready) {
                        tuyaNextConnectAt = 0
                        tuyaTick(SystemClock.elapsedRealtime())
                    }
                    networkChanged()
                }
                // Wi-Fi adı bağlantıdan birkaç saniye sonra okunabilir.
                handler.postDelayed({ networkChanged() }, NETWORK_SETTLE_MS)
            }

            override fun onLost(network: Network) {
                handler.post { networkChanged() }
            }
        }
        getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(cb)
        networkCallback = cb
    }

    // ---------------------------------------------------------------- WebSocket

    private val socketListener = object : EwelinkSocket.Listener {
        override fun onReady() = handler.post {
            requestSpmHistory()
            reconnectAttempt = 0
            nextReconnectAt = 0
            wsIssue = ""
            // Bağlantı yokken kaçan değişiklikleri yakala.
            sync()
        }.let { }

        override fun onEvent(event: WsEvent) = handler.post {
            if (event is WsEvent.Update) applyUpdate(event)
            if (event is WsEvent.Config) applySpmHistory(event)
        }.let { }

        override fun onClosed(reason: String, fatal: Boolean) = handler.post {
            if (!running) return@post
            Log.w(TAG, "WebSocket closed: $reason (fatal=$fatal)")
            if (fatal) {
                wsUnsupported = true
                wsIssue = "${getString(R.string.detail_ws_unsupported)} ($reason)"
                setState(ConnState.POLLING, wsIssue)
            } else {
                scheduleReconnect()
                wsIssue = "${getString(R.string.detail_reconnecting)} ($reason)"
                if (!authFailed) setState(ConnState.POLLING, wsIssue)
            }
        }.let { }

        override fun onAuthRejected() = handler.post {
            if (!running) return@post
            // 5 dk'lık senkronu bekleme: HTTP isteği token'ı yeniler ya da oturumun düştüğünü hemen ortaya çıkarır.
            sync()
            if (!authFailed) scheduleReconnect()
        }.let { }
    }

    private fun reconnectNow() {
        if (!running || authFailed || wsUnsupported || !store.isLoggedIn || reconnectBusy) return
        nextReconnectAt = 0
        reconnectBusy = true
        // Profil, cihaz listesi ve dispatch istekleri ağ thread'inde; sonuç izleme thread'ine döner.
        syncIo.execute {
            val outcome: Exception? = try {
                if (store.userApiKey.isEmpty()) {
                    // Profil yolu bazı App ID'lere kapalı (407); o zaman apikey cihaz listesinden, o da yoksa (yalnız
                    // paylaşılan cihazlar) ev listesinden alınır.
                    try { client.loadProfile() } catch (e: ApiException) { Log.w(TAG, "profile unavailable: ${e.message}") }
                    if (store.userApiKey.isEmpty()) client.getDevices()
                    if (store.userApiKey.isEmpty()) {
                        try { client.loadFamilyApiKey() } catch (e: ApiException) { Log.w(TAG, "family unavailable: ${e.message}") }
                    }
                }
                if (store.userApiKey.isNotEmpty()) socket.connect()
                null
            } catch (e: Exception) {
                e
            }
            handler.post {
                reconnectBusy = false
                if (!running) return@post
                when {
                    outcome is AuthException -> onAuthFailed()
                    outcome != null -> {
                        Log.w(TAG, "WebSocket connect failed", outcome)
                        wsIssue = "${getString(R.string.detail_reconnecting)} (${outcome.javaClass.simpleName}: ${outcome.message})"
                        scheduleReconnect()
                    }
                    store.userApiKey.isEmpty() -> {
                        wsUnsupported = true
                        wsIssue = "${getString(R.string.detail_ws_unsupported)} (no apikey)"
                        Log.w(TAG, "WebSocket unavailable: no apikey")
                        setState(ConnState.POLLING, wsIssue)
                    }
                }
            }
        }
    }

    private fun scheduleReconnect() {
        val delays = longArrayOf(5_000, 15_000, 30_000, 60_000, 120_000)
        nextReconnectAt = SystemClock.elapsedRealtime() + delays[reconnectAttempt.coerceAtMost(delays.size - 1)]
        reconnectAttempt++
        wakeIn(nextReconnectAt - SystemClock.elapsedRealtime() + 50)
    }

    // ---------------------------------------------------------------- durum işleme

    /** HTTP ile tam liste çekip farkları işler. */
    private fun sync() {
        lastSyncAt = SystemClock.elapsedRealtime()
        if (!store.isLoggedIn) {
            // Yalnızca Tuya kullanılıyorsa eWeLink'in girişsiz olması hata değildir.
            if (store.hasTuya || store.demoMode) {
                ewState = null
                if (store.snapshots.any { it.cloud == Cloud.EWELINK }) replaceCloud(Cloud.EWELINK, emptyList())
            } else onAuthFailed()
            return
        }
        if (ewSyncBusy) return
        ewSyncBusy = true
        // Liste ağ thread'inde çekilir; farklar izleme thread'inde işlenir.
        syncIo.execute {
            val result = runCatching { client.getDevices() }
            handler.post {
                ewSyncBusy = false
                if (!running) return@post
                result.onSuccess { devices ->
                    replaceCloud(Cloud.EWELINK, devices)
                    syncRetryAttempt = 0
                    if (authFailed) {
                        authFailed = false
                        notifier.clearWarning()
                    }
                    if (socket.ready) setState(ConnState.LIVE, synced = true)
                    else setState(ConnState.POLLING, wsIssue, synced = true)
                }.onFailure { e ->
                    when (e) {
                        is AuthException -> onAuthFailed()
                        // Anlık bağlantı canlıyken tek bir HTTP hatası izlemeyi durdurmaz (bkz. retrySyncSoon).
                        // Telefonun interneti yok: cihaz "offline" sayılmaz, sadece durum güncellenir.
                        is IOException -> if (socket.ready) retrySyncSoon(e) else setState(ConnState.NO_INTERNET)
                        is ApiException ->
                            if (socket.ready && TokenRefresh.isTransient(e.code)) retrySyncSoon(e)
                            else setState(ConnState.ERROR, getString(R.string.detail_api_error, e.code))
                        else -> setState(ConnState.ERROR, e.message.orEmpty())
                    }
                }
            }
        }
    }

    /**
     * Anlık bağlantı (WebSocket) canlıyken HTTP senkronu düştü (ör. ağ değişiminde tek bir zaman aşımı). İzleme sürüyor,
     * olaylar WebSocket'ten geliyor: durum "internet yok"a çevrilmez (kullanıcı izlemenin koptuğunu sanıyordu; bir sonraki
     * olağan senkron 5 dk sonradır), senkron [SYNC_RETRY_MS] aralıklarıyla yeniden denenir. Bağlantı gerçekten koptuysa
     * WebSocket de düşer (ping/bayatlık denetimi) ve durum oradan güncellenir.
     */
    private fun retrySyncSoon(cause: Exception) {
        val delay = SYNC_RETRY_MS[syncRetryAttempt.coerceAtMost(SYNC_RETRY_MS.size - 1)]
        syncRetryAttempt++
        Log.w(TAG, "eWeLink sync failed while live (${cause.javaClass.simpleName}); retrying in ${delay / 1000}s")
        handler.postDelayed({ if (running && socket.ready) sync() }, delay)
    }

    /**
     * Uygulamadan gönderilen aç/kapa komutu başarılı olunca çağrılır. Bulut, cihazın yeni durumunu
     * ancak cihaz geri bildirdikten sonra (≈1-2 sn) döndürdüğünden hemen senkron yapmak eski durumu
     * geri yazar. Bu yüzden yeni durum hemen uygulanır, bulutla karşılaştırma gecikmeli yapılır.
     */
    fun onControlled(deviceId: String, channel: Int, on: Boolean) {
        if (Demo.isDemo(deviceId)) {
            handler.post { demoUpdate(deviceId) { it.copy(switches = it.switches + (channel to on)) } }
            return
        }
        handler.post { applyUpdate(WsEvent.Update(deviceId, online = null, switches = mapOf(channel to on)), fromCloud = false) }
        val cloud = store.snapshots.firstOrNull { it.id == deviceId }?.cloud
        // Yerel ağdan eklenen cihazın bulutta karşılığı yok: doğrulama yerel ağ duyurusundan gelir.
        if (cloud == Cloud.LAN) return
        val isTuya = cloud == Cloud.TUYA
        handler.postDelayed({
            if (!running) return@postDelayed
            // Tuya'da sonuç mesaj servisinden gelir; kota harcamamak için yalnızca o yoksa sorgulanır.
            if (!isTuya) sync() else if (!tuyaSocket.ready) syncTuya()
        }, CONFIRM_DELAY_MS)
    }

    /** Cihazın bağlı olduğu buluta aç/kapa komutu gönderir. */
    private fun controlSwitch(device: DeviceSnapshot, channel: Int, on: Boolean) {
        when (device.cloud) {
            Cloud.TUYA -> tuya.setSwitch(device, channel, on)
            Cloud.EWELINK -> {
                client.setSwitch(device, channel, on)
                // Alt cihazın (SPM-4Relay) durum değişikliği bulutun anlık mesajıyla gelmiyor: gönderilen (ve
                // doğrulanan) durum hemen karta işlenir.
                if (device.parentId != null) handler.post { applyUpdate(WsEvent.Update(device.id, null, mapOf(channel to on)), fromCloud = false) }
            }
            Cloud.DEMO -> handler.post { demoUpdate(device.id) { it.copy(switches = it.switches + (channel to on)) } }
            Cloud.LAN -> if (!com.macerce.switchguard.api.LocalLan.trySwitch(device, store.localDevices.firstOrNull { it.id == device.id }, channel, on)) {
                throw IOException(getString(R.string.lan_unreachable))
            }
            // Yardımcılar buraya gelmez (executeHelper); gelirse yalnız yerel değer değişir.
            Cloud.HELPER -> HelperControl.switch(this, device.id, on)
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
    /** Yerel ağ keşfi: ayar açık ve eWeLink'e girilmişse çalışır (bkz. [EwelinkLan]). */
    private fun restartLan() {
        // Kullanıcının başka bir ağa bağladığı cihazlar bu ağda aranmaz (bkz. NetworkPin).
        lanNetwork = com.macerce.switchguard.ui.currentSsid(this)
        val reachable = store.localDevices.filter { it.searchable(lanNetwork) }
        val shelly = reachable.filter { it.isShelly }
        if (running && shelly.isNotEmpty()) {
            com.macerce.switchguard.api.ShellyLan.setCredentials(store.shellyAuth)
            com.macerce.switchguard.api.ShellyLan.start(this, shelly, { handler.post { refreshLocal() } }) { id, input, press ->
                handler.post { onButton(id, input, press) }
            }
        } else {
            com.macerce.switchguard.api.ShellyLan.stop()
            com.macerce.switchguard.api.LocalLan.stopDrivers()
        }
        com.macerce.switchguard.api.HaLan.server = store.haServer
        com.macerce.switchguard.api.HaLan.onButton = if (running) { id, input, press -> handler.post { onButton(id, input, press) } } else null
        if (running) com.macerce.switchguard.api.LocalLan.startDrivers(this, reachable, store.shellyAuth) { handler.post { refreshLocal() } }
        else com.macerce.switchguard.api.LocalLan.stopDrivers()
        val locals = store.localDevices.any { it.isSonoff }
        if (!running || !(store.lanControl && store.isLoggedIn) && !locals) {
            EwelinkLan.onPresence = null
            EwelinkLan.stop()
            return
        }
        EwelinkLan.setKeys(store.lanKeys)
        EwelinkLan.onPresence = { handler.post { refreshLocal() } }
        EwelinkLan.onParams = { id, params -> handler.post { applyLanParams(id, params) } }
        EwelinkLan.start(this) { id, switches -> handler.post { applyLan(id, switches) } }
        handler.post { refreshLocal() }
    }

    /** [restartLan]'ın gördüğü Wi-Fi adı; değişince yerel aramalar yeni ağa göre yeniden kurulur. */
    private var lanNetwork: String? = null

    /** Ağ değişti (Wi-Fi'ler arası geçiş dahil): ad değiştiyse yerel aramalar yeni ağa göre yeniden kurulur. */
    private fun networkChanged() {
        if (!running) return
        val now = com.macerce.switchguard.ui.currentSsid(this)
        if (now != lanNetwork) {
            Log.i(TAG, "network ${lanNetwork ?: "-"} -> ${now ?: "-"}")
            restartLan()
        }
        tuyaLocalTick()
    }

    /** Yerel ağdan eklenen cihazların kartları: görülen çevrimiçi, kaybolan çevrimdışı (bkz. [LocalDevice.merge]). */
    private fun refreshLocal() {
        if (!running) return
        val list = store.snapshots
        val next = com.macerce.switchguard.core.LocalDevice.merge(list, store.localDevices) {
            if (com.macerce.switchguard.api.LocalLan.searchable(it)) com.macerce.switchguard.api.LocalLan.reading(it) else null
        }
        if (next != list) process(next)
    }

    /**
     * Yerel ağdan gelen anahtar durumu; yalnızca yerel ağ bu cihaz için yetkiliyse işlenir (bkz. [RouteMerge]):
     * "Yalnız yerel ağ" cihazlarda her zaman, "Otomatik"te bulut anlık bağlantısı kopukken (internet yok,
     * sunucu çöktü). Böylece iki kaynak aynı anda durum yazıp sahte "kapandı/açıldı" alarmı üretmez.
     */
    private fun applyLan(deviceId: String, switches: Map<Int, Boolean>) {
        if (!running) return
        val list = store.snapshots
        val before = list.firstOrNull { it.id == deviceId && (it.cloud == Cloud.EWELINK || it.cloud == Cloud.LAN) } ?: return
        if (before.cloud == Cloud.EWELINK && !RouteMerge.acceptLan(store.routeOf(deviceId), socket.ready)) return
        val after = WsMessages.apply(before, WsEvent.Update(deviceId, online = null, switches = switches))
        if (after == before) return
        process(list.map { if (it.id == after.id) after else it })
    }

    /** eWeLink cihazının yerel duyurusundaki güç ölçümü (anahtar durumuna dokunmaz). */
    private fun applyLanParams(deviceId: String, params: org.json.JSONObject) {
        if (!running) return
        ewelinkCounterMark(deviceId, params)
        val list = store.snapshots
        val before = list.firstOrNull { it.id == deviceId && it.cloud == Cloud.EWELINK } ?: return
        channelPowerSeenAt[deviceId] = System.currentTimeMillis()
        com.macerce.switchguard.core.LivePower.seen(deviceId)
        val after = WsMessages.apply(before, WsEvent.Update(deviceId, online = null, switches = emptyMap(), params = params))
        if (after != before) process(list.map { if (it.id == after.id) after else it })
    }

    private fun replaceCloud(cloud: Cloud, devices: List<DeviceSnapshot>) {
        if (cloud == Cloud.EWELINK) handler.post { requestSpmHistory() }
        // Yoklamayla gelen eWeLink listesi: yerel ağın yetkili olduğu cihazlarda anahtarlar yerel ağdan kalır.
        val merged = if (cloud != Cloud.EWELINK || !store.lanControl) devices else devices.map { d ->
            RouteMerge.apply(d, EwelinkLan.entry(d.id)?.switches, store.routeOf(d.id), socket.ready)
        }
        process(store.snapshots.filter { it.cloud != cloud } + merged)
    }

    /** [fromCloud] false: uygulamanın kendi komutunun yerel yansıması (yerel ağ yetkili olsa da uygulanır). */
    private fun applyUpdate(update: WsEvent.Update, fromCloud: Boolean = true) {
        if (fromCloud) ewelinkCounterMark(update.deviceId, update.params)
        // Kanal gücü (SPM/DualR3: actPow_N) ya da tek kanallı güç ölçerde toplam güç geldi.
        if (update.params?.keys()?.asSequence()?.any { it.startsWith("actPow_") || it == "power" } == true) {
            channelPowerSeenAt[update.deviceId] = System.currentTimeMillis()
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
        override fun onReady() = handler.post {
            if (!running) return@post
            tuyaReconnectAttempt = 0
            tuyaNextConnectAt = 0
            tuyaReadySince = SystemClock.elapsedRealtime()
            tuyaIssue = ""
            // Bağlantı yokken olanları yakala; biriken eski mesajlar bu okumadan eski sayılıp atlanır.
            syncTuya()
        }.let { }

        override fun onEvent(event: TuyaEvent) = handler.post { if (running) applyTuya(event) }.let { }

        override fun onClosed(reason: String, rejected: Boolean) = handler.post {
            if (!running || !store.hasTuya) return@post
            Log.w(TAG, "Tuya message service closed: $reason (rejected=$rejected)")
            tuyaReadySince = 0
            tuyaIssue = getString(if (rejected) R.string.tuya_ws_rejected else R.string.detail_reconnecting) + " ($reason)"
            scheduleTuyaReconnect(rejected)
            if (!tuyaBlocked) setTuyaState(ConnState.POLLING, tuyaIssue)
        }.let { }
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
        // Anlık güncellemeler bu cihazda kapalı: soket açılmaz, 5 dakikada bir yoklanır.
        val live = store.tuyaLive
        if (!live && (tuyaSocket.ready || tuyaReadySince != 0L)) {
            tuyaSocket.close()
            tuyaReadySince = 0
        }
        if (live && !tuyaBlocked && !tuyaSocket.ready && now >= tuyaNextConnectAt) {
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

    // -------- Tuya yerel ağ (bulutsuz, kotasız anlık ölçüm)

    /** Yerel bilgisi (anahtar + DP eşlemesi) en son ne zaman istendi; cihaz başına 6 saatte bir. */
    private val tuyaLocalAskedAt = mutableMapOf<String, Long>()
    private var tuyaLocalInfoBusy = false

    private val tuyaLocalListener = object : com.macerce.switchguard.api.TuyaLocal.Listener {
        override fun onValues(deviceId: String, values: Map<String, Any?>) = handler.post { applyTuyaLocal(deviceId, values) }.let { }
        override fun onLink(deviceId: String, up: Boolean) {
            Log.i(TAG, "Tuya local $deviceId ${if (up) "up" else "down"}")
        }
        override fun onKeyProblem(deviceId: String) = handler.post {
            // Anahtar değişmiş olabilir (yeniden eşleştirme): bir sonraki turda buluttan yeniden alınır.
            store.tuyaLocalKeys = store.tuyaLocalKeys - deviceId
            // Hemen değil, TUYA_LOCAL_KEY_RETRY_MS sonra yeniden istenir: anahtar gerçekten yanlışsa her dakika bulut sorgusu olmasın.
            val wall = System.currentTimeMillis()
            if (wall - (tuyaLocalAskedAt[deviceId] ?: 0L) >= TUYA_LOCAL_KEY_RETRY_MS) tuyaLocalAskedAt[deviceId] = wall - TUYA_LOCAL_INFO_MS + TUYA_LOCAL_KEY_RETRY_MS
        }.let { }
    }

    /**
     * Enerji ölçen Tuya cihazlarına yerel ağdan bağlanır (Ayarlar → İzleme → Yerel ağ kontrolü). Eksik anahtarlar
     * buluttan alınır; yerelden okunan cihazlar bulut sorgusundan çıkar (bkz. [TuyaPowerWatch]).
     */
    private fun tuyaLocalTick() {
        // Wi-Fi/Ethernet yokken (mobil veri) priz zaten erişilemez: boşuna bağlantı denenmez.
        if (!running || !store.hasTuya || !store.lanControl || !onLocalNetwork()) {
            com.macerce.switchguard.api.TuyaLocal.stop()
            return
        }
        // Kullanıcı prizin ağını yazdıysa başka ağda aranmaz; sabit IP'si varsa duyuru beklenmeden ona bağlanılır.
        val pins = store.devicePins
        val net = com.macerce.switchguard.ui.currentSsid(this)
        val energy = store.snapshots.filter { it.cloud == Cloud.TUYA && it.hasEnergy && pins[it.id]?.allows(net) != false }
        val keys = store.tuyaLocalKeys
        val codes = store.tuyaDpCodes
        val wall = System.currentTimeMillis()
        val missing = energy.filter { (it.id !in keys || it.id !in codes) && wall - (tuyaLocalAskedAt[it.id] ?: 0L) >= TUYA_LOCAL_INFO_MS }
        if (missing.isNotEmpty() && !tuyaLocalInfoBusy && !tuyaBlocked) {
            tuyaLocalInfoBusy = true
            missing.forEach { tuyaLocalAskedAt[it.id] = wall }
            syncIo.execute {
                val got = missing.mapNotNull { d -> runCatching { tuya.localInfo(d.id) }.onFailure { Log.w(TAG, "Tuya local key for ${d.id}: ${it.message}") }.getOrNull()?.let { d.id to it } }
                handler.post {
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
        if (devices.isEmpty()) {
            com.macerce.switchguard.api.TuyaLocal.stop()
            return
        }
        val local = com.macerce.switchguard.api.TuyaLocal
        local.fast = { AlarmActivity.appInFront }
        local.powerOf = { id -> store.snapshots.firstOrNull { it.id == id }?.power ?: 0.0 }
        local.seed(store.tuyaLocalSeen.mapNotNull { (id, v) ->
            v.split('|').takeIf { it.size == 2 }?.let { com.macerce.switchguard.core.TuyaLocalProtocol.Announce(id, it[0], it[1]) }
        })
        local.pin(energy.mapNotNull { d -> pins[d.id]?.ip?.let { d.id to it } }.toMap())
        local.onSeen = { a -> handler.post { store.tuyaLocalSeen = store.tuyaLocalSeen + (a.deviceId to "${a.ip}|${a.version}") } }
        local.start(devices, tuyaLocalListener) {
            val wifi = applicationContext.getSystemService(android.net.wifi.WifiManager::class.java)
            val lock = wifi?.createMulticastLock("switchguard-tuya")?.apply { setReferenceCounted(false); acquire() }
            return@start { runCatching { lock?.release() } }
        }
    }

    /** Telefon bir yerel ağa (Wi-Fi ya da Ethernet) bağlı mı. */
    private fun onLocalNetwork(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return false
        return cm.allNetworks.any { n ->
            cm.getNetworkCapabilities(n)?.let {
                it.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) || it.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET)
            } == true
        }
    }

    /** Yerel ağdan gelen Tuya değerleri (durum koduyla). */
    private fun applyTuyaLocal(deviceId: String, values: Map<String, Any?>) {
        if (!running) return
        val list = store.snapshots
        val before = list.firstOrNull { it.id == deviceId && it.cloud == Cloud.TUYA } ?: return
        // Yerelden yanıt veren cihaz çevrimiçidir.
        val after = TuyaParser.apply(before.copy(online = true), values, tuya.scalesFor(deviceId))
        if (after == before) return
        process(list.map { if (it.id == after.id) after else it })
    }

    /** Cihaz sayacı (add_ele) kayıtlarının buluttan en son ne zaman alındığı (elapsedRealtime). */
    private var tuyaCounterAt = 0L
    private var tuyaCounterBusy = false

    /**
     * Enerji ölçen Tuya cihazlarının sayaç bildirimlerini buluttaki cihaz kayıtlarından alır (saatte bir; uygulama
     * açılınca 5 dakikadan eskiyse hemen). Raporlar bunlarla hesaplanır; telefonun o sırada dinleyip dinlemediği önemsizdir.
     */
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
        syncIo.execute {
            try {
                for (id in ids) {
                    runCatching {
                        val wall = System.currentTimeMillis()
                        val oldest = wall - TUYA_LOG_KEEP_MS
                        // Bulut kayıtları birkaç saniye geç düşebilir: biraz geriden başlanır, aynı kayıt iki kez yazılmaz.
                        val from = maxOf(oldest, (metrics.counterSyncedUntil(id) ?: oldest) - TUYA_COUNTER_OVERLAP_MS)
                        metrics.addCounter(id, tuya.counterReadings(id, from, wall), wall)
                    }.onFailure { Log.w(TAG, "Tuya counter sync failed for $id: ${it.message}") }
                }
            } finally {
                handler.post { tuyaCounterBusy = false }
            }
        }
    }

    /** eWeLink güç ölçerlerin son sayaç okumaları (bkz. [com.macerce.switchguard.core.EwelinkCounter]); işçi thread'inde. */
    private val ewelinkMarks: MutableMap<String, com.macerce.switchguard.core.EwelinkCounter.Mark> by lazy {
        com.macerce.switchguard.core.EwelinkCounter.fromJson(runtime.ewelinkCounterMarks).toMutableMap()
    }
    private var ewelinkCounterAt = 0L
    private var ewelinkCounterBusy = false

    /** Cihazın enerji sayacı okundu (bulut iletisi, yerel duyuru ya da saatlik sorgu): aradaki tüketim sayaç kaydı olur. */
    private fun ewelinkCounterMark(deviceId: String, params: org.json.JSONObject?, time: Long = System.currentTimeMillis()) {
        val mark = com.macerce.switchguard.core.EwelinkCounter.mark(params, time) ?: return
        val prev = ewelinkMarks[deviceId]
        if (prev != null && time <= prev.time) return
        if (prev != null && prev.raw == mark.raw && prev.month == mark.month && time - prev.time < EWELINK_COUNTER_MS) return
        val readings = com.macerce.switchguard.core.EwelinkCounter.readings(prev, mark)
        ewelinkMarks[deviceId] = mark
        runtime.ewelinkCounterMarks = com.macerce.switchguard.core.EwelinkCounter.toJson(ewelinkMarks)
        // İlk okumada da kayıt açılır (0 kWh yazılmaz): sayaç dönemi buradan başlar.
        // Tüketim olmasa da okuma, sayacın bu ana kadar doğrulandığını kaydeder (rapor kapsaması).
        if (readings.isNotEmpty() || prev != null) metrics.addCounter(deviceId, readings, time)
    }

    /**
     * eWeLink güç ölçerlerin sayacı saatte bir buluttan okunur (uygulama arka plandayken canlı güç istenmez, ileti
     * gelmeyebilir). Sorgu cihaz başına bir istek, günde 24.
     */
    private fun ewelinkCounterTick(wall: Long, force: Boolean = false) {
        if (ewelinkCounterBusy || authFailed || !store.isLoggedIn) return
        if (!force && ewelinkCounterAt != 0L && wall - ewelinkCounterAt < EWELINK_COUNTER_MS) return
        if (force && wall - ewelinkCounterAt < 60_000L) return
        val ids = store.snapshots.filter { it.cloud == Cloud.EWELINK && it.hasEnergy && it.online && it.parentId == null }.map { it.id }
        ewelinkCounterAt = wall
        requestSpmHistory()
        if (ids.isEmpty()) return
        ewelinkCounterBusy = true
        syncIo.execute {
            val read = ids.mapNotNull { id ->
                runCatching { id to client.getDeviceParams(id) }.onFailure { Log.w(TAG, "eWeLink counter read failed for $id: ${it.message}") }.getOrNull()
            }
            handler.post {
                ewelinkCounterBusy = false
                val now = System.currentTimeMillis()
                for ((id, params) in read) ewelinkCounterMark(id, params, now)
            }
        }
    }

    /** SPM günlük geçmiş isteği: cihaz → kanal yanıtları (4'ü de gelince işlenir); işçi thread'inde. */
    private val spmRound = HashMap<String, Array<String?>>()

    /** SPM-4Relay'lerden 180 günlük günlük enerji geçmişini ister (bkz. [com.macerce.switchguard.core.SpmHistory]). */
    private var spmRequestedAt = 0L

    private fun requestSpmHistory() {
        val now = System.currentTimeMillis()
        if (!socket.ready || now - spmRequestedAt < 10 * 60_000L) return
        // SPM-Main'e 32 röle birimi (128 kanal) bağlanabilir: birimler 3 sn arayla istenir, ana birim boğulmasın.
        // Apikey'ler cihaz listesiyle gelir; liste henüz alınmadıysa istek sonraki eşitlemeye kalır.
        val units = store.snapshots.filter {
            it.cloud == Cloud.EWELINK && it.uiid == SPM_RELAY_UIID && it.online && EwelinkClient.deviceApiKeys.containsKey(it.id)
        }
        if (units.isEmpty()) return
        spmRequestedAt = now
        // Ana birim art arda gelen istekleri kaçırıyor (12 Ara 2026: 4 istekten 2'sine yanıt): kanallar 1,5 sn arayla,
        // birimler 8 sn arayla; 30 sn içinde yanıtlanmayan kanal bir kez daha istenir.
        units.forEachIndexed { i, d ->
            spmRound[d.id] = arrayOfNulls(com.macerce.switchguard.core.SpmHistory.CHANNELS)
            val base = i * 8_000L
            for (ch in 0 until com.macerce.switchguard.core.SpmHistory.CHANNELS) {
                handler.postDelayed({ sendSpmRequest(d.id, ch) }, base + ch * 1_500L)
                handler.postDelayed({ if (spmRound[d.id]?.get(ch) == null) sendSpmRequest(d.id, ch) }, base + 30_000L + ch * 1_500L)
            }
        }
    }

    private fun sendSpmRequest(deviceId: String, channel: Int) {
        if (!socket.ready || spmRound[deviceId] == null) return
        val apikey = EwelinkClient.deviceApiKeys[deviceId] ?: return
        socket.sendUpdate(apikey, deviceId, org.json.JSONObject().put("getKwh_0$channel", 2))
    }

    private fun applySpmHistory(event: WsEvent.Config) {
        val round = spmRound[event.deviceId] ?: return
        var got = false
        for (ch in round.indices) event.config.optString("kwhHistories_0$ch").takeIf { it.isNotEmpty() }?.let { round[ch] = it; got = true }
        if (!got || round.any { it == null }) return
        spmRound.remove(event.deviceId)
        val channels = round.map { com.macerce.switchguard.core.SpmHistory.parse(it) ?: return }
        val now = System.currentTimeMillis()
        val all = org.json.JSONObject(runtime.spmHistory ?: "{}")
        // Toplam cihaz kimliğine, her kanal kendi sayaç kimliğine ("id#kanal") yazılır: rapor ikisini de gösterebilir.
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
            if (meter == event.deviceId) Log.w(TAG, "SPM history $meter: today=${days[0]} kWh, ${result.readings.size} rows (${"%.2f".format(result.readings.sumOf { it.kwh })} kWh)")
        }
        runtime.spmHistory = all.toString()
    }

    /** Açık Tuya prizlerinin gücünü yakından izler; bkz. [TuyaPowerWatch]. */
    private val tuyaPower = TuyaPowerWatch({ runtime.tuyaPowerBudget }, { runtime.tuyaPowerBudget = it })
    private var tuyaPowerBusy = false
    private val tuyaPowerRunnable = Runnable { if (running && store.hasTuya) tuyaPowerTick(SystemClock.elapsedRealtime()) }

    private fun tuyaPowerTick(now: Long) {
        if (tuyaBlocked || tuyaPowerBusy) return
        val month = TuyaPowerWatch.monthOf(System.currentTimeMillis())
        // Mesajlar bu cihaza geliyorsa sorgu yeni bir şey getirmez (kota boşa gider).
        val feedLive = store.tuyaLive && tuyaSocket.ready && !tuyaFailover.standby
        val plan = tuyaPower.plan(store.snapshots, now, AlarmActivity.appInFront, feedLive, month, com.macerce.switchguard.api.TuyaLocal.liveIds())
        handler.removeCallbacks(tuyaPowerRunnable)
        plan.nextInMs?.let { handler.postDelayed(tuyaPowerRunnable, it) }
        if (plan.ids.isEmpty()) return
        tuyaPowerBusy = true
        syncIo.execute {
            val result = runCatching { tuya.getStatus(plan.ids) }
            handler.post {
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
                // Okuma sürerken kurulan zamanlayıcı atlanmış olabilir: sıradaki okumayı kur.
                tuyaPowerTick(SystemClock.elapsedRealtime())
            }
        }
    }

    /** Uygulama öne geldi: açık prizlerin gücü hemen sık okunmaya başlasın. */
    fun onAppFront() = handler.post {
        if (!running) return@post
        tuyaPower.kick()
        tuyaPowerTick(SystemClock.elapsedRealtime())
        tuyaCounterTick(SystemClock.elapsedRealtime(), soon = true)
    }.let { }

    private fun scheduleTuyaReconnect(rejected: Boolean) {
        val delays = longArrayOf(5_000, 15_000, 30_000, 60_000, 120_000, 300_000)
        val delay = if (rejected) TUYA_BLOCKED_MS else delays[tuyaReconnectAttempt.coerceAtMost(delays.size - 1)]
        tuyaReconnectAttempt++
        tuyaNextConnectAt = SystemClock.elapsedRealtime() + delay
        wakeIn(delay + 50)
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
        tuyaTick(SystemClock.elapsedRealtime())
    }

    private fun syncTuya(discoverShared: Boolean = false) {
        val previousSync = lastTuyaSyncAt
        lastTuyaSyncAt = SystemClock.elapsedRealtime()
        if (!store.hasTuya || tuyaSyncBusy) return
        tuyaSyncBusy = true
        syncIo.execute {
            val result = runCatching { tuya.getDevices(discoverShared = discoverShared) }
            handler.post {
                tuyaSyncBusy = false
                if (running && store.hasTuya) applyTuyaSync(result, previousSync)
            }
        }
    }

    /** Tuya senkronunun sonucu (izleme thread'inde). */
    private fun applyTuyaSync(result: Result<List<DeviceSnapshot>>, previousSync: Long) {
        try {
            val known = store.snapshots.filter { it.cloud == Cloud.TUYA }
            val fetched = result.getOrThrow()
            // Soket önceki senkrondan beri hep açıktıysa, senkronun bulduğu her aç/kapa ya da bağlantı değişikliği
            // soketten gelmiş olmalıydı; gelmediyse mesajlar başka bir cihaza gidiyor olabilir (Failover).
            if (tuyaSocket.ready && previousSync != 0L && tuyaReadySince in 1..previousSync) {
                if (tuyaFailover.onSync(TuyaListenerCheck.missed(known, fetched.filterNot { tuya.isShared(it.id) }))) {
                    Log.w(TAG, "Tuya: changes found only by sync; another device seems to receive the messages")
                    notifier.notifyEvent(getString(R.string.tuya_standby_notice))
                }
            }
            // Kilit: son açma yöntemi senkronda kaybolmasın; senkronda değişen alarm/zil değeri olaydır (ilk yükleme değil).
            val carried = com.macerce.switchguard.core.TuyaLock.carry(known, fetched)
            val knownById = known.associateBy { it.id }
            replaceCloud(Cloud.TUYA, carried)
            carried.forEach { d ->
                lockAlerts(d, com.macerce.switchguard.core.TuyaLockEvents.sync(knownById[d.id]?.lock, d.lock))
            }
            tuyaSyncRetryAttempt = 0
            tuyaBlocked = false
            tuyaWarned = false
            when {
                !store.tuyaLive -> setTuyaState(ConnState.POLLING, getString(R.string.tuya_live_off_detail), synced = true)
                tuyaSocket.ready && tuyaFailover.standby -> setTuyaState(ConnState.POLLING, getString(R.string.tuya_standby_detail), synced = true)
                tuyaSocket.ready -> setTuyaState(ConnState.LIVE, synced = true)
                else -> setTuyaState(ConnState.POLLING, tuyaIssue, synced = true)
            }
        } catch (e: TuyaExpiredException) {
            onTuyaBlocked(getString(R.string.tuya_expired))
        } catch (e: TuyaAuthException) {
            onTuyaBlocked(getString(R.string.tuya_auth_error))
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
        handler.postDelayed({ if (running && tuyaSocket.ready) syncTuya() }, delay)
    }

    /** İzleme fiilen durdu: durumu göster, bir kez bildirim ver. */
    private fun onTuyaBlocked(text: String) {
        tuyaBlocked = true
        tuyaSocket.close()
        setTuyaState(ConnState.ERROR, text)
        if (!tuyaWarned) {
            tuyaWarned = true
            notifier.notifyEvent(text)
        }
    }

    private fun applyTuya(event: TuyaEvent) {
        // Soketten olay geldi: mesajlar bu cihaza geliyor (yedek değil).
        tuyaFailover.onEvent()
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

    /**
     * Kilit olayları: hepsi olay günlüğüne ve bildirime; kritik olanlar (zorlama, hatalı deneme, darbe ...) cihaz
     * izleniyorsa alarm çaldırır. Kapıdan açma talebi de bildirim olur; şerit cihaz sayfasında görünür.
     */
    private fun lockAlerts(device: DeviceSnapshot, events: List<com.macerce.switchguard.core.LockEvent>) {
        if (events.isEmpty()) return
        val monitored = device.id in store.monitoredIds()
        for (e in events) {
            val text = com.macerce.switchguard.ui.lockEventText(this, e, device.name)
            val critical = e.severity == com.macerce.switchguard.core.LockSeverity.CRITICAL
            log.add(device.id, device.name, EventKind.LOCK, text, if (critical && monitored) AlertAction.ALARM.name else AlertAction.NOTIFY.name)
            if (critical && monitored) notifier.showAlarm(listOf(text))
            else notifier.notifyEvent(text, title = device.name, key = "lock:${device.id}:${e.name}")
        }
    }

    /** Widget'lar güç değişimiyle en son ne zaman tazelendi. */
    private var lastWidgetPower = 0L
    private var widgetPowerQueued = false
    private val widgetPowerRefresh = Runnable {
        widgetPowerQueued = false
        if (!running) return@Runnable
        DeviceWidget.updateAll(this)
        lastWidgetPower = System.currentTimeMillis()
    }

    private fun process(current: List<DeviceSnapshot>) {
        val wall = System.currentTimeMillis()
        // Bekleme süresi dolmuş kopmalar önce verilir: cihaz bu arada geri geldiyse (servis kapalıydı,
        // tick gecikti) sıra "koptu → geldi" olur, uzun kopma "kısa kopma" sayılıp yutulmaz.
        grace.due(wall).forEach { dispatch(it, store.rulesFor(it.deviceId).actionFor(it.eventType)) }
        val previous = store.snapshots.associateBy { it.id }
        // Otomasyonlar grupları da cihaz sayar: grubun durumu üyelerinden türetilir.
        val groups = store.groups
        val helpers = store.helpers
        val previousAuto = if (groups.isEmpty() && helpers.isEmpty()) previous else store.rulesSnapshots(store.snapshots, helpers).associateBy { it.id }
        store.snapshots = current
        runCatching { metrics.record(previous, current, wall) }
        // Cihaz düğmesi widget'ları açık/kapalı ve bağlantı değişince tazelenir.
        if (current.any { d -> previous[d.id]?.let { it.online != d.online || it.switches != d.switches } != false }) {
            DeviceWidget.updateAll(this)
            lastWidgetPower = wall
        } else if (current.any { d -> previous[d.id]?.let { it.power != d.power || it.channelPower != d.channelPower } == true }) {
            // Widget'lardaki anlık watt da güncel kalsın; sık gelen güç ölçümlerinde en çok 15 sn'de bir. Bekleme içinde
            // gelen son değişiklik için sonradan bir kez yenilenir: yoksa widget (ör. yük bitince) eski watt'ta kalır.
            val wait = WIDGET_POWER_EVERY_MS - (wall - lastWidgetPower)
            if (wait <= 0) {
                handler.removeCallbacks(widgetPowerRefresh)
                widgetPowerQueued = false
                DeviceWidget.updateAll(this)
                lastWidgetPower = wall
            } else if (!widgetPowerQueued) {
                widgetPowerQueued = true
                handler.postDelayed(widgetPowerRefresh, wait)
            }
        }
        val changes = ChangeDetector.detect(previous, current.associateBy { it.id }, store.monitoredIds())
        changes.forEach(::handle)
        runAutomations(automations.onStates(previousAuto, store.rulesSnapshots(current, helpers).associateBy { it.id }, store.engineAutomations(current), wall, env()))
        persistRuntime()
        heartbeat(wall)
    }

    /** Önceki süreçten kalan bekleyen işleri yükler; servis oluşurken işçi thread'inin ilk işi olarak çalışır. */
    private fun restoreRuntime() {
        grace = OfflineGrace.fromJson(runtime.grace)
        outage = OutageWatch.fromJson(runtime.outage)
        automations.restore(runtime.automationState, store.engineAutomations())
        reminders = AlarmReminders.fromJson(runtime.reminders)
        // Önceki süreçten kalan "izleyemiyor" uyarısı: yeni süreç o kesintiyi bilmez, düzelince kaldıramazdı.
        notifier.clearBlind()
        if (store.monitoringEnabled) reportGap(System.currentTimeMillis())
    }

    /**
     * Önceki çalışma beklenmedik şekilde bittiyse (telefon servisi kapattı, telefon kapalıydı) aradaki
     * süreyi geçmişe yazar ve bildirir: o sürede olan değişiklikler kaçırılmış olabilir.
     */
    private fun reportGap(wall: Long) {
        MonitorGap.detect(runtime.lastAliveAt, runtime.cleanStop, wall)?.let { (from, to) ->
            val args = EventArgs.MonitorGap(from, to)
            val text = args.render(getString(R.string.app_name), strings)
            Log.w(TAG, "monitoring gap ${(to - from) / 1000}s")
            log.add("", getString(R.string.app_name), EventKind.MONITOR_GAP, text, AlertAction.NOTIFY.name, args)
            notifier.notifyEvent(text, title = getString(R.string.notif_monitor_title))
        }
    }

    private var secretsWarned = false

    /** Kayıtlı anahtarlar bu cihazda çözülemedi (ör. veriler başka telefondan kopyalandı): bir kez söylenir. */
    private fun checkSecrets() {
        if (secretsWarned || !store.secretsUnreadable) return
        secretsWarned = true
        Log.w(TAG, "stored secrets can't be decrypted")
        notifier.notifyEvent(getString(R.string.secrets_unreadable), title = getString(R.string.notif_monitor_title))
    }

    /** İzleme uzun süre kör kalınca (internet/bulut/oturum) bir kez uyarır, düzelince bildirir. */
    private fun checkBlind(wall: Long) {
        val connection = LiveState.connection.value
        val blind = connection.state in BLIND_STATES
        when (val signal = blindWatch.update(blind, wall, store.blindAlertMin * 60_000L)) {
            is BlindWatch.Signal.Blind -> {
                val args = EventArgs.MonitorBlind(signal.since)
                val text = args.render(getString(R.string.app_name), strings)
                log.add("", getString(R.string.app_name), EventKind.MONITOR_BLIND, text, AlertAction.NOTIFY.name, args)
                // Oturum düşmesinin kendi kalıcı uyarısı zaten var; ikinci bildirim gürültü olur.
                if (connection.state != ConnState.AUTH_ERROR) {
                    val lines = listOf(text, connection.detail, getString(R.string.blind_hint)).filter { it.isNotEmpty() }
                    notifier.monitorBlind(lines.joinToString("\n"))
                }
            }
            is BlindWatch.Signal.Recovered -> {
                val args = EventArgs.MonitorRestored(signal.from, signal.to)
                val text = args.render(getString(R.string.app_name), strings)
                log.add("", getString(R.string.app_name), EventKind.MONITOR_BLIND, text, AlertAction.NOTIFY.name, args)
                notifier.clearBlind()
                notifier.notifyEvent(text, title = getString(R.string.notif_monitor_title))
            }
            null -> Unit
        }
    }

    private var lastHeartbeatAt = 0L

    /** "Canlıyım" işareti; diske dakikada en çok bir kez yazılır. */
    private fun heartbeat(wall: Long, force: Boolean = false) {
        if (!force && wall - lastHeartbeatAt < HEARTBEAT_MS) return
        lastHeartbeatAt = wall
        runtime.lastAliveAt = wall
    }

    /** Servis beklenmedik şekilde kapanırsa kaldığı yerden devam edebilsin. */
    private fun persistRuntime() {
        runtime.grace = grace.toJson()
        runtime.outage = outage.toJson()
        runtime.automationState = automations.saveState()
        runtime.reminders = reminders.toJson()
    }

    // ---------------------------------------------------------------- otomasyon

    /**
     * eWeLink güç ölçerleri (SPM, DualR3, POWR3…) gücü yalnızca istenince (uiActive) ve kısa süre gönderir. Gücü
     * okuyan kuralın cihazı açıkken istek yenilenir. Veri uzun süre gelmezse bir kez uyarılır; aksi halde
     * son değer ekranda donar ve güç düşmesi hiç fark edilmez.
     */
    private fun keepChannelPowerLive(wall: Long) {
        val byId = store.snapshots.associateBy { it.id }
        // Tuya prizleri gücü kendiliğinden bildirir; istek yalnızca eWeLink için (bkz. [LivePower]).
        val rules = store.engineAutomations()
        // Widget yalnız ekran açıkken görünür: ekran kapalıyken widget için istek atılmaz (eWeLink istek sınırı; cihaz başına
        // 90 sn'de bir istek günde ~960 eder). Gücü okuyan kurallar için istek ekran kapalıyken de sürer.
        val screenOn = runCatching { getSystemService(PowerManager::class.java).isInteractive }.getOrDefault(true)
        val shown = if (!screenOn) emptySet() else DeviceWidget.shownDeviceIds(this) + GroupWidget.shownDeviceIds(this)
        val watched = com.macerce.switchguard.core.LivePower.watched(rules, byId, shown)
        val ids = watched.map { it.id }.toSet()
        // "Veri gelmiyor" uyarısı yalnız gücü okuyan kural varsa; yalnız widget'ta gösterilen cihazda watt gizlenir.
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
                syncIo.execute {
                    try {
                        client.requestLiveEnergy(d, if (socket.ready) LIVE_ENERGY_WS_SECONDS else LIVE_ENERGY_SECONDS)
                    } catch (e: Exception) {
                        Log.w(TAG, "uiActive failed for ${d.id}", e)
                    }
                }
            }
            val seen = channelPowerSeenAt[d.id] ?: wall
            if (d.id in ruleIds && wall - seen >= POWER_STALE_MS && powerStaleWarned.add(d.id)) {
                val text = EventArgs.PowerStale.render(d.name, strings)
                Log.w(TAG, "no channel power from ${d.id} for ${(wall - seen) / 1000}s")
                log.add(d.id, d.name, EventKind.AUTOMATION, text, AlertAction.NOTIFY.name, EventArgs.PowerStale)
                notifier.notifyEvent(text)
            }
        }
    }

    /** Canlılık adresine son istek (bellekte; servis yeniden başlayınca hemen bir istek gider). */
    private var heartbeatAt = 0L

    /** İzleme sağlıklıyken (canlı ya da yoklamada) dış canlılık adresine düzenli GET; durursa dış servis haber verir. */
    private fun heartbeatTick(wall: Long) {
        val url = store.heartbeatUrl
        val healthy = running && LiveState.connection.value.state in setOf(ConnState.LIVE, ConnState.POLLING)
        if (!Heartbeat.due(heartbeatAt, wall, store.heartbeatMin, healthy, url)) return
        heartbeatAt = wall
        syncIo.execute { runCatching { HookClient.ping(url) }.onFailure { Log.w(TAG, "heartbeat failed: ${it.message}") } }
    }

    /** Alarmı ntfy / webhook ile de bildir (gerçek alarm başlayınca ve kapatılınca); haber verme thread'inde. */
    private fun sendHooks(event: AlertHooks.Event, text: String) {
        val ntfy = store.ntfyUrl
        val hook = store.webhookUrl
        if (!Heartbeat.isValidUrl(ntfy) && !Heartbeat.isValidUrl(hook)) return
        val device = deviceName()
        val now = System.currentTimeMillis()
        escalation.execute {
            if (Heartbeat.isValidUrl(ntfy)) runCatching { HookClient.ntfy(ntfy, text, event, device) }.onFailure { Log.w(TAG, "ntfy failed: ${it.message}") }
            if (Heartbeat.isValidUrl(hook)) runCatching { HookClient.webhook(hook, AlertHooks.webhookJson(event, device, text, now)) }
                .onFailure { Log.w(TAG, "webhook failed: ${it.message}") }
        }
    }

    private fun runAutomations(fired: List<Automation>) {
        fired.forEach { startRule(it) }
        // Sessizlik uyarısı verilmiş sensörden yeniden veri geliyor: geçmişe tek kayıt (cihaz başına).
        automations.drainSilenceRecovered().map { it.trigger.deviceId }.distinct().forEach { id ->
            val d = store.snapshots.firstOrNull { it.id == id } ?: return@forEach
            log.add(d.id, d.name, EventKind.AUTOMATION, EventArgs.SensorDataBack.render(d.name, strings), AlertAction.NOTIFY.name, EventArgs.SensorDataBack)
        }
        // Bekleyen adımlar ve "şu olana kadar bekle" (durum değişmiş olabilir).
        runsTick(System.currentTimeMillis())
        // Süre dolumu, gecikmeli eylem, bekleyen adım, zamanlayıcı ya da saatli şablon varsa tam vaktinde uyan.
        val due = listOfNotNull(
            automations.nextDueAt(store.snapshotsForRules.associateBy { it.id }, store.engineAutomations(), env()),
            ChatTemplate.nextAt(store.chatTemplates.orEmpty(), runtime.templateRuns, System.currentTimeMillis()),
            runtime.scriptRuns.filter { !it.queued && it.resumeAt > 0 }.minOfOrNull { it.resumeAt },
            Helpers.nextDueAt(store.helpers),
        ).minOrNull() ?: return
        wakeIn((due - System.currentTimeMillis()).coerceAtLeast(0) + 50)
    }

    // ---------------------------------------------------------------- kural çalışmaları

    private var runSeq = 0L
    private fun newRunId() = "${System.currentTimeMillis()}-${runSeq++}"

    /** Kuralın süren/sıradaki çalışmalarına göre yeni tetiklenişin akıbeti (tetikleyici kopyaları birlikte sayılır). */
    private fun runDecision(a: Automation): RunPolicy.Decision {
        val key = Automation.ruleKey(a.id)
        val mine = runtime.scriptRuns.filter { Automation.ruleKey(it.automationId) == key }
        return RunPolicy.decide(a.mode, a.maxRuns, mine.count { !it.queued }, mine.count { it.queued })
    }

    /** Kural tetiklendi ya da elle başlatıldı: kipine göre başlat, sıraya al ya da yok say. */
    private fun startRule(a: Automation, triggerIndex: Int? = a.triggerIndex, depth: Int = 0) {
        val now = System.currentTimeMillis()
        val key = Automation.ruleKey(a.id)
        val run = ScriptRunner.start(a, now, newRunId(), triggerIndex, depth)
        when (runDecision(a)) {
            RunPolicy.Decision.SKIP -> {
                com.macerce.switchguard.data.TraceLog.record(this, TraceEntry(Automation.baseId(a.id), now, TraceOutcome.BUSY, trigger = a.triggerIndex))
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

    /** Elle çalıştır ("Şimdi çalıştır", bekleme ekranı kartı, başka kuraldan): tetikleyici ve koşullar atlanır. */
    private fun runRuleNow(id: String, depth: Int = 0) {
        val a = store.engineAutomations().firstOrNull { it.id == id } ?: store.automations.firstOrNull { it.id == id } ?: return
        com.macerce.switchguard.data.TraceLog.record(this, TraceEntry(Automation.baseId(a.id), System.currentTimeMillis(), TraceOutcome.MANUAL))
        startRule(a, triggerIndex = null, depth = depth)
        persistRuntime()
    }

    /** Çalışmayı ilerletir ve çıkan eylemleri uygular; bittiyse sıradaki çalışmayı başlatır. */
    private fun advanceRun(a: Automation, run: ScriptRunner.Run, now: Long = System.currentTimeMillis()) {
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
                handler.post { runRuleNow(o.automationId, o.depth) }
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
        val now = System.currentTimeMillis()
        val started = next.copy(queued = false, startedAt = now)
        runtime.scriptRuns = runs.map { if (it.id == next.id) started else it }
        val rule = store.engineAutomations().firstOrNull { it.id == next.automationId } ?: return
        advanceRun(rule, started, now)
    }

    /**
     * Vakti gelen beklemeler ve koşul beklemeleri. Bu arada kapatılan ya da silinen kuralın çalışması atılır;
     * düzenlendiyse güncel hali kullanılır.
     */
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

    /** Yardımcı değişti (kuraldan, uygulamadan, bekleme ekranından): kurallar sanal cihaz değişimi gibi görür. */
    fun onHelpersChanged(old: List<Helper>, new: List<Helper>) {
        handler.post {
            if (!running) return@post
            val wall = System.currentTimeMillis()
            val prev = store.rulesSnapshots(store.snapshots, old).associateBy { it.id }
            val cur = store.rulesSnapshots(store.snapshots, new).associateBy { it.id }
            runAutomations(automations.onStates(prev, cur, store.engineAutomations(), wall, env()))
            persistRuntime()
        }
    }

    /** Süresi dolan zamanlayıcılar kapanır ("bitti" tetikleyicisi). */
    private fun helperTick(wall: Long) {
        val list = store.helpers
        if (Helpers.expire(list, wall) !== list) HelperControl.update(this) { Helpers.expire(it, wall) }
    }

    /** Kural izine eylem sonucu ([step] 0 = ilk eylem). */
    private fun traceStep(a: Automation, step: Int, result: StepResult, error: String = "") =
        com.macerce.switchguard.data.TraceLog.step(this, Automation.baseId(a.id), TraceStep(step, result, System.currentTimeMillis(), error))

    private fun execute(a: Automation, step: Int = 0) {
        fun logMissing(deviceId: String = "") {
            val args = EventArgs.AutoMissing(a.name)
            log.add(deviceId, a.name, EventKind.AUTOMATION, args.render(a.name, strings), "", args)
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
                sendAutomationSwitch(a.name, target, act.channel, on, attempt = 1, logSuccess = true) { sent ->
                    traceStep(a, step, if (sent) StepResult.DONE else StepResult.FAILED)
                }
            }
            ActionKind.SET_LEVEL -> {
                val target = store.snapshots.firstOrNull { it.id == act.deviceId } ?: return logMissing(act.deviceId)
                val local = store.localDevices.firstOrNull { it.id == target.id }
                LiveState.expected.expect(target.id, act.channel, true, System.currentTimeMillis())
                commands.execute {
                    val ok = runCatching { com.macerce.switchguard.api.LocalLan.trySetLevel(local, act.channel, act.level, act.color) }.getOrDefault(false)
                    handler.post {
                        traceStep(a, step, if (ok) StepResult.DONE else StepResult.FAILED)
                        if (ok) log.add(target.id, target.name, EventKind.AUTOMATION, getString(R.string.step_level_done, a.name, levelText(act)), "")
                        else notifier.notifyEvent(getString(R.string.step_level_failed, a.name, target.name))
                    }
                }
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
                // Ağ işi: izleme iş parçacığı beklemesin.
                telegram.execute {
                    val (ok, bad) = runBlocking { Actions.runScene(this@MonitorService, scene, a.name, Automation.baseId(a.id)) }
                    traceStep(a, step, if (bad == 0) StepResult.DONE else StepResult.FAILED, if (bad == 0) "" else "$ok/${ok + bad}")
                }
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
                val scene = com.macerce.switchguard.core.Scene("saved-state", a.name, changes)
                telegram.execute {
                    val (ok, bad) = runBlocking { Actions.runScene(this@MonitorService, scene, a.name, Automation.baseId(a.id)) }
                    traceStep(a, step, if (bad == 0) StepResult.DONE else StepResult.FAILED, "$ok/${ok + bad}")
                }
            }
            ActionKind.ALARM, ActionKind.NOTIFY -> {
                val source = store.snapshotsForRules.firstOrNull { it.id == a.trigger.deviceId }
                val args = EventArgs.AutoAlert(a.name, source?.name)
                val custom = act.text.takeIf { it.isNotBlank() }?.let { TextTemplate.render(it, templateVars(a, source)) }
                val text = custom ?: args.render(source?.name ?: a.name, strings)
                val action = if (act.kind == ActionKind.ALARM) AlertAction.ALARM else AlertAction.NOTIFY
                val rules = store.rulesFor(a.trigger.deviceId)
                val effective = RuleEngine.effective(action, quiet = quietNow(), critical = store.bypassesQuiet(a.trigger.deviceId) ||
                    // Duman, gaz, CO, arıza: sessiz saatte de alarm.
                    (a.trigger.kind == com.macerce.switchguard.core.TriggerKind.SENSOR_ACTIVE && a.trigger.sensor?.safety == true))
                log.add(a.trigger.deviceId, source?.name ?: a.name, EventKind.AUTOMATION, text, effective.name, if (custom == null) args else null)
                val sound = rules.soundUri
                // Tetikleyen cihaz şu an açıksa bildirimde "Kapat" düğmesi (kapatırken onay istenen cihazlarda yok).
                val offTarget = source?.takeIf {
                    a.trigger.kind.usesDevice && it.online && !it.sensorOnly && !DeviceCategory.isCategory(it.id) && !Helpers.isHelper(it.id) &&
                        it.switches[a.trigger.channel] == true &&
                        !ConfirmOff.needed(it.id, false, store.confirmOff, store.groups, store.snapshots.associateBy { d -> d.id })
                }?.let { it.id to a.trigger.channel }
                when (effective) {
                    AlertAction.ALARM -> addAlarm(text, sound, critical = isCritical(a.trigger.deviceId))
                    AlertAction.NOTIFY -> notifier.notifyEvent(text, sound, key = "auto/" + Automation.baseId(a.id), offTarget = offTarget)
                    AlertAction.IGNORE -> Unit
                }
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
            t.kind.usesSensorValue -> t.sensor?.let { k -> source.sensors[k]?.let { com.macerce.switchguard.ui.formatSensor(k, it) } }
            t.kind.usesTemp -> runtime.outdoorTemp?.let { com.macerce.switchguard.ui.formatNumber(it) + " °C" }
            else -> null
        }.orEmpty()
        val now = java.util.Date()
        return TextTemplate.Vars(
            rule = a.name,
            device = source?.name.orEmpty(),
            value = value,
            time = android.text.format.DateFormat.getTimeFormat(this).format(now),
            date = android.text.format.DateFormat.getDateFormat(this).format(now),
        )
    }

    private fun formatWattsPlain(w: Double) = com.macerce.switchguard.ui.formatNumber(Math.round(w).toDouble()) + " W"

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
        escalation.execute {
            val error = runCatching {
                when (target) {
                    SendTarget.NTFY -> HookClient.ntfy(ntfy, text, AlertHooks.Event.RULE, device)
                    SendTarget.WEBHOOK -> HookClient.webhook(hook, AlertHooks.webhookJson(AlertHooks.Event.RULE, device, text, System.currentTimeMillis()))
                    SendTarget.TELEGRAM -> store.telegramRecipients.forEach { r -> TelegramClient.send(store.telegramToken, r.id, text) }
                    null -> Unit
                }
            }.exceptionOrNull()
            handler.post { traceStep(a, step, if (error == null) StepResult.DONE else StepResult.FAILED, error?.message.orEmpty()) }
        }
        log.add(source?.id.orEmpty(), source?.name ?: a.name, EventKind.AUTOMATION, getString(R.string.step_send_log, a.name, text), "")
    }

    /** Yardımcıya aç/kapat/değiştir ya da sayaç eylemi (ağ yok: hemen). */
    private fun executeHelper(a: Automation, step: Int) {
        val act = a.action
        val now = System.currentTimeMillis()
        if (store.helpers.none { it.deviceId == act.deviceId }) {
            val args = EventArgs.AutoMissing(a.name)
            log.add(act.deviceId, a.name, EventKind.AUTOMATION, args.render(a.name, strings), "", args)
            return traceStep(a, step, StepResult.MISSING)
        }
        HelperControl.update(this) { list ->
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
            log.add(a.action.deviceId, a.name, EventKind.AUTOMATION, args.render(a.name, strings), "", args)
            traceStep(a, step, StepResult.MISSING)
            return
        }
        val (targets, kept) = com.macerce.switchguard.data.BusyState.split(this, group.targets(store.snapshots.associateBy { it.id }, on), Automation.baseId(a.id))
        com.macerce.switchguard.data.BusyState.note(this, kept, toast = false)
        // Sonuçlar izleme thread'inde tek tek gelir; hepsi gelince hepsi gittiyse grup adıyla tek satır yazılır.
        var left = targets.size
        var allSent = true
        if (targets.isEmpty()) traceStep(a, step, StepResult.DONE, "0")
        for ((device, channel) in targets) {
            sendAutomationSwitch(a.name, device, channel, on, attempt = 1, logSuccess = false) { sent ->
                if (!sent) allSent = false
                if (--left == 0) traceStep(a, step, if (allSent) StepResult.DONE else StepResult.FAILED)
                if (left == 0 && allSent) {
                    val args = EventArgs.AutoSwitch(a.name, 0, false, on)
                    log.add(group.deviceId, group.name, EventKind.AUTOMATION, args.render(group.name, strings), "", args)
                }
            }
        }
    }

    /**
     * Otomasyonun tek cihaz/kanal komutu. Gidemezse cihazın kendi adıyla kayda düşer ve [AutoRetry]
     * ile yeniden denenir; denemeler bitince "açılmadı/kapanmadı" bildirimi verilir.
     */
    /**
     * Komut [commands] thread'inde gönderilir; sonuç izleme thread'inde kaydedilir ve [done] ile bildirilir
     * (gönderildi mi). Gidemezse yeniden deneme kurulur.
     */
    private fun sendAutomationSwitch(
        automation: String, device: DeviceSnapshot, channel: Int, on: Boolean, attempt: Int, logSuccess: Boolean,
        logId: Long = 0L,
        done: ((Boolean) -> Unit)? = null,
    ) {
        val token = retries.begin(device.id, channel)
        val args = EventArgs.AutoSwitch(automation, channel, device.isMultiChannel, on, attempt = attempt)
        // Otomasyonun yaptığı değişiklik alarm çaldırmasın.
        LiveState.expected.expect(device.id, channel, on, System.currentTimeMillis())
        commands.execute {
            val failure = runCatching { controlSwitch(device, channel, on) }.exceptionOrNull()
            handler.post {
                // Sonuç her zaman işlenir (yeniden deneme/son uyarı); geri çağırma varsa sonucu ona da iletilir.
                val sent = onAutomationSwitched(automation, device, channel, on, attempt, logSuccess, args, failure, token, logId)
                done?.invoke(sent)
            }
        }
    }

    /** [sendAutomationSwitch]'in sonucu (izleme thread'inde). Döner: gönderildi mi. */
    private fun onAutomationSwitched(
        automation: String, device: DeviceSnapshot, channel: Int, on: Boolean, attempt: Int, logSuccess: Boolean,
        args: EventArgs.AutoSwitch, failure: Throwable?, token: Long, logId: Long = 0L,
    ): Boolean {
        // Komut takibi: aynı komutun denemeleri ve sonucu geçmişte tek satırda güncellenir.
        fun record(a: EventArgs.AutoSwitch, action: String): Long {
            val text = a.render(device.name, strings)
            if (logId > 0 && log.update(logId, text, a, action = action)) return logId
            return log.add(device.id, device.name, EventKind.AUTOMATION, text, action, a)
        }
        return if (failure == null) {
            if (logSuccess || attempt > 1) record(args, "")
            true
        } else {
            val e = failure
            val error = e.message.orEmpty()
            Log.w(TAG, "automation \"$automation\": ${device.name} (${device.id}) ch$channel -> ${if (on) "ON" else "OFF"} " +
                "attempt $attempt failed, online=${device.online}: $error", e)
            // Arada aynı cihaz/kanala daha yeni bir komut gittiyse bu eski komut yeniden denenmez ve uyarı vermez.
            val superseded = !retries.isCurrent(device.id, channel, token)
            val retrying = !superseded && retries.failed(automation, device.id, channel, on, attempt, System.currentTimeMillis(), token, logId)
            val failedArgs = args.copy(error = error, retrying = retrying)
            val text = failedArgs.render(device.name, strings)
            val notify = !retrying && !superseded
            val id = record(failedArgs, if (notify) AlertAction.NOTIFY.name else "")
            if (retrying) retries.attachLog(device.id, channel, id)
            if (retrying) scheduleRetry() else if (notify) notifier.notifyEvent(text)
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
        scheduleRetry()
    }

    private fun scheduleRetry() {
        handler.removeCallbacks(retryRunnable)
        val due = retries.nextDueAt() ?: return
        handler.postDelayed(retryRunnable, (due - System.currentTimeMillis()).coerceAtLeast(0) + 50)
    }

    private fun handle(change: Change) {
        val wall = System.currentTimeMillis()
        if (change is Change.Connection) runtime.markOffline(change.deviceId, if (change.to) null else wall)
        // Komutu gidemeyen cihaz geri geldi: beklemeden yeniden dene.
        if (change is Change.Connection && change.to && retries.cameOnline(change.deviceId, wall)) {
            handler.removeCallbacks(retryRunnable)
            handler.post(retryRunnable)
        }
        if (change is Change.Switch) cycleManualCheck(change)
        if (LiveState.expected.consume(change, wall)) {
            // Döngünün yaptığı aç/kapa ayrı satır olmaz; döngünün tek satırlık özetine sayılır.
            if (!(change is Change.Switch && cycleCaused(change, wall))) {
                log.add(change.deviceId, change.name, EventKind.USER, change.describe(labels), "", change.toArgs())
            }
            return
        }
        val action = store.rulesFor(change.deviceId).actionFor(change.eventType)

        if (change is Change.Connection) {
            // Yazılım güncellemesinde yeniden başlama: güncelleme süresi boyunca bekletilir (dönerse olay yazılmaz).
            val updateWait = FirmwareUpdates.updatingUntil(change.deviceId, wall)?.let { it - wall } ?: 0L
            val waitMs = maxOf(store.offlineGraceSec * 1000L, updateWait)
            if (!change.to && waitMs > 0 && action != AlertAction.IGNORE) {
                grace.hold(change, wall, waitMs)
                wakeIn(waitMs + 50)
                return
            }
            if (change.to && grace.cameBack(change.deviceId, wall)) {
                log.add(change.deviceId, change.name, EventKind.SHORT_DROP, strings.shortDrop(change.name), AlertAction.IGNORE.name, EventArgs.ShortDrop)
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

    /** Kopmalar önce elektrik kesintisi algılamasından geçer (bkz. [OutageWatch]). */
    private fun dispatch(change: Change, action: AlertAction) {
        if (change is Change.Connection && !change.to) {
            val wall = System.currentTimeMillis()
            when (val o = outage.offer(change, action, wall, store.monitoredIds().size, store.outageDetect)) {
                is OutageWatch.Offer.Hold -> {
                    wakeIn((o.dueAt - wall).coerceAtLeast(0) + 50)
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
        log.add(change.deviceId, change.name, change.eventType.name, text, effective.name, change.toArgs())
        val sound = rules.soundUri
        when (effective) {
            AlertAction.ALARM -> {
                addAlarm(text, sound, critical = isCritical(change.deviceId))
                // Hatırlatma kapalıyken kayıt tutulmaz: sonradan açılınca eski olaylar birden çalmasın.
                if (store.reminderMin > 0) reminders.onAlarm(change, System.currentTimeMillis())
            }
            AlertAction.NOTIFY -> notifier.notifyEvent(text, sound, key = change.deviceId + "/" + change.eventType.name)
            AlertAction.IGNORE -> Unit
        }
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
            val text = args.render(r.change.name, strings)
            val rules = store.rulesFor(r.change.deviceId)
            val effective = RuleEngine.effective(AlertAction.ALARM, quiet, store.bypassesQuiet(r.change.deviceId))
            log.add(r.change.deviceId, r.change.name, EventKind.REMINDER, text, effective.name, args)
            if (effective == AlertAction.ALARM) addAlarm(text, rules.soundUri, critical = isCritical(r.change.deviceId))
            else notifier.notifyEvent(text, rules.soundUri, key = r.change.deviceId + "/reminder")
        }
        // Hiç alarm çalmadıysa (hepsi bildirime düştü) kapatılacak bir şey yok: hatırlatmalar yeniden kurulur.
        if (store.pendingAlarm.isEmpty()) reminders.onDismiss(wall)
    }

    /**
     * [sound]: olayın cihazına özel ses (yoksa genel ses). [silent]: sessiz test alarmı. Alarm ancak yalnızca sessiz
     * testlerden oluşuyorsa sessiz kalır: gerçek bir olay gelince ses başlar, çalan alarma eklenen sessiz test onu susturmaz.
     * [critical]: olay Kritik kategoride; haber verilen kişilerden aranacak olanlar aranır.
     */
    private fun addAlarm(text: String, sound: String? = null, silent: Boolean = false, test: Boolean = false, critical: Boolean = false) {
        val now = System.currentTimeMillis()
        if (store.pendingAlarm.isEmpty()) {
            runtime.alarmStartedAt = now
            runtime.silentAlarm = silent
        } else if (!silent) runtime.silentAlarm = false
        // İkinci kişiye haber verme ilk gerçek olaydan sayılır; test alarmı kimseye mesaj göndermez.
        if (!test && runtime.realAlarmAt == 0L) {
            runtime.realAlarmAt = now
            val first = Escalation.firstDelay(store.telegramRecipients, store.telegramStages, store.escalateMin)
            if (store.escalationReady && first != null) wakeIn(first * 60_000L + 50)
        }
        if (!test && critical && runtime.criticalAlarmFor != runtime.realAlarmAt) {
            runtime.criticalAlarmFor = runtime.realAlarmAt
            // Vakti çoktan gelmiş kişiler (mesajı almış olanlar) beklemeden aransın.
            if (store.escalationReady) wakeIn(50)
        }
        // ntfy / webhook: test alarmı göndermez.
        if (!test) sendHooks(AlertHooks.Event.ALARM, text)
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
        store.pendingAlarm = store.pendingAlarm + "$time  $text"
        notifier.showAlarm(store.pendingAlarm, sound, silent = runtime.silentAlarm)
        StatusSurfaces.refresh(this)
    }

    private fun isCritical(deviceId: String) = store.categoryOf(deviceId) == DeviceCategory.CRITICAL

    /** Gönderilemeyen haber vermenin geçmişe yazıldığı alarm: her denemede tekrar yazılmasın. */
    private var escalationFailureLoggedFor = 0L
    private var escalationRetryAt = 0L
    /** Gönderim sürüyor: bir sonraki tick aynı mesajı ikinci kez göndermesin. */
    private var escalationInFlight = false

    /**
     * Kademeli haber verme: alarm kişinin bekleme süresi ([Store.stageFor]) içinde kapatılmazsa o kişiye Telegram mesajı
     * gider (alarm başına kişi başı bir kez). "Gördüm" ya da kapatma sonraki kademeleri iptal eder. Gönderilemezse
     * (internet yok) dakikada bir yeniden denenir; kalıcı hata alan kişi bu alarm için atlanır.
     * Ağ işi [telegram] iş parçacığında: yavaş bağlantı izlemeyi (cihaz olaylarını) bekletmesin.
     */
    private fun checkEscalation(wall: Long) {
        if (escalationInFlight || store.pendingAlarm.isEmpty() || !store.escalationReady || wall < escalationRetryAt) return
        val at = runtime.realAlarmAt
        val all = store.telegramRecipients
        val done = runtime.escalatedChats
        val due = Escalation.dueRecipients(all, store.telegramStages, store.escalateMin, at, done, wall)
        if (due.isEmpty()) return
        val minutes = ((wall - at) / 60_000L).toInt().coerceAtLeast(1)
        // Önceki kademede haber verilenler mesajda yazılır: kişi tek başına olmadığını bilsin.
        val earlier = all.filter { it.id in done }.map { it.name }
        // İlk dakikada (hemen haber verilecek kişiler) "1 dakikadır" yerine "çalıyor" yazılır.
        val header = (if (wall - at < 60_000L) getString(R.string.tg_alarm_header_now) else getString(R.string.tg_alarm_header, minutes)) +
            (if (earlier.isNotEmpty()) "\n" + getString(R.string.tg_alarm_earlier, earlier.joinToString(", ")) else "")
        val text = Escalation.message(header = header, lines = store.pendingAlarm, footer = getString(R.string.tg_footer, deviceName()))
        val token = store.telegramToken
        // "Gördüm" düğmesi: kişi alarmı üstlenir, telefondaki alarm susar.
        val button = TelegramBot.button(getString(R.string.tg_ack_button), TelegramBot.ackData(runtime.installTag, at))
        escalationInFlight = true
        // Ayrı thread: yavaş bir sahne ya da Telegram yoklaması haber vermeyi geciktirmesin.
        escalation.execute {
            val sent = mutableListOf<Long>()
            val gaveUp = mutableListOf<Long>()
            var error: Exception? = null
            for (r in due) {
                try {
                    TelegramClient.send(token, r.id, text, markup = button)
                    sent += r.id
                } catch (e: Exception) {
                    Log.w(TAG, "telegram send failed", e)
                    error = e
                    if (e is TelegramException && e.code in PERMANENT_TELEGRAM_ERRORS) gaveUp += r.id
                }
            }
            handler.post { onEscalationSent(at, minutes, sent, gaveUp, due.size, error, wall) }
        }
    }

    private fun onEscalationSent(at: Long, minutes: Int, sent: List<Long>, gaveUp: List<Long>, tried: Int, error: Exception?, wall: Long) {
        escalationInFlight = false
        val name = getString(R.string.app_name)
        if (runtime.realAlarmAt == at) runtime.escalatedChats = runtime.escalatedChats + sent + gaveUp
        if (sent.isNotEmpty()) {
            val args = EventArgs.Escalation(sent.size, minutes)
            log.add("", name, EventKind.ESCALATION, args.render(name, strings), "", args)
            // Gönderim sürerken alarm kapatıldıysa "kapatıldı" mesajı hemen ardından gider.
            if (runtime.realAlarmAt == at) runtime.escalatedFor = at else sendDismissed(at, sent.toSet())
        }
        if (sent.size + gaveUp.size < tried) escalationRetryAt = wall + ESCALATION_RETRY_MS
        if (sent.isEmpty() && escalationFailureLoggedFor != at) {
            escalationFailureLoggedFor = at
            val args = EventArgs.Escalation(0, minutes, error?.let(::telegramError))
            log.add("", name, EventKind.ESCALATION, args.render(name, strings), "", args)
        }
    }

    /** Son telefon araması: aynı anda tek arama yapılabilir, sıradaki kişi [PHONE_CALL_GAP_MS] sonra aranır. */
    private var lastPhoneCallAt = 0L

    /**
     * Kritik alarmda arama: vakti gelen (kendi bekleme süresi dolan) ve arama ayarlı kişiler bu cihazın hattından aranır;
     * alarm sürdükçe [PHONE_CALL_GAP_MS] arayla en çok [PHONE_CALL_TRIES] kez. Arama yalnız haber verir; ne
     * olduğu aynı anda giden Telegram mesajındadır (Android uygulamaların görüşmeye ses vermesine izin vermez).
     * Aranamayan kişi bildirimle haber verilir, yeniden denenmez (arama tekrarı gece herkesi uyandırmasın).
     */
    private fun checkCalls(wall: Long) {
        val at = runtime.realAlarmAt
        if (at == 0L || runtime.criticalAlarmFor != at || store.pendingAlarm.isEmpty() || !store.escalationReady) return
        val called = runtime.calledChats
        val due = Escalation.dueRecipients(store.telegramRecipients, store.telegramStages, store.escalateMin, at, called, wall)
            .filter { it.calls }
        if (due.isEmpty()) return
        val marked = mutableSetOf<Long>()
        for (r in due) {
            when (r.call) {
                CallMode.PHONE -> {
                    // Açıp açmadığı bilinemez: alarm kapatılana ya da "Gördüm" denene dek aralıkla yeniden aranır.
                    val (count, lastAt) = runtime.phoneCalls[r.id] ?: (0 to 0L)
                    if (wall - lastPhoneCallAt < PHONE_CALL_GAP_MS || wall - lastAt < PHONE_CALL_GAP_MS) continue
                    lastPhoneCallAt = wall
                    val error = placePhoneCall(r.callTo)
                    if (error != null) {
                        marked += r.id
                        callFailed(r, error)
                    } else {
                        runtime.phoneCalls = runtime.phoneCalls + (r.id to (count + 1 to wall))
                        if (count + 1 >= PHONE_CALL_TRIES) marked += r.id
                    }
                }
                CallMode.NONE -> Unit
            }
        }
        if (marked.isNotEmpty()) runtime.calledChats = runtime.calledChats + marked
    }

    /** Hata metni döner; arama başladıysa null. Arka planda etkinlik açmadan (Telecom) arar. */
    private fun placePhoneCall(number: String): String? {
        if (checkSelfPermission(android.Manifest.permission.CALL_PHONE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return getString(R.string.call_err_permission)
        }
        val telecom = getSystemService(android.telecom.TelecomManager::class.java) ?: return getString(R.string.call_err_no_phone)
        return runCatching {
            telecom.placeCall(android.net.Uri.fromParts("tel", number.replace(" ", ""), null), android.os.Bundle())
            null
        }.getOrElse { e -> Log.w(TAG, "phone call failed", e); e.message ?: getString(R.string.call_err_no_phone) }
    }

    private fun callFailed(r: Recipient, error: String?) {
        notifier.notifyEvent(getString(R.string.call_failed, r.name, error.orEmpty()).trimEnd(' ', ':'))
    }

    /** Alarm bitti: haber verilenlere kapatıldığı da bildirilir. */
    private fun endEscalation() {
        val at = runtime.realAlarmAt
        if (at != 0L && runtime.escalatedFor == at) sendDismissed(at, runtime.escalatedChats)
        runtime.realAlarmAt = 0
        runtime.escalatedFor = 0
        runtime.escalatedChats = emptySet()
        runtime.criticalAlarmFor = 0
        runtime.calledChats = emptySet()
        runtime.phoneCalls = emptyMap()
    }

    /** "Alarm kapatıldı" mesajı (yalnızca haber verilenlere); yanıt beklenmez, gönderilemezse önemsizdir. */
    private fun sendDismissed(at: Long, chats: Set<Long>) {
        if (!store.escalationReady || chats.isEmpty()) return
        val now = System.currentTimeMillis()
        val text = getString(
            R.string.tg_dismissed,
            DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(now)),
            DurationText.format(now - at, EventLog.durations(this)),
        )
        val token = store.telegramToken
        telegram.execute { chats.forEach { id -> runCatching { TelegramClient.send(token, id, text) } } }
    }

    private fun telegramError(e: Exception): String = when {
        e is TelegramException && e.code == 401 -> getString(R.string.tg_err_token)
        e is TelegramException && e.code == 403 -> getString(R.string.tg_err_blocked)
        e is TelegramException && e.code == 400 -> getString(R.string.tg_err_chat)
        e is TelegramException -> e.message.orEmpty()
        else -> getString(R.string.state_no_internet)
    }

    /** Telefonun kullanıcıya görünen adı ("Xiaomi 11T"); yoksa model. */
    private fun deviceName(): String =
        runCatching { android.provider.Settings.Global.getString(contentResolver, "device_name") }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: Build.MODEL

    /**
     * Alarmı kapatır (bildirimden, alarm ekranından ya da Telegram'dan). [byTelegram]: Telegram'dan üstlenen kişi; o zaman
     * kişilere "kapatıldı" yerine üstlenme mesajı gider ve kapatma ayrıca kaydedilmez (üstlenme kaydı yeter).
     */
    private fun dismissAlarm(byTelegram: String? = null) {
        val lines = store.pendingAlarm
        // Gerçek bir alarm kapatıldı: ntfy / webhook'a kısa haber.
        if (lines.isNotEmpty() && runtime.realAlarmAt != 0L) sendHooks(AlertHooks.Event.DISMISSED, getString(R.string.hooks_dismissed))
        if (lines.isNotEmpty()) {
            if (byTelegram == null) logDismissal(lines.size) else runtime.alarmStartedAt = 0
            reminders.onDismiss(System.currentTimeMillis())
            persistRuntime()
        }
        store.pendingAlarm = emptyList()
        runtime.silentAlarm = false
        if (byTelegram != null) runtime.escalatedFor = 0
        endEscalation()
        notifier.stopAlarm()
        StatusSurfaces.refresh(this)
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
        val wall = System.currentTimeMillis()
        held.forEach { deliverQuietly(it.change) }
        val critical = held.any { store.bypassesQuiet(it.change.deviceId) }
        val effective = RuleEngine.effective(OutageWatch.strongest(held), quiet = quietNow(), critical = critical)
        val app = getString(R.string.app_name)
        val args = EventArgs.Outage(devices)
        val text = args.render(app, strings)
        Log.w(TAG, "power outage: ${held.size} devices dropped together")
        log.add("", app, EventKind.OUTAGE, text, effective.name, args)
        val sound = held.firstNotNullOfOrNull { store.rulesFor(it.change.deviceId).soundUri }
        when (effective) {
            AlertAction.ALARM -> {
                addAlarm(text, sound, critical = held.any { isCritical(it.change.deviceId) })
                if (store.reminderMin > 0) held.forEach { reminders.onAlarm(it.change, wall) }
            }
            AlertAction.NOTIFY -> notifier.notifyEvent(text, sound)
            AlertAction.IGNORE -> Unit
        }
        if (effective != AlertAction.IGNORE) forward("⚡ $text")
    }

    private fun onPowerRestored(from: Long, to: Long) {
        val app = getString(R.string.app_name)
        val args = EventArgs.OutageEnded(from, to)
        val text = args.render(app, strings)
        log.add("", app, EventKind.OUTAGE, text, AlertAction.NOTIFY.name, args)
        notifier.notifyEvent(text)
        forward("🔌 $text")
    }

    /** Kesintinin parçası olan değişiklik: alarm/bildirim olmadan yalnızca geçmişe. */
    private fun deliverQuietly(change: Change) =
        log.add(change.deviceId, change.name, change.eventType.name, change.describe(labels), AlertAction.IGNORE.name, change.toArgs())

    // ---------------------------------------------------------------- Telegram: bildirim, komutlar, "Gördüm"

    /** Akıllı uyarıları (kesinti, tüketim, bekçi) Telegram'daki kişilere de yazar; yanıt beklenmez. */
    private fun forward(text: String, always: Boolean = false) {
        if (!store.escalationReady || !(always || store.telegramForward)) return
        val token = store.telegramToken
        val recipients = store.telegramRecipients
        val footer = getString(R.string.tg_footer, deviceName())
        telegram.execute { recipients.forEach { r -> runCatching { TelegramClient.send(token, r.id, "$text\n\n$footer") } } }
    }

    private fun reply(chatId: Long, text: String) {
        val token = store.telegramToken
        val footer = "— ${deviceName()}"
        telegram.execute { runCatching { TelegramClient.send(token, chatId, "$text\n\n$footer") } }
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
        telegram.execute {
            val result = runCatching { TelegramClient.updates(token, offset) }
            handler.post {
                tgPolling = false
                result.onSuccess { onTelegramUpdates(it) }.onFailure { e ->
                    // Anahtar geçersiz: her 15 sn'de denemenin anlamı yok.
                    if (e is TelegramException && e.code == 401) tgPollAt = System.currentTimeMillis() + TG_BLOCKED_MS
                    else Log.w(TAG, "telegram poll failed: ${e.javaClass.simpleName}")
                }
            }
        }
    }

    private fun onTelegramUpdates(json: String) {
        val now = System.currentTimeMillis()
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
    private fun controlRefusal(): Int = if (store.telegramControl) R.string.tg_control_not_allowed else R.string.tg_control_off

    /** "Gördüm" düğmesi: alarm bu cihazınsa ve hâlâ sürüyorsa üstlenilir, alarm susar. */
    private fun onTelegramButton(u: TelegramBot.Update) {
        val (tag, at) = TelegramBot.parseAck(u.callbackData) ?: return
        // Aynı botu kullanan başka cihazın alarmı: yanıtı o verir.
        if (tag != runtime.installTag) return
        val ok = store.pendingAlarm.isNotEmpty() && runtime.realAlarmAt == at
        if (ok) ackAlarm(u.from)
        val answer = getString(if (ok) R.string.tg_ack_done else R.string.tg_ack_stale)
        val token = store.telegramToken
        telegram.execute {
            runCatching { TelegramClient.answerCallback(token, u.callbackId.orEmpty(), answer) }
            runCatching { TelegramClient.removeButtons(token, u.chatId, u.messageId) }
        }
    }

    /** Alarmı Telegram'dan üstlenen kişi: alarm kapanır, herkese kimin ilgilendiği yazılır. */
    private fun ackAlarm(who: String) {
        val now = System.currentTimeMillis()
        val app = getString(R.string.app_name)
        val name = who.ifEmpty { getString(R.string.tg_someone) }
        val args = EventArgs.TelegramAck(name, now - runtime.realAlarmAt)
        val text = args.render(app, strings)
        log.add("", app, EventKind.TELEGRAM, text, "", args)
        dismissAlarm(byTelegram = name)
        notifier.notifyEvent(text)
        forward("✅ $text", always = true)
    }

    /**
     * Telegram mesajı: "/" komutları ve serbest yazı ("salon ve mutfağı kapat", "klima kaç watt", "kaç derece").
     * Anlaşılmayan serbest yazıya yalnızca özel sohbette yanıt verilir (grupta herkesin konuşması yanıtlanmasın).
     */
    private fun onTelegramText(u: TelegramBot.Update, text: String, now: Long) {
        val age = now - u.date
        val intent = ChatCommand.parse(text)
        if (intent == null) {
            if (u.chatId > 0 && age <= TelegramBot.STATUS_MAX_AGE_MS) reply(u.chatId, getString(R.string.chat_not_understood))
            return
        }
        when (intent) {
            is ChatCommand.Intent.Status -> if (intent.query.isBlank()) return onTelegramCommand(u, TelegramBot.Command.Status, now)
            ChatCommand.Intent.Help -> return onTelegramCommand(u, TelegramBot.Command.Help, now)
            ChatCommand.Intent.Ack -> return onTelegramCommand(u, TelegramBot.Command.Ack, now)
            is ChatCommand.Intent.SetPresence -> return onTelegramCommand(u, TelegramBot.Command.SetPresence(intent.away), now)
            is ChatCommand.Intent.RunScene -> return onTelegramCommand(u, TelegramBot.Command.RunScene(intent.query), now)
            is ChatCommand.Intent.Switch -> return onTelegramSwitch(u, intent, age)
            is ChatCommand.Intent.Batch -> return intent.steps.forEach { onTelegramSwitch(u, it, age) }
            else -> Unit
        }
        // Durumu değiştiren komutlar (süreli, hepsini, onay, döngü) 2 dk, sorular 10 dk eski olabilir.
        if (age > TelegramAuth.maxAge(intent)) {
            if (TelegramAuth.changesState(intent)) reply(u.chatId, getString(R.string.tg_cmd_too_old))
            return
        }
        val control = telegramControl(u)
        val key = TelegramAuth.pendingKey(u.chatId, u.fromId)
        // Durum/güç/sıcaklık soruları: ölçüm geçmişi okunur, iş parçacığında.
        telegram.execute {
            val answer = runCatching { runBlocking { ChatRunner.run(this@MonitorService, intent, u.from, control, key) } }.getOrNull()
            answer?.let { handler.post { reply(u.chatId, it) } }
        }
    }

    /** Birden çok hedefli aç/kapat ("/ac salon, mutfak", "bütün ışıkları kapat"); her cihaz kendi yanıtını verir. */
    private fun onTelegramSwitch(u: TelegramBot.Update, intent: ChatCommand.Intent.Switch, age: Long) {
        if (age > TelegramBot.SWITCH_MAX_AGE_MS) return reply(u.chatId, getString(R.string.tg_cmd_too_old))
        if (!telegramControl(u)) return reply(u.chatId, getString(controlRefusal()))
        if (intent.targets.all { it.isBlank() }) return reply(u.chatId, getString(if (intent.on) R.string.tg_usage_on else R.string.tg_usage_off))
        val devices = store.snapshotsWithGroups
        fun one(d: DeviceSnapshot, ch: Int) =
            if (DeviceGroup.isGroup(d.id)) telegramGroupSwitch(u, d, intent.on) else telegramSwitch(u, d, ch, intent.on)
        for (target in intent.targets) {
            when (val t = ChatCommand.resolve(target, devices)) {
                is ChatCommand.Target.One -> one(t.device, t.channel)
                is ChatCommand.Target.Many -> t.devices.forEach { d ->
                    if (DeviceGroup.isGroup(d.id)) one(d, 0) else d.switches.keys.sorted().forEach { ch ->
                        val kept = if (t.devices.size > 1) com.macerce.switchguard.data.BusyState.split(this, listOf(d to ch)).second else emptyList()
                        if (kept.isEmpty()) one(d, ch) else reply(u.chatId, "🔁 " + com.macerce.switchguard.data.BusyState.text(this, kept.first()))
                    }
                }
                is ChatCommand.Target.NeedChannel -> reply(u.chatId, getString(R.string.tg_need_channel, t.device.name, t.device.switches.size))
                is ChatCommand.Target.Ambiguous -> reply(u.chatId, getString(R.string.tg_ambiguous, t.names.joinToString(", ")))
                ChatCommand.Target.NotFound -> reply(u.chatId, getString(R.string.tg_not_found, target))
            }
        }
    }

    private fun onTelegramCommand(u: TelegramBot.Update, cmd: TelegramBot.Command, now: Long) {
        val age = now - u.date
        when (cmd) {
            TelegramBot.Command.Status -> if (age <= TelegramBot.STATUS_MAX_AGE_MS) reply(u.chatId, statusText())
            TelegramBot.Command.Help -> if (age <= TelegramBot.STATUS_MAX_AGE_MS) reply(u.chatId, getString(R.string.tg_help))
            is TelegramBot.Command.SetPresence -> {
                // Evde/dışarıda kuralları değiştirir: aç/kapa gibi kısa yaş sınırı.
                if (age > TelegramBot.SWITCH_MAX_AGE_MS) return reply(u.chatId, getString(R.string.tg_cmd_too_old))
                Actions.setAway(this, cmd.away, by = u.from.ifEmpty { getString(R.string.tg_someone) })
                reply(u.chatId, getString(if (cmd.away) R.string.tg_presence_away else R.string.tg_presence_home))
            }
            is TelegramBot.Command.RunScene -> {
                if (age > TelegramBot.SWITCH_MAX_AGE_MS) return reply(u.chatId, getString(R.string.tg_cmd_too_old))
                if (!telegramControl(u)) return reply(u.chatId, getString(controlRefusal()))
                val scenes = store.scenes
                val scene = Scene.find(cmd.query, scenes)
                    ?: return reply(u.chatId, getString(R.string.tg_scene_not_found, cmd.query, scenes.joinToString(", ") { it.name }.ifEmpty { "—" }))
                val who = u.from.ifEmpty { getString(R.string.tg_someone) }
                telegram.execute {
                    val (ok, failed) = runBlocking { Actions.runScene(this@MonitorService, scene, "Telegram ($who)") }
                    handler.post { reply(u.chatId, getString(R.string.tg_scene_done, scene.name, ok, failed)) }
                }
            }
            TelegramBot.Command.Ack -> {
                if (age > TelegramBot.STATUS_MAX_AGE_MS) return
                if (store.pendingAlarm.isNotEmpty() && runtime.realAlarmAt != 0L) ackAlarm(u.from)
                else reply(u.chatId, getString(R.string.tg_no_alarm))
            }
            is TelegramBot.Command.Switch -> {
                if (age > TelegramBot.SWITCH_MAX_AGE_MS) return reply(u.chatId, getString(R.string.tg_cmd_too_old))
                if (!telegramControl(u)) return reply(u.chatId, getString(controlRefusal()))
                if (cmd.query.isBlank()) return reply(u.chatId, getString(if (cmd.on) R.string.tg_usage_on else R.string.tg_usage_off))
                // Gruplar da adıyla bulunur ("/ac bahçe").
                when (val m = TelegramBot.match(cmd.query, store.snapshotsWithGroups)) {
                    is TelegramBot.Match.Found ->
                        if (DeviceGroup.isGroup(m.device.id)) telegramGroupSwitch(u, m.device, cmd.on)
                        else telegramSwitch(u, m.device, m.channel, cmd.on)
                    is TelegramBot.Match.NeedChannel -> reply(u.chatId, getString(R.string.tg_need_channel, m.device.name, m.device.switches.size))
                    is TelegramBot.Match.Ambiguous -> reply(u.chatId, getString(R.string.tg_ambiguous, m.names.joinToString(", ")))
                    TelegramBot.Match.NotFound -> reply(u.chatId, getString(R.string.tg_not_found, cmd.query))
                }
            }
        }
    }

    private fun telegramSwitch(u: TelegramBot.Update, device: DeviceSnapshot, channel: Int, on: Boolean) {
        val who = u.from.ifEmpty { getString(R.string.tg_someone) }
        val args = EventArgs.TelegramSwitch(who, channel, device.isMultiChannel, on)
        if (!device.online) return telegramSwitchFailed(u, device.id, device.name, args, labels.offline)
        // Uzaktan yapılan değişiklik alarm çaldırmasın (uygulamadan aç/kapa gibi).
        LiveState.expected.expect(device.id, channel, on, System.currentTimeMillis())
        commands.execute {
            val failure = runCatching { controlSwitch(device, channel, on) }.exceptionOrNull()
            handler.post {
                if (failure != null) return@post telegramSwitchFailed(u, device.id, device.name, args, failure.message.orEmpty())
                log.add(device.id, device.name, EventKind.TELEGRAM, args.render(device.name, strings), "", args)
                val label = if (device.isMultiChannel) labels.channel(device.name, channel + 1) else device.name
                reply(u.chatId, "✅ $label: ${if (on) labels.on else labels.off}")
            }
        }
    }

    private fun telegramSwitchFailed(u: TelegramBot.Update, id: String, name: String, args: EventArgs.TelegramSwitch, error: String) {
        val failed = args.copy(error = error)
        log.add(id, name, EventKind.TELEGRAM, failed.render(name, strings), AlertAction.NOTIFY.name, failed)
        reply(u.chatId, "⚠️ " + failed.render(name, strings))
    }

    /** Telegram'dan grup aç/kapa: değişmesi gereken her üyeye komut gider; geçmişe grup adıyla tek satır yazılır. */
    private fun telegramGroupSwitch(u: TelegramBot.Update, groupDevice: DeviceSnapshot, on: Boolean) {
        val who = u.from.ifEmpty { getString(R.string.tg_someone) }
        val args = EventArgs.TelegramSwitch(who, 0, false, on)
        val group = store.groups.firstOrNull { it.deviceId == groupDevice.id } ?: return reply(u.chatId, getString(R.string.group_missing))
        if (!groupDevice.online) return telegramSwitchFailed(u, group.deviceId, group.name, args, labels.offline)
        val (targets, kept) = com.macerce.switchguard.data.BusyState.split(this, group.targets(store.snapshots.associateBy { it.id }, on))
        com.macerce.switchguard.data.BusyState.note(this, kept, toast = false)
        // Uzaktan yapılan değişiklik alarm çaldırmasın (uygulamadan aç/kapa gibi).
        targets.forEach { (device, channel) -> LiveState.expected.expect(device.id, channel, on, System.currentTimeMillis()) }
        commands.execute {
            val failure = runCatching { targets.forEach { (device, channel) -> controlSwitch(device, channel, on) } }.exceptionOrNull()
            handler.post {
                if (failure != null) return@post telegramSwitchFailed(u, group.deviceId, group.name, args, failure.message.orEmpty())
                log.add(group.deviceId, group.name, EventKind.TELEGRAM, args.render(group.name, strings), "", args)
                reply(u.chatId, getString(R.string.tg_group_done, group.name, if (on) labels.on else labels.off, targets.size) +
                    kept.joinToString("") { "\n🔁 " + com.macerce.switchguard.data.BusyState.text(this, it) })
            }
        }
    }

    /** /durum yanıtı: izleme ve alarm durumu, cihazlar (açık/kapalı, güç, çevrimdışı). */
    private fun statusText(): String {
        val connection = LiveState.connection.value.state
        val alarm = store.pendingAlarm
        return buildString {
            append("📊 ").append(getString(R.string.tg_status_title)).append('\n')
            append(getString(R.string.tg_status_monitoring, getString(stateTitle(connection)))).append('\n')
            append(
                if (alarm.isEmpty()) getString(R.string.tg_status_no_alarm)
                else resources.getQuantityString(R.plurals.tg_status_alarm, alarm.size, alarm.size)
            ).append('\n')
            if (outage.active) {
                val since = DurationText.format(System.currentTimeMillis() - outage.since, EventLog.durations(this@MonitorService))
                append("⚡ ").append(getString(R.string.tg_status_outage, since)).append('\n')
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
                d.power?.let { append(" · ").append(String.format(java.util.Locale.getDefault(), "%.0f W", it)) }
                append('\n')
            }
            if (store.snapshots.isEmpty()) append(getString(R.string.no_devices)).append('\n')
            val byId = store.snapshots.associateBy { it.id }
            val groups = store.groups
            if (groups.isNotEmpty()) append('\n').append(getString(R.string.groups_title)).append('\n')
            for (g in groups) {
                val (onCount, total) = g.counts(byId)
                append(if (onCount > 0) "🟢 " else "⚪ ").append(g.name).append(": ")
                    .append(getString(R.string.channels_on_short, onCount, total)).append('\n')
            }
            if (store.telegramControl) append('\n').append(getString(R.string.tg_status_hint))
        }.trimEnd().take(MAX_TG_CHARS)
    }

    private fun stateTitle(state: ConnState): Int = when (state) {
        ConnState.LIVE -> R.string.tg_state_live
        ConnState.POLLING -> R.string.tg_state_polling
        ConnState.CONNECTING -> R.string.state_connecting
        ConnState.NO_INTERNET -> R.string.state_no_internet
        ConnState.AUTH_ERROR -> R.string.state_auth_error
        ConnState.ERROR -> R.string.state_error
        ConnState.STOPPED -> R.string.state_stopped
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
     * Gönderim [telegram] iş parçacığında; durum doğrudan [runtime]'a yazılır (izleme durdurulurken de çalışsın).
     */
    private fun sendBeat(wall: Long, stopped: Boolean) {
        if (!store.escalationReady) return
        val chat = beatChat() ?: return
        beatAt = wall
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(wall))
        val head = if (stopped) "${Watchdog.STOPPED} ${getString(R.string.wd_beat_stopped)}" else "${Watchdog.RUNNING} ${getString(R.string.wd_beat_running)}"
        val text = "$head\n${deviceName()}\n${getString(R.string.wd_beat_at, time)}"
        val token = store.telegramToken
        val known = runtime.beatMessage.takeIf { runtime.beatChat == chat } ?: 0L
        watchdogBusy = !stopped
        telegram.execute {
            var id = known
            if (id != 0L) {
                try {
                    TelegramClient.edit(token, chat, id, text)
                } catch (e: TelegramException) {
                    // Mesaj silinmiş: yenisi gönderilir. "Değişmedi" hatası önemsiz.
                    if (e.code == 400 && e.message?.contains("not modified") != true) id = 0
                } catch (e: Exception) {
                    Log.w(TAG, "heartbeat edit failed: ${e.javaClass.simpleName}")
                }
            }
            if (id == 0L && !stopped) {
                runCatching {
                    id = TelegramClient.send(token, chat, text, silent = true)
                    TelegramClient.pin(token, chat, id)
                }.onFailure { Log.w(TAG, "heartbeat send failed: ${it.javaClass.simpleName}") }
            }
            if (id != 0L) {
                runtime.beatChat = chat
                runtime.beatMessage = id
            }
            if (!stopped) handler.post { watchdogBusy = false }
        }
    }

    /** Diğer cihazın sabit mesajına bakar; [Store.watchdogMin] dakikadır güncellenmediyse alarm. */
    private fun checkWatched(wall: Long) {
        val chat = beatChat() ?: return
        watchCheckAt = wall
        watchdogBusy = true
        val token = store.telegramToken
        telegram.execute {
            val seen = runCatching { Watchdog.read(TelegramClient.chat(token, chat)) }
            handler.post {
                watchdogBusy = false
                // Okunamadıysa (internet yok) bir şey söylenemez; kör kalma uyarısı zaten bunu kapsar.
                seen.onSuccess { onWatchedSeen(it, System.currentTimeMillis()) }
            }
        }
    }

    private fun onWatchedSeen(seen: Watchdog.Seen, now: Long) {
        val app = getString(R.string.app_name)
        when (seen) {
            is Watchdog.Seen.Beat -> {
                if (Watchdog.silent(seen.at, now, store.watchdogMin * 60_000L)) {
                    if (!runtime.watchAlarmed) {
                        runtime.watchAlarmed = true
                        val args = EventArgs.Watchdog(seen.name, lost = true, silentMs = now - seen.at)
                        val text = args.render(app, strings)
                        val effective = RuleEngine.effective(AlertAction.ALARM, quiet = quietNow(), critical = false)
                        log.add("", app, EventKind.WATCHDOG, text, effective.name, args)
                        if (effective == AlertAction.ALARM) addAlarm(text) else notifier.notifyEvent(text)
                        forward("🚨 $text", always = true)
                    }
                } else if (runtime.watchAlarmed) {
                    runtime.watchAlarmed = false
                    val args = EventArgs.Watchdog(seen.name, lost = false, silentMs = (seen.at - runtime.watchLastBeat).coerceAtLeast(0))
                    val text = args.render(app, strings)
                    log.add("", app, EventKind.WATCHDOG, text, AlertAction.NOTIFY.name, args)
                    notifier.notifyEvent(text)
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
        val app = getString(R.string.app_name)
        val args = EventArgs.Presence(away = store.awayMode, by = null, vacationEnded = true)
        val text = args.render(app, strings)
        log.add("", app, EventKind.PRESENCE, text, AlertAction.NOTIFY.name, args)
        notifier.notifyEvent(text)
        forward("🏠 $text")
        WeeklyScheduler.schedule(this)
    }

    // ---------------------------------------------------------------- hava ve konum

    private var weatherAt = 0L
    private var weatherBusy = false

    private fun env() = Environment(store.latitude, store.longitude, runtime.outdoorTemp, away = store.isAway())

    /**
     * Alarmın bildirime düştüğü an: sessiz saatler ya da (seçildiyse) evdeyken. Tatilde ikisi de geçersiz: ev boş,
     * her alarm çalsın. Kritik cihazlar her durumda çalar ([RuleEngine.effective]).
     */
    private fun quietNow(): Boolean {
        if (store.onVacation()) return false
        return store.quietHours.contains(minuteOfDay()) || (store.softenAtHome && !store.isAway())
    }

    /** Sıcaklık kuralı varsa yarım saatte bir dış sıcaklığı okur (Open-Meteo); okunamazsa son değer kalır. */
    /** Saati gelen sohbet şablonları. */
    private fun templateTick(wall: Long) {
        val list = store.chatTemplates ?: return
        val (due, runs) = ChatTemplate.due(list, runtime.templateRuns, wall)
        if (runs != runtime.templateRuns) runtime.templateRuns = runs
        due.forEach { runTemplate(it.id) }
    }

    // ---------------------------------------------------------------- Döngüler

    private val cycleRunnable = Runnable { cycleTick(System.currentTimeMillis()) }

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
        val wall = System.currentTimeMillis()
        val result = if (start) CycleEngine.start(c, runs, store.cycleDone, cycleStates(), wall)
            else CycleEngine.stop(c, runs, store.cycleDone)
        applyCycles(result, runs, by ?: getString(R.string.cycle_by_button))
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
                // Satırı bilinmeyen (servis yeniden başladı) döngünün bitişi: eskisi gibi tek kayıt.
                val args = EventArgs.CycleState(cycle.name, kind, by)
                log.add(id, cycle.name, EventKind.AUTOMATION, args.render(cycle.name, strings), "", args)
                return
            }
            val args = EventArgs.CycleState(cycle.name, if (kind == CycleEventKind.STARTED.name) "RUNNING" else kind, by, now, now, sent)
            val rowId = log.add(id, cycle.name, EventKind.AUTOMATION, args.render(cycle.name, strings), "", args, now)
            if (kind == CycleEventKind.STARTED.name || kind == "RUNNING") cycleLogRows[cycle.id] = CycleLogRow(rowId, now, sent)
            return
        }
        val next = row.copy(switches = row.switches + sent)
        val running = kind == "RUNNING"
        val args = EventArgs.CycleState(cycle.name, kind, by, next.from, now, next.switches)
        val ok = log.update(row.rowId, args.render(cycle.name, strings), args, now)
        if (running && ok) cycleLogRows[cycle.id] = next else cycleLogRows.remove(cycle.id)
        if (!ok && running) logCycle(cycle, "RUNNING", by, next.switches, now)
    }

    private fun applyCycles(r: CycleResult, before: Map<String, CycleRun>, by: String?) {
        if (r.runs != before) store.cycleRuns = r.runs
        if (r.done != store.cycleDone) store.cycleDone = r.done
        val now = System.currentTimeMillis()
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
        if (r.events.isNotEmpty()) handler.post {
            val wall = System.currentTimeMillis()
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
                val (targets, kept) = com.macerce.switchguard.data.BusyState.split(this, group.targets(byId, cmd.on), cmd.cycle.id, started)
                // Yalnız başlarken yazılır: kısa adımlı döngü geçmişi doldurmasın.
                if (r.events.any { it.cycle.id == cmd.cycle.id && it.kind == CycleEventKind.STARTED }) com.macerce.switchguard.data.BusyState.note(this, kept, toast = false)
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
        // Süreli sesli/yazılı komutların tek kullanımlık döngüleri bitince listeden kalkar.
        for (e in r.events) {
            if (e.kind != CycleEventKind.STARTED && e.cycle.id.startsWith(ChatRunner.ONCE_PREFIX)) store.deleteCycle(e.cycle.id)
        }
        handler.removeCallbacks(cycleRunnable)
        val due = CycleEngine.nextDueAt(store.cycles, r.runs, System.currentTimeMillis()) ?: return
        handler.postDelayed(cycleRunnable, (due - System.currentTimeMillis()).coerceAtLeast(0) + 50)
    }

    /** Fiziksel düğmeye basıldı (Shelly girişi): o düğmenin kuralları. */
    private fun onButton(deviceId: String, input: Int, press: com.macerce.switchguard.core.ButtonPress) {
        val now = System.currentTimeMillis()
        runAutomations(automations.onButton(deviceId, input, press, store.snapshotsForRules.associateBy { it.id }, store.engineAutomations(), now, env()))
    }

    /** Telefon bir bölgeye girdi/çıktı: o bölgenin kuralları. */
    private fun onZone(zoneId: String, entered: Boolean) {
        if (store.zones.none { it.id == zoneId }) return
        val now = System.currentTimeMillis()
        runAutomations(automations.onZone(zoneId, entered, store.snapshotsForRules.associateBy { it.id }, store.engineAutomations(), now, env()))
    }

    /** Şablonun mesajını sohbetteki gibi yürütür; sonuç geçmişe yazılır, yanlışsa bildirilir. */
    private fun runTemplate(id: String) {
        val t = store.chatTemplates.orEmpty().firstOrNull { it.id == id } ?: return
        telegram.execute {
            val answer = runCatching { runBlocking { ChatRunner.answer(this@MonitorService, t.text, t.name, askBusy = false) } }
                .getOrElse { "⚠️ " + it.message.orEmpty() } ?: getString(R.string.chat_not_understood)
            val text = getString(R.string.chat_template_ran, t.name, answer)
            handler.post {
                val failed = "⚠️" in answer || answer == getString(R.string.chat_not_understood)
                log.add("", t.name, EventKind.AUTOMATION, text, if (failed) AlertAction.NOTIFY.name else "")
                if (failed) notifier.notifyEvent(text)
            }
        }
    }

    private fun weatherTick(wall: Long) {
        if (weatherBusy || wall < weatherAt) return
        val lat = store.latitude ?: return
        val lon = store.longitude ?: return
        if (store.automations.none { a -> a.enabled && (a.trigger.kind.usesTemp || a.conditions.any { it.kind.usesTemp }) }) return
        weatherAt = wall + WEATHER_MS
        weatherBusy = true
        telegram.execute {
            val t = runCatching { WeatherClient.temperature(lat, lon) }
            handler.post {
                weatherBusy = false
                t.onSuccess {
                    runtime.outdoorTemp = it
                    runAutomations(automations.onTick(store.snapshotsForRules.associateBy { d -> d.id }, store.engineAutomations(), System.currentTimeMillis(), env()))
                }.onFailure {
                    Log.w(TAG, "weather failed: ${it.javaClass.simpleName}")
                    weatherAt = System.currentTimeMillis() + WEATHER_RETRY_MS
                }
            }
        }
    }

    // ---------------------------------------------------------------- şarjdan kesinti

    private var powerReceiver: BroadcastReceiver? = null

    /** Şarj takılıp çıkarılması: telefon/tablet prizdeyse şarjın kesilmesi elektriğin kesildiğini gösterir (internet de gitse). */
    private fun registerPowerReceiver() {
        if (powerReceiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val connected = intent.action == Intent.ACTION_POWER_CONNECTED
                handler.post { onPowerChanged(connected) }
            }
        }
        val filter = IntentFilter().apply { addAction(Intent.ACTION_POWER_CONNECTED); addAction(Intent.ACTION_POWER_DISCONNECTED) }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(r, filter, RECEIVER_NOT_EXPORTED) else registerReceiver(r, filter)
        powerReceiver = r
    }

    private fun isPlugged(): Boolean =
        (registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0

    private fun onPowerChanged(connected: Boolean) {
        val app = getString(R.string.app_name)
        if (connected) {
            val lost = runtime.chargerLostAt
            if (lost == 0L) return
            runtime.chargerLostAt = 0
            val args = EventArgs.Charger(lost = false, ms = System.currentTimeMillis() - lost)
            val text = args.render(app, strings)
            log.add("", app, EventKind.OUTAGE, text, AlertAction.NOTIFY.name, args)
            notifier.notifyEvent(text)
            forward("🔌 $text", always = true)
            return
        }
        if (!store.chargerOutage) return
        val unpluggedAt = System.currentTimeMillis()
        // Kullanıcı şarjı kendisi çıkarmış olabilir, kısa dalgalanma da olabilir: bir dakika sonra hâlâ şarjda değilse.
        handler.postDelayed({
            if (!running || !store.chargerOutage || runtime.chargerLostAt != 0L || isPlugged()) return@postDelayed
            runtime.chargerLostAt = unpluggedAt
            val args = EventArgs.Charger(lost = true, ms = 0)
            val text = args.render(app, strings)
            Log.w(TAG, "charger lost: possible power outage")
            log.add("", app, EventKind.OUTAGE, text, AlertAction.NOTIFY.name, args)
            notifier.notifyEvent(text)
            forward("⚡ $text", always = true)
        }, CHARGER_CONFIRM_MS)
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
        val app = getString(R.string.app_name)
        val args = EventArgs.Budget(cost, budget)
        val text = args.render(app, strings)
        log.add("", app, EventKind.ENERGY, text, AlertAction.NOTIFY.name, args)
        notifier.notifyEvent(text)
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
            val text = args.render(d.name, strings)
            log.add(d.id, d.name, EventKind.ENERGY, text, AlertAction.NOTIFY.name, args)
            notifier.notifyEvent(text)
            forward("📈 $text")
        }
    }

    /** Alarmın kapatılması geçmişe yazılır: kaç olay vardı ve ne kadar sürede kapatıldı (tepki süresi). */
    private fun logDismissal(count: Int) {
        val now = System.currentTimeMillis()
        val started = runtime.alarmStartedAt.takeIf { it in 1..now } ?: now
        val args = EventArgs.AlarmDismissed(count, now - started)
        log.add("", getString(R.string.app_name), EventKind.DISMISSED, args.render(getString(R.string.app_name), strings), "", args)
        runtime.alarmStartedAt = 0
    }

    private fun onAuthFailed() {
        socket.close()
        setState(ConnState.AUTH_ERROR)
        if (!authFailed) {
            authFailed = true
            if (store.sessionLost) {
                notifier.sessionLost(getString(R.string.session_lost_body), getString(R.string.session_lost_tip))
            } else {
                notifier.sessionLost(getString(R.string.warn_session_expired), "")
            }
        }
    }

    /** Uygulama dili değişince (Android 13+ sistem bildirir) durum bildirimi yeni dille yeniden yazılsın. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        strings = EventLog.strings(this)
        if (!running) return
        publishState()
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
        // Durdurulduktan sonra biten bir istek bildirimi geri getirmesin.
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
        val text = when (state) {
            ConnState.LIVE -> resources.getQuantityString(R.plurals.status_live, count, count)
            ConnState.POLLING -> resources.getQuantityString(R.plurals.status_polling, count, count, store.pollIntervalSec)
            ConnState.CONNECTING -> getString(R.string.state_connecting)
            ConnState.NO_INTERNET -> getString(R.string.state_no_internet)
            ConnState.AUTH_ERROR -> getString(R.string.state_auth_error)
            ConnState.ERROR -> getString(R.string.state_error) + " " + detail
            ConnState.STOPPED -> getString(R.string.state_stopped)
        }
        notifier.updateStatus(getString(R.string.app_name), text)
        StatusSurfaces.refresh(this)
    }

    private fun minuteOfDay(): Int = Calendar.getInstance().run { get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE) }

    companion object {
        private const val WIDGET_POWER_EVERY_MS = 15_000L
        const val ACTION_START = "start"
        const val ACTION_STOP = "stop"
        const val ACTION_DISMISS = "dismiss"
        const val ACTION_TEST = "test"
        /** [ACTION_TEST]: ses ve titreşim olmadan (yalnızca ekran ve bildirim). */
        const val EXTRA_SILENT = "silent"
        /** [ACTION_TEST]: bu kadar ms sonra çal. */
        const val EXTRA_DELAY_MS = "delayMs"
        private const val MAX_TEST_DELAY_MS = 60_000L
        const val ACTION_SYNC = "sync"
        /** Giriş/ayar değişince: hata durumlarını sıfırla ve yeniden bağlan. */
        const val ACTION_RESTART = "restart"
        /** Cihazların ağ adı / sabit IP'si değişti: yalnız yerel aramalar yeniden kurulur. */
        const val ACTION_NETWORK_PINS = "networkPins"
        /** Demo simülasyonu: [EXTRA_DEMO_OP] = [DEMO_TOGGLE] / [DEMO_ONLINE] / [DEMO_POWER]. */
        const val ACTION_DEMO = "demo"
        /** Bölgeye giriş/çıkış ([ZoneReceiver]): [EXTRA_ZONE] bölge kimliği, [EXTRA_ENTERED] girdi mi. */
        const val ACTION_ZONE = "zone"
        /** Kuralı elle çalıştır ([EXTRA_RULE] kural kimliği): tetikleyici ve koşullar atlanır. */
        const val ACTION_RUN_RULE = "runRule"
        const val EXTRA_RULE = "rule"
        /** Kuralı elle çalıştırır (izleme kapalıysa açılır). */
        const val ACTION_CANCEL_RETRY = "cancelRetry"

        /** Bekleyen otomasyon yeniden denemesini bırak (izleme açıksa). */
        fun cancelRetry(context: Context, deviceId: String, channel: Int) {
            context.startService(Intent(context, MonitorService::class.java).setAction(ACTION_CANCEL_RETRY)
                .putExtra(EXTRA_DEVICE, deviceId).putExtra(EXTRA_CHANNEL, channel))
        }

        fun runRule(context: Context, id: String) {
            context.startService(Intent(context, MonitorService::class.java).setAction(ACTION_RUN_RULE).putExtra(EXTRA_RULE, id))
        }
        /** Döngüyü düğmeyle başlat / durdur ([EXTRA_CYCLE], [EXTRA_CYCLE_START]). */
        const val ACTION_CYCLE = "cycle"
        /** Geçmişte döngü kayıtlarının cihaz kimliği öneki. */
        const val CYCLE_LOG_PREFIX = "cycle:"
        /** Döngü komutunun cihazdan dönen değişikliği bu süre içinde gelirse geçmişe ayrıca yazılmaz. */
        const val CYCLE_SENT_MS = 2 * 60_000L
        const val EXTRA_CYCLE = "cycle"
        const val EXTRA_CYCLE_START = "cycleStart"
        const val EXTRA_CYCLE_DELETE = "cycleDelete"
        const val EXTRA_ZONE = "zoneId"
        const val EXTRA_ENTERED = "entered"
        const val EXTRA_DEMO_OP = "op"
        const val EXTRA_DEVICE = "device"
        const val EXTRA_CHANNEL = "channel"
        const val DEMO_TOGGLE = "toggle"
        const val DEMO_ONLINE = "online"
        const val DEMO_POWER = "power"
        private const val DEMO_JITTER_MS = 60_000L

        private const val TAG = "SwitchGuard"
        private const val LIVE_ENERGY_REFRESH_MS = 90_000L
        private const val LIVE_ENERGY_SECONDS = 120
        private const val LIVE_ENERGY_WS_REFRESH_MS = 50_000L
        private const val LIVE_ENERGY_WS_SECONDS = 60
        private const val POWER_STALE_MS = 5 * 60_000L
        private const val LOOP_MS = 15_000L
        private const val ALARM_TICK_MS = 60_000L
        private const val HEARTBEAT_MS = 60_000L
        /** Cihazların durumunun alınamadığı durumlar. */
        private val BLIND_STATES = setOf(ConnState.CONNECTING, ConnState.NO_INTERNET, ConnState.ERROR, ConnState.AUTH_ERROR)
        private const val RESYNC_MS = 5 * 60_000L
        /** Anlık bağlantı canlıyken başarısız senkronun yeniden deneme aralıkları (sonuncusu tekrarlanır). */
        private val SYNC_RETRY_MS = longArrayOf(15_000, 30_000, 60_000, 120_000)
        private const val ESCALATION_RETRY_MS = 60_000L
        private const val PHONE_CALL_GAP_MS = 120_000L
        /** Telefonla arama: kişi başına en çok bu kadar (alarm sürdükçe). */
        private const val PHONE_CALL_TRIES = 3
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
        private const val CONFIRM_DELAY_MS = 5_000L
        /**
         * Tuya ücretsiz planı ayda ≈26 bin API çağrısı verir; her senkron 2 çağrı.
         * Mesaj servisi açıkken 15 dk'da bir (≈6 bin/ay), değilse 5 dk'da bir (≈17 bin/ay).
         */
        private const val TUYA_RESYNC_MS = 15 * 60_000L
        private const val TUYA_POLL_MS = 5 * 60_000L
        private const val TUYA_COUNTER_MS = 60 * 60_000L
        private const val EWELINK_COUNTER_MS = 60 * 60_000L
        private const val SPM_RELAY_UIID = com.macerce.switchguard.core.SpmHistory.UIID
        private const val TUYA_COUNTER_SOON_MS = 15 * 60_000L
        private const val TUYA_LOCAL_INFO_MS = 6 * 60 * 60_000L
        /** Anahtarı reddedilen cihazın anahtarı en erken bu kadar sonra buluttan yeniden istenir (kota). */
        private const val TUYA_LOCAL_KEY_RETRY_MS = 15 * 60_000L
        private const val NETWORK_SETTLE_MS = 3_000L
        /** Kullanıcı "Yenile / Buluttan al" dedi: art arda basmalarda kota harcanmasın. */
        private const val TUYA_COUNTER_FORCE_MS = 60_000L
        private const val TUYA_COUNTER_OVERLAP_MS = 30 * 60_000L
        /** Tuya cihaz kayıtlarını ücretsiz 7 gün saklar; bir dakika pay bırakılır. */
        private const val TUYA_LOG_KEEP_MS = 7 * 86_400_000L - 60_000L
        private const val TUYA_BLOCKED_MS = 30 * 60_000L
        private const val TUYA_CONNECT_TIMEOUT_MS = 60_000L
        private val SEVERITY = listOf(
            ConnState.LIVE, ConnState.POLLING, ConnState.CONNECTING,
            ConnState.NO_INTERNET, ConnState.ERROR, ConnState.AUTH_ERROR,
        )

        @Volatile var instance: MonitorService? = null
            private set

        /**
         * Telegram gönderimleri (bkz. checkEscalation). Süreç boyunca tek ve hiç kapatılmaz: servis durdurulurken
         * kuyruğa giren "alarm kapatıldı" mesajı da gidebilsin.
         */
        private val telegram = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "telegram").apply { isDaemon = true } }
        /** Alarmı başkasına haber verme: yalnız bu iş; sahneler ve yoklama [telegram]'da. */
        private val escalation = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "escalation").apply { isDaemon = true } }

        private fun tickPendingIntent(context: Context) = PendingIntent.getBroadcast(
            context, 0, Intent(context, TickReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        /**
         * Bir sonraki tick'i (ve bekçi denetimini) kurar. Kesin olmayan "allow while idle" alarmı özel izin
         * gerektirmez; sistem Doze'da da çalıştırır.
         */
        fun scheduleTick(context: Context) {
            context.getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + ALARM_TICK_MS,
                tickPendingIntent(context)
            )
        }

        fun send(context: Context, action: String) {
            val intent = Intent(context, MonitorService::class.java).setAction(action)
            if (action == ACTION_START || action == ACTION_RESTART) context.startForegroundService(intent)
            else context.startService(intent)
        }

        fun test(context: Context, silent: Boolean, delayMs: Long) {
            context.startService(
                Intent(context, MonitorService::class.java).setAction(ACTION_TEST)
                    .putExtra(EXTRA_SILENT, silent).putExtra(EXTRA_DELAY_MS, delayMs)
            )
        }

        /** Döngüyü başlatır ([start]) ya da durdurur; izleme kapalıysa servis ön planda başlatılır. */
        fun cycle(context: Context, id: String, start: Boolean, delete: Boolean = false) {
            val intent = Intent(context, MonitorService::class.java).setAction(ACTION_CYCLE)
                .putExtra(EXTRA_CYCLE, id).putExtra(EXTRA_CYCLE_START, start).putExtra(EXTRA_CYCLE_DELETE, delete)
            if (instance?.isMonitoring == true) context.startService(intent)
            else runCatching { context.startForegroundService(intent) }.onFailure { Log.w(TAG, "cycle: could not start service", it) }
        }

        /** Bölge olayı servise iletilir; servis yoksa ön planda başlatılır (bölge bildirimi bu başlatmaya izin verir). */
        fun zone(context: Context, zoneId: String, entered: Boolean) {
            val intent = Intent(context, MonitorService::class.java).setAction(ACTION_ZONE)
                .putExtra(EXTRA_ZONE, zoneId).putExtra(EXTRA_ENTERED, entered)
            if (instance?.isMonitoring == true) context.startService(intent)
            else if (Store.get(context).monitoringEnabled) runCatching { context.startForegroundService(intent) }
                .onFailure { Log.w(TAG, "zone: could not start service", it) }
        }

        fun demo(context: Context, op: String, deviceId: String, channel: Int = 0) {
            val intent = Intent(context, MonitorService::class.java).setAction(ACTION_DEMO)
                .putExtra(EXTRA_DEMO_OP, op).putExtra(EXTRA_DEVICE, deviceId).putExtra(EXTRA_CHANNEL, channel)
            // Servis izlemeyi başlatıp ön plana geçeceği için ön plan servisi olarak başlatılır.
            context.startForegroundService(intent)
        }
    }
}
