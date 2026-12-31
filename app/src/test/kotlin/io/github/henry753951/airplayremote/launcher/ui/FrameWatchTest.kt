package io.github.henry753951.airplayremote.launcher.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameWatchTest {
    private val watch = FrameWatch().apply { resumed(10_000) }

    @Test fun `slow frames right after the return do not count`() {
        repeat(5) { assertFalse(watch.isSlow(10_500L + it * 500, 90)) }
    }

    @Test fun `three slow moves in a row give the plain look`() {
        assertFalse(watch.isSlow(20_000, 50))
        assertFalse(watch.isSlow(21_000, 50))
        assertTrue(watch.isSlow(22_000, 50))
    }

    @Test fun `a fast move or a return starts the count again`() {
        repeat(2) { watch.isSlow(20_000, 50) }
        assertFalse(watch.isSlow(21_000, 20))
        repeat(2) { assertFalse(watch.isSlow(22_000, 50)) }
        watch.resumed(23_000)
        assertFalse(watch.isSlow(30_000, 50))
    }
}
