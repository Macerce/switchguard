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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.macerce.switchguard.R
import com.macerce.switchguard.core.AlertAction
import com.macerce.switchguard.core.DeviceKinds
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.EventType
import com.macerce.switchguard.core.SensorKind
import com.macerce.switchguard.desktop.ui.FuturisticStatPod
import com.macerce.switchguard.desktop.ui.GlassCard
import com.macerce.switchguard.desktop.ui.LocalDarkTheme
import com.macerce.switchguard.desktop.ui.LocalNextColors
import com.macerce.switchguard.desktop.ui.StatusColors
import com.macerce.switchguard.desktop.ui.TabularStyle
import com.macerce.switchguard.desktop.ui.TelemetryBeacon
import com.macerce.switchguard.desktop.ui.raisedOnTile
import com.macerce.switchguard.desktop.ui.upperUi

// Telefondaki DeviceDetailScreen.kt'nin (2.88) üst kartı: durum, büyük düğme ya da kanal listesi, canlı ölçümler.

/**
 * Detayın üstü: tek kanallı cihazda ortada büyük güç düğmesi (açıkken kart marka renginde), çok kanallıda
 * büyük kanal düğmeleri. Altında bağlantı, izleme ve (ölçülüyorsa) anlık güç.
 */
@Composable
fun ControlHero(device: DeviceSnapshot, monitored: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val single = !device.isMultiChannel && device.switches.size == 1
    val anyOn = device.online && device.switches.values.any { it }
    val kind = remember(device.name, device.isMultiChannel, device.hasEnergy, device.cloud, device.sensorOnly, SensorKind.DOOR in device.sensors) {
        DeviceKinds.of(device)
    }
    // Merkez parıltı ve kart kenarı: açıkken türün rengi (çok kanallıda marka), çevrimdışıyken alarm kızılı.
    val heroAccent: Color? = when {
        !device.online -> next.glowAlarm
        anyOn && single -> kind.onColor()
        anyOn -> scheme.primary
        else -> null
    }
    // Kadife ipek radyal aurora: durum değişince renk ve yoğunluk 400 ms'de yumuşakça akar.
    val heroSpec = tween<Color>(durationMillis = 400, easing = FastOutSlowInEasing)
    val glowColor by animateColorAsState(heroAccent ?: scheme.primary, heroSpec, label = "heroGlow")
    val glowAlpha by animateFloatAsState(
        targetValue = when {
            heroAccent == null -> if (dark) 0.06f else 0.045f
            dark -> 0.20f
            else -> 0.12f
        },
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "heroGlowAlpha",
    )
    val silk = Brush.verticalGradient(listOf(next.glassElevated, next.glassFill))
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(28.dp),
        brush = silk,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind {
                    // Üstten yayılan geniş aurora bulutu + sağ altta yumuşak gökyüzü sisi: sert kenar bırakmaz.
                    val w = size.width
                    drawRect(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to glowColor.copy(alpha = glowAlpha * 0.85f),
                                0.45f to glowColor.copy(alpha = glowAlpha * 0.32f),
                                1.0f to Color.Transparent,
                            ),
                            center = Offset(w * 0.5f, size.height * 0.36f),
                            radius = w * 0.85f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to next.glowAzure.copy(alpha = if (dark) 0.06f else 0.045f),
                                1.0f to Color.Transparent,
                            ),
                            center = Offset(w * 0.92f, size.height * 0.95f),
                            radius = w * 0.7f,
                        ),
                    )
                }
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TelemetryBeacon(
                    color = if (device.online) StatusColors.online else StatusColors.offline,
                    active = device.online,
                    size = 12.dp,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(if (device.online) R.string.label_online_title else R.string.label_offline_title).upperUi(),
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.06.em),
                        fontWeight = FontWeight.Bold,
                        color = if (device.online) scheme.onSurface else (if (dark) scheme.error else StatusColors.offline),
                    )
                    Text(
                        stringResource(if (monitored) R.string.monitored else R.string.not_monitored),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                DeviceGlyph(device, active = false, size = 40)
            }
            Spacer(Modifier.height(18.dp))
            // Kontrol merkezi: arkasında yumuşak radyal telemetri parıltısı.
            Box(
                Modifier.fillMaxWidth().drawBehind {
                    val r = size.minDimension * 0.70f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to glowColor.copy(alpha = glowAlpha),
                                0.40f to glowColor.copy(alpha = glowAlpha * 0.45f),
                                0.75f to glowColor.copy(alpha = glowAlpha * 0.12f),
                                1.0f to Color.Transparent,
                            ),
                            center = center, radius = r,
                        ),
                        radius = r, center = center,
                    )
                },
                contentAlignment = Alignment.Center,
            ) {
                if (single) {
                    val (channel, on) = device.switches.entries.first()
                    val control = rememberSwitchControl(device, channel, on)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 6.dp)) {
                        // Dimmer: büyük ışık panosu (dokun = aç/kapa, kaydır = parlaklık); diğerlerinde güç küresi.
                        if (device.dimmable) DimmerPanel(device, control.shown) { control.toggle(!control.shown) }
                        else PowerButton(control.shown, control.busy, device.online, control.toggle, Modifier.testTag("hero-power"), size = 112.dp)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            stringResource(if (control.shown) R.string.state_on_title else R.string.state_off_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (control.shown && device.online) scheme.onSurface else scheme.onSurfaceVariant,
                        )
                        Text(
                            stringResource(if (device.dimmable) R.string.dimmer_hint else R.string.desktop_click_to_toggle),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                } else {
                    ChannelList(device)
                }
            }
            // Canlı telemetri hücreleri: yalnız cihazın gerçekten bildirdiği değerler (çevrimdışıyken gösterilmez).
            val locale = com.macerce.switchguard.desktop.ui.LocalStrings.current.locale
            val pods = buildList<Triple<String, String, String>> {
                if (device.online && device.hasEnergy) {
                    val w = device.power ?: 0.0
                    if (w >= 1000) add(Triple(String.format(locale, "%.2f", w / 1000), "kW", stringResource(R.string.energy_power)))
                    else add(Triple(String.format(locale, "%.0f", w), "W", stringResource(R.string.energy_power)))
                }
                device.voltage?.takeIf { device.online }?.let {
                    add(Triple(String.format(locale, "%.0f", it), "V", stringResource(R.string.energy_voltage)))
                }
                device.current?.takeIf { device.online }?.let {
                    add(Triple(String.format(locale, "%.2f", it), "A", stringResource(R.string.energy_current)))
                }
                device.rssi?.takeIf { device.online }?.let { add(Triple(it.toString(), "dBm", "Wi-Fi")) }
            }
            if (pods.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.fillMaxWidth().height(1.dp).background(
                        Brush.horizontalGradient(listOf(Color.Transparent, next.subtleDivider, next.subtleDivider, Color.Transparent)),
                    ),
                )
                Spacer(Modifier.height(14.dp))
                val rows = if (pods.size > 3) pods.withIndex().chunked(2) else listOf(pods.withIndex().toList())
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { (i, triple) ->
                                val (value, unit, label) = triple
                                val podShape = RoundedCornerShape(18.dp)
                                FuturisticStatPod(
                                    value = value,
                                    label = label,
                                    unit = unit,
                                    // Yumuşak ipek hücre: çok hafif deniz köpüğü → sis geçişi, fısıltı kenar.
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(podShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(
                                                    scheme.primary.copy(alpha = if (dark) 0.08f else 0.06f),
                                                    next.glowAzure.copy(alpha = if (dark) 0.04f else 0.03f),
                                                ),
                                            ),
                                            podShape,
                                        )
                                        .border(0.8.dp, next.subtleDivider, podShape)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    valueColor = if (i == 0 && device.hasEnergy && anyOn) scheme.primary else scheme.onSurface,
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Çok kanallı cihazın kanal matrisi: numaralı ışıklı küre (açıkken marka renginde), Açık/Kapalı ve ölçülüyorsa
 * tabular kanal gücü. Satıra dokunmak kanalı açıp kapatır.
 */
@Composable
private fun ChannelList(device: DeviceSnapshot) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        device.switches.toSortedMap().forEach { (channel, on) ->
            val control = rememberSwitchControl(device, channel, on)
            val shown = control.shown
            val enabled = device.online
            val lit = shown && enabled
            val shape = RoundedCornerShape(18.dp)
            val label = (device.channelNames[channel] ?: stringResource(R.string.channel_n, channel + 1))
            val named = channel in device.channelNames
            val state = stringResource(if (shown) R.string.state_on_title else R.string.state_off_title)
            val rowSpec = tween<Color>(durationMillis = 320, easing = FastOutSlowInEasing)
            val rowFill by animateColorAsState(
                if (lit) scheme.primary.copy(alpha = if (dark) 0.13f else 0.08f).compositeOver(next.glassFill) else next.glassFill,
                rowSpec, label = "channelRowFill",
            )
            val rowEdgeTop by animateColorAsState(
                if (lit) scheme.primary.copy(alpha = if (dark) 0.26f else 0.22f) else next.glassBorderTop,
                rowSpec, label = "channelRowEdge",
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 58.dp)
                    .tvFocusRing(shape)
                    .clip(shape)
                    .background(Brush.horizontalGradient(listOf(rowFill, next.glassFill)), shape)
                    .border(0.85.dp, Brush.verticalGradient(listOf(rowEdgeTop, next.glassBorderBottom)), shape)
                    .clickable(enabled = enabled, role = Role.Switch) { if (!control.busy) control.toggle(!shown) }
                    .semantics(mergeDescendants = true) { contentDescription = "$label, $state" }
                    .testTag("channel-${device.id}-$channel")
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(32.dp)
                        .drawBehind {
                            if (lit) drawCircle(
                                Brush.radialGradient(
                                    listOf(scheme.primary.copy(alpha = if (dark) 0.24f else 0.14f), Color.Transparent),
                                    center = center, radius = size.minDimension * 0.85f,
                                ),
                                radius = size.minDimension * 0.85f, center = center,
                            )
                        }
                        .clip(CircleShape)
                        .background(
                            if (lit) Brush.linearGradient(listOf(scheme.primary, lerp(scheme.primary, scheme.secondary, 0.30f)))
                            else Brush.verticalGradient(listOf(raisedOnTile(), raisedOnTile())),
                            CircleShape,
                        )
                        .border(0.85.dp, if (lit) Color.White.copy(alpha = 0.22f) else next.glassBorderBottom, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (control.busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = if (lit) scheme.onPrimary else scheme.primary)
                    else Text(
                        "${channel + 1}",
                        style = MaterialTheme.typography.labelLarge.merge(TabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = if (lit) scheme.onPrimary else scheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    if (named) Text(label, style = MaterialTheme.typography.titleSmall, color = if (enabled) scheme.onSurface else scheme.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        state,
                        style = if (named) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleSmall,
                        color = when {
                            !enabled -> scheme.outline
                            lit && !dark -> scheme.primary
                            named -> scheme.onSurfaceVariant
                            else -> scheme.onSurface
                        },
                    )
                }
                device.channelPower[channel]?.takeIf { enabled }?.let { w ->
                    Text(
                        formatWatts(if (shown) w else 0.0),
                        style = MaterialTheme.typography.titleSmall.merge(TabularStyle),
                        fontWeight = FontWeight.Bold,
                        color = if (lit) scheme.onSurface else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
