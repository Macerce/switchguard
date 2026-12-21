package com.macerce.switchguard.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.macerce.switchguard.R

/** Konum izninin istendiği üç yer; her birinin açıklaması ayrı. */
enum class LocationUse(
    @StringRes val headline: Int,
    @StringRes val what: Int,
    @StringRes val why: Int,
    @StringRes val whenRead: Int,
    @StringRes val shared: Int,
) {
    WEATHER(R.string.loc_consent_weather, R.string.loc_weather_what, R.string.loc_weather_why, R.string.loc_weather_when, R.string.loc_weather_shared),
    ZONE(R.string.loc_consent_zone, R.string.loc_zone_what, R.string.loc_zone_why, R.string.loc_zone_when, R.string.loc_zone_shared),
    MAP(R.string.loc_consent_map, R.string.loc_map_what, R.string.loc_map_why, R.string.loc_map_when, R.string.loc_map_shared),
}

/**
 * Konum izni istenmeden hemen önce gösterilen belirgin açıklama (Google Play "Prominent Disclosure and Consent").
 * Sistem izin penceresi yalnızca "Kabul ediyorum"a dokunulunca açılır; pencereyi kapatmak ya da
 * "Hayır, teşekkürler" demek izin istemez. Her konum izni isteği buradan geçmelidir.
 *
 * Play retleri: 10 Kas 2026 (açıklama yok), 16 Ara 2026 (hava penceresinde arka plan kullanımı görünmüyordu),
 * Ara 2026 (toplanan verinin NE İÇİN işlendiği açık değil). Bu yüzden her pencere, istenen izin için
 * "Toplanan veri / Ne için kullanılır / Ne zaman / Kiminle paylaşılır" satırlarını ayrı ayrı yazar ve
 * altında konumun diğer bütün kullanımlarını (arka plan dahil) listeler.
 */
@Composable
fun LocationConsentDialog(use: LocationUse, onAgree: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.LocationOn, null) },
        title = { Text(stringResource(R.string.loc_consent_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        stringResource(use.headline),
                        Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                ConsentRow(R.string.loc_label_what, use.what)
                ConsentRow(R.string.loc_label_why, use.why)
                ConsentRow(R.string.loc_label_when, use.whenRead)
                ConsentRow(R.string.loc_label_shared, use.shared)
                HorizontalDivider()
                Text(stringResource(R.string.loc_consent_all_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.loc_consent_all), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.loc_consent_choice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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

@Composable
private fun ConsentRow(@StringRes label: Int, @StringRes body: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
    }
}
