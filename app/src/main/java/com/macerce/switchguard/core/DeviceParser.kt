package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject

object DeviceParser {

    /** `GET /v2/device/thing` yanıtını cihaz listesine çevirir; grupları (deviceid'siz) atlar. */
    fun parseThingList(body: String): List<DeviceSnapshot> {
        val list = JSONObject(body).getJSONObject("data").optJSONArray("thingList") ?: return emptyList()
        val result = mutableListOf<DeviceSnapshot>()
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i)?.optJSONObject("itemData") ?: continue
            val id = item.optString("deviceid")
            if (id.isEmpty()) continue
            val params = item.optJSONObject("params")
            val uiid = item.optJSONObject("extra")?.optInt("uiid", 0) ?: 0
            val energy = params?.let { EnergyParser.parse(uiid, it) }
            val level = Dimmer.ewelinkLevel(params)
            result += DeviceSnapshot(
                id = id,
                name = item.optString("name", id),
                online = item.optBoolean("online", false),
                // Wi-Fi kapı sensörü kapı durumunu `switch` alanında gönderir: röle sayılmaz.
                switches = if (uiid in Sensors.WIFI_DOOR_UIIDS || uiid in DeviceSnapshot.HUB_UIIDS) emptyMap() else DeviceSnapshot.limitChannels(uiid, parseSwitches(params)),
                uiid = uiid,
                power = energy?.power,
                voltage = energy?.voltage,
                current = energy?.current,
                channelPower = energy?.channelPowers.orEmpty(),
                rssi = Signal.rssiOf(params),
                sensors = Sensors.parse(uiid, params),
                brightness = level?.second,
                levelKey = level?.first,
                parentId = params?.optString("parentid")?.takeIf { it.isNotEmpty() },
                channelNames = channelNames(item.optJSONObject("tags")),
            )
        }
        return result
    }

    /**
     * Cihaz listesinden kullanıcının apikey'i: kendi cihazının (paylaşılmamış) sahibi kullanıcının kendisidir.
     * Bazı App ID'ler `/v2/user/profile`'a erişemediği (407) için WebSocket'in apikey kaynağı budur.
     */
    fun ownApiKey(body: String): String? {
        val list = JSONObject(body).optJSONObject("data")?.optJSONArray("thingList") ?: return null
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i)?.optJSONObject("itemData") ?: continue
            if (item.has("sharedBy")) continue
            item.optString("apikey").takeIf { it.isNotEmpty() }?.let { return it }
        }
        return null
    }

    /**
     * Kullanıcının kendi apikey'i `GET /v2/family` yanıtından. Profil yolu bazı App ID'lere kapalı (407) ve hesapta
     * yalnız paylaşılan cihazlar varsa (ör. ikinci cihaz için açılmış hesap) cihaz listesinden de çıkmaz; evler ise
     * hesaba bağlıdır. Kendi evi (familyType 1) tercih edilir, yoksa ilki.
     */
    fun familyApiKey(body: String): String? {
        val list = JSONObject(body).optJSONObject("data")?.optJSONArray("familyList") ?: return null
        val families = (0 until list.length()).mapNotNull { list.optJSONObject(it) }
        val own = families.firstOrNull { it.optInt("familyType") == 1 } ?: families.firstOrNull()
        return own?.optString("apikey")?.takeIf { it.isNotEmpty() }
    }

    /** Cihaz kimliği → devicekey (yerel ağ şifrelemesi için, bkz. [LanProtocol]). */
    fun deviceKeys(body: String): Map<String, String> {
        val list = JSONObject(body).optJSONObject("data")?.optJSONArray("thingList") ?: return emptyMap()
        val map = HashMap<String, String>()
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i)?.optJSONObject("itemData") ?: continue
            val id = item.optString("deviceid")
            val key = item.optString("devicekey")
            if (id.isNotEmpty() && key.isNotEmpty()) map[id] = key
        }
        return map
    }

    /**
     * Cihaz kimliği → cihazın apikey'i (sahibinin). WebSocket `update` komutu bu anahtarla gider; ev (family) apikey'i
     * cihazınkinden farklı olabilir ve onunla gönderilen komutu sunucu sessizce yok sayar (12 Ara 2026, POWR316).
     */
    fun deviceApiKeys(body: String): Map<String, String> {
        val list = JSONObject(body).optJSONObject("data")?.optJSONArray("thingList") ?: return emptyMap()
        val map = HashMap<String, String>()
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i)?.optJSONObject("itemData") ?: continue
            val id = item.optString("deviceid")
            val key = item.optString("apikey")
            if (id.isNotEmpty() && key.isNotEmpty()) map[id] = key
        }
        return map
    }

    /** Tek cihaz sorgusunun (`POST /v2/device/thing`) ham params nesnesi. */
    fun parseSingleParams(body: String): JSONObject? =
        JSONObject(body).optJSONObject("data")?.optJSONArray("thingList")
            ?.optJSONObject(0)?.optJSONObject("itemData")?.optJSONObject("params")

    fun parseSwitches(params: JSONObject?): Map<Int, Boolean> {
        if (params == null) return emptyMap()
        val multi = params.optJSONArray("switches")
        if (multi != null && multi.length() > 0) {
            val map = sortedMapOf<Int, Boolean>()
            for (i in 0 until multi.length()) {
                // Bozuk kayıt (null / metin) tüm cihazı düşürmesin: atlanır.
                val s = multi.optJSONObject(i) ?: continue
                map[s.optInt("outlet", i)] = s.optString("switch") == "on"
            }
            if (map.isNotEmpty()) return map
        }
        val single = params.optString("switch", "")
        return if (single.isEmpty()) emptyMap() else mapOf(0 to (single == "on"))
    }

    fun snapshotsToJson(devices: List<DeviceSnapshot>): String {
        val arr = JSONArray()
        for (d in devices) {
            val sw = JSONObject()
            d.switches.forEach { (k, v) -> sw.put(k.toString(), v) }
            val o = JSONObject().put("id", d.id).put("name", d.name).put("online", d.online).put("switches", sw)
                .put("uiid", d.uiid)
            d.power?.let { o.put("power", it) }
            d.voltage?.let { o.put("voltage", it) }
            d.current?.let { o.put("current", it) }
            if (d.channelPower.isNotEmpty()) {
                o.put("channelPower", JSONObject().apply { d.channelPower.forEach { (k, v) -> put(k.toString(), v) } })
            }
            d.rssi?.let { o.put("rssi", it) }
            if (d.sensors.isNotEmpty()) {
                o.put("sensors", JSONObject().apply { d.sensors.forEach { (k, v) -> put(k.name, v) } })
            }
            if (d.cloud != Cloud.EWELINK) o.put("cloud", d.cloud.name)
            d.brightness?.let { o.put("brightness", it) }
            d.levelKey?.let { o.put("levelKey", it) }
            d.parentId?.let { o.put("parentId", it) }
            if (d.channelNames.isNotEmpty()) {
                o.put("channelNames", JSONObject().apply { d.channelNames.forEach { (k, v) -> put(k.toString(), v) } })
            }
            if (d.switchCodes.isNotEmpty()) {
                o.put("switchCodes", JSONObject().apply { d.switchCodes.forEach { (k, v) -> put(k.toString(), v) } })
            }
            d.category?.let { o.put("category", it) }
            d.lock?.let { o.put("lock", it.toJson()) }
            arr.put(o)
        }
        return arr.toString()
    }

    fun snapshotsFromJson(json: String): List<DeviceSnapshot> {
        val arr = JSONArray(json)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val sw = o.getJSONObject("switches")
            DeviceSnapshot(
                id = o.getString("id"),
                name = o.getString("name"),
                online = o.getBoolean("online"),
                switches = DeviceSnapshot.limitChannels(
                    o.optInt("uiid", 0), sw.keys().asSequence().associate { it.toInt() to sw.getBoolean(it) }.toSortedMap(),
                ),
                uiid = o.optInt("uiid", 0),
                power = o.optDoubleOrNull("power"),
                voltage = o.optDoubleOrNull("voltage"),
                current = o.optDoubleOrNull("current"),
                channelPower = o.optJSONObject("channelPower")?.let { cp ->
                    cp.keys().asSequence().associate { it.toInt() to cp.getDouble(it) }
                }.orEmpty(),
                cloud = runCatching { Cloud.valueOf(o.optString("cloud", "EWELINK")) }.getOrDefault(Cloud.EWELINK),
                switchCodes = o.optJSONObject("switchCodes")?.let { sc ->
                    sc.keys().asSequence().associate { it.toInt() to sc.getString(it) }
                }.orEmpty(),
                rssi = if (o.has("rssi")) o.optInt("rssi") else null,
                sensors = o.optJSONObject("sensors")?.let { s ->
                    s.keys().asSequence().mapNotNull { k ->
                        runCatching { SensorKind.valueOf(k) }.getOrNull()?.let { it to s.getDouble(k) }
                    }.toMap()
                }.orEmpty(),
                brightness = if (o.has("brightness")) o.optInt("brightness") else null,
                levelKey = o.optString("levelKey").ifEmpty { null },
                parentId = o.optString("parentId").ifEmpty { null },
                channelNames = channelNames(JSONObject().put(CHANNEL_NAME_TAG, o.optJSONObject("channelNames") ?: JSONObject())),
                category = o.optString("category").ifEmpty { null },
                lock = TuyaLockState.fromJson(o.optJSONObject("lock")),
            )
        }
    }

    /** eWeLink kanal adları: `tags.ck_channel_name` = {"0": "Havuz motoru 1", ...} (eWeLink uygulamasıyla ortak). */
    fun channelNames(tags: JSONObject?): Map<Int, String> {
        val o = tags?.optJSONObject(CHANNEL_NAME_TAG) ?: return emptyMap()
        return o.keys().asSequence().mapNotNull { k ->
            val n = k.toIntOrNull() ?: return@mapNotNull null
            o.optString(k).trim().takeIf { it.isNotEmpty() }?.let { n to it }
        }.toMap().toSortedMap()
    }

    const val CHANNEL_NAME_TAG = "ck_channel_name"

    private fun JSONObject.optDoubleOrNull(key: String): Double? = if (has(key)) optDouble(key) else null
}
