package com.macerce.switchguard.ui

import androidx.media3.common.util.UnstableApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.MoreVert
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.view.TextureView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.ui.PlayerView
import com.macerce.switchguard.R
import com.macerce.switchguard.api.CameraNet
import com.macerce.switchguard.core.CameraConfig
import com.macerce.switchguard.core.CameraPlayback
import com.macerce.switchguard.core.CameraUrls
import com.macerce.switchguard.core.StreamQuality
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.theme.tileColor
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.sqrt

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Kamera ekranlarının kabı: tam ekran pencere. Telefon yan çevrilince (döndürme kilidi açık olmasa da) yatay olur ve
 * sistem çubukları gizlenir; izlerken ekran kapanmaz. TV'de yön değiştirilmez.
 */
@Composable
fun CameraFullHost(onDismiss: () -> Unit, content: @Composable (landscape: Boolean) -> Unit) {
    val tv = LocalIsTv.current
    val activity = LocalContext.current.findActivity()
    DisposableEffect(Unit) {
        val prev = activity?.requestedOrientation
        if (!tv) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        onDispose { if (!tv && prev != null) activity.requestedOrientation = prev }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val window = (view.parent as? DialogWindowProvider)?.window
        val landscape = !tv && LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        DisposableEffect(window) {
            window?.apply {
                setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                setDimAmount(0f)
                addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                if (Build.VERSION.SDK_INT >= 28) attributes = attributes.apply {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            onDispose { }
        }
        LaunchedEffect(window, landscape) {
            val w = window ?: return@LaunchedEffect
            val c = WindowCompat.getInsetsController(w, w.decorView)
            c.isAppearanceLightStatusBars = false
            c.isAppearanceLightNavigationBars = false
            if (landscape) {
                c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                c.hide(WindowInsetsCompat.Type.systemBars())
            } else c.show(WindowInsetsCompat.Type.systemBars())
        }
        Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
            Box(if (landscape) Modifier.fillMaxSize() else Modifier.fillMaxSize().safeDrawingPadding()) { content(landscape) }
        }
    }
}

/** Yatay tam ekranda dokununca görünen, 4 sn sonra kaybolan denetimler. Dikeyde hep görünür. */
internal class Overlay(val visible: Boolean, val toggle: () -> Unit)

@Composable
internal fun rememberOverlay(landscape: Boolean): Overlay {
    var shown by remember { mutableStateOf(true) }
    var poke by remember { mutableIntStateOf(0) }
    LaunchedEffect(landscape, shown, poke) { if (landscape && shown) { delay(4000); shown = false } }
    return Overlay(shown || !landscape) { shown = !shown; poke++ }
}

private const val WALL_PREFS = "camera_wall"

/**
 * Çoklu canlı izleme (1 / 4 / 9 / 16 bölme). Sayfalar yana kaydırılır; yalnız görünen sayfa oynar. Kareye dokununca
 * seçilir (ses ve fotoğraf onun için), çift dokununca tek başına büyür, tekrar çift dokununca ızgaraya döner.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun CameraWall(
    cams: List<CameraConfig>, title: String, landscape: Boolean, onBack: () -> Unit,
    onOpenSingle: (CameraConfig) -> Unit, onPlayback: (CameraConfig) -> Unit,
) {
    val context = LocalContext.current
    val res = LocalResources.current
    val prefs = remember { context.getSharedPreferences(WALL_PREFS, Context.MODE_PRIVATE) }
    var split by rememberSaveable { mutableIntStateOf(prefs.getInt("split", 4).takeIf { it in SPLITS } ?: 4) }
    var zoomed by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf(cams.firstOrNull()?.id) }
    var muted by rememberSaveable { mutableStateOf(true) }
    val views = remember { mutableStateMapOf<String, PlayerView>() }
    BackHandler { if (zoomed != null) zoomed = null else onBack() }

    val effSplit = if (zoomed != null) 1 else split
    val shown = if (zoomed != null) cams.filter { it.id == zoomed } else cams
    val pages = shown.chunked(effSplit).ifEmpty { listOf(emptyList()) }
    val pager = rememberPagerState { pages.size }
    LaunchedEffect(split) {
        prefs.edit().putInt("split", split).apply()
        val idx = cams.indexOfFirst { it.id == selected }.coerceAtLeast(0)
        pager.scrollToPage((idx / split).coerceIn(0, pages.size - 1))
    }
    val sel = cams.firstOrNull { it.id == selected }
    val ov = rememberOverlay(landscape)

    val grid: @Composable (Modifier) -> Unit = { m ->
        HorizontalPager(pager, m, beyondViewportPageCount = 0, key = { p -> "$effSplit-$p-${zoomed.orEmpty()}" }) { p ->
            WallPage(pages.getOrElse(p) { emptyList() }, effSplit, selected, muted,
                onTap = { c -> selected = c.id; if (landscape) ov.toggle() },
                onDouble = { c -> selected = c.id; zoomed = if (zoomed == null) c.id else null },
                onView = { id, v -> views[id] = v })
        }
    }
    val pageText = if (pages.size > 1) "${pager.currentPage + 1}/${pages.size}" else null

    val actions: @Composable RowScope.() -> Unit = {
        IconButton(onClick = { muted = !muted }, modifier = Modifier.tvFocusRing()) {
            Icon(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                stringResource(if (muted) R.string.cam_unmute else R.string.cam_mute), tint = Color.White)
        }
        IconButton(onClick = {
            val c = sel ?: return@IconButton
            val bmp = (views[c.id]?.videoSurfaceView as? TextureView)?.bitmap
            if (bmp != null && saveCameraImage(context, bmp, c.name)) Toast.makeText(context, res.getString(R.string.cam_snapshot_saved), Toast.LENGTH_SHORT).show()
        }, enabled = sel != null, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.CameraAlt, stringResource(R.string.cam_snapshot_save), tint = Color.White) }
        IconButton(onClick = { sel?.let(onPlayback) }, enabled = sel != null, modifier = Modifier.tvFocusRing()) {
            Icon(Icons.Rounded.History, stringResource(R.string.cam_playback), tint = if (sel != null && CameraPlayback.supported(sel)) Color.White else Color.White.copy(alpha = 0.4f))
        }
        IconButton(onClick = { sel?.let(onOpenSingle) }, enabled = sel != null, modifier = Modifier.tvFocusRing()) {
            Icon(Icons.Rounded.OpenInFull, stringResource(R.string.cam_open_single), tint = Color.White)
        }
    }
    val splitRow: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            for (n in SPLITS) SplitButton(n, active = zoomed == null && split == n) { zoomed = null; split = n }
        }
    }

    if (landscape) {
        Box(Modifier.fillMaxSize()) {
            grid(Modifier.fillMaxSize())
            AnimatedVisibility(ov.visible, Modifier.align(Alignment.TopCenter), enter = fadeIn(), exit = fadeOut()) {
                Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    BackButton(onBack)
                    Text(sel?.name ?: title, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    pageText?.let { Text(it, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium) }
                }
            }
            AnimatedVisibility(ov.visible, Modifier.align(Alignment.BottomCenter), enter = fadeIn(), exit = fadeOut()) {
                Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    splitRow()
                    Row(content = actions)
                }
            }
        }
    } else Column(Modifier.fillMaxSize()) {
        AppTopBar(title, small = true, navigationIcon = { BackButton(onBack) }, actions = {
            pageText?.let { Text(it, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(end = 12.dp)) }
        })
        grid(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(sel?.name.orEmpty(), style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, content = actions)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { splitRow() }
        Spacer(Modifier.weight(1f))
        Text(stringResource(R.string.cam_wall_hint), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.55f),
            modifier = Modifier.padding(16.dp))
    }
}

private val SPLITS = listOf(1, 4, 9, 16)

@Composable
private fun SplitButton(n: Int, active: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(width = 46.dp, height = 38.dp).tvFocusRing(),
        color = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f),
        contentColor = if (active) MaterialTheme.colorScheme.onPrimary else Color.White,
    ) {
        // Bölme simgesi: n×n küçük kare.
        val k = sqrt(n.toFloat()).toInt()
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
            repeat(k) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(1.5.dp)) {
                    repeat(k) { Box(Modifier.weight(1f).fillMaxSize().background(androidx.compose.material3.LocalContentColor.current, RoundedCornerShape(1.dp))) }
                }
            }
        }
    }
}

@Composable
private fun WallPage(
    cams: List<CameraConfig>, split: Int, selected: String?, muted: Boolean,
    onTap: (CameraConfig) -> Unit, onDouble: (CameraConfig) -> Unit, onView: (String, PlayerView) -> Unit,
) {
    val k = ceil(sqrt(split.toFloat())).toInt()
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        for (r in 0 until k) Row(Modifier.fillMaxWidth().weight(1f)) {
            for (col in 0 until k) {
                val c = cams.getOrNull(r * k + col)
                Box(Modifier.weight(1f).fillMaxSize().padding(0.5.dp)
                    .border(BorderStroke(if (c != null && c.id == selected && split > 1) 2.dp else 0.5.dp,
                        if (c != null && c.id == selected && split > 1) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f)))) {
                    if (c != null) WallCell(c, main = split == 1, muted = muted || c.id != selected, small = split >= 9,
                        onTap = { onTap(c) }, onDouble = { onDouble(c) }, onView = { onView(c.id, it) })
                }
            }
        }
    }
}

@Composable
private fun BoxScope.WallCell(c: CameraConfig, main: Boolean, muted: Boolean, small: Boolean, onTap: () -> Unit, onDouble: () -> Unit, onView: (PlayerView) -> Unit) {
    val context = LocalContext.current
    val pass = remember(c.id) { Store.get(context).cameraPass[c.id].orEmpty() }
    var url by remember(c.id, main) { mutableStateOf<String?>(null) }
    var error by remember(c.id) { mutableStateOf<String?>(null) }
    var attempt by remember(c.id) { mutableIntStateOf(0) }
    val gen = rememberNetGen()
    LaunchedEffect(c, main, attempt, gen) { url = null; error = null
        val r = resolveStream(c, pass, if (main) StreamQuality.MAIN else StreamQuality.SUB)
        r.error?.let { error = it }; url = r.url.ifEmpty { null } }
    Box(Modifier.fillMaxSize()) {
        if (error == null) CameraPlayer(url, muted, Modifier.fillMaxSize(), onError = { error = it }, onView = onView)
        else Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.VideocamOff, null, Modifier.size(if (small) 18.dp else 28.dp), tint = Color.White.copy(alpha = 0.6f))
            if (!small) Text(error.orEmpty(), color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp, maxLines = 1)
        }
        // Dokunuş katmanı oynatıcının üstünde (AndroidView dokunuşu yutmasın).
        Box(Modifier.fillMaxSize().pointerInput(c.id, error) {
            detectTapGestures(onTap = { if (error != null) { error = null; attempt++ } else onTap() }, onDoubleTap = { onDouble() })
        })
        Text(c.name, color = Color.White, fontSize = if (small) 9.sp else 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 4.dp, vertical = 1.dp))
        if (error != null && !small) Icon(Icons.Rounded.Refresh, null, Modifier.align(Alignment.TopEnd).padding(4.dp).size(16.dp), tint = Color.White.copy(alpha = 0.7f))
    }
}

/** Kameraların klasörleri (sırayla) ve klasörsüzler. */
fun cameraFolders(cams: List<CameraConfig>): List<Pair<String, List<CameraConfig>>> =
    cams.groupBy { it.group.trim() }.entries.sortedWith(compareBy({ it.key.isEmpty() }, { it.key.lowercase() })).map { it.key to it.value }

/**
 * Cihazlar sayfasındaki kamera kutucuğu: kamera/klasör sayısı, ilk kameraların anlık görüntüsü, "Canlı izle" ve
 * "Ekle" (tek kamera ya da kayıt cihazının tüm kanalları).
 */
@Composable
fun CamerasDeviceCard(
    cams: List<CameraConfig>, onOpen: () -> Unit, onWall: () -> Unit, onAddSingle: () -> Unit, onAddBulk: () -> Unit,
    atTop: Boolean = false, onMove: ((top: Boolean) -> Unit)? = null,
) {
    var addMenu by remember { mutableStateOf(false) }
    val folders = remember(cams) { cams.map { it.group.trim() }.filter { it.isNotEmpty() }.distinct() }
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth().tvFocusRing(), shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = tileColor())) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Videocam, null, tint = MaterialTheme.colorScheme.primary) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.cam_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (cams.isEmpty()) stringResource(R.string.cam_card_empty)
                        else stringResource(R.string.cam_card_count, cams.size) + if (folders.isNotEmpty()) " · " + folders.joinToString(", ") else "",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                Box {
                    IconButton(onClick = { addMenu = true }, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.cam_add)) }
                    DropdownMenu(addMenu, { addMenu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.cam_add_single)) }, leadingIcon = { Icon(Icons.Rounded.Videocam, null) },
                            onClick = { addMenu = false; onAddSingle() }, modifier = Modifier.tvFocusRing())
                        DropdownMenuItem(text = { Text(stringResource(R.string.cam_add_bulk)) }, leadingIcon = { Icon(Icons.Rounded.Folder, null) },
                            onClick = { addMenu = false; onAddBulk() }, modifier = Modifier.tvFocusRing())
                        if (onMove != null) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(if (atTop) R.string.cam_card_move_bottom else R.string.cam_card_move_top)) },
                                leadingIcon = { Icon(if (atTop) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward, null) },
                                onClick = { addMenu = false; onMove(!atTop) }, modifier = Modifier.tvFocusRing(),
                            )
                        }
                    }
                }
            }
            if (cams.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (c in cams.take(4)) SnapThumb(c, Modifier.weight(1f))
                    repeat((4 - cams.size).coerceAtLeast(0)) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(onClick = onWall, modifier = Modifier.fillMaxWidth().tvFocusRing()) {
                    Icon(Icons.Rounded.ViewModule, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.cam_wall))
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onAddSingle, modifier = Modifier.weight(1f).tvFocusRing()) { Text(stringResource(R.string.cam_add_single), maxLines = 1) }
                    OutlinedButton(onClick = onAddBulk, modifier = Modifier.weight(1f).tvFocusRing()) { Text(stringResource(R.string.cam_add_bulk_short), maxLines = 1) }
                }
            }
        }
    }
}

/** Küçük anlık görüntü (30 sn'de bir; anlık görüntü adresi olmayan kamerada simge). */
@Composable
private fun SnapThumb(c: CameraConfig, modifier: Modifier) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val pass = remember(c.id) { Store.get(context).cameraPass[c.id].orEmpty() }
    var bmp by remember(c.id) { mutableStateOf<Bitmap?>(null) }
    if (CameraUrls.snapshot(c, pass) != null) LaunchedEffect(c) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                CameraNet.snapshot(c, pass, CameraNet.useRemote(c), maxPx = 320).onSuccess { bmp = it }
                delay(30_000)
            }
        }
    }
    Box(modifier.aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it.asImageBitmap(), c.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            ?: Icon(Icons.Rounded.Videocam, null, Modifier.size(16.dp), tint = Color.White.copy(alpha = 0.5f))
    }
}

/** Klasör başlığı (Kameralar sayfasında): ad, sayı, "Canlı izle". */
@Composable
internal fun FolderHeader(name: String, count: Int, onWall: () -> Unit, onEdit: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Folder, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text("$name · $count", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).then(if (onEdit != null) Modifier.clickable(onClick = onEdit) else Modifier))
        IconButton(onClick = onWall, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.ViewModule, stringResource(R.string.cam_wall)) }
    }
}
