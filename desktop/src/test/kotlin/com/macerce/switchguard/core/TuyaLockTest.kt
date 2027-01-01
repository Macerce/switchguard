package com.macerce.switchguard.core

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tuya akıllı kilit: ürün tanımı tarama, durum, sahte alarm koruması, geçmiş, fotoğraf çözme (tüm veriler uydurma). */
class TuyaLockTest {

    private fun fn(code: String, type: String, values: String = "{}") =
        JSONObject().put("code", code).put("type", type).put("values", values)

    private fun spec(category: String, functions: List<JSONObject>, status: List<JSONObject>) = TuyaSpec.parse(
        JSONObject().put("result", JSONObject().put("category", category).put("functions", JSONArray(functions)).put("status", JSONArray(status))),
    )

    /** Kameralı jtmspro: fotoğraf, fotoğraf modu, otomatik kilit, ses; kilitleme manual_lock. */
    private val jtmsproCamera = spec(
        "jtmspro",
        listOf(
            fn("photo_again", "Boolean"),
            fn("photo_mode", "Enum", """{"range":["close","power_save","standard","security"]}"""),
            fn("automatic_lock", "Boolean"),
            fn("auto_lock_time", "Integer", """{"unit":"s","min":1,"max":1800,"scale":0,"step":1}"""),
            fn("beep_volume", "Enum", """{"range":["mute","low","normal","high"]}"""),
            fn("manual_lock", "Boolean"),
            fn("remote_no_dp_key", "Raw"),
        ),
        listOf(
            fn("unlock_fingerprint", "Integer"), fn("unlock_password", "Integer"), fn("unlock_card", "Integer"),
            fn("unlock_face", "Integer"), fn("alarm_lock", "Enum"), fn("hijack", "Boolean"), fn("doorbell", "Boolean"),
            fn("residual_electricity", "Integer"), fn("lock_motor_state", "Boolean"), fn("initiative_message", "Raw"),
            fn("unlock_request", "Integer"), fn("closed_opened", "Enum"),
        ),
    )

    @Test fun cameraJtmsproCapabilities() {
        val c = TuyaLockCapabilities.of(jtmsproCamera, "jtmspro")
        assertTrue(c.remoteUnlock)
        assertTrue(c.photo)
        assertTrue(c.media)
        assertTrue(c.unlockRequest)
        assertEquals("manual_lock", c.lockCode)
        assertEquals(listOf("automatic_lock", "auto_lock_time", "photo_mode", "beep_volume"), c.settings.map { it.code })
        assertEquals(listOf("unlock_fingerprint", "unlock_password", "unlock_card", "unlock_face"), c.unlockMethods)
        val time = c.settings.first { it.code == "auto_lock_time" }
        assertEquals(1L, time.min); assertEquals(1800L, time.max); assertEquals("s", time.unit)
        assertEquals(listOf("mute", "low", "normal", "high"), c.settings.first { it.code == "beep_volume" }.range)
    }

    @Test fun videolockPrefersEnforceLockUp() {
        val s = spec(
            "videolock",
            listOf(fn("enforce_lock_up", "Boolean"), fn("manual_lock", "Boolean"), fn("video_request_realtime", "Enum", """{"range":["start","stop"]}""")),
            listOf(fn("lock_motor_state", "Boolean"), fn("initiative_message", "Raw")),
        )
        val c = TuyaLockCapabilities.of(s, "videolock")
        assertEquals("enforce_lock_up", c.lockCode)
        assertTrue(c.videoRequest)
        assertTrue(c.liveVideo)
        assertTrue(c.media)
        assertFalse(c.photo)
    }

    @Test fun liveVideoDetectedWithoutVideoRequestRealtime() {
        val wbrl = spec(
            "videolock",
            listOf(fn("manual_lock", "Boolean"), fn("automatic_lock", "Boolean")),
            listOf(fn("lock_motor_state", "Boolean"), fn("initiative_message", "Raw")),
        )
        val cw = TuyaLockCapabilities.of(wbrl, "videolock")
        assertTrue(cw.liveVideo)
        assertTrue(cw.remoteUnlock)
        assertFalse(cw.photo)

        val h12 = spec("jtmspro", listOf(fn("manual_lock", "Boolean")), listOf(fn("lock_motor_state", "Boolean")))
        assertFalse(TuyaLockCapabilities.of(h12, "jtmspro").liveVideo)
    }

    /** H12-ER / H13-ER: kamerasız; fotoğraf düğmesi çıkmaz, kilitleme yazılabilir lock_motor_state. */
    @Test fun cameralessLockHasNoPhoto() {
        val s = spec(
            "jtmspro",
            listOf(fn("lock_motor_state", "Boolean"), fn("automatic_lock", "Boolean")),
            listOf(fn("lock_motor_state", "Boolean"), fn("unlock_fingerprint", "Integer"), fn("battery_state", "Enum")),
        )
        val c = TuyaLockCapabilities.of(s, "jtmspro")
        assertFalse(c.photo)
        assertFalse(c.media)
        assertEquals("lock_motor_state", c.lockCode)
        assertEquals(listOf("automatic_lock"), c.settings.map { it.code })
    }

    /** DLOCK: zil sesi seçici (sound_mode) otomatik çıkar; status-only lock_motor_state kilitleme sayılmaz. */
    @Test fun dlockSoundModeAndReadOnlyMotor() {
        val s = spec(
            "ms",
            listOf(fn("sound_mode", "Enum", """{"range":["ringtone_0","ringtone_1","ringtone_2","ringtone_3","ringtone_4","ringtone_5"]}""")),
            listOf(fn("lock_motor_state", "Boolean"), fn("unlock_app", "Integer")),
        )
        val c = TuyaLockCapabilities.of(s, "ms")
        assertNull(c.lockCode)
        assertEquals(listOf("sound_mode"), c.settings.map { it.code })
        assertEquals(6, c.settings.single().range.size)
        assertTrue(c.remoteUnlock)
    }

    @Test fun thingsModelFillsMissingFunctions() {
        val model = JSONObject().put("result", JSONObject().put("model", JSONObject().put("services", JSONArray().put(
            JSONObject().put("properties", JSONArray()
                .put(JSONObject().put("code", "automatic_lock").put("accessMode", "rw").put("typeSpec", JSONObject().put("type", "bool")))
                .put(JSONObject().put("code", "residual_electricity").put("accessMode", "ro")
                    .put("typeSpec", JSONObject().put("type", "value").put("min", 0).put("max", 100))))),
        ).toString()))
        val m = TuyaSpec.fromModel(model)
        assertTrue(m.writable("automatic_lock"))
        assertTrue(m.functions.getValue("automatic_lock").isBoolean)
        assertFalse(m.writable("residual_electricity"))
        assertEquals(100L, m.status.getValue("residual_electricity").max)
        val merged = TuyaSpec(category = "jtmspro").merge(m)
        assertEquals("jtmspro", merged.category)
        assertTrue(merged.writable("automatic_lock"))
    }

    @Test fun specRoundTripsThroughStoreJson() {
        val back = TuyaSpec.parse(jtmsproCamera.toJson())!!
        assertEquals(jtmsproCamera.functions.keys, back.functions.keys)
        assertEquals(jtmsproCamera.functions["auto_lock_time"], back.functions["auto_lock_time"])
        assertEquals(TuyaLockCapabilities.of(jtmsproCamera, "jtmspro"), TuyaLockCapabilities.of(back, "jtmspro"))
    }

    @Test fun snapshotBuildsLockStateWithoutLastMethodOnFirstLoad() {
        val d = TuyaParser.snapshot(
            JSONObject("""{"id":"lockdev0002","name":"Ön Kapı","category":"jtmspro","online":true}"""),
            JSONArray("""[{"code":"lock_motor_state","value":false},{"code":"unlock_fingerprint","value":3},
                {"code":"residual_electricity","value":64},{"code":"closed_opened","value":"closed"},{"code":"alarm_lock","value":"stay_alarm"}]"""),
            emptyMap(),
        )
        val lock = d.lock!!
        assertEquals("jtmspro", d.category)
        assertEquals(false, lock.unlocked)
        assertEquals(false, lock.doorOpen)
        assertEquals(64, lock.battery)
        assertNull(lock.lastMethod)
        assertTrue(TuyaLock.isLock(d))
        assertEquals(DeviceKind.DOOR, DeviceKinds.of(d))

        // Canlı açılış: yöntem ve zaman kaydedilir.
        val after = TuyaParser.apply(d, mapOf("unlock_fingerprint" to 3, "lock_motor_state" to true), emptyMap(), now = 5_000L)
        assertEquals("unlock_fingerprint", after.lock!!.lastMethod)
        assertEquals(5_000L, after.lock!!.lastMethodAt)
        assertEquals(true, after.lock!!.unlocked)

        // Snapshot JSON (Store) üzerinden kayıpsız.
        val back = DeviceParser.snapshotsFromJson(DeviceParser.snapshotsToJson(listOf(after))).single()
        assertEquals(after.lock, back.lock)
        assertEquals("jtmspro", back.category)
    }

    @Test fun lockCategoryWinsOverPlugFallback() {
        val d = DeviceSnapshot("lockdev0003", "Ofis", online = false, switches = emptyMap(), cloud = Cloud.TUYA, category = "videolock")
        assertTrue(TuyaLock.isLock(d))
        assertEquals(DeviceKind.DOOR, DeviceKinds.of(d))
        assertEquals(DeviceKind.DOOR, DeviceKinds.of(DeviceSnapshot("x", "DLOCK-3", true, mapOf(0 to false), cloud = Cloud.TUYA)))
    }

    @Test fun carryKeepsLastMethodAcrossSync() {
        val old = DeviceSnapshot("l", "L", true, emptyMap(), cloud = Cloud.TUYA, lock = TuyaLockState(mapOf("lock_motor_state" to "true"), "unlock_card", 99))
        val fresh = old.copy(lock = TuyaLockState(mapOf("lock_motor_state" to "false")))
        val merged = TuyaLock.carry(listOf(old), listOf(fresh)).single().lock!!
        assertEquals("unlock_card", merged.lastMethod)
        assertEquals(99L, merged.lastMethodAt)
        assertEquals("false", merged.values["lock_motor_state"])
    }

    // ------------------------------------------------------------ sahte alarm koruması

    @Test fun firstLoadNeverAlarms() {
        // alarm_lock kalıcı "stay_alarm" / "wrong_finger", doorbell true takılı: ilk görülüşte olay yok.
        assertTrue(TuyaLockEvents.live(null, mapOf("alarm_lock" to "wrong_finger", "doorbell" to true, "hijack" to true)).isEmpty())
        val stale = TuyaLockState(mapOf("alarm_lock" to "stay_alarm", "doorbell" to "true"))
        assertTrue(TuyaLockEvents.sync(null, stale).isEmpty())
        // Senkron aynı takılı değerleri tekrar getirirse olay yok.
        assertTrue(TuyaLockEvents.sync(stale, stale).isEmpty())
    }

    @Test fun liveEventsAreClassified() {
        val known = TuyaLockState(mapOf("alarm_lock" to "stay_alarm"))
        val pry = TuyaLockEvents.live(known, mapOf("alarm_lock" to "pry")).single()
        assertEquals(LockSeverity.CRITICAL, pry.severity)
        assertEquals("pry", pry.name)
        assertEquals(LockSeverity.CRITICAL, TuyaLockEvents.live(known, mapOf("hijack" to true)).single().severity)
        assertEquals(LockSeverity.CRITICAL, TuyaLockEvents.live(known, mapOf("alarm_lock" to "wrong_password")).single().severity)
        assertEquals(LockSeverity.INFO, TuyaLockEvents.live(known, mapOf("doorbell" to true)).single().severity)
        assertEquals(LockSeverity.INFO, TuyaLockEvents.live(known, mapOf("alarm_lock" to "low_battery")).single().severity)
        // Canlı iletide aynı "stay_alarm" yeniden gelirse yeni olaydır (kilit yeniden bildirdi).
        assertEquals("stay_alarm", TuyaLockEvents.live(known, mapOf("alarm_lock" to "stay_alarm")).single().name)
        val req = TuyaLockEvents.live(known, mapOf("unlock_request" to 60)).single()
        assertEquals("unlock_request", req.code); assertEquals("60", req.value)
        // Sessiz değerler olay değildir.
        assertTrue(TuyaLockEvents.live(known, mapOf("doorbell" to false, "hijack" to false, "unlock_request" to 0)).isEmpty())
    }

    @Test fun syncOnlyReportsChangesFromKnownValues() {
        val before = TuyaLockState(mapOf("alarm_lock" to "stay_alarm", "doorbell" to "false"))
        val after = TuyaLockState(mapOf("alarm_lock" to "shock", "doorbell" to "true", "hijack" to "true"))
        val events = TuyaLockEvents.sync(before, after)
        // hijack önceden bilinmiyordu: senkronda olay sayılmaz.
        assertEquals(listOf("shock", "doorbell"), events.map { it.name })
    }

    // ------------------------------------------------------------ Pulsar yedek denetimi

    @Test fun sleepingLockDoesNotTriggerFailover() {
        val lockOnline = DeviceSnapshot("l", "Kilit", true, emptyMap(), cloud = Cloud.TUYA, category = "jtmspro")
        val plug = DeviceSnapshot("p", "Priz", true, mapOf(0 to true), cloud = Cloud.TUYA)
        assertFalse(TuyaListenerCheck.missed(listOf(lockOnline, plug), listOf(lockOnline.copy(online = false), plug)))
        assertTrue(TuyaListenerCheck.missed(listOf(lockOnline, plug), listOf(lockOnline, plug.copy(online = false))))
    }

    // ------------------------------------------------------------ geçmiş ve fotoğraf

    @Test fun parsesLockServiceLogsAndFallback() {
        val open = TuyaLockHistory.parseLockLogs(JSONObject("""{"result":{"logs":[
            {"status":{"code":"unlock_fingerprint","value":"2"},"update_time":1700000000,"nick_name":"Ali",
             "media_infos":[{"file_url":"https://example.invalid/a.jpg","file_key":"0123456789abcdef"}]},
            {"status":[{"code":"unlock_password","value":"5"}],"update_time":1700000100000}]}}"""))
        assertEquals(2, open.size)
        assertEquals(1_700_000_000_000L, open[0].time)
        assertEquals(LockMethod.FINGERPRINT, open[0].method)
        assertEquals("Ali", open[0].user)
        assertEquals("0123456789abcdef", open[0].media.single().key)
        assertEquals(LockMethod.PASSWORD, open[1].method)

        val report = TuyaLockHistory.parseReportLogs(JSONObject("""{"result":{"logs":[
            {"code":"unlock_card","value":"1","event_time":1700000200000},
            {"code":"doorbell","value":"false","event_time":1700000300000},
            {"code":"alarm_lock","value":"pry","event_time":1700000400000}]}}"""))
        val merged = TuyaLockHistory.merge(report, open)
        assertEquals(listOf("alarm_lock", "unlock_card", "unlock_password", "unlock_fingerprint"), merged.map { it.code })
    }

    @Test fun parsesInitiativeMessagePlainAndBase64() {
        val plain = """{"v":"5.0","cmd":"door_lock_video_cover","type":"image","time":1700000500,
            "files":[["bucket-x","/lock/a.jpg","0123456789abcdef","1700003600"]]}"""
        val a = TuyaLockHistory.parseInitiative(plain)!!
        assertEquals(1_700_000_500_000L, a.time)
        assertEquals("bucket-x", a.files.single().bucket)
        assertEquals("/lock/a.jpg", a.files.single().path)
        assertEquals("0123456789abcdef", a.files.single().key)
        val b64 = java.util.Base64.getEncoder().encodeToString(plain.toByteArray())
        assertEquals(a, TuyaLockHistory.parseInitiative(b64))
        assertNull(TuyaLockHistory.parseInitiative(""))
        assertNull(TuyaLockHistory.parseInitiative("not json"))

        val latest = TuyaLockHistory.parseLatestMedia(JSONObject("""{"result":{"file_url":"https://example.invalid/x","file_key":"k","angle":90}}"""))
        assertNotNull(latest)
        assertEquals("https://example.invalid/x", latest!!.files.single().url)
        assertEquals(90, latest.angle)
        assertEquals(270, TuyaLockHistory.normalizeAngle(-90))
        assertEquals(90, TuyaLockHistory.normalizeAngle(450))
    }

    @Test fun decryptsTuyaEncryptedImageAndPassesPlainJpeg() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + ByteArray(300) { it.toByte() } + byteArrayOf(0xFF.toByte(), 0xD9.toByte())
        val key = "0123456789abcdef"
        val iv = ByteArray(16) { (it * 7).toByte() }
        val enc = TuyaMediaCrypto.encrypt(jpeg, key, iv)
        // 304 bayt 16'nın katı: PKCS5 tam bir dolgu bloğu ekler.
        assertEquals(TuyaMediaCrypto.HEADER + 320, enc.size)
        assertArrayEquals(jpeg, TuyaMediaCrypto.decrypt(enc, key))
        // Düz JPEG olduğu gibi döner (anahtar gerekmez).
        assertArrayEquals(jpeg, TuyaMediaCrypto.decrypt(jpeg, null))
        // Yanlış anahtar: JPEG çıkmaz.
        assertNull(TuyaMediaCrypto.decrypt(enc, "fedcba9876543210"))
        // Son bloğu kesik dosya: dolgusuz çözülüp JPEG sonunda kırpılır.
        val truncated = enc.copyOfRange(0, enc.size - 16)
        val partial = TuyaMediaCrypto.decrypt(truncated, key)!!
        assertTrue(TuyaMediaCrypto.isJpeg(partial))
    }
}
