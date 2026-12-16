package com.macerce.switchguard.ui

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

/** Yuvarlatılmış buzlu cam kart içinde gruplanmış satırlar. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, horizontalPadding: Int = 16, content: @Composable () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding.dp)
            .nextGlass(shape = RoundedCornerShape(22.dp)),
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
            .border(1.dp, tint.copy(alpha = 0.24f), CircleShape),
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
 * Açık cihazın durum rengi (telemetri paleti; ana ekranda ve bekleme panosunda aynı):
 * ışık/priz altın-kehribar, su ve soğutma elektrik mavisi, hava camgöbeği, ısıtma turuncu, kapı mor.
 */
fun DeviceKind.onColor(): Color = when (this) {
    DeviceKind.WATER, DeviceKind.COLD -> Color(0xFF38A6FF)
    DeviceKind.AIR -> Color(0xFF18D8E8)
    DeviceKind.HEAT -> Color(0xFFFF8F24)
    DeviceKind.DOOR -> Color(0xFFB47CFF)
    else -> Color(0xFFFFB829)
}

/** Ayarlar menüsündeki kategori satırının simge kutusu renkleri. */
enum class Hue(val light: Color, val dark: Color) {
    TEAL(Color(0xFF007F73), Color(0xFF2CF5D2)),
    BLUE(Color(0xFF0066CC), Color(0xFF56B4FF)),
    INDIGO(Color(0xFF4954D9), Color(0xFF8C97FF)),
    PURPLE(Color(0xFF7E3CE0), Color(0xFFB78BFF)),
    RED(Color(0xFFD92038), Color(0xFFFF5468)),
    ORANGE(Color(0xFFE05619), Color(0xFFFF854D)),
    AMBER(Color(0xFFB45309), Color(0xFFFFC145)),
    GREEN(Color(0xFF13965D), Color(0xFF34DF97)),
    SLATE(Color(0xFF4A6275), Color(0xFF8FA8BF)),
}

/** Işıklı renkli cam kare (squircle) içinde canlı kategori simgesi. */
@Composable
fun HueIcon(icon: ImageVector, hue: Hue, size: Dp = 36.dp) {
    val dark = LocalDarkTheme.current
    val tint = if (dark) hue.dark else hue.light
    val shape = RoundedCornerShape(size * 0.32f)
    val fill = tint.copy(alpha = if (dark) 0.18f else 0.13f)
    val borderBrush = Brush.verticalGradient(
        listOf(
            tint.copy(alpha = if (dark) 0.55f else 0.36f),
            tint.copy(alpha = if (dark) 0.14f else 0.10f),
        ),
    )
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(fill, shape)
            .border(1.dp, borderBrush, shape),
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
                val warnColor = if (LocalDarkTheme.current) StatusColors.warning else Color(0xFFB45309)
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
 * Fütüristik güç küresi. Açıkken ışıklı çekirdek ve yumuşak hale (marka rengi ya da [onBrand] zeminde beyaz),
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
    val fill by animateColorAsState(
        when {
            !enabled -> Color.Transparent
            on && onBrand -> Color.White
            on -> scheme.primary
            onBrand -> Color.White.copy(alpha = 0.16f)
            else -> next.glassElevated
        },
        label = "powerFill",
    )
    val tint = when {
        !enabled -> scheme.outline
        on && onBrand -> Brand.deep
        on -> scheme.onPrimary
        onBrand -> Color.White
        else -> scheme.onSurfaceVariant
    }
    val borderBrush = when {
        !enabled -> Brush.verticalGradient(listOf(scheme.outlineVariant, scheme.outlineVariant))
        on && onBrand -> Brush.verticalGradient(listOf(Color.White, Color.White.copy(alpha = 0.7f)))
        on -> Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (dark) 0.55f else 0.40f),
                scheme.primary.copy(alpha = 0.25f),
            ),
        )
        onBrand -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), Color.White.copy(alpha = 0.28f)))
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
                if (on && enabled) {
                    val haloRadius = this.size.minDimension * 0.72f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = if (dark) 0.36f else 0.22f),
                                Color.Transparent,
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
            .background(fill, CircleShape)
            .border(if (on && enabled) 1.25.dp else 1.dp, borderBrush, CircleShape)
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

/** Kart içindeki satırların ince cam ayracı. */
@Composable
fun RowDivider(inset: Dp = 56.dp) = HorizontalDivider(
    Modifier.padding(start = inset),
    thickness = 1.dp,
    color = LocalNextColors.current.subtleDivider,
)

/** Büyük hap düğmenin türü: dolu (ana eylem), çerçeveli (ikinci seçenek), tonlu (üçüncü, cam). */
enum class PillStyle { FILLED, OUTLINED, TONAL }

/**
 * 54dp büyük fütüristik hap düğme: dolu stilde ışıklı geçiş, çerçeveli ve tonluda buzlu cam yüzey.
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

    val backgroundModifier = when {
        !enabled -> Modifier
            .background(scheme.surfaceContainerHighest.copy(alpha = 0.65f), shape)
            .border(1.dp, next.subtleDivider, shape)
        style == PillStyle.FILLED -> {
            val fillBrush = if (dark) {
                Brush.horizontalGradient(listOf(Color(0xFF2CF5D2), Color(0xFF14CBB9)))
            } else {
                Brush.horizontalGradient(listOf(Color(0xFF008F82), Color(0xFF006D77)))
            }
            val edgeBrush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (dark) 0.42f else 0.28f), Color.Transparent),
            )
            Modifier
                .background(fillBrush, shape)
                .border(1.dp, edgeBrush, shape)
        }
        style == PillStyle.OUTLINED -> {
            val edgeBrush = Brush.verticalGradient(
                listOf(scheme.primary.copy(alpha = 0.85f), scheme.primary.copy(alpha = 0.35f)),
            )
            Modifier
                .background(next.glassFill, shape)
                .border(1.25.dp, edgeBrush, shape)
        }
        else -> {
            val edgeBrush = Brush.verticalGradient(listOf(next.glassBorderTop, next.glassBorderBottom))
            Modifier
                .background(next.glassElevated, shape)
                .border(1.dp, edgeBrush, shape)
        }
    }

    Row(
        modifier = modifier
            .tvFocusRing(shape)
            .heightIn(min = 54.dp)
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

/** Çok halkalı holografik amblem: karşılama logosu, adım başlıkları, alarm çanı. */
@Composable
fun HaloIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    color: Color = Color(0xFF0D7C6B),
    tint: Color = Color.White,
) {
    val dark = LocalDarkTheme.current
    Box(
        modifier
            .size(size)
            .drawBehind {
                val radius = this.size.minDimension * 0.62f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = if (dark) 0.34f else 0.18f), Color.Transparent),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }
            .clip(CircleShape)
            .background(color.copy(alpha = if (dark) 0.14f else 0.10f), CircleShape)
            .border(
                1.dp,
                Brush.verticalGradient(listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0.12f))),
                CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size * 0.80f)
                .clip(CircleShape)
                .background(color.copy(alpha = if (dark) 0.24f else 0.18f), CircleShape)
                .border(1.dp, color.copy(alpha = 0.32f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(size * 0.62f)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(listOf(color, color.copy(alpha = 0.82f))),
                        CircleShape,
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)),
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
 * Cam hap biçimli seçim çipi: seçiliyken vurgulu ışıklı cam kenar + yarı saydam dolgu,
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
    val fill by animateColorAsState(
        if (selected) accent.copy(alpha = if (dark) 0.24f else 0.14f) else next.glassFill,
        label = "pillFill",
    )
    val borderBrush = if (selected) {
        Brush.verticalGradient(
            listOf(
                accent.copy(alpha = if (dark) 0.85f else 0.72f),
                accent.copy(alpha = if (dark) 0.36f else 0.28f),
            ),
        )
    } else {
        Brush.verticalGradient(listOf(next.glassBorderTop, next.glassBorderBottom))
    }
    Row(
        modifier
            .tvFocusRing(CircleShape)
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(fill, CircleShape)
            .border(if (selected) 1.25.dp else 1.dp, borderBrush, CircleShape)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { stateDescription = if (selected) "✓" else "" }
            .padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) accent else scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                !enabled -> scheme.outline
                selected && dark -> scheme.onSurface
                selected -> accent
                else -> scheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Renkli cam hap rozet (kural düzenleyicideki "EĞER" / "İSE", kategori etiketi). */
@Composable
fun PillBadge(text: String, color: Color, modifier: Modifier = Modifier, onColor: Color = Color.White) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.06.em),
        fontWeight = FontWeight.Bold,
        color = onColor,
        modifier = modifier
            .clip(CircleShape)
            .background(color, CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

/** İzin ve hazırlık satırlarının sağındaki ışıklı durum küresi: tamamsa marka renginde tik, değilse amber ünlem. */
@Composable
fun CheckDot(ok: Boolean = true, size: Dp = 26.dp) {
    val scheme = MaterialTheme.colorScheme
    val color = if (ok) scheme.primary else StatusColors.warning
    Box(
        Modifier
            .size(size)
            .drawBehind {
                drawCircle(color.copy(alpha = 0.22f), radius = this.size.minDimension * 0.62f, center = center)
            }
            .clip(CircleShape)
            .background(color, CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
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
