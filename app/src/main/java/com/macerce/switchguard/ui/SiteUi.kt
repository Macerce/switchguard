package com.macerce.switchguard.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PinDrop
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R
import com.macerce.switchguard.core.AreaSummary
import com.macerce.switchguard.core.Category
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.PlanRoom
import com.macerce.switchguard.core.RoomStyle
import com.macerce.switchguard.core.Site
import com.macerce.switchguard.core.SiteKind
import com.macerce.switchguard.core.SiteTemplates
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.theme.tileColor
import kotlinx.coroutines.launch
import java.util.UUID

fun SiteKind.icon() = when (this) {
    SiteKind.HOME -> Icons.Rounded.Home
    SiteKind.WORK -> Icons.Rounded.Business
    SiteKind.OTHER -> Icons.Rounded.LocationOn
}

fun SiteKind.label() = when (this) {
    SiteKind.HOME -> R.string.site_kind_home
    SiteKind.WORK -> R.string.site_kind_work
    SiteKind.OTHER -> R.string.site_kind_other
}

fun RoomStyle.label() = when (this) {
    RoomStyle.ROOM -> R.string.site_style_room
    RoomStyle.TILE -> R.string.site_style_tile
    RoomStyle.CORRIDOR -> R.string.site_style_corridor
    RoomStyle.CONCRETE -> R.string.site_style_concrete
    RoomStyle.GRASS -> R.string.site_style_grass
    RoomStyle.PAVED -> R.string.site_style_paved
}

internal fun roomName(key: String) = when (key) {
    "garden" -> R.string.site_room_garden
    "living" -> R.string.site_room_living
    "kitchen" -> R.string.site_room_kitchen
    "hall" -> R.string.site_room_hall
    "bedroom" -> R.string.site_room_bedroom
    "kids" -> R.string.site_room_kids
    "bath" -> R.string.site_room_bath
    "garage" -> R.string.site_room_garage
    "entrance" -> R.string.site_room_entrance
    "perimeter" -> R.string.site_room_perimeter
    "production" -> R.string.site_room_production
    "warehouse" -> R.string.site_room_warehouse
    "office" -> R.string.site_room_office
    "wc" -> R.string.site_room_wc
    "parking" -> R.string.site_room_parking
    else -> R.string.site_style_room
}

/** Odaların canlı durumu (ışık yanıyor mu, kapı/su alarmı) ve kısa özet satırı. */
@Composable
fun roomLive(site: Site, store: Store, devices: List<DeviceSnapshot>): Map<String, RoomLive> {
    val layout = store.deviceLayout
    return site.rooms.associate { r ->
        val s = AreaSummary.of(r.areaId, layout, devices)
        r.areaId to RoomLive(lit = s.anyOn, alert = s.doorsOpen > 0 || s.water > 0, status = if (s.devices == 0) null else areaStatusText(s))
    }
}

/**
 * Ana ekrandaki mekân şeridi: her mekân küçük bir 3B planla; dokununca mekânın sayfası açılır. Son kart yeni mekân.
 */
@Composable
fun SitesStrip(sites: List<Site>, devices: List<DeviceSnapshot>, onOpen: (String) -> Unit, onNew: () -> Unit) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val byId = devices.associateBy { it.id }
    Column {
        Text(stringResource(R.string.site_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (s in sites) {
                Card(
                    onClick = { onOpen(s.id) }, modifier = Modifier.width(220.dp).tvFocusRing(), shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = tileColor()),
                ) {
                    if (s.rooms.isEmpty()) {
                        Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                            Icon(s.kind.icon(), null, Modifier.size(44.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        PlanView(s, emptyMap(), byId, roomLive(s, store, devices), PlanMode.ISO, 0,
                            Modifier.fillMaxWidth().height(120.dp).padding(4.dp), interactive = false)
                    }
                    Row(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(s.kind.icon(), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(6.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val on = s.areaIds.sumOf { AreaSummary.of(it, store.deviceLayout, devices).switchesOn }
                            Text(stringResource(R.string.site_card_status, s.rooms.size, on), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
            Card(
                onClick = onNew, modifier = Modifier.width(120.dp).height(170.dp).tvFocusRing(), shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = tileColor()),
            ) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    Text(stringResource(R.string.site_new), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp))
                }
            }
        }
    }
}

/** Yeni mekân: ad, tür ve (ev/iş yeri için) örnek planla başlama. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewSiteDialog(onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val context = LocalContext.current
    val res = LocalResources.current
    val store = remember { Store.get(context) }
    var kind by remember { mutableStateOf(SiteKind.HOME) }
    var name by remember { mutableStateOf("") }
    var template by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.site_new)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (k in SiteKind.entries) FilterChip(
                        selected = kind == k, onClick = { kind = k }, modifier = Modifier.tvFocusRing(),
                        label = { Text(stringResource(k.label())) }, leadingIcon = { Icon(k.icon(), null, Modifier.size(18.dp)) },
                    )
                }
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.site_name)) },
                    placeholder = { Text(stringResource(kind.label())) })
                if (SiteTemplates.of(kind) != null) Row(
                    Modifier.fillMaxWidth().clickable { template = !template }, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(template, { template = it }, Modifier.tvFocusRing())
                    Text(stringResource(R.string.site_template), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), onClick = {
                var site = Site(UUID.randomUUID().toString(), name.trim().ifEmpty { res.getString(kind.label()) }, kind)
                val t = SiteTemplates.of(kind)
                if (template && t != null) {
                    val (s, cats) = SiteTemplates.build(t, site, { res.getString(roomName(it)) }, { UUID.randomUUID().toString() })
                    site = s
                    store.deviceLayout = cats.fold(store.deviceLayout) { l, c -> l.addCategory(c) }
                }
                store.saveSite(site)
                onDismiss()
                onCreated(site.id)
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * Mekânın sayfası: tam ekran plan (3B ya da kat planı). Odaya dokununca alanın sayfası, cihaza dokununca aç/kapa,
 * basılı tutunca cihaz ayrıntısı. "Planı düzenle" ile odalar taşınır/boyutlandırılır, kapı ve cihaz yerleştirilir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SiteScreen(
    siteId: String, onBack: () -> Unit, onOpenArea: (String) -> Unit, onOpenDevice: (String) -> Unit, onOpenCamera: (String) -> Unit = {},
    /** Açılırken yakınlaşılacak alan (bekleme ekranından gelince). */
    initialFocus: String? = null,
) {
    val context = LocalContext.current
    val res = LocalResources.current
    val store = remember { Store.get(context) }
    val scope = rememberCoroutineScope()
    val version by store.version.collectAsState()
    val site = remember(version) { store.sites.firstOrNull { it.id == siteId } }
    if (site == null) { onBack(); return }
    val layout = remember(version) { store.deviceLayout }
    val devices = remember(version) { store.snapshots }
    val byId = remember(devices) { devices.associateBy { it.id } }
    val names = remember(layout) { layout.categories.associate { it.id to it.name } }
    var editing by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(PlanMode.ISO) }
    var rotation by rememberSaveable { mutableStateOf(0) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    // Görüntülemede odaklanılan alan: ilk dokunuş yakınlaştırır, ikincisi alanın sayfasını açar.
    var focus by rememberSaveable(siteId) { mutableStateOf(initialFocus) }
    var selectedPin by rememberSaveable { mutableStateOf<String?>(null) }
    var doorMode by rememberSaveable { mutableStateOf(false) }
    var placing by rememberSaveable { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var addRoom by remember { mutableStateOf(false) }
    var pickDevice by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var renameRoom by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var confirmFor by remember { mutableStateOf<DeviceSnapshot?>(null) }
    val save: (Site) -> Unit = { store.saveSite(it) }

    BackHandler {
        when {
            placing != null -> placing = null
            doorMode -> doorMode = false
            editing -> { editing = false; selected = null; selectedPin = null; mode = PlanMode.ISO }
            focus != null -> focus = null
            else -> onBack()
        }
    }

    fun toggle(d: DeviceSnapshot, confirmed: Boolean = false) {
        val on = d.switches[0] ?: d.switches.values.firstOrNull() ?: return
        val ch = d.switches.keys.minOrNull() ?: 0
        if (!confirmed && store.needsConfirm(d.id, !on)) { confirmFor = d; return }
        scope.launch {
            Actions.setSwitch(context, d, ch, !on).onFailure {
                Toast.makeText(context, res.getString(R.string.control_failed, it.message ?: ""), Toast.LENGTH_LONG).show()
            }
        }
    }
    confirmFor?.let { d ->
        ConfirmOffDialog(d, d.switches.keys.minOrNull() ?: 0, onDismiss = { confirmFor = null }) { confirmFor = null; toggle(d, true) }
    }

    if (rename) NameDialog(stringResource(R.string.action_rename), site.name, onDismiss = { rename = false }, label = R.string.site_name) {
        save(site.copy(name = it))
    }
    val selRoom = selected?.let { site.room(it) }
    if (renameRoom && selRoom != null) NameDialog(stringResource(R.string.action_rename), names[selRoom.areaId].orEmpty(), onDismiss = { renameRoom = false }) {
        store.deviceLayout = store.deviceLayout.renameCategory(selRoom.areaId, it)
    }
    if (delete) AlertDialog(
        onDismissRequest = { delete = false },
        title = { Text(stringResource(R.string.site_delete)) },
        text = { Text(stringResource(R.string.site_delete_confirm, site.name)) },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), onClick = {
                delete = false
                store.sites = store.sites.filterNot { it.id == site.id }
                onBack()
            }) { Text(stringResource(R.string.action_delete)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = { delete = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
    if (addRoom) AddRoomDialog(site, onDismiss = { addRoom = false }) { areaId, style, isNew, name ->
        if (isNew) store.deviceLayout = store.deviceLayout.addCategory(Category(areaId, name))
        // Alan başka mekândaysa oradan çıkar.
        store.sites = store.sites.map { if (it.id != site.id) it.removeRoom(areaId) else it }
        val fresh = store.sites.firstOrNull { it.id == site.id } ?: site
        val (x, y) = Site.freeSpot(fresh, 4f, 3f)
        save(fresh.putRoom(PlanRoom(areaId, x, y, 4f, 3f, style)))
        selected = areaId
    }
    val accessList = remember(version) { store.accessDevices }
    val cameraDevices = remember(version) {
        store.cameras.map { DeviceSnapshot(it.deviceId, it.name, true, emptyMap()) } + accessList.map { DeviceSnapshot(it.deviceId, it.name, true, emptyMap()) }
    }
    var accessOpen by rememberSaveable { mutableStateOf<String?>(null) }
    accessOpen?.let { id -> accessList.firstOrNull { it.deviceId == id }?.let { a -> AccessDialog(a, byId) { accessOpen = null } } ?: run { accessOpen = null } }
    if (pickDevice) DevicePickDialog(site, devices + cameraDevices, layout.categoryOf, names, onDismiss = { pickDevice = false }) {
        placing = it; doorMode = false; selected = null
    }

    Column(Modifier.fillMaxSize()) {
        AppTopBar(
            title = if (editing) stringResource(R.string.site_edit) else site.name,
            small = true,
            navigationIcon = { BackButton { if (editing) { editing = false; selected = null; mode = PlanMode.ISO } else onBack() } },
            actions = {
                if (!editing) {
                    IconButton(onClick = { mode = if (mode == PlanMode.ISO) PlanMode.TOP else PlanMode.ISO }, modifier = Modifier.tvFocusRing()) {
                        Icon(if (mode == PlanMode.ISO) Icons.Rounded.GridOn else Icons.Rounded.ViewInAr,
                            stringResource(if (mode == PlanMode.ISO) R.string.site_view_2d else R.string.site_view_3d))
                    }
                    if (mode == PlanMode.ISO) IconButton(onClick = { rotation = (rotation + 1) % 4 }, modifier = Modifier.tvFocusRing()) {
                        Icon(Icons.AutoMirrored.Rounded.RotateRight, stringResource(R.string.site_rotate))
                    }
                    IconButton(onClick = { editing = true; selected = null; focus = null }, modifier = Modifier.tvFocusRing()) {
                        Icon(Icons.Rounded.Edit, stringResource(R.string.site_edit))
                    }
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.MoreVert, stringResource(R.string.action_more)) }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(text = { Text(stringResource(R.string.action_rename)) }, leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                onClick = { menu = false; rename = true })
                            DropdownMenuItem(text = { Text(stringResource(R.string.site_rotate_plan)) }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.RotateRight, null) },
                                onClick = { menu = false; save(site.rotated()) })
                            DropdownMenuItem(text = { Text(stringResource(R.string.site_delete)) }, leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                                onClick = { menu = false; delete = true })
                        }
                    }
                } else {
                    TextButton(onClick = { editing = false; selected = null; selectedPin = null; placing = null; doorMode = false; mode = PlanMode.ISO }, modifier = Modifier.tvFocusRing()) {
                        Text(stringResource(R.string.action_done))
                    }
                }
            },
        )
        val hint = when {
            placing != null -> stringResource(R.string.site_hint_place, (byId[placing] ?: cameraDevices.firstOrNull { it.id == placing })?.name.orEmpty())
            doorMode -> stringResource(R.string.site_hint_door)
            editing -> stringResource(R.string.site_hint_edit)
            site.rooms.isEmpty() -> stringResource(R.string.site_empty)
            focus != null -> stringResource(R.string.site_hint_focus)
            else -> stringResource(R.string.site_hint_view)
        }
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        val live = roomLive(site, store, devices)
        Surface(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp), shape = RoundedCornerShape(16.dp), color = tileColor()) {
            if (!editing && mode == PlanMode.ISO) Plan3D(
                site, names, byId, live, Modifier.fillMaxSize(), rotation = rotation, focusRoom = focus,
                extraLooks = accessList.associate { it.deviceId to accessPinLook(it, byId) },
                onRoom = { id ->
                    when {
                        id == null -> focus = null
                        id == focus -> onOpenArea(id)
                        else -> focus = id
                    }
                },
                onPin = { id ->
                    if (com.macerce.switchguard.core.CameraConfig.isCamera(id)) { onOpenCamera(id.removePrefix(com.macerce.switchguard.core.CameraConfig.PREFIX)); return@Plan3D }
                    if (com.macerce.switchguard.core.AccessDevice.isAccess(id)) { accessOpen = id; return@Plan3D }
                    val d = byId[id]
                    if (d == null || d.switches.isEmpty() || DeviceGroup.isGroup(id)) onOpenDevice(id) else toggle(d)
                },
                onPinLong = { id ->
                    if (com.macerce.switchguard.core.CameraConfig.isCamera(id)) onOpenCamera(id.removePrefix(com.macerce.switchguard.core.CameraConfig.PREFIX))
                    else if (com.macerce.switchguard.core.AccessDevice.isAccess(id)) accessOpen = id else onOpenDevice(id)
                },
            ) else PlanView(
                site, names, byId, live, if (editing) PlanMode.TOP else mode, if (editing) 0 else rotation,
                Modifier.fillMaxSize(),
                extraLooks = accessList.associate { it.deviceId to accessPinLook(it, byId) },
                selectedRoom = selected,
                editor = if (editing) PlanEditor(
                    placing = placing, doorMode = doorMode, selectedPin = selectedPin,
                    onChange = save,
                    onPinMoved = { dev, area -> if (area != null) store.deviceLayout = store.deviceLayout.assign(dev, area) },
                    onPlaced = { placing = null },
                    onPinTap = { selectedPin = it; selected = null },
                ) else null,
                onRoom = { id ->
                    when {
                        editing -> { selected = id; selectedPin = null }
                        id == null -> focus = null
                        id == focus -> onOpenArea(id)
                        else -> focus = id
                    }
                },
                focusRoom = if (editing) null else focus,
                onPin = { id ->
                    if (com.macerce.switchguard.core.CameraConfig.isCamera(id)) { onOpenCamera(id.removePrefix(com.macerce.switchguard.core.CameraConfig.PREFIX)); return@PlanView }
                    if (com.macerce.switchguard.core.AccessDevice.isAccess(id)) { accessOpen = id; return@PlanView }
                    val d = byId[id]
                    if (d == null || d.switches.isEmpty() || DeviceGroup.isGroup(id)) onOpenDevice(id) else toggle(d)
                },
                onPinLong = { id ->
                    if (com.macerce.switchguard.core.CameraConfig.isCamera(id)) onOpenCamera(id.removePrefix(com.macerce.switchguard.core.CameraConfig.PREFIX))
                    else if (com.macerce.switchguard.core.AccessDevice.isAccess(id)) accessOpen = id else onOpenDevice(id)
                },
            )
        }
        if (editing) EditorBar(
            selRoom, selectedPin?.let { byId[it] }, names, doorMode,
            onAddRoom = { addRoom = true },
            onDoor = { doorMode = !doorMode; placing = null },
            onPlace = { pickDevice = true },
            onStyle = { st -> selRoom?.let { save(site.putRoom(it.copy(style = st))) } },
            onRenameRoom = { renameRoom = true },
            onRemoveRoom = { selRoom?.let { save(site.removeRoom(it.areaId)); selected = null } },
            onRemovePin = { selectedPin?.let { save(site.removePin(it)); selectedPin = null } },
        ) else {
            val f = focus?.let { site.room(it) }
            androidx.compose.animation.AnimatedVisibility(f != null) {
                val id = f?.areaId ?: focus.orEmpty()
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(names[id].orEmpty(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        live[id]?.status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                    TextButton(onClick = { focus = null }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.site_zoom_out)) }
                    androidx.compose.material3.FilledTonalButton(onClick = { onOpenArea(id) }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.site_open_area)) }
                }
            }
            RoomChips(site, names, live, focus) { id -> if (id == focus) onOpenArea(id) else focus = id }
        }
    }
}

@Composable
private fun RoomChips(site: Site, names: Map<String, String>, live: Map<String, RoomLive>, focus: String?, onOpen: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (r in site.rooms.sortedBy { names[it.areaId].orEmpty().lowercase() }) {
            val l = live[r.areaId]
            Card(onClick = { onOpen(r.areaId) }, modifier = Modifier.tvFocusRing(), shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = if (r.areaId == focus) MaterialTheme.colorScheme.primaryContainer else tileColor())) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp).width(IntrinsicWidthCap)) {
                    Text(names[r.areaId].orEmpty(), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (l?.alert == true) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                    Text(l?.status ?: stringResource(R.string.area_empty_short), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private val IntrinsicWidthCap = 150.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorBar(
    room: PlanRoom?, pin: DeviceSnapshot?, names: Map<String, String>, doorMode: Boolean,
    onAddRoom: () -> Unit, onDoor: () -> Unit, onPlace: () -> Unit, onStyle: (RoomStyle) -> Unit,
    onRenameRoom: () -> Unit, onRemoveRoom: () -> Unit, onRemovePin: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (room != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(names[room.areaId].orEmpty(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(R.string.site_room_size, fmtM(room.w), fmtM(room.h)), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                IconButton(onClick = onRenameRoom, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.Edit, stringResource(R.string.action_rename)) }
                IconButton(onClick = onRemoveRoom, modifier = Modifier.tvFocusRing()) { Icon(Icons.Rounded.Delete, stringResource(R.string.site_room_remove)) }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (s in RoomStyle.entries) FilterChip(selected = room.style == s, onClick = { onStyle(s) }, modifier = Modifier.tvFocusRing(),
                    label = { Text(stringResource(s.label())) })
            }
            HorizontalDivider()
        } else if (pin != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(pin.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = onRemovePin, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.site_room_remove)) }
            }
            HorizontalDivider()
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onAddRoom, modifier = Modifier.weight(1f).tvFocusRing(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.site_add_room), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilterChip(selected = doorMode, onClick = onDoor, modifier = Modifier.tvFocusRing(),
                label = { Text(stringResource(R.string.site_door)) }, leadingIcon = { Icon(Icons.Rounded.DoorFront, null, Modifier.size(18.dp)) })
            OutlinedButton(onClick = onPlace, modifier = Modifier.weight(1f).tvFocusRing(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Rounded.PinDrop, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.site_place_device), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun fmtM(v: Float) = if (v % 1f == 0f) v.toInt().toString() else "%.1f".format(v)

/** Plana oda ekleme: mekânda olmayan bir alanı seç ya da yeni alan adı yaz; zemin türü addan tahmin edilir. */
@Composable
private fun AddRoomDialog(site: Site, onDismiss: () -> Unit, onAdd: (areaId: String, style: RoomStyle, isNew: Boolean, name: String) -> Unit) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val layout = store.deviceLayout
    val sites = store.sites
    val free = layout.categories.filter { c -> site.room(c.id) == null }
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.site_add_room)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, singleLine = true, label = { Text(stringResource(R.string.area_new)) }, modifier = Modifier.fillMaxWidth())
                if (free.isNotEmpty()) {
                    Text(stringResource(R.string.site_room_existing), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyColumn(Modifier.heightIn(max = 260.dp)) {
                        items(free, key = { it.id }) { c ->
                            val other = Site.siteOf(sites, c.id)
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(c.name)
                                        if (other != null) Text(stringResource(R.string.site_room_in, other.name), style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                },
                                leadingIcon = { Icon(c.iconKind.vector(), null) },
                                onClick = { onDismiss(); onAdd(c.id, Site.styleFor(c.name), false, c.name) },
                                modifier = Modifier.tvFocusRing(),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), modifier = Modifier.tvFocusRing(), onClick = {
                onDismiss(); onAdd(UUID.randomUUID().toString(), Site.styleFor(name), true, name.trim())
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Plana yerleştirilecek cihaz: önce bu mekânın alanlarındaki ama planda olmayanlar, sonra diğerleri. */
@Composable
private fun DevicePickDialog(
    site: Site, devices: List<DeviceSnapshot>, categoryOf: Map<String, String>, names: Map<String, String>,
    onDismiss: () -> Unit, onPick: (String) -> Unit,
) {
    val areas = site.areaIds.toSet()
    val real = devices.filterNot { DeviceGroup.isGroup(it.id) }
    val unplaced = real.filter { site.pin(it.id) == null }
        .sortedWith(compareBy<DeviceSnapshot> { if (categoryOf[it.id] in areas) 0 else 1 }.thenBy { it.name.lowercase() })
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.site_place_device)) },
        text = {
            if (unplaced.isEmpty()) Text(stringResource(R.string.site_devices_none))
            else LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(unplaced, key = { it.id }) { d ->
                    val look = if (com.macerce.switchguard.core.CameraConfig.isCamera(d.id)) PinLook(androidx.compose.material.icons.Icons.Rounded.Videocam, PinState.INFO)
                        else if (com.macerce.switchguard.core.AccessDevice.isAccess(d.id)) PinLook(androidx.compose.material.icons.Icons.Rounded.Lock, PinState.INFO) else pinLook(d)
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(d.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                categoryOf[d.id]?.let { names[it] }?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        },
                        leadingIcon = { Icon(look.icon, null) },
                        trailingIcon = { if (categoryOf[d.id] in areas) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary) },
                        onClick = { onDismiss(); onPick(d.id) },
                        modifier = Modifier.tvFocusRing(),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}


/**
 * Bekleme ekranından uygulamaya geçiş: hangi mekân ve hangi alan açılsın. Aynı süreçte Cihazlar ekranı bunu alıp
 * mekânı o alana yakınlaşmış açar.
 */
object PendingSiteNav {
    val target = kotlinx.coroutines.flow.MutableStateFlow<Pair<String, String?>?>(null)
    /** Geçişin başlayacağı ekran dikdörtgeni (pencere koordinatı): uygulama alanın yerinden büyüyerek açılır. */
    @Volatile var fromRect: android.graphics.Rect? = null
}
