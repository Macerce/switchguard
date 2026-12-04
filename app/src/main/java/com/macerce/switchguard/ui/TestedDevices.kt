package com.macerce.switchguard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.macerce.switchguard.R
import com.macerce.switchguard.ui.theme.tileColor

/** Gerçek kurulumda her gün kullanılan ve çalıştığı doğrulanan cihaz modelleri. Model adları çevrilmez. */
private data class TestedModel(val model: String, val brand: String, val icon: ImageVector, val hue: Hue, val features: Int)

private val TESTED = listOf(
    TestedModel("SONOFF POWR316", "eWeLink", Icons.Rounded.Bolt, Hue.AMBER, R.string.tested_powr316),
    TestedModel("SONOFF MINIR4 (×2)", "eWeLink", Icons.Rounded.WaterDrop, Hue.TEAL, R.string.tested_minir4),
    TestedModel("SONOFF BASICR2", "eWeLink", Icons.Rounded.Lightbulb, Hue.INDIGO, R.string.tested_basicr2),
    TestedModel("Bilicra Join", "Tuya / Smart Life", Icons.Rounded.Power, Hue.GREEN, R.string.tested_bilicra),
    TestedModel("SONOFF SPM-Main + SPM-4Relay", "eWeLink", Icons.Rounded.Pool, Hue.BLUE, R.string.tested_spm),
)

@Composable
fun TestedDevicesDialog(close: () -> Unit) {
    Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                AppTopBar(stringResource(R.string.tested_title), navigationIcon = { BackButton(close) }, small = true)
                Column(
                    Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.tested_intro), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TESTED.forEach { m -> TestedTile(m) }
                    TestedShell(Icons.Rounded.Science, Hue.INDIGO, stringResource(R.string.tested_ongoing_title)) {
                        Text(stringResource(R.string.tested_ongoing_body), style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(onClick = close, modifier = Modifier.align(Alignment.End)) { Text(stringResource(R.string.action_close)) }
                }
            }
        }
    }
}

@Composable
private fun TestedTile(m: TestedModel) = TestedShell(m.icon, m.hue, m.model, m.brand) {
    Text(stringResource(m.features), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun TestedShell(icon: ImageVector, hue: Hue, title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(tileColor()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HueIcon(icon, hue, size = 32.dp)
            Column(Modifier.padding(start = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        content()
    }
}
