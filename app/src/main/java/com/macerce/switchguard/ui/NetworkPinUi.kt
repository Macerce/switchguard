package com.macerce.switchguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macerce.switchguard.R
import com.macerce.switchguard.api.TuyaLocal
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.NetworkPin
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.MonitorService
import com.macerce.switchguard.ui.theme.StatusColors
import kotlinx.coroutines.delay

/**
 * Ağ adı ve sabit IP alanları (cihaz eklerken ve düzenlerken ortak). [current]: telefonun şu an bağlı olduğu Wi-Fi
 * (okunabiliyorsa "Şu anki ağı kullan" düğmesi).
 */
@Composable
internal fun NetworkFields(
    network: String, onNetwork: (String) -> Unit, ip: String, onIp: (String) -> Unit, showIp: Boolean, current: String?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            network, { onNetwork(it.take(32)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.net_pin_network_label)) },
            placeholder = { Text(stringResource(R.string.net_pin_network_any)) },
        )
        if (current != null && !current.equals(network.trim(), ignoreCase = true)) {
            TextButton(onClick = { onNetwork(current) }, modifier = Modifier.tvFocusRing()) {
                Text(stringResource(R.string.net_pin_use_current, current))
            }
        }
        if (showIp) {
            val bad = !NetworkPin.isValidHost(ip)
            OutlinedTextField(
                ip, { onIp(it.take(64).trim()) }, singleLine = true, modifier = Modifier.fillMaxWidth(), isError = bad,
                label = { Text(stringResource(R.string.net_pin_ip_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                supportingText = if (bad) { { Text(stringResource(R.string.net_pin_ip_invalid)) } } else null,
            )
        }
        Text(stringResource(R.string.net_pin_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Yerel ağdan bulunan cihazı eklerken: ad + aranacağı ağ + sabit IP. Kaydet: (ad, ağ ya da null, IP ya da null). */
@Composable
internal fun LanAddNameDialog(
    defaultName: String, defaultNetwork: String?, defaultIp: String?, showNetwork: Boolean, showIp: Boolean = true,
    onDismiss: () -> Unit, onSave: (name: String, network: String?, ip: String?) -> Unit,
) {
    val context = LocalContext.current
    val current = remember { currentSsid(context) }
    var name by remember { mutableStateOf(defaultName) }
    var network by remember { mutableStateOf(defaultNetwork.orEmpty()) }
    var ip by remember { mutableStateOf(defaultIp.orEmpty()) }
    // IP alanı görünmüyorsa (Home Assistant: adres http://…:8123 URL'si; Sonoff DIY) doğrulanmaz, yoksa Kaydet hep pasif kalır.
    val ipEditable = showNetwork && showIp
    val valid = name.isNotBlank() && (!ipEditable || NetworkPin.isValidHost(ip))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lan_add)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(60) }, label = { Text(stringResource(R.string.automation_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (showNetwork) NetworkFields(network, { network = it }, ip, { ip = it }, showIp = showIp, current = current)
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), enabled = valid, onClick = {
                onSave(name.trim(), NetworkPin.cleanNetwork(network), if (showIp) NetworkPin.cleanIp(ip) else defaultIp)
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Var olan cihazın ağını / sabit IP'sini düzenleme. */
@Composable
internal fun NetworkPinDialog(initial: NetworkPin, showIp: Boolean, onDismiss: () -> Unit, onSave: (NetworkPin) -> Unit) {
    val context = LocalContext.current
    val current = remember { currentSsid(context) }
    var network by remember { mutableStateOf(initial.network.orEmpty()) }
    var ip by remember { mutableStateOf(initial.ip.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.net_pin_edit)) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { NetworkFields(network, { network = it }, ip, { ip = it }, showIp, current) } },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), enabled = NetworkPin.isValidHost(ip), onClick = {
                onSave(NetworkPin(NetworkPin.cleanNetwork(network), if (showIp) NetworkPin.cleanIp(ip) else initial.ip))
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Detay kartlarındaki özet satırları: aranacağı ağ, sabit IP, başka ağdaysa uyarı. */
@Composable
internal fun NetworkPinSummary(pin: NetworkPin, current: String?) {
    Text(
        pin.network?.let { stringResource(R.string.net_pin_only, it) } ?: stringResource(R.string.net_pin_any),
        style = MaterialTheme.typography.bodyMedium,
    )
    pin.ip?.let { Text(stringResource(R.string.net_pin_ip, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    if (pin.network != null && current != null && !pin.allows(current)) {
        Text(stringResource(R.string.net_pin_paused, current), style = MaterialTheme.typography.bodySmall, color = StatusColors.warning)
    } else if (pin.network != null && current == null) {
        Text(stringResource(R.string.net_pin_ssid_unknown), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Enerji ölçen Tuya prizinin yerel ağ kartı: yerelden bağlı mı, hangi ağda aranacağı, sabit IP. Yerel ağ kontrolü
 * kapalıyken yalnız bilgi verir.
 */
@Composable
fun TuyaLocalCard(device: DeviceSnapshot) {
    if (device.cloud != Cloud.TUYA || !device.hasEnergy) return
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val lanOn = remember(version) { store.lanControl }
    val pin = remember(version) { store.devicePins[device.id] ?: NetworkPin() }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(device.id) { while (true) { delay(3000); tick++ } }
    val live = remember(tick) { TuyaLocal.isLive(device.id) }
    val seen = remember(tick) { TuyaLocal.announced(device.id)?.ip }
    val current = remember(tick) { currentSsid(context) }
    var editing by remember { mutableStateOf(false) }

    SectionTitle(stringResource(R.string.tuya_local_title))
    SectionCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HueIcon(if (live) Icons.Rounded.Router else Icons.Rounded.Cloud, if (live) Hue.TEAL else Hue.BLUE, size = 32.dp)
                Text(
                    when {
                        !lanOn -> stringResource(R.string.route_lan_disabled)
                        live -> stringResource(R.string.tuya_local_live, seen ?: pin.ip ?: "")
                        else -> stringResource(R.string.tuya_local_waiting)
                    },
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 12.dp).weight(1f),
                )
            }
            NetworkPinSummary(pin, current)
            TextButton(onClick = { editing = true }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.net_pin_edit)) }
        }
    }
    if (editing) NetworkPinDialog(pin, showIp = true, onDismiss = { editing = false }) { p ->
        editing = false
        store.devicePins = if (p.isEmpty) store.devicePins - device.id else store.devicePins + (device.id to p)
        if (store.monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_NETWORK_PINS)
    }
}
