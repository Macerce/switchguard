package com.macerce.switchguard.ui

import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Bolt
import com.macerce.switchguard.ui.theme.Brand
import com.macerce.switchguard.ui.theme.upperUi
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.tileColor
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.GlassIconButton
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.NextSegmentedBar
import com.macerce.switchguard.ui.theme.TabularStyle
import com.macerce.switchguard.ui.theme.TelemetryBeacon
import com.macerce.switchguard.ui.theme.nextGlass
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.PathEffect
import android.content.ClipData
import android.content.ClipboardManager
import android.text.format.DateFormat as AndroidDateFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.macerce.switchguard.core.EnergyPeriod
import com.macerce.switchguard.core.EnergyReport
import com.macerce.switchguard.core.EnergySummary
import com.macerce.switchguard.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDateRangePickerState
import com.macerce.switchguard.core.EnergyRange
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macerce.switchguard.R
import com.macerce.switchguard.api.ApiException
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.DeviceTimers
import com.macerce.switchguard.core.RepeatTimer
import com.macerce.switchguard.core.TimerEntry
import com.macerce.switchguard.data.MetricsLog
import com.macerce.switchguard.service.DailySummary
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

fun formatWatts(w: Double): String =
    if (w >= 1000) String.format(Locale.getDefault(), "%.2f kW", w / 1000)
    else String.format(Locale.getDefault(), "%.0f W", w)

fun formatNumber(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

// ---------------------------------------------------------------- enerji

/** Enerji ölçen cihazlarda: anlık değerler, bugün/bu ay tüketim ve gün/ay/yıl geçmişi + rapor. */
@Composable
fun EnergySection(device: DeviceSnapshot) {
    val context = LocalContext.current
    val metrics = remember { MetricsLog.get(context) }
    val metricsVersion by metrics.version.collectAsStateWithLifecycle()

    // Ekran açıkken cihazdan canlı güç iste; POW modelleri aksi halde seyrek gönderir.
    LaunchedEffect(device.id) {
        // Tuya prizleri gücü kendiliğinden bildirir; istek eWeLink'e özgü.
        if (device.cloud != Cloud.EWELINK) return@LaunchedEffect
        while (true) {
            Actions.requestLiveEnergy(context, device)
            delay(100_000)
        }
    }

    // SPM röle biriminde kanal kanal sayaç var (bkz. SpmHistory): "Tümü" ya da tek kanal seçilir.
    val channelMeters = device.uiid == com.macerce.switchguard.core.SpmHistory.UIID
    var meterChannel by rememberSaveable(device.id) { mutableStateOf(-1) }
    val meter = if (channelMeters && meterChannel >= 0) com.macerce.switchguard.core.SpmHistory.meterId(device.id, meterChannel) else device.id
    val now = System.currentTimeMillis()
    val today = DailySummary.startOfDay(now)
    val todayKwh = remember(metricsVersion, today, meter) { metrics.kwh(meter, today, now) }
    val month = remember(metricsVersion, today, meter) {
        val from = Calendar.getInstance().apply { timeInMillis = today; set(Calendar.DAY_OF_MONTH, 1) }.timeInMillis
        metrics.kwh(meter, from, now)
    }
    val hasData = remember(metricsVersion, meter) { metrics.hasPowerData(meter) }

    SectionTitle(stringResource(R.string.section_energy))
    // Tanıtım videosundaki düzen: üstte büyük "Anlık güç" kartı, altında 2x2 değer kutucukları.
    // Çevrimdışıyken son ölçüm anlık değer gibi gösterilmez.
    val live = device.online
    PowerHero(device.power?.takeIf { live }?.let(::formatWatts) ?: "–", live = live)
    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(stringResource(R.string.energy_voltage), device.voltage?.takeIf { live }?.let { String.format(Locale.getDefault(), "%.0f V", it) } ?: "–", Modifier.weight(1f))
            StatTile(stringResource(R.string.energy_current), device.current?.takeIf { live }?.let { String.format(Locale.getDefault(), "%.2f A", it) } ?: "–", Modifier.weight(1f))
        }
        if (channelMeters) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoicePill(stringResource(R.string.filter_all), meterChannel < 0, { meterChannel = -1 })
                for (ch in 0 until com.macerce.switchguard.core.SpmHistory.CHANNELS) {
                    ChoicePill(channelName(device, ch), meterChannel == ch, { meterChannel = ch })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(stringResource(R.string.energy_today), DailySummary.formatKwh(todayKwh), Modifier.weight(1f))
            StatTile(stringResource(R.string.energy_month), DailySummary.formatKwh(month), Modifier.weight(1f))
        }
    }
    SectionCard {
        if (!hasData) {
            Text(
                stringResource(R.string.energy_no_data),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        } else {
            EnergyHistory(device, metricsVersion, meter, meterChannel.takeIf { channelMeters && it >= 0 })
        }
    }
    Text(
        stringResource(R.string.energy_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

@Composable
internal fun Metric(label: String, value: String, big: Boolean = false) {
    Column {
        Text(label.upperUi(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = (if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium).merge(TabularStyle),
            fontWeight = if (big) FontWeight.Bold else FontWeight.SemiBold,
            color = if (big) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** Büyük anlık güç kartı: marka geçişli zemin, solda etiket ve kocaman değer, sağda şimşek. */
@Composable
private fun PowerHero(value: String, live: Boolean = true) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    // İpeksi deniz köpüğü → sis mavisi çapraz geçiş; canlıyken yoğunluk yumuşakça artar.
    val liveMix by animateFloatAsState(
        if (live) 1f else 0.4f,
        tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "powerHeroLive",
    )
    val silk = Brush.linearGradient(
        listOf(
            next.glowPrimary.copy(alpha = (if (dark) 0.13f else 0.09f) * liveMix).compositeOver(next.glassElevated),
            next.glowAzure.copy(alpha = (if (dark) 0.07f else 0.05f) * liveMix).compositeOver(next.glassElevated),
            next.glassFill,
        ),
    )
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(26.dp),
        brush = silk,
    ) {
        Row(
            Modifier.fillMaxWidth()
                .drawBehind {
                    // Sağdaki şimşeğin arkasında dağınık deniz köpüğü parıltısı.
                    val c = Offset(size.width - size.height * 0.6f, size.height / 2)
                    val r = size.height * 1.4f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to next.glowPrimary.copy(alpha = (if (dark) 0.18f else 0.11f) * liveMix),
                                0.5f to next.glowAzure.copy(alpha = (if (dark) 0.06f else 0.04f) * liveMix),
                                1.0f to Color.Transparent,
                            ),
                            center = c, radius = r,
                        ),
                        radius = r, center = c,
                    )
                }
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TelemetryBeacon(color = if (live) scheme.primary else scheme.outline, active = live, size = 10.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.energy_live_power).upperUi(),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Text(
                    value,
                    style = MaterialTheme.typography.displaySmall.merge(TabularStyle),
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurface,
                    maxLines = 1,
                )
            }
            Box(
                Modifier.size(52.dp).clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(scheme.primary.copy(alpha = if (dark) 0.22f else 0.15f), next.glowAzure.copy(alpha = if (dark) 0.10f else 0.07f)),
                        ),
                        CircleShape,
                    )
                    .border(0.85.dp, Brush.verticalGradient(listOf(scheme.primary.copy(alpha = 0.24f), scheme.primary.copy(alpha = 0.06f))), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Bolt, null, tint = scheme.primary, modifier = Modifier.size(30.dp))
            }
        }
    }
}

/** Küçük değer kutucuğu (Gerilim, Akım, Bugün, Bu ay). */
@Composable
internal fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    // Yumuşak ipek değer hücresi: çok hafif deniz köpüğü → sis mavisi yıkama.
    val silk = Brush.linearGradient(
        listOf(
            next.glowPrimary.copy(alpha = if (dark) 0.08f else 0.05f).compositeOver(next.glassElevated),
            next.glowAzure.copy(alpha = if (dark) 0.04f else 0.03f).compositeOver(next.glassFill),
        ),
    )
    Column(
        modifier.nextGlass(shape = RoundedCornerShape(20.dp), brush = silk).padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            label.upperUi(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value, style = MaterialTheme.typography.titleLarge.merge(TabularStyle), fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
        )
    }
}

/**
 * Gün / ay / yıl seçilerek geçmiş tüketim: dönemler arasında ileri-geri, çubuk grafik (dokunulan çubuğun
 * değeri yazılır), toplam, maliyet ve en yüksek değerler; seçili dönem PDF ya da CSV rapor olarak kaydedilir.
 */
@Composable
private fun EnergyHistory(device: DeviceSnapshot, metricsVersion: Int, meter: String = device.id, channel: Int? = null) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val locale = resources.configuration.locales[0]
    val metrics = remember { MetricsLog.get(context) }
    val store = remember { Store.get(context) }
    val scope = rememberCoroutineScope()

    var period by rememberSaveable { mutableStateOf(EnergyPeriod.DAY) }
    var anchor by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var selected by remember(period, anchor) { mutableStateOf<Int?>(null) }
    var price by remember { mutableDoubleStateOf(store.priceFor(device.id)) }
    // Fiyat değişince maliyet yeniden hesaplansın.
    val tariff = remember(price) { store.tariffFor(device.id) }
    var editPrice by remember { mutableStateOf(false) }
    var chooseReport by remember { mutableStateOf(false) }
    var pickRange by remember { mutableStateOf(false) }
    /** Dışa aktarma için seçilen özel aralık [başlangıç, bitiş); null = ekrandaki gün/ay/yıl. */
    var customRange by remember { mutableStateOf<Pair<Long, Long>?>(null) }

    val now = System.currentTimeMillis()
    val (start, end) = EnergyReport.range(period, anchor)
    val isCurrent = now in start until end
    val first = remember(metricsVersion, meter) { metrics.firstPowerTime(meter) }
    // Yalnızca içinde bulunulan dönem yeni ölçümle değişir; geçmiş dönemler bir kez hesaplanır.
    val summary by produceState<EnergySummary?>(null, period, start, if (isCurrent) metricsVersion else -1, tariff, meter) {
        value = withContext(Dispatchers.IO) { metrics.summary(meter, period, start, tariff = tariff) }
    }
    // Veri kaynağı satırı (sayaç / watt ölçümü, son eşitleme): PDF ve CSV ile aynı metin.
    val sourceContext = LocalContext.current
    val sourceLocale = LocalConfiguration.current.locales[0]
    val source by produceState("", period, start, if (isCurrent) metricsVersion else -1, meter, sourceLocale) {
        value = withContext(Dispatchers.IO) {
            EnergyFormat.sourceText(sourceContext, metrics.counterEra(meter), metrics.counterSyncedUntil(meter), start,
                sourceLocale)
        }
    }

    // Tek kanal raporunda başlık ve dosya adı kanal adını da taşır.
    val channelTitle = channel?.let { channelName(device, it) }
    val reportDevice = if (channelTitle == null) device else device.copy(name = "${device.name} · $channelTitle")

    @Composable
    fun saver(format: EnergyExport.Format) =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val ok = runCatching { EnergyExport.write(context, uri, reportDevice, period, start, format, customRange, meter, channel) }.isSuccess
                Toast.makeText(
                    context, resources.getString(if (ok) R.string.energy_report_done else R.string.energy_report_failed),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    val pdfSaver = saver(EnergyExport.Format.PDF)
    val csvSaver = saver(EnergyExport.Format.CSV)

    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NextSegmentedBar(
            options = EnergyPeriod.entries,
            selected = period,
            onSelect = { period = it },
            label = { p -> energyPeriodLabel(p) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(
                onClick = { anchor = EnergyReport.shift(period, anchor, -1) },
                contentDescription = stringResource(R.string.energy_prev),
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                enabled = first != null && first < start,
            )
            Text(
                EnergyFormat.periodLabel(period, start, locale),
                style = MaterialTheme.typography.titleSmall.merge(TabularStyle),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                onClick = { anchor = EnergyReport.shift(period, anchor, 1) },
                contentDescription = stringResource(R.string.energy_next),
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                enabled = !isCurrent && start < now,
            )
        }

        val s = summary
        if (s == null) {
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (s.coveredMs == 0L) {
            Text(
                stringResource(R.string.energy_period_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric(stringResource(R.string.energy_total), DailySummary.formatKwh(s.kwh), big = true)
                if (tariff.hasPrice) Metric(stringResource(R.string.energy_cost), EnergyFormat.money(s.cost, locale))
            }
            PeriodBars(s, selected, locale) { selected = if (selected == it) null else it }
            val sel = selected?.let { s.buckets.getOrNull(it) }
            val peakText = stringResource(R.string.energy_peak)
            Text(
                if (sel != null) EnergyFormat.sliceLabel(period, sel, locale) + ": " + DailySummary.formatKwh(sel.kwh) +
                    (sel.peakWatts?.let { " · $peakText " + formatWatts(it) } ?: "") +
                    (if (tariff.hasPrice) " · " + EnergyFormat.money(sel.cost, locale) else "")
                else s.peak?.let { p ->
                    "$peakText: " + formatWatts(p.peakWatts!!) + " (" +
                        EnergyFormat.peakTime(if (period == EnergyPeriod.DAY) period else EnergyPeriod.YEAR, p.peakAt!!, locale) + ")"
                }.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Veri kaynağı ve kapsama: veri olmayan süre sıfır tüketim sanılmasın.
            val elapsed = (minOf(s.end, now) - s.start).coerceAtLeast(1)
            val coverPct = (s.coveredMs * 100 / elapsed).toInt().coerceIn(0, 100)
            if (source.isNotEmpty()) Text(
                stringResource(R.string.energy_source) + ": " + source + " · " + stringResource(R.string.energy_coverage) + " " +
                    stringResource(R.string.volume_pct, coverPct),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                s.avgWatts?.let { Metric(stringResource(R.string.energy_avg_power), formatWatts(it)) }
                EnergyFormat.averageLabel(period)?.let { label ->
                    s.avgPerActiveBucket?.let { Metric(stringResource(label), DailySummary.formatKwh(it)) }
                }
                s.busiest?.let { b ->
                    Metric(stringResource(EnergyFormat.busiestLabel(period)), EnergyFormat.sliceLabel(period, b, locale))
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // TV'de dosya kaydetme ekranı (DocumentsUI) yok.
            if (!LocalIsTv.current) {
                FilledTonalButton(onClick = { chooseReport = true }, enabled = s != null) {
                    Icon(Icons.Rounded.Description, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.energy_report), Modifier.padding(start = 8.dp))
                }
            }
            TextButton(onClick = { editPrice = true }, modifier = Modifier.tvFocusRing()) {
                Text(stringResource(R.string.energy_set_price) + when {
                    tariff is com.macerce.switchguard.core.Tariff.ThreeZone && tariff.hasPrice -> ": " + stringResource(R.string.tariff_three_short)
                    price > 0 -> ": " + EnergyFormat.money(price, locale)
                    else -> ""
                })
            }
        }
    }

    if (chooseReport) {
        AlertDialog(
            onDismissRequest = { chooseReport = false },
            title = { Text(stringResource(R.string.energy_report_title)) },
            text = {
                Column {
                    val range = customRange
                    Text(stringResource(R.string.energy_report_desc,
                        range?.let { EnergyFormat.rangeLabel(it.first, it.second, locale) } ?: EnergyFormat.periodLabel(period, start, locale)))
                    TextButton(onClick = { pickRange = true }) {
                        Text(stringResource(if (range == null) R.string.energy_report_range else R.string.energy_report_range_change))
                    }
                    if (range != null) TextButton(onClick = { customRange = null }) {
                        Text(stringResource(R.string.energy_report_range_clear, EnergyFormat.periodLabel(period, start, locale)))
                    }
                    TextButton(onClick = {
                        chooseReport = false
                        pdfSaver.launch(EnergyExport.fileName(context, reportDevice, period, start, EnergyExport.Format.PDF, range))
                    }) { Text(stringResource(R.string.energy_report_pdf)) }
                    TextButton(onClick = {
                        chooseReport = false
                        csvSaver.launch(EnergyExport.fileName(context, reportDevice, period, start, EnergyExport.Format.CSV, range))
                    }) { Text(stringResource(R.string.energy_report_csv)) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { chooseReport = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
    if (pickRange) {
        EnergyRangeDialog(
            initial = customRange ?: (start to minOf(end, now)),
            first = first,
            onDismiss = { pickRange = false },
            onPicked = { customRange = it; pickRange = false },
        )
    }
    if (editPrice) {
        val own = store.devicePrices[device.id]
        var text by remember { mutableStateOf(own?.let(::formatPrice) ?: "") }
        var asDefault by remember { mutableStateOf(store.energyPrice <= 0) }
        val symbol = EnergyFormat.currency()?.getSymbol(locale) ?: ""
        val fallback = store.energyPrice
        AlertDialog(
            onDismissRequest = { editPrice = false },
            title = { Text(stringResource(R.string.energy_price_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.energy_price_device_desc, device.name, symbol))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { v -> text = v.filter { it.isDigit() || it == ',' || it == '.' }.take(10) },
                        singleLine = true,
                        suffix = { Text("$symbol / kWh") },
                        placeholder = if (fallback > 0) ({ Text(formatPrice(fallback)) }) else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    if (fallback > 0) {
                        Text(
                            stringResource(R.string.energy_price_default_hint, EnergyFormat.money(fallback, locale)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { asDefault = !asDefault }.tvFocusRing(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = asDefault, onCheckedChange = null)
                        Text(stringResource(R.string.energy_price_as_default), Modifier.padding(start = 8.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val value = text.replace(',', '.').toDoubleOrNull()
                    store.setDevicePrice(device.id, value)
                    if (asDefault && value != null) store.energyPrice = value
                    price = store.priceFor(device.id)
                    editPrice = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { editPrice = false }) { Text(stringResource(android.R.string.cancel)) } },
        )
    }
}

private fun formatPrice(v: Double): String = java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString()

/** Gün / Ay / Yıl dönem adı (cihaz ve ev enerjisi seçicilerinde ortak). */
@Composable
internal fun energyPeriodLabel(p: EnergyPeriod): String = stringResource(
    when (p) {
        EnergyPeriod.DAY -> R.string.energy_period_day
        EnergyPeriod.MONTH -> R.string.energy_period_month
        EnergyPeriod.YEAR -> R.string.energy_period_year
    },
)

/**
 * Dönemin dilimleri dikey çubuklarla: camgöbeği → zümrüt geçişli dolgu, ince cam ızgara çizgileri; dokunulan çubuk
 * vurgulanır, diğerleri söner.
 */
@Composable
internal fun PeriodBars(summary: EnergySummary, selected: Int?, locale: Locale, onSelect: (Int) -> Unit) {
    val buckets = summary.buckets
    val max = buckets.maxOf { it.kwh }.takeIf { it > 0 } ?: 1.0
    val every = when (summary.period) { EnergyPeriod.DAY -> 3; EnergyPeriod.MONTH -> 5; EnergyPeriod.YEAR -> 1 }
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    // İpeksi deniz köpüğü → sis mavisi çubuklar; ızgara fısıltı kadar ince.
    val top = next.glowPrimary
    val bottom = next.glowAzure
    val grid = next.subtleDivider.copy(alpha = next.subtleDivider.alpha * 0.75f)
    Column {
        Text(
            if (buckets.any { it.kwh > 0 }) DailySummary.formatKwh(max) else "",
            style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(Modifier.fillMaxWidth().height(120.dp)) {
            // Izgara: üst, orta ve taban çizgileri (kesikli orta çizgi).
            Canvas(Modifier.matchParentSize()) {
                val stroke = 0.8.dp.toPx()
                drawLine(grid, Offset(0f, stroke / 2), Offset(size.width, stroke / 2), strokeWidth = stroke)
                drawLine(
                    grid, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), strokeWidth = stroke,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                )
                drawLine(grid, Offset(0f, size.height - stroke / 2), Offset(size.width, size.height - stroke / 2), strokeWidth = stroke)
            }
            Row(Modifier.matchParentSize(), verticalAlignment = Alignment.Bottom) {
                buckets.forEachIndexed { i, b ->
                    val lit = selected == null || selected == i
                    val litAlpha by animateFloatAsState(
                        if (lit) 1f else 0.30f,
                        tween(durationMillis = 300, easing = FastOutSlowInEasing),
                        label = "barAlpha",
                    )
                    Box(
                        Modifier.weight(1f).fillMaxHeight().clickable { onSelect(i) },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        val frac = (b.kwh / max).toFloat().coerceIn(if (b.kwh > 0) 0.02f else 0.005f, 1f)
                        Box(
                            Modifier.fillMaxWidth(0.68f)
                                .fillMaxHeight(frac)
                                .drawBehind {
                                    val alpha = litAlpha
                                    val corner = CornerRadius(minOf(5.dp.toPx(), size.width / 2))
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(
                                            listOf(top.copy(alpha = alpha * 0.92f), bottom.copy(alpha = alpha * 0.55f)),
                                        ),
                                        cornerRadius = corner,
                                        size = Size(size.width, size.height),
                                    )
                                    if (selected == i) {
                                        drawRoundRect(
                                            color = Color.White.copy(alpha = if (dark) 0.32f else 0.60f),
                                            cornerRadius = corner,
                                            size = Size(size.width, size.height),
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx()),
                                        )
                                    }
                                },
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            buckets.forEachIndexed { i, b ->
                Text(
                    if (i % every == 0) EnergyFormat.axisLabel(summary.period, b.start, locale) else "",
                    style = MaterialTheme.typography.labelSmall.merge(TabularStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Visible,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

// ---------------------------------------------------------------- zamanlayıcılar

/** Cihazın eWeLink zamanlayıcıları: telefon kapalıyken de cihazda çalışır. */
@Composable
fun TimersSection(device: DeviceSnapshot, refreshKey: Int = 0) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<TimerEntry>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<RepeatTimer?>(null) }
    val rules = remember(entries) { com.macerce.switchguard.data.Store.get(context).automations }

    LaunchedEffect(device.id, refreshKey) {
        Actions.loadTimers(context, device.id)
            .onSuccess { entries = it; error = null }
            .onFailure {
                // Ham API mesajı yerine kısa açıklama: internet yok ya da eWeLink hata kodu.
                error = when (it) {
                    is ApiException -> "eWeLink ${it.code}"
                    else -> resources.getString(R.string.state_no_internet)
                }
            }
    }

    fun save(id: String, timer: RepeatTimer?) {
        busy = true
        scope.launch {
            Actions.saveTimer(context, device, id, timer)
                .onSuccess { entries = it }
                .onFailure {
                    Toast.makeText(context, resources.getString(R.string.control_failed, it.message ?: ""), Toast.LENGTH_LONG).show()
                }
            busy = false
        }
    }

    SectionTitle(stringResource(R.string.section_timers))
    SectionCard {
        val list = entries
        when {
            error != null -> Text(stringResource(R.string.timers_load_failed, error ?: ""), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            list == null -> Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            else -> {
                if (list.isEmpty()) {
                    Text(stringResource(R.string.timers_empty), Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                list.forEachIndexed { i, e ->
                    if (i > 0) RowDivider(inset = 0.dp)
                    val t = e.timer
                    if (t == null) {
                        InfoRow(Icons.Rounded.Schedule, stringResource(R.string.timer_other), stringResource(R.string.timer_other_desc))
                    } else {
                        InfoRow(
                            Icons.Rounded.Schedule,
                            formatMinute(context, t.hour * 60 + t.minute) + " · " +
                                (if (device.isMultiChannel) channelName(device, t.channel) + " " else "") +
                                stringResource(if (t.on) R.string.auto_action_turn_on else R.string.auto_action_turn_off),
                            daysLabel(t.days) + (
                                if (!com.macerce.switchguard.core.DeviceUsage.isAppTimer(t.id)) ""
                                else "\n" + (com.macerce.switchguard.core.DeviceUsage.timerRule(t.id, rules)
                                    ?.let { resources.getString(R.string.usage_timer_rule, it.name) } ?: resources.getString(R.string.usage_timer_orphan))
                            ),
                            Modifier.tvFocusRing(RoundedCornerShape(12.dp), inside = true).clickable(enabled = !busy) { editing = t },
                        ) {
                            Switch(checked = t.enabled, enabled = !busy, onCheckedChange = { save(t.id, t.copy(enabled = it)) })
                        }
                    }
                }
                RowDivider(inset = 0.dp)
                val full = list.size >= DeviceTimers.MAX_TIMERS
                InfoRow(
                    Icons.Rounded.Add,
                    stringResource(R.string.timer_add),
                    if (full) stringResource(R.string.timer_full, DeviceTimers.MAX_TIMERS) else stringResource(R.string.timer_add_desc),
                    Modifier.tvFocusRing(RoundedCornerShape(12.dp), inside = true).clickable(enabled = !busy && !full) {
                        editing = RepeatTimer(com.macerce.switchguard.core.DeviceUsage.MANUAL_PREFIX + UUID.randomUUID().toString(), true, 7, 0, DeviceTimers.ALL_DAYS, 0, true)
                    },
                )
            }
        }
    }

    editing?.let { t ->
        TimerDialog(
            device = device,
            initial = t,
            isNew = entries?.none { it.timer?.id == t.id } ?: true,
            onSave = { save(it.id, it); editing = null },
            onDelete = { save(t.id, null); editing = null },
            onDismiss = { editing = null },
        )
    }
}

/** 0=Pazar düzenindeki günleri yerel kısa adlarla, Pazartesi'den başlayarak yazar. */
@Composable
internal fun daysLabel(days: Set<Int>): String {
    if (days.size == 7) return stringResource(R.string.days_every)
    if (days == setOf(1, 2, 3, 4, 5)) return stringResource(R.string.days_weekdays)
    if (days == setOf(0, 6)) return stringResource(R.string.days_weekend)
    return WEEK_ORDER.filter { it in days }.joinToString(", ") { dayName(it) }
}

private val WEEK_ORDER = listOf(1, 2, 3, 4, 5, 6, 0)

private fun dayName(cronDay: Int): String {
    val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_WEEK, cronDay + 1) } // Calendar: Pazar=1
    return AndroidDateFormat.format("EEE", cal).toString()
}

@Composable
private fun TimerDialog(
    device: DeviceSnapshot,
    initial: RepeatTimer,
    isNew: Boolean,
    onSave: (RepeatTimer) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val time = rememberTimePicker()
    var t by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (isNew) R.string.timer_add else R.string.timer_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val timeTitle = stringResource(R.string.timer_time)
                InfoRow(
                    Icons.Rounded.Schedule, timeTitle, formatMinute(context, t.hour * 60 + t.minute),
                    Modifier.clickable { time.pick(timeTitle, t.hour * 60 + t.minute) { m -> t = t.copy(hour = m / 60, minute = m % 60) } },
                )
                CapsulePicker(
                    options = listOf(true, false),
                    current = t.on,
                    onChange = { on -> t = t.copy(on = on) },
                    label = { on -> stringResource(if (on) R.string.auto_action_turn_on else R.string.auto_action_turn_off) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (device.isMultiChannel) {
                    Picker(stringResource(R.string.automation_channel), device.switches.keys.sorted(), t.channel,
                        { channelName(device, it) }) { t = t.copy(channel = it) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WEEK_ORDER.forEach { d ->
                        ChoicePill(
                            text = dayName(d).take(2),
                            selected = d in t.days,
                            onClick = { t = t.copy(days = if (d in t.days) t.days - d else t.days + d) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), enabled = t.days.isNotEmpty(), onClick = { onSave(t) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                if (!isNew) TextButton(modifier = Modifier.tvFocusRing(), onClick = onDelete) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

// ---------------------------------------------------------------- ham veri

/** Cihazın ham verisini panoya kopyalar (desteklenmeyen bir modeli bildirmek için). */
@Composable
fun RawDataRow(deviceId: String) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    InfoRow(
        Icons.Rounded.Code, stringResource(R.string.raw_data), stringResource(R.string.raw_data_desc),
        Modifier.clickable {
            scope.launch {
                Actions.rawParams(context, deviceId)
                    .onSuccess {
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("device", it))
                        Toast.makeText(context, R.string.raw_data_copied, Toast.LENGTH_SHORT).show()
                    }
                    .onFailure {
                        Toast.makeText(context, resources.getString(R.string.control_failed, it.message ?: ""), Toast.LENGTH_LONG).show()
                    }
            }
        },
    )
}

/**
 * Dışa aktarma için tarih aralığı: başlangıç ve bitiş günü (ikisi de dahil). Seçici UTC gece yarısı verir; yerel
 * günün başına çevrilir, bitiş ertesi günün başı olur. Gelecek günler ve ilk ölçümden önceki günler seçilemez.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EnergyRangeDialog(initial: Pair<Long, Long>, first: Long?, onDismiss: () -> Unit, onPicked: (Pair<Long, Long>) -> Unit) {
    val today = EnergyRange.toPickerDay(System.currentTimeMillis())
    val earliest = first?.let(EnergyRange::toPickerDay)
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = EnergyRange.toPickerDay(initial.first),
        initialSelectedEndDateMillis = EnergyRange.toPickerDay(initial.second - 1),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today && (earliest == null || utcTimeMillis >= earliest)
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            val a = state.selectedStartDateMillis
            val b = state.selectedEndDateMillis
            TextButton(enabled = a != null && b != null, onClick = { onPicked(EnergyRange.fromPicker(a!!, b!!)) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    ) {
        DateRangePicker(state, Modifier.weight(1f), title = {
            Text(stringResource(R.string.energy_report_range), Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp))
        })
    }
}
