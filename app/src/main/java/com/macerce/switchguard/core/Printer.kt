package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** 3D yazıcının baskı durumu (markadan bağımsız). */
enum class PrintState {
    IDLE, PREPARING, PRINTING, PAUSED, FINISHED, FAILED, CANCELLED;

    /** Bir iş sürüyor (hazırlık, baskı ya da duraklatılmış). */
    val active: Boolean get() = this == PREPARING || this == PRINTING || this == PAUSED
}

/** Yazıcının uygulamaya izin verdiği kontroller (marka ve bağlantıya göre değişir). */
enum class PrinterControl { PAUSE, RESUME, STOP, LIGHT, SPEED, NOZZLE_TEMP, BED_TEMP }

/** Fanlar: parça soğutma, yardımcı (aux), kabin, hotend. */
enum class PrinterFan { PART, AUX, CHAMBER, HOTEND }

/**
 * Yazıcıya gönderilen komut. [value]: [PrinterControl.LIGHT] 1/0; [PrinterControl.SPEED] Bambu'da kip (1 sessiz …
 * 4 çılgın), diğerlerinde yüzde; sıcaklıklarda °C (0 = ısıtmayı kapat).
 */
data class PrinterCommand(val control: PrinterControl, val value: Int = 0)

/**
 * Yazıcıdan okunan anlık durum. Süreler saniye; sıcaklıklar °C; [progress] %. Bilinmeyen alanlar null.
 * [speedLevel]: yalnız Bambu (1–4). [remote]: bulut ya da dış adres üzerinden okundu.
 */
data class PrinterInfo(
    val state: PrintState,
    val progress: Double? = null,
    val elapsedSec: Long? = null,
    val remainingSec: Long? = null,
    val file: String? = null,
    val layer: Int? = null,
    val totalLayers: Int? = null,
    val nozzle: Double? = null,
    val nozzleTarget: Double? = null,
    val bed: Double? = null,
    val bedTarget: Double? = null,
    val chamber: Double? = null,
    val chamberTarget: Double? = null,
    val fans: Map<PrinterFan, Int> = emptyMap(),
    val speedPct: Int? = null,
    val speedLevel: Int? = null,
    val light: Boolean? = null,
    val error: String? = null,
    val controls: Set<PrinterControl> = emptySet(),
    val remote: Boolean = false,
) {
    /**
     * Sensör olarak işlenen değerler: geçmiş grafiği, sensör uyarıları ve otomasyon tetikleyicileri bunları kullanır
     * (ör. "nozül 260 °C'yi aşarsa", "baskı bitince prizi kapat").
     */
    fun sensors(): Map<SensorKind, Double> = buildMap {
        nozzle?.let { put(SensorKind.NOZZLE_TEMP, round1(it)) }
        bed?.let { put(SensorKind.BED_TEMP, round1(it)) }
        chamber?.let { put(SensorKind.CHAMBER_TEMP, round1(it)) }
        put(SensorKind.PRINTING, if (state.active) 1.0 else 0.0)
        if (state.active) {
            progress?.let { put(SensorKind.PRINT_PROGRESS, it.coerceIn(0.0, 100.0).roundToInt().toDouble()) }
            remainingSec?.let { put(SensorKind.PRINT_REMAINING, (it / 60).toDouble()) }
        }
    }

    companion object {
        fun round1(v: Double) = (v * 10).roundToInt() / 10.0
    }
}

/** Ayrıştırıcıların ortak yardımcıları. */
internal object PJ {
    fun num(o: JSONObject?, key: String): Double? {
        if (o == null || !o.has(key) || o.isNull(key)) return null
        return when (val v = o.opt(key)) {
            is Number -> v.toDouble()
            is String -> v.trim().removeSuffix("dBm").toDoubleOrNull()
            is Boolean -> if (v) 1.0 else 0.0
            else -> null
        }?.takeIf { !it.isNaN() && !it.isInfinite() }
    }

    fun str(o: JSONObject?, key: String): String? =
        o?.takeIf { it.has(key) && !it.isNull(key) }?.optString(key)?.trim()?.takeIf { it.isNotEmpty() }

    /** [src]'deki alanları [dst]'ye derinlemesine yazar (kısmi iletiler birikmiş durumu günceller). */
    fun deepMerge(dst: JSONObject, src: JSONObject) {
        for (k in src.keys()) {
            val v = src.get(k)
            val cur = dst.opt(k)
            if (v is JSONObject && cur is JSONObject) deepMerge(cur, v) else dst.put(k, v)
        }
    }

    /** Dosya yolundan görünen ad: klasör ve uzantılar atılır ("/x/Benchy.gcode.3mf" → "Benchy"). */
    fun fileName(path: String?): String? {
        val base = path?.substringAfterLast('/')?.substringAfterLast('\\')?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        var n = base
        for (ext in listOf(".3mf", ".gcode", ".bgcode", ".ctb", ".goo", ".g")) if (n.endsWith(ext, ignoreCase = true)) n = n.dropLast(ext.length)
        return n.ifEmpty { base }
    }

    fun pct(v: Double?): Int? = v?.let { (it * 100).roundToInt().coerceIn(0, 100) }
}

/**
 * Bambu Lab (X1, P1, A1, H2D ...) MQTT raporları. Yazıcı `device/<seri>/report` konusuna "print" nesnesi yollar;
 * X1 her seferinde tamamını, P1/A1 yalnızca değişeni gönderir: [merge] birikmiş duruma işler, [info] okunur hâle getirir.
 * Alan adları ha-bambulab ve OpenBambuAPI belgelerinden.
 */
object BambuProtocol {
    const val LAN_USER = "bblp"
    const val PORT = 8883

    /** Raporun "print" bölümünü [state]'e işler; rapor yazıcı durumu içermiyorsa false. */
    fun merge(state: JSONObject, report: JSONObject): Boolean {
        val p = report.optJSONObject("print") ?: return false
        PJ.deepMerge(state, p)
        return true
    }

    /** Komut yanıtı mı (ör. "pause" reddedildi): (komut, başarılı). */
    fun commandResult(report: JSONObject): Pair<String, Boolean>? {
        val p = report.optJSONObject("print") ?: report.optJSONObject("system") ?: return null
        val cmd = PJ.str(p, "command") ?: return null
        if (cmd == "push_status") return null
        val res = PJ.str(p, "result") ?: return null
        return cmd to res.equals("success", ignoreCase = true)
    }

    fun model(serial: String, devModel: String? = null): String = when {
        serial.startsWith("00M") -> "X1 Carbon"
        serial.startsWith("00W") -> "X1"
        serial.startsWith("03W") -> "X1E"
        serial.startsWith("01S") -> "P1P"
        serial.startsWith("01P") -> "P1S"
        serial.startsWith("030") -> "A1 mini"
        serial.startsWith("039") -> "A1"
        serial.startsWith("094") -> "H2D"
        serial.startsWith("22E") -> "P2S"
        else -> when (devModel?.uppercase()) {
            "BL-P001", "3DPRINTER-X1-CARBON" -> "X1 Carbon"
            "BL-P002", "3DPRINTER-X1" -> "X1"
            "C13" -> "X1E"
            "C11" -> "P1P"
            "C12" -> "P1S"
            "N1" -> "A1 mini"
            "N2S" -> "A1"
            "O1D" -> "H2D"
            null, "" -> "3D"
            else -> devModel
        }
    }

    /** Kabin sıcaklığını gerçekten ölçen modeller (P1/A1'in bildirdiği değer anlamsız). */
    fun hasChamber(serial: String): Boolean = listOf("00M", "00W", "03W", "094").any { serial.startsWith(it) }

    fun info(s: JSONObject, serial: String, now: Long = System.currentTimeMillis(), remote: Boolean = false): PrinterInfo {
        val stateText = PJ.str(s, "gcode_state")?.uppercase()
        val err = PJ.num(s, "print_error")?.toLong() ?: 0L
        val state = when (stateText) {
            "RUNNING" -> PrintState.PRINTING
            "PREPARE", "SLICING", "INIT" -> PrintState.PREPARING
            "PAUSE" -> PrintState.PAUSED
            "FINISH" -> PrintState.FINISHED
            // 0300_400C: kullanıcı iptal etti.
            "FAILED" -> if (err == 0x0300400CL) PrintState.CANCELLED else PrintState.FAILED
            else -> PrintState.IDLE
        }
        val device = s.optJSONObject("device")
        fun packed(o: JSONObject?): Pair<Double, Double>? {
            val t = PJ.num(o, "temp")?.toLong() ?: return null
            return (t and 0xFFFF).toDouble() to ((t shr 16) and 0xFFFF).toDouble()
        }
        val ext = device?.optJSONObject("extruder")?.optJSONArray("info")?.optJSONObject(0)
        val nozzle = PJ.num(s, "nozzle_temper") ?: packed(ext)?.first
        val nozzleT = PJ.num(s, "nozzle_target_temper") ?: packed(ext)?.second
        val bedPacked = packed(device?.optJSONObject("bed")?.optJSONObject("info"))
        val ctc = packed(device?.optJSONObject("ctc")?.optJSONObject("info"))
        val chamber = ctc?.first ?: if (hasChamber(serial)) PJ.num(s, "chamber_temper") else null
        val start = PJ.num(s, "gcode_start_time")?.toLong()?.takeIf { it > 1_500_000_000L }
        val elapsed = if (state.active && start != null) ((now / 1000) - start).coerceAtLeast(0) else null
        val fans = buildMap {
            fun fan(k: String, f: PrinterFan) = PJ.num(s, k)?.let { put(f, (it * 100 / 15).roundToInt().coerceIn(0, 100)) }
            fan("cooling_fan_speed", PrinterFan.PART)
            fan("big_fan1_speed", PrinterFan.AUX)
            fan("big_fan2_speed", PrinterFan.CHAMBER)
            fan("heatbreak_fan_speed", PrinterFan.HOTEND)
        }
        val light = s.optJSONArray("lights_report")?.let { arr ->
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.firstOrNull { it.optString("node") == "chamber_light" }
                ?.optString("mode")?.let { it == "on" || it == "flashing" }
        }
        val hms = s.optJSONArray("hms")?.length() ?: 0
        val error = when {
            err != 0L && state != PrintState.CANCELLED -> errorCode(err)
            hms > 0 -> "HMS ×$hms"
            else -> null
        }
        return PrinterInfo(
            state = state,
            progress = PJ.num(s, "mc_percent"),
            elapsedSec = elapsed,
            remainingSec = PJ.num(s, "mc_remaining_time")?.let { (it * 60).toLong() }?.takeIf { state.active },
            file = PJ.fileName(PJ.str(s, "subtask_name") ?: PJ.str(s, "gcode_file")),
            layer = PJ.num(s, "layer_num")?.toInt(),
            totalLayers = PJ.num(s, "total_layer_num")?.toInt()?.takeIf { it > 0 },
            nozzle = nozzle, nozzleTarget = nozzleT,
            bed = PJ.num(s, "bed_temper") ?: bedPacked?.first, bedTarget = PJ.num(s, "bed_target_temper") ?: bedPacked?.second,
            chamber = chamber, chamberTarget = ctc?.second,
            fans = fans,
            speedPct = PJ.num(s, "spd_mag")?.toInt(),
            speedLevel = PJ.num(s, "spd_lvl")?.toInt()?.takeIf { it in 1..4 },
            light = light,
            error = error,
            controls = PrinterControl.entries.toSet(),
            remote = remote,
        )
    }

    /** "0300_400C" biçimi (Bambu wiki'sindeki hata kodu). */
    fun errorCode(code: Long): String = "%08X".format(code).let { it.take(4) + "_" + it.drop(4) }

    fun pushAll(): String = JSONObject().put("pushing", JSONObject().put("sequence_id", "0").put("command", "pushall")
        .put("version", 1).put("push_target", 1)).toString()

    /** Komutun MQTT yükü; desteklenmiyorsa null. */
    fun command(c: PrinterCommand): String? {
        fun print(cmd: String, param: String = "") = JSONObject().put("print", JSONObject().put("sequence_id", "0").put("command", cmd).put("param", param)).toString()
        return when (c.control) {
            PrinterControl.PAUSE -> print("pause")
            PrinterControl.RESUME -> print("resume")
            PrinterControl.STOP -> print("stop")
            PrinterControl.SPEED -> print("print_speed", c.value.coerceIn(1, 4).toString())
            PrinterControl.NOZZLE_TEMP -> print("gcode_line", "M104 S${c.value.coerceIn(0, 320)} \n")
            PrinterControl.BED_TEMP -> print("gcode_line", "M140 S${c.value.coerceIn(0, 120)} \n")
            PrinterControl.LIGHT -> JSONObject().put("system", JSONObject().put("sequence_id", "0").put("command", "ledctrl")
                .put("led_node", "chamber_light").put("led_mode", if (c.value != 0) "on" else "off")
                .put("led_on_time", 500).put("led_off_time", 500).put("loop_times", 0).put("interval_time", 0)).toString()
        }
    }

    /** SSDP duyurusu (UDP 2021): seri, adres, model ve ad. */
    data class Announce(val serial: String, val host: String, val model: String, val name: String?)

    fun parseAnnounce(text: String): Announce? {
        val h = text.lineSequence().mapNotNull { l -> l.indexOf(':').takeIf { it > 0 }?.let { l.substring(0, it).trim().lowercase() to l.substring(it + 1).trim() } }.toMap()
        if (h["nt"]?.contains("bambulab", ignoreCase = true) != true && h["devmodel.bbl"] == null) return null
        val serial = h["usn"]?.takeIf { it.isNotEmpty() } ?: return null
        val host = h["location"]?.substringAfter("://")?.substringBefore('/')?.substringBefore(':')?.takeIf { it.count { c -> c == '.' } == 3 } ?: return null
        return Announce(serial, host, model(serial, h["devmodel.bbl"]), h["devname.bbl"])
    }

    /** Bulut cihaz listesi (/v1/iot-service/api/user/bind): seri, ad, model, erişim kodu. */
    data class CloudPrinter(val serial: String, val name: String, val model: String, val accessCode: String?, val online: Boolean)

    fun parseBind(json: String): List<CloudPrinter> {
        val arr = runCatching { JSONObject(json).optJSONArray("devices") }.getOrNull() ?: JSONArray()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.mapNotNull { o ->
            val sn = PJ.str(o, "dev_id") ?: return@mapNotNull null
            CloudPrinter(sn, PJ.str(o, "name") ?: sn, PJ.str(o, "dev_product_name") ?: model(sn, PJ.str(o, "dev_model_name")),
                PJ.str(o, "dev_access_code"), o.optBoolean("online"))
        }
    }

    /** Giriş yanıtı: anahtar ya da istenen ek adım. */
    sealed interface Login {
        data class Ok(val token: String, val expiresSec: Long) : Login
        data object NeedCode : Login
        data object NeedTfa : Login
        data class Failed(val message: String?) : Login
    }

    fun parseLogin(code: Int, body: String?): Login {
        val o = runCatching { JSONObject(body ?: "") }.getOrNull() ?: return Login.Failed(if (code == 403) "Cloudflare" else null)
        PJ.str(o, "accessToken")?.let { return Login.Ok(it, PJ.num(o, "expiresIn")?.toLong() ?: 0L) }
        return when (PJ.str(o, "loginType")) {
            "verifyCode" -> Login.NeedCode
            "tfa" -> Login.NeedTfa
            else -> Login.Failed(PJ.str(o, "error") ?: PJ.str(o, "message"))
        }
    }
}

/** OctoPrint REST API (`/api/printer`, `/api/job`). Anahtar `X-Api-Key` başlığıyla gider. */
object OctoPrintProtocol {
    fun info(printer: String?, job: String?, remote: Boolean = false): PrinterInfo? {
        val p = printer?.let { runCatching { JSONObject(it) }.getOrNull() }
        val j = job?.let { runCatching { JSONObject(it) }.getOrNull() }
        if (p == null && j == null) return null
        val flags = p?.optJSONObject("state")?.optJSONObject("flags")
        val progress = j?.optJSONObject("progress")
        val completion = PJ.num(progress, "completion")
        val jobState = PJ.str(j, "state").orEmpty()
        fun flag(k: String) = flags?.optBoolean(k) == true
        val state = when {
            flag("cancelling") -> PrintState.CANCELLED
            flag("paused") || flag("pausing") -> PrintState.PAUSED
            flag("printing") -> PrintState.PRINTING
            flag("error") || jobState.startsWith("Offline after error") -> PrintState.FAILED
            completion != null && completion >= 99.9 -> PrintState.FINISHED
            else -> PrintState.IDLE
        }
        val t = p?.optJSONObject("temperature")
        fun temp(k: String, f: String) = PJ.num(t?.optJSONObject(k), f)
        return PrinterInfo(
            state = state, progress = completion,
            elapsedSec = PJ.num(progress, "printTime")?.toLong(),
            remainingSec = PJ.num(progress, "printTimeLeft")?.toLong(),
            file = PJ.fileName(PJ.str(j?.optJSONObject("job")?.optJSONObject("file"), "display") ?: PJ.str(j?.optJSONObject("job")?.optJSONObject("file"), "name")),
            nozzle = temp("tool0", "actual"), nozzleTarget = temp("tool0", "target"),
            bed = temp("bed", "actual"), bedTarget = temp("bed", "target"),
            chamber = temp("chamber", "actual"), chamberTarget = temp("chamber", "target"),
            error = if (state == PrintState.FAILED) PJ.str(p?.optJSONObject("state"), "text") ?: jobState else null,
            controls = setOf(PrinterControl.PAUSE, PrinterControl.RESUME, PrinterControl.STOP, PrinterControl.SPEED, PrinterControl.NOZZLE_TEMP, PrinterControl.BED_TEMP),
            remote = remote,
        )
    }

    /** (yöntem, yol, gövde). */
    fun command(c: PrinterCommand): Triple<String, String, String>? = when (c.control) {
        PrinterControl.PAUSE -> Triple("POST", "/api/job", """{"command":"pause","action":"pause"}""")
        PrinterControl.RESUME -> Triple("POST", "/api/job", """{"command":"pause","action":"resume"}""")
        PrinterControl.STOP -> Triple("POST", "/api/job", """{"command":"cancel"}""")
        PrinterControl.SPEED -> Triple("POST", "/api/printer/command", """{"command":"M220 S${c.value.coerceIn(10, 300)}"}""")
        PrinterControl.NOZZLE_TEMP -> Triple("POST", "/api/printer/tool", """{"command":"target","targets":{"tool0":${c.value.coerceIn(0, 320)}}}""")
        PrinterControl.BED_TEMP -> Triple("POST", "/api/printer/bed", """{"command":"target","target":${c.value.coerceIn(0, 120)}}""")
        PrinterControl.LIGHT -> null
    }
}

/** Moonraker (Klipper: Voron, Creality K1/K2 rootlu, Sovol, Elegoo Neptune 4, Qidi ...). */
object MoonrakerProtocol {
    const val QUERY = "/printer/objects/query?print_stats&virtual_sdcard&display_status&extruder&heater_bed&fan&gcode_move" +
        "&heater_generic%20chamber&temperature_sensor%20chamber&output_pin%20caselight&output_pin%20LED"

    /** [estimate]: dilimleyicinin tahmini toplam süresi (sn, dosya bilgisinden); yoksa ilerlemeden kestirilir. */
    fun info(json: String, estimate: Double? = null, remote: Boolean = false): PrinterInfo? {
        val st = runCatching { JSONObject(json).optJSONObject("result")?.optJSONObject("status") }.getOrNull() ?: return null
        val ps = st.optJSONObject("print_stats") ?: return null
        val state = when (PJ.str(ps, "state")) {
            "printing" -> PrintState.PRINTING
            "paused" -> PrintState.PAUSED
            "complete" -> PrintState.FINISHED
            "cancelled" -> PrintState.CANCELLED
            "error" -> PrintState.FAILED
            else -> PrintState.IDLE
        }
        val progress = PJ.num(st.optJSONObject("virtual_sdcard"), "progress") ?: PJ.num(st.optJSONObject("display_status"), "progress")
        val printed = PJ.num(ps, "print_duration")
        val remaining = when {
            !state.active || printed == null -> null
            estimate != null && estimate > 0 -> (estimate - printed).coerceAtLeast(0.0)
            progress != null && progress > 0.02 -> printed / progress - printed
            else -> null
        }?.toLong()
        val chamberObj = st.optJSONObject("heater_generic chamber") ?: st.optJSONObject("temperature_sensor chamber")
        val lightObj = st.optJSONObject("output_pin caselight") ?: st.optJSONObject("output_pin LED")
        val info = ps.optJSONObject("info")
        return PrinterInfo(
            state = state,
            progress = progress?.let { it * 100 },
            elapsedSec = PJ.num(ps, "total_duration")?.toLong()?.takeIf { state.active || state == PrintState.FINISHED },
            remainingSec = remaining,
            file = PJ.fileName(PJ.str(ps, "filename")),
            layer = PJ.num(info, "current_layer")?.toInt(),
            totalLayers = PJ.num(info, "total_layer")?.toInt()?.takeIf { it > 0 },
            nozzle = PJ.num(st.optJSONObject("extruder"), "temperature"), nozzleTarget = PJ.num(st.optJSONObject("extruder"), "target"),
            bed = PJ.num(st.optJSONObject("heater_bed"), "temperature"), bedTarget = PJ.num(st.optJSONObject("heater_bed"), "target"),
            chamber = PJ.num(chamberObj, "temperature"), chamberTarget = PJ.num(chamberObj, "target"),
            fans = PJ.pct(PJ.num(st.optJSONObject("fan"), "speed"))?.let { mapOf(PrinterFan.PART to it) }.orEmpty(),
            speedPct = PJ.num(st.optJSONObject("gcode_move"), "speed_factor")?.let { (it * 100).roundToInt() },
            light = PJ.num(lightObj, "value")?.let { it > 0 },
            error = if (state == PrintState.FAILED) PJ.str(ps, "message") else null,
            controls = setOfNotNull(
                PrinterControl.PAUSE, PrinterControl.RESUME, PrinterControl.STOP, PrinterControl.SPEED,
                PrinterControl.NOZZLE_TEMP, PrinterControl.BED_TEMP, lightObj?.let { PrinterControl.LIGHT },
            ),
            remote = remote,
        )
    }

    /** Işık pininin adı (yapılandırmada varsa). */
    fun lightPin(json: String): String? {
        val st = runCatching { JSONObject(json).optJSONObject("result")?.optJSONObject("status") }.getOrNull() ?: return null
        return when {
            st.has("output_pin caselight") -> "caselight"
            st.has("output_pin LED") -> "LED"
            else -> null
        }
    }

    /** Dosya bilgisindeki tahmini süre (sn). */
    fun estimate(json: String): Double? =
        runCatching { PJ.num(JSONObject(json).optJSONObject("result"), "estimated_time") }.getOrNull()?.takeIf { it > 0 }

    /** (yol, boş gövde POST). */
    fun command(c: PrinterCommand, lightPin: String?): String? = when (c.control) {
        PrinterControl.PAUSE -> "/printer/print/pause"
        PrinterControl.RESUME -> "/printer/print/resume"
        PrinterControl.STOP -> "/printer/print/cancel"
        PrinterControl.SPEED -> gcode("M220 S${c.value.coerceIn(10, 300)}")
        PrinterControl.NOZZLE_TEMP -> gcode("M104 S${c.value.coerceIn(0, 320)}")
        PrinterControl.BED_TEMP -> gcode("M140 S${c.value.coerceIn(0, 130)}")
        PrinterControl.LIGHT -> lightPin?.let { gcode("SET_PIN PIN=$it VALUE=${if (c.value != 0) 1 else 0}") }
    }

    private fun gcode(s: String) = "/printer/gcode/script?script=" + java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}

/** PrusaLink (MK4, MINI, XL, Core One) `/api/v1/status`. */
object PrusaLinkProtocol {
    const val USER = "maker"

    fun info(status: String, job: String? = null, remote: Boolean = false): PrinterInfo? {
        val o = runCatching { JSONObject(status) }.getOrNull() ?: return null
        val p = o.optJSONObject("printer") ?: return null
        val j = o.optJSONObject("job")
        val state = when (PJ.str(p, "state")?.uppercase()) {
            "PRINTING", "BUSY" -> if (j != null) PrintState.PRINTING else PrintState.IDLE
            "PAUSED" -> PrintState.PAUSED
            "FINISHED" -> PrintState.FINISHED
            "STOPPED" -> PrintState.CANCELLED
            "ERROR", "ATTENTION" -> PrintState.FAILED
            else -> PrintState.IDLE
        }
        val jobFile = job?.let { runCatching { JSONObject(it).optJSONObject("file") }.getOrNull() }
        return PrinterInfo(
            state = state,
            progress = PJ.num(j, "progress"),
            elapsedSec = PJ.num(j, "time_printing")?.toLong(),
            remainingSec = PJ.num(j, "time_remaining")?.toLong()?.takeIf { state.active },
            file = PJ.fileName(PJ.str(jobFile, "display_name") ?: PJ.str(jobFile, "name")),
            nozzle = PJ.num(p, "temp_nozzle"), nozzleTarget = PJ.num(p, "target_nozzle"),
            bed = PJ.num(p, "temp_bed"), bedTarget = PJ.num(p, "target_bed"),
            speedPct = PJ.num(p, "speed")?.toInt(),
            error = if (state == PrintState.FAILED) PJ.str(p, "state") else null,
            controls = setOf(PrinterControl.PAUSE, PrinterControl.RESUME, PrinterControl.STOP),
            remote = remote,
        )
    }

    fun jobId(status: String): Long? = runCatching { PJ.num(JSONObject(status).optJSONObject("job"), "id")?.toLong() }.getOrNull()

    /** (yöntem, yol). */
    fun command(c: PrinterCommand, jobId: Long?): Pair<String, String>? {
        val id = jobId ?: return null
        return when (c.control) {
            PrinterControl.PAUSE -> "PUT" to "/api/v1/job/$id/pause"
            PrinterControl.RESUME -> "PUT" to "/api/v1/job/$id/resume"
            PrinterControl.STOP -> "DELETE" to "/api/v1/job/$id"
            else -> null
        }
    }
}

/** Elegoo SDCP v3 (Centauri Carbon, Saturn/Mars reçine): UDP 3000 keşif + `ws://<ip>:3030/websocket`. */
object SdcpProtocol {
    const val DISCOVER = "M99999"
    const val UDP_PORT = 3000
    const val WS_PORT = 3030

    data class Announce(val id: String, val host: String, val model: String, val name: String?)

    fun parseAnnounce(text: String): Announce? {
        val d = runCatching { JSONObject(text).optJSONObject("Data") }.getOrNull() ?: return null
        val id = PJ.str(d, "MainboardID") ?: return null
        val host = PJ.str(d, "MainboardIP") ?: return null
        return Announce(id, host, listOfNotNull(PJ.str(d, "BrandName"), PJ.str(d, "MachineName")).joinToString(" ").ifEmpty { "Elegoo" }, PJ.str(d, "Name"))
    }

    /** Durum iletisi mi; öyleyse "Status" nesnesi. */
    fun status(text: String): JSONObject? = runCatching { JSONObject(text) }.getOrNull()?.let { o ->
        o.optJSONObject("Status") ?: o.optJSONObject("Data")?.optJSONObject("Status")
    }

    fun info(s: JSONObject, remote: Boolean = false): PrinterInfo {
        val pi = s.optJSONObject("PrintInfo")
        val code = PJ.num(pi, "Status")?.toInt() ?: 0
        val layer = PJ.num(pi, "CurrentLayer")?.toInt()
        val state = when (code) {
            0 -> PrintState.IDLE
            5, 6 -> PrintState.PAUSED
            7, 8 -> PrintState.CANCELLED
            9 -> PrintState.FINISHED
            14 -> PrintState.FAILED
            13, 3, 4, 2 -> PrintState.PRINTING
            else -> if ((layer ?: 0) > 0) PrintState.PRINTING else PrintState.PREPARING
        }
        val total = PJ.num(pi, "TotalTicks")
        val cur = PJ.num(pi, "CurrentTicks")
        // Centauri Carbon saniye, reçine yazıcılar milisaniye gönderir.
        val div = if ((total ?: 0.0) > 864_000) 1000.0 else 1.0
        val fans = s.optJSONObject("CurrentFanSpeed")
        val progress = PJ.num(pi, "Progress") ?: if (total != null && cur != null && total > 0) cur * 100 / total else null
        return PrinterInfo(
            state = state, progress = progress,
            elapsedSec = cur?.let { (it / div).toLong() }?.takeIf { state.active },
            remainingSec = if (total != null && cur != null && state.active) ((total - cur) / div).toLong().coerceAtLeast(0) else null,
            file = PJ.fileName(PJ.str(pi, "Filename")),
            layer = layer, totalLayers = PJ.num(pi, "TotalLayer")?.toInt()?.takeIf { it > 0 },
            nozzle = PJ.num(s, "TempOfNozzle"), nozzleTarget = PJ.num(s, "TempTargetNozzle"),
            bed = PJ.num(s, "TempOfHotbed"), bedTarget = PJ.num(s, "TempTargetHotbed"),
            chamber = PJ.num(s, "TempOfBox"), chamberTarget = PJ.num(s, "TempTargetBox")?.takeIf { it > 0 },
            fans = buildMap {
                PJ.num(fans, "ModelFan")?.let { put(PrinterFan.PART, it.toInt()) }
                PJ.num(fans, "AuxiliaryFan")?.let { put(PrinterFan.AUX, it.toInt()) }
                PJ.num(fans, "BoxFan")?.let { put(PrinterFan.CHAMBER, it.toInt()) }
            },
            speedPct = PJ.num(pi, "PrintSpeedPct")?.toInt(),
            light = PJ.num(s.optJSONObject("LightStatus"), "SecondLight")?.let { it > 0 },
            error = if (state == PrintState.FAILED) "SDCP $code" else null,
            controls = setOf(PrinterControl.PAUSE, PrinterControl.RESUME, PrinterControl.STOP, PrinterControl.LIGHT),
            remote = remote,
        )
    }

    fun request(mainboard: String, cmd: Int, data: JSONObject = JSONObject(), now: Long = System.currentTimeMillis()): String =
        JSONObject().put("Id", "").put("Topic", "sdcp/request/$mainboard").put("Data", JSONObject()
            .put("Cmd", cmd).put("Data", data).put("RequestID", java.util.UUID.randomUUID().toString().replace("-", ""))
            .put("MainboardID", mainboard).put("TimeStamp", now / 1000).put("From", 1)).toString()

    const val CMD_STATUS = 0

    fun command(mainboard: String, c: PrinterCommand): String? = when (c.control) {
        PrinterControl.PAUSE -> request(mainboard, 129)
        PrinterControl.STOP -> request(mainboard, 130)
        PrinterControl.RESUME -> request(mainboard, 131)
        PrinterControl.LIGHT -> request(mainboard, 403, JSONObject().put("LightStatus", JSONObject().put("SecondLight", c.value != 0)))
        else -> null
    }
}

/** Creality (K1, K1C, K1 Max, K2, Hi, Ender-3 V3) fabrika yazılımı: `ws://<ip>:9999`. */
object CrealityProtocol {
    const val WS_PORT = 9999
    const val HEARTBEAT = """{"ModeCode":"heart_beat"}"""
    const val REQUEST_ALL = """{"method":"get","params":{"reqPrinterPara":1}}"""

    /** Yazıcı iletisi mi (sıcaklık ya da durum alanı içerir). */
    fun isStatus(o: JSONObject): Boolean = o.has("nozzleTemp") || o.has("state") || o.has("printProgress") || o.has("bedTemp0")

    fun info(s: JSONObject, remote: Boolean = false): PrinterInfo {
        val code = PJ.num(s, "state")?.toInt() ?: 0
        val state = when (code) {
            1 -> PrintState.PRINTING
            2 -> PrintState.FINISHED
            3 -> PrintState.FAILED
            4 -> PrintState.CANCELLED
            5 -> PrintState.PAUSED
            else -> PrintState.IDLE
        }
        val err = s.optJSONObject("err")?.let { PJ.num(it, "errcode")?.toInt() }?.takeIf { it != 0 }
        return PrinterInfo(
            state = state,
            progress = PJ.num(s, "printProgress"),
            elapsedSec = PJ.num(s, "printJobTime")?.toLong()?.takeIf { state.active },
            remainingSec = PJ.num(s, "printLeftTime")?.toLong()?.takeIf { state.active },
            file = PJ.fileName(PJ.str(s, "printFileName")),
            layer = PJ.num(s, "layer")?.toInt(), totalLayers = PJ.num(s, "TotalLayer")?.toInt()?.takeIf { it > 0 },
            nozzle = PJ.num(s, "nozzleTemp"), nozzleTarget = PJ.num(s, "targetNozzleTemp"),
            bed = PJ.num(s, "bedTemp0"), bedTarget = PJ.num(s, "targetBedTemp0"),
            chamber = PJ.num(s, "boxTemp")?.takeIf { it > 0 },
            fans = buildMap {
                PJ.num(s, "modelFanPct")?.let { put(PrinterFan.PART, it.toInt()) }
                PJ.num(s, "auxiliaryFanPct")?.let { put(PrinterFan.AUX, it.toInt()) }
                PJ.num(s, "caseFanPct")?.let { put(PrinterFan.CHAMBER, it.toInt()) }
            },
            speedPct = PJ.num(s, "curFeedratePct")?.toInt(),
            light = PJ.num(s, "lightSw")?.let { it > 0 },
            error = err?.let { "E$it" },
            controls = PrinterControl.entries.toSet(),
            remote = remote,
        )
    }

    fun command(c: PrinterCommand): String {
        val p = JSONObject()
        when (c.control) {
            PrinterControl.PAUSE -> p.put("pause", 1)
            PrinterControl.RESUME -> p.put("pause", 0)
            PrinterControl.STOP -> p.put("stop", 1)
            PrinterControl.LIGHT -> p.put("lightSw", if (c.value != 0) 1 else 0)
            PrinterControl.SPEED -> p.put("setFeedratePct", c.value.coerceIn(10, 300))
            PrinterControl.NOZZLE_TEMP -> p.put("nozzleTempControl", c.value.coerceIn(0, 320))
            PrinterControl.BED_TEMP -> p.put("bedTempControl", JSONObject().put("num", 0).put("val", c.value.coerceIn(0, 120)))
        }
        return JSONObject().put("method", "set").put("params", p).toString()
    }
}
