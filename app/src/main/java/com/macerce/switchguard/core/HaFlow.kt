package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Home Assistant entegrasyon kurulumu (config flow) ve ilgili listeler:
 *  - `POST /api/config/config_entries/flow {"handler": alan}` → ilk adım; `POST .../flow/<id> {girdi}` → sonraki;
 *    `GET .../flow/<id>` → bekleyen adımın durumu; `DELETE .../flow/<id>` → vazgeç.
 *  - Adım türleri: form, menu, create_entry, abort, external(_done), show_progress(_done) ([Step]).
 *  - `config_entries/flow/progress` (WS): HA'nın ağda kendiliğinden bulduğu, onay bekleyen cihazlar ([Discovered]).
 *  - `integration/descriptions` (WS): kurulabilir entegrasyonlar ([Integration]); `config_entries/get`: kurulu olanlar.
 *  - Metinler `frontend/get_translations` ile kullanıcının dilinde gelir ([Texts]).
 */
object HaFlow {
    sealed class Step {
        abstract val handler: String

        data class Form(
            val flowId: String, override val handler: String, val stepId: String, val fields: List<HaForm.Field>,
            val errors: Map<String, String>, val placeholders: Map<String, String>, val lastStep: Boolean?,
        ) : Step()

        data class Menu(val flowId: String, override val handler: String, val stepId: String, val options: List<String>, val placeholders: Map<String, String>) : Step()
        data class Created(override val handler: String, val title: String) : Step()
        data class Aborted(override val handler: String, val reason: String, val placeholders: Map<String, String>, val translationDomain: String?) : Step()
        /** Tarayıcıda tamamlanan adım (ör. hesap girişi); bitince akış yeniden sorgulanır. */
        data class External(val flowId: String, override val handler: String, val stepId: String, val url: String) : Step()
        /** HA arka planda çalışıyor (ör. cihaz aranıyor); akış birkaç saniyede bir yeniden sorgulanır. */
        data class Progress(val flowId: String, override val handler: String, val stepId: String, val action: String?) : Step()
        /** Girilen değerler reddedildi (HTTP 400): form aynı kalır, hatalar alanların altına yazılır. */
        data class Invalid(override val handler: String, val errors: Map<String, String>) : Step()
        data class Failed(override val handler: String, val message: String) : Step()
    }

    private fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).ifEmpty { null }

    private fun stringMap(o: JSONObject?): Map<String, String> =
        o?.keys()?.asSequence()?.filter { !o.isNull(it) }?.associateWith { o.opt(it).toString() }.orEmpty()

    /** HTTP yanıtı → adım. [code] 0: ulaşılamadı. */
    fun parseStep(handler: String, code: Int, body: String?): Step {
        val o = body?.let { runCatching { JSONObject(it) }.getOrNull() }
        if (code == 400 && o?.optJSONObject("errors") != null) return Step.Invalid(handler, stringMap(o.optJSONObject("errors")))
        if (code !in 200..299 || o == null) return Step.Failed(handler, o?.str("message") ?: body?.take(200)?.ifBlank { null } ?: "HTTP $code")
        val h = o.str("handler") ?: handler
        val flowId = o.str("flow_id").orEmpty()
        val stepId = o.str("step_id").orEmpty()
        val placeholders = stringMap(o.optJSONObject("description_placeholders"))
        return when (o.optString("type")) {
            "form" -> Step.Form(flowId, h, stepId, HaForm.parseSchema(o.optJSONArray("data_schema")), stringMap(o.optJSONObject("errors")), placeholders,
                if (o.isNull("last_step") || !o.has("last_step")) null else o.optBoolean("last_step"))
            "menu" -> Step.Menu(flowId, h, stepId, menuOptions(o.opt("menu_options")), placeholders)
            "create_entry" -> Step.Created(h, o.str("title") ?: o.optJSONObject("result")?.str("title") ?: h)
            "abort" -> Step.Aborted(h, o.str("reason") ?: "unknown", placeholders, o.str("translation_domain"))
            "external" -> Step.External(flowId, h, stepId, o.str("url").orEmpty())
            "external_done", "show_progress", "show_progress_done" -> Step.Progress(flowId, h, stepId, o.str("progress_action"))
            else -> Step.Failed(h, o.optString("type").ifEmpty { "?" })
        }
    }

    /** Menü seçenekleri liste ya da {seçenek: etiket} olabilir. */
    private fun menuOptions(raw: Any?): List<String> = when (raw) {
        is JSONArray -> (0 until raw.length()).map { raw.optString(it) }.filter { it.isNotEmpty() }
        is JSONObject -> raw.keys().asSequence().toList()
        else -> emptyList()
    }

    /** Ağda bulunan, kurulumu kullanıcı onayı bekleyen cihaz (zeroconf, dhcp, ssdp, bluetooth ...). */
    data class Discovered(val flowId: String, val handler: String, val stepId: String, val source: String, val name: String?)

    fun parseDiscovered(json: String): List<Discovered> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val c = o.optJSONObject("context") ?: JSONObject()
            val source = c.str("source") ?: return@mapNotNull null
            if (source == "user" || source == "reconfigure" || source == "ignore") return@mapNotNull null
            val name = c.optJSONObject("title_placeholders")?.let { p -> p.str("name") ?: p.keys().asSequence().firstOrNull()?.let { p.str(it) } }
            Discovered(o.str("flow_id") ?: return@mapNotNull null, o.str("handler") ?: return@mapNotNull null, o.str("step_id").orEmpty(), source, name)
        }
    }.getOrDefault(emptyList())

    /** Kurulabilir entegrasyon. [domain] akışı başlatan alan (sanal markalarda destekleyen entegrasyon). */
    data class Integration(val domain: String, val name: String, val brand: String?, val type: String?, val iotClass: String?)

    /**
     * `integration/descriptions` → kurulum akışı olan entegrasyonlar (ada göre). Markaların alt entegrasyonları
     * "Marka: Ad" olur; "virtual" markalar destekleyen entegrasyona yönlendirilir. Adı çeviriyle gelen alanlar
     * (`translated_name`) için [titles] kullanılır.
     */
    fun parseIntegrations(json: String, titles: (String) -> String? = { null }): List<Integration> {
        val core = runCatching { JSONObject(json).optJSONObject("core") }.getOrNull() ?: return emptyList()
        val items = core.optJSONObject("integration") ?: return emptyList()
        val translated = core.optJSONArray("translated_name")?.let { a -> (0 until a.length()).map { a.optString(it) }.toSet() }.orEmpty()
        val out = mutableListOf<Integration>()
        fun nameOf(domain: String, o: JSONObject): String = o.str("name") ?: (if (domain in translated) titles(domain) else null) ?: humanize(domain)
        fun add(domain: String, o: JSONObject, brand: String?) {
            val supportedBy = o.str("supported_by")
            when {
                o.optString("integration_type") == "virtual" && supportedBy != null ->
                    out += Integration(supportedBy, nameOf(domain, o), brand, "virtual", o.str("iot_class"))
                o.optBoolean("config_flow") -> out += Integration(domain, nameOf(domain, o), brand, o.str("integration_type"), o.str("iot_class"))
            }
        }
        // Yardımcılar (grup, şablon, sayaç ...) ayrı bölümde gelir; onlar da kurulum akışıyla eklenir.
        core.optJSONObject("helper")?.let { helpers ->
            for (domain in helpers.keys()) helpers.optJSONObject(domain)?.let { o ->
                if (o.optBoolean("config_flow")) out += Integration(domain, nameOf(domain, o), null, "helper", o.str("iot_class"))
            }
        }
        for (domain in items.keys()) {
            val o = items.optJSONObject(domain) ?: continue
            val sub = o.optJSONObject("integrations")
            if (sub != null) {
                val brand = o.str("name") ?: humanize(domain)
                for (d in sub.keys()) sub.optJSONObject(d)?.let { add(d, it, brand) }
            } else add(domain, o, null)
        }
        return out.distinctBy { it.domain + "|" + it.name }.sortedBy { it.name.lowercase() }
    }

    /** Kurulu entegrasyon kaydı. [state]: loaded, setup_error, setup_retry, not_loaded, failed_unload ... */
    data class Entry(val entryId: String, val domain: String, val title: String, val state: String, val source: String?, val disabled: Boolean, val reason: String?)

    fun parseEntries(json: String): List<Entry> = runCatching {
        val a = JSONArray(json)
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            Entry(o.str("entry_id") ?: return@mapNotNull null, o.str("domain").orEmpty(), o.str("title").orEmpty(), o.str("state").orEmpty(),
                o.str("source"), o.str("disabled_by") != null, o.str("reason"))
        }.sortedWith(compareBy({ it.domain }, { it.title.lowercase() }))
    }.getOrDefault(emptyList())

    /**
     * HA açıklamalarındaki markdown'ı sade metne indirir: görseller atılır, [metin](adres) → metin, satır sonları
     * korunur. Kalın yazılar (`**x**`) ayrı işaretlenir ([bold] aralıkları) ki arayüz kalın çizebilsin.
     */
    data class Rich(val text: String, val bold: List<IntRange>)

    fun markdown(src: String): Rich {
        var t = src.replace(Regex("""!\[[^\]]*]\([^)]*\)"""), "")
            .replace(Regex("""\[([^\]]+)]\([^)]*\)"""), "$1")
            .replace(Regex("""(?m)^#+\s*"""), "")
            .replace(Regex("\n{3,}"), "\n\n").trim()
        val bold = mutableListOf<IntRange>()
        val sb = StringBuilder()
        var i = 0
        while (i < t.length) {
            if (t.startsWith("**", i)) {
                val end = t.indexOf("**", i + 2)
                if (end > i + 2) {
                    val start = sb.length
                    sb.append(t, i + 2, end)
                    bold += start until sb.length
                    i = end + 2
                    continue
                }
            }
            sb.append(t[i]); i++
        }
        t = sb.toString()
        return Rich(t, bold)
    }

    /** "cannot_connect" → "Cannot connect". */
    fun humanize(key: String): String = key.replace('_', ' ').trim().replaceFirstChar { it.uppercase() }

    /** `{ad}` yer tutucularını doldurur. */
    fun fill(text: String, placeholders: Map<String, String>): String =
        placeholders.entries.fold(text) { t, (k, v) -> t.replace("{$k}", v) }

    /** `frontend/get_translations` → anahtar/metin eşlemesi. */
    fun parseTranslations(json: String): Map<String, String> = runCatching {
        val r = JSONObject(json).let { it.optJSONObject("resources") ?: it }
        r.keys().asSequence().associateWith { r.optString(it) }
    }.getOrDefault(emptyMap())

    /** Kurulum ve servis metinleri (bulunamazsa anahtardan üretilen okunur metin). */
    class Texts(private val map: Map<String, String>) {
        operator fun get(key: String): String? = map[key]?.takeIf { it.isNotBlank() }
        operator fun plus(more: Map<String, String>) = Texts(map + more)

        fun title(domain: String): String? = get("component.$domain.title")
        fun stepTitle(domain: String, step: String): String? = get("component.$domain.config.step.$step.title")
        fun stepDescription(domain: String, step: String): String? = get("component.$domain.config.step.$step.description")
        fun field(domain: String, step: String, field: String, section: String? = null): String =
            (if (section != null) get("component.$domain.config.step.$step.sections.$section.data.$field") else null)
                ?: get("component.$domain.config.step.$step.data.$field") ?: humanize(field)
        fun fieldHelp(domain: String, step: String, field: String, section: String? = null): String? =
            (if (section != null) get("component.$domain.config.step.$step.sections.$section.data_description.$field") else null)
                ?: get("component.$domain.config.step.$step.data_description.$field")
        fun section(domain: String, step: String, section: String): String = get("component.$domain.config.step.$step.sections.$section.name") ?: humanize(section)
        fun menuOption(domain: String, step: String, option: String): String = get("component.$domain.config.step.$step.menu_options.$option") ?: humanize(option)
        fun error(domain: String, key: String): String = get("component.$domain.config.error.$key") ?: humanize(key)
        fun abort(domain: String, reason: String, translationDomain: String?): String =
            get("component.${translationDomain ?: domain}.config.abort.$reason") ?: get("component.$domain.config.abort.$reason") ?: humanize(reason)
        fun progress(domain: String, action: String): String? = get("component.$domain.config.progress.$action")
        fun option(domain: String, translationKey: String?, value: String, fallback: String?): String =
            translationKey?.let { get("component.$domain.selector.$it.options.$value") } ?: fallback ?: value

        fun serviceName(domain: String, service: String): String = get("component.$domain.services.$service.name") ?: humanize(service)
        fun serviceDescription(domain: String, service: String): String? = get("component.$domain.services.$service.description")
        fun serviceField(domain: String, service: String, field: String): String = get("component.$domain.services.$service.fields.$field.name") ?: humanize(field)
        fun serviceFieldHelp(domain: String, service: String, field: String): String? = get("component.$domain.services.$service.fields.$field.description")
        fun serviceSection(domain: String, service: String, section: String): String = get("component.$domain.services.$service.sections.$section.name") ?: humanize(section)
    }
}
