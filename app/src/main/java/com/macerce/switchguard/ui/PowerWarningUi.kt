package com.macerce.switchguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R
import com.macerce.switchguard.core.DeviceCategory
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.PowerWarning
import com.macerce.switchguard.core.PowerWarningSpec
import java.util.UUID

private val BLINK_STEPS = listOf(5, 10, 15, 30, 60, 120, 300, 600)
private val HOLD_STEPS = listOf(0, 1, 2, 5, 10, 15, 30, 60)
private val REPEAT_STEPS = listOf(0, 5, 10, 20, 30, 60, 120)

/**
 * "Güç anormal → alarm + uyarı ışığı" kurulumu: tek ekranda cihaz, eşik, ışık ve yanıp sönme süreleri seçilir;
 * kaydedince bir döngü ve bir-iki kural oluşturulur ([PowerWarning]).
 */
@Composable
internal fun PowerWarningDialog(
    devices: List<DeviceSnapshot>,
    onDismiss: () -> Unit,
    onSave: (PowerWarning.Result) -> Unit,
) {
    val sources = remember(devices) { devices.filter { !DeviceCategory.isCategory(it.id) && it.hasEnergy } }
    val lights = remember(devices) { devices.filter { !DeviceCategory.isCategory(it.id) && !it.sensorOnly && it.switches.isNotEmpty() } }
    var source by rememberSaveable { mutableStateOf(sources.firstOrNull()?.id.orEmpty()) }
    var above by rememberSaveable { mutableStateOf(true) }
    var watts by rememberSaveable { mutableStateOf("") }
    var hold by rememberSaveable { mutableIntStateOf(1) }
    var light by rememberSaveable { mutableStateOf(lights.firstOrNull { it.id != source }?.id ?: lights.firstOrNull()?.id.orEmpty()) }
    var lightCh by rememberSaveable { mutableIntStateOf(0) }
    var onSec by rememberSaveable { mutableIntStateOf(5) }
    var offSec by rememberSaveable { mutableIntStateOf(5) }
    var repeat by rememberSaveable { mutableIntStateOf(30) }
    var alarm by rememberSaveable { mutableStateOf(true) }
    var stopNormal by rememberSaveable { mutableStateOf(true) }
    val src = sources.firstOrNull { it.id == source }
    val lgt = lights.firstOrNull { it.id == light }
    val w = watts.replace(',', '.').toDoubleOrNull() ?: 0.0
    val spec = PowerWarningSpec(source, above, w, hold, light, lightCh, onSec, offSec, repeat, alarm, stopNormal)
    val problem = when {
        src == null -> stringResource(R.string.pw_need_source)
        w <= 0 -> stringResource(R.string.pw_need_watts)
        lgt == null -> stringResource(R.string.pw_need_light)
        light == source -> stringResource(R.string.pw_same_device)
        !spec.valid -> stringResource(R.string.pw_need_stop)
        else -> null
    }
    val srcName = src?.name.orEmpty()
    val lightName = lgt?.let { channelLabel(it, lightCh, true) }.orEmpty()
    val cycleName = stringResource(R.string.pw_cycle_name, lightName, srcName)
    val ruleName = stringResource(if (above) R.string.pw_rule_above else R.string.pw_rule_below, srcName)
    val stopName = stringResource(R.string.pw_rule_stop, srcName)
    AdaptiveSheet(
        stringResource(R.string.tpl_power_warning),
        onDismiss,
        footer = {
            Column {
                problem?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    PillButton(
                        stringResource(R.string.action_save),
                        enabled = problem == null,
                        onClick = { onSave(PowerWarning.build(spec, UUID.randomUUID().toString().take(8), cycleName, ruleName, stopName)) },
                    )
                }
            }
        },
    ) {
        Text(stringResource(R.string.tpl_power_warning_desc), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (sources.isEmpty()) {
            Text(stringResource(R.string.pw_no_energy), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 12.dp))
            return@AdaptiveSheet
        }
        FieldLabel(stringResource(R.string.pw_source))
        DeviceChooser(sources, source) { source = it.id }
        FieldLabel(stringResource(R.string.pw_when))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoicePill(stringResource(R.string.pw_above), above, { above = true })
            ChoicePill(stringResource(R.string.pw_below), !above, { above = false })
        }
        Spacer(Modifier.padding(top = 8.dp))
        NumberField(watts, stringResource(R.string.automation_watts), "W") { watts = it }
        src?.power?.let { now ->
            Text(stringResource(R.string.pw_now_watts, com.macerce.switchguard.service.ChatRunner.watts(now)), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        Stepper(stringResource(R.string.pw_hold), hold, HOLD_STEPS, zeroLabel = stringResource(R.string.automation_now)) { hold = it }
        FieldLabel(stringResource(R.string.pw_light))
        DeviceChooser(lights, light) { light = it.id; lightCh = it.switches.keys.minOrNull() ?: 0 }
        if (lgt != null && lgt.isMultiChannel) {
            Spacer(Modifier.padding(top = 8.dp))
            ChannelChooser(lgt, lightCh) { lightCh = it }
        }
        Stepper(stringResource(R.string.pw_on_time), onSec, BLINK_STEPS, format = { secondsLabel(it) }, unit = StepUnit.SECONDS, min = 5) { onSec = it }
        Stepper(stringResource(R.string.pw_off_time), offSec, BLINK_STEPS, format = { secondsLabel(it) }, unit = StepUnit.SECONDS, min = 5) { offSec = it }
        Stepper(stringResource(R.string.pw_repeat), repeat, REPEAT_STEPS, zeroLabel = stringResource(R.string.pw_repeat_forever),
            unit = StepUnit.COUNT, max = 1000) { repeat = it }
        ToggleLine(stringResource(R.string.pw_alarm), alarm) { alarm = it }
        ToggleLine(stringResource(R.string.pw_stop_normal), stopNormal) { stopNormal = it }
        Text(stringResource(R.string.pw_after_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp))
    }
}
