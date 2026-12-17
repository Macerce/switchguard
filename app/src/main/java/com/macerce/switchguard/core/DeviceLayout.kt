package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Kullanıcının oluşturduğu alan (ör. "Mutfak", "Rögarlar"). [icon]: kullanıcının seçtiği simge ([AreaIcon] adı);
 * null ise addan tahmin edilir.
 */
data class Category(val id: String, val name: String, val icon: String? = null) {
    val iconKind: AreaIcon get() = icon?.let { runCatching { AreaIcon.valueOf(it) }.getOrNull() } ?: AreaSummary.iconKind(name)
}

/** Cihazlar ekranındaki bir bölüm: başlığı ve sıralı cihazları. */
data class DeviceSection(val kind: Kind, val category: Category?, val devices: List<DeviceSnapshot>) {
    enum class Kind { PRIORITY, CATEGORY, OTHER, ALL }
    /** Katlama durumunun saklandığı anahtar. */
    val key: String get() = category?.id ?: kind.name
}

/**
 * Cihazlar ekranının kullanıcı düzeni: elle sıralama, öncelikli (en üste sabit) cihazlar,
 * kart boyutları ve kategoriler. Cihaz kimlikleriyle tutulur; listede olmayan (yeni) cihazlar
 * sona, ada göre eklenir; artık olmayan cihazların kayıtları zararsızca yok sayılır.
 */
data class DeviceLayout(
    val order: List<String> = emptyList(),
    val priority: Set<String> = emptySet(),
    /** Kullanıcının küçülttüğü kartlar. */
    val compact: Set<String> = emptySet(),
    val categories: List<Category> = emptyList(),
    val categoryOf: Map<String, String> = emptyMap(),
    /** Katlanmış bölümlerin anahtarları ([DeviceSection.key]). */
    val collapsed: Set<String> = emptySet(),
    /** Kullanıcının büyüttüğü kartlar (tam satır). */
    val large: Set<String> = emptySet(),
    /** Alanın "Hepsini aç / Hepsini kapat"ından (ve alan grubundan) hariç tutulan cihazlar. */
    val allExcluded: Set<String> = emptySet(),
    /** Ana ekranda büyük (tam satır, cihazlarıyla) gösterilen alanlar. */
    val areaLarge: Set<String> = emptySet(),
    /**
     * Ana ekranda gizlenen cihazlar ve alanlar (kimlikleri). Gizli cihaz izlenmeye devam eder, alan sayfasında ve
     * düzenlemede görünür; gizli alanın sayfası düzenlemeden açılır.
     */
    val hidden: Set<String> = emptySet(),
    /** Kanalları ana ekranda ayrı kartlar olarak gösterilen çok kanallı cihazlar (ör. SPM-4Relay havuz motorları). */
    val split: Set<String> = emptySet(),
) {
    fun toggleSplit(id: String) = copy(split = if (id in split) split - id else split + id)
    fun toggleAreaLarge(id: String) = copy(areaLarge = if (id in areaLarge) areaLarge - id else areaLarge + id)
    fun toggleHidden(id: String) = copy(hidden = if (id in hidden) hidden - id else hidden + id)
    fun setAreaIcon(id: String, icon: AreaIcon?) = copy(categories = categories.map { if (it.id == id) it.copy(icon = icon?.name) else it })

    /** Alanları [ids] sırasına dizer (sürükle-bırak); listede olmayanlar sona. */
    fun orderCategories(ids: List<String>): DeviceLayout {
        val index = ids.withIndex().associate { it.value to it.index }
        return copy(categories = categories.sortedBy { index[it.id] ?: Int.MAX_VALUE })
    }

    fun toggleAllExcluded(id: String) = copy(allExcluded = if (id in allExcluded) allExcluded - id else allExcluded + id)

    /**
     * Kart tam satır mı: kullanıcı seçtiyse o; seçmediyse çok kanallılar büyük (kanal düğmeleri sığsın),
     * tek kanallılar yarım satır (ızgarada yan yana iki kutucuk).
     */
    fun isLarge(device: DeviceSnapshot): Boolean = if (device.viewChannel != null) false else when (device.id) {
        in large -> true
        in compact -> false
        // Ana birim (SPM-Main) ince tam satır şerit: kontrolü yok, yarım kart olarak yanında boşluk bırakırdı.
        else -> device.isMultiChannel || device.isHub
    }

    /** Kartı büyüt/küçült; varsayılan boyuta dönülürse açık seçim saklanmaz. */
    fun toggleSize(device: DeviceSnapshot): DeviceLayout {
        val id = device.id
        val wantLarge = !isLarge(device)
        val cleared = copy(large = large - id, compact = compact - id)
        return when {
            wantLarge == device.isMultiChannel -> cleared
            wantLarge -> cleared.copy(large = cleared.large + id)
            else -> cleared.copy(compact = cleared.compact + id)
        }
    }

    /** Tüm cihazlar, kullanıcının sırasıyla. */
    fun sorted(devices: List<DeviceSnapshot>): List<DeviceSnapshot> {
        val index = order.withIndex().associate { it.value to it.index }
        return devices.sortedWith(compareBy<DeviceSnapshot> { index[it.id] ?: Int.MAX_VALUE }.thenBy { it.name.lowercase() })
    }

    /**
     * Ekranda gösterilecek bölümler: önce öncelikliler, sonra kategoriler (kendi sırasıyla),
     * en son kategorisizler ("Diğer"). Hiç kategori ve öncelikli yoksa liste başlıksız tek bölümdür.
     * Boş bölümler gösterilmez; kategori boşsa da başlığı kalır ki cihaz atanabilsin.
     */
    fun sections(devices: List<DeviceSnapshot>): List<DeviceSection> {
        val all = sorted(devices)
        val out = mutableListOf<DeviceSection>()
        val pri = all.filter { it.id in priority }
        if (pri.isNotEmpty()) out += DeviceSection(DeviceSection.Kind.PRIORITY, null, pri)
        val rest = all.filter { it.id !in priority }
        if (categories.isEmpty()) {
            // Öncelikliler varsa geri kalanlar "Diğer" başlığıyla ayrılır.
            val kind = if (pri.isEmpty()) DeviceSection.Kind.ALL else DeviceSection.Kind.OTHER
            if (rest.isNotEmpty()) out += DeviceSection(kind, null, rest)
            return out
        }
        val known = categories.map { it.id }.toSet()
        for (c in categories) out += DeviceSection(DeviceSection.Kind.CATEGORY, c, rest.filter { categoryOf[it.id] == c.id })
        val other = rest.filter { categoryOf[it.id] !in known }
        if (other.isNotEmpty()) out += DeviceSection(DeviceSection.Kind.OTHER, null, other)
        return out
    }

    /**
     * Cihazı bulunduğu bölüm içinde bir yukarı ([delta] = -1) ya da aşağı (+1) taşır.
     * Sıra tüm cihazlar için tek listede tutulur; komşusuyla yer değiştirir.
     */
    fun move(id: String, delta: Int, devices: List<DeviceSnapshot>): DeviceLayout {
        val section = sections(devices).firstOrNull { s -> s.devices.any { it.id == id } } ?: return this
        val ids = section.devices.map { it.id }
        val i = ids.indexOf(id)
        val j = i + delta
        if (j !in ids.indices) return this
        val full = sorted(devices).map { it.id }.toMutableList()
        val a = full.indexOf(id)
        val b = full.indexOf(ids[j])
        full[a] = ids[j]
        full[b] = id
        return copy(order = full)
    }

    /**
     * Sürükle-bırakla başka bölüme bırakılan cihazı o bölüme yerleştirir: [sectionKey] bir [DeviceSection.key]'dir.
     * Öncelikli bölüme bırakılırsa önceliğe eklenir; bir alana bırakılırsa öncelikten çıkar ve o alana atanır;
     * "Diğer"e bırakılırsa öncelikten ve alandan çıkar. Tek bölümlü listede ("ALL") değişiklik yoktur.
     */
    fun placeIn(id: String, sectionKey: String): DeviceLayout = when (sectionKey) {
        DeviceSection.Kind.PRIORITY.name -> copy(priority = priority + id)
        DeviceSection.Kind.OTHER.name -> copy(priority = priority - id, categoryOf = categoryOf - id)
        DeviceSection.Kind.ALL.name -> this
        else -> if (categories.any { it.id == sectionKey }) copy(priority = priority - id, categoryOf = categoryOf + (id to sectionKey)) else this
    }

    fun togglePriority(id: String) = copy(priority = if (id in priority) priority - id else priority + id)
    fun toggleCompact(id: String) = copy(compact = if (id in compact) compact - id else compact + id)
    fun toggleCollapsed(key: String) = copy(collapsed = if (key in collapsed) collapsed - key else collapsed + key)

    /** [categoryId] null ise cihaz kategorisiz olur. */
    fun assign(id: String, categoryId: String?) =
        copy(categoryOf = if (categoryId == null) categoryOf - id else categoryOf + (id to categoryId))

    fun addCategory(c: Category) = copy(categories = categories + c)
    fun renameCategory(id: String, name: String) = copy(categories = categories.map { if (it.id == id) it.copy(name = name) else it })

    /** Kategori silinince cihazları kategorisiz kalır. */
    fun deleteCategory(id: String) = copy(
        categories = categories.filterNot { it.id == id },
        categoryOf = categoryOf.filterValues { it != id },
        collapsed = collapsed - id,
        areaLarge = areaLarge - id,
        hidden = hidden - id,
    )

    fun moveCategory(id: String, delta: Int): DeviceLayout {
        val i = categories.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in categories.indices) return this
        val list = categories.toMutableList()
        list[i] = list[j].also { list[j] = list[i] }
        return copy(categories = list)
    }

    fun toJson(): String = JSONObject()
        .put("order", JSONArray(order))
        .put("priority", JSONArray(priority.toList()))
        .put("compact", JSONArray(compact.toList()))
        .put("categories", JSONArray().apply {
            categories.forEach { c -> put(JSONObject().put("id", c.id).put("name", c.name).apply { c.icon?.let { put("icon", it) } }) }
        })
        .put("categoryOf", JSONObject(categoryOf))
        .put("collapsed", JSONArray(collapsed.toList()))
        .put("large", JSONArray(large.toList()))
        .put("allExcluded", JSONArray(allExcluded.toList()))
        .put("areaLarge", JSONArray(areaLarge.toList()))
        .put("hidden", JSONArray(hidden.toList()))
        .put("split", JSONArray(split.toList()))
        .toString()

    companion object {
        /**
         * Kartları iki sütunlu ızgarada boşluksuz dizer: satırda tek yarım kart açıkken gelen geniş kart, satır bir
         * sonraki yarım kartla dolana kadar ertelenir. Yarım kartların ve geniş kartların kendi aralarındaki sırası
         * korunur; eşi çıkmayan son yarım kart yine tek kalır.
         */
        fun <T> packHalves(items: List<T>, isLarge: (T) -> Boolean): List<T> {
            val out = ArrayList<T>(items.size)
            val deferred = ArrayList<T>()
            var open = false
            for (item in items) {
                if (isLarge(item)) {
                    if (open) deferred += item else out += item
                } else {
                    out += item
                    open = !open
                    if (!open && deferred.isNotEmpty()) { out += deferred; deferred.clear() }
                }
            }
            out += deferred
            return out
        }

        fun fromJson(json: String?): DeviceLayout {
            if (json.isNullOrEmpty()) return DeviceLayout()
            return runCatching {
                val o = JSONObject(json)
                fun strings(key: String) = o.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
                val cats = o.optJSONArray("categories")?.let { a ->
                    (0 until a.length()).map { a.getJSONObject(it).let { c -> Category(c.getString("id"), c.getString("name"), c.optString("icon").ifEmpty { null }) } }
                }.orEmpty()
                val of = o.optJSONObject("categoryOf")?.let { m -> m.keys().asSequence().associateWith { m.getString(it) } }.orEmpty()
                DeviceLayout(
                    strings("order"), strings("priority").toSet(), strings("compact").toSet(), cats, of,
                    strings("collapsed").toSet(), strings("large").toSet(), strings("allExcluded").toSet(),
                    strings("areaLarge").toSet(), strings("hidden").toSet(), strings("split").toSet(),
                )
            }.getOrDefault(DeviceLayout())
        }
    }
}
