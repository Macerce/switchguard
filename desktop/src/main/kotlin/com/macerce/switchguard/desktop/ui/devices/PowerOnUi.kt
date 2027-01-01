package com.macerce.switchguard.desktop.ui.devices

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.PowerOn
import com.macerce.switchguard.desktop.ui.LocalStrings
import com.macerce.switchguard.desktop.ui.RowDivider
import com.macerce.switchguard.desktop.ui.SectionCard
import com.macerce.switchguard.desktop.ui.SectionTitle
import com.macerce.switchguard.desktop.ui.str
import com.macerce.switchguard.ui.channelName
import kotlinx.coroutines.launch

/**
 * "Elektrik gelince" (telefon 2.79): kesinti sonrası rölenin Açık / Kapalı / Son durumda başlaması. Cihazın kendi
 * ayarıdır. Satırlar uyarı kurallarıyla aynı düzende (simge + başlık, altında üçlü seçim). Ayarı bildirmeyen ya da
 * okunamayan cihazda bölüm görünmez.
 */
@Composable
fun PowerOnSection(device: DeviceSnapshot, actions: DeviceActions) {
    if (device.cloud != Cloud.EWELINK && device.cloud != Cloud.TUYA) return
    val strings = LocalStrings.current
    val ui = LocalDeviceUi.current
    val scope = rememberCoroutineScope()
    var values by remember(device.id) { mutableStateOf<Map<Int, PowerOn>?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(device.id) {
        actions.loadPowerOn(device).onSuccess { values = it }
    }
    val current = values ?: return
    if (current.isEmpty()) return

    fun save(channel: Int, value: PowerOn) {
        if (current[channel] == value) return
        busy = true
        val before = current
        values = current + (channel to value)
        scope.launch {
            actions.savePowerOn(device, channel, value)
                .onSuccess { fresh -> values = fresh ?: before }
                .onFailure {
                    values = before
                    ui.message(strings.format("control_failed", it.message ?: it.javaClass.simpleName))
                }
            busy = false
        }
    }

    val options = listOf(PowerOn.ON, PowerOn.OFF, PowerOn.STAY)
    val multi = current.size > 1
    SectionTitle(str("section_power_on"))
    SectionCard {
        current.entries.forEachIndexed { i, (channel, value) ->
            if (i > 0) RowDivider()
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PowerSettingsNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (multi) channelName(device, channel) else str("power_on_relay"),
                        style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    options.forEachIndexed { j, o ->
                        SegmentedButton(
                            selected = value == o,
                            onClick = { save(channel, o) },
                            enabled = !busy,
                            shape = SegmentedButtonDefaults.itemShape(j, options.size, baseShape = RoundedCornerShape(20.dp)),
                            modifier = Modifier.testTag("power-on-$channel-${o.name}"),
                        ) {
                            Text(str(o.titleKey()), fontWeight = if (value == o) FontWeight.SemiBold else null)
                        }
                    }
                }
            }
        }
    }
    Text(
        str("power_on_desc"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

private fun PowerOn.titleKey() = when (this) {
    PowerOn.ON -> "power_on_on"
    PowerOn.OFF -> "power_on_off"
    PowerOn.STAY -> "power_on_stay"
}
