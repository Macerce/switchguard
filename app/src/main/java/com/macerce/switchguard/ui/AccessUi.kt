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

/** Röle seçici: kanallı cihazlarda her kanal ayrı satır. */
@Composable
private fun RelayPicker(label: String, value: RelayRef?, devices: List<DeviceSnapshot>, optional: Boolean, onPick: (RelayRef?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = value?.let { v -> devices.firstOrNull { it.id == v.deviceId }?.let { channelLabel(it, v.channel, true) } ?: v.deviceId }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().tvFocusRing()) {
            Text("$label: " + (current ?: "—"), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        DropdownMenu(open, { open = false }) {
            if (optional) DropdownMenuItem(text = { Text("—") }, onClick = { open = false; onPick(null) })
            for (d in devices) for (ch in d.switches.keys.sorted()) {
                DropdownMenuItem(text = { Text(channelLabel(d, ch, true)) }, modifier = Modifier.tvFocusRing(), onClick = { open = false; onPick(RelayRef(d.id, ch)) })
            }
        }
    }
}

/** Kilit/garaj/bahçe kapısı/panjur ekleme ve düzenleme: hangi röle(ler), darbe süresi, yol süresi, kapı sensörü. */
@OptIn(ExperimentalLayoutApi::class)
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
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.acc_add else R.string.acc_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (k in AccessKind.entries) ChoicePill(
                        text = stringResource(k.label()),
                        selected = kind == k,
                        onClick = {
                            kind = k
                            if (existing == null) confirm = k != AccessKind.SHUTTER
                        },
                        icon = k.icon(),
                    )
                }
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.helper_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(kind.label())) })
                if (relays.isEmpty()) Text(stringResource(R.string.acc_no_relays), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                RelayPicker(stringResource(if (shutter) R.string.acc_relay_up else if (kind == AccessKind.DOOR_LOCK) R.string.acc_relay_lock else R.string.acc_relay_open),
                    open, relays, optional = false) { open = it }
                if (kind != AccessKind.DOOR_LOCK) RelayPicker(stringResource(if (shutter) R.string.acc_relay_down else R.string.acc_relay_close), close, relays, optional = !shutter) { close = it }
                if (!shutter) {
                    OutlinedTextField(pulse, { pulse = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text(stringResource(R.string.acc_pulse)) },
                        supportingText = { Text(stringResource(R.string.acc_pulse_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                } else {
                    OutlinedTextField(travel, { travel = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.acc_travel)) },
                        supportingText = { Text(stringResource(R.string.acc_travel_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                if (!shutter) Box {
                    OutlinedButton(onClick = { sensorMenu = true }, modifier = Modifier.fillMaxWidth().tvFocusRing()) {
                        Text(stringResource(R.string.acc_sensor) + ": " + (sensor?.let { s -> devices.firstOrNull { it.id == s }?.name } ?: "—"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(sensorMenu, { sensorMenu = false }) {
                        DropdownMenuItem(text = { Text("—") }, onClick = { sensorMenu = false; sensor = null })
                        if (sensors.isEmpty()) DropdownMenuItem(text = { Text(stringResource(R.string.acc_no_sensors)) }, onClick = { sensorMenu = false }, enabled = false)
                        for (s in sensors) DropdownMenuItem(text = { Text(s.name) }, modifier = Modifier.tvFocusRing(), onClick = { sensorMenu = false; sensor = s.id })
                    }
                }
                Row(Modifier.fillMaxWidth().clickable { confirm = !confirm }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(confirm, { confirm = it }, Modifier.tvFocusRing())
                    Text(stringResource(R.string.acc_confirm), style = MaterialTheme.typography.bodyMedium)
                }
                if (existing != null) TextButton(onClick = { delete = true }, modifier = Modifier.tvFocusRing()) {
                    Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.acc_delete))
                }
            }
        },
        confirmButton = {
            val valid = open != null && (!shutter || (close != null && close != open))
            TextButton(enabled = valid, modifier = Modifier.tvFocusRing(), onClick = {
                store.saveAccess(AccessDevice(
                    id = existing?.id ?: UUID.randomUUID().toString(), name = name.trim().ifEmpty { res.getString(kind.label()) }, kind = kind,
                    open = open, close = if (kind == AccessKind.DOOR_LOCK) null else close,
                    pulseSec = pulse.toFloatOrNull()?.coerceIn(0f, 30f) ?: 1f, travelSec = travel.toIntOrNull()?.coerceIn(3, 300) ?: 25,
                    sensor = if (shutter) null else sensor, confirm = confirm,
                ))
                onDismiss()
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
}
