package com.macerce.switchguard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.macerce.switchguard.R
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.Reach
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.theme.tileColor

fun Reach.icon(): ImageVector = when (this) {
    Reach.LOCAL -> Icons.Rounded.Home
    Reach.CLOUD -> Icons.Rounded.Cloud
    Reach.BOTH -> Icons.Rounded.SyncAlt
}

fun Reach.title(): Int = when (this) {
    Reach.LOCAL -> R.string.reach_local
    Reach.CLOUD -> R.string.reach_cloud
    Reach.BOTH -> R.string.reach_both
}

fun Reach.explain(): Int = when (this) {
    Reach.LOCAL -> R.string.reach_local_explain
    Reach.CLOUD -> R.string.reach_cloud_explain
    Reach.BOTH -> R.string.reach_both_explain
}

fun Reach.hue(): Hue = when (this) {
    Reach.LOCAL -> Hue.TEAL
    Reach.CLOUD -> Hue.BLUE
    Reach.BOTH -> Hue.INDIGO
}

/** Evde / dışarıda / internet kesilince: tik ya da çarpı. */
@Composable
private fun ReachLine(label: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(
            if (ok) Icons.Rounded.Check else Icons.Rounded.Close, null, Modifier.size(18.dp),
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ReachSummary(reach: Reach) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ReachLine(stringResource(R.string.reach_at_home), reach.atHome)
        ReachLine(stringResource(R.string.reach_away), reach.away)
        ReachLine(stringResource(R.string.reach_no_internet), reach.offlineAtHome)
    }
}

/** Cihaz sayfası: "Nereden çalışır" kartı; dokununca rehber. */
@Composable
fun ReachCard(device: DeviceSnapshot) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val reach = store.reachOf(device) ?: return
    var guide by remember { mutableStateOf(false) }
    SectionTitle(stringResource(R.string.reach_section))
    SectionCard {
        Column(Modifier.clickable { guide = true }.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HueIcon(reach.icon(), reach.hue(), size = 32.dp)
                Text(
                    stringResource(reach.title()), style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 12.dp).weight(1f),
                )
                Icon(Icons.Rounded.Info, stringResource(R.string.reach_guide), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ReachSummary(reach)
            Text(stringResource(reach.explain()), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (guide) ReachGuideDialog { guide = false }
}

/**
 * Cihazlar ekranı: yalnız ev ağında çalışan cihazların hepsi görünmüyorsa (telefon büyük olasılıkla evde değil)
 * kırmızı "çevrimdışı" kartlarının nedenini söyler.
 */
@Composable
fun LocalAwayNote(devices: List<DeviceSnapshot>) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val locals = devices.filter { store.reachOf(it) == Reach.LOCAL }
    if (locals.isEmpty() || locals.any { it.online }) return
    var guide by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(shape).background(tileColor()).clickable { guide = true }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HueIcon(Icons.Rounded.Home, Hue.TEAL, size = 32.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.reach_away_title, locals.size), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.reach_away_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (guide) ReachGuideDialog { guide = false }
}

/** Kural düzenleyici: kuraldaki yalnız-yerel cihazlar varsa "telefon evdeyken çalışır" notu. */
@Composable
fun RuleReachNote(deviceIds: Collection<String>) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val names = store.snapshots.filter { it.id in deviceIds && store.reachOf(it) == Reach.LOCAL }.map { it.name }
    if (names.isEmpty()) return
    var guide by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp).clickable { guide = true },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.Home, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            stringResource(R.string.reach_rule_note, names.distinct().joinToString(", ")),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (guide) ReachGuideDialog { guide = false }
}

/** "Neyi nereden kullanırım?" rehberi: marka marka evde/dışarıda, kuralların nerede çalıştığı, dışarıdan erişim yolları. */
@Composable
fun ReachGuideDialog(close: () -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                AppTopBar(stringResource(R.string.reach_guide), navigationIcon = { BackButton(close) }, small = true)
                Column(
                    Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.reach_guide_intro), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    for ((reach, brands) in listOf(
                        Reach.LOCAL to R.string.reach_brands_local,
                        Reach.CLOUD to R.string.reach_brands_cloud,
                        Reach.BOTH to R.string.reach_brands_both,
                    )) GuideTile(reach.icon(), reach.hue(), stringResource(reach.title())) {
                        ReachSummary(reach)
                        Text(stringResource(reach.explain()), style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(brands), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                    GuideTile(Icons.Rounded.Info, Hue.INDIGO, stringResource(R.string.reach_rules_title)) {
                        Text(stringResource(R.string.reach_rules_body), style = MaterialTheme.typography.bodyMedium)
                    }
                    GuideTile(Icons.Rounded.SyncAlt, Hue.TEAL, stringResource(R.string.reach_remote_title)) {
                        Text(stringResource(R.string.reach_remote_body), style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = close, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.action_close)) }
                }
            }
        }
    }
}

@Composable
private fun GuideTile(icon: ImageVector, hue: Hue, title: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(tileColor()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HueIcon(icon, hue, size = 32.dp)
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 12.dp))
        }
        content()
    }
}
