package com.macerce.switchguard.ui

import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material.icons.rounded.VisibilityOff
import kotlinx.coroutines.Job
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Check
import com.macerce.switchguard.core.Cloud
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.graphics.lerp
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
import androidx.compose.ui.unit.em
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
import com.macerce.switchguard.ui.theme.upperUi
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.StatusColors
import com.macerce.switchguard.ui.theme.raisedOnTile
import com.macerce.switchguard.ui.theme.tileColor
import com.macerce.switchguard.ui.theme.AmbientBackdrop
import com.macerce.switchguard.ui.theme.FLOATING_DOCK_CLEARANCE
import com.macerce.switchguard.ui.theme.FuturisticStatPod
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.GlassIconButton
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.TabularStyle
import com.macerce.switchguard.ui.theme.TelemetryBeacon
import com.macerce.switchguard.ui.theme.nextGlass
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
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
    // Sürüklerken başka bölüme (alan, öncelikli, diğer) geçen kartlar: bırakınca o bölüme yerleşir.
    val dragPlaced = remember { mutableStateMapOf<String, String>() }
    val shownLayout = if (order.dragging) {
        dragPlaced.entries.fold(layout.copy(order = order.ids)) { l, (id, key) -> l.placeIn(id, key) }
    } else layout
    // Alan sayfası (Home Assistant'taki gibi): alan kartına dokununca yalnız o alanın cihazları gösterilir.
    var openAreaId by rememberSaveable { mutableStateOf(sheetArea) }
    val openArea = layout.categories.firstOrNull { it.id == openAreaId }
    // Alt sayfadaki alan silinirse ya da sayfa alandan çıkarsa sayfa kapanır.
    if (inSheet) LaunchedEffect(openArea == null) { if (openArea == null) onSheetClose() }
    val openAreaFn: (String) -> Unit = { if (!openAreaExternally(it)) openAreaId = it }
    val closeArea: () -> Unit = { if (inSheet) onSheetClose() else openAreaId = null }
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
    val accessList = remember(version) { store.accessDevices }
    var accessEdit by remember { mutableStateOf<com.macerce.switchguard.core.AccessDevice?>(null) }
    var accessNew by remember { mutableStateOf(false) }
    accessEdit?.let { a -> AccessEditDialog(a) { accessEdit = null } }
    if (accessNew) AccessEditDialog(null) { accessNew = false }
    openSiteId?.let { sid ->
        if (openArea == null && !editMode) {
            Box(modifier) { SiteScreen(sid, onBack = { openSiteId = null; siteFocus = null }, onOpenArea = { siteFocus = it; openAreaFn(it) }, onOpenDevice = onOpenDevice, initialFocus = siteFocus) }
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
        filter = null
        openAreaId = c.id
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
    BackHandler(enabled = !editMode && openArea != null) { closeArea() }
    // Süzgeç (Açık / Çevrimdışı) seçiliyken Geri önce onu kaldırır.
    BackHandler(enabled = !editMode && !inSheet && filter != null) { filter = null }
    var refreshing by remember { mutableStateOf(false) }
    // Bağlantı yokken bulut cihazlarının durumu son bilinen: kartlar soluk (yerel ağdakiler güncel kalır).
    val stale = loggedIn && (!monitoring || connection.state in setOf(ConnState.STOPPED, ConnState.NO_INTERNET, ConnState.AUTH_ERROR, ConnState.ERROR))
    var areaConfirm by remember { mutableStateOf<SwitchAsk?>(null) }
    val areaAll: (Boolean) -> Unit = { on ->
        val area = openArea
        if (area != null) scope.launch {
            Actions.setGroup(context, DeviceGroup.areaDeviceId(area.id), on).onFailure {
                Toast.makeText(context, resources.getString(R.string.control_failed, it.message ?: ""), Toast.LENGTH_LONG).show()
            }
        }
    }
    areaConfirm?.let { ask ->
        if (openArea != null) ConfirmSwitchDialog(DeviceSnapshot(DeviceGroup.areaDeviceId(openArea.id), openArea.name, true, mapOf(0 to true)), 0, ask,
            onDismiss = { areaConfirm = null }) { areaConfirm = null; areaAll(ask.on) }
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

    // Ekran arkasındaki telemetri parıltısı: alarm kızıl, bağlantı sorunu amber, canlı izleme marka camgöbeği.
    val next = LocalNextColors.current
    val plateProblem = loggedIn && monitoring && connection.state in setOf(ConnState.NO_INTERNET, ConnState.AUTH_ERROR, ConnState.ERROR)
    val plateLive = loggedIn && monitoring && connection.state != ConnState.STOPPED && !plateProblem
    val backdropAccent = when {
        alarm.isNotEmpty() -> next.glowAlarm
        plateProblem -> next.glowAmber
        plateLive -> MaterialTheme.colorScheme.primary
        else -> next.glowAzure
    }

    Box(modifier.fillMaxSize()) {
    val shownAccent by androidx.compose.animation.animateColorAsState(
        backdropAccent, androidx.compose.animation.core.tween(700), label = "devicesBackdrop",
    )
    if (!inSheet) AmbientBackdrop(accent = shownAccent)
    Column(Modifier.fillMaxSize()) {
        AppTopBar(
            // Ana ekranda alan seçimi çiplerle yapılır: başlık uygulamanın adı kalır. Alt sayfada (mekân planından açılan alan) alanın adı.
            title = if (editMode) stringResource(R.string.action_edit_layout) else if (inSheet) openArea?.name.orEmpty() else stringResource(R.string.app_name),
            small = inSheet && !editMode,
            insets = if (inSheet) androidx.compose.foundation.layout.WindowInsets(0) else androidx.compose.material3.TopAppBarDefaults.windowInsets,
            modifier = if (inSheet) Modifier.padding(top = 14.dp) else Modifier,
            actions = {
                if (inSheet) {
                    SheetCloseButton(onSheetClose, Modifier.padding(end = 6.dp))
                } else if (editMode) {
                    val doneFocus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { if (tv) runCatching { doneFocus.requestFocus() } }
                    ChoicePill(
                        text = stringResource(R.string.action_done),
                        selected = true,
                        onClick = { editMode = false },
                        icon = Icons.Rounded.Check,
                        modifier = Modifier.padding(end = 12.dp).focusRequester(doneFocus),
                    )
                } else {
                    // Buzlu cam simge düğmeleri (TV odak halkası GlassIconButton'ın içinde).
                    val homeCtx = LocalContext.current
                    val actionGap = Modifier.padding(horizontal = 3.dp)
                    if (remember { com.macerce.switchguard.core.HomeLauncher.isDefault(homeCtx) }) {
                        GlassIconButton(
                            onClick = { com.macerce.switchguard.core.HomeLauncher.returnToSystemHome(homeCtx) },
                            contentDescription = stringResource(R.string.board_system_home),
                            icon = Icons.Rounded.Apps,
                            modifier = actionGap,
                        )
                    }
                    if (devices.isNotEmpty()) {
                        val ctx = LocalContext.current
                        GlassIconButton(
                            onClick = { StandbyActivity.start(ctx) },
                            contentDescription = stringResource(R.string.board_menu),
                            icon = Icons.Rounded.Nightlight,
                            modifier = actionGap,
                        )
                    }
                    if (devices.isNotEmpty()) {
                        GlassIconButton(
                            onClick = onOpenChat,
                            contentDescription = stringResource(R.string.chat_voice),
                            icon = Icons.Rounded.Mic,
                            modifier = actionGap,
                        )
                    }
                    // Seyrek kullanılanlar ⋮ menüsünde: üst çubuk telefonda kalabalık olmasın.
                    Box(Modifier.padding(start = 3.dp, end = 10.dp)) {
                        GlassIconButton(
                            onClick = { menuOpen = true },
                            contentDescription = stringResource(R.string.action_more),
                            icon = Icons.Rounded.MoreVert,
                            active = menuOpen,
                        )
                        androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            MenuEntry(Icons.Rounded.Refresh, R.string.action_refresh, enabled = loggedIn) { menuOpen = false; doRefresh() }
                            if (devices.isNotEmpty()) MenuEntry(Icons.Rounded.Tune, R.string.action_edit_layout) {
                                menuOpen = false; openAreaId = null; filter = null; editMode = true
                            }
                            if (devices.any { it.hasEnergy }) MenuEntry(Icons.Rounded.Bolt, R.string.home_energy) { menuOpen = false; homeEnergy = true }
                            if (loggedIn) MenuEntry(Icons.Rounded.Add, R.string.area_new) { menuOpen = false; newArea = true }
                            if (loggedIn) MenuEntry(Icons.Rounded.Home, R.string.site_new) { menuOpen = false; newSite = true }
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
        // Telefonda sekme ekranı yüzen cam menünün altına akar: son kart/kısayol menünün üstünde kalsın.
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val gridBottom: Dp = when {
            !inSheet && !wide && !tv -> navBottom + FLOATING_DOCK_CLEARANCE
            inSheet -> navBottom + 24.dp
            else -> 24.dp
        }
        val list: @Composable () -> Unit = {
            // Cihazlar sade liste satırları; bilgi kartları ve bölüm başlıkları tam satır.
            val full: (LazyGridItemSpanScope.() -> GridItemSpan) = { GridItemSpan(maxLineSpan) }
            val reorder = rememberReorderableLazyGridState(gridState) { from, to ->
                // Kanal kartlarının anahtarı "kimlik#chN": sıra cihaz kimliğiyle tutulur.
                val a = (from.key as? String)?.substringBefore("#ch") ?: return@rememberReorderableLazyGridState
                val toKey = to.key as? String ?: return@rememberReorderableLazyGridState
                val fromSection = currentSectionOf[a] ?: return@rememberReorderableLazyGridState
                // Boş bölümün yer tutucusu ("e-" + bölüm): kart o bölüme geçer.
                if (toKey.startsWith(EMPTY_SECTION_KEY)) {
                    dragPlaced[a] = toKey.removePrefix(EMPTY_SECTION_KEY)
                    return@rememberReorderableLazyGridState
                }
                val b = toKey.substringBefore("#ch")
                val toSection = currentSectionOf[b] ?: return@rememberReorderableLazyGridState
                // Başka bölüme sürüklenen kart o bölüme geçer (bırakınca alanı/önceliği kaydedilir).
                if (toSection != fromSection) dragPlaced[a] = toSection
                if (a != b) order.move(a, b)
            }
            LazyVerticalGrid(
                state = gridState,
                // Cihazlar liste satırı: telefonda tek sütun, geniş ekranda yan yana satırlar.
                columns = GridCells.Adaptive(minSize = if (wide) 340.dp else 280.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = gridBottom),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = full) {
                    androidx.compose.animation.AnimatedVisibility(alarm.isNotEmpty(), enter = expandVertically(), exit = shrinkVertically()) {
                        AlarmBanner(alarm) { Actions.dismissAlarm(context) }
                    }
                }
                // Üstte tek durum plakası: izleme, ev gücü, sayılar. Alan seçiliyken de kalır; alt sayfada (mekân planından) yok.
                if (!editMode && !inSheet) {
                    item(key = "plate", span = full) {
                        if (loggedIn) {
                            StatusPlate(connection.state, connection.detail, connection.lastSync, monitoring, devices, onEnergy = { homeEnergy = true })
                        } else {
                            LoginPromptCard(sessionLost = remember(version) { store.sessionLost })
                        }
                    }
                    // Sorun önce: çevrimdışı cihaz varsa plakanın hemen altında tek şerit.
                    if (loggedIn && devices.any { !it.online && !DeviceGroup.isGroup(it.id) }) item(key = "offline", span = full) {
                        OfflineStrip(devices) { openAreaId = null; filter = DeviceFilter.OFFLINE }
                    }
                }
                // Girişten önce yalnızca ikiz uyarısı: aynı eWeLink hesabıyla ikinci kopyada giriş, diğerinin oturumunu kapatır.
                val shownReadiness = if (loggedIn) readiness else readiness.filter { it in Readiness.SHOWN_WHEN_STOPPED }
                if (shownReadiness.isNotEmpty() && !editMode) {
                    item(span = full) { ReadinessCard(shownReadiness) }
                }
                // Evde değilken yerel ağ cihazlarının neden çevrimdışı göründüğü (yalnız gerçekten gerekiyorsa; boş öğe aralık bırakmasın).
                val locals = devices.filter { store.reachOf(it) == com.macerce.switchguard.core.Reach.LOCAL }
                if (!editMode && openArea == null && locals.isNotEmpty() && locals.none { it.online }) item(key = "local-away", span = full) { LocalAwayNote(devices) }
                if (loggedIn && devices.isEmpty()) {
                    item(span = full) { EmptyDevices(showTuyaHint = store.hasTuya) }
                }
                if (editMode) {
                    item(key = "edit-hint", span = full) {
                        LayoutEditHint(onCategories = { showCategories = true }, onAddGroup = { editingGroup = NEW_AUTOMATION })
                    }
                }
                // Alanlar ve süzgeçler tek satırlık çipler: dokununca liste o alana ya da duruma daralır, yeniden dokununca Tümü.
                if (!editMode && !inSheet && loggedIn && devices.isNotEmpty()) item(key = "chips", span = full) {
                    val home = shown.filterNot { it.id in layout.hidden }
                    FilterBar(
                        total = home.size,
                        areas = layout.categories.filter { it.id !in layout.hidden }.map { a -> a to shown.count { layout.categoryOf[it.id] == a.id } },
                        onCount = home.count { DeviceFilter.ON.matches(it) },
                        offlineCount = home.count { DeviceFilter.OFFLINE.matches(it) },
                        selectedArea = openArea?.id,
                        filter = filter,
                        onAll = { openAreaId = null; filter = null },
                        onArea = { id -> filter = null; openAreaId = if (openAreaId == id) null else id },
                        onFilter = { f -> openAreaId = null; filter = if (filter == f) null else f },
                        onNewArea = { newArea = true },
                    )
                }
                if (!editMode && openArea != null) {
                    item(key = "area-hero", span = full) {
                        AreaHeader(
                            openArea, areaSummaries[openArea.id] ?: AreaSummary.of(emptyList()),
                            onAll = { on ->
                                val ask = switchAsk(context, DeviceGroup.areaDeviceId(openArea.id), 0, on)
                                if (ask != null) areaConfirm = ask else areaAll(on)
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
                    if (sections.first().devices.isEmpty()) {
                        item(key = "area-empty", span = full) {
                            Text(stringResource(R.string.category_no_devices), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
                        }
                    }
                }
                // Düzenlemede alanlar satır satır: sıra, simge, ana ekranda gizle, yeniden adlandır, sil.
                if (editMode && !inSheet && layout.categories.isNotEmpty()) {
                    item(key = "areas-title", span = full) {
                        com.macerce.switchguard.ui.theme.NextSectionOverline(
                            stringResource(R.string.areas_title),
                            modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp),
                        )
                    }
                    itemsIndexed(layout.categories, key = { _, area -> AREA_KEY + area.id }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { i, area ->
                        AreaEditRow(area, areaSummaries[area.id] ?: AreaSummary.of(emptyList()), hidden = area.id in layout.hidden) {
                            AreaEditBar(area, layout, canBack = i > 0, canForward = i < layout.categories.lastIndex, onChange = saveLayout)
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
                        // Sürükleme hedefi: kart boş bölümün üstüne gelince o bölüme geçer.
                        item(key = EMPTY_SECTION_KEY + section.key, span = full) {
                            ReorderableItem(reorder, key = EMPTY_SECTION_KEY + section.key) {
                                Text(
                                    stringResource(R.string.category_no_devices),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                    if (!collapsed) {
                        // "Kanalları ayrı kart olarak göster": her kanal kendi kartı (düzenlemede cihaz tek kart kalır).
                        val expanded = if (editMode) section.devices else section.devices.flatMap { d ->
                            if (d.id in layout.split && d.isMultiChannel) d.switches.keys.sorted().map { ch ->
                                d.channelView(ch, d.channelNames[ch] ?: "${d.name} · " + resources.getString(R.string.channel_n, ch + 1))
                            } else listOf(d)
                        }
                        val packed = expanded
                        itemsIndexed(
                            packed,
                            key = { _, d -> d.viewChannel?.let { "${d.id}#ch$it" } ?: d.id },
                            // Düzenlemede her kart tam satır: düzen araçları sığsın.
                            span = { _, _ -> if (editMode) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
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
                                    monitored = device.id in monitoredIds,
                                    priority = device.id in layout.priority,
                                    // Uzun basıp bırakınca (sürüklemeden) dokunuş detayı açmasın. Grubun detayı düzenleyicisidir.
                                    onClick = {
                                        if (!editMode && !order.dragging && movingId == null) {
                                            if (DeviceGroup.isGroup(device.id)) editingGroup = device.id.removePrefix(DeviceGroup.PREFIX)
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
                                                        dragPlaced.clear()
                                                        order.begin(sortedIds)
                                                    },
                                                    onDragStopped = {
                                                        // Yeni sıra ve bölüm değişikliği bırakınca bir kez kaydedilir; kart yerinden
                                                        // oynamadıysa eskisi gibi uzun basma düzenleme modunu açar.
                                                        val ids = order.end()
                                                        val placed = dragPlaced.toMap()
                                                        dragPlaced.clear()
                                                        if (ids != null || placed.isNotEmpty()) {
                                                            val base = store.deviceLayout.let { l -> if (ids != null) l.copy(order = ids) else l }
                                                            saveLayout(placed.entries.fold(base) { l, (id, key) -> l.placeIn(id, key) })
                                                        } else if (!editMode) {
                                                            // Kart yerinden oynamadı: sessizce düzenleme moduna geçmek yerine nasıl taşınacağı söylenir.
                                                            Toast.makeText(
                                                                context,
                                                                resources.getString(R.string.layout_drag_hint, resources.getString(R.string.action_edit_layout)),
                                                                Toast.LENGTH_LONG,
                                                            ).show()
                                                        }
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
                        Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.CenterStart) {
                            GlassChip(stringResource(R.string.hidden_items, hiddenCount), Icons.Rounded.VisibilityOff) { editMode = true }
                        }
                    }
                }
                // Mekânlar ve kapılar cihazların önüne geçmez: listenin sonunda tek satır (yalnız varsa).
                if (!editMode && openArea == null && filter == null && !inSheet) {
                    val showSites = loggedIn && devices.isNotEmpty() && sites.isNotEmpty()
                    if (showSites) item(key = "shortcuts", span = full) {
                        ShortcutRow(sites, onSite = { openSiteId = it })
                    }
                    if (accessList.isNotEmpty()) item(key = "access", span = full) {
                        AccessStrip(accessList, devices) { accessEdit = it }
                    }
                }
            }
        }
        // TV'de çekip yenileme yok (dokunmatik hareket); göstergesi de çizilmesin.
        if (tv) Box(Modifier.fillMaxSize()) { list() }
        else PullToRefreshBox(isRefreshing = refreshing, onRefresh = doRefresh, modifier = Modifier.fillMaxSize()) { list() }
    }
    }
}

@Composable
private fun AlarmBanner(lines: List<String>, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    // İpeksi gül-kızıl çapraz geçiş: koyuda kadife gül-alacakaranlık, açıkta pastel gül sisi; yazı yüksek kontrastlı.
    val silk = if (dark) {
        Brush.linearGradient(listOf(Color(0xFF3A2230), Color(0xFF2E1E2A), Color(0xFF221D2B)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFFCE6EA), Color(0xFFFBEEF1), Color(0xFFF7F1F7)))
    }
    val fg = scheme.onErrorContainer
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(26.dp),
        brush = silk,
    ) {
        Column(Modifier.padding(start = 20.dp, end = 18.dp, top = 18.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TelemetryBeacon(color = next.glowAlarm, active = true, size = 14.dp)
                Spacer(Modifier.width(12.dp))
                Icon(Icons.Rounded.Alarm, null, tint = fg, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    pluralStringResource(R.plurals.alarm_banner_title, lines.size, lines.size),
                    style = MaterialTheme.typography.titleLarge.merge(TabularStyle),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            HairlineDivider(fg.copy(alpha = 0.14f))
            Spacer(Modifier.height(10.dp))
            lines.reversed().take(6).forEach {
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(next.glowAlarm.copy(alpha = 0.85f)))
                    Spacer(Modifier.width(10.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium.merge(TabularStyle), color = fg)
                }
            }
            if (lines.size > 6) {
                Text(
                    stringResource(R.string.alarm_banner_more, lines.size - 6),
                    style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = 0.8f),
                    modifier = Modifier.padding(start = 15.dp, top = 2.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            val shape = CircleShape
            Row(
                Modifier
                    .fillMaxWidth()
                    .tvFocusRing(shape)
                    .height(54.dp)
                    .clip(shape)
                    .background(Brush.horizontalGradient(listOf(Brand.alarm, Color(0xFFC94A5E))), shape)
                    .border(0.85.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.Transparent)), shape)
                    .clickable(role = Role.Button, onClick = onDismiss),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.AlarmOff, null, tint = Brand.onAlarm)
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.action_dismiss_alarm),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Brand.onAlarm,
                )
            }
        }
    }
}

/**
 * Durum plakası: izlemenin durumu ve son güncelleme tek satırda, altında ev gücü büyük sayı, sağda sayılar.
 * Süzme alttaki çiplerde; güce dokununca Ev enerjisi açılır. Sorun varken plaka hata tonunda.
 */
@Composable
private fun StatusPlate(
    state: ConnState, detail: String, lastSync: Long, monitoring: Boolean, devices: List<DeviceSnapshot>, onEnergy: () -> Unit,
) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    // "2 dk önce" metni kendiliğinden güncellensin.
    val now by produceState(System.currentTimeMillis()) {
        while (true) { delay(30_000); value = System.currentTimeMillis() }
    }
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val shown = if (monitoring) state else ConnState.STOPPED
    val problem = shown in setOf(ConnState.NO_INTERNET, ConnState.AUTH_ERROR, ConnState.ERROR)
    val live = shown != ConnState.STOPPED && !problem
    val polling = shown == ConnState.POLLING || shown == ConnState.CONNECTING
    // Kadife çok duraklı ipek geçiş: canlıyken koyuda alacakaranlık-deniz köpüğü sisi, açıkta nane-bulut ipeği;
    // sorun varken pastel gül, bağlanırken bal sisi. Renkler durum değişince yumuşakça akar; yazılar onSurface.
    val content = scheme.onSurface
    val muted = scheme.onSurfaceVariant
    val accentTarget = when {
        problem -> next.glowAlarm
        polling -> next.glowAmber
        live -> scheme.primary
        else -> scheme.outline
    }
    val silkStops: List<Color> = when {
        problem -> if (dark) listOf(Color(0xFF34222B), Color(0xFF2A1F2A), Color(0xFF221E2C))
        else listOf(Color(0xFFFCEDEF), Color(0xFFFBF3F5), Color(0xFFF6F2F9))
        polling -> if (dark) listOf(Color(0xFF2E2A21), Color(0xFF25252E), Color(0xFF1E2333))
        else listOf(Color(0xFFFDF4E5), Color(0xFFF9F7F2), Color(0xFFF1F5FA))
        live -> if (dark) listOf(Color(0xFF1B3036), Color(0xFF1A2733), Color(0xFF1F2339))
        else listOf(Color(0xFFE5F6F0), Color(0xFFF0F8FA), Color(0xFFEEF1FB))
        else -> if (dark) listOf(Color(0xFF1F2633), Color(0xFF1B2230), Color(0xFF1C2132))
        else listOf(Color(0xFFFFFFFF), Color(0xFFF6F8FB), Color(0xFFF1F4F9))
    }
    val silkSpec = tween<Color>(durationMillis = 380, easing = FastOutSlowInEasing)
    val s0 by animateColorAsState(silkStops[0], silkSpec, label = "plateSilk0")
    val s1 by animateColorAsState(silkStops[1], silkSpec, label = "plateSilk1")
    val s2 by animateColorAsState(silkStops[2], silkSpec, label = "plateSilk2")
    val accent by animateColorAsState(accentTarget, silkSpec, label = "plateAccent")
    val silk = Brush.linearGradient(colorStops = arrayOf(0f to s0, 0.55f to s1, 1f to s2))

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        brush = silk,
    ) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TelemetryBeacon(color = accent, active = live || problem, size = 14.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).padding(vertical = 2.dp)) {
                // Net durum hapı: "CANLI İZLEME" / "BAĞLANTI YOK" — yarı saydam yumuşak dolgu, fısıltı kenar.
                // Açık temada yazı koyu tonda: pastel zeminde WCAG-AA okunurluk korunur.
                val pillTextTarget = when {
                    problem -> if (dark) scheme.onSurface else scheme.onErrorContainer
                    live && !dark -> Brand.deep
                    live -> scheme.onSurface
                    else -> muted
                }
                val pillText by animateColorAsState(pillTextTarget, silkSpec, label = "platePillText")
                Text(
                    stringResource(connTitle(shown)).upperUi(),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.06.em),
                    fontWeight = FontWeight.Bold,
                    color = pillText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = if (dark) 0.15f else 0.12f), accent.copy(alpha = if (dark) 0.07f else 0.05f)),
                            ),
                            CircleShape,
                        )
                        .border(0.85.dp, accent.copy(alpha = if (dark) 0.22f else 0.18f), CircleShape)
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                )
                Spacer(Modifier.height(5.dp))
                val sub = when {
                    !monitoring -> stringResource(R.string.monitoring_off_hint)
                    detail.isNotEmpty() -> detail
                    lastSync > 0 -> stringResource(
                        R.string.last_update,
                        // "now" 30 sn'de bir tazelenir; arada gelen senkron onu geçerse "… sonra" yazmasın.
                        DateUtils.getRelativeTimeSpanString(lastSync, maxOf(now, lastSync), DateUtils.SECOND_IN_MILLIS).toString(),
                    )
                    else -> stringResource(R.string.guard_ready)
                }
                Text(sub, style = MaterialTheme.typography.bodySmall.merge(TabularStyle), color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // İzleme açıkken etiketli "Durdur" (en az 48 dp); sonucu açıklayan pencereyi açar, doğrudan durdurmaz.
            if (monitoring) {
                var askStop by remember { mutableStateOf(false) }
                val stopShape = CircleShape
                Row(
                    Modifier
                        .tvFocusRing(stopShape)
                        .heightIn(min = 48.dp)
                        .padding(vertical = 4.dp)
                        .nextGlass(shape = stopShape, fill = next.glassElevated)
                        .clickable(role = Role.Button) { askStop = true }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Stop, null, tint = muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_stop_short), style = MaterialTheme.typography.labelLarge, color = content)
                }
                if (askStop) StopMonitoringDialog(onDismiss = { askStop = false })
            }
        }
        if (devices.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            HairlineDivider(next.subtleDivider)
            Spacer(Modifier.height(12.dp))
            val real = devices.filterNot { DeviceGroup.isGroup(it.id) }
            val on = real.count { DeviceFilter.ON.matches(it) }
            val offline = real.count { DeviceFilter.OFFLINE.matches(it) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (devices.any { it.hasEnergy }) {
                    // Ev toplamı: ana sayaç varsa sayaç, yoksa ölçen cihazlar (Ev enerjisi ile aynı hesap).
                    val power = com.macerce.switchguard.core.HomeEnergy.livePower(devices) ?: 0.0
                    val fromMeter = com.macerce.switchguard.core.HomeEnergy.meterIds(devices).isNotEmpty()
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        Modifier.weight(1f).tvFocusRing(shape).clip(shape).clickable(role = Role.Button, onClick = onEnergy)
                            .padding(start = 2.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Bolt, null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(if (fromMeter) R.string.stat_power_meter else R.string.stat_power).upperUi(),
                                style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            formatWatts(power),
                            style = MaterialTheme.typography.headlineMedium.merge(TabularStyle),
                            fontWeight = FontWeight.Bold,
                            color = content,
                            maxLines = 1,
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                FuturisticStatPod(real.size.toString(), stringResource(R.string.stat_devices), Modifier.padding(start = 12.dp), valueColor = content, alignEnd = true)
                FuturisticStatPod(
                    on.toString(), stringResource(R.string.stat_on), Modifier.padding(start = 14.dp),
                    valueColor = if (on > 0) scheme.primary else content, alignEnd = true,
                )
                FuturisticStatPod(
                    offline.toString(), stringResource(R.string.stat_offline), Modifier.padding(start = 14.dp),
                    valueColor = if (offline > 0) (if (dark) scheme.error else StatusColors.offline) else content, alignEnd = true,
                )
            }
        }
        if (!monitoring) {
            Spacer(Modifier.height(14.dp))
            PillButton(
                text = stringResource(R.string.action_start_monitoring),
                onClick = { Actions.startMonitoring(context) },
                icon = Icons.Rounded.PlayArrow,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    }
}

/** Kenarlara doğru sönen 1dp cam ayraç. */
@Composable
private fun HairlineDivider(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Brush.horizontalGradient(listOf(Color.Transparent, color, color, Color.Transparent))),
    )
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
 * Çevrimdışı cihaz şeridi (plakanın altında): tek cihazsa adı ve ne zamandır bağlı olmadığı ("Son bağlantı 09.32 ·
 * 9 dk önce"), birden fazlaysa sayısı. Dokununca liste çevrimdışılara daralır.
 */
@Composable
private fun OfflineStrip(devices: List<DeviceSnapshot>, onClick: () -> Unit) {
    val context = LocalContext.current
    val dark = LocalDarkTheme.current
    val offline = devices.filter { !it.online && !DeviceGroup.isGroup(it.id) }
    if (offline.isEmpty()) return
    val now by produceState(System.currentTimeMillis()) {
        while (true) { delay(30_000); value = System.currentTimeMillis() }
    }
    val since = remember(offline.map { it.id }) { com.macerce.switchguard.data.RuntimeState.get(context).offlineSince }
    val next = LocalNextColors.current
    val fg = Brand.onWarnContainer(dark)
    val shape = RoundedCornerShape(24.dp)
    // Yumuşak bal-kayısı yatay ipek kapsül: keskin ray ya da neon kenar yok, yalnız fısıltı kenar.
    val honeySilk = if (dark) {
        Brush.horizontalGradient(listOf(Color(0xFF3A2E1F), Color(0xFF342620), Color(0xFF282028)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFFFEF0DA), Color(0xFFFDEDE3), Color(0xFFFCF6F0)))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .tvFocusRing(shape)
            .nextGlass(shape = shape, brush = honeySilk)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(next.glowAmber.copy(alpha = if (dark) 0.24f else 0.22f), next.glowAmber.copy(alpha = if (dark) 0.10f else 0.08f)),
                    ),
                    CircleShape,
                )
                .border(0.85.dp, next.glowAmber.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.CloudOff, null, tint = fg, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            val title = if (offline.size == 1) stringResource(R.string.offline_notice_one, offline[0].name)
            else stringResource(R.string.offline_notice_many, offline.size)
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = fg, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val at = offline.mapNotNull { since[it.id] }.minOrNull()
            if (at != null) {
                val clock = android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(at))
                val ago = DateUtils.getRelativeTimeSpanString(at, maxOf(now, at), DateUtils.MINUTE_IN_MILLIS).toString()
                Text(
                    stringResource(R.string.offline_notice_since, clock, ago),
                    style = MaterialTheme.typography.bodySmall.merge(TabularStyle),
                    color = fg.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            "${offline.size}",
            style = MaterialTheme.typography.titleMedium.merge(TabularStyle),
            fontWeight = FontWeight.Bold,
            color = Brand.onAlarm,
            modifier = Modifier
                .widthIn(min = 30.dp)
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(Brand.alarm, Color(0xFFD46A5A))), CircleShape)
                .padding(horizontal = 9.dp, vertical = 2.dp),
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LoginPromptCard(sessionLost: Boolean) {
    val context = LocalContext.current
    val dark = LocalDarkTheme.current
    // İpeksi çapraz geçiş: oturum düştüyse pastel gül sisi, değilse nane-gökyüzü bulutu.
    val silk = when {
        sessionLost && dark -> Brush.linearGradient(listOf(Color(0xFF33222B), Color(0xFF281F2A), Color(0xFF1F1E2B)))
        sessionLost -> Brush.linearGradient(listOf(Color(0xFFFCEDEF), Color(0xFFFBF3F5), Color(0xFFF7F3F9)))
        dark -> Brush.linearGradient(listOf(Color(0xFF1B3036), Color(0xFF1A2733), Color(0xFF1E2438)))
        else -> Brush.linearGradient(listOf(Color(0xFFE6F6F1), Color(0xFFF1F8FA), Color(0xFFEFF2FB)))
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        brush = silk,
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HueIcon(Icons.Rounded.Key, if (sessionLost) Hue.RED else Hue.TEAL, size = 44.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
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
            Spacer(Modifier.height(16.dp))
            PillButton(
                text = stringResource(if (sessionLost) R.string.action_relogin else R.string.action_login),
                onClick = { LoginActivity.start(context) },
                icon = Icons.Rounded.Key,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EmptyDevices(showTuyaHint: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    // Dingin bulut ipeği: deniz köpüğünden lavanta sisine çok hafif dikey geçiş.
    val silk = if (dark) {
        Brush.verticalGradient(listOf(Color(0xFF1C2B34), Color(0xFF1A2230), Color(0xFF1D2034)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFEEF8F5), Color(0xFFF7FAFC), Color(0xFFF3F2FB)))
    }
    GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(26.dp), brush = silk) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            HaloIcon(Icons.Rounded.CloudOff, size = 84.dp, color = scheme.primary, tint = scheme.onPrimary)
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.no_devices),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            if (showTuyaHint) {
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.tuya_shared_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Cihaz satırı: simge, ad, durum ve tek kanallıysa sağda aç/kapa düğmesi. Çok kanallı cihazda her kanal kendi
 * satırında (numara, ad, durum ve güç, düğme). Çevrimdışı cihaz kırmızımsı zeminle öne çıkar.
 *
 * Dokunmatikte satırın tamamı detayı açar (uzun basış düzenleme). Kumandada satır bir odak grubudur:
 * zemin detayı açar, düğmeler ayrı ayrı seçilir; içlerinden biri seçiliyken satırın çerçevesi yanar.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeviceTile(
    device: DeviceSnapshot,
    monitored: Boolean,
    priority: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    editBar: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    /** Grup satırı: (açık, toplam) üye sayısı; normal cihazda null. */
    groupCounts: Pair<Int, Int>? = null,
    /** Bağlantı yok: durum son bilinen (soluk satır, "son bilinen"). */
    stale: Boolean = false,
    moveArrows: MoveArrows? = null,
    /** Kendiliğinden açılacak/kapanacaksa geri sayım. */
    pending: com.macerce.switchguard.core.PendingChanges.Change? = null,
) {
    val tv = LocalIsTv.current
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val shape = RoundedCornerShape(18.dp)
    // Çevrimdışı cihaz (grup değilse) kırmızımsı zeminle öne çıkar.
    val warn = !device.online && groupCounts == null
    val controls = editBar == null
    val kind = remember(device.name, device.isMultiChannel, device.hasEnergy, device.cloud, device.sensorOnly, SensorKind.DOOR in device.sensors) {
        DeviceKinds.of(device)
    }
    val anyOn = device.online && device.switches.values.any { it }
    // Keskin yan ray yerine kart boyunca soldan sağa sönen ipeksi pastel yıkama: açıkken türünün rengi,
    // çevrimdışıyken yumuşak mercan-gül; kapalıyken yıkama yok. Durum değişince renk ve yoğunluk yumuşakça akar.
    val washSpec = tween<Color>(durationMillis = 380, easing = FastOutSlowInEasing)
    val washColor by animateColorAsState(
        targetValue = if (warn) SoftCoralRose else kind.onColor(),
        animationSpec = washSpec,
        label = "tileWashColor",
    )
    val washStrength by animateFloatAsState(
        targetValue = if (warn || anyOn) 1f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "tileWashStrength",
    )
    val tileFill by animateColorAsState(
        targetValue = if (warn) Brand.warnTile(dark).copy(alpha = if (dark) 0.92f else 0.96f) else next.glassFill,
        animationSpec = washSpec,
        label = "tileFill",
    )

    Column(
        modifier
            .fillMaxWidth()
            .then(if (tv && controls) Modifier.tvFocusRing(shape).focusGroup() else Modifier)
            .nextGlass(
                shape = shape,
                fill = tileFill,
                // Açık kartlarda kenar vurgusu yok; yalnız çevrimdışında fısıltı gül kenar.
                accentBorder = if (warn) SoftCoralRose else null,
            )
            .drawBehind {
                if (washStrength > 0.005f) {
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(
                                washColor.copy(alpha = (if (dark) 0.14f else 0.09f) * washStrength),
                                washColor.copy(alpha = (if (dark) 0.04f else 0.02f) * washStrength),
                                Color.Transparent,
                            ),
                        ),
                    )
                }
            },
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
                    DeviceRowContent(device, monitored, priority, controls, groupCounts)
                }
            }
            if (moveArrows != null) MoveArrowsOverlay(moveArrows, shape)
        }
        if (pending != null && controls) PendingBadge(device, pending, Modifier.padding(start = 68.dp, end = 12.dp, bottom = 10.dp))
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
    val dark = LocalDarkTheme.current
    val color = if (change.on) (if (dark) MaterialTheme.colorScheme.primary else Brand.deep) else if (dark) Brand.amber else Color(0xFF9A5E1F)
    val shape = CircleShape
    Row(
        modifier
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(color.copy(alpha = if (dark) 0.14f else 0.10f), color.copy(alpha = 0.04f))), shape)
            .border(0.85.dp, Brush.verticalGradient(listOf(color.copy(alpha = 0.22f), color.copy(alpha = 0.06f))), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TelemetryBeacon(color = color, active = true, size = 8.dp)
        Spacer(Modifier.width(6.dp))
        Icon(Icons.Rounded.Timer, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium.merge(TabularStyle), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Kutucuğun simgesi: cihaz türüne göre; açıkken beyaz halka, kapalıyken sade, çevrimdışıyken bulut. */
@Composable
fun DeviceGlyph(device: DeviceSnapshot, active: Boolean, size: Int = 42) {
    val scheme = MaterialTheme.colorScheme
    val kind = remember(device.name, device.isMultiChannel, device.hasEnergy, device.cloud, device.sensorOnly, SensorKind.DOOR in device.sensors) { DeviceKinds.of(device) }
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val anyOn = device.switches.values.any { it }
    val raised = raisedOnTile()
    // Dağınık pastel küre: çekirdekten kenara doğru yumuşayan radyal geçiş; simge her durumda net kontrastlı.
    val (orb, tint) = when {
        !device.online -> {
            val rose = SoftCoralRose.copy(alpha = if (dark) 0.18f else 0.12f).compositeOver(raised)
            listOf(rose, SoftCoralRose.copy(alpha = if (dark) 0.10f else 0.06f).compositeOver(raised)) to Brand.alarm
        }
        active -> listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.14f)) to Color.White
        // Açık: türünün renginde ipeksi pastel küre (bekleme panosundaki gibi); çok kanallıda kanal düğmeleri gösterir.
        anyOn && !device.isMultiChannel -> {
            val c = kind.onColor()
            listOf(lerp(c, Color.White, 0.34f), c) to Color(0xFF2A2622)
        }
        anyOn -> listOf(lerp(scheme.primaryContainer, Color.White, if (dark) 0.06f else 0.40f), scheme.primaryContainer) to scheme.onPrimaryContainer
        else -> listOf(lerp(raised, Color.White, if (dark) 0.04f else 0.45f), raised) to scheme.onSurfaceVariant
    }
    val glow: Color? = when {
        !device.online -> null
        active -> Color.White
        anyOn && !device.isMultiChannel -> kind.onColor()
        anyOn -> scheme.primary
        else -> null
    }
    val edge = when {
        !device.online -> Brush.verticalGradient(listOf(SoftCoralRose.copy(alpha = 0.30f), SoftCoralRose.copy(alpha = 0.08f)))
        glow != null -> Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.30f else 0.50f), glow.copy(alpha = 0.10f)))
        else -> Brush.verticalGradient(listOf(next.glassBorderTop, next.glassBorderBottom))
    }
    val d = size.dp
    Box(
        Modifier
            .size(d)
            .drawBehind {
                if (glow != null) {
                    val r = this.size.minDimension * 0.86f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to glow.copy(alpha = if (dark) 0.30f else 0.18f),
                                0.55f to glow.copy(alpha = if (dark) 0.11f else 0.06f),
                                1.0f to Color.Transparent,
                            ),
                            center = center, radius = r,
                        ),
                        radius = r, center = center,
                    )
                }
            }
            .clip(CircleShape)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        orb,
                        center = Offset(this.size.width * 0.36f, this.size.height * 0.32f),
                        radius = this.size.minDimension * 0.78f,
                    ),
                )
            }
            .border(0.85.dp, edge, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(kind.icon(), contentDescription = null, tint = tint, modifier = Modifier.size(d * 0.54f))
    }
}

/**
 * Sensör değerlerinin kısa özeti: "23,5 °C · 55 %", "Kapı açık". Pil ve ışık yalnızca başka değer yoksa gösterilir.
 */
@Composable
fun sensorSummary(device: DeviceSnapshot): String {
    if (device.sensors.isEmpty()) return ""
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
        val scheme = MaterialTheme.colorScheme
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
            if (stale && device.online) append(" · ").append(lastKnown)
        }
        // Güç yalnız gerçekten çekiyorsa: kapalı prizde "Kapalı · 0 W" kalabalık.
        val watts = device.power?.takeIf { device.online && device.hasEnergy && it >= 1 && !(device.sensorOnly && sensorText.isEmpty()) }
        // Röleli sensörlü cihaz (TH16, THR320): "Açık" + "23,5 °C" telemetri hapı.
        val sensorPill = sensorText.takeIf { device.online && !device.sensorOnly && it.isNotEmpty() }
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium.merge(TabularStyle),
            color = when {
                !device.online -> Brand.alarm
                !active && onCount > 0 && !device.sensorOnly && !device.isHub -> scheme.onSurface
                else -> muted
            },
            fontWeight = if (!device.online) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (watts != null) {
            Spacer(Modifier.width(6.dp))
            TelemetryPill(formatWatts(watts), if (active) Brand.onActive else scheme.primary)
        }
        if (sensorPill != null) {
            Spacer(Modifier.width(6.dp))
            TelemetryPill(sensorPill, if (active) Brand.onActive else scheme.secondary)
        }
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
private fun TileName(device: DeviceSnapshot, priority: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            device.name,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (priority) {
            Icon(
                Icons.Rounded.Star,
                contentDescription = stringResource(R.string.section_priority),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp).size(16.dp),
            )
        }
    }
}

@Composable
private fun DeviceRowContent(device: DeviceSnapshot, monitored: Boolean, priority: Boolean, controls: Boolean, groupCounts: Pair<Int, Int>?) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 11.dp, bottom = 11.dp)) {
        Row(Modifier.heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            DeviceGlyph(device, active = false, size = 40)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                TileName(device, priority)
                TileStatus(device, active = false, monitored = monitored, groupCounts = groupCounts)
            }
            if (controls && !device.isMultiChannel && device.switches.size == 1) {
                Spacer(Modifier.width(10.dp))
                val (channel, on) = device.switches.entries.first()
                val control = rememberSwitchControl(device, channel, on)
                PowerButton(control.shown, control.busy, device.online, control.toggle, size = 44.dp)
            }
        }
        // Çok kanallı cihaz: her kanal kendi satırında, detaya girmeden açılıp kapanır.
        if (controls && device.isMultiChannel) {
            device.switches.toSortedMap().forEach { (channel, on) -> ChannelLine(device, channel, on) }
        }
    }
}

/** Çok kanallı cihazda bir kanal: sabit numara rozeti, (varsa) adı, durumu ve gücü, aç/kapa düğmesi. */
@Composable
private fun ChannelLine(device: DeviceSnapshot, channel: Int, on: Boolean) {
    val control = rememberSwitchControl(device, channel, on)
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val shown = control.shown && device.online
    Spacer(Modifier.height(8.dp))
    HairlineDivider(next.subtleDivider, Modifier.padding(start = 52.dp))
    Row(Modifier.padding(top = 8.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(52.dp))
        // Kanal rozeti: açıkken yarı saydam pastel marka çipi, kapalıyken nötr cam; geçiş yumuşak.
        val badgeShape = RoundedCornerShape(10.dp)
        val badgeSpec = tween<Color>(durationMillis = 300, easing = FastOutSlowInEasing)
        val badgeFill by animateColorAsState(
            if (shown) scheme.primary.copy(alpha = if (dark) 0.16f else 0.11f) else raisedOnTile().copy(alpha = 0.70f),
            badgeSpec, label = "channelBadgeFill",
        )
        val badgeEdge by animateColorAsState(
            if (shown) scheme.primary.copy(alpha = if (dark) 0.22f else 0.18f) else next.glassBorderBottom,
            badgeSpec, label = "channelBadgeEdge",
        )
        val badgeText by animateColorAsState(
            if (shown) (if (dark) scheme.onSurface else Brand.deep) else scheme.onSurfaceVariant,
            badgeSpec, label = "channelBadgeText",
        )
        Box(
            Modifier
                .widthIn(min = 28.dp)
                .clip(badgeShape)
                .background(badgeFill, badgeShape)
                .border(0.85.dp, badgeEdge, badgeShape)
                .padding(horizontal = 7.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "${channel + 1}",
                style = MaterialTheme.typography.labelLarge.merge(TabularStyle),
                fontWeight = FontWeight.Bold,
                color = badgeText,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            device.channelNames[channel].orEmpty(), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (device.online) {
            val watts = device.channelPower[channel]?.takeIf { it >= 1 }
            if (watts != null) {
                Text(
                    formatWatts(watts),
                    style = MaterialTheme.typography.labelLarge.merge(TabularStyle),
                    fontWeight = FontWeight.Bold,
                    color = if (shown) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            } else {
                Text(
                    stringResource(if (shown) R.string.state_on_title else R.string.state_off_title),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (shown) scheme.primary else scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
        }
        PowerButton(control.shown, control.busy, device.online, control.toggle, size = 40.dp, label = channelName(device, channel))
    }
}

/** Kart durum satırındaki tabular telemetri hapı (watt, sıcaklık). */
@Composable
private fun TelemetryPill(text: String, color: Color) {
    val shape = RoundedCornerShape(10.dp)
    Text(
        text,
        style = MaterialTheme.typography.labelMedium.merge(TabularStyle),
        fontWeight = FontWeight.Bold,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .widthIn(max = 132.dp)
            .clip(shape)
            .background(color.copy(alpha = 0.10f), shape)
            .border(0.85.dp, color.copy(alpha = 0.16f), shape)
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** Bir kanalın anahtar durumu: istek sürerken hedef değer gösterilir ve anahtar kilitlenir. */
class SwitchControl(
    val shown: Boolean, val busy: Boolean,
    /** Onayı başka yerde alınmış aç/kapa (TV'nin kendi onay paneli): bir daha sormaz. */
    val confirmed: (Boolean) -> Unit,
    val toggle: (Boolean) -> Unit,
)

/** Elle aç/kapa öncesi sorulacak soru: istenen durum ve cihazda süren döngü/kuralların adları. */
data class SwitchAsk(val on: Boolean, val running: List<String>)

/** Sorulması gerekiyorsa soru, yoksa null: "kapatırken onay iste" ya da cihazda süren döngü/kural. */
fun switchAsk(context: android.content.Context, deviceId: String, channel: Int, on: Boolean): SwitchAsk? {
    val running = com.macerce.switchguard.data.BusyState.ask(context, deviceId, channel, on)
    return if (running.isNotEmpty() || Store.get(context).needsConfirm(deviceId, on)) SwitchAsk(on, running) else null
}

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
            // Onay gelmezse 15 sn sonra bekleme durumunu bırak. Grupta korunan üye eski durumda kalabilir: uzun beklenmez.
            delay(if (DeviceGroup.isGroup(device.id)) 2_000 else 15_000)
            pending = null
        }
    }
    // Kritik cihaz (Kapatırken onay iste) ya da süren döngü/kural: elle değiştirilmeden önce sorulur.
    var asking by remember(device.id, channel) { mutableStateOf<SwitchAsk?>(null) }
    asking?.let { ask -> ConfirmSwitchDialog(device, channel, ask, onDismiss = { asking = null }) { asking = null; send(ask.on) } }
    return SwitchControl(pending ?: on, pending != null, confirmed = send) { wanted ->
        val target = com.macerce.switchguard.data.BusyState.target(context, device.id, wanted)
        val ask = switchAsk(context, device.id, channel, target)
        if (ask != null) asking = ask else send(target)
    }
}

/** "X kapatılsın mı?" / "X açılsın mı?" penceresi; süren döngü/kural varsa adı da yazılır (cihaz, grup ya da alan). */
@Composable
fun ConfirmSwitchDialog(device: DeviceSnapshot, channel: Int, ask: SwitchAsk, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val name = if (device.isMultiChannel) "${device.name} · ${channel + 1}" else device.name
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.PowerSettingsNew, null) },
        title = { Text(stringResource(if (ask.on) R.string.board_confirm_on else R.string.board_confirm_off, name)) },
        text = if (ask.running.isEmpty()) null else {
            { Text(stringResource(R.string.busy_dialog, ask.running.joinToString(", "))) }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.tvFocusRing()) {
                Text(
                    stringResource(if (ask.on) R.string.board_turn_on else R.string.board_turn_off),
                    color = if (ask.on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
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

/** Çevrimdışı kart yıkaması ve küresi için yumuşak mercan-gül. */
private val SoftCoralRose = Color(0xFFE7848C)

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

/** Boş bölümün yer tutucusunun anahtar öneki (sürükleme hedefi). */
private const val EMPTY_SECTION_KEY = "empty-section:"

/**
 * Cihazlar ekranındaki tek satırlık süzgeç çipleri: Tümü, alanlar (ana ekranda gizli olanlar hariç), Açık ve
 * (varsa) Çevrimdışı; en sonda yeni alan. Seçili çipe yeniden dokunmak Tümü'ne döner.
 */
@Composable
private fun FilterBar(
    total: Int,
    areas: List<Pair<Category, Int>>,
    onCount: Int,
    offlineCount: Int,
    selectedArea: String?,
    filter: DeviceFilter?,
    onAll: () -> Unit,
    onArea: (String) -> Unit,
    onFilter: (DeviceFilter) -> Unit,
    onNewArea: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val offlineAccent = if (dark) scheme.error else StatusColors.offline
    // Çipler ekran kenarına kadar kayar: ızgaranın yan boşluğu dışarı taşınır, ilk çip hizada kalır.
    LazyRow(
        Modifier.fillMaxWidth().layout { measurable, constraints ->
            val extra = 16.dp.roundToPx() * 2
            val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + extra, minWidth = constraints.minWidth + extra))
            layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
        },
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "all") {
            FilterPill(stringResource(R.string.filter_all), total, selected = selectedArea == null && filter == null, onClick = onAll)
        }
        items(areas, key = { "a-" + it.first.id }) { (area, count) ->
            FilterPill(area.name, count, selected = selectedArea == area.id, onClick = { onArea(area.id) }, icon = area.iconKind.vector())
        }
        item(key = "on") {
            FilterPill(
                stringResource(R.string.stat_on), onCount, selected = filter == DeviceFilter.ON,
                onClick = { onFilter(DeviceFilter.ON) }, icon = Icons.Rounded.PowerSettingsNew,
            )
        }
        if (offlineCount > 0) item(key = "off") {
            FilterPill(
                stringResource(R.string.stat_offline), offlineCount, selected = filter == DeviceFilter.OFFLINE,
                onClick = { onFilter(DeviceFilter.OFFLINE) }, accent = offlineAccent, icon = Icons.Rounded.CloudOff, alert = true,
            )
        }
        item(key = "new") {
            GlassChip(stringResource(R.string.area_new), Icons.Rounded.Add, onClick = onNewArea)
        }
    }
}

/**
 * Süzgeç hapı: seçiliyken vurgu renginde ışıklı cam dolgu ve kenar, yanında tabular sayaç rozeti.
 * [alert] seçili değilken bile yazıyı vurgu renginde tutar (Çevrimdışı).
 */
@Composable
private fun FilterPill(
    text: String,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
    alert: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val shape = CircleShape
    // Yastık gibi yumuşak pastel hap: seçilince dolgu, fısıltı kenar ve yazı rengi 300 ms'de akarak değişir.
    val spec = tween<Color>(durationMillis = 300, easing = FastOutSlowInEasing)
    val fillTop by animateColorAsState(
        if (selected) accent.copy(alpha = if (dark) 0.20f else 0.14f) else next.glassElevated,
        spec, label = "filterFillTop",
    )
    val fillBottom by animateColorAsState(
        if (selected) accent.copy(alpha = if (dark) 0.10f else 0.07f) else next.glassFill,
        spec, label = "filterFillBottom",
    )
    val borderTop by animateColorAsState(
        when {
            selected -> accent.copy(alpha = if (dark) 0.30f else 0.24f)
            alert -> accent.copy(alpha = 0.22f)
            else -> next.glassBorderTop
        },
        spec, label = "filterBorderTop",
    )
    val borderBottom by animateColorAsState(
        when {
            selected -> accent.copy(alpha = if (dark) 0.10f else 0.08f)
            alert -> accent.copy(alpha = 0.06f)
            else -> next.glassBorderBottom
        },
        spec, label = "filterBorderBottom",
    )
    val fg by animateColorAsState(
        when {
            selected && dark -> scheme.onSurface
            selected || alert -> accent
            else -> scheme.onSurfaceVariant
        },
        spec, label = "filterFg",
    )
    val iconTint by animateColorAsState(
        if (selected || alert) accent else scheme.onSurfaceVariant,
        spec, label = "filterIcon",
    )
    Row(
        Modifier
            .tvFocusRing(shape)
            .heightIn(min = 38.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(fillTop, fillBottom)), shape)
            .border(0.85.dp, Brush.verticalGradient(listOf(borderTop, borderBottom)), shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(start = if (icon != null) 10.dp else 14.dp, end = if (count != null) 6.dp else 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 168.dp),
        )
        if (count != null) {
            Spacer(Modifier.width(7.dp))
            Text(
                "$count",
                style = MaterialTheme.typography.labelMedium.merge(TabularStyle),
                fontWeight = FontWeight.Bold,
                color = if (selected) (if (dark) scheme.onSurface else accent) else if (alert) accent else scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier
                    .widthIn(min = 22.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) accent.copy(alpha = if (dark) 0.22f else 0.13f) else scheme.onSurfaceVariant.copy(alpha = if (dark) 0.11f else 0.07f),
                        CircleShape,
                    )
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            )
        }
    }
}

/** İpeksi cam eylem hapı (yeni alan, gizlenenler, mekân kısayolu): çok hafif deniz köpüğü yıkamalı. */
@Composable
private fun GlassChip(text: String, icon: ImageVector?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val next = LocalNextColors.current
    val dark = LocalDarkTheme.current
    val shape = CircleShape
    Row(
        modifier
            .tvFocusRing(shape)
            .heightIn(min = 38.dp)
            .nextGlass(
                shape = shape,
                brush = Brush.horizontalGradient(
                    listOf(scheme.primary.copy(alpha = if (dark) 0.10f else 0.06f).compositeOver(next.glassElevated), next.glassElevated),
                ),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = scheme.primary, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Listenin sonundaki kısayollar: her mekân (planı açar). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortcutRow(sites: List<com.macerce.switchguard.core.Site>, onSite: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        com.macerce.switchguard.ui.theme.NextSectionOverline(
            stringResource(R.string.site_title),
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            accent = LocalNextColors.current.glowAzure,
        )
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (s in sites) {
                GlassChip(s.name, s.kind.icon()) { onSite(s.id) }
            }
        }
    }
}
