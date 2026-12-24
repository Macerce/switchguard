package com.macerce.switchguard.service

import android.content.Context
import com.macerce.switchguard.R
import com.macerce.switchguard.core.AccessDevice
import com.macerce.switchguard.core.AccessKind
import com.macerce.switchguard.core.AppLanguage
import com.macerce.switchguard.core.Cycle
import com.macerce.switchguard.core.DeviceSnapshot
import com.macerce.switchguard.core.QrCommand
import com.macerce.switchguard.core.QrCommand.Kind
import com.macerce.switchguard.core.QrCommand.Op
import com.macerce.switchguard.core.Scene
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.Actions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * QR komutunu bu telefondaki hedefe bağlar, ne yapacağını anlatır ve çalıştırır. Hedef önce kimliğiyle, yoksa adıyla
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
    fun targetName(context: Context, t: Target): String {
        val res = AppLanguage.wrap(context)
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
    fun opLabel(context: Context, c: QrCommand.Command, access: AccessDevice? = null): String {
        val res = AppLanguage.wrap(context)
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

    /** Kritik işlem: cihazda "kapatmadan önce sor" açıksa, döngü/kural sürüyorsa ya da kilit/kapı açılacaksa imzalı kodda da sorulur. */
    fun critical(context: Context, store: Store, t: Target): Boolean {
        val d = t.device
        if (d != null) {
            val on = when (t.command.op) { Op.ON, Op.LEVEL -> true; Op.OFF -> false; else -> !(d.switches[t.command.channel] ?: false) }
            return store.needsConfirm(d.id, on) || com.macerce.switchguard.data.BusyState.ask(context, d.id, t.command.channel, on).isNotEmpty()
        }
        val a = t.access ?: return false
        return a.kind == AccessKind.DOOR_LOCK || a.kind == AccessKind.GATE
    }

    /** Çalıştırır; kullanıcıya gösterilecek tek satırlık sonucu döner. */
    suspend fun run(context: Context, t: Target): String = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val res = AppLanguage.wrap(app)
        val store = Store.get(app)
        val c = t.command
        val by = res.getString(R.string.qr_source)
        val name = targetName(app, t)
        val done = { res.getString(R.string.qr_done, name, opLabel(app, c, t.access)) }
        val fail = { e: Throwable? -> res.getString(R.string.qr_failed, name, e?.message.orEmpty()) }
        if (!t.found) return@withContext res.getString(R.string.qr_not_found, c.name.ifEmpty { "?" })
        when (c.kind) {
            Kind.PRESENCE -> {
                val away = when (c.op) { Op.ON -> true; Op.OFF -> false; else -> !store.awayMode }
                Actions.setAway(app, away, by)
                res.getString(if (away) R.string.presence_away else R.string.presence_home)
            }
            Kind.SCENE -> {
                val (ok, failed) = Actions.runScene(app, t.scene!!, by)
                res.getString(R.string.scene_ran, t.scene.name, ok, failed)
            }
            Kind.CYCLE -> {
                val running = t.cycle!!.id in store.cycleRuns.keys
                val start = when (c.op) { Op.ON -> true; Op.OFF -> false; else -> !running }
                MonitorService.cycle(app, t.cycle.id, start)
                res.getString(if (start) R.string.chat_cycle_started else R.string.chat_cycle_stopped, t.cycle.name)
            }
            Kind.RULE -> {
                val r = t.rule!!
                if (c.op == Op.RUN) {
                    MonitorService.runRule(app, r.id)
                    res.getString(R.string.rule_run_now_done, r.name)
                } else {
                    val enable = when (c.op) { Op.ON -> true; Op.OFF -> false; else -> !r.enabled }
                    store.saveAutomation(r.copy(enabled = enable))
                    res.getString(if (enable) R.string.qr_rule_enabled else R.string.qr_rule_disabled, r.name)
                }
            }
            Kind.ACCESS -> {
                val a = t.access!!
                val result = kotlinx.coroutines.CompletableDeferred<Result<Unit>>()
                when (c.op) {
                    Op.STOP -> { AccessControl.stop(app, a); result.complete(Result.success(Unit)) }
                    Op.LEVEL -> AccessControl.moveTo(app, a, c.value) { result.complete(it) }
                    Op.ON -> if (a.kind == AccessKind.SHUTTER) AccessControl.moveTo(app, a, 100) { result.complete(it) }
                        else AccessControl.trigger(app, a, open = true) { result.complete(it) }
                    Op.OFF -> if (a.kind == AccessKind.SHUTTER) AccessControl.moveTo(app, a, 0) { result.complete(it) }
                        else AccessControl.trigger(app, a, open = false) { result.complete(it) }
                    Op.TOGGLE, Op.RUN -> AccessControl.trigger(app, a, open = true) { result.complete(it) }
                }
                // Panjur zaten hedefteyse moveTo geri çağırmaz: kısa beklemeden sonra başarılı say.
                val r = kotlinx.coroutines.withTimeoutOrNull(15_000) { result.await() } ?: Result.success(Unit)
                if (r.isSuccess) done() else fail(r.exceptionOrNull())
            }
            Kind.DEVICE -> {
                val d = t.device!!
                if (!d.online) return@withContext res.getString(R.string.qr_offline, name)
                val r = when (c.op) {
                    Op.LEVEL -> if (d.dimmable) Actions.setLevel(app, d, c.value) else Actions.setSwitch(app, d, c.channel, c.value > 0)
                    Op.ON -> Actions.setSwitch(app, d, c.channel, true)
                    Op.OFF, Op.STOP -> Actions.setSwitch(app, d, c.channel, false)
                    Op.TOGGLE, Op.RUN -> Actions.setSwitch(app, d, c.channel, !(d.switches[c.channel] ?: false))
                }
                if (r.isSuccess) done() else fail(r.exceptionOrNull())
            }
        }
    }
}
