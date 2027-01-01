package com.macerce.switchguard.core

/**
 * Süren iş koruması: bir cihazda döngü ya da kural o an çalışıyorsa elle aç/kapa önce sorulur ([ask]) ve istenirse
 * toplu işlemler (grup, alan, sahne, "hepsi") cihaza dokunmaz ([kept]). Yalnız gerçekten süren işler sayılır:
 * başlamış döngüler ve adımları süren kurallar; tetiklenmeyi bekleyenler değil. Saf; veriler dışarıdan verilir.
 */
object BusyGuard {
    /** Süren iş: [sourceId] = döngünün ya da kuralın kimliği, [since] = başladığı an. */
    data class Work(val sourceId: String, val name: String, val since: Long)

    /** Toplu işlemin dokunmadığı kanal ve onu tutan iş. */
    data class Kept(val device: DeviceSnapshot, val channel: Int, val work: Work)

    /** Kanal anahtarı ("cihaz/kanal") → o kanalda süren işler. */
    fun running(
        cycles: List<Cycle>, cycleRuns: Map<String, CycleRun>,
        automations: List<Automation>, scriptRuns: List<ScriptRunner.Run>,
        scenes: List<Scene>, groups: List<DeviceGroup>,
    ): Map<String, List<Work>> {
        if (cycleRuns.isEmpty() && scriptRuns.isEmpty()) return emptyMap()
        val groupById = groups.associateBy { it.deviceId }
        val out = mutableMapOf<String, MutableList<Work>>()
        fun add(deviceId: String, channel: Int, work: Work) {
            val g = groupById[deviceId]
            if (g != null) return g.members.forEach { add(it.deviceId, it.channel, work) }
            val list = out.getOrPut("$deviceId/$channel") { mutableListOf() }
            if (list.none { it.sourceId == work.sourceId }) list += work
        }
        for (c in cycles) {
            val run = cycleRuns[c.id] ?: continue
            c.targets.forEach { add(it.deviceId, it.channel, Work(c.id, c.name, run.startedAt)) }
        }
        for (run in scriptRuns) {
            if (run.queued) continue
            val base = Automation.baseId(run.automationId)
            val a = automations.firstOrNull { it.id == run.automationId } ?: automations.firstOrNull { Automation.baseId(it.id) == base } ?: continue
            val work = Work(base, a.name, run.startedAt)
            for (x in a.flatActions) when (x.kind) {
                ActionKind.TURN_ON, ActionKind.TURN_OFF, ActionKind.TOGGLE -> add(x.deviceId, x.channel, work)
                ActionKind.RUN_SCENE -> scenes.firstOrNull { it.id == x.deviceId }?.actions?.forEach { add(it.deviceId, it.channel, work) }
                else -> Unit
            }
        }
        return out
    }

    /**
     * Elle aç/kapa sorulacaksa süren işlerin adları, sorulmayacaksa boş. [channel] null = cihazın herhangi bir kanalı.
     * Grupta yalnız gerçekten değişecek ve toplu işlemden korunmayan üyeler sayılır.
     */
    fun ask(
        deviceId: String, channel: Int?, on: Boolean, work: Map<String, List<Work>>, askOff: Set<String>, keep: Set<String>,
        groups: List<DeviceGroup>, byId: Map<String, DeviceSnapshot>,
    ): List<String> {
        if (work.isEmpty()) return emptyList()
        val found = if (DeviceGroup.isGroup(deviceId)) {
            groups.firstOrNull { it.deviceId == deviceId }?.targets(byId, on).orEmpty()
                .filter { (d, ch) -> d.id !in askOff && kept(d.id, ch, work, keep) == null }
                .flatMap { (d, ch) -> work["${d.id}/$ch"].orEmpty() }
        } else if (deviceId in askOff) emptyList()
        else if (channel != null) work["$deviceId/$channel"].orEmpty()
        else work.filterKeys { it.substringBeforeLast('/') == deviceId }.values.flatten()
        return found.map { it.name }.distinct()
    }

    /**
     * Grup düğmesinin göndereceği durum. Korunan üye açık kaldığı için grup hep "açık" görünür; kapatılacak başka üye
     * kalmadıysa düğme diğerlerini açar ([wanted] false iken). Böylece korunan cihaz çalışırken grup kilitlenmez.
     */
    fun groupTarget(group: DeviceGroup, wanted: Boolean, work: Map<String, List<Work>>, keep: Set<String>, byId: Map<String, DeviceSnapshot>): Boolean {
        fun free(on: Boolean) = group.targets(byId, on).any { (d, ch) -> kept(d.id, ch, work, keep) == null }
        return if (!wanted && !free(false) && free(true)) true else wanted
    }

    /**
     * Toplu işlem bu kanala dokunmayacaksa onu tutan iş. [source] = işlemi yapan döngü/kural: kendi cihazını kendinden
     * korumaz. [before]: yalnız bu andan önce başlamış işler korur (iki döngü birbirini kilitlemesin, ilk başlayan sürer).
     */
    fun kept(
        deviceId: String, channel: Int, work: Map<String, List<Work>>, keep: Set<String>,
        source: String? = null, before: Long = Long.MAX_VALUE,
    ): Work? = if (deviceId !in keep) null else work["$deviceId/$channel"]?.firstOrNull { it.sourceId != source && it.since < before }
}
