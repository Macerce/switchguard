@file:Suppress("unused", "UNUSED_PARAMETER")

package com.macerce.switchguard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.EnergyBucket
import com.macerce.switchguard.core.EnergyPeriod
import com.macerce.switchguard.core.EnergySummary
import com.macerce.switchguard.data.MetricsLog
import com.macerce.switchguard.desktop.ui.tileColor
import com.macerce.switchguard.service.DailySummary
import java.util.Locale

// Telefondaki DeviceExtras / DeviceLayoutUi / DevicesScreen'den taşınan küçük parçalar ve enerji yardımcıları.

typealias SwitchControl = com.macerce.switchguard.desktop.ui.devices.SwitchControl

/** Masaüstünün anahtar denetimi (kapatırken onay istenen cihazda önce sorar). */
@Composable
fun rememberSwitchControl(device: DeviceSnapshot, channel: Int, on: Boolean): SwitchControl =
    com.macerce.switchguard.desktop.ui.devices.rememberSwitchControl(device, channel, on)

/** Telefondaki EnergyFormat (kimlikler Int). */
object EnergyFormat {
    private val d = com.macerce.switchguard.desktop.ui.energy.EnergyFormat
    fun money(amount: Double, locale: Locale): String = d.money(amount, locale)
    fun sliceLabel(period: EnergyPeriod, b: EnergyBucket, locale: Locale): String = d.sliceLabel(period, b, locale)
    fun axisLabel(period: EnergyPeriod, start: Long, locale: Locale): String = d.axisLabel(period, start, locale)
    fun periodLabel(period: EnergyPeriod, start: Long, locale: Locale): String = d.periodLabel(period, start, locale)
    fun busiestLabel(period: EnergyPeriod): Int = com.macerce.switchguard.RKeys.id(d.busiestLabel(period))
    fun averageLabel(period: EnergyPeriod): Int? = d.averageLabel(period)?.let { com.macerce.switchguard.RKeys.id(it) }
}

fun MetricsLog.Companion.get(context: Any?): MetricsLog = PhoneShim.graph.metrics

/** Masaüstünde ölçüm günlüğünün ayrı sürüm sayacı yok: ayar sürümü değiştikçe (ölçüm gelince) yeniden okunur. */
val MetricsLog.version get() = PhoneShim.graph.store.version

/** Telefondaki LocalResources.current.configuration.locales[0]. */
val DesktopResources.configuration get() = DesktopConfiguration

object DesktopConfiguration {
    val locales: List<Locale> get() = listOf(PhoneShim.graph.strings().locale)
}

@Composable
internal fun Metric(label: String, value: String, big: Boolean = false) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (big) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Küçük değer kutucuğu (Gerilim, Akım, Bugün, Bu ay). */
@Composable
internal fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(tileColor()).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Dönemin dilimleri dikey çubuklarla; dokunulan çubuk vurgulanır. */
@Composable
internal fun PeriodBars(summary: EnergySummary, selected: Int?, locale: Locale, onSelect: (Int) -> Unit) {
    val buckets = summary.buckets
    val max = buckets.maxOf { it.kwh }.takeIf { it > 0 } ?: 1.0
    val every = when (summary.period) { EnergyPeriod.DAY -> 3; EnergyPeriod.MONTH -> 5; EnergyPeriod.YEAR -> 1 }
    val primary = MaterialTheme.colorScheme.primary
    val dim = primary.copy(alpha = 0.35f)
    Column {
        Text(
            if (buckets.any { it.kwh > 0 }) DailySummary.formatKwh(max) else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth().height(120.dp), verticalAlignment = Alignment.Bottom) {
            buckets.forEachIndexed { i, b ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable { onSelect(i) },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        Modifier.fillMaxWidth(0.7f)
                            .fillMaxHeight((b.kwh / max).toFloat().coerceIn(if (b.kwh > 0) 0.02f else 0.005f, 1f))
                            .background(
                                if (selected == null || selected == i) primary else dim,
                                RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp),
                            )
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            buckets.forEachIndexed { i, b ->
                Text(
                    if (i % every == 0) EnergyFormat.axisLabel(summary.period, b.start, locale) else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.weight(1f),
                )
            }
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

/** "X kapatılsın mı?" penceresi (kapatırken onay istenen cihaz, grup ya da alan). */
@Composable
fun ConfirmOffDialog(device: DeviceSnapshot, channel: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val name = if (device.isMultiChannel) "${device.name} · ${channel + 1}" else device.name
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.PowerSettingsNew, null) },
        title = { Text(stringResource(R.string.board_confirm_off, name)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.tvFocusRing()) {
                Text(stringResource(R.string.board_turn_off), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
}
