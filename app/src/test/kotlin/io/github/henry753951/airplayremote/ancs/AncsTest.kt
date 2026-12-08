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
        bytes(0, 0x78, 0x56, 0x34, 0x12, 0, 1, 64, 0, 2, 64, 0, 3, 0, 1),
        Ancs.getAttributes(0x12345678L, titleMax = 64, messageMax = 256),
    )

    @Test fun theDefaultLimitsFitCyrillic() = assertArrayEquals(
        bytes(0, 1, 0, 0, 0, 0, 1, 128, 0, 2, 128, 0, 3, 0, 2),
        Ancs.getAttributes(1),
    )

    @Test fun buildsGetAttributesWithActionLabels() {
        val b = Ancs.getAttributes(1, actions = true)
        assertArrayEquals(bytes(6, 7), b.copyOfRange(b.size - 2, b.size))
        assertEquals(6, Ancs.count(actions = true))
        assertEquals(4, Ancs.count(actions = false))
    }

    @Test fun readsTheActionLabels() {
        val r = Ancs.AttributeReader { 6 }
        val a = bytes(0, 9, 0, 0, 0) + attr(0, "com.apple.mobilephone") + attr(1, "Мама") + attr(2, "") +
            attr(3, "Входящий") + attr(6, "Ответить") + attr(7, "Отклонить")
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

    private fun answer(uid: Int, title: String, actions: Boolean = false): ByteArray {
        var b = bytes(0, uid, 0, 0, 0) + attr(0, "com.apple.MobileSMS") + attr(1, title) + attr(2, "") + attr(3, "Ты где?")
        if (actions) b += attr(6, "Да") + attr(7, "Нет")
        return b
    }

    private val answer = answer(7, "Мама")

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
        val a = bytes(0, 1, 0, 0, 0) + attr(0, "x") + attr(1, "") + attr(2, "") + attr(3, "")
        assertEquals(Ancs.Notification(1, "x", "", ""), Ancs.AttributeReader().feed(a))
    }

    @Test fun anotherCommandIsDropped() {
        val r = Ancs.AttributeReader()
        assertNull(r.feed(bytes(1, 0, 0)))
        assertEquals("Мама", r.feed(answer)!!.title)
    }

    @Test fun readsTheSubtitle() {
        val a = bytes(0, 3, 0, 0, 0) + attr(0, "com.apple.mobilemail") + attr(1, "Иван") + attr(2, "Счёт за ноябрь") + attr(3, "Добрый день")
        assertEquals("Счёт за ноябрь", Ancs.AttributeReader().feed(a)!!.subtitle)
    }

    @Test fun aRefusedAskDoesNotShiftTheNextAnswers() {
        // Spec 031 FR-001, FR-002: a call (6 attributes) went away before its ask. The next answers keep their count.
        val asks = Ancs.Asks()
        val r = Ancs.AttributeReader { asks.count(it) }
        asks.sent(1, Ancs.Asks.Ask(actions = true))
        assertEquals(1L, asks.written(ok = false))
        asks.sent(2, Ancs.Asks.Ask(actions = false))
        assertNull(asks.written(ok = true))
        asks.sent(3, Ancs.Asks.Ask(actions = true))
        asks.written(ok = true)
        val two = r.feed(answer(2, "Два"))!!
        assertEquals("Два", two.title)
        assertEquals(false, asks.answered(2)!!.actions)
        val three = r.feed(answer(3, "Три", actions = true))!!
        assertEquals("Да", three.positive)
        assertEquals(true, asks.answered(3)!!.actions)
        assertEquals(0, asks.size)
    }

    @Test fun anAnswerOfAnUnknownUidIsDropped() {
        val asks = Ancs.Asks()
        val r = Ancs.AttributeReader { asks.count(it) }
        assertNull(r.feed(answer(5, "X")))
        asks.sent(6, Ancs.Asks.Ask(actions = false))
        assertEquals("Y", r.feed(answer(6, "Y"))!!.title)
    }

    @Test fun atMostMaxAsksWait() {
        val asks = Ancs.Asks(max = 2)
        (1L..3L).forEach { asks.sent(it, Ancs.Asks.Ask(false)) }
        assertNull(asks.count(1))
        assertEquals(4, asks.count(3))
    }

    @Test fun anActionWriteIsNotAnAsk() {
        val asks = Ancs.Asks()
        asks.sent(1, Ancs.Asks.Ask(false))
        asks.written(ok = true)
        asks.sentOther()
        assertNull(asks.written(ok = false))
        assertEquals(4, asks.count(1))
    }

    @Test fun aCutSequenceAtTheEndIsDropped() {
        val full = "Привет 👋".toByteArray(Charsets.UTF_8)
        assertEquals("Привет 👋", Ancs.utf8(full))
        assertEquals("Привет ", Ancs.utf8(full.copyOf(full.size - 1)))
        assertEquals("Привет ", Ancs.utf8(full.copyOf(full.size - 3)))
        val ru = "Да".toByteArray(Charsets.UTF_8)
        assertEquals("Д", Ancs.utf8(ru.copyOf(3)))
        assertEquals("", Ancs.utf8(ByteArray(0)))
    }

    @Test fun theAskFollowsTheEvent() {
        // Spec 031 FR-009: the TV check on 2026-12-07 got flags 16 and 48 without PreExisting in the burst.
        val old = Ancs.parseEvent(bytes(0, 48, 0, 1, 22, 0, 0, 0))!!
        assertEquals(Ancs.Asks.Ask(actions = true, silent = true), old.ask(syncing = true))
        assertEquals(Ancs.Asks.Ask(actions = true, silent = false), old.ask(syncing = false))
        assertEquals(Ancs.Asks.Ask(actions = false, modified = true), Ancs.parseEvent(bytes(1, 0, 0, 1, 1, 0, 0, 0))!!.ask(false))
        assertNull(Ancs.parseEvent(bytes(0, Ancs.FLAG_PRE_EXISTING, 0, 1, 1, 0, 0, 0))!!.ask(true))
        assertNull(Ancs.parseEvent(bytes(2, 0, 0, 1, 1, 0, 0, 0))!!.ask(false))
        assertEquals(Ancs.Asks.Ask(actions = false, silent = true), Ancs.parseEvent(bytes(0, Ancs.FLAG_SILENT, 0, 1, 1, 0, 0, 0))!!.ask(false))
    }

    @Test fun aNewSilentNotificationIsForTheList() {
        val silent = Ancs.parseEvent(bytes(0, Ancs.FLAG_SILENT, 0, 1, 1, 0, 0, 0))!!
        assertTrue(silent.isSilentNew)
        assertFalse(silent.isNew)
        assertFalse(Ancs.parseEvent(bytes(0, Ancs.FLAG_SILENT or Ancs.FLAG_PRE_EXISTING, 0, 1, 1, 0, 0, 0))!!.isSilentNew)
    }

    @Test fun aSilentChangeIsNotModified() {
        assertTrue(Ancs.parseEvent(bytes(Ancs.EVENT_MODIFIED, 0, 0, 1, 1, 0, 0, 0))!!.isModified)
        assertFalse(Ancs.parseEvent(bytes(Ancs.EVENT_MODIFIED, Ancs.FLAG_SILENT, 0, 1, 1, 0, 0, 0))!!.isModified)
    }
}
