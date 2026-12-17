package com.macerce.switchguard.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Blinds
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fence
import androidx.compose.material.icons.rounded.Garage
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R
import com.macerce.switchguard.core.AccessDevice
import com.macerce.switchguard.core.AccessKind
import com.macerce.switchguard.core.AccessLogic
import com.macerce.switchguard.core.AccessState
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.RelayRef
import com.macerce.switchguard.core.SensorKind
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.AccessControl
import com.macerce.switchguard.ui.theme.StatusColors
import com.macerce.switchguard.ui.theme.tileColor
import java.util.UUID
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.macerce.switchguard.ui.theme.nextGlass
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.semantics.Role
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.GlassIconButton
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.NextSectionOverline
import com.macerce.switchguard.ui.theme.TelemetryBeacon
import com.macerce.switchguard.ui.theme.nextGlass

fun AccessKind.icon(): ImageVector = when (this) {
    AccessKind.DOOR_LOCK -> Icons.Rounded.Lock
    AccessKind.GARAGE_DOOR -> Icons.Rounded.Garage
    AccessKind.GATE -> Icons.Rounded.Fence
    AccessKind.SHUTTER -> Icons.Rounded.Blinds
}

fun AccessKind.label(): Int = when (this) {
    AccessKind.DOOR_LOCK -> R.string.acc_kind_lock
    AccessKind.GARAGE_DOOR -> R.string.acc_kind_garage
    AccessKind.GATE -> R.string.acc_kind_gate
    AccessKind.SHUTTER -> R.string.acc_kind_shutter
}

private fun AccessState.label(): Int = when (this) {
    AccessState.OPEN -> R.string.acc_state_open
    AccessState.CLOSED -> R.string.acc_state_closed
    AccessState.MOVING -> R.string.acc_state_moving
    AccessState.UNKNOWN -> R.string.acc_state_unknown
    AccessState.OFFLINE -> R.string.acc_state_offline
}

/** Plandaki simge ve durum. */
fun accessPinLook(a: AccessDevice, devices: Map<String, DeviceSnapshot>): PinLook {
    val st = AccessLogic.state(a, devices, AccessControl.isMoving(a.id))
    val state = when (st) {
        AccessState.OPEN -> if (a.kind == AccessKind.SHUTTER) PinState.ON else PinState.ALERT
        AccessState.MOVING -> PinState.ON
        AccessState.OFFLINE -> PinState.OFFLINE
        else -> PinState.OFF
    }
    return PinLook(if (a.kind == AccessKind.DOOR_LOCK && st == AccessState.OPEN) Icons.Rounded.LockOpen else a.kind.icon(), state)
}

/**
 * Kapı/panjur denetimi: kilitte "Kilidi aç", garaj/bahçe kapısında aç/kapat (tek düğmeli kumandada tek tetik),
 * panjurda yukarı/dur/aşağı ve konum kaydırıcısı. Onay isteyenlerde önce sorulur.
 */
@Composable
fun AccessControls(a: AccessDevice, devices: Map<String, DeviceSnapshot>) {
    val context = LocalContext.current
    val res = LocalResources.current
    val tick by AccessControl.changes.collectAsState()
    val state = remember(tick, devices) { AccessLogic.state(a, devices, AccessControl.isMoving(a.id)) }
    var ask by remember { mutableStateOf<Boolean?>(null) }
    val report: (Result<Unit>) -> Unit = { r ->
        r.onFailure { Toast.makeText(context, res.getString(R.string.control_failed, it.message ?: ""), Toast.LENGTH_LONG).show() }
    }
    fun go(open: Boolean) { AccessControl.trigger(context, a, open, report) }
    ask?.let { open ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(a.name) },
            text = { Text(stringResource(if (a.kind == AccessKind.DOOR_LOCK) R.string.acc_confirm_unlock else R.string.acc_confirm_move)) },
            confirmButton = { TextButton(onClick = { ask = null; go(open) }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.acc_yes)) } },
            dismissButton = { TextButton(onClick = { ask = null }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    fun request(open: Boolean) { if (a.confirm) ask = open else go(open) }
    val enabled = state != AccessState.OFFLINE
    val stateColor = when (state) {
        AccessState.OPEN -> if (a.kind == AccessKind.SHUTTER) MaterialTheme.colorScheme.primary else StatusColors.warning
        AccessState.MOVING -> MaterialTheme.colorScheme.primary
        AccessState.OFFLINE -> StatusColors.offline
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TelemetryBeacon(color = stateColor, active = state == AccessState.MOVING || (state == AccessState.OPEN && a.kind != AccessKind.SHUTTER), size = 9.dp)
            Spacer(Modifier.width(6.dp))
            Text(
                stringResource(state.label()) + if (a.kind == AccessKind.SHUTTER) " · %${AccessControl.position(context, a)}" else "",
                style = MaterialTheme.typography.bodySmall.merge(com.macerce.switchguard.ui.theme.TabularStyle),
                fontWeight = FontWeight.SemiBold,
                color = if (state == AccessState.OPEN || state == AccessState.OFFLINE || state == AccessState.MOVING) stateColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when (a.kind) {
            AccessKind.DOOR_LOCK -> AccessButton(
                stringResource(R.string.acc_unlock), { request(true) }, enabled && !AccessControl.isMoving(a.id),
                Modifier.fillMaxWidth(), Icons.Rounded.LockOpen,
            )
            AccessKind.GARAGE_DOOR, AccessKind.GATE -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (a.close == null) AccessButton(stringResource(R.string.acc_toggle), { request(true) }, enabled, Modifier.weight(1f))
                else {
                    AccessButton(stringResource(R.string.acc_open), { request(true) }, enabled, Modifier.weight(1f))
                    AccessButton(stringResource(R.string.acc_close), { request(false) }, enabled, Modifier.weight(1f))
                }
            }
            AccessKind.SHUTTER -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassIconButton(
                        onClick = { AccessControl.moveTo(context, a, 100, report) },
                        contentDescription = stringResource(R.string.acc_up),
                        icon = Icons.Rounded.KeyboardArrowUp,
                        enabled = enabled,
                    )
                    GlassIconButton(
                        onClick = { AccessControl.stop(context, a) },
                        contentDescription = stringResource(R.string.acc_stop),
                        icon = Icons.Rounded.Stop,
                        enabled = enabled,
                    )
                    GlassIconButton(
                        onClick = { AccessControl.moveTo(context, a, 0, report) },
                        contentDescription = stringResource(R.string.acc_down),
                        icon = Icons.Rounded.KeyboardArrowDown,
                        enabled = enabled,
                    )
                }
                var slider by remember(tick) { mutableFloatStateOf(AccessControl.position(context, a).toFloat()) }
                Slider(slider, { slider = it }, valueRange = 0f..100f, steps = 9, enabled = enabled,
                    onValueChangeFinished = { AccessControl.moveTo(context, a, slider.toInt(), report) }, modifier = Modifier.tvFocusRing())
            }
        }
    }
}

/** Kapı/panjur kartı (ana ekran ve alan sayfası şeridinde). */
@Composable
fun AccessCard(a: AccessDevice, devices: Map<String, DeviceSnapshot>, modifier: Modifier = Modifier, onEdit: () -> Unit) {
    GlassCard(modifier, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HueIcon(a.kind.icon(), Hue.TEAL, size = 32.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    a.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp).tvFocusRing()) {
                    Icon(Icons.Rounded.Edit, stringResource(R.string.acc_edit), Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.size(8.dp))
            AccessControls(a, devices)
        }
    }
}

/** Kapı/panjur kartlarının buzlu cam eylem hapı. */
@Composable
private fun AccessButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = CircleShape
    Row(
        modifier
            .tvFocusRing(shape)
            .heightIn(min = 42.dp)
            .nextGlass(shape = shape, fill = LocalNextColors.current.glassElevated, accentBorder = if (enabled) scheme.primary else null)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = if (enabled) scheme.primary else scheme.outline)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (enabled) scheme.onSurface else scheme.outline,
        )
    }
}

@Composable
fun AccessStrip(list: List<AccessDevice>, devices: List<DeviceSnapshot>, onEdit: (AccessDevice) -> Unit) {
    val byId = remember(devices) { devices.associateBy { it.id } }
    Column {
        NextSectionOverline(stringResource(R.string.acc_title), modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (a in list) AccessCard(a, byId, Modifier.width(240.dp)) { onEdit(a) }
        }
    }
}

/** Plandaki kapı/panjura dokununca açılan denetim penceresi. */
@Composable
fun AccessDialog(a: AccessDevice, devices: Map<String, DeviceSnapshot>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(a.kind.icon(), null) },
        title = { Text(a.name) },
        text = { AccessControls(a, devices) },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_close)) } },
    )
}

/** Türün kısa açıklaması: seçim kartında ne olduğunu anlatır. */
private fun AccessKind.description(): Int = when (this) {
    AccessKind.DOOR_LOCK -> R.string.acc_kind_lock_desc
    AccessKind.GARAGE_DOOR -> R.string.acc_kind_garage_desc
    AccessKind.GATE -> R.string.acc_kind_gate_desc
    AccessKind.SHUTTER -> R.string.acc_kind_shutter_desc
}

/** Numaralı adım başlığı ve altında ne yapılacağını anlatan kısa yazı. */
@Composable
private fun AccessStep(number: Int, title: Int, help: String? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(26.dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(number.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            }
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 10.dp))
        }
        if (help != null) Text(help, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

/** Seçim satırı: başlık, seçilen değer (yoksa "Seçin") ve açılır liste oku. */
@Composable
private fun PickRow(label: String, value: String?, placeholder: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier.fillMaxWidth().tvFocusRing(shape).nextGlass(shape = shape).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value ?: placeholder, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (value == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (value == null) FontWeight.Medium else FontWeight.Normal,
            )
        }
        Icon(Icons.Rounded.KeyboardArrowDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Röle seçici: kanallı cihazlarda her kanal ayrı satır. */
@Composable
private fun RelayPicker(label: String, value: RelayRef?, devices: List<DeviceSnapshot>, optional: Boolean, onPick: (RelayRef?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = value?.let { v -> devices.firstOrNull { it.id == v.deviceId }?.let { channelLabel(it, v.channel, true) } ?: v.deviceId }
    Box {
        PickRow(label, current, stringResource(if (optional) R.string.acc_none else R.string.acc_pick)) { open = true }
        DropdownMenu(open, { open = false }) {
            if (optional) DropdownMenuItem(text = { Text(stringResource(R.string.acc_none)) }, onClick = { open = false; onPick(null) })
            for (d in devices) for (ch in d.switches.keys.sorted()) {
                DropdownMenuItem(text = { Text(channelLabel(d, ch, true)) }, modifier = Modifier.tvFocusRing(), onClick = { open = false; onPick(RelayRef(d.id, ch)) })
            }
        }
    }
}

/**
 * Kilit/garaj/bahçe kapısı/panjur ekleme ve düzenleme: tam ekran, numaralı adımlarla (tür → ad → röle(ler) → süre →
 * isteğe bağlı güvenlik). Her adım ne yapılacağını söyler; kaydedilemiyorsa nedeni kaydet düğmesinin üstünde yazar.
 */
@Composable
fun AccessEditDialog(existing: AccessDevice?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val store = remember { Store.get(context) }
    val devices = remember { store.snapshots.filter { !DeviceGroup.isGroup(it.id) } }
    val relays = devices.filter { it.switches.isNotEmpty() }
    val sensors = devices.filter { SensorKind.DOOR in it.sensors }
    var kind by remember { mutableStateOf(existing?.kind ?: AccessKind.DOOR_LOCK) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var open by remember { mutableStateOf(existing?.open) }
    var close by remember { mutableStateOf(existing?.close) }
    var pulse by remember { mutableStateOf(existing?.pulseSec?.let { if (it % 1f == 0f) it.toInt().toString() else it.toString() } ?: "1") }
    var travel by remember { mutableStateOf((existing?.travelSec ?: 25).toString()) }
    var sensor by remember { mutableStateOf(existing?.sensor) }
    var confirm by remember { mutableStateOf(existing?.confirm ?: true) }
    var sensorMenu by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    if (delete && existing != null) AlertDialog(
        onDismissRequest = { delete = false }, title = { Text(stringResource(R.string.acc_delete)) }, text = { Text(existing.name) },
        confirmButton = { TextButton(onClick = { store.deleteAccess(existing.id); delete = false; onDismiss() }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_delete)) } },
        dismissButton = { TextButton(onClick = { delete = false }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
    val shutter = kind == AccessKind.SHUTTER
    // Kaydedilemiyorsa nedeni (düğme sessizce gri kalmasın).
    val problem: Int? = when {
        relays.isEmpty() -> R.string.acc_no_relays
        open == null -> R.string.acc_need_open
        shutter && close == null -> R.string.acc_need_close
        shutter && close == open -> R.string.acc_need_different
        else -> null
    }
    val save = {
        store.saveAccess(AccessDevice(
            id = existing?.id ?: UUID.randomUUID().toString(), name = name.trim().ifEmpty { res.getString(kind.label()) }, kind = kind,
            open = open, close = if (kind == AccessKind.DOOR_LOCK) null else close,
            pulseSec = pulse.toFloatOrNull()?.coerceIn(0f, 30f) ?: 1f, travelSec = travel.toIntOrNull()?.coerceIn(3, 300) ?: 25,
            sensor = if (shutter) null else sensor, confirm = confirm,
        ))
        onDismiss()
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().imePadding()) {
                AppTopBar(
                    stringResource(if (existing == null) R.string.acc_add else R.string.acc_edit),
                    small = true,
                    navigationIcon = {
                        IconButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.action_cancel))
                        }
                    },
                    actions = {
                        if (existing != null) IconButton(modifier = Modifier.tvFocusRing(), onClick = { delete = true }) {
                            Icon(Icons.Rounded.Delete, stringResource(R.string.acc_delete))
                        }
                    },
                )
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    if (relays.isEmpty()) Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.errorContainer) {
                        Text(stringResource(R.string.acc_no_relays), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    AccessStep(1, R.string.acc_step_kind) {
                        for (k in AccessKind.entries) {
                            val sel = kind == k
                            val shape = RoundedCornerShape(16.dp)
                            Row(
                                Modifier.fillMaxWidth().tvFocusRing(shape)
                                    .nextGlass(shape = shape, accentBorder = if (sel) MaterialTheme.colorScheme.primary else null)
                                    .clickable(role = Role.RadioButton) {
                                        kind = k
                                        if (existing == null) confirm = k != AccessKind.SHUTTER
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HueIcon(k.icon(), if (sel) Hue.TEAL else Hue.SLATE, size = 40.dp)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(stringResource(k.label()), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(stringResource(k.description()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                RadioButton(selected = sel, onClick = null)
                            }
                        }
                    }
                    AccessStep(2, R.string.acc_step_name) {
                        OutlinedTextField(
                            name, { name = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth().tvTextField(),
                            placeholder = { Text(stringResource(kind.label())) },
                            keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Sentences),
                        )
                    }
                    AccessStep(
                        3, R.string.acc_step_relays,
                        stringResource(
                            when (kind) {
                                AccessKind.DOOR_LOCK -> R.string.acc_relays_lock_help
                                AccessKind.SHUTTER -> R.string.acc_relays_shutter_help
                                else -> R.string.acc_relays_door_help
                            },
                        ),
                    ) {
                        RelayPicker(
                            stringResource(if (shutter) R.string.acc_relay_up else if (kind == AccessKind.DOOR_LOCK) R.string.acc_relay_lock else R.string.acc_relay_open),
                            open, relays, optional = false,
                        ) { open = it }
                        if (kind != AccessKind.DOOR_LOCK) {
                            RelayPicker(stringResource(if (shutter) R.string.acc_relay_down else R.string.acc_relay_close), close, relays, optional = !shutter) { close = it }
                        }
                    }
                    AccessStep(4, R.string.acc_step_timing, stringResource(if (shutter) R.string.acc_travel_hint else R.string.acc_pulse_hint)) {
                        if (!shutter) {
                            OutlinedTextField(pulse, { pulse = it.filter { c -> c.isDigit() || c == '.' }.take(4) }, label = { Text(stringResource(R.string.acc_pulse)) },
                                singleLine = true, modifier = Modifier.fillMaxWidth().tvTextField(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                        } else {
                            OutlinedTextField(travel, { travel = it.filter(Char::isDigit).take(3) }, label = { Text(stringResource(R.string.acc_travel)) },
                                singleLine = true, modifier = Modifier.fillMaxWidth().tvTextField(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        }
                    }
                    AccessStep(5, R.string.acc_step_extra) {
                        if (!shutter) {
                            Text(stringResource(R.string.acc_sensor_help), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Box {
                                PickRow(
                                    stringResource(R.string.acc_sensor),
                                    sensor?.let { s -> devices.firstOrNull { it.id == s }?.name },
                                    stringResource(if (sensors.isEmpty()) R.string.acc_no_sensors else R.string.acc_none),
                                ) { sensorMenu = true }
                                DropdownMenu(sensorMenu, { sensorMenu = false }) {
                                    DropdownMenuItem(text = { Text(stringResource(R.string.acc_none)) }, onClick = { sensorMenu = false; sensor = null })
                                    if (sensors.isEmpty()) DropdownMenuItem(text = { Text(stringResource(R.string.acc_no_sensors)) }, onClick = { sensorMenu = false }, enabled = false)
                                    for (s in sensors) DropdownMenuItem(text = { Text(s.name) }, modifier = Modifier.tvFocusRing(), onClick = { sensorMenu = false; sensor = s.id })
                                }
                            }
                        }
                        val shape = RoundedCornerShape(14.dp)
                        Row(
                            Modifier.fillMaxWidth().tvFocusRing(shape).nextGlass(shape = shape).clickable(role = Role.Switch) { confirm = !confirm }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.acc_confirm), style = MaterialTheme.typography.bodyLarge)
                                Text(stringResource(R.string.acc_confirm_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = confirm, onCheckedChange = null, modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
                // Alt çubuk: kaydedilemiyorsa nedeni, sonra geniş kaydet düğmesi.
                Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (problem != null) Text(stringResource(problem), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                    Button(onClick = save, enabled = problem == null, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).tvFocusRing()) {
                        Text(stringResource(R.string.action_save), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
