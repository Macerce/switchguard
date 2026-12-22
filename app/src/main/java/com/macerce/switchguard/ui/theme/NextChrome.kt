package com.macerce.switchguard.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.macerce.switchguard.ui.tvFocusRing

/** Telefonlarda yüzen alt cam menünün listelerin son öğesini kapatmaması için alt boşluk. */
const val FLOATING_DOCK_CLEARANCE_DP = 104
val FLOATING_DOCK_CLEARANCE = FLOATING_DOCK_CLEARANCE_DP.dp

/**
 * Ekranın üst ~%65'inde geniş, yumuşak dağılımlı 3 bulutlu pastel aurora yıkaması.
 * Sert ışık halkası bırakmadan koyuda alacakaranlık derinliği, açıkta ipeksi bulut ferahlığı verir.
 */
@Composable
fun AmbientBackdrop(
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val primaryAlpha = if (dark) 0.15f else 0.10f
    val azureAlpha = if (dark) 0.09f else 0.07f
    val violetAlpha = if (dark) 0.06f else 0.05f
    val washAlpha = if (dark) 0.05f else 0.04f
    Canvas(modifier.fillMaxSize()) {
        val w = size.width.coerceAtLeast(1f)
        val h = size.height.coerceAtLeast(1f)
        // Yumuşak üst dikey tuval geçişi (üst %65 boyunca sıfıra sönümlenir).
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to accent.copy(alpha = washAlpha),
                    0.34f to next.glowAzure.copy(alpha = washAlpha * 0.55f),
                    0.65f to Color.Transparent,
                ),
                startY = 0f,
                endY = h,
            ),
        )
        // Bulut 1: ana pastel vurgu (sol üst)
        val r1 = w * 1.25f
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to accent.copy(alpha = primaryAlpha),
                    0.42f to accent.copy(alpha = primaryAlpha * 0.48f),
                    0.76f to accent.copy(alpha = primaryAlpha * 0.12f),
                    1.0f to Color.Transparent,
                ),
                center = Offset(w * 0.16f, -w * 0.12f),
                radius = r1,
            ),
        )
        // Bulut 2: yumuşak gökyüzü sisi (sağ üst)
        val r2 = w * 1.15f
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to next.glowAzure.copy(alpha = azureAlpha),
                    0.45f to next.glowAzure.copy(alpha = azureAlpha * 0.44f),
                    0.78f to next.glowAzure.copy(alpha = azureAlpha * 0.10f),
                    1.0f to Color.Transparent,
                ),
                center = Offset(w * 0.90f, h * 0.12f),
                radius = r2,
            ),
        )
        // Bulut 3: yumuşak lavanta sisi (orta-üst)
        val r3 = w * 1.10f
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to next.glowViolet.copy(alpha = violetAlpha),
                    0.46f to next.glowViolet.copy(alpha = violetAlpha * 0.42f),
                    0.80f to next.glowViolet.copy(alpha = violetAlpha * 0.10f),
                    1.0f to Color.Transparent,
                ),
                center = Offset(w * 0.52f, h * 0.30f),
                radius = r3,
            ),
        )
    }
}

/**
 * İpeksi cam zemin (dikey yumuşak geçiş) + 0.85dp fısıltı kenar çizgisi + açık temada hafif dağınık gölge.
 */
@Composable
fun Modifier.nextGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    fill: Color = LocalNextColors.current.glassFill,
    accentBorder: Color? = null,
    borderWidth: Dp = 0.85.dp,
    brush: Brush? = null,
): Modifier {
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val borderBrush = if (accentBorder != null) {
        Brush.verticalGradient(
            listOf(
                accentBorder.copy(alpha = if (dark) 0.28f else 0.24f),
                accentBorder.copy(alpha = if (dark) 0.08f else 0.06f),
            ),
        )
    } else {
        Brush.verticalGradient(listOf(next.glassBorderTop, next.glassBorderBottom))
    }
    val elevationMod = if (!dark) {
        Modifier.shadow(
            elevation = 8.dp,
            shape = shape,
            ambientColor = Color(0xFF1C3554).copy(alpha = 0.08f),
            spotColor = Color(0xFF1C3554).copy(alpha = 0.07f),
        )
    } else {
        Modifier
    }
    val surfaceMod = when {
        brush != null -> Modifier.background(brush, shape)
        fill == next.glassFill -> Modifier.background(
            Brush.verticalGradient(listOf(next.glassElevated, fill)),
            shape,
        )
        else -> Modifier.background(fill, shape)
    }
    return this
        .then(elevationMod)
        .clip(shape)
        .then(surfaceMod)
        .border(borderWidth, borderBrush, shape)
}

/**
 * SwitchGuard Next ipeksi cam kartı. [accent] verildiğinde keskin neon kenar yerine yumuşak çapraz pastel yıkama eklenir.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    accent: Color? = null,
    fill: Color? = null,
    onClick: (() -> Unit)? = null,
    brush: Brush? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val base = if (onClick != null) modifier.tvFocusRing(shape) else modifier
    val pastelWash = if (accent != null && brush == null) {
        Brush.linearGradient(
            listOf(
                accent.copy(alpha = if (dark) 0.12f else 0.08f),
                accent.copy(alpha = if (dark) 0.04f else 0.02f),
                Color.Transparent,
            ),
        )
    } else {
        null
    }
    Column(
        modifier = base
            .nextGlass(
                shape = shape,
                fill = fill ?: next.glassFill,
                accentBorder = accent,
                brush = brush,
            )
            .let { if (pastelWash != null) it.background(pastelWash, shape) else it }
            .let { if (onClick != null) it.clickable(onClick = onClick, role = Role.Button) else it },
        content = content,
    )
}

/**
 * Yumuşak inci parıltılı durum göstergesi. Yalnızca [active] true iken 2400ms sakin nefes alma halesi çalışır.
 */
@Composable
fun TelemetryBeacon(
    color: Color,
    active: Boolean,
    size: Dp = 10.dp,
    modifier: Modifier = Modifier,
) {
    val pulse = if (active) {
        val transition = rememberInfiniteTransition(label = "beacon")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "beaconPulse",
        )
        value
    } else {
        0f
    }
    val dark = LocalDarkTheme.current
    Box(
        modifier
            .size(size)
            .drawBehind {
                val r = this.size.minDimension / 2f
                val haloScale = if (active) 1.40f + 0.55f * pulse else 1.22f
                val haloAlpha = if (active) (if (dark) 0.28f else 0.22f) * (0.50f + 0.50f * pulse) else 0.12f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to color.copy(alpha = haloAlpha),
                            0.55f to color.copy(alpha = haloAlpha * 0.42f),
                            1.0f to Color.Transparent,
                        ),
                        center = center,
                        radius = r * haloScale,
                    ),
                    radius = r * haloScale,
                    center = center,
                )
                drawCircle(
                    color = color,
                    radius = r * 0.62f,
                    center = center,
                )
                if (active) {
                    drawCircle(
                        color = Color.White.copy(alpha = if (dark) 0.50f else 0.44f),
                        radius = r * 0.24f,
                        center = Offset(center.x - r * 0.14f, center.y - r * 0.14f),
                    )
                }
            },
    )
}

/**
 * 40dp yumuşak buzlu dairesel cam simge düğmesi (TV odak halkası ve erişilebilirlik dahil).
 */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    contentDescription: String?,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val animSpec = tween<Color>(durationMillis = 280, easing = FastOutSlowInEasing)
    val fill by animateColorAsState(
        targetValue = when {
            !enabled -> next.glassFill.copy(alpha = 0.50f)
            active -> scheme.primary.copy(alpha = if (dark) 0.18f else 0.12f)
            else -> next.glassElevated
        },
        animationSpec = animSpec,
        label = "glassIconFill",
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            !enabled -> scheme.outline
            active -> scheme.primary
            else -> tint
        },
        animationSpec = animSpec,
        label = "glassIconTint",
    )
    Box(
        modifier = modifier
            .tvFocusRing(CircleShape)
            .size(40.dp)
            .nextGlass(
                shape = CircleShape,
                fill = fill,
                accentBorder = if (active && enabled) scheme.primary else null,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
    }
}

/**
 * Tabular rakamlı hassas telemetri ölçüm hücresi (watt, sıcaklık, çalışma süresi, sayaç).
 */
@Composable
fun FuturisticStatPod(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    unit: String? = null,
    alignEnd: Boolean = false,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.merge(TabularStyle),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!unit.isNullOrEmpty()) {
                Spacer(Modifier.width(3.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium.merge(TabularStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = label.upperUi(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 4dp x 12dp yumuşak pastel hap çubuğu + dingin bölüm başlığı.
 */
@Composable
fun NextSectionOverline(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null,
) {
    val dark = LocalDarkTheme.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 4.dp, height = 12.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (dark) 0.82f else 0.78f),
                            accent.copy(alpha = if (dark) 0.36f else 0.40f),
                        ),
                    ),
                ),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = text.upperUi(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                letterSpacing = 0.06.em,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

/**
 * Ekranlarda ham Material3 SegmentedButton yerine geçen ipeksi pastel cam hap seçici.
 */
@Composable
fun <T> NextSegmentedBar(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    icon: (@Composable (T) -> ImageVector?)? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val trackFill = if (dark) scheme.surfaceContainerLow.copy(alpha = 0.92f) else scheme.surfaceContainer.copy(alpha = 0.86f)
    val trackBorder = Brush.verticalGradient(listOf(next.glassBorderBottom, next.glassBorderTop))
    val animSpec = tween<Color>(durationMillis = 320, easing = FastOutSlowInEasing)
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .height(42.dp)
            .clip(CircleShape)
            .background(trackFill, CircleShape)
            .border(0.85.dp, trackBorder, CircleShape)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            val pillFill by animateColorAsState(
                targetValue = when {
                    !isSelected -> Color.Transparent
                    dark -> accent.copy(alpha = 0.18f)
                    else -> scheme.surfaceContainerLowest
                },
                animationSpec = animSpec,
                label = "segFill",
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    !isSelected -> Color.Transparent
                    dark -> accent.copy(alpha = 0.34f)
                    else -> accent.copy(alpha = 0.22f)
                },
                animationSpec = animSpec,
                label = "segBorder",
            )
            val contentColor by animateColorAsState(
                targetValue = when {
                    !enabled -> scheme.outline
                    isSelected && dark -> scheme.onSurface
                    isSelected -> accent
                    else -> scheme.onSurfaceVariant
                },
                animationSpec = animSpec,
                label = "segContent",
            )
            val iconColor by animateColorAsState(
                targetValue = if (isSelected && enabled) accent else contentColor,
                animationSpec = animSpec,
                label = "segIcon",
            )
            val vec = icon?.invoke(option)
            val selectedElevation = if (!dark && isSelected) {
                Modifier.shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFF1C3554).copy(alpha = 0.08f),
                    spotColor = Color(0xFF1C3554).copy(alpha = 0.07f),
                )
            } else {
                Modifier
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .tvFocusRing(CircleShape)
                    .then(selectedElevation)
                    .clip(CircleShape)
                    .background(pillFill, CircleShape)
                    .border(0.85.dp, borderColor, CircleShape)
                    .selectable(selected = isSelected, enabled = enabled, role = Role.Tab) { onSelect(option) }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (vec != null) {
                    Icon(
                        vec,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** [FloatingNavDock] için sekme tanımı. */
@Immutable
data class DockTab(
    val id: Any,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
)

/**
 * Telefonlarda ekranın altında süzülen ipeksi cam gezinme kapsülü.
 * İçerik arkadan akabilir; alt sistem çubuğu boşluğu otomatik uygulanır.
 */
@Composable
fun FloatingNavDock(
    tabs: List<DockTab>,
    selectedId: Any,
    onSelect: (Any) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val dockShape = RoundedCornerShape(32.dp)
    val itemShape = RoundedCornerShape(26.dp)
    val animSpec = tween<Color>(durationMillis = 340, easing = FastOutSlowInEasing)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Transparent,
                        scheme.background.copy(alpha = 0.78f),
                        scheme.background.copy(alpha = 0.96f),
                    ),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (dark) 18.dp else 12.dp,
                    shape = dockShape,
                    ambientColor = if (dark) Color(0xFF060A10).copy(alpha = 0.45f) else Color(0xFF1C3554).copy(alpha = 0.10f),
                    spotColor = if (dark) Color(0xFF060A10).copy(alpha = 0.45f) else Color(0xFF1C3554).copy(alpha = 0.09f),
                )
                .clip(dockShape)
                .background(Brush.verticalGradient(listOf(next.glassElevated, next.dockFill)), dockShape)
                .border(
                    width = 0.85.dp,
                    brush = Brush.verticalGradient(listOf(next.dockBorder, next.glassBorderBottom)),
                    shape = dockShape,
                )
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = tab.id == selectedId
                val pillFill by animateColorAsState(
                    targetValue = if (selected) {
                        scheme.primary.copy(alpha = if (dark) 0.16f else 0.12f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = animSpec,
                    label = "dockPillFill",
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (selected) {
                        scheme.primary.copy(alpha = if (dark) 0.28f else 0.20f)
                    } else {
                        Color.Transparent
                    },
                    animationSpec = animSpec,
                    label = "dockPillBorder",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    animationSpec = animSpec,
                    label = "dockIconTint",
                )
                val labelTint by animateColorAsState(
                    targetValue = when {
                        selected && dark -> scheme.onSurface
                        selected -> scheme.primary
                        else -> scheme.onSurfaceVariant
                    },
                    animationSpec = animSpec,
                    label = "dockLabelTint",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusRing(itemShape, inside = true)
                        .clip(itemShape)
                        .background(pillFill, itemShape)
                        .border(0.85.dp, pillBorder, itemShape)
                        .selectable(selected = selected, role = Role.Tab) { onSelect(tab.id) }
                        .padding(horizontal = 4.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(22.dp),
                        )
                        if (tab.badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .offset(x = 4.dp, y = (-4).dp)
                                    .widthIn(min = 17.dp)
                                    .height(16.dp)
                                    .clip(CircleShape)
                                    .background(Brand.alarm)
                                    .border(1.dp, next.dockFill, CircleShape)
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (tab.badgeCount > 99) "99+" else tab.badgeCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.merge(TabularStyle).copy(
                                        fontSize = 9.5.sp,
                                        lineHeight = 11.sp,
                                        letterSpacing = 0.em,
                                    ),
                                    color = Brand.onAlarm,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    DockTabLabel(text = tab.label, color = labelTint, selected = selected)
                }
            }
        }
    }
}

@Composable
private fun DockTabLabel(text: String, color: Color, selected: Boolean) {
    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = 0.01.em,
        ),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.5.sp, maxFontSize = 11.sp, stepSize = 0.5.sp),
    )
}

/** Uygulama diline göre büyük harf: Türkçede i → İ ("CİHAZ"; dilsiz uppercase() "CIHAZ" yazıyordu). */
@Composable
fun String.upperUi(): String = uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0])
