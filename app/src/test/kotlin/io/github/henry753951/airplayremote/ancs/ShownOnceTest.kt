package io.github.henry753951.airplayremote.ancs

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShownOnceTest {
    private val shown = ShownOnce(limit = 3)
    private fun note(uid: Long, text: String = "hi") = Ancs.Notification(uid, "app", "title", text)

    @Test fun theSameNotificationShowsOnce() {
        assertTrue(shown.add(note(1)))
        assertFalse(shown.add(note(1)))
    }

    @Test fun anOldUidWithNewTextShows() {
        shown.add(note(1))
        assertTrue(shown.add(note(1, "after the restart of the iPhone")))
    }

    @Test fun aRemovedUidShowsAgain() {
        shown.add(note(1)); shown.add(note(2))
        shown.remove(1)
        assertTrue(shown.add(note(1)))
        shown.keep(setOf(1))
        assertFalse(shown.add(note(1)))
        assertTrue(shown.add(note(2)))
    }

    @Test fun theOldestGoesAboveTheLimit() {
        (1L..4L).forEach { shown.add(note(it)) }
        assertFalse(shown.add(note(4)))
        assertTrue(shown.add(note(1)))
    }
}
