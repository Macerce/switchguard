package com.macerce.switchguard.ui

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.macerce.switchguard.R
import com.macerce.switchguard.core.DeviceSnapshot
import kotlinx.coroutines.launch

/**
 * Cihaz detayındaki dimmer panosu ([BrightnessPanel]): dokunmak aç/kapa ([toggle]), kaydırmak parlaklık. Bırakınca
 * cihaza tek komut gider (kapalıysa açılır); olmazsa pano eski seviyeye döner.
 */
@Composable
internal fun DimmerPanel(device: DeviceSnapshot, on: Boolean, toggle: () -> Unit) {
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val scope = rememberCoroutineScope()
    val known = device.brightness ?: 100
    var level by remember(device.id, known) { mutableIntStateOf(known) }
    BrightnessPanel(
        level = level, on = on, enabled = device.online, label = stringResource(R.string.dimmer_brightness),
        onToggle = toggle,
        trackColor = if (on && device.online) androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.22f) else null,
        onLevel = { pct ->
            val before = level
            level = pct
            scope.launch {
                Actions.setLevel(context, device, pct).onFailure {
                    level = before
                    Toast.makeText(context, resources.getString(R.string.dimmer_failed, it.message ?: ""), Toast.LENGTH_SHORT).show()
                }
            }
        },
    )
}
