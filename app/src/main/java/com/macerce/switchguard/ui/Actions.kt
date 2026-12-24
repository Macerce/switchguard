package com.macerce.switchguard.ui

import com.macerce.switchguard.data.CrashLog
import com.macerce.switchguard.core.Readiness
import com.macerce.switchguard.core.CrashReport
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.api.TuyaClient
import com.macerce.switchguard.BuildConfig
import android.os.Build
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import com.macerce.switchguard.R
import com.macerce.switchguard.api.EwelinkClient
import com.macerce.switchguard.core.Demo
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.DeviceParser
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.DeviceTimers
import com.macerce.switchguard.core.RepeatTimer
import com.macerce.switchguard.core.TimerEntry
import com.macerce.switchguard.data.LiveState
import com.macerce.switchguard.data.MetricsLog
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.DailySummary
import com.macerce.switchguard.service.MonitorService
import com.macerce.switchguard.service.Notifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.TimeZone

/** Arayüzden tetiklenen işlemler. Ağ çağrıları IO dispatcher'da çalışır. */
object Actions {

    fun startMonitoring(context: Context) = MonitorService.send(context, MonitorService.ACTION_START)
    fun stopMonitoring(context: Context) = MonitorService.send(context, MonitorService.ACTION_STOP)
    fun dismissAlarm(context: Context) = MonitorService.send(context, MonitorService.ACTION_DISMISS)
    fun testAlarm(context: Context, silent: Boolean = false, delayMs: Long = 0) = MonitorService.test(context, silent, delayMs)

    /** Giriş veya hesap ayarı değişince izleme açıksa bağlantıyı tazele. */
    fun afterLogin(context: Context) {
        if (Store.get(context).monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_RESTART)
        else refreshBlocking(context)
    }

    /** Cihaz listesini tazeler: izleme açıksa servis yapar, değilse doğrudan çekilir. */
    suspend fun refresh(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { refreshBlocking(context) }
    }

    private fun refreshBlocking(context: Context) {
        val store = Store.get(context)
        if (store.monitoringEnabled) {
            MonitorService.send(context, MonitorService.ACTION_SYNC)
        } else if (store.hasAnyAccount) {
            Thread {
                val ewelink = if (store.isLoggedIn) runCatching { EwelinkClient(store).getDevices() }.getOrNull() else emptyList()
                val tuya = if (store.hasTuya) runCatching { TuyaClient(store).getDevices(discoverShared = true) }.getOrNull() else emptyList()
                val old = store.snapshots
                // Hata veren bulutun eski listesi korunur.
                store.snapshots = (ewelink ?: old.filter { it.cloud == Cloud.EWELINK }) + (tuya ?: old.filter { it.cloud == Cloud.TUYA }) +
                    old.filter { it.cloud == Cloud.DEMO || it.cloud == Cloud.LAN }
            }.start()
        }
    }

    /** Cihazı uygulamadan açar/kapatır. Bu değişiklik alarm çaldırmaz, geçmişe "uygulamadan" diye yazılır. */
    suspend fun setSwitch(context: Context, shown: DeviceSnapshot, channel: Int, on: Boolean): Result<Unit> {
        // Ayrı kanal kartı: komut gerçek cihazın kaydıyla gider (kanal sayısı, rota, dizi biçimi).
        val device = if (shown.viewChannel != null) Store.get(context).snapshots.firstOrNull { it.id == shown.id } ?: shown else shown
        return if (DeviceGroup.isGroup(device.id)) setGroup(context, device.id, on)
        else if (com.macerce.switchguard.core.Helpers.isHelper(device.id)) {
            // Yardımcı (sanal anahtar/zamanlayıcı): buluta gitmez, kurallar değişimi görür.
            com.macerce.switchguard.service.HelperControl.switch(context, device.id, on)
            Result.success(Unit)
        }
        else withContext(Dispatchers.IO) {
            runCatching {
                val store = Store.get(context)
                if (device.cloud == Cloud.EWELINK && store.routeOf(device.id) == com.macerce.switchguard.core.ControlRoute.LAN &&
                    com.macerce.switchguard.api.EwelinkLan.entry(device.id) == null
                ) throw java.io.IOException(context.getString(R.string.lan_unreachable))
                LiveState.expected.expect(device.id, channel, on, System.currentTimeMillis())
                when (device.cloud) {
                    Cloud.TUYA -> TuyaClient(store).setSwitch(device, channel, on)
                    Cloud.EWELINK -> try {
                        EwelinkClient(store).setSwitch(device, channel, on)
                    } catch (e: com.macerce.switchguard.api.LanUnreachableException) {
                        throw java.io.IOException(context.getString(R.string.lan_unreachable), e)
                    }
                    Cloud.DEMO -> Unit
                    Cloud.LAN -> if (!com.macerce.switchguard.api.LocalLan.trySwitch(device, store.localDevices.firstOrNull { it.id == device.id }, channel, on)) {
                        throw java.io.IOException(context.getString(R.string.lan_unreachable))
                    }
                    Cloud.HELPER -> com.macerce.switchguard.service.HelperControl.switch(context, device.id, on)
                }
                val service = MonitorService.instance
                if (store.monitoringEnabled && service != null) {
                    service.onControlled(device.id, channel, on)
                } else {
                    // İzleme kapalı (ya da servis henüz yok): durumu doğrudan güncelle. Ölçüm de yazılır: yoksa günlük
                    // özet ve grafikler cihazı son kaydedilen durumda (ör. bütün gün açık) sanır.
                    val previous = store.snapshots.associateBy { it.id }
                    val next = store.snapshots.map {
                        if (it.id == device.id) Demo.recompute(it.copy(switches = it.switches + (channel to on))) else it
                    }
                    runCatching { MetricsLog.get(context).record(previous, next) }
                    store.snapshots = next
                    com.macerce.switchguard.service.DeviceWidget.updateAll(context)
                }
            }
        }
    }

    /**
     * Dimmer parlaklığını (%1–100) ayarlar; ışık kapalıysa açılır. Geçmişe uygulamadan açıldı diye yazılır (alarm yok).
     */
    suspend fun setLevel(context: Context, device: DeviceSnapshot, pct: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val store = Store.get(context)
            val level = pct.coerceIn(1, 100)
            LiveState.expected.expect(device.id, 0, true, System.currentTimeMillis())
            when (device.cloud) {
                Cloud.TUYA -> TuyaClient(store).setLevel(device, level)
                Cloud.EWELINK -> EwelinkClient(store).setParams(
                    device.id, com.macerce.switchguard.core.Dimmer.ewelinkCommand(device.uiid, device.levelKey ?: "brightness", level),
                )
                Cloud.LAN -> if (!com.macerce.switchguard.api.LocalLan.trySetLevel(store.localDevices.firstOrNull { it.id == device.id }, 0, level, null)) {
                    throw java.io.IOException(context.getString(R.string.lan_unreachable))
                }
                Cloud.DEMO, Cloud.HELPER -> Unit
            }
            store.snapshots = store.snapshots.map { if (it.id == device.id) it.copy(brightness = level) else it }
            val service = MonitorService.instance
            if (store.monitoringEnabled && service != null) service.onControlled(device.id, 0, true)
            else store.snapshots = store.snapshots.map { if (it.id == device.id) it.copy(switches = it.switches + (0 to true)) else it }
        }
    }

    /**
     * Grubun bütün üyelerini açar ya da kapatır (zaten öyle olan ve çevrimdışı üyeler atlanır). Hiçbiri
     * değiştirilemediyse ilk hata döner; biri bile değiştiyse başarılı sayılır.
     */
    suspend fun setGroup(context: Context, groupDeviceId: String, on: Boolean): Result<Unit> {
        val store = Store.get(context)
        val group = store.groups.firstOrNull { it.deviceId == groupDeviceId }
            ?: return Result.failure(IllegalStateException(context.getString(R.string.group_missing)))
        // Süren döngüsü/kuralı korunan üyelere dokunulmaz.
        val (targets, kept) = com.macerce.switchguard.data.BusyState.split(context, group.targets(store.snapshots.associateBy { it.id }, on))
        com.macerce.switchguard.data.BusyState.note(context, kept, toast = true)
        val results = targets.map { (d, ch) -> setSwitch(context, d, ch, on) }
        return if (results.isEmpty() || results.any { it.isSuccess }) Result.success(Unit) else results.first()
    }

    /**
     * Sahneyi çalıştırır: her cihaz/kanal sırayla açılır ya da kapatılır, çevrimdışı ya da bulunamayan atlanır.
     * Sonuç geçmişe yazılır; (değişen, değişmeyen) sayısı döner. [by]: kim/ne çalıştırdı (otomasyon adı, Telegram, saat).
     * Süren döngüsü/kuralı korunan cihazlara dokunulmaz ve sayılmaz; [source] = sahneyi çalıştıran kural (kendininkini korumaz).
     */
    suspend fun runScene(context: Context, scene: com.macerce.switchguard.core.Scene, by: String? = null, source: String? = null): Pair<Int, Int> {
        var ok = 0
        var failed = 0
        val byId = Store.get(context).snapshots.associateBy { it.id }
        val (_, kept) = com.macerce.switchguard.data.BusyState.split(context, scene.actions.mapNotNull { a -> byId[a.deviceId]?.let { it to a.channel } }, source)
        com.macerce.switchguard.data.BusyState.note(context, kept.filter { k -> scene.actions.any { it.deviceId == k.device.id && it.channel == k.channel && k.device.switches[k.channel] != it.on } }, toast = by == null)
        val skip = kept.map { it.device.id to it.channel }.toSet()
        for (a in scene.actions) {
            if ((a.deviceId to a.channel) in skip) continue
            val device = Store.get(context).snapshots.firstOrNull { it.id == a.deviceId }
            if (device == null || !device.online) { failed++; continue }
            if (setSwitch(context, device, a.channel, a.on).isSuccess) ok++ else failed++
        }
        val log = com.macerce.switchguard.data.EventLog.get(context)
        val args = com.macerce.switchguard.core.EventArgs.SceneRun(scene.name, ok, failed, by)
        val app = context.getString(R.string.app_name)
        log.add("", app, com.macerce.switchguard.data.EventKind.SCENE, args.render(app, com.macerce.switchguard.data.EventLog.strings(context)), "", args)
        return ok to failed
    }

    /** Evde / Dışarıda: değişiklik geçmişe yazılır, widget ve saat tazelenir. */
    fun setAway(context: Context, away: Boolean, by: String? = null) {
        val store = Store.get(context)
        if (store.awayMode == away) return
        store.awayMode = away
        val args = com.macerce.switchguard.core.EventArgs.Presence(away, by)
        val app = context.getString(R.string.app_name)
        com.macerce.switchguard.data.EventLog.get(context)
            .add("", app, com.macerce.switchguard.data.EventKind.PRESENCE, args.render(app, com.macerce.switchguard.data.EventLog.strings(context)), "", args)
        com.macerce.switchguard.service.DeviceWidget.updateAll(context)
        com.macerce.switchguard.service.StatusSurfaces.refresh(context, force = true)
        com.macerce.switchguard.service.AppShortcuts.update(context)
    }

    /**
     * Bugünün özeti (Ayarlar → Günlük özet → önizleme penceresi); hiç kayıt yoksa null. Bildirim gönderilmez:
     * özet bildirimi sessiz kanalda olduğundan telefonda yalnız simge görünür, TV'de hiç görünmez.
     */
    suspend fun summaryLines(context: Context): List<String>? = withContext(Dispatchers.IO) { DailySummary.build(context) }

    suspend fun dailyDoc(context: Context) = withContext(Dispatchers.IO) { DailySummary.doc(context) }

    suspend fun weeklyDoc(context: Context) = withContext(Dispatchers.IO) { com.macerce.switchguard.service.WeeklyReport.build(context) }

    /** Raporu PDF olarak [uri]'ye yazar. */
    suspend fun writeReportPdf(context: Context, uri: Uri, doc: com.macerce.switchguard.core.ReportDoc) = withContext(Dispatchers.IO) {
        val pdf = ReportPdf.render(context, doc, "SwitchGuard · " + doc.title)
        try {
            (context.contentResolver.openOutputStream(uri, "wt") ?: error("no output stream")).use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
    }

    /** Cihazın "elektrik gelince" ayarı (kanal → durum); cihaz bildirmiyorsa null. */
    suspend fun loadPowerOn(context: Context, device: DeviceSnapshot): Result<Map<Int, com.macerce.switchguard.core.PowerOn>?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val store = Store.get(context)
                when (device.cloud) {
                    Cloud.EWELINK -> com.macerce.switchguard.core.PowerOnSetting.parseEwelink(EwelinkClient(store).getDeviceParams(device.id))
                    Cloud.TUYA -> TuyaClient(store).getStatus(listOf(device.id))[device.id]
                        ?.get(com.macerce.switchguard.core.PowerOnSetting.TUYA_CODE)
                        ?.let { com.macerce.switchguard.core.PowerOnSetting.fromTuya(it) }?.let { mapOf(0 to it) }
                    else -> null
                }
            }
        }

    /**
     * Ayarı cihaza yazar ve yeniden okur. eWeLink'te parametreler önce yeniden okunur (diğer kanallar korunur).
     * Alt cihaz (SPM-4Relay) yazımı 4002 ile yanıtlasa da uygulamış olabilir: yeniden okunan değer tutuyorsa başarılı.
     */
    suspend fun savePowerOn(
        context: Context, device: DeviceSnapshot, channel: Int, value: com.macerce.switchguard.core.PowerOn,
    ): Result<Map<Int, com.macerce.switchguard.core.PowerOn>?> = withContext(Dispatchers.IO) {
        runCatching {
            val store = Store.get(context)
            val setting = com.macerce.switchguard.core.PowerOnSetting
            when (device.cloud) {
                Cloud.EWELINK -> {
                    val client = EwelinkClient(store)
                    val patch = setting.ewelinkPatch(client.getDeviceParams(device.id), channel, value)
                    try {
                        client.setParams(device.id, patch)
                    } catch (e: com.macerce.switchguard.api.ApiException) {
                        if (setting.parseEwelink(client.getDeviceParams(device.id))?.get(channel) != value) throw e
                    }
                    setting.parseEwelink(client.getDeviceParams(device.id))
                }
                Cloud.TUYA -> {
                    val client = TuyaClient(store)
                    val current = client.getStatus(listOf(device.id))[device.id]?.get(setting.TUYA_CODE)
                    client.setCode(device.id, setting.TUYA_CODE, setting.toTuya(value, current))
                    mapOf(0 to value)
                }
                else -> null
            }
        }
    }

    /** Cihazdaki eWeLink zamanlayıcıları (uygulamanın tanımadıkları da dahil, korunmak üzere). */
    suspend fun loadTimers(context: Context, deviceId: String): Result<List<TimerEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val params = EwelinkClient(Store.get(context)).getDeviceParams(deviceId)
            DeviceTimers.parse(params.optJSONArray("timers"), utcOffsetMinutes())
        }
    }

    /**
     * Zamanlayıcıyı ekler/günceller ([timer] != null) ya da siler ([timer] == null, [id] ile).
     * Başka bir yerden (eWeLink uygulaması) yapılan değişiklikleri ezmemek için liste önce yeniden okunur.
     */
    suspend fun saveTimer(context: Context, device: DeviceSnapshot, id: String, timer: RepeatTimer?): Result<List<TimerEntry>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val client = EwelinkClient(Store.get(context))
                val offset = utcOffsetMinutes()
                val fresh = DeviceTimers.parse(client.getDeviceParams(device.id).optJSONArray("timers"), offset)
                val timers = DeviceTimers.rebuild(fresh, id, timer, device.usesSwitchArray, offset)
                client.setTimers(device.id, timers)
                DeviceTimers.parse(timers, offset)
            }
        }

    /** Kuralın cihazlara yazdığı zamanlayıcıları siler ve kaydı temizler. Kuralın "sg-…" kimlikli olanlarına dokunur, başkasına değil. */
    suspend fun removeRuleTimers(context: Context, ruleId: String, deviceIds: Collection<String>): Result<Unit> = runCatching {
        val store = Store.get(context)
        val devices = store.snapshots.associateBy { it.id }
        for (id in deviceIds) {
            val d = devices[id] ?: continue
            val own = loadTimers(context, id).getOrThrow()
                .map { it.timer?.id ?: it.raw.optString("mId") }
                .filter { com.macerce.switchguard.core.RuleToDevice.owns(it, ruleId) }
            for (t in own) saveTimer(context, d, t, null).getOrThrow()
        }
        store.setRuleDevices(ruleId, store.ruleDevices(ruleId) - deviceIds.toSet())
    }

    /**
     * Kuralı cihazlara zamanlayıcı olarak yazar: önce kuralın eski zamanlayıcıları silinir (adım ya da cihaz değişmiş
     * olabilir), sonra yenileri yazılır, kayıt tutulur ve telefondaki kural kapatılır (iki kez çalışmasın).
     */
    suspend fun writeRuleTimers(
        context: Context, rule: com.macerce.switchguard.core.Automation, plan: List<com.macerce.switchguard.core.RuleToDevice.Planned>,
    ): Result<Unit> = runCatching {
        val store = Store.get(context)
        removeRuleTimers(context, rule.id, store.ruleDevices(rule.id) + plan.map { it.deviceId }).getOrThrow()
        val devices = store.snapshots.associateBy { it.id }
        val written = mutableSetOf<String>()
        try {
            for (p in plan) {
                val d = devices[p.deviceId] ?: continue
                saveTimer(context, d, p.timer.id, p.timer).getOrThrow()
                written += d.id
            }
        } finally {
            store.setRuleDevices(rule.id, written)
        }
        store.saveAutomation(rule.copy(enabled = false))
    }

    /** Kanal adlarını kaydeder ve ekrandaki cihaza hemen uygular. */
    suspend fun setChannelNames(context: Context, device: DeviceSnapshot, names: Map<Int, String>): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            Store.get(context).setChannelNames(device.id, names)
        }
    }

    /** Enerji ölçen cihazdan bir süre canlı güç ister (detay ekranı açıkken). */
    suspend fun requestLiveEnergy(context: Context, device: DeviceSnapshot) = withContext(Dispatchers.IO) {
        runCatching { EwelinkClient(Store.get(context)).requestLiveEnergy(device) }
    }

    /** Cihaz verisinin ham hali; destek/hata ayıklama için panoya kopyalanır. */
    suspend fun rawParams(context: Context, deviceId: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val store = Store.get(context)
            val device = store.snapshots.firstOrNull { it.id == deviceId }
            when (device?.cloud) {
                Cloud.TUYA -> TuyaClient(store).rawProperties(deviceId).toString(2)
                Cloud.DEMO, Cloud.LAN -> org.json.JSONArray(DeviceParser.snapshotsToJson(listOf(device))).toString(2)
                else -> EwelinkClient(store).getDeviceParams(deviceId).toString(2)
            }
        }
    }

    /**
     * Tuya bilgilerini dener; başarılıysa kaydeder ve bulunan cihaz sayısını döndürür.
     * Başarısızsa önceki bilgiler geri yüklenir (çalışan bir bağlantı yanlış girişle bozulmasın).
     */
    suspend fun connectTuya(context: Context, accessId: String, secret: String, region: String): Result<Int> =
        withContext(Dispatchers.IO) {
            val store = Store.get(context)
            val old = Triple(store.tuyaAccessId, store.tuyaSecret, store.tuyaRegion)
            store.tuyaAccessId = accessId
            store.tuyaSecret = secret
            store.tuyaRegion = region
            store.tuyaToken = ""
            runCatching {
                val devices = TuyaClient(store).getDevices(discoverShared = true)
                store.snapshots = store.snapshots.filter { it.cloud != Cloud.TUYA } + devices
                if (store.monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_RESTART)
                devices.size
            }.onFailure {
                store.tuyaAccessId = old.first
                store.tuyaSecret = old.second
                store.tuyaRegion = old.third
                store.tuyaToken = ""
            }
        }

    fun disconnectTuya(context: Context) {
        val store = Store.get(context)
        TuyaClient.clearCache()
        store.disconnectTuya()
        if (store.monitoringEnabled) {
            if (store.hasAnyAccount) MonitorService.send(context, MonitorService.ACTION_RESTART) else stopMonitoring(context)
        }
    }

    /** Hesapsız deneme için demo cihazlarını açar. */
    fun enableDemo(context: Context) {
        val store = Store.get(context)
        // Yeniden açılan demo cihazları varsayılan durumla gelir: özetler eski son durumu sürdürmesin.
        val previous = store.snapshots.associateBy { it.id }
        store.enableDemo(demoNames(context))
        runCatching { MetricsLog.get(context).record(previous, store.snapshots) }
    }

    /** Demo açıkken sonradan eklenen demo cihazlarını (sensörler) ekler; otomasyonlara dokunmaz (silinenler geri gelmez). */
    fun addMissingDemoDevices(context: Context) {
        val store = Store.get(context)
        if (!store.demoMode) return
        val have = store.snapshots.map { it.id }.toSet()
        val missing = Demo.devices(demoNames(context)).filter { it.id !in have }
        if (missing.isNotEmpty()) store.snapshots = store.snapshots + missing
    }

    private fun demoNames(context: Context) = Demo.Names(
        freezer = context.getString(R.string.demo_freezer),
        pumps = context.getString(R.string.demo_pumps),
        light = context.getString(R.string.demo_light),
        stalledPump = context.getString(R.string.demo_auto_pump),
        lightLeftOn = context.getString(R.string.demo_auto_light),
        sensor = context.getString(R.string.demo_sensor),
        door = context.getString(R.string.demo_door),
    )

    fun disableDemo(context: Context) {
        val store = Store.get(context)
        store.disableDemo()
        if (store.monitoringEnabled && !store.hasAnyAccount) stopMonitoring(context)
    }

    /** Demo cihazında "dışarıdan" bir olay canlandırır (bkz. MonitorService.demoSimulate). */
    fun demoSimulate(context: Context, op: String, deviceId: String, channel: Int = 0) =
        MonitorService.demo(context, op, deviceId, channel)

    private fun utcOffsetMinutes() = TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60_000

    fun notificationsEnabled(context: Context) =
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    /**
     * Pil optimizasyonundan muaf mı. Android TV hep prize takılıdır (uyku kısıtlaması işlemez) ve bu ayarın
     * ekranı yoktur: orada her zaman muaf sayılır, düzeltilemeyecek bir uyarı gösterilmez.
     */
    fun batteryExempt(context: Context) = FormFactor.isTv(context) ||
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

    @android.annotation.SuppressLint("BatteryLife") // Uygulamanın temel işlevi sürekli izleme.
    fun requestBatteryExemption(context: Context) {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(direct) }
            .onFailure { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }

    /**
     * Tam ekran alarm izni (Android 14+ telefonlarda kullanıcı verir). null: sorulmaz
     * (eski Android'de izin otomatik, TV'de alarm ekranı başka yolla açılır).
     */
    fun fullScreenAllowed(context: Context): Boolean? {
        if (Build.VERSION.SDK_INT < 34 || FormFactor.isTv(context)) return null
        return context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    }

    fun openFullScreenSettings(context: Context) {
        if (Build.VERSION.SDK_INT < 34) return openNotificationSettings(context)
        val direct = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(direct) }.onFailure { openNotificationSettings(context) }
    }

    fun openNotificationSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        )
    }

    fun openUrl(context: Context, url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    /** E-posta uygulamasını destek adresiyle açar; destek için sürüm ve cihaz bilgisi gövdeye eklenir. */
    fun emailSupport(context: Context): Boolean {
        val body = "\n\n—\nSwitchGuard ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE} · ${Build.MANUFACTURER} ${Build.MODEL}"
        val uri = Uri.parse("mailto:$CONTACT_EMAIL?subject=" + Uri.encode("SwitchGuard") + "&body=" + Uri.encode(body))
        return runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, uri)) }.isSuccess
    }

    /**
     * Hata raporu e-postası: sürüm/cihaz, tanılama satırları ve kayıtlı çökmeler. Kullanıcı e-postayı görüp
     * kendisi gönderir; hiçbir şey kendiliğinden paylaşılmaz. Gizli bilgi (anahtar, token, cihaz adı) girmez.
     */
    fun sendProblemReport(context: Context): Boolean {
        val store = Store.get(context)
        val connection = LiveState.connection.value
        val issues = runCatching { Readiness.issues(readinessInput(context, store)) }.getOrDefault(emptyList())
        val diagnostics = listOf(
            "monitoring=${store.monitoringEnabled} state=${connection.state} detail=${connection.detail}",
            "accounts: ewelink=${store.isLoggedIn} tuya=${store.hasTuya} demo=${store.demoMode}",
            "devices=${store.snapshots.size} monitored=${store.monitoredIds().size} automations=${store.automations.size}",
            "readiness=${issues.joinToString(",").ifEmpty { "ok" }}",
            "settings: grace=${store.offlineGraceSec}s poll=${store.pollIntervalSec}s blind=${store.blindAlertMin}min " +
                "reminder=${store.reminderMin}min boost=${store.alarmBoost} awake=${store.alwaysAwake}",
        )
        val body = CrashReport.body(CrashLog.meta(), diagnostics, CrashLog.reports(context), maxChars = 60_000)
        val send = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(CONTACT_EMAIL))
            .putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.crash_report_subject, BuildConfig.VERSION_NAME))
            .putExtra(Intent.EXTRA_TEXT, body)
        // Yalnızca e-posta uygulamaları listelensin.
        send.selector = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
        return runCatching { context.startActivity(send) }.isSuccess
    }

    const val CONTACT_EMAIL = "switchguardapp@gmail.com"
    const val DEV_PORTAL_URL = "https://dev.ewelink.cc"
    const val TUYA_PLATFORM_URL = "https://platform.tuya.com/cloud"
    private const val GUIDE_BASE = "https://github.com/Macerce/switchguard/blob/master/docs/guide/"

    /** Resimli kurulum rehberi (GitHub); [cloud] "ewelink" ya da "tuya", dil uygulamanın diline göre. */
    fun guideUrl(context: Context, cloud: String): String {
        val lang = if (context.resources.configuration.locales[0].language == "tr") "tr" else "en"
        return "$GUIDE_BASE$cloud.$lang.md"
    }
    /** Tanıtım sitesi: Türkçe kökte, diğer diller /en/. */
    fun websiteUrl(context: Context): String =
        "https://switchguardapp.com/" +
            if (context.resources.configuration.locales[0].language == "tr") "" else "en/"

    /** Gizlilik politikası (Play kaydındaki adresle aynı; kaynak docs/privacy-policy.md, sitede yayınlanır). */
    fun privacyUrl(context: Context): String =
        "https://switchguardapp.com/" +
            if (context.resources.configuration.locales[0].language == "tr") "gizlilik/" else "privacy/"
}
