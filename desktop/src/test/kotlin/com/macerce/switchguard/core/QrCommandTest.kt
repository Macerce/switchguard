package com.macerce.switchguard.core

import com.macerce.switchguard.core.QrCommand.Command
import com.macerce.switchguard.core.QrCommand.Kind
import com.macerce.switchguard.core.QrCommand.Op
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCommandTest {
    private val key = ByteArray(32) { it.toByte() }
    private val other = ByteArray(32) { (it + 1).toByte() }

    @Test fun roundTripTrusted() {
        val c = Command(Kind.DEVICE, Op.LEVEL, "1000abc", 2, "Salon · Kanal 3", 40)
        val link = QrCommand.link(c, key)
        assertTrue(link.startsWith("https://switchguardapp.com/q#1."))
        val p = QrCommand.parse(link, key)!!
        assertEquals(c, p.command)
        assertTrue(p.trusted)
        assertEquals(link, QrCommand.link(c, key)) // aynı komut = aynı kod
    }

    @Test fun otherKeyOrTamperedIsUntrusted() {
        val link = QrCommand.link(Command(Kind.SCENE, Op.ON, "s1", name = "Gece"), key)
        assertFalse(QrCommand.parse(link, other)!!.trusted)
        assertFalse(QrCommand.parse(link, null)!!.trusted)
        val frag = link.substringAfter('#').split('.')
        val forged = QrCommand.body(Command(Kind.SCENE, Op.ON, "s2"))
        assertFalse(QrCommand.parse("switchguard://q#1.$forged.${frag[2]}", key)!!.trusted)
        assertFalse(QrCommand.parse("1.$forged", key)!!.trusted)
    }

    @Test fun allKindsAndOpsRoundTrip() {
        val cmds = listOf(
            Command(Kind.PRESENCE, Op.ON), Command(Kind.PRESENCE, Op.TOGGLE),
            Command(Kind.RULE, Op.RUN, "r1"), Command(Kind.RULE, Op.OFF, "r1"),
            Command(Kind.CYCLE, Op.TOGGLE, "c1"), Command(Kind.ACCESS, Op.LEVEL, "a1", value = 30),
            Command(Kind.ACCESS, Op.STOP, "a1"), Command(Kind.DEVICE, Op.TOGGLE, "group:x"),
        )
        cmds.forEach { assertEquals(it, QrCommand.parse(QrCommand.link(it, key), key)!!.command) }
    }

    @Test fun oldSiteCodesStillWork() {
        val c = Command(Kind.SCENE, Op.ON, "s1", name = "Gece")
        val old = QrCommand.link(c, key).replace(QrCommand.HOST, QrCommand.OLD_HOST)
        assertEquals(c, QrCommand.parse(old, key)!!.command)
        assertTrue(QrCommand.parse(old, key)!!.trusted)
        assertTrue(QrCommand.parse(old.replace("/q#", "/q/#"), key)!!.trusted)
    }

    @Test fun rejectsForeignOrInvalid() {
        assertNull(QrCommand.parse("https://example.com/q#1.abc.def", key))
        assertNull(QrCommand.parse("hello", key))
        assertNull(QrCommand.parse("https://switchguardapp.com/q#2.abc.def", key))
        // Sahnede kapatma yok; cihazda kimlik zorunlu.
        assertNull(QrCommand.parse("1." + QrCommand.body(Command(Kind.SCENE, Op.OFF, "s")), key))
        assertNull(QrCommand.parse("1." + QrCommand.body(Command(Kind.DEVICE, Op.ON, "")), key))
    }
}
