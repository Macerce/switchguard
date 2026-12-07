package com.macerce.switchguard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.filament.LightManager
import com.google.android.filament.MaterialInstance
import com.macerce.switchguard.core.CameraConfig
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.PlanRoom
import com.macerce.switchguard.core.RoomStyle
import com.macerce.switchguard.core.Site
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import io.github.sceneview.FrameRatePolicy
import io.github.sceneview.SceneView
import io.github.sceneview.SurfaceType
import io.github.sceneview.camera.CameraShot
import io.github.sceneview.gesture.CameraGestureDetector
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.math.Position
import io.github.sceneview.math.Size
import io.github.sceneview.math.Transform
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberOnGestureListener
import io.github.sceneview.rememberRenderInvalidator
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Mekânın gerçek 3B görünümü (Filament): ışık, yumuşak gölge, ortam kapatması; odalar zemin malzemesiyle, duvarlar kesit
 * görünümünde (üstü koyu), odanın türüne göre sade mobilya, ışığı yanan odada sıcak oda ışığı. Bir parmak döndürür, iki
 * parmak kaydırır/yakınlaştırır. Odaya dokununca kamera ona uçar ([focusRoom]); cihazlar ekran üstü simgelerdir.
 */
@Composable
fun Plan3D(
    site: Site,
    names: Map<String, String>,
    devices: Map<String, DeviceSnapshot>,
    live: Map<String, RoomLive>,
    modifier: Modifier = Modifier,
    rotation: Int = 0,
    focusRoom: String? = null,
    extraLooks: Map<String, PinLook> = emptyMap(),
    onRoom: (String?) -> Unit = {},
    onPin: (String) -> Unit = {},
    onPinLong: (String) -> Unit = {},
    onFocusRect: ((Rect) -> Unit)? = null,
) {
    // 3B motor (Filament) OpenGL ES 3.0 ister; manifestte zorunlu değil (eski TV kutuları dışarıda kalmasın).
    // Desteklemeyen cihazda aynı plan düz izometrik çizimle gösterilir.
    val context = androidx.compose.ui.platform.LocalContext.current
    val gles3 = remember { supportsGles3(context) }
    if (!gles3) {
        PlanView(
            site, names, devices, live, PlanMode.ISO, rotation, modifier,
            onRoom = onRoom, onPin = onPin, onPinLong = onPinLong, extraLooks = extraLooks,
            focusRoom = focusRoom, onFocusRect = onFocusRect,
        )
        return
    }
    Plan3DScene(site, names, devices, live, modifier, rotation, focusRoom, extraLooks, onRoom, onPin, onPinLong, onFocusRect)
}

/** Cihaz OpenGL ES 3.0 destekliyor mu (Filament'in alt sınırı). */
fun supportsGles3(context: android.content.Context): Boolean = runCatching {
    val am = context.getSystemService(android.app.ActivityManager::class.java)
    (am?.deviceConfigurationInfo?.reqGlEsVersion ?: 0) >= 0x30000
}.getOrDefault(false)

@Composable
private fun Plan3DScene(
    site: Site,
    names: Map<String, String>,
    devices: Map<String, DeviceSnapshot>,
    live: Map<String, RoomLive>,
    modifier: Modifier,
    rotation: Int,
    focusRoom: String?,
    extraLooks: Map<String, PinLook>,
    onRoom: (String?) -> Unit,
    onPin: (String) -> Unit,
    onPinLong: (String) -> Unit,
    onFocusRect: ((Rect) -> Unit)?,
) {
    val dark = LocalDarkTheme.current
    val engine = rememberEngine()
    val materialLoader = rememberMaterialLoader(engine)
    val cameraNode = rememberCameraNode(engine)
    val invalidator = rememberRenderInvalidator()
    val b = site.bounds()
    val cx = (b[0] + b[2]) / 2
    val cz = (b[1] + b[3]) / 2
    val cam = remember { OrbitCam(CameraShot(Position(0f, 0f, 0f), 35f, 50f, 20f)) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val mats = remember(materialLoader) { Mats(materialLoader) }
    val light = rememberMainLightNode(engine) {
        intensity = if (dark) 55_000f else 80_000f
        lightDirection = io.github.sceneview.math.Direction(0.45f, -1f, 0.3f)
    }

    // Kamera hedefi: tüm plan ya da odaklı oda; görünüm döndürülünce aynı açıya uçar.
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(size, site.rooms, focusRoom, rotation) {
        if (size.width == 0) return@LaunchedEffect
        val aspect = size.width.toFloat() / size.height
        val az = 35f + rotation * 90f
        val shot = focusRoom?.let { site.room(it) }?.let { r ->
            CameraShot(Position(r.x + r.w / 2 - cx, 0.4f, r.y + r.h / 2 - cz), az, 62f, fitDistance(r.w, r.h, aspect, 1.5f))
        } ?: CameraShot(Position(0f, 0.3f, 0f), az, 48f, fitDistance(b[2] - b[0], b[3] - b[1], aspect, 1.0f))
        if (first) { cam.snap(shot); first = false } else cam.flyTo(shot)
        invalidator.requestRender()
    }

    // Yalnız değişince çizilir (OnDemand): içerik değişince birkaç kare iste (ilk açılış, ışık, odak).
    LaunchedEffect(site, live, focusRoom, extraLooks, dark, size) {
        cam.wake()
        repeat(30) { invalidator.requestRender(); kotlinx.coroutines.delay(100) }
    }

    // Ekran üstü öğelerin (cihaz, oda adı) konumları her karede kameradan hesaplanır.
    var marks by remember { mutableStateOf(emptyMap<String, Offset>()) }
    val focusCb by rememberUpdatedState(onFocusRect)
    val roomCb by rememberUpdatedState(onRoom)
    val focusNow by rememberUpdatedState(focusRoom)
    val siteNow by rememberUpdatedState(site)

    Box(modifier.onSizeChanged { size = it }) {
        SceneView(
            modifier = Modifier.fillMaxSize(),
            surfaceType = SurfaceType.TextureSurface,
            // Ekran kendi yaşam döngüsünü taşımayabilir (sekme/geçiş): etkinliğinkini kullan.
            lifecycle = (androidx.activity.compose.LocalActivity.current as? androidx.activity.ComponentActivity)?.lifecycle
                ?: androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle,
            engine = engine,
            materialLoader = materialLoader,
            isOpaque = false,
            frameRatePolicy = FrameRatePolicy.OnDemand(),
            renderInvalidator = invalidator,
            autoCenterContent = false,
            cameraNode = cameraNode,
            cameraManipulator = cam,
            mainLightNode = light,
            onGestureListener = rememberOnGestureListener(
                onSingleTapConfirmed = { _, node ->
                    val n = generateSequence(node) { it.parent }.firstNotNullOfOrNull { it.name }
                    when {
                        n == null -> roomCb(null)
                        n.startsWith("room:") -> roomCb(n.removePrefix("room:"))
                    }
                },
            ),
            onFrame = {
                if (size.width == 0) return@SceneView
                val s = siteNow
                fun proj(x: Float, y: Float, z: Float): Offset? =
                    cameraNode.worldToView(Position(x - cx, y, z - cz))?.let { Offset(it.x * size.width, (1f - it.y) * size.height) }
                val out = HashMap<String, Offset>()
                s.rooms.forEach { r -> proj(r.x + r.w / 2, if (r.style.outdoor) 0.05f else 0.05f, r.y + r.h / 2)?.let { out["room:" + r.areaId] = it } }
                s.pins.forEach { p -> proj(p.x, PIN_Y, p.y)?.let { out[p.deviceId] = it } }
                if (out != marks) marks = out
                val f = focusNow?.let { s.room(it) }
                if (f != null) {
                    val pts = listOf(f.x to f.y, f.right to f.y, f.x to f.bottom, f.right to f.bottom).flatMap { (x, z) ->
                        listOfNotNull(proj(x, 0f, z), proj(x, WALL_H, z))
                    }
                    if (pts.isNotEmpty()) focusCb?.invoke(Rect(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y }))
                }
            },
        ) {
            // Maket tabanı: planın çevresinde ince kaide.
            val gw = b[2] - b[0] + 1.2f
            val gd = b[3] - b[1] + 1.2f
            CubeNode(size = Size(gw, 0.3f, gd), position = Position(0f, -0.27f, 0f), materialInstance = mats.ground(dark))
            for (r in site.rooms) key(r.areaId) {
                val lit = live[r.areaId]?.lit == true
                val dim = focusRoom != null && focusRoom != r.areaId
                CubeNode(
                    size = Size(r.w - 0.02f, 0.12f, r.h - 0.02f),
                    position = Position(r.x + r.w / 2 - cx, -0.06f, r.y + r.h / 2 - cz),
                    materialInstance = mats.floor(r.style, lit, dim, live[r.areaId]?.alert == true),
                    apply = { name = "room:" + r.areaId },
                )
                if (lit) LightNode(
                    type = LightManager.Type.POINT,
                    intensity = 9_000f,
                    position = Position(r.x + r.w / 2 - cx, if (r.style.outdoor) 2.2f else WALL_H - 0.3f, r.y + r.h / 2 - cz),
                    color = io.github.sceneview.math.Color(1f, 0.78f, 0.52f, 1f),
                    apply = { falloff(max(r.w, r.h) * 1.1f + 1.5f) },
                )
                for ((i, p) in furniture(r, kindOf(r, names)).withIndex()) key(i) {
                    val m = mats.piece(p.mat)
                    when (p.shape) {
                        Shape.BOX -> CubeNode(
                            size = Size(p.w, p.h, p.d),
                            position = Position(r.x + p.x - cx, p.y + p.h / 2, r.y + p.z - cz),
                            materialInstance = m, apply = { name = "room:" + r.areaId; isShadowCaster = true },
                        )
                        Shape.CYL -> CylinderNode(
                            radius = p.w / 2, height = p.h,
                            position = Position(r.x + p.x - cx, p.y + p.h / 2, r.y + p.z - cz),
                            materialInstance = m, apply = { name = "room:" + r.areaId; isShadowCaster = true },
                        )
                        Shape.BALL -> SphereNode(
                            radius = p.w / 2,
                            position = Position(r.x + p.x - cx, p.y, r.y + p.z - cz),
                            materialInstance = m, apply = { name = "room:" + r.areaId; isShadowCaster = true },
                        )
                    }
                }
            }
            // Duvarlar: beyaz, üstünde koyu kesit şeridi (mimari kesit görünümü).
            for ((i, w) in walls(site).withIndex()) key("w$i") {
                val len = hypot(w.x1 - w.x0, w.y1 - w.y0) + WALL_T
                val horizontal = abs(w.y1 - w.y0) < 0.01f
                val sx = if (horizontal) len else WALL_T
                val sz = if (horizontal) WALL_T else len
                val px = (w.x0 + w.x1) / 2 - cx
                val pz = (w.y0 + w.y1) / 2 - cz
                CubeNode(size = Size(sx, WALL_H, sz), position = Position(px, WALL_H / 2, pz), materialInstance = mats.wall(dark),
                    apply = { name = "wall"; isShadowCaster = true })
                CubeNode(size = Size(sx + 0.002f, 0.03f, sz + 0.002f), position = Position(px, WALL_H + 0.005f, pz), materialInstance = mats.cap(dark),
                    apply = { name = "wall" })
            }
            // Odaklı oda: zemin kenarında ince vurgu çerçevesi.
            site.room(focusRoom ?: "")?.let { f ->
                val c = mats.select()
                val t = 0.16f
                val fx = f.x + f.w / 2 - cx
                val fz = f.y + f.h / 2 - cz
                CubeNode(size = Size(f.w, 0.04f, t), position = Position(fx, 0.03f, f.y + t / 2 - cz), materialInstance = c, apply = { name = "room:" + f.areaId })
                CubeNode(size = Size(f.w, 0.04f, t), position = Position(fx, 0.03f, f.bottom - t / 2 - cz), materialInstance = c, apply = { name = "room:" + f.areaId })
                CubeNode(size = Size(t, 0.04f, f.h), position = Position(f.x + t / 2 - cx, 0.03f, fz), materialInstance = c, apply = { name = "room:" + f.areaId })
                CubeNode(size = Size(t, 0.04f, f.h), position = Position(f.right - t / 2 - cx, 0.03f, fz), materialInstance = c, apply = { name = "room:" + f.areaId })
            }
        }

        // Ekran üstü: oda adları ve cihaz simgeleri.
        for (r in site.rooms) {
            if (focusRoom != null && focusRoom != r.areaId) continue
            val p = marks["room:" + r.areaId] ?: continue
            val name = names[r.areaId] ?: continue
            Anchored(p) {
                Text(name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xB3151A1E))
                        .pointerInput(r.areaId) { detectTapGestures { onRoom(r.areaId) } }
                        .padding(horizontal = 7.dp, vertical = 2.dp))
            }
        }
        for (pin in site.pins) {
            if (focusRoom != null && site.roomAt(pin.x, pin.y)?.areaId != focusRoom) continue
            val p = marks[pin.deviceId] ?: continue
            val look = extraLooks[pin.deviceId]
                ?: if (CameraConfig.isCamera(pin.deviceId)) PinLook(Icons.Rounded.Videocam, PinState.INFO) else pinLook(devices[pin.deviceId])
            Anchored(p) { PinBadge(look, onTap = { onPin(pin.deviceId) }, onLong = { onPinLong(pin.deviceId) }) }
        }
    }
}

private const val WALL_H = 2.5f
private const val WALL_T = 0.14f
private const val PIN_Y = 1.3f

/** Ekran noktasına ortalanmış içerik. */
@Composable
private fun Anchored(p: Offset, content: @Composable () -> Unit) {
    Layout(content) { ms, c ->
        val pl = ms.map { it.measure(c.copy(minWidth = 0, minHeight = 0)) }
        layout(c.maxWidth, c.maxHeight) {
            pl.forEach { it.place(IntOffset((p.x - it.width / 2f).roundToInt(), (p.y - it.height / 2f).roundToInt())) }
        }
    }
}

@Composable
private fun PinBadge(look: PinLook, onTap: () -> Unit, onLong: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (bg, fg) = when (look.state) {
        PinState.ON -> Color(0xFFFFB300) to Color.White
        PinState.ALERT -> Color(0xFFE53935) to Color.White
        PinState.OFFLINE -> Color(0xFF9E9E9E) to Color.White
        PinState.INFO -> colors.secondaryContainer to colors.onSecondaryContainer
        PinState.OFF -> colors.surface to colors.onSurface
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(34.dp).shadow(if (look.state == PinState.ON) 10.dp else 4.dp, CircleShape, ambientColor = bg, spotColor = bg)
                .clip(CircleShape).background(bg).border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                .pointerInput(look) { detectTapGestures(onTap = { onTap() }, onLongPress = { onLong() }) },
            contentAlignment = Alignment.Center,
        ) { Icon(look.icon, null, tint = fg, modifier = Modifier.size(19.dp)) }
        look.label?.let {
            Text(it, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                modifier = Modifier.padding(top = 2.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xB3151A1E)).padding(horizontal = 4.dp))
        }
    }
}

/** Kutunun ekrana sığacağı kamera uzaklığı (dikey görüş ~46°, 28 mm). */
private fun fitDistance(w: Float, d: Float, aspect: Float, margin: Float): Float {
    val vFov = 2 * atan(12.0 / 28.0)
    val hFov = 2 * atan(tan(vFov / 2) * aspect)
    val r = hypot(w, d) / 2 * margin + 0.6f
    return (r / sin(min(vFov, hFov) / 2)).toFloat().coerceAtLeast(4f)
}

// ── Kamera ──────────────────────────────────────────────────────────────────────────────────────────────────────

/** Yörünge kamerası: bir parmak döndürür, iki parmak kaydırır, kıstırma yakınlaştırır; [flyTo] yumuşak geçiş yapar. */
private class OrbitCam(var shot: CameraShot) : CameraGestureDetector.CameraManipulator {
    private var from: CameraShot? = null
    private var to: CameraShot? = null
    private var t = 0f
    private var dur = 0.75f
    private var vh = 1
    private var lastX = 0
    private var lastY = 0
    private var strafe = false

    fun snap(s: CameraShot) { from = null; to = null; shot = s }
    fun flyTo(s: CameraShot, seconds: Float = 0.75f) {
        // En kısa yoldan dön.
        var az = s.azimuthDegrees
        while (az - shot.azimuthDegrees > 180f) az -= 360f
        while (az - shot.azimuthDegrees < -180f) az += 360f
        from = shot; to = s.copy(azimuthDegrees = az); t = 0f; dur = seconds
    }

    /** Yüzey hazır olana, malzemeler yüklenene dek birkaç kare daha çizdir. */
    private var wakeFrames = 45
    fun wake() { wakeFrames = 45 }

    override val isFrameActive: Boolean get() = to != null || wakeFrames > 0
    override fun setViewport(width: Int, height: Int) { vh = max(1, height) }
    override fun getTransform(): Transform = shot.transform()
    override fun grabBegin(x: Int, y: Int, strafe: Boolean) { to = null; lastX = x; lastY = y; this.strafe = strafe }
    override fun grabUpdate(x: Int, y: Int) {
        val dx = (x - lastX).toFloat()
        val dy = (y - lastY).toFloat()
        lastX = x; lastY = y
        shot = if (strafe) {
            val k = shot.distance / vh * 0.9f
            val a = Math.toRadians(shot.azimuthDegrees.toDouble())
            val rx = kotlin.math.cos(a).toFloat()
            val rz = -kotlin.math.sin(a).toFloat()
            val fx = kotlin.math.sin(a).toFloat()
            val fz = kotlin.math.cos(a).toFloat()
            val tg = shot.target
            shot.copy(target = Position(tg.x - (rx * dx - fx * dy) * k, tg.y, tg.z - (rz * dx - fz * dy) * k))
        } else {
            shot.copy(azimuthDegrees = shot.azimuthDegrees - dx * 0.3f, elevationDegrees = (shot.elevationDegrees + dy * 0.2f).coerceIn(18f, 88f))
        }
    }
    override fun grabEnd() {}
    override fun scrollBegin(x: Int, y: Int, separation: Float) { to = null }
    override fun scrollUpdate(x: Int, y: Int, prevSeparation: Float, currSeparation: Float) {
        if (currSeparation <= 0f || prevSeparation <= 0f) return
        shot = shot.copy(distance = (shot.distance * prevSeparation / currSeparation).coerceIn(2.5f, 120f))
    }
    override fun scrollEnd() {}
    override fun update(deltaTime: Float) {
        if (wakeFrames > 0) wakeFrames--
        val a = from ?: return
        val b = to ?: run { from = null; return }
        t = min(1f, t + deltaTime / dur)
        val e = if (t < 0.5f) 4 * t * t * t else 1 - Math.pow((-2.0 * t + 2), 3.0).toFloat() / 2
        fun l(p: Float, q: Float) = p + (q - p) * e
        shot = CameraShot(
            Position(l(a.target.x, b.target.x), l(a.target.y, b.target.y), l(a.target.z, b.target.z)),
            l(a.azimuthDegrees, b.azimuthDegrees), l(a.elevationDegrees, b.elevationDegrees),
            // Uzaklık çarpımsal: yakınlaşma hızı sabit hissettirsin.
            (a.distance * Math.pow((b.distance / a.distance).toDouble(), e.toDouble())).toFloat(),
        )
        if (t >= 1f) { from = null; to = null }
    }
}

// ── Malzemeler ──────────────────────────────────────────────────────────────────────────────────────────────────

private enum class M { OAK, WALNUT, FABRIC, FABRIC2, LINEN, WHITE, CERAMIC, DARK, STEEL, CAR, LEAF, TRUNK, RUG, BOXES, CHROME }

private class Mats(private val loader: MaterialLoader) {
    private val cache = HashMap<String, MaterialInstance>()
    private fun get(key: String, c: Color, rough: Float, metal: Float = 0f) =
        cache.getOrPut(key) { loader.createColorInstance(c, metallic = metal, roughness = rough, reflectance = 0.4f) }

    fun ground(dark: Boolean) = if (dark) get("g1", Color(0xFF41474C), 0.9f) else get("g0", Color(0xFFE4E1DB), 0.9f)
    fun wall(dark: Boolean) = if (dark) get("w1", Color(0xFFD9D6D0), 0.9f) else get("w0", Color(0xFFF4F2EE), 0.9f)
    fun cap(dark: Boolean) = if (dark) get("c1", Color(0xFF2B2F33), 0.6f) else get("c0", Color(0xFF3A4046), 0.6f)
    fun select(): MaterialInstance = cache.getOrPut("sel") { loader.createUnlitColorInstance(Color(0xFF26C6DA)) }

    fun floor(style: RoomStyle, lit: Boolean, dim: Boolean, alert: Boolean): MaterialInstance {
        val base = when (style) {
            RoomStyle.ROOM -> Color(0xFFB08458)
            RoomStyle.TILE -> Color(0xFFAEB5BA)
            RoomStyle.CORRIDOR -> Color(0xFFD8CBB5)
            RoomStyle.CONCRETE -> Color(0xFF9EA2A4)
            RoomStyle.GRASS -> Color(0xFF6E9A4E)
            RoomStyle.PAVED -> Color(0xFFB5ADA2)
        }
        val c = when {
            alert -> Color(0xFFD9534F)
            dim -> base.copy(red = base.red * 0.45f, green = base.green * 0.45f, blue = base.blue * 0.45f)
            else -> base
        }
        val rough = when (style) { RoomStyle.TILE -> 0.6f; RoomStyle.ROOM -> 0.65f; else -> 0.9f }
        return get("f:${style.name}:$lit:$dim:$alert", c, rough)
    }

    fun piece(m: M) = when (m) {
        M.OAK -> get("oak", Color(0xFFC49A6C), 0.6f)
        M.WALNUT -> get("walnut", Color(0xFF6B4A33), 0.55f)
        M.FABRIC -> get("fabric", Color(0xFF7E8A94), 0.95f)
        M.FABRIC2 -> get("fabric2", Color(0xFF4F6B78), 0.95f)
        M.LINEN -> get("linen", Color(0xFFF1EEE8), 0.9f)
        M.WHITE -> get("white", Color(0xFFF7F7F5), 0.5f)
        M.CERAMIC -> get("ceramic", Color(0xFFFFFFFF), 0.15f)
        M.DARK -> get("dark", Color(0xFF2E3236), 0.4f)
        M.STEEL -> get("steel", Color(0xFF9DA4AA), 0.35f, 0.8f)
        M.CHROME -> get("chrome", Color(0xFFD5D8DB), 0.2f, 1f)
        M.CAR -> get("car", Color(0xFF8E979E), 0.3f, 0.7f)
        M.LEAF -> get("leaf", Color(0xFF4E7D3A), 0.9f)
        M.TRUNK -> get("trunk", Color(0xFF5B4330), 0.9f)
        M.RUG -> get("rug", Color(0xFFCFC6B8), 1f)
        M.BOXES -> get("boxes", Color(0xFFC29A62), 0.9f)
    }
}

// ── Mobilya ─────────────────────────────────────────────────────────────────────────────────────────────────────

private enum class Shape { BOX, CYL, BALL }
private enum class Kind { BED, KIDS, LIVING, KITCHEN, BATH, WC, GARAGE, PARKING, GARDEN, OFFICE, WAREHOUSE, PRODUCTION, PLAIN }

/** Odaya göre parça: x/z oda sol üst köşesine göre merkez, y taban yüksekliği (BALL'da merkez). */
private data class Piece(val x: Float, val z: Float, val w: Float, val d: Float, val h: Float, val y: Float, val mat: M, val shape: Shape = Shape.BOX)

private val templateKeys = listOf("garden", "living", "kitchen", "hall", "bedroom", "kids", "bath", "garage", "entrance",
    "perimeter", "production", "warehouse", "office", "wc", "parking")

@Composable
private fun kindOf(r: PlanRoom, names: Map<String, String>): Kind {
    val n = names[r.areaId].orEmpty().lowercase()
    // Örnek plandaki adlar her dilde: o dildeki şablon adıyla eşleştir.
    val byTemplate = templateKeys.firstOrNull { stringResource(roomName(it)).lowercase() == n }
    fun has(vararg w: String) = w.any { it in n }
    return when (byTemplate) {
        "bedroom" -> Kind.BED; "kids" -> Kind.KIDS; "living" -> Kind.LIVING; "kitchen" -> Kind.KITCHEN; "bath" -> Kind.BATH
        "wc" -> Kind.WC; "garage" -> Kind.GARAGE; "parking" -> Kind.PARKING; "garden", "perimeter" -> Kind.GARDEN
        "office" -> Kind.OFFICE; "warehouse" -> Kind.WAREHOUSE; "production" -> Kind.PRODUCTION; "hall", "entrance" -> Kind.PLAIN
        else -> when {
            has("çocuk", "cocuk", "kid", "child") -> Kind.KIDS
            has("yatak", "bed", "oda", "room") && !has("salon", "living", "oturma") -> Kind.BED
            has("salon", "living", "oturma", "lounge") -> Kind.LIVING
            has("mutfak", "kitchen") -> Kind.KITCHEN
            has("banyo", "bath", "duş", "shower") -> Kind.BATH
            has("wc", "tuvalet", "toilet") -> Kind.WC
            has("garaj", "garage") -> Kind.GARAGE
            has("otopark", "parking") -> Kind.PARKING
            has("ofis", "office", "büro") -> Kind.OFFICE
            has("depo", "warehouse", "storage") -> Kind.WAREHOUSE
            has("üretim", "uretim", "production", "atölye", "atolye", "workshop") -> Kind.PRODUCTION
            r.style == RoomStyle.GRASS -> Kind.GARDEN
            else -> Kind.PLAIN
        }
    }
}

private fun furniture(r: PlanRoom, k: Kind): List<Piece> {
    val W = r.w
    val D = r.h
    val o = mutableListOf<Piece>()
    fun box(x: Float, z: Float, w: Float, d: Float, h: Float, m: M, y: Float = 0f) { o += Piece(x, z, w, d, h, y, m) }
    fun tree(x: Float, z: Float, s: Float = 1f) {
        o += Piece(x, z, 0.18f * s, 0.18f * s, 1.3f * s, 0f, M.TRUNK, Shape.CYL)
        o += Piece(x, z, 1.5f * s, 1.5f * s, 0f, 1.75f * s, M.LEAF, Shape.BALL)
    }
    fun car(x: Float, z: Float, along: Boolean) {
        val (w, d) = if (along) 1.8f to 4.3f else 4.3f to 1.8f
        box(x, z, w, d, 0.75f, M.CAR, 0.18f)
        val (cw, cd) = if (along) 1.6f to 2.2f else 2.2f to 1.6f
        box(x, z, cw, cd, 0.5f, M.DARK, 0.93f)
    }
    val m = 0.25f
    when (k) {
        Kind.BED, Kind.KIDS -> {
            val bw = if (k == Kind.KIDS) 1.0f else 1.6f
            if (W < bw + 0.6f || D < 2.4f) return o
            val bx = if (k == Kind.KIDS) m + bw / 2 + 0.1f else W / 2
            box(bx, m + 1.0f, bw, 2.0f, 0.32f, M.WALNUT)
            box(bx, m + 1.05f, bw - 0.08f, 1.9f, 0.16f, M.LINEN, 0.32f)
            box(bx, m + 0.12f, bw, 0.08f, 0.9f, M.WALNUT)
            box(bx, m + 1.45f, bw, 1.0f, 0.04f, M.FABRIC2, 0.48f)
            if (W > bw + 1.6f) {
                box(bx - bw / 2 - 0.3f, m + 0.25f, 0.45f, 0.4f, 0.5f, M.OAK)
                if (k == Kind.BED) box(bx + bw / 2 + 0.3f, m + 0.25f, 0.45f, 0.4f, 0.5f, M.OAK)
            }
            if (D > 3.4f) box(W / 2, D - m - 0.3f, min(2.0f, W - 0.8f), 0.6f, 2.0f, M.WHITE)
            if (k == Kind.KIDS && W > 2.6f) box(W - m - 0.6f, m + 0.35f, 1.1f, 0.6f, 0.75f, M.OAK)
        }
        Kind.LIVING -> {
            if (W < 2.8f || D < 2.8f) return o
            val sw = min(2.6f, W - 1.0f)
            box(W / 2, D - m - 0.45f, sw, 0.9f, 0.42f, M.FABRIC)
            box(W / 2, D - m - 0.12f, sw, 0.24f, 0.8f, M.FABRIC)
            box(W / 2 - sw / 2 + 0.12f, D - m - 0.45f, 0.24f, 0.9f, 0.6f, M.FABRIC)
            box(W / 2 + sw / 2 - 0.12f, D - m - 0.45f, 0.24f, 0.9f, 0.6f, M.FABRIC)
            box(W / 2, D / 2 + 0.2f, min(2.4f, W - 0.8f), min(1.8f, D - 1.6f), 0.01f, M.RUG)
            box(W / 2, D / 2 + 0.25f, 1.0f, 0.55f, 0.38f, M.WALNUT, 0.01f)
            box(W / 2, m + 0.22f, min(1.9f, W - 0.8f), 0.42f, 0.5f, M.DARK)
            box(W / 2, m + 0.08f, min(1.4f, W - 1.0f), 0.05f, 0.75f, M.DARK, 0.75f)
            if (W > 4f) { o += Piece(m + 0.3f, D - m - 0.3f, 0.35f, 0.35f, 0.45f, 0f, M.WHITE, Shape.CYL); o += Piece(m + 0.3f, D - m - 0.3f, 0.6f, 0.6f, 0f, 0.85f, M.LEAF, Shape.BALL) }
        }
        Kind.KITCHEN -> {
            if (W < 2.2f || D < 2.2f) return o
            box(W / 2, m + 0.3f, W - 2 * m, 0.6f, 0.86f, M.WHITE)
            box(W / 2, m + 0.31f, W - 2 * m, 0.62f, 0.04f, M.DARK, 0.86f)
            if (D > 3.0f) box(m + 0.3f, D / 2 + 0.3f, 0.6f, min(2.4f, D - 1.6f), 0.86f, M.WHITE)
            if (W > 3.4f && D > 3.4f) {
                val tx = W / 2 + 0.4f
                val tz = D / 2 + 0.6f
                box(tx, tz, 1.4f, 0.85f, 0.04f, M.OAK, 0.72f)
                box(tx, tz, 1.2f, 0.65f, 0.72f, M.DARK).also { o[o.lastIndex] = o.last().copy(w = 0.08f, d = 0.08f) }
                for (dx in listOf(-0.4f, 0.4f)) for (dz in listOf(-0.65f, 0.65f)) box(tx + dx, tz + dz, 0.42f, 0.42f, 0.46f, M.FABRIC2)
            }
        }
        Kind.BATH -> {
            if (W < 1.8f || D < 1.8f) return o
            box(m + 0.38f, D / 2 + 0.2f, 0.76f, min(1.7f, D - 0.6f), 0.55f, M.CERAMIC)
            box(W - m - 0.3f, m + 0.25f, 0.6f, 0.46f, 0.82f, M.CERAMIC)
            box(W - m - 0.3f, m + 0.04f, 0.5f, 0.04f, 0.7f, M.CHROME, 0.95f)
            box(W - m - 0.25f, D - m - 0.3f, 0.4f, 0.6f, 0.42f, M.CERAMIC)
        }
        Kind.WC -> if (W >= 1.0f && D >= 1.2f) {
            box(W / 2, D - m - 0.3f, 0.4f, 0.6f, 0.42f, M.CERAMIC)
            box(W / 2, m + 0.22f, 0.5f, 0.4f, 0.82f, M.CERAMIC)
        }
        Kind.GARAGE -> if (min(W, D) >= 2.4f && max(W, D) >= 4.8f) car(W / 2, D / 2, D >= W)
        Kind.PARKING -> {
            val along = D >= W
            val span = if (along) W else D
            val n = ((span - 0.4f) / 2.7f).toInt().coerceIn(0, 6)
            if (max(W, D) >= 4.8f) for (i in 0 until n) {
                val c = 0.2f + 1.35f + i * 2.7f
                if (along) car(c, D / 2, true) else car(W / 2, c, false)
            }
        }
        Kind.GARDEN -> {
            if (min(W, D) < 1.6f) return o
            val s = min(1f, min(W, D) / 3f)
            tree(0.9f * s + 0.2f, 0.9f * s + 0.2f, s)
            if (D > 4f) tree(W - 0.9f * s - 0.2f, D - 0.9f * s - 0.2f, s * 0.85f)
            if (D > 7f) tree(W / 2, D / 2, s * 0.95f)
            if (W > 6f) tree(W - 0.9f * s - 0.2f, 0.9f * s + 0.2f, s * 0.8f)
        }
        Kind.OFFICE -> {
            val n = ((W - 0.6f) / 1.8f).toInt().coerceIn(0, 4)
            if (D < 2.4f) return o
            for (i in 0 until n) {
                val x = 0.3f + 0.9f + i * 1.8f
                box(x, m + 0.4f, 1.4f, 0.7f, 0.04f, M.OAK, 0.72f)
                box(x, m + 0.4f, 1.3f, 0.6f, 0.72f, M.DARK).also { o[o.lastIndex] = o.last().copy(w = 0.06f) }
                box(x, m + 0.15f, 0.55f, 0.03f, 0.35f, M.DARK, 0.8f)
                box(x, m + 1.05f, 0.5f, 0.5f, 0.48f, M.FABRIC2)
            }
        }
        Kind.WAREHOUSE -> {
            val along = D >= W
            val span = if (along) W else D
            val len = (if (along) D else W) - 1.6f
            if (len < 2f) return o
            val n = ((span - 0.8f) / 2.6f).toInt().coerceIn(0, 6)
            for (i in 0 until n) {
                val c = 0.4f + 0.5f + i * 2.6f
                val (x, z) = if (along) c to D / 2 else W / 2 to c
                val (w, d) = if (along) 1.0f to len else len to 1.0f
                box(x, z, w, d, 2.4f, M.STEEL)
                for (lv in 0..2) box(x, z, w * 0.92f, d * 0.92f, 0.45f, M.BOXES, 0.15f + lv * 0.8f)
            }
        }
        Kind.PRODUCTION -> {
            val along = W >= D
            val len = (if (along) W else D) - 1.6f
            if (len < 2f || min(W, D) < 2.4f) return o
            val (w, d) = if (along) len to 1.0f else 1.0f to len
            box(W / 2, D / 2, w, d, 0.85f, M.STEEL)
            box(W / 2, D / 2, w * 0.98f, d * 0.98f, 0.04f, M.DARK, 0.85f)
            val step = len / 3
            for (i in 0..2) {
                val off = -len / 2 + step * (i + 0.5f)
                val (x, z) = if (along) W / 2 + off to D / 2 - 1.2f else W / 2 - 1.2f to D / 2 + off
                box(x, z, 1.1f, 1.1f, 1.7f, M.CAR)
                box(if (along) W / 2 + off else W / 2, if (along) D / 2 else D / 2 + off, 0.45f, 0.45f, 0.35f, M.BOXES, 0.89f)
            }
        }
        Kind.PLAIN -> {}
    }
    return o.filter { it.x - it.w / 2 >= 0.05f && it.x + it.w / 2 <= W - 0.05f && it.z - it.d / 2 >= 0.05f && it.z + it.d / 2 <= D - 0.05f }
}
