package io.github.henry753951.airplayremote.runtime

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackClockTest {
    private var now = 1_000L
    private val clock = PlaybackClock { now }
    private val duration = 60_000L

    @Test fun countsBetweenTheReportsOfTheSender() {
        clock.progress(10_000)
        now += 2_000
        assertEquals(12_000, clock.position(duration))
        now += 100_000
        assertEquals(duration, clock.position(duration))
    }

    @Test fun aSecondPlayDoesNotMoveThePositionBack() {
        clock.progress(10_000)
        now += 5_000
        assertEquals(15_000, clock.setPlaying(true, duration))
        now += 1_000
        assertEquals(16_000, clock.position(duration))
    }

    @Test fun aPauseHoldsThePosition() {
        clock.progress(10_000)
        now += 5_000
        assertEquals(15_000, clock.setPlaying(false, duration))
        now += 5_000
        assertEquals(15_000, clock.position(duration))
        clock.setPlaying(true, duration)
        now += 1_000
        assertEquals(16_000, clock.position(duration))
    }

    @Test fun aNewSessionStartsAtZero() {
        clock.progress(10_000)
        clock.reset()
        now += 5_000
        assertEquals(0, clock.position(duration))
    }
}
