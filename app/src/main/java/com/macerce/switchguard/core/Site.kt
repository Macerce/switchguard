package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Mekânın türü: ev, iş yeri ya da başka (yazlık, depo, otel ...). */
enum class SiteKind { HOME, WORK, OTHER }

/**
 * Plandaki bir bölümün zemini ve duvarı. Dış alanların (bahçe, otopark, kapı önü, çevre) duvarı çizilmez.
 */
enum class RoomStyle(val outdoor: Boolean) {
    /** Ahşap zeminli oda (salon, yatak odası, çocuk odası, ofis). */
    ROOM(false),
    /** Fayans (mutfak, banyo, üretim hattı). */
    TILE(false),
    /** Koridor, hol. */
    CORRIDOR(false),
    /** Beton zemin (garaj, depo). */
    CONCRETE(false),
    /** Çim (bahçe). */
    GRASS(true),
    /** Taş/asfalt (otopark, kapı önü, çevre yolu). */
    PAVED(true),
}

/** Planda bir alanın dikdörtgeni (metre; sol üst köşe [x],[y]). */
data class PlanRoom(val areaId: String, val x: Float, val y: Float, val w: Float, val h: Float, val style: RoomStyle = RoomStyle.ROOM) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h
    fun contains(px: Float, py: Float) = px >= x && px <= right && py >= y && py <= bottom
}

/** Duvardaki kapı boşluğu: [x],[y] boşluğun ortası; [vertical] ise duvar dikey (x sabit). */
data class PlanDoor(val x: Float, val y: Float, val vertical: Boolean, val width: Float = 0.9f)

/** Cihazın plandaki yeri (metre). */
data class PlanPin(val deviceId: String, val x: Float, val y: Float)

/**
 * Bir mekân (ev, iş yeri): kat planı ve plana yerleştirilmiş cihazlar. Alanlar ([Category]) cihaz düzeninde
 * kalır; mekân yalnızca hangi alanın nerede olduğunu tutar. Bir alan en fazla bir mekânda bulunur.
 */
data class Site(
    val id: String,
    val name: String,
    val kind: SiteKind = SiteKind.HOME,
    val rooms: List<PlanRoom> = emptyList(),
    val doors: List<PlanDoor> = emptyList(),
    val pins: List<PlanPin> = emptyList(),
) {
    val areaIds: List<String> get() = rooms.map { it.areaId }

    fun room(areaId: String) = rooms.firstOrNull { it.areaId == areaId }

    /** Noktadaki alan; üst üste binenlerde en son eklenen (üstte çizilen) kazanır. */
    fun roomAt(x: Float, y: Float): PlanRoom? = rooms.lastOrNull { it.contains(x, y) }

    /** Planın sınırları (minX, minY, maxX, maxY); boş planda 10×8 m'lik çalışma alanı. */
    fun bounds(): FloatArray {
        if (rooms.isEmpty()) return floatArrayOf(0f, 0f, 10f, 8f)
        return floatArrayOf(rooms.minOf { it.x }, rooms.minOf { it.y }, rooms.maxOf { it.right }, rooms.maxOf { it.bottom })
    }

    fun putRoom(r: PlanRoom): Site {
        val fixed = r.copy(x = snap(r.x), y = snap(r.y), w = max(MIN_SIZE, snap(r.w)), h = max(MIN_SIZE, snap(r.h)))
        val i = rooms.indexOfFirst { it.areaId == r.areaId }
        return copy(rooms = if (i < 0) rooms + fixed else rooms.toMutableList().also { it[i] = fixed })
    }

    /** Alanı plandan çıkarır (alan silinmez); içindeki cihaz iğneleri de kalkar. */
    fun removeRoom(areaId: String): Site {
        val r = room(areaId) ?: return this
        return copy(rooms = rooms - r, pins = pins.filterNot { r.contains(it.x, it.y) && roomAt(it.x, it.y) == r })
    }

    /** En yakın duvara oturan kapı ekler; aynı yerde kapı varsa kaldırır. Duvara uzaksa (>0,6 m) değişiklik yok. */
    fun toggleDoorNear(px: Float, py: Float): Site {
        doors.firstOrNull { abs(it.x - px) < it.width / 2 + 0.3f && abs(it.y - py) < it.width / 2 + 0.3f }?.let { return copy(doors = doors - it) }
        var best: PlanDoor? = null
        var bestDist = 0.6f
        for (r in rooms) {
            if (r.style.outdoor) continue
            val cx = snap(px.coerceIn(r.x + 0.5f, r.right - 0.5f))
            val cy = snap(py.coerceIn(r.y + 0.5f, r.bottom - 0.5f))
            for ((wallY, d) in listOf(r.y to abs(py - r.y), r.bottom to abs(py - r.bottom))) {
                if (px in r.x..r.right && d < bestDist) { bestDist = d; best = PlanDoor(cx, wallY, vertical = false) }
            }
            for ((wallX, d) in listOf(r.x to abs(px - r.x), r.right to abs(px - r.right))) {
                if (py in r.y..r.bottom && d < bestDist) { bestDist = d; best = PlanDoor(wallX, cy, vertical = true) }
            }
        }
        return best?.let { copy(doors = doors + it) } ?: this
    }

    fun putPin(deviceId: String, x: Float, y: Float): Site =
        copy(pins = pins.filterNot { it.deviceId == deviceId } + PlanPin(deviceId, (x * 10).roundToInt() / 10f, (y * 10).roundToInt() / 10f))

    fun removePin(deviceId: String) = copy(pins = pins.filterNot { it.deviceId == deviceId })

    fun pin(deviceId: String) = pins.firstOrNull { it.deviceId == deviceId }

    /** Plan 90° döndürülür (saat yönünde); duvarlar, kapılar ve cihazlar birlikte. */
    fun rotated(): Site {
        val b = bounds()
        val h = b[3]
        fun rx(x: Float, y: Float) = h - y
        fun ry(x: Float, y: Float) = x
        return copy(
            rooms = rooms.map { r -> r.copy(x = rx(r.x, r.bottom), y = ry(r.x, r.y), w = r.h, h = r.w) },
            doors = doors.map { d -> d.copy(x = rx(d.x, d.y), y = ry(d.x, d.y), vertical = !d.vertical) },
            pins = pins.map { p -> p.copy(x = rx(p.x, p.y), y = ry(p.x, p.y)) },
        )
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("kind", kind.name)
        .put("rooms", JSONArray().apply {
            rooms.forEach { put(JSONObject().put("a", it.areaId).put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("w", it.w.toDouble()).put("h", it.h.toDouble()).put("s", it.style.name)) }
        })
        .put("doors", JSONArray().apply {
            doors.forEach { put(JSONObject().put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("v", it.vertical).put("w", it.width.toDouble())) }
        })
        .put("pins", JSONArray().apply {
            pins.forEach { put(JSONObject().put("d", it.deviceId).put("x", it.x.toDouble()).put("y", it.y.toDouble())) }
        })

    companion object {
        /** Izgara adımı (m): odalar yarım metreye oturur. */
        const val GRID = 0.5f
        const val MIN_SIZE = 1f

        fun snap(v: Float): Float = (v / GRID).roundToInt() * GRID

        fun fromJson(o: JSONObject): Site {
            fun f(j: JSONObject, k: String) = j.optDouble(k, 0.0).toFloat()
            fun <T> list(key: String, map: (JSONObject) -> T?): List<T> =
                o.optJSONArray(key)?.let { a -> (0 until a.length()).mapNotNull { runCatching { map(a.getJSONObject(it)) }.getOrNull() } }.orEmpty()
            return Site(
                id = o.getString("id"),
                name = o.optString("name"),
                kind = runCatching { SiteKind.valueOf(o.optString("kind")) }.getOrDefault(SiteKind.OTHER),
                rooms = list("rooms") { j ->
                    PlanRoom(j.getString("a"), f(j, "x"), f(j, "y"), max(MIN_SIZE, f(j, "w")), max(MIN_SIZE, f(j, "h")),
                        runCatching { RoomStyle.valueOf(j.optString("s")) }.getOrDefault(RoomStyle.ROOM))
                },
                doors = list("doors") { j -> PlanDoor(f(j, "x"), f(j, "y"), j.optBoolean("v"), j.optDouble("w", 0.9).toFloat()) },
                pins = list("pins") { j -> PlanPin(j.getString("d"), f(j, "x"), f(j, "y")) },
            )
        }

        fun listToJson(sites: List<Site>): String = JSONArray().apply { sites.forEach { put(it.toJson()) } }.toString()

        fun listFromJson(json: String?): List<Site> {
            if (json.isNullOrEmpty()) return emptyList()
            return runCatching {
                val a = JSONArray(json)
                (0 until a.length()).mapNotNull { runCatching { fromJson(a.getJSONObject(it)) }.getOrNull() }
            }.getOrDefault(emptyList())
        }

        /** Alanın bulunduğu mekân. */
        fun siteOf(sites: List<Site>, areaId: String): Site? = sites.firstOrNull { s -> s.rooms.any { it.areaId == areaId } }

        /**
         * Alan bir mekâna eklenirken başka mekânlardan çıkarılır (bir alan tek yerde durur). Alan silinince de
         * her mekândan çıkar: [areaIds] düzende hâlâ var olan alanlar.
         */
        fun prune(sites: List<Site>, areaIds: Set<String>): List<Site> =
            sites.map { s -> s.copy(rooms = s.rooms.filter { it.areaId in areaIds }) }

        /** Boş bir köşe: planın sağına, en üst hizaya yeni oda. */
        fun freeSpot(site: Site, w: Float, h: Float): Pair<Float, Float> {
            if (site.rooms.isEmpty()) return 0f to 0f
            val b = site.bounds()
            return snap(b[2]) to snap(b[1])
        }

        /** Yeni odanın türünü addan tahmin eder. */
        fun styleFor(name: String): RoomStyle {
            val n = name.lowercase()
            fun has(vararg w: String) = w.any { it in n }
            return when {
                has("bahçe", "bahce", "garden", "yard", "çim", "park alan") -> RoomStyle.GRASS
                has("otopark", "parking", "kapı önü", "kapi onu", "giriş yolu", "çevre", "cevre", "perimeter", "driveway", "teras", "terrace", "veranda") -> RoomStyle.PAVED
                has("garaj", "garage", "depo", "storage", "warehouse", "kazan", "boiler") -> RoomStyle.CONCRETE
                has("koridor", "hol", "hall", "corridor", "antre") -> RoomStyle.CORRIDOR
                has("mutfak", "kitchen", "banyo", "bath", "wc", "tuvalet", "üretim", "uretim", "production", "atölye", "atolye", "workshop") -> RoomStyle.TILE
                else -> RoomStyle.ROOM
            }
        }
    }
}

/**
 * Hazır plan şablonu: alan adlarının anahtarı (çeviri), yerleşimi ve kapıları. Uygulama adları dile göre koyar,
 * alanları oluşturur ve mekâna yerleştirir. Kullanıcı sonra boyutları, yerleri, adları değiştirir.
 */
object SiteTemplates {
    data class TRoom(val key: String, val x: Float, val y: Float, val w: Float, val h: Float, val style: RoomStyle)
    data class Template(val rooms: List<TRoom>, val doors: List<PlanDoor>)

    /** Tek katlı ev: salon + açık mutfak, koridor, iki yatak/çocuk odası, banyo, garaj, bahçe ve kapı önü. */
    val HOME = Template(
        rooms = listOf(
            TRoom("garden", 0f, 0f, 6f, 11f, RoomStyle.GRASS),
            TRoom("living", 6f, 0f, 6f, 5f, RoomStyle.ROOM),
            TRoom("kitchen", 12f, 0f, 4.5f, 5f, RoomStyle.TILE),
            TRoom("hall", 6f, 5f, 10.5f, 1.5f, RoomStyle.CORRIDOR),
            TRoom("bedroom", 6f, 6.5f, 4.5f, 4.5f, RoomStyle.ROOM),
            TRoom("kids", 10.5f, 6.5f, 3.5f, 4.5f, RoomStyle.ROOM),
            TRoom("bath", 14f, 6.5f, 2.5f, 4.5f, RoomStyle.TILE),
            TRoom("garage", 16.5f, 0f, 5f, 6.5f, RoomStyle.CONCRETE),
            TRoom("entrance", 16.5f, 6.5f, 5f, 4.5f, RoomStyle.PAVED),
        ),
        doors = listOf(
            PlanDoor(6f, 2.5f, true, 1.6f),     // salon → bahçe (sürgülü)
            PlanDoor(12f, 2.5f, true, 1.2f),    // salon ↔ mutfak
            PlanDoor(9f, 5f, false),            // salon ↔ koridor
            PlanDoor(14f, 5f, false),           // mutfak ↔ koridor
            PlanDoor(8f, 6.5f, false),          // yatak odası
            PlanDoor(12f, 6.5f, false),         // çocuk odası
            PlanDoor(15.25f, 6.5f, false, 0.8f), // banyo
            PlanDoor(16.5f, 5.75f, true, 1.0f), // koridor → dış kapı
            PlanDoor(16.5f, 3.5f, true),        // garaj ↔ mutfak
            PlanDoor(19f, 6.5f, false, 3.0f),   // garaj kapısı
        ),
    )

    /** İş yeri: üretim hattı, depo, ofis, koridor; dışarıda otopark, kapı önü ve çevre yolu. */
    val WORK = Template(
        rooms = listOf(
            TRoom("perimeter", 0f, 0f, 24f, 2f, RoomStyle.PAVED),
            TRoom("production", 0f, 2f, 12f, 8f, RoomStyle.TILE),
            TRoom("hall", 12f, 2f, 2f, 8f, RoomStyle.CORRIDOR),
            TRoom("warehouse", 14f, 2f, 10f, 5f, RoomStyle.CONCRETE),
            TRoom("office", 14f, 7f, 6f, 3f, RoomStyle.ROOM),
            TRoom("wc", 20f, 7f, 4f, 3f, RoomStyle.TILE),
            TRoom("entrance", 0f, 10f, 12f, 3f, RoomStyle.PAVED),
            TRoom("parking", 12f, 10f, 12f, 5f, RoomStyle.PAVED),
        ),
        doors = listOf(
            PlanDoor(12f, 6f, true, 1.4f),      // üretim ↔ koridor
            PlanDoor(14f, 4.5f, true, 1.4f),    // koridor ↔ depo
            PlanDoor(14f, 8.5f, true),          // koridor ↔ ofis
            PlanDoor(22f, 7f, false, 0.8f),     // depo ↔ WC
            PlanDoor(13f, 10f, false, 1.6f),    // ana giriş
            PlanDoor(6f, 10f, false, 1.2f),     // üretim → kapı önü
            PlanDoor(19f, 2f, false, 4.0f),     // depo yükleme kapısı (panjur)
        ),
    )

    fun of(kind: SiteKind): Template? = when (kind) {
        SiteKind.HOME -> HOME
        SiteKind.WORK -> WORK
        SiteKind.OTHER -> null
    }

    /** Şablonu [names] (anahtar → kullanıcı dilinde ad) ve [newId] ile alanlara ve mekâna çevirir. */
    fun build(t: Template, site: Site, names: (String) -> String, newId: () -> String): Pair<Site, List<Category>> {
        val cats = mutableListOf<Category>()
        var s = site
        for (r in t.rooms) {
            val c = Category(newId(), names(r.key))
            cats += c
            s = s.putRoom(PlanRoom(c.id, r.x, r.y, r.w, r.h, r.style))
        }
        return s.copy(doors = t.doors) to cats
    }
}

/** İki aralığın kesişim uzunluğu. */
internal fun overlap(a0: Float, a1: Float, b0: Float, b1: Float) = max(0f, min(a1, b1) - max(a0, b0))
