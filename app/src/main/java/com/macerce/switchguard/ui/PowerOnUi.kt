package com.macerce.switchguard.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(
                stringResource(R.string.power_on_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val multi = current.size > 1
            current.forEach { (channel, value) ->
                if (multi) {
                    Text(
                        channelName(device, channel),
                        Modifier.padding(top = 12.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                val options = listOf(PowerOn.ON, PowerOn.OFF, PowerOn.STAY)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = if (multi) 0.dp else 12.dp)) {
                    options.forEachIndexed { i, o ->
                        SegmentedButton(
                            selected = value == o,
                            onClick = { save(channel, o) },
                            enabled = !busy,
                            shape = SegmentedButtonDefaults.itemShape(i, options.size),
                        ) {
                            Text(stringResource(when (o) {
                                PowerOn.ON -> R.string.power_on_on
                                PowerOn.OFF -> R.string.power_on_off
                                PowerOn.STAY -> R.string.power_on_stay
                            }))
                        }
                    }
                }
            }
        }
    }
}
