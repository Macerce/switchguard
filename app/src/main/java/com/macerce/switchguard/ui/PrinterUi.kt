package com.macerce.switchguard.ui

import android.text.format.DateFormat
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macerce.switchguard.R
import com.macerce.switchguard.api.LocalLan
import com.macerce.switchguard.api.PrinterLan
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.core.PrintState
import com.macerce.switchguard.core.PrintTracker
import com.macerce.switchguard.core.PrinterCommand
import com.macerce.switchguard.core.PrinterControl
import com.macerce.switchguard.core.PrinterFan
import com.macerce.switchguard.core.PrinterInfo
import com.macerce.switchguard.core.SensorKind
import com.macerce.switchguard.data.PrintLog
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.MonitorService
import com.macerce.switchguard.ui.theme.StatusColors
import com.macerce.switchguard.ui.theme.raisedOnTile
import com.macerce.switchguard.ui.theme.tileColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import com.macerce.switchguard.ui.theme.FuturisticStatPod
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.TabularStyle
import com.macerce.switchguard.ui.theme.TelemetryBeacon
import com.macerce.switchguard.ui.theme.nextGlass

fun PrintState.label(): Int = when (this) {
    PrintState.IDLE -> R.string.print_state_idle
    PrintState.PREPARING -> R.string.print_state_preparing
    PrintState.PRINTING -> R.string.print_state_printing
    PrintState.PAUSED -> R.string.print_state_paused
    PrintState.FINISHED -> R.string.print_state_finished
    PrintState.FAILED -> R.string.print_state_failed
    PrintState.CANCELLED -> R.string.print_state_cancelled
}

private fun PrinterFan.label(): Int = when (this) {
    PrinterFan.PART -> R.string.print_fan_part
    PrinterFan.AUX -> R.string.print_fan_aux
    PrinterFan.CHAMBER -> R.string.print_fan_chamber
    PrinterFan.HOTEND -> R.string.print_fan_hotend
}

/** Kart durum satırı: "Yazdırıyor · %45 · 1h 20m" / "Boşta · 24 °C". */
@Composable
fun printerSummary(device: DeviceSnapshot): String {
    val p = device.printer
    val res = LocalResources.current
    if (p == null) {
        val printing = device.sensorActive(SensorKind.PRINTING) == true
        return res.getString(if (printing) R.string.print_state_printing else R.string.print_state_idle)
    }
    return buildList {
        add(res.getString(p.state.label()))
        if (p.state.active) {
            p.progress?.let { add("${it.toInt()} %") }
            p.remainingSec?.let { add(formatMinutesShort(it / 60)) }
        } else p.nozzle?.let { add(formatNumber(PrinterInfo.round1(it)) + " °C") }
    }.joinToString(" · ")
}

/**
 * Yazıcının detay paneli (cihaz sayfasının üstü): durum, ilerleme, süreler, sıcaklıklar, fanlar, hız, ışık ve
 * yazıcının izin verdiği kontroller (duraklat / sürdür / durdur, sıcaklık ve hız ayarı).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrinterPanel(device: DeviceSnapshot, local: LocalDevice) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val p = device.printer
    var busy by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    var tempDialog by remember { mutableStateOf<PrinterControl?>(null) }
    var speedDialog by remember { mutableStateOf(false) }

    fun run(cmd: PrinterCommand) {
        if (busy) return
        busy = true
        scope.launch {
            val ok = withContext(Dispatchers.IO) { LocalLan.tryPrinter(local, cmd) }
            busy = false
            if (!ok) Toast.makeText(context, resources.getString(R.string.print_cmd_failed), Toast.LENGTH_LONG).show()
        }
    }
    fun allowed(c: PrinterControl) = p != null && c in p.controls && device.online

    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val printing = p != null && p.state.active
    val stateAccent = when {
        p == null -> next.glowAlarm
        p.state == PrintState.FAILED -> next.glowAlarm
        p.state == PrintState.PAUSED -> next.glowAmber
        printing -> MaterialTheme.colorScheme.primary
        else -> null
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(26.dp),
        accent = stateAccent,
        fill = next.glassElevated,
    ) {
    Column(
        Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TelemetryBeacon(color = stateAccent ?: MaterialTheme.colorScheme.outline, active = printing, size = 12.dp)
            Spacer(Modifier.width(10.dp))
            DeviceGlyph(device, false, size = 40)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (p == null) stringResource(R.string.label_offline_title) else stringResource(p.state.label()),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = when {
                        p == null -> StatusColors.offline
                        p.state == PrintState.FAILED -> StatusColors.offline
                        p.state == PrintState.PAUSED -> StatusColors.warning
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
                Text(
                    "${brandName(local.brand)}" + (p?.file?.takeIf { p.state.active || p.state == PrintState.FINISHED }?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (p?.remote == true) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Cloud, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.print_remote), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp))
            }
        }

        if (p == null) {
            Text(stringResource(R.string.print_offline_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            p.error?.let {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = StatusColors.warning, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.print_error, it), style = MaterialTheme.typography.bodySmall, color = StatusColors.warning, modifier = Modifier.padding(start = 6.dp))
                }
            }
            if (p.state.active || p.state == PrintState.FINISHED) {
                val pct = (p.progress ?: 0.0).coerceIn(0.0, 100.0)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${pct.toInt()} %", style = MaterialTheme.typography.displaySmall.merge(TabularStyle), fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.weight(1f))
                    if (p.layer != null && p.totalLayers != null) Text(
                        stringResource(R.string.print_layer, p.layer, p.totalLayers), style = MaterialTheme.typography.bodyMedium.merge(TabularStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                // İlerleme HUD'u: gömülü cam kanal + camgöbeği → zümrüt ışıklı dolgu.
                val trackColor = if (dark) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceContainerHigh
                val barShape = RoundedCornerShape(5.dp)
                Box(
                    Modifier.fillMaxWidth().height(10.dp).clip(barShape).background(trackColor, barShape)
                        .border(1.dp, next.glassBorderBottom, barShape),
                ) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth((pct / 100).toFloat().coerceIn(0f, 1f)).clip(barShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(next.glowPrimary, if (dark) Color(0xFF19C37D) else Color(0xFF0E9E68)),
                                ),
                                barShape,
                            ),
                    )
                }
                Row(Modifier.fillMaxWidth()) {
                    Stat(stringResource(R.string.print_elapsed), p.elapsedSec?.let { PrintLog.formatDuration(context, it) } ?: "—", Modifier.weight(1f))
                    Stat(stringResource(R.string.print_remaining), p.remainingSec?.let { PrintLog.formatDuration(context, it) } ?: "—", Modifier.weight(1f))
                    Stat(
                        stringResource(R.string.print_eta),
                        p.remainingSec?.takeIf { p.state.active }?.let { DateFormat.getTimeFormat(context).format(java.util.Date(System.currentTimeMillis() + it * 1000)) } ?: "—",
                        Modifier.weight(1f),
                    )
                }
            }

            // Sıcaklıklar: dokununca hedef ayarlanır (yazıcı izin veriyorsa).
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TempTile(stringResource(R.string.sensor_nozzle), p.nozzle, p.nozzleTarget, Modifier.weight(1f), allowed(PrinterControl.NOZZLE_TEMP)) { tempDialog = PrinterControl.NOZZLE_TEMP }
                TempTile(stringResource(R.string.sensor_bed), p.bed, p.bedTarget, Modifier.weight(1f), allowed(PrinterControl.BED_TEMP)) { tempDialog = PrinterControl.BED_TEMP }
                if (p.chamber != null) TempTile(stringResource(R.string.sensor_chamber), p.chamber, p.chamberTarget, Modifier.weight(1f), false) {}
            }

            if (p.fans.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                p.fans.forEach { (f, v) ->
                    Text(stringResource(f.label()) + " $v %", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Hız ve ışık.
            if (p.speedLevel != null || p.speedPct != null || p.light != null) Row(verticalAlignment = Alignment.CenterVertically) {
                if (p.speedLevel != null || p.speedPct != null) {
                    val speedText = p.speedLevel?.let { stringResource(speedLevelLabel(it)) } ?: "${p.speedPct} %"
                    Row(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = allowed(PrinterControl.SPEED) && p.state.active) { speedDialog = true }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Speed, null, tint = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.print_speed, speedText), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp))
                    }
                } else Spacer(Modifier.weight(1f))
                if (p.light != null && PrinterControl.LIGHT in p.controls) {
                    Icon(Icons.Rounded.Lightbulb, null, tint = if (p.light) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Switch(checked = p.light, enabled = device.online && !busy, onCheckedChange = { run(PrinterCommand(PrinterControl.LIGHT, if (it) 1 else 0)) })
                }
            }

            // Baskı kontrolleri.
            if (p.state.active) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (p.state == PrintState.PAUSED) {
                    if (allowed(PrinterControl.RESUME)) PillButton(
                        text = stringResource(R.string.print_resume), onClick = { run(PrinterCommand(PrinterControl.RESUME)) },
                        icon = Icons.Rounded.PlayArrow, enabled = !busy, modifier = Modifier.weight(1f),
                    )
                } else if (allowed(PrinterControl.PAUSE)) PillButton(
                    text = stringResource(R.string.print_pause), onClick = { run(PrinterCommand(PrinterControl.PAUSE)) },
                    style = PillStyle.TONAL, icon = Icons.Rounded.Pause, enabled = !busy, modifier = Modifier.weight(1f),
                )
                if (allowed(PrinterControl.STOP)) OutlinedButton(
                    onClick = { confirmStop = true }, enabled = !busy, modifier = Modifier.weight(1f).heightIn(min = 54.dp).tvFocusRing(),
                    shape = androidx.compose.foundation.shape.CircleShape,
                    border = androidx.compose.foundation.BorderStroke(1.25.dp, StatusColors.offline.copy(alpha = 0.7f)),
                ) {
                    Icon(Icons.Rounded.Stop, null, tint = StatusColors.offline); Text(stringResource(R.string.print_stop), Modifier.padding(start = 6.dp), color = StatusColors.offline)
                }
            }
        }
        RemoteAddressRow(local)
    }
    }

    if (confirmStop) AlertDialog(
        onDismissRequest = { confirmStop = false },
        icon = { Icon(Icons.Rounded.Stop, null, tint = StatusColors.offline) },
        title = { Text(stringResource(R.string.print_stop_title)) },
        text = { Text(stringResource(R.string.print_stop_body, p?.file ?: device.name)) },
        dismissButton = { TextButton(onClick = { confirmStop = false }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            TextButton(onClick = { confirmStop = false; run(PrinterCommand(PrinterControl.STOP)) }, modifier = Modifier.tvFocusRing()) {
                Text(stringResource(R.string.print_stop), color = StatusColors.offline)
            }
        },
    )
    tempDialog?.let { control ->
        val current = if (control == PrinterControl.NOZZLE_TEMP) p?.nozzleTarget else p?.bedTarget
        TempDialog(control, current, onDismiss = { tempDialog = null }) { v -> tempDialog = null; run(PrinterCommand(control, v)) }
    }
    if (speedDialog && p != null) SpeedDialog(p, onDismiss = { speedDialog = false }) { v -> speedDialog = false; run(PrinterCommand(PrinterControl.SPEED, v)) }
}

private fun speedLevelLabel(level: Int): Int = when (level) {
    1 -> R.string.print_speed_silent
    3 -> R.string.print_speed_sport
    4 -> R.string.print_speed_ludicrous
    else -> R.string.print_speed_standard
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    FuturisticStatPod(value = value, label = label, modifier = modifier)
}

@Composable
private fun TempTile(label: String, value: Double?, target: Double?, modifier: Modifier, editable: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.tvFocusRing(shape)
            .nextGlass(shape = shape, fill = raisedOnTile(), accentBorder = if (editable) MaterialTheme.colorScheme.primary else null)
            .clickable(enabled = editable, onClick = onClick).padding(10.dp),
    ) {
        Text(
            value?.let { formatNumber(PrinterInfo.round1(it)) + " °C" } ?: "—",
            style = MaterialTheme.typography.titleMedium.merge(TabularStyle), fontWeight = FontWeight.Bold, maxLines = 1,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            label + (target?.takeIf { it > 0 }?.let { " → " + formatNumber(PrinterInfo.round1(it)) + "°" } ?: ""),
            style = MaterialTheme.typography.labelSmall, color = if (editable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TempDialog(control: PrinterControl, current: Double?, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    val nozzle = control == PrinterControl.NOZZLE_TEMP
    val max = if (nozzle) 300 else 110
    var text by remember { mutableStateOf(current?.takeIf { it > 0 }?.toInt()?.toString().orEmpty()) }
    val v = text.toIntOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (nozzle) R.string.print_set_nozzle else R.string.print_set_bed)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (if (nozzle) listOf(200, 220, 250) else listOf(55, 60, 70, 90)).forEach { t ->
                        ChoicePill(text = "$t °C", selected = v == t, onClick = { text = t.toString() })
                    }
                }
                OutlinedTextField(
                    value = text, onValueChange = { s -> text = s.filter { it.isDigit() }.take(3) }, singleLine = true,
                    label = { Text("°C (0–$max)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.print_temp_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        dismissButton = {
            TextButton(onClick = { onSet(0) }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.print_heat_off)) }
        },
        confirmButton = {
            TextButton(enabled = v != null && v in 0..max, onClick = { onSet(v ?: 0) }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_save)) }
        },
    )
}

@Composable
private fun SpeedDialog(p: PrinterInfo, onDismiss: () -> Unit, onSet: (Int) -> Unit) {
    // Bambu: 4 hız kipi; diğerleri yüzde (M220).
    val options: List<Pair<Int, String>> = if (p.speedLevel != null) (1..4).map { it to stringResource(speedLevelLabel(it)) }
    else listOf(50, 75, 100, 125, 150).map { it to "$it %" }
    val selected = p.speedLevel ?: p.speedPct
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Speed, null) },
        title = { Text(stringResource(R.string.print_speed_title)) },
        text = {
            Column {
                options.forEach { (v, label) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).tvFocusRing(RoundedCornerShape(10.dp)).clickable { onSet(v) }.padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, Modifier.weight(1f), fontWeight = if (v == selected) FontWeight.Bold else FontWeight.Normal)
                        if (v == selected) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_close)) } },
    )
}

/**
 * Uzaktan erişim adresi (OctoPrint, Klipper, PrusaLink): yerel adres yanıt vermezse bu adres denenir. Bambu'da
 * bulut hesabı, Elegoo/Creality'de VPN (Tailscale) ile yerel IP kullanılır: satır yalnız HTTP markalarında görünür.
 */
@Composable
private fun RemoteAddressRow(local: LocalDevice) {
    if (local.brand !in setOf(LocalDevice.BRAND_OCTOPRINT, LocalDevice.BRAND_MOONRAKER, LocalDevice.BRAND_PRUSALINK)) return
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    var edit by remember { mutableStateOf(false) }
    val remote = PrinterLan.remoteOf(local)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).tvFocusRing(RoundedCornerShape(12.dp)).clickable { edit = true }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Language, null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(stringResource(R.string.print_remote_address), style = MaterialTheme.typography.bodyMedium)
            Text(remote ?: stringResource(R.string.print_remote_none), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (edit) {
        var text by remember { mutableStateOf(remote.orEmpty()) }
        val valid = text.isBlank() || Regex("^https?://[^\\s/]+.*").matches(text.trim())
        AlertDialog(
            onDismissRequest = { edit = false },
            icon = { Icon(Icons.Rounded.Language, null) },
            title = { Text(stringResource(R.string.print_remote_address)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.print_remote_body), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = text, onValueChange = { text = it.take(200) }, singleLine = true,
                        placeholder = { Text("https://printer.example.ts.net") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            dismissButton = { TextButton(onClick = { edit = false }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
            confirmButton = {
                TextButton(enabled = valid, modifier = Modifier.tvFocusRing(), onClick = {
                    store.localDevices = store.localDevices.map { if (it.id == local.id) PrinterLan.withRemote(it, text.trim().ifEmpty { null }) else it }
                    if (store.monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_RESTART)
                    edit = false
                }) { Text(stringResource(R.string.action_save)) }
            },
        )
    }
}

/** "Çalışma zamanları": toplam baskı süresi, iş sayısı, başarı ve son işler. */
@Composable
fun PrintHistorySection(deviceId: String) {
    val context = LocalContext.current
    val version by PrintLog.version.collectAsStateWithLifecycle()
    val jobs = remember(version, deviceId) { PrintLog.jobs(context, deviceId) }
    val active = remember(version, deviceId) { PrintLog.active(context, deviceId) }
    var confirmClear by remember { mutableStateOf(false) }
    val stats = remember(jobs) { PrintTracker.stats(jobs) }
    SectionTitle(stringResource(R.string.print_history_title))
    SectionCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Stat(stringResource(R.string.print_total_time), PrintLog.formatDuration(context, stats.totalSec), Modifier.weight(1f))
                Stat(stringResource(R.string.print_jobs), "${stats.finished}/${stats.jobs}", Modifier.weight(1f))
                Stat(stringResource(R.string.print_longest), if (stats.jobs > 0) PrintLog.formatDuration(context, stats.longestSec) else "—", Modifier.weight(1f))
            }
            active?.let { a ->
                Text(
                    stringResource(R.string.print_running_since, DateUtils.getRelativeTimeSpanString(a.start).toString()),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                )
            }
            if (jobs.isEmpty()) Text(stringResource(R.string.print_history_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            jobs.take(15).forEach { j ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val (icon, tint) = when (j.result) {
                        PrintState.FINISHED -> Icons.Rounded.CheckCircle to StatusColors.online
                        PrintState.CANCELLED -> Icons.Rounded.Cancel to MaterialTheme.colorScheme.onSurfaceVariant
                        else -> Icons.Rounded.ErrorOutline to StatusColors.offline
                    }
                    Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text(j.file ?: stringResource(j.result.label()), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            DateUtils.formatDateTime(context, j.start, DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(PrintLog.formatDuration(context, j.seconds), style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (jobs.isNotEmpty()) TextButton(onClick = { confirmClear = true }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.print_history_clear)) }
        }
    }
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        icon = { Icon(Icons.Rounded.Print, null) },
        title = { Text(stringResource(R.string.print_history_clear)) },
        text = { Text(stringResource(R.string.print_history_clear_body)) },
        dismissButton = { TextButton(onClick = { confirmClear = false }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = { TextButton(onClick = { PrintLog.clear(context, deviceId); confirmClear = false }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_delete)) } },
    )
}
