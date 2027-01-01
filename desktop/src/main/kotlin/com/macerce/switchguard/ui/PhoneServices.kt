@file:Suppress("unused", "UNUSED_PARAMETER")

package com.macerce.switchguard.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.core.Automation
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.RepeatTimer
import com.macerce.switchguard.core.RuleToDevice
import com.macerce.switchguard.core.TimerEntry
import com.macerce.switchguard.core.Zone
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.desktop.ui.devices.DeviceActions
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection

/** Telefondaki MonitorService komutlarının masaüstü karşılığı (izleme motoru). */
object MonitorService {
    fun runRule(context: Any?, id: String) = PhoneShim.graph.engine.runRule(id)
    fun cycle(context: Any?, id: String, start: Boolean, delete: Boolean = false) {
        val engine = PhoneShim.graph.engine
        if (delete) engine.deleteCycle(id) else engine.cycleNow(id, start)
    }
    fun cancelRetry(context: Any?, deviceId: String, channel: Int) = PhoneShim.graph.engine.cancelRetry(deviceId, channel)
    fun restartLan(context: Any?) = PhoneShim.graph.engine.lanChanged()
}

/** Telefondaki Actions'ın taşınan ekranların kullandığı kısmı. */
object Actions {
    private val device get() = DeviceActions(PhoneShim.graph.store)

    /** "Yenile / Buluttan al": eWeLink listesi, Tuya durumları ve Tuya sayaç kayıtları (telefon Actions.refresh). */
    suspend fun refresh(context: Any?): Result<Unit> = runCatching { PhoneShim.graph.engine.syncNow() }

    /** Cihazı açar/kapatır (telefon Actions.setSwitch; masaüstünde motor üzerinden, alarm çaldırmaz). */
    suspend fun setSwitch(context: Any?, device: DeviceSnapshot, channel: Int, on: Boolean): Result<Unit> =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            PhoneShim.graph.engine.control(device.id, channel, on) { e ->
                if (cont.isActive) cont.resumeWith(Result.success(if (e == null) Result.success(Unit) else Result.failure(e)))
            }
        }

    /** Kanal adlarını kaydeder ve ekrandaki cihaza hemen uygular (telefon 2.69). */
    suspend fun setChannelNames(context: Any?, device: DeviceSnapshot, names: Map<Int, String>): Result<Unit> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { PhoneShim.graph.store.setChannelNames(device.id, names) } }

    /** Parlaklık (dimmer; telefon Actions.setLevel). Kapalıysa ayrıca açılır. */
    suspend fun setLevel(context: Any?, device: DeviceSnapshot, pct: Int): Result<Unit> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val store = PhoneShim.graph.store
            val level = pct.coerceIn(1, 100)
            when (device.cloud) {
                com.macerce.switchguard.core.Cloud.TUYA -> com.macerce.switchguard.api.TuyaClient(store).setLevel(device, level)
                com.macerce.switchguard.core.Cloud.EWELINK -> com.macerce.switchguard.api.EwelinkClient(store).setParams(
                    device.id, com.macerce.switchguard.core.Dimmer.ewelinkCommand(device.uiid, device.levelKey ?: "brightness", level),
                )
                com.macerce.switchguard.core.Cloud.LAN -> if (!com.macerce.switchguard.api.LocalLan.trySetLevel(store.localDevices.firstOrNull { it.id == device.id }, 0, level, null)) {
                    throw java.io.IOException(PhoneShim.graph.strings()["lan_unreachable"])
                }
                else -> Unit
            }
            store.snapshots = store.snapshots.map { if (it.id == device.id) it.copy(brightness = level) else it }
        }.also { r -> if (r.isSuccess && device.switches[0] != true) setSwitch(context, device, 0, true) }
    }

    suspend fun loadTimers(context: Any?, deviceId: String): Result<List<TimerEntry>> = device.loadTimers(deviceId)

    suspend fun saveTimer(context: Any?, d: DeviceSnapshot, id: String, timer: RepeatTimer?): Result<List<TimerEntry>> = device.saveTimer(d, id, timer)

    /** Kuralın cihazlara yazdığı zamanlayıcıları siler ve kaydı temizler ("sg-…" kimlikli olanlar). */
    suspend fun removeRuleTimers(context: Any?, ruleId: String, deviceIds: Collection<String>): Result<Unit> = runCatching {
        val store = PhoneShim.graph.store
        val devices = store.snapshots.associateBy { it.id }
        for (id in deviceIds) {
            val d = devices[id] ?: continue
            val own = loadTimers(context, id).getOrThrow()
                .map { it.timer?.id ?: it.raw.optString("mId") }
                .filter { RuleToDevice.owns(it, ruleId) }
            for (t in own) saveTimer(context, d, t, null).getOrThrow()
        }
        store.setRuleDevices(ruleId, store.ruleDevices(ruleId) - deviceIds.toSet())
    }

    /** Kuralı cihazlara zamanlayıcı olarak yazar; bilgisayardaki kural kapatılır (iki kez çalışmasın). */
    suspend fun writeRuleTimers(context: Any?, rule: Automation, plan: List<RuleToDevice.Planned>): Result<Unit> = runCatching {
        val store = PhoneShim.graph.store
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
}

/** Pano (telefondaki ClipboardManager). */
object Clipboard {
    fun set(text: String) = runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null) }
    fun get(): String? = runCatching { Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String }.getOrNull()
}

/** Masaüstünde bölge (konum) tetikleyicisi yok. */
val Store.zones: List<Zone> get() = emptyList()

@Composable
fun ZonePermissionCard(modifier: Modifier = Modifier) = Unit

@Composable
fun ZoneEditorDialog(initial: Zone?, onSaved: (Zone) -> Unit, onDismiss: () -> Unit) = Unit

@Composable
fun LocationSetup(store: Store, onChanged: () -> Unit, modifier: Modifier = Modifier) =
    com.macerce.switchguard.desktop.ui.automations.LocationSetup(store, PhoneShim.graph.strings(), onChanged, modifier)

/** Siyah-beyaz QR kodu; okunabilsin diye her temada beyaz zemin ve kenar boşluğuyla (telefondaki QrCode). */
@Composable
fun QrCode(text: String, modifier: Modifier = Modifier) {
    val matrix = androidx.compose.runtime.remember(text) {
        runCatching {
            com.google.zxing.qrcode.QRCodeWriter().encode(
                text, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0,
                mapOf(
                    com.google.zxing.EncodeHintType.MARGIN to 2,
                    com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M,
                ),
            )
        }.getOrNull()
    } ?: return
    androidx.compose.foundation.Canvas(
        modifier.aspectRatio(1f)
            .background(androidx.compose.ui.graphics.Color.White, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)),
    ) {
        val cell = size.minDimension / matrix.width
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            if (matrix.get(x, y)) drawRect(
                androidx.compose.ui.graphics.Color.Black,
                topLeft = androidx.compose.ui.geometry.Offset(x * cell, y * cell),
                size = androidx.compose.ui.geometry.Size(cell + 0.6f, cell + 0.6f),
            )
        }
    }
}


@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { androidx.compose.material3.Text(title) },
        text = { androidx.compose.material3.Text(body) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { onConfirm(); onDismiss() }) { androidx.compose.material3.Text(confirm) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { androidx.compose.material3.Text(stringResource(com.macerce.switchguard.R.string.action_cancel)) } },
    )
}

/** Bilgisayarın bağlı olduğu Wi-Fi ağının adı (`netsh wlan show interfaces`); kabloluysa ya da okunamazsa null. */
object WindowsWifi {
    fun ssid(): String? = runCatching {
        val p = ProcessBuilder("netsh", "wlan", "show", "interfaces").redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader(java.nio.charset.Charset.forName("IBM857")).readText()
        p.waitFor(3, java.util.concurrent.TimeUnit.SECONDS)
        out.lineSequence().map { it.trim() }
            .firstOrNull { SSID_LINE.containsMatchIn(it) }
            ?.substringAfter(':')?.trim()?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    @Volatile private var last: String? = null
    @Volatile private var lastAt = 0L
    @Volatile private var refreshing = false

    /**
     * Son okunan ad (ekran ve yerel ağ kararları için; netsh çağrısı beklenmez). [maxAgeMs]'den eskiyse arka planda
     * yenilenir. İlk çağrıda bir kez beklenir.
     */
    fun cached(maxAgeMs: Long = 10_000): String? {
        val now = System.currentTimeMillis()
        if (lastAt == 0L) { last = ssid(); lastAt = now; return last }
        if (now - lastAt > maxAgeMs && !refreshing) {
            refreshing = true
            Thread({ try { last = ssid(); lastAt = System.currentTimeMillis() } finally { refreshing = false } }, "wifi-name").apply { isDaemon = true }.start()
        }
        return last
    }

    /** Hemen okur ve önbelleği günceller (ağ değişimi denetimi; arka plan thread'inde çağırın). */
    fun refresh(): String? = ssid().also { last = it; lastAt = System.currentTimeMillis() }
}

private val SSID_LINE = Regex("^SSID\\s*:")
