package com.macerce.switchguard.ui

import androidx.compose.material.icons.rounded.Webhook
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Switch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.macerce.switchguard.R
import com.macerce.switchguard.core.AutomationTab
import com.macerce.switchguard.core.DeviceAlertSummary
import com.macerce.switchguard.core.DeviceCategory
import com.macerce.switchguard.core.DeviceKinds
import com.macerce.switchguard.core.DeviceRules
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.EventType
import com.macerce.switchguard.core.QuietHours
import com.macerce.switchguard.core.Readiness
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.theme.Brand
import com.macerce.switchguard.ui.theme.upperUi
import com.macerce.switchguard.ui.theme.AmbientBackdrop
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.StatusColors
import com.macerce.switchguard.ui.theme.TelemetryBeacon
import com.macerce.switchguard.ui.theme.nextGlass
import com.macerce.switchguard.ui.theme.tileColor
import kotlinx.coroutines.delay

/** Uyarılar sekmesinin alt sayfası ([id]: cihaz ya da koşullu uyarı kimliği); null = sekmenin kendisi. */
private data class AlertsRoute(val kind: Kind, val id: String = "") : java.io.Serializable {
    enum class Kind { DEVICE_RULES, EDITOR, ALARM, QUIET, SMART, CATEGORIES }
}

/**
 * Uyarılar sekmesi: uygulamanın asıl işi. Yukarıdan aşağı durum kartı (alarm hazır mı), cihaz uyarıları (cihaz başına
 * özet, dokununca uyarı kuralları), koşullu uyarılar (alarm/bildirim veren otomasyonlar) ve uyarı ayarları
 * (Alarm, Sessiz saatler, İkinci kişiye haber ver). Alt sayfalar bu sekmede açılır; geri tuşu listeye döner.
 * [onOpenPermissions]: durum kartındaki "Düzelt" Ayarlar › İzinler'i açar.
 */
@Composable
fun AlertsScreen(modifier: Modifier, onOpenPermissions: () -> Unit) {
    var route by rememberSaveable { mutableStateOf<AlertsRoute?>(null) }
    // Kumanda: alt sayfadan dönünce odak açan satıra verilir. Yalnızca dönüşte istenir: açılışta istenirse
    // geçiş sürerken çıkan listedeki satıra odaklanır, liste kalkınca odak kaybolur.
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreFocus by remember { mutableStateOf<String?>(null) }
    var dialog by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val showDialog: ((@Composable () -> Unit)?) -> Unit = { dialog = it }
    // Alt sayfadan dönünce liste kaldığı yerden sürsün.
    val scroll = rememberScrollState()
    val back = { restoreFocus = opened; route = null }
    BackHandler(enabled = route != null) { back() }

    Box(modifier.fillMaxSize()) {
    AmbientBackdrop()
    AnimatedContent(
        targetState = route,
        transitionSpec = {
            // Ayarlar'daki gibi: ileri sağdan, geri soldan.
            val forward = targetState != null
            (slideInHorizontally { w -> if (forward) w / 4 else -w / 4 } + fadeIn()) togetherWith
                (slideOutHorizontally { w -> if (forward) -w / 4 else w / 4 } + fadeOut())
        },
        modifier = Modifier.fillMaxSize(),
        label = "alertsPage",
    ) { target ->
        when (target?.kind) {
            null -> AlertsHome(
                scroll = scroll,
                focusKey = restoreFocus,
                onFocusRestored = { restoreFocus = null },
                onOpen = { r, key -> opened = key; route = r },
                showDialog = showDialog,
                onOpenPermissions = onOpenPermissions,
            )
            AlertsRoute.Kind.DEVICE_RULES -> DeviceAlertRulesPage(target.id, onBack = back)
            AlertsRoute.Kind.EDITOR -> {
                val context = LocalContext.current
                val store = remember { Store.get(context) }
                val version by store.version.collectAsStateWithLifecycle()
                // Açılıştaki kayıt: silince çıkış geçişinde başlık "Yeni uyarı"ya dönmesin.
                val initial = remember(target.id) { store.automations.firstOrNull { it.id == target.id } }
                AutomationEditor(
                    tab = AutomationTab.ALERTS,
                    initial = initial,
                    // Gruplar ve uyarı kategorileri de cihaz gibi seçilir.
                    devices = remember(version) { automationDevices(store.snapshotsForRules, context.resources) },
                    modifier = Modifier,
                    onSave = { store.saveAutomation(it); back() },
                    onDelete = { store.deleteAutomation(target.id); back() },
                    onBack = back,
                )
            }
            AlertsRoute.Kind.ALARM -> SettingsSubPage(SettingsPage.ALARM, onBack = back, showDialog = showDialog)
            AlertsRoute.Kind.QUIET -> SettingsSubPage(SettingsPage.QUIET, onBack = back, showDialog = showDialog)
            AlertsRoute.Kind.SMART -> SettingsSubPage(SettingsPage.SMART, onBack = back, showDialog = showDialog)
            AlertsRoute.Kind.CATEGORIES -> CategoriesPage(onBack = back)
        }
    }
    }

    dialog?.invoke()
}

@Composable
private fun AlertsHome(
    scroll: ScrollState,
    focusKey: String?,
    onFocusRestored: () -> Unit,
    onOpen: (AlertsRoute, String) -> Unit,
    showDialog: ((@Composable () -> Unit)?) -> Unit,
    onOpenPermissions: () -> Unit,
) {
    val context = LocalContext.current
    val tv = LocalIsTv.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    // İzin ve ses ayarları uygulamaya dönünce yeniden okunsun.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val s = remember(version, resumed) { store }
    val monitoring = remember(version) { store.monitoringEnabled }
    val issues = remember(version, resumed) { Readiness.issues(readinessInput(context, store)) }
    // Cihazlar ekranındaki sırayla (öncelikliler, kategoriler).
    val devices = remember(version) { store.deviceLayout.sections(store.snapshots).flatMap { it.devices } }
    val monitoredIds = remember(version) { store.monitoredIds() }
    val rules = remember(version) { store.rules }
    val alerts = remember(version) { AutomationTab.ALERTS.of(store.automations) }
    val allDevices = remember(version) { automationDevices(store.snapshotsForRules, context.resources) }
    val categoryOf = remember(version) { { id: String -> (rules[id] ?: DeviceRules()).effectiveCategory } }
    val counts = remember(version) { categoryCounts(store.snapshots, categoryOf) }
    var filter by rememberSaveable { mutableStateOf<DeviceCategory?>(null) }
    val shown = devices.filter { filter == null || categoryOf(it.id) == filter }

    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    fun focus(key: String) = Modifier.focusRequester(requesters.getOrPut(key) { FocusRequester() })
    LaunchedEffect(focusKey) {
        val key = focusKey ?: return@LaunchedEffect
        if (tv) {
            // Çıkan alt sayfa geçiş bitince kaldırılır; odağı ondan önce verirsek kaldırılırken sıfırlanabiliyor.
            delay(450)
            for (attempt in 1..20) {
                val ok = runCatching { requesters[key]?.requestFocus() }.getOrNull()
                if (ok != null && ok != false) break
                delay(50)
            }
        }
        onFocusRestored()
    }

    Column(Modifier.fillMaxSize()) {
        AppTopBar(stringResource(R.string.tab_alerts))
        Column(Modifier.verticalScroll(scroll).padding(bottom = tabBottomClearance())) {
            AlertStatusCard(
                monitoring = monitoring,
                hasAccount = s.hasAnyAccount,
                issues = issues.size,
                onFix = onOpenPermissions,
                onTest = { showDialog { TestAlarmDialog(onDismiss = { showDialog(null) }) } },
            )
            PresenceCard(s)

            // ------------------------------------------------ Cihaz uyarıları
            SectionTitle(stringResource(R.string.section_device_alerts), Modifier.padding(top = 8.dp))
            SectionDescription(stringResource(R.string.section_device_alerts_desc))
            if (devices.isNotEmpty()) CategoryFilter(counts, filter) { filter = it }
            SectionCard {
                if (devices.isEmpty() || shown.isEmpty()) {
                    Text(
                        stringResource(if (devices.isEmpty()) R.string.no_devices else R.string.category_empty),
                        Modifier.padding(20.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                shown.forEachIndexed { i, d ->
                    if (i > 0) RowDivider(68.dp)
                    val summary = DeviceAlertSummary.of(rules[d.id] ?: DeviceRules(), d.id in monitoredIds, d.sensorOnly)
                    val key = "dev:" + d.id
                    DeviceAlertRow(d, summary, modifier = focus(key)) { onOpen(AlertsRoute(AlertsRoute.Kind.DEVICE_RULES, d.id), key) }
                }
            }

            // ------------------------------------------------ Koşullu uyarılar
            SectionTitle(stringResource(R.string.section_conditional_alerts))
            SectionDescription(stringResource(R.string.conditional_alerts_desc))
            if (alerts.isEmpty()) {
                SectionCard {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        HueIcon(Icons.Rounded.Timer, Hue.SLATE)
                        Spacer(Modifier.width(16.dp))
                        Text(
                            stringResource(R.string.conditional_alerts_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    alerts.forEach { a ->
                        val key = "alert:" + a.id
                        AutomationCard(
                            a, allDevices,
                            onClick = { onOpen(AlertsRoute(AlertsRoute.Kind.EDITOR, a.id), key) },
                            onToggle = { store.saveAutomation(a.copy(enabled = it)) },
                            modifier = focus(key),
                        )
                    }
                }
            }
            // Listenin altında tam genişlik: kumandada yukarı/aşağıyla doğrudan ulaşılır (başlığın sağında
            // dururken tam genişlik satırlar arasında atlanıyordu).
            AddTile(stringResource(R.string.automation_add), focus("add").padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                onOpen(AlertsRoute(AlertsRoute.Kind.EDITOR, NEW_AUTOMATION), "add")
            }

            // ------------------------------------------------ Uyarı ayarları (Ayarlar'dan taşındı)
            SectionTitle(stringResource(R.string.section_alert_settings))
            SectionCard {
                MenuRow(
                    Icons.Rounded.NotificationsActive, Hue.RED, stringResource(R.string.section_alarm),
                    onClick = { onOpen(AlertsRoute(AlertsRoute.Kind.ALARM), "alarm") }, modifier = focus("alarm"),
                    summary = alarmSummary(s),
                )
                RowDivider(68.dp)
                MenuRow(
                    Icons.AutoMirrored.Rounded.Label, Hue.ORANGE, stringResource(R.string.categories_title),
                    onClick = { onOpen(AlertsRoute(AlertsRoute.Kind.CATEGORIES), "categories") }, modifier = focus("categories"),
                    summary = stringResource(
                        R.string.categories_summary,
                        counts[DeviceCategory.CRITICAL] ?: 0, counts[DeviceCategory.IMPORTANT] ?: 0, counts[DeviceCategory.NORMAL] ?: 0,
                    ),
                )
                RowDivider(68.dp)
                MenuRow(
                    Icons.Rounded.Bedtime, Hue.INDIGO, stringResource(R.string.section_quiet_hours),
                    onClick = { onOpen(AlertsRoute(AlertsRoute.Kind.QUIET), "quiet") }, modifier = focus("quiet"),
                    summary = quietSummary(s.quietHours),
                    // Videodaki gibi sessiz saatler buradan tek dokunuşla açılıp kapanır.
                    trailing = {
                        Switch(
                            checked = s.quietHours.enabled,
                            onCheckedChange = { store.quietHours = s.quietHours.copy(enabled = it) },
                            modifier = Modifier.tvFocusRing(),
                        )
                    },
                )
                RowDivider(68.dp)
                // Kısa kopmaları yok say (Ayarlar › İzleme'deki ayarın kısayolu).
                val graceOptions = listOf(0, 30, 60, 120, 300)
                val graceTitle = stringResource(R.string.offline_grace)
                val graceDesc = stringResource(R.string.offline_grace_desc)
                MenuRow(
                    Icons.Rounded.WifiOff, Hue.SLATE, graceTitle,
                    onClick = {
                        showDialog {
                            ChoiceDialog(
                                graceTitle, graceDesc, graceOptions, s.offlineGraceSec, { graceLabel(it) },
                                onPick = { store.offlineGraceSec = it }, onDismiss = { showDialog(null) },
                            )
                        }
                    },
                    summary = graceLabel(s.offlineGraceSec),
                )
                RowDivider(68.dp)
                MenuRow(
                    Icons.AutoMirrored.Rounded.Send, Hue.BLUE, stringResource(R.string.tg_title),
                    onClick = { showDialog { TelegramDialog(store) { showDialog(null) } } },
                    summary = escalationSummary(s),
                )
                RowDivider(68.dp)
                MenuRow(
                    Icons.Rounded.Webhook, Hue.TEAL, stringResource(R.string.hooks_title),
                    onClick = { showDialog { HooksDialog(store) { showDialog(null) } } },
                    summary = hooksSummary(s),
                )
                RowDivider(68.dp)
                MenuRow(
                    Icons.Rounded.AutoAwesome, Hue.AMBER, stringResource(R.string.smart_title),
                    onClick = { onOpen(AlertsRoute(AlertsRoute.Kind.SMART), "smart") }, modifier = focus("smart"),
                    summary = stringResource(R.string.smart_summary),
                )
            }
        }
    }
}

/** "Ekle" kutucuğu: listenin altında, ışıklı camgöbeği kenarlı cam hap; marka renginde artı ve metin. */
@Composable
private fun AddTile(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier.fillMaxWidth().height(56.dp)
            .tvFocusRing(shape)
            .nextGlass(shape = shape, accentBorder = primary)
            .clickable(onClick = onClick, role = Role.Button),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Add, null, tint = primary)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = primary)
    }
}

/** Bölüm başlığının altındaki kısa açıklama. */
@Composable
private fun SectionDescription(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 10.dp),
    )
}

@Composable
private fun quietSummary(q: QuietHours): String {
    val context = LocalContext.current
    return if (!q.enabled) stringResource(R.string.state_off_title)
    else stringResource(R.string.time_range, formatMinute(context, q.startMinute), formatMinute(context, q.endMinute))
}

/**
 * Kalkan hazırlık HUD'ı: izleme kapalı (başlat), alarm ulaşmayabilir (telefon ayarı sorunları → Ayarlar › İzinler) ya da
 * alarm hazır; her durumda test alarmı. Cihazlar ekranındaki koruma ve "Alarm size ulaşmayabilir" kartlarını
 * özetler, onların yerini almaz.
 */
@Composable
private fun AlertStatusCard(monitoring: Boolean, hasAccount: Boolean, issues: Int, onFix: () -> Unit, onTest: () -> Unit) {
    val context = LocalContext.current
    val dark = LocalDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val next = LocalNextColors.current
    val problem = monitoring && issues > 0
    // Durum rengi: kapalı nötr, sorun kehribar, hazır camgöbeği-zümrüt (tek bakışta okunur).
    val spec = tween<Color>(durationMillis = 380, easing = FastOutSlowInEasing)
    val accent by animateColorAsState(
        when {
            !monitoring -> scheme.outline
            problem -> next.glowAmber
            else -> scheme.primary
        },
        spec, label = "alertAccent",
    )
    // İpeksi durum geçişi: sorun varken bal sisi, hazırken deniz köpüğü sisi, kapalıyken dingin bulut.
    val silkTargets = when {
        problem -> if (dark) listOf(Color(0xFF2F2920), Color(0xFF26252C), Color(0xFF1E2332))
        else listOf(Color(0xFFFDF3E2), Color(0xFFFAF6EF), Color(0xFFF2F5FA))
        monitoring -> if (dark) listOf(Color(0xFF1B3036), Color(0xFF1A2733), Color(0xFF1E2438))
        else listOf(Color(0xFFE5F6F0), Color(0xFFF0F8FA), Color(0xFFEEF2FB))
        else -> if (dark) listOf(Color(0xFF1F2633), Color(0xFF1B2230), Color(0xFF1C2132))
        else listOf(Color(0xFFFFFFFF), Color(0xFFF6F8FB), Color(0xFFF1F4F9))
    }
    val s0 by animateColorAsState(silkTargets[0], spec, label = "alertSilk0")
    val s1 by animateColorAsState(silkTargets[1], spec, label = "alertSilk1")
    val s2 by animateColorAsState(silkTargets[2], spec, label = "alertSilk2")
    val beaconColor = when {
        !monitoring -> scheme.outline
        problem -> StatusColors.warning
        else -> StatusColors.online
    }
    val (title, body) = when {
        !monitoring -> stringResource(R.string.alerts_monitoring_off) to stringResource(R.string.alerts_monitoring_off_desc)
        problem -> stringResource(R.string.ready_title) to pluralStringResource(R.plurals.alerts_issues_n, issues, issues)
        else -> stringResource(R.string.alerts_ready) to stringResource(R.string.alerts_ready_desc)
    }
    val shape = RoundedCornerShape(26.dp)

    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = shape,
        brush = Brush.linearGradient(colorStops = arrayOf(0f to s0, 0.55f to s1, 1f to s2)),
    ) {
        Column(
            Modifier
                .drawBehind {
                    // Sağ üst köşeden akan ince durum ışığı: kartın canlılığını gösterir, yazının arkasında kontrastı bozmaz.
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to accent.copy(alpha = if (dark) 0.14f else 0.09f),
                                0.5f to accent.copy(alpha = if (dark) 0.05f else 0.03f),
                                1.0f to Color.Transparent,
                            ),
                            center = Offset(size.width * 0.86f, 0f),
                            radius = size.width * 0.62f,
                        ),
                        radius = size.width * 0.62f,
                        center = Offset(size.width * 0.86f, 0f),
                    )
                }
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Kalkan küresi: çift halka + çekirdek.
                Box(
                    Modifier.size(60.dp).drawBehind {
                        val r = size.minDimension / 2
                        // Dağınık pastel küre: sert halkalar yerine fısıltı kadar ince iki iz.
                        drawCircle(
                            Brush.radialGradient(
                                listOf(accent.copy(alpha = if (dark) 0.20f else 0.14f), accent.copy(alpha = if (dark) 0.06f else 0.04f)),
                                center = center, radius = r,
                            ),
                            radius = r,
                        )
                        drawCircle(accent.copy(alpha = 0.16f), radius = r * 0.98f, style = androidx.compose.ui.graphics.drawscope.Stroke(0.8.dp.toPx()))
                        drawCircle(accent.copy(alpha = 0.09f), radius = r * 0.78f, style = androidx.compose.ui.graphics.drawscope.Stroke(0.8.dp.toPx()))
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        when {
                            !monitoring -> Icons.Rounded.RemoveModerator
                            problem -> Icons.Rounded.GppMaybe
                            else -> Icons.Rounded.Shield
                        },
                        contentDescription = null,
                        tint = if (monitoring) accent else scheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    // Durum rozeti: canlı LED + net etiket (metin her temada onSurface; kontrast sabit).
                    Row(
                        Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = if (dark) 0.13f else 0.09f), CircleShape)
                            .border(0.85.dp, accent.copy(alpha = if (dark) 0.22f else 0.18f), CircleShape)
                            .padding(start = 8.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TelemetryBeacon(color = beaconColor, active = monitoring && !problem, size = 9.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(
                            stringResource(if (monitoring) R.string.state_live_title else R.string.state_stopped).upperUi(),
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(title, style = MaterialTheme.typography.titleLarge, color = scheme.onSurface)
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Asıl işlem: izlemeyi başlat (hesap yoksa giriş) ya da sorunları düzelt; alarm hazırsa yalnızca test.
                val primary = when {
                    !monitoring && hasAccount -> R.string.action_start_monitoring
                    !monitoring -> R.string.action_login
                    problem -> R.string.ready_fix
                    else -> null
                }
                if (primary != null) {
                    HudPill(
                        text = stringResource(primary),
                        icon = if (!monitoring && hasAccount) Icons.Rounded.PlayArrow else if (problem) Icons.Rounded.GppMaybe else null,
                        filled = true,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            when {
                                problem -> onFix()
                                hasAccount -> Actions.startMonitoring(context)
                                else -> LoginActivity.start(context)
                            }
                        },
                    )
                }
                HudPill(
                    text = stringResource(R.string.test_alarm),
                    icon = Icons.Rounded.NotificationsActive,
                    filled = false,
                    modifier = if (primary != null) Modifier.weight(1f) else Modifier.fillMaxWidth(),
                    onClick = onTest,
                )
            }
        }
    }
}

/** HUD'ın ince 46dp hap düğmesi: dolu (ana eylem, camgöbeği geçiş) ya da cam çerçeveli (test). */
@Composable
private fun HudPill(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, filled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val next = LocalNextColors.current
    val shape = CircleShape
    val fg = if (filled) (if (dark) scheme.onPrimary else Color.White) else scheme.onSurface
    // Yumuşak hap: dolu stilde ipeksi deniz köpüğü → gökyüzü geçişi (yazı kontrastı her iki temada ≥ 4.5:1),
    // çerçeveli stilde buzlu cam ve fısıltı kenar.
    val look = if (filled) {
        val brush = if (dark) Brush.horizontalGradient(listOf(scheme.primary, lerp(scheme.primary, scheme.secondary, 0.38f)))
        else Brush.horizontalGradient(listOf(Color(0xFF237B70), Color(0xFF2E6F86)))
        Modifier.background(brush, shape)
            .border(0.85.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.26f else 0.22f), Color.Transparent)), shape)
    } else {
        Modifier.background(Brush.verticalGradient(listOf(next.glassElevated, next.glassFill)), shape)
            .border(0.85.dp, Brush.verticalGradient(listOf(scheme.primary.copy(alpha = 0.30f), scheme.primary.copy(alpha = 0.10f))), shape)
    }
    Row(
        modifier
            .tvFocusRing(shape)
            .height(46.dp)
            .clip(shape)
            .then(look)
            .clickable(onClick = onClick, role = Role.Button)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (filled) fg else scheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Cihaz uyarıları satırı: tür simgesi, ad (özel ses, kritik rozeti) ve alarm/bildirim verilen olaylar. */
@Composable
private fun DeviceAlertRow(device: DeviceSnapshot, summary: DeviceAlertSummary, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val resources = LocalResources.current
    val scheme = MaterialTheme.colorScheme
    val kind = remember(device.name, device.isMultiChannel, device.hasEnergy, device.cloud) { DeviceKinds.of(device) }
    val texts = DeviceAlertSummary.Texts(
        notMonitored = stringResource(R.string.device_alerts_not_monitored),
        none = stringResource(R.string.device_alerts_none),
        alarm = { resources.getString(R.string.device_alerts_alarm, it) },
        notify = { resources.getString(R.string.device_alerts_notify, it) },
        event = { resources.getString(it.shortTitle()) },
    )
    Row(
        modifier
            .tvFocusRing(RoundedCornerShape(16.dp), inside = true)
            .clickable(onClick = onClick, role = Role.Button)
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HueIcon(kind.icon(), if (summary.monitored) Hue.TEAL else Hue.SLATE)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    device.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (summary.monitored && summary.customSound) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Rounded.MusicNote, stringResource(R.string.device_sound), Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                }
                if (summary.category.hue() != null) {
                    Spacer(Modifier.width(8.dp))
                    CategoryBadge(summary.category)
                }
            }
            summary.lines(texts).forEach { line ->
                Text(line, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = scheme.onSurfaceVariant)
    }
}

/** Olayların kısa adı (cihaz uyarıları özetinde: "Kapanınca, Çevrimdışı olunca"). */
private fun EventType.shortTitle(): Int = when (this) {
    EventType.TURNED_OFF -> R.string.evt_turned_off
    EventType.TURNED_ON -> R.string.evt_turned_on
    EventType.WENT_OFFLINE -> R.string.evt_went_offline
    EventType.CAME_ONLINE -> R.string.evt_came_online
}

/** Uyarı kategorileri sayfası: kategori başına sessiz saat seçimi. */
@Composable
private fun CategoriesPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val bypass = remember(version) { store.quietBypass }
    val counts = remember(version) { categoryCounts(store.snapshots, store::categoryOf) }
    Column(Modifier.fillMaxSize()) {
        AppTopBar(stringResource(R.string.categories_title), navigationIcon = { BackButton(onBack) }, small = true)
        Column(Modifier.focusGroup().verticalScroll(rememberScrollState()).padding(bottom = tabBottomClearance())) {
            CategoriesContent(counts, bypass) { store.quietBypass = it }
        }
    }
}

/** Bir cihazın uyarı kuralları sayfası (Uyarılar › Cihaz uyarıları'ndan): cihaz sayfasındaki bölümün aynısı. */
@Composable
private fun DeviceAlertRulesPage(deviceId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val tv = LocalIsTv.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val device = remember(version) { store.snapshots.firstOrNull { it.id == deviceId } }
    // Kumanda: sayfa açılınca odak ilk öğeye, izle anahtarına (gruba istenirse sağdaki anahtar atlanıp
    // soldaki ilk kural düğmesine gidiyor, sayfa da aşağı kayıyor).
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (!tv) return@LaunchedEffect
        for (attempt in 1..20) {
            val ok = runCatching { first.requestFocus() }.getOrNull()
            if (ok != null && ok != false) break
            delay(50)
        }
    }
    Column(Modifier.fillMaxSize()) {
        AppTopBar(stringResource(R.string.device_alert_rules), navigationIcon = { BackButton(onBack) }, small = true)
        if (device == null) {
            Text(stringResource(R.string.device_missing), Modifier.padding(24.dp))
            return
        }
        Column(Modifier.focusGroup().verticalScroll(rememberScrollState()).padding(bottom = tabBottomClearance())) {
            Row(Modifier.padding(horizontal = 24.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                DeviceGlyph(device, active = false, size = 40)
                Spacer(Modifier.width(12.dp))
                Text(device.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            DeviceAlertRules(deviceId, focusRequester = first)
        }
    }
}
