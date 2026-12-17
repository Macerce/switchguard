package com.macerce.switchguard.ui

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R
import com.macerce.switchguard.core.ReadinessInput
import com.macerce.switchguard.core.ReadinessIssue
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.Notifier
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import com.macerce.switchguard.ui.theme.Brand
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.TelemetryBeacon

/** Telefonun alarmla ilgili ayarlarını okur (bkz. [com.macerce.switchguard.core.Readiness]). */
fun readinessInput(context: Context, store: Store): ReadinessInput {
    val nm = context.getSystemService(NotificationManager::class.java)
    val audio = context.getSystemService(AudioManager::class.java)
    val channel = nm.getNotificationChannel(Notifier.CH_ALARM)
    return ReadinessInput(
        notificationsEnabled = Actions.notificationsEnabled(context),
        // Kanal henüz oluşmadıysa uygulamanın verdiği önem (yüksek) geçerlidir.
        alarmChannelHigh = channel == null || channel.importance >= NotificationManager.IMPORTANCE_HIGH,
        dndTotalSilence = nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE,
        alarmVolume = audio.getStreamVolume(AudioManager.STREAM_ALARM),
        alarmVolumeMax = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM),
        alarmBoost = store.alarmBoost,
        batteryExempt = Actions.batteryExempt(context),
        fullScreenAllowed = Actions.fullScreenAllowed(context),
        overlayAllowed = if (AlarmActivity.needsOverlayPermission(context)) AlarmActivity.canShowOverApps(context) else null,
        lockScreenPopupAllowed = XiaomiPermissions.lockScreenPopup(context),
        // Xiaomi'de gerçek durum okunur; okunamayan markalarda kullanıcının onayı geçerlidir.
        autostartConfirmed = OemBackground.current(context)?.let { XiaomiPermissions.autostart(context) ?: store.autostartConfirmed },
        runningAsTwin = TwinCopies.runningAsTwin(context),
        otherCopyInstalled = TwinCopies.otherCopyInstalled(context),
        twinAcknowledged = store.twinAcknowledged,
    )
}

/**
 * Ana ekrandaki "Alarm size ulaşmayabilir" kartı: alarmı engelleyebilecek her ayar için kısa açıklama ve
 * tek dokunuşla düzeltme. Sorun yoksa hiç görünmez.
 */
@Composable
fun ReadinessCard(issues: List<ReadinessIssue>, modifier: Modifier = Modifier) {
    if (issues.isEmpty()) return
    val context = LocalContext.current
    val store = Store.get(context)
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    // İpeksi gül-allık çapraz geçiş kartı: koyuda kadife gül-alacakaranlık, açıkta pastel allık sisi;
    // fısıltı gül kenar. Yazı onErrorContainer: her iki temada WCAG-AA'nın çok üstünde kontrast.
    val silk = Brush.linearGradient(
        if (dark) listOf(Color(0xFF2D1E27), Color(0xFF261D28), Color(0xFF1D1B28))
        else listOf(Color(0xFFFDF0F2), Color(0xFFFBF1F4), Color(0xFFF8F2F7)),
    )
    val fg = scheme.onErrorContainer
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        accent = SoftRose,
        brush = silk,
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TelemetryBeacon(color = next.glowAmber, active = true, size = 12.dp)
                Spacer(Modifier.width(10.dp))
                Icon(Icons.Rounded.WarningAmber, null, tint = fg, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.ready_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                    color = fg, modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.padding(top = 6.dp))
            Text(stringResource(R.string.ready_body), style = MaterialTheme.typography.bodyMedium, color = fg.copy(alpha = 0.9f))
            issues.forEach { issue ->
                HorizontalDivider(Modifier.padding(vertical = 12.dp), thickness = 0.8.dp, color = fg.copy(alpha = 0.10f))
                IssueRow(issue, context, store)
            }
        }
    }
}

@Composable
private fun IssueRow(issue: ReadinessIssue, context: Context, store: Store) {
    val oem = OemBackground.current(context)
    val (icon, title, desc) = when (issue) {
        ReadinessIssue.TWIN_THIS_COPY ->
            Triple(Icons.Rounded.ContentCopy, stringResource(R.string.ready_twin_this), stringResource(R.string.ready_twin_this_desc))
        ReadinessIssue.TWIN_OTHER_COPY ->
            Triple(Icons.Rounded.ContentCopy, stringResource(R.string.ready_twin_other), stringResource(R.string.ready_twin_other_desc))
        ReadinessIssue.NOTIFICATIONS_OFF ->
            Triple(Icons.Rounded.NotificationsOff, stringResource(R.string.ready_notifications), stringResource(R.string.ready_notifications_desc))
        ReadinessIssue.ALARM_CHANNEL_MUTED ->
            Triple(Icons.Rounded.NotificationsPaused, stringResource(R.string.ready_channel), stringResource(R.string.ready_channel_desc))
        ReadinessIssue.DND_TOTAL_SILENCE ->
            Triple(Icons.Rounded.DoNotDisturbOn, stringResource(R.string.ready_dnd), stringResource(R.string.ready_dnd_desc))
        ReadinessIssue.ALARM_VOLUME_LOW ->
            Triple(Icons.AutoMirrored.Rounded.VolumeOff, stringResource(R.string.ready_volume), stringResource(R.string.ready_volume_desc))
        ReadinessIssue.BATTERY_RESTRICTED ->
            Triple(Icons.Rounded.BatteryAlert, stringResource(R.string.ready_battery), stringResource(R.string.ready_battery_desc))
        ReadinessIssue.FULL_SCREEN_DENIED ->
            Triple(Icons.Rounded.Fullscreen, stringResource(R.string.ready_full_screen), stringResource(R.string.ready_full_screen_desc))
        ReadinessIssue.LOCK_SCREEN_POPUP_DENIED ->
            Triple(Icons.Rounded.ScreenLockPortrait, stringResource(R.string.ready_lock_popup), stringResource(R.string.ready_lock_popup_desc))
        ReadinessIssue.OVERLAY_DENIED ->
            Triple(Icons.Rounded.Layers, stringResource(R.string.perm_overlay), stringResource(R.string.perm_overlay_desc))
        ReadinessIssue.AUTOSTART_UNCONFIRMED ->
            Triple(Icons.Rounded.RestartAlt, stringResource(R.string.perm_autostart, oem?.label.orEmpty()), oem?.let { stringResource(it.hint) }.orEmpty())
    }
    val fg = MaterialTheme.colorScheme.onErrorContainer
    val dark = LocalDarkTheme.current
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(
                    Brush.radialGradient(listOf(SoftRose.copy(alpha = if (dark) 0.22f else 0.16f), SoftRose.copy(alpha = if (dark) 0.10f else 0.06f))),
                    CircleShape,
                )
                .border(0.85.dp, SoftRose.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = fg)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = fg.copy(alpha = 0.88f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                // Yumuşak mercan-gül geçişli "Düzelt" hapı: beyaz yazı her iki uçta ≥ 4.5:1 kontrastlı (WCAG-AA).
                val pill = CircleShape
                Row(
                    Modifier
                        .tvFocusRing(pill)
                        .heightIn(min = 48.dp)
                        .clip(pill)
                        .background(Brush.horizontalGradient(listOf(Color(0xFFC24A5E), Color(0xFFB0475E))), pill)
                        .border(0.85.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.Transparent)), pill)
                        .clickable(role = Role.Button) { fix(issue, context, store) }
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(
                            when (issue) {
                                ReadinessIssue.TWIN_THIS_COPY -> R.string.ready_twin_remove
                                ReadinessIssue.AUTOSTART_UNCONFIRMED, ReadinessIssue.TWIN_OTHER_COPY -> R.string.action_open_settings
                                else -> R.string.ready_fix
                            }
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = Brand.onAlarm,
                    )
                }
                // Üretici ayarının durumu okunamıyorsa kullanıcı yaptığını onaylar (Xiaomi'de okunur, onay gerekmez).
                if (issue == ReadinessIssue.AUTOSTART_UNCONFIRMED && XiaomiPermissions.autostart(context) == null) {
                    TextButton(onClick = { store.autostartConfirmed = true }, modifier = Modifier.tvFocusRing()) {
                        Text(stringResource(R.string.ready_done), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
                // İki kopya bilerek de kullanılabilir (her kopyada ayrı eWeLink hesabı): uyarı kalıcı olarak kapatılır.
                if (issue == ReadinessIssue.TWIN_THIS_COPY || issue == ReadinessIssue.TWIN_OTHER_COPY) {
                    TextButton(onClick = { store.twinAcknowledged = true }, modifier = Modifier.tvFocusRing()) {
                        Text(stringResource(R.string.ready_twin_keep), color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }
    }
}

/** Kart kenarı ve simge küresi için yumuşak gül tonu. */
private val SoftRose = Color(0xFFE38A96)

private fun fix(issue: ReadinessIssue, context: Context, store: Store) {
    when (issue) {
        ReadinessIssue.TWIN_THIS_COPY -> TwinCopies.openThisCopyInfo(context)
        ReadinessIssue.TWIN_OTHER_COPY -> TwinCopies.openDualAppSettings(context)
        ReadinessIssue.NOTIFICATIONS_OFF -> Actions.openNotificationSettings(context)
        ReadinessIssue.ALARM_CHANNEL_MUTED -> runCatching {
            context.startActivity(
                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .putExtra(Settings.EXTRA_CHANNEL_ID, Notifier.CH_ALARM)
            )
        }.onFailure { Actions.openNotificationSettings(context) }
        ReadinessIssue.DND_TOTAL_SILENCE -> runCatching { context.startActivity(Intent("android.settings.ZEN_MODE_SETTINGS")) }
            .onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS)) } }
        ReadinessIssue.ALARM_VOLUME_LOW -> store.alarmBoost = true
        ReadinessIssue.BATTERY_RESTRICTED -> Actions.requestBatteryExemption(context)
        ReadinessIssue.FULL_SCREEN_DENIED -> Actions.openFullScreenSettings(context)
        ReadinessIssue.LOCK_SCREEN_POPUP_DENIED -> XiaomiPermissions.openOtherPermissions(context)
        ReadinessIssue.OVERLAY_DENIED -> AlarmActivity.openOverlaySettings(context)
        ReadinessIssue.AUTOSTART_UNCONFIRMED -> OemBackground.current(context)?.open(context)
    }
}
