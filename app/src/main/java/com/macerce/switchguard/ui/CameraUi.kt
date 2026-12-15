package com.macerce.switchguard.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.LayoutInflater
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.PlayerView
import com.macerce.switchguard.R
import com.macerce.switchguard.api.CameraNet
import com.macerce.switchguard.core.CameraBrand
import com.macerce.switchguard.core.CameraConfig
import com.macerce.switchguard.core.CameraPlayback
import com.macerce.switchguard.core.CameraUrls
import com.macerce.switchguard.core.Onvif
import com.macerce.switchguard.core.StreamQuality
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.theme.tileColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Akışın adresi ve yerel/uzak bilgisi. */
/** [error] doluysa akış alınamadı ([url] boş): ekranda bu gösterilir. */
internal data class Resolved(val url: String, val remote: Boolean, val error: String? = null)

/** Kameranın oynatılacak adresi: yerel adrese ulaşılamıyorsa dış adres; ONVIF alt akışı profil listesinden. */
/** Ağ değişim sayacı: anahtar olarak verilen akışlar Wi-Fi ↔ mobil geçişinde yeniden kurulur. */
@Composable
internal fun rememberNetGen(): Int {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { CameraNet.watchNetwork(ctx) }
    return CameraNet.netGen.collectAsState().value
}

internal suspend fun resolveStream(c: CameraConfig, pass: String, q: StreamQuality): Resolved {
    val remote = CameraNet.useRemote(c)
    val url = if (c.brand == CameraBrand.SYNOLOGY) {
        CameraNet.synoLive(c, pass, remote).getOrElse { e ->
            // QuickConnect kimliğiyle yedek RTSP adresi anlamsız (rtsp://kimlik): gerçek hatayı göster.
            if (com.macerce.switchguard.core.Synology.qcId(c.host) != null || (remote && com.macerce.switchguard.core.Synology.qcId(c.remoteHost) != null))
                return Resolved("", remote, e.message ?: e.javaClass.simpleName)
            CameraUrls.rtsp(c, pass, q, remote)
        }
    } else if (c.brand == CameraBrand.ONVIF && q == StreamQuality.SUB) {
        CameraNet.onvifSubStream(c, pass)?.let { CameraUrls.withAuth(CameraUrls.rebase(it, c.remoteHost.ifBlank { c.host }, if (remote && c.remoteRtspPort > 0) c.remoteRtspPort else c.rtspPort, remote), c.user, pass) }
            ?: CameraUrls.rtsp(c, pass, StreamQuality.MAIN, remote)
    } else CameraUrls.rtsp(c, pass, q, remote)
    return Resolved(url, remote)
}

/**
 * RTSP oynatıcı (ExoPlayer, RTP TCP üzerinden: NAT/VPN arkasında da çalışır). http(s) adresi ise saniyede bir
 * yenilenen anlık görüntü gösterilir. Uygulama arka plana geçince durur, dönünce yeniden bağlanır.
 */
@OptIn(UnstableApi::class)
@Composable
fun CameraPlayer(
    url: String?, muted: Boolean, modifier: Modifier = Modifier,
    onError: (String?) -> Unit = {}, onView: (PlayerView) -> Unit = {}, onPlayer: (ExoPlayer?) -> Unit = {},
    onEnded: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var playing by remember { mutableStateOf(false) }
    if (url == null) {
        Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
        return
    }
    val file = isVideoFile(url)
    if (url.startsWith("http") && !file) {
        if (url.contains("format=mjpeg")) MjpegStream(url, modifier, onError) else HttpImageLoop(url, modifier, onError)
        return
    }
    val player = remember(url) {
        // Kayıt dosyası (NAS MP4): normal tampon, http üzerinden.
        if (file) return@remember ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true)).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(url)))
            playWhenReady = true
            prepare()
        }
        // Çoklu izlemede (16 kare) donanım çözücü sayısı biter: yedek (yazılım) çözücüye geç. Canlıda küçük tampon = az gecikme.
        ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true))
            .setLoadControl(DefaultLoadControl.Builder().setBufferDurationsMs(500, 4_000, 250, 500).build())
            .build().apply {
            setMediaSource(RtspMediaSource.Factory().setForceUseRtpTcp(true).setTimeoutMs(8_000).createMediaSource(MediaItem.fromUri(Uri.parse(url))))
            playWhenReady = true
            prepare()
        }
    }
    LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { onError(error.errorCodeName.removePrefix("ERROR_CODE_")) }
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying; if (isPlaying) onError(null) }
            override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) onEnded() }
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
        onPlayer(player)
        onDispose { onPlayer(null); lifecycle.removeObserver(obs); player.removeListener(listener); player.release() }
    }
    Box(modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx -> (LayoutInflater.from(ctx).inflate(R.layout.camera_player, null) as PlayerView).also { onView(it) } },
            update = { it.player = player },
            modifier = Modifier.fillMaxSize(),
        )
        if (!playing) CircularProgressIndicator(Modifier.align(Alignment.Center).size(28.dp), color = Color.White.copy(alpha = 0.7f), strokeWidth = 2.dp)
    }
}

/** http(s) adresi bir video dosyası mı (Synology kayıt indirme adresi .mp4 ile biter). */
internal fun isVideoFile(url: String) = url.startsWith("http") && Regex("\\.mp4(\\?|$)").containsMatchIn(url)

/** MJPEG akışı (Synology QuickConnect uzaktan canlı izleme): kareler geldikçe; koparsa 2 sn sonra yeniden bağlanır. */
@Composable
private fun MjpegStream(url: String, modifier: Modifier, onError: (String?) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var bmp by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                runCatching { CameraNet.mjpeg(url).collect { bmp = it; onError(null) } }
                    .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it; onError(it.message) }
                delay(2000)
            }
        }
    }
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            ?: CircularProgressIndicator(color = Color.White)
    }
}

/** http(s) görüntü adresi (MJPEG yerine): saniyede bir yeni kare. */
@Composable
private fun HttpImageLoop(url: String, modifier: Modifier, onError: (String?) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var bmp by remember(url) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(url) {
        val m = Regex("^(https?://)([^:@/]+):([^@/]*)@(.*)$").find(url)
        val c = CameraConfig("http", "", CameraBrand.CUSTOM, "", user = m?.groupValues?.get(2)?.let { Uri.decode(it) }.orEmpty(),
            snapshotUrl = if (m != null) m.groupValues[1] + m.groupValues[4] else url)
        val pass = m?.groupValues?.get(3)?.let { Uri.decode(it) }.orEmpty()
        // Uygulama arka plandayken (ekran kapalı, servis çalışıyor) kare çekmeyi durdur.
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                CameraNet.snapshot(c, pass, false).onSuccess { bmp = it; onError(null) }.onFailure { onError(it.message) }
                delay(1000)
            }
        }
    }
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            ?: CircularProgressIndicator(color = Color.White)
    }
}

/** Kameralar sayfası nereden açılır: liste, doğrudan çoklu izleme ya da ekleme penceresi. */
enum class CamStart { LIST, WALL, ADD_SINGLE, ADD_BULK }

/** Açık tam ekran görünüm (çoklu izleme / tek kamera / kayıttan izleme). */
private sealed interface CamView {
    /** [folder] null: tüm kameralar. */
    data class Wall(val folder: String?, val focus: String? = null) : CamView
    data class Single(val id: String) : CamView
    data class Playback(val id: String) : CamView
}

/** Kameralar sayfası: klasörler (NVR/DVR), kutucuklar, çoklu izleme, kayıttan izleme, tek/toplu ekleme. */
@Composable
fun CamerasScreen(onBack: () -> Unit, initialOpen: String? = null, start: CamStart = CamStart.LIST) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsState()
    val cams = remember(version) { store.cameras }
    // Doğrudan açılan görünüm kapanınca sayfa da kapanır (ör. Cihazlar'daki "Canlı izle").
    val direct = initialOpen != null || start == CamStart.WALL
    var stack by remember {
        mutableStateOf<List<CamView>>(
            when {
                initialOpen != null -> listOf(CamView.Single(initialOpen))
                start == CamStart.WALL -> listOf(CamView.Wall(null))
                else -> emptyList()
            },
        )
    }
    var edit by remember { mutableStateOf<CameraConfig?>(null) }
    var adding by remember { mutableStateOf(start == CamStart.ADD_SINGLE) }
    var addingBulk by remember { mutableStateOf(start == CamStart.ADD_BULK) }
    var live by rememberSaveable { mutableStateOf(false) }
    var folderEdit by remember { mutableStateOf<String?>(null) }
    fun push(v: CamView) { stack = stack + v }
    fun pop() { stack = stack.dropLast(1); if (stack.isEmpty() && direct) onBack() }

    stack.lastOrNull()?.let { top ->
        CameraFullHost(onDismiss = ::pop) { landscape ->
            when (top) {
                is CamView.Wall -> {
                    val list = if (top.folder == null) cams else cams.filter { it.group.trim() == top.folder }
                    CameraWall(list, top.folder?.ifEmpty { null } ?: stringResource(R.string.cam_wall), landscape, onBack = ::pop,
                        onOpenSingle = { push(CamView.Single(it.id)) }, onPlayback = { push(CamView.Playback(it.id)) })
                }
                is CamView.Single -> cams.firstOrNull { it.id == top.id }?.let { c ->
                    CameraViewer(c, landscape, onBack = ::pop, onEdit = { edit = c }, onPlayback = { push(CamView.Playback(c.id)) })
                } ?: LaunchedEffect(Unit) { pop() }
                is CamView.Playback -> cams.firstOrNull { it.id == top.id }?.let { c ->
                    CameraPlaybackScreen(c, landscape, onBack = ::pop)
                } ?: LaunchedEffect(Unit) { pop() }
            }
            edit?.let { e -> CameraEditDialog(e, onDismiss = { edit = null }) }
        }
        if (direct) return
    }
    BackHandler(onBack = onBack)
    if (adding) CameraEditDialog(null, onDismiss = { adding = false; if (start == CamStart.ADD_SINGLE && store.cameras.isEmpty()) onBack() })
    if (addingBulk) CameraBulkDialog(onDismiss = { addingBulk = false; if (start == CamStart.ADD_BULK && store.cameras.isEmpty()) onBack() })
    edit?.let { e -> if (stack.isEmpty()) CameraEditDialog(e, onDismiss = { edit = null }) }
    folderEdit?.let { f -> FolderDialog(f, cams.filter { it.group.trim() == f }, onDismiss = { folderEdit = null }) }
    var addMenu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        AppTopBar(
            stringResource(R.string.cam_title), small = true, navigationIcon = { BackButton(onBack) },
            actions = {
                if (cams.isNotEmpty()) {
                    FilterChip(live, { live = !live }, label = { Text(stringResource(R.string.cam_live_grid)) },
                        modifier = Modifier.tvFocusRing(), leadingIcon = { Icon(Icons.Rounded.Videocam, null, Modifier.size(18.dp)) })
                    IconButton(onClick = { push(CamView.Wall(null)) }, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.ViewModule, stringResource(R.string.cam_wall)) }
                }
                Box {
                    IconButton(onClick = { addMenu = true }, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.Add, stringResource(R.string.cam_add)) }
                    DropdownMenu(addMenu, { addMenu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.cam_add_single)) }, leadingIcon = { Icon(Icons.Rounded.Videocam, null) },
                            onClick = { addMenu = false; adding = true }, modifier = Modifier.tvFocusRing())
                        DropdownMenuItem(text = { Text(stringResource(R.string.cam_add_bulk)) }, leadingIcon = { Icon(Icons.Rounded.Folder, null) },
                            onClick = { addMenu = false; addingBulk = true }, modifier = Modifier.tvFocusRing())
                    }
                }
            },
        )
        if (cams.isEmpty()) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.Videocam, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.cam_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = { adding = true }, modifier = Modifier.fillMaxWidth().tvFocusRing()) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.cam_add_single))
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { addingBulk = true }, modifier = Modifier.fillMaxWidth().tvFocusRing()) {
                    Icon(Icons.Rounded.Folder, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.cam_add_bulk))
                }
            }
        } else {
            val folders = remember(cams) { cameraFolders(cams) }
            LazyVerticalGrid(
                GridCells.Adaptive(170.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for ((folder, list) in folders) {
                    if (folder.isNotEmpty() || folders.size > 1) item(key = "folder:$folder", span = { GridItemSpan(maxLineSpan) }) {
                        FolderHeader(folder.ifEmpty { stringResource(R.string.cam_folder_none) }, list.size,
                            onWall = { push(CamView.Wall(folder)) }, onEdit = if (folder.isNotEmpty()) ({ folderEdit = folder }) else null)
                    }
                    items(list, key = { it.id }) { c -> CameraTile(c, live, Modifier.fillMaxWidth()) { push(CamView.Single(c.id)) } }
                }
            }
        }
    }
}

/** Klasörü yeniden adlandır ya da içindeki kameralarla birlikte sil. */
@Composable
private fun FolderDialog(folder: String, cams: List<CameraConfig>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    var name by remember { mutableStateOf(folder) }
    var confirm by remember { mutableStateOf(false) }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.cam_folder_delete)) }, text = { Text(stringResource(R.string.cam_folder_delete_confirm, cams.size)) },
        confirmButton = { TextButton(onClick = { cams.forEach { store.deleteCamera(it.id) }; confirm = false; onDismiss() }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_delete)) } },
        dismissButton = { TextButton(onClick = { confirm = false }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Folder, null) },
        title = { Text(stringResource(R.string.cam_folder_rename)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.cam_folder)) }, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { confirm = true }, modifier = Modifier.tvFocusRing()) {
                    Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.cam_folder_delete))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = name.trim()
                if (n != folder) cams.forEach { store.saveCamera(it.copy(group = n), store.cameraPass[it.id].orEmpty()) }
                onDismiss()
            }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Kamera kutucuğu: anlık görüntü (10 sn'de bir) ya da [live] ise alt akıştan canlı (sessiz). */
@Composable
fun CameraTile(c: CameraConfig, live: Boolean, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val pass = store.cameraPass[c.id].orEmpty()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var bmp by remember(c.id) { mutableStateOf<Bitmap?>(null) }
    var failed by remember(c.id) { mutableStateOf(false) }
    var url by remember(c.id, live) { mutableStateOf<String?>(null) }
    val hasSnap = CameraUrls.snapshot(c, pass) != null
    val showLive = live || !hasSnap
    val gen = rememberNetGen()
    if (showLive) LaunchedEffect(c, live, gen) { url = null; url = resolveStream(c, pass, StreamQuality.SUB).url.ifEmpty { null } }
    else LaunchedEffect(c) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                CameraNet.snapshot(c, pass, CameraNet.useRemote(c), maxPx = 640).onSuccess { bmp = it; failed = false }.onFailure { failed = bmp == null }
                delay(10_000)
            }
        }
    }
    Card(onClick = onOpen, modifier = modifier.tvFocusRing(), shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = tileColor())) {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)).background(Color.Black)) {
            when {
                showLive -> Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onOpen() } }) { CameraPlayer(url, muted = true, Modifier.fillMaxSize()) }
                bmp != null -> Image(bmp!!.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                failed -> Icon(Icons.Rounded.VideocamOff, null, Modifier.align(Alignment.Center).size(32.dp), tint = Color.White.copy(alpha = 0.6f))
                else -> CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp), color = Color.White.copy(alpha = 0.7f), strokeWidth = 2.dp)
            }
        }
        Text(c.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
    }
}

/** Ana ekran/alan sayfası için yatay kamera şeridi. */
@Composable
fun CamerasStrip(cams: List<CameraConfig>, title: String, onOpen: (String) -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (c in cams) CameraTile(c, live = false, Modifier.width(200.dp)) { onOpen(c.id) }
        }
    }
}

/** Tek kamera canlı izleme: kalite, ses, fotoğraf, kayıttan izleme, PTZ (ONVIF), yerel/uzak rozeti. Yatayda tam ekran. */
@OptIn(UnstableApi::class)
@Composable
fun CameraViewer(c: CameraConfig, landscape: Boolean, onBack: () -> Unit, onEdit: () -> Unit, onPlayback: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val store = remember { Store.get(context) }
    val pass = store.cameraPass[c.id].orEmpty()
    val scope = rememberCoroutineScope()
    var quality by rememberSaveable { mutableStateOf(StreamQuality.MAIN) }
    var muted by rememberSaveable { mutableStateOf(true) }
    var resolved by remember(c, quality) { mutableStateOf<Resolved?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var view by remember { mutableStateOf<PlayerView?>(null) }
    val ov = rememberOverlay(landscape)
    BackHandler(onBack = onBack)
    val gen = rememberNetGen()
    LaunchedEffect(c, quality, attempt, gen) { resolved = null; error = null; CameraNet.forgetRoute(c.id); resolved = resolveStream(c, pass, quality).also { r -> r.error?.let { error = it } } }
    val controls: @Composable () -> Unit = {
        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton(onClick = { muted = !muted }, modifier = Modifier.tvFocusRing()) {
                Icon(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    stringResource(if (muted) R.string.cam_unmute else R.string.cam_mute), tint = Color.White)
            }
            IconButton(onClick = { quality = if (quality == StreamQuality.MAIN) StreamQuality.SUB else StreamQuality.MAIN }, modifier = Modifier.tvFocusRing()) {
                Icon(Icons.Rounded.HighQuality, stringResource(if (quality == StreamQuality.MAIN) R.string.cam_quality_sub else R.string.cam_quality_main),
                    tint = if (quality == StreamQuality.MAIN) Color.White else Color.White.copy(alpha = 0.45f))
            }
            IconButton(onClick = {
                val bmp = (view?.videoSurfaceView as? TextureView)?.bitmap
                if (bmp != null && saveCameraImage(context, bmp, c.name)) Toast.makeText(context, res.getString(R.string.cam_snapshot_saved), Toast.LENGTH_SHORT).show()
            }, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.CameraAlt, stringResource(R.string.cam_snapshot_save), tint = Color.White) }
            IconButton(onClick = onPlayback, modifier = Modifier.tvFocusRing()) {
                Icon(Icons.Rounded.History, stringResource(R.string.cam_playback), tint = if (CameraPlayback.supported(c)) Color.White else Color.White.copy(alpha = 0.4f))
            }
        }
    }
    val video: @Composable (Modifier) -> Unit = { m ->
        Box(m) {
            CameraPlayer(resolved?.url?.ifEmpty { null }, muted, Modifier.fillMaxSize(), onError = { error = it }, onView = { view = it })
            if (landscape) Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { ov.toggle() } })
            resolved?.let { r ->
                if (ov.visible) Surface(Modifier.align(if (landscape) Alignment.TopEnd else Alignment.TopStart).padding(10.dp), shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.55f)) {
                    Text(stringResource(if (r.remote) R.string.cam_remote_badge else R.string.cam_local_badge), color = Color.White,
                        style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
            error?.let { e ->
                Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.cam_error, e), color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    // Synology yalnız yerel adresle eklendiyse: evden uzakta QuickConnect kimliğini uzak adrese yazmayı öner.
                    if (c.brand == CameraBrand.SYNOLOGY && c.remoteHost.isBlank() && com.macerce.switchguard.core.Synology.qcId(c.host) == null)
                        Text(stringResource(R.string.cam_syno_no_remote), color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
                    TextButton(onClick = { error = null; attempt++ }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.cam_retry)) }
                }
            }
            if (c.ptz && ov.visible) PtzPad(Modifier.align(if (landscape) Alignment.CenterEnd else Alignment.BottomEnd).padding(12.dp),
                onMove = { p, t, z -> scope.launch { CameraNet.ptzMove(c, pass, p, t, z) } },
                onStop = { scope.launch { CameraNet.ptzStop(c, pass) } })
        }
    }
    if (landscape) Box(Modifier.fillMaxSize().background(Color.Black)) {
        video(Modifier.fillMaxSize())
        androidx.compose.animation.AnimatedVisibility(ov.visible, Modifier.align(Alignment.TopStart)) {
            Row(Modifier.background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(bottomEnd = 12.dp)).padding(end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                BackButton(onBack); Text(c.name, color = Color.White, style = MaterialTheme.typography.titleSmall)
            }
        }
        androidx.compose.animation.AnimatedVisibility(ov.visible, Modifier.align(Alignment.BottomCenter)) {
            Box(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.5f))) { controls() }
        }
    } else Column(Modifier.fillMaxSize().background(Color.Black)) {
        AppTopBar(
            c.name, small = true, navigationIcon = { BackButton(onBack) },
            actions = {
                IconButton(onClick = onEdit, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.Edit, stringResource(R.string.cam_edit)) }
            },
        )
        video(Modifier.fillMaxWidth().weight(1f))
        controls()
    }
}

@Composable
private fun PtzPad(modifier: Modifier, onMove: (Float, Float, Float) -> Unit, onStop: () -> Unit) {
    @Composable
    fun key(icon: androidx.compose.ui.graphics.vector.ImageVector, p: Float, t: Float, z: Float) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).pointerInput(Unit) {
                detectTapGestures(onPress = { onMove(p, t, z); tryAwaitRelease(); onStop() })
            },
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Color.White) }
    }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        key(Icons.Rounded.KeyboardArrowUp, 0f, 0.5f, 0f)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            key(Icons.Rounded.KeyboardArrowLeft, -0.5f, 0f, 0f)
            key(Icons.Rounded.ZoomIn, 0f, 0f, 0.5f)
            key(Icons.Rounded.KeyboardArrowRight, 0.5f, 0f, 0f)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            key(Icons.Rounded.KeyboardArrowDown, 0f, -0.5f, 0f)
            key(Icons.Rounded.ZoomOut, 0f, 0f, -0.5f)
        }
    }
}

internal fun saveCameraImage(context: Context, bmp: Bitmap, name: String): Boolean = runCatching {
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "SwitchGuard-${name.replace(Regex("[^\\w-]"), "_")}-${System.currentTimeMillis()}.jpg")
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SwitchGuard")
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
    context.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) } ?: return false
    true
}.getOrDefault(false)

/**
 * Kamera ekleme/düzenleme. Üstte "Ağda ara" ONVIF kameraları listeler; seçilen kameranın adresi dolar. Marka seçilince
 * portlar ve adres şablonu gelir. "Bağlantıyı dene" kaydetmeden önce görüntü/ONVIF denetler.
 */
@Composable
fun CameraEditDialog(existing: CameraConfig?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val store = remember { Store.get(context) }
    val scope = rememberCoroutineScope()
    var brand by remember { mutableStateOf(existing?.brand ?: CameraBrand.ONVIF) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var host by remember { mutableStateOf(existing?.host.orEmpty()) }
    var rtspPort by remember { mutableStateOf((existing?.rtspPort ?: brand.rtspPort).toString()) }
    var httpPort by remember { mutableStateOf((existing?.httpPort ?: brand.httpPort).toString()) }
    var user by remember { mutableStateOf(existing?.user ?: "admin") }
    var pass by remember { mutableStateOf(existing?.let { store.cameraPass[it.id] }.orEmpty()) }
    var channel by remember { mutableStateOf((existing?.channel ?: 1).toString()) }
    var url by remember { mutableStateOf(existing?.url.orEmpty()) }
    var snapUrl by remember { mutableStateOf(existing?.snapshotUrl.orEmpty()) }
    var remoteHost by remember { mutableStateOf(existing?.remoteHost.orEmpty()) }
    var remoteRtsp by remember { mutableStateOf(existing?.remoteRtspPort?.takeIf { it > 0 }?.toString().orEmpty()) }
    var remoteHttp by remember { mutableStateOf(existing?.remoteHttpPort?.takeIf { it > 0 }?.toString().orEmpty()) }
    var onvifUrl by remember { mutableStateOf(existing?.onvifUrl.orEmpty()) }
    var group by remember { mutableStateOf(existing?.group.orEmpty()) }
    var playbackUrl by remember { mutableStateOf(existing?.playbackUrl.orEmpty()) }
    var brandMenu by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var found by remember { mutableStateOf<List<Onvif.Found>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun build(): CameraConfig = CameraConfig(
        id = existing?.id ?: UUID.randomUUID().toString(), name = name.trim(), brand = brand, host = host.trim(),
        rtspPort = rtspPort.toIntOrNull() ?: brand.rtspPort, httpPort = httpPort.toIntOrNull() ?: brand.httpPort,
        user = user.trim(), channel = channel.toIntOrNull()?.coerceAtLeast(1) ?: 1, url = url.trim(), snapshotUrl = snapUrl.trim(),
        profile = existing?.profile.orEmpty(), onvifUrl = onvifUrl.trim(), ptz = existing?.ptz ?: false, ptzUrl = existing?.ptzUrl.orEmpty(),
        remoteHost = remoteHost.trim(), remoteRtspPort = remoteRtsp.toIntOrNull() ?: 0, remoteHttpPort = remoteHttp.toIntOrNull() ?: 0,
        group = group.trim(), playbackUrl = playbackUrl.trim(),
    )

    /** ONVIF'te kurulum (adresler kameradan okunur); diğerlerinde RTSP portu açık mı + varsa anlık görüntü. */
    suspend fun verify(c: CameraConfig): Result<CameraConfig> {
        if (c.brand == CameraBrand.ONVIF) return CameraNet.setupOnvif(c, pass)
        if (c.brand == CameraBrand.SYNOLOGY) return CameraNet.synoLive(c, pass, false)
            .recoverCatching { e -> if (c.remoteHost.isBlank()) throw e; CameraNet.synoLive(c, pass, true).getOrThrow() } // evden uzaktayken uzak adresle dene
            .map { c.copy(name = c.name.ifBlank { "Synology ${c.channel}" }) }
        if (c.brand == CameraBrand.CUSTOM && c.url.isBlank()) return Result.failure(IllegalArgumentException("URL"))
        if (c.brand != CameraBrand.CUSTOM && !kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CameraNet.reachable(c.host, c.rtspPort, 3000) }) {
            return Result.failure(IllegalStateException("RTSP ${c.host}:${c.rtspPort}"))
        }
        if (CameraUrls.snapshot(c, pass) != null) CameraNet.snapshot(c, pass, false, maxPx = 320).onFailure { return Result.failure(it) }
        return Result.success(c.copy(name = c.name.ifBlank { c.host }))
    }

    if (confirmDelete && existing != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.cam_delete)) }, text = { Text(existing.name) },
        confirmButton = { TextButton(onClick = { store.deleteCamera(existing.id); confirmDelete = false; onDismiss() }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_delete)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )

    FormDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.cam_add else R.string.cam_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existing == null) {
                    OutlinedButton(onClick = {
                        searching = true; found = null
                        scope.launch { found = runCatching { CameraNet.discover(context) }.getOrDefault(emptyList()); searching = false }
                    }, enabled = !searching, modifier = Modifier.fillMaxWidth().tvFocusRing()) {
                        if (searching) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Icon(Icons.Rounded.Search, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp)); Text(stringResource(if (searching) R.string.cam_searching else R.string.cam_search))
                    }
                    found?.let { list ->
                        if (list.isEmpty()) Text(stringResource(R.string.cam_found_none), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else LazyColumn(Modifier.heightIn(max = 180.dp)) {
                            items(list, key = { it.host }) { f ->
                                DropdownMenuItem(
                                    text = { Column { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(f.host, style = MaterialTheme.typography.bodySmall) } },
                                    leadingIcon = { Icon(Icons.Rounded.Videocam, null) },
                                    onClick = {
                                        brand = CameraBrand.ONVIF; host = f.host; onvifUrl = f.xaddr; if (name.isBlank()) name = f.name
                                        found = null
                                    },
                                    modifier = Modifier.tvFocusRing(),
                                )
                            }
                        }
                    }
                }
                Box {
                    OutlinedButton(onClick = { brandMenu = true }, modifier = Modifier.fillMaxWidth().tvFocusRing()) {
                        Text(stringResource(R.string.cam_brand) + ": " + brand.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(brandMenu, { brandMenu = false }) {
                        for (b in CameraBrand.entries) DropdownMenuItem(text = { Text(b.label) }, modifier = Modifier.tvFocusRing(), onClick = {
                            brandMenu = false
                            if (rtspPort == brand.rtspPort.toString()) rtspPort = b.rtspPort.toString()
                            if (httpPort == brand.httpPort.toString()) httpPort = b.httpPort.toString()
                            brand = b
                        })
                    }
                }
                if (brand == CameraBrand.SYNOLOGY) {
                    Text(stringResource(R.string.cam_syno_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.cam_syno_remote), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.cam_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (brand == CameraBrand.CUSTOM) {
                    OutlinedTextField(url, { url = it }, label = { Text(stringResource(R.string.cam_url)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("rtsp://192.168.1.20:554/stream1") })
                    OutlinedTextField(snapUrl, { snapUrl = it }, label = { Text(stringResource(R.string.cam_snapshot_url)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                } else {
                    OutlinedTextField(host, { host = it }, label = { Text(stringResource(R.string.cam_host)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), placeholder = { Text("192.168.1.20") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(rtspPort, { rtspPort = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.cam_rtsp_port)) }, singleLine = true,
                            modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        OutlinedTextField(httpPort, { httpPort = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.cam_http_port)) }, singleLine = true,
                            modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    }
                    if (brand.multiChannel) OutlinedTextField(channel, { channel = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.cam_channel)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(user, { user = it }, label = { Text(stringResource(R.string.cam_user)) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(pass, { pass = it }, label = { Text(stringResource(R.string.cam_pass)) }, singleLine = true, modifier = Modifier.weight(1f),
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                }
                FolderField(group) { group = it }
                OutlinedTextField(playbackUrl, { playbackUrl = it }, label = { Text(stringResource(R.string.cam_playback_url)) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    supportingText = { Text(stringResource(R.string.cam_playback_url_hint)) })
                Text(stringResource(R.string.cam_remote), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                Text(stringResource(R.string.cam_remote_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(remoteHost, { remoteHost = it }, label = { Text(stringResource(R.string.cam_remote_host)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                if (remoteHost.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(remoteRtsp, { remoteRtsp = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.cam_rtsp_port)) }, singleLine = true,
                        modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(remoteHttp, { remoteHttp = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.cam_http_port)) }, singleLine = true,
                        modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                if (existing != null) TextButton(onClick = { confirmDelete = true }, modifier = Modifier.tvFocusRing()) {
                    Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.cam_delete))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && (host.isNotBlank() || url.isNotBlank()), modifier = Modifier.tvFocusRing(), onClick = {
                busy = true; status = res.getString(R.string.cam_testing)
                scope.launch {
                    verify(build()).onSuccess {
                        CameraNet.forgetRoute(it.id)
                        store.saveCamera(it, pass)
                        busy = false
                        Toast.makeText(context, res.getString(R.string.cam_test_ok), Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }.onFailure {
                        busy = false
                        status = res.getString(R.string.cam_test_fail, it.message ?: it.javaClass.simpleName)
                    }
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                if (status != null && !busy) TextButton(onClick = { store.saveCamera(build().let { it.copy(name = it.name.ifBlank { it.host }) }, pass); onDismiss() },
                    modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.cam_save_anyway)) }
                TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

/** Klasör adı; var olan klasörler öneri olarak çıkar. */
@Composable
private fun FolderField(value: String, onChange: (String) -> Unit) {
    val context = LocalContext.current
    val existing = remember { Store.get(context).cameras.map { it.group.trim() }.filter { it.isNotEmpty() }.distinct() }
    var menu by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(value, onChange, label = { Text(stringResource(R.string.cam_folder)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Rounded.Folder, null) },
            trailingIcon = if (existing.isNotEmpty()) ({ IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.KeyboardArrowDown, null) } }) else null)
        DropdownMenu(menu, { menu = false }) {
            for (f in existing) DropdownMenuItem(text = { Text(f) }, onClick = { onChange(f); menu = false }, modifier = Modifier.tvFocusRing())
        }
    }
}

/** Toplu eklenebilen kayıt cihazı markaları (kanal numarası adreste). */
private val BULK_BRANDS = CameraBrand.entries.filter { it.multiChannel && it != CameraBrand.ONVIF }

/**
 * Kayıt cihazı (NVR/DVR) toplu ekleme: tek adres ve kimlikle 1..N kanalın hepsi, cihaz adıyla bir klasörde.
 * Kaydetmeden önce RTSP portu denetlenir; ilk kanaldan anlık görüntü varsa o da denenir.
 */
@Composable
fun CameraBulkDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val store = remember { Store.get(context) }
    val scope = rememberCoroutineScope()
    var brand by remember { mutableStateOf(CameraBrand.HIKVISION) }
    var name by remember { mutableStateOf("NVR") }
    var host by remember { mutableStateOf("") }
    var rtspPort by remember { mutableStateOf(brand.rtspPort.toString()) }
    var httpPort by remember { mutableStateOf(brand.httpPort.toString()) }
    var user by remember { mutableStateOf("admin") }
    var pass by remember { mutableStateOf("") }
    var count by remember { mutableStateOf("4") }
    var remoteHost by remember { mutableStateOf("") }
    var remoteRtsp by remember { mutableStateOf("") }
    var remoteHttp by remember { mutableStateOf("") }
    var brandMenu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    val n = count.toIntOrNull()?.coerceIn(1, 64) ?: 0

    fun build(): List<CameraConfig> {
        val folder = name.trim().ifEmpty { host.trim() }
        return (1..n).map { ch ->
            CameraConfig(
                id = UUID.randomUUID().toString(), name = res.getString(R.string.cam_bulk_channel_name, ch), brand = brand, host = host.trim(),
                rtspPort = rtspPort.toIntOrNull() ?: brand.rtspPort, httpPort = httpPort.toIntOrNull() ?: brand.httpPort, user = user.trim(),
                channel = ch, remoteHost = remoteHost.trim(), remoteRtspPort = remoteRtsp.toIntOrNull() ?: 0, remoteHttpPort = remoteHttp.toIntOrNull() ?: 0,
                group = folder,
            )
        }
    }
    fun save(list: List<CameraConfig>) {
        list.forEach { store.saveCamera(it, pass) }
        Toast.makeText(context, res.getString(R.string.cam_bulk_added, list.size), Toast.LENGTH_SHORT).show()
        onDismiss()
    }

    FormDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Folder, null) },
        title = { Text(stringResource(R.string.cam_add_bulk)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(if (brand == CameraBrand.SYNOLOGY) R.string.cam_syno_hint else R.string.cam_bulk_hint), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (brand == CameraBrand.SYNOLOGY) Text(stringResource(R.string.cam_syno_remote), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box {
                    OutlinedButton(onClick = { brandMenu = true }, modifier = Modifier.fillMaxWidth().tvFocusRing()) {
                        Text(stringResource(R.string.cam_brand) + ": " + brand.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(brandMenu, { brandMenu = false }) {
                        for (b in BULK_BRANDS) DropdownMenuItem(text = { Text(b.label) }, modifier = Modifier.tvFocusRing(), onClick = {
                            brandMenu = false
                            if (rtspPort == brand.rtspPort.toString()) rtspPort = b.rtspPort.toString()
                            if (httpPort == brand.httpPort.toString()) httpPort = b.httpPort.toString()
                            if (b == CameraBrand.SYNOLOGY && name == "NVR") name = "Synology" else if (brand == CameraBrand.SYNOLOGY && name == "Synology") name = "NVR"
                            brand = b
                        })
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.cam_bulk_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Rounded.Folder, null) })
                OutlinedTextField(host, { host = it }, label = { Text(stringResource(R.string.cam_host)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), placeholder = { Text("192.168.1.64") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(rtspPort, { rtspPort = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.cam_rtsp_port)) }, singleLine = true,
                        modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(httpPort, { httpPort = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.cam_http_port)) }, singleLine = true,
                        modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                if (brand != CameraBrand.SYNOLOGY) OutlinedTextField(count, { count = it.filter(Char::isDigit).take(2) }, label = { Text(stringResource(R.string.cam_bulk_count)) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), supportingText = { Text("1–64") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(user, { user = it }, label = { Text(stringResource(R.string.cam_user)) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(pass, { pass = it }, label = { Text(stringResource(R.string.cam_pass)) }, singleLine = true, modifier = Modifier.weight(1f),
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                }
                Text(stringResource(R.string.cam_remote), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 4.dp))
                Text(stringResource(R.string.cam_remote_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(remoteHost, { remoteHost = it }, label = { Text(stringResource(R.string.cam_remote_host)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
                if (remoteHost.isNotBlank()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(remoteRtsp, { remoteRtsp = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.cam_rtsp_port)) }, singleLine = true,
                        modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                    OutlinedTextField(remoteHttp, { remoteHttp = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.cam_http_port)) }, singleLine = true,
                        modifier = Modifier.weight(1f), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && host.isNotBlank() && (n > 0 || brand == CameraBrand.SYNOLOGY), modifier = Modifier.tvFocusRing(), onClick = {
                busy = true; status = res.getString(R.string.cam_testing)
                if (brand == CameraBrand.SYNOLOGY) {
                    // Kameralar adlarıyla NAS'tan okunur; kanal = Surveillance Station kamera kimliği.
                    scope.launch {
                        CameraNet.synoCameras(host, httpPort.toIntOrNull() ?: brand.httpPort, user.trim(), pass, remoteHost.trim()).onSuccess { cams ->
                            busy = false
                            if (cams.isEmpty()) status = res.getString(R.string.cam_syno_none)
                            else save(cams.map { cam -> CameraConfig(
                                id = UUID.randomUUID().toString(), name = cam.name, brand = brand, host = host.trim(),
                                rtspPort = rtspPort.toIntOrNull() ?: brand.rtspPort, httpPort = httpPort.toIntOrNull() ?: brand.httpPort, user = user.trim(),
                                channel = cam.id, remoteHost = remoteHost.trim(), remoteRtspPort = remoteRtsp.toIntOrNull() ?: 0,
                                remoteHttpPort = remoteHttp.toIntOrNull() ?: 0, group = name.trim().ifEmpty { host.trim() },
                            ) })
                        }.onFailure { busy = false; status = res.getString(R.string.cam_test_fail, it.message ?: it.javaClass.simpleName) }
                    }
                    return@TextButton
                }
                val list = build()
                scope.launch {
                    val first = list.first()
                    val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { CameraNet.reachable(first.host, first.rtspPort, 3000) }
                    val snapErr = if (ok && CameraUrls.snapshot(first, pass) != null) CameraNet.snapshot(first, pass, false, maxPx = 320).exceptionOrNull() else null
                    busy = false
                    when {
                        !ok -> status = res.getString(R.string.cam_test_fail, "RTSP ${first.host}:${first.rtspPort}")
                        snapErr != null -> status = res.getString(R.string.cam_test_fail, snapErr.message ?: snapErr.javaClass.simpleName)
                        else -> save(list)
                    }
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                if (status != null && !busy && brand != CameraBrand.SYNOLOGY) TextButton(onClick = { save(build()) }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.cam_save_anyway)) }
                TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

/**
 * Form penceresi (AlertDialog görünümü): pencere tam ekran ve klavyeye göre yeniden boyutlanmaz; kart klavyenin
 * üstündeki alana yumuşakça sığar. AlertDialog'da klavye açılınca pencerenin yeniden ortalanmasıyla kaydırmanın
 * odaklı alanı göstermeye çalışması çekişip pencereyi titretiyordu.
 */
@Composable
internal fun FormDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(24.dp)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismissRequest),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = AlertDialogDefaults.shape, color = AlertDialogDefaults.containerColor, tonalElevation = AlertDialogDefaults.TonalElevation,
                modifier = Modifier.widthIn(min = 280.dp, max = 560.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}),
            ) {
                Column(Modifier.padding(24.dp)) {
                    icon?.let { Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp)) { CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.iconContentColor) { it() } } }
                    title?.let {
                        Box(Modifier.align(if (icon != null) Alignment.CenterHorizontally else Alignment.Start).padding(bottom = 16.dp)) {
                            CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.titleContentColor) {
                                ProvideTextStyle(MaterialTheme.typography.headlineSmall) { it() }
                            }
                        }
                    }
                    text?.let {
                        Box(Modifier.weight(1f, fill = false).padding(bottom = 24.dp)) {
                            CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.textContentColor) {
                                ProvideTextStyle(MaterialTheme.typography.bodyMedium) { it() }
                            }
                        }
                    }
                    Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        dismissButton?.invoke()
                        confirmButton()
                    }
                }
            }
        }
    }
}
