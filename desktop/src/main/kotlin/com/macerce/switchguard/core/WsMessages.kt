package com.macerce.switchguard.core

import org.json.JSONObject

sealed class WsEvent {
    data class HandshakeOk(val heartbeatSec: Int) : WsEvent()
    data class HandshakeFailed(val error: Int) : WsEvent()
    object Pong : WsEvent()
    /** Cihaz durumu güncellemesi; sadece mesajda bulunan alanlar dolu. */
    data class Update(
        val deviceId: String,
        val online: Boolean?,
        val switches: Map<Int, Boolean>,
        /** Mesajdaki enerji değerleri; ölçek cihazın uiid'sine bağlı olduğundan [WsMessages.apply] içinde okunur. */
        val params: JSONObject? = null,
    ) : WsEvent()
    /** Cihazın sorguya yanıtı (`config` alanı; ör. SPM `kwhHistories_0N`). */
    data class Config(val deviceId: String, val config: JSONObject) : WsEvent()
    object Other : WsEvent()
}

/** eWeLink WebSocket mesajlarını ayrıştırır ve cihaz durumuna uygular. */
object WsMessages {

    fun parse(text: String): WsEvent? {
        if (text == "pong") return WsEvent.Pong
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return null

        val action = json.optString("action")
        if (action == "update" || action == "sysmsg") {
            val id = json.optString("deviceid")
            val params = json.optJSONObject("params") ?: return WsEvent.Other
            if (id.isEmpty()) return WsEvent.Other
            return WsEvent.Update(
                deviceId = id,
                online = if (params.has("online")) params.optBoolean("online") else null,
                switches = DeviceParser.parseSwitches(params),
                params = params,
            )
        }
        if (action.isEmpty() && json.optInt("error", -1) == 0 && json.optString("deviceid").isNotEmpty()) {
            json.optJSONObject("config")?.let { return WsEvent.Config(json.optString("deviceid"), it) }
        }
        // Handshake yanıtı: action yok, error + config var.
        if (action.isEmpty() && json.has("error") && !json.has("deviceid")) {
            val error = json.optInt("error", -1)
            if (error != 0) return WsEvent.HandshakeFailed(error)
            val hb = json.optJSONObject("config")?.optInt("hbInterval", DEFAULT_HB) ?: DEFAULT_HB
            return WsEvent.HandshakeOk(hb)
        }
        return WsEvent.Other
    }

    fun apply(snapshot: DeviceSnapshot, update: WsEvent.Update): DeviceSnapshot {
        val energy = update.params?.let { EnergyParser.parse(snapshot.uiid, it) }
        val sensors = Sensors.parse(snapshot.uiid, update.params)
        return snapshot.copy(
            online = update.online ?: snapshot.online,
            // Wi-Fi kapı sensörünün `switch` alanı kapı durumudur (sensors içinde), röle değil.
            switches = if (update.switches.isEmpty() || snapshot.uiid in Sensors.WIFI_DOOR_UIIDS) snapshot.switches
            else DeviceSnapshot.limitChannels(snapshot.uiid, (snapshot.switches + update.switches).toSortedMap()),
            power = energy?.power ?: snapshot.power,
            voltage = energy?.voltage ?: snapshot.voltage,
            current = energy?.current ?: snapshot.current,
            channelPower = if (energy == null || energy.channelPowers.isEmpty()) snapshot.channelPower
            else snapshot.channelPower + energy.channelPowers,
            // Sinyal anlık iletide sık ve küçük oynar: her oynama kaydı yeniden yazmasın, yalnızca belirgin değişim.
            rssi = Signal.rssiOf(update.params)?.takeIf { snapshot.rssi == null || kotlin.math.abs(it - snapshot.rssi) >= RSSI_STEP } ?: snapshot.rssi,
            sensors = if (sensors.isEmpty()) snapshot.sensors else snapshot.sensors + sensors,
            brightness = Dimmer.ewelinkLevel(update.params)?.second ?: snapshot.brightness,
            levelKey = Dimmer.ewelinkLevel(update.params)?.first ?: snapshot.levelKey,
        )
    }

    const val DEFAULT_HB = 145
    /** Anlık iletide sinyalin güncellenmesi için en az değişim (dBm). */
    const val RSSI_STEP = 5
}
