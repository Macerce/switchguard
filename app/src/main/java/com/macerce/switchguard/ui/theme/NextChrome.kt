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
 * Ekranın üst kısmında hafif, GPU dostu radyal telemetri parıltısı.
 * Koyu temada obsidiyene derinlik, açık temada porselene ferahlık katar.
 */
@Composable
fun AmbientBackdrop(
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val primaryAlpha = if (dark) 0.14f else 0.07f
    val secondaryAlpha = if (dark) 0.07f else 0.04f
    Canvas(modifier.fillMaxSize()) {
        val primaryRadius = size.width.coerceAtLeast(1f) * 0.92f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    accent.copy(alpha = primaryAlpha),
                    accent.copy(alpha = primaryAlpha * 0.35f),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.22f, -size.width * 0.08f),
                radius = primaryRadius,
            ),
        )
        val secondaryRadius = size.width.coerceAtLeast(1f) * 0.78f
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    next.glowAzure.copy(alpha = secondaryAlpha),
                    Color.Transparent,
                ),
                center = Offset(size.width * 0.88f, size.width * 0.12f),
                radius = secondaryRadius,
            ),
        )
    }
}

/**
 * Yarı saydam buzlu zemin + üstten alta ışıklı 1dp kenar çizgisi (obsidiyen / porselen cam dili).
 */
@Composable
fun Modifier.nextGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    fill: Color = LocalNextColors.current.glassFill,
    accentBorder: Color? = null,
    borderWidth: Dp = 1.dp,
): Modifier {
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val borderBrush = if (accentBorder != null) {
        Brush.verticalGradient(
            listOf(
                accentBorder.copy(alpha = if (dark) 0.58f else 0.46f),
                accentBorder.copy(alpha = if (dark) 0.16f else 0.14f),
            ),
        )
    } else {
        Brush.verticalGradient(listOf(next.glassBorderTop, next.glassBorderBottom))
    }
    return this
        .clip(shape)
        .background(fill, shape)
        .border(borderWidth, borderBrush, shape)
}

/**
 * SwitchGuard Next cam kartı. [accent] verildiğinde ince kenar çizgisi o vurgu renginde ışıldar.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    accent: Color? = null,
    fill: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val next = LocalNextColors.current
    val base = if (onClick != null) modifier.tvFocusRing(shape) else modifier
    Column(
        modifier = base
            .nextGlass(shape = shape, fill = fill ?: next.glassFill, accentBorder = accent)
            .let { if (onClick != null) it.clickable(onClick = onClick, role = Role.Button) else it },
        content = content,
    )
}

/**
 * Hassas LED çekirdek + dış hale göstergesi. Yalnızca [active] true iken sakin bir nefes alma efekti çalışır.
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
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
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
                val haloScale = if (active) 1.35f + 0.55f * pulse else 1.25f
                val haloAlpha = if (active) (if (dark) 0.36f else 0.28f) * (0.55f + 0.45f * pulse) else 0.16f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = haloAlpha), Color.Transparent),
                        center = center,
                        radius = r * haloScale,
                    ),
                    radius = r * haloScale,
                    center = center,
                )
                drawCircle(
                    color = color,
                    radius = r * 0.64f,
                    center = center,
                )
                if (active) {
                    drawCircle(
                        color = Color.White.copy(alpha = if (dark) 0.55f else 0.42f),
                        radius = r * 0.24f,
                        center = Offset(center.x - r * 0.14f, center.y - r * 0.14f),
                    )
                }
            },
    )
}

/**
 * 40dp buzlu dairesel cam simge düğmesi (TV odak halkası ve erişilebilirlik dahil).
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
    val fill by animateColorAsState(
        targetValue = when {
            !enabled -> next.glassFill.copy(alpha = 0.45f)
            active -> scheme.primary.copy(alpha = if (dark) 0.22f else 0.14f)
            else -> next.glassElevated
        },
        label = "glassIconFill",
    )
    val iconTint = when {
        !enabled -> scheme.outline
        active -> scheme.primary
        else -> tint
    }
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
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * 3dp x 14dp ışıklı dikey vurgu çubuğu + aralıklı büyük harf bölüm başlığı.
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
                .size(width = 3.dp, height = 14.dp)
                .drawBehind {
                    if (dark) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(accent.copy(alpha = 0.42f), Color.Transparent),
                                center = center,
                                radius = size.height * 0.9f,
                            ),
                            radius = size.height * 0.9f,
                            center = center,
                        )
                    }
                }
                .clip(RoundedCornerShape(2.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(accent, accent.copy(alpha = if (dark) 0.48f else 0.65f)),
                    ),
                ),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                letterSpacing = 0.08.em,
                fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
 * Ekranlarda ham Material3 SegmentedButton yerine geçen fütüristik cam hap seçici.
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
    val trackFill = if (dark) scheme.surfaceContainerLowest.copy(alpha = 0.88f) else scheme.surfaceContainer.copy(alpha = 0.88f)
    val trackBorder = Brush.verticalGradient(listOf(next.glassBorderBottom, next.glassBorderTop))
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .height(42.dp)
            .clip(CircleShape)
            .background(trackFill, CircleShape)
            .border(1.dp, trackBorder, CircleShape)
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
                    dark -> accent.copy(alpha = 0.22f)
                    else -> scheme.surfaceContainerLowest
                },
                label = "segFill",
            )
            val borderColor by animateColorAsState(
                targetValue = when {
                    !isSelected -> Color.Transparent
                    dark -> accent.copy(alpha = 0.65f)
                    else -> accent.copy(alpha = 0.45f)
                },
                label = "segBorder",
            )
            val contentColor = when {
                !enabled -> scheme.outline
                isSelected && dark -> scheme.onSurface
                isSelected -> accent
                else -> scheme.onSurfaceVariant
            }
            val vec = icon?.invoke(option)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .tvFocusRing(CircleShape)
                    .clip(CircleShape)
                    .background(pillFill, CircleShape)
                    .border(1.dp, borderColor, CircleShape)
                    .selectable(selected = isSelected, enabled = enabled, role = Role.Tab) { onSelect(option) }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (vec != null) {
                    Icon(
                        vec,
                        contentDescription = null,
                        tint = if (isSelected && enabled) accent else contentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                }
                Text(
                    text = label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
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
 * Telefonlarda ekranın altında süzülen fütüristik cam gezinme kapsülü.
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
    val dockShape = RoundedCornerShape(30.dp)
    val itemShape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Transparent,
                        scheme.background.copy(alpha = 0.72f),
                        scheme.background.copy(alpha = 0.94f),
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
                    elevation = if (dark) 20.dp else 14.dp,
                    shape = dockShape,
                    ambientColor = if (dark) Color.Black else Color(0xFF0D253F).copy(alpha = 0.22f),
                    spotColor = if (dark) next.glowPrimary.copy(alpha = 0.25f) else Color(0xFF0D253F).copy(alpha = 0.22f),
                )
                .clip(dockShape)
                .background(next.dockFill, dockShape)
                .border(
                    width = 1.dp,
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
                        scheme.primary.copy(alpha = if (dark) 0.19f else 0.13f)
                    } else {
                        Color.Transparent
                    },
                    label = "dockPillFill",
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (selected) {
                        scheme.primary.copy(alpha = if (dark) 0.48f else 0.34f)
                    } else {
                        Color.Transparent
                    },
                    label = "dockPillBorder",
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) scheme.primary else scheme.onSurfaceVariant,
                    label = "dockIconTint",
                )
                val labelTint by animateColorAsState(
                    targetValue = when {
                        selected && dark -> scheme.onSurface
                        selected -> scheme.primary
                        else -> scheme.onSurfaceVariant
                    },
                    label = "dockLabelTint",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusRing(itemShape, inside = true)
                        .clip(itemShape)
                        .background(pillFill, itemShape)
                        .border(1.dp, pillBorder, itemShape)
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
