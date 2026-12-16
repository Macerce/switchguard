package com.macerce.switchguard.ui

import com.macerce.switchguard.ui.theme.TabularStyle
import com.macerce.switchguard.ui.theme.NextSectionOverline
import com.macerce.switchguard.ui.theme.nextGlass
import android.content.Context
import android.net.wifi.WifiManager
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.macerce.switchguard.R
import com.macerce.switchguard.api.BambuLan
import com.macerce.switchguard.api.EwelinkLan
import com.macerce.switchguard.api.HttpPrinterLan
import com.macerce.switchguard.api.HaLan
import com.macerce.switchguard.api.HueLan
import com.macerce.switchguard.api.LanScan
import com.macerce.switchguard.api.LocalLan
import com.macerce.switchguard.api.ShellyLan
import com.macerce.switchguard.core.Cloud
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.LanFound
import com.macerce.switchguard.core.LocalDevice
import com.macerce.switchguard.core.ShellyAuth
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.service.MonitorService
import com.macerce.switchguard.ui.theme.StatusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Telefonun bağlı olduğu Wi-Fi ağının adı. Android ağ adını yalnızca konum izni verilmiş ve konum açıkken söyler;
 * okunamazsa null.
 */
fun currentSsid(context: Context): String? = runCatching {
    @Suppress("DEPRECATION")
    val raw = context.applicationContext.getSystemService(WifiManager::class.java)?.connectionInfo?.ssid
    raw?.removeSurrounding("\"")?.takeIf { it.isNotBlank() && it != WifiManager.UNKNOWN_SSID && it != "unknown ssid" }
}.getOrNull()

/**
 * "Cihaz ekle (yerel ağ)": rehberli ekleme. Önce marka seçilir; marka sayfasında numaralı hazırlık adımları,
 * canlı "Bu ağda bulunanlar" listesi, (Shelly'de) "IP adresiyle ekle" ve "Bulamıyor musun?" sorun giderme bölümü
 * vardır. Eklenen cihaz Cihazlar ekranına girer; telefonun o an bağlı olduğu ağ detayına "Eklendiği ağ" olarak yazılır.
 * İzleme kapalıysa arama yalnızca bu pencere açıkken çalışır.
 */
@Composable
fun LanAddDialog(onDismiss: () -> Unit) {
    var brand by remember { mutableStateOf<String?>(null) }
    val b = brand
    if (b == null) BrandPicker(onDismiss) { brand = it } else BrandPage(b, onBack = { brand = null }, onDismiss = onDismiss)
}

/** Ekleme penceresindeki markalar: marka, açıklama, renk. Yeni marka buraya ve [brandSteps]'e eklenir. */
private val BRANDS = listOf(
    Triple(LocalDevice.BRAND_SHELLY, R.string.lan_brand_shelly_desc, Hue.BLUE),
    Triple(LocalDevice.BRAND_SONOFF, R.string.lan_brand_sonoff_desc, Hue.TEAL),
    Triple(LocalDevice.BRAND_TASMOTA, R.string.lan_brand_tasmota_desc, Hue.GREEN),
    Triple(LocalDevice.BRAND_ESPHOME, R.string.lan_brand_esphome_desc, Hue.SLATE),
    Triple(LocalDevice.BRAND_HUE, R.string.lan_brand_hue_desc, Hue.AMBER),
    Triple(LocalDevice.BRAND_KASA, R.string.lan_brand_kasa_desc, Hue.INDIGO),
    Triple(LocalDevice.BRAND_TAPO, R.string.lan_brand_tapo_desc, Hue.PURPLE),
    Triple(LocalDevice.BRAND_HA, R.string.lan_brand_ha_desc, Hue.ORANGE),
    // 3D yazıcılar.
    Triple(LocalDevice.BRAND_BAMBU, R.string.lan_brand_bambu_desc, Hue.GREEN),
    Triple(LocalDevice.BRAND_PRUSALINK, R.string.lan_brand_prusa_desc, Hue.ORANGE),
    Triple(LocalDevice.BRAND_CREALITY, R.string.lan_brand_creality_desc, Hue.BLUE),
    Triple(LocalDevice.BRAND_ELEGOO, R.string.lan_brand_elegoo_desc, Hue.INDIGO),
    Triple(LocalDevice.BRAND_MOONRAKER, R.string.lan_brand_moonraker_desc, Hue.SLATE),
    Triple(LocalDevice.BRAND_OCTOPRINT, R.string.lan_brand_octoprint_desc, Hue.TEAL),
)

fun brandName(brand: String) = when (brand) {
    LocalDevice.BRAND_SHELLY -> "Shelly"
    LocalDevice.BRAND_TASMOTA -> "Tasmota"
    LocalDevice.BRAND_ESPHOME -> "ESPHome"
    LocalDevice.BRAND_HUE -> "Philips Hue"
    LocalDevice.BRAND_KASA -> "TP-Link Kasa"
    LocalDevice.BRAND_TAPO -> "TP-Link Tapo"
    LocalDevice.BRAND_HA -> "Home Assistant"
    LocalDevice.BRAND_BAMBU -> "Bambu Lab"
    LocalDevice.BRAND_OCTOPRINT -> "OctoPrint"
    LocalDevice.BRAND_MOONRAKER -> "Klipper (Moonraker)"
    LocalDevice.BRAND_PRUSALINK -> "Prusa (PrusaLink)"
    LocalDevice.BRAND_ELEGOO -> "Elegoo"
    LocalDevice.BRAND_CREALITY -> "Creality"
    else -> "Sonoff"
}

private fun brandSteps(brand: String): List<Int> = when (brand) {
    LocalDevice.BRAND_SHELLY -> listOf(R.string.lan_shelly_step1, R.string.lan_shelly_step2, R.string.lan_shelly_step3)
    LocalDevice.BRAND_TASMOTA -> listOf(R.string.lan_tasmota_step1, R.string.lan_tasmota_step2, R.string.lan_tasmota_step3)
    LocalDevice.BRAND_ESPHOME -> listOf(R.string.lan_esphome_step1, R.string.lan_esphome_step2, R.string.lan_esphome_step3)
    LocalDevice.BRAND_HUE -> listOf(R.string.lan_hue_step1, R.string.lan_hue_step2, R.string.lan_hue_step3)
    LocalDevice.BRAND_KASA -> listOf(R.string.lan_kasa_step1, R.string.lan_kasa_step2, R.string.lan_kasa_step3)
    LocalDevice.BRAND_TAPO -> listOf(R.string.lan_tapo_step1, R.string.lan_tapo_step2, R.string.lan_tapo_step3)
    LocalDevice.BRAND_HA -> listOf(R.string.lan_ha_step1, R.string.lan_ha_step2, R.string.lan_ha_step3)
    LocalDevice.BRAND_BAMBU -> listOf(R.string.lan_bambu_step1, R.string.lan_bambu_step2, R.string.lan_bambu_step3)
    LocalDevice.BRAND_OCTOPRINT -> listOf(R.string.lan_octoprint_step1, R.string.lan_octoprint_step2, R.string.lan_printer_remote_step)
    LocalDevice.BRAND_MOONRAKER -> listOf(R.string.lan_moonraker_step1, R.string.lan_moonraker_step2, R.string.lan_printer_remote_step)
    LocalDevice.BRAND_PRUSALINK -> listOf(R.string.lan_prusa_step1, R.string.lan_prusa_step2, R.string.lan_printer_remote_step)
    LocalDevice.BRAND_ELEGOO -> listOf(R.string.lan_elegoo_step1, R.string.lan_elegoo_step2, R.string.lan_ws_printer_remote_step)
    LocalDevice.BRAND_CREALITY -> listOf(R.string.lan_creality_step1, R.string.lan_creality_step2, R.string.lan_ws_printer_remote_step)
    else -> listOf(R.string.lan_sonoff_step1, R.string.lan_sonoff_step2, R.string.lan_sonoff_step3)
}

@Composable
private fun BrandPicker(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Router, null) },
        title = { Text(stringResource(R.string.lan_add_title)) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.lan_brand_hint), style = MaterialTheme.typography.bodyMedium)
                BRANDS.forEach { (b, desc, hue) ->
                    val printer = b in LocalDevice.PRINTER_BRANDS
                    if (b == LocalDevice.BRAND_BAMBU) NextSectionOverline(
                        stringResource(R.string.lan_printers_header), Modifier.padding(top = 14.dp, bottom = 4.dp),
                    )
                    Row(
                        Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(14.dp))
                            .nextGlass(shape = RoundedCornerShape(14.dp))
                            .clickable { onPick(b) }.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HueIcon(if (printer) Icons.Rounded.Print else Icons.Rounded.Router, hue, size = 36.dp)
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(brandName(b), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(stringResource(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(stringResource(R.string.lan_brand_soon), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}

/** Bulunan bir cihazın listedeki satırı (markalarda ortak). */
private class FoundRow(
    val id: String, val title: String, val detail: String, val addable: Boolean, val warning: String?,
    val defaultName: String,
    /** Şifreli Shelly: dokununca önce şifre sorulur. [credentials]: doğrulanmış şifre (eklenince kaydedilir). */
    val shelly: ShellyLan.Found? = null, val credentials: ShellyAuth.Credentials? = null,
    /** Yoklamalı marka ([com.macerce.switchguard.api.PolledLan]) satırı; kilitliyse şifre sorulur. */
    val found: LanFound? = null,
    val make: (name: String, ssid: String?) -> LocalDevice,
)

@Composable
private fun BrandPage(brand: String, onBack: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val ssid = remember { currentSsid(context) }
    val shelly = brand == LocalDevice.BRAND_SHELLY
    val driver = remember(brand) { LocalLan.driver(brand) }
    DisposableEffect(brand) {
        if (driver != null) {
            if (driver === HaLan) HaLan.server = store.haServer
            driver.setCredentials(store.shellyAuth)
            driver.startDiscovery(context)
            onDispose { driver.stopDiscoveryIfIdle() }
        } else if (shelly) {
            ShellyLan.setCredentials(store.shellyAuth)
            ShellyLan.startDiscovery(context)
            onDispose { ShellyLan.stopDiscoveryIfIdle() }
        } else {
            val started = !EwelinkLan.running
            if (started) {
                EwelinkLan.setKeys(store.lanKeys)
                EwelinkLan.start(context) { _, _ -> }
            }
            onDispose { if (started && !store.monitoringEnabled) EwelinkLan.stop() }
        }
    }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1500); tick++ } }
    val known = remember(version) { store.snapshots.associateBy { it.id } }
    // IP ile bulunan (mDNS'te görünmeyen) ve şifresi doğrulanan Shelly'ler de listeye girer (aramadakinin yerine geçer).
    var manual by remember { mutableStateOf<Map<String, ShellyLan.Found>>(emptyMap()) }
    val rows = remember(tick, version, manual) {
        val res = resources
        fun ch(n: Int) = if (n > 1) res.getString(R.string.lan_channels, n) else null
        // Eşleşmiş Hue köprüsünün kendi satırı gösterilmez (lambaları listelenir).
        if (driver != null) driver.all().values.filter { !(it.extra == HueLan.BRIDGE && !it.locked) }.sortedBy { it.host + it.id }.map { f ->
            val existing = known[f.id]
            val model = f.name ?: if (f.model.startsWith(brandName(brand), ignoreCase = true)) f.model else "${brandName(brand)} ${f.model}".trim()
            // Home Assistant varlıklarında adres yerine varlık kimliği (switch.pompa) daha anlamlı.
            val where = when {
                brand == LocalDevice.BRAND_HA && f.extra.contains('.') -> f.extra
                f.host.isEmpty() -> "Bambu Cloud"
                else -> f.host
            }
            FoundRow(
                f.id, existing?.name ?: model, listOfNotNull(where, ch(f.channels)).joinToString(" · "),
                addable = existing == null && (f.supported || f.locked),
                warning = when {
                    existing != null -> null
                    f.locked && f.brand == LocalDevice.BRAND_HA -> res.getString(R.string.lan_ha_locked)
                    f.locked && f.extra == HueLan.BRIDGE -> res.getString(R.string.lan_hue_locked)
                    f.locked && brand == LocalDevice.BRAND_BAMBU -> res.getString(R.string.lan_bambu_locked)
                    f.locked && (brand == LocalDevice.BRAND_OCTOPRINT || brand == LocalDevice.BRAND_MOONRAKER) -> res.getString(R.string.lan_apikey_locked)
                    f.locked -> res.getString(R.string.lan_locked_generic)
                    !f.supported -> res.getString(R.string.lan_unsupported_generic)
                    else -> null
                },
                defaultName = model, credentials = f.credentials, found = f,
            ) { name, net -> f.toDevice(name, net) }
        } else if (shelly) (ShellyLan.all() + manual).values.sortedBy { it.host }.map { f ->
            val existing = known[f.info.id]
            val model = "Shelly ${f.info.model}".trim()
            FoundRow(
                f.info.id, existing?.name ?: model, listOfNotNull(f.host, ch(f.info.channels)).joinToString(" · "),
                addable = existing == null && (f.supported || f.locked),
                warning = when {
                    existing != null -> null
                    f.locked -> res.getString(R.string.lan_shelly_auth)
                    !f.supported -> res.getString(R.string.lan_shelly_unsupported)
                    else -> null
                },
                defaultName = model, shelly = f, credentials = f.credentials,
            ) { name, net ->
                LocalDevice(f.info.id, name, f.info.channels.coerceIn(0, 4), net, f.host, System.currentTimeMillis(), LocalDevice.BRAND_SHELLY, f.info.gen)
            }
        } else EwelinkLan.all().entries.sortedBy { it.value.host }.map { (id, e) ->
            val existing = known[id]
            FoundRow(
                id, existing?.name ?: id, listOfNotNull(e.host, ch(e.switches.size)).joinToString(" · "),
                addable = existing == null && e.decoded,
                warning = if (existing == null && !e.decoded) res.getString(R.string.lan_add_encrypted) else null,
                defaultName = "Sonoff " + id.takeLast(4),
            ) { name, net -> LocalDevice(id, name, e.switches.size.coerceIn(1, 4), net, e.host, System.currentTimeMillis()) }
        }
    }
    var naming by remember { mutableStateOf<FoundRow?>(null) }
    var askPassword by remember { mutableStateOf<ShellyLan.Found?>(null) }
    var askGeneric by remember { mutableStateOf<LanFound?>(null) }
    var pairHue by remember { mutableStateOf<LanFound?>(null) }
    /** Home Assistant bağlantı penceresi: null kapalı, "" boş adresle, diğerleri o yerel adresle açık. */
    var haConnect by remember { mutableStateOf<String?>(null) }
    var bambuCloud by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    var setup by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    var remote by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Router, null) },
        title = { Text(stringResource(R.string.lan_brand_title, brandName(brand))) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Wifi, null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        ssid?.let { stringResource(R.string.lan_add_network, it) } ?: stringResource(R.string.lan_network_unknown),
                        style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 8.dp),
                    )
                }
                Text(stringResource(R.string.lan_steps_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                brandSteps(brand).forEachIndexed { i, res -> StepLine(i + 1, stringResource(res)) }
                if (shelly) Row(
                    Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable { setup = true }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Wifi, null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        stringResource(R.string.lan_shelly_setup_open), style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).padding(start = 8.dp),
                    )
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.primary)
                }

                // Yerel cihaz dışarıdan da kullanılmak istenirse: Tailscale rehberi (port açma yerine).
                Row(
                    Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable { remote = true }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Public, null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        stringResource(R.string.remote_access_link), style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).padding(start = 8.dp),
                    )
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.primary)
                }
                Text(
                    stringResource(R.string.lan_found_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (rows.isEmpty()) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(stringResource(R.string.lan_add_searching), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (brand == LocalDevice.BRAND_HA) TextButton(onClick = { haConnect = "" }, modifier = Modifier.tvFocusRing()) {
                    Text(stringResource(if (store.haServer == null) R.string.ha_connect_open else R.string.ha_connect_edit))
                }
                if (brand == LocalDevice.BRAND_BAMBU) {
                    val account = store.shellyAuth[BambuLan.CLOUD]?.user?.split('|')?.getOrNull(2)
                    TextButton(onClick = { bambuCloud = true }, modifier = Modifier.tvFocusRing()) {
                        Text(account?.let { stringResource(R.string.bambu_cloud_signed, it) } ?: stringResource(R.string.bambu_cloud_open))
                    }
                }
                // Çok varlık (Home Assistant, Hue) olduğunda arama kutusu.
                if (rows.size > 12) OutlinedTextField(
                    value = filter, onValueChange = { filter = it.take(40) }, singleLine = true,
                    placeholder = { Text(stringResource(R.string.lan_filter)) }, modifier = Modifier.fillMaxWidth(),
                )
                rows.filter { filter.isBlank() || it.title.contains(filter.trim(), ignoreCase = true) || it.id.contains(filter.trim(), ignoreCase = true) }.forEach { r ->
                    FoundLine(r, added = known.containsKey(r.id)) {
                        when {
                            r.shelly?.locked == true -> askPassword = r.shelly
                            r.found?.locked == true && r.found.brand == LocalDevice.BRAND_HA -> haConnect = r.found.host
                            r.found?.locked == true && r.found.extra == HueLan.BRIDGE -> pairHue = r.found
                            r.found?.locked == true -> askGeneric = r.found
                            else -> naming = r
                        }
                    }
                }

                if (shelly) IpAdd({ h -> ShellyLan.probe(h)?.also { f -> manual = manual + (f.info.id to f) } != null })
                if (driver != null) {
                    IpAdd({ h -> driver.probe(h, null, quickly = false)?.also(driver::remember) != null }, allowUrl = driver is HttpPrinterLan)
                    ScanLine(driver)
                }

                Row(
                    Modifier.fillMaxWidth().tvFocusRing(RoundedCornerShape(8.dp)).clickable { help = !help }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.AutoMirrored.Rounded.HelpOutline, null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        stringResource(R.string.lan_help_title), style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f).padding(start = 8.dp),
                    )
                    Icon(if (help) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = MaterialTheme.colorScheme.primary)
                }
                if (help) Text(stringResource(R.string.lan_help_body), style = MaterialTheme.typography.bodySmall)
            }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onBack) { Text(stringResource(R.string.action_back)) } },
        confirmButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
    naming?.let { r ->
        // Home Assistant varlıkları sunucunun yerel/dış adres seçimini kullanır: ağ adı ve IP sorulmaz.
        val draft = remember(r) { r.make(r.defaultName, ssid) }
        val pinnable = draft.brand != LocalDevice.BRAND_HA && !draft.isPrinter
        LanAddNameDialog(
            r.defaultName, defaultNetwork = ssid, defaultIp = draft.ip, showNetwork = pinnable,
            // Sonoff (DIY) yalnız kendi duyurusundaki adresle konuşur: sabit IP kullanılmaz.
            showIp = !draft.isSonoff, onDismiss = { naming = null },
        ) { name, network, ip ->
            val made = r.make(name, ssid)
            val d = when {
                pinnable -> made.copy(network = network, ip = ip)
                made.isPrinter -> made.copy(ip = ip?.takeIf { it.isNotBlank() } ?: made.ip?.takeIf { it.isNotBlank() })
                else -> made
            }
            r.credentials?.let { c ->
                store.shellyAuth = store.shellyAuth + (d.id to c)
                ShellyLan.setCredentials(store.shellyAuth)
                LocalLan.drivers.values.forEach { it.setCredentials(store.shellyAuth) }
            }
            store.localDevices = store.localDevices.filterNot { it.id == d.id } + d
            if (store.monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_RESTART)
            naming = null
            Toast.makeText(context, resources.getString(R.string.lan_added_toast, name), Toast.LENGTH_SHORT).show()
            onDismiss()
        }
    }
    if (setup) ShellySetupDialog(ssid) { setup = false }
    if (bambuCloud) BambuCloudDialog(onDismiss = { bambuCloud = false }) { list ->
        bambuCloud = false
        list.forEach { cp ->
            val lanHost = BambuLan.all()[cp.serial]?.host.orEmpty()
            val c = cp.accessCode?.let { ShellyAuth.Credentials(com.macerce.switchguard.core.BambuProtocol.LAN_USER, it) }
            BambuLan.remember(LanFound(cp.serial, LocalDevice.BRAND_BAMBU, lanHost, cp.model, 0, supported = true, credentials = c, name = cp.name))
            // Eklenmiş yazıcının erişim kodu da güncellenir (evdeyken yerel ağdan bağlansın).
            if (c != null && known.containsKey(cp.serial)) store.shellyAuth = store.shellyAuth + (cp.serial to c)
        }
        BambuLan.setCredentials(store.shellyAuth)
        if (store.monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_RESTART)
        Toast.makeText(context, resources.getString(R.string.bambu_cloud_found, list.size), Toast.LENGTH_LONG).show()
    }
    haConnect?.let { pre ->
        HaConnectDialog(pre.ifEmpty { null }, onDismiss = { haConnect = null }) { msg ->
            haConnect = null
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }
    pairHue?.let { f ->
        HuePairDialog(f, onDismiss = { pairHue = null }) { key ->
            store.shellyAuth = store.shellyAuth + (f.id to ShellyAuth.Credentials(key, ""))
            HueLan.setCredentials(store.shellyAuth)
            pairHue = null
        }
    }
    askGeneric?.let { f ->
        val d = driver
        val tapo = brand == LocalDevice.BRAND_TAPO
        val keyOnly = brand == LocalDevice.BRAND_BAMBU || brand == LocalDevice.BRAND_OCTOPRINT || brand == LocalDevice.BRAND_MOONRAKER
        if (d != null) LanPasswordDialog(
            "${brandName(brand)} · ${f.host}", onDismiss = { askGeneric = null },
            defaultUser = when {
                tapo -> ""
                brand == LocalDevice.BRAND_BAMBU -> com.macerce.switchguard.core.BambuProtocol.LAN_USER
                keyOnly -> "api"
                brand == LocalDevice.BRAND_PRUSALINK -> com.macerce.switchguard.core.PrusaLinkProtocol.USER
                else -> ShellyAuth.DEFAULT_USER
            },
            userLabel = if (tapo) R.string.lan_tapo_email else R.string.lan_shelly_user,
            body = when (brand) {
                LocalDevice.BRAND_TAPO -> R.string.lan_tapo_pw_body
                LocalDevice.BRAND_BAMBU -> R.string.lan_bambu_pw_body
                LocalDevice.BRAND_OCTOPRINT -> R.string.lan_octoprint_pw_body
                LocalDevice.BRAND_MOONRAKER -> R.string.lan_moonraker_pw_body
                LocalDevice.BRAND_PRUSALINK -> R.string.lan_prusa_pw_body
                else -> R.string.lan_pw_body_generic
            },
            showUser = !keyOnly,
            passwordLabel = when (brand) {
                LocalDevice.BRAND_BAMBU -> R.string.lan_bambu_code
                LocalDevice.BRAND_OCTOPRINT, LocalDevice.BRAND_MOONRAKER -> R.string.lan_api_key
                else -> R.string.lan_shelly_pw
            },
        ) { cred ->
            val r = withContext(Dispatchers.IO) { d.probe(f.host, cred, quickly = false) }
            when {
                r == null -> resources.getString(R.string.lan_ip_not_found, f.host)
                r.locked || r.wrongPassword -> resources.getString(R.string.lan_shelly_pw_wrong)
                else -> {
                    // Tapo: aynı TP-Link hesabı diğer cihazları da açar.
                    if (tapo) r.credentials?.let { c ->
                        store.shellyAuth = store.shellyAuth + (com.macerce.switchguard.api.TapoLan.ACCOUNT to c)
                        d.setCredentials(store.shellyAuth)
                    }
                    d.forget(f.id)
                    d.remember(r)
                    askGeneric = null
                    if (r.supported) {
                        val model = r.name ?: if (r.model.startsWith(brandName(brand), ignoreCase = true)) r.model else "${brandName(brand)} ${r.model}".trim()
                        naming = FoundRow(r.id, model, r.host, true, null, model, credentials = r.credentials, found = r) { name, net -> r.toDevice(name, net) }
                    }
                    null
                }
            }
        }
    }
    if (remote) RemoteAccessDialog { remote = false }
    askPassword?.let { f ->
        ShellyPasswordDialog(f, onDismiss = { askPassword = null }) { ok ->
            askPassword = null
            manual = manual + (ok.info.id to ok)
            // Şifre doğru ve rölesi var: doğrudan ad sorulur; rölesizse satırda "desteklenmiyor" görünür.
            if (ok.supported) {
                val model = "Shelly ${ok.info.model}".trim()
                naming = FoundRow(ok.info.id, model, ok.host, true, null, model, ok, ok.credentials) { name, net ->
                    LocalDevice(ok.info.id, name, ok.info.channels.coerceIn(0, 4), net, ok.host, System.currentTimeMillis(), LocalDevice.BRAND_SHELLY, ok.info.gen)
                }
            }
        }
    }
}

/**
 * Şifreli Shelly'nin giriş bilgisi. Gen1'de kullanıcı adı ayarlanabilir (varsayılan admin), Gen2+'da her zaman admin
 * olduğu için yalnızca şifre sorulur. Şifre cihazdan durum okunarak doğrulanır; doğruysa [onVerified].
 */
@Composable
private fun ShellyPasswordDialog(found: ShellyLan.Found, onDismiss: () -> Unit, onVerified: (ShellyLan.Found) -> Unit) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(ShellyAuth.DEFAULT_USER) }
    var password by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, null) },
        title = { Text(stringResource(R.string.lan_shelly_pw_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Shelly ${found.info.model} · ${found.host}", style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.lan_shelly_pw_body), style = MaterialTheme.typography.bodySmall)
                if (found.info.gen <= 1) OutlinedTextField(
                    value = user, onValueChange = { user = it.take(64); error = null }, singleLine = true,
                    label = { Text(stringResource(R.string.lan_shelly_user)) }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password, onValueChange = { password = it.take(128); error = null }, singleLine = true,
                    label = { Text(stringResource(R.string.lan_shelly_pw)) }, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
                )
                if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StatusColors.warning) }
            }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            TextButton(
                enabled = !checking && password.isNotEmpty() && user.isNotBlank(), modifier = Modifier.tvFocusRing(),
                onClick = {
                    checking = true
                    val cred = ShellyAuth.Credentials(user.trim(), password)
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { ShellyLan.probe(found.host, cred) }
                        checking = false
                        when {
                            r == null -> error = resources.getString(R.string.lan_ip_not_found, found.host)
                            r.wrongPassword || r.locked -> error = resources.getString(R.string.lan_shelly_pw_wrong)
                            else -> onVerified(r)
                        }
                    }
                },
            ) { Text(stringResource(if (checking) R.string.lan_ip_checking else R.string.lan_shelly_pw_ok)) }
        },
    )
}

@Composable
private fun StepLine(n: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            "$n", style = MaterialTheme.typography.labelMedium.merge(TabularStyle), color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp).nextGlass(shape = CircleShape, accentBorder = MaterialTheme.colorScheme.primary).wrapContentSize(Alignment.Center),
        )
        Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 10.dp).weight(1f))
    }
}

@Composable
private fun FoundLine(r: FoundRow, added: Boolean, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).tvFocusRing(RoundedCornerShape(12.dp))
            .nextGlass(shape = RoundedCornerShape(12.dp), accentBorder = if (r.addable) MaterialTheme.colorScheme.primary else null)
            .then(if (r.addable) Modifier.clickable(onClick = onAdd) else Modifier)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (r.warning == null) Icons.Rounded.Router else Icons.Rounded.Lock, null,
            tint = if (r.addable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(r.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(r.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r.warning?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StatusColors.warning) }
        }
        when {
            added -> Text(stringResource(R.string.lan_add_added), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            r.addable -> TextButton(onClick = onAdd, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.board_add)) }
        }
    }
}

/** "IP adresiyle ekle": mDNS'te görünmeyen cihazı adresinden sorgular; [probe] bulunca listeye koyar ve true döner. */
@Composable
private fun IpAdd(probe: (String) -> Boolean, allowUrl: Boolean = false) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var ip by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    Text(
        stringResource(R.string.lan_add_by_ip), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 4.dp),
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = ip, onValueChange = {
                ip = if (allowUrl) it.filter { c -> !c.isWhitespace() }.take(200) else it.filter { c -> c.isDigit() || c == '.' || c == ':' }.take(21)
                error = null
            },
            singleLine = true, placeholder = { Text(stringResource(if (allowUrl) R.string.lan_ip_or_url_hint else R.string.lan_ip_hint)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.weight(1f),
        )
        TextButton(
            enabled = !checking && (ip.trim().count { it == '.' } == 3 || (allowUrl && "://" in ip && '.' in ip)), modifier = Modifier.tvFocusRing(),
            onClick = {
                checking = true
                val host = ip.trim()
                scope.launch {
                    val ok = withContext(Dispatchers.IO) { probe(host) }
                    checking = false
                    if (!ok) error = resources.getString(R.string.lan_ip_not_found, host)
                }
            },
        ) { Text(stringResource(if (checking) R.string.lan_ip_checking else R.string.lan_ip_find)) }
    }
    error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StatusColors.warning) }
}

/** "Ağı tara": Wi-Fi alt ağındaki her adresi bu markaya sorar (mDNS yayınlamayan cihazlar için). */
@Composable
private fun ScanLine(driver: com.macerce.switchguard.api.PolledLan) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableStateOf<Int?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(
            enabled = progress == null, modifier = Modifier.tvFocusRing(),
            onClick = {
                progress = 0
                result = null
                scope.launch {
                    val n = withContext(Dispatchers.IO) {
                        LanScan.scan(context, { h -> driver.probe(h, null, quickly = true)?.also(driver::remember) != null }) { p ->
                            scope.launch { progress = p }
                        }
                    }
                    progress = null
                    result = if (n < 0) resources.getString(R.string.lan_scan_no_wifi) else resources.getString(R.string.lan_scan_done, n)
                }
            },
        ) { Text(stringResource(R.string.lan_scan)) }
        progress?.let { p ->
            LinearProgressIndicator(progress = { p / 100f }, modifier = Modifier.weight(1f).padding(start = 8.dp))
        }
    }
    result?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/**
 * Hue köprüsüyle eşleşme: kullanıcı köprünün üstündeki yuvarlak düğmeye basar, uygulama 30 sn boyunca iki saniyede
 * bir eşleşmeyi dener. Anahtar alınınca [onPaired] çağrılır ve köprünün lambaları listeye girer.
 */
@Composable
private fun HuePairDialog(bridge: LanFound, onDismiss: () -> Unit, onPaired: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var waiting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val resources = LocalResources.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Router, null) },
        title = { Text(stringResource(R.string.lan_hue_pair_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${bridge.name ?: "Hue Bridge"} · ${bridge.host}", style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.lan_hue_pair_body), style = MaterialTheme.typography.bodySmall)
                if (waiting) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StatusColors.warning) }
            }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            TextButton(
                enabled = !waiting, modifier = Modifier.tvFocusRing(),
                onClick = {
                    waiting = true
                    error = null
                    scope.launch {
                        var key: String? = null
                        var reached = false
                        val until = System.currentTimeMillis() + 30_000
                        while (key == null && System.currentTimeMillis() < until) {
                            val (k, linkButton) = withContext(Dispatchers.IO) { HueLan.pair(bridge.host) }
                            key = k
                            reached = reached || k != null || linkButton
                            if (key == null) delay(2000)
                        }
                        waiting = false
                        val k = key
                        if (k == null) {
                            error = resources.getString(if (reached) R.string.lan_hue_pair_timeout else R.string.lan_ip_not_found, bridge.host)
                        } else {
                            onPaired(k)
                            withContext(Dispatchers.IO) { HueLan.probe(bridge.host, ShellyAuth.Credentials(k, ""), quickly = false)?.let(HueLan::remember) }
                        }
                    }
                },
            ) { Text(stringResource(if (waiting) R.string.lan_hue_pair_waiting else R.string.lan_hue_pair_start)) }
        },
    )
}

/**
 * Yoklamalı markaların şifre penceresi (kullanıcı adı + şifre). [check] şifreyi cihazda dener: hata metni ya da
 * başarıda null döner (başarıda pencereyi çağıran kapatır).
 */
@Composable
private fun LanPasswordDialog(
    label: String, onDismiss: () -> Unit, defaultUser: String = ShellyAuth.DEFAULT_USER,
    userLabel: Int = R.string.lan_shelly_user, body: Int = R.string.lan_pw_body_generic,
    showUser: Boolean = true, passwordLabel: Int = R.string.lan_shelly_pw,
    check: suspend (ShellyAuth.Credentials) -> String?,
) {
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(defaultUser) }
    var password by remember { mutableStateOf("") }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, null) },
        title = { Text(stringResource(R.string.lan_pw_title_generic)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(label, style = MaterialTheme.typography.titleSmall)
                Text(stringResource(body), style = MaterialTheme.typography.bodySmall)
                if (showUser) OutlinedTextField(
                    value = user, onValueChange = { user = it.take(128); error = null }, singleLine = true,
                    label = { Text(stringResource(userLabel)) }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password, onValueChange = { password = it.take(128); error = null }, singleLine = true,
                    label = { Text(stringResource(passwordLabel)) }, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
                )
                if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
                error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StatusColors.warning) }
            }
        },
        dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
        confirmButton = {
            TextButton(
                enabled = !checking && password.isNotEmpty() && (user.isNotBlank() || !showUser), modifier = Modifier.tvFocusRing(),
                onClick = {
                    checking = true
                    scope.launch {
                        error = check(ShellyAuth.Credentials(user.trim(), password))
                        checking = false
                    }
                },
            ) { Text(stringResource(if (checking) R.string.lan_ip_checking else R.string.lan_shelly_pw_ok)) }
        },
    )
}

/** Yerel ağdan eklenen cihazın detay kartı: eklendiği Wi-Fi ağı, şu anki adresi ve kaldırma. */
@Composable
fun LocalDeviceCard(device: DeviceSnapshot, onRemoved: () -> Unit) {
    if (device.cloud != Cloud.LAN) return
    val context = LocalContext.current
    val store = remember { Store.get(context) }
    val version by store.version.collectAsStateWithLifecycle()
    val local = remember(version) { store.localDevices.firstOrNull { it.id == device.id } } ?: return
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(device.id) { while (true) { delay(3000); tick++ } }
    val seenHost = remember(tick) { LocalLan.seenHost(local) }
    val ssidNow = remember(tick) { currentSsid(context) }
    var confirm by remember { mutableStateOf(false) }
    var editNet by remember { mutableStateOf(false) }

    SectionTitle(stringResource(R.string.lan_device_title))
    SectionCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HueIcon(Icons.Rounded.Wifi, Hue.TEAL, size = 32.dp)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    val added = if (local.addedAt > 0) DateUtils.formatDateTime(context, local.addedAt, DateUtils.FORMAT_SHOW_DATE) else ""
                    Text(
                        stringResource(R.string.lan_device_network, local.ssid ?: stringResource(R.string.lan_network_unnamed)),
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium,
                    )
                    Text(
                        listOfNotNull(brandName(local.brand), local.ip?.let { stringResource(R.string.lan_device_ip, it) }, added.ifEmpty { null })
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                if (seenHost != null) stringResource(R.string.route_seen, seenHost) else stringResource(R.string.route_not_seen),
                style = MaterialTheme.typography.bodyMedium,
                color = if (seenHost != null) MaterialTheme.colorScheme.onSurface else StatusColors.warning,
            )
            if (local.network == null && seenHost == null && local.ssid != null && ssidNow != null && ssidNow != local.ssid) {
                Text(stringResource(R.string.lan_device_other_network, ssidNow, local.ssid), style = MaterialTheme.typography.bodySmall, color = StatusColors.warning)
            }
            if (local.brand != LocalDevice.BRAND_HA) {
                NetworkPinSummary(com.macerce.switchguard.core.NetworkPin(local.network, local.ip.takeUnless { local.isSonoff }), ssidNow)
                TextButton(onClick = { editNet = true }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.net_pin_edit)) }
            }
            if (!store.monitoringEnabled) {
                Text(stringResource(R.string.lan_device_needs_monitoring), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { confirm = true }, modifier = Modifier.tvFocusRing()) { Text(stringResource(R.string.lan_device_remove)) }
        }
    }
    if (editNet) NetworkPinDialog(com.macerce.switchguard.core.NetworkPin(local.network, local.ip), showIp = !local.isSonoff, onDismiss = { editNet = false }) { p ->
        editNet = false
        store.localDevices = store.localDevices.map { if (it.id == local.id) it.copy(network = p.network, ip = p.ip) else it }
        if (store.monitoringEnabled) MonitorService.send(context, MonitorService.ACTION_NETWORK_PINS)
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.lan_device_remove)) },
            text = { Text(device.name) },
            confirmButton = {
                TextButton(modifier = Modifier.tvFocusRing(), onClick = {
                    confirm = false
                    store.localDevices = store.localDevices.filterNot { it.id == device.id }
                    if (device.id in store.shellyAuth) store.shellyAuth = store.shellyAuth - device.id
                    onRemoved()
                }) { Text(stringResource(R.string.lan_device_remove)) }
            },
            dismissButton = { TextButton(modifier = Modifier.tvFocusRing(), onClick = { confirm = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}
