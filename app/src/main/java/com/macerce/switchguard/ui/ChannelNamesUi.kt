package com.macerce.switchguard.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import com.macerce.switchguard.data.Store
import kotlinx.coroutines.launch

/** Kanalın ekrandaki adı: kullanıcının verdiği ad, yoksa "Kanal n". */
@Composable
fun channelName(device: DeviceSnapshot, channel: Int): String =
    device.channelNames[channel] ?: stringResource(R.string.channel_n, channel + 1)

/** Çok kanallı eWeLink cihazında "Kanal adları" satırı ve düzenleme penceresi (ör. Havuz motoru 1 … Havuz ışığı). */
@Composable
fun ChannelNamesRow(device: DeviceSnapshot) {
    if (device.switches.size < 2 || device.cloud == Cloud.DEMO) return
    var open by remember { mutableStateOf(false) }
    val summary = device.channelNames.values.joinToString(" · ").ifEmpty { stringResource(R.string.channel_names_desc) }
    InfoRow(Icons.Rounded.Edit, stringResource(R.string.channel_names), summary, Modifier.clickable { open = true })
    if (open) ChannelNamesDialog(device) { open = false }
}

@Composable
private fun ChannelNamesDialog(device: DeviceSnapshot, close: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val names = remember { mutableStateMapOf<Int, String>().apply { device.switches.keys.forEach { put(it, device.channelNames[it].orEmpty()) } } }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text(stringResource(R.string.channel_names)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.channel_names_hint), style = MaterialTheme.typography.bodySmall)
                device.switches.keys.sorted().forEach { ch ->
                    OutlinedTextField(
                        value = names[ch].orEmpty(),
                        onValueChange = { names[ch] = it.take(MAX_NAME) },
                        label = { Text(stringResource(R.string.channel_n, ch + 1)) },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().tvFocusRing(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    Actions.setChannelNames(context, device, names.toMap())
                        .onSuccess {
                            Toast.makeText(context, R.string.channel_names_saved, Toast.LENGTH_SHORT).show()
                            close()
                        }
                        .onFailure {
                            busy = false
                            Toast.makeText(context, resources.getString(R.string.control_failed, it.message ?: ""), Toast.LENGTH_LONG).show()
                        }
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(modifier = Modifier.tvFocusRing(), enabled = !busy, onClick = close) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** "Kanalları ayrı kart olarak göster": her kanal ana ekranda kendi kartı, kendi güç düğmesiyle. */
@Composable
fun SplitChannelsRow(device: DeviceSnapshot) {
    if (device.switches.size < 2) return
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    var on by remember(device.id) { mutableStateOf(device.id in store.deviceLayout.split) }
    InfoRow(
        Icons.Rounded.GridView, stringResource(R.string.split_channels), stringResource(R.string.split_channels_desc),
        Modifier.clickable { store.deviceLayout = store.deviceLayout.toggleSplit(device.id); on = !on },
    ) {
        Switch(checked = on, onCheckedChange = { store.deviceLayout = store.deviceLayout.toggleSplit(device.id); on = it }, modifier = Modifier.tvFocusRing())
    }
}

/**
 * Ana birim / alt cihaz bağı: SPM-Main'de bağlı röle sayısı, SPM-4Relay'de bağlı olduğu ana birim.
 * Ana birim çevrimdışıysa alt röleler de komut almaz; bu satır nedenini gösterir.
 */
@Composable
fun HubLinkRow(device: DeviceSnapshot) {
    val context = LocalContext.current
    val all = remember(device.id, device.online) { Store.get(context).snapshots }
    if (device.isHub) {
        val subs = all.filter { it.parentId == device.id }
        val desc = subs.joinToString(" · ") { it.name }.ifEmpty { stringResource(R.string.hub_no_subs) }
        InfoRow(Icons.Rounded.Router, stringResource(R.string.hub_subs, subs.size), desc)
    } else {
        val parent = device.parentId?.let { id -> all.firstOrNull { it.id == id } } ?: return
        val state = stringResource(if (parent.online) R.string.label_online_title else R.string.label_offline_title)
        InfoRow(Icons.Rounded.Router, stringResource(R.string.hub_parent), "${parent.name} · $state")
    }
}

private const val MAX_NAME = 32
