package com.macerce.switchguard.desktop.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import com.macerce.switchguard.data.ConnState
import androidx.compose.runtime.mutableStateMapOf
import com.macerce.switchguard.ui.AlarmBanner
import com.macerce.switchguard.ui.DeviceFilter
import com.macerce.switchguard.ui.DeviceTile
import com.macerce.switchguard.ui.EmptyDevices
import com.macerce.switchguard.ui.FilterBar
import com.macerce.switchguard.ui.GlassChip
import com.macerce.switchguard.ui.OfflineStrip
import com.macerce.switchguard.ui.ShortcutRow
import com.macerce.switchguard.ui.StatusPlate
import com.macerce.switchguard.core.AreaSummary
import com.macerce.switchguard.core.Category
import com.macerce.switchguard.core.DeviceSnapshot
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.desktop.ui.automations.GroupEditor
import com.macerce.switchguard.desktop.ui.automations.NEW_GROUP
import com.macerce.switchguard.core.DeviceLayout
import com.macerce.switchguard.core.DeviceSection
import com.macerce.switchguard.data.LiveState
import com.macerce.switchguard.desktop.AppGraph
import com.macerce.switchguard.desktop.i18n.Strings
import com.macerce.switchguard.desktop.ui.devices.BlindCard
import com.macerce.switchguard.desktop.ui.devices.CategoriesDialog
import com.macerce.switchguard.desktop.ui.devices.DeviceUi
import com.macerce.switchguard.desktop.ui.devices.HintIconButton
import com.macerce.switchguard.desktop.ui.devices.LayoutEditBar
import com.macerce.switchguard.desktop.ui.devices.LayoutEditHint
import com.macerce.switchguard.desktop.ui.devices.LayoutSectionHeader
import com.macerce.switchguard.desktop.ui.devices.LocalDeviceUi
import com.macerce.switchguard.desktop.ui.devices.NoAccountCard
import com.macerce.switchguard.desktop.ui.devices.SessionLostCard
import com.macerce.switchguard.desktop.ui.devices.sectionTitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

/**
 * Cihazlar sekmesi (telefondaki DevicesScreen.kt, 2.12): üstte koruma kartı (ya da hesap yoksa Ayarlar'a / demoya
 * yönlendiren kart), oturum ve kör kalma uyarıları, altında kutucuk ızgarası. Izgara pencere genişledikçe sütun ekler;
 * küçük kutucuk bir hücre, büyük kutucuk (çok kanallıların varsayılanı) tam satırdır. Öncelikliler ve kategoriler
 * başlıklı bölümlerdir (`DeviceLayout.sections`). Kutucuğa tıklamak cihaz sayfasını açar (`AppState.openDevice`).
 *
 * Düzenleme modu (başlıktaki sürgü simgesi; telefondaki gibi): her kart tam satır ve altında araçlar (öncelik, sıra
 * okları, boyut, kategori). Masaüstüne özgü: bir kartı basılı tutup sürüklemek ya da düzenlemede tutamaktan sürüklemek sırayı değiştirir
 * ([DragOrder]; yalnızca aynı bölüm içinde, bırakınca bir kez kaydedilir). Düzen arayüze aittir (motor okumaz): doğrudan
 * `Store.deviceLayout`'a yazılır; anahtar ve izleme komutları motora gider.
 */
@Composable
fun DevicesScreen(
    graph: AppGraph,
    strings: Strings,
    modifier: Modifier = Modifier,
    /** Kaydırma yeri sekmenin dışında tutulur (AppNav): cihaz sayfasından dönünce liste aynı yerde kalır. */
    gridState: LazyGridState = rememberLazyGridState(),
) {
    val store = graph.store
    val engine = graph.engine
    val version by store.version.collectAsState()
    val connection by LiveState.connection.collectAsState()
    val alarm by graph.appState.alarmLines.collectAsState()
    val warning by graph.appState.warning.collectAsState()
    val blind by graph.appState.blind.collectAsState()

    val devices = remember(version) { store.snapshots }
    val monitoring = remember(version) { store.monitoringEnabled }
    val hasAccount = remember(version) { store.hasAnyAccount }
    val sessionLost = remember(version) { store.sessionLost && !store.isLoggedIn }
    val monitoredIds = remember(version) { store.monitoredIds() }
    val layout = remember(version) { store.deviceLayout }
    val saveLayout: (DeviceLayout) -> Unit = { store.deviceLayout = it }
    // Gruplar ızgarada cihaz gibi durur (sıralanır, kategoriye girer); düğmeleri bütün üyeleri açıp kapatır.
    val groups = remember(version) { store.groups }
    // Alanların sanal grupları kart olarak gösterilmez: alan kartları ve alan sayfası onların yerini tutar.
    val shown = remember(version) { store.snapshotsWithGroups.filterNot { DeviceGroup.isArea(it.id) } }
    // Kendiliğinden açılacak/kapanacak cihazlar (bekleyen kural adımı, döngü): kartta geri sayım. 5 sn'de bir yenilenir.
    var pendingTick by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) { while (true) { delay(5_000); pendingTick++ } }
    val pending = remember(version, pendingTick) {
        runCatching {
            com.macerce.switchguard.core.PendingChanges.computeChannels(
                store.engineAutomations(devices), graph.runtime.automationState, graph.runtime.scriptRuns, store.cycles, store.cycleRuns, store.groups,
                devices.associateBy { it.id }, System.currentTimeMillis(),
            )
        }.getOrDefault(emptyMap())
    }
    // Ayrı kanal kartı yalnız kendi kanalının süresini gösterir; cihaz kartı kanallarından en yakınını.
    fun pendingFor(d: DeviceSnapshot): com.macerce.switchguard.core.PendingChanges.Change? =
        if (d.viewChannel != null) pending["${d.id}/${d.viewChannel}"]?.change
        else pending.values.filter { it.deviceId == d.id }.minByOrNull { it.change.at }?.change
    // Alan sayfası (Home Assistant'taki gibi): alan kartına tıklayınca yalnız o alanın cihazları gösterilir.
    var openAreaId by remember { mutableStateOf<String?>(null) }
    val openArea = layout.categories.firstOrNull { it.id == openAreaId }
    val areaSummaries = remember(version) { layout.categories.associate { it.id to AreaSummary.of(it.id, layout, devices) } }
    var newArea by remember { mutableStateOf(false) }
    var areaMembers by remember { mutableStateOf(false) }
    var areaRename by remember { mutableStateOf(false) }
    var areaExclude by remember { mutableStateOf(false) }
    var areaConfirm by remember { mutableStateOf<com.macerce.switchguard.ui.SwitchAsk?>(null) }
    // Plakadaki/çiplerdeki sayıya tıklayınca liste süzülür (açık / çevrimdışı); yeniden tıklayınca kalkar (telefon 2.82).
    var filter by remember { mutableStateOf<DeviceFilter?>(null) }
    var lanAdd by remember { mutableStateOf(false) }
    // Telefon 2.62–2.66: Home Assistant paneli, mekânlar (kat planı), kilit/garaj/panjur.
    var haPanel by remember { mutableStateOf(false) }
    if (haPanel) com.macerce.switchguard.ui.HaPanelDialog { haPanel = false }
    var openSiteId by remember { mutableStateOf<String?>(null) }
    var siteFocus by remember { mutableStateOf<String?>(null) }
    val pendingSite by com.macerce.switchguard.ui.PendingSiteNav.target.collectAsState()
    LaunchedEffect(pendingSite) {
        pendingSite?.let { (sid, area) -> openAreaId = null; openSiteId = sid; siteFocus = area; com.macerce.switchguard.ui.PendingSiteNav.target.value = null }
    }
    var newSite by remember { mutableStateOf(false) }
    if (newSite) com.macerce.switchguard.ui.NewSiteDialog(onDismiss = { newSite = false }) { openSiteId = it }
    val sites = remember(version) { store.sites }
    val accessList = remember(version) { store.accessDevices }
    var accessEdit by remember { mutableStateOf<com.macerce.switchguard.core.AccessDevice?>(null) }
    var accessNew by remember { mutableStateOf(false) }
    accessEdit?.let { a -> com.macerce.switchguard.ui.AccessEditDialog(a) { accessEdit = null } }
    if (accessNew) com.macerce.switchguard.ui.AccessEditDialog(null) { accessNew = false }
    var homeEnergy by remember { mutableStateOf(false) }
    val groupCounts = remember(version) {
        val byId = devices.associateBy { it.id }
        groups.associate { it.deviceId to it.counts(byId) }
    }
    // Telefondaki grup widget'ı gibi: güç ölçen çevrimiçi üyelerin anlık toplamı.
    val groupWatts = remember(version) {
        val byId = devices.associateBy { it.id }
        groups.associate { it.deviceId to it.watts(byId) }
    }
    var editingGroup by remember { mutableStateOf<String?>(null) }
    var editMode by remember { mutableStateOf(false) }
    var showCategories by remember { mutableStateOf(false) }
    if (showCategories) CategoriesDialog(layout, saveLayout) { showCategories = false }
    if (newArea) com.macerce.switchguard.ui.NameDialog(strings["area_new"], "", onDismiss = { newArea = false }) { name ->
        val c = Category(java.util.UUID.randomUUID().toString(), name)
        saveLayout(store.deviceLayout.addCategory(c))
        openAreaId = c.id
    }
    if (lanAdd) com.macerce.switchguard.ui.LanAddDialog { lanAdd = false }
    if (homeEnergy) com.macerce.switchguard.ui.HomeEnergyDialog(devices, onOpenDevice = { homeEnergy = false; graph.appState.openDevice.value = it }) { homeEnergy = false }
    if (openArea != null && areaExclude) com.macerce.switchguard.ui.AreaExcludeDialog(openArea, layout, devices, saveLayout) { areaExclude = false }
    if (openArea != null && areaMembers) com.macerce.switchguard.ui.AreaMembersDialog(openArea, layout, devices, saveLayout) { areaMembers = false }
    if (openArea != null && areaRename) com.macerce.switchguard.ui.NameDialog(strings["action_rename"], openArea.name, onDismiss = { areaRename = false }) {
        saveLayout(store.deviceLayout.renameCategory(openArea.id, it))
    }
    val areaAll: (Boolean) -> Unit = { on -> openArea?.let { engine.control(DeviceGroup.areaDeviceId(it.id), 0, on) } }
    areaConfirm?.let { ask ->
        if (openArea != null) com.macerce.switchguard.ui.ConfirmSwitchDialog(
            DeviceSnapshot(DeviceGroup.areaDeviceId(openArea.id), openArea.name, true, mapOf(0 to true)), 0, ask,
            onDismiss = { areaConfirm = null },
        ) { areaConfirm = null; areaAll(ask.on) }
    }
    // Bağlantı yokken bulut cihazlarının durumu son bilinen: kartlar soluk (yerel ağdakiler güncel kalır).
    val stale = hasAccount && (!monitoring || connection.state in setOf(ConnState.STOPPED, ConnState.NO_INTERNET, ConnState.AUTH_ERROR, ConnState.ERROR))

    // Sürükle-bırak: sürüklerken bölümler bellekteki sıradan kurulur, bırakınca sıra bir kez yazılır.
    val sortedIds = remember(version) { layout.sorted(shown).map { it.id } }
    val order = remember { DragOrder() }
    LaunchedEffect(sortedIds) { order.show(sortedIds) }
    // Sürüklerken başka bölüme (alan, öncelikli, diğer) geçen kartlar: bırakınca o bölüme yerleşir (telefon 2.84).
    val dragPlaced = remember { mutableStateMapOf<String, String>() }
    val shownLayout = if (order.dragging) {
        dragPlaced.entries.fold(layout.copy(order = order.ids)) { l, (id, key) -> l.placeIn(id, key) }
    } else layout
    val sections = remember(shownLayout, shown, openArea, filter, editMode) {
        // Ana ekranda gizlenen cihazlar yalnız düzenlemede (soluk) görünür; alan sayfasında hep görünür.
        val home = if (editMode) shown else shown.filterNot { it.id in shownLayout.hidden }
        val f = filter
        if (f != null && openArea == null) listOf(DeviceSection(DeviceSection.Kind.ALL, null, shownLayout.sorted(home).filter { f.matches(it) }))
        else if (openArea == null) shownLayout.sections(home)
        else listOf(DeviceSection(DeviceSection.Kind.ALL, null, shownLayout.sorted(shown).filter { shownLayout.categoryOf[it.id] == openArea.id }))
    }
    val sectionOf = remember(sections) { sections.flatMap { s -> s.devices.map { it.id to s.key } }.toMap() }
    val currentSectionOf by rememberUpdatedState(sectionOf)

    editingGroup?.let { id ->
        GroupEditor(
            initial = groups.firstOrNull { it.id == id },
            devices = remember(version) { layout.sections(devices).flatMap { it.devices } },
            strings = strings,
            modifier = modifier,
            onSave = { engine.saveGroup(it); editingGroup = null },
            onDelete = { engine.deleteGroup(id); editingGroup = null },
            onBack = { editingGroup = null },
        )
        return
    }

    openSiteId?.let { sid ->
        if (openArea == null && !editMode) {
            Box(modifier) {
                com.macerce.switchguard.ui.SiteScreen(
                    sid, onBack = { openSiteId = null; siteFocus = null }, onOpenArea = { siteFocus = it; openAreaId = it },
                    onOpenDevice = { graph.appState.openDevice.value = it }, initialFocus = siteFocus,
                )
            }
            return
        }
    }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deviceUi = remember(engine) {
        DeviceUi(
            send = { id, channel, on, onResult -> engine.control(id, channel, on, onResult) },
            message = { text -> scope.launch { snackbar.showSnackbar(text) } },
        )
    }
    var refreshing by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalDeviceUi provides deviceUi) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.readableWidth(1200.dp).fillMaxSize()) {
                PageHeader(
                    if (editMode) str("action_edit_layout") else openArea?.name ?: str("tab_devices"),
                    actions = {
                        if (openArea != null && !editMode) {
                            HintIconButton(Icons.AutoMirrored.Rounded.ArrowBack, str("action_back"), { openAreaId = null }, Modifier.testTag("area-back"))
                        }
                        if (editMode) {
                            TextButton(onClick = { editMode = false }, modifier = Modifier.testTag("edit-done")) { Text(str("action_done")) }
                        } else {
                            // Ekleme işleri, ev enerjisi ve HA paneli tek menüde (telefondaki "⋮" gibi): başlık sığsın.
                            if (openArea == null) Box {
                                var more by remember { mutableStateOf(false) }
                                HintIconButton(Icons.Rounded.MoreVert, str("action_more"), { more = true }, Modifier.testTag("devices-more"))
                                androidx.compose.material3.DropdownMenu(more, onDismissRequest = { more = false }) {
                                    @Composable
                                    fun entry(icon: androidx.compose.ui.graphics.vector.ImageVector, key: String, tag: String, go: () -> Unit) =
                                        androidx.compose.material3.DropdownMenuItem(
                                            text = { Text(str(key)) }, leadingIcon = { Icon(icon, null) },
                                            onClick = { more = false; go() }, modifier = Modifier.testTag(tag),
                                        )
                                    entry(Icons.Rounded.Router, "lan_add", "lan-add") { lanAdd = true }
                                    if (devices.isNotEmpty()) {
                                        entry(Icons.Rounded.Bolt, "home_energy", "home-energy") { homeEnergy = true }
                                        entry(Icons.Rounded.Add, "area_new", "new-area") { newArea = true }
                                    }
                                    if (hasAccount) entry(Icons.Rounded.Home, "site_new", "site-new") { newSite = true }
                                    if (hasAccount) entry(Icons.Rounded.Lock, "acc_add", "access-add") { accessNew = true }
                                    if (store.haServer != null) entry(Icons.Rounded.Dashboard, "ha_panel", "ha-panel") { haPanel = true }
                                }
                            }
                            if (devices.isNotEmpty()) {
                                HintIconButton(Icons.Rounded.Tune, str("action_edit_layout"), { openAreaId = null; filter = null; editMode = true }, Modifier.testTag("edit-layout"))
                                HintIconButton(
                                    Icons.Rounded.Nightlight, str("board_menu"),
                                    { graph.appState.openStandby() }, Modifier.testTag("open-standby"),
                                )
                            }
                            // Telefondaki çekip yenileme: izleme açıksa motor hemen senkronlar.
                            HintIconButton(
                                Icons.Rounded.Refresh,
                                str("action_refresh"),
                                onClick = {
                                    engine.syncNow()
                                    scope.launch {
                                        refreshing = true
                                        delay(1200)
                                        refreshing = false
                                    }
                                },
                                enabled = monitoring && hasAccount && !refreshing,
                                content = if (refreshing) ({ CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) }) else null,
                            )
                        }
                    },
                )
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val reorder = rememberReorderableLazyGridState(gridState) { from, to ->
                        // Kanal kartlarının anahtarı "kimlik#chN": sıra cihaz kimliğiyle tutulur.
                        val a = (from.key as? String)?.substringBefore("#ch") ?: return@rememberReorderableLazyGridState
                        val toKey = to.key as? String ?: return@rememberReorderableLazyGridState
                        val fromSection = currentSectionOf[a] ?: return@rememberReorderableLazyGridState
                        // Boş bölümün yer tutucusu: kart o bölüme geçer.
                        if (toKey.startsWith(EMPTY_SECTION_KEY)) {
                            dragPlaced[a] = toKey.removePrefix(EMPTY_SECTION_KEY)
                            return@rememberReorderableLazyGridState
                        }
                        val b = toKey.substringBefore("#ch")
                        val toSection = currentSectionOf[b] ?: return@rememberReorderableLazyGridState
                        if (toSection != fromSection) dragPlaced[a] = toSection
                        if (a != b) order.move(a, b)
                    }
                    // Yeni sıra ve bölüm değişikliği bırakınca bir kez kaydedilir.
                    val dragStart: (androidx.compose.ui.geometry.Offset) -> Unit = { dragPlaced.clear(); order.begin(sortedIds) }
                    val dragStop: () -> Unit = {
                        val ids = order.end()
                        val placed = dragPlaced.toMap()
                        dragPlaced.clear()
                        if (ids != null || placed.isNotEmpty()) {
                            val base = store.deviceLayout.let { l -> if (ids != null) l.copy(order = ids) else l }
                            saveLayout(placed.entries.fold(base) { l, (id, key) -> l.placeIn(id, key) })
                        }
                    }
                    val full: (LazyGridItemSpanScope.() -> GridItemSpan) = { GridItemSpan(maxLineSpan) }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Adaptive(minSize = 340.dp),
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize().testTag("devices-grid"),
                    ) {
                        if (alarm.isNotEmpty()) {
                            item(key = "alarm", span = full) { AlarmBanner(alarm) { graph.dismissAlarm() } }
                        }
                        if (!editMode) {
                            item(key = "guard", span = full) {
                                if (hasAccount) {
                                    StatusPlate(
                                        connection.state, connection.detail, connection.lastSync, monitoring, devices,
                                        onEnergy = { homeEnergy = true }, onStart = { engine.start() }, onStop = { engine.stop() },
                                    )
                                } else {
                                    NoAccountCard(
                                        onAccounts = { graph.appState.openSettings("ACCOUNTS") },
                                        // Motor üzerinden (anlık görüntülerle yarışmasın).
                                        onDemo = { engine.setDemo(true, strings.demoNames()) },
                                    )
                                }
                            }
                            // Sorun önce: çevrimdışı cihaz varsa plakanın hemen altında tek şerit.
                            if (hasAccount && devices.any { !it.online && !DeviceGroup.isGroup(it.id) }) item(key = "offline", span = full) {
                                OfflineStrip(devices) { openAreaId = null; filter = DeviceFilter.OFFLINE }
                            }
                            val sessionText = warning ?: if (sessionLost) strings["session_lost_body"] else null
                            if (sessionText != null) {
                                item(key = "session", span = full) {
                                    SessionLostCard(sessionText) { graph.appState.openSettings("ACCOUNTS") }
                                }
                            }
                            blind?.let { text -> item(key = "blind", span = full) { BlindCard(text) } }
                        }
                        // Evde değilken yerel ağ cihazlarının neden çevrimdışı göründüğü (yalnız gerçekten gerekiyorsa).
                        val locals = devices.filter { store.reachOf(it) == com.macerce.switchguard.core.Reach.LOCAL }
                        if (!editMode && openArea == null && locals.isNotEmpty() && locals.none { it.online }) {
                            item(key = "local-away", span = full) { com.macerce.switchguard.ui.LocalAwayNote(devices) }
                        }
                        if (hasAccount && devices.isEmpty()) {
                            item(key = "empty", span = full) { EmptyDevices(showTuyaHint = store.hasTuya) }
                        }
                        if (editMode) {
                            item(key = "edit-hint", span = full) {
                                LayoutEditHint(onCategories = { showCategories = true }, onAddGroup = { editingGroup = NEW_GROUP })
                            }
                        }
                        // Alanlar ve süzgeçler tek satırlık çipler: tıklayınca liste o alana ya da duruma daralır, yeniden tıklayınca Tümü.
                        if (!editMode && hasAccount && devices.isNotEmpty()) item(key = "chips", span = full) {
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
                                com.macerce.switchguard.ui.AreaHeader(
                                    openArea, areaSummaries[openArea.id] ?: AreaSummary.of(emptyList()),
                                    onAll = { on ->
                                        val ask = com.macerce.switchguard.ui.switchAsk(com.macerce.switchguard.ui.DesktopContext, DeviceGroup.areaDeviceId(openArea.id), 0, on)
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
                                com.macerce.switchguard.ui.AccessStrip(areaAccess, devices) { accessEdit = it }
                            }
                            if (sections.first().devices.isEmpty()) {
                                item(key = "area-empty", span = full) {
                                    Text(str("category_no_devices"), style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
                                }
                            }
                        }
                        // Düzenlemede alanlar satır satır: sıra, simge, ana ekranda gizle, yeniden adlandır, sil.
                        if (editMode && layout.categories.isNotEmpty()) {
                            item(key = "areas-title", span = full) {
                                NextSectionOverline(str("areas_title"), modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp))
                            }
                            itemsIndexed(layout.categories, key = { _, area -> "area-" + area.id }, span = { _, _ -> GridItemSpan(maxLineSpan) }) { i, area ->
                                com.macerce.switchguard.ui.AreaEditRow(area, areaSummaries[area.id] ?: AreaSummary.of(emptyList()), hidden = area.id in layout.hidden) {
                                    com.macerce.switchguard.ui.AreaEditBar(area, layout, canBack = i > 0, canForward = i < layout.categories.lastIndex, onChange = saveLayout)
                                }
                            }
                        }
                        for (section in sections) {
                            // Düzenleme dışında boş kategori başlığı gösterilmez.
                            if (section.devices.isEmpty() && !editMode) continue
                            val headed = section.kind != DeviceSection.Kind.ALL && openArea == null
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
                                            str("category_no_devices"),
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
                                        d.channelView(ch, d.channelNames[ch] ?: "${d.name} · " + strings.format("channel_n", ch + 1))
                                    } else listOf(d)
                                }
                                itemsIndexed(
                                    expanded,
                                    key = { _, d -> d.viewChannel?.let { "${d.id}#ch$it" } ?: d.id },
                                    // Düzenlemede her kart tam satır: düzen araçları sığsın.
                                    span = { _, _ -> if (editMode) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                                ) { i, device ->
                                    ReorderableItem(reorder, key = device.viewChannel?.let { "${device.id}#ch$it" } ?: device.id) { isDragging ->
                                        // Kalkan kart: hafif büyür ve gölgelenir; yalnızca çizim katmanı değişir.
                                        val lift by animateFloatAsState(if (isDragging) 1f else 0f)
                                        val drag = Modifier.draggableHandle(
                                            onDragStarted = dragStart,
                                            onDragStopped = dragStop,
                                        )
                                        DeviceTile(
                                            device,
                                            monitored = device.id in monitoredIds,
                                            priority = device.id in layout.priority,
                                            // Grubun sayfası düzenleyicisidir.
                                            onClick = {
                                                if (!editMode && !order.dragging) {
                                                    if (DeviceGroup.isGroup(device.id)) editingGroup = device.id.removePrefix(DeviceGroup.PREFIX)
                                                    else graph.appState.openDevice.value = device.id
                                                }
                                            },
                                            groupCounts = groupCounts[device.id],
                                            groupWatts = groupWatts[device.id],
                                            pending = pendingFor(device),
                                            stale = stale && device.cloud != com.macerce.switchguard.core.Cloud.LAN && !DeviceGroup.isGroup(device.id),
                                            editBar = if (editMode) {
                                                {
                                                    LayoutEditBar(
                                                        device, layout, shown,
                                                        canUp = i > 0, canDown = i < section.devices.lastIndex,
                                                        dragHandle = drag, onChange = saveLayout,
                                                    )
                                                }
                                            } else null,
                                            modifier = Modifier
                                                .alpha(if (editMode && device.id in layout.hidden) 0.5f else 1f)
                                                .graphicsLayer {
                                                    val scale = 1f + 0.02f * lift
                                                    scaleX = scale
                                                    scaleY = scale
                                                    shadowElevation = 16.dp.toPx() * lift
                                                    shape = RoundedCornerShape(18.dp)
                                                    clip = false
                                                }
                                                .longPressDraggableHandle(
                                                    onDragStarted = dragStart,
                                                    onDragStopped = dragStop,
                                                ),
                                        )
                                    }
                                }
                            }
                        }
                        // Ana ekranda gizlenenler: sayısı en altta; tıklayınca düzenleme açılır (orada soluk görünür, göz ile geri alınır).
                        if (!editMode && openArea == null && filter == null) {
                            val known = devices.map { it.id }.toSet() + layout.categories.map { it.id } + groups.map { it.deviceId }
                            val hiddenCount = layout.hidden.count { it in known }
                            if (hiddenCount > 0) item(key = "hidden-hint", span = full) {
                                Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.CenterStart) {
                                    GlassChip(str("hidden_items", hiddenCount), Icons.Rounded.VisibilityOff) { editMode = true }
                                }
                            }
                            // Mekânlar ve kapılar cihazların önüne geçmez: listenin sonunda tek satır (yalnız varsa).
                            if (hasAccount && devices.isNotEmpty() && sites.isNotEmpty()) item(key = "shortcuts", span = full) {
                                ShortcutRow(sites, onSite = { openSiteId = it })
                            }
                            if (accessList.isNotEmpty()) item(key = "access", span = full) {
                                com.macerce.switchguard.ui.AccessStrip(accessList, devices) { accessEdit = it }
                            }
                        }
                    }
                    VerticalScrollbar(
                        rememberScrollbarAdapter(gridState),
                        Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 4.dp),
                    )
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
        }
    }
}

/** Boş bölümün yer tutucusunun anahtar öneki (sürükleme hedefi). */
private const val EMPTY_SECTION_KEY = "empty-section:"
