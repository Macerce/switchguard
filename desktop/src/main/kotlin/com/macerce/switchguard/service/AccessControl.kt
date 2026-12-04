package com.macerce.switchguard.service

import com.macerce.switchguard.api.Context
import com.macerce.switchguard.ui.get
import com.macerce.switchguard.core.AccessDevice
import com.macerce.switchguard.core.AccessKind
import com.macerce.switchguard.core.AccessLogic
import com.macerce.switchguard.core.RelayRef
import com.macerce.switchguard.data.Store
import com.macerce.switchguard.ui.Actions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Kilit, garaj kapısı ve panjur komutlarını yürütür: darbe (röle aç → bekle → kapat), panjurda kilitli iki röle
 * (asla ikisi birden açık değil) ve süreyle konum tahmini. Uygulama genelinde tek kapsam: ekrandan çıkılsa da
 * darbe biter. Kapatma adımı iptal edilemez (röle açık kalmasın).
 */
object AccessControl {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private data class Run(val job: Job, val up: Boolean, val from: Int, val startedAt: Long)
    private val runs = ConcurrentHashMap<String, Run>()
    private val _changes = MutableStateFlow(0)
    /** Hareket/konum değişince artar (arayüz yeniden çizilsin). */
    val changes: StateFlow<Int> = _changes

    fun isMoving(id: String) = runs.containsKey(id)
    fun movingUp(id: String): Boolean? = runs[id]?.up

    fun position(context: Context, a: AccessDevice): Int {
        val run = runs[a.id] ?: return Store.get(context).accessPos[a.id] ?: 0
        return AccessLogic.positionAfter(run.from, run.up, System.currentTimeMillis() - run.startedAt, a.travelSec)
    }

    private suspend fun set(context: Context, r: RelayRef, on: Boolean): Result<Unit> {
        val d = Store.get(context).snapshots.firstOrNull { it.id == r.deviceId } ?: return Result.failure(IllegalStateException(r.deviceId))
        return Actions.setSwitch(context, d, r.channel, on)
    }

    /** Darbe: röleyi açar, [AccessDevice.pulseSec] sonra kapatır (0 ise cihaz kendisi kapatır). */
    private suspend fun pulse(context: Context, r: RelayRef, sec: Float): Result<Unit> {
        val res = set(context, r, true)
        if (res.isFailure || sec <= 0f) return res
        delay((sec * 1000).toLong())
        return withContext(NonCancellable) { set(context, r, false) }
    }

    /** Kilidi aç / kapıyı tetikle. Garajda [open]=false ise ayrı kapat rölesi (yoksa aynı darbe). */
    fun trigger(context: Context, a: AccessDevice, open: Boolean = true, onResult: (Result<Unit>) -> Unit = {}) {
        val relay = (if (!open && a.close != null) a.close else a.open) ?: return onResult(Result.failure(IllegalStateException("relay")))
        scope.launch {
            runs[a.id]?.job?.cancel()
            val job = launch { onResult(pulse(context, relay, a.pulseSec)) }
            runs[a.id] = Run(job, open, 0, System.currentTimeMillis())
            _changes.value++
            job.join()
            runs.remove(a.id)
            _changes.value++
        }
    }

    /** Panjuru [to] konumuna götürür (0 kapalı, 100 açık); hareket varsa önce durur. */
    fun moveTo(context: Context, a: AccessDevice, to: Int, onResult: (Result<Unit>) -> Unit = {}) {
        if (a.kind != AccessKind.SHUTTER) return
        scope.launch {
            val from = stopNow(context, a)
            val plan = AccessLogic.plan(from, to.coerceIn(0, 100), a.travelSec) ?: return@launch
            val on = (if (plan.up) a.open else a.close) ?: return@launch onResult(Result.failure(IllegalStateException("relay")))
            val other = if (plan.up) a.close else a.open
            // Karşı röle önce kapanır: motorun iki yönü aynı anda beslenmesin.
            other?.let { set(context, it, false); delay(300) }
            val res = set(context, on, true)
            onResult(res)
            if (res.isFailure) return@launch
            val job = launch {
                try { delay((plan.seconds * 1000).toLong()) } finally {
                    withContext(NonCancellable) { set(context, on, false) }
                }
            }
            runs[a.id] = Run(job, plan.up, from, System.currentTimeMillis())
            _changes.value++
            job.join()
            if (runs[a.id]?.job == job) {
                runs.remove(a.id)
                savePos(context, a.id, to.coerceIn(0, 100))
            }
        }
    }

    /** Hareketi durdurur; durduğu yerin tahmini konumunu döner ve saklar. */
    private suspend fun stopNow(context: Context, a: AccessDevice): Int {
        val run = runs.remove(a.id)
        if (run == null) return Store.get(context).accessPos[a.id] ?: 0
        val pos = AccessLogic.positionAfter(run.from, run.up, System.currentTimeMillis() - run.startedAt, a.travelSec)
        run.job.cancel()
        run.job.join()
        savePos(context, a.id, pos)
        return pos
    }

    fun stop(context: Context, a: AccessDevice) {
        scope.launch {
            stopNow(context, a)
            // Güvenlik: iki röle de kapalı.
            a.relays.forEach { set(context, it, false) }
        }
    }

    private fun savePos(context: Context, id: String, pos: Int) {
        val store = Store.get(context)
        store.accessPos = store.accessPos + (id to pos)
        _changes.value++
    }
}
