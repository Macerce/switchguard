package com.macerce.switchguard.core

import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Dimmer (parlaklık ayarlı) cihazlar. Parlaklık her yerde yüzde (1–100) tutulur ([DeviceSnapshot.brightness]);
 * cihaza giderken markanın aralığına çevrilir.
 *  - eWeLink: üst düzey `brightness` (D1 uiid 44 ve benzerleri, 0–100) ya da `bright` (KING-M4 uiid 36, 10–100).
 *    Komut: `{"brightness": n, "switch": "on"}` (D1'de ayrıca `"mode": 0`).
 *  - Tuya: `bright_value_v2` / `bright_value` / `bright_value_1` DP kodu; aralık ürün tanımından (`min`/`max`,
 *    [rangeKey]); tanım yoksa v2/_1 için 10–1000, eski `bright_value` için 25–255 (Tuya standart komut seti).
 *  - Yerel ağ / Home Assistant: [LocalReading.level] (HA `brightness` 0–255 → %), komut [LightLevel].
 */
object Dimmer {
    /** Tuya parlaklık kodları, tercih sırasıyla. */
    val TUYA_CODES = listOf("bright_value_v2", "bright_value", "bright_value_1")

    /** Ölçek eşlemesinde aralık için yapay anahtar ("bright_value_v2#min" / "#max"). */
    fun rangeKey(code: String, end: String) = "$code#$end"

    fun tuyaCode(codes: Collection<String>): String? = TUYA_CODES.firstOrNull { it in codes }

    /** Kodun (min, max) aralığı: ürün tanımından, yoksa Tuya varsayılanı. */
    fun tuyaRange(code: String, scales: Map<String, Int>): Pair<Int, Int> {
        val legacy = code == "bright_value"
        val min = scales[rangeKey(code, "min")] ?: if (legacy) 25 else 10
        val max = scales[rangeKey(code, "max")] ?: if (legacy) 255 else 1000
        return if (max > min) min to max else (if (legacy) 25 to 255 else 10 to 1000)
    }

    /** Ham Tuya değeri → %. */
    fun tuyaPct(raw: Number, range: Pair<Int, Int>): Int = (raw.toDouble() * 100 / range.second).roundToInt().coerceIn(1, 100)

    /** % → ham Tuya değeri (aralığa sıkıştırılır). */
    fun tuyaValue(pct: Int, range: Pair<Int, Int>): Int = (pct.coerceIn(1, 100) * range.second / 100.0).roundToInt().coerceIn(range.first, range.second)

    /** eWeLink parametrelerinden (anahtar, %) — parlaklık yoksa null. */
    fun ewelinkLevel(params: JSONObject?): Pair<String, Int>? {
        if (params == null) return null
        for (key in listOf("brightness", "bright")) {
            if (!params.has(key) || params.isNull(key)) continue
            val v = params.opt(key) as? Number ?: params.optString(key).toDoubleOrNull() ?: continue
            return key to v.toDouble().roundToInt().coerceIn(1, 100)
        }
        return null
    }

    /** eWeLink parlaklık komutu: cihaz da açılır. */
    fun ewelinkCommand(uiid: Int, key: String, pct: Int): JSONObject {
        val v = if (key == "bright") pct.coerceIn(10, 100) else pct.coerceIn(1, 100)
        return JSONObject().put(key, v).put("switch", "on").apply { if (uiid == 44) put("mode", 0) }
    }
}
