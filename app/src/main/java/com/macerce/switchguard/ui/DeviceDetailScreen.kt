package com.macerce.switchguard.ui

import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.macerce.switchguard.ui.theme.raisedOnTile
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

    Column(Modifier.fillMaxSize()) {
        if (sheet) SheetHeader(device?.name ?: "", onBack)
        else AppTopBar(device?.name ?: "", navigationIcon = { BackButton(onBack) }, small = true)
        if (device == null) {
            Text(stringResource(R.string.device_missing), Modifier.padding(24.dp))
            return
        }
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            val printer = remember(version) { store.localDevices.firstOrNull { it.id == deviceId && it.isPrinter } }
            if (printer != null) PrinterPanel(device, printer) else ControlHero(device, monitored)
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
            if (printer != null) PrintHistorySection(device.id)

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
    val dark = LocalDarkTheme.current
    val single = !device.isMultiChannel && device.switches.size == 1
    val anyOn = device.switches.values.any { it }
    val active = single && anyOn && device.online
    val background: Brush = if (active) Brand.active(dark) else SolidColor(tileColor())
    val content = if (active) Brand.onActive else MaterialTheme.colorScheme.onSurface
    val muted = if (active) Brand.onActive.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp)).background(background).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            DeviceGlyph(device, active, size = 40)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (device.online) R.string.label_online_title else R.string.label_offline_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (device.online) content else StatusColors.offline,
                )
                Text(
                    stringResource(if (monitored) R.string.monitored else R.string.not_monitored),
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                )
            }
            if (device.hasEnergy && device.online) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(formatWatts(device.power ?: 0.0), style = MaterialTheme.typography.headlineSmall, color = content)
                    Text(stringResource(R.string.energy_power), style = MaterialTheme.typography.labelMedium, color = muted)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        if (single) {
            val (channel, on) = device.switches.entries.first()
            val control = rememberSwitchControl(device, channel, on)
            // Dimmer: büyük ışık panosu (dokun = aç/kapa, kaydır = parlaklık); diğerlerinde güç düğmesi.
            if (device.dimmable) DimmerPanel(device, control.shown) { control.toggle(!control.shown) }
            else PowerButton(control.shown, control.busy, device.online, control.toggle, size = 112.dp, onBrand = active)
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(if (control.shown) R.string.state_on_title else R.string.state_off_title),
                style = MaterialTheme.typography.headlineSmall,
                color = content,
            )
            Text(stringResource(if (device.dimmable) R.string.dimmer_hint else R.string.tap_to_toggle), style = MaterialTheme.typography.bodySmall, color = muted)
            Spacer(Modifier.height(4.dp))
        } else {
            ChannelList(device)
        }
    }
}

/**
 * Çok kanallı cihazın kanalları (tanıtım videosundaki "Kanallar" listesi): numaralı daire (açıkken marka renginde),
 * Açık/Kapalı ve ölçülüyorsa kanal gücü. Satıra dokunmak kanalı açıp kapatır.
 */
@Composable
private fun ChannelList(device: DeviceSnapshot) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        device.switches.toSortedMap().forEach { (channel, on) ->
            val control = rememberSwitchControl(device, channel, on)
            val shown = control.shown
            val enabled = device.online
            val shape = RoundedCornerShape(16.dp)
            val label = channelName(device, channel)
            val named = channel in device.channelNames
            val state = stringResource(if (shown) R.string.state_on_title else R.string.state_off_title)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 54.dp)
                    .tvFocusRing(shape)
                    .clip(shape)
                    .background(raisedOnTile())
                    .clickable(enabled = enabled, role = Role.Switch) { if (!control.busy) control.toggle(!shown) }
                    .semantics(mergeDescendants = true) { contentDescription = "$label, $state" }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(30.dp).background(if (shown && enabled) scheme.primary else tileColor(), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (control.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else Text(
                        "${channel + 1}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (shown && enabled) scheme.onPrimary else scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    if (named) Text(label, style = MaterialTheme.typography.titleSmall, color = if (enabled) scheme.onSurface else scheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        state,
                        style = if (named) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleSmall,
                        color = if (!enabled) scheme.outline else if (named) scheme.onSurfaceVariant else scheme.onSurface,
                    )
                }
                device.channelPower[channel]?.takeIf { enabled }?.let { w ->
                    Text(formatWatts(if (shown) w else 0.0), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
