package com.macerce.switchguard.desktop.ui.devices

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveModerator
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WifiOff
import com.macerce.switchguard.desktop.ui.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.macerce.switchguard.desktop.ui.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.data.ConnState
import com.macerce.switchguard.desktop.ui.Brand
import com.macerce.switchguard.desktop.ui.IconBadge
import com.macerce.switchguard.desktop.ui.LocalDarkTheme
import com.macerce.switchguard.desktop.ui.LocalStrings
import com.macerce.switchguard.desktop.ui.SectionCard
import com.macerce.switchguard.desktop.ui.StatusColors
import com.macerce.switchguard.desktop.ui.connTitle
import com.macerce.switchguard.desktop.ui.plural
import com.macerce.switchguard.desktop.ui.str
import com.macerce.switchguard.desktop.ui.tileColor
import kotlinx.coroutines.delay

// Cihazlar ekranının masaüstüne özgü kartları: hesap yokken Ayarlar'a ve demoya yönlendiren kart, oturum ve kör kalma
// uyarıları (telefonda bildirim olarak gelir). Alarm, durum plakası ve boş liste: ui/DeviceListParts.kt (telefondan).

/**
 * Hiç hesap yok (telefondaki LoginPromptCard'ın masaüstü hali): giriş Ayarlar › Hesaplar'da yapılır; hesapsız
 * denemek için demo cihazları açılabilir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoAccountCard(onAccounts: () -> Unit, onDemo: () -> Unit) {
    SectionCard(horizontalPadding = 0.dp) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.Key, MaterialTheme.colorScheme.onPrimaryContainer, MaterialTheme.colorScheme.primaryContainer)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(str("desktop_no_account_title"), style = MaterialTheme.typography.titleMedium)
                    Text(str("desktop_no_account_body"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAccounts, modifier = Modifier.testTag("add-account")) { Text(str("desktop_add_account")) }
                OutlinedButton(onClick = onDemo, modifier = Modifier.testTag("try-demo")) { Text(str("onb_platform_demo")) }
            }
        }
    }
}

/** Uyarı kartı (oturum düştü, izleme kör kaldı): kırmızımsı zemin, simge, başlık, metin ve isteğe bağlı düğme. */
@Composable
fun WarningCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    action: String? = null,
    onAction: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    com.macerce.switchguard.desktop.ui.GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        accent = MaterialTheme.colorScheme.error,
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                IconBadge(icon, MaterialTheme.colorScheme.onErrorContainer, MaterialTheme.colorScheme.errorContainer)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (action != null) {
                Spacer(Modifier.height(12.dp))
                Button(onClick = onAction, modifier = Modifier.padding(start = 60.dp)) { Text(action) }
            }
        }
    }
}

/** Oturum düştü (eWeLink'e başka yerde giriş yapıldı ya da süre doldu): Ayarlar'dan yeniden giriş. */
@Composable
fun SessionLostCard(text: String, onRelogin: () -> Unit) = WarningCard(
    Icons.Rounded.Key, str("session_lost_title"), text, str("action_relogin"), onRelogin, Modifier.testTag("session-card"),
)

/** İzleme uzun süredir cihazları göremiyor (bkz. `Store.blindAlertMin`); düzelince kendiliğinden kalkar. */
@Composable
fun BlindCard(text: String) = WarningCard(Icons.Rounded.WifiOff, str("notif_blind_title"), text, modifier = Modifier.testTag("blind-card"))
