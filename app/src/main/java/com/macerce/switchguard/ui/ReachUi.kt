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
import com.macerce.switchguard.ui.theme.AmbientBackdrop
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.nextGlass
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight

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
        Column(
            Modifier.tvFocusRing(RoundedCornerShape(20.dp), inside = true).clickable { guide = true }.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
    // Bilgi notu (uyarı değil): azur kenarlı cam kart; dokununca rehber.
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        accent = LocalNextColors.current.glowAzure,
        onClick = { guide = true },
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HueIcon(Icons.Rounded.Home, Hue.BLUE, size = 34.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.reach_away_title, locals.size), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(stringResource(R.string.reach_away_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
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
    var remote by remember { mutableStateOf(false) }
    if (remote) RemoteAccessDialog { remote = false }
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
                        TextButton(onClick = { remote = true }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.remote_open)) }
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
        Modifier.fillMaxWidth().nextGlass(shape = shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HueIcon(icon, hue, size = 32.dp)
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 12.dp))
        }
        content()
    }
}

/**
 * Yerel cihazlara dışarıdan erişim, adım adım (Tailscale alt ağ yönlendirici + sabit IP). Port açma önerilmez.
 * Metin docs/remote-access-guide.md ile aynı; kişisel ağ bilgisi yok.
 */
@Composable
fun RemoteAccessDialog(close: () -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                AppTopBar(stringResource(R.string.remote_access), navigationIcon = { BackButton(close) }, small = true)
                Column(
                    Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    GuideTile(Icons.Rounded.Cloud, Hue.BLUE, stringResource(R.string.remote_check_title)) {
                        Text(stringResource(R.string.remote_check_body), style = MaterialTheme.typography.bodyMedium)
                    }
                    GuideTile(Icons.Rounded.Close, Hue.RED, stringResource(R.string.remote_port_title)) {
                        Text(stringResource(R.string.remote_port_body), style = MaterialTheme.typography.bodyMedium)
                    }
                    GuideTile(Icons.Rounded.SyncAlt, Hue.TEAL, stringResource(R.string.remote_steps_title)) {
                        Text(stringResource(R.string.remote_steps_intro), style = MaterialTheme.typography.bodyMedium)
                        listOf(
                            R.string.remote_step_1, R.string.remote_step_2, R.string.remote_step_3, R.string.remote_step_4,
                            R.string.remote_step_5, R.string.remote_step_6, R.string.remote_step_7,
                        ).forEachIndexed { i, res ->
                            Row(verticalAlignment = Alignment.Top) {
                                Text("${i + 1}.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 8.dp))
                                Text(stringResource(res), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Text(stringResource(R.string.remote_result), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    }
                    GuideTile(Icons.Rounded.Info, Hue.INDIGO, stringResource(R.string.remote_notes_title)) {
                        Text(stringResource(R.string.remote_notes_body), style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = close, modifier = Modifier.align(Alignment.End).tvFocusRing()) { Text(stringResource(R.string.action_close)) }
                }
            }
        }
    }
}
