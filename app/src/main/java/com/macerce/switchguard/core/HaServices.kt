package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Home Assistant servisleri (`get_services`, WS): alan → servis → alanlar + hedef. Bir varlığın detayında o varlığa
 * uygulanabilen servisler (hedefin alanı ve özellikleri tutan) ve her servisin o varlıkta görünen alanları listelenir.
 * Çağrı: `POST /api/services/<alan>/<servis> {"entity_id": .., alanlar}`.
 */
object HaServices {
    data class Service(
        val domain: String,
        val service: String,
        /** Bölümler [HaForm.Kind.Section] olarak (servis çağrısında düzleşir). */
        val fields: List<HaForm.Field>,
        /** Hedef tanımı (`target.entity` listesi); null = hedefsiz servis (varlık detayında gösterilmez). */
        val targets: List<JSONObject>?,
    )

    fun parse(json: String): List<Service> {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<Service>()
        for (domain in root.keys()) {
            val services = root.optJSONObject(domain) ?: continue
            for (name in services.keys()) {
                val s = services.optJSONObject(name) ?: continue
                val target = s.optJSONObject("target")
                val targets = target?.let { t ->
                    when (val e = t.opt("entity")) {
                        is JSONArray -> (0 until e.length()).mapNotNull { e.optJSONObject(it) }
                        is JSONObject -> listOf(e)
                        else -> listOf(JSONObject())
                    }
                }
                out += Service(domain, name, fields(s.optJSONObject("fields")), targets)
            }
        }
        return out
    }

    private fun fields(o: JSONObject?): List<HaForm.Field> {
        if (o == null) return emptyList()
        return o.keys().asSequence().mapNotNull { name ->
            val f = o.optJSONObject(name) ?: return@mapNotNull null
            val inner = f.optJSONObject("fields")
            if (inner != null && !f.has("selector")) {
                HaForm.Field(name, false, kind = HaForm.Kind.Section(fields(inner), f.optBoolean("collapsed")))
            } else {
                HaForm.Field(
                    name, f.optBoolean("required"), f.opt("default")?.takeIf { it != JSONObject.NULL }, HaForm.selectorKind(f.optJSONObject("selector")),
                    example = f.opt("example")?.takeIf { it != JSONObject.NULL }?.toString(), filter = f.optJSONObject("filter"), advanced = f.optBoolean("advanced"),
                )
            }
        }.toList()
    }

    /** Desteklenen özellik koşulu: liste öğelerinden biri tutmalı; öğe sayı (bit) ya da sayı listesi (hepsi). */
    private fun featuresMatch(list: JSONArray?, features: Int): Boolean {
        if (list == null || list.length() == 0) return true
        return (0 until list.length()).any { i ->
            when (val v = list.opt(i)) {
                is Number -> features and v.toInt() != 0
                is JSONArray -> (0 until v.length()).all { j -> features and v.optInt(j) != 0 }
                else -> false
            }
        }
    }

    /** Servis bu varlığa uygulanabilir mi (hedef alanı ve özellikleri). */
    fun appliesTo(s: Service, entityId: String, attributes: JSONObject): Boolean {
        val targets = s.targets ?: return false
        val domain = entityId.substringBefore('.')
        val features = attributes.optInt("supported_features", 0)
        return targets.any { t ->
            val domains = when (val d = t.opt("domain")) {
                is JSONArray -> (0 until d.length()).map { d.optString(it) }
                is String -> listOf(d)
                else -> null
            }
            // Alan belirtilmemişse servisin kendi alanı esas alınır (ör. homeassistant.turn_on herkes için).
            val domainOk = when {
                domains != null -> domain in domains
                s.domain == "homeassistant" -> true
                else -> domain == s.domain
            }
            domainOk && featuresMatch(t.optJSONArray("supported_features"), features)
        }
    }

    /** Alan bu varlıkta görünür mü (`filter.supported_features` / `filter.attribute`). */
    fun fieldVisible(f: HaForm.Field, attributes: JSONObject): Boolean {
        val filter = f.filter ?: return true
        if (filter.has("supported_features") && !featuresMatch(filter.optJSONArray("supported_features"), attributes.optInt("supported_features", 0))) return false
        val attr = filter.optJSONObject("attribute") ?: return true
        return attr.keys().asSequence().all { key ->
            val wanted = attr.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.opt(it).toString() }.toSet() } ?: return@all true
            when (val have = attributes.opt(key)) {
                is JSONArray -> (0 until have.length()).any { have.opt(it).toString() in wanted }
                null, JSONObject.NULL -> false
                else -> have.toString() in wanted
            }
        }
    }

    /** Servisin bu varlıkta görünen alanları (bölümlerin içi de süzülür; boşalan bölüm atılır). */
    fun visibleFields(s: Service, attributes: JSONObject): List<HaForm.Field> = s.fields.mapNotNull { f ->
        val k = f.kind
        if (k is HaForm.Kind.Section) {
            val inner = k.fields.filter { fieldVisible(it, attributes) }
            if (inner.isEmpty()) null else f.copy(kind = k.copy(fields = inner))
        } else f.takeIf { fieldVisible(it, attributes) }
    }

    /** Servis çağrısının gövdesi. */
    fun body(entityId: String, fields: List<HaForm.Field>, values: Map<String, Any?>): JSONObject =
        HaForm.toJson(fields, values, nestSections = false).put("entity_id", entityId)

    /**
     * Varlık detayında önce gösterilecek servisler: varlığın kendi alanındakiler, sonra genel olanlar
     * (homeassistant.*). Aynı adlı servis yinelenmez.
     */
    fun forEntity(all: List<Service>, entityId: String, attributes: JSONObject): List<Service> {
        val domain = entityId.substringBefore('.')
        val own = all.filter { it.domain == domain && appliesTo(it, entityId, attributes) }.sortedBy { it.service }
        val others = all.filter { it.domain != domain && it.domain != "homeassistant" && appliesTo(it, entityId, attributes) }.sortedBy { it.domain + it.service }
        return own + others
    }
}
