package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowRuleTest {
    private fun roundTrip(spec: FollowSpec) {
        val a = FollowRule.build(spec, "r1", "A → B")
        assertEquals(spec, FollowRule.parse(a))
        // Kayıt/okuma sonrası da tanınmalı.
        val back = Automation.listFromJson(Automation.listToJson(listOf(a))).single()
        assertEquals(spec, FollowRule.parse(back))
    }

    @Test fun shapesRoundTrip() {
        roundTrip(FollowSpec("a", 0, "b", 1))
        roundTrip(FollowSpec("a", 0, "b", 0, offSeconds = 300))
        roundTrip(FollowSpec("a", 0, "b", 0, off = FollowOff.AFTER_ON, offSeconds = 600))
        roundTrip(FollowSpec("a", 0, "b", 0, off = FollowOff.NEVER))
        roundTrip(FollowSpec("a", 0, "b", 0, turnOn = false, offSeconds = 60))
    }

    @Test fun ordinaryRuleNotFollow() {
        val a = Automation("x", "x", true, Trigger(TriggerKind.TURNED_ON, "a"), AutoAction(ActionKind.TURN_ON, "b"),
            conditions = listOf(Condition(ConditionKind.DARK, "")))
        assertNull(FollowRule.parse(a))
    }

    @Test fun pendingFromScriptDelay() {
        val spec = FollowSpec("a", 0, "b", 0, off = FollowOff.AFTER_ON, offSeconds = 600)
        val a = FollowRule.build(spec, "r1", "Takip")
        // TURN_ON yapıldı, DELAY adımında bekliyor.
        val run = ScriptRunner.Run("run", "r1", listOf(ScriptRunner.Frame('r', 1, waited = true)), 0, resumeAt = 10_000)
        val dev = DeviceSnapshot(id = "b", name = "B", online = true, switches = mapOf(0 to true))
        val out = PendingChanges.compute(listOf(a), null, listOf(run), emptyList(), emptyMap(), emptyList(), mapOf("b" to dev), now = 1_000)
        val c = out["b"]!!
        assertEquals(10_000L, c.at)
        assertTrue(!c.on)
    }
}
