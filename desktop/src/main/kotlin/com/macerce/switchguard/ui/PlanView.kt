package com.macerce.switchguard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.PlanRoom
import com.macerce.switchguard.core.RoomStyle
import com.macerce.switchguard.core.SensorKind
import com.macerce.switchguard.core.Site
import com.macerce.switchguard.desktop.ui.LocalDarkTheme
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** Planın görünümü: üstten teknik plan (düzenleme burada) ya da 3B izometrik kesit. */
enum class PlanMode { TOP, ISO }

/** Plandaki bir cihazın görünen durumu. */
enum class PinState { ON, OFF, ALERT, OFFLINE, INFO }

/** Cihazın plandaki simgesi ve durumu. */
data class PinLook(val icon: ImageVector, val state: PinState, val label: String? = null)

fun pinLook(d: DeviceSnapshot?): PinLook {
    if (d == null) return PinLook(Icons.Rounded.PowerSettingsNew, PinState.OFFLINE)
    val n = d.name.lowercase()
    val light = d.dimmable || LIGHT_WORDS.any { it in n }
    val state = when {
        !d.online -> PinState.OFFLINE
        d.sensorActive(SensorKind.WATER) == true || d.sensorActive(SensorKind.DOOR) == true || SensorKind.entries.any { it.safety && d.sensorActive(it) == true } || d.sensorActive(SensorKind.MOTION) == true -> PinState.ALERT
        d.switches.values.any { it } -> PinState.ON
        d.switches.isEmpty() -> PinState.INFO
        else -> PinState.OFF
    }
    val icon = when {
        d.printer != null -> Icons.Rounded.Print
        SensorKind.WATER in d.sensors -> Icons.Rounded.WaterDrop
        SensorKind.DOOR in d.sensors -> Icons.Rounded.MeetingRoom
        SensorKind.MOTION in d.sensors -> Icons.Rounded.DirectionsRun
        d.switches.isEmpty() && SensorKind.TEMPERATURE in d.sensors -> Icons.Rounded.Thermostat
        d.switches.isEmpty() -> Icons.Rounded.Sensors
        light -> Icons.Rounded.Lightbulb
        else -> Icons.Rounded.PowerSettingsNew
    }
    val label = d.sensors[SensorKind.TEMPERATURE]?.takeIf { d.online }?.let { "%.0f°".format(it) }
        ?: d.power?.takeIf { d.online && it >= 1 }?.let { "%.0f W".format(it) }
    return PinLook(icon, state, label)
}

private val LIGHT_WORDS = listOf("lamba", "ışık", "isik", "aydınlat", "aydinlat", "avize", "spot", "led", "light", "lamp", "bulb", "projektör", "projektor")

/** Plan koordinatı (metre) ile ekran arasındaki dönüşüm. */
private class Projection(
    val mode: PlanMode, val rot: Int, val cx: Float, val cy: Float,
    val k: Float, val ox: Float, val oy: Float,
) {
    fun rotate(x: Float, y: Float): Offset {
        var dx = x - cx
        var dy = y - cy
        repeat(rot) { val t = dx; dx = -dy; dy = t }
        return Offset(cx + dx, cy + dy)
    }

    fun unrotate(x: Float, y: Float): Offset {
        var dx = x - cx
        var dy = y - cy
        repeat((4 - rot) % 4) { val t = dx; dx = -dy; dy = t }
        return Offset(cx + dx, cy + dy)
    }

    fun screen(x: Float, y: Float, z: Float = 0f): Offset {
        if (mode == PlanMode.TOP) return Offset(ox + x * k, oy + y * k)
        val r = rotate(x, y)
        return Offset(ox + (r.x - r.y) * COS * k, oy + ((r.x + r.y) * SIN - z) * k)
    }

    /** Ekran noktasının zemindeki (z = 0) plan koordinatı. */
    fun plan(p: Offset): Offset {
        if (mode == PlanMode.TOP) return Offset((p.x - ox) / k, (p.y - oy) / k)
        val u = (p.x - ox) / k / COS
        val v = (p.y - oy) / k / SIN
        return unrotate((u + v) / 2, (v - u) / 2)
    }

    companion object {
        const val COS = 0.8660254f
        const val SIN = 0.5f
        const val WALL = 1.1f

        fun fit(site: Site, mode: PlanMode, rot: Int, size: Size, zoom: Float, pan: Offset, pad: Float, focus: FloatArray? = null): Projection {
            val sb = site.bounds()
            val cx = (sb[0] + sb[2]) / 2
            val cy = (sb[1] + sb[3]) / 2
            val b = focus ?: sb
            val base = Projection(mode, rot, cx, cy, 1f, 0f, 0f)
            val corners = listOf(b[0] to b[1], b[2] to b[1], b[0] to b[3], b[2] to b[3])
            val pts = corners.flatMap { (x, y) -> listOf(base.screen(x, y), base.screen(x, y, if (mode == PlanMode.ISO) WALL else 0f)) }
            val minX = pts.minOf { it.x }; val maxX = pts.maxOf { it.x }
            val minY = pts.minOf { it.y }; val maxY = pts.maxOf { it.y }
            val w = max(maxX - minX, 1f); val h = max(maxY - minY, 1f)
            val k = min((size.width - 2 * pad) / w, (size.height - 2 * pad) / h).coerceAtLeast(1f) * zoom
            val ox = size.width / 2 - (minX + maxX) / 2 * k + pan.x
            val oy = size.height / 2 - (minY + maxY) / 2 * k + pan.y
            return Projection(mode, rot, cx, cy, k, ox, oy)
        }

        /** İki görünüm arasında yumuşak geçiş (yakınlaşma animasyonu). */
        fun lerp(a: Projection, b: Projection, t: Float) =
            Projection(b.mode, b.rot, b.cx, b.cy, a.k + (b.k - a.k) * t, a.ox + (b.ox - a.ox) * t, a.oy + (b.oy - a.oy) * t)
    }
}

/** Odaklanılan alanın sınırları (kenarda biraz pay bırakılır). */
private fun focusBounds(site: Site, areaId: String?): FloatArray? {
    val r = areaId?.let { site.room(it) } ?: return null
    val m = 0.6f
    return floatArrayOf(r.x - m, r.y - m, r.right + m, r.bottom + m)
}

private data class Palette(
    val wood: Color, val woodLine: Color, val tile: Color, val tileLine: Color, val corridor: Color, val concrete: Color,
    val grass: Color, val grassLine: Color, val paved: Color, val pavedLine: Color,
    val wallTop: Color, val wallA: Color, val wallB: Color, val wallLine: Color, val label: Color, val labelBg: Color,
    val select: Color, val lit: Color,
)

@Composable
private fun palette(): Palette {
    val dark = LocalDarkTheme.current
    return if (dark) Palette(
        wood = Color(0xFF5B4632), woodLine = Color(0x22000000), tile = Color(0xFF4A5157), tileLine = Color(0x33000000),
        corridor = Color(0xFF55504A), concrete = Color(0xFF4B4D50), grass = Color(0xFF2F4A2C), grassLine = Color(0x1AFFFFFF),
        paved = Color(0xFF3E4145), pavedLine = Color(0x22000000),
        wallTop = Color(0xFF8E8A84), wallA = Color(0xFFCFCAC2), wallB = Color(0xFFB2ADA5), wallLine = Color(0xFF1E1E1E),
        label = Color(0xFFF2F2F2), labelBg = Color(0xB3121212), select = Color(0xFF4DD0B5), lit = Color(0x55FFC94D),
    ) else Palette(
        wood = Color(0xFFD9B88F), woodLine = Color(0x1A5A3A12), tile = Color(0xFFE3E6E8), tileLine = Color(0x2A54606B),
        corridor = Color(0xFFEDE7DE), concrete = Color(0xFFC9CBCD), grass = Color(0xFF9CC48A), grassLine = Color(0x1A1E4D12),
        paved = Color(0xFF8D9196), pavedLine = Color(0x22000000),
        wallTop = Color(0xFF8C8780), wallA = Color(0xFFFBFAF8), wallB = Color(0xFFE4E0DA), wallLine = Color(0xFF3C3A37),
        label = Color(0xFF1C1C1C), labelBg = Color(0xD9FFFFFF), select = Color(0xFF00897B), lit = Color(0x66FFC94D),
    )
}

/** Bir oda bölgesinin durumu: ışık yanıyor mu, alarm var mı. */
data class RoomLive(val lit: Boolean, val alert: Boolean, val status: String?)

/**
 * Mekânın planı. Görüntülemede: iki parmakla yakınlaştır/kaydır, odaya ya da cihaza dokun. Düzenlemede ([editor] dolu,
 * yalnız üstten görünümde): odayı sürükle, köşesinden boyutlandır, cihazı taşı, kapı ekle/kaldır, cihaz yerleştir.
 */
@Composable
fun PlanView(
    site: Site,
    names: Map<String, String>,
    devices: Map<String, DeviceSnapshot>,
    live: Map<String, RoomLive>,
    mode: PlanMode,
    rotation: Int,
    modifier: Modifier = Modifier,
    selectedRoom: String? = null,
    editor: PlanEditor? = null,
    interactive: Boolean = true,
    onRoom: (String?) -> Unit = {},
    onPin: (String) -> Unit = {},
    onPinLong: (String) -> Unit = {},
    /** Cihaz olmayan iğnelerin (kapı/panjur) görünümü. */
    extraLooks: Map<String, PinLook> = emptyMap(),
    /**
     * Odaklanılan alan: görünüm ona animasyonla yakınlaşır, diğer alanlar kararır, seçili alan vurgulanır.
     * null'a dönünce tüm plana geri uzaklaşır.
     */
    focusRoom: String? = null,
    /** Odaklı alanın ekrandaki dikdörtgeni (Canvas koordinatı); ekranlar arası yakınlaşma geçişi için. */
    onFocusRect: ((androidx.compose.ui.geometry.Rect) -> Unit)? = null,
) {
    val pal = palette()
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    var zoom by remember(site.id, mode, rotation) { mutableFloatStateOf(1f) }
    var pan by remember(site.id, mode, rotation) { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(Size.Zero) }
    // Düzenlemede sürüklenen (henüz kaydedilmemiş) plan.
    var draft by remember { mutableStateOf<Site?>(null) }
    val shown = draft ?: site
    val pad = with(density) { 28.dp.toPx() }
    // Odak geçişi: önceki odaktan yenisine [focusAnim] 0→1 ilerler.
    var fromFocus by remember(site.id) { mutableStateOf<String?>(null) }
    var toFocus by remember(site.id) { mutableStateOf<String?>(null) }
    val focusAnim = remember(site.id) { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(focusRoom, site.id) {
        if (focusRoom == toFocus) return@LaunchedEffect
        fromFocus = toFocus
        toFocus = focusRoom
        zoom = 1f
        pan = Offset.Zero
        focusAnim.snapTo(0f)
        focusAnim.animateTo(1f, androidx.compose.animation.core.tween(750, easing = androidx.compose.animation.core.FastOutSlowInEasing))
    }
    val t = focusAnim.value
    val dim = (if (fromFocus != null) 1f - t else 0f) + (if (toFocus != null) t else 0f)
    val dimTarget = toFocus ?: fromFocus
    val proj = if (size == Size.Zero) null else Projection.lerp(
        Projection.fit(site, mode, rotation, size, zoom, pan, pad, focusBounds(site, fromFocus)),
        Projection.fit(site, mode, rotation, size, zoom, pan, pad, focusBounds(site, toFocus)),
        t,
    )
    val currentProj by rememberUpdatedState(proj)
    val currentSite by rememberUpdatedState(site)
    val currentEditor by rememberUpdatedState(editor)
    val currentSelected by rememberUpdatedState(selectedRoom)
    val hitPin = with(density) { 22.dp.toPx() }
    val hitHandle = with(density) { 26.dp.toPx() }
    val labelStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = pal.label)
    val statusStyle = TextStyle(fontSize = 10.sp, color = pal.label.copy(alpha = 0.8f))
    val painters = remember { mutableMapOf<ImageVector, VectorPainter>() }
    val looks = shown.pins.associate {
        it.deviceId to (extraLooks[it.deviceId]
            ?: if (com.macerce.switchguard.core.CameraConfig.isCamera(it.deviceId)) PinLook(Icons.Rounded.Videocam, PinState.INFO) else pinLook(devices[it.deviceId]))
    }
    looks.values.map { it.icon }.distinct().forEach { icon -> painters[icon] = rememberVectorPainter(icon) }
    val colors = MaterialTheme.colorScheme

    fun pinAt(p: Offset, pr: Projection, s: Site): String? = s.pins.minByOrNull { val q = pinPos(pr, it.x, it.y); hypot(q.x - p.x, q.y - p.y) }
        ?.takeIf { val q = pinPos(pr, it.x, it.y); hypot(q.x - p.x, q.y - p.y) < hitPin }?.deviceId

    val gestures = if (!interactive) Modifier else if (editor != null && mode == PlanMode.TOP) Modifier.pointerInput(site.id) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val pr = currentProj ?: return@awaitEachGesture
            val s0 = currentSite
            val ed = currentEditor ?: return@awaitEachGesture
            val start = down.position
            val sel = currentSelected?.let { s0.room(it) }
            // Neyi sürüklüyoruz: seçili odanın köşe tutamağı, cihaz, seçili oda, yoksa planı kaydır.
            val corner = sel?.let { r ->
                listOf(0 to Offset(r.x, r.y), 1 to Offset(r.right, r.y), 2 to Offset(r.x, r.bottom), 3 to Offset(r.right, r.bottom))
                    .firstOrNull { (_, c) -> (pr.screen(c.x, c.y) - start).getDistance() < hitHandle }?.first
            }
            val pinId = if (corner == null && ed.placing == null && !ed.doorMode) pinAt(start, pr, s0) else null
            val moveRoom = corner == null && pinId == null && sel != null && sel.contains(pr.plan(start).x, pr.plan(start).y) && !ed.doorMode && ed.placing == null
            var moved = false
            var multi = false
            while (true) {
                val ev = awaitPointerEvent()
                val pressed = ev.changes.filter { it.pressed }
                if (pressed.isEmpty()) break
                if (pressed.size > 1) {
                    multi = true
                    val a = pressed[0]; val b = pressed[1]
                    val d0 = (a.previousPosition - b.previousPosition).getDistance()
                    val d1 = (a.position - b.position).getDistance()
                    if (d0 > 0f) zoom = (zoom * d1 / d0).coerceIn(0.5f, 6f)
                    pan += ((a.position + b.position) - (a.previousPosition + b.previousPosition)) / 2f
                    ev.changes.forEach { it.consume() }
                    continue
                }
                val c = pressed[0]
                val total = c.position - start
                if (!moved && total.getDistance() > viewConfiguration.touchSlop) moved = true
                if (!moved || multi) continue
                val dx = total.x / pr.k
                val dy = total.y / pr.k
                when {
                    corner != null && sel != null -> {
                        val r = sel
                        val nx0 = if (corner == 0 || corner == 2) Site.snap(r.x + dx) else r.x
                        val ny0 = if (corner == 0 || corner == 1) Site.snap(r.y + dy) else r.y
                        val nx1 = if (corner == 1 || corner == 3) Site.snap(r.right + dx) else r.right
                        val ny1 = if (corner == 2 || corner == 3) Site.snap(r.bottom + dy) else r.bottom
                        if (nx1 - nx0 >= Site.MIN_SIZE && ny1 - ny0 >= Site.MIN_SIZE) {
                            draft = s0.putRoom(r.copy(x = nx0, y = ny0, w = nx1 - nx0, h = ny1 - ny0))
                        }
                    }
                    pinId != null -> {
                        val p = pr.plan(c.position)
                        draft = s0.putPin(pinId, p.x, p.y)
                    }
                    moveRoom && sel != null -> {
                        val ndx = Site.snap(dx); val ndy = Site.snap(dy)
                        // Odanın içindeki cihazlar odayla birlikte gider.
                        val inside = s0.pins.filter { s0.roomAt(it.x, it.y) == sel }.map { it.deviceId }.toSet()
                        draft = s0.putRoom(sel.copy(x = sel.x + ndx, y = sel.y + ndy))
                            .let { s -> s.copy(pins = s.pins.map { if (it.deviceId in inside) it.copy(x = it.x + ndx, y = it.y + ndy) else it }) }
                    }
                    else -> pan += c.positionChange()
                }
                c.consume()
            }
            val d = draft
            draft = null
            if (multi) return@awaitEachGesture
            if (moved) {
                if (d != null) {
                    ed.onChange(d)
                    if (pinId != null) d.pin(pinId)?.let { p -> ed.onPinMoved(pinId, d.roomAt(p.x, p.y)?.areaId) }
                }
                return@awaitEachGesture
            }
            // Dokunma.
            val p = pr.plan(start)
            val placing = ed.placing
            when {
                placing != null -> {
                    ed.onChange(s0.putPin(placing, p.x, p.y))
                    ed.onPinMoved(placing, s0.roomAt(p.x, p.y)?.areaId)
                    ed.onPlaced()
                }
                ed.doorMode -> ed.onChange(s0.toggleDoorNear(p.x, p.y))
                pinId != null -> ed.onPinTap(pinId)
                else -> onRoom(s0.roomAt(p.x, p.y)?.areaId)
            }
        }
    } else Modifier
        .pointerInput(site.id, mode, rotation) {
            detectTransformGestures { _, panChange, zoomChange, _ ->
                zoom = (zoom * zoomChange).coerceIn(0.5f, 6f)
                pan += panChange
            }
        }
        .pointerInput(site.id, mode, rotation) {
            detectTapGestures(
                onTap = { pos ->
                    val pr = currentProj ?: return@detectTapGestures
                    val s = currentSite
                    val pin = pinAt(pos, pr, s)
                    if (pin != null) onPin(pin) else { val p = pr.plan(pos); onRoom(s.roomAt(p.x, p.y)?.areaId) }
                },
                onLongPress = { pos ->
                    val pr = currentProj ?: return@detectTapGestures
                    pinAt(pos, pr, currentSite)?.let(onPinLong)
                },
            )
        }

    Canvas(modifier.then(gestures)) {
        if (size != this.size) size = this.size
        val pr = currentProj ?: Projection.fit(shown, mode, rotation, this.size, zoom, pan, pad)
        val sorted = if (mode == PlanMode.ISO) shown.rooms.sortedBy { val c = pr.rotate(it.x + it.w / 2, it.y + it.h / 2); c.x + c.y } else shown.rooms
        for (r in sorted) drawFloor(pr, r, pal, live[r.areaId]?.lit == true)
        if (mode == PlanMode.TOP) {
            drawTopWalls(pr, shown, pal)
            if (editor != null) drawGrid(pr, shown, pal)
        } else drawIsoWalls(pr, shown, pal)
        // Odak: diğer alanlar kararır, odaklı alan parlak bir çerçeveyle belirginleşir.
        if (dimTarget != null && dim > 0.01f) {
            for (r in shown.rooms) if (r.areaId != dimTarget) drawPath(roomPath(pr, r), Color.Black.copy(alpha = 0.5f * dim))
            shown.room(dimTarget)?.let { fr ->
                drawPath(roomPath(pr, fr), pal.select.copy(alpha = 0.25f * dim), style = Stroke(width = 10.dp.toPx()))
                drawPath(roomPath(pr, fr), pal.select.copy(alpha = dim), style = Stroke(width = 3.dp.toPx()))
            }
        }
        toFocus?.let { id -> shown.room(id) }?.let { fr ->
            onFocusRect?.let { cb ->
                val pts = listOf(pr.screen(fr.x, fr.y), pr.screen(fr.right, fr.y), pr.screen(fr.x, fr.bottom), pr.screen(fr.right, fr.bottom))
                cb(androidx.compose.ui.geometry.Rect(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y }))
            }
        }
        // Seçili oda ve alarmdaki odalar.
        for (r in shown.rooms) {
            val alert = live[r.areaId]?.alert == true
            if (r.areaId != selectedRoom && !alert) continue
            val c = if (alert && r.areaId != selectedRoom) Color(0xFFE53935) else pal.select
            drawPath(roomPath(pr, r), c, style = Stroke(width = 2.5.dp.toPx()))
            if (editor != null && r.areaId == selectedRoom && mode == PlanMode.TOP) {
                for (p in listOf(Offset(r.x, r.y), Offset(r.right, r.y), Offset(r.x, r.bottom), Offset(r.right, r.bottom))) {
                    val q = pr.screen(p.x, p.y)
                    drawCircle(Color.White, 8.dp.toPx(), q)
                    drawCircle(pal.select, 8.dp.toPx(), q, style = Stroke(2.5.dp.toPx()))
                }
            }
        }
        // Oda adları.
        for (r in shown.rooms) {
            val name = names[r.areaId] ?: continue
            // Odaktayken yalnız odaklı alanın adı.
            if (dimTarget != null && dim > 0.5f && r.areaId != dimTarget) continue
            val c = pr.screen(r.x + r.w / 2, r.y + r.h / 2)
            val maxW = max(40f, min(r.w, r.h) * pr.k * if (mode == PlanMode.ISO) 1.2f else 0.95f).toInt()
            val t = measurer.measure(name, labelStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, constraints = Constraints(maxWidth = maxW))
            val status = live[r.areaId]?.status
            val st = status?.let { measurer.measure(it, statusStyle, maxLines = 1, overflow = TextOverflow.Ellipsis, constraints = Constraints(maxWidth = maxW)) }
            val w = max(t.size.width, st?.size?.width ?: 0) + 10.dp.toPx()
            val h = t.size.height + (st?.size?.height ?: 0) + 4.dp.toPx()
            val top = Offset(c.x - w / 2, c.y - h / 2)
            drawRoundRect(pal.labelBg, top, Size(w, h), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
            drawText(t, topLeft = Offset(c.x - t.size.width / 2, top.y + 2.dp.toPx()))
            if (st != null) drawText(st, topLeft = Offset(c.x - st.size.width / 2, top.y + 2.dp.toPx() + t.size.height))
        }
        // Cihazlar.
        val r = 13.dp.toPx()
        for (p in shown.pins.sortedBy { val c = pr.rotate(it.x, it.y); c.x + c.y }) {
            val look = looks[p.deviceId] ?: continue
            val base = pr.screen(p.x, p.y)
            val q = pinPos(pr, p.x, p.y)
            if (mode == PlanMode.ISO) {
                drawLine(pal.wallLine.copy(alpha = 0.5f), base, q, 1.5.dp.toPx())
                drawOval(Color.Black.copy(alpha = 0.18f), Offset(base.x - r * 0.6f, base.y - r * 0.25f), Size(r * 1.2f, r * 0.5f))
            }
            val (bg, fg) = when (look.state) {
                PinState.ON -> Color(0xFFFFB300) to Color.White
                PinState.ALERT -> Color(0xFFE53935) to Color.White
                PinState.OFFLINE -> Color(0xFF9E9E9E) to Color.White
                PinState.INFO -> colors.secondaryContainer to colors.onSecondaryContainer
                PinState.OFF -> colors.surface to colors.onSurface
            }
            if (look.state == PinState.ON) drawCircle(Color(0x55FFC107), r * 1.9f, q)
            drawCircle(Color.Black.copy(alpha = 0.25f), r + 1.5.dp.toPx(), q + Offset(0f, 1.dp.toPx()))
            drawCircle(bg, r, q)
            drawCircle(pal.wallLine.copy(alpha = 0.35f), r, q, style = Stroke(1.dp.toPx()))
            painters[look.icon]?.let { pt ->
                val s = r * 1.25f
                translate(q.x - s / 2, q.y - s / 2) { with(pt) { draw(Size(s, s), colorFilter = ColorFilter.tint(fg)) } }
            }
            look.label?.let { lbl ->
                val t = measurer.measure(lbl, statusStyle.copy(fontWeight = FontWeight.SemiBold))
                val tl = Offset(q.x - t.size.width / 2 - 3.dp.toPx(), q.y + r + 2.dp.toPx())
                drawRoundRect(pal.labelBg, tl, Size(t.size.width + 6.dp.toPx(), t.size.height.toFloat()), androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                drawText(t, topLeft = Offset(tl.x + 3.dp.toPx(), tl.y))
            }
            if (editor?.placing == null && p.deviceId == editor?.selectedPin) drawCircle(pal.select, r + 4.dp.toPx(), q, style = Stroke(2.5.dp.toPx()))
        }
    }
}

/** Düzenleyicinin durumu ve geri çağrıları. */
class PlanEditor(
    val placing: String?,
    val doorMode: Boolean,
    val selectedPin: String?,
    val onChange: (Site) -> Unit,
    /** Cihaz başka bir odaya taşındı ya da yerleştirildi: alanı da değişsin. */
    val onPinMoved: (deviceId: String, areaId: String?) -> Unit,
    val onPlaced: () -> Unit,
    val onPinTap: (String) -> Unit,
)

/** Cihaz rozetinin ekrandaki yeri: 3B'de zeminden yukarıda (sap ile bağlı). */
private fun pinPos(pr: Projection, x: Float, y: Float): Offset =
    if (pr.mode == PlanMode.ISO) pr.screen(x, y, 0.75f) else pr.screen(x, y)

private fun roomPath(pr: Projection, r: PlanRoom, z: Float = 0f) = Path().apply {
    val a = pr.screen(r.x, r.y, z); moveTo(a.x, a.y)
    val b = pr.screen(r.right, r.y, z); lineTo(b.x, b.y)
    val c = pr.screen(r.right, r.bottom, z); lineTo(c.x, c.y)
    val d = pr.screen(r.x, r.bottom, z); lineTo(d.x, d.y)
    close()
}

private fun DrawScope.drawFloor(pr: Projection, r: PlanRoom, pal: Palette, lit: Boolean) {
    val fill = when (r.style) {
        RoomStyle.ROOM -> pal.wood
        RoomStyle.TILE -> pal.tile
        RoomStyle.CORRIDOR -> pal.corridor
        RoomStyle.CONCRETE -> pal.concrete
        RoomStyle.GRASS -> pal.grass
        RoomStyle.PAVED -> pal.paved
    }
    drawPath(roomPath(pr, r), fill)
    // Zemin dokusu: parke çizgileri, fayans/taş derzleri, çim şeritleri.
    val sw = 1f
    fun hLines(step: Float, color: Color) {
        var y = r.y + step
        while (y < r.bottom - 0.01f) { drawLine(color, pr.screen(r.x, y), pr.screen(r.right, y), sw); y += step }
    }
    fun vLines(step: Float, color: Color) {
        var x = r.x + step
        while (x < r.right - 0.01f) { drawLine(color, pr.screen(x, r.y), pr.screen(x, r.bottom), sw); x += step }
    }
    when (r.style) {
        RoomStyle.ROOM -> hLines(0.3f, pal.woodLine)
        RoomStyle.TILE -> { hLines(0.5f, pal.tileLine); vLines(0.5f, pal.tileLine) }
        RoomStyle.CORRIDOR -> { hLines(0.75f, pal.tileLine); vLines(0.75f, pal.tileLine) }
        RoomStyle.CONCRETE -> { hLines(2f, pal.tileLine); vLines(2f, pal.tileLine) }
        RoomStyle.GRASS -> vLines(1f, pal.grassLine)
        RoomStyle.PAVED -> { hLines(1f, pal.pavedLine); vLines(1f, pal.pavedLine) }
    }
    if (lit) drawPath(roomPath(pr, r), pal.lit)
    if (r.style.outdoor) drawPath(roomPath(pr, r), pal.wallLine.copy(alpha = 0.25f), style = Stroke(1f))
}

/** Duvar parçası (plan ekseninde), kapı boşlukları çıkarılmış. */
internal data class Wall(val x0: Float, val y0: Float, val x1: Float, val y1: Float)

internal fun walls(site: Site): List<Wall> {
    val out = mutableListOf<Wall>()
    val seen = HashSet<String>()
    fun cut(horizontal: Boolean, fixed: Float, a: Float, b: Float) {
        val gaps = site.doors.filter { it.vertical != horizontal && abs((if (horizontal) it.y else it.x) - fixed) < 0.05f }
            .map { val c = if (horizontal) it.x else it.y; (c - it.width / 2) to (c + it.width / 2) }
            .sortedBy { it.first }
        var s = a
        for ((g0, g1) in gaps) {
            if (g1 <= s || g0 >= b) continue
            if (g0 > s) out += if (horizontal) Wall(s, fixed, g0, fixed) else Wall(fixed, s, fixed, g0)
            s = max(s, g1)
        }
        if (s < b) out += if (horizontal) Wall(s, fixed, b, fixed) else Wall(fixed, s, fixed, b)
    }
    for (r in site.rooms) {
        if (r.style.outdoor) continue
        for ((h, f, a, b) in listOf(
            Quad(true, r.y, r.x, r.right), Quad(true, r.bottom, r.x, r.right),
            Quad(false, r.x, r.y, r.bottom), Quad(false, r.right, r.y, r.bottom),
        )) {
            if (seen.add("$h:$f:$a:$b")) cut(h, f, a, b)
        }
    }
    return out
}

private data class Quad(val h: Boolean, val f: Float, val a: Float, val b: Float)

private fun DrawScope.drawTopWalls(pr: Projection, site: Site, pal: Palette) {
    val t = max(2f, 0.15f * pr.k)
    for (w in walls(site)) drawLine(pal.wallLine, pr.screen(w.x0, w.y0), pr.screen(w.x1, w.y1), t, cap = StrokeCap.Square)
    // Kapı kanatları: mimari plandaki çeyrek yay.
    for (d in site.doors) {
        val hw = d.width / 2
        val hinge = if (d.vertical) Offset(d.x, d.y - hw) else Offset(d.x - hw, d.y)
        val tip = if (d.vertical) Offset(d.x + d.width * 0.7f, d.y - hw) else Offset(d.x - hw, d.y + d.width * 0.7f)
        val h = pr.screen(hinge.x, hinge.y)
        drawLine(pal.wallLine.copy(alpha = 0.6f), h, pr.screen(tip.x, tip.y), max(1f, t / 4))
        val rad = d.width * pr.k
        drawArc(
            pal.wallLine.copy(alpha = 0.35f), startAngle = if (d.vertical) 0f else 90f, sweepAngle = if (d.vertical) 90f else -90f, useCenter = false,
            topLeft = Offset(h.x - rad, h.y - rad), size = Size(rad * 2, rad * 2), style = Stroke(1f),
        )
    }
}

private fun DrawScope.drawGrid(pr: Projection, site: Site, pal: Palette) {
    val b = site.bounds()
    val c = pal.wallLine.copy(alpha = 0.07f)
    var x = Site.snap(b[0] - 4f)
    while (x <= b[2] + 4f) { drawLine(c, pr.screen(x, b[1] - 4f), pr.screen(x, b[3] + 4f), 1f); x += 1f }
    var y = Site.snap(b[1] - 4f)
    while (y <= b[3] + 4f) { drawLine(c, pr.screen(b[0] - 4f, y), pr.screen(b[2] + 4f, y), 1f); y += 1f }
}

/** 3B kesit duvarları: her duvar ince bir kutu; görünen iki yüzü ve üstü, arkadan öne doğru çizilir. */
private fun DrawScope.drawIsoWalls(pr: Projection, site: Site, pal: Palette) {
    val th = 0.14f
    val boxes = walls(site).map { w ->
        val a = pr.rotate(w.x0, w.y0); val b = pr.rotate(w.x1, w.y1)
        floatArrayOf(min(a.x, b.x) - th / 2, min(a.y, b.y) - th / 2, max(a.x, b.x) + th / 2, max(a.y, b.y) + th / 2)
    }.sortedBy { it[0] + it[1] + it[2] + it[3] }
    // Kutular döndürülmüş eksende: ekrana çizerken dönüşü geri almadan doğrudan izdüşüm yapılır.
    val flat = Projection(PlanMode.ISO, 0, pr.cx, pr.cy, pr.k, pr.ox, pr.oy)
    val hgt = Projection.WALL
    for (bx in boxes) {
        val (x0, y0, x1, y1) = listOf(bx[0], bx[1], bx[2], bx[3])
        fun p(x: Float, y: Float, z: Float) = flat.screen(x, y, z)
        fun face(a: Offset, b: Offset, c: Offset, d: Offset) = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close() }
        // +y yüzü (öne bakan) ve +x yüzü (sağa bakan).
        val fy = face(p(x0, y1, 0f), p(x1, y1, 0f), p(x1, y1, hgt), p(x0, y1, hgt))
        val fx = face(p(x1, y0, 0f), p(x1, y1, 0f), p(x1, y1, hgt), p(x1, y0, hgt))
        val top = face(p(x0, y0, hgt), p(x1, y0, hgt), p(x1, y1, hgt), p(x0, y1, hgt))
        drawPath(fy, pal.wallA)
        drawPath(fx, pal.wallB)
        drawPath(top, pal.wallTop)
        val edge = pal.wallLine.copy(alpha = 0.35f)
        drawPath(fy, edge, style = Stroke(0.8f))
        drawPath(fx, edge, style = Stroke(0.8f))
    }
}
