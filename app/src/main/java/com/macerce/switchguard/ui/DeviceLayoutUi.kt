package com.macerce.switchguard.ui

import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.CropLandscape
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macerce.switchguard.R
import com.macerce.switchguard.core.Category
import com.macerce.switchguard.core.DeviceLayout
import com.macerce.switchguard.core.DeviceSection
import com.macerce.switchguard.core.DeviceSnapshot
import java.util.UUID
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.NextSectionOverline
import com.macerce.switchguard.ui.theme.TabularStyle

@Composable
fun sectionTitle(section: DeviceSection): String = when (section.kind) {
    DeviceSection.Kind.PRIORITY -> stringResource(R.string.section_priority)
    DeviceSection.Kind.CATEGORY -> section.category?.name.orEmpty()
    DeviceSection.Kind.OTHER -> stringResource(R.string.section_other)
    DeviceSection.Kind.ALL -> ""
}

/** Bölüm başlığı; dokununca bölüm katlanır/açılır. */
@Composable
fun LayoutSectionHeader(title: String, count: Int, collapsed: Boolean, onToggle: () -> Unit) {
    // Işıklı dikey vurgu çubuklu telemetri bölüm başlığı; sağda tabular sayaç ve katla/aç oku.
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    NextSectionOverline(
        text = title.uppercase(locale),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).tvFocusRing(RoundedCornerShape(12.dp), inside = true)
            .clickable(onClick = onToggle).padding(start = 4.dp, end = 2.dp, top = 14.dp, bottom = 2.dp),
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "$count",
                    style = MaterialTheme.typography.labelMedium.merge(TabularStyle),
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.clip(CircleShape)
                        .background(scheme.onSurfaceVariant.copy(alpha = if (dark) 0.14f else 0.09f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 1.dp),
                )
                Icon(
                    Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(if (collapsed) R.string.action_expand else R.string.action_collapse),
                    modifier = Modifier.padding(start = 4.dp).rotate(if (collapsed) 0f else 180f),
                    tint = scheme.onSurfaceVariant,
                )
            }
        },
    )
}

/** Düzenleme modunda ekranın üstündeki açıklama ve kategori yönetimi girişi. */
@Composable
fun LayoutEditHint(onCategories: () -> Unit, onAddGroup: (() -> Unit)? = null) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        accent = MaterialTheme.colorScheme.secondary,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.layout_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            FlowRow(
                Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ChoicePill(
                    text = stringResource(R.string.categories_manage),
                    selected = false,
                    onClick = onCategories,
                    icon = Icons.Rounded.MeetingRoom,
                    accent = MaterialTheme.colorScheme.secondary,
                )
                if (onAddGroup != null) {
                    ChoicePill(
                        text = stringResource(R.string.group_add),
                        selected = false,
                        onClick = onAddGroup,
                        icon = Icons.Rounded.Workspaces,
                        accent = MaterialTheme.colorScheme.secondary,
                    )
                }
            }
        }
    }
}

/** Düzenleme modunda satırın altındaki araçlar: öncelik, sıra, gizle, alan. */
@Composable
fun LayoutEditBar(
    device: DeviceSnapshot,
    layout: DeviceLayout,
    devices: List<DeviceSnapshot>,
    canUp: Boolean,
    canDown: Boolean,
    onChange: (DeviceLayout) -> Unit,
) {
    val id = device.id
    var menu by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf(false) }
    RowDivider(inset = 0.dp)
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        val priority = id in layout.priority
        IconButton(onClick = { onChange(layout.togglePriority(id)) }, modifier = Modifier.tvFocusRing()) {
            Icon(
                if (priority) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                contentDescription = stringResource(if (priority) R.string.layout_unpriority else R.string.layout_priority),
                tint = if (priority) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        // Kart en üste/alta taşınınca o yöndeki ok pasifleşir ve kumandanın odağı kaybolur: karşı oka devret.
        val upFocus = remember { FocusRequester() }
        val downFocus = remember { FocusRequester() }
        var movedUp by remember { mutableStateOf(false) }
        var movedDown by remember { mutableStateOf(false) }
        LaunchedEffect(canUp, movedUp) {
            if (movedUp && !canUp) runCatching { downFocus.requestFocus() }
            movedUp = false
        }
        LaunchedEffect(canDown, movedDown) {
            if (movedDown && !canDown) runCatching { upFocus.requestFocus() }
            movedDown = false
        }
        IconButton(
            onClick = { movedUp = true; onChange(layout.move(id, -1, devices)) },
            enabled = canUp,
            modifier = Modifier.focusRequester(upFocus).tvFocusRing(),
        ) {
            Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.layout_move_up))
        }
        IconButton(
            onClick = { movedDown = true; onChange(layout.move(id, +1, devices)) },
            enabled = canDown,
            modifier = Modifier.focusRequester(downFocus).tvFocusRing(),
        ) {
            Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.layout_move_down))
        }
        // Ana ekranda gizle: cihaz izlenmeye devam eder, alan sayfasında görünür.
        val hidden = id in layout.hidden
        IconButton(onClick = { onChange(layout.toggleHidden(id)) }, modifier = Modifier.tvFocusRing()) {
            Icon(
                if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                stringResource(if (hidden) R.string.layout_show else R.string.layout_hide),
                tint = if (hidden) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.weight(1f))
        val current = layout.categories.firstOrNull { it.id == layout.categoryOf[id] }
        Column {
            ChoicePill(
                text = current?.name ?: stringResource(R.string.category_none),
                selected = current != null,
                onClick = { menu = true },
                icon = Icons.Rounded.MeetingRoom,
                modifier = Modifier.padding(end = 8.dp).widthIn(max = 168.dp),
            )
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.category_none)) }, onClick = { onChange(layout.assign(id, null)); menu = false })
                layout.categories.forEach { c ->
                    DropdownMenuItem(text = { Text(c.name) }, onClick = { onChange(layout.assign(id, c.id)); menu = false })
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.category_new)) },
                    leadingIcon = { Icon(Icons.Rounded.Add, null) },
                    onClick = { menu = false; newCategory = true },
                )
            }
        }
    }
    if (newCategory) {
        NameDialog(stringResource(R.string.category_new), "", onDismiss = { newCategory = false }) { name ->
            val c = Category(UUID.randomUUID().toString(), name)
            onChange(layout.addCategory(c).assign(id, c.id))
        }
    }
}

/** Kategorileri ekle, yeniden adlandır, sırala, sil. */
@Composable
fun CategoriesDialog(layout: DeviceLayout, onChange: (DeviceLayout) -> Unit, onDismiss: () -> Unit) {
    var renaming by remember { mutableStateOf<Category?>(null) }
    var adding by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.categories_manage)) },
        text = {
            // Sabit azami yükseklik: pencere içi kaydırma + odak görünür tutma döngüsünü (titreme) önler.
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                if (layout.categories.isEmpty()) {
                    Text(stringResource(R.string.categories_empty), style = MaterialTheme.typography.bodyMedium)
                }
                layout.categories.forEachIndexed { i, c ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(c.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(modifier = Modifier.tvFocusRing(), onClick = { renaming = c }) { Icon(Icons.Rounded.Edit, stringResource(R.string.action_rename)) }
                        IconButton(modifier = Modifier.tvFocusRing(), onClick = { onChange(layout.moveCategory(c.id, -1)) }, enabled = i > 0) {
                            Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.layout_move_up))
                        }
                        IconButton(modifier = Modifier.tvFocusRing(), onClick = { onChange(layout.moveCategory(c.id, +1)) }, enabled = i < layout.categories.lastIndex) {
                            Icon(Icons.Rounded.ArrowDownward, stringResource(R.string.layout_move_down))
                        }
                        IconButton(modifier = Modifier.tvFocusRing(), onClick = { onChange(layout.deleteCategory(c.id)) }) {
                            Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete))
                        }
                    }
                }
                TextButton(modifier = Modifier.tvFocusRing(), onClick = { adding = true }) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.category_new))
                }
            }
        },
        confirmButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_done)) } },
    )
    renaming?.let { c ->
        NameDialog(stringResource(R.string.action_rename), c.name, onDismiss = { renaming = null }) { onChange(layout.renameCategory(c.id, it)) }
    }
    if (adding) {
        NameDialog(stringResource(R.string.category_new), "", onDismiss = { adding = false }) {
            onChange(layout.addCategory(Category(UUID.randomUUID().toString(), it)))
        }
    }
}

@Composable
internal fun NameDialog(
    title: String, initial: String, onDismiss: () -> Unit, label: Int = R.string.category_name, onSave: (String) -> Unit,
) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(label)) }, singleLine = true)
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), enabled = name.isNotBlank(), onClick = { onSave(name.trim()); onDismiss() }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
