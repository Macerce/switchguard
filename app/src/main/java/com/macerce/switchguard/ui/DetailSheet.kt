package com.macerce.switchguard.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R
import com.macerce.switchguard.ui.theme.GlassIconButton
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.LocalNextColors
import kotlinx.coroutines.launch

/**
 * Ana ekrandan açılan cihaz sayfası için alt sayfa: aşağıdan yaylı kayarak gelir, arkadaki liste
 * kararır ve (Android 12+) bulanıklaşır. Tutamaktan ya da içerik en üstteyken aşağı çekilerek,
 * karartılmış alana dokunarak, Geri ile ya da kapat düğmesiyle kapanır.
 */
@Stable
class DetailSheetState {
    /** 0 = kapalı, 1 = tam açık. Arka plan efektleri yalnız çizim aşamasında okur. */
    var progress by mutableFloatStateOf(0f)
        internal set
}

@Composable
fun rememberDetailSheetState() = remember { DetailSheetState() }

/** Alt sayfa açıkken arkadaki içerik: hafif küçülür ve bulanıklaşır (bulanıklık Android 12+). */
fun Modifier.behindSheet(vararg states: DetailSheetState): Modifier = graphicsLayer {
    val p = states.maxOf { it.progress }
    if (p <= 0f) return@graphicsLayer
    val s = 1f - 0.04f * p
    scaleX = s; scaleY = s
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val r = 14.dp.toPx() * p
        renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Decal) else null
    }
}

private val EnterSpring = spring<Float>(dampingRatio = 0.92f, stiffness = Spring.StiffnessLow)
private val ExitTween = tween<Float>(durationMillis = 260, easing = CubicBezierEasing(0.32f, 0f, 0.67f, 1f))

@Composable
fun DetailSheet(
    deviceId: String?,
    state: DetailSheetState,
    onDismiss: () -> Unit,
    content: @Composable (id: String, onClose: () -> Unit) -> Unit,
) {
    // Kapanış animasyonu sürerken içerik son cihazla çizilmeye devam eder.
    var shownId by remember { mutableStateOf<String?>(null) }
    if (deviceId != null && shownId == null) shownId = deviceId
    val id = shownId ?: return

    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val scheme = MaterialTheme.colorScheme

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val full = with(LocalDensity.current) { maxHeight.toPx() }
        val offset = remember { Animatable(full) }
        val scope = rememberCoroutineScope()
        var closing by remember { mutableStateOf(false) }

        fun update() { state.progress = (1f - offset.value / full).coerceIn(0f, 1f) }

        fun close(userGesture: Boolean) {
            if (closing) return
            closing = true
            scope.launch {
                offset.animateTo(full, ExitTween) { update() }
                state.progress = 0f
                shownId = null
                if (userGesture) onDismiss()
            }
        }

        fun settle(velocity: Float) {
            if (offset.value > full * 0.28f || velocity > 1800f) close(userGesture = true)
            else scope.launch { offset.animateTo(0f, EnterSpring, initialVelocity = velocity) { update() } }
        }

        LaunchedEffect(deviceId) {
            if (deviceId != null) {
                shownId = deviceId
                closing = false
                offset.animateTo(0f, EnterSpring) { update() }
            } else close(userGesture = false)
        }

        BackHandler(enabled = !closing) { close(userGesture = true) }

        // İçerik en üstteyken aşağı çekiş sayfayı indirir; sayfa inikken yukarı çekiş önce sayfayı kaldırır.
        val nested = remember(full) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (available.y < 0 && offset.value > 0f && source == NestedScrollSource.UserInput) {
                        val used = maxOf(available.y, -offset.value)
                        scope.launch { offset.snapTo(offset.value + used); update() }
                        return Offset(0f, used)
                    }
                    return Offset.Zero
                }
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (available.y > 0 && source == NestedScrollSource.UserInput) {
                        scope.launch { offset.snapTo(offset.value + available.y); update() }
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }
                override suspend fun onPreFling(available: Velocity): Velocity {
                    if (offset.value > 0f && !closing) { settle(available.y); return available }
                    return Velocity.Zero
                }
            }
        }

        // Karartma: dokununca kapanır, alttaki listeye dokunuş geçmez.
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = state.progress }
                .background(Color(0xFF0A1018).copy(alpha = 0.34f))
                .pointerInput(Unit) { detectTapGestures { close(userGesture = true) } },
        )

        val shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
        val topRim = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f to next.glassBorderTop,
                0.08f to next.glassBorderBottom,
                0.22f to Color.Transparent,
            ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 36.dp)
                .graphicsLayer { translationY = offset.value },
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier
                    .readableWidth()
                    .fillMaxSize()
                    .shadow(
                        elevation = if (dark) 22.dp else 18.dp,
                        shape = shape,
                        clip = false,
                        ambientColor = if (dark) Color(0xFF060A10).copy(alpha = 0.50f) else Color(0xFF1C3554).copy(alpha = 0.14f),
                        spotColor = if (dark) Color(0xFF060A10).copy(alpha = 0.45f) else Color(0xFF1C3554).copy(alpha = 0.12f),
                    )
                    .clip(shape)
                    .background(scheme.background, shape)
                    .border(0.85.dp, topRim, shape)
                    // Boş alanlara dokunuş karartmaya düşmesin.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .nestedScroll(nested),
            ) {
                content(id) { close(userGesture = true) }
                // Tutamak: üst şerit sürüklenerek sayfa indirilir.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .draggable(
                            orientation = Orientation.Vertical,
                            state = rememberDraggableState { d ->
                                scope.launch { offset.snapTo((offset.value + d).coerceAtLeast(0f)); update() }
                            },
                            onDragStopped = { v -> settle(v) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(width = 40.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        scheme.onSurfaceVariant.copy(alpha = 0.16f),
                                        scheme.onSurfaceVariant.copy(alpha = if (dark) 0.40f else 0.32f),
                                        scheme.onSurfaceVariant.copy(alpha = 0.16f),
                                    ),
                                ),
                            ),
                    )
                }
            }
        }
    }
}

/** Alt sayfa başlığındaki buzlu cam kapat düğmesi. */
@Composable
fun SheetCloseButton(onClose: () -> Unit, modifier: Modifier = Modifier) {
    GlassIconButton(
        onClick = onClose,
        contentDescription = stringResource(R.string.action_close),
        icon = Icons.Rounded.Close,
        modifier = modifier,
    )
}
