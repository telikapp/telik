package io.github.henry753951.airplayremote.screensaver

import org.junit.Assert.assertEquals
import org.junit.Test

class AerialRetryTest {
    @Test fun theWaitGrowsToOneMinute() {
        assertEquals(listOf(0L, 5_000L, 10_000L, 20_000L, 40_000L, 60_000L, 60_000L), (0..6).map(AerialRetry::delayMs))
        assertEquals(60_000L, AerialRetry.delayMs(Int.MAX_VALUE))
    }
}
