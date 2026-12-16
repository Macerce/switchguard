package com.macerce.switchguard.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R

/**
 * Konum izni istenmeden hemen önce gösterilen belirgin açıklama (Google Play "Prominent Disclosure and Consent").
 * Sistem izin penceresi yalnızca "Kabul ediyorum"a dokunulunca açılır; pencereyi kapatmak ya da
 * "Hayır, teşekkürler" demek izin istemez. Her konum izni isteği buradan geçmelidir.
 */
@Composable
fun LocationConsentDialog(text: String, onAgree: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.LocationOn, null) },
        title = { Text(stringResource(R.string.loc_consent_title)) },
        text = {
            // Hangi yoldan açılırsa açılsın konumun TÜM kullanımları (arka plan dahil) görünür: Play incelemesi
            // hava durumu penceresinde arka plan bölge kullanımını göremeyince "belirgin açıklama yetersiz" dedi (16 Ara 2026).
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text)
                Text(stringResource(R.string.loc_consent_all_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.loc_consent_all), style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            Button(modifier = Modifier.tvFocusRing(), onClick = { onDismiss(); onAgree() }) {
                Text(stringResource(R.string.loc_consent_agree))
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.tvFocusRing(), onClick = onDismiss) {
                Text(stringResource(R.string.loc_consent_deny))
            }
        },
    )
}
