package io.github.henry753951.airplayremote.sleep

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The sleep timer of spec 015: pure, so it has unit tests. There is one timer for the Home screen and for agents.
 * Times are in milliseconds since the boot, so a change of the clock does not move the timer.
 */
class SleepTimer(private val env: Env) {
    /** What the timer needs from Android. [tick] runs on the main thread. The other functions run on any thread. */
    interface Env {
        fun now(): Long
        /** The number of this boot, or null when the TV does not give it. */
        fun boot(): Int?
        fun interactive(): Boolean
        fun canStandby(): Boolean
        /** False when the TV did not take the request. */
        fun standby(): Boolean
        /** Calls [tick] after [delayMs], in place of the last request. Null cancels it. */
        fun schedule(delayMs: Long?)
        /** Shows the warning or updates its countdown. */
        fun showWarning(seconds: Int)
        fun hideWarning()
        fun load(): Saved?
        fun save(saved: Saved?)
    }

    data class Saved(val end: Long, val boot: Int)

    enum class Start { STARTED, NO_ACCESS, STANDBY }

    private val _end = MutableStateFlow<Long?>(null)
    /** When the TV goes to standby, or null without a timer. */
    val end: StateFlow<Long?> = _end
    private var warningClosed = false

    @Synchronized
    fun start(minutes: Int): Start {
        require(minutes > 0)
        if (!env.canStandby()) return Start.NO_ACCESS
        if (!env.interactive()) return Start.STANDBY
        set(env.now() + minutes * MINUTE)
        return Start.STARTED
    }

    /** One OK on the Home screen: the next larger choice, then off (FR-002). */
    @Synchronized
    fun next(): Start {
        val minutes = nextChoice(minutesLeft())
        if (minutes != null) return start(minutes)
        cancel()
        return Start.STARTED
    }

    /** One OK on the warning. It does nothing when the timer ended in the meantime. */
    @Synchronized
    fun extend() {
        val end = _end.value ?: return
        set(maxOf(end, env.now()) + EXTEND_MINUTES * MINUTE)
    }

    @Synchronized
    fun cancel() = set(null)

    /** Back on the warning: the timer continues without it. */
    @Synchronized
    fun closeWarning() {
        warningClosed = true
        env.hideWarning()
    }

    /** The TV went to standby for any reason (FR-007). */
    fun onStandby() = cancel()

    /** After a start of the process (FR-008). A timer that runs already stays. */
    @Synchronized
    fun restore() {
        if (_end.value != null) return
        val saved = env.load() ?: return
        val valid = saved.boot == env.boot() && saved.end > env.now() && env.interactive()
        set(saved.end.takeIf { valid })
    }

    @Synchronized
    fun minutesLeft(): Int? = _end.value?.let { minutesLeft(it, env.now()) }

    @Synchronized
    fun tick() {
        val end = _end.value ?: return
        if (!env.interactive()) return cancel()
        val left = end - env.now()
        when {
            left > WARNING_MS -> env.schedule(left - WARNING_MS)
            left > 0 -> {
                if (!warningClosed) env.showWarning(((left + 999) / 1000).toInt())
                env.schedule((left - 1) % 1000 + 1)
            }
            env.standby() || -left >= RETRY_FOR_MS -> cancel()
            else -> env.schedule(RETRY_MS)
        }
    }

    private fun set(end: Long?) {
        _end.value = end
        warningClosed = false
        env.hideWarning()
        env.save(end?.let { e -> env.boot()?.let { Saved(e, it) } })
        env.schedule(if (end == null) null else 0)
    }

    companion object {
        val CHOICES = listOf(30, 60, 90)
        const val EXTEND_MINUTES = 30
        private const val MINUTE = 60_000L
        const val WARNING_MS = MINUTE
        const val RETRY_MS = 5_000L
        const val RETRY_FOR_MS = MINUTE

        /** Rounded up, so the last minute shows 1. */
        fun minutesLeft(end: Long, now: Long): Int = ((end - now + MINUTE - 1) / MINUTE).toInt().coerceAtLeast(1)

        /** The time until [minutesLeft] changes. */
        fun nextMinuteIn(end: Long, now: Long): Long = Math.floorMod(end - now - 1, MINUTE) + 1

        fun nextChoice(left: Int?): Int? = CHOICES.firstOrNull { it > (left ?: 0) }
    }
}
