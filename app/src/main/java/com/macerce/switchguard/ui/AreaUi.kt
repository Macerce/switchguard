package com.macerce.switchguard.ui

import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.AssistChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CropLandscape
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bathtub
import androidx.compose.material.icons.rounded.Bed
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Garage
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.Yard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macerce.switchguard.R
import com.macerce.switchguard.core.AreaIcon
import com.macerce.switchguard.core.AreaSummary
import com.macerce.switchguard.core.Category
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.DeviceLayout
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.SensorKind
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.theme.Brand
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.raisedOnTile
import com.macerce.switchguard.ui.theme.tileColor
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.GlassIconButton
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.TabularStyle
import com.macerce.switchguard.ui.theme.nextGlass
import java.util.UUID

fun AreaIcon.vector(): ImageVector = when (this) {
    AreaIcon.ROOM -> Icons.Rounded.MeetingRoom
    AreaIcon.KITCHEN -> Icons.Rounded.Kitchen
    AreaIcon.BED -> Icons.Rounded.Bed
    AreaIcon.BATH -> Icons.Rounded.Bathtub
    AreaIcon.GARDEN -> Icons.Rounded.Yard
    AreaIcon.GARAGE -> Icons.Rounded.Garage
    AreaIcon.OFFICE -> Icons.Rounded.Work
    AreaIcon.LIVING -> Icons.Rounded.Weekend
    AreaIcon.KIDS -> Icons.Rounded.ChildCare
    AreaIcon.UTILITY -> Icons.Rounded.Handyman
    AreaIcon.ENTRANCE -> Icons.Rounded.DoorFront
}

/** Özetin tek satırı: "2/5 açık · 340 W · 22,5 °C · 1 kapı açık". */
@Composable
fun areaStatusText(s: AreaSummary): String {
    val parts = mutableListOf<String>()
    if (s.devices == 0) return stringResource(R.string.area_empty_short)
    if (s.switchesTotal > 0) parts += stringResource(R.string.channels_on_short, s.switchesOn, s.switchesTotal)
    s.watts?.takeIf { it >= 1 }?.let { parts += formatWatts(it) }
    s.temperature?.let { parts += formatSensor(SensorKind.TEMPERATURE, it) }
    s.humidity?.let { parts += formatSensor(SensorKind.HUMIDITY, it) }
    if (s.doorsOpen > 0) parts += stringResource(R.string.area_doors_open, s.doorsOpen)
    if (s.motion > 0) parts += stringResource(R.string.area_motion)
    if (s.water > 0) parts += stringResource(R.string.area_water)
    if (s.offline > 0) parts += stringResource(R.string.area_offline, s.offline)
    return parts.joinToString(" · ")
}

/**
 * Düzenleme modunda alan satırının altındaki araçlar: yukarı/aşağı taşı, simge, ana ekranda gizle,
 * yeniden adlandır, sil (cihazlar silinmez, alansız kalır).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AreaEditBar(area: Category, layout: DeviceLayout, canBack: Boolean, canForward: Boolean, onChange: (DeviceLayout) -> Unit) {
    var iconMenu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    RowDivider(inset = 0.dp)
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(layout.moveCategory(area.id, -1)) }, enabled = canBack, modifier = Modifier.tvFocusRing()) {
            Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.layout_move_up))
        }
        IconButton(onClick = { onChange(layout.moveCategory(area.id, +1)) }, enabled = canForward, modifier = Modifier.tvFocusRing()) {
            Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.layout_move_down))
        }
        Box {
            ChoicePill(
                text = stringResource(R.string.area_icon),
                selected = false,
                onClick = { iconMenu = true },
                icon = area.iconKind.vector(),
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        val hidden = area.id in layout.hidden
        IconButton(onClick = { onChange(layout.toggleHidden(area.id)) }, modifier = Modifier.tvFocusRing()) {
            Icon(
                if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                stringResource(if (hidden) R.string.layout_show else R.string.layout_hide),
                tint = if (hidden) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { renaming = true }, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.Edit, stringResource(R.string.action_rename)) }
        IconButton(onClick = { deleting = true }, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete)) }
    }
    if (iconMenu) AlertDialog(
        onDismissRequest = { iconMenu = false },
        title = { Text(stringResource(R.string.area_icon)) },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // İlk seçenek: addan tahmin (otomatik).
                val options = listOf<AreaIcon?>(null) + AreaIcon.entries
                options.forEach { icon ->
                    val selected = area.icon == icon?.name
                    val shape = RoundedCornerShape(14.dp)
                    Box(
                        Modifier.size(52.dp).tvFocusRing(shape).clip(shape)
                            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else raisedOnTile(), shape)
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else LocalNextColors.current.glassBorderBottom,
                                shape,
                            )
                            .clickable { onChange(layout.setAreaIcon(area.id, icon)); iconMenu = false },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (icon == null) Text(stringResource(R.string.area_icon_auto), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        else Icon(icon.vector(), null, tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { iconMenu = false }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
    if (renaming) NameDialog(stringResource(R.string.action_rename), area.name, onDismiss = { renaming = false }) { onChange(layout.renameCategory(area.id, it)) }
    if (deleting) AlertDialog(
        onDismissRequest = { deleting = false },
        title = { Text(stringResource(R.string.area_delete_confirm, area.name)) },
        confirmButton = {
            TextButton(onClick = { deleting = false; onChange(layout.deleteCategory(area.id)) }, modifier = Modifier.tvFocusRing()) {
                Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { deleting = false }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * Seçili alanın başlığı (çiplerle seçilir): ad ve özet, ⋯ menüsünde cihaz seç / hariç tut / yeniden adlandır,
 * altında hepsini aç/kapat.
 */
@Composable
fun AreaHeader(
    area: Category,
    summary: AreaSummary,
    onAll: (Boolean) -> Unit,
    onMembers: () -> Unit,
    onRename: () -> Unit,
    excluded: Int = 0,
    onExclude: () -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    // İpeksi çapraz yıkama: sorunsuzken deniz köpüğü sisi, çevrimdışı varsa pastel gül; geçiş yumuşakça akar.
    val accent by androidx.compose.animation.animateColorAsState(
        if (summary.offline > 0) Brand.alarm else scheme.primary,
        androidx.compose.animation.core.tween(380, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "areaAccent",
    )
    val silk = androidx.compose.ui.graphics.Brush.linearGradient(
        listOf(
            accent.copy(alpha = if (dark) 0.12f else 0.08f).compositeOver(next.glassElevated),
            accent.copy(alpha = if (dark) 0.04f else 0.02f).compositeOver(next.glassElevated),
            next.glassElevated,
        ),
    )
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        brush = silk,
    ) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HueIcon(area.iconKind.vector(), if (summary.offline > 0) Hue.RED else Hue.TEAL, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
                Text(
                    area.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val status = areaStatusText(summary)
                val extra = if (excluded > 0 && summary.switchesTotal > 0) stringResource(R.string.area_excluded_count, excluded) else ""
                Text(
                    listOf(status, extra).filter { it.isNotEmpty() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                    color = if (summary.offline > 0) (if (dark) scheme.error else Brand.alarm) else scheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            var menu by remember { mutableStateOf(false) }
            Box {
                GlassIconButton(
                    onClick = { menu = true },
                    contentDescription = stringResource(R.string.action_more),
                    icon = Icons.Rounded.MoreHoriz,
                    active = menu,
                )
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.area_choose_devices)) }, leadingIcon = { Icon(Icons.Rounded.Add, null) },
                        modifier = Modifier.tvFocusRing(), onClick = { menu = false; onMembers() })
                    if (summary.switchesTotal > 0) DropdownMenuItem(text = { Text(stringResource(R.string.area_exclude)) }, leadingIcon = { Icon(Icons.Rounded.Block, null) },
                        modifier = Modifier.tvFocusRing(), onClick = { menu = false; onExclude() })
                    DropdownMenuItem(text = { Text(stringResource(R.string.action_rename)) }, leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                        modifier = Modifier.tvFocusRing(), onClick = { menu = false; onRename() })
                }
            }
        }
        if (summary.devices == 0) {
            // Boş alan: cihaz seçmek ⋯ menüsünde gizli kalmasın.
            PillButton(
                text = stringResource(R.string.area_choose_devices),
                onClick = onMembers,
                style = PillStyle.TONAL,
                icon = Icons.Rounded.Add,
                modifier = Modifier.padding(top = 12.dp, end = 6.dp).fillMaxWidth(),
            )
        } else if (summary.switchesTotal > 0) {
            Row(Modifier.padding(top = 12.dp, end = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    text = stringResource(R.string.area_all_on),
                    onClick = { onAll(true) },
                    icon = Icons.Rounded.PowerSettingsNew,
                    modifier = Modifier.weight(1f),
                )
                PillButton(
                    text = stringResource(R.string.area_all_off),
                    onClick = { onAll(false) },
                    style = PillStyle.OUTLINED,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    }
}

/** Düzenleme modunda bir alan: simge, ad, özet ve altında [editBar] (sıra, simge, gizle, yeniden adlandır, sil). */
@Composable
fun AreaEditRow(area: Category, summary: AreaSummary, hidden: Boolean, editBar: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().nextGlass(shape = RoundedCornerShape(18.dp))) {
        Row(Modifier.alpha(if (hidden) 0.5f else 1f).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            HueIcon(area.iconKind.vector(), Hue.SLATE, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(area.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(areaStatusText(summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        editBar()
    }
}

/**
 * Alandaki cihazları seç: işaretli cihazlar bu alana alınır (başka alandaysa oradan çıkar), işareti kaldırılan
 * alansız kalır. Gruplar ve alan sanal cihazları listelenmez.
 */
@Composable
fun AreaMembersDialog(area: Category, layout: DeviceLayout, devices: List<DeviceSnapshot>, onChange: (DeviceLayout) -> Unit, onDismiss: () -> Unit) {
    val real = remember(devices) { layout.sorted(devices.filterNot { DeviceGroup.isGroup(it.id) }) }
    val names = remember(layout) { layout.categories.associate { it.id to it.name } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.area_devices_title, area.name)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                real.forEach { d ->
                    val current = layout.categoryOf[d.id]
                    val checked = current == area.id
                    val toggle = { onChange(layout.assign(d.id, if (checked) null else area.id)) }
                    Row(
                        Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable(onClick = toggle).padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { toggle() })
                        Column(Modifier.weight(1f)) {
                            Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            // Başka alandaysa adı yazılır: işaretlenince oradan taşınır.
                            if (current != null && !checked) names[current]?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_done)) } },
    )
}

/**
 * "Hariç tut": alandaki anahtarlı cihazlardan hangileri Hepsini aç / Hepsini kapat'a (ve alan grubunun otomasyon,
 * sohbet, Telegram komutlarına) dahil. İşareti kaldırılan cihaz alanda kalır, yalnızca toplu komuttan etkilenmez.
 */
@Composable
fun AreaExcludeDialog(area: Category, layout: DeviceLayout, devices: List<DeviceSnapshot>, onChange: (DeviceLayout) -> Unit, onDismiss: () -> Unit) {
    val members = remember(devices, layout) {
        layout.sorted(devices.filter { !DeviceGroup.isGroup(it.id) && layout.categoryOf[it.id] == area.id && it.switches.isNotEmpty() })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.area_exclude_title)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.area_exclude_desc), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                members.forEach { d ->
                    val included = d.id !in layout.allExcluded
                    val toggle = { onChange(layout.toggleAllExcluded(d.id)) }
                    Row(
                        Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable(onClick = toggle).padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = included, onCheckedChange = { toggle() })
                        Text(d.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_done)) } },
    )
}

/** Cihaz detayında "Alan" satırı: cihazı bir alana koy, alandan çıkar ya da yeni alan oluştur. */
@Composable
fun DeviceAreaRow(deviceId: String) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val layout = remember(version) { store.deviceLayout }
    val current = layout.categories.firstOrNull { it.id == layout.categoryOf[deviceId] }
    var menu by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    SectionCard {
        Column {
            InfoRow(
                current?.iconKind?.vector() ?: Icons.Rounded.MeetingRoom,
                stringResource(R.string.area_title),
                current?.name ?: stringResource(R.string.category_none),
                Modifier.clickable { menu = true },
            ) {
                TextButton(onClick = { menu = true }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_change)) }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.category_none)) }, onClick = { store.deviceLayout = layout.assign(deviceId, null); menu = false })
                layout.categories.forEach { c ->
                    DropdownMenuItem(text = { Text(c.name) }, onClick = { store.deviceLayout = layout.assign(deviceId, c.id); menu = false })
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.area_new)) },
                    leadingIcon = { Icon(Icons.Rounded.Add, null) },
                    onClick = { menu = false; creating = true },
                )
            }
        }
    }
    if (creating) {
        NameDialog(stringResource(R.string.area_new), "", onDismiss = { creating = false }) { name ->
            val c = Category(UUID.randomUUID().toString(), name)
            store.deviceLayout = store.deviceLayout.addCategory(c).assign(deviceId, c.id)
        }
    }
}
