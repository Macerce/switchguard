package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BusyGuardTest {
    private val pump = DeviceSnapshot("p", "Pump", online = true, switches = mapOf(0 to true, 1 to false))
    private val lamp = DeviceSnapshot("l", "Lamp", online = true, switches = mapOf(0 to true))
    private val byId = listOf(pump, lamp).associateBy { it.id }
    private val group = DeviceGroup("g", "Garden", listOf(GroupMember("p", 0), GroupMember("l", 0)))
    private val cycle = Cycle("c", "Pool", targets = listOf(CycleTarget("p", 0)), steps = listOf(CycleStep(60, mapOf("p/0" to true))))
    private fun run(id: String, at: Long = 100) = id to CycleRun(id, at, manual = true, step = 0, round = 0, stepEndsAt = at + 60_000)

    private fun work(cycles: List<Cycle> = listOf(cycle), runs: Map<String, CycleRun> = mapOf(run("c")),
        rules: List<Automation> = emptyList(), scripts: List<ScriptRunner.Run> = emptyList()) =
        BusyGuard.running(cycles, runs, rules, scripts, emptyList(), listOf(group))

    private fun ask(id: String, ch: Int?, on: Boolean, off: Set<String> = emptySet(), keep: Set<String> = emptySet(), w: Map<String, List<BusyGuard.Work>> = work()) =
        BusyGuard.ask(id, ch, on, w, off, keep, listOf(group), byId)

    @Test
    fun onlyARunningCycleCounts() {
        assertEquals(setOf("p/0"), work().keys)
        assertTrue(work(runs = emptyMap()).isEmpty())
    }

    @Test
    fun asksBothWaysOnlyOnTheBusyChannel() {
        assertEquals(listOf("Pool"), ask("p", 0, false))
        assertEquals(listOf("Pool"), ask("p", 0, true))
        assertTrue(ask("p", 1, true).isEmpty())
        assertEquals(listOf("Pool"), ask("p", null, true))
        assertTrue(ask("l", 0, false).isEmpty())
        assertTrue("ayar kapalı", ask("p", 0, false, off = setOf("p")).isEmpty())
    }

    @Test
    fun groupAsksOnlyForMembersItWouldChange() {
        assertEquals(listOf("Pool"), ask(group.deviceId, 0, false))
        assertTrue("zaten açık", ask(group.deviceId, 0, true).isEmpty())
        assertTrue("korunan üye değişmeyecek", ask(group.deviceId, 0, false, keep = setOf("p")).isEmpty())
    }

    @Test
    fun protectedDeviceIsKeptFromOthersButNotFromItsOwnCycle() {
        assertNull("koruma kapalı", BusyGuard.kept("p", 0, work(), emptySet()))
        assertEquals("Pool", BusyGuard.kept("p", 0, work(), setOf("p"))?.name)
        assertNull(BusyGuard.kept("p", 1, work(), setOf("p")))
        assertNull(BusyGuard.kept("p", 0, work(), setOf("p"), source = "c"))
    }

    @Test
    fun ofTwoCyclesTheFirstStartedKeepsTheDevice() {
        val second = cycle.copy(id = "d", name = "Garden", targets = listOf(CycleTarget(group.deviceId, 0)))
        val w = work(listOf(cycle, second), mapOf(run("c", 100), run("d", 200)))
        assertEquals("Pool", BusyGuard.kept("p", 0, w, setOf("p"), source = "d", before = 200)?.name)
        assertNull(BusyGuard.kept("p", 0, w, setOf("p"), source = "c", before = 100))
        assertEquals("grup döngüsü üyelerine yayılır", listOf("Garden"), w.getValue("l/0").map { it.name })
    }

    @Test
    fun groupButtonTurnsTheOthersBackOnWhileAProtectedMemberStaysOn() {
        val lampOff = byId + ("l" to lamp.copy(switches = mapOf(0 to false)))
        assertEquals("lamba kapatılabilir", false, BusyGuard.groupTarget(group, false, work(), setOf("p"), byId))
        assertEquals("yalnız korunan açık: diğerleri açılır", true, BusyGuard.groupTarget(group, false, work(), setOf("p"), lampOff))
        assertEquals("koruma yoksa kapatır", false, BusyGuard.groupTarget(group, false, work(), emptySet(), lampOff))
    }

    @Test
    fun ruleCountsWhileItsStepsAreRunning() {
        val rule = Automation(id = "r", name = "Irrigation", enabled = true, trigger = Trigger(TriggerKind.TURNED_ON, "l", 0),
            action = AutoAction(ActionKind.TURN_ON, "p", 1))
        fun script(queued: Boolean) = ScriptRunner.Run("x", "r", emptyList(), startedAt = 5, queued = queued)
        assertEquals("Irrigation", work(runs = emptyMap(), rules = listOf(rule), scripts = listOf(script(false))).getValue("p/1").single().name)
        assertTrue("sırada bekleyen", work(runs = emptyMap(), rules = listOf(rule), scripts = listOf(script(true))).isEmpty())
        assertTrue("etkin ama çalışmıyor", work(runs = emptyMap(), rules = listOf(rule)).isEmpty())
    }
}
