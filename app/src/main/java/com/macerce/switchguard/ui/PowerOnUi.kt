package com.macerce.switchguard.ui

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.PowerOn
import kotlinx.coroutines.launch

/**
 * "Elektrik gelince": kesinti sonrası rölenin Açık / Kapalı / Son durumda başlaması. Cihazın kendi ayarıdır
 * (telefon kapalıyken de geçerli). Ayarı bildirmeyen ya da okunamayan cihazda bölüm hiç görünmez.
 */
@Composable
fun PowerOnSection(device: DeviceSnapshot) {
    if (device.cloud != Cloud.EWELINK && device.cloud != Cloud.TUYA) return
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var values by remember { mutableStateOf<Map<Int, PowerOn>?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(device.id) {
        Actions.loadPowerOn(context, device).onSuccess { values = it }
    }
    val current = values ?: return
    if (current.isEmpty()) return

    fun save(channel: Int, value: PowerOn) {
        if (current[channel] == value) return
        busy = true
        val before = current
        values = current + (channel to value)
        scope.launch {
            Actions.savePowerOn(context, device, channel, value)
                .onSuccess { fresh -> values = fresh ?: before }
                .onFailure {
                    values = before
                    Toast.makeText(context, resources.getString(R.string.control_failed, it.message ?: ""), Toast.LENGTH_LONG).show()
                }
            busy = false
        }
    }

    SectionTitle(stringResource(R.string.section_power_on))
    SectionCard {
        val options = listOf(PowerOn.ON, PowerOn.OFF, PowerOn.STAY)
        val labels = options.associateWith {
            stringResource(when (it) {
                PowerOn.ON -> R.string.power_on_on
                PowerOn.OFF -> R.string.power_on_off
                PowerOn.STAY -> R.string.power_on_stay
            })
        }
        val longest = labels.values.maxOf { it.length }
        val multi = current.size > 1
        current.entries.forEachIndexed { i, (channel, value) ->
            if (i > 0) RowDivider()
            CapsuleChoiceRow(
                Icons.Rounded.PowerSettingsNew,
                if (multi) channelName(device, channel) else stringResource(R.string.power_on_relay),
                longest,
            ) { m ->
                CapsulePicker(options, value, { save(channel, it) }, { labels.getValue(it) }, m, enabled = !busy)
            }
        }
        RowDivider(inset = 0.dp)
        Text(
            stringResource(R.string.power_on_desc),
            Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
