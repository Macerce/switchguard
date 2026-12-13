package com.macerce.switchguard.ui

import androidx.compose.material.icons.rounded.VisibilityOff
import kotlinx.coroutines.Job
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Close
import com.macerce.switchguard.core.Cloud
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.macerce.switchguard.R
import java.util.UUID
import com.macerce.switchguard.core.Demo
import com.macerce.switchguard.core.SensorKind
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.DeviceKinds
import com.macerce.switchguard.core.DeviceLayout
import com.macerce.switchguard.core.DeviceSection
import com.macerce.switchguard.core.AreaSummary
import com.macerce.switchguard.core.Category
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.Readiness
import com.macerce.switchguard.data.ConnState
import com.macerce.switchguard.data.LiveState
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.theme.Brand
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.StatusColors
import com.macerce.switchguard.ui.theme.raisedOnTile
import com.macerce.switchguard.ui.theme.tileColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DevicesScreen(
    modifier: Modifier,
    onOpenDevice: (String) -> Unit,
    onOpenChat: () -> Unit = {},
    restoreFocusTo: String? = null,
    onFocusRestored: () -> Unit = {},
    /** Alanı alt sayfada açar (App üstlenirse true); false ise alan bu ekranın içinde açılır. */
    openAreaExternally: (String) -> Boolean = { false },
    /** Doluysa bu ekran alt sayfada yalnız bu alanı gösterir; geri/kapat [onSheetClose]'u çağırır. */
    sheetArea: String? = null,
    onSheetClose: () -> Unit = {},
) {
    val tv = LocalIsTv.current
    val inSheet = sheetArea != null
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val store = remember { Store.get(context) }
    val scope = rememberCoroutineScope()
    val version by store.version.collectAsStateWithLifecycle()
    val connection by LiveState.connection.collectAsStateWithLifecycle()
    // İzin ve ses ayarları uygulamaya dönünce yeniden okunsun.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)

    val devices = remember(version) { store.snapshots }
    // eWeLink bulutu gücü yalnız istenince gönderir (bkz. LivePower): ekran öndeyken açık güç ölçerlerin anlık gücü
    // 90 sn'de bir istenir, yoksa kartlardaki ve üstteki watt donar.
    if (resumed && sheetArea == null) LaunchedEffect(Unit) {
        while (true) {
            store.snapshots.filter { it.cloud == Cloud.EWELINK && it.online && it.hasEnergy && it.switches.values.any { on -> on } }
                .forEach { Actions.requestLiveEnergy(context, it) }
            delay(90_000)
        }
    }
    // Kendiliğinden açılacak/kapanacak cihazlar (bekleyen kural adımı, döngü): kartta geri sayım. 5 sn'de bir yenilenir.
    var pendingTick by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) { while (true) { delay(5_000); pendingTick++ } }
    val pending = remember(version, pendingTick) {
        val rt = com.macerce.switchguard.data.RuntimeState.get(context)
        runCatching {
            com.macerce.switchguard.core.PendingChanges.computeChannels(
                store.engineAutomations(devices), rt.automationState, rt.scriptRuns, store.cycles, store.cycleRuns, store.groups,
                devices.associateBy { it.id }, System.currentTimeMillis(),
            )
        }.getOrDefault(emptyMap())
    }
    // Ayrı kanal kartı yalnız kendi kanalının süresini gösterir; cihaz kartı kanallarından en yakınını.
    fun pendingFor(d: DeviceSnapshot): com.macerce.switchguard.core.PendingChanges.Change? =
        if (d.viewChannel != null) pending["${d.id}/${d.viewChannel}"]?.change
        else pending.values.filter { it.deviceId == d.id }.minByOrNull { it.change.at }?.change
    val alarm = remember(version) { store.pendingAlarm }
    val monitoring = remember(version) { store.monitoringEnabled }
    val readiness = remember(version, resumed) {
        Readiness.issues(readinessInput(context, store)).filter { monitoring || it in Readiness.SHOWN_WHEN_STOPPED }
    }
    // eWeLink'e giriş ya da Tuya bağlantısı: ikisinden biri yeter.
    val loggedIn = remember(version) { store.hasAnyAccount }
    val monitoredIds = remember(version) { store.monitoredIds() }
    val layout = remember(version) { store.deviceLayout }
    // Gruplar ızgarada cihaz gibi durur (sıralanır, kategoriye girer); düğmeleri bütün üyeleri açıp kapatır.
    val groups = remember(version) { store.groups }
    // Alanların sanal grupları kart olarak gösterilmez: alan kartları ve alan sayfası onların yerini tutar.
    val shown = remember(version) { store.snapshotsWithGroups.filterNot { DeviceGroup.isArea(it.id) } }
    val groupCounts = remember(version) {
        val byId = devices.associateBy { it.id }
        groups.associate { it.deviceId to it.counts(byId) }
    }
    var editingGroup by rememberSaveable { mutableStateOf<String?>(null) }
    // Sürükle-bırak (masaüstündeki gibi): sürüklerken bölümler bellekteki sıradan kurulur, bırakınca sıra bir kez yazılır.
    val sortedIds = remember(version) { layout.sorted(shown).map { it.id } }
    val order = remember { DragOrder() }
    LaunchedEffect(sortedIds) { order.show(sortedIds) }
    val shownLayout = if (order.dragging) layout.copy(order = order.ids) else layout
    // Alan sayfası (Home Assistant'taki gibi): alan kartına dokununca yalnız o alanın cihazları gösterilir.
    val inviteDismissed = remember(version) { store.areasInviteDismissed }
    var openAreaId by rememberSaveable { mutableStateOf(sheetArea) }
    var relayPanelId by rememberSaveable { mutableStateOf<String?>(null) }
    val openArea = layout.categories.firstOrNull { it.id == openAreaId }
    // Alt sayfadaki alan silinirse ya da sayfa alandan çıkarsa sayfa kapanır.
    if (inSheet) LaunchedEffect(openArea == null) { if (openArea == null) onSheetClose() }
    val openAreaFn: (String) -> Unit = { if (!openAreaExternally(it)) openAreaId = it }
    val closeArea: () -> Unit = { if (inSheet) onSheetClose() else openAreaId = null }
    // Alan kartlarının sürükle-bırak sırası (cihazlarınki gibi): bırakınca bir kez kaydedilir.
    val areaOrder = remember { DragOrder() }
    val areaGroups = remember(version) { store.snapshotsWithGroups.filter { DeviceGroup.isArea(it.id) }.associateBy { it.id } }
    val areaSummaries = remember(version) { layout.categories.associate { it.id to AreaSummary.of(it.id, layout, devices) } }
    var editMode by rememberSaveable { mutableStateOf(false) }
    // Koruma kartındaki sayıya dokununca liste süzülür (açık / çevrimdışı / güç çeken); tekrar dokununca kalkar.
    var filter by rememberSaveable { mutableStateOf<DeviceFilter?>(null) }
    val sections = remember(shownLayout, shown, openArea, filter, editMode) {
        val f = filter
        // Ana ekranda gizlenen cihazlar yalnız düzenlemede (soluk) görünür; alan sayfasında hep görünür.
        val home = if (editMode) shown else shown.filterNot { it.id in shownLayout.hidden }
        if (f != null && openArea == null) listOf(DeviceSection(DeviceSection.Kind.ALL, null, shownLayout.sorted(home).filter { f.matches(it) }))
        else if (openArea == null) shownLayout.sections(home)
        else listOf(DeviceSection(DeviceSection.Kind.ALL, null, shownLayout.sorted(shown).filter { shownLayout.categoryOf[it.id] == openArea.id }))
    }
    val sectionOf = remember(sections) { sections.flatMap { s -> s.devices.map { it.id to s.key } }.toMap() }
    val currentSectionOf by rememberUpdatedState(sectionOf)
    val haptic = LocalHapticFeedback.current
    val gridState = rememberLazyGridState()
    // TV: uzun basılan kart taşıma modunda; yön tuşları kartı kaydırır, OK ya da Geri bitirir.
    var movingId by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = movingId != null) { movingId = null }

    editingGroup?.let { id ->
        BackHandler { editingGroup = null }
        Box(modifier) {
            GroupEditor(
                initial = groups.firstOrNull { it.id == id },
                devices = remember(version) { layout.sections(devices).flatMap { it.devices } },
                onSave = { store.saveGroup(it); editingGroup = null },
                onDelete = { store.deleteGroup(id); editingGroup = null },
                onBack = { editingGroup = null },
            )
        }
        return
    }
    // Mekân sayfası (ev, iş yeri planı): alan açılınca alanın sayfası üstte, geri dönünce plan.
    var openSiteId by rememberSaveable { mutableStateOf<String?>(null) }
    var siteFocus by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingSite by PendingSiteNav.target.collectAsStateWithLifecycle()
    if (!inSheet) LaunchedEffect(pendingSite) {
        pendingSite?.let { (sid, area) -> openAreaId = null; openSiteId = sid; siteFocus = area; PendingSiteNav.target.value = null }
    }
    var newSite by remember { mutableStateOf(false) }
    if (newSite) NewSiteDialog(onDismiss = { newSite = false }) { openSiteId = it }
    val sites = remember(version) { store.sites }
    // Kameralar sayfası; [openCamId] doluysa doğrudan o kameranın canlı görüntüsü.
    var showCameras by rememberSaveable { mutableStateOf(false) }
    var openCamId by rememberSaveable { mutableStateOf<String?>(null) }
    val cameras = remember(version) { store.cameras }
    val accessList = remember(version) { store.accessDevices }
    var accessEdit by remember { mutableStateOf<com.macerce.switchguard.core.AccessDevice?>(null) }
    var accessNew by remember { mutableStateOf(false) }
    accessEdit?.let { a -> AccessEditDialog(a) { accessEdit = null } }
    if (accessNew) AccessEditDialog(null) { accessNew = false }
    if (showCameras || openCamId != null) {
        Box(modifier) { CamerasScreen(onBack = { showCameras = false; openCamId = null }, initialOpen = openCamId) }
        return
    }
    openSiteId?.let { sid ->
        if (openArea == null && !editMode) {
            Box(modifier) { SiteScreen(sid, onBack = { openSiteId = null; siteFocus = null }, onOpenArea = { siteFocus = it; openAreaFn(it) }, onOpenDevice = onOpenDevice, onOpenCamera = { openCamId = it }, initialFocus = siteFocus) }
            return
        }
    }
    var showCategories by remember { mutableStateOf(false) }
    val saveLayout: (DeviceLayout) -> Unit = { store.deviceLayout = it }
    if (showCategories) CategoriesDialog(layout, saveLayout) { showCategories = false }
    var newArea by remember { mutableStateOf(false) }
    if (newArea) NameDialog(stringResource(R.string.area_new), "", onDismiss = { newArea = false }) { name ->
        val c = Category(UUID.randomUUID().toString(), name)
        saveLayout(store.deviceLayout.addCategory(c))
        openAreaFn(c.id)
    }
    var areaMembers by remember { mutableStateOf(false) }
    var areaRename by remember { mutableStateOf(false) }
    var areaExclude by remember { mutableStateOf(false) }
    var lanAdd by remember { mutableStateOf(false) }
    if (lanAdd) LanAddDialog { lanAdd = false }
    var haPanel by remember { mutableStateOf(false) }
    if (haPanel) HaPanelDialog { haPanel = false }
    if (openArea != null && areaExclude) AreaExcludeDialog(openArea, layout, devices, saveLayout) { areaExclude = false }
    if (openArea != null && areaMembers) AreaMembersDialog(openArea, layout, devices, saveLayout) { areaMembers = false }
    if (openArea != null && areaRename) NameDialog(stringResource(R.string.action_rename), openArea.name, onDismiss = { areaRename = false }) {
        saveLayout(store.deviceLayout.renameCategory(openArea.id, it))
    }
    BackHandler(enabled = editMode) { editMode = false }
    relayPanelId?.let { id ->
        // Canlı durum: panel açıkken röle değişince düğmeler de değişir; cihaz kaybolursa panel kapanır.
        val d = store.snapshotsWithGroups.firstOrNull { it.id == id }
        if (d == null) relayPanelId = null
        else RelayPanel(d, onDetails = { relayPanelId = null; onOpenDevice(id) }, onDismiss = { relayPanelId = null })
    }
    BackHandler(enabled = !editMode && openArea != null) { closeArea() }
    var refreshing by remember { mutableStateOf(false) }
    // Bağlantı yokken bulut cihazlarının durumu son bilinen: kartlar soluk (yerel ağdakiler güncel kalır).
    val stale = loggedIn && (!monitoring || connection.state in setOf(ConnState.STOPPED, ConnState.NO_INTERNET, ConnState.AUTH_ERROR, ConnState.ERROR))
    var areaConfirm by remember { mutableStateOf(false) }
    val areaAll: (Boolean) -> Unit = { on ->
        val area = openArea
        if (area != null) scope.launch {
            Actions.setGroup(context, DeviceGroup.areaDeviceId(area.id), on).onFailure {
                Toast.makeText(context, resources.getString(R.string.control_failed, it.message ?: ""), Toast.LENGTH_LONG).show()
            }
        }
    }
    if (areaConfirm && openArea != null) {
        ConfirmOffDialog(DeviceSnapshot(DeviceGroup.areaDeviceId(openArea.id), openArea.name, true, mapOf(0 to true)), 0,
            onDismiss = { areaConfirm = false }) { areaConfirm = false; areaAll(false) }
    }
    var menuOpen by remember { mutableStateOf(false) }
    var homeEnergy by rememberSaveable { mutableStateOf(false) }
    if (homeEnergy) HomeEnergyDialog(devices, onOpenDevice = { homeEnergy = false; onOpenDevice(it) }) { homeEnergy = false }

    val doRefresh: () -> Unit = {
        scope.launch {
            refreshing = true
            Actions.refresh(context)
            delay(1200) // Servis senkronu kısa sürer; göstergeyi bir süre tut.
            refreshing = false
        }
    }

    Column(modifier.fillMaxSize()) {
        AppTopBar(
            title = if (editMode) stringResource(R.string.action_edit_layout) else openArea?.name ?: stringResource(R.string.app_name),
            navigationIcon = { if (openArea != null && !editMode && !inSheet) BackButton { openAreaId = null } },
            small = openArea != null && !editMode,
            insets = if (inSheet) androidx.compose.foundation.layout.WindowInsets(0) else androidx.compose.material3.TopAppBarDefaults.windowInsets,
            modifier = if (inSheet) Modifier.padding(top = 14.dp) else Modifier,
            actions = {
                if (inSheet) {
                    SheetCloseButton(onSheetClose, Modifier.padding(end = 6.dp))
                } else if (editMode) {
                    val doneFocus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { if (tv) runCatching { doneFocus.requestFocus() } }
                    TextButton(onClick = { editMode = false }, modifier = Modifier.focusRequester(doneFocus).tvFocusRing()) {
                        Text(stringResource(R.string.action_done))
                    }
                } else {
                    val homeCtx = LocalContext.current
                    if (remember { com.macerce.switchguard.core.HomeLauncher.isDefault(homeCtx) }) {
                        IconButton(modifier = Modifier.tvFocusRing(), onClick = { com.macerce.switchguard.core.HomeLauncher.returnToSystemHome(homeCtx) }) {
                            Icon(Icons.Rounded.Apps, stringResource(R.string.board_system_home))
                        }
                    }
                    if (devices.isNotEmpty()) {
                        val ctx = LocalContext.current
                        IconButton(modifier = Modifier.tvFocusRing(), onClick = { StandbyActivity.start(ctx) }) {
                            Icon(Icons.Rounded.Nightlight, stringResource(R.string.board_menu))
                        }
                    }
                    if (devices.isNotEmpty()) {
                        IconButton(modifier = Modifier.tvFocusRing(), onClick = onOpenChat) {
                            Icon(Icons.Rounded.Mic, stringResource(R.string.chat_voice))
                        }
                    }
                    // Seyrek kullanılanlar ⋮ menüsünde: üst çubuk telefonda kalabalık olmasın.
                    Box {
                        IconButton(modifier = Modifier.tvFocusRing(), onClick = { menuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, stringResource(R.string.action_more))
                        }
                        androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            MenuEntry(Icons.Rounded.Refresh, R.string.action_refresh, enabled = loggedIn) { menuOpen = false; doRefresh() }
                            if (devices.isNotEmpty()) MenuEntry(Icons.Rounded.Tune, R.string.action_edit_layout) {
                                menuOpen = false; openAreaId = null; filter = null; editMode = true
                            }
                            if (devices.any { it.hasEnergy }) MenuEntry(Icons.Rounded.Bolt, R.string.home_energy) { menuOpen = false; homeEnergy = true }
                            if (loggedIn) MenuEntry(Icons.Rounded.Add, R.string.area_new) { menuOpen = false; newArea = true }
                            if (loggedIn) MenuEntry(Icons.Rounded.Home, R.string.site_new) { menuOpen = false; newSite = true }
                            MenuEntry(Icons.Rounded.Videocam, R.string.cam_title) { menuOpen = false; showCameras = true }
                            if (loggedIn) MenuEntry(Icons.Rounded.Lock, R.string.acc_add) { menuOpen = false; accessNew = true }
                            if (loggedIn) MenuEntry(Icons.Rounded.Router, R.string.lan_add) { menuOpen = false; lanAdd = true }
                            if (store.haServer != null) MenuEntry(Icons.Rounded.Home, R.string.ha_panel) { menuOpen = false; haPanel = true }
                        }
                    }
                }
            },
        )
        // Detaydan dönünce kumandanın odağı açılan kartın başlığına verilir. Kart geçiş animasyonu bitmeden
        // yerleşmemiş olabilir: kısa bir süre denenir; kart yoksa (cihaz kaldırıldı) vazgeçilir.
        val restoreFocus = remember { FocusRequester() }
        LaunchedEffect(restoreFocusTo) {
            if (restoreFocusTo == null) return@LaunchedEffect
            if (tv) {
                for (attempt in 1..20) {
                    // Bağlanmamış istekçi hata fırlatır; yeni Compose sürümleri başarıyı Boolean olarak döndürür.
                    val result = runCatching { restoreFocus.requestFocus() }.getOrNull()
                    if (result != null && result != false) break
                    delay(50)
                }
            }
            onFocusRestored()
        }
        val wide = isWideScreen()
        val list: @Composable () -> Unit = {
            // Akıllı ev uygulamaları gibi kutucuk ızgarası: telefonda iki sütun, geniş ekranda ekrana sığdığı kadar.
            // Büyük kartlar ve bilgi kartları tam satır.
            val full: (LazyGridItemSpanScope.() -> GridItemSpan) = { GridItemSpan(maxLineSpan) }
            val reorder = rememberReorderableLazyGridState(gridState) { from, to ->
                val a = from.key as? String
                val b = to.key as? String
                if (a != null && b != null && a.startsWith(AREA_KEY) && b.startsWith(AREA_KEY)) {
                    areaOrder.move(a.removePrefix(AREA_KEY), b.removePrefix(AREA_KEY))
                } else if (a != null && b != null && currentSectionOf[a] != null && currentSectionOf[a] == currentSectionOf[b]) {
                    // Bölümler arası taşıma yok: öncelik ve kategori kendi araçlarıyla değişir.
                    order.move(a, b)
                }
            }
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Adaptive(minSize = if (wide) 220.dp else 150.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = full) {
                    androidx.compose.animation.AnimatedVisibility(alarm.isNotEmpty(), enter = expandVertically(), exit = shrinkVertically()) {
                        AlarmBanner(alarm) { Actions.dismissAlarm(context) }
                    }
                }
                if (!editMode && openArea == null) {
                    item(span = full) {
                        if (loggedIn) {
                            GuardCard(connection.state, connection.detail, connection.lastSync, monitoring, devices, filter) { filter = if (filter == it) null else it }
                        } else {
                            LoginPromptCard(sessionLost = remember(version) { store.sessionLost })
                        }
                    }
                }
                // En üstte: yeni alan ve yerel ağdan Sonoff ekleme.
                if (!editMode && openArea == null && loggedIn && layout.categories.isEmpty()) {
                    item(key = "add-row", span = full) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { newArea = true }, modifier = Modifier.weight(1f).tvFocusRing(),
                                contentPadding = PaddingValues(horizontal = 12.dp)) {
                                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.area_new), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(onClick = { lanAdd = true }, modifier = Modifier.weight(1f).tvFocusRing(),
                                contentPadding = PaddingValues(horizontal = 12.dp)) {
                                Icon(Icons.Rounded.Router, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.lan_add), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                // Girişten önce yalnızca ikiz uyarısı: aynı eWeLink hesabıyla ikinci kopyada giriş, diğerinin oturumunu kapatır.
                val shownReadiness = if (loggedIn) readiness else readiness.filter { it in Readiness.SHOWN_WHEN_STOPPED }
                if (shownReadiness.isNotEmpty() && !editMode) {
                    item(span = full) { ReadinessCard(shownReadiness) }
                }
                if (!editMode && openArea == null) item(key = "local-away", span = full) { LocalAwayNote(devices) }
                if (loggedIn && devices.isEmpty()) {
                    item(span = full) { EmptyDevices(showTuyaHint = store.hasTuya) }
                }
                if (editMode) {
                    item(key = "edit-hint", span = full) {
                        LayoutEditHint(onCategories = { showCategories = true }, onAddGroup = { editingGroup = NEW_AUTOMATION })
                    }
                }
                if (!editMode && openArea != null) {
                    item(key = "area-hero", span = full) {
                        AreaHero(
                            openArea, areaSummaries[openArea.id] ?: AreaSummary.of(emptyList()),
                            onAll = { on ->
                                if (store.needsConfirm(DeviceGroup.areaDeviceId(openArea.id), on)) areaConfirm = true else areaAll(on)
                            },
                            onMembers = { areaMembers = true },
                            onRename = { areaRename = true },
                            excluded = remember(layout, devices) {
                                devices.count { layout.categoryOf[it.id] == openArea.id && it.id in layout.allExcluded && it.switches.isNotEmpty() }
                            },
                            onExclude = { areaExclude = true },
                        )
                    }
                    val areaAccess = accessList.filter { layout.categoryOf[it.deviceId] == openArea.id }
                    if (areaAccess.isNotEmpty()) item(key = "area-access", span = full) {
                        AccessStrip(areaAccess, devices) { accessEdit = it }
                    }
                    val areaCams = cameras.filter { layout.categoryOf[it.deviceId] == openArea.id }
                    if (areaCams.isNotEmpty()) item(key = "area-cams", span = full) {
                        CamerasStrip(areaCams, stringResource(R.string.cam_title)) { openCamId = it }
                    }
                    if (sections.first().devices.isEmpty()) {
                        item(key = "area-empty", span = full) {
                            Text(stringResource(R.string.category_no_devices), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
                        }
                    }
                }
                val f = filter
                if (f != null && !editMode && openArea == null) item(key = "filter", span = full) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.InputChip(
                            selected = true, onClick = { filter = null }, modifier = Modifier.tvFocusRing(),
                            label = { Text(stringResource(f.label) + " · " + sections.sumOf { it.devices.size }) },
                            trailingIcon = { Icon(Icons.Rounded.Close, stringResource(R.string.action_clear), Modifier.size(18.dp)) },
                        )
                    }
                }
                if (openArea == null && !editMode && filter == null && accessList.isNotEmpty()) item(key = "access", span = full) {
                    AccessStrip(accessList, devices) { accessEdit = it }
                }
                if (openArea == null && !editMode && filter == null && cameras.isNotEmpty()) item(key = "cams", span = full) {
                    CamerasStrip(cameras, stringResource(R.string.cam_title)) { openCamId = it }
                }
                // Mekânlar (ev, iş yeri): 3B plan kartları; dokununca mekânın planı açılır.
                if (openArea == null && !editMode && filter == null && loggedIn && devices.isNotEmpty()) item(key = "sites", span = full) {
                    SitesStrip(sites, devices, onOpen = { openSiteId = it }, onNew = { newSite = true })
                }
                // Ana sayfada alan kartları (Home Assistant'ın alanları gibi); dokununca alanın sayfası açılır.
                // Cihaz kartları gibi basılı tutup sürüklenir; düzenlemede araç çubuğu (taşı, boyut, simge, gizle, sil).
                if (openArea == null && devices.isNotEmpty() && filter == null) {
                    if (layout.categories.isEmpty()) {
                        if (!editMode && !inviteDismissed) item(key = "area-invite", span = full) {
                            AreaInviteCard(onCreate = { newArea = true }, onDismiss = { store.areasInviteDismissed = true })
                        }
                    } else {
                        val byId = layout.categories.associateBy { it.id }
                        val ordered = areaOrder.displayed(layout.categories.map { it.id }).mapNotNull { byId[it] }
                        val areaList = ordered.filter { editMode || it.id !in layout.hidden }
                        if (areaList.isNotEmpty()) item(key = "areas-title", span = full) {
                            Text(stringResource(R.string.areas_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(start = 4.dp, top = 6.dp))
                        }
                        itemsIndexed(
                            areaList, key = { _, area -> AREA_KEY + area.id },
                            span = { _, area -> if (editMode || area.id in layout.areaLarge) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                        ) { i, area ->
                            ReorderableItem(reorder, key = AREA_KEY + area.id) { isDragging ->
                                val lift by animateFloatAsState(if (isDragging) 1f else 0f, label = "areaLift")
                                val members = remember(layout, devices, area.id) {
                                    layout.sorted(devices.filter { layout.categoryOf[it.id] == area.id && !DeviceGroup.isGroup(it.id) && !it.sensorOnly && it.switches.isNotEmpty() })
                                }
                                AreaTile(
                                    area, areaSummaries[area.id] ?: AreaSummary.of(emptyList()),
                                    onOpen = { if (!areaOrder.dragging) openAreaFn(area.id) },
                                    large = area.id in layout.areaLarge,
                                    group = areaGroups[DeviceGroup.areaDeviceId(area.id)],
                                    members = members,
                                    controls = !editMode,
                                    hidden = area.id in layout.hidden,
                                    editBar = if (editMode) {
                                        { AreaEditBar(area, layout, canBack = i > 0, canForward = i < areaList.lastIndex, onChange = saveLayout) }
                                    } else null,
                                    modifier = Modifier
                                        .graphicsLayer {
                                            val scale = 1f + 0.03f * lift
                                            scaleX = scale
                                            scaleY = scale
                                            shadowElevation = 16.dp.toPx() * lift
                                            shape = RoundedCornerShape(20.dp)
                                            clip = false
                                        }
                                        .then(
                                            if (tv) Modifier
                                            else Modifier.longPressDraggableHandle(
                                                onDragStarted = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    areaOrder.begin(layout.categories.map { it.id })
                                                },
                                                onDragStopped = {
                                                    val ids = areaOrder.end()
                                                    if (ids != null) store.deviceLayout = store.deviceLayout.orderCategories(ids)
                                                    else if (!editMode) editMode = true
                                                },
                                            ),
                                        ),
                                )
                            }
                        }
                    }
                }
                for (section in sections) {
                    // Düzenleme dışında boş kategori başlığı gösterilmez.
                    if (section.devices.isEmpty() && !editMode) continue
                    val headed = section.kind != DeviceSection.Kind.ALL
                    val collapsed = headed && section.key in layout.collapsed && !editMode
                    if (headed) {
                        item(key = "h-" + section.key, span = full) {
                            LayoutSectionHeader(sectionTitle(section), section.devices.size, collapsed) {
                                saveLayout(layout.toggleCollapsed(section.key))
                            }
                        }
                    }
                    if (section.devices.isEmpty()) {
                        item(key = "e-" + section.key, span = full) {
                            Text(
                                stringResource(R.string.category_no_devices),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                    if (!collapsed) {
                        // Düzenleme dışında yarım kartlar çiftlenir: geniş kartın önünde tek kalan yarım kartın yanı boş kalmaz.
                        // "Kanalları ayrı kart olarak göster": her kanal kendi kartı (düzenlemede cihaz tek kart kalır).
                        val expanded = if (editMode) section.devices else section.devices.flatMap { d ->
                            if (d.id in layout.split && d.isMultiChannel) d.switches.keys.sorted().map { ch ->
                                d.channelView(ch, d.channelNames[ch] ?: "${d.name} · " + resources.getString(R.string.channel_n, ch + 1))
                            } else listOf(d)
                        }
                        val packed = if (editMode) expanded else DeviceLayout.packHalves(expanded) { layout.isLarge(it) }
                        itemsIndexed(
                            packed,
                            key = { _, d -> d.viewChannel?.let { "${d.id}#ch$it" } ?: d.id },
                            // Düzenlemede her kart tam satır: düzen araçları sığsın.
                            span = { _, d -> if (editMode || layout.isLarge(d)) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                        ) { i, device ->
                            ReorderableItem(reorder, key = device.viewChannel?.let { "${device.id}#ch$it" } ?: device.id) { isDragging ->
                                // Kalkan kart: hafif büyür ve gölgelenir; yalnızca çizim katmanı değişir.
                                val lift by animateFloatAsState(if (isDragging) 1f else 0f, label = "lift")
                                val moving = tv && movingId == device.id && !editMode
                                val targets = if (moving) moveTargets(gridState, packed.map { it.id }, i) else null
                                val bringIntoView = remember { BringIntoViewRequester() }
                                LaunchedEffect(moving, i) { if (moving) runCatching { bringIntoView.bringIntoView() } }
                                DeviceTile(
                                    device,
                                    large = editMode || layout.isLarge(device),
                                    monitored = device.id in monitoredIds,
                                    priority = device.id in layout.priority,
                                    // Uzun basıp bırakınca (sürüklemeden) dokunuş detayı açmasın. Grubun detayı düzenleyicisidir.
                                    onClick = {
                                        if (!editMode && !order.dragging && movingId == null) {
                                            if (DeviceGroup.isGroup(device.id)) editingGroup = device.id.removePrefix(DeviceGroup.PREFIX)
                                            // Çok röleli cihaz: tek dokunuşta röleleri açıp kapatma paneli (detay panelden açılır).
                                            else if (device.isMultiChannel && !device.sensorOnly) relayPanelId = device.id
                                            else onOpenDevice(device.id)
                                        }
                                    },
                                    // Dokunmatikte uzun basma sürüklemeyi başlatır (aşağıda); TV'de taşıma modunu açar.
                                    onLongClick = if (tv) ({
                                        movingId = device.id
                                        Toast.makeText(context, R.string.layout_move_hint, Toast.LENGTH_SHORT).show()
                                    }) else null,
                                    focusRequester = if (device.id == restoreFocusTo) restoreFocus else null,
                                    groupCounts = groupCounts[device.id],
                                    pending = pendingFor(device),
                                    stale = stale && device.cloud != Cloud.LAN && !DeviceGroup.isGroup(device.id),
                                    moveArrows = targets?.let { t -> MoveArrows(t.left != null, t.right != null, t.up != null, t.down != null) },
                                    editBar = if (editMode) {
                                        { LayoutEditBar(device, layout, shown, canUp = i > 0, canDown = i < section.devices.lastIndex, onChange = saveLayout) }
                                    } else null,
                                    modifier = Modifier
                                        .alpha(if (editMode && device.id in layout.hidden) 0.5f else 1f)
                                        .bringIntoViewRequester(bringIntoView)
                                        .graphicsLayer {
                                            val scale = 1f + 0.03f * lift
                                            scaleX = scale
                                            scaleY = scale
                                            shadowElevation = 16.dp.toPx() * lift
                                            shape = RoundedCornerShape(24.dp)
                                            clip = false
                                        }
                                        .then(
                                            if (tv) {
                                                Modifier
                                                    .onFocusChanged { if (moving && !it.hasFocus) movingId = null }
                                                    .onPreviewKeyEvent { e ->
                                                        if (!moving || targets == null) return@onPreviewKeyEvent false
                                                        val down = e.type == KeyEventType.KeyDown
                                                        val target = when (e.key) {
                                                            Key.DirectionLeft -> targets.left
                                                            Key.DirectionRight -> targets.right
                                                            Key.DirectionUp -> targets.up
                                                            Key.DirectionDown -> targets.down
                                                            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                                                                // Taşımayı açan uzun basışın tekrarları bitirmesin; yeni basış bitirir.
                                                                if (down && e.nativeKeyEvent.repeatCount == 0) movingId = null
                                                                return@onPreviewKeyEvent true
                                                            }
                                                            else -> return@onPreviewKeyEvent false
                                                        }
                                                        // Kenarda (ok yoksa) tuş yutulur: odak karttan kaçmasın.
                                                        if (down && target != null) saveLayout(layout.move(device.id, target - i, shown))
                                                        true
                                                    }
                                            } else {
                                                Modifier.longPressDraggableHandle(
                                                    onDragStarted = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        order.begin(sortedIds)
                                                    },
                                                    onDragStopped = {
                                                        // Yeni sıra bırakınca bir kez kaydedilir; kart yerinden oynamadıysa
                                                        // eskisi gibi uzun basma düzenleme modunu açar.
                                                        val ids = order.end()
                                                        if (ids != null) store.deviceLayout = store.deviceLayout.copy(order = ids)
                                                        else if (!editMode) editMode = true
                                                    },
                                                )
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }
                // Ana ekranda gizlenenler: sayısı en altta; dokununca düzenleme açılır (orada soluk görünür, göz ile geri alınır).
                if (!editMode && openArea == null && filter == null) {
                    val known = devices.map { it.id }.toSet() + layout.categories.map { it.id } + groups.map { it.deviceId }
                    val hiddenCount = layout.hidden.count { it in known }
                    if (hiddenCount > 0) item(key = "hidden-hint", span = full) {
                        TextButton(onClick = { editMode = true }, modifier = Modifier.tvFocusRing()) {
                            Icon(Icons.Rounded.VisibilityOff, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.hidden_items, hiddenCount))
                        }
                    }
                }
            }
        }
        // TV'de çekip yenileme yok (dokunmatik hareket); göstergesi de çizilmesin.
        if (tv) Box(Modifier.fillMaxSize()) { list() }
        else PullToRefreshBox(isRefreshing = refreshing, onRefresh = doRefresh, modifier = Modifier.fillMaxSize()) { list() }
    }
}

@Composable
private fun AlarmBanner(lines: List<String>, onDismiss: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Alarm, null, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    pluralStringResource(R.plurals.alarm_banner_title, lines.size, lines.size),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.height(12.dp))
            lines.reversed().take(6).forEach {
                Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))
            }
            if (lines.size > 6) {
                Text(stringResource(R.string.alarm_banner_more, lines.size - 6), style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().height(56.dp).tvFocusRing(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Icon(Icons.Rounded.AlarmOff, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_dismiss_alarm), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

/**
 * Koruma kartı: izlemenin durumu, son güncelleme ve cihaz sayaçları. Canlıyken marka renginde, sorun varken
 * turuncu-kırmızı, izleme kapalıyken sade kart.
 */
@Composable
private fun GuardCard(
    state: ConnState, detail: String, lastSync: Long, monitoring: Boolean, devices: List<DeviceSnapshot>,
    filter: DeviceFilter?, onFilter: (DeviceFilter) -> Unit,
) {
    val context = LocalContext.current
    val dark = LocalDarkTheme.current
    // "2 dk önce" metni kendiliğinden güncellensin.
    val now by produceState(System.currentTimeMillis()) {
        while (true) { delay(30_000); value = System.currentTimeMillis() }
    }
    val shown = if (monitoring) state else ConnState.STOPPED
    val problem = shown in setOf(ConnState.NO_INTERNET, ConnState.AUTH_ERROR, ConnState.ERROR)
    val branded = shown != ConnState.STOPPED
    val background: Brush = when {
        problem -> Brand.problem(dark)
        branded -> Brand.guard(dark)
        else -> SolidColor(tileColor())
    }
    val content = if (branded) Brand.onActive else MaterialTheme.colorScheme.onSurface
    val muted = if (branded) Brand.onActive.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(background).padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).background(if (branded) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    when {
                        problem -> Icons.Rounded.GppMaybe
                        branded -> Icons.Rounded.Shield
                        else -> Icons.Rounded.RemoveModerator
                    },
                    contentDescription = null,
                    tint = if (branded) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(connTitle(shown)), style = MaterialTheme.typography.titleMedium, color = content, maxLines = 1)
                val sub = when {
                    !monitoring -> stringResource(R.string.monitoring_off_hint)
                    detail.isNotEmpty() -> detail
                    lastSync > 0 -> stringResource(
                        R.string.last_update,
                        // "now" 30 sn'de bir tazelenir; arada gelen senkron onu geçerse "… sonra" yazmasın.
                        DateUtils.getRelativeTimeSpanString(lastSync, maxOf(now, lastSync), DateUtils.SECOND_IN_MILLIS).toString(),
                    )
                    devices.isEmpty() -> pluralStringResource(R.plurals.device_count, devices.size, devices.size)
                    else -> stringResource(R.string.guard_ready)
                }
                Text(sub, style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // İzleme açıkken etiketli "Durdur" (en az 48 dp); sonucu açıklayan pencereyi açar, doğrudan durdurmaz.
            if (monitoring) {
                var askStop by remember { mutableStateOf(false) }
                TextButton(
                    onClick = { askStop = true },
                    modifier = Modifier.heightIn(min = 48.dp).tvFocusRing(),
                    colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = content),
                ) {
                    Icon(Icons.Rounded.Stop, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_stop_short), style = MaterialTheme.typography.labelLarge)
                }
                if (askStop) StopMonitoringDialog(onDismiss = { askStop = false })
            }
        }
        OfflineNotice(devices, now, content, muted)
        if (devices.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            val on = devices.count { d -> d.online && d.switches.values.any { it } }
            val offline = devices.count { !it.online }
            // Ev toplamı: ana sayaç varsa sayaç, yoksa ölçen cihazlar (Ev enerjisi ile aynı hesap).
            val power = com.macerce.switchguard.core.HomeEnergy.livePower(devices) ?: 0.0
            Row(Modifier.fillMaxWidth()) {
                Stat(devices.size.toString(), stringResource(R.string.stat_devices), content, muted, Modifier.weight(1f))
                Stat(on.toString(), stringResource(R.string.stat_on), content, muted, Modifier.weight(1f),
                    selected = filter == DeviceFilter.ON) { onFilter(DeviceFilter.ON) }
                Stat(
                    offline.toString(), stringResource(R.string.stat_offline),
                    if (offline > 0 && !branded) StatusColors.offline else content, muted, Modifier.weight(1f),
                    selected = filter == DeviceFilter.OFFLINE,
                ) { onFilter(DeviceFilter.OFFLINE) }
                val fromMeter = com.macerce.switchguard.core.HomeEnergy.meterIds(devices).isNotEmpty()
                if (devices.any { it.hasEnergy }) Stat(formatWatts(power), stringResource(if (fromMeter) R.string.stat_power_meter else R.string.stat_power), content, muted, Modifier.weight(1.3f),
                    selected = filter == DeviceFilter.POWER) { onFilter(DeviceFilter.POWER) }
            }
        }
        if (!monitoring) {
            Spacer(Modifier.height(12.dp))
            Button(onClick = { Actions.startMonitoring(context) }, modifier = Modifier.fillMaxWidth().height(46.dp).tvFocusRing()) {
                Icon(Icons.Rounded.PlayArrow, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.action_start_monitoring), style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

/**
 * İzlemeyi durdurma penceresi: durunca bu telefondaki kuralların ve alarm takibinin duracağını söyler. Etkin alarm
 * varsa "Yalnız sesi sustur" ayrı seçenektir (izleme sürer); Vazgeç'te hiçbir şey değişmez.
 */
@Composable
private fun StopMonitoringDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val alarm = remember { Store.get(context).pendingAlarm.isNotEmpty() }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Stop, null) },
        title = { Text(stringResource(R.string.stop_monitoring_title)) },
        text = {
            Column {
                Text(stringResource(R.string.stop_monitoring_body))
                if (alarm) {
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.stop_monitoring_alarm), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); Actions.stopMonitoring(context) }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.action_stop_monitoring))
            }
        },
        dismissButton = {
            Row {
                if (alarm) TextButton(onClick = { onDismiss(); Actions.dismissAlarm(context) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.action_silence_only))
                }
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

/**
 * Koruma kartında çevrimdışı cihaz uyarısı: tek cihazsa adı ve ne zamandır bağlı olmadığı ("Son bağlantı 09.32 ·
 * 9 dk önce"), birden fazlaysa sayısı. Zaman servisin kaydettiği kopma anıdır; bilinmiyorsa yalnız ad.
 */
@Composable
private fun OfflineNotice(devices: List<DeviceSnapshot>, now: Long, content: Color, muted: Color) {
    val context = LocalContext.current
    val offline = devices.filter { !it.online && !DeviceGroup.isGroup(it.id) }
    if (offline.isEmpty()) return
    val since = remember(offline.map { it.id }) { com.macerce.switchguard.data.RuntimeState.get(context).offlineSince }
    Spacer(Modifier.height(10.dp))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.CloudOff, null, tint = content, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            val title = if (offline.size == 1) stringResource(R.string.offline_notice_one, offline[0].name)
            else stringResource(R.string.offline_notice_many, offline.size)
            Text(title, style = MaterialTheme.typography.titleSmall, color = content, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val at = offline.mapNotNull { since[it.id] }.minOrNull()
            if (at != null) {
                val clock = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(at))
                val ago = DateUtils.getRelativeTimeSpanString(at, maxOf(now, at), DateUtils.MINUTE_IN_MILLIS).toString()
                Text(stringResource(R.string.offline_notice_since, clock, ago), style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, color: Color, muted: Color, modifier: Modifier = Modifier, selected: Boolean = false, onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier.clip(shape)
            .then(if (selected) Modifier.background(color.copy(alpha = 0.16f), shape) else Modifier)
            .then(onClick?.let { Modifier.tvFocusRing(shape).clickable(onClick = it) } ?: Modifier)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LoginPromptCard(sessionLost: Boolean) {
    val context = LocalContext.current
    SectionCard(horizontalPadding = 0) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (sessionLost) {
                    IconBadge(Icons.Rounded.Key, MaterialTheme.colorScheme.onErrorContainer, MaterialTheme.colorScheme.errorContainer)
                } else {
                    IconBadge(Icons.Rounded.Key, MaterialTheme.colorScheme.onPrimaryContainer, MaterialTheme.colorScheme.primaryContainer)
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        stringResource(if (sessionLost) R.string.session_lost_title else R.string.login_needed_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = if (sessionLost) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                    Text(
                        stringResource(if (sessionLost) R.string.session_lost_body else R.string.login_needed_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (sessionLost) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.session_lost_tip), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = { LoginActivity.start(context) }, modifier = Modifier.fillMaxWidth().tvFocusRing()) {
                Text(stringResource(if (sessionLost) R.string.action_relogin else R.string.action_login))
            }
        }
    }
}

@Composable
private fun EmptyDevices(showTuyaHint: Boolean) {
    Column(
        Modifier.fillMaxWidth().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.CloudOff, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.no_devices), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (showTuyaHint) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.tuya_shared_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Cihaz kutucuğu. Küçüğü yarım satırdır: simge, ad, durum ve tek kanallıysa güç düğmesi. Büyüğü tam satırdır;
 * çok kanallı cihazda her kanal için ayrı düğme taşır. Açık (ve çevrimiçi) tek kanallı cihazın kutucuğu marka
 * renginde parlar; çevrimdışı cihaz soluk görünür.
 *
 * Dokunmatikte kutucuğun tamamı detayı açar (uzun basış düzenleme). Kumandada kutucuk bir odak grubudur:
 * zemin detayı açar, düğmeler ayrı ayrı seçilir; içlerinden biri seçiliyken kutucuğun çerçevesi yanar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeviceTile(
    device: DeviceSnapshot,
    large: Boolean,
    monitored: Boolean,
    priority: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    editBar: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    /** Grup kartı: (açık, toplam) üye sayısı; normal cihazda null. */
    groupCounts: Pair<Int, Int>? = null,
    /** Bağlantı yok: durum son bilinen (soluk kart, "son bilinen"). */
    stale: Boolean = false,
    moveArrows: MoveArrows? = null,
    /** Kendiliğinden açılacak/kapanacaksa geri sayım. */
    pending: com.macerce.switchguard.core.PendingChanges.Change? = null,
) {
    val tv = LocalIsTv.current
    val dark = LocalDarkTheme.current
    val anyOn = device.switches.values.any { it }
    // Çok kanallıda kanal düğmeleri kendi durumunu gösterir; kutucuğun kendisi renklenmez.
    // Bekleme panosuyla aynı dil: açık cihazın kartı düz kalır; simgesi türünün renginde dolar, kenarı o renkte ince çizgi.
    val lit = anyOn && device.online && !device.isMultiChannel && editBar == null
    val active = false
    val kindColor = remember(device.name, device.isMultiChannel, device.hasEnergy, device.cloud, device.sensorOnly) { DeviceKinds.of(device).onColor() }
    val shape = RoundedCornerShape(20.dp)
    // Çevrimdışı cihaz (grup değilse) kırmızımsı zemin + kırmızı çerçeveyle öne çıkar.
    val warn = !device.online && groupCounts == null
    val background: Brush = when {
        warn -> SolidColor(Brand.warnTile(dark))
        lit -> SolidColor(kindColor.copy(alpha = if (dark) 0.10f else 0.08f).compositeOver(tileColor()))
        else -> SolidColor(tileColor())
    }
    val controls = editBar == null

    Column(
        modifier
            .fillMaxWidth()
            .then(if (tv && controls) Modifier.tvFocusRing(shape).focusGroup() else Modifier)
            .clip(shape)
            .background(background)
            .then(
                when {
                    warn -> Modifier.border(1.5.dp, Brand.alarm, shape)
                    lit -> Modifier.border(1.5.dp, kindColor.copy(alpha = 0.6f), shape)
                    else -> Modifier
                }
            ),
    ) {
        Box {
            // Zemin: dokununca detay. İçerik onun üstündedir; düğmeler kendi dokunuşlarını alır.
            if (controls) {
                Box(
                    Modifier
                        .matchParentSize()
                        .then(focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
                        .combinedClickable(onClick = onClick, onLongClick = onLongClick),
                )
            }
            CompositionLocalProvider(LocalStale provides stale) {
                Box(Modifier.alpha(if (stale) 0.55f else 1f)) {
                    if (large) LargeTileContent(device, active, monitored, priority, controls, groupCounts)
                    else SmallTileContent(device, active, monitored, priority, controls, groupCounts)
                }
            }
            if (moveArrows != null) MoveArrowsOverlay(moveArrows, shape)
        }
        if (pending != null && controls) PendingBadge(device, pending, Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp))
        editBar?.invoke()
    }
}

/** "Kapanmasına 4 dk 12 sn" geri sayımı; kendi saatiyle saniyede bir yenilenir (kartın geri kalanı yeniden çizilmez). */
@Composable
private fun PendingBadge(device: DeviceSnapshot, change: com.macerce.switchguard.core.PendingChanges.Change, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(change.at) { while (now < change.at) { delay(1_000); now = System.currentTimeMillis() } }
    val left = change.at - now
    if (left <= 0) return
    val time = com.macerce.switchguard.core.DurationText.format(left + 999, com.macerce.switchguard.data.EventLog.durations(context))
    val text = buildString {
        if (device.isMultiChannel) append(channelName(device, change.channel)).append(" · ")
        append(stringResource(if (change.on) R.string.pending_on_in else R.string.pending_off_in, time))
    }
    val color = if (change.on) MaterialTheme.colorScheme.primary else if (LocalDarkTheme.current) Brand.amber else Color(0xFFB26A00)
    Row(
        modifier.clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Timer, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Kutucuğun simgesi: cihaz türüne göre; açıkken beyaz halka, kapalıyken sade, çevrimdışıyken bulut. */
@Composable
fun DeviceGlyph(device: DeviceSnapshot, active: Boolean, size: Int = 42) {
    val scheme = MaterialTheme.colorScheme
    val kind = remember(device.name, device.isMultiChannel, device.hasEnergy, device.cloud, device.sensorOnly, SensorKind.DOOR in device.sensors) { DeviceKinds.of(device) }
    val anyOn = device.switches.values.any { it }
    val raised = raisedOnTile()
    val (bg, tint) = when {
        !device.online -> raised to Brand.alarm
        active -> Color.White.copy(alpha = 0.2f) to Color.White
        // Açık: türünün renginde dolu daire (bekleme panosundaki gibi); çok kanallıda kanal düğmeleri gösterir.
        anyOn && !device.isMultiChannel -> kind.onColor() to Color(0xFF1C1C1C)
        anyOn -> scheme.primaryContainer to scheme.onPrimaryContainer
        else -> raised to scheme.onSurfaceVariant
    }
    IconBadge(kind.icon(), tint, bg, size)
}

/**
 * Sensör değerlerinin kısa özeti: "23,5 °C · 55 %", "Kapı açık". Pil ve ışık yalnızca başka değer yoksa gösterilir.
 */
@Composable
fun sensorSummary(device: DeviceSnapshot): String {
    if (device.sensors.isEmpty()) return ""
    if (device.printer != null || SensorKind.PRINTING in device.sensors) return printerSummary(device)
    val main = device.sensors.filterKeys { it != SensorKind.BATTERY && it != SensorKind.ILLUMINANCE }.ifEmpty { device.sensors }
    val res = LocalContext.current.resources
    return main.entries.joinToString(" · ") { (k, v) ->
        if (k.binary) res.getString(k.stateLabel(v >= 0.5)) else formatSensor(k, v)
    }
}

/** Durum satırı: "Açık · 118 W", "2/4 açık", "Kapalı" ya da kırmızı "Çevrimdışı". */
@Composable
private fun TileStatus(device: DeviceSnapshot, active: Boolean, monitored: Boolean, groupCounts: Pair<Int, Int>? = null) {
    val stale = LocalStale.current
    val lastKnown = stringResource(R.string.last_known)
    val muted = if (active) Brand.onActive.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        val onCount = device.switches.values.count { it }
        val sensorText = sensorSummary(device)
        // Ana birim (SPM-Main): bağlı alt röle sayısı (en çok 32).
        val hubContext = LocalContext.current
        val subCount = if (device.isHub) remember(device.id, device.online) {
            com.macerce.switchguard.data.Store.get(hubContext).snapshots.count { it.parentId == device.id }
        } else 0
        val hubText = if (device.isHub) stringResource(R.string.hub_subs_short, subCount) else ""
        val text = buildString {
            append(
                when {
                    !device.online -> stringResource(R.string.label_offline_title)
                    groupCounts != null -> stringResource(R.string.channels_on_short, groupCounts.first, groupCounts.second)
                    // Ana birim (SPM-Main): rölesi yok, yalnız bağlı olduğu söylenir.
                    device.isHub -> hubText
                    // Yalnız ölçer (Shelly EM, PM Mini): durum yerine güç.
                    device.sensorOnly -> sensorText.ifEmpty { device.power?.let { formatWatts(it) }.orEmpty() }
                    device.isMultiChannel -> stringResource(R.string.channels_on_short, onCount, device.switches.size)
                    onCount > 0 -> stringResource(R.string.state_on_title)
                    else -> stringResource(R.string.state_off_title)
                }
            )
            // Güç yalnız gerçekten çekiyorsa: kapalı prizde "Kapalı · 0 W" kalabalık.
            device.power?.takeIf { device.online && device.hasEnergy && it >= 1 && !(device.sensorOnly && sensorText.isEmpty()) }?.let { append(" · ").append(formatWatts(it)) }
            // Röleli sensörlü cihaz (TH16, THR320): "Açık · 23,5 °C".
            if (device.online && !device.sensorOnly && sensorText.isNotEmpty()) append(" · ").append(sensorText)
            if (stale && device.online) append(" · ").append(lastKnown)
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (!device.online) Brand.alarm else muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        // Grup izlenmez (üyeleri izlenir): zil simgesi yok.
        if (groupCounts != null) return@Row
        Spacer(Modifier.width(6.dp))
        Icon(
            if (monitored) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
            contentDescription = stringResource(if (monitored) R.string.monitored else R.string.not_monitored),
            tint = when {
                active -> Brand.onActive.copy(alpha = if (monitored) 0.95f else 0.6f)
                monitored -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            },
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun TileName(device: DeviceSnapshot, active: Boolean, priority: Boolean, large: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            device.name,
            style = if (large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
            color = if (active) Brand.onActive else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (priority) {
            Icon(
                Icons.Rounded.Star,
                contentDescription = stringResource(R.string.section_priority),
                tint = if (active) Brand.onActive else MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp).size(16.dp),
            )
        }
    }
}

@Composable
private fun SmallTileContent(device: DeviceSnapshot, active: Boolean, monitored: Boolean, priority: Boolean, controls: Boolean, groupCounts: Pair<Int, Int>?) {
    // En az yükseklik: aynı satırdaki kutucuklar (bir ad tek, biri iki satır) aynı boyda görünsün.
    Column(
        Modifier.fillMaxWidth().heightIn(min = 148.dp).padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.Top) {
            DeviceGlyph(device, active)
            Spacer(Modifier.weight(1f))
            if (controls && !device.isMultiChannel && device.switches.size == 1) {
                val (channel, on) = device.switches.entries.first()
                val control = rememberSwitchControl(device, channel, on)
                PowerButton(control.shown, control.busy, device.online, control.toggle, size = 42.dp, onBrand = active)
            }
        }
        Column(Modifier.padding(top = 14.dp)) {
            TileName(device, active, priority, large = false)
            Spacer(Modifier.height(2.dp))
            TileStatus(device, active, monitored, groupCounts)
            // Çok kanallı cihaz küçük kartta da kanal kanal açılıp kapanır (detaya girmeden).
            if (controls && device.isMultiChannel) {
                Spacer(Modifier.height(10.dp))
                ChannelButtons(device, height = 36, compact = true)
            }
        }
    }
}

@Composable
private fun LargeTileContent(device: DeviceSnapshot, active: Boolean, monitored: Boolean, priority: Boolean, controls: Boolean, groupCounts: Pair<Int, Int>?) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DeviceGlyph(device, active, size = 46)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                TileName(device, active, priority, large = true)
                Spacer(Modifier.height(2.dp))
                TileStatus(device, active, monitored, groupCounts)
            }
            if (controls && !device.isMultiChannel && device.switches.size == 1) {
                Spacer(Modifier.width(12.dp))
                val (channel, on) = device.switches.entries.first()
                val control = rememberSwitchControl(device, channel, on)
                PowerButton(control.shown, control.busy, device.online, control.toggle, size = 48.dp, onBrand = active)
            }
        }
        if (controls && device.isMultiChannel) {
            Spacer(Modifier.height(14.dp))
            ChannelButtons(device)
        }
    }
}

/** Çok kanallı cihazın kanal düğmeleri: satır başına en çok dört, her biri kanal numarası ve (ölçülüyorsa) gücü. */
@Composable
fun ChannelButtons(device: DeviceSnapshot, modifier: Modifier = Modifier, height: Int = 64, compact: Boolean = false) {
    val channels = device.switches.toSortedMap().entries.toList()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        channels.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp)) {
                row.forEach { (channel, on) ->
                    ChannelButton(device, channel, on, Modifier.weight(1f).height(height.dp), compact)
                }
                // Son satır eksikse düğmeler genişlemesin: boş yer tutucular.
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ChannelButton(device: DeviceSnapshot, channel: Int, on: Boolean, modifier: Modifier, compact: Boolean = false) {
    val control = rememberSwitchControl(device, channel, on)
    val scheme = MaterialTheme.colorScheme
    val shown = control.shown
    val enabled = device.online
    val shape = RoundedCornerShape(if (compact) 12.dp else 18.dp)
    val bg = when {
        !enabled -> Color.Transparent
        shown -> scheme.primary
        else -> raisedOnTile()
    }
    val fg = when {
        !enabled -> scheme.outline
        shown -> scheme.onPrimary
        else -> scheme.onSurfaceVariant
    }
    val label = channelName(device, channel)
    // Adlı kanal (Havuz motoru 1): düğmede numara yerine kısa ad.
    val short = device.channelNames[channel]
    val state = stringResource(if (shown) R.string.state_on_title else R.string.state_off_title)
    Box(
        modifier
            .tvFocusRing(shape)
            .clip(shape)
            .background(bg)
            .then(if (!shown && enabled) Modifier.border(1.dp, scheme.outlineVariant, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Switch) { if (!control.busy) control.toggle(!shown) }
            .semantics(mergeDescendants = true) { contentDescription = "$label, $state" },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (short == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!compact) {
                        Icon(Icons.Rounded.PowerSettingsNew, null, tint = fg, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text("${channel + 1}", style = MaterialTheme.typography.titleMedium, color = fg)
                }
            } else {
                // Adlı kanal: simge yerine ortalanmış ad (dar düğmede iki satır).
                Text(
                    short, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 15.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            val watts = device.channelPower[channel]
            if (watts != null && enabled && !compact) {
                Text(formatWatts(watts), style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.85f), maxLines = 1)
            }
        }
        if (control.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = fg)
    }
}

/** Bir kanalın anahtar durumu: istek sürerken hedef değer gösterilir ve anahtar kilitlenir. */
class SwitchControl(val shown: Boolean, val busy: Boolean, val toggle: (Boolean) -> Unit)

@Composable
fun rememberSwitchControl(device: DeviceSnapshot, channel: Int, on: Boolean): SwitchControl {
    val resources = LocalResources.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember(device.id, channel) { mutableStateOf<Boolean?>(null) }
    // Son komutun işi: yeni komut gelince eskisinin 15 sn'lik zamanlayıcısı yenisinin bekleme durumunu silmesin.
    var job by remember(device.id, channel) { mutableStateOf<Job?>(null) }
    // Gerçek durum beklenen değere ulaşınca bekleme durumunu temizle.
    LaunchedEffect(on) { if (pending == on) pending = null }
    val send: (Boolean) -> Unit = { target ->
        pending = target
        job?.cancel()
        job = scope.launch {
            Actions.setSwitch(context, device, channel, target).onFailure {
                pending = null
                Toast.makeText(context, resources.getString(R.string.control_failed, it.message ?: ""), Toast.LENGTH_LONG).show()
            }
            // Onay gelmezse 15 sn sonra bekleme durumunu bırak.
            delay(15_000)
            pending = null
        }
    }
    // Kritik cihaz (Kapatırken onay iste) elle kapatılmadan önce sorulur.
    var asking by remember(device.id, channel) { mutableStateOf(false) }
    if (asking) ConfirmOffDialog(device, channel, onDismiss = { asking = false }) { asking = false; send(false) }
    return SwitchControl(pending ?: on, pending != null) { target ->
        if (Store.get(context).needsConfirm(device.id, target)) asking = true else send(target)
    }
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

/** TV taşıma modunda kartın gidebileceği yönler; gidilemeyen yönün oku çizilmez. */
private data class MoveArrows(val left: Boolean, val right: Boolean, val up: Boolean, val down: Boolean)

/** Taşıma hedefleri: bölüm içindeki sıra numaraları (gidilemeyen yön null). */
private data class MoveTargets(val left: Int?, val right: Int?, val up: Int?, val down: Int?)

/**
 * Bölümdeki [i]. kart için yön tuşlarının hedefleri. Sağ/sol bir komşu; yukarı/aşağı ekrandaki bir üst/alt satırın
 * en yakın sütunundaki kart (büyük kartlar tam satır olduğundan sütun sayısıyla hesap yanılır). Komşu satır ekranda
 * değilse sütun sayısı kadar atlanır.
 */
private fun moveTargets(grid: LazyGridState, ids: List<String>, i: Int): MoveTargets {
    val info = grid.layoutInfo
    val pos = info.visibleItemsInfo.associateBy { it.key }
    fun vertical(down: Boolean): Int? {
        val me = pos[ids[i]] ?: return null
        val rows = ids.indices.mapNotNull { j -> pos[ids[j]]?.let { j to it } }
            .filter { (_, it) -> if (down) it.row > me.row else it.row < me.row }
        if (rows.isEmpty()) {
            val j = i + if (down) info.maxSpan else -info.maxSpan
            return j.takeIf { it in ids.indices && pos[ids[it]] == null }
        }
        val row = if (down) rows.minOf { it.second.row } else rows.maxOf { it.second.row }
        return rows.filter { it.second.row == row }.minBy { abs(it.second.column - me.column) }.first
    }
    return MoveTargets(
        left = (i - 1).takeIf { it >= 0 },
        right = (i + 1).takeIf { it <= ids.lastIndex },
        up = vertical(down = false),
        down = vertical(down = true),
    )
}

/** Taşınan kartın çerçevesi ve kenarlarındaki yön okları. */
@Composable
private fun BoxScope.MoveArrowsOverlay(arrows: MoveArrows, shape: RoundedCornerShape) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.matchParentSize().border(BorderStroke(3.dp, scheme.primary), shape))
    @Composable
    fun Arrow(icon: ImageVector, align: Alignment) {
        Box(
            Modifier.align(align).padding(4.dp).size(28.dp).clip(CircleShape).background(scheme.primary),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = scheme.onPrimary, modifier = Modifier.size(22.dp)) }
    }
    if (arrows.left) Arrow(Icons.Rounded.KeyboardArrowLeft, Alignment.CenterStart)
    if (arrows.right) Arrow(Icons.Rounded.KeyboardArrowRight, Alignment.CenterEnd)
    if (arrows.up) Arrow(Icons.Rounded.KeyboardArrowUp, Alignment.TopCenter)
    if (arrows.down) Arrow(Icons.Rounded.KeyboardArrowDown, Alignment.BottomCenter)
}

@Composable
private fun MenuEntry(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    androidx.compose.material3.DropdownMenuItem(
        text = { Text(stringResource(label)) }, leadingIcon = { Icon(icon, null) }, enabled = enabled,
        onClick = onClick, modifier = Modifier.tvFocusRing(),
    )
}

/** Bağlantı yokken kart içeriğine "son bilinen" bilgisini taşır. */
private val LocalStale = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Koruma kartındaki sayılardan seçilen süzgeç. */
enum class DeviceFilter(val label: Int) {
    ON(R.string.stat_on), OFFLINE(R.string.stat_offline), POWER(R.string.stat_power);

    fun matches(d: DeviceSnapshot): Boolean = when (this) {
        ON -> d.online && d.switches.values.any { it } && !DeviceGroup.isGroup(d.id)
        OFFLINE -> !d.online && !DeviceGroup.isGroup(d.id)
        POWER -> d.online && (d.power ?: 0.0) >= 1 && !DeviceGroup.isGroup(d.id)
    }
}

/** Alan kartlarının ızgara anahtarı öneki (cihaz kimlikleriyle karışmasın). */
private const val AREA_KEY = "area-"

/** Çok röleli cihazın hızlı paneli: her röle için büyük aç/kapa düğmesi (kapatırken onay kuralı geçerli) ve "Ayrıntılar". */
@Composable
private fun RelayPanel(device: DeviceSnapshot, onDetails: () -> Unit, onDismiss: () -> Unit) {
    AdaptiveSheet(device.name, onDismiss, footer = {
        TextButton(onClick = onDetails, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.relay_panel_details)) }
    }) {
        if (!device.online) {
            Text(stringResource(R.string.relay_panel_offline), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(bottom = 8.dp))
        }
        ChannelButtons(device)
    }
}
