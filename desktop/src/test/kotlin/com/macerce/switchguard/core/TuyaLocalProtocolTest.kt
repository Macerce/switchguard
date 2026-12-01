package com.macerce.switchguard.core

import com.macerce.switchguard.core.TuyaLocalProtocol.Session
import com.macerce.switchguard.core.TuyaLocalProtocol.Version
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Beklenen paketler tinytuya 1.21 ile üretildi (aynı anahtar, nonce ve IV; üretici betik: scratchpad/tuya_vectors.py,
 * pack_message / AESCipher / udp_helper.decrypt_udp). Kotlin uygulaması bayt bayt aynısını üretmeli ve çözmeli.
 */
class TuyaLocalProtocolTest {
    private val v = mapOf(
        "v33_query" to "000055aa000000010000000a00000048e85dd832581fe4732bedd0efe0450ac930ae971ddb90f43af417c83d11e56ead89343b1bf77cf753bd8e6bb91a7c405ebe23f34440aefb47c4fa7fbe7027af01536215a50000aa55",
        "v33_updatedps" to "000055aa0000000200000012000000284f87db9a0c0b1c0ac1ee7f4ae131850e2bd47cdcc79b37e8ddcb25d5ee27100e6f2599280000aa55",
        "v33_status" to "000055aa00000005000000080000005b00000000332e33000000000000000000000000f36f3bf3e082b0e0638499f4fd3402c579644ab9afbda994a9f8a6c9cecdf2b2856178da3500c1ba9c6989b66f4c97b49b3307ca7dc5cf66bea39aa72ea89624bd76f0090000aa55",
        "v33_query_resp" to "000055aa000000010000000a0000004c00000000f36f3bf3e082b0e0638499f4fd3402c579644ab9afbda994a9f8a6c9cecdf2b2856178da3500c1ba9c6989b66f4c97b49b3307ca7dc5cf66bea39aa72ea896241302f1290000aa55",
        "v34_neg_start" to "000055aa000000010000000300000044a07999f0e2bfbe16f99593e984a449b7377222e061a924c591cd9c27ea163ed484a896dcb29647fa6e5c5024c9533704640e90001c9f4d52f8b4480cc12648340000aa55",
        "v34_neg_resp" to "000055aa00000001000000040000006800000000938f3d8e1d412d55ebe9bf61ea1b0ea6133d7ef10fca101a5416af7bf5abf5cc204370fd8642db07ea0c5c880c5bce11377222e061a924c591cd9c27ea163ed41101aac35f79a262faab4ebbb4b7fc1087cce7c0b67323c8c7915291cd607d820000aa55",
        "v34_neg_finish" to "000055aa0000000200000005000000541b3940106e88c2074dd243e0928a320b71cc6856ddabdc15ee092a5cfa1ea535377222e061a924c591cd9c27ea163ed4da3bfb3105635a9f49c4fad3899e5fe5e9a4b8c7be115d9cb7299a92982bcaaa0000aa55",
        "v34_session" to "66c0d72e3ec70800f70b18898e76c684",
        "v34_query" to "000055aa000000030000001000000034ab68d585934ba7904dc91500288a5a461ace2fe06f8ba84f241912c3874f2af5d58773668e11d1cc33454dade6850f570000aa55",
        "v34_status" to "000055aa00000007000000080000007800000000e83c44d2b11a6f3c76eb5859bc3390fbd46be8427160458babd628d396280bb2aa9107ec337ba666a06cb6dd2be9e16844a0c98d921b5d0323211869ad548fbdabf7c4278d186aed41dc8d56932ba8df109bb4e434e10035d195a15d7cc993a4d285f780eb160791c4ddb38f3133940a0000aa55",
        "v34_query_resp" to "000055aa000000030000001000000048000000003c6a70cb67fd17bf9a5f1ebea2d1c343a981310c9efebf0ebf1ac2065ef0d1dcaaf1fa6fda0657495526b2b1add2a79adc4949ef27e2e10b42152b1c76844daf0000aa55",
        "v35_neg_start" to "00006699000000000001000000030000002c4142434445464748494a4b4cb3f6d84c78596df8e01b442591362567fbe40222181b63a32761b4afc85e26d100009966",
        "v35_neg_resp" to "0000669900000000000100000004000000504142434445464748494a4b4cb3f7da4f18390d98807b2445f15645071b054408c7f151f7232d0e17cc4e58a2f17963a75cd6df40b13b57b370580008e5adf5640111d1a6ad5ded430f4a7be2684eb58300009966",
        "v35_neg_finish" to "00006699000000000002000000050000003c4142434445464748494a4b4c26fc12f285cc5df29066168200a2db9e6917d1068a5daf66c89a668cc3078bbd90dcd4e170f2a1b44d0c95a4d87dc89600009966",
        "v35_session" to "995ba0797218575a8c42637ebce7cc51",
        "v35_query" to "00006699000000000003000000100000001e4142434445464748494a4b4cede2402765570c0c36b0d75f2892c1b3f27b00009966",
        "v35_status" to "0000669900000000000800000008000000684142434445464748494a4b4c969f8e5d3838bac3a511a01173ceef0adc24cc69de9a1de96b000d489aa630e585b957644342fe7952bae8d1f27dcf41f0d491bf40c977c9c40bdd03090002583d9ef0417cc68a08bb9f9051f8d305d83cf7ca99e0f954fb433fa13a00009966",
        "udp33" to "000055aa00000000000000130000008c00000000d09766676f3369eb10b5e9f132fd802a8f0af71acbc89e89eb31567f3d996cd8bbadc06c25bf6933f127c9c9ca0ac516cb5924bb8792fe5eae7c9040e5921a98017f2170860421e6fc66f0a1ade138915fde850cd157270c5f3d1ab5ae90b3007193c93d56ede9f6793337197dd016ac384363dcd0f0705ae4cac595bbf496253e1c84ca0000aa55",
        "udp35" to "0000669900000000000000000013000000904142434445464748494a4b4c94bd7eec3f828d6fafb21166e38bf64fb3207888a7485a2fa50c829226e076b01255a3d779f28e852e8c1a8d5f7f586a81ece1dc74341d6fd44736e6e7be2544c0083cc07bf171b5e7c81333f7b06bbd6c5b79cce01f89273a56b9ad55bfdf5a41c9e13fd43424da2f266b4e81966a8e079ce9b29fa7015e3ce4e29ba1b0239dac31c78b00009966",
    )

    private fun hex(k: String) = v.getValue(k).chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private val key = "0123456789abcdef"
    private val ln = ByteArray(16) { it.toByte() }
    private val iv = "ABCDEFGHIJKL".toByteArray()

    @Test
    fun v33PacksLikeTinytuya() {
        val s = Session(Version.V33, key)
        val (cmd, body) = TuyaLocalProtocol.query(Version.V33, "dev1", nowSec = 1700000000)
        assertArrayEquals(hex("v33_query"), s.pack(cmd, body))
        val (c2, b2) = TuyaLocalProtocol.updateDps(listOf(18, 19, 20))
        assertArrayEquals(hex("v33_updatedps"), s.pack(c2, b2))
    }

    @Test
    fun v33DecodesStatusAndQueryReplies() {
        val s = Session(Version.V33, key)
        for (k in listOf("v33_status", "v33_query_resp")) {
            val (msg, used) = s.unpack(hex(k))!!
            assertEquals(hex(k).size, used)
            val dps = TuyaLocalProtocol.dps(msg!!.text)!!
            assertEquals(17867, dps["19"])
            assertEquals(2315, dps["20"])
            assertEquals(true, dps["1"])
        }
    }

    @Test
    fun v34NegotiatesSessionAndTalks() {
        val s = Session(Version.V34, key)
        assertArrayEquals(hex("v34_neg_start"), s.negotiationStart(ln))
        val reply = s.unpack(hex("v34_neg_resp"))!!.first!!
        assertArrayEquals(hex("v34_neg_finish"), s.negotiationFinish(reply))
        assertArrayEquals(hex("v34_session"), s.key)
        val (cmd, body) = TuyaLocalProtocol.query(Version.V34, "dev1")
        assertArrayEquals(hex("v34_query"), s.pack(cmd, body))
        assertEquals(17867, TuyaLocalProtocol.dps(s.unpack(hex("v34_status"))!!.first!!.text)!!["19"])
        assertEquals(17867, TuyaLocalProtocol.dps(s.unpack(hex("v34_query_resp"))!!.first!!.text)!!["19"])
    }

    @Test
    fun v35NegotiatesSessionAndTalks() {
        val s = Session(Version.V35, key)
        assertArrayEquals(hex("v35_neg_start"), s.negotiationStart(ln, iv))
        val reply = s.unpack(hex("v35_neg_resp"))!!.first!!
        assertArrayEquals(hex("v35_neg_finish"), s.negotiationFinish(reply, iv))
        assertArrayEquals(hex("v35_session"), s.key)
        val (cmd, body) = TuyaLocalProtocol.query(Version.V35, "dev1")
        assertArrayEquals(hex("v35_query"), s.pack(cmd, body, iv))
        assertEquals(21929, TuyaLocalProtocol.dps(s.unpack(hex("v35_status"))!!.first!!.text)!!["19"])
    }

    @Test
    fun wrongKeyFailsNegotiationInsteadOfGarbage() {
        val s = Session(Version.V34, "ffffffffffffffff")
        s.negotiationStart(ln)
        // HMAC tutmaz: çerçeve çözülemez (null mesaj, ama tüketilir).
        val (msg, used) = s.unpack(hex("v34_neg_resp"))!!
        assertNull(msg)
        assertEquals(hex("v34_neg_resp").size, used)
    }

    @Test
    fun streamWithPartialAndJunkBytes() {
        val s = Session(Version.V33, key)
        val frame = hex("v33_status")
        assertNull(s.unpack(frame.copyOfRange(0, 20)))
        val junk = byteArrayOf(1, 2, 3, 4, 5) + frame
        val (m1, skip) = s.unpack(junk)!!
        assertNull(m1)
        assertEquals(5, skip)
        assertNotNull(s.unpack(frame)!!.first)
    }

    @Test
    fun udpAnnouncements() {
        val a = TuyaLocalProtocol.decodeUdp(hex("udp33"))!!
        assertEquals("dev1", a.deviceId); assertEquals("192.168.1.50", a.ip); assertEquals("3.3", a.version)
        val b = TuyaLocalProtocol.decodeUdp(hex("udp35"))!!
        assertEquals("dev5", b.deviceId); assertEquals("192.168.1.51", b.ip); assertEquals("3.5", b.version)
    }

    @Test
    fun oldDevicesAreReportedUnsupported() {
        assertSame(TuyaLocalProtocol.UNSUPPORTED, TuyaLocalProtocol.dps("json obj data unvalid"))
    }
}
