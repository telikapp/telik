package io.github.henry753951.airplayremote.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class TvScreensTest {
    private val items = listOf(TvItem("a", "first"), TvItem("b", "second"))

    @Test
    fun descriptionOfARow() {
        assertEquals("second", tvDescription(items, 1))
    }

    @Test
    fun indexPastTheEndAfterRowsGoAway() {
        assertEquals("", tvDescription(items, 13))
        assertEquals("", tvDescription(emptyList(), 0))
    }
}
