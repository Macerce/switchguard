package com.macerce.switchguard.ui

import com.macerce.switchguard.ui.theme.NextSegmentedBar
import com.macerce.switchguard.ui.theme.GlassIconButton
import com.macerce.switchguard.ui.theme.AmbientBackdrop
import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macerce.switchguard.R
import com.macerce.switchguard.api.HaApi
import com.macerce.switchguard.api.HaLan
import com.macerce.switchguard.core.AppLanguage
import com.macerce.switchguard.core.HaFlow
import com.macerce.switchguard.core.HaForm
import com.macerce.switchguard.core.HaProtocol
import com.macerce.switchguard.core.HaRegistry
import com.macerce.switchguard.core.HaServices
import com.macerce.switchguard.core.LanFound
import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.MonitorService
import com.macerce.switchguard.ui.theme.StatusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.OffsetDateTime

/** HA'nın dil kodu (çeviriler için): zh-CN → zh-Hans, zh-TW → zh-Hant; diğerleri olduğu gibi. */
private fun haLanguage(tag: String): String = when (tag) {
    "zh-CN" -> "zh-Hans"
    "zh-TW" -> "zh-Hant"
    else -> tag
}

/** Aç/kapa yapılabilen alanlar: satırda anahtar gösterilir. */
private val TOGGLE_DOMAINS = setOf("switch", "light", "input_boolean", "fan", "siren", "humidifier", "automation", "script")

/** Panelin yüklediği veriler (ekran açıkken bellekte). */
private class HaData(val snap: HaRegistry.Snapshot, val services: List<HaServices.Service>, val texts: HaFlow.Texts)

/**
 * Home Assistant paneli (tam sayfa): HA'daki cihazlar alanlarına göre, her varlığın durumu/öznitelikleri/geçmişi ve
 * komutları (servisler); ağda bulunan cihazların ve yeni entegrasyonların HA'nın kendi kurulum adımlarıyla eklenmesi;
 * kurulu entegrasyonlar. Bağlı sunucu ([Store.haServer]) gerekir.
 */
@Composable
fun HaPanelDialog(close: () -> Unit) {
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val lang = haLanguage(AppLanguage.tagOf(LocalConfiguration.current.locales[0]))
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) }
    var data by remember { mutableStateOf<HaData?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(reload) {
        loading = true
        error = null
        HaLan.server = store.haServer
        val r = withContext(Dispatchers.IO) {
            runCatching {
                val reg = HaApi.registry()
                val services = HaServices.parse(HaApi.ws(HaApi.cmd("get_services")).single())
                val texts = runCatching { HaFlow.parseTranslations(HaApi.translations(lang, "services")) }.getOrDefault(emptyMap())
                HaData(
                    HaRegistry.Snapshot(HaRegistry.parseAreas(reg[0]), HaRegistry.parseDevices(reg[1]), HaRegistry.parseEntities(reg[2]), HaRegistry.parseStates(reg[3])),
                    services, HaFlow.Texts(texts),
                )
            }
        }
        r.onSuccess { data = it }.onFailure { error = it.message ?: it.javaClass.simpleName }
        loading = false
    }

    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize()) {
            AmbientBackdrop()
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                AppTopBar(stringResource(R.string.ha_panel), navigationIcon = { BackButton(close) }, small = true, actions = {
                    GlassIconButton(
                        onClick = { reload++ },
                        contentDescription = stringResource(R.string.action_refresh),
                        icon = Icons.Rounded.Refresh,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                })
                val tabTitles = listOf(R.string.ha_tab_devices, R.string.ha_tab_add, R.string.ha_tab_integrations)
                NextSegmentedBar(
                    options = tabTitles.indices.toList(),
                    selected = tab,
                    onSelect = { tab = it },
                    label = { stringResource(tabTitles[it]) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                )
                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { e ->
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.ha_error, e), color = StatusColors.warning)
                        if (e.startsWith("401") || e.contains("unauthorized", ignoreCase = true)) Text(stringResource(R.string.ha_needs_admin), style = MaterialTheme.typography.bodySmall)
                        ChoicePill(stringResource(R.string.ha_retry), selected = false, onClick = { reload++ })
                    }
                }
                val d = data
                when (tab) {
                    0 -> if (d != null) HaDevicesTab(d, lang) { scope.launch { reload++ } }
                    1 -> HaAddTab(d, lang) { reload++ }
                    else -> HaEntriesTab(lang)
                }
            }
            }
        }
    }
}

// ------------------------------------------------------------------ Cihazlar

@Composable
private fun HaDevicesTab(d: HaData, lang: String, onChanged: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    var openDevice by remember { mutableStateOf<String?>(null) }
    val groups = remember(d, query) { d.snap.byArea(query) }
    val loose = remember(d, query) { d.snap.loose(query) }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            OutlinedTextField(
                query, { query = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                placeholder = { Text(stringResource(R.string.ha_search)) },
            )
        }
        for ((area, rows) in groups) {
            item(key = "area:$area") { SectionTitle(area ?: stringResource(R.string.ha_no_area)) }
            items(rows, key = { "dev:" + it.device.id }) { row ->
                SectionCard {
                    Column(Modifier.padding(12.dp)) {
                        Row(
                            Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp))
                                .clickable { openDevice = if (openDevice == row.device.id) null else row.device.id }.padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(row.device.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                                val info = listOfNotNull(row.device.manufacturer, row.device.model).joinToString(" · ")
                                Text(
                                    listOf(info, stringResource(R.string.ha_entities_count, row.entities.size)).filter { it.isNotEmpty() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                        }
                        // İlk birkaç varlık her zaman; tamamı cihaza dokununca.
                        val shown = if (openDevice == row.device.id) row.entities else row.entities.filter { it.category == null }.take(3)
                        shown.forEach { e -> EntityLine(d, e, short = true, onOpen = { open = e.entityId }, onChanged = onChanged) }
                    }
                }
            }
        }
        if (loose.isNotEmpty()) {
            item(key = "loose") { SectionTitle(stringResource(R.string.ha_other_entities)) }
            items(loose, key = { "e:" + it.entityId }) { e ->
                SectionCard { Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { EntityLine(d, e, short = false, onOpen = { open = e.entityId }, onChanged = onChanged) } }
            }
        }
        item { Box(Modifier.padding(bottom = 24.dp)) }
    }
    open?.let { id -> HaEntityDialog(d, id, lang, onDismiss = { open = null }, onChanged = onChanged) }
}

/** Durum metni: birimle; aç/kapa için yerel dilde. */
@Composable
private fun stateText(s: HaRegistry.State?): String = when {
    s == null -> "—"
    s.state == "on" -> stringResource(R.string.label_on)
    s.state == "off" -> stringResource(R.string.label_off)
    s.state == "unavailable" -> stringResource(R.string.ha_unavailable)
    else -> listOfNotNull(s.state, s.unit).joinToString(" ")
}

@Composable
private fun EntityLine(d: HaData, e: HaRegistry.Entity, short: Boolean, onOpen: () -> Unit, onChanged: () -> Unit) {
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val scope = rememberCoroutineScope()
    val s = d.snap.states[e.entityId]
    var on by remember(s) { mutableStateOf(s?.state == "on") }
    // Dimmer: parlaklık 0–255 → %; sürgü bırakılınca tek komut gider.
    val dimmable = e.domain == "light" && s != null && HaRegistry.dimmable(s.attributes)
    var level by remember(s) { mutableStateOf(s?.attributes?.let(HaRegistry::brightnessPct)?.toFloat() ?: 0f) }
    fun sendLevel(pct: Int) = scope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching { HaApi.callService("light", "turn_on", JSONObject().put("entity_id", e.entityId).put("brightness_pct", pct)).code in 200..299 }.getOrDefault(false)
        }
        if (ok) { on = true; onChanged() } else Toast.makeText(context, resources.getString(R.string.ha_run_failed, e.entityId), Toast.LENGTH_SHORT).show()
    }
    Column {
    Row(
        Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable(onClick = onOpen).padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(if (short) d.snap.shortNameOf(e) else d.snap.nameOf(e), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(e.entityId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (e.domain in TOGGLE_DOMAINS && s?.available == true && (s.state == "on" || s.state == "off")) {
            Switch(on, { want ->
                on = want
                scope.launch {
                    val ok = withContext(Dispatchers.IO) {
                        runCatching { HaApi.callService(e.domain, if (want) "turn_on" else "turn_off", JSONObject().put("entity_id", e.entityId)).code in 200..299 }.getOrDefault(false)
                    }
                    if (!ok) { on = !want; Toast.makeText(context, resources.getString(R.string.ha_run_failed, e.entityId), Toast.LENGTH_SHORT).show() }
                    else onChanged()
                }
            })
        } else {
            Text(stateText(s), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
    if (dimmable) Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Slider(
            value = if (on) level else 0f, onValueChange = { level = it.coerceIn(1f, 100f) }, valueRange = 0f..100f,
            onValueChangeFinished = { sendLevel(level.toInt().coerceIn(1, 100)) }, modifier = Modifier.weight(1f).tvFocusRing(),
        )
        Text(if (on) "${level.toInt()}%" else "—", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.bodySmall)
    }
    }
}

/** HA açıklaması (sade markdown: kalın yazılar kalın, görseller ve bağlantı adresleri atılır). */
@Composable
private fun RichText(src: String) {
    val rich = remember(src) { HaFlow.markdown(src) }
    val text = remember(rich) {
        androidx.compose.ui.text.buildAnnotatedString {
            append(rich.text)
            rich.bold.forEach { r -> addStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold), r.first, r.last + 1) }
        }
    }
    Text(text, style = MaterialTheme.typography.bodyMedium)
}

/** HVAC kipinin yerel adı (bilinmeyen kip olduğu gibi). */
private fun hvacLabel(context: android.content.Context, mode: String): String = when (mode) {
    "off" -> context.getString(R.string.hvac_off)
    "heat" -> context.getString(R.string.hvac_heat)
    "cool" -> context.getString(R.string.hvac_cool)
    "heat_cool" -> context.getString(R.string.hvac_heat_cool)
    "auto" -> context.getString(R.string.hvac_auto)
    "dry" -> context.getString(R.string.hvac_dry)
    "fan_only" -> context.getString(R.string.hvac_fan_only)
    else -> HaFlow.humanize(mode)
}

/** Zaman damgası → "5 dk önce". */
private fun ago(iso: String): String = runCatching {
    DateUtils.getRelativeTimeSpanString(OffsetDateTime.parse(iso).toInstant().toEpochMilli(), System.currentTimeMillis(), DateUtils.SECOND_IN_MILLIS).toString()
}.getOrDefault(iso)

private fun clock(iso: String): String = runCatching {
    val t = OffsetDateTime.parse(iso).toInstant().toEpochMilli()
    java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(t))
}.getOrDefault(iso)

@Composable
private fun HaEntityDialog(d: HaData, entityId: String, lang: String, onDismiss: () -> Unit, onChanged: () -> Unit) {
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val entity = d.snap.entities.firstOrNull { it.entityId == entityId }
    var state by remember { mutableStateOf(d.snap.states[entityId]) }
    var history by remember { mutableStateOf<List<HaRegistry.Point>?>(null) }
    var service by remember { mutableStateOf<HaServices.Service?>(null) }
    LaunchedEffect(entityId) {
        withContext(Dispatchers.IO) {
            runCatching { HaApi.get("/api/states/$entityId") }.getOrNull()?.let(HaRegistry::parseState)?.let { state = it }
            history = runCatching { HaRegistry.parseHistory(HaApi.history(entityId))[entityId].orEmpty() }.getOrDefault(emptyList())
        }
    }
    val attrs = state?.attributes ?: JSONObject()
    val services = remember(d, state) { HaServices.forEntity(d.services, entityId, attrs) }
    val added = remember(version) { store.localDevices.any { it.id == HaProtocol.idFor(entityId) } }
    val name = entity?.let { d.snap.nameOf(it) } ?: state?.friendlyName ?: entityId
    val scope = rememberCoroutineScope()
    var lastLevel by remember { mutableIntStateOf(100) }
    /** Servisi çağırır, ardından durumu yeniden okur (kontrol gerçek değeri göstersin). */
    fun call(domain: String, svc: String, body: JSONObject) {
        scope.launch {
            val (ok, fresh) = withContext(Dispatchers.IO) {
                val r = runCatching { HaApi.callService(domain, svc, body.put("entity_id", entityId)).code in 200..299 }.getOrDefault(false)
                r to runCatching { HaApi.get("/api/states/$entityId") }.getOrNull()?.let(HaRegistry::parseState)
            }
            fresh?.let { state = it }
            if (ok) onChanged() else Toast.makeText(context, resources.getString(R.string.ha_run_failed, "$domain.$svc"), Toast.LENGTH_SHORT).show()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(entityId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.ha_state), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    state?.takeIf { entityId.startsWith("climate.") && it.available }?.let { hvacLabel(context, it.state) } ?: stateText(state),
                    style = MaterialTheme.typography.headlineSmall,
                )
                // Işık ve klima için büyük, canlı kontroller.
                val domain = entityId.substringBefore('.')
                val st = state
                if (st != null && st.available && domain == "light" && HaRegistry.dimmable(st.attributes)) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        BrightnessPanel(
                            level = HaRegistry.brightnessPct(st.attributes) ?: lastLevel, on = st.state == "on", enabled = true,
                            label = stringResource(R.string.dimmer_brightness), width = 120.dp, height = 260.dp,
                            onToggle = { call("light", "toggle", JSONObject()) },
                            onLevel = { pct -> lastLevel = pct; call("light", "turn_on", JSONObject().put("brightness_pct", pct)) },
                        )
                    }
                }
                if (st != null && st.available && domain == "climate") {
                    val a = st.attributes
                    val target = a.optDouble("temperature", Double.NaN)
                    val unit = a.optString("temperature_unit").ifEmpty { "°C" }
                    if (!target.isNaN()) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        ThermostatDial(
                            target = target, min = a.optDouble("min_temp", 7.0), max = a.optDouble("max_temp", 35.0),
                            step = a.optDouble("target_temp_step", if (unit == "°F") 1.0 else 0.5),
                            current = a.optDouble("current_temperature", Double.NaN).takeIf { !it.isNaN() }, mode = st.state, unit = unit,
                            enabled = true, size = 240.dp,
                            onTarget = { t -> call("climate", "set_temperature", JSONObject().put("temperature", t)) },
                        )
                    }
                    val modes = a.optJSONArray("hvac_modes")?.let { m -> (0 until m.length()).map { m.optString(it) } }.orEmpty()
                    if (modes.isNotEmpty()) HvacModes(modes, st.state, { hvacLabel(context, it) }, enabled = true) { m ->
                        call("climate", "set_hvac_mode", JSONObject().put("hvac_mode", m))
                    }
                }
                state?.lastChanged?.takeIf { it.isNotEmpty() }?.let { Text(stringResource(R.string.ha_last_changed, ago(it)), style = MaterialTheme.typography.bodySmall) }

                // SwitchGuard'a ekle: aç/kapa yapılabilen ya da eşlenen sensör varlıkları.
                val ent = state?.let { HaProtocol.parseState(JSONObject().put("entity_id", entityId).put("state", it.state).put("attributes", it.attributes).toString()) }
                if (ent?.listable == true) {
                    if (added) Text(stringResource(R.string.ha_already_added), style = MaterialTheme.typography.bodySmall, color = StatusColors.online)
                    else OutlinedButton(onClick = {
                        val base = HaLan.server?.let { HaProtocol.normalize(it.local.ifEmpty { it.remote }) }.orEmpty()
                        val found = LanFound(HaProtocol.idFor(entityId), LocalDevice.BRAND_HA, base, ent.deviceClass.ifEmpty { ent.domain }, if (ent.controllable) 1 else 0, supported = true, extra = entityId, name = name)
                        store.localDevices = store.localDevices.filterNot { it.id == found.id } + found.toDevice(name, currentSsid(context))
                        if (store.monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_RESTART)
                        Toast.makeText(context, resources.getString(R.string.lan_added_toast, name), Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.ha_add_to_sg)) }
                }

                if (services.isNotEmpty()) {
                    Text(stringResource(R.string.ha_commands), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    services.forEach { s ->
                        Row(
                            Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable { service = s }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(d.texts.serviceName(s.domain, s.service), style = MaterialTheme.typography.bodyLarge)
                                Text("${s.domain}.${s.service}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
                        }
                    }
                }

                Text(stringResource(R.string.ha_history), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                when (val h = history) {
                    null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                    else -> if (h.size <= 1) Text(stringResource(R.string.ha_history_empty), style = MaterialTheme.typography.bodySmall)
                    else h.takeLast(30).reversed().forEach { p ->
                        Row { Text(clock(p.time), Modifier.weight(0.35f), style = MaterialTheme.typography.bodySmall); Text(p.state, Modifier.weight(0.65f), style = MaterialTheme.typography.bodySmall) }
                    }
                }

                if (attrs.length() > 0) {
                    Text(stringResource(R.string.ha_attributes), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    attrs.keys().asSequence().sorted().forEach { k ->
                        Row {
                            Text(k, Modifier.weight(0.45f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(attrs.opt(k).toString(), Modifier.weight(0.55f), style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_close)) } },
    )
    service?.let { s ->
        HaServiceDialog(d, s, entityId, attrs, onDismiss = { service = null }) {
            service = null
            onChanged()
        }
    }
}

/** Form alanları için seçim listeleri (registry'den). */
private fun choicesFrom(snap: HaRegistry.Snapshot?): Triple<(List<String>) -> List<HaChoice>, () -> List<HaChoice>, () -> List<HaChoice>> = Triple(
    { domains ->
        val states = snap?.states.orEmpty()
        states.values.filter { domains.isEmpty() || it.entityId.substringBefore('.') in domains }
            .map { HaChoice(it.entityId, it.friendlyName ?: it.entityId) }.sortedBy { it.label.lowercase() }
    },
    { snap?.devices.orEmpty().filter { !it.disabled }.map { HaChoice(it.id, it.name) }.sortedBy { it.label.lowercase() } },
    { snap?.areas.orEmpty().map { HaChoice(it.id, it.name) } },
)

@Composable
private fun HaServiceDialog(d: HaData, s: HaServices.Service, entityId: String, attrs: JSONObject, onDismiss: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val scope = rememberCoroutineScope()
    val fields = remember(s, attrs) { HaForm.resolveStates(HaServices.visibleFields(s, attrs), entityId.substringBefore('.'), attrs) }
    val values = remember(s) { mutableStateMapOf<String, Any?>().apply { putAll(HaForm.defaults(fields)) } }
    var errors by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var busy by remember { mutableStateOf(false) }
    val required = stringResource(R.string.ha_flow_required)
    val (ents, devs, areas) = choicesFrom(d.snap)
    val ctx = HaFormContext(
        label = { f, _ -> d.texts.serviceField(s.domain, s.service, f) },
        help = { f, _ -> d.texts.serviceFieldHelp(s.domain, s.service, f) },
        sectionLabel = { sec -> d.texts.serviceSection(s.domain, s.service, sec) },
        optionLabel = { tk, v, fb -> tk?.let { d.texts["component.${s.domain}.selector.$it.options.$v"] } ?: fb ?: v },
        entities = ents, devices = devs, areas = areas,
    )
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(d.texts.serviceName(s.domain, s.service)) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                d.texts.serviceDescription(s.domain, s.service)?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                if (fields.isEmpty()) Text(stringResource(R.string.ha_no_fields), style = MaterialTheme.typography.bodySmall)
                HaFormFields(fields, values, errors, ctx)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, modifier = Modifier.tvFocusRing(), onClick = {
                val miss = HaForm.missing(fields, values)
                if (miss.isNotEmpty()) { errors = miss.associateWith { required }; return@TextButton }
                busy = true
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { HaApi.callService(s.domain, s.service, HaServices.body(entityId, fields, values)) } }
                    busy = false
                    val res = r.getOrNull()
                    if (res != null && res.code in 200..299) {
                        Toast.makeText(context, resources.getString(R.string.ha_run_done), Toast.LENGTH_SHORT).show()
                        onDone()
                    } else {
                        val msg = res?.body?.let { runCatching { JSONObject(it).optString("message") }.getOrNull() }?.ifEmpty { null }
                            ?: res?.let { "HTTP ${it.code}" } ?: r.exceptionOrNull()?.message ?: "?"
                        Toast.makeText(context, resources.getString(R.string.ha_run_failed, msg), Toast.LENGTH_LONG).show()
                    }
                }
            }) { Text(stringResource(R.string.ha_run)) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ------------------------------------------------------------------ Ekle

@Composable
private fun HaAddTab(d: HaData?, lang: String, onChanged: () -> Unit) {
    var discovered by remember { mutableStateOf<List<HaFlow.Discovered>?>(null) }
    var integrations by remember { mutableStateOf<List<HaFlow.Integration>?>(null) }
    var titles by remember { mutableStateOf(HaFlow.Texts(emptyMap())) }
    var query by remember { mutableStateOf("") }
    var flow by remember { mutableStateOf<Pair<String, String?>?>(null) } // (alan, sürmekte olan akış)
    var refresh by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf<String?>(null) }
    // Ağda bulunanlar sekme açıkken 10 sn'de bir yenilenir.
    LaunchedEffect(refresh) {
        while (true) {
            val r = withContext(Dispatchers.IO) { runCatching { HaFlow.parseDiscovered(HaApi.ws(HaApi.cmd("config_entries/flow/progress")).single()) } }
            r.onSuccess { discovered = it }.onFailure { failed = it.message }
            delay(10_000)
        }
    }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val t = runCatching { HaFlow.Texts(HaFlow.parseTranslations(HaApi.translations(lang, "title"))) }.getOrDefault(HaFlow.Texts(emptyMap()))
            titles = t
            runCatching { HaFlow.parseIntegrations(HaApi.ws(HaApi.cmd("integration/descriptions")).single()) { t.title(it) } }
                .onSuccess { integrations = it }.onFailure { failed = it.message }
        }
    }
    val q = query.trim().lowercase()
    val list = integrations.orEmpty().filter { q.isEmpty() || it.name.lowercase().contains(q) || it.domain.contains(q) || it.brand?.lowercase()?.contains(q) == true }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { SectionTitle(stringResource(R.string.ha_discovered)) }
        val found = discovered
        when {
            found == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            found.isEmpty() -> item { Text(stringResource(R.string.ha_discovered_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else -> items(found, key = { "f:" + it.flowId }) { f ->
                SectionCard {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.name ?: titles.title(f.handler) ?: HaFlow.humanize(f.handler), style = MaterialTheme.typography.titleSmall)
                            Text(listOf(titles.title(f.handler) ?: f.handler, f.source).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { flow = f.handler to f.flowId }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.ha_setup)) }
                    }
                }
            }
        }
        failed?.let { item { Text(stringResource(R.string.ha_error, it), color = StatusColors.warning, style = MaterialTheme.typography.bodySmall) } }
        item {
            SectionTitle(stringResource(R.string.ha_integrations_title))
            Text(stringResource(R.string.ha_integrations_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(query, { query = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), placeholder = { Text(stringResource(R.string.ha_search)) })
        }
        if (integrations == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        items(list.take(if (q.isEmpty()) 300 else 1000), key = { "i:" + it.domain + "|" + it.name }) { i ->
            Row(
                Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable { flow = i.domain to null }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(i.name, style = MaterialTheme.typography.bodyLarge)
                    Text(listOfNotNull(i.brand, i.domain).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
            }
            HorizontalDivider()
        }
        item { Box(Modifier.padding(bottom = 24.dp)) }
    }
    flow?.let { (handler, existing) ->
        HaFlowDialog(d, handler, existing, lang, titles.title(handler) ?: integrations?.firstOrNull { it.domain == handler }?.name ?: HaFlow.humanize(handler),
            onDismiss = { flow = null; refresh++ }, onCreated = onChanged)
    }
}

/**
 * Entegrasyon kurulum penceresi: HA'nın adımlarını sırayla gösterir. [existing]: ağda bulunan cihazın bekleyen akışı
 * (kapatınca silinmez, listede kalır); null ise yeni akış başlatılır ve yarıda kapatılırsa iptal edilir.
 */
@Composable
private fun HaFlowDialog(d: HaData?, handler: String, existing: String?, lang: String, title: String, onDismiss: () -> Unit, onCreated: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf<HaFlow.Step?>(null) }
    var texts by remember { mutableStateOf(HaFlow.Texts(emptyMap())) }
    var busy by remember { mutableStateOf(true) }
    var invalid by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var states by remember { mutableStateOf(d?.snap) }
    val values = remember { mutableStateMapOf<String, Any?>() }
    val required = stringResource(R.string.ha_flow_required)

    fun show(s: HaFlow.Step) {
        if (s is HaFlow.Step.Invalid) { invalid = s.errors; return }
        invalid = emptyMap()
        if (s is HaFlow.Step.Form) {
            values.clear()
            values.putAll(HaForm.defaults(s.fields))
            // Zorunlu açık/kapalı alanlar HA'ya hep gönderilmeli.
            fun bools(list: List<HaForm.Field>) { list.forEach { f -> val k = f.kind; if (k is HaForm.Kind.Section) bools(k.fields) else if (k == HaForm.Kind.Bool && f.name !in values) values[f.name] = false } }
            bools(s.fields)
        }
        step = s
    }

    LaunchedEffect(handler, existing) {
        val r = withContext(Dispatchers.IO) {
            runCatching { texts = HaFlow.Texts(HaFlow.parseTranslations(HaApi.translations(lang, "config", listOf(handler), configFlow = true))) +
                HaFlow.parseTranslations(HaApi.translations(lang, "selector", listOf(handler))) }
            // Varlık seçicisi için güncel durumlar (panel henüz yüklenmediyse).
            if (states == null) runCatching { HaRegistry.Snapshot(emptyList(), emptyList(), emptyList(), HaRegistry.parseStates(HaApi.get("/api/states"))) }.onSuccess { states = it }
            runCatching { if (existing != null) HaApi.flowGet(existing) else HaApi.flowStart(handler) }
        }
        busy = false
        show(r.fold({ HaFlow.parseStep(handler, it.code, it.body) }, { HaFlow.Step.Failed(handler, it.message ?: "?") }))
    }
    // Arka planda süren adım: 2 sn'de bir yeniden sorulur.
    LaunchedEffect(step) {
        val s = step
        if (s is HaFlow.Step.Progress) {
            delay(2000)
            val r = withContext(Dispatchers.IO) { runCatching { HaApi.flowGet(s.flowId) } }
            show(r.fold({ HaFlow.parseStep(handler, it.code, it.body) }, { HaFlow.Step.Failed(handler, it.message ?: "?") }))
        }
    }

    fun send(flowId: String, input: JSONObject) {
        busy = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { HaApi.flowStep(flowId, input) } }
            busy = false
            val next = r.fold({ HaFlow.parseStep(handler, it.code, it.body) }, { HaFlow.Step.Failed(handler, it.message ?: "?") })
            if (next is HaFlow.Step.Created) onCreated()
            show(next)
        }
    }

    val current = step
    val finished = current is HaFlow.Step.Created || current is HaFlow.Step.Aborted || current is HaFlow.Step.Failed
    val flowId = when (current) {
        is HaFlow.Step.Form -> current.flowId
        is HaFlow.Step.Menu -> current.flowId
        is HaFlow.Step.External -> current.flowId
        is HaFlow.Step.Progress -> current.flowId
        else -> null
    }
    val leave = {
        // Kullanıcının başlattığı yarım akış HA'da kalmasın; ağda bulunanınki silinmez (listede kalsın).
        if (!finished && existing == null && flowId != null) scope.launch(Dispatchers.IO) { runCatching { HaApi.flowAbort(flowId) } }
        onDismiss()
    }
    val (ents, devs, areas) = choicesFrom(states)

    AlertDialog(
        onDismissRequest = { if (!busy) leave() },
        title = {
            Text(
                when (current) {
                    is HaFlow.Step.Form -> texts.stepTitle(handler, current.stepId)?.let { HaFlow.fill(it, current.placeholders) } ?: title
                    is HaFlow.Step.Menu -> texts.stepTitle(handler, current.stepId)?.let { HaFlow.fill(it, current.placeholders) } ?: title
                    else -> title
                },
            )
        },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (current) {
                    null -> Unit
                    is HaFlow.Step.Form -> {
                        texts.stepDescription(handler, current.stepId)?.let { RichText(HaFlow.fill(it, current.placeholders)) }
                        val errs = current.errors + invalid
                        errs["base"]?.let { Text(texts.error(handler, it), color = MaterialTheme.colorScheme.error) }
                        val ctx = HaFormContext(
                            label = { f, sec -> texts.field(handler, current.stepId, f, sec) },
                            help = { f, sec -> texts.fieldHelp(handler, current.stepId, f, sec)?.let { HaFlow.fill(it, current.placeholders) } },
                            sectionLabel = { sec -> texts.section(handler, current.stepId, sec) },
                            optionLabel = { tk, v, fb -> texts.option(handler, tk, v, fb) },
                            entities = ents, devices = devs, areas = areas,
                        )
                        HaFormFields(current.fields, values, errs.filterKeys { it != "base" }.mapValues { (_, v) -> if (v.contains(' ')) v else texts.error(handler, v) }, ctx)
                    }
                    is HaFlow.Step.Menu -> {
                        texts.stepDescription(handler, current.stepId)?.let { RichText(HaFlow.fill(it, current.placeholders)) }
                        current.options.forEach { o ->
                            OutlinedButton(onClick = { send(current.flowId, JSONObject().put("next_step_id", o)) }, enabled = !busy, modifier = Modifier.fillMaxWidth().tvFocusRing()) {
                                Text(texts.menuOption(handler, current.stepId, o))
                            }
                        }
                    }
                    is HaFlow.Step.External -> {
                        Text(stringResource(R.string.ha_flow_external), style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(current.url))) } }, modifier = Modifier.tvFocusRing()) {
                            Text(stringResource(R.string.ha_flow_open_browser))
                        }
                    }
                    is HaFlow.Step.Progress -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.padding(end = 12.dp))
                            Text(current.action?.let { texts.progress(handler, it) } ?: stringResource(R.string.ha_flow_progress))
                        }
                    }
                    is HaFlow.Step.Created -> Text(stringResource(R.string.ha_flow_created, current.title), style = MaterialTheme.typography.bodyLarge, color = StatusColors.online)
                    is HaFlow.Step.Aborted -> Text(stringResource(R.string.ha_flow_aborted, HaFlow.fill(texts.abort(handler, current.reason, current.translationDomain), current.placeholders)))
                    is HaFlow.Step.Failed -> Text(stringResource(R.string.ha_flow_failed, current.message), color = StatusColors.warning)
                    is HaFlow.Step.Invalid -> Unit
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            when (current) {
                is HaFlow.Step.Form -> TextButton(enabled = !busy, modifier = Modifier.tvFocusRing(), onClick = {
                    val miss = HaForm.missing(current.fields, values)
                    if (miss.isNotEmpty()) { invalid = miss.associateWith { required }; return@TextButton }
                    send(current.flowId, HaForm.toJson(current.fields, values, nestSections = true))
                }) { Text(stringResource(if (current.lastStep == true) R.string.ha_flow_finish else R.string.ha_flow_next)) }
                is HaFlow.Step.External -> TextButton(enabled = !busy, modifier = Modifier.tvFocusRing(), onClick = {
                    busy = true
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { runCatching { HaApi.flowGet(current.flowId) } }
                        busy = false
                        show(r.fold({ HaFlow.parseStep(handler, it.code, it.body) }, { HaFlow.Step.Failed(handler, it.message ?: "?") }))
                    }
                }) { Text(stringResource(R.string.ha_flow_continue)) }
                else -> if (finished) TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_close)) }
            }
        },
        dismissButton = { if (!finished) TextButton(enabled = !busy, onClick = leave, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.action_cancel)) } },
    )
}

// ------------------------------------------------------------------ Entegrasyonlar

@Composable
private fun HaEntriesTab(lang: String) {
    var entries by remember { mutableStateOf<List<HaFlow.Entry>?>(null) }
    var titles by remember { mutableStateOf(HaFlow.Texts(emptyMap())) }
    var failed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching { HaFlow.parseEntries(HaApi.ws(HaApi.cmd("config_entries/get")).single()) }.onSuccess { entries = it }.onFailure { failed = it.message }
            runCatching { titles = HaFlow.Texts(HaFlow.parseTranslations(HaApi.translations(lang, "title"))) }
        }
    }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        failed?.let { item { Text(stringResource(R.string.ha_error, it), color = StatusColors.warning) } }
        val list = entries
        if (list == null && failed == null) item { LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp)) }
        if (list != null && list.isEmpty()) item { Text(stringResource(R.string.ha_entries_empty), Modifier.padding(top = 8.dp)) }
        list.orEmpty().groupBy { it.domain }.forEach { (domain, group) ->
            item(key = "d:$domain") { SectionTitle(titles.title(domain) ?: HaFlow.humanize(domain)) }
            items(group, key = { "e:" + it.entryId }) { e ->
                SectionCard {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(e.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        val (label, color) = when {
                            e.disabled -> R.string.ha_entry_disabled to MaterialTheme.colorScheme.onSurfaceVariant
                            e.state == "loaded" -> R.string.ha_entry_loaded to StatusColors.online
                            e.state == "setup_retry" -> R.string.ha_entry_retry to StatusColors.warning
                            e.state == "not_loaded" -> R.string.ha_entry_not_loaded to MaterialTheme.colorScheme.onSurfaceVariant
                            else -> R.string.ha_entry_error to MaterialTheme.colorScheme.error
                        }
                        Text(stringResource(label), color = color, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        item { Box(Modifier.padding(bottom = 24.dp)) }
    }
}
