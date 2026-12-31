package io.github.henry753951.airplayremote.runtime

/** The position of the sender's music. The sender gives it only at times; between them the clock counts on. */
class PlaybackClock(private val now: () -> Long) {
    private var base = 0L
    private var since: Long? = null

    /** A new position from the sender. The music plays. */
    @Synchronized
    fun progress(positionMs: Long) {
        base = positionMs
        since = now()
    }

    /** Keeps the current position on each change, so a second "play" does not move it back. Gives the position. */
    @Synchronized
    fun setPlaying(playing: Boolean, durationMs: Long): Long {
        base = position(durationMs)
        since = if (playing) now() else null
        return base
    }

    @Synchronized
    fun position(durationMs: Long): Long {
        val start = since ?: return base
        return (base + now() - start).coerceIn(0, durationMs.coerceAtLeast(0))
    }

    /** A new session: the old position is not valid for the next track. */
    @Synchronized
    fun reset() {
        base = 0
        since = null
    }
}
