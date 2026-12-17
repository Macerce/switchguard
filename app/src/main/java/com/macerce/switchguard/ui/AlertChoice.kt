package com.macerce.switchguard.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.core.AlertAction
import com.macerce.switchguard.ui.theme.Brand
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.raisedOnTile

/** Uyarı eyleminin rengi: Alarm kızıl, Bildirim marka camgöbeği, Yok nötr cam. */
@Composable
fun AlertAction.color(): Color = when (this) {
    AlertAction.ALARM -> Brand.alarm
    AlertAction.NOTIFY -> MaterialTheme.colorScheme.primary
    AlertAction.IGNORE -> raisedOnTile()
}

/** Kapsül içinde üçlü seçim: Alarm / Bildirim / Yok; seçili olan kendi renginde ışıldar. */
@Composable
fun AlertActionPicker(current: AlertAction, onChange: (AlertAction) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    CapsulePicker(
        options = AlertAction.entries, current = current, onChange = onChange, modifier = modifier,
        label = { stringResource(it.title()) },
        fill = { it.color() },
        onFill = {
            when (it) {
                AlertAction.ALARM -> Brand.onAlarm
                AlertAction.NOTIFY -> scheme.onPrimary
                else -> scheme.onSurface
            }
        },
    )
}

/**
 * Yumuşak ipeksi cam kanal içinde tek seçim. Seçili olan [fill] renginde yükselir; verilmezse marka rengi.
 */
@Composable
fun <T> CapsulePicker(
    options: List<T>,
    current: T,
    onChange: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fill: @Composable (T) -> Color = { MaterialTheme.colorScheme.primary },
    onFill: @Composable (T) -> Color = { MaterialTheme.colorScheme.onPrimary },
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val trackFill = if (dark) scheme.surfaceContainerLow.copy(alpha = 0.92f) else scheme.surfaceContainer.copy(alpha = 0.86f)
    val trackBorder = Brush.verticalGradient(listOf(next.glassBorderBottom, next.glassBorderTop))
    val animSpec = tween<Color>(durationMillis = 320, easing = FastOutSlowInEasing)
    Row(
        modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(trackFill, CircleShape)
            .border(0.85.dp, trackBorder, CircleShape)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { a ->
            val selected = a == current
            val bg by animateColorAsState(
                targetValue = if (selected) fill(a) else Color.Transparent,
                animationSpec = animSpec,
                label = "capsuleChoice",
            )
            val edge by animateColorAsState(
                targetValue = if (selected) Color.White.copy(alpha = if (dark) 0.18f else 0.30f) else Color.Transparent,
                animationSpec = animSpec,
                label = "capsuleEdge",
            )
            val fg by animateColorAsState(
                targetValue = if (selected) onFill(a) else scheme.onSurfaceVariant,
                animationSpec = animSpec,
                label = "capsuleFg",
            )
            val selectedElevation = if (!dark && selected) {
                Modifier.shadow(
                    elevation = 3.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFF1C3554).copy(alpha = 0.08f),
                    spotColor = Color(0xFF1C3554).copy(alpha = 0.07f),
                )
            } else {
                Modifier
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .tvFocusRing(CircleShape)
                    .then(selectedElevation)
                    .clip(CircleShape)
                    .background(bg, CircleShape)
                    .border(0.85.dp, edge, CircleShape)
                    .selectable(selected = selected, enabled = enabled, role = Role.RadioButton) { onChange(a) }
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(a),
                    style = MaterialTheme.typography.labelLarge,
                    color = fg,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Uyarı satırı: solda simge + başlık, sağda üçlü seçim. Dar ekranda, büyük yazıda ya da seçenek adları uzunsa
 * (ör. Almanca "Benachrichtigen") seçim başlığın altına tam genişlikte iner. [below] başlık ile seçim arasına
 * (sensör sınırları gibi) ek alan koyar.
 */
@Composable
fun AlertChoiceRow(
    icon: ImageVector,
    title: String,
    current: AlertAction,
    onChange: (AlertAction) -> Unit,
    below: (@Composable () -> Unit)? = null,
) {
    val longest = AlertAction.entries.maxOf { stringResource(it.title()).length }
    CapsuleChoiceRow(icon, title, longest, below) { AlertActionPicker(current, onChange, it) }
}

/**
 * Simge + başlık + kapsül seçim satırı (uyarı satırlarıyla aynı düzen). [longestLabel] en uzun seçenek adının
 * harf sayısı: uzunsa ya da ekran darsa seçim başlığın altına tam genişlikte iner.
 */
@Composable
fun CapsuleChoiceRow(
    icon: ImageVector,
    title: String,
    longestLabel: Int,
    below: (@Composable () -> Unit)? = null,
    picker: @Composable (Modifier) -> Unit,
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        val inline = maxWidth >= 330.dp && fontScale <= 1.15f && longestLabel <= 9
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                if (inline) {
                    Spacer(Modifier.width(10.dp))
                    picker(Modifier.width(216.dp))
                }
            }
            if (below != null) {
                Spacer(Modifier.height(8.dp))
                below()
            }
            if (!inline) {
                Spacer(Modifier.height(10.dp))
                picker(Modifier.fillMaxWidth())
            }
        }
    }
}
