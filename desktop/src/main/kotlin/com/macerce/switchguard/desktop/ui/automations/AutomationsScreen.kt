package com.macerce.switchguard.desktop.ui.automations

import com.macerce.switchguard.desktop.ui.nextGlass
import com.macerce.switchguard.ui.hue as phoneActionHue
import com.macerce.switchguard.ui.icon as phoneActionIcon
import com.macerce.switchguard.ui.title as phoneTitle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PowerOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.core.ActionKind
import com.macerce.switchguard.core.ActiveWindow
import com.macerce.switchguard.core.ConditionKind
import com.macerce.switchguard.core.PresenceRule
import com.macerce.switchguard.core.Scene
import androidx.compose.material.icons.rounded.PlayArrow
import com.macerce.switchguard.core.Automation
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.rounded.Download
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.TriggerKind
import com.macerce.switchguard.desktop.AppGraph
import com.macerce.switchguard.desktop.i18n.Strings
import com.macerce.switchguard.desktop.ui.alerts.automationDevices
import com.macerce.switchguard.desktop.ui.Hue
import com.macerce.switchguard.desktop.ui.HueIcon
import com.macerce.switchguard.desktop.ui.PageHeader
import com.macerce.switchguard.desktop.ui.readableWidth
import com.macerce.switchguard.desktop.ui.tileColor
import java.util.Locale

/** Yeni otomasyon düzenleyicisinin işareti. */
private const val NEW = "new"

/**
 * Otomasyon sekmesi (telefondaki 2.13 "Otomasyon" ekranı): yalnızca cihaz açan/kapatan kayıtlar
 * ([AutomationMode.AUTOMATION]; alarm/bildirim verenler Uyarılar sekmesindeki "Koşullu uyarılar"da) — "Eğer … /
 * O zaman …" kartları, eylemin renkli simgesi, aç/kapa — ve tam sayfa düzenleyici ([AutomationEditor], otomasyon
 * modunda). Ekleme, değiştirme ve silme motor üzerinden yapılır (`MonitorEngine.saveAutomation` / `deleteAutomation`);
 * değerlendirme zaten motorda.
 */
@Composable
fun AutomationsScreen(graph: AppGraph, strings: Strings, modifier: Modifier = Modifier) {
    val store = graph.store
    val version by store.version.collectAsState()
    val automations = remember(version) { store.automations.inMode(AutomationMode.AUTOMATION) }
    // Gruplar ve uyarı kategorileri otomasyonda cihaz gibi seçilir.
    val devices = remember(version, strings) { automationDevices(store.snapshotsForRules, strings) }
    val helpers = remember(version) { store.helpers }
    var editingHelper by remember { mutableStateOf<String?>(null) }
    editingHelper?.let { id -> com.macerce.switchguard.ui.HelperDialog(helpers.firstOrNull { it.id == id }) { editingHelper = null } }
    var templateName by remember { mutableStateOf<String?>(null) }
    var pickTemplate by remember { mutableStateOf(false) }
    // "Bağlı cihaz" penceresi: kural kimliği ya da NEW.
    var following by remember { mutableStateOf<String?>(null) }
    var importing by remember { mutableStateOf(false) }
    var powerWarning by remember { mutableStateOf(false) }
    if (powerWarning) com.macerce.switchguard.ui.PowerWarningDialog(devices, onDismiss = { powerWarning = false }) { r ->
        powerWarning = false
        graph.engine.saveCycle(r.cycle)
        r.rules.forEach { graph.engine.saveAutomation(it) }
        com.macerce.switchguard.ui.Toast.makeText(null, strings["pw_saved"], com.macerce.switchguard.ui.Toast.LENGTH_LONG).show()
    }
    val monitoring = remember(version) { store.monitoringEnabled }
    var editing by remember { mutableStateOf<String?>(null) }
    var editingScene by remember { mutableStateOf<String?>(null) }
    var editingGroup by remember { mutableStateOf<String?>(null) }
    var editingCycle by remember { mutableStateOf<String?>(null) }
    val cycles = remember(version) { store.cycles }
    val cycleRuns = remember(version) { store.cycleRuns }
    val scenes = remember(version) { store.scenes }
    val groups = remember(version) { store.groups }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    editingScene?.let { id ->
        SceneEditor(
            initial = scenes.firstOrNull { it.id == id },
            devices = remember(version) { store.deviceLayout.sections(store.snapshots).flatMap { it.devices } },
            strings = strings,
            modifier = modifier,
            onSave = { graph.engine.saveScene(it); editingScene = null },
            onDelete = { graph.engine.deleteScene(id); editingScene = null },
            onBack = { editingScene = null },
        )
        return
    }

    editingCycle?.let { id ->
        CycleEditor(
            initial = cycles.firstOrNull { it.id == id },
            devices = remember(devices) { devices.filterNot { com.macerce.switchguard.core.DeviceCategory.isCategory(it.id) } },
            strings = strings,
            modifier = modifier,
            onSave = { graph.engine.saveCycle(it); editingCycle = null },
            onDelete = { graph.engine.deleteCycle(id); editingCycle = null },
            onBack = { editingCycle = null },
        )
        return
    }

    editingGroup?.let { id ->
        GroupEditor(
            initial = groups.firstOrNull { it.id == id },
            devices = remember(version) { store.deviceLayout.sections(store.snapshots).flatMap { it.devices } },
            strings = strings,
            modifier = modifier,
            onSave = { graph.engine.saveGroup(it); editingGroup = null },
            onDelete = { graph.engine.deleteGroup(id); editingGroup = null },
            onBack = { editingGroup = null },
        )
        return
    }

    // Cihaza yazılmış kural değişti / silindi: cihazdaki zamanlayıcılar için sor.
    var deviceSync by remember { mutableStateOf<Pair<String, Automation?>?>(null) }
    deviceSync?.let { (rid, rule) ->
        val plan = remember(rule) { rule?.let { com.macerce.switchguard.core.RuleToDevice.plan(it, store.snapshots.associateBy { d -> d.id }) } }
        com.macerce.switchguard.ui.RuleDeviceSyncDialog(rid, rule, plan) { deviceSync = null }
    }
    editing?.let { id ->
        val template = templateName?.let { t -> runCatching { com.macerce.switchguard.core.AutomationTemplate.valueOf(t) }.getOrNull() }
            ?.let { t -> t.pickDevice(devices.filterNot { com.macerce.switchguard.core.DeviceCategory.isCategory(it.id) })?.let { d -> t.build(d, com.macerce.switchguard.ui.stringResource(t.phoneTitle())) } }
        Box(modifier.fillMaxSize()) {
            Box(Modifier.align(Alignment.TopCenter).readableWidth().fillMaxSize()) {
                com.macerce.switchguard.ui.AutomationEditor(
                    tab = template?.let { com.macerce.switchguard.core.AutomationTab.tabOf(it) } ?: com.macerce.switchguard.core.AutomationTab.AUTOMATIONS,
                    initial = automations.firstOrNull { it.id == id },
                    devices = devices,
                    modifier = Modifier.fillMaxSize(),
                    onSave = { a ->
                        val old = automations.firstOrNull { it.id == a.id }
                        graph.engine.saveAutomation(a)
                        if (old != null && store.ruleDevices(a.id).isNotEmpty()) {
                            val devs = store.snapshots.associateBy { it.id }
                            val plan = { r: Automation -> com.macerce.switchguard.core.RuleToDevice.plan(r, devs) }
                            if (plan(old.copy(enabled = true, name = "")) != plan(a.copy(enabled = true, name = ""))) deviceSync = a.id to a
                        }
                        editing = null; templateName = null
                    },
                    onDelete = {
                        graph.engine.deleteAutomation(id); com.macerce.switchguard.data.TraceLog.clear(id); editing = null
                        if (store.ruleDevices(id).isNotEmpty()) deviceSync = id to null
                    },
                    onBack = { editing = null; templateName = null },
                    template = template,
                )
            }
        }
        return
    }
    if (importing) com.macerce.switchguard.ui.RuleImportDialog(onDismiss = { importing = false }) {
        importing = false
        if (com.macerce.switchguard.core.AutomationTab.AUTOMATIONS.of(listOf(it)).isNotEmpty()) editing = it.id
    }
    following?.let { id ->
        val existing = automations.firstOrNull { it.id == id }
        com.macerce.switchguard.ui.FollowRuleDialog(
            initial = existing,
            devices = devices,
            onDismiss = { following = null },
            onSave = { graph.engine.saveAutomation(it); following = null },
            onDelete = existing?.let { { graph.engine.deleteAutomation(id); com.macerce.switchguard.data.TraceLog.clear(id); following = null } },
            onAdvanced = existing?.let { { following = null; editing = id } },
        )
    }
    if (pickTemplate) {
        com.macerce.switchguard.ui.TemplatePicker(devices.filterNot { com.macerce.switchguard.core.DeviceCategory.isCategory(it.id) }, onDismiss = { pickTemplate = false },
            onFollow = { pickTemplate = false; following = NEW },
            onPowerWarning = { pickTemplate = false; powerWarning = true }) { t ->
            pickTemplate = false
            templateName = t?.name
            editing = NEW
        }
    }

    Box(modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.TopCenter).readableWidth().fillMaxSize()) {
            PageHeader(strings["tab_automations"], actions = {
                IconButton(onClick = { importing = true }) { Icon(Icons.Rounded.Download, strings["rule_import"]) }
                com.macerce.switchguard.desktop.ui.Button(onClick = { pickTemplate = true }, modifier = Modifier.testTag("add-automation")) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings["automation_add"])
                }
            })
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!monitoring && automations.isNotEmpty()) {
                    item {
                        Text(
                            strings["automations_need_monitoring"],
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        com.macerce.switchguard.desktop.ui.NextSectionOverline(strings["scenes_title"], modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                        ScenesStrip(scenes, strings, onRun = { sc ->
                            graph.engine.runScene(sc) { ok, failed ->
                                scope.launch { snackbar.showSnackbar(strings.format("scene_ran", sc.name, ok, failed)) }
                            }
                        }) { editingScene = it }
                        com.macerce.switchguard.desktop.ui.NextSectionOverline(strings["groups_title"], modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                        GroupsStrip(groups, store.snapshotsWithGroups, strings) { editingGroup = it }
                        com.macerce.switchguard.desktop.ui.NextSectionOverline(strings["cycles_title"], modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                        CyclesStrip(cycles, cycleRuns, strings, onToggle = { c, start ->
                            graph.engine.cycleNow(c.id, start)
                            scope.launch { snackbar.showSnackbar(strings.format(if (start) "cycle_started_toast" else "cycle_stopped_toast", c.name)) }
                        }) { editingCycle = it }
                        com.macerce.switchguard.desktop.ui.NextSectionOverline(strings["helpers_title"], modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                        com.macerce.switchguard.ui.HelpersStrip(helpers) { editingHelper = it }
                        com.macerce.switchguard.desktop.ui.NextSectionOverline(strings["automations_rules_title"], modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                    }
                }
                if (automations.isEmpty()) {
                    item { EmptyAutomations(strings) }
                }
                items(automations, key = { it.id }) { a ->
                    com.macerce.switchguard.ui.AutomationCard(
                        a, devices,
                        onClick = { if (com.macerce.switchguard.core.FollowRule.parse(a) != null) following = a.id else editing = a.id },
                        onToggle = { on -> graph.engine.saveAutomation(a.copy(enabled = on)) },
                    )
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp))
    }
}

@Composable
private fun EmptyAutomations(strings: Strings) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 32.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.AutoMode, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))
        Text(strings["automations_empty"], style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(12.dp))
        Text(
            strings["automations_empty_desc"],
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 560.dp),
        )
    }
}

/**
 * Kayıt kartı (koşullu uyarı ya da otomasyon): eylemin renkli simgesi (kapalıysa soluk), adı ve "Eğer … / O zaman …"
 * satırları; sağda aç/kapa. Uyarılar sekmesi de kullanır.
 */
@Composable
internal fun AutomationCard(
    a: Automation, devices: List<DeviceSnapshot>, strings: Strings, onClick: () -> Unit, onToggle: (Boolean) -> Unit, scenes: List<Scene> = emptyList(),
    cycles: List<com.macerce.switchguard.core.Cycle> = emptyList(),
) {
    val (whenText, thenText) = describe(a, devices, strings, scenes, cycles)
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth()
            .nextGlass(shape = shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp)
            .testTag("automation-${a.id}"),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.alpha(if (a.enabled) 1f else 0.45f)) { HueIcon(a.action.kind.icon(), a.action.kind.hue(), size = 40.dp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Clause(strings["auto_if"], whenText)
            Spacer(Modifier.height(2.dp))
            Clause(strings["auto_then"], thenText)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = a.enabled, onCheckedChange = onToggle, modifier = Modifier.testTag("enabled-${a.id}"))
    }
}

/** "Eğer  Rögar · Kanal 1 açılınca": etiket vurgulu, metin aynı satırda devam eder (uzun koşul tam genişlikte kayar). */
@Composable
internal fun Clause(label: String, text: String) {
    val accent = MaterialTheme.colorScheme.primary
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append(label) }
            append("  ")
            append(text)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Kartın ve düzenleyici özetinin iki satırı (telefondaki `describe`): ("Rögar · Kanal 1 · açılınca",
 * "Lamba: Aç · (5 dk sonra)").
 */
internal fun describe(
    a: Automation, devices: List<DeviceSnapshot>, strings: Strings, scenes: List<Scene> = emptyList(),
    cycles: List<com.macerce.switchguard.core.Cycle> = emptyList(),
): Pair<String, String> {
    val t = a.trigger
    val srcName = if (t.kind.usesCycle) cycles.firstOrNull { it.id == t.deviceId }?.name ?: strings["device_missing"]
        else if (!t.kind.usesDevice) null
        else devices.firstOrNull { it.id == t.deviceId }?.let { channelLabel(it, t.channel, t.kind.usesChannel, strings) } ?: strings["device_missing"]
    val trigger = when (t.kind) {
        // "Saatte 07:00 · hafta içi".
        TriggerKind.TIME -> strings[t.kind.titleKey()] + " " + com.macerce.switchguard.desktop.ui.settings.formatMinute(strings, t.minutes) + " · " +
            daysText(t.days, strings)
        TriggerKind.SUNRISE, TriggerKind.SUNSET -> strings[t.kind.titleKey()] + (if (t.minutes == 0) "" else " · " + offsetLabel(t.minutes, strings))
        TriggerKind.TEMP_ABOVE, TriggerKind.TEMP_BELOW -> strings[t.kind.titleKey()] + " " + formatTemp(t.watts)
        // "Salon sensörü · Sıcaklık > 26 °C", "Ön kapı · Kapı açık".
        TriggerKind.SENSOR_ABOVE, TriggerKind.SENSOR_BELOW -> t.sensor?.let {
            strings[it.labelKey()] + (if (t.kind == TriggerKind.SENSOR_ABOVE) " > " else " < ") + formatSensor(it, t.watts)
        } ?: strings[t.kind.titleKey()]
        TriggerKind.SENSOR_ACTIVE, TriggerKind.SENSOR_CLEAR -> t.sensor?.let { strings[it.stateKey(t.kind == TriggerKind.SENSOR_ACTIVE)] }
            ?: strings[t.kind.titleKey()]
        TriggerKind.SENSOR_SILENT -> strings.format("trigger_silent_for", holdLabel(t.minutes.coerceAtLeast(1), strings))
        TriggerKind.STAYED_ON, TriggerKind.STAYED_OFF -> strings[t.kind.titleKey()] + " " + strings.plural("minutes_n", t.minutes, t.minutes)
        TriggerKind.POWER_ABOVE, TriggerKind.POWER_BELOW -> strings[t.kind.titleKey()] + " " + formatWatts(t.watts) +
            (if (t.minutes > 0) " " + strings.format("automation_power_for", holdLabel(t.minutes, strings)) else "")
        TriggerKind.CHANNEL_POWER_LOW -> strings[t.kind.titleKey()] + " " + formatWatts(t.watts) + " " +
            if (t.graceMinutes > 0) strings.format("automation_low_for", t.minutes, t.graceMinutes)
            else strings.format("automation_low_for_nograce", t.minutes)
        else -> strings[t.kind.titleKey()]
    }
    fun actionText(act: com.macerce.switchguard.core.AutoAction): String = when {
        act.kind.usesDevice -> {
            val dstName = devices.firstOrNull { it.id == act.deviceId }?.let { channelLabel(it, act.channel, true, strings) } ?: strings["device_missing"]
            "$dstName: " + strings[act.kind.titleKey()]
        }
        act.kind.usesCycle ->
            strings[act.kind.titleKey()] + ": " + (cycles.firstOrNull { it.id == act.deviceId }?.name ?: strings["device_missing"])
        act.kind == ActionKind.RUN_SCENE ->
            strings.format("auto_action_scene", scenes.firstOrNull { it.id == act.deviceId }?.name ?: strings["device_missing"])
        else -> strings[act.kind.titleKey()]
    }
    // İlk eylem ve ek eylemler: "Pompa: Kapat → 5 dk sonra: Vana: Kapat".
    val action = a.allActions.mapIndexed { i, act ->
        val text = actionText(act)
        if (i > 0 && act.waitMinutes > 0) strings.format("rule_step_after", holdLabel(act.waitMinutes, strings), text) else text
    }.joinToString(" → ")
    val delay = if (a.delayMinutes > 0) " · " + strings.format("automation_after", a.delayMinutes) else ""
    val extras = buildList {
        a.window?.let { add(windowText(it, strings)) }
        if (a.conditions.isNotEmpty()) {
            val join = " " + strings[if (a.conditionMatch == com.macerce.switchguard.core.ConditionMatch.ANY) "cond_join_or" else "cond_join_and"] + " "
            add(a.conditions.joinToString(join) { conditionText(it, devices, strings) })
        }
        a.presence?.let { add(strings[if (it == PresenceRule.AWAY) "presence_only_away" else "presence_only_home"]) }
    }.joinToString("") { " · $it" }
    return (if (srcName != null) "$srcName · $trigger" else trigger) + extras to "$action$delay"
}

/** "15 dk önce", "1 sa sonra", "tam vaktinde". */
internal fun offsetLabel(minutes: Int, strings: Strings): String = when {
    minutes == 0 -> strings["sun_exact"]
    minutes < 0 -> strings.format("sun_before", holdLabel(-minutes, strings))
    else -> strings.format("sun_after", holdLabel(minutes, strings))
}

/** "45 dk", "6 sa", "1 sa 30 dk". */
internal fun holdLabel(minutes: Int, strings: Strings): String = when {
    minutes < 60 -> strings.plural("minutes_n", minutes, minutes)
    minutes % 60 == 0 -> strings.plural("hours_n", minutes / 60, minutes / 60)
    else -> strings.format("dur_hour_min", minutes / 60, minutes % 60)
}

internal fun formatTemp(v: Double): String = (if (v == Math.floor(v)) v.toLong().toString() else v.toString()) + " °C"

/** Gün seçimi: "her gün", "hafta içi", "Pzt Çar Cum". */
internal fun daysText(days: Int, strings: Strings): String = when (days) {
    ActiveWindow.ALL_DAYS -> strings["days_every"]
    0b0011111 -> strings["days_weekdays"]
    0b1100000 -> strings["days_weekend"]
    else -> strings.array("day_short").filterIndexed { i, _ -> days and (1 shl i) != 0 }.joinToString(" ")
}

/** "22:00–06:00, hafta içi". */
internal fun windowText(w: ActiveWindow, strings: Strings): String {
    val time = if (w.startMinute == w.endMinute) strings["window_all_day"]
        else strings.format("time_range", com.macerce.switchguard.desktop.ui.settings.formatMinute(strings, w.startMinute),
            com.macerce.switchguard.desktop.ui.settings.formatMinute(strings, w.endMinute))
    val days = when (w.days) {
        ActiveWindow.ALL_DAYS -> null
        0b0011111 -> strings["days_weekdays"]
        0b1100000 -> strings["days_weekend"]
        else -> strings.array("day_short").filterIndexed { i, _ -> w.days and (1 shl i) != 0 }.joinToString(" ")
    }
    return if (days != null) "$time, $days" else time
}

internal fun ConditionKind.titleKey(): String = when (this) {
    ConditionKind.IS_ON -> "cond_is_on"
    ConditionKind.IS_OFF -> "cond_is_off"
    ConditionKind.IS_ONLINE -> "cond_is_online"
    ConditionKind.IS_OFFLINE -> "cond_is_offline"
    ConditionKind.POWER_ABOVE -> "cond_power_above"
    ConditionKind.POWER_BELOW -> "cond_power_below"
    ConditionKind.SENSOR_ABOVE -> "cond_sensor_above"
    ConditionKind.SENSOR_BELOW -> "cond_sensor_below"
    ConditionKind.SENSOR_ACTIVE -> "cond_sensor_active"
    ConditionKind.SENSOR_CLEAR -> "cond_sensor_clear"
    ConditionKind.TEMP_ABOVE -> "cond_temp_above"
    ConditionKind.TEMP_BELOW -> "cond_temp_below"
    else -> com.macerce.switchguard.RKeys.key(phoneTitle())
}

/** "Salon: Sıcaklık < 20 °C ise", "Kombi açık ise", "dış sıcaklık > 25 °C ise" (telefon `conditionText`). */
internal fun conditionText(c: com.macerce.switchguard.core.Condition, devices: List<DeviceSnapshot>, strings: Strings): String {
    val name = if (c.kind.usesTemp) null
        else devices.firstOrNull { it.id == c.deviceId }?.let { channelLabel(it, c.channel, c.kind.usesChannel, strings) } ?: strings["device_missing"]
    val cmp = if (c.kind.above) " > " else " < "
    val state = when {
        c.kind.usesPower -> strings["cond_power"] + cmp + formatWatts(c.value)
        c.kind.usesSensorValue -> c.sensor?.let { strings[it.labelKey()] + cmp + formatSensor(it, c.value) } ?: strings[c.kind.titleKey()]
        c.kind.usesSensorState -> c.sensor?.let { strings[it.stateKey(c.kind == ConditionKind.SENSOR_ACTIVE)] } ?: strings[c.kind.titleKey()]
        c.kind.usesTemp -> strings["cond_outdoor"] + cmp + formatTemp(c.value)
        else -> strings[c.kind.titleKey()]
    }
    return when {
        name == null -> strings.format("cond_clause_plain", state)
        c.kind.usesChannel || c.kind == ConditionKind.IS_ONLINE || c.kind == ConditionKind.IS_OFFLINE -> strings.format("cond_clause", name, state)
        else -> strings.format("cond_clause_value", name, state)
    }
}

private fun channelLabel(d: DeviceSnapshot, channel: Int, withChannel: Boolean, strings: Strings): String =
    if (withChannel && d.isMultiChannel) "${d.name} · " + strings.format("channel_n", channel + 1) else d.name

/** Olayın cümle içindeki adı ("şu süre açık kalınca:"); kartta ve özette. */
internal fun TriggerKind.titleKey(): String = when (this) {
    TriggerKind.TURNED_ON -> "trigger_turned_on"
    TriggerKind.TURNED_OFF -> "trigger_turned_off"
    TriggerKind.STAYED_ON -> "trigger_stayed_on"
    TriggerKind.STAYED_OFF -> "trigger_stayed_off"
    TriggerKind.WENT_OFFLINE -> "trigger_went_offline"
    TriggerKind.CAME_ONLINE -> "trigger_came_online"
    TriggerKind.POWER_ABOVE -> "trigger_power_above"
    TriggerKind.POWER_BELOW -> "trigger_power_below"
    TriggerKind.CHANNEL_POWER_LOW -> "trigger_channel_power_low"
    TriggerKind.SUNRISE -> "trigger_sunrise"
    TriggerKind.SUNSET -> "trigger_sunset"
    TriggerKind.TEMP_ABOVE -> "trigger_temp_above"
    TriggerKind.TEMP_BELOW -> "trigger_temp_below"
    TriggerKind.ZONE_ENTER -> "trigger_zone_enter"
    TriggerKind.ZONE_EXIT -> "trigger_zone_exit"
    TriggerKind.CYCLE_STARTED -> "trigger_cycle_started"
    TriggerKind.CYCLE_FINISHED -> "trigger_cycle_finished"
    TriggerKind.SENSOR_ABOVE -> "trigger_sensor_above"
    TriggerKind.SENSOR_BELOW -> "trigger_sensor_below"
    TriggerKind.SENSOR_ACTIVE -> "trigger_sensor_active"
    TriggerKind.BUTTON_PRESS -> "trigger_button"
    TriggerKind.SENSOR_RISING -> "trigger_sensor_rising"
    TriggerKind.SENSOR_FALLING -> "trigger_sensor_falling"
    TriggerKind.SENSOR_CLEAR -> "trigger_sensor_clear"
    TriggerKind.SENSOR_SILENT -> "trigger_sensor_silent"
    TriggerKind.TIME -> "trigger_time"
}

/** İşlemin kısa adı ("Aç", "Alarm çal"); kartta ve özette. */
internal fun ActionKind.titleKey(): String = when (this) {
    ActionKind.TURN_ON -> "auto_action_turn_on"
    ActionKind.TURN_OFF -> "auto_action_turn_off"
    ActionKind.ALARM -> "auto_action_alarm"
    ActionKind.NOTIFY -> "auto_action_notify"
    ActionKind.RUN_SCENE -> "act_run_scene"
    ActionKind.START_CYCLE -> "act_start_cycle"
    ActionKind.STOP_CYCLE -> "act_stop_cycle"
    else -> com.macerce.switchguard.RKeys.key(phoneTitle())
}

/** İşlemin simgesi ve rengi: kartta ve düzenleyicinin işlem kutucuklarında aynı. */
internal fun ActionKind.icon(): ImageVector = when (this) {
    ActionKind.ALARM -> Icons.Rounded.Alarm
    ActionKind.NOTIFY -> Icons.Rounded.NotificationsActive
    ActionKind.TURN_ON -> Icons.Rounded.PowerSettingsNew
    ActionKind.TURN_OFF -> Icons.Rounded.PowerOff
    ActionKind.RUN_SCENE -> Icons.Rounded.PlayArrow
    ActionKind.START_CYCLE -> Icons.Rounded.Repeat
    ActionKind.STOP_CYCLE -> Icons.Rounded.Stop
    else -> phoneActionIcon()
}

internal fun ActionKind.hue(): Hue = when (this) {
    ActionKind.ALARM -> Hue.RED
    ActionKind.NOTIFY -> Hue.BLUE
    ActionKind.TURN_ON -> Hue.GREEN
    ActionKind.TURN_OFF -> Hue.SLATE
    ActionKind.RUN_SCENE -> Hue.PURPLE
    ActionKind.START_CYCLE -> Hue.TEAL
    ActionKind.STOP_CYCLE -> Hue.SLATE
    else -> Hue.valueOf(phoneActionHue().name)
}

internal fun formatWatts(w: Double): String =
    if (w >= 1000) String.format(Locale.getDefault(), "%.2f kW", w / 1000) else String.format(Locale.getDefault(), "%.0f W", w)
