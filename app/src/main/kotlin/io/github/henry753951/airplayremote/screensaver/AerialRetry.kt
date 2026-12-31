package io.github.henry753951.airplayremote.screensaver

/** The wait before the next video after errors in a row. One bad video costs nothing; a TV without a network asks once a minute. */
object AerialRetry {
    private const val FIRST_MS = 5_000L
    private const val MAX_MS = 60_000L

    fun delayMs(failures: Int): Long =
        if (failures <= 0) 0 else (FIRST_MS shl (failures - 1).coerceAtMost(8)).coerceAtMost(MAX_MS)
}
