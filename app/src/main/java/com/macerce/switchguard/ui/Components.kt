package com.macerce.switchguard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.ElectricalServices
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.macerce.switchguard.R
import com.macerce.switchguard.core.DeviceKind
import com.macerce.switchguard.data.ConnState
import com.macerce.switchguard.ui.theme.Brand
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.StatusColors
import com.macerce.switchguard.ui.theme.tileColor

/** Sekme ekranlarının üst çubuğu: büyük, kalın başlık; zemin sayfayla aynı. */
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
            containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.background,
        ),
    )
}

/** Bölüm başlığı. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
    )
}

/** Yuvarlatılmış kart içinde gruplanmış satırlar. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, horizontalPadding: Int = 16, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = horizontalPadding.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = tileColor()),
    ) {
        Column { content() }
    }
}

/** Yuvarlak zemin üzerinde simge. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, background: Color, size: Int = 44) {
    Box(
        Modifier.size(size.dp).background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((size * 0.55).dp))
    }
}

/** Renkli nokta + metin. */
@Composable
fun StatusDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).background(color, CircleShape))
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
        Modifier.tvFocusRing(RoundedCornerShape(14.dp), inside = true).then(modifier)
            .fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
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
 * Açık cihazın durum rengi (Home Assistant dili; ana ekranda ve bekleme panosunda aynı): ışık/priz amber, su ve
 * soğutma mavi, hava camgöbeği, ısıtma turuncu, kapı mor.
 */
fun DeviceKind.onColor(): Color = when (this) {
    DeviceKind.WATER, DeviceKind.COLD -> Color(0xFF2196F3)
    DeviceKind.AIR -> Color(0xFF00BCD4)
    DeviceKind.HEAT -> Color(0xFFFF9800)
    DeviceKind.DOOR -> Color(0xFF9C27B0)
    else -> Color(0xFFFFC107)
}

/** Ayarlar menüsündeki kategori satırının simge kutusu renkleri. */
enum class Hue(val light: Color, val dark: Color) {
    TEAL(Color(0xFF00897B), Color(0xFF26A69A)),
    BLUE(Color(0xFF1E88E5), Color(0xFF42A5F5)),
    INDIGO(Color(0xFF5C6BC0), Color(0xFF7986CB)),
    PURPLE(Color(0xFF8E24AA), Color(0xFFAB47BC)),
    RED(Color(0xFFE53935), Color(0xFFEF5350)),
    ORANGE(Color(0xFFF4511E), Color(0xFFFF7043)),
    AMBER(Color(0xFFF9A825), Color(0xFFFBC02D)),
    GREEN(Color(0xFF43A047), Color(0xFF66BB6A)),
    SLATE(Color(0xFF546E7A), Color(0xFF78909C)),
}

/** Renkli, köşeleri yuvarlatılmış kare içinde beyaz simge (akıllı ev uygulamalarının menü dili). */
@Composable
fun HueIcon(icon: ImageVector, hue: Hue, size: Dp = 36.dp) {
    val dark = LocalDarkTheme.current
    Box(
        Modifier.size(size).background(if (dark) hue.dark else hue.light, RoundedCornerShape(size * 0.3f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.58f))
    }
}

/**
 * Menü satırı: renkli simge, başlık, kısa durum özeti ve sağda ok (ya da [trailing]).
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
                Text(
                    line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (warning != null) StatusColors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) trailing()
        else Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
 * Yuvarlak güç düğmesi. Açıkken dolu (marka rengi ya da [onBrand] zeminde beyaz), kapalıyken çerçeveli.
 * İstek sürerken çevresinde ilerleme halkası döner; basış yok sayılır (kumandada odak düşmesin diye
 * düğme pasifleştirilmez). Çevrimdışı cihazda pasiftir.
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
    val fill by animateColorAsState(
        when {
            !enabled -> Color.Transparent
            on && onBrand -> Color.White
            on -> scheme.primary
            onBrand -> Color.White.copy(alpha = 0.18f)
            else -> Color.Transparent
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
    val edge = when {
        on && enabled -> Color.Transparent
        onBrand -> Color.White.copy(alpha = 0.6f)
        else -> scheme.outlineVariant
    }
    val stateText = stringResource(if (on) R.string.label_on else R.string.label_off)
    val description = label ?: stringResource(R.string.power)
    Box(
        modifier
            .tvFocusRing(CircleShape)
            .size(size)
            .clip(CircleShape)
            .background(fill)
            .border(1.5.dp, edge, CircleShape)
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

/** Alt sayfaların geri oku. */
@Composable
fun BackButton(onBack: () -> Unit) {
    IconButton(modifier = Modifier.tvFocusRing(), onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back))
    }
}

/** Kart içindeki satırların ayracı: ince ve (simgeli satırlarda) simgeden sonra başlar. */
@Composable
fun RowDivider(inset: Dp = 56.dp) = HorizontalDivider(
    Modifier.padding(start = inset),
    thickness = 1.dp,
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (LocalDarkTheme.current) 0.7f else 0.6f),
)

/** Büyük hap düğmenin türü: dolu (ana eylem), çerçeveli (ikinci seçenek), tonlu (üçüncü, sakin). */
enum class PillStyle { FILLED, OUTLINED, TONAL }

/**
 * Tanıtım videosundaki büyük hap düğme: 54dp yükseklik, tam yuvarlak köşe, ortada simge + yazı.
 * Karşılama, kurulum adımları ve düzenleyicilerin "Kaydet" düğmesi bunu kullanır.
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
    val shape = CircleShape
    val m = modifier.tvFocusRing(shape).heightIn(min = 54.dp)
    val inner: @Composable RowScope.() -> Unit = {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    when (style) {
        PillStyle.FILLED -> Button(onClick, m, enabled = enabled, shape = shape, content = inner)
        PillStyle.OUTLINED -> OutlinedButton(
            onClick, m, enabled = enabled, shape = shape,
            border = BorderStroke(1.5.dp, if (enabled) scheme.primary else scheme.outlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.primary),
            content = inner,
        )
        PillStyle.TONAL -> Button(
            onClick, m, enabled = enabled, shape = shape,
            colors = ButtonDefaults.buttonColors(containerColor = raisedTone(), contentColor = scheme.onSurface),
            content = inner,
        )
    }
}

/** Kart üstündeki sakin düğme/zemin tonu (videodaki koyu gri). */
@Composable
private fun raisedTone(): Color = com.macerce.switchguard.ui.theme.raisedOnTile()

/** Halkalı daire içinde simge: karşılama logosu, adım başlıkları, alarm çanı. */
@Composable
fun HaloIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 116.dp,
    color: Color = Color(0xFF0D7C6B),
    tint: Color = Color.White,
) {
    Box(modifier.size(size).background(color.copy(alpha = 0.35f), CircleShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * 0.74f).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.46f))
        }
    }
}

/**
 * Hap biçimli seçim çipi (videodaki "Geri sayım", "Kritik", "Alarm" çipleri): seçiliyken koyu turkuaz
 * zemin + marka çerçevesi, değilken kart tonu + ince gri çerçeve. [accent] seçili rengi değiştirir.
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
    val fill by animateColorAsState(
        if (selected) accent.copy(alpha = if (dark) 0.28f else 0.16f) else tileColor(),
        label = "pillFill",
    )
    Row(
        modifier
            .tvFocusRing(CircleShape)
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .background(fill)
            .border(1.5.dp, if (selected) accent else scheme.outlineVariant, CircleShape)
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
                selected -> scheme.onSurface
                else -> scheme.onSurfaceVariant
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Renkli hap rozet (kural düzenleyicideki "EĞER" / "İSE", kategori etiketi). */
@Composable
fun PillBadge(text: String, color: Color, modifier: Modifier = Modifier, onColor: Color = Color.White) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = onColor,
        modifier = modifier.background(color, CircleShape).padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

/** İzin ve hazırlık satırlarının sağındaki daire: tamamsa marka renginde tik, değilse turuncu ünlem. */
@Composable
fun CheckDot(ok: Boolean = true, size: Dp = 26.dp) {
    Box(
        Modifier.size(size).background(if (ok) MaterialTheme.colorScheme.primary else StatusColors.warning, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (ok) Icons.Rounded.Check else Icons.Rounded.PriorityHigh,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.onPrimary else Color.White,
            modifier = Modifier.size(size * 0.62f),
        )
    }
}
