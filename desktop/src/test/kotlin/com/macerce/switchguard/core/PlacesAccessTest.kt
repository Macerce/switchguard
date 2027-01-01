package com.macerce.switchguard.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacesAccessTest {
    // ---- Mekânlar ----

    @Test fun siteJsonRoundTrip() {
        val s = Site("s1", "Ev", SiteKind.HOME,
            rooms = listOf(PlanRoom("a1", 0f, 0f, 4f, 3f, RoomStyle.TILE)),
            doors = listOf(PlanDoor(2f, 0f, false, 1.2f)),
            pins = listOf(PlanPin("dev1", 1.5f, 1.5f), PlanPin("cam:x", 3f, 2f)))
        val back = Site.listFromJson(Site.listToJson(listOf(s)))
        assertEquals(listOf(s), back)
    }

    @Test fun roomsSnapToGridAndMinimumSize() {
        val s = Site("s", "x").putRoom(PlanRoom("a", 0.3f, 1.26f, 0.2f, 3.7f))
        val r = s.room("a")!!
        assertEquals(0.5f, r.x); assertEquals(1.5f, r.y); assertEquals(Site.MIN_SIZE, r.w); assertEquals(3.5f, r.h)
    }

    @Test fun doorTogglesOnNearestWall() {
        val s = Site("s", "x").putRoom(PlanRoom("a", 0f, 0f, 4f, 4f))
        val withDoor = s.toggleDoorNear(2f, 0.2f)
        assertEquals(1, withDoor.doors.size)
        val d = withDoor.doors[0]
        assertFalse(d.vertical); assertEquals(0f, d.y); assertEquals(2f, d.x)
        assertTrue(withDoor.toggleDoorNear(2f, 0.1f).doors.isEmpty())
        // Duvardan uzak dokunuş kapı eklemez.
        assertTrue(s.toggleDoorNear(2f, 2f).doors.isEmpty())
    }

    @Test fun removingRoomDropsItsPinsAndPruneDropsDeletedAreas() {
        val s = Site("s", "x").putRoom(PlanRoom("a", 0f, 0f, 4f, 4f)).putRoom(PlanRoom("b", 4f, 0f, 4f, 4f))
            .putPin("d1", 1f, 1f).putPin("d2", 5f, 1f)
        val r = s.removeRoom("a")
        assertEquals(listOf("d2"), r.pins.map { it.deviceId })
        assertEquals(listOf("b"), Site.prune(listOf(s), setOf("b"))[0].areaIds)
    }

    @Test fun rotateFourTimesIsIdentity() {
        val s = Site("s", "x", rooms = listOf(PlanRoom("a", 0f, 0f, 6f, 4f), PlanRoom("b", 6f, 0f, 2f, 4f)),
            doors = listOf(PlanDoor(6f, 2f, true)), pins = listOf(PlanPin("d", 1f, 1f)))
        val once = s.rotated()
        assertEquals(4f, once.room("a")!!.w); assertEquals(6f, once.room("a")!!.h)
        assertTrue(once.doors[0].vertical.not())
        assertEquals(s, s.rotated().rotated().rotated().rotated())
    }

    @Test fun templatesBuildAreasWithoutOverlap() {
        for (t in listOf(SiteTemplates.HOME, SiteTemplates.WORK)) {
            var n = 0
            val (site, cats) = SiteTemplates.build(t, Site("s", "x"), { it }, { "id${n++}" })
            assertEquals(t.rooms.size, cats.size)
            assertEquals(t.rooms.size, site.rooms.size)
            for (a in site.rooms) for (b in site.rooms) if (a !== b) {
                val ov = overlap(a.x, a.right, b.x, b.right) * overlap(a.y, a.bottom, b.y, b.bottom)
                assertEquals("${a.areaId}/${b.areaId}", 0f, ov)
            }
            assertTrue(site.doors.isNotEmpty())
        }
    }

    @Test fun styleGuessFromName() {
        assertEquals(RoomStyle.GRASS, Site.styleFor("Arka bahçe"))
        assertEquals(RoomStyle.PAVED, Site.styleFor("Otopark"))
        assertEquals(RoomStyle.CONCRETE, Site.styleFor("Depo"))
        assertEquals(RoomStyle.TILE, Site.styleFor("Kitchen"))
        assertEquals(RoomStyle.ROOM, Site.styleFor("Ali'nin odası"))
    }

    // ---- Kapı / panjur ----

    @Test fun shutterPlanAndPosition() {
        assertNull(AccessLogic.plan(50, 50, 20))
        val up = AccessLogic.plan(0, 50, 20)!!
        assertTrue(up.up); assertEquals(10f, up.seconds, 0.01f)
        // Uca giderken %10 fazla çalışır.
        assertEquals(20f * 0.5f + 2f, AccessLogic.plan(50, 0, 20)!!.seconds, 0.01f)
        assertEquals(75, AccessLogic.positionAfter(50, true, 5_000, 20))
        assertEquals(0, AccessLogic.positionAfter(10, false, 60_000, 20))
    }

    @Test fun accessStateFromSensorAndOffline() {
        val a = AccessDevice("g", "Garaj", AccessKind.GARAGE_DOOR, RelayRef("r1"), sensor = "s1")
        val relay = DeviceSnapshot("r1", "R", true, mapOf(0 to false))
        val open = DeviceSnapshot("s1", "S", true, emptyMap(), sensors = mapOf(SensorKind.DOOR to 1.0))
        assertEquals(AccessState.OPEN, AccessLogic.state(a, mapOf("r1" to relay, "s1" to open), false))
        assertEquals(AccessState.CLOSED, AccessLogic.state(a, mapOf("r1" to relay, "s1" to open.copy(sensors = mapOf(SensorKind.DOOR to 0.0))), false))
        assertEquals(AccessState.OFFLINE, AccessLogic.state(a, mapOf("r1" to relay.copy(online = false)), false))
        assertEquals(AccessState.MOVING, AccessLogic.state(a, mapOf("r1" to relay), true))
        assertEquals(listOf(a), AccessDevice.listFromJson(AccessDevice.listToJson(listOf(a))))
    }
}
