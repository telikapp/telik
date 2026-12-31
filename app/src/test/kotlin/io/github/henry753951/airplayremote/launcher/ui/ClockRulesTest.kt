package io.github.henry753951.airplayremote.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

class ClockRulesTest {
    private val ru = Locale.forLanguageTag("ru")
    private val evening = LocalDateTime.of(2026, 12, 31, 21, 5)

    @Test fun `24 hour time has no leading zero`() {
        assertEquals("21:05", ClockRules.time(evening, true, ru))
        assertEquals("7:05", ClockRules.time(evening.withHour(7), true, ru))
    }

    @Test fun `12 hour time has no mark`() {
        assertEquals("9:05", ClockRules.time(evening, false, Locale.US))
        assertEquals("12:05", ClockRules.time(evening.withHour(0), false, Locale.US))
    }

    @Test fun `date starts with a capital letter`() {
        assertEquals("Четверг, 31 декабря", ClockRules.date(evening, "EEEE, d MMMM", ru))
        assertEquals("Thursday, December 31", ClockRules.date(evening, "EEEE, MMMM d", Locale.US))
    }

    @Test fun `night is from 23 to 6`() {
        assertFalse(ClockRules.isNight(LocalTime.of(22, 59)))
        assertTrue(ClockRules.isNight(LocalTime.of(23, 0)))
        assertTrue(ClockRules.isNight(LocalTime.of(5, 59)))
        assertFalse(ClockRules.isNight(LocalTime.of(6, 0)))
    }

    @Test fun `next minute is never zero away`() {
        assertEquals(60_000L, ClockRules.untilNextMinute(120_000L))
        assertEquals(1L, ClockRules.untilNextMinute(179_999L))
    }
}
