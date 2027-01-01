package com.macerce.switchguard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.macerce.switchguard.desktop.ui.GlassIconButton
import com.macerce.switchguard.desktop.ui.LocalDarkTheme
import com.macerce.switchguard.desktop.ui.LocalNextColors
import com.macerce.switchguard.desktop.ui.TabularStyle
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Sıcak ışık tonları (kısık → tam). */
private val WarmLow = Color(0xFFFFB45A)
private val WarmHigh = Color(0xFFFFE9B0)

/**
 * Dimmer panosu: dikey, yuvarlak köşeli bir ışık sütunu. Yukarı/aşağı sürüklemek parlaklığı değiştirir (dolgu
 * yaylanarak izler), bırakınca [onLevel] bir kez çağrılır; dokunmak [onToggle]. Açıkken dolgu sıcak ışık geçişiyle
 * dolar ve çevresinde seviyeyle artan yumuşak bir parıltı olur; kapalıyken sönük.
 */
@Composable
fun BrightnessPanel(
    level: Int, on: Boolean, enabled: Boolean, label: String,
    onLevel: (Int) -> Unit, onToggle: () -> Unit,
    width: Dp = 132.dp, height: Dp = 300.dp,
    /** Boş kısmın rengi; marka geçişli kartın üstünde yarı saydam koyu verilir. */
    trackColor: Color? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var local by remember(level) { mutableFloatStateOf(level.coerceIn(1, 100) / 100f) }
    val shownFraction = if (on || dragging) local else 0f
    val fill by animateFloatAsState(
        shownFraction, if (dragging) spring(stiffness = Spring.StiffnessHigh) else spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "dim-fill",
    )
    val glow by animateFloatAsState(if (on) 0.25f + 0.75f * local else 0f, tween(450), label = "dim-glow")
    val iconScale by animateFloatAsState(if (on) 0.9f + 0.35f * local else 0.85f, spring(dampingRatio = 0.55f), label = "dim-icon")
    val track = trackColor ?: MaterialTheme.colorScheme.surfaceVariant
    val shape = RoundedCornerShape(40.dp)
    val latestLevel by rememberUpdatedState(onLevel)
    val latestToggle by rememberUpdatedState(onToggle)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(width, height)
                .shadow((24 * glow).dp, shape, ambientColor = WarmLow, spotColor = WarmLow)
                .clip(shape).background(track)
                .border(
                    1.dp,
                    Brush.verticalGradient(listOf(LocalNextColors.current.glassBorderTop, LocalNextColors.current.glassBorderBottom)),
                    shape,
                )
                .semantics { contentDescription = "$label ${(local * 100).roundToInt()}%" }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { latestToggle() }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = { dragging = false; latestLevel((local * 100).roundToInt().coerceIn(1, 100)) },
                        onDragCancel = { dragging = false },
                    ) { _, dy -> local = (local - dy / size.height).coerceIn(0.01f, 1f) }
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Dolgu: alttan yukarı, seviyeye göre koyulaşan sıcak ışık.
            Box(
                Modifier.fillMaxWidth().fillMaxHeight(fill).background(
                    Brush.verticalGradient(listOf(lerp(WarmLow, WarmHigh, fill), WarmLow.copy(alpha = 0.95f))),
                ),
            )
            Column(Modifier.fillMaxSize().padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceBetween) {
                Icon(
                    Icons.Rounded.LightMode, null, Modifier.size(34.dp).scale(iconScale),
                    tint = if (on && fill > 0.82f) Color(0xFF5A3A00) else if (on) WarmHigh else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val textColor = if (on && fill > 0.18f) Color(0xFF3D2600) else MaterialTheme.colorScheme.onSurface
                AnimatedContent(
                    targetState = if (on || dragging) "${(local * 100).roundToInt()}%" else "—",
                    transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(120)) }, label = "dim-text",
                ) { t -> Text(t, fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = textColor, style = androidx.compose.material3.LocalTextStyle.current.merge(TabularStyle)) }
            }
        }
    }
}

/** Kip rengi (termostat halkası ve tutamaç). */
fun hvacColor(mode: String?): Color = when (mode) {
    "heat" -> Color(0xFFFF7A3D)
    "cool" -> Color(0xFF3D9BFF)
    "heat_cool", "auto" -> Color(0xFF1FC8A0)
    "dry" -> Color(0xFFE0B341)
    "fan_only" -> Color(0xFF9AA7B5)
    else -> Color(0xFF7D8590)
}

/**
 * Termostat kadranı: 270°'lik halka, soğuktan sıcağa renk geçişi; tutamaç sürüklenince ya da −/+ ile hedef değişir.
 * Hedef sayı kayarak değişir; değişiklik bittikten [settleMs] sonra [onTarget] bir kez çağrılır (her adımda komut
 * gitmez). [current]: oda sıcaklığı (varsa küçük yazılır).
 */
@Composable
fun ThermostatDial(
    target: Double, min: Double, max: Double, step: Double, current: Double?, mode: String?, unit: String,
    enabled: Boolean, onTarget: (Double) -> Unit, size: Dp = 260.dp, settleMs: Long = 700,
) {
    val lo = min.coerceAtMost(max - step)
    var value by remember(target) { mutableFloatStateOf(target.coerceIn(lo, max).toFloat()) }
    var changed by remember { mutableIntStateOf(0) }
    val latest by rememberUpdatedState(onTarget)
    LaunchedEffect(changed) {
        if (changed == 0) return@LaunchedEffect
        delay(settleMs)
        latest(value.toDouble())
    }
    fun snap(v: Double): Float = (Math.round((v - lo) / step) * step + lo).coerceIn(lo, max).toFloat()
    val fraction = ((value - lo) / (max - lo)).toFloat().coerceIn(0f, 1f)
    val animFraction by animateFloatAsState(fraction, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow), label = "dial")
    val accent by animateColorAsState(hvacColor(mode), tween(500), label = "dial-color")
    val dark = LocalDarkTheme.current
    // Gömülü cam kanal: koyuda obsidiyen, açıkta porselen; ilerleme halkası her iki temada belirgin.
    val track = if (dark) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh
    val onSurface = MaterialTheme.colorScheme.onSurface
    val haloAlpha = if (dark) 0.20f else 0.10f
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(enabled, lo, max, step) {
                    if (!enabled) return@pointerInput
                    fun update(p: Offset) {
                        val c = Offset(this.size.width / 2f, this.size.height / 2f)
                        val deg = (Math.toDegrees(atan2((p.y - c.y).toDouble(), (p.x - c.x).toDouble())) + 360) % 360
                        var rel = (deg - 135 + 360) % 360
                        if (rel > 270) rel = if (rel > 315) 0.0 else 270.0
                        value = snap(lo + rel / 270.0 * (max - lo))
                    }
                    detectDragGestures(onDragStart = { update(it) }, onDragEnd = { changed++ }) { change, _ -> update(change.position) }
                },
            ) {
                val stroke = 22.dp.toPx()
                val inset = stroke / 2 + 14.dp.toPx()
                val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
                val topLeft = Offset(inset, inset)
                // Kadranın merkezinde kip renginde yumuşak radyal parıltı.
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(accent.copy(alpha = haloAlpha), Color.Transparent),
                        center = center, radius = arcSize.width / 2,
                    ),
                    radius = arcSize.width / 2, center = center,
                )
                drawArc(track, 135f, 270f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                // Soğuk → sıcak geçiş, kadranın başladığı açıya döndürülmüş.
                val sweep = Brush.sweepGradient(
                    0f to Color(0xFF3D9BFF), 0.375f to Color(0xFF1FC8A0), 0.75f to Color(0xFFFF7A3D), 1f to Color(0xFF3D9BFF),
                )
                rotate(135f) { drawArc(sweep, 0f, 270f * animFraction, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round)) }
                // Oda sıcaklığı işareti
                current?.let { cur ->
                    val f = ((cur - lo) / (max - lo)).toFloat().coerceIn(0f, 1f)
                    val a = (135 + 270 * f) * PI / 180
                    val r = arcSize.width / 2
                    val c = center
                    drawCircle(onSurface.copy(alpha = 0.55f), 4.dp.toPx(), Offset(c.x + (r * cos(a)).toFloat(), c.y + (r * sin(a)).toFloat()))
                }
                // Tutamaç: parıltı + beyaz çekirdek
                val a = (135 + 270 * animFraction) * PI / 180
                val r = arcSize.width / 2
                val p = Offset(center.x + (r * cos(a)).toFloat(), center.y + (r * sin(a)).toFloat())
                drawCircle(accent.copy(alpha = 0.28f), stroke * 1.15f, p)
                drawCircle(Color.White, stroke * 0.62f, p)
                drawCircle(accent, stroke * 0.36f, p)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AnimatedContent(
                    targetState = value,
                    transitionSpec = {
                        val up = targetState > initialState
                        (slideInVertically { if (up) it / 2 else -it / 2 } + fadeIn(tween(160))) togetherWith
                            (slideOutVertically { if (up) -it / 2 else it / 2 } + fadeOut(tween(120)))
                    },
                    label = "dial-value",
                ) { v ->
                    Text(formatTemp(v.toDouble(), step), fontSize = 52.sp, fontWeight = FontWeight.Light, color = onSurface, style = androidx.compose.material3.LocalTextStyle.current.merge(TabularStyle))
                }
                Text(unit, style = MaterialTheme.typography.titleMedium, color = accent)
                current?.let { Text("⌂ ${formatTemp(it, 0.1)}$unit", style = MaterialTheme.typography.bodyMedium.merge(TabularStyle), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            // −/+ kadranın alttaki açıklığında.
            Row(Modifier.align(Alignment.BottomCenter), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(
                    onClick = { value = snap(value - step); changed++ },
                    contentDescription = "−",
                    icon = Icons.Rounded.Remove,
                    enabled = enabled && value > lo,
                )
                GlassIconButton(
                    onClick = { value = snap(value + step); changed++ },
                    contentDescription = "+",
                    icon = Icons.Rounded.Add,
                    enabled = enabled && value < max,
                )
            }
        }
    }
}

private fun formatTemp(v: Double, step: Double): String =
    if (step >= 1.0) v.roundToInt().toString() else String.format(java.util.Locale.getDefault(), "%.1f", Math.round(v * 10) / 10.0)

/** Kip seçimi: renkli, seçili olan dolgulu. */
@Composable
fun HvacModes(modes: List<String>, selected: String?, label: (String) -> String, enabled: Boolean, onMode: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        modes.forEach { m ->
            ChoicePill(label(m), selected = m == selected, onClick = { if (enabled) onMode(m) }, accent = hvacColor(m), enabled = enabled)
        }
    }
}
