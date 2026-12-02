package com.macerce.switchguard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macerce.switchguard.R
import com.macerce.switchguard.core.AccessDevice
import com.macerce.switchguard.core.CameraConfig
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.Site
import com.macerce.switchguard.data.Store

/** Bekleme ekranı widget kimliği: "site:<mekân>". */
object StandbySiteIds {
    const val PREFIX = "site:"
    fun of(siteId: String) = PREFIX + siteId
    fun parse(id: String) = if (id.startsWith(PREFIX)) id.removePrefix(PREFIX) else null
}

/**
 * Bekleme ekranındaki ev planı (3B). Alana dokununca ona yakınlaşır ve onu belirginleştirir; odaklı alana yeniden
 * dokununca uygulama o alandan açılır (alanın yerinden büyüyen geçişle). Boşluğa dokunmak geri uzaklaştırır.
 * Cihaza dokunmak bekleme ekranının kendi aç/kapa yolundan geçer ([onToggle]: kart modu ve onay kuralları).
 */
@Composable
fun StandbySiteWidget(
    site: Site, snapshots: List<DeviceSnapshot>, store: Store,
    onToggle: ((DeviceSnapshot, Int, Boolean) -> Unit)?,
    onOpenApp: ((Rect?) -> Unit)?,
) {
    var focus by remember(site.id) { mutableStateOf<String?>(null) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var focusRect by remember { mutableStateOf<Rect?>(null) }
    val ver by store.version.collectAsState()
    val names = remember(ver) { store.deviceLayout.categories.associate { it.id to it.name } }
    val byId = remember(snapshots) { snapshots.associateBy { it.id } }
    val access = remember(ver) { store.accessDevices }
    val live = roomLive(site, store, snapshots)
    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(Color(0x14FFFFFF)).onGloballyPositioned { origin = it.positionInWindow() }) {
        Plan3D(
            site, names, byId, live, Modifier.fillMaxSize(),
            extraLooks = access.associate { it.deviceId to accessPinLook(it, byId) },
            focusRoom = focus,
            onFocusRect = { focusRect = it },
            onRoom = { id ->
                when {
                    id == null -> focus = null
                    id == focus -> onOpenApp?.let { open ->
                        PendingSiteNav.target.value = site.id to id
                        open(focusRect?.translate(origin))
                    }
                    else -> focus = id
                }
            },
            onPin = { id ->
                val d = byId[id]
                when {
                    CameraConfig.isCamera(id) || AccessDevice.isAccess(id) -> onOpenApp?.let { open ->
                        // Kamera/kapı uygulamada açılır: önce bulunduğu alana odaklanmış mekân.
                        PendingSiteNav.target.value = site.id to (store.deviceLayout.categoryOf[id] ?: focus)
                        open(focusRect?.translate(origin))
                    }
                    d != null && d.switches.isNotEmpty() && !DeviceGroup.isGroup(id) -> {
                        val ch = d.switches.keys.min()
                        onToggle?.invoke(d, ch, d.switches[ch] != true)
                    }
                }
            },
        )
        Row(
            Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xCC121212))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(site.kind.icon(), null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
            AnimatedContent(focus, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "siteTitle") { f ->
                Column(Modifier.padding(start = 6.dp)) {
                    Text(if (f == null) site.name else "${site.name} › ${names[f].orEmpty()}", color = Color.White, fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (f != null) Text(stringResource(R.string.site_hint_focus), color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}
