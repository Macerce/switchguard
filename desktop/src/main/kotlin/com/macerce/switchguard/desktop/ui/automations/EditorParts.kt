package com.macerce.switchguard.desktop.ui.automations

import com.macerce.switchguard.desktop.ui.nextGlass
import androidx.compose.material.icons.rounded.HourglassTop
import com.macerce.switchguard.core.SensorKind
import com.macerce.switchguard.core.AutoAction
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material3.AlertDialog
import com.macerce.switchguard.desktop.ui.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.macerce.switchguard.desktop.ui.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.core.ActionKind
import com.macerce.switchguard.core.ConditionKind
import com.macerce.switchguard.core.ConditionMatch
import com.macerce.switchguard.core.PresenceRule
import com.macerce.switchguard.core.Scene
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.desktop.ui.settings.TimeDialog
import com.macerce.switchguard.desktop.ui.settings.formatMinute
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Switch
import com.macerce.switchguard.core.Automation
import com.macerce.switchguard.core.DeviceCategory
import com.macerce.switchguard.core.DeviceKinds
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.TriggerKind
import com.macerce.switchguard.desktop.i18n.Strings
import com.macerce.switchguard.desktop.ui.Hue
import com.macerce.switchguard.desktop.ui.HueIcon
import com.macerce.switchguard.desktop.ui.IconBadge
import com.macerce.switchguard.desktop.ui.PageHeader
import com.macerce.switchguard.desktop.ui.icon
import com.macerce.switchguard.desktop.ui.raisedOnTile
import com.macerce.switchguard.desktop.ui.readableWidth
import com.macerce.switchguard.desktop.ui.tileColor
import java.util.UUID

// Masaüstü 0.19: kural düzenleyicisi telefondan taşındı (com.macerce.switchguard.ui.AutomationEditor);
// bu dosyada döngü düzenleyicisinin de kullandığı ortak parçalar kaldı.

/** Düzenleyicinin bir adımı: renkli simge, büyük başlık (Eğer / O zaman) ve alt başlık, altında alanlar. */
@Composable
internal fun StepCard(icon: ImageVector, hue: Hue, title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            .nextGlass(shape = RoundedCornerShape(20.dp)).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HueIcon(icon, hue, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        content()
    }
}

@Composable
internal fun FieldLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
    )
}

/**
 * Cihaz seçimi: simgeli kartlar; seçili olan dolu ve çerçeveli. Telefonda yatay kayar; masaüstünde satıra sığmayan
 * kart alt satıra iner (fareyle yatay kaydırma zahmetli, gizli kart kalmasın).
 */
@Composable
private fun DeviceChooser(devices: List<DeviceSnapshot>, selectedId: String, tag: String, onPick: (DeviceSnapshot) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        devices.forEach { d ->
            val selected = d.id == selectedId
            val shape = RoundedCornerShape(14.dp)
            Column(
                Modifier.width(120.dp)
                    .clip(shape)
                    .background(if (selected) scheme.primaryContainer else raisedOnTile())
                    .then(if (selected) Modifier.border(2.dp, scheme.primary, shape) else Modifier)
                    .selectable(selected = selected, onClick = { onPick(d) }, role = Role.RadioButton)
                    .padding(12.dp)
                    .testTag("$tag-${d.id}"),
            ) {
                val kind = remember(d.name, d.isMultiChannel, d.hasEnergy, d.cloud) { DeviceKinds.of(d) }
                IconBadge(
                    kind.icon(),
                    tint = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    background = if (selected) scheme.primary else tileColor(),
                    size = 36.dp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    d.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Kanal seçimi: numaralı kare düğmeler. */
@Composable
private fun ChannelChooser(device: DeviceSnapshot, selected: Int, tag: String, onPick: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        device.switches.keys.sorted().forEach { ch ->
            val on = ch == selected
            val shape = RoundedCornerShape(14.dp)
            Box(
                Modifier.size(52.dp)
                    .clip(shape)
                    .background(if (on) scheme.primary else raisedOnTile())
                    .selectable(selected = on, onClick = { onPick(ch) }, role = Role.RadioButton)
                    .testTag("$tag-$ch"),
                contentAlignment = Alignment.Center,
            ) {
                Text("${ch + 1}", style = MaterialTheme.typography.titleMedium, color = if (on) scheme.onPrimary else scheme.onSurface)
            }
        }
    }
}

/**
 * Seçenek kutucukları: simge + kısa ad, seçili olan dolu ve çerçeveli. Telefonda iki sütun; geniş pencerede
 * [wideColumns] sütun. Bir satırdaki kutucuklar aynı boydadır (ad iki satıra inse de).
 */
@Composable
internal fun <T> OptionGrid(
    options: List<T>,
    selected: T,
    wideColumns: Int,
    icon: (T) -> ImageVector,
    label: (T) -> String,
    tag: (T) -> String,
    hue: ((T) -> Hue)? = null,
    onPick: (T) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    BoxWithConstraints {
        val columns = if (maxWidth >= 600.dp) wideColumns else 2
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { o ->
                        val on = o == selected
                        val shape = RoundedCornerShape(14.dp)
                        Row(
                            Modifier.weight(1f).fillMaxHeight().heightIn(min = 56.dp)
                                .clip(shape)
                                .background(if (on) scheme.primaryContainer else raisedOnTile())
                                .then(if (on) Modifier.border(2.dp, scheme.primary, shape) else Modifier)
                                .selectable(selected = on, onClick = { onPick(o) }, role = Role.RadioButton)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag(tag(o)),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val h = hue?.invoke(o)
                            if (h != null) {
                                HueIcon(icon(o), h, size = 30.dp)
                            } else {
                                Icon(icon(o), null, tint = if (on) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                label(o),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (on) scheme.onPrimaryContainer else scheme.onSurface,
                            )
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Dakika seçici: etiket, ortada değer, iki yanda − / + ([Steps] ile anlamlı adımlar); uçta düğme pasif. */
@Composable
internal fun Stepper(
    label: String, value: Int, steps: List<Int>, strings: Strings, tag: String, zeroLabel: String? = null,
    format: ((Int) -> String)? = null, onChange: (Int) -> Unit,
) {
    val lower = Steps.lower(value, steps)
    val higher = Steps.higher(value, steps)
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(raisedOnTile())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(start = 8.dp))
        IconButton(enabled = lower != null, onClick = { lower?.let(onChange) }, modifier = Modifier.testTag("$tag-minus")) {
            Icon(Icons.Rounded.Remove, strings["action_decrease"])
        }
        Text(
            when {
                format != null -> format(value)
                value == 0 && zeroLabel != null -> zeroLabel
                else -> holdLabel(value, strings)
            },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 88.dp).testTag("$tag-value"),
        )
        IconButton(enabled = higher != null, onClick = { higher?.let(onChange) }, modifier = Modifier.testTag("$tag-plus")) {
            Icon(Icons.Rounded.Add, strings["action_increase"])
        }
    }
}

/** Sayı alanı (güç eşiği W, sıcaklık °C; Türkçe klavyenin virgülü de); [allowNegative] eksi değere izin verir. */
@Composable
internal fun NumberField(value: String, label: String, suffix: String, tag: String, allowNegative: Boolean = false, onChange: (String) -> Unit) {
    TextField(
        value = value,
        onValueChange = { v -> onChange(v.filterIndexed { i, c -> c.isDigit() || c == '.' || c == ',' || (allowNegative && c == '-' && i == 0) }) },
        label = { Text(label) },
        suffix = { Text(suffix) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = raisedOnTile(),
            unfocusedContainerColor = raisedOnTile(),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag(tag),
    )
}

/** Başlık ve anahtar: "Yalnızca şu saatlerde", "Ve şu koşulda". */
@Composable
internal fun ToggleLine(text: String, checked: Boolean, tag: String, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(raisedOnTile())
            .selectable(selected = checked, onClick = { onChange(!checked) }, role = Role.Switch)
            .padding(horizontal = 16.dp, vertical = 8.dp).testTag("toggle-$tag"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun TimeChip(label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier.clip(shape).background(raisedOnTile())
            .selectable(selected = false, onClick = onClick, role = Role.Button)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

/** Haftanın günleri (Pzt…Paz); en az bir gün seçili kalır. */
@Composable
internal fun DayChips(days: Int, strings: Strings, onChange: (Int) -> Unit) {
    val names = strings.array("day_short")
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        names.forEachIndexed { i, n ->
            val on = days and (1 shl i) != 0
            val shape = RoundedCornerShape(14.dp)
            Box(
                Modifier.weight(1f).heightIn(min = 36.dp).clip(shape)
                    .background(if (on) scheme.primary else raisedOnTile())
                    .selectable(selected = on, role = Role.Checkbox, onClick = {
                        val next = days xor (1 shl i)
                        if (next != 0) onChange(next)
                    }).testTag("day-$i"),
                contentAlignment = Alignment.Center,
            ) {
                Text(n, style = MaterialTheme.typography.labelMedium, color = if (on) scheme.onPrimary else scheme.onSurface, maxLines = 1)
            }
        }
    }
}


private fun TriggerKind.icon(): ImageVector = when (this) {
    TriggerKind.TURNED_ON -> Icons.Rounded.PowerSettingsNew
    TriggerKind.TURNED_OFF -> Icons.Rounded.PowerOff
    TriggerKind.STAYED_ON -> Icons.Rounded.Timer
    TriggerKind.STAYED_OFF -> Icons.Rounded.TimerOff
    TriggerKind.WENT_OFFLINE -> Icons.Rounded.CloudOff
    TriggerKind.CAME_ONLINE -> Icons.Rounded.Cloud
    TriggerKind.POWER_ABOVE -> Icons.AutoMirrored.Rounded.TrendingUp
    TriggerKind.POWER_BELOW -> Icons.AutoMirrored.Rounded.TrendingDown
    TriggerKind.CHANNEL_POWER_LOW -> Icons.Rounded.ElectricBolt
    TriggerKind.SUNRISE -> Icons.Rounded.WbSunny
    TriggerKind.SUNSET -> Icons.Rounded.WbTwilight
    TriggerKind.TEMP_ABOVE -> Icons.Rounded.LocalFireDepartment
    TriggerKind.TEMP_BELOW -> Icons.Rounded.AcUnit
    TriggerKind.ZONE_ENTER, TriggerKind.ZONE_EXIT -> Icons.Rounded.Place
    TriggerKind.CYCLE_STARTED -> Icons.Rounded.Repeat
    TriggerKind.CYCLE_FINISHED -> Icons.Rounded.Stop
    TriggerKind.SENSOR_ABOVE -> Icons.Rounded.Thermostat
    TriggerKind.SENSOR_BELOW -> Icons.Rounded.AcUnit
    TriggerKind.SENSOR_ACTIVE -> Icons.Rounded.Sensors
    TriggerKind.BUTTON_PRESS -> Icons.Rounded.TouchApp
    TriggerKind.SENSOR_RISING -> Icons.AutoMirrored.Rounded.TrendingUp
    TriggerKind.SENSOR_FALLING -> Icons.AutoMirrored.Rounded.TrendingDown
    TriggerKind.SENSOR_CLEAR -> Icons.Rounded.SensorsOff
    TriggerKind.SENSOR_SILENT -> Icons.Rounded.HourglassTop
    TriggerKind.TIME -> Icons.Rounded.Schedule
}

/** Kutucuklardaki kısa olay adları ("Açık kalınca"). */
internal fun TriggerKind.shortTitleKey(): String = when (this) {
    TriggerKind.TURNED_ON -> "evt_turned_on"
    TriggerKind.SENSOR_SILENT -> "evt_sensor_silent"
    TriggerKind.TURNED_OFF -> "evt_turned_off"
    TriggerKind.STAYED_ON -> "evt_stayed_on"
    TriggerKind.STAYED_OFF -> "evt_stayed_off"
    TriggerKind.WENT_OFFLINE -> "evt_went_offline"
    TriggerKind.CAME_ONLINE -> "evt_came_online"
    TriggerKind.POWER_ABOVE -> "evt_power_above"
    TriggerKind.POWER_BELOW -> "evt_power_below"
    TriggerKind.CHANNEL_POWER_LOW -> "evt_channel_power_low"
    TriggerKind.SUNRISE -> "evt_sunrise"
    TriggerKind.SUNSET -> "evt_sunset"
    TriggerKind.TEMP_ABOVE -> "evt_temp_above"
    TriggerKind.TEMP_BELOW -> "evt_temp_below"
    // Bölgeler yalnız telefonda (konum); masaüstü düzenleyicisinde seçilmez, telefondan gelen kayıt adıyla görünür.
    TriggerKind.ZONE_ENTER -> "evt_zone_enter"
    TriggerKind.ZONE_EXIT -> "evt_zone_exit"
    TriggerKind.CYCLE_STARTED -> "evt_cycle_started"
    TriggerKind.CYCLE_FINISHED -> "evt_cycle_finished"
    TriggerKind.SENSOR_ABOVE -> "evt_sensor_above"
    TriggerKind.SENSOR_BELOW -> "evt_sensor_below"
    TriggerKind.SENSOR_ACTIVE -> "evt_sensor_active"
    TriggerKind.BUTTON_PRESS -> "evt_button"
    TriggerKind.SENSOR_RISING -> "evt_sensor_rising"
    TriggerKind.SENSOR_FALLING -> "evt_sensor_falling"
    TriggerKind.SENSOR_CLEAR -> "evt_sensor_clear"
    TriggerKind.TIME -> "evt_time"
}


/** Adımlayıcıların seçenekleri (döngü düzenleyicisi). */
internal object Steps {
    /** "Açık/kapalı kalınca" süresi: 0 olamaz. */
    val MINUTES = listOf(1, 2, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 360, 480, 720, 1440)
    /** İşlemden önce bekleme: 0 = hemen. */
    val DELAY = listOf(0, 1, 2, 3, 5, 10, 15, 20, 30, 45, 60, 90, 120)

    /** − düğmesinin gideceği değer; daha küçük adım yoksa null (düğme pasif). */
    fun lower(value: Int, steps: List<Int>): Int? = steps.lastOrNull { it < value }

    /** + düğmesinin gideceği değer; daha büyük adım yoksa null (düğme pasif). */
    fun higher(value: Int, steps: List<Int>): Int? = steps.firstOrNull { it > value }
}
