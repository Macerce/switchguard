package com.macerce.switchguard.core

/**
 * eWeLink bulutu güç ölçümünü (POWR3/POWR316, S40, SPM, DualR3…) yalnızca istenince (uiActive) ve kısa süre gönderir;
 * istenmezse kartta ve kural motorunda son değer donar (11 Ara 2026, POWR316: sunucuya yük verildi, ana ekranda
 * 6 W'ta kaldı; cihaz sayfası açıkken 5 → 79 W saniyeler içinde geldi). Gücü okuyan her etkin kural için istek yenilenmeli.
 */
object LivePower {
    /** eWeLink cihazından son gerçek güç ölçümünün geldiği an (bulut ya da yerel ağ). Süreç içinde tutulur. */
    private val seenAt = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** Bundan eski ölçüm "donmuş" sayılır: istek 90 sn'de bir yenilenir, veri birkaç saniyede bir gelir. */
    const val FRESH_MS = 3 * 60_000L

    fun seen(deviceId: String, now: Long = System.currentTimeMillis()) { seenAt[deviceId] = now }

    /** Güç gösterilebilir mi: eWeLink dışındaki cihazlar gücü kendiliğinden bildirir; eWeLink'te son ölçüm taze olmalı. */
    fun isFresh(d: DeviceSnapshot, now: Long = System.currentTimeMillis()): Boolean =
        d.cloud != Cloud.EWELINK || seenAt[d.id]?.let { now - it < FRESH_MS } == true

    /**
     * Gücü canlı istenmesi gereken eWeLink cihazları: kanal gücü düştü (kanal açıkken), güç üstüne çıktı / altına
     * indi tetikleyicileri ve güç koşulları (cihazın en az bir kanalı açıkken; kapalı cihazın gücü zaten 0), ayrıca
     * [shown]: widget'ta gösterilen güç ölçerler.
     */
    fun watched(automations: List<Automation>, devices: Map<String, DeviceSnapshot>, shown: Set<String> = emptySet()): List<DeviceSnapshot> {
        fun ewelink(id: String) = devices[id]?.takeIf { it.cloud == Cloud.EWELINK && it.online }
        fun anyOn(d: DeviceSnapshot) = d.switches.values.any { it }
        val out = LinkedHashMap<String, DeviceSnapshot>()
        for (a in automations) {
            if (!a.enabled) continue
            for (t in a.allTriggers) {
                val d = ewelink(t.deviceId) ?: continue
                val need = when {
                    t.kind.usesChannelPower -> d.switches[t.channel] == true
                    t.kind == TriggerKind.POWER_ABOVE || t.kind == TriggerKind.POWER_BELOW -> anyOn(d)
                    else -> false
                }
                if (need) out[d.id] = d
            }
            for (c in a.conditions) {
                if (c.kind != ConditionKind.POWER_ABOVE && c.kind != ConditionKind.POWER_BELOW) continue
                val d = ewelink(c.deviceId) ?: continue
                if (anyOn(d)) out[d.id] = d
            }
        }
        // Widget'ta (ya da açık ekranda) gösterilen güç ölçerler.
        for (id in shown) {
            val d = ewelink(id) ?: continue
            if (anyOn(d) && (d.power != null || d.channelPower.isNotEmpty())) out[d.id] = d
        }
        return out.values.toList()
    }
}
