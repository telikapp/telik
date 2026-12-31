package io.github.henry753951.airplayremote.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OkPressTest {
    private val press = OkPress()

    @Test fun aShortPressClicksOnce() {
        assertFalse(press.down(0, isLong = false, hasLong = true))
        assertTrue(press.up())
        assertFalse(press.up())
    }

    @Test fun aLongPressOpensOnceAndDoesNotClick() {
        press.down(0, isLong = false, hasLong = true)
        assertTrue(press.down(1, isLong = true, hasLong = true))
        assertFalse(press.down(2, isLong = true, hasLong = true))
        assertFalse(press.up())
    }

    @Test fun theNextOkWorksWhenTheMenuTookTheKeyUp() {
        press.down(0, isLong = false, hasLong = true)
        press.down(1, isLong = true, hasLong = true)
        press.down(0, isLong = false, hasLong = true)
        assertTrue(press.up())
    }

    @Test fun aHeldKeyFromAnotherTileDoesNothing() {
        assertFalse(press.down(3, isLong = true, hasLong = true))
        assertFalse(press.up())
    }

    @Test fun aLongPressWithoutAMenuIsAClick() {
        press.down(0, isLong = false, hasLong = false)
        assertFalse(press.down(1, isLong = true, hasLong = false))
        assertTrue(press.up())
    }

    @Test fun homeClosesEachOverlay() {
        val open = HomeState(editing = "a", editingFavorite = "b", appMenu = "c", notificationsOpen = true, unread = 2)
        assertEquals(HomeState(unread = 2), open.closeOverlays())
    }
}
