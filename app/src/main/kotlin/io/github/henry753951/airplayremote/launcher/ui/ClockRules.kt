package io.github.henry753951.airplayremote.launcher.ui

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Spec 034: the rules of the large clock. They have no Android code. */
internal object ClockRules {
    private val NIGHT_START: LocalTime = LocalTime.of(23, 0)
    private val NIGHT_END: LocalTime = LocalTime.of(6, 0)

    fun time(at: LocalDateTime, is24: Boolean, locale: Locale): String =
        at.format(DateTimeFormatter.ofPattern(if (is24) "H:mm" else "h:mm", locale))

    fun date(at: LocalDateTime, pattern: String, locale: Locale): String =
        at.format(DateTimeFormatter.ofPattern(pattern, locale)).replaceFirstChar { it.titlecase(locale) }

    fun isNight(at: LocalTime): Boolean = at >= NIGHT_START || at < NIGHT_END

    fun untilNextMinute(epochMs: Long): Long = MINUTE_MS - Math.floorMod(epochMs, MINUTE_MS)

    private const val MINUTE_MS = 60_000L
}
