package com.macerce.switchguard.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.Site

/**
 * Mekânın 3B görünümü. Telefonda Filament/SceneView ile gerçek 3B çizilir; bu kütüphane Windows'ta yok, masaüstünde
 * aynı imzayla [PlanView]'in izometrik 3B çizimi kullanılır (duvar yüksekliği, ışığı yanan oda, alana yakınlaşma,
 * cihaz simgeleri). Fare tekerleği yakınlaştırır, sürükleme kaydırır; çağıranlar (SiteUi, StandbySite) değişmez.
 */
@Composable
fun Plan3D(
    site: Site,
    names: Map<String, String>,
    devices: Map<String, DeviceSnapshot>,
    live: Map<String, RoomLive>,
    modifier: Modifier = Modifier,
    rotation: Int = 0,
    focusRoom: String? = null,
    extraLooks: Map<String, PinLook> = emptyMap(),
    onRoom: (String?) -> Unit = {},
    onPin: (String) -> Unit = {},
    onPinLong: (String) -> Unit = {},
    onFocusRect: ((Rect) -> Unit)? = null,
) = PlanView(
    site, names, devices, live, PlanMode.ISO, rotation, modifier,
    onRoom = onRoom, onPin = onPin, onPinLong = onPinLong,
    extraLooks = extraLooks, focusRoom = focusRoom, onFocusRect = onFocusRect,
)
