@file:Suppress("unused", "UNUSED_PARAMETER")

package com.macerce.switchguard.ui

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.widthIn
import com.macerce.switchguard.core.DeviceCategory
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.desktop.ui.LocalStrings
import com.macerce.switchguard.desktop.ui.settings.TimeDialog
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

// Telefondaki FormFactor / DeviceExtras / TimePick yardımcılarının masaüstü karşılıkları (TV yok, kumanda yok).

val LocalIsTv = staticCompositionLocalOf { false }

fun Modifier.tvFocusRing(shape: Shape = CircleShape, inside: Boolean = false, color: Color = Color.Unspecified): Modifier = this
fun Modifier.tvTextField(): Modifier = this
fun Modifier.tvSliderKeys(): Modifier = this
fun tvKeyboardOptions(base: KeyboardOptions = KeyboardOptions.Default): KeyboardOptions = base
fun Modifier.readableWidth(max: Dp = 840.dp): Modifier = widthIn(max = max)

@Composable
fun isWideScreen(): Boolean = true

fun formatWatts(w: Double): String =
    if (w >= 1000) String.format(Locale.getDefault(), "%.2f kW", w / 1000)
    else String.format(Locale.getDefault(), "%.0f W", w)

fun formatNumber(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

fun formatMinute(context: Any?, minute: Int): String =
    com.macerce.switchguard.desktop.ui.settings.formatMinute(PhoneShim.graph.strings(), minute)

/** 0=Pazar düzenindeki günleri yerel kısa adlarla, Pazartesi'den başlayarak yazar. */
@Composable
internal fun daysLabel(days: Set<Int>): String {
    if (days.size == 7) return stringResource(com.macerce.switchguard.R.string.days_every)
    if (days == setOf(1, 2, 3, 4, 5)) return stringResource(com.macerce.switchguard.R.string.days_weekdays)
    if (days == setOf(0, 6)) return stringResource(com.macerce.switchguard.R.string.days_weekend)
    val locale = LocalStrings.current.locale
    return listOf(1, 2, 3, 4, 5, 6, 0).filter { it in days }.joinToString(", ") { d ->
        DayOfWeek.of(if (d == 0) 7 else d).getDisplayName(TextStyle.SHORT, locale)
    }
}

/** Otomasyon düzenleyicisi ve kartları için cihazlar: gerçek cihazlar, gruplar ve kategorilerin sanal cihazları. */
fun automationDevices(snapshotsWithGroups: List<DeviceSnapshot>, res: Any?): List<DeviceSnapshot> =
    com.macerce.switchguard.desktop.ui.alerts.automationDevices(snapshotsWithGroups, PhoneShim.graph.strings())

/** Saat seçtirir (masaüstünün saat penceresi). */
@Stable
class TimePicker internal constructor() {
    internal class Request(val title: String, val minute: Int, val onPick: (Int) -> Unit)
    internal var request by mutableStateOf<Request?>(null)
    fun pick(title: String, minute: Int, onPick: (Int) -> Unit) { request = Request(title, minute, onPick) }
}

@Composable
fun rememberTimePicker(): TimePicker {
    val picker = remember { TimePicker() }
    val locale = LocalStrings.current.locale
    picker.request?.let { r ->
        TimeDialog(r.title, r.minute, locale, onPick = { picker.request = null; r.onPick(it) }, onDismiss = { picker.request = null })
    }
    return picker
}
