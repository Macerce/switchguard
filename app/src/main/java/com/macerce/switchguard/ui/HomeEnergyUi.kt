package com.macerce.switchguard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macerce.switchguard.R
import com.macerce.switchguard.core.DeviceGroup
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.EnergyPeriod
import com.macerce.switchguard.core.EnergyReport
import com.macerce.switchguard.core.HomeEnergy
import com.macerce.switchguard.data.MetricsLog
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.DailySummary
import com.macerce.switchguard.ui.theme.tileColor
import com.macerce.switchguard.ui.theme.AmbientBackdrop
import com.macerce.switchguard.ui.theme.GlassIconButton
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.NextSegmentedBar
import com.macerce.switchguard.ui.theme.TabularStyle
import com.macerce.switchguard.ui.theme.nextGlass
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import kotlin.math.roundToInt

/**
 * Tüm evin enerji panosu (tam ekran): şu anki toplam güç, gün/ay/yıl toplamı ve maliyeti, dilim grafiği,
 * önceki dönemle karşılaştırma, cihazlara göre pay çubukları; ana sayaç varsa ölçülmeyen yükler.
 */
@Composable
fun HomeEnergyDialog(devices: List<DeviceSnapshot>, onOpenDevice: (String) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
                AmbientBackdrop(accent = LocalNextColors.current.glowPrimary)
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    AppTopBar(stringResource(R.string.home_energy), navigationIcon = { BackButton(onDismiss) }, small = true)
                    Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
                        HomeEnergyBody(devices, onOpenDevice)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeEnergyBody(devices: List<DeviceSnapshot>, onOpenDevice: (String) -> Unit) {
    val context = LocalContext.current
    val locale = LocalResources.current.configuration.locales[0]
    val metrics = remember { MetricsLog.get(context) }
    val store = remember { Store.get(context) }
    val version by metrics.version.collectAsStateWithLifecycle()

    var period by rememberSaveable { mutableStateOf(EnergyPeriod.DAY) }
    var anchor by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var selected by remember(period, anchor) { mutableStateOf<Int?>(null) }

    val real = devices.filter { !DeviceGroup.isGroup(it.id) }
    val ids = real.map { it.id }
    val meters = real.filter(HomeEnergy::isMeter).map { it.id }.toSet()
    val now = System.currentTimeMillis()
    val (start, end) = EnergyReport.range(period, anchor)
    val isCurrent = now in start until end

    data class Loaded(val home: HomeEnergy, val previousKwh: Double, val first: Long?)
    // Sayaç kayıtları geçmiş günler için de sonradan gelebilir ("Buluttan al"): her yeni kayıtta yeniden hesaplanır.
    val loaded by produceState<Loaded?>(null, period, start, ids, version) {
        value = withContext(Dispatchers.IO) {
            val measured = ids.filter { metrics.hasPowerData(it) }
            fun at(from: Long) = measured.associateWith { metrics.summary(it, period, from, tariff = store.tariffFor(it)) }
            val home = HomeEnergy.build(period, start, end, at(start), meters)
            val prevStart = EnergyReport.shift(period, start, -1)
            val prev = HomeEnergy.build(period, prevStart, start, at(prevStart), meters)
            Loaded(home, prev.total.kwh, measured.mapNotNull { metrics.firstPowerTime(it) }.minOrNull())
        }
    }

    // Şu an: sayaç varsa onun gücü, yoksa ölçen cihazların toplamı.
    val livePower = HomeEnergy.livePower(real) ?: 0.0
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatTile(stringResource(R.string.home_energy_now), formatWatts(livePower), Modifier.weight(1f))
        StatTile(
            stringResource(R.string.home_energy_devices_count),
            (loaded?.home?.shares?.size ?: 0).toString(),
            Modifier.weight(1f),
        )
    }
    CloudFetchButton(Modifier.padding(horizontal = 8.dp))
    Spacer(Modifier.height(4.dp))

    SectionCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NextSegmentedBar(
                options = EnergyPeriod.entries,
                selected = period,
                onSelect = { period = it },
                label = { p -> energyPeriodLabel(p) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                val first = loaded?.first
                GlassIconButton(
                    onClick = { anchor = EnergyReport.shift(period, anchor, -1) },
                    contentDescription = stringResource(R.string.energy_prev),
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    enabled = first != null && first < start,
                )
                Text(
                    EnergyFormat.periodLabel(period, start, locale), style = MaterialTheme.typography.titleSmall.merge(TabularStyle),
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                GlassIconButton(
                    onClick = { anchor = EnergyReport.shift(period, anchor, 1) },
                    contentDescription = stringResource(R.string.energy_next),
                    icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    enabled = !isCurrent && start < now,
                )
            }
            val l = loaded
            when {
                l == null -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                l.home.total.coveredMs == 0L -> Text(
                    stringResource(if (l.first == null) R.string.home_energy_empty else R.string.energy_period_empty),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> {
                    val s = l.home.total
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Metric(stringResource(R.string.energy_total), DailySummary.formatKwh(s.kwh), big = true)
                        if (s.cost > 0) Metric(stringResource(R.string.energy_cost), EnergyFormat.money(s.cost, locale))
                    }
                    if (l.previousKwh > 0) {
                        val diff = ((s.kwh - l.previousKwh) / l.previousKwh * 100).roundToInt()
                        Text(
                            stringResource(R.string.home_energy_previous, DailySummary.formatKwh(l.previousKwh)) +
                                if (!isCurrent) " · " + (if (diff > 0) "+" else "") + "$diff%" else "",
                            style = MaterialTheme.typography.bodySmall.merge(TabularStyle), color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PeriodBars(s, selected, locale) { selected = if (selected == it) null else it }
                    val sel = selected?.let { s.buckets.getOrNull(it) }
                    if (sel != null) {
                        Text(
                            EnergyFormat.sliceLabel(period, sel, locale) + ": " + DailySummary.formatKwh(sel.kwh) +
                                (if (sel.cost > 0) " · " + EnergyFormat.money(sel.cost, locale) else ""),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    s.busiest?.let { b ->
                        Metric(stringResource(EnergyFormat.busiestLabel(period)), EnergyFormat.sliceLabel(period, b, locale))
                    }
                }
            }
        }
    }

    val l = loaded ?: return
    if (l.home.shares.isEmpty() && l.home.meter == null) return
    SectionTitle(stringResource(R.string.home_energy_by_device))
    SectionCard {
        Column(Modifier.padding(vertical = 8.dp)) {
            val names = real.associate { it.id to it.name }
            val baseKwh = l.home.total.kwh
            l.home.shares.forEach { sh ->
                ShareRow(names[sh.id] ?: sh.id, sh.kwh, if (baseKwh > 0) sh.kwh / baseKwh else 0.0, sh.cost, locale) { onOpenDevice(sh.id) }
            }
            l.home.untrackedKwh?.takeIf { it > 0.0005 }?.let { u ->
                ShareRow(stringResource(R.string.home_energy_untracked), u, if (baseKwh > 0) u / baseKwh else 0.0, 0.0, locale, muted = true, onClick = null)
            }
        }
    }
    if (l.home.meter != null) {
        Text(
            stringResource(R.string.home_energy_meter_hint),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
    }
}

/** Cihaz payı satırı: ad, kWh ve yüzde; altında oranlı çubuk. */
@Composable
private fun ShareRow(
    name: String, kwh: Double, share: Double, cost: Double, locale: java.util.Locale,
    muted: Boolean = false, onClick: (() -> Unit)?,
) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val pct = (share * 100).roundToInt()
    Column(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.tvFocusRing(RoundedCornerShape(14.dp), inside = true).clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (muted) scheme.onSurfaceVariant else scheme.onSurface, modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                DailySummary.formatKwh(kwh) + (if (cost > 0) " · " + EnergyFormat.money(cost, locale) else "") + " · $pct%",
                style = MaterialTheme.typography.bodyMedium.merge(TabularStyle), fontWeight = FontWeight.SemiBold,
                color = if (muted) scheme.onSurfaceVariant else scheme.onSurface,
            )
        }
        // Pay çubuğu: yumuşak sis kanalı içinde ipeksi deniz köpüğü → sis mavisi dolgu; değişince akarak büyür.
        val track = if (dark) scheme.surfaceContainerLowest.copy(alpha = 0.8f) else scheme.surfaceContainerHigh.copy(alpha = 0.7f)
        val shown by androidx.compose.animation.core.animateFloatAsState(
            share.toFloat().coerceIn(0.01f, 1f),
            androidx.compose.animation.core.tween(500, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            label = "shareBar",
        )
        Box(Modifier.padding(top = 7.dp).fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(track)) {
            Box(
                Modifier.fillMaxWidth(shown).height(6.dp).clip(RoundedCornerShape(50))
                    .background(
                        if (muted) Brush.horizontalGradient(listOf(scheme.outline.copy(alpha = 0.7f), scheme.outline.copy(alpha = 0.4f)))
                        else Brush.horizontalGradient(listOf(next.glowPrimary.copy(alpha = 0.92f), next.glowAzure.copy(alpha = if (dark) 0.75f else 0.70f))),
                    ),
            )
        }
    }
}

/**
 * "Buluttan al": eWeLink ve Tuya'dan güncel durumu ve Tuya prizlerinin sayaç kayıtlarını hemen ister (izleme
 * kapalıysa yalnız cihaz listesi tazelenir). Sonuç gelince rapor kendiliğinden yenilenir.
 */
@Composable
fun CloudFetchButton(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val shape = androidx.compose.foundation.shape.CircleShape
    Row(
        modifier
            .padding(start = 8.dp, top = 6.dp, bottom = 6.dp)
            .tvFocusRing(shape)
            .heightIn(min = 40.dp)
            .nextGlass(shape = shape, fill = LocalNextColors.current.glassElevated)
            .clickable(enabled = !busy, role = androidx.compose.ui.semantics.Role.Button) {
                busy = true
                scope.launch {
                    Actions.refresh(context)
                    // Ağ isteklerine süre tanı; art arda basma tek isteğe iner.
                    kotlinx.coroutines.delay(4_000)
                    busy = false
                }
            }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) androidx.compose.material3.CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        else androidx.compose.material3.Icon(
            androidx.compose.material.icons.Icons.Rounded.Refresh, contentDescription = null, Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            stringResource(R.string.cloud_fetch),
            style = MaterialTheme.typography.labelLarge,
            color = if (busy) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
    }
}
