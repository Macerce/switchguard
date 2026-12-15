package com.macerce.switchguard.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.media3.common.util.UnstableApi
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay30
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.SgReplay
import androidx.media3.ui.PlayerView
import com.macerce.switchguard.R
import com.macerce.switchguard.api.CameraNet
import com.macerce.switchguard.core.CameraBrand
import com.macerce.switchguard.core.CameraConfig
import com.macerce.switchguard.core.CameraPlayback
import com.macerce.switchguard.core.CameraUrls
import com.macerce.switchguard.core.RecSegment
import com.macerce.switchguard.data.Store
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR

private fun dayStart(ms: Long): Long = Calendar.getInstance().apply {
    timeInMillis = ms; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/**
 * Kayıttan izleme (hafıza kartı, DVR/NVR, NAS): gün seçimi, kaydırılan zaman çizelgesi (kayıtlı aralıklar dolu), oynat/
 * duraklat, 30 sn geri/ileri, fotoğraf. Konuma gitmek akışı o saatten yeniden açar (tüm cihazlarda çalışan yol).
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun CameraPlaybackScreen(c: CameraConfig, landscape: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val pass = remember(c.id) { Store.get(context).cameraPass[c.id].orEmpty() }
    BackHandler(onBack = onBack)
    var day by rememberSaveable { mutableLongStateOf(dayStart(System.currentTimeMillis())) }
    var playStart by rememberSaveable { mutableLongStateOf(System.currentTimeMillis() - 10 * 60_000L) }
    var segments by remember(c.id, day) { mutableStateOf<List<RecSegment>?>(null) }
    var searchFailed by remember(c.id, day) { mutableStateOf(false) }
    var url by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var player by remember { mutableStateOf<ExoPlayer?>(null) }
    var view by remember { mutableStateOf<PlayerView?>(null) }
    var paused by remember { mutableStateOf(false) }
    var muted by rememberSaveable { mutableStateOf(true) }
    var now by remember { mutableLongStateOf(playStart) }
    var noRecording by remember { mutableStateOf(false) }
    var clipEnd by remember { mutableLongStateOf(0L) }
    var pickDate by remember { mutableStateOf(false) }
    val ov = rememberOverlay(landscape)

    // Günün kayıt listesi (destekleyen markalarda).
    LaunchedEffect(c, day) {
        if (!CameraPlayback.searchable(c)) { searchFailed = true; return@LaunchedEffect }
        CameraNet.recordings(c, pass, day, day + DAY - 1000).onSuccess { segments = it }.onFailure { searchFailed = true }
    }
    // Oynatılacak adres.
    LaunchedEffect(c, playStart, attempt, segments) {
        error = null; noRecording = false; paused = false
        val segs = segments
        val start = if (segs != null) CameraPlayback.nextRecorded(segs, playStart) else playStart
        if (segs != null && start == null) { url = null; noRecording = true; return@LaunchedEffect }
        val from = start ?: playStart
        if (from != playStart) { playStart = from; return@LaunchedEffect }
        url = null
        val end = minOf(from + 6 * HOUR, System.currentTimeMillis())
        val remote = CameraNet.useRemote(c)
        clipEnd = 0L
        if (c.brand == CameraBrand.SYNOLOGY && c.playbackUrl.isBlank()) {
            CameraNet.synoPlayback(c, pass, from).onSuccess { clip ->
                if (clip.startMs != from) { playStart = clip.startMs; return@LaunchedEffect }
                clipEnd = clip.endMs; url = clip.url
            }.onFailure { if (it is NoSuchElementException) noRecording = true else error = it.message ?: "Synology" }
            return@LaunchedEffect
        }
        url = if (c.brand == CameraBrand.ONVIF && c.playbackUrl.isBlank()) {
            CameraNet.onvifReplayUri(c, pass).fold(
                onSuccess = { u ->
                    val host = if (remote && c.remoteHost.isNotBlank()) c.remoteHost.trim() else c.host.trim()
                    val port = if (remote && c.remoteRtspPort > 0) c.remoteRtspPort else c.rtspPort
                    val full = CameraUrls.withAuth(CameraUrls.rebase(u, host, port, remote && c.remoteHost.isNotBlank()), c.user, pass)
                    SgReplay.register(full, CameraPlayback.onvifClock(from))
                    full
                },
                onFailure = { error = it.message ?: "ONVIF"; null },
            )
        } else CameraPlayback.url(c, pass, from, end, remote)
        if (url == null && error == null) error = res.getString(R.string.cam_playback_unsupported)
    }
    DisposableEffect(url) { val u = url; onDispose { if (u != null) SgReplay.unregister(u) } }
    // Oynatma saati: başlangıç + oynatıcının konumu.
    LaunchedEffect(player, playStart) {
        while (true) {
            val p = player
            if (p != null && p.isPlaying) now = playStart + p.currentPosition.coerceAtLeast(0)
            else if (p == null) now = playStart
            delay(500)
        }
    }
    LaunchedEffect(player, paused) { player?.let { if (paused) it.pause() else it.play() } }

    fun seek(ms: Long) {
        val t = ms.coerceAtMost(System.currentTimeMillis() - 5_000)
        if (dayStart(t) != day) day = dayStart(t)
        playStart = t; now = t; attempt++
    }

    val video: @Composable (Modifier) -> Unit = { m ->
        Box(m.background(Color.Black)) {
            if (url != null) CameraPlayer(url, muted, Modifier.fillMaxSize(), onError = { error = it }, onView = { view = it }, onPlayer = { player = it },
                // Synology kaydı dosya dosya: biten kaydın ardından sonrakine geç.
                onEnded = { if (clipEnd > 0) seek(clipEnd + 1_000) })
            Box(Modifier.fillMaxSize().pointerInput(landscape) { detectTapGestures { if (landscape) ov.toggle() } })
            val msg = when {
                noRecording -> stringResource(R.string.cam_no_recording)
                error != null -> stringResource(R.string.cam_error, error!!)
                else -> null
            }
            msg?.let {
                Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(it, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    if (error != null) TextButton(onClick = { error = null; attempt++ }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.cam_retry)) }
                }
            }
            Surface(Modifier.align(Alignment.TopEnd).padding(10.dp), shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.55f)) {
                Text(SimpleDateFormat("dd.MM.yyyy HH:mm:ss", LocalConfiguration.current.locales[0]).format(Date(now)), color = Color.White,
                    style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
            }
        }
    }
    val dateRow: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            IconButton(onClick = { seek(day - DAY + 12 * HOUR) }, modifier = Modifier.tvFocusRing()) {
                Icon(Icons.Rounded.ChevronLeft, stringResource(R.string.cam_prev_day), tint = Color.White)
            }
            TextButton(onClick = { pickDate = true }, modifier = Modifier.tvFocusRing()) {
                Text(SimpleDateFormat("EEE, d MMM yyyy", LocalConfiguration.current.locales[0]).format(Date(day)), color = Color.White)
            }
            IconButton(onClick = { if (day + DAY <= System.currentTimeMillis()) seek(day + DAY) }, enabled = day + DAY <= System.currentTimeMillis(),
                modifier = Modifier.tvFocusRing()) {
                Icon(Icons.Rounded.ChevronRight, stringResource(R.string.cam_next_day), tint = Color.White.copy(alpha = if (day + DAY <= System.currentTimeMillis()) 1f else 0.3f))
            }
        }
    }
    val controls: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { muted = !muted }, modifier = Modifier.tvFocusRing()) {
                Icon(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    stringResource(if (muted) R.string.cam_unmute else R.string.cam_mute), tint = Color.White)
            }
            IconButton(onClick = { seek(now - 30_000) }, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.Replay30, stringResource(R.string.cam_back_30), tint = Color.White) }
            IconButton(onClick = { paused = !paused }, modifier = Modifier.tvFocusRing()) {
                Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, stringResource(if (paused) R.string.cam_play else R.string.cam_pause),
                    tint = Color.White, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = { seek(now + 30_000) }, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.Forward30, stringResource(R.string.cam_fwd_30), tint = Color.White) }
            IconButton(onClick = {
                val bmp = (view?.videoSurfaceView as? TextureView)?.bitmap
                if (bmp != null && saveCameraImage(context, bmp, c.name)) Toast.makeText(context, res.getString(R.string.cam_snapshot_saved), Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.CameraAlt, stringResource(R.string.cam_snapshot_save), tint = Color.White) }
        }
    }
    val timeline: @Composable () -> Unit = {
        Timeline(now, day, segments, searchFailed, onSeek = { seek(it) })
    }

    if (pickDate) PlaybackDatePicker(day, onPick = { d -> pickDate = false; day = dayStart(d); seek(dayStart(d) + 12 * HOUR) }, onDismiss = { pickDate = false })

    if (landscape) Box(Modifier.fillMaxSize()) {
        video(Modifier.fillMaxSize())
        AnimatedVisibility(ov.visible, Modifier.align(Alignment.TopStart), enter = fadeIn(), exit = fadeOut()) {
            Row(Modifier.background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(bottomEnd = 12.dp)).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                BackButton(onBack); Text(c.name + " · " + stringResource(R.string.cam_playback), color = Color.White, style = MaterialTheme.typography.titleSmall)
            }
        }
        AnimatedVisibility(ov.visible, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
            Column(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 4.dp)) {
                dateRow(); timeline(); controls()
            }
        }
    } else Column(Modifier.fillMaxSize()) {
        AppTopBar(c.name + " · " + stringResource(R.string.cam_playback), small = true, navigationIcon = { BackButton(onBack) })
        video(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Spacer(Modifier.height(8.dp))
        dateRow()
        Box(Modifier.padding(horizontal = 12.dp)) { timeline() }
        Spacer(Modifier.height(8.dp))
        controls()
        Spacer(Modifier.weight(1f))
        Text(stringResource(if (searchFailed) R.string.cam_rec_unknown else R.string.cam_timeline_hint), style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.55f), modifier = Modifier.padding(16.dp))
    }
}

/**
 * Kaydırılan zaman çizelgesi: ortadaki çizgi oynatma anı. Sürükleyip bırakınca o saate gidilir. Kayıtlı aralıklar
 * vurgulu; liste alınamadıysa tüm gün nötr gösterilir. Ölçek: 1 sa / 6 sa / 24 sa.
 */
@Composable
private fun Timeline(now: Long, day: Long, segments: List<RecSegment>?, unknown: Boolean, onSeek: (Long) -> Unit) {
    var span by rememberSaveable { mutableLongStateOf(6 * HOUR) }
    var dragCenter by remember { mutableStateOf<Long?>(null) }
    val center = dragCenter ?: now
    val primary = MaterialTheme.colorScheme.primary
    val measurer = rememberTextMeasurer()
    val labelStyle = TextStyle(color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            for ((ms, label) in listOf(HOUR to R.string.cam_span_1h, 6 * HOUR to R.string.cam_span_6h, DAY to R.string.cam_span_24h)) {
                TextButton(onClick = { span = ms }, modifier = Modifier.tvFocusRing()) {
                    Text(stringResource(label), color = if (span == ms) primary else Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(56.dp).background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(8.dp))
            .pointerInput(span) {
                detectHorizontalDragGestures(
                    onDragStart = { dragCenter = now },
                    onDragEnd = { dragCenter?.let(onSeek); dragCenter = null },
                    onDragCancel = { dragCenter = null },
                ) { _, dx ->
                    val perPx = span.toFloat() / size.width
                    dragCenter = ((dragCenter ?: now) - (dx * perPx).toLong()).coerceAtMost(System.currentTimeMillis())
                }
            }
            .pointerInput(span, center) {
                detectTapGestures { o ->
                    val perPx = span.toFloat() / size.width
                    onSeek((center + ((o.x - size.width / 2f) * perPx).toLong()).coerceAtMost(System.currentTimeMillis()))
                }
            }) {
            val w = size.width
            val h = size.height
            val left = center - span / 2
            fun x(t: Long) = (t - left).toFloat() / span * w
            val barTop = h * 0.15f
            val barH = h * 0.45f
            // Kayıtlı aralıklar.
            if (segments != null) for (s in segments) {
                val a = x(s.startMs).coerceIn(0f, w); val b = x(s.endMs).coerceIn(0f, w)
                if (b > a) drawRect(primary.copy(alpha = 0.75f), Offset(a, barTop), Size(b - a, barH))
            } else if (unknown) drawRect(Color.White.copy(alpha = 0.12f), Offset(0f, barTop), Size(w, barH))
            // Gelecek koyu.
            val nowX = x(System.currentTimeMillis())
            if (nowX < w) drawRect(Color.Black.copy(alpha = 0.5f), Offset(nowX.coerceAtLeast(0f), 0f), Size(w - nowX.coerceAtLeast(0f), h))
            // Saat çizgileri.
            val step = when { span <= HOUR -> 10 * 60_000L; span <= 6 * HOUR -> HOUR; else -> 3 * HOUR }
            val tz = TimeZone.getDefault()
            var t = ((left + tz.getOffset(left)) / step + 1) * step - tz.getOffset(left)
            val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
            while (t < left + span) {
                val px = x(t)
                drawLine(Color.White.copy(alpha = 0.35f), Offset(px, barTop + barH), Offset(px, barTop + barH + 6f), strokeWidth = 1.5f)
                val text = measurer.measure(fmt.format(Date(t)), labelStyle)
                drawText(text, topLeft = Offset(px - text.size.width / 2f, barTop + barH + 8f))
                t += step
            }
            // Gün sınırı.
            listOf(day, day + DAY).forEach { d -> val px = x(d); if (px in 0f..w) drawLine(Color.White.copy(alpha = 0.5f), Offset(px, 0f), Offset(px, h), strokeWidth = 1f) }
            // Oynatma anı.
            drawLine(Color(0xFFFF5252), Offset(w / 2, 0f), Offset(w / 2, h), strokeWidth = 3f)
        }
        if (dragCenter != null) Text(SimpleDateFormat("dd.MM HH:mm:ss", LocalConfiguration.current.locales[0]).format(Date(center)), color = Color.White,
            style = MaterialTheme.typography.labelMedium, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackDatePicker(day: Long, onPick: (Long) -> Unit, onDismiss: () -> Unit) {
    // DatePicker UTC gece yarısı verir; yerel güne çevrilir.
    val utcDay = day + TimeZone.getDefault().getOffset(day)
    val state = rememberDatePickerState(initialSelectedDateMillis = utcDay)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { u ->
                    val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = u }
                    onPick(Calendar.getInstance().apply { clear(); set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)) }.timeInMillis)
                } ?: onDismiss()
            }, modifier = Modifier.tvFocusRing()) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    ) { DatePicker(state) }
}
