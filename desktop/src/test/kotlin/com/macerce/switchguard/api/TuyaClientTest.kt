package com.macerce.switchguard.api

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

class TuyaClientTest {
    @Before fun setUp() {
        TuyaClient.clearCache()
    }

    @After fun tearDown() {
        TuyaClient.clearCache()
    }

    @Test fun discoversSharedHomeDevicesAcrossTwoLinkedAccounts() {
        val calls = mutableListOf<String>()
        val extra = TuyaClient.fetchSharedDevices(
            accessId = "cid1",
            region = "eu",
            primaryIds = setOf("plug1"),
            firstPrimaryId = "plug1",
            discoverShared = true,
            remainingCapacity = 199,
            now = 1_000_000L,
        ) { path ->
            calls += path
            when (path) {
                "/v2.0/cloud/space/child" -> JSONObject("""{"success":true,"result":{"data":[289626202,292846109]}}""")
                "/v1.0/homes/289626202/members" -> JSONObject(
                    """{"success":true,"result":[{"uid":"u1","owner":true},{"uid":"familyMember","owner":false}]}""",
                )
                "/v1.0/homes/292846109/members" -> JSONObject(
                    """{"success":true,"result":[{"uid":"u2","owner":true}]}""",
                )
                "/v1.0/users/u1/devices" -> JSONObject(
                    """{"success":true,"result":[{"id":"plug1","name":"Akıllı Priz"}]}""",
                )
                "/v1.0/users/u2/devices" -> JSONObject(
                    """{"success":true,"result":[{"id":"lock1","name":"SmartLock_Test","product_id":"pidlock0001","online":false}]}""",
                )
                else -> error("unexpected path: $path")
            }
        }

        assertEquals(listOf("lock1"), extra.map { it.getString("id") })
        assertTrue(TuyaClient.isSharedDevice("lock1"))
        assertFalse(TuyaClient.isSharedDevice("plug1"))
        assertFalse(TuyaClient.isSharedDevice("familyMember"))
        assertFalse("/v1.0/users/familyMember/devices" in calls)
    }

    @Test fun usesCachedSharedUidsWithinTtlAndZeroCallsWhenNone() {
        TuyaClient.fetchSharedDevices(
            accessId = "cid1",
            region = "eu",
            primaryIds = setOf("plug1"),
            firstPrimaryId = "plug1",
            discoverShared = true,
            remainingCapacity = 199,
            now = 1_000_000L,
        ) { path ->
            when (path) {
                "/v2.0/cloud/space/child" -> JSONObject("""{"success":true,"result":{"data":[289626202,292846109]}}""")
                "/v1.0/homes/289626202/members" -> JSONObject("""{"success":true,"result":[{"uid":"u1","owner":true}]}""")
                "/v1.0/homes/292846109/members" -> JSONObject("""{"success":true,"result":[{"uid":"u2","owner":true}]}""")
                "/v1.0/users/u1/devices" -> JSONObject("""{"success":true,"result":[{"id":"plug1"}]}""")
                "/v1.0/users/u2/devices" -> JSONObject("""{"success":true,"result":[{"id":"lock1","name":"SmartLock_Test"}]}""")
                else -> error("unexpected path: $path")
            }
        }

        val cachedCalls = mutableListOf<String>()
        val extra = TuyaClient.fetchSharedDevices(
            accessId = "cid1",
            region = "eu",
            primaryIds = setOf("plug1"),
            firstPrimaryId = "plug1",
            discoverShared = false,
            remainingCapacity = 199,
            now = 1_060_000L,
        ) { path ->
            cachedCalls += path
            when (path) {
                "/v1.0/users/u2/devices" -> JSONObject("""{"success":true,"result":[{"id":"lock1","name":"SmartLock_Test"}]}""")
                else -> error("unexpected path on cached sync: $path")
            }
        }
        assertEquals(listOf("/v1.0/users/u2/devices"), cachedCalls)
        assertEquals(listOf("lock1"), extra.map { it.getString("id") })
        assertTrue(TuyaClient.isSharedDevice("lock1"))

        TuyaClient.clearCache()
        TuyaClient.fetchSharedDevices(
            accessId = "cid2",
            region = "eu",
            primaryIds = setOf("plug1"),
            firstPrimaryId = "plug1",
            discoverShared = true,
            remainingCapacity = 199,
            now = 2_000_000L,
        ) { path ->
            when (path) {
                "/v2.0/cloud/space/child" -> JSONObject("""{"success":true,"result":{"data":[289626202]}}""")
                "/v1.0/homes/289626202/members" -> JSONObject("""{"success":true,"result":[{"uid":"u1","owner":true}]}""")
                "/v1.0/users/u1/devices" -> JSONObject("""{"success":true,"result":[{"id":"plug1"}]}""")
                else -> error("unexpected path: $path")
            }
        }

        val zeroCalls = mutableListOf<String>()
        val emptyExtra = TuyaClient.fetchSharedDevices(
            accessId = "cid2",
            region = "eu",
            primaryIds = setOf("plug1"),
            firstPrimaryId = "plug1",
            discoverShared = false,
            remainingCapacity = 199,
            now = 2_060_000L,
        ) { path ->
            zeroCalls += path
            error("expected zero calls, got $path")
        }
        assertTrue(zeroCalls.isEmpty())
        assertTrue(emptyExtra.isEmpty())
        assertFalse(TuyaClient.isSharedDevice("plug1"))
    }

    @Test fun discoverSharedTrueAndTtlExpiryTriggerRediscovery() {
        var includeSecondSpace = false
        val resolver: (String) -> JSONObject = { path ->
            when (path) {
                "/v2.0/cloud/space/child" ->
                    if (includeSecondSpace) JSONObject("""{"success":true,"result":{"data":[289626202,292846109]}}""")
                    else JSONObject("""{"success":true,"result":{"data":[289626202]}}""")
                "/v1.0/homes/289626202/members" -> JSONObject("""{"success":true,"result":[{"uid":"u1","owner":true}]}""")
                "/v1.0/homes/292846109/members" -> JSONObject("""{"success":true,"result":[{"uid":"u2","owner":true}]}""")
                "/v1.0/users/u1/devices" -> JSONObject("""{"success":true,"result":[{"id":"plug1"}]}""")
                "/v1.0/users/u2/devices" -> JSONObject("""{"success":true,"result":[{"id":"lock1"}]}""")
                else -> error("unexpected path: $path")
            }
        }

        val t0 = 1_000_000L
        assertTrue(TuyaClient.fetchSharedDevices("cid1", "eu", setOf("plug1"), "plug1", true, 199, t0, resolver).isEmpty())

        includeSecondSpace = true
        // discoverShared = false within TTL uses cached empty list
        assertTrue(TuyaClient.fetchSharedDevices("cid1", "eu", setOf("plug1"), "plug1", false, 199, t0 + 300_000L, resolver).isEmpty())
        // discoverShared = true forces rediscovery
        val forced = TuyaClient.fetchSharedDevices("cid1", "eu", setOf("plug1"), "plug1", true, 199, t0 + 300_000L, resolver)
        assertEquals(listOf("lock1"), forced.map { it.getString("id") })

        // Re-seed empty cache and verify TTL expiry (6h) triggers rediscovery even when discoverShared = false
        TuyaClient.clearCache()
        includeSecondSpace = false
        assertTrue(TuyaClient.fetchSharedDevices("cid1", "eu", setOf("plug1"), "plug1", true, 199, t0, resolver).isEmpty())
        includeSecondSpace = true
        val expired = TuyaClient.fetchSharedDevices(
            "cid1",
            "eu",
            setOf("plug1"),
            "plug1",
            false,
            199,
            t0 + 6L * 60 * 60 * 1000,
            resolver,
        )
        assertEquals(listOf("lock1"), expired.map { it.getString("id") })
    }

    @Test fun fallsBackToPrimaryDeviceUidOnPermissionDeny() {
        val extra = TuyaClient.fetchSharedDevices(
            accessId = "cid1",
            region = "eu",
            primaryIds = setOf("plug1"),
            firstPrimaryId = "plug1",
            discoverShared = true,
            remainingCapacity = 199,
            now = 1_000_000L,
        ) { path ->
            when (path) {
                "/v2.0/cloud/space/child" -> throw TuyaException(1106, "permission deny")
                "/v1.0/devices/plug1" -> JSONObject("""{"success":true,"result":{"uid":"u1"}}""")
                "/v1.0/users/u1/devices" -> JSONObject("""{"success":true,"result":[{"id":"plug1"},{"id":"lock1"}]}""")
                else -> error("unexpected path: $path")
            }
        }
        assertEquals(listOf("lock1"), extra.map { it.getString("id") })
        assertTrue(TuyaClient.isSharedDevice("lock1"))

        val cached = TuyaClient.fetchSharedDevices(
            accessId = "cid1",
            region = "eu",
            primaryIds = setOf("plug1"),
            firstPrimaryId = "plug1",
            discoverShared = false,
            remainingCapacity = 199,
            now = 1_060_000L,
        ) { path ->
            when (path) {
                "/v1.0/users/u1/devices" -> JSONObject("""{"success":true,"result":[{"id":"plug1"},{"id":"lock1"}]}""")
                else -> error("unexpected path on cached fallback: $path")
            }
        }
        assertEquals(listOf("lock1"), cached.map { it.getString("id") })
    }

    @Test fun transientIoErrorDoesNotPoisonCache() {
        var healthy = false
        val resolver: (String) -> JSONObject = { path ->
            if (!healthy) throw IOException("timeout")
            when (path) {
                "/v2.0/cloud/space/child" -> JSONObject("""{"success":true,"result":{"data":[289626202,292846109]}}""")
                "/v1.0/homes/289626202/members" -> JSONObject("""{"success":true,"result":[{"uid":"u1","owner":true}]}""")
                "/v1.0/homes/292846109/members" -> JSONObject("""{"success":true,"result":[{"uid":"u2","owner":true}]}""")
                "/v1.0/users/u1/devices" -> JSONObject("""{"success":true,"result":[{"id":"plug1"}]}""")
                "/v1.0/users/u2/devices" -> JSONObject("""{"success":true,"result":[{"id":"lock1"}]}""")
                else -> error("unexpected path: $path")
            }
        }

        val failed = TuyaClient.fetchSharedDevices("cid1", "eu", setOf("plug1"), "plug1", true, 199, 1_000_000L, resolver)
        assertTrue(failed.isEmpty())

        healthy = true
        val recovered = TuyaClient.fetchSharedDevices("cid1", "eu", setOf("plug1"), "plug1", false, 199, 1_060_000L, resolver)
        assertEquals(listOf("lock1"), recovered.map { it.getString("id") })
        assertTrue(TuyaClient.isSharedDevice("lock1"))
    }
}
