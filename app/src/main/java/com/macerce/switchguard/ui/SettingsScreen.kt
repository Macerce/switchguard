package com.macerce.switchguard.ui

import androidx.compose.material.icons.rounded.Groups
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.runtime.key
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.macerce.switchguard.core.Escalation
import com.macerce.switchguard.core.Watchdog
import com.macerce.switchguard.service.WeeklyReport
import com.macerce.switchguard.service.WeeklyScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.text.format.DateFormat as AndroidDateFormat
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Wallpaper

import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import com.macerce.switchguard.core.HomeLauncher
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.macerce.switchguard.BuildConfig
import com.macerce.switchguard.R
import com.macerce.switchguard.core.AppLanguage
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.PhoneEntry
import com.macerce.switchguard.data.CrashLog
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.MonitorService
import com.macerce.switchguard.service.SummaryScheduler
import androidx.compose.foundation.border
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.macerce.switchguard.ui.theme.AmbientBackdrop
import com.macerce.switchguard.ui.theme.Brand
import com.macerce.switchguard.ui.theme.GlassCard
import com.macerce.switchguard.ui.theme.LocalNextColors
import com.macerce.switchguard.ui.theme.NextSectionOverline
import com.macerce.switchguard.ui.theme.TabularStyle
import com.macerce.switchguard.ui.theme.TelemetryBeacon
import com.macerce.switchguard.ui.theme.nextGlass
import com.macerce.switchguard.ui.theme.LocalDarkTheme
import com.macerce.switchguard.ui.theme.StatusColors
import com.macerce.switchguard.ui.theme.tileColor
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.onFocusChanged

/**
 * Ayarlar alt sayfaları. Ana sayfa yalnızca bunların listesidir; her biri dokununca açılır.
 * Alarm ve Sessiz saatler Uyarılar sekmesinin "Uyarı ayarları"ndan açılır (aynı sayfalar, bkz. [SettingsSubPage]).
 */
internal enum class SettingsPage(val title: Int) {
    ACCOUNTS(R.string.settings_accounts),
    ALARM(R.string.section_alarm),
    QUIET(R.string.section_quiet_hours),
    SUMMARY(R.string.section_summary),
    SMART(R.string.smart_title),
    LOCATION(R.string.settings_location),
    STANDBY(R.string.board_menu),
    MONITORING(R.string.section_monitoring),
    PERMISSIONS(R.string.section_permissions),
    BACKUP(R.string.settings_backup),
    QR(R.string.qr_title),
    ABOUT(R.string.settings_about),
}

/**
 * Ayarlar: üstte uygulama/plan kartı, altında gruplanmış kategoriler. Kategoriye dokununca kendi sayfası açılır;
 * geri tuşu (ya da sekmeye yeniden dokunmak) listeye döner. Kumandada listeye dönünce odak açılan satıra verilir.
 * [openPermissions]: başka sekmeden (Uyarılar'daki durum kartı) İzinler sayfasına gelindi; açılınca [onPermissionsOpened].
 */
@Composable
fun SettingsScreen(
    modifier: Modifier,
    homeRequests: Int = 0,
    openPermissions: Boolean = false,
    onPermissionsOpened: () -> Unit = {},
) {
    // İzinler'e gelindiyse liste hiç görünmeden (geçişsiz) o sayfayla açılır.
    var page by rememberSaveable { mutableStateOf(if (openPermissions) SettingsPage.PERMISSIONS else null) }
    var lastOpened by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    LaunchedEffect(openPermissions) {
        if (openPermissions) {
            page = SettingsPage.PERMISSIONS
            lastOpened = SettingsPage.PERMISSIONS
            onPermissionsOpened()
        }
    }
    var dialog by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val showDialog: ((@Composable () -> Unit)?) -> Unit = { dialog = it }
    BackHandler(enabled = page != null) { page = null }
    // Ayarlar sekmesine yeniden dokunulunca listeye dön (ilk değer sayılmaz).
    var seenRequests by rememberSaveable { mutableIntStateOf(homeRequests) }
    LaunchedEffect(homeRequests) {
        if (homeRequests != seenRequests) {
            seenRequests = homeRequests
            page = null
        }
    }

    Box(modifier.fillMaxSize()) {
    AmbientBackdrop()
    AnimatedContent(
        targetState = page,
        transitionSpec = {
            // İleri: yeni sayfa sağdan gelir; geri: liste soldan.
            val forward = targetState != null
            (slideInHorizontally { w -> if (forward) w / 4 else -w / 4 } + fadeIn()) togetherWith
                (slideOutHorizontally { w -> if (forward) -w / 4 else w / 4 } + fadeOut())
        },
        modifier = Modifier.fillMaxSize(),
        label = "settingsPage",
    ) { target ->
        if (target == null) {
            SettingsHome(
                focusPage = lastOpened,
                onFocusRestored = { lastOpened = null },
                onOpen = { lastOpened = it; page = it },
                showDialog = showDialog,
            )
        } else {
            SettingsSubPage(target, onBack = { page = null }, showDialog = showDialog)
        }
    }
    }

    dialog?.invoke()
}

@Composable
private fun SettingsHome(
    focusPage: SettingsPage?,
    onFocusRestored: () -> Unit,
    onOpen: (SettingsPage) -> Unit,
    showDialog: ((@Composable () -> Unit)?) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val tv = LocalIsTv.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val s = remember(version, resumed) { store }

    // Kumanda: alt sayfadan dönünce odak o sayfanın satırına.
    val requesters = remember { SettingsPage.entries.associateWith { FocusRequester() } }
    LaunchedEffect(focusPage) {
        val target = focusPage ?: return@LaunchedEffect
        if (tv) {
            // Çıkan alt sayfa geçiş bitince kaldırılır; odağı ondan önce verirsek kaldırılırken sıfırlanabiliyor.
            delay(450)
            for (attempt in 1..20) {
                val ok = runCatching { requesters.getValue(target).requestFocus() }.getOrNull()
                if (ok != null && ok != false) break
                delay(50)
            }
        }
        onFocusRestored()
    }
    fun row(p: SettingsPage) = Modifier.focusRequester(requesters.getValue(p))

    Column(Modifier.fillMaxSize()) {
        AppTopBar(stringResource(R.string.tab_settings))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = tabBottomClearance())) {
            AppCard()

            SectionTitle(stringResource(R.string.settings_group_connections))
            SectionCard {
                MenuRow(
                    Icons.Rounded.Hub, Hue.TEAL, stringResource(R.string.settings_accounts),
                    onClick = { onOpen(SettingsPage.ACCOUNTS) }, modifier = row(SettingsPage.ACCOUNTS),
                    summary = accountsSummary(s),
                    warning = if (s.sessionLost) stringResource(R.string.session_lost_title) else null,
                )
            }

            // Alarm, Sessiz saatler ve İkinci kişiye haber ver Uyarılar sekmesinde ("Uyarı ayarları").
            SectionTitle(stringResource(R.string.settings_group_app))
            SectionCard {
                MenuRow(
                    Icons.Rounded.Sync, Hue.GREEN, stringResource(R.string.section_monitoring),
                    onClick = { onOpen(SettingsPage.MONITORING) }, modifier = row(SettingsPage.MONITORING),
                    summary = monitoringSummary(s.offlineGraceSec, resources.getString(R.string.poll_interval_value, s.pollIntervalSec)),
                )
                Divider(68.dp)
                val missing = remember(resumed, version) { missingPermissions(context) }
                MenuRow(
                    Icons.Rounded.VerifiedUser, Hue.ORANGE, stringResource(R.string.section_permissions),
                    onClick = { onOpen(SettingsPage.PERMISSIONS) }, modifier = row(SettingsPage.PERMISSIONS),
                    summary = stringResource(R.string.perm_all_ok),
                    warning = if (missing > 0) pluralStringResource(R.plurals.perm_missing_n, missing, missing) else null,
                )
                Divider(68.dp)
                MenuRow(
                    Icons.Rounded.Place, Hue.BLUE, stringResource(R.string.settings_location),
                    onClick = { onOpen(SettingsPage.LOCATION) }, modifier = row(SettingsPage.LOCATION),
                    summary = stringResource(R.string.settings_location_desc),
                )
                Divider(68.dp)
                MenuRow(
                    Icons.Rounded.Nightlight, Hue.INDIGO, stringResource(R.string.board_menu),
                    onClick = { onOpen(SettingsPage.STANDBY) }, modifier = row(SettingsPage.STANDBY),
                    summary = stringResource(R.string.board_menu_desc),
                )
                Divider(68.dp)
                MenuRow(
                    Icons.Rounded.Summarize, Hue.AMBER, stringResource(R.string.section_summary),
                    onClick = { onOpen(SettingsPage.SUMMARY) }, modifier = row(SettingsPage.SUMMARY),
                    summary = if (s.dailySummaryEnabled) stringResource(R.string.daily_at, formatMinute(context, s.dailySummaryMinute))
                    else stringResource(R.string.state_off_title),
                )
                Divider(68.dp)
                MenuRow(
                    Icons.Rounded.Backup, Hue.PURPLE, stringResource(R.string.settings_backup),
                    onClick = { onOpen(SettingsPage.BACKUP) }, modifier = row(SettingsPage.BACKUP),
                    summary = stringResource(if (tv) R.string.settings_backup_desc_tv else R.string.settings_backup_desc),
                )
                Divider(68.dp)
                MenuRow(
                    Icons.Rounded.QrCode2, Hue.TEAL, stringResource(R.string.qr_title),
                    onClick = { onOpen(SettingsPage.QR) }, modifier = row(SettingsPage.QR),
                    summary = stringResource(R.string.qr_row_desc),
                )
                Divider(68.dp)
                val lang = remember(resumed) { AppLanguage.current(context) }
                MenuRow(
                    Icons.Rounded.Language, Hue.SLATE, stringResource(R.string.language),
                    onClick = {
                        showDialog {
                            ChoiceDialog(
                                stringResource(R.string.language),
                                stringResource(R.string.language_desc),
                                AppLanguage.options, lang, { languageLabel(it) },
                                onPick = { tag -> (context as? Activity)?.let { AppLanguage.set(it, tag) } },
                                onDismiss = { showDialog(null) },
                            )
                        }
                    },
                    summary = languageLabel(lang),
                )
            }

            SectionTitle(stringResource(R.string.settings_group_support))
            SectionCard {
                MenuRow(
                    Icons.AutoMirrored.Rounded.HelpOutline, Hue.TEAL, stringResource(R.string.settings_about),
                    onClick = { onOpen(SettingsPage.ABOUT) }, modifier = row(SettingsPage.ABOUT),
                    summary = stringResource(R.string.settings_about_desc, BuildConfig.VERSION_NAME),
                )
            }
        }
    }
}

/**
 * Ayarların başındaki SwitchGuard Next kimlik afişi: holografik kalkan rozeti, uygulama adı, sürüm telemetri hapı
 * ve canlı izleme göstergesi (izleme gerçekten açıksa nefes alan LED).
 */
@Composable
private fun AppCard() {
    val dark = LocalDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val monitoring = remember(version) { store.monitoringEnabled }
    val ledColor = if (monitoring) StatusColors.online else scheme.outline
    val next = LocalNextColors.current
    // Kadife aurora-ipek afiş: deniz köpüğü → gökyüzü sisi → lavanta çapraz geçiş, üstünde üç yumuşak bulut.
    val silk = if (dark) {
        Brush.linearGradient(listOf(Color(0xFF1B3036), Color(0xFF1A2836), Color(0xFF221F3A)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFE4F6F0), Color(0xFFEDF4FC), Color(0xFFF1EEFC)))
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = RoundedCornerShape(28.dp),
        brush = silk,
    ) {
        Row(
            Modifier
                .drawBehind {
                    val w = size.width
                    drawRect(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to scheme.primary.copy(alpha = if (dark) 0.16f else 0.10f),
                                0.5f to scheme.primary.copy(alpha = if (dark) 0.05f else 0.03f),
                                1.0f to Color.Transparent,
                            ),
                            center = Offset(w * 0.10f, size.height * 0.15f),
                            radius = w * 0.75f,
                        ),
                    )
                    drawRect(
                        Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to next.glowViolet.copy(alpha = if (dark) 0.10f else 0.07f),
                                1.0f to Color.Transparent,
                            ),
                            center = Offset(w * 0.95f, size.height * 0.9f),
                            radius = w * 0.6f,
                        ),
                    )
                }
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Holografik kalkan rozeti: derin petrol geçiş + ışıklı kenar + çift iç halka.
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brand.guard(dark))
                    .border(
                        0.85.dp,
                        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.32f), Color.White.copy(alpha = 0.04f))),
                        RoundedCornerShape(22.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(46.dp).border(0.8.dp, Color.White.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Shield, null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, color = scheme.onSurface)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Sürüm telemetri hapı.
                    Text(
                        "v" + BuildConfig.VERSION_NAME,
                        style = MaterialTheme.typography.labelMedium.merge(TabularStyle),
                        color = scheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(scheme.primary.copy(alpha = if (dark) 0.15f else 0.11f), next.glowViolet.copy(alpha = if (dark) 0.10f else 0.07f)),
                                ),
                                CircleShape,
                            )
                            .border(0.85.dp, scheme.primary.copy(alpha = if (dark) 0.20f else 0.16f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                    // Canlı izleme göstergesi.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TelemetryBeacon(color = ledColor, active = monitoring, size = 9.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(if (monitoring) R.string.state_live_title else R.string.state_stopped),
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun accountsSummary(s: Store): String {
    val parts = buildList {
        if (s.isLoggedIn) add("eWeLink")
        if (s.hasTuya) add("Tuya")
        if (s.demoMode) add(stringResource(R.string.demo_short))
    }
    return if (parts.isEmpty()) stringResource(R.string.settings_accounts_none) else parts.joinToString(" · ")
}

@Composable
internal fun alarmSummary(s: Store): String {
    val context = LocalContext.current
    val resources = LocalResources.current
    val soundUri = s.alarmSoundUri
    // Yalnızca seçilen ses değişince okunur: Ringtone her oluşturulduğunda bir MediaPlayer hazırlar.
    val name = remember(soundUri) { alarmSoundName(context, soundUri) ?: resources.getString(R.string.default_sound) }
    return name + " · " + stringResource(R.string.volume_pct, (s.alarmVolume * 100).toInt())
}

private fun alarmSoundName(context: android.content.Context, soundUri: String?): String? {
    val uri = soundUri?.let(Uri::parse) ?: RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
    return uri?.let { runCatching { RingtoneManager.getRingtone(context, it)?.getTitle(context) }.getOrNull() }
}

/** Alarmın ulaşması için gereken izinlerden kaçı eksik (cihazda geçerli olmayanlar sayılmaz). */
private fun missingPermissions(context: android.content.Context): Int {
    val checks = listOf(
        Actions.notificationsEnabled(context),
        Actions.batteryExempt(context),
        Actions.fullScreenAllowed(context),
        XiaomiPermissions.lockScreenPopup(context),
        if (AlarmActivity.needsOverlayPermission(context)) AlarmActivity.canShowOverApps(context) else null,
    )
    return checks.count { it == false }
}

@Composable
internal fun SettingsSubPage(page: SettingsPage, onBack: () -> Unit, showDialog: ((@Composable () -> Unit)?) -> Unit) {
    val tv = LocalIsTv.current
    // Kumanda: sayfa açılınca odak içerikteki ilk öğeye.
    val content = remember { FocusRequester() }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(page) {
        if (!tv) return@LaunchedEffect
        for (attempt in 1..20) {
            val ok = runCatching { content.requestFocus() }.getOrNull()
            if (ok != null && ok != false) break
            delay(50)
        }
        // İlk öğeye odaklanmak sayfayı kaydırabilir; üstteki (odaklanamayan) bilgi kartı başlığın altında kalmasın.
        delay(120)
        scroll.animateScrollTo(0)
    }
    Column(Modifier.fillMaxSize()) {
        // Kumanda yukarı çıkıp geri okuna gelince sayfa en başa döner: odaklanamayan açıklama kartları da okunur.
        AppTopBar(
            stringResource(page.title),
            navigationIcon = { BackButton(onBack) },
            small = true,
            modifier = Modifier.onFocusChanged { if (tv && it.hasFocus) scope.launch { scroll.animateScrollTo(0) } },
        )
        Column(
            Modifier.focusRequester(content).focusGroup()
                .verticalScroll(scroll).padding(bottom = tabBottomClearance()),
        ) {
            when (page) {
                SettingsPage.ACCOUNTS -> AccountsPage(showDialog)
                SettingsPage.ALARM -> AlarmPage(showDialog)
                SettingsPage.QUIET -> QuietPage()
                SettingsPage.SUMMARY -> SummaryPage()
                SettingsPage.SMART -> SmartPage(showDialog)
                SettingsPage.LOCATION -> LocationPage()
                SettingsPage.STANDBY -> StandbyPage()
                SettingsPage.MONITORING -> MonitoringPage(showDialog)
                SettingsPage.PERMISSIONS -> PermissionsPage()
                SettingsPage.BACKUP -> BackupPage(showDialog)
                SettingsPage.QR -> QrCommandsPage()
                SettingsPage.ABOUT -> AboutPage(showDialog)
            }
        }
    }
}

/** Sayfa başındaki kısa açıklama. */
@Composable
private fun PageIntro(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 4.dp),
    )
}

@Composable
private fun settingsState(): Pair<Store, Int> {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    return store to version
}

@Composable
private fun resumedState(): Boolean {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return lifecycle.isAtLeast(Lifecycle.State.RESUMED)
}

// ---------------------------------------------------------------- Hesaplar

@Composable
private fun AccountsPage(showDialog: ((@Composable () -> Unit)?) -> Unit) {
    val context = LocalContext.current
    val (store, version) = settingsState()
    val s = remember(version) { store }
    val close = { showDialog(null) }

    SectionTitle("eWeLink")
    if (s.transferSource.isNotEmpty() && s.hasCredentials) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { SameAccountWarning(store) }
    }
    SectionCard {
        InfoRow(
            Icons.Rounded.AccountCircle,
            if (s.isLoggedIn) s.accountEmail.ifEmpty { stringResource(R.string.logged_in) } else stringResource(R.string.not_logged_in),
            if (s.isLoggedIn) stringResource(R.string.region_x, s.region.uppercase()) else null,
            Modifier.clickable { LoginActivity.start(context) },
        ) {
            TextButton(modifier = Modifier.tvFocusRing(), onClick = { LoginActivity.start(context) }) {
                Text(stringResource(if (s.isLoggedIn) R.string.action_relogin else R.string.action_login))
            }
        }
        Divider()
        InfoRow(
            Icons.Rounded.Key,
            stringResource(R.string.api_credentials),
            if (s.hasCredentials) stringResource(R.string.app_id_x, s.appId.take(6) + "…") else stringResource(R.string.not_set),
            Modifier.clickable { showDialog { CredentialsDialog(store, close) } },
        )
        if (s.isLoggedIn) {
            Divider()
            InfoRow(
                Icons.AutoMirrored.Rounded.Logout,
                stringResource(R.string.action_logout),
                modifier = Modifier.clickable {
                    showDialog {
                        ConfirmDialog(
                            title = stringResource(R.string.logout_title),
                            body = stringResource(R.string.logout_body),
                            confirm = stringResource(R.string.action_logout),
                            onConfirm = {
                                Actions.stopMonitoring(context)
                                store.logout()
                            },
                            onDismiss = close,
                        )
                    }
                },
            )
        }
    }

    SectionTitle(stringResource(R.string.tuya_account))
    SectionCard {
        InfoRow(
            Icons.Rounded.Hub,
            stringResource(R.string.tuya_account),
            if (s.hasTuya) s.snapshots.count { it.cloud == Cloud.TUYA }.let { n ->
                pluralStringResource(R.plurals.tuya_connected_x, n, regionLabel(s.tuyaRegion), n)
            } else stringResource(R.string.tuya_not_connected),
            Modifier.clickable { showDialog { TuyaDialog(store, close) } },
        )
    }

    SectionTitle(stringResource(R.string.settings_try))
    SectionCard {
        val toggleDemo = { on: Boolean -> if (on) Actions.enableDemo(context) else Actions.disableDemo(context) }
        // Satırın tamamına dokunmak da anahtarı çevirir (yalnız anahtara değil).
        InfoRow(
            Icons.Rounded.Science, stringResource(R.string.demo_devices), stringResource(R.string.demo_devices_desc),
            Modifier.clickable { toggleDemo(!s.demoMode) },
        ) {
            Switch(checked = s.demoMode, onCheckedChange = { toggleDemo(it) })
        }
    }
}

// ---------------------------------------------------------------- İzleme

@Composable
private fun MonitoringPage(showDialog: ((@Composable () -> Unit)?) -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val (store, version) = settingsState()
    val s = remember(version) { store }
    val close = { showDialog(null) }
    PageIntro(stringResource(R.string.settings_monitoring_intro))
    SectionCard(Modifier.padding(top = 12.dp)) {
        InfoRow(Icons.Rounded.Bolt, stringResource(R.string.always_awake), stringResource(R.string.always_awake_desc)) {
            Switch(checked = s.alwaysAwake, onCheckedChange = {
                store.alwaysAwake = it
                if (store.monitoringEnabled) Actions.startMonitoring(context)
            })
        }
        Divider()
        InfoRow(
            Icons.Rounded.MonitorHeart, stringResource(R.string.hb_title), heartbeatSummary(s),
            Modifier.clickable { showDialog { HeartbeatDialog(store, close) } },
        )
        if (s.hasTuya) {
            Divider()
            InfoRow(Icons.Rounded.Bolt, stringResource(R.string.tuya_live_title), stringResource(R.string.tuya_live_desc)) {
                Switch(checked = s.tuyaLive, onCheckedChange = {
                    store.tuyaLive = it
                    if (store.monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_RESTART)
                })
            }
        }
        if (s.isLoggedIn) {
            Divider()
            val found = com.macerce.switchguard.api.EwelinkLan.count
            val desc = stringResource(R.string.lan_desc) +
                if (s.lanControl && s.monitoringEnabled) "\n" + stringResource(R.string.lan_found, found) else ""
            InfoRow(Icons.Rounded.Router, stringResource(R.string.lan_title), desc) {
                Switch(checked = s.lanControl, onCheckedChange = {
                    store.lanControl = it
                    if (store.monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_RESTART)
                })
            }
        }
        Divider()
        val graceOptions = listOf(0, 30, 60, 120, 300)
        InfoRow(
            Icons.Rounded.Timer,
            stringResource(R.string.offline_grace),
            graceLabel(s.offlineGraceSec),
            Modifier.clickable {
                showDialog {
                    ChoiceDialog(
                        stringResource(R.string.offline_grace),
                        stringResource(R.string.offline_grace_desc),
                        graceOptions, s.offlineGraceSec, { graceLabel(it) },
                        onPick = { store.offlineGraceSec = it }, onDismiss = close,
                    )
                }
            },
        )
        Divider()
        val blindOptions = listOf(0, 5, 10, 15, 30, 60)
        InfoRow(
            Icons.Rounded.WifiOff,
            stringResource(R.string.blind_alert),
            blindLabel(s.blindAlertMin),
            Modifier.clickable {
                showDialog {
                    ChoiceDialog(
                        stringResource(R.string.blind_alert),
                        stringResource(R.string.blind_alert_desc),
                        blindOptions, s.blindAlertMin, { blindLabel(it) },
                        onPick = { store.blindAlertMin = it }, onDismiss = close,
                    )
                }
            },
        )
        Divider()
        val pollOptions = listOf(15, 30, 60, 120, 300)
        InfoRow(
            Icons.Rounded.Sync,
            stringResource(R.string.poll_interval),
            stringResource(R.string.poll_interval_value, s.pollIntervalSec),
            Modifier.clickable {
                showDialog {
                    ChoiceDialog(
                        stringResource(R.string.poll_interval),
                        stringResource(R.string.poll_interval_desc),
                        pollOptions, s.pollIntervalSec, { resources.getString(R.string.poll_interval_value, it) },
                        onPick = { store.pollIntervalSec = it }, onDismiss = close,
                    )
                }
            },
        )
    }
}

// ---------------------------------------------------------------- Alarm

@Composable
private fun AlarmPage(showDialog: ((@Composable () -> Unit)?) -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val (store, version) = settingsState()
    val s = remember(version) { store }
    val close = { showDialog(null) }
    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri: Uri? = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            store.alarmSoundUri = uri?.toString()
        }
    }
    val soundUri = s.alarmSoundUri
    // Yalnızca seçilen ses değişince okunur: Ringtone her oluşturulduğunda bir MediaPlayer hazırlar.
    val soundName = remember(soundUri) { alarmSoundName(context, soundUri) ?: resources.getString(R.string.default_sound) }

    SectionTitle(stringResource(R.string.settings_sound))
    SectionCard {
        InfoRow(
            Icons.Rounded.MusicNote,
            stringResource(R.string.alarm_sound),
            soundName,
            Modifier.clickable {
                ringtonePicker.launch(
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, s.alarmSoundUri?.let(Uri::parse))
                )
            },
        )
        Divider()
        var volume by remember(version) { mutableFloatStateOf(s.alarmVolume) }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    stringResource(R.string.alarm_volume, (volume * 100).toInt()),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
            Slider(
                value = volume,
                onValueChange = { volume = it },
                onValueChangeFinished = { store.alarmVolume = volume },
                valueRange = 0.05f..1f,
                modifier = Modifier.padding(start = 40.dp).tvSliderKeys()
                    .tvFocusRing(RoundedCornerShape(12.dp), inside = true),
            )
        }
        Divider()
        InfoRow(Icons.Rounded.Vibration, stringResource(R.string.vibrate)) {
            Switch(checked = s.vibrate, onCheckedChange = { store.vibrate = it })
        }
        Divider()
        InfoRow(Icons.Rounded.Campaign, stringResource(R.string.alarm_boost), stringResource(R.string.alarm_boost_desc)) {
            Switch(checked = s.alarmBoost, onCheckedChange = { store.alarmBoost = it })
        }
    }

    SectionTitle(stringResource(R.string.settings_when_alarm))
    SectionCard {
        val reminderOptions = listOf(0, 10, 30, 60)
        InfoRow(
            Icons.Rounded.Snooze,
            stringResource(R.string.reminder),
            reminderLabel(s.reminderMin),
            Modifier.clickable {
                showDialog {
                    ChoiceDialog(
                        stringResource(R.string.reminder),
                        stringResource(R.string.reminder_desc),
                        reminderOptions, s.reminderMin, { reminderLabel(it) },
                        onPick = { store.reminderMin = it }, onDismiss = close,
                    )
                }
            },
        )
        Divider()
        InfoRow(
            Icons.AutoMirrored.Rounded.Send,
            stringResource(R.string.tg_title),
            escalationSummary(s),
            Modifier.clickable { showDialog { TelegramDialog(store, close) } },
        )
    }

    SectionTitle(stringResource(R.string.settings_try_it))
    SectionCard {
        InfoRow(
            Icons.Rounded.NotificationsActive,
            stringResource(R.string.test_alarm),
            stringResource(R.string.test_alarm_desc),
            Modifier.clickable { showDialog { TestAlarmDialog(onDismiss = close) } },
        )
    }
}

// ---------------------------------------------------------------- Sessiz saatler

@Composable
private fun QuietPage() {
    val context = LocalContext.current
    val time = rememberTimePicker()
    val (store, version) = settingsState()
    val q = remember(version) { store.quietHours }
    PageIntro(stringResource(R.string.quiet_hours_desc))
    SectionCard(Modifier.padding(top = 12.dp)) {
        InfoRow(Icons.Rounded.Bedtime, stringResource(R.string.quiet_hours)) {
            Switch(checked = q.enabled, onCheckedChange = { store.quietHours = q.copy(enabled = it) })
        }
        if (q.enabled) {
            Divider()
            val startTitle = stringResource(R.string.quiet_start)
            InfoRow(
                Icons.Rounded.Schedule, startTitle, formatMinute(context, q.startMinute),
                Modifier.clickable { time.pick(startTitle, q.startMinute) { store.quietHours = store.quietHours.copy(startMinute = it) } },
            )
            Divider()
            val endTitle = stringResource(R.string.quiet_end)
            InfoRow(
                Icons.Rounded.Schedule, endTitle, formatMinute(context, q.endMinute),
                Modifier.clickable { time.pick(endTitle, q.endMinute) { store.quietHours = store.quietHours.copy(endMinute = it) } },
            )
        }
    }
    PageIntro(stringResource(R.string.settings_quiet_critical))
}

// ---------------------------------------------------------------- Bekleme ekranı

@Composable
private fun StandbyPage() {
    val context = LocalContext.current
    val (store, version) = settingsState()
    val dim = remember(version) { store.standbyDim }
    val idleDim = remember(version) { store.standbyIdleDim }
    val onBoot = remember(version) { store.standbyOnBoot }
    // Ana ekran ve izin seçimi sistem ayarlarında yapılır: dönünce yeniden oku.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    var offered by remember { mutableStateOf(HomeLauncher.isOffered(context)) }
    val isHome = remember(resumed, offered) { HomeLauncher.isDefault(context) }
    val canOverlay = remember(resumed) { AlarmActivity.canShowOverApps(context) }
    val tv = remember { FormFactor.isTv(context) }
    PageIntro(stringResource(R.string.board_desc))
    SectionCard(Modifier.padding(top = 12.dp)) {
        InfoRow(
            Icons.Rounded.PlayCircle, stringResource(R.string.board_start), stringResource(R.string.board_start_desc),
            Modifier.clickable { StandbyActivity.start(context) },
        )
        Divider()
        InfoRow(
            Icons.Rounded.Wallpaper, stringResource(R.string.board_dream), stringResource(R.string.board_dream_desc),
            Modifier.clickable {
                val ok = runCatching {
                    context.startActivity(Intent(android.provider.Settings.ACTION_DREAM_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
                if (!ok) Toast.makeText(context, R.string.board_dream_missing, Toast.LENGTH_LONG).show()
            },
        )
        Divider()
        InfoRow(Icons.Rounded.Nightlight, stringResource(R.string.board_dim), stringResource(R.string.board_dim_desc)) {
            Switch(checked = dim, onCheckedChange = { store.standbyDim = it })
        }
        Divider()
        InfoRow(Icons.Rounded.BrightnessLow, stringResource(R.string.board_idle_dim), stringResource(R.string.board_idle_dim_desc)) {
            Switch(checked = idleDim, onCheckedChange = { store.standbyIdleDim = it })
        }
    }
    // Duvar panosu: ana ekran olarak kullanma ve açılışta bekleme ekranı.
    SectionCard(Modifier.padding(top = 12.dp)) {
        if (!tv) {
            InfoRow(
                Icons.Rounded.Home, stringResource(R.string.board_launcher),
                stringResource(
                    when {
                        offered && isHome -> R.string.board_launcher_on
                        offered -> R.string.board_launcher_pick
                        else -> R.string.board_launcher_desc
                    },
                ),
                Modifier.clickable { if (offered) HomeLauncher.openChooser(context) },
            ) {
                Switch(checked = offered, onCheckedChange = {
                    HomeLauncher.setOffered(context, it)
                    offered = it
                    // Açınca seçiciyi aç; kapatınca da sistem eski ana ekranı sorsun.
                    HomeLauncher.openChooser(context)
                })
            }
            Divider()
            if (offered && isHome) {
                InfoRow(
                    Icons.Rounded.Apps, stringResource(R.string.board_system_home), stringResource(R.string.board_system_home_desc),
                    Modifier.clickable { HomeLauncher.returnToSystemHome(context); offered = false },
                )
                Divider()
            }
        }
        val needsOverlay = onBoot && !isHome && !canOverlay
        InfoRow(
            Icons.Rounded.RestartAlt, stringResource(R.string.board_boot),
            stringResource(if (needsOverlay) R.string.board_boot_overlay else R.string.board_boot_desc),
            if (needsOverlay) Modifier.clickable { AlarmActivity.openOverlaySettings(context) } else Modifier,
        ) {
            Switch(checked = onBoot, onCheckedChange = { store.standbyOnBoot = it })
        }
    }
}

// ---------------------------------------------------------------- Günlük özet

@Composable
private fun SummaryPage() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Önizleme penceresindeki rapor; null = pencere kapalı.
    var preview by remember { mutableStateOf<com.macerce.switchguard.core.ReportDoc?>(null) }
    val time = rememberTimePicker()
    val (store, version) = settingsState()
    val s = remember(version) { store }
    PageIntro(stringResource(R.string.daily_summary_desc))
    SectionCard(Modifier.padding(top = 12.dp)) {
        InfoRow(Icons.Rounded.Summarize, stringResource(R.string.daily_summary)) {
            Switch(checked = s.dailySummaryEnabled, onCheckedChange = {
                store.dailySummaryEnabled = it
                SummaryScheduler.schedule(context)
            })
        }
        if (s.dailySummaryEnabled) {
            Divider()
            val timeTitle = stringResource(R.string.daily_summary_time)
            InfoRow(
                Icons.Rounded.Schedule, timeTitle, formatMinute(context, s.dailySummaryMinute),
                Modifier.clickable {
                    time.pick(timeTitle, s.dailySummaryMinute) {
                        store.dailySummaryMinute = it
                        SummaryScheduler.schedule(context)
                    }
                },
            )
            Divider()
            InfoRow(
                Icons.Rounded.Visibility, stringResource(R.string.daily_summary_preview), null,
                Modifier.clickable { scope.launch { preview = Actions.dailyDoc(context) } },
            )
        }
    }
    preview?.let { doc -> ReportDialog(doc, onDismiss = { preview = null }) }
}


// ---------------------------------------------------------------- Akıllı uyarılar

/**
 * Akıllı uyarılar: elektrik kesintisi, tüketim (anormal gün, aylık bütçe), haftalık rapor ve Telegram'ın ek işleri
 * (komutlar, aç/kapa izni, bildirimlerin iletilmesi, bekçi).
 */
/** Konum (gün doğumu/batımı, dış sıcaklık) ve bölgeler (giriş/çıkış otomasyonları). */
@Composable
private fun LocationPage() {
    val (store, version) = settingsState()
    SectionTitle(stringResource(R.string.location_title))
    // Videodaki gibi üstte harita, gün yayı ve dış sıcaklık.
    LocationHeader(store, version, showMap = !LocalIsTv.current)
    SectionCard(Modifier.padding(top = 10.dp)) {
        var locationVersion by remember { mutableStateOf(0) }
        key(locationVersion) {
            LocationSetup(store, onChanged = { locationVersion++ }, modifier = Modifier.padding(16.dp))
        }
    }
    PageIntro(stringResource(R.string.location_desc))
    // Bölgeler telefonun konumuyla çalışır; TV'de sunulmaz.
    if (!LocalIsTv.current) {
        SectionTitle(stringResource(R.string.zone_title))
        ZonesSection(store, version)
        PageIntro(stringResource(R.string.zone_desc))
    }
}

@Composable
private fun SmartPage(showDialog: ((@Composable () -> Unit)?) -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val locale = resources.configuration.locales[0]
    val scope = rememberCoroutineScope()
    val (store, version) = settingsState()
    val s = remember(version) { store }
    val close = { showDialog(null) }
    var preview by remember { mutableStateOf<com.macerce.switchguard.core.ReportDoc?>(null) }
    val resourcesForToast = LocalResources.current
    val pdfSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val doc = preview
        if (uri != null && doc != null) scope.launch {
            val ok = runCatching { Actions.writeReportPdf(context, uri, doc) }.isSuccess
            android.widget.Toast.makeText(context, resourcesForToast.getString(if (ok) R.string.energy_report_done else R.string.energy_report_failed), android.widget.Toast.LENGTH_LONG).show()
        }
    }
    PageIntro(stringResource(R.string.smart_desc))

    SectionTitle(stringResource(R.string.smart_outage_section))
    SectionCard {
        InfoRow(Icons.Rounded.ElectricBolt, stringResource(R.string.smart_outage), stringResource(R.string.smart_outage_desc)) {
            Switch(checked = s.outageDetect, onCheckedChange = { store.outageDetect = it })
        }
        // Pili olmayan cihazda (TV kutusu) elektrik gidince cihaz da kapanır: seçenek gösterilmez.
        if (remember { hasBattery(context) }) {
            Divider()
            InfoRow(Icons.Rounded.BatteryChargingFull, stringResource(R.string.smart_charger), stringResource(R.string.smart_charger_desc)) {
                Switch(checked = s.chargerOutage, onCheckedChange = { store.chargerOutage = it })
            }
        }
    }

    SectionTitle(stringResource(R.string.presence_section))
    SectionCard {
        InfoRow(Icons.Rounded.Home, stringResource(R.string.presence_soften), stringResource(R.string.presence_soften_desc)) {
            Switch(checked = s.softenAtHome, onCheckedChange = { store.softenAtHome = it })
        }
        Divider()
        val onVacation = s.onVacation()
        InfoRow(
            Icons.Rounded.BeachAccess,
            stringResource(R.string.vacation_title),
            if (onVacation) stringResource(R.string.vacation_until, android.text.format.DateUtils.formatDateTime(context, s.vacationUntil - 1,
                android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_ABBREV_MONTH))
            else stringResource(R.string.vacation_desc),
            Modifier.clickable { showDialog { VacationDatePicker(s.vacationUntil, onPick = { store.vacationUntil = it; WeeklyScheduler.schedule(context) }, onDismiss = close) } },
        ) {
            if (onVacation) TextButton(modifier = Modifier.tvFocusRing(), onClick = { store.vacationUntil = 0; WeeklyScheduler.schedule(context) }) {
                Text(stringResource(R.string.vacation_end_now))
            }
        }
    }

    SectionTitle(stringResource(R.string.smart_energy_section))
    SectionCard {
        InfoRow(Icons.AutoMirrored.Rounded.TrendingUp, stringResource(R.string.smart_anomaly), stringResource(R.string.smart_anomaly_desc)) {
            Switch(checked = s.energyAnomaly, onCheckedChange = { store.energyAnomaly = it })
        }
        Divider()
        InfoRow(
            Icons.Rounded.Payments,
            stringResource(R.string.tariff_title),
            if (s.threeZone) stringResource(R.string.tariff_three_short)
            else if (s.energyPrice > 0) EnergyFormat.money(s.energyPrice, locale) + " / kWh" else stringResource(R.string.tariff_none),
            Modifier.clickable { showDialog { TariffDialog(store, close) } },
        )
        Divider()
        val budget = s.monthlyBudget
        InfoRow(
            Icons.Rounded.Savings,
            stringResource(R.string.smart_budget),
            if (budget > 0) stringResource(R.string.smart_budget_on, EnergyFormat.money(budget, locale)) else stringResource(R.string.blind_alert_off),
            Modifier.clickable { showDialog { BudgetDialog(store, close) } },
        )
    }

    SectionTitle(stringResource(R.string.smart_weekly_section))
    SectionCard {
        InfoRow(Icons.Rounded.CalendarMonth, stringResource(R.string.smart_weekly), stringResource(R.string.smart_weekly_desc)) {
            Switch(checked = s.weeklyReport, onCheckedChange = {
                store.weeklyReport = it
                WeeklyScheduler.schedule(context)
            })
        }
        Divider()
        InfoRow(
            Icons.Rounded.Visibility, stringResource(R.string.smart_weekly_preview), null,
            Modifier.clickable { scope.launch { preview = Actions.weeklyDoc(context) } },
        )
    }

    SectionTitle(stringResource(R.string.smart_tg_section))
    if (!s.escalationReady) {
        SectionCard {
            InfoRow(
                Icons.AutoMirrored.Rounded.Send, stringResource(R.string.tg_title), stringResource(R.string.smart_tg_needs_setup),
                Modifier.clickable { showDialog { TelegramDialog(store, close) } },
            )
        }
    } else {
        SectionCard {
            InfoRow(Icons.Rounded.Keyboard, stringResource(R.string.smart_tg_commands), stringResource(R.string.smart_tg_commands_desc)) {
                Switch(checked = s.telegramCommands, onCheckedChange = { store.telegramCommands = it })
            }
            if (s.telegramCommands) {
                Divider()
                InfoRow(Icons.Rounded.PowerSettingsNew, stringResource(R.string.smart_tg_control), stringResource(R.string.smart_tg_control_desc)) {
                    Switch(checked = s.telegramControl, onCheckedChange = { store.telegramControl = it })
                }
                // Gruplarda aç/kapa: varsayılan kapalı, açılırsa yalnızca seçilen kişiler.
                if (s.telegramControl && s.telegramRecipients.any { com.macerce.switchguard.core.TelegramAuth.isGroup(it.id) }) {
                    Divider()
                    InfoRow(
                        Icons.Rounded.Groups, stringResource(R.string.tg_group_control_title), groupControlSummary(s),
                        Modifier.clickable { showDialog { GroupControlDialog(store, close) } },
                    )
                }
            }
            Divider()
            InfoRow(
                Icons.Rounded.Stairs, stringResource(R.string.stages_title),
                stagesSummary(s),
                Modifier.clickable { showDialog { StagesDialog(store, close) } },
            )
            Divider()
            InfoRow(
                Icons.Rounded.Call, stringResource(R.string.calls_title), callsSummary(s),
                Modifier.clickable { showDialog { CallsDialog(store, close) } },
            )
            Divider()
            InfoRow(Icons.AutoMirrored.Rounded.Send, stringResource(R.string.smart_tg_forward), stringResource(R.string.smart_tg_forward_desc)) {
                Switch(checked = s.telegramForward, onCheckedChange = { store.telegramForward = it })
            }
            Divider()
            val modes = listOf(Store.WATCHDOG_OFF, Store.WATCHDOG_SEND) + Watchdog.WATCH_MINUTES.map { -it }
            val current = if (s.watchdogMode == Store.WATCHDOG_WATCH) -s.watchdogMin else s.watchdogMode
            InfoRow(
                Icons.Rounded.MonitorHeart,
                stringResource(R.string.smart_wd),
                watchdogLabel(current),
                Modifier.clickable {
                    showDialog {
                        ChoiceDialog(
                            stringResource(R.string.smart_wd),
                            stringResource(R.string.smart_wd_desc),
                            modes, current, { watchdogLabel(it) },
                            onPick = {
                                if (it < 0) {
                                    store.watchdogMin = -it
                                    store.watchdogMode = Store.WATCHDOG_WATCH
                                } else store.watchdogMode = it
                            },
                            onDismiss = close,
                        )
                    }
                },
            )
        }
        PageIntro(stringResource(R.string.smart_tg_commands_list))
    }
    preview?.let { doc ->
        ReportDialog(
            doc, onDismiss = { preview = null },
            onPdf = { pdfSaver.launch("switchguard-" + doc.title.lowercase().replace(' ', '-') + ".pdf") },
            onTelegram = if (s.escalationReady) ({
                scope.launch(Dispatchers.IO) { WeeklyReport.sendTelegram(context, doc) }
                android.widget.Toast.makeText(context, resourcesForToast.getString(R.string.tg_test_sent), android.widget.Toast.LENGTH_SHORT).show()
            }) else null,
        )
    }
}

private fun hasBattery(context: android.content.Context): Boolean =
    context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?.getBooleanExtra(android.os.BatteryManager.EXTRA_PRESENT, false) == true

/** "Ahmet 5 dk → Ayşe 15 dk" */
@Composable
private fun stagesSummary(s: Store): String {
    val list = s.telegramRecipients.sortedBy { s.stageFor(it.id) }
    if (list.isEmpty()) return stringResource(R.string.blind_alert_off)
    val min = stringResource(R.string.min_short)
    val now = stringResource(R.string.stages_now)
    return list.joinToString(" → ") { s.stageFor(it.id).let { m -> "${it.name} ${if (m == Escalation.NOW) now else "$m $min"}" } }
}

/** Kademeli haber: her kişi/grup için ayrı bekleme süresi. Önce yakındaki kişi, kimse ilgilenmezse sıradaki. */
@Composable
private fun StagesDialog(store: Store, onDismiss: () -> Unit) {
    val recipients = store.telegramRecipients
    val stages = remember { androidx.compose.runtime.mutableStateMapOf<Long, Int>().apply { recipients.forEach { put(it.id, store.stageFor(it.id)) } } }
    val options = listOf(Escalation.NOW, 1, 2, 5, 10, 15, 20, 30, 45, 60, 90, 120)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.stages_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.stages_desc))
                recipients.forEach { r ->
                    val value = stages[r.id] ?: store.escalateMin
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(r.name, Modifier.weight(1f), maxLines = 1)
                        TextButton(modifier = Modifier.tvFocusRing(), enabled = options.any { it < value }, onClick = { stages[r.id] = options.last { it < value } }) { Text("−") }
                        Text(
                            if (value == Escalation.NOW) stringResource(R.string.stages_now) else stringResource(R.string.stages_after, value),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        TextButton(modifier = Modifier.tvFocusRing(), enabled = options.any { it > value }, onClick = { stages[r.id] = options.first { it > value } }) { Text("+") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), onClick = {
                store.telegramStages = stages.toMap()
                onDismiss()
            }) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Varsayılan tarife: tek fiyat ya da üç zamanlı (gündüz 06–17, puant 17–22, gece 22–06). Cihazın kendi fiyatı önce gelir. */
@Composable
private fun TariffDialog(store: Store, onDismiss: () -> Unit) {
    val locale = LocalResources.current.configuration.locales[0]
    val symbol = EnergyFormat.currency()?.getSymbol(locale) ?: ""
    fun fmt(v: Double) = if (v > 0) java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString() else ""
    var three by remember { mutableStateOf(store.threeZone) }
    var flat by remember { mutableStateOf(fmt(store.energyPrice)) }
    var day by remember { mutableStateOf(fmt(store.priceDay)) }
    var peak by remember { mutableStateOf(fmt(store.pricePeak)) }
    var night by remember { mutableStateOf(fmt(store.priceNight)) }
    fun num(v: String) = v.replace(',', '.').toDoubleOrNull() ?: 0.0
    @Composable
    fun field(label: String, value: String, onChange: (String) -> Unit) = OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { it.isDigit() || it == ',' || it == '.' }.take(10)) },
        label = { Text(label) },
        singleLine = true,
        suffix = { Text("$symbol / kWh") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.tvTextField(),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tariff_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.tariff_desc))
                Row(Modifier.fillMaxWidth().selectable(selected = !three, onClick = { three = false }).tvFocusRing(), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = !three, onClick = null)
                    Text(stringResource(R.string.tariff_single), Modifier.padding(start = 8.dp))
                }
                Row(Modifier.fillMaxWidth().selectable(selected = three, onClick = { three = true }).tvFocusRing(), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = three, onClick = null)
                    Text(stringResource(R.string.tariff_three), Modifier.padding(start = 8.dp))
                }
                if (!three) field(stringResource(R.string.tariff_price), flat) { flat = it }
                else {
                    field(stringResource(R.string.tariff_day), day) { day = it }
                    field(stringResource(R.string.tariff_peak), peak) { peak = it }
                    field(stringResource(R.string.tariff_night), night) { night = it }
                }
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), onClick = {
                store.threeZone = three
                store.energyPrice = num(flat)
                store.priceDay = num(day)
                store.pricePeak = num(peak)
                store.priceNight = num(night)
                onDismiss()
            }) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Bekçi seçeneği: 0 kapalı, 1 sinyal ver, eksi değer = diğerini o kadar dakikayla denetle. */
@Composable
private fun watchdogLabel(mode: Int): String = when {
    mode == Store.WATCHDOG_OFF -> stringResource(R.string.blind_alert_off)
    mode == Store.WATCHDOG_SEND -> stringResource(R.string.wd_send)
    else -> stringResource(R.string.wd_watch, -mode)
}

@Composable
private fun BudgetDialog(store: Store, onDismiss: () -> Unit) {
    val locale = LocalResources.current.configuration.locales[0]
    val symbol = EnergyFormat.currency()?.getSymbol(locale) ?: ""
    var text by remember { mutableStateOf(store.monthlyBudget.takeIf { it > 0 }?.let { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() } ?: "") }
    val noPrice = !store.hasAnyPrice
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.smart_budget)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.smart_budget_desc))
                if (noPrice) Text(stringResource(R.string.smart_budget_needs_price), color = StatusColors.warning)
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> text = v.filter { it.isDigit() || it == ',' || it == '.' }.take(10) },
                    singleLine = true,
                    suffix = { Text(symbol) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.tvTextField(),
                )
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), onClick = {
                store.monthlyBudget = text.replace(',', '.').toDoubleOrNull() ?: 0.0
                onDismiss()
            }) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ---------------------------------------------------------------- İzinler

@Composable
private fun PermissionsPage() {
    val context = LocalContext.current
    val resumed = resumedState()
    PageIntro(stringResource(R.string.settings_permissions_intro))
    // Videodaki izin sihirbazı: her izin ayrı bir kart satırı, sağda tik dairesi.
    val card = Modifier.nextGlass(shape = RoundedCornerShape(18.dp))
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val notif = remember(resumed) { Actions.notificationsEnabled(context) }
        val battery = remember(resumed) { Actions.batteryExempt(context) }
        InfoRow(
            if (notif) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
            stringResource(R.string.perm_notifications),
            stringResource(if (notif) R.string.perm_granted else R.string.perm_missing),
            card.clickable { Actions.openNotificationSettings(context) },
        ) { PermState(notif) }
        InfoRow(
            if (battery) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryAlert,
            stringResource(R.string.perm_battery),
            stringResource(if (battery) R.string.perm_battery_ok else R.string.perm_battery_missing),
            card.clickable(enabled = !battery) { Actions.requestBatteryExemption(context) },
        ) { PermState(battery) }
        val fullScreen = remember(resumed) { Actions.fullScreenAllowed(context) }
        if (fullScreen != null) {
            InfoRow(
                Icons.Rounded.Fullscreen,
                stringResource(R.string.perm_full_screen),
                stringResource(if (fullScreen) R.string.perm_granted else R.string.perm_full_screen_missing),
                card.clickable(enabled = !fullScreen) { Actions.openFullScreenSettings(context) },
            ) { PermState(fullScreen) }
        }
        val lockPopup = remember(resumed) { XiaomiPermissions.lockScreenPopup(context) }
        if (lockPopup != null) {
            InfoRow(
                Icons.Rounded.ScreenLockPortrait,
                stringResource(R.string.perm_lock_popup),
                stringResource(if (lockPopup) R.string.perm_granted else R.string.perm_lock_popup_missing),
                card.clickable(enabled = !lockPopup) { XiaomiPermissions.openOtherPermissions(context) },
            ) { PermState(lockPopup) }
        }
        if (AlarmActivity.needsOverlayPermission(context)) {
            val overlay = remember(resumed) { AlarmActivity.canShowOverApps(context) }
            InfoRow(
                Icons.Rounded.Layers,
                stringResource(R.string.perm_overlay),
                stringResource(if (overlay) R.string.perm_granted else R.string.perm_missing),
                card.clickable(enabled = !overlay) { AlarmActivity.openOverlaySettings(context) },
            ) { PermState(overlay) }
        }
        OemBackground.current(context)?.let { oem ->
            val autostart = remember(resumed) { XiaomiPermissions.autostart(context) }
            InfoRow(
                Icons.Rounded.RestartAlt,
                stringResource(R.string.perm_autostart, oem.label),
                stringResource(if (autostart == true) R.string.perm_granted else oem.hint),
                card.clickable { oem.open(context) },
            ) { if (autostart != null) PermState(autostart) }
        }
    }
}

/** İzin satırının sağındaki durum: yeşil onay ya da turuncu uyarı. */
@Composable
private fun PermState(ok: Boolean) {
    val desc = stringResource(if (ok) R.string.perm_granted else R.string.perm_missing)
    Box(Modifier.semantics { contentDescription = desc }) { CheckDot(ok) }
}

// ---------------------------------------------------------------- Yedekleme ve aktarım

@Composable
private fun BackupPage(showDialog: ((@Composable () -> Unit)?) -> Unit) {
    val (store, _) = settingsState()
    val close = { showDialog(null) }
    SectionTitle(stringResource(R.string.settings_other_devices))
    SectionCard {
        InfoRow(
            Icons.Rounded.SyncAlt,
            stringResource(R.string.transfer_send_row),
            stringResource(R.string.transfer_send_row_desc),
            Modifier.clickable { showDialog { SendTransferDialog(close) } },
        )
        Divider()
        InfoRow(
            Icons.Rounded.Download,
            stringResource(R.string.transfer_receive_row),
            stringResource(R.string.transfer_receive_row_desc),
            Modifier.clickable {
                showDialog {
                    AlertDialog(
                        onDismissRequest = close,
                        title = { Text(stringResource(R.string.onb_transfer_title)) },
                        text = {
                            Column {
                                ReceiveTransferPanel(onReceived = {
                                    // Gelen anahtarlar görünsün/onaylansın; ardından bu cihazın kendi hesabıyla giriş.
                                    if (store.hasCredentials) showDialog { CredentialsDialog(store, close) }
                                })
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = close, modifier = Modifier.tvFocusRing()) {
                                Text(stringResource(R.string.action_done))
                            }
                        },
                    )
                }
            },
        )
    }
    // TV'de dosya seçme/kaydetme ekranı (DocumentsUI) yok; kurulum oraya telefondan aktarılır.
    if (!LocalIsTv.current) BackupSection()
}

// ---------------------------------------------------------------- Yardım ve hakkında

@Composable
private fun AboutPage(showDialog: ((@Composable () -> Unit)?) -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val (store, _) = settingsState()
    val resumed = resumedState()
    SectionTitle(stringResource(R.string.settings_help))
    SectionCard {
        InfoRow(
            Icons.Rounded.School, stringResource(R.string.setup_guide), stringResource(R.string.setup_guide_desc),
            Modifier.clickable { store.onboardingDone = false },
        )
        Divider()
        InfoRow(
            Icons.AutoMirrored.Rounded.MenuBook, stringResource(R.string.guide_ewelink), stringResource(R.string.guide_desc),
            Modifier.clickable { Actions.openUrl(context, Actions.guideUrl(context, "ewelink")) },
        ) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        Divider()
        InfoRow(
            Icons.AutoMirrored.Rounded.MenuBook, stringResource(R.string.guide_tuya), stringResource(R.string.guide_desc),
            Modifier.clickable { Actions.openUrl(context, Actions.guideUrl(context, "tuya")) },
        ) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        Divider()
        InfoRow(
            Icons.Rounded.Home, stringResource(R.string.reach_guide), stringResource(R.string.reach_guide_desc),
            Modifier.clickable { showDialog { ReachGuideDialog { showDialog(null) } } },
        )
        Divider()
        InfoRow(
            Icons.Rounded.SyncAlt, stringResource(R.string.remote_access), stringResource(R.string.remote_access_desc),
            Modifier.clickable { showDialog { RemoteAccessDialog { showDialog(null) } } },
        )
        Divider()
        InfoRow(
            Icons.Rounded.Verified, stringResource(R.string.tested_title), stringResource(R.string.tested_desc),
            Modifier.clickable { showDialog { TestedDevicesDialog { showDialog(null) } } },
        )
        // TV'de sohbet uygulaması/pano yok: yalnız telefonda.
        if (!LocalIsTv.current) {
            Divider()
            InfoRow(
                Icons.Rounded.AutoAwesome, stringResource(R.string.ai_help), stringResource(R.string.ai_help_desc),
                Modifier.clickable { showDialog { AiHelpDialog { showDialog(null) } } },
            )
        }
    }

    SectionTitle(stringResource(R.string.settings_contact))
    SectionCard {
        var crashes by remember(resumed) { mutableIntStateOf(CrashLog.count(context)) }
        InfoRow(
            Icons.Rounded.BugReport,
            stringResource(R.string.crash_report),
            if (crashes > 0) pluralStringResource(R.plurals.crash_report_desc_some, crashes, crashes)
            else stringResource(R.string.crash_report_desc_none),
            Modifier.clickable {
                if (!Actions.sendProblemReport(context)) {
                    Toast.makeText(context, resources.getString(R.string.crash_report_no_mail), Toast.LENGTH_LONG).show()
                }
            },
        ) {
            if (crashes > 0) {
                IconButton(modifier = Modifier.tvFocusRing(), onClick = { CrashLog.clear(context); crashes = 0 }) {
                    Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.crash_report_clear), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Divider()
        InfoRow(
            Icons.Rounded.Email, stringResource(R.string.contact), Actions.CONTACT_EMAIL,
            Modifier.clickable {
                if (!Actions.emailSupport(context)) {
                    Toast.makeText(context, Actions.CONTACT_EMAIL, Toast.LENGTH_LONG).show()
                }
            },
        )
        Divider()
        InfoRow(
            Icons.Rounded.Language, stringResource(R.string.website), Actions.websiteUrl(context).removePrefix("https://"),
            Modifier.clickable { Actions.openUrl(context, Actions.websiteUrl(context)) },
        ) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        Divider()
        InfoRow(
            Icons.Rounded.PrivacyTip, stringResource(R.string.privacy_policy), null,
            Modifier.clickable { Actions.openUrl(context, Actions.privacyUrl(context)) },
        ) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }

    SectionTitle(stringResource(R.string.section_about))
    SectionCard {
        InfoRow(
            Icons.Rounded.Info,
            stringResource(R.string.version_x, BuildConfig.VERSION_NAME),
            stringResource(R.string.disclaimer),
        )
    }
}

@Composable
private fun Divider(inset: Dp = 56.dp) = RowDivider(inset)

/** Dil adları her zaman kendi dilinde yazılır: yanlış dili seçen de geri dönebilsin. */
@Composable
private fun languageLabel(tag: String): String = when (tag) {
    "en" -> "English"
    "tr" -> "Türkçe"
    "de" -> "Deutsch"
    "es" -> "Español"
    "pt-BR" -> "Português (Brasil)"
    "fr" -> "Français"
    "it" -> "Italiano"
    "nl" -> "Nederlands"
    "pl" -> "Polski"
    "ru" -> "Русский"
    "uk" -> "Українська"
    "ar" -> "العربية"
    "hi" -> "हिन्दी"
    "id" -> "Bahasa Indonesia"
    "vi" -> "Tiếng Việt"
    "th" -> "ไทย"
    "zh-CN" -> "简体中文"
    "zh-TW" -> "繁體中文"
    "ja" -> "日本語"
    "ko" -> "한국어"
    else -> stringResource(R.string.language_system)
}

@Composable
private fun reminderLabel(min: Int): String =
    if (min == 0) stringResource(R.string.blind_alert_off) else stringResource(R.string.reminder_every, min)

@Composable
private fun blindLabel(min: Int): String =
    if (min == 0) stringResource(R.string.blind_alert_off) else stringResource(R.string.dur_minutes, min)

@Composable
private fun monitoringSummary(graceSec: Int, poll: String): String =
    if (graceSec == 0) stringResource(R.string.monitoring_summary_now, poll)
    else stringResource(R.string.monitoring_summary_grace, graceLabel(graceSec), poll)

@Composable
internal fun graceLabel(sec: Int): String = when {
    sec == 0 -> stringResource(R.string.grace_off)
    sec < 60 -> pluralStringResource(R.plurals.seconds_n, sec, sec)
    else -> pluralStringResource(R.plurals.minutes_n, sec / 60, sec / 60)
}

fun formatMinute(context: android.content.Context, minute: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minute / 60); set(Calendar.MINUTE, minute % 60)
    }
    return AndroidDateFormat.getTimeFormat(context).format(cal.time)
}

@Composable
fun <T> ChoiceDialog(
    title: String,
    description: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            // Uzun listeler (20 dil) ekrana sığmayınca kaydırılır.
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(description, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 12.dp))
                options.forEach { o ->
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(selected = o == selected, onClick = { onPick(o); onDismiss() })
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = o == selected, onClick = null)
                        Text(label(o), modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * Test alarmı: sesli ya da sessiz (gece başkasını uyandırmadan yalnızca ekran ve bildirim), istenirse 10 saniye sonra.
 * Gecikmede telefon kilitlenir ve alarm ekranının kilit ekranında açıldığı görülür.
 */
@Composable
internal fun TestAlarmDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var silent by remember { mutableStateOf(false) }
    var delayed by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.test_alarm)) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                listOf(false to R.string.test_alarm_sound, true to R.string.test_alarm_silent).forEach { (value, label) ->
                    Row(
                        Modifier.fillMaxWidth().selectable(selected = silent == value, onClick = { silent = value })
                            .tvFocusRing(RoundedCornerShape(12.dp), inside = true).padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = silent == value, onClick = null)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(if (value) R.string.test_alarm_silent_desc else R.string.test_alarm_sound_desc),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(
                    Modifier.fillMaxWidth().clickable { delayed = !delayed }
                        .tvFocusRing(RoundedCornerShape(12.dp), inside = true).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.test_alarm_delay, TEST_DELAY_SEC), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(if (LocalIsTv.current) R.string.test_alarm_delay_desc_tv else R.string.test_alarm_delay_desc),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = delayed, onCheckedChange = null, modifier = Modifier.padding(start = 12.dp))
                }
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), onClick = {
                Actions.testAlarm(context, silent, if (delayed) TEST_DELAY_SEC * 1000L else 0)
                if (delayed) {
                    Toast.makeText(context, resources.getString(R.string.test_alarm_scheduled, TEST_DELAY_SEC), Toast.LENGTH_LONG).show()
                }
                onDismiss()
            }) { Text(stringResource(R.string.test_alarm_start)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private const val TEST_DELAY_SEC = 10

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = { onConfirm(); onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
fun CredentialsDialog(store: Store, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var appId by remember { mutableStateOf(store.appId) }
    var secret by remember { mutableStateOf(store.appSecret) }
    var redirect by remember { mutableStateOf(store.redirectUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.api_credentials)) },
        text = {
            // Sabit azami yükseklik: kaydırma alanı pencerenin ölçümüne bağlı kalırsa odaklı öğeyi görünür tutma
            // ile pencere ölçümü 1 px'lik yuvarlamayla birbirini tetikler ve içerik sürekli titrer.
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                CredentialFields(appId, { appId = it }, secret, { secret = it }, redirect, { redirect = it })
            }
        },
        confirmButton = {
            TextButton(modifier = Modifier.tvFocusRing(), onClick = {
                val changed = appId.trim() != store.appId || secret.trim() != store.appSecret
                store.appId = appId
                store.appSecret = secret
                store.redirectUrl = redirect
                // Başka bir App ID'nin token'ı yeni App ID ile çalışmaz.
                if (changed && store.isLoggedIn) {
                    store.logout()
                    if (store.monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_RESTART)
                }
                onDismiss()
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
fun CredentialFields(
    appId: String, onAppId: (String) -> Unit,
    secret: String, onSecret: (String) -> Unit,
    redirect: String, onRedirect: (String) -> Unit,
) {
    Column {
        TvKeyboardHint()
        PhoneEntryButton(
            stringResource(R.string.api_credentials),
            listOf(PhoneEntry.Field("appId", "App ID", value = appId), PhoneEntry.Field("appSecret", "App Secret", secret = true)),
            onReceived = { v ->
                v["appId"]?.takeIf { it.isNotEmpty() }?.let(onAppId)
                v["appSecret"]?.takeIf { it.isNotEmpty() }?.let(onSecret)
            },
            modifier = Modifier.padding(bottom = 8.dp),
        )
        OutlinedTextField(appId, onAppId, label = { Text("App ID") }, singleLine = true, keyboardOptions = tvKeyboardOptions(), modifier = Modifier.fillMaxWidth().tvTextField())
        OutlinedTextField(
            secret, onSecret, label = { Text("App Secret") }, singleLine = true, keyboardOptions = tvKeyboardOptions(),
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).tvTextField(),
        )
        OutlinedTextField(
            redirect, onRedirect, label = { Text("Redirect URL") }, singleLine = true, keyboardOptions = tvKeyboardOptions(),
            supportingText = { Text(stringResource(R.string.redirect_hint)) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).tvTextField(),
        )
        // Alanlar önce (kumanda görünür alanlara gider), her cihazda ayrı eWeLink hesabı uyarısı hemen altında.
        Spacer(Modifier.height(12.dp))
        SameAccountWarning(Store.get(LocalContext.current))
    }
}
