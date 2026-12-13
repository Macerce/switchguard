package com.macerce.switchguard.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

/** 13 Ara 2026 inceleme bulgularının ve yeni özelliklerin çekirdek testleri. */
class Review1213Test {
    private lateinit var savedZone: TimeZone
    private val m = 60_000L

    @Before fun utc() { savedZone = TimeZone.getDefault(); TimeZone.setDefault(TimeZone.getTimeZone("UTC")) }
    @After fun restore() { TimeZone.setDefault(savedZone) }

    private val panel = DeviceSnapshot("d", "Panel", true, mapOf(0 to true, 1 to true), power = 105.0, channelPower = mapOf(0 to 5.0, 1 to 100.0))

    // Bulgu 2
    @Test fun lowPowerDoesNotFireOnStaleReadingWhileOffline() {
        val online = mapOf("d" to panel)
        val off = WsMessages.apply(panel, WsEvent.Update("d", false, emptyMap()))
        val offline = mapOf("d" to off)
        val a = Automation("a", "t", true, Trigger(TriggerKind.CHANNEL_POWER_LOW, "d", channel = 0, minutes = 1, watts = 20.0), AutoAction(ActionKind.ALARM))
        val e = AutomationEngine()
        e.onStates(emptyMap(), online, listOf(a), 0)
        e.onStates(online, offline, listOf(a), 30_000L)
        assertEquals(0, e.onTick(offline, listOf(a), m).size)
        assertEquals(0, e.onTick(offline, listOf(a), 5 * m).size)
        // Bağlantı döndü (5 W): süre baştan; bir dakika kesintisiz sonra yalnız bir kez.
        e.onStates(offline, online, listOf(a), 6 * m)
        assertEquals(0, e.onTick(online, listOf(a), 6 * m + 30_000).size)
        assertEquals(1, e.onTick(online, listOf(a), 7 * m).size)
        assertEquals(0, e.onTick(online, listOf(a), 8 * m).size)
    }

    // Bulgu 3
    @Test fun blockedExpiredTriggerIsNotRescheduledInThePast() {
        val online = mapOf("d" to panel)
        val b = listOf(Automation("b", "t", true, Trigger(TriggerKind.STAYED_ON, "d", minutes = 1), AutoAction(ActionKind.ALARM), window = ActiveWindow(60, 120)))
        val f = AutomationEngine()
        f.onStates(emptyMap(), online, b, 0)
        assertEquals(m, f.nextDueAt(online, b, now = m - 1))
        for (i in 0..2) {
            val t = m + 50L * i
            assertEquals(0, f.onTick(online, b, t).size)
            val due = f.nextDueAt(online, b, now = t)
            assertTrue("due=$due now=$t", due == null || due > t)
            assertEquals(60 * m, due)
        }
        // Aralık açılınca bir kez çalışır.
        assertEquals(1, f.onTick(online, b, 60 * m).size)
        assertEquals(0, f.onTick(online, b, 61 * m).size)
    }

    @Test fun blockedWithoutWindowWaitsForStateChange() {
        val other = DeviceSnapshot("o", "Other", true, mapOf(0 to false))
        val cur = mapOf("d" to panel, "o" to other)
        val b = listOf(Automation("b", "t", true, Trigger(TriggerKind.STAYED_ON, "d", minutes = 1), AutoAction(ActionKind.ALARM),
            conditions = listOf(Condition(ConditionKind.IS_ON, "o"))))
        val f = AutomationEngine()
        f.onStates(emptyMap(), cur, b, 0)
        assertEquals(0, f.onTick(cur, b, m).size)
        assertNull(f.nextDueAt(cur, b, now = m))
        val on = cur + ("o" to other.copy(switches = mapOf(0 to true)))
        assertEquals(1, f.onStates(cur, on, b, 2 * m).size)
    }

    @Test fun windowNextOpen() {
        assertEquals(60 * m, ActiveWindow(60, 120).nextOpenAfter(m))
        assertEquals(24 * 60 * m + 60 * m, ActiveWindow(60, 120).nextOpenAfter(61 * m))
    }

    // Bulgu 5
    @Test fun homeTotalUsesMainMeterEverywhere() {
        val meter = DeviceSnapshot("m", "Ana", true, emptyMap(), power = 900.0)
        val plug = DeviceSnapshot("p", "Priz", true, mapOf(0 to true), power = 200.0)
        assertEquals(900.0, HomeEnergy.livePower(listOf(meter, plug))!!, 1e-9)
        assertEquals(setOf("m"), HomeEnergy.totalIds(listOf(meter, plug)))
        // Yalnız prizler.
        assertEquals(200.0, HomeEnergy.livePower(listOf(plug))!!, 1e-9)
        assertEquals(setOf("p"), HomeEnergy.totalIds(listOf(plug)))
        // Sayaç çevrimdışı: çevrimiçi prizler.
        assertEquals(200.0, HomeEnergy.livePower(listOf(meter.copy(online = false), plug))!!, 1e-9)
        assertNull(HomeEnergy.livePower(listOf(plug.copy(online = false))))
    }

    // Bekleme panosu: saatli kural ve ek tetikleyici
    @Test fun upcomingListsClockRulesAndExtraTriggers() {
        val zone = TimeZone.getTimeZone("UTC")
        val now = Calendar.getInstance(zone).apply { clear(); set(2026, Calendar.NOVEMBER, 2, 6, 0) }.timeInMillis
        val clock = Automation("c", "Pompa", true, Trigger(TriggerKind.TIME, "", minutes = 7 * 60), AutoAction(ActionKind.TURN_ON, "d"),
            extraTriggers = listOf(Trigger(TriggerKind.TIME, "", minutes = 9 * 60)),
            conditions = listOf(Condition(ConditionKind.IS_ON, "x")))
        val list = StandbyBoard.upcoming(listOf(clock), emptyList(), emptyMap(), emptyList(), emptyMap(), null, null, now, zone = zone)
        assertEquals(listOf(now + 60 * m, now + 3 * 60 * m), list.map { it.time })
        assertTrue(list.all { it.kind == StandbyBoard.UpcomingKind.CLOCK && it.planned })
    }

    // Kural provası
    @Test fun rehearsalShowsTimelineConditionsAndConflicts() {
        val pump = DeviceSnapshot("p", "Pompa", true, mapOf(0 to false))
        val gate = DeviceSnapshot("g", "Kapı", true, mapOf(0 to true))
        val devices = mapOf("p" to pump, "g" to gate)
        val rule = Automation("r", "Sulama", true, Trigger(TriggerKind.TIME, "", minutes = 7 * 60), AutoAction(ActionKind.TURN_ON, "p"),
            conditions = listOf(Condition(ConditionKind.IS_ON, "g")),
            extraActions = listOf(AutoAction(ActionKind.TURN_OFF, "p", waitMinutes = 20)))
        val other = Automation("o", "Gece", true, Trigger(TriggerKind.TIME, "", minutes = 22 * 60), AutoAction(ActionKind.TURN_OFF, "p"))
        val at = 7 * 60 * m
        val r = RuleRehearsal.run(rule, devices, at, listOf(rule, other))
        assertTrue(r.runs)
        assertEquals(listOf(at, at + 20 * m), r.steps.map { it.at })
        assertEquals(listOf("o"), r.conflicts.map { it.rule.id })
        val closed = RuleRehearsal.run(rule, devices + ("g" to gate.copy(switches = mapOf(0 to false))), at)
        assertFalse(closed.runs)
        assertEquals(listOf(false), closed.verdict.conds)
    }

    // Komut takibi: iptal kaydı metne ve JSON'a yansır
    @Test fun cancelledAutoSwitchRoundTrips() {
        val a = EventArgs.AutoSwitch("Kural", 0, false, true, error = "4002", retrying = false, attempt = 2, cancelled = true)
        assertEquals(a, EventArgs.parse(a.toJson()))
        val s = EventStrings(
            ChangeLabels("ON", "OFF", "ONLINE", "OFFLINE") { n, c -> "$n (Ch $c)" },
            shortDrop = { it }, test = "", automationFired = { "Automation $it" }, deviceMissing = "",
            automationFailed = { t, e -> "$t — $e" }, powerStale = { it },
            monitorGap = { _, _ -> "" }, monitorBlind = { "" }, monitorRestored = { _, _ -> "" },
            alarmDismissed = { _, _ -> "" }, reminder = { _, _, _ -> "" }, escalation = { _, _, _ -> "" },
            automationCancelled = { "$it [iptal]" },
        )
        assertTrue(a.render("Pompa", s).endsWith("[iptal]"))
    }
}
