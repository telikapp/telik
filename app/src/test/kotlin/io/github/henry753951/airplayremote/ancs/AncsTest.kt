package io.github.henry753951.airplayremote.ancs

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AncsTest {
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test fun parsesAnEvent() {
        val e = Ancs.parseEvent(bytes(0, Ancs.FLAG_POSITIVE_ACTION or Ancs.FLAG_NEGATIVE_ACTION, 1, 2, 0x78, 0x56, 0x34, 0x12))!!
        assertEquals(Ancs.EVENT_ADDED, e.event)
        assertEquals(1, e.category)
        assertEquals(2, e.count)
        assertEquals(0x12345678L, e.uid)
        assertTrue(e.has(Ancs.FLAG_NEGATIVE_ACTION))
        assertTrue(e.isNew)
    }

    @Test fun aShortEventIsNull() = assertNull(Ancs.parseEvent(bytes(0, 0, 0)))

    @Test fun silentPreExistingAndRemovedAreNotNew() {
        assertFalse(Ancs.parseEvent(bytes(0, Ancs.FLAG_SILENT, 0, 1, 1, 0, 0, 0))!!.isNew)
        assertFalse(Ancs.parseEvent(bytes(0, Ancs.FLAG_PRE_EXISTING, 0, 1, 1, 0, 0, 0))!!.isNew)
        assertFalse(Ancs.parseEvent(bytes(Ancs.EVENT_REMOVED, 0, 0, 1, 1, 0, 0, 0))!!.isNew)
    }

    @Test fun anUidAboveSignedRangeStaysPositive() =
        assertEquals(0xFFFFFFFFL, Ancs.parseEvent(bytes(0, 0, 0, 1, 0xFF, 0xFF, 0xFF, 0xFF))!!.uid)

    @Test fun buildsGetAttributes() = assertArrayEquals(
        bytes(0, 0x78, 0x56, 0x34, 0x12, 0, 1, 64, 0, 3, 0, 1),
        Ancs.getAttributes(0x12345678L, titleMax = 64, messageMax = 256),
    )

    @Test fun buildsGetAttributesWithActionLabels() {
        val b = Ancs.getAttributes(1, actions = true)
        assertArrayEquals(bytes(6, 7), b.copyOfRange(b.size - 2, b.size))
        assertEquals(5, Ancs.count(actions = true))
    }

    @Test fun readsTheActionLabels() {
        val r = Ancs.AttributeReader().apply { expected = 5 }
        val a = bytes(0, 9, 0, 0, 0) + attr(0, "com.apple.mobilephone") + attr(1, "Мама") + attr(3, "Входящий") +
            attr(6, "Ответить") + attr(7, "Отклонить")
        val n = r.feed(a)!!
        assertEquals("Ответить", n.positive)
        assertEquals("Отклонить", n.negative)
    }

    @Test fun buildsPerformAction() =
        assertArrayEquals(bytes(2, 5, 0, 0, 0, 1), Ancs.performAction(5, Ancs.ACTION_NEGATIVE))

    private fun attr(id: Int, s: String): ByteArray {
        val v = s.toByteArray(Charsets.UTF_8)
        return bytes(id, v.size and 0xFF, v.size shr 8) + v
    }

    private val answer = bytes(0, 7, 0, 0, 0) + attr(0, "com.apple.MobileSMS") + attr(1, "Мама") + attr(3, "Ты где?")

    @Test fun readsAnAnswerInOnePacket() = assertEquals(
        Ancs.Notification(7, "com.apple.MobileSMS", "Мама", "Ты где?"),
        Ancs.AttributeReader().feed(answer),
    )

    @Test fun readsAnAnswerInThreePackets() {
        val r = Ancs.AttributeReader()
        assertNull(r.feed(answer.copyOfRange(0, 4)))
        assertNull(r.feed(answer.copyOfRange(4, 20)))
        assertEquals("Ты где?", r.feed(answer.copyOfRange(20, answer.size))!!.message)
    }

    @Test fun anEmptyAttributeIsAnEmptyString() {
        val a = bytes(0, 1, 0, 0, 0) + attr(0, "x") + attr(1, "") + attr(3, "")
        assertEquals(Ancs.Notification(1, "x", "", ""), Ancs.AttributeReader().feed(a))
    }

    @Test fun anotherCommandIsDropped() {
        val r = Ancs.AttributeReader()
        assertNull(r.feed(bytes(1, 0, 0)))
        assertEquals("Мама", r.feed(answer)!!.title)
    }
}
