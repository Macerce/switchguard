package com.macerce.switchguard.desktop.ui.settings

import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.testTag
import com.macerce.switchguard.desktop.platform.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.desktop.AppGraph
import com.macerce.switchguard.desktop.Log
import com.macerce.switchguard.desktop.i18n.Strings
import com.macerce.switchguard.desktop.platform.Links
import com.macerce.switchguard.desktop.ui.InfoRow
import com.macerce.switchguard.desktop.ui.RowDivider
import com.macerce.switchguard.desktop.ui.SectionCard
import com.macerce.switchguard.desktop.ui.SectionTitle
import com.macerce.switchguard.desktop.ui.str
import java.awt.Desktop
import java.net.URI

/** Telefondaki `Actions.CONTACT_EMAIL` / `PRIVACY_URL`. */
internal const val CONTACT_EMAIL = "switchguardapp@gmail.com"
/** Gizlilik politikası sitede (telefon 2.73.2; Play kaydındaki adresle aynı). */
internal fun privacyUrl(language: String): String =
    "https://switchguardapp.com/" + if (language == "tr") "gizlilik/" else "privacy/"

/** Tanıtım sitesi: Türkçe kökte, diğer diller /en/ altında. */
internal fun websiteUrl(language: String): String =
    "https://switchguardapp.com/" + if (language == "tr") "" else "en/"

/**
 * Ayarlar → Yardım ve hakkında (telefondaki AboutPage): resimli rehberler, uygulama içi kurulum anlatımları
 * ([HelpSection]), iletişim, günlük klasörü, gizlilik politikası, sürüm ve marka uyarısı. Tarayıcı ya da e-posta
 * uygulaması açılamazsa adres panoya kopyalanır ve ilgili kartın altında söylenir.
 */
@Composable
fun AboutPage(graph: AppGraph, strings: Strings) {
    var note by remember { mutableStateOf<Pair<String, String>?>(null) } // bölüm → not
    var aiHelp by remember { mutableStateOf(false) }
    var reachGuide by remember { mutableStateOf(false) }
    var remoteAccess by remember { mutableStateOf(false) }
    var testedDevices by remember { mutableStateOf(false) }
    fun openLink(at: String, url: String) {
        note = if (Links.open(url)) null else at to strings["desktop_link_copied"]
    }
    val openIcon: @Composable () -> Unit = {
        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    SectionTitle(str("settings_help"))
    SectionCard {
        InfoRow(
            Icons.AutoMirrored.Rounded.MenuBook, str("guide_ewelink"), str("guide_desc"),
            Modifier.clickable { openLink("help", Links.guide("ewelink", strings.language)) }, openIcon,
        )
        RowDivider()
        InfoRow(
            Icons.AutoMirrored.Rounded.MenuBook, str("guide_tuya"), str("guide_desc"),
            Modifier.clickable { openLink("help", Links.guide("tuya", strings.language)) }, openIcon,
        )
        RowDivider()
        // Telefon 2.66: hangi cihaz evde / dışarıda / internet kesilince çalışır.
        InfoRow(Icons.Rounded.Home, str("reach_guide"), str("reach_guide_desc"), Modifier.clickable { reachGuide = true }.testTag("reach-guide"))
        RowDivider()
        // Telefon 2.83: yerel cihazlara dışarıdan erişim (Tailscale + sabit IP), adım adım.
        InfoRow(Icons.Rounded.SyncAlt, str("remote_access"), str("remote_access_desc"), Modifier.clickable { remoteAccess = true }.testTag("remote-access"))
        RowDivider()
        // Telefon 2.68: gerçek kurulumda çalıştığı doğrulanan modeller.
        InfoRow(Icons.Rounded.CheckCircle, str("tested_title"), str("tested_desc"), Modifier.clickable { testedDevices = true }.testTag("tested-devices"))
        RowDivider()
        // Telefon 2.32: ChatGPT/Gemini/Claude için hazır istemler.
        InfoRow(Icons.Rounded.AutoAwesome, str("ai_help"), str("ai_help_desc"), Modifier.clickable { aiHelp = true }.testTag("ai-help"))
        RowDivider()
        val site = websiteUrl(strings.language)
        InfoRow(
            Icons.Rounded.Public, str("desktop_website"), site.substringAfter("://").trimEnd('/'),
            Modifier.clickable { openLink("help", site) }.testTag("website"), openIcon,
        )
    }
    if (aiHelp) AiHelpDialog(strings) { aiHelp = false }
    if (reachGuide) com.macerce.switchguard.ui.ReachGuideDialog { reachGuide = false }
    if (remoteAccess) com.macerce.switchguard.ui.RemoteAccessDialog { remoteAccess = false }
    if (testedDevices) com.macerce.switchguard.ui.TestedDevicesDialog { testedDevices = false }
    note?.takeIf { it.first == "help" }?.let { PageIntro(it.second, Modifier.padding(top = 8.dp)) }

    SectionTitle(str("desktop_settings_setup"))
    HelpSection(graph, strings)

    SectionTitle(str("settings_contact"))
    SectionCard {
        InfoRow(
            Icons.Rounded.Email, str("contact"), CONTACT_EMAIL,
            Modifier.clickable {
                note = if (openMail(CONTACT_EMAIL)) {
                    null
                } else {
                    runCatching { Links.copyToClipboard(CONTACT_EMAIL) }
                    "contact" to strings["desktop_contact_copied"]
                }
            },
        )
        RowDivider()
        InfoRow(
            Icons.Rounded.FolderOpen, str("desktop_open_logs"), str("desktop_open_logs_desc"),
            Modifier.clickable { Links.openFolder(graph.dataDir.resolve("logs")) },
        )
        RowDivider()
        InfoRow(Icons.Rounded.PrivacyTip, str("privacy_policy"), null, Modifier.clickable { openLink("contact", privacyUrl(strings.language)) }, openIcon)
    }
    note?.takeIf { it.first == "contact" }?.let { PageIntro(it.second, Modifier.padding(top = 8.dp)) }

    SectionTitle(str("section_about"))
    SectionCard {
        InfoRow(Icons.Rounded.Info, str("version_x", appVersion()), str("disclaimer"))
        RowDivider()
        UpdateCheckRow(graph, strings)
    }
}

/**
 * Elle güncelleme denetimi (otomatik denetim açılıştan 30 sn sonra ve 12 saatte bir zaten yapılır). Yeni sürüm varsa
 * pencerenin üstündeki güncelleme şeridi görünür; "Güncelle" oradan.
 */
@Composable
private fun UpdateCheckRow(graph: AppGraph, strings: Strings) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Updater.Result?>(null) }
    val available by graph.updater.available.collectAsState()
    val subtitle = when {
        checking -> strings["desktop_update_checking"]
        available != null -> strings.format("desktop_update_found", available!!.version)
        result == Updater.Result.UP_TO_DATE -> strings["desktop_update_latest"]
        result == Updater.Result.FAILED -> strings["desktop_update_check_failed"]
        result == Updater.Result.DEV -> strings["desktop_update_dev"]
        else -> strings["desktop_update_auto"]
    }
    InfoRow(
        Icons.Rounded.SystemUpdateAlt, str("desktop_update_check"), subtitle,
        Modifier.clickable(enabled = !checking) {
            checking = true
            scope.launch {
                result = withContext(Dispatchers.IO) { graph.updater.check() }
                checking = false
            }
        }.testTag("check-update"),
    ) {
        if (checking) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
    }
}

/**
 * Uygulama içi kurulum anlatımları: Windows'a kurulum, Tuya ve eWeLink (açılır kartlar; adımlar internet olmadan
 * okunur, düğmeler resimli rehbere, videoya ve geliştirici sitelerine gider). `spec-2-ayarlar.md` §7a.
 */
@Composable
fun HelpSection(graph: AppGraph, strings: Strings) {
    SetupSteps(strings["desktop_help_windows"], Setup.windowsSteps(strings), emptyList())
    SetupSteps(strings["desktop_help_tuya"], Setup.tuyaSteps(strings), Setup.tuyaActions(strings))
    SetupSteps(strings["desktop_help_ewelink"], Setup.ewelinkSteps(strings), Setup.ewelinkActions(strings, graph.store))
}

/** Varsayılan e-posta uygulamasında yeni ileti; açılamazsa false. */
private fun openMail(address: String): Boolean = try {
    val desktop = Desktop.getDesktop()
    if (!desktop.isSupported(Desktop.Action.MAIL)) throw UnsupportedOperationException("mail not supported")
    desktop.mail(URI("mailto:$address?subject=SwitchGuard"))
    true
} catch (e: Exception) {
    Log.w("Settings", "could not open a mail app: $e")
    false
}
