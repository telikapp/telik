package io.github.henry753951.airplayremote.launcher.ui

/**
 * Spec 034 US6: decides if the Home screen shows the plain look. The first seconds after the return from an app are slow
 * on each TV, so they do not count. Times are in milliseconds.
 */
internal class FrameWatch {
    private var resumedAt = 0L
    private var slowWindows = 0

    fun resumed(now: Long) {
        resumedAt = now
        slowWindows = 0
    }

    /** One focus move with [averageMs] for a frame. True: go to the plain look. */
    fun isSlow(now: Long, averageMs: Long): Boolean {
        if (now - resumedAt < SETTLE_MS) return false
        slowWindows = if (averageMs > SLOW_MS) slowWindows + 1 else 0
        return slowWindows >= WINDOWS
    }

    companion object {
        const val SETTLE_MS = 4_000L
        const val SLOW_MS = 40L
        const val WINDOWS = 3
    }
}
