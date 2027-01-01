package com.macerce.switchguard.api

import com.macerce.switchguard.core.LockMediaRef
import com.macerce.switchguard.core.TuyaLockCapabilities
import com.macerce.switchguard.core.TuyaMediaCrypto
import com.macerce.switchguard.core.TuyaSpec
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

/**
 * Kilit API akışları sahte Tuya sunucusuyla (yerel taşıyıcı): gerçek kilide hiçbir istek gitmez.
 * Sunucu, istenen yöntem + yola göre yanıt verir ya da [TuyaException] atar (gerçek istemcinin check() davranışı).
 */
class TuyaLockApiTest {
    private class FakeTuya(val routes: (String, String, String?) -> JSONObject) : TuyaTransport {
        val calls = mutableListOf<Triple<String, String, String?>>()
        override fun call(method: String, path: String, body: String?): JSONObject {
            calls += Triple(method, path, body)
            return routes(method, path, body)
        }
    }

    private fun ok(result: Any) = JSONObject().put("success", true).put("result", result)
    private fun fail(code: Int, msg: String): Nothing = throw TuyaException(code, msg)

    @Test fun unlockUsesTicketThenOpenDoor() {
        val fake = FakeTuya { m, p, _ ->
            when ("$m $p") {
                "POST /v1.0/devices/L1/door-lock/password-ticket" -> ok(JSONObject().put("ticket_id", "T-1").put("expire_time", 300))
                "POST /v1.1/devices/L1/door-lock/password-free/open-door" -> ok(true)
                else -> fail(1108, "uri path invalid")
            }
        }
        TuyaLockApi(fake).unlock("L1")
        assertEquals(listOf("/v1.0/devices/L1/door-lock/password-ticket", "/v1.1/devices/L1/door-lock/password-free/open-door"), fake.calls.map { it.second })
        assertEquals("{}", fake.calls[0].third)
        assertEquals("T-1", JSONObject(fake.calls[1].third!!).getString("ticket_id"))
    }

    @Test fun unlockFallsBackOnPathInvalid() {
        val fake = FakeTuya { m, p, _ ->
            when ("$m $p") {
                "POST /v1.0/devices/L1/door-lock/password-ticket" -> ok(JSONObject().put("ticket_id", "T-2"))
                "POST /v1.0/devices/L1/door-lock/password-free/open-door" -> ok(true)
                else -> fail(1108, "uri path invalid")
            }
        }
        TuyaLockApi(fake).unlock("L1")
        assertEquals("/v1.0/devices/L1/door-lock/password-free/open-door", fake.calls.last().second)
        assertEquals(3, fake.calls.size)
    }

    @Test fun notSubscribedBecomesLockServiceError() {
        for (code in listOf(28841101, 28841106)) {
            val fake = FakeTuya { _, _, _ -> fail(code, "This API is not subscribed") }
            try {
                TuyaLockApi(fake).unlock("L1")
                fail("expected TuyaLockServiceException")
            } catch (e: TuyaLockServiceException) {
                assertEquals(code, e.code)
            }
            // Bilet alınamadıysa açma isteği hiç gönderilmez.
            assertEquals(1, fake.calls.size)
        }
    }

    @Test fun offlineLockIsReportedAsAsleep() {
        val fake = FakeTuya { _, p, _ ->
            if (p.endsWith("password-ticket")) ok(JSONObject().put("ticket_id", "T")) else fail(2001, "device is offline")
        }
        try {
            TuyaLockApi(fake).unlock("L1"); fail("expected asleep")
        } catch (e: TuyaLockAsleepException) {
            assertEquals(2001, e.code)
        }
    }

    @Test fun lockTriesDoorOperateCloseThenFallsBackToDp() {
        fun capsOf(vararg writable: String) = TuyaLockCapabilities.of(
            TuyaSpec(category = "jtmspro", functions = writable.associateWith { com.macerce.switchguard.core.TuyaFunction(it, "Boolean") }), "jtmspro",
        )
        // 1) remoteUnlock aktif + servis açık: önce smart-lock door-operate (open=false) ile kilitler.
        val smartCalls = mutableListOf<Pair<String, String?>>()
        val smartApi = TuyaLockApi(FakeTuya { m, p, body ->
            smartCalls += "$m $p" to body
            when ("$m $p") {
                "POST /v1.0/smart-lock/devices/L1/password-ticket" -> ok(JSONObject().put("ticket_id", "TK-1"))
                "POST /v1.0/smart-lock/devices/L1/password-free/door-operate" -> ok(true)
                else -> fail(1108, "unexpected $p")
            }
        })
        assertEquals(TuyaLockApi.DOOR_OPERATE_CLOSE, smartApi.lock("L1", capsOf("manual_lock")))
        assertEquals("TK-1", JSONObject(smartCalls[1].second!!).getString("ticket_id"))
        assertFalse(JSONObject(smartCalls[1].second!!).getBoolean("open"))

        // 2) Servis/yol yoksa (1108) DP önceliğine düşer: enforce_lock_up > manual_lock > lock_motor_state.
        val sent = mutableListOf<String>()
        val dpApi = TuyaLockApi(FakeTuya { _, p, body ->
            if (p.contains("/commands")) {
                sent += body!!
                ok(true)
            } else fail(1108, "uri path invalid")
        })
        assertEquals("enforce_lock_up", dpApi.lock("L1", capsOf("manual_lock", "enforce_lock_up", "lock_motor_state")))
        assertEquals("manual_lock", dpApi.lock("L1", capsOf("manual_lock", "lock_motor_state")))
        assertEquals("lock_motor_state", dpApi.lock("L1", capsOf("lock_motor_state")))
        assertEquals("""{"commands":[{"code":"enforce_lock_up","value":true}]}""", sent[0])
        assertEquals("""{"commands":[{"code":"manual_lock","value":true}]}""", sent[1])
        assertEquals("""{"commands":[{"code":"lock_motor_state","value":false}]}""", sent[2])
        try {
            dpApi.lock("L1", capsOf("photo_again")); fail("no lock code")
        } catch (e: TuyaException) {
            assertEquals(3, sent.size)
        }

        // 3) Kilit uykudaysa DP'ye düşmeden TuyaLockAsleepException yükseltir.
        val asleepApi = TuyaLockApi(FakeTuya { _, _, _ -> fail(2001, "device is offline") })
        try {
            asleepApi.lock("L1", capsOf("manual_lock")); fail("expected asleep")
        } catch (e: TuyaLockAsleepException) {
            assertEquals(2001, e.code)
        }
    }

    @Test fun liveStreamAllocatesHlsAndMapsErrors() {
        val okApi = TuyaLockApi(FakeTuya { m, p, body ->
            assertEquals("POST", m)
            assertEquals("/v1.0/devices/L1/stream/actions/allocate", p)
            assertEquals("hls", JSONObject(body!!).getString("type"))
            ok(JSONObject().put("url", "https://stream.invalid/live.m3u8"))
        })
        assertEquals("https://stream.invalid/live.m3u8", okApi.liveStreamUrl("L1"))

        val unsub = TuyaLockApi(FakeTuya { _, _, _ -> fail(28841101, "No permissions. This API is not subscribed.") })
        try { unsub.liveStreamUrl("L1"); fail("expected service") } catch (_: TuyaLockServiceException) {}

        val unsup = TuyaLockApi(FakeTuya { _, _, _ -> fail(2009, "not support this device") })
        try { unsup.liveStreamUrl("L1"); fail("expected unsupported") } catch (_: TuyaLockUnsupportedException) {}

        // 1109 "param is illegal" uyku değil normal hata/yedek olarak sınıflanmalı.
        val illegal = TuyaLockApi.classify(TuyaException(1109, "param is illegal ,please check it"))
        assertFalse(illegal is TuyaLockAsleepException)
    }

    @Test fun historyUsesCanonicalSortedQueryAndFallsBackOn501() {
        val paths = mutableListOf<String>()
        val api = TuyaLockApi(FakeTuya { _, p, _ ->
            paths += p
            when {
                p.contains("/door-lock/open-logs") -> fail(501, "request fail with unkown error")
                p.startsWith("/v2.0/cloud/thing/L1/report-logs") -> ok(JSONObject("""{"logs":[]}"""))
                p.startsWith("/v1.0/devices/L1/logs") -> ok(JSONObject("""{"logs":[{"code":"manual_lock","value":"true","event_time":1700000000000}]}"""))
                else -> fail(1108, "x")
            }
        })
        val r = api.history("L1", from = 100L, to = 200L, size = 10)
        assertFalse(r.lockService)
        assertEquals(1, r.records.size)
        assertEquals("/v1.1/devices/L1/door-lock/open-logs?end_time=200&page_no=1&page_size=10&start_time=100", paths[0])
        assertTrue(paths[1].startsWith("/v2.0/cloud/thing/L1/report-logs?codes="))
        assertEquals("/v1.0/devices/L1/logs?end_time=200&size=10&start_time=100&type=7", paths[2])
    }

    @Test fun specificationFallsBackToModelWhenNoFunctions() {
        val fake = FakeTuya { _, p, _ ->
            when (p) {
                "/v1.0/iot-03/devices/L1/specification" ->
                    JSONObject("""{"success":true,"result":{"category":"videolock","functions":[],"status":[{"code":"lock_motor_state","type":"Boolean","values":"{}"}]}}""")
                "/v2.0/cloud/thing/L1/model" -> ok(JSONObject().put("model",
                    """{"services":[{"properties":[{"code":"photo_again","accessMode":"rw","typeSpec":{"type":"bool"}}]}]}"""))
                else -> fail(1108, "x")
            }
        }
        val (spec, caps) = TuyaLockApi(fake).capabilities("L1", "videolock")
        assertEquals("videolock", spec.category)
        assertTrue(caps.photo)
        assertTrue("lock_motor_state" in spec.status)
    }

    @Test fun historyFallsBackToReportLogsWhenServiceMissing() {
        val fake = FakeTuya { _, p, _ ->
            when {
                p.contains("/door-lock/open-logs") -> fail(28841101, "This API is not subscribed")
                p.startsWith("/v2.0/cloud/thing/L1/report-logs") ->
                    JSONObject("""{"success":true,"result":{"logs":[{"code":"unlock_fingerprint","value":"1","event_time":1700000000000}]}}""")
                p.startsWith("/v1.0/devices/L1/logs") ->
                    JSONObject("""{"success":true,"result":{"logs":[{"code":"alarm_lock","value":"wrong_finger","event_time":1700000500000}]}}""")
                else -> fail(1108, "x")
            }
        }
        val r = TuyaLockApi(fake).history("L1", 1, 2)
        assertFalse(r.lockService)
        assertEquals(listOf("alarm_lock", "unlock_fingerprint"), r.records.map { it.code })
        assertTrue(fake.calls.none { it.second.contains("alarm-logs") })
    }

    @Test fun historyUsesLockServiceWhenAvailable() {
        val fake = FakeTuya { _, p, _ ->
            when {
                p.contains("/door-lock/open-logs") -> JSONObject("""{"success":true,"result":{"logs":[{"status":{"code":"unlock_card","value":"3"},"update_time":1700000000000}]}}""")
                p.contains("/door-lock/alarm-logs") -> JSONObject("""{"success":true,"result":{"records":[{"status":{"code":"alarm_lock","value":"pry"},"update_time":1700000100000}]}}""")
                else -> fail(1108, "x")
            }
        }
        val r = TuyaLockApi(fake).history("L1", 1, 2)
        assertTrue(r.lockService)
        assertEquals(listOf("alarm_lock", "unlock_card"), r.records.map { it.code })
    }

    @Test fun latestCaptureDownloadsAndDecrypts() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 0xFF.toByte(), 0xD9.toByte())
        val key = "abcdefghijklmnop"
        val enc = TuyaMediaCrypto.encrypt(jpeg, key, ByteArray(16) { 3 })
        val fake = FakeTuya { _, p, _ ->
            if (p.startsWith("/v1.0/devices/L1/door-lock/latest/media/url")) ok(JSONObject().put("file_url", "https://example.invalid/img").put("file_key", key))
            else fail(1108, "x")
        }
        val downloads = mutableListOf<String>()
        val api = TuyaLockApi(fake) { url -> downloads += url; enc }
        val cap = api.latestCapture("L1")!!
        assertArrayEquals(jpeg, api.image(cap.files.single()))
        assertEquals(listOf("https://example.invalid/img"), downloads)
        assertEquals(null, api.image(LockMediaRef(bucket = "b", path = "/p")))
    }

    @Test fun latestCaptureWithoutServiceSurfacesSubscriptionError() {
        val fake = FakeTuya { _, _, _ -> fail(28841101, "This API is not subscribed") }
        try {
            TuyaLockApi(fake).latestCapture("L1"); fail("expected service error")
        } catch (_: TuyaLockServiceException) {
        }
    }

    @Test fun tempPasswordEncryptsPinWithTicketKey() {
        val secret = "0123456789abcdef0123456789abcdef"
        val original = "K1K2K3K4K5K6K7K8".toByteArray()
        val enc = Cipher.getInstance("AES/ECB/PKCS5Padding").apply { init(Cipher.ENCRYPT_MODE, SecretKeySpec(secret.toByteArray(), "AES")) }
            .doFinal(original).joinToString("") { "%02x".format(it) }
        var body: JSONObject? = null
        val fake = FakeTuya { m, p, b ->
            when ("$m $p") {
                "POST /v1.0/devices/L1/door-lock/password-ticket" -> ok(JSONObject().put("ticket_id", "T-9").put("ticket_key", enc))
                "POST /v1.0/devices/L1/door-lock/temp-password" -> { body = JSONObject(b!!); ok(JSONObject().put("id", 77)) }
                else -> fail(1108, "x")
            }
        }
        val id = TuyaLockApi(fake, secret).createTempPassword("L1", "Misafir", "123456", 1_000_000L, 4_600_000L)
        assertEquals("77", id)
        val sent = body!!
        assertEquals("T-9", sent.getString("ticket_id"))
        assertEquals(1000L, sent.getLong("effective_time"))
        assertEquals(4600L, sent.getLong("invalid_time"))
        val pin = Cipher.getInstance("AES/ECB/PKCS5Padding").apply { init(Cipher.DECRYPT_MODE, SecretKeySpec(original, "AES")) }
            .doFinal(TuyaLockApi.hex(sent.getString("password")))
        assertEquals("123456", String(pin))
    }

    @Test fun dynamicPasswordAndTempList() {
        val fake = FakeTuya { m, p, _ ->
            when {
                p.endsWith("/dynamic-password") -> ok(JSONObject().put("dynamic_password", "48213907"))
                p.contains("/temp-passwords?") -> JSONObject("""{"success":true,"result":[{"id":5,"name":"Kurye","effective_time":1700000000,"invalid_time":1700086400,"phase":2}]}""")
                m == "DELETE" && p.endsWith("/temp-passwords/5") -> ok(true)
                else -> fail(1108, "x")
            }
        }
        val api = TuyaLockApi(fake)
        assertEquals("48213907", api.dynamicPassword("L1"))
        val list = api.tempPasswords("L1")
        assertEquals("5", list.single().id)
        assertEquals(1_700_000_000_000L, list.single().effective)
        api.deleteTempPassword("L1", "5")
        assertEquals("DELETE", fake.calls.last().first)
    }
}
