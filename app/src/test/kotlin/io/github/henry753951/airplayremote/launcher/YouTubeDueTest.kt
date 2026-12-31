package io.github.henry753951.airplayremote.launcher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeDueTest {
    private fun due(now: Long, fetched: Long, tried: Long) = YouTubeSubs.isDue(now, fetched, tried, staleMs = 100, retryMs = 10)

    @Test fun readsAgainWhenTheGoodAnswerIsOld() {
        assertFalse(due(now = 1050, fetched = 1000, tried = 1000))
        assertTrue(due(now = 1100, fetched = 1000, tried = 1000))
    }

    @Test fun aFailedReadWaitsForTheRetryTimeOnly() {
        assertFalse(due(now = 1005, fetched = 0, tried = 1000))
        assertTrue(due(now = 1010, fetched = 0, tried = 1000))
    }

    @Test fun aClockThatWentBackReadsAgain() = assertTrue(due(now = 500, fetched = 1000, tried = 1000))
}
