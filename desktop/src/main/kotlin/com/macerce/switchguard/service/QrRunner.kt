package com.macerce.switchguard.service

import com.macerce.switchguard.R
import com.macerce.switchguard.core.AccessDevice
import com.macerce.switchguard.core.AccessKind
import com.macerce.switchguard.core.Cycle
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.QrCommand
import com.macerce.switchguard.core.QrCommand.Kind
import com.macerce.switchguard.core.QrCommand.Op
import com.macerce.switchguard.core.Scene
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.get

/**
 * QR komutunun hedefini bulur ve ne yapacağını anlatır (masaüstünde yalnız kod üretilir; okutup çalıştırma telefonda).
 * Telefondaki QrRunner'ın çalıştırma dışı kısmı. Hedef önce kimliğiyle, yoksa adıyla
 * (tek eşleşme, büyük/küçük harf yok sayılır) aranır: başka telefonda/hesapta üretilmiş kod da çalışabilsin.
 */
object QrRunner {

    data class Target(
        val command: QrCommand.Command,
        val device: DeviceSnapshot? = null,
        val scene: Scene? = null,
        val cycle: Cycle? = null,
        val access: AccessDevice? = null,
        val rule: com.macerce.switchguard.core.Automation? = null,
    ) {
        val found: Boolean get() = command.kind == Kind.PRESENCE || device != null || scene != null || cycle != null || access != null || rule != null
    }

    fun resolve(store: Store, c: QrCommand.Command): Target {
        fun <T> pick(list: List<T>, id: (T) -> String, name: (T) -> String): T? =
            list.firstOrNull { id(it) == c.id }
                ?: c.name.trim().takeIf { it.isNotEmpty() }?.let { n -> list.filter { name(it).trim().equals(n, ignoreCase = true) }.singleOrNull() }
        return when (c.kind) {
            Kind.DEVICE -> {
                // Ad, kanallı cihazda "Cihaz · Kanal" olarak yazılmış olabilir: yalnız cihaz adı da denenir.
                val all = store.snapshotsWithGroups
                val d = pick(all, { it.id }, { it.name })
                    ?: c.name.substringBefore(" · ").takeIf { it != c.name }?.let { n -> all.filter { it.name.trim().equals(n.trim(), true) }.singleOrNull() }
                Target(c, device = d)
            }
            Kind.SCENE -> Target(c, scene = pick(store.scenes, { it.id }, { it.name }))
            Kind.CYCLE -> Target(c, cycle = pick(store.cycles, { it.id }, { it.name }))
            Kind.ACCESS -> Target(c, access = pick(store.accessDevices, { it.id }, { it.name }))
            Kind.RULE -> Target(c, rule = pick(store.automations, { it.id }, { it.name }))
            Kind.PRESENCE -> Target(c)
        }
    }

    /** Hedefin bu telefondaki adı (kanallı cihazda kanal adıyla). */
    fun targetName(context: Any?, t: Target): String {
        val res = com.macerce.switchguard.ui.DesktopResources
        val c = t.command
        return when {
            t.device != null -> {
                val d = t.device
                if (d.isMultiChannel) {
                    val ch = Store.get(context).channelNames[d.id]?.get(c.channel)
                    "${d.name} · ${ch ?: res.getString(R.string.qr_channel_n, c.channel + 1)}"
                } else d.name
            }
            t.scene != null -> t.scene.name
            t.cycle != null -> t.cycle.name
            t.access != null -> t.access.name
            t.rule != null -> t.rule.name
            c.kind == Kind.PRESENCE -> res.getString(R.string.qr_kind_presence)
            else -> c.name.ifEmpty { "?" }
        }
    }

    /** İşlemin kısa adı: "Aç", "Kapat", "Parlaklık %40", "Sahneyi çalıştır" ... */
    fun opLabel(context: Any?, c: QrCommand.Command, access: AccessDevice? = null): String {
        val res = com.macerce.switchguard.ui.DesktopResources
        val shutter = access?.kind == AccessKind.SHUTTER
        return when (c.kind) {
            Kind.SCENE -> res.getString(R.string.qr_op_scene)
            Kind.RULE -> res.getString(when (c.op) { Op.RUN -> R.string.qr_op_run; Op.ON -> R.string.qr_op_enable; Op.OFF -> R.string.qr_op_disable; else -> R.string.qr_op_enable_toggle })
            Kind.PRESENCE -> res.getString(when (c.op) { Op.ON -> R.string.qr_op_away; Op.OFF -> R.string.qr_op_home; else -> R.string.qr_op_presence_toggle })
            Kind.CYCLE -> res.getString(when (c.op) { Op.ON -> R.string.qr_op_start; Op.OFF -> R.string.qr_op_stop; else -> R.string.qr_op_start_stop })
            Kind.ACCESS -> when (c.op) {
                Op.LEVEL -> res.getString(R.string.qr_op_position, c.value)
                Op.STOP -> res.getString(R.string.qr_op_stop)
                Op.OFF -> res.getString(R.string.qr_op_close)
                Op.TOGGLE, Op.RUN -> res.getString(R.string.qr_op_trigger)
                Op.ON -> res.getString(if (shutter || access?.kind == AccessKind.GARAGE_DOOR) R.string.qr_op_open else R.string.qr_op_unlock)
            }
            Kind.DEVICE -> when (c.op) {
                Op.ON -> res.getString(R.string.qr_op_on)
                Op.OFF -> res.getString(R.string.qr_op_off)
                Op.TOGGLE -> res.getString(R.string.qr_op_toggle)
                Op.LEVEL -> res.getString(R.string.qr_op_level, c.value)
                Op.STOP -> res.getString(R.string.qr_op_stop)
                Op.RUN -> res.getString(R.string.qr_op_toggle)
            }
        }
    }
}
