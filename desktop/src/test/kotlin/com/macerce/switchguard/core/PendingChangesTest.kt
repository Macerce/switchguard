package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PendingChangesTest {
    private val spm = DeviceSnapshot(id = "spm", name = "SPM", online = true, switches = mapOf(0 to true, 1 to false, 2 to false, 3 to false))
    private val targets = listOf(0, 1, 2).map { CycleTarget("spm", it) }

    private fun run(c: Cycle, step: Int = 0, endsAt: Long = 60_000) =
        mapOf(c.id to CycleRun(c.id, 0, manual = true, step = step, round = 0, stepEndsAt = endsAt))

    @Test fun chaseGivesEachChannelItsOwnTime() {
        val (steps, repeat, end) = CycleEngine.Presets.chase(targets, 60, 0)
        val c = Cycle("c", "Sıra", targets = targets, steps = steps, repeat = repeat, end = end)
        val out = PendingChanges.computeChannels(emptyList(), null, emptyList(), listOf(c), run(c), emptyList(), mapOf("spm" to spm), now = 1_000)
        // 1. adım (kanal 0 açık) 60 sn'de biter: 0 kapanır, 1 açılır; 2 ise 120 sn'de açılır.
        assertEquals(60_000L, out["spm/0"]!!.change.at)
        assertEquals(false, out["spm/0"]!!.change.on)
        assertEquals(60_000L, out["spm/1"]!!.change.at)
        assertEquals(true, out["spm/1"]!!.change.on)
        assertEquals(120_000L, out["spm/2"]!!.change.at)
        // Döngüde olmayan kanal 3'e süre yazılmaz.
        assertNull(out["spm/3"])
    }

    @Test fun finiteCycleEndsAtFinish() {
        val (steps, repeat, end) = CycleEngine.Presets.chase(targets, 60, 1)
        val c = Cycle("c", "Sıra", targets = targets, steps = steps, repeat = repeat, end = end)
        val dev = spm.copy(switches = mapOf(0 to false, 1 to false, 2 to true, 3 to false))
        val out = PendingChanges.computeChannels(emptyList(), null, emptyList(), listOf(c), run(c, step = 2, endsAt = 50_000), emptyList(), mapOf("spm" to dev), now = 1_000)
        assertEquals(50_000L, out["spm/2"]!!.change.at)
        assertEquals(false, out["spm/2"]!!.change.on)
        assertNull(out["spm/0"])
        // Cihaz özeti en yakını verir.
        val byDevice = PendingChanges.compute(emptyList(), null, emptyList(), listOf(c), run(c, step = 2, endsAt = 50_000), emptyList(), mapOf("spm" to dev), now = 1_000)
        assertEquals(2, byDevice["spm"]!!.channel)
    }
}
