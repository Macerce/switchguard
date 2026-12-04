package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Home Assistant formları: entegrasyon kurulum adımlarının `data_schema`'sı (voluptuous/probatio serileştirmesi ya
 * da `selector`) ve servis alanları (`get_services` → `fields`, bkz. [HaServices]) tek modelde ([Field]). Arayüz bu
 * modeli çizer, girilen değerleri [toJson] HA'nın beklediği biçime çevirir.
 *
 * Desteklenmeyen seçiciler [Kind.Raw] olur: metin olarak girilir, JSON gibi görünüyorsa JSON gönderilir.
 */
object HaForm {
    data class Option(val value: String, val label: String? = null)

    sealed class Kind {
        data class Text(val multiline: Boolean = false, val password: Boolean = false, val inputType: String = "text") : Kind()
        data class Number(val min: Double? = null, val max: Double? = null, val step: Double? = null, val unit: String? = null, val integer: Boolean = false) : Kind()
        object Bool : Kind()
        data class Select(val options: List<Option>, val multiple: Boolean = false, val custom: Boolean = false, val translationKey: String? = null) : Kind()
        data class EntityPick(val domains: List<String>, val multiple: Boolean = false) : Kind()
        data class DevicePick(val multiple: Boolean = false) : Kind()
        data class AreaPick(val multiple: Boolean = false) : Kind()
        data class Constant(val value: Any?) : Kind()
        /** Gruplanmış alanlar. Kurulum formunda değerler bölüm adı altında iç içe gönderilir; serviste düzleşir. */
        data class Section(val fields: List<Field>, val collapsed: Boolean) : Kind()
        /** {"hours","minutes","seconds"} sözlüğü. */
        object Duration : Kind()
        /** "SS:DD:ss" / "YYYY-AA-GG" / "YYYY-AA-GG SS:DD:ss". */
        data class Clock(val format: String) : Kind()
        object ColorRgb : Kind()
        data class ColorTemp(val min: Int, val max: Int, val unit: String) : Kind()
        /** Varlığın olası durumlarından biri (`state` seçicisi); seçenekler varlığın özniteliklerinden ([stateOptions]). */
        data class StatePick(val attribute: String?) : Kind()
        /** Bilinmeyen seçici ([type] adıyla): metin ya da JSON olarak girilir. */
        data class Raw(val type: String) : Kind()
    }

    data class Field(
        val name: String,
        val required: Boolean,
        val default: Any? = null,
        val kind: Kind,
        /** Servis alanındaki örnek değer (ipucu). */
        val example: String? = null,
        /** Servis alanının görünürlük süzgeci (`filter`; bkz. [HaServices.fieldVisible]). */
        val filter: JSONObject? = null,
        val advanced: Boolean = false,
    )

    private fun JSONObject.optNum(k: String): Double? = if (has(k) && !isNull(k)) opt(k)?.toString()?.toDoubleOrNull() else null
    private fun plain(v: Any?): Any? = if (v == null || v == JSONObject.NULL) null else v

    /** `{"selector": {"text": {...}}}` içindeki seçici. */
    fun selectorKind(sel: JSONObject?): Kind {
        if (sel == null || sel.length() == 0) return Kind.Raw("")
        val type = sel.keys().next()
        val c = sel.optJSONObject(type) ?: JSONObject()
        return when (type) {
            "text" -> Kind.Text(c.optBoolean("multiline"), c.optString("type") == "password", c.optString("type").ifEmpty { "text" })
            "template" -> Kind.Text(multiline = true)
            "icon", "config_entry", "conversation_agent", "theme", "addon", "backup_location", "assist_pipeline" -> Kind.Text()
            "number" -> Kind.Number(c.optNum("min"), c.optNum("max"), c.optNum("step"), c.optString("unit_of_measurement").ifEmpty { null },
                integer = c.optNum("step")?.let { it % 1.0 == 0.0 } ?: false)
            "boolean" -> Kind.Bool
            "select" -> Kind.Select(options(c.opt("options")), c.optBoolean("multiple"), c.optBoolean("custom_value"), c.optString("translation_key").ifEmpty { null })
            "country" -> Kind.Select(options(c.opt("countries")))
            "language" -> Kind.Select(options(c.opt("languages")))
            "entity" -> Kind.EntityPick(entityDomains(c), c.optBoolean("multiple"))
            "device" -> Kind.DevicePick(c.optBoolean("multiple"))
            "area" -> Kind.AreaPick(c.optBoolean("multiple"))
            "constant" -> Kind.Constant(plain(c.opt("value")) ?: true)
            "state" -> Kind.StatePick(c.optString("attribute").ifEmpty { null })
            "duration" -> Kind.Duration
            "time" -> Kind.Clock("HH:mm:ss")
            "date" -> Kind.Clock("yyyy-MM-dd")
            "datetime" -> Kind.Clock("yyyy-MM-dd HH:mm:ss")
            "color_rgb" -> Kind.ColorRgb
            "color_temp" -> {
                val kelvin = c.optString("unit") == "kelvin"
                Kind.ColorTemp(
                    (c.optNum("min") ?: c.optNum("min_mireds") ?: if (kelvin) 2000.0 else 153.0).toInt(),
                    (c.optNum("max") ?: c.optNum("max_mireds") ?: if (kelvin) 6500.0 else 500.0).toInt(),
                    if (kelvin) "K" else "mired",
                )
            }
            else -> Kind.Raw(type)
        }
    }

    /** Seçenek listesi: ["a","b"], [{"value","label"}] ya da [["a","Etiket"]] / {"a":"Etiket"} (voluptuous). */
    fun options(raw: Any?): List<Option> = when (raw) {
        is JSONArray -> (0 until raw.length()).mapNotNull { i ->
            when (val o = raw.opt(i)) {
                is JSONObject -> o.opt("value")?.let { Option(it.toString(), o.optString("label").ifEmpty { null }) }
                is JSONArray -> if (o.length() >= 1) Option(o.opt(0).toString(), o.optString(1).ifEmpty { null }) else null
                null, JSONObject.NULL -> null
                else -> Option(o.toString())
            }
        }
        is JSONObject -> raw.keys().asSequence().map { Option(it, raw.optString(it).ifEmpty { null }) }.toList()
        else -> emptyList()
    }

    private fun entityDomains(c: JSONObject): List<String> {
        fun list(v: Any?): List<String> = when (v) {
            is JSONArray -> (0 until v.length()).map { v.optString(it) }.filter { it.isNotEmpty() }
            is String -> listOf(v)
            else -> emptyList()
        }
        val direct = list(c.opt("domain"))
        if (direct.isNotEmpty()) return direct
        val filters = c.opt("filter")
        val objs = when (filters) {
            is JSONArray -> (0 until filters.length()).mapNotNull { filters.optJSONObject(it) }
            is JSONObject -> listOf(filters)
            else -> emptyList()
        }
        return objs.flatMap { list(it.opt("domain")) }.distinct()
    }

    /**
     * `state` seçicisinin seçenekleri (HA ön yüzündeki gibi): öznitelik verilmişse çoğul/liste hali (fan_mode →
     * fan_modes, source → source_list, effect → effect_list, mode → available_modes), verilmemişse alanın durum listesi
     * (climate → hvac_modes, water_heater → operation_list, select → options). Bulunamazsa boş (metin girilir).
     */
    fun stateOptions(attribute: String?, domain: String, attrs: JSONObject): List<String> {
        val keys = if (attribute != null) listOf("${attribute}s", "${attribute}_list", "available_${attribute}s")
        else when (domain) {
            "climate" -> listOf("hvac_modes")
            "water_heater" -> listOf("operation_list")
            "select", "input_select" -> listOf("options")
            "humidifier" -> listOf("available_modes")
            else -> emptyList()
        }
        for (k in keys) {
            val a = attrs.optJSONArray(k) ?: continue
            val list = (0 until a.length()).mapNotNull { a.opt(it)?.takeIf { v -> v != JSONObject.NULL }?.toString() }
            if (list.isNotEmpty()) return list
        }
        return emptyList()
    }

    /** Servis alanlarındaki `state` seçicilerini varlığın seçenekleriyle listeye çevirir (bulunamayan metin kalır). */
    fun resolveStates(fields: List<Field>, domain: String, attrs: JSONObject): List<Field> = fields.map { f ->
        when (val k = f.kind) {
            is Kind.Section -> f.copy(kind = k.copy(fields = resolveStates(k.fields, domain, attrs)))
            is Kind.StatePick -> stateOptions(k.attribute, domain, attrs).takeIf { it.isNotEmpty() }
                ?.let { f.copy(kind = Kind.Select(it.map { v -> Option(v) })) } ?: f.copy(kind = Kind.Text())
            else -> f
        }
    }

    /** Kurulum adımının `data_schema` listesi. */
    fun parseSchema(arr: JSONArray?): List<Field> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(::schemaField) }
    }

    private fun schemaField(o: JSONObject): Field? {
        val name = o.optString("name").ifEmpty { return null }
        val required = o.optBoolean("required")
        val default = plain(o.opt("default"))
        val kind = when {
            o.has("selector") -> selectorKind(o.optJSONObject("selector"))
            else -> when (o.optString("type")) {
                "string" -> Kind.Text(password = name.contains("password", ignoreCase = true))
                "integer" -> Kind.Number(o.optNum("valueMin"), o.optNum("valueMax"), 1.0, integer = true)
                "float" -> Kind.Number(o.optNum("valueMin"), o.optNum("valueMax"))
                "boolean" -> Kind.Bool
                "select" -> Kind.Select(options(o.opt("options")))
                "multi_select" -> Kind.Select(options(o.opt("options")), multiple = true)
                "constant" -> Kind.Constant(plain(o.opt("value")))
                "positive_time_period_dict" -> Kind.Duration
                // HA: "expanded" = !collapsed.
                "expandable" -> Kind.Section(parseSchema(o.optJSONArray("schema")), collapsed = !o.optBoolean("expanded", true))
                "datetime" -> Kind.Clock("yyyy-MM-dd HH:mm:ss")
                else -> Kind.Raw(o.optString("type"))
            }
        }
        return Field(name, required, default, kind)
    }

    /**
     * Girilen değerler → HA'nın beklediği JSON. Boş isteğe bağlı alan gönderilmez. [nestSections]: kurulum formunda
     * bölüm alanları bölüm adının altına (iç içe), serviste düz.
     */
    fun toJson(fields: List<Field>, values: Map<String, Any?>, nestSections: Boolean): JSONObject {
        val out = JSONObject()
        for (f in fields) {
            val k = f.kind
            if (k is Kind.Section) {
                val inner = toJson(k.fields, values, nestSections)
                if (nestSections) out.put(f.name, inner) else inner.keys().forEach { out.put(it, inner.get(it)) }
                continue
            }
            val v = convert(f, values[f.name]) ?: continue
            out.put(f.name, v)
        }
        return out
    }

    /** Tek alanın değeri (gönderilmeyecekse null). */
    fun convert(f: Field, raw: Any?): Any? {
        val k = f.kind
        if (k is Kind.Constant) return k.value ?: true
        if (raw == null) return null
        if (raw is String && raw.isBlank() && k !is Kind.Text) return null
        if (raw is String && raw.isEmpty() && !f.required) return null
        if (raw is List<*> && raw.isEmpty()) return null
        return when (k) {
            is Kind.Number -> {
                val d = raw.toString().trim().replace(',', '.').toDoubleOrNull() ?: return null
                if (k.integer && d % 1.0 == 0.0) d.toLong() else d
            }
            Kind.Bool -> raw as? Boolean ?: raw.toString().toBooleanStrictOrNull()
            is Kind.Select -> if (k.multiple) JSONArray((raw as? List<*>).orEmpty().map { it.toString() }) else raw.toString()
            is Kind.EntityPick -> if (k.multiple) JSONArray((raw as? List<*>).orEmpty().map { it.toString() }) else raw.toString()
            is Kind.DevicePick -> if (k.multiple) JSONArray((raw as? List<*>).orEmpty().map { it.toString() }) else raw.toString()
            is Kind.AreaPick -> if (k.multiple) JSONArray((raw as? List<*>).orEmpty().map { it.toString() }) else raw.toString()
            Kind.Duration -> {
                val parts = raw.toString().trim().split(':').map { it.trim().toIntOrNull() ?: return null }
                val (h, m, s) = when (parts.size) { 1 -> Triple(0, 0, parts[0]); 2 -> Triple(0, parts[0], parts[1]); 3 -> Triple(parts[0], parts[1], parts[2]); else -> return null }
                JSONObject().put("hours", h).put("minutes", m).put("seconds", s)
            }
            Kind.ColorRgb -> {
                val n = raw.toString().split(',', ' ', ';').mapNotNull { it.trim().toIntOrNull() }
                if (n.size != 3 || n.any { it !in 0..255 }) return null
                JSONArray(n)
            }
            is Kind.ColorTemp -> raw.toString().trim().toIntOrNull()
            is Kind.Raw -> {
                val t = raw.toString().trim()
                if (t.startsWith("{") || t.startsWith("[")) runCatching { if (t.startsWith("{")) JSONObject(t) else JSONArray(t) }.getOrDefault(t)
                else t.toLongOrNull() ?: t.toDoubleOrNull() ?: t.toBooleanStrictOrNull() ?: t
            }
            else -> raw.toString()
        }
    }

    /** Zorunlu ama boş bırakılan alanlar (bölümler dahil). */
    fun missing(fields: List<Field>, values: Map<String, Any?>): List<String> = fields.flatMap { f ->
        val k = f.kind
        when {
            k is Kind.Section -> missing(k.fields, values)
            k is Kind.Constant || k is Kind.Bool -> emptyList()
            f.required && (convert(f, values[f.name]) == null || (values[f.name] as? String)?.isBlank() == true) -> listOf(f.name)
            else -> emptyList()
        }
    }

    /** Formun başlangıç değerleri: varsayılanlar (bölümlerin içindekiler dahil, düz anahtarlarla). */
    fun defaults(fields: List<Field>): Map<String, Any?> = buildMap {
        for (f in fields) {
            val k = f.kind
            if (k is Kind.Section) { putAll(defaults(k.fields)); continue }
            val d = f.default ?: continue
            put(f.name, when {
                k is Kind.Duration && d is JSONObject -> "%d:%02d:%02d".format(d.optInt("hours"), d.optInt("minutes"), d.optInt("seconds"))
                d is JSONArray -> (0 until d.length()).map { d.opt(it).toString() }.let { if (k is Kind.ColorRgb) it.joinToString(", ") else it }
                d is Boolean -> d
                else -> d.toString()
            })
        }
    }
}
