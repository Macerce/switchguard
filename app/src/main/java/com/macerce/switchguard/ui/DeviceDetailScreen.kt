package com.macerce.switchguard.ui

import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.macerce.switchguard.ui.theme.raisedOnTile
import com.macerce.switchguard.ui.theme.upperUi
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macerce.switchguard.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import com.macerce.switchguard.core.AlertAction
import com.macerce.switchguard.core.ActionKind
import com.macerce.switchguard.core.SensorAlerts
import com.macerce.switchguard.core.SensorKind
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.Demo
import com.macerce.switchguard.core.EventType
import com.macerce.switchguard.data.EventLog
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.ui.theme.Brand
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.StatusColors
import com.macerce.switchguard.ui.theme.tileColor
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.unit.em
import com.macerce.switchguard.core.DeviceKinds
import com.macerce.switchguard.ui.theme.AmbientBackdrop
import com.macerce.switchguard.ui.theme.FuturisticStatPod
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.TabularStyle
import com.macerce.switchguard.ui.theme.TelemetryBeacon
import androidx.compose.ui.platform.LocalLocale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailScreen(deviceId: String, onBack: () -> Unit, sheet: Boolean = false) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val log = remember { EventLog.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val logVersion by log.version.collectAsStateWithLifecycle()

    val device = remember(version) { store.snapshots.firstOrNull { it.id == deviceId } }
    // Kural açık olsa bile ücretsiz sürümde başka cihaz izleniyorsa bu cihaz izlenmez.
    val monitored = remember(version) { deviceId in store.monitoredIds() }
    val events = remember(logVersion) { log.recent(deviceId, limit = 15) }

    val next = LocalNextColors.current
    val backdrop = when {
        device == null -> MaterialTheme.colorScheme.primary
        !device.online -> next.glowAlarm
        device.switches.values.any { it } -> MaterialTheme.colorScheme.primary
        else -> next.glowAzure
    }
    Box(Modifier.fillMaxSize()) {
    // Tam sayfa / iki bölmeli düzende hafif telemetri parıltısı; alt sayfa kendi zeminini kullanır.
    if (!sheet) AmbientBackdrop(accent = backdrop)
    Column(Modifier.fillMaxSize()) {
        if (sheet) SheetHeader(device?.name ?: "", onBack)
        else AppTopBar(device?.name ?: "", navigationIcon = { BackButton(onBack) }, small = true)
        if (device == null) {
            Text(stringResource(R.string.device_missing), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            return
        }
        // Alt sayfada da, tam sayfada da son kart sistem gezinme çubuğunun üstünde kalır.
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 28.dp)) {
            ControlHero(device, monitored)
            // Tuya akıllı kilit: durum, aç/kilitle, fotoğraf, kapı geçmişi, ayarlar, şifreler (yeteneklere göre).
            TuyaLockSection(device)
            // Enerji ölçmeyen cihazlarda bu bölüm hiç görünmez. Videodaki gibi kontrolün hemen altında durur.
            // SPM/DualR3 veriyi ancak istenince gönderdiğinden, veri gelmeden de gösterilir (açılınca istenir).
            if (device.hasEnergy || device.hasChannelPower) EnergySection(device)
            DeviceAreaRow(device.id)
            // Kanal adları (Havuz motoru 1 …) ve ana birim bağı (SPM-Main ↔ SPM-4Relay).
            val hubLink = device.isHub || device.parentId != null
            val namable = device.cloud != Cloud.DEMO && device.switches.size >= 2
            if (hubLink || namable) {
                Box(Modifier.padding(top = 8.dp)) {
                    SectionCard {
                        ChannelNamesRow(device)
                        if (namable) {
                            RowDivider(56.dp)
                            SplitChannelsRow(device)
                        }
                        if (hubLink && namable) RowDivider(56.dp)
                        HubLinkRow(device)
                    }
                }
            }
            ReachCard(device)
            ConnectionCard(device)
            RouteCard(device)
            TuyaLocalCard(device)
            LocalDeviceCard(device, onRemoved = onBack)

            if (device.cloud == Cloud.DEMO) DemoSection(device)

            if (device.hasEnergy && device.cloud != Cloud.DEMO) StandbyCard(device)
            SensorHistorySection(device)

            // Zamanlayıcılar eWeLink cihazlarının kendi özelliği.
            var timersKey by remember { mutableIntStateOf(0) }
            if (device.cloud == Cloud.EWELINK) TimersSection(device, timersKey)
            if (!com.macerce.switchguard.core.DeviceGroup.isGroup(device.id)) PowerOnSection(device)
            // Cihazı neyin açıp kapattığı: cihazdaki zamanlayıcılar + bu telefondaki kurallar, sahneler, döngüler.
            if (!com.macerce.switchguard.core.DeviceGroup.isGroup(device.id)) {
                Box(Modifier.padding(top = 8.dp)) { DeviceUsageRow(device, onClosed = { timersKey++ }) }
            }

            DeviceAlertRules(deviceId)

            SectionTitle(stringResource(R.string.section_recent_events))
            SectionCard {
                if (events.isEmpty()) {
                    Text(stringResource(R.string.no_events), Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    events.forEachIndexed { i, e ->
                        if (i > 0) RowDivider(70.dp)
                        EventRow(e, showDevice = false)
                    }
                }
            }

            SectionTitle(stringResource(R.string.section_advanced))
            SectionCard { RawDataRow(deviceId) }
        }
    }
    }
}

/**
 * Cihazın uyarı kuralları: izle anahtarı, olay başına Alarm/Bildirim/Yok, cihaza özel ses ve kritik cihaz.
 * Cihaz sayfasında ve Uyarılar sekmesindeki "Uyarı kuralları" sayfasında aynıdır; çağıranın sütununa yerleşir.
 * [focusRequester] izle anahtarına bağlanır (kumandada sayfa açılınca odak oraya verilsin diye).
 */
@Composable
fun DeviceAlertRules(deviceId: String, focusRequester: FocusRequester? = null) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val rules = remember(version) { store.rulesFor(deviceId) }
    // Kural açık olsa bile ücretsiz sürümde başka cihaz izleniyorsa bu cihaz izlenmez.
    val monitoredIds = remember(version) { store.monitoredIds() }
    val monitored = deviceId in monitoredIds
    SectionTitle(stringResource(R.string.section_monitoring))
    SectionCard {
        InfoRow(
            Icons.Rounded.NotificationsActive,
            stringResource(R.string.monitor_this_device),
            stringResource(R.string.monitor_this_device_desc),
        ) {
            Switch(checked = monitored, modifier = focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier, onCheckedChange = { on ->
                store.setRules(deviceId, rules.copy(monitored = on))
            })
        }
    }

    val device = remember(version) { store.snapshots.firstOrNull { it.id == deviceId } }
    // Sensör uyarıları koşullu uyarı kaydıdır: cihazın "izle" anahtarından bağımsız çalışır.
    if (device != null && device.hasSensors) SensorAlertRules(device)

    // Kritik cihaz (derin dondurucu, pompa): elle kapatmadan önce sorulur; otomasyonlar sormaz.
    if (device != null && !device.sensorOnly && device.switches.isNotEmpty()) {
        val confirm = remember(version) { deviceId in store.confirmOff }
        SectionCard(Modifier.padding(top = 12.dp)) {
            InfoRow(
                Icons.Rounded.VerifiedUser,
                stringResource(R.string.confirm_off_title),
                stringResource(R.string.confirm_off_desc),
            ) {
                Switch(checked = confirm, onCheckedChange = { on ->
                    store.confirmOff = if (on) store.confirmOff + deviceId else store.confirmOff - deviceId
                })
            }
            RowDivider()
            InfoRow(
                Icons.Rounded.Autorenew,
                stringResource(R.string.busy_ask_title),
                stringResource(R.string.busy_ask_desc),
            ) {
                Switch(checked = remember(version) { deviceId !in store.busyAskOff }, onCheckedChange = { on ->
                    store.busyAskOff = if (on) store.busyAskOff - deviceId else store.busyAskOff + deviceId
                })
            }
            RowDivider()
            InfoRow(
                Icons.Rounded.Shield,
                stringResource(R.string.busy_keep_title),
                stringResource(R.string.busy_keep_desc),
            ) {
                Switch(checked = remember(version) { deviceId in store.bulkKeep }, onCheckedChange = { on ->
                    store.bulkKeep = if (on) store.bulkKeep + deviceId else store.bulkKeep - deviceId
                })
            }
        }
    }

    if (!monitored) return

    // Yalnız sensör olan cihazın rölesi yok: açıldı/kapandı olayları anlamsız.
    val types = if (device?.sensorOnly == true) listOf(EventType.WENT_OFFLINE, EventType.CAME_ONLINE) else EventType.entries
    SectionTitle(stringResource(R.string.section_rules))
    SectionCard {
        types.forEachIndexed { i, type ->
            if (i > 0) RowDivider()
            RuleRow(type, rules.actionFor(type)) { store.setRules(deviceId, rules.with(type, it)) }
        }
    }
    Text(
        stringResource(R.string.rules_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )

    val pickSound = rememberSoundPicker { uri -> store.setRules(deviceId, rules.copy(soundUri = uri?.toString())) }
    val custom = rules.soundUri?.let(Uri::parse)
    val soundName = remember(rules.soundUri) {
        if (custom == null) null else soundTitle(context, custom)
    } ?: stringResource(if (custom == null) R.string.device_sound_default else R.string.default_sound)
    SectionCard {
        InfoRow(
            Icons.Rounded.MusicNote,
            stringResource(R.string.device_sound),
            soundName,
            Modifier.clickable { pickSound(custom) },
        ) {
            if (custom != null) {
                IconButton(modifier = Modifier.tvFocusRing(), onClick = { store.setRules(deviceId, rules.copy(soundUri = null)) }) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.device_sound_reset))
                }
            }
        }
        RowDivider()
        CategoryRow(rules) { store.setRules(deviceId, rules.copy(category = it)) }
    }
}

/**
 * Sensör uyarıları: kapı/hareket/su ve pil için olay başına Alarm/Bildirim/Yok; sıcaklık/nem için en az/en çok sınırı.
 * Her biri sabit kimlikli koşullu uyarıdır ([SensorAlerts]); Uyarılar › Koşullu uyarılar'da da görünür.
 */
@Composable
private fun SensorAlertRules(device: DeviceSnapshot) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val list = remember(version) { store.automations }
    val kinds = SensorAlerts.kinds(device)
    if (kinds.isEmpty()) return
    fun ActionKind?.alert() = when (this) { ActionKind.ALARM -> AlertAction.ALARM; ActionKind.NOTIFY -> AlertAction.NOTIFY; else -> AlertAction.IGNORE }
    fun AlertAction.kind() = when (this) { AlertAction.ALARM -> ActionKind.ALARM; AlertAction.NOTIFY -> ActionKind.NOTIFY; AlertAction.IGNORE -> null }

    SectionTitle(stringResource(R.string.sensor_alerts))
    SectionCard {
        kinds.forEachIndexed { i, kind ->
            if (i > 0) RowDivider()
            val name = device.name + " · " + stringResource(kind.label())
            if (kind.binary || kind == SensorKind.BATTERY) {
                val id = SensorAlerts.id(device.id, kind)
                val title = when (kind) {
                    SensorKind.DOOR -> R.string.sensor_alert_door
                    SensorKind.MOTION -> R.string.sensor_alert_motion
                    SensorKind.WATER -> R.string.sensor_alert_water
                    SensorKind.SMOKE, SensorKind.GAS, SensorKind.CO, SensorKind.FAULT -> R.string.sensor_alert_safety
                    else -> R.string.sensor_alert_battery
                }
                SensorRuleRow(kind.icon(), when {
                    kind == SensorKind.BATTERY -> stringResource(title, SensorAlerts.LOW_BATTERY.toInt())
                    kind.safety -> stringResource(title, stringResource(kind.label()))
                    else -> stringResource(title)
                }, SensorAlerts.actionOf(list, id).alert()) { a ->
                    SensorAlerts.simple(device.id, name, kind, a.kind())?.let(store::saveAutomation) ?: store.deleteAutomation(id)
                }
            } else {
                val loId = SensorAlerts.id(device.id, kind, SensorAlerts.Bound.MIN)
                val hiId = SensorAlerts.id(device.id, kind, SensorAlerts.Bound.MAX)
                // Metin yerel tutulur: her tuşta kayıt yenilenince "2," gibi yarım yazı silinmesin.
                var lo by remember(device.id, kind) { mutableStateOf(SensorAlerts.valueOf(list, loId)?.let(::formatNumber) ?: "") }
                var hi by remember(device.id, kind) { mutableStateOf(SensorAlerts.valueOf(list, hiId)?.let(::formatNumber) ?: "") }
                val action = (SensorAlerts.actionOf(list, hiId) ?: SensorAlerts.actionOf(list, loId)).alert()
                fun apply(a: AlertAction, loText: String, hiText: String) {
                    val values = mapOf(
                        SensorAlerts.Bound.MIN to (loId to loText.replace(',', '.').toDoubleOrNull()),
                        SensorAlerts.Bound.MAX to (hiId to hiText.replace(',', '.').toDoubleOrNull()),
                    )
                    for ((bound, pair) in values) {
                        SensorAlerts.bound(device.id, name, kind, bound, pair.second, a.kind())?.let(store::saveAutomation)
                            ?: store.deleteAutomation(pair.first)
                    }
                }
                SensorRuleRow(kind.icon(), stringResource(R.string.sensor_alert_range, stringResource(kind.label())), action, header = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) {
                            NumberField(lo, stringResource(R.string.sensor_min), kind.unit, allowNegative = kind == SensorKind.TEMPERATURE) {
                                lo = it; if (action != AlertAction.IGNORE) apply(action, it, hi)
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            NumberField(hi, stringResource(R.string.sensor_max), kind.unit, allowNegative = kind == SensorKind.TEMPERATURE) {
                                hi = it; if (action != AlertAction.IGNORE) apply(action, lo, it)
                            }
                        }
                    }
                }) { a ->
                    // Sınır yazılmadan açılırsa şu anki değerin biraz üstü önerilir (boş kayıt açılmış görünmesin).
                    if (a != AlertAction.IGNORE && lo.isBlank() && hi.isBlank()) {
                        device.sensors[kind]?.let { v -> hi = formatNumber(Math.round(v + if (kind == SensorKind.TEMPERATURE) 3 else 15).toDouble()) }
                    }
                    apply(a, lo, hi)
                }
            }
        }
        // Sensör sessizliği: çevrimiçi görünse de X süredir hiç yeni değer gelmedi (pil, sensör, köprü).
        RowDivider()
        val silentId = SensorAlerts.silentId(device.id)
        val silentAction = SensorAlerts.actionOf(list, silentId).alert()
        var silentMinutes by remember(device.id) {
            mutableIntStateOf(SensorAlerts.minutesOf(list, silentId) ?: SensorAlerts.defaultSilentMinutes(device))
        }
        val silentName = device.name + " · " + stringResource(R.string.trigger_sensor_silent)
        SensorRuleRow(Icons.Rounded.HourglassTop, stringResource(R.string.trigger_silent_for, holdLabel(silentMinutes)), silentAction, header = {
            if (silentAction != AlertAction.IGNORE) {
                Stepper(stringResource(R.string.automation_silent_short), silentMinutes, SILENT_STEPS, format = { holdLabel(it) }) {
                    silentMinutes = it
                    SensorAlerts.silent(device.id, silentName, it, silentAction.kind())?.let(store::saveAutomation)
                }
            }
        }) { a ->
            SensorAlerts.silent(device.id, silentName, silentMinutes, a.kind())?.let(store::saveAutomation) ?: store.deleteAutomation(silentId)
        }
    }
    Text(
        stringResource(R.string.sensor_alerts_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

@Composable
private fun SensorRuleRow(
    icon: ImageVector,
    title: String,
    current: AlertAction,
    header: (@Composable () -> Unit)? = null,
    onChange: (AlertAction) -> Unit,
) = AlertChoiceRow(icon, title, current, onChange, below = header)

private fun EventType.icon(): ImageVector = when (this) {
    EventType.TURNED_OFF -> Icons.Rounded.PowerOff
    EventType.TURNED_ON -> Icons.Rounded.PowerSettingsNew
    EventType.WENT_OFFLINE -> Icons.Rounded.CloudOff
    EventType.CAME_ONLINE -> Icons.Rounded.CloudQueue
}

fun EventType.title(): Int = when (this) {
    EventType.TURNED_OFF -> R.string.event_turned_off
    EventType.TURNED_ON -> R.string.event_turned_on
    EventType.WENT_OFFLINE -> R.string.event_went_offline
    EventType.CAME_ONLINE -> R.string.event_came_online
}

fun AlertAction.title(): Int = when (this) {
    AlertAction.ALARM -> R.string.action_alarm
    AlertAction.NOTIFY -> R.string.action_notify
    AlertAction.IGNORE -> R.string.action_ignore
}

@Composable
private fun RuleRow(type: EventType, current: AlertAction, onChange: (AlertAction) -> Unit) =
    AlertChoiceRow(type.icon(), stringResource(type.title()), current, onChange)

/**
 * Detayın üstü: tek kanallı cihazda ortada büyük güç düğmesi (açıkken kart marka renginde), çok kanallıda
 * büyük kanal düğmeleri. Altında bağlantı, izleme ve (ölçülüyorsa) anlık güç.
 */
@Composable
private fun ControlHero(device: DeviceSnapshot, monitored: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val single = !device.isMultiChannel && device.switches.size == 1
    val anyOn = device.online && device.switches.values.any { it }
    val kind = remember(device.name, device.isMultiChannel, device.hasEnergy, device.cloud, device.sensorOnly, SensorKind.DOOR in device.sensors) {
        DeviceKinds.of(device)
    }
    // Merkez parıltı ve kart kenarı: açıkken türün rengi (çok kanallıda marka), çevrimdışıyken alarm kızılı.
    val heroAccent: Color? = when {
        !device.online -> next.glowAlarm
        anyOn && single -> kind.onColor()
        anyOn -> scheme.primary
        else -> null
    }
    // Kadife ipek radyal aurora: durum değişince renk ve yoğunluk 400 ms'de yumuşakça akar.
    val heroSpec = tween<Color>(durationMillis = 400, easing = FastOutSlowInEasing)
    val glowColor by animateColorAsState(heroAccent ?: scheme.primary, heroSpec, label = "heroGlow")
    val glowAlpha by animateFloatAsState(
        targetValue = when {
            heroAccent == null -> if (dark) 0.06f else 0.045f
            dark -> 0.20f
            else -> 0.12f
        },
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "heroGlowAlpha",
    )
    val silk = Brush.verticalGradient(listOf(next.glassElevated, next.glassFill))
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(28.dp),
        brush = silk,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    // Üstten yayılan geniş aurora bulutu + sağ altta yumuşak gökyüzü sisi: sert kenar bırakmaz.
                    val w = size.width
                    drawRect(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to glowColor.copy(alpha = glowAlpha * 0.85f),
                                0.45f to glowColor.copy(alpha = glowAlpha * 0.32f),
                                1.0f to Color.Transparent,
                            ),
                            center = Offset(w * 0.5f, size.height * 0.36f),
                            radius = w * 0.85f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to next.glowAzure.copy(alpha = if (dark) 0.06f else 0.045f),
                                1.0f to Color.Transparent,
                            ),
                            center = Offset(w * 0.92f, size.height * 0.95f),
                            radius = w * 0.7f,
                        ),
                    )
                }
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TelemetryBeacon(
                    color = if (device.online) StatusColors.online else StatusColors.offline,
                    active = device.online,
                    size = 12.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(if (device.online) R.string.label_online_title else R.string.label_offline_title).upperUi(),
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.06.em),
                        fontWeight = FontWeight.Bold,
                        color = if (device.online) scheme.onSurface else (if (dark) scheme.error else StatusColors.offline),
                    )
                    Text(
                        stringResource(if (monitored) R.string.monitored else R.string.not_monitored),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                DeviceGlyph(device, active = false, size = 40)
            }
            Spacer(Modifier.height(18.dp))
            // Kontrol merkezi: arkasında yumuşak radyal telemetri parıltısı.
            Box(
                Modifier.fillMaxWidth().drawBehind {
                    val r = size.minDimension * 0.70f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to glowColor.copy(alpha = glowAlpha),
                                0.40f to glowColor.copy(alpha = glowAlpha * 0.45f),
                                0.75f to glowColor.copy(alpha = glowAlpha * 0.12f),
                                1.0f to Color.Transparent,
                            ),
                            center = center, radius = r,
                        ),
                        radius = r, center = center,
                    )
                },
                contentAlignment = Alignment.Center,
            ) {
                if (single) {
                    val (channel, on) = device.switches.entries.first()
                    val control = rememberSwitchControl(device, channel, on)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 6.dp)) {
                        // Dimmer: büyük ışık panosu (dokun = aç/kapa, kaydır = parlaklık); diğerlerinde güç küresi.
                        if (device.dimmable) DimmerPanel(device, control.shown) { control.toggle(!control.shown) }
                        else PowerButton(control.shown, control.busy, device.online, control.toggle, size = 112.dp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            stringResource(if (control.shown) R.string.state_on_title else R.string.state_off_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (control.shown && device.online) scheme.onSurface else scheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(if (device.dimmable) R.string.dimmer_hint else R.string.tap_to_toggle),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                } else {
                    ChannelList(device)
                }
            }
            // Canlı telemetri hücreleri: yalnız cihazın gerçekten bildirdiği değerler (çevrimdışıyken gösterilmez).
            val locale = LocalLocale.current.platformLocale
            val pods = buildList<Triple<String, String, String>> {
                if (device.online && device.hasEnergy) {
                    val w = device.power ?: 0.0
                    if (w >= 1000) add(Triple(String.format(locale, "%.2f", w / 1000), "kW", stringResource(R.string.energy_power)))
                    else add(Triple(String.format(locale, "%.0f", w), "W", stringResource(R.string.energy_power)))
                }
                device.voltage?.takeIf { device.online }?.let {
                    add(Triple(String.format(locale, "%.0f", it), "V", stringResource(R.string.energy_voltage)))
                }
                device.current?.takeIf { device.online }?.let {
                    add(Triple(String.format(locale, "%.2f", it), "A", stringResource(R.string.energy_current)))
                }
                device.rssi?.takeIf { device.online }?.let { add(Triple(it.toString(), "dBm", "Wi-Fi")) }
            }
            if (pods.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.fillMaxWidth().height(1.dp).background(
                        Brush.horizontalGradient(listOf(Color.Transparent, next.subtleDivider, next.subtleDivider, Color.Transparent)),
                    ),
                )
                Spacer(Modifier.height(14.dp))
                val rows = if (pods.size > 3) pods.withIndex().chunked(2) else listOf(pods.withIndex().toList())
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (i, triple) ->
                                val (value, unit, label) = triple
                                val podShape = RoundedCornerShape(18.dp)
                                FuturisticStatPod(
                                    value = value,
                                    label = label,
                                    unit = unit,
                                    // Yumuşak ipek hücre: çok hafif deniz köpüğü → sis geçişi, fısıltı kenar.
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(podShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    scheme.primary.copy(alpha = if (dark) 0.08f else 0.06f),
                                                    next.glowAzure.copy(alpha = if (dark) 0.04f else 0.03f),
                                                ),
                                            ),
                                            podShape,
                                        )
                                        .border(0.8.dp, next.subtleDivider, podShape)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    valueColor = if (i == 0 && device.hasEnergy && anyOn) scheme.primary else scheme.onSurface,
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Çok kanallı cihazın kanal matrisi: numaralı ışıklı küre (açıkken marka renginde), Açık/Kapalı ve ölçülüyorsa
 * tabular kanal gücü. Satıra dokunmak kanalı açıp kapatır.
 */
@Composable
private fun ChannelList(device: DeviceSnapshot) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        device.switches.toSortedMap().forEach { (channel, on) ->
            val control = rememberSwitchControl(device, channel, on)
            val shown = control.shown
            val enabled = device.online
            val lit = shown && enabled
            val shape = RoundedCornerShape(18.dp)
            val label = channelName(device, channel)
            val named = channel in device.channelNames
            val state = stringResource(if (shown) R.string.state_on_title else R.string.state_off_title)
            val rowSpec = tween<Color>(durationMillis = 320, easing = FastOutSlowInEasing)
            val rowFill by animateColorAsState(
                if (lit) scheme.primary.copy(alpha = if (dark) 0.13f else 0.08f).compositeOver(next.glassFill) else next.glassFill,
                rowSpec, label = "channelRowFill",
            )
            val rowEdgeTop by animateColorAsState(
                if (lit) scheme.primary.copy(alpha = if (dark) 0.26f else 0.22f) else next.glassBorderTop,
                rowSpec, label = "channelRowEdge",
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 58.dp)
                    .tvFocusRing(shape)
                    .clip(shape)
                    .background(Brush.horizontalGradient(listOf(rowFill, next.glassFill)), shape)
                    .border(0.85.dp, Brush.verticalGradient(listOf(rowEdgeTop, next.glassBorderBottom)), shape)
                    .clickable(enabled = enabled, role = Role.Switch) { if (!control.busy) control.toggle(!shown) }
                    .semantics(mergeDescendants = true) { contentDescription = "$label, $state" }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(32.dp)
                        .drawBehind {
                            if (lit) drawCircle(
                                Brush.radialGradient(
                                    listOf(scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f), Color.Transparent),
                                    center = center, radius = size.minDimension * 0.85f,
                                ),
                                radius = size.minDimension * 0.85f, center = center,
                            )
                        }
                        .clip(CircleShape)
                        .background(
                            if (lit) Brush.linearGradient(listOf(scheme.primary, lerp(scheme.primary, scheme.secondary, 0.30f)))
                            else Brush.verticalGradient(listOf(raisedOnTile(), raisedOnTile())),
                            CircleShape,
                        )
                        .border(0.85.dp, if (lit) Color.White.copy(alpha = 0.22f) else next.glassBorderBottom, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (control.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = if (lit) scheme.onPrimary else scheme.primary)
                    else Text(
                        "${channel + 1}",
                        style = MaterialTheme.typography.labelLarge.merge(TabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = if (lit) scheme.onPrimary else scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    if (named) Text(label, style = MaterialTheme.typography.titleSmall, color = if (enabled) scheme.onSurface else scheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        state,
                        style = if (named) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleSmall,
                        color = when {
                            !enabled -> scheme.outline
                            lit && !dark -> scheme.primary
                            named -> scheme.onSurfaceVariant
                            else -> scheme.onSurface
                        },
                    )
                }
                device.channelPower[channel]?.takeIf { enabled }?.let { w ->
                    Text(
                        formatWatts(if (shown) w else 0.0),
                        style = MaterialTheme.typography.titleSmall.merge(TabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = if (lit) scheme.onSurface else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Alt sayfa başlığı: tutamağın altında başlık, sağda yuvarlak kapat düğmesi. */
@Composable
private fun SheetHeader(title: String, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp, top = 22.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        SheetCloseButton(onClose, Modifier.padding(start = 8.dp))
    }
}
