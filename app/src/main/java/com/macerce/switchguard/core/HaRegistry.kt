package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Home Assistant kayıtları (WebSocket): `config/device_registry/list`, `config/entity_registry/list`,
 * `config/area_registry/list` ve `GET /api/states`. Cihaz listesi alanlara göre gruplanır; varlığın alanı kendi
 * alanı, yoksa cihazının alanıdır. Ayrıştırma saf (birim testli, gerçek sunucu yanıtlarıyla).
 */
object HaRegistry {
    data class Area(val id: String, val name: String)

    data class Device(
        val id: String,
        val name: String,
        val manufacturer: String?,
        val model: String?,
        val areaId: String?,
        val swVersion: String?,
        val disabled: Boolean,
        /** "service" = hizmet (ör. Güneş); fiziksel cihaz değil. */
        val entryType: String?,
        val viaDeviceId: String?,
        val configEntryId: String?,
    )

    data class Entity(
        val entityId: String,
        val deviceId: String?,
        /** Kullanıcının verdiği ad, yoksa entegrasyonun adı (null: cihaz adı kullanılır). */
        val name: String?,
        val areaId: String?,
        val disabled: Boolean,
        val hidden: Boolean,
        /** "config" / "diagnostic" (yardımcı varlıklar) ya da null. */
        val category: String?,
        val platform: String,
    ) {
        val domain: String get() = entityId.substringBefore('.')
    }

    /** Varlığın anlık durumu (`/api/states`). [attributes] düz JSON değerleri (sayı, metin, liste, nesne). */
    data class State(val entityId: String, val state: String, val attributes: JSONObject, val lastChanged: String) {
        val friendlyName: String? get() = attributes.optString("friendly_name").ifBlank { null }
        val unit: String? get() = attributes.optString("unit_of_measurement").ifBlank { null }
        val available: Boolean get() = state != "unavailable" && state != "unknown"
        val supportedFeatures: Int get() = attributes.optInt("supported_features", 0)
    }

    private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).ifEmpty { null }

    private fun objects(json: String): List<JSONObject> {
        val a = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    fun parseAreas(json: String): List<Area> = objects(json).mapNotNull { o ->
        val id = o.str("area_id") ?: return@mapNotNull null
        Area(id, o.str("name") ?: id)
    }.sortedBy { it.name.lowercase() }

    fun parseDevices(json: String): List<Device> = objects(json).mapNotNull { o ->
        val id = o.str("id") ?: return@mapNotNull null
        Device(
            id, o.str("name_by_user") ?: o.str("name") ?: o.str("model") ?: id, o.str("manufacturer"), o.str("model"),
            o.str("area_id"), o.str("sw_version"), o.str("disabled_by") != null, o.str("entry_type"), o.str("via_device_id"),
            o.str("primary_config_entry") ?: o.str("config_entry_id"),
        )
    }

    fun parseEntities(json: String): List<Entity> = objects(json).mapNotNull { o ->
        val id = o.str("entity_id")?.takeIf { it.contains('.') } ?: return@mapNotNull null
        Entity(
            id, o.str("device_id"), o.str("name") ?: o.str("original_name"), o.str("area_id"),
            o.str("disabled_by") != null, o.str("hidden_by") != null, o.str("entity_category"), o.str("platform").orEmpty(),
        )
    }

    private fun state(o: JSONObject): State? {
        val id = o.str("entity_id")?.takeIf { it.contains('.') } ?: return null
        return State(id, o.optString("state"), o.optJSONObject("attributes") ?: JSONObject(), o.optString("last_changed"))
    }

    fun parseStates(json: String): Map<String, State> = objects(json).mapNotNull(::state).associateBy { it.entityId }

    fun parseState(json: String): State? = runCatching { state(JSONObject(json)) }.getOrNull()

    /** Bir cihazın ekran satırı: varlıkları (gizli/devre dışı olmayan; yardımcılar sona). */
    data class DeviceRow(val device: Device, val entities: List<Entity>, val areaName: String?)

    /** Alana göre gruplanmış cihazlar (alan adına göre; alansızlar en sonda, anahtar null). */
    data class Snapshot(
        val areas: List<Area>,
        val devices: List<Device>,
        val entities: List<Entity>,
        val states: Map<String, State>,
    ) {
        private val areaNames = areas.associate { it.id to it.name }

        /** Varlığın alanı: kendisininki, yoksa cihazının. */
        fun areaOf(e: Entity): String? = e.areaId ?: devices.firstOrNull { it.id == e.deviceId }?.areaId

        /** Ekranda gösterilecek ad: durumdaki friendly_name, yoksa kayıt adı (cihaz adıyla), yoksa kimlik. */
        fun nameOf(e: Entity): String {
            states[e.entityId]?.friendlyName?.let { return it }
            val device = devices.firstOrNull { it.id == e.deviceId }
            return when {
                e.name != null && device != null -> "${device.name} ${e.name}"
                e.name != null -> e.name
                device != null -> device.name
                else -> e.entityId
            }
        }

        /** Cihaz başlığı altındaki kısa ad: cihaz adı baştaysa atılır ("Güneş Sonraki şafak" → "Sonraki şafak"). */
        fun shortNameOf(e: Entity): String {
            val full = nameOf(e)
            val device = devices.firstOrNull { it.id == e.deviceId } ?: return full
            val rest = full.removePrefix(device.name).trim()
            return if (rest.isNotEmpty() && full.startsWith(device.name)) rest else full
        }

        fun visibleEntities(deviceId: String?): List<Entity> = entities
            .filter { it.deviceId == deviceId && !it.disabled && !it.hidden }
            .sortedWith(compareBy<Entity> { it.category != null }.thenBy { it.entityId })

        /** Alan adı → cihazlar; [query] cihaz/varlık adında ya da kimliğinde aranır. */
        fun byArea(query: String = ""): List<Pair<String?, List<DeviceRow>>> {
            val q = query.trim().lowercase()
            val rows = devices.filter { !it.disabled }.mapNotNull { d ->
                val list = visibleEntities(d.id)
                if (list.isEmpty()) return@mapNotNull null
                if (q.isNotEmpty() && !d.name.lowercase().contains(q) && list.none { nameOf(it).lowercase().contains(q) || it.entityId.contains(q) }) return@mapNotNull null
                DeviceRow(d, list, d.areaId?.let(areaNames::get))
            }
            return rows.groupBy { it.areaName }.toList()
                .sortedWith(compareBy<Pair<String?, List<DeviceRow>>> { it.first == null }.thenBy { it.first?.lowercase() })
                .map { (area, list) -> area to list.sortedBy { it.device.name.lowercase() } }
        }

        /** Cihaza bağlı olmayan (görünür) varlıklar: yardımcılar, kişiler, otomasyonlar ... */
        fun loose(query: String = ""): List<Entity> {
            val q = query.trim().lowercase()
            return visibleEntities(null).filter { q.isEmpty() || nameOf(it).lowercase().contains(q) || it.entityId.contains(q) }
        }
    }

    /** Işık parlaklık ayarı destekliyor mu (`supported_color_modes` yalnız "onoff" değil). */
    fun dimmable(attributes: JSONObject): Boolean {
        val modes = attributes.optJSONArray("supported_color_modes") ?: return attributes.has("brightness")
        return (0 until modes.length()).any { modes.optString(it) !in setOf("onoff", "") }
    }

    /** Parlaklık % (HA 0–255); kapalı ya da bilinmiyorsa null. */
    fun brightnessPct(attributes: JSONObject): Int? {
        if (!attributes.has("brightness") || attributes.isNull("brightness")) return null
        val b = attributes.optDouble("brightness", Double.NaN).takeIf { !it.isNaN() } ?: return null
        return Math.round(b * 100 / 255).toInt().coerceIn(1, 100)
    }

    /** `/api/history/period` yanıtı (minimal_response): varlık başına (zaman, durum) listesi. */
    data class Point(val time: String, val state: String)

    fun parseHistory(json: String): Map<String, List<Point>> {
        val outer = runCatching { JSONArray(json) }.getOrNull() ?: return emptyMap()
        val map = linkedMapOf<String, List<Point>>()
        for (i in 0 until outer.length()) {
            val list = outer.optJSONArray(i) ?: continue
            if (list.length() == 0) continue
            // minimal_response: yalnız ilk kayıtta entity_id vardır.
            val id = list.optJSONObject(0)?.str("entity_id") ?: continue
            map[id] = (0 until list.length()).mapNotNull { j ->
                val o = list.optJSONObject(j) ?: return@mapNotNull null
                val t = o.str("last_changed") ?: o.str("last_updated") ?: return@mapNotNull null
                Point(t, o.optString("state"))
            }
        }
        return map
    }
}
