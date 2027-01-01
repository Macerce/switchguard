package com.macerce.switchguard.desktop.ui.history

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import com.macerce.switchguard.desktop.ui.Hue
import com.macerce.switchguard.desktop.ui.LocalDarkTheme
import com.macerce.switchguard.desktop.ui.LocalNextColors
import com.macerce.switchguard.desktop.ui.TextButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.core.AlertAction
import com.macerce.switchguard.core.EventType
import com.macerce.switchguard.data.EventKind
import com.macerce.switchguard.data.LoggedEvent
import com.macerce.switchguard.desktop.ui.IconBadge
import com.macerce.switchguard.desktop.ui.LocalStrings
import com.macerce.switchguard.desktop.ui.raisedOnTile
import com.macerce.switchguard.desktop.ui.str

// Telefondaki HistoryScreen.kt'nin (2.12) olay satırı: Geçmiş sekmesi ve cihaz sayfasının "Son olaylar" bölümü.

/** Olay türünün simgesi; masaüstüne özgü [EventKind.SYSTEM] (bilgisayar uykudaydı) ay simgesiyle. */
fun LoggedEvent.icon(): ImageVector = when (kind) {
    EventType.TURNED_OFF.name -> Icons.Rounded.PowerOff
    EventType.TURNED_ON.name -> Icons.Rounded.PowerSettingsNew
    EventType.WENT_OFFLINE.name -> Icons.Rounded.CloudOff
    EventType.CAME_ONLINE.name -> Icons.Rounded.CloudQueue
    EventKind.USER -> Icons.Rounded.TouchApp
    EventKind.SHORT_DROP -> Icons.Rounded.NetworkCheck
    EventKind.AUTOMATION -> Icons.Rounded.AutoMode
    EventKind.MONITOR_GAP -> Icons.Rounded.SyncProblem
    EventKind.MONITOR_BLIND -> Icons.Rounded.WifiOff
    EventKind.DISMISSED -> Icons.Rounded.AlarmOff
    EventKind.REMINDER -> Icons.Rounded.Snooze
    EventKind.ESCALATION, EventKind.TELEGRAM -> Icons.AutoMirrored.Rounded.Send
    EventKind.OUTAGE -> Icons.Rounded.ElectricBolt
    EventKind.ENERGY -> Icons.AutoMirrored.Rounded.TrendingUp
    EventKind.WATCHDOG -> Icons.Rounded.MonitorHeart
    EventKind.SCENE -> Icons.Rounded.PlayArrow
    EventKind.PRESENCE -> Icons.Rounded.Home
    EventKind.SYSTEM -> Icons.Rounded.Bedtime
    else -> Icons.Rounded.Alarm
}

/** Yapılan işlemin metin anahtarı (Alarm / Bildirim / Yok). */
fun AlertAction.titleKey(): String = when (this) {
    AlertAction.ALARM -> "action_alarm"
    AlertAction.NOTIFY -> "action_notify"
    AlertAction.IGNORE -> "action_ignore"
}

/** Geçmiş satırı: renkli dairede simge (alarm kırmızı, bildirim turkuaz), metin, saat ve yapılan işlem rozeti. */
@Composable
fun EventRow(e: LoggedEvent, showDevice: Boolean, first: Boolean = true, last: Boolean = true) {
    val strings = LocalStrings.current
    val eventStrings = remember(strings) { strings.eventStrings() }
    val action = runCatching { AlertAction.valueOf(e.action) }.getOrNull()
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val connector = next.glassBorderTop
    // Simge zemini olayın sonucunu söyler: alarm kırmızı, bildirim turkuaz, diğerleri sade.
    val (bg, fg) = when (action) {
        AlertAction.ALARM -> next.glowAlarm.copy(alpha = if (dark) 0.16f else 0.12f) to (if (dark) next.glowAlarm else Hue.RED.light)
        AlertAction.NOTIFY -> scheme.primary.copy(alpha = if (dark) 0.15f else 0.11f) to scheme.primary
        else -> raisedOnTile() to scheme.onSurfaceVariant
    }
    val halo = action == AlertAction.ALARM || action == AlertAction.NOTIFY
    Row(
        Modifier.fillMaxWidth()
            .drawBehind {
                val x = 16.dp.toPx() + 20.dp.toPx()
                val mid = size.height / 2f
                val w = 1.5.dp.toPx()
                // Dikey zaman çizgisi: ilk satırda yalnız küreden aşağı, son satırda yalnız küreye kadar.
                // Uçlara doğru yumuşakça söner; sert çizgi bırakmaz.
                if (!(first && last)) {
                    val top = if (first) mid else 0f
                    val bottom = if (last) mid else size.height
                    drawLine(
                        Brush.verticalGradient(
                            listOf(
                                connector.copy(alpha = connector.alpha * (if (first) 0.9f else 0.6f)),
                                connector,
                                connector.copy(alpha = connector.alpha * (if (last) 0.9f else 0.6f)),
                            ),
                            startY = top, endY = bottom,
                        ),
                        Offset(x, top), Offset(x, bottom), strokeWidth = w, cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                }
                if (halo) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to fg.copy(alpha = if (dark) 0.22f else 0.14f),
                                0.55f to fg.copy(alpha = if (dark) 0.07f else 0.04f),
                                1.0f to Color.Transparent,
                            ),
                            center = Offset(x, mid), radius = 30.dp.toPx(),
                        ),
                        radius = 30.dp.toPx(),
                        center = Offset(x, mid),
                    )
                }
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(e.icon(), fg, bg, size = 40.dp)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(e.text(eventStrings), style = MaterialTheme.typography.bodyLarge)
            val sub = when (e.kind) {
                EventKind.USER -> str("event_by_user")
                EventKind.SHORT_DROP -> str("event_short_drop_sub")
                EventKind.AUTOMATION -> str("event_by_automation")
                else -> null
            }
            Text(
                listOfNotNull(strings.time(e.time), sub, if (showDevice) e.deviceName else null).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Komut takibi: yeniden denenecek otomasyon komutu iptal edilebilir.
            val retry = remember(e.args) {
                (com.macerce.switchguard.core.EventArgs.parse(e.args) as? com.macerce.switchguard.core.EventArgs.AutoSwitch)?.takeIf { it.retrying && !it.cancelled }
            }
            if (retry != null) TextButton(
                onClick = {
                    val graph = com.macerce.switchguard.ui.PhoneShim.graph
                    val done = retry.copy(retrying = false, cancelled = true)
                    graph.eventLog.update(e.id, done.render(e.deviceName, eventStrings), done, e.time)
                    if (graph.store.monitoringEnabled) graph.engine.cancelRetry(e.deviceId, retry.channel)
                },
                modifier = Modifier.testTag("cancel-retry"),
            ) { Text(str("action_cancel_retry")) }
        }
        ActionBadge(action)
    }
}

@Composable
private fun ActionBadge(action: AlertAction?) {
    action ?: return
    val (bg, fg) = when (action) {
        AlertAction.ALARM -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        AlertAction.NOTIFY -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        AlertAction.IGNORE -> Color.Transparent to MaterialTheme.colorScheme.outline
    }
    Surface(color = bg, shape = CircleShape) {
        Text(
            str(action.titleKey()),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
