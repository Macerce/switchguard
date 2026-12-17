package com.macerce.switchguard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.macerce.switchguard.R
import com.macerce.switchguard.core.DeviceKind
import com.macerce.switchguard.data.ConnState
import com.macerce.switchguard.ui.theme.Brand
import com.macerce.switchguard.ui.theme.GlassIconButton
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.NextSectionOverline
import com.macerce.switchguard.ui.theme.StatusColors
import com.macerce.switchguard.ui.theme.TelemetryBeacon
import com.macerce.switchguard.ui.theme.nextGlass

/** Sekme ekranlarının üst çubuğu: büyük, net başlık; saydam zemin üstteki telemetri parıltısını gösterir. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    /** Alt sayfalarda (geri oku olan) başlık bir boy küçük. */
    small: Boolean = false,
    insets: androidx.compose.foundation.layout.WindowInsets = TopAppBarDefaults.windowInsets,
) {
    TopAppBar(
        title = {
            Text(
                title,
                style = if (small) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier,
        navigationIcon = navigationIcon,
        actions = actions,
        windowInsets = insets,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = LocalNextColors.current.dockFill,
        ),
    )
}

/** Bölüm başlığı: ışıklı dikey vurgu çubuğu + aralıklı büyük harf telemetri başlığı. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    NextSectionOverline(
        text = text,
        modifier = modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** Yuvarlatılmış ipeksi cam kart içinde gruplanmış satırlar. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, horizontalPadding: Int = 16, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding.dp)
            .nextGlass(shape = RoundedCornerShape(24.dp)),
    ) {
        content()
    }
}

/** Yuvarlak cam zemin üzerinde simge. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, background: Color, size: Int = 44) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(background, CircleShape)
            .border(0.8.dp, tint.copy(alpha = 0.18f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.54).dp))
    }
}

/** Renkli telemetri LED noktası + metin. */
@Composable
fun StatusDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TelemetryBeacon(color = color, active = color == StatusColors.online, size = 10.dp)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun OnlineDot(online: Boolean) = StatusDot(
    if (online) StatusColors.online else StatusColors.offline,
    stringResource(if (online) R.string.label_online_title else R.string.label_offline_title),
)

fun connColor(state: ConnState): Color = when (state) {
    ConnState.LIVE -> StatusColors.online
    ConnState.POLLING, ConnState.CONNECTING -> StatusColors.warning
    ConnState.STOPPED -> Color.Gray
    else -> StatusColors.offline
}

fun connTitle(state: ConnState): Int = when (state) {
    ConnState.LIVE -> R.string.state_live_title
    ConnState.POLLING -> R.string.state_polling_title
    ConnState.CONNECTING -> R.string.state_connecting
    ConnState.NO_INTERNET -> R.string.state_no_internet
    ConnState.AUTH_ERROR -> R.string.state_auth_error
    ConnState.ERROR -> R.string.state_error
    ConnState.STOPPED -> R.string.state_stopped
}

/** Kart içinde iki satırlık bilgi: başlık + açıklama, solda simge, sağda isteğe bağlı içerik. */
@Composable
fun InfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        Modifier
            .tvFocusRing(RoundedCornerShape(14.dp), inside = true)
            .then(modifier)
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

/**
 * Açık cihazın durum rengi (pastel-parıltılı palet; ana ekranda ve bekleme panosunda aynı):
 * ışık/priz yumuşak altın, su ve soğutma gökyüzü sisi, hava su mavisi, ısıtma şeftali, kapı lavanta.
 */
fun DeviceKind.onColor(): Color = when (this) {
    DeviceKind.WATER, DeviceKind.COLD -> Color(0xFF6EB8EE)
    DeviceKind.AIR -> Color(0xFF6CD2DA)
    DeviceKind.HEAT -> Color(0xFFEEA468)
    DeviceKind.DOOR -> Color(0xFFB99BEF)
    else -> Color(0xFFECC36F)
}

/** Ayarlar menüsündeki kategori satırının simge kutusu renkleri (pastel-dingin açık/koyu çiftler). */
enum class Hue(val light: Color, val dark: Color) {
    TEAL(Color(0xFF2B8E82), Color(0xFF74D7C5)),
    BLUE(Color(0xFF467EC2), Color(0xFF8AB9EE)),
    INDIGO(Color(0xFF5D66CA), Color(0xFF9EA6F2)),
    PURPLE(Color(0xFF7E5AC7), Color(0xFFB8AAEE)),
    RED(Color(0xFFCC4B5C), Color(0xFFEE838D)),
    ORANGE(Color(0xFFD16D3C), Color(0xFFF0A27A)),
    AMBER(Color(0xFFA86A28), Color(0xFFE9BA77)),
    GREEN(Color(0xFF2E956C), Color(0xFF6ED4AA)),
    SLATE(Color(0xFF586E82), Color(0xFF9CB0C4)),
}

/** İpeksi yarı saydam pastel kare (squircle) içinde kategori simgesi. */
@Composable
fun HueIcon(icon: ImageVector, hue: Hue, size: Dp = 36.dp) {
    val dark = LocalDarkTheme.current
    val tint = if (dark) hue.dark else hue.light
    val shape = RoundedCornerShape(size * 0.34f)
    val fillBrush = Brush.verticalGradient(
        listOf(
            tint.copy(alpha = if (dark) 0.18f else 0.14f),
            tint.copy(alpha = if (dark) 0.10f else 0.08f),
        ),
    )
    val borderBrush = Brush.verticalGradient(
        listOf(
            tint.copy(alpha = 0.24f),
            tint.copy(alpha = 0.06f),
        ),
    )
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(fillBrush, shape)
            .border(0.8.dp, borderBrush, shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.56f))
    }
}

/**
 * Menü satırı: ışıklı cam simge, başlık, kısa durum özeti ve sağda ok (ya da [trailing]).
 * [warning] doluysa özetin yerine uyarı rengiyle o yazılır (ör. "2 izin eksik").
 */
@Composable
fun MenuRow(
    icon: ImageVector,
    hue: Hue,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    warning: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier
            .tvFocusRing(RoundedCornerShape(16.dp), inside = true)
            .clickable(onClick = onClick, role = Role.Button)
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HueIcon(icon, hue)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val line = warning ?: summary
            if (line != null) {
                val warnColor = if (LocalDarkTheme.current) StatusColors.warning else Hue.AMBER.light
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (warning != null) warnColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) trailing()
        else Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
    }
}

/** Cihaz türünün simgesi. */
fun DeviceKind.icon(): ImageVector = when (this) {
    DeviceKind.LIGHT -> Icons.Rounded.Lightbulb
    DeviceKind.WATER -> Icons.Rounded.WaterDrop
    DeviceKind.COLD -> Icons.Rounded.AcUnit
    DeviceKind.AIR -> Icons.Rounded.Air
    DeviceKind.HEAT -> Icons.Rounded.LocalFireDepartment
    DeviceKind.DOOR -> Icons.Rounded.DoorFront
    DeviceKind.PLUG -> Icons.Rounded.Power
    DeviceKind.RELAYS -> Icons.Rounded.ElectricalServices
    DeviceKind.SWITCH -> Icons.Rounded.PowerSettingsNew
    DeviceKind.GROUP -> Icons.Rounded.Workspaces
    DeviceKind.CATEGORY -> Icons.AutoMirrored.Rounded.Label
    DeviceKind.SENSOR -> Icons.Rounded.Thermostat
    DeviceKind.PRINTER -> Icons.Rounded.Print
    DeviceKind.HUB -> Icons.Rounded.Router
}

/**
 * İpeksi güç küresi. Açıkken çapraz pastel geçişli çekirdek ve yumuşak radyal hale (marka rengi ya da [onBrand] zeminde beyaz),
 * kapalıyken buzlu cam çerçeve. İstek sürerken çevresinde ilerleme halkası döner; basış yok sayılır.
 */
@Composable
fun PowerButton(
    on: Boolean,
    busy: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    onBrand: Boolean = false,
    label: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val animSpec = tween<Color>(durationMillis = 380, easing = FastOutSlowInEasing)
    val fillStart by animateColorAsState(
        when {
            !enabled -> Color.Transparent
            on && onBrand -> Color.White
            on -> scheme.primary
            onBrand -> Color.White.copy(alpha = 0.20f)
            else -> next.glassElevated
        },
        animationSpec = animSpec,
        label = "powerFillStart",
    )
    val fillEnd by animateColorAsState(
        when {
            !enabled -> Color.Transparent
            on && onBrand -> Color(0xFFEEF6F7)
            on -> lerp(scheme.primary, scheme.secondary, 0.36f)
            onBrand -> Color.White.copy(alpha = 0.12f)
            else -> next.glassFill
        },
        animationSpec = animSpec,
        label = "powerFillEnd",
    )
    val tint by animateColorAsState(
        when {
            !enabled -> scheme.outline
            on && onBrand -> Brand.deep
            on -> scheme.onPrimary
            onBrand -> Color.White
            else -> scheme.onSurfaceVariant
        },
        animationSpec = animSpec,
        label = "powerTint",
    )
    val haloAlpha by animateFloatAsState(
        targetValue = if (on && enabled) (if (dark) 0.28f else 0.18f) else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "powerHalo",
    )
    val borderBrush = when {
        !enabled -> Brush.verticalGradient(listOf(scheme.outlineVariant, scheme.outlineVariant))
        on && onBrand -> Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.55f)))
        on -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.34f else 0.28f),
                scheme.primary.copy(alpha = 0.14f),
            ),
        )
        onBrand -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.44f), Color.White.copy(alpha = 0.16f)))
        else -> Brush.verticalGradient(listOf(next.glassBorderTop, next.glassBorderBottom))
    }
    val glowColor = if (onBrand) Color.White else scheme.primary
    val stateText = stringResource(if (on) R.string.label_on else R.string.label_off)
    val description = label ?: stringResource(R.string.power)
    Box(
        modifier
            .tvFocusRing(CircleShape)
            .size(size)
            .drawBehind {
                if (haloAlpha > 0.005f) {
                    val haloRadius = this.size.minDimension * 0.78f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to glowColor.copy(alpha = haloAlpha),
                                0.55f to glowColor.copy(alpha = haloAlpha * 0.38f),
                                1.0f to Color.Transparent,
                            ),
                            center = center,
                            radius = haloRadius,
                        ),
                        radius = haloRadius,
                        center = center,
                    )
                }
            }
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(fillStart, fillEnd)), CircleShape)
            .border(0.85.dp, borderBrush, CircleShape)
            .clickable(enabled = enabled, role = Role.Switch) { if (!busy) onToggle(!on) }
            .semantics {
                contentDescription = description
                stateDescription = stateText
            },
        contentAlignment = Alignment.Center,
    ) {
        if (label != null && size >= 56.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.PowerSettingsNew, null, tint = tint, modifier = Modifier.size(size * 0.34f))
                Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Icon(Icons.Rounded.PowerSettingsNew, null, tint = tint, modifier = Modifier.size(size * 0.5f))
        }
        if (busy) {
            CircularProgressIndicator(
                Modifier.size(size - 4.dp),
                strokeWidth = 2.dp,
                color = when {
                    onBrand && on -> Brand.deep
                    onBrand -> Color.White
                    on && enabled -> scheme.onPrimary
                    else -> scheme.primary
                },
            )
        }
    }
}

/** Alt sayfaların buzlu cam geri düğmesi. */
@Composable
fun BackButton(onBack: () -> Unit) {
    GlassIconButton(
        onClick = onBack,
        contentDescription = stringResource(R.string.action_back),
        icon = Icons.AutoMirrored.Rounded.ArrowBack,
        modifier = Modifier.padding(start = 8.dp),
    )
}

/** Kart içindeki satırların ince fısıltı ayracı. */
@Composable
fun RowDivider(inset: Dp = 56.dp) = HorizontalDivider(
    Modifier.padding(start = inset),
    thickness = 0.8.dp,
    color = LocalNextColors.current.subtleDivider,
)

/** Büyük hap düğmenin türü: dolu (ana eylem), çerçeveli (ikinci seçenek), tonlu (üçüncü, cam). */
enum class PillStyle { FILLED, OUTLINED, TONAL }

/**
 * 54dp büyük ipeksi hap düğme: dolu stilde yumuşak geçiş, çerçeveli ve tonluda buzlu cam yüzey.
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PillStyle = PillStyle.FILLED,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val shape = CircleShape

    val contentColor = when {
        !enabled -> scheme.outline
        style == PillStyle.FILLED -> scheme.onPrimary
        style == PillStyle.OUTLINED -> scheme.primary
        else -> scheme.onSurface
    }

    val shadowMod = if (!dark && enabled && style != PillStyle.OUTLINED) {
        Modifier.shadow(
            elevation = if (style == PillStyle.FILLED) 6.dp else 4.dp,
            shape = shape,
            ambientColor = Color(0xFF1C3554).copy(alpha = 0.08f),
            spotColor = Color(0xFF1C3554).copy(alpha = 0.08f),
        )
    } else {
        Modifier
    }

    val backgroundModifier = when {
        !enabled -> Modifier
            .background(scheme.surfaceContainerHighest.copy(alpha = 0.55f), shape)
            .border(0.85.dp, next.subtleDivider, shape)
        style == PillStyle.FILLED -> {
            val fillBrush = Brush.horizontalGradient(
                listOf(scheme.primary, lerp(scheme.primary, scheme.secondary, 0.38f)),
            )
            val edgeBrush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (dark) 0.28f else 0.24f), Color.Transparent),
            )
            Modifier
                .background(fillBrush, shape)
                .border(0.85.dp, edgeBrush, shape)
        }
        style == PillStyle.OUTLINED -> {
            val edgeBrush = Brush.verticalGradient(
                listOf(scheme.primary.copy(alpha = 0.44f), scheme.primary.copy(alpha = 0.16f)),
            )
            Modifier
                .background(next.glassFill, shape)
                .border(1.dp, edgeBrush, shape)
        }
        else -> {
            val fillBrush = Brush.verticalGradient(listOf(next.glassElevated, next.glassFill))
            val edgeBrush = Brush.verticalGradient(listOf(next.glassBorderTop, next.glassBorderBottom))
            Modifier
                .background(fillBrush, shape)
                .border(0.85.dp, edgeBrush, shape)
        }
    }

    Row(
        modifier = modifier
            .tvFocusRing(shape)
            .heightIn(min = 54.dp)
            .then(shadowMod)
            .clip(shape)
            .then(backgroundModifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Çok halkalı yumuşak aurora amblemi: karşılama logosu, adım başlıkları, alarm çanı. */
@Composable
fun HaloIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    color: Color = Color(0xFF2B8E82),
    tint: Color = Color.White,
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier
            .size(size)
            .drawBehind {
                val radius = this.size.minDimension * 0.72f
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to color.copy(alpha = if (dark) 0.24f else 0.15f),
                            0.55f to color.copy(alpha = if (dark) 0.09f else 0.05f),
                            1.0f to Color.Transparent,
                        ),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            .clip(CircleShape)
            .background(color.copy(alpha = if (dark) 0.11f else 0.08f), CircleShape)
            .border(
                0.8.dp,
                Brush.verticalGradient(listOf(color.copy(alpha = 0.26f), color.copy(alpha = 0.06f))),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size * 0.80f)
                .clip(CircleShape)
                .background(color.copy(alpha = if (dark) 0.18f else 0.14f), CircleShape)
                .border(0.8.dp, color.copy(alpha = 0.18f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(size * 0.62f)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(color, color.copy(alpha = 0.78f))),
                        CircleShape,
                    )
                    .border(
                        0.8.dp,
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)),
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.36f))
            }
        }
    }
}

/**
 * İpeksi cam hap biçimli seçim çipi: seçiliyken yumuşak pastel dolgu + fısıltı kenar,
 * değilken nötr cam zemin. [accent] seçili rengi değiştirir.
 */
@Composable
fun ChoicePill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val animSpec = tween<Color>(durationMillis = 300, easing = FastOutSlowInEasing)
    val fill by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = if (dark) 0.18f else 0.12f) else next.glassFill,
        animationSpec = animSpec,
        label = "pillFill",
    )
    val borderTop by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = if (dark) 0.40f else 0.32f) else next.glassBorderTop,
        animationSpec = animSpec,
        label = "pillBorderTop",
    )
    val borderBottom by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = if (dark) 0.14f else 0.10f) else next.glassBorderBottom,
        animationSpec = animSpec,
        label = "pillBorderBottom",
    )
    val textColor by animateColorAsState(
        targetValue = when {
            !enabled -> scheme.outline
            selected && dark -> scheme.onSurface
            selected -> accent
            else -> scheme.onSurfaceVariant
        },
        animationSpec = animSpec,
        label = "pillText",
    )
    val iconColor by animateColorAsState(
        targetValue = if (selected) accent else scheme.onSurfaceVariant,
        animationSpec = animSpec,
        label = "pillIcon",
    )
    Row(
        modifier
            .tvFocusRing(CircleShape)
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(fill, CircleShape)
            .border(0.85.dp, Brush.verticalGradient(listOf(borderTop, borderBottom)), CircleShape)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { stateDescription = if (selected) "✓" else "" }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = iconColor, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Yumuşak pastel cam hap rozet (kural düzenleyicideki "EĞER" / "İSE", kategori etiketi). */
@Composable
fun PillBadge(text: String, color: Color, modifier: Modifier = Modifier, onColor: Color = Color.White) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.05.em),
        fontWeight = FontWeight.SemiBold,
        color = onColor,
        modifier = modifier
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(color, color.copy(alpha = 0.88f))), CircleShape)
            .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

/** İzin ve hazırlık satırlarının sağındaki yumuşak durum küresi: tamamsa marka renginde tik, değilse bal ünlem. */
@Composable
fun CheckDot(ok: Boolean = true, size: Dp = 26.dp) {
    val scheme = MaterialTheme.colorScheme
    val color = if (ok) scheme.primary else StatusColors.warning
    Box(
        Modifier
            .size(size)
            .drawBehind {
                drawCircle(color.copy(alpha = 0.16f), radius = this.size.minDimension * 0.62f, center = center)
            }
            .clip(CircleShape)
            .background(color, CircleShape)
            .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (ok) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
            contentDescription = null,
            tint = if (ok) scheme.onPrimary else Color.White,
            modifier = Modifier.size(size * 0.60f),
        )
    }
}
