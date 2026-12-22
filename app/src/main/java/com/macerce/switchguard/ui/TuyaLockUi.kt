package com.macerce.switchguard.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.TextureView
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.ui.PlayerView
import com.macerce.switchguard.R
import com.macerce.switchguard.api.LockHistoryResult
import com.macerce.switchguard.api.TuyaClient
import com.macerce.switchguard.api.TuyaExpiredException
import com.macerce.switchguard.api.TuyaLockAsleepException
import com.macerce.switchguard.api.TuyaLockServiceException
import com.macerce.switchguard.api.TuyaLockUnsupportedException
import com.macerce.switchguard.api.TuyaTempPassword
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.LockEvent
import com.macerce.switchguard.core.LockMethod
import com.macerce.switchguard.core.LockRecord
import com.macerce.switchguard.core.TuyaFunction
import com.macerce.switchguard.core.TuyaLock
import com.macerce.switchguard.core.TuyaLockCapabilities
import com.macerce.switchguard.core.TuyaLockHistory
import com.macerce.switchguard.core.TuyaParser
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.theme.StatusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.text.DateFormat
import java.util.Date

// ------------------------------------------------------------------ metinler

@StringRes
fun LockMethod.label(): Int = when (this) {
    LockMethod.FINGERPRINT -> R.string.lock_m_fingerprint
    LockMethod.PASSWORD -> R.string.lock_m_password
    LockMethod.TEMPORARY -> R.string.lock_m_temporary
    LockMethod.DYNAMIC -> R.string.lock_m_dynamic
    LockMethod.CARD -> R.string.lock_m_card
    LockMethod.FACE -> R.string.lock_m_face
    LockMethod.HAND -> R.string.lock_m_hand
    LockMethod.FINGER_VEIN -> R.string.lock_m_finger_vein
    LockMethod.BLE -> R.string.lock_m_ble
    LockMethod.KEY -> R.string.lock_m_key
    LockMethod.REMOTE -> R.string.lock_m_remote
    LockMethod.DOUBLE -> R.string.lock_m_double
    LockMethod.INSIDE -> R.string.lock_m_inside
    LockMethod.LOCKED -> R.string.lock_m_locked
    LockMethod.UNLOCKED -> R.string.lock_m_unlocked
    LockMethod.DOORBELL -> R.string.lock_m_doorbell
    LockMethod.ALARM -> R.string.lock_m_alarm
    LockMethod.OTHER -> R.string.lock_m_other
}

/** Alarm / olay adı (alarm_lock değeri ya da hijack, doorbell ...) → metin kaynağı; bilinmiyorsa null. */
@StringRes
private fun alarmLabel(name: String): Int? = when (name.lowercase()) {
    "hijack" -> R.string.lock_a_hijack
    "pry" -> R.string.lock_a_pry
    "shock" -> R.string.lock_a_shock
    "too_hot" -> R.string.lock_a_too_hot
    "wrong_finger" -> R.string.lock_a_wrong_finger
    "wrong_password" -> R.string.lock_a_wrong_password
    "wrong_card" -> R.string.lock_a_wrong_card
    "wrong_face" -> R.string.lock_a_wrong_face
    "doorbell" -> R.string.lock_a_doorbell
    "stay", "stay_alarm" -> R.string.lock_a_stay
    "unclosed_time" -> R.string.lock_a_unclosed
    "low_battery" -> R.string.lock_a_low_battery
    "open_inside" -> R.string.lock_a_open_inside
    "unlock_request" -> R.string.lock_a_unlock_request
    "key_in" -> R.string.lock_a_key_in
    "tongue_bad", "tongue_not_out" -> R.string.lock_a_tongue
    "power_off" -> R.string.lock_a_power_off
    else -> null
}

private fun pretty(raw: String): String = raw.replace('_', ' ').trim().replaceFirstChar { it.uppercase() }

/** Bildirim ve olay günlüğü metni: "Ön kapı: Zorla açma girişimi". */
fun lockEventText(context: Context, event: LockEvent, deviceName: String): String {
    val what = alarmLabel(event.name)?.let { context.getString(it) }
        ?: if (event.name.startsWith("wrong_")) context.getString(R.string.lock_a_wrong_other) else pretty(event.name)
    val detail = if (event.code == "unlock_request") context.getString(R.string.lock_request_seconds, event.value.toIntOrNull() ?: 0) else null
    return listOfNotNull("$deviceName: $what", detail).joinToString(" · ")
}

private fun recordText(context: Context, r: LockRecord): String = when (r.code) {
    "alarm_lock", "hijack" -> alarmLabel(if (r.code == "hijack") "hijack" else r.value)?.let { context.getString(it) } ?: pretty(r.value)
    "doorbell" -> context.getString(R.string.lock_a_doorbell)
    "unlock_request" -> context.getString(R.string.lock_a_unlock_request)
    else -> context.getString(r.method.label())
}

@StringRes
private fun settingTitle(code: String): Int? = when (code) {
    "automatic_lock" -> R.string.lock_s_automatic_lock
    "auto_lock_time" -> R.string.lock_s_auto_lock_time
    "autolock_delay_level" -> R.string.lock_s_autolock_delay
    "photo_mode" -> R.string.lock_s_photo_mode
    "beep_volume" -> R.string.lock_s_beep_volume
    "sound_mode" -> R.string.lock_s_sound_mode
    "language" -> R.string.lock_s_language
    "do_not_disturb" -> R.string.lock_s_dnd
    "dormant_switch" -> R.string.lock_s_dormant
    "link_mode" -> R.string.lock_s_link_mode
    "message" -> R.string.lock_s_message
    "rtc_lock" -> R.string.lock_s_rtc_lock
    "special_function" -> R.string.lock_s_special_function
    "special_control" -> R.string.lock_s_special_control
    else -> null
}

@StringRes
private fun enumLabel(value: String): Int? = when (value.lowercase()) {
    "mute" -> R.string.lock_v_mute
    "low" -> R.string.lock_v_low
    "normal", "middle" -> R.string.lock_v_normal
    "high" -> R.string.lock_v_high
    "close", "off", "inactive" -> R.string.lock_v_off
    "power_save", "powersave", "save_power" -> R.string.lock_v_power_save
    "standard" -> R.string.lock_v_standard
    "security", "safe" -> R.string.lock_v_security
    "keep" -> R.string.lock_v_keep
    "sleep" -> R.string.lock_v_sleep
    else -> null
}

@Composable
private fun enumText(value: String): String = enumLabel(value)?.let { stringResource(it) }
    ?: value.removePrefix("ringtone_").let { if (it != value) stringResource(R.string.lock_v_ringtone, it.toIntOrNull()?.plus(1) ?: 0) else pretty(value) }

/** Kilit işleminin hatası → kullanıcıya açıklama. */
fun lockErrorText(context: Context, e: Throwable): String = when (e) {
    is TuyaLockServiceException -> context.getString(R.string.lock_err_service)
    is TuyaLockAsleepException -> context.getString(R.string.lock_err_asleep)
    is TuyaLockUnsupportedException -> context.getString(R.string.lock_err_unsupported)
    is TuyaExpiredException -> context.getString(R.string.tuya_expired)
    is IOException -> context.getString(R.string.lock_err_network)
    else -> context.getString(R.string.lock_err_generic, e.message.orEmpty())
}

private fun streamErrorText(context: Context, e: Throwable): String =
    if (e is TuyaLockServiceException) context.getString(R.string.lock_err_stream_service) else lockErrorText(context, e)

private fun time(t: Long): String = if (t <= 0) "" else DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(t))

// ------------------------------------------------------------------ fotoğraf önbelleği

/** Kilit fotoğrafları: önbellek/lock-photos/{cihaz}/{zaman}.jpg, cihaz başına son [KEEP]. */
private object LockPhotos {
    const val KEEP = 10
    fun dir(context: Context, deviceId: String) = File(photoCacheRoot(context), deviceId.filter { it.isLetterOrDigit() }).apply { mkdirs() }
    fun save(context: Context, deviceId: String, time: Long, bytes: ByteArray): File {
        val f = File(dir(context, deviceId), "${if (time > 0) time else System.currentTimeMillis()}.jpg")
        f.writeBytes(bytes)
        dir(context, deviceId).listFiles()?.sortedByDescending { it.name }?.drop(KEEP)?.forEach { it.delete() }
        return f
    }
    fun latest(context: Context, deviceId: String): File? = dir(context, deviceId).listFiles()?.maxByOrNull { it.name }
}

/** Görünümü saat yönünde [angle]° (0/90/180/270) döndürür; 90/270'de ölçü sınırlarını yer değiştirir. */
private fun Modifier.rotatedBox(angle: Int): Modifier {
    val norm = TuyaLockHistory.normalizeAngle(angle)
    if (norm == 0) return this
    return this.layout { measurable, constraints ->
        val swap = norm == 90 || norm == 270
        val childConstraints = if (swap) Constraints(
            minWidth = constraints.minHeight, maxWidth = constraints.maxHeight,
            minHeight = constraints.minWidth, maxHeight = constraints.maxWidth,
        ) else constraints
        val placeable = measurable.measure(childConstraints)
        val w = if (swap) placeable.height else placeable.width
        val h = if (swap) placeable.width else placeable.height
        layout(w, h) { placeable.place((w - placeable.width) / 2, (h - placeable.height) / 2) }
    }.graphicsLayer { rotationZ = norm.toFloat() }
}

// ------------------------------------------------------------------ bölüm

/**
 * Tuya akıllı kilidin cihaz sayfası bölümü: durum + Aç (onaylı) / Kilitle, kapıdan açma talebi şeridi, anlık fotoğraf,
 * kapı geçmişi, kilit ayarları ve şifreler. Her düğme ve ayar yalnız kilidin taranan yeteneklerinde varsa görünür.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TuyaLockSection(device: DeviceSnapshot) {
    if (!TuyaLock.isLock(device)) return
    val context = LocalContext.current
    val res = LocalResources.current
    val store = remember { Store.get(context) }
    val client = remember { TuyaClient(store) }
    val scope = rememberCoroutineScope()
    val state = device.lock

    var caps by remember(device.id) { mutableStateOf(client.cachedLockCapabilities(device.id, device.category)) }
    var scanning by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmUnlock by remember { mutableStateOf(false) }

    fun scan(force: Boolean) {
        scanning = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { client.lockCapabilities(device.id, device.category, force).second } }
            scanning = false
            r.onSuccess { caps = it }.onFailure { message = lockErrorText(context, it) }
        }
    }
    LaunchedEffect(device.id) { if (caps == null) scan(force = false) }

    /** Komuttan sonra kilidin durumunu buluttan tazeler (2.5, 6 ve 10. sn'de; beklenen durum gelince durur). */
    suspend fun refreshState(expectUnlocked: Boolean? = null) {
        for (wait in listOf(2500L, 3500L, 4000L)) {
            delay(wait)
            val values = withContext(Dispatchers.IO) { runCatching { client.getStatus(listOf(device.id))[device.id] }.getOrNull() } ?: continue
            var matched = false
            store.snapshots = store.snapshots.map { d ->
                if (d.id == device.id && d.cloud == Cloud.TUYA) {
                    TuyaParser.apply(d, values, client.scalesFor(d.id), now = 0).also { updated ->
                        if (expectUnlocked != null && updated.lock?.unlocked == expectUnlocked) matched = true
                    }
                } else d
            }
            if (matched) break
        }
    }

    fun run(tag: String, done: String?, expectUnlocked: Boolean? = null, block: () -> Unit) {
        busy = tag
        message = null
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching(block) }
            busy = null
            r.onSuccess { done?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }; refreshState(expectUnlocked) }
                .onFailure { message = lockErrorText(context, it) }
        }
    }

    fun unlock() {
        // Kilit uykudaysa bulut komutu gitmez: önce uyar (yine de denenir, kilit o an uyanmış olabilir).
        if (!device.online || state?.sleeping == true) message = res.getString(R.string.lock_err_asleep)
        run("unlock", res.getString(R.string.lock_unlock_sent), expectUnlocked = true) { client.lockApi().unlock(device.id) }
    }

    SectionTitle(stringResource(R.string.lock_section))
    SectionCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val unlocked = state?.unlocked
            Row(verticalAlignment = Alignment.CenterVertically) {
                HueIcon(
                    if (unlocked == true) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    if (unlocked == true) Hue.ORANGE else Hue.GREEN, size = 40.dp,
                )
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(
                        stringResource(
                            when (unlocked) {
                                true -> R.string.lock_state_unlocked
                                false -> R.string.lock_state_locked
                                null -> R.string.lock_state_unknown
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        stringResource(
                            when (state?.doorOpen) {
                                true -> R.string.lock_door_open
                                false -> R.string.lock_door_closed
                                null -> R.string.lock_door_unknown
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (scanning || busy != null) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                state?.battery?.let { Chip(Icons.Rounded.BatteryFull, stringResource(R.string.lock_battery, it), if (it <= 20) StatusColors.offline else null) }
                when {
                    state?.sleeping == true -> Chip(Icons.Rounded.Bedtime, stringResource(R.string.lock_sleeping))
                    else -> OnlineDot(device.online)
                }
                if (state?.reverseLock == true) Chip(Icons.Rounded.Lock, stringResource(R.string.lock_reverse))
                if (state?.antiLockOutside == true) Chip(Icons.Rounded.Lock, stringResource(R.string.lock_anti_outside))
            }
            state?.lastMethod?.let { m ->
                Text(
                    stringResource(R.string.lock_last_open, stringResource(LockMethod.of(m).label()), time(state.lastMethodAt)),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state?.unlockRequest?.let { seconds -> UnlockRequestStrip(seconds, enabled = busy == null) { confirmUnlock = true } }
            val c = caps
            val lockCaps = c ?: TuyaLockCapabilities(
                remoteUnlock = true, lockCode = null, photo = false, media = false, videoRequest = false,
                liveVideo = false, unlockRequest = false, settings = emptyList(), unlockMethods = emptyList(), sensors = emptySet(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (c == null || c.remoteUnlock) {
                    Button(
                        onClick = { confirmUnlock = true }, enabled = busy == null,
                        modifier = Modifier.weight(1f).tvFocusRing(RoundedCornerShape(20.dp)),
                    ) {
                        Icon(Icons.Rounded.LockOpen, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.lock_unlock))
                    }
                }
                if (c == null || c.remoteUnlock || c.lockCode != null) {
                    OutlinedButton(
                        onClick = {
                            if (!device.online || state?.sleeping == true) message = res.getString(R.string.lock_err_asleep)
                            run("lock", res.getString(R.string.lock_lock_sent), expectUnlocked = false) {
                                client.lockApi().lock(device.id, lockCaps)
                            }
                        },
                        enabled = busy == null, modifier = Modifier.weight(1f).tvFocusRing(RoundedCornerShape(20.dp)),
                    ) {
                        Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.lock_lock))
                    }
                }
            }
            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
    }

    val c = caps
    if (c != null && (c.liveVideo || c.photo || c.media)) LockPhotoCard(device, c, client)
    LockHistoryCard(device, client)
    if (c != null && c.settings.isNotEmpty()) LockSettingsCard(device, c, busy == null) { code, value ->
        run("set:$code", null) { client.lockApi().command(device.id, code, value) }
    }
    LockPasswordsCard(device, client)

    Box(Modifier.padding(top = 8.dp)) {
        SectionCard {
            InfoRow(
                Icons.Rounded.Refresh, stringResource(R.string.lock_rescan),
                stringResource(if (c == null) R.string.lock_rescan_none else R.string.lock_rescan_hint, c?.settings?.size ?: 0),
                modifier = Modifier.clickable(enabled = !scanning) { scan(force = true) },
            )
        }
    }

    if (confirmUnlock) AlertDialog(
        onDismissRequest = { confirmUnlock = false },
        icon = { Icon(Icons.Rounded.LockOpen, null) },
        title = { Text(stringResource(R.string.lock_confirm_title)) },
        text = { Text(stringResource(R.string.lock_confirm_body, device.name)) },
        confirmButton = {
            Button(
                onClick = { confirmUnlock = false; unlock() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.tvFocusRing(),
            ) { Text(stringResource(R.string.lock_unlock)) }
        },
        dismissButton = { TextButton(onClick = { confirmUnlock = false }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun Chip(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tint: Color? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(16.dp), tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = tint ?: MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Kapıdan uzaktan açma talebi: geri sayım + "Kilidi Aç" (onay penceresini açar). */
@Composable
private fun UnlockRequestStrip(seconds: Int, enabled: Boolean, onUnlock: () -> Unit) {
    var left by remember(seconds) { mutableIntStateOf(seconds) }
    LaunchedEffect(seconds) { while (left > 0) { delay(1000); left-- } }
    if (left <= 0) return
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.NotificationsActive, null, tint = MaterialTheme.colorScheme.onErrorContainer)
        Text(
            stringResource(R.string.lock_request_strip, left),
            Modifier.padding(start = 8.dp).weight(1f),
            color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(onClick = onUnlock, enabled = enabled, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.lock_unlock)) }
    }
}

// ------------------------------------------------------------------ kamera & fotoğraf

private val liveRotations = java.util.concurrent.ConcurrentHashMap<String, Int>()

@Composable
private fun LockPhotoCard(device: DeviceSnapshot, caps: TuyaLockCapabilities, client: TuyaClient) {
    val context = LocalContext.current
    val res = LocalResources.current
    val scope = rememberCoroutineScope()
    var image by remember(device.id) { mutableStateOf<ImageBitmap?>(null) }
    var file by remember(device.id) { mutableStateOf<File?>(null) }
    var capturedAt by remember(device.id) { mutableStateOf(0L) }
    var note by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }

    // Canlı kamera akışı ve canlıdan anlık kare alma durumu
    var liveActive by remember(device.id) { mutableStateOf(false) }
    var liveUrl by remember(device.id) { mutableStateOf<String?>(null) }
    var liveReady by remember(device.id) { mutableStateOf(false) }
    var liveError by remember(device.id) { mutableStateOf<String?>(null) }
    var liveMuted by remember(device.id) { mutableStateOf(true) }
    var liveFull by remember(device.id) { mutableStateOf(false) }
    var liveRotation by remember(device.id) { mutableIntStateOf(liveRotations[device.id] ?: 0) }
    var liveHandle by remember(device.id) { mutableStateOf<LiveHandle?>(null) }

    var capturingLive by remember(device.id) { mutableStateOf(false) }
    var captureUrl by remember(device.id) { mutableStateOf<String?>(null) }
    var captureReady by remember(device.id) { mutableStateOf(false) }
    var captureHandle by remember(device.id) { mutableStateOf<LiveHandle?>(null) }

    fun show(f: File) {
        decodePhoto(f)?.let { image = it; file = f; capturedAt = f.nameWithoutExtension.toLongOrNull() ?: 0 }
    }

    fun rotateStoredPhoto() {
        val f = file ?: return
        scope.launch {
            val updated = withContext(Dispatchers.IO) {
                runCatching {
                    val rotated = rotateJpeg(f.readBytes(), 90)
                    f.writeBytes(rotated)
                    f
                }.getOrNull()
            }
            updated?.let(::show)
        }
    }

    fun stopLive() {
        liveActive = false; liveUrl = null; liveReady = false; liveError = null; liveFull = false; liveHandle = null
    }

    fun startLive() {
        capturingLive = false; captureUrl = null; captureReady = false; captureHandle = null
        liveActive = true; liveReady = false; liveError = null; note = null
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { client.lockApi().liveStreamUrl(device.id, "hls") } }
            r.onSuccess { if (liveActive) liveUrl = it }
                .onFailure {
                    liveError = streamErrorText(context, it)
                    if (it is TuyaLockServiceException || it is TuyaLockUnsupportedException) liveActive = false
                }
        }
    }

    fun grabAndSave(handle: LiveHandle?, toastOnSuccess: Boolean = true): Boolean {
        val h = handle ?: return false
        val shot = grabLiveShot(h) ?: return false
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                encodeShotJpeg(shot, liveRotation)?.let { LockPhotos.save(context, device.id, System.currentTimeMillis(), it) }
            }
            if (saved != null) {
                show(saved); note = null
                if (toastOnSuccess) Toast.makeText(context, R.string.lock_live_captured, Toast.LENGTH_SHORT).show()
            } else {
                note = res.getString(R.string.lock_live_capture_failed)
            }
        }
        return true
    }

    fun startLiveCapture() {
        if (liveActive && liveReady && grabAndSave(liveHandle)) return
        capturingLive = true; captureUrl = null; captureReady = false; captureHandle = null
        note = res.getString(R.string.lock_live_capturing)
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { client.lockApi().liveStreamUrl(device.id, "hls") } }
            r.onSuccess { if (capturingLive) captureUrl = it }
                .onFailure { capturingLive = false; note = streamErrorText(context, it) }
        }
    }

    // Tek seferlik canlı kare alma: ilk kare çizilince kısa settle süresi bekleyip kareyi alır ve akışı kapatır.
    LaunchedEffect(capturingLive, captureReady, captureUrl) {
        if (!capturingLive || !captureReady || captureUrl == null) return@LaunchedEffect
        delay(450)
        val shot = captureHandle?.let(::grabLiveShot)
        if (shot != null) {
            val saved = withContext(Dispatchers.IO) {
                encodeShotJpeg(shot, liveRotation)?.let { LockPhotos.save(context, device.id, System.currentTimeMillis(), it) }
            }
            if (saved != null) {
                show(saved); note = null
                Toast.makeText(context, R.string.lock_live_captured, Toast.LENGTH_SHORT).show()
            } else {
                note = res.getString(R.string.lock_live_capture_failed)
            }
        } else {
            note = res.getString(R.string.lock_live_capture_failed)
        }
        capturingLive = false; captureUrl = null; captureReady = false; captureHandle = null
    }
    LaunchedEffect(capturingLive) {
        if (!capturingLive) return@LaunchedEffect
        delay(15_000)
        if (capturingLive) {
            capturingLive = false; captureUrl = null; captureReady = false; captureHandle = null
            note = res.getString(R.string.lock_live_capture_failed)
        }
    }

    /** Son bulut fotoğrafını getirir; daha güncel yerel görüntü varsa eski bulut olayıyla ezmez. */
    suspend fun fetch(newerThan: Long = 0, forceCloud: Boolean = false): Boolean {
        val prevAt = capturedAt
        val hadImage = image != null
        val r = withContext(Dispatchers.IO) {
            runCatching {
                val cap = client.lockApi().latestCapture(device.id) ?: return@runCatching null
                if (newerThan > 0 && cap.time in 1..newerThan) return@runCatching null
                if (newerThan == 0L && !forceCloud && hadImage && cap.time in 1..prevAt) return@runCatching null
                val raw = cap.files.firstNotNullOfOrNull { ref -> runCatching { client.lockApi().image(ref) }.getOrNull() }
                val bytes = raw?.let { rotateJpeg(it, cap.angle) }
                cap.time to bytes?.let { LockPhotos.save(context, device.id, cap.time, it) }
            }
        }
        r.onFailure { note = lockErrorText(context, it) }
        val (t, f) = r.getOrNull() ?: return false
        if (f != null) { show(f); note = null } else if (!hadImage || forceCloud) {
            if (t > prevAt) capturedAt = t
            note = res.getString(R.string.lock_photo_unavailable)
        }
        return f != null || t > newerThan
    }

    LaunchedEffect(device.id) {
        LockPhotos.latest(context, device.id)?.let(::show)
        loading = true; fetch(); loading = false
    }

    SectionTitle(stringResource(if (caps.liveVideo) R.string.lock_camera_section else R.string.lock_photo_section))
    SectionCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val aspect = if ((liveActive || capturingLive) && liveRotation % 180 == 90) 3f / 4f else 16f / 9f
            when {
                liveActive -> {
                    Box(
                        Modifier.fillMaxWidth().heightIn(max = 460.dp).aspectRatio(aspect)
                            .clip(RoundedCornerShape(18.dp)).background(Color.Black),
                    ) {
                        val url = liveUrl
                        if (!liveFull && url != null) {
                            LockLivePlayer(
                                url = url, muted = liveMuted, rotation = liveRotation,
                                modifier = Modifier.fillMaxSize(),
                                onState = { ready, err ->
                                    liveReady = ready
                                    if (err != null) liveError = err else if (ready) liveError = null
                                },
                                onHandle = { liveHandle = it },
                            )
                        }
                        if (!liveReady && liveError == null) {
                            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(stringResource(R.string.lock_live_connecting), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        liveError?.let { err ->
                            Column(Modifier.align(Alignment.Center).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(err, color = Color.White, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(8.dp))
                                TextButton(onClick = { startLive() }) {
                                    Text(stringResource(R.string.lock_live_retry), color = Color.White)
                                }
                            }
                        }
                        Row(
                            Modifier.align(Alignment.TopEnd).padding(8.dp)
                                .clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.5f)),
                        ) {
                            if (LIVE_AUDIO_SUPPORTED) {
                                IconButton(onClick = { liveMuted = !liveMuted }, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        if (liveMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        stringResource(if (liveMuted) R.string.lock_live_unmute else R.string.lock_live_mute),
                                        tint = Color.White, modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    liveRotation = (liveRotation + 90) % 360
                                    liveRotations[device.id] = liveRotation
                                },
                                modifier = Modifier.size(36.dp),
                            ) { Icon(Icons.AutoMirrored.Rounded.RotateRight, stringResource(R.string.lock_photo_rotate), tint = Color.White, modifier = Modifier.size(18.dp)) }
                            IconButton(
                                onClick = { grabAndSave(liveHandle) },
                                enabled = liveReady, modifier = Modifier.size(36.dp),
                            ) { Icon(Icons.Rounded.CameraAlt, stringResource(R.string.lock_live_capture), tint = Color.White, modifier = Modifier.size(18.dp)) }
                            IconButton(onClick = { liveFull = true }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Fullscreen, stringResource(R.string.lock_live_fullscreen), tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                capturingLive -> {
                    Box(
                        Modifier.fillMaxWidth().heightIn(max = 460.dp).aspectRatio(aspect)
                            .clip(RoundedCornerShape(18.dp)).background(Color.Black),
                    ) {
                        captureUrl?.let { url ->
                            LockLivePlayer(
                                url = url, muted = true, rotation = liveRotation,
                                modifier = Modifier.fillMaxSize(),
                                onState = { ready, err ->
                                    if (ready) captureReady = true
                                    if (err != null) {
                                        capturingLive = false; captureUrl = null; note = err
                                    }
                                },
                                onHandle = { captureHandle = it },
                            )
                        }
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(stringResource(R.string.lock_live_capturing), color = Color.White, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                else -> {
                    val img = image
                    if (img != null) {
                        val imgAspect = (img.width.toFloat() / img.height.coerceAtLeast(1)).coerceIn(0.75f, 1.8f)
                        Box(Modifier.fillMaxWidth().heightIn(max = 440.dp).clip(RoundedCornerShape(18.dp)).background(Color.Black)) {
                            Image(
                                img, contentDescription = stringResource(R.string.lock_photo_section),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().aspectRatio(imgAspect).clickable { full = true },
                            )
                            IconButton(
                                onClick = { rotateStoredPhoto() },
                                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(34.dp)
                                    .clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)),
                            ) { Icon(Icons.AutoMirrored.Rounded.RotateRight, stringResource(R.string.lock_photo_rotate), tint = Color.White, modifier = Modifier.size(18.dp)) }
                        }
                    } else {
                        Text(
                            stringResource(if (loading) R.string.lock_photo_loading else R.string.lock_photo_none),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (capturedAt > 0 && !liveActive) Text(stringResource(R.string.lock_photo_time, time(capturedAt)), style = MaterialTheme.typography.bodySmall)
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (caps.liveVideo) {
                if (liveActive) {
                    FilledTonalButton(
                        onClick = { stopLive() },
                        modifier = Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(20.dp)),
                    ) {
                        Icon(Icons.Rounded.VideocamOff, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.lock_live_stop))
                    }
                } else {
                    Button(
                        enabled = !loading && !capturingLive,
                        onClick = { startLive() },
                        modifier = Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(20.dp)),
                    ) {
                        Icon(Icons.Rounded.Videocam, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.lock_live_start))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (caps.photo || caps.liveVideo) {
                    val photoBtnAction: () -> Unit = {
                        if (caps.photo) {
                            loading = true
                            scope.launch {
                                val before = capturedAt
                                val sent = withContext(Dispatchers.IO) { runCatching { client.lockApi().takePhoto(device.id) } }
                                sent.onFailure {
                                    if (caps.liveVideo) startLiveCapture() else note = lockErrorText(context, it)
                                }
                                var got = false
                                if (sent.isSuccess) {
                                    var last = 0L
                                    for (at in listOf(2000L, 5000L, 9000L)) {
                                        delay(at - last); last = at
                                        if (fetch(newerThan = before)) { got = true; break }
                                    }
                                    if (!got && caps.liveVideo) startLiveCapture()
                                }
                                loading = false
                            }
                        } else {
                            startLiveCapture()
                        }
                    }
                    if (caps.liveVideo) {
                        OutlinedButton(
                            enabled = !loading && !capturingLive && (!liveActive || liveReady),
                            onClick = photoBtnAction,
                            modifier = Modifier.weight(1f).tvFocusRing(RoundedCornerShape(20.dp)),
                        ) {
                            Icon(Icons.Rounded.CameraAlt, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                            Text(stringResource(if (liveActive) R.string.lock_live_capture else R.string.lock_photo_take))
                        }
                    } else {
                        Button(
                            enabled = !loading && !capturingLive,
                            onClick = photoBtnAction,
                            modifier = Modifier.weight(1f).tvFocusRing(RoundedCornerShape(20.dp)),
                        ) {
                            Icon(Icons.Rounded.CameraAlt, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.lock_photo_take))
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                OutlinedButton(
                    enabled = !loading && !capturingLive,
                    onClick = { loading = true; scope.launch { fetch(forceCloud = true); loading = false } },
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(20.dp)),
                ) { Icon(Icons.Rounded.Refresh, stringResource(R.string.lock_photo_refresh)) }
            }
        }
    }

    val liveU = liveUrl
    if (liveFull && liveActive && liveU != null) LiveDialog(onDismiss = { liveFull = false }) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            LockLivePlayer(
                url = liveU, muted = liveMuted, rotation = liveRotation,
                modifier = Modifier.fillMaxSize(),
                onState = { ready, err ->
                    liveReady = ready
                    if (err != null) liveError = err else if (ready) liveError = null
                },
                onHandle = { liveHandle = it },
            )
            if (!liveReady && liveError == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            }
            liveError?.let { err ->
                Column(Modifier.align(Alignment.Center).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(err, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { startLive() }) { Text(stringResource(R.string.lock_live_retry), color = Color.White) }
                }
            }
            Row(Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                if (LIVE_AUDIO_SUPPORTED) {
                    IconButton(onClick = { liveMuted = !liveMuted }) {
                        Icon(
                            if (liveMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            stringResource(if (liveMuted) R.string.lock_live_unmute else R.string.lock_live_mute), tint = Color.White,
                        )
                    }
                }
                IconButton(onClick = {
                    liveRotation = (liveRotation + 90) % 360
                    liveRotations[device.id] = liveRotation
                }) { Icon(Icons.AutoMirrored.Rounded.RotateRight, stringResource(R.string.lock_photo_rotate), tint = Color.White) }
                IconButton(onClick = { grabAndSave(liveHandle) }, enabled = liveReady) {
                    Icon(Icons.Rounded.CameraAlt, stringResource(R.string.lock_live_capture), tint = Color.White)
                }
                IconButton(onClick = { liveFull = false }) { Icon(Icons.Rounded.Close, stringResource(R.string.action_close), tint = Color.White) }
            }
        }
    }

    val img = image
    val f = file
    if (full && img != null) PhotoDialog(onDismiss = { full = false }) {
        var zoom by remember { mutableFloatStateOf(1f) }
        var panX by remember { mutableFloatStateOf(0f) }
        var panY by remember { mutableFloatStateOf(0f) }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            Image(
                img, null, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, z, _ ->
                            zoom = (zoom * z).coerceIn(1f, 6f)
                            panX += pan.x; panY += pan.y
                        }
                    }
                    .graphicsLayer(scaleX = zoom, scaleY = zoom, translationX = panX, translationY = panY),
            )
            Row(Modifier.align(Alignment.TopEnd).padding(12.dp)) {
                IconButton(onClick = { rotateStoredPhoto() }) { Icon(Icons.AutoMirrored.Rounded.RotateRight, stringResource(R.string.lock_photo_rotate), tint = Color.White) }
                if (f != null) {
                    IconButton(onClick = { savePhoto(context, f) }) { Icon(Icons.Rounded.Download, stringResource(R.string.lock_photo_save), tint = Color.White) }
                    IconButton(onClick = { sharePhoto(context, f) }) { Icon(Icons.Rounded.Share, stringResource(R.string.lock_photo_share), tint = Color.White) }
                }
                IconButton(onClick = { full = false }) { Icon(Icons.Rounded.Close, stringResource(R.string.action_close), tint = Color.White) }
            }
            if (capturedAt > 0) Text(
                time(capturedAt), color = Color.White, fontSize = 13.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
            )
        }
    }
}

// ------------------------------------------------------------------ geçmiş

@Composable
private fun LockHistoryCard(device: DeviceSnapshot, client: TuyaClient) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember(device.id) { mutableStateOf<LockHistoryResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var showAll by remember { mutableStateOf(false) }

    fun load() {
        loading = true
        scope.launch {
            val now = System.currentTimeMillis()
            val r = withContext(Dispatchers.IO) { runCatching { client.lockApi().history(device.id, now - 7L * 86_400_000, now) } }
            loading = false
            r.onSuccess { result = it; error = null }.onFailure { error = lockErrorText(context, it) }
        }
    }
    LaunchedEffect(device.id) { load() }

    SectionTitle(stringResource(R.string.lock_history_section))
    SectionCard {
        val records = result?.records.orEmpty()
        when {
            loading && result == null -> Text(stringResource(R.string.lock_history_loading), Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            error != null && result == null -> Text(error.orEmpty(), Modifier.padding(20.dp), color = MaterialTheme.colorScheme.error)
            records.isEmpty() -> Text(stringResource(R.string.lock_history_empty), Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> (if (showAll) records else records.take(8)).forEachIndexed { i, r ->
                if (i > 0) RowDivider(56.dp)
                val critical = r.code == "hijack" || (r.code == "alarm_lock" && com.macerce.switchguard.core.TuyaLockEvents.severity(r.value) == com.macerce.switchguard.core.LockSeverity.CRITICAL)
                InfoRow(
                    when (r.method) {
                        LockMethod.LOCKED -> Icons.Rounded.Lock
                        LockMethod.ALARM -> Icons.Rounded.NotificationsActive
                        LockMethod.DOORBELL -> Icons.Rounded.NotificationsActive
                        LockMethod.INSIDE -> Icons.Rounded.DoorFront
                        else -> Icons.Rounded.LockOpen
                    },
                    recordText(context, r) + (r.user?.let { " · $it" } ?: ""),
                    time(r.time),
                    trailing = if (critical) ({ Text("!", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }) else null,
                )
            }
        }
        if (result?.lockService == false && records.isNotEmpty()) {
            Text(
                stringResource(R.string.lock_history_fallback), Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(Modifier.padding(horizontal = 8.dp)) {
            if (records.size > 8) TextButton(onClick = { showAll = !showAll }, modifier = Modifier.tvFocusRing()) {
                Text(stringResource(if (showAll) R.string.lock_history_less else R.string.lock_history_more))
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { load() }, enabled = !loading, modifier = Modifier.tvFocusRing()) {
                Icon(Icons.Rounded.History, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.lock_history_refresh))
            }
        }
    }
}

// ------------------------------------------------------------------ ayarlar

@Composable
private fun LockSettingsCard(device: DeviceSnapshot, caps: TuyaLockCapabilities, enabled: Boolean, send: (String, Any) -> Unit) {
    val values = device.lock?.values.orEmpty()
    SectionTitle(stringResource(R.string.lock_settings_section))
    SectionCard {
        caps.settings.forEachIndexed { i, f ->
            if (i > 0) RowDivider(56.dp)
            SettingRow(f, values[f.code], enabled, send)
        }
    }
}

@Composable
private fun SettingRow(f: TuyaFunction, current: String?, enabled: Boolean, send: (String, Any) -> Unit) {
    val title = settingTitle(f.code)?.let { stringResource(it) } ?: pretty(f.code)
    val icon = when (f.code) {
        "automatic_lock", "auto_lock_time", "autolock_delay_level", "rtc_lock" -> Icons.Rounded.Lock
        "photo_mode" -> Icons.Rounded.CameraAlt
        "dormant_switch", "link_mode", "do_not_disturb" -> Icons.Rounded.Bedtime
        "beep_volume", "sound_mode", "language", "message" -> Icons.Rounded.NotificationsActive
        else -> Icons.Rounded.Tune
    }
    when {
        f.isBoolean -> {
            var on by remember(current) { mutableStateOf(current.equals("true", true)) }
            InfoRow(icon, title, trailing = {
                Switch(checked = on, enabled = enabled, onCheckedChange = { on = it; send(f.code, it) }, modifier = Modifier.tvFocusRing())
            })
        }
        f.isEnum && f.range.isNotEmpty() -> {
            val labels = f.range.associateWith { enumText(it) }
            if (f.range.size <= 4 && labels.values.all { it.length <= 9 }) {
                var picked by remember(current) { mutableStateOf(current ?: f.range.first()) }
                CapsuleChoiceRow(icon, title, labels.values.maxOf { it.length }) { m ->
                    CapsulePicker(f.range, picked, { picked = it; send(f.code, it) }, { labels[it].orEmpty() }, m, enabled = enabled)
                }
            } else {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Picker(title, f.range, current?.takeIf { it in f.range }, { labels[it].orEmpty() }) { send(f.code, it) }
                }
            }
        }
        f.isInteger && f.min != null && f.max != null && f.max > f.min -> {
            val step = (f.step ?: 1).coerceAtLeast(1)
            val start = current?.toDoubleOrNull()?.toFloat() ?: f.min.toFloat()
            var v by remember(current) { mutableFloatStateOf(start.coerceIn(f.min.toFloat(), f.max.toFloat())) }
            val steps = (((f.max - f.min) / step) - 1).toInt().coerceIn(0, 200)
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    Text(title, Modifier.padding(start = 12.dp).weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(listOf(scaled(v.toLong(), f.scale), f.unit).filter { it.isNotEmpty() }.joinToString(" "), style = MaterialTheme.typography.labelLarge)
                }
                Slider(
                    value = v, enabled = enabled, valueRange = f.min.toFloat()..f.max.toFloat(), steps = steps,
                    onValueChange = { v = it },
                    onValueChangeFinished = { send(f.code, (Math.round((v - f.min) / step) * step + f.min).coerceIn(f.min, f.max)) },
                )
            }
        }
    }
}

private fun scaled(raw: Long, scale: Int): String =
    if (scale <= 0) raw.toString() else (raw / Math.pow(10.0, scale.toDouble())).toString()

// ------------------------------------------------------------------ şifreler

@Composable
private fun LockPasswordsCard(device: DeviceSnapshot, client: TuyaClient) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dynamic by remember { mutableStateOf<String?>(null) }
    var temps by remember(device.id) { mutableStateOf<List<TuyaTempPassword>?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<TuyaTempPassword?>(null) }

    fun <T> io(block: () -> T, ok: (T) -> Unit) {
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching(block) }
            busy = false
            r.onSuccess(ok).onFailure { info = lockErrorText(context, it) }
        }
    }
    LaunchedEffect(device.id) { io({ client.lockApi().tempPasswords(device.id) }) { temps = it } }

    SectionTitle(stringResource(R.string.lock_passwords_section))
    SectionCard {
        InfoRow(
            Icons.Rounded.Key, stringResource(R.string.lock_dynamic_title), stringResource(R.string.lock_dynamic_hint),
            modifier = Modifier.clickable(enabled = !busy) { io({ client.lockApi().dynamicPassword(device.id) }) { dynamic = it } },
        )
        RowDivider(56.dp)
        InfoRow(
            Icons.Rounded.Password, stringResource(R.string.lock_temp_add), stringResource(R.string.lock_temp_hint),
            modifier = Modifier.clickable(enabled = !busy) { creating = true },
        )
        temps.orEmpty().forEach { p ->
            RowDivider(56.dp)
            InfoRow(
                Icons.Rounded.Password, p.name.ifEmpty { p.id },
                stringResource(R.string.lock_temp_range, time(p.effective), time(p.invalid)),
                trailing = {
                    IconButton(onClick = { deleting = p }, enabled = !busy, modifier = Modifier.tvFocusRing()) {
                        Icon(Icons.Rounded.Delete, stringResource(R.string.lock_temp_delete))
                    }
                },
            )
        }
        info?.let { Text(it, Modifier.padding(16.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }

    dynamic?.let { code ->
        AlertDialog(
            onDismissRequest = { dynamic = null },
            title = { Text(stringResource(R.string.lock_dynamic_title)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(code, fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.lock_dynamic_valid), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    copyText(context, code)
                    Toast.makeText(context, R.string.lock_copied, Toast.LENGTH_SHORT).show()
                }, modifier = Modifier.tvFocusRing()) {
                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.lock_copy))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    shareText(context, code)
                }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.lock_photo_share)) }
            },
        )
    }

    if (creating) TempPasswordDialog(onDismiss = { creating = false }) { name, pin, hours ->
        creating = false
        val now = System.currentTimeMillis()
        io({
            client.lockApi().createTempPassword(device.id, name, pin, now, now + hours * 3_600_000L)
            client.lockApi().tempPasswords(device.id)
        }) { temps = it; Toast.makeText(context, R.string.lock_temp_created, Toast.LENGTH_SHORT).show() }
    }

    deleting?.let { p ->
        ConfirmDialog(
            title = stringResource(R.string.lock_temp_delete),
            body = stringResource(R.string.lock_temp_delete_body, p.name.ifEmpty { p.id }),
            confirm = stringResource(R.string.lock_temp_delete),
            onConfirm = { io({ client.lockApi().deleteTempPassword(device.id, p.id); client.lockApi().tempPasswords(device.id) }) { temps = it } },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun TempPasswordDialog(onDismiss: () -> Unit, onCreate: (String, String, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var hours by remember { mutableStateOf("24") }
    val valid = name.isNotBlank() && pin.length in 6..10 && pin.all { it.isDigit() } && (hours.toIntOrNull() ?: 0) in 1..8760
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.lock_temp_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(20) }, label = { Text(stringResource(R.string.lock_temp_name)) }, singleLine = true)
                OutlinedTextField(
                    pin, { pin = it.filter(Char::isDigit).take(10) }, label = { Text(stringResource(R.string.lock_temp_pin)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                OutlinedTextField(
                    hours, { hours = it.filter(Char::isDigit).take(4) }, label = { Text(stringResource(R.string.lock_temp_hours)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name.trim(), pin, hours.toInt()) }, enabled = valid, modifier = Modifier.tvFocusRing()) {
                Text(stringResource(R.string.lock_temp_create))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ================================================================== platform (masaüstünde bu bölüm değişir)

private const val LIVE_AUDIO_SUPPORTED = true

private class LiveHandle { @Volatile var view: PlayerView? = null }

@OptIn(UnstableApi::class)
@Composable
private fun LockLivePlayer(
    url: String,
    muted: Boolean,
    rotation: Int,
    modifier: Modifier = Modifier,
    onState: (ready: Boolean, error: String?) -> Unit,
    onHandle: (LiveHandle?) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val handle = remember(url) { LiveHandle() }
    val player = remember(url) {
        val ds = DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(1_500, 8_000, 500, 1_000).build())
            .build().apply {
                setMediaSource(HlsMediaSource.Factory(ds).setAllowChunklessPreparation(true).createMediaSource(MediaItem.fromUri(Uri.parse(url))))
                playWhenReady = true
                prepare()
            }
    }
    LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { onState(true, null) }
            override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) onState(true, null) }
            override fun onPlayerError(error: PlaybackException) {
                onState(false, error.errorCodeName.removePrefix("ERROR_CODE_"))
            }
        }
        player.addListener(listener)
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_STOP -> player.stop()
                Lifecycle.Event.ON_START -> if (player.playbackState == Player.STATE_IDLE) { player.prepare(); player.play() }
                else -> {}
            }
        }
        lifecycle.addObserver(obs)
        onHandle(handle)
        onDispose { onHandle(null); lifecycle.removeObserver(obs); player.removeListener(listener); player.release() }
    }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx -> (LayoutInflater.from(ctx).inflate(R.layout.lock_player, null) as PlayerView).also { handle.view = it } },
            update = { it.player = player; handle.view = it },
            modifier = Modifier.fillMaxSize().rotatedBox(rotation),
        )
    }
}

@OptIn(UnstableApi::class)
private fun grabLiveShot(handle: LiveHandle): Any? = (handle.view?.videoSurfaceView as? TextureView)?.bitmap

private fun encodeShotJpeg(shot: Any, rotation: Int): ByteArray? {
    val src = shot as? Bitmap ?: return null
    if (src.width <= 0 || src.height <= 0) return null
    val norm = TuyaLockHistory.normalizeAngle(rotation)
    val bmp = if (norm == 0) src else {
        val m = Matrix().apply { postRotate(norm.toFloat()) }
        Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true).also { src.recycle() }
    }
    return ByteArrayOutputStream().use { out ->
        bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
        bmp.recycle()
        out.toByteArray()
    }
}

private fun rotateJpeg(bytes: ByteArray, angle: Int): ByteArray {
    val norm = TuyaLockHistory.normalizeAngle(angle)
    if (norm == 0) return bytes
    val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
    val m = Matrix().apply { postRotate(norm.toFloat()) }
    val dst = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    src.recycle()
    return ByteArrayOutputStream().use { out ->
        dst.compress(Bitmap.CompressFormat.JPEG, 92, out)
        dst.recycle()
        out.toByteArray()
    }
}

/** Kilit fotoğraflarının önbellek kökü (FileProvider "exports" altında: paylaşılabilsin). */
private fun photoCacheRoot(context: Context): File = File(context.cacheDir, "exports/lock-photos")

private fun decodePhoto(f: File): ImageBitmap? = BitmapFactory.decodeFile(f.path)?.asImageBitmap()

private fun copyText(context: Context, text: String) =
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("code", text))

private fun shareText(context: Context, text: String) = context.startActivity(
    Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
)

/** Tam ekran fotoğraf penceresi. */
@Composable
private fun PhotoDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) =
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) { content() }

/** Tam ekran canlı akış penceresi. */
@Composable
private fun LiveDialog(onDismiss: () -> Unit, content: @Composable () -> Unit) =
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) { content() }

private fun sharePhoto(context: Context, f: File) {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
    val send = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun savePhoto(context: Context, f: File) {
    val ok = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "SwitchGuard-lock-${f.nameWithoutExtension}.jpg")
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SwitchGuard")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("insert")
            context.contentResolver.openOutputStream(uri)?.use { it.write(f.readBytes()) } ?: error("open")
        } else {
            sharePhoto(context, f)
        }
    }.isSuccess
    Toast.makeText(context, if (ok) R.string.lock_photo_saved else R.string.lock_photo_save_failed, Toast.LENGTH_SHORT).show()
}
