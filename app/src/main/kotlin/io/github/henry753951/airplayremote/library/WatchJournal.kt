package io.github.henry753951.airplayremote.library

import io.github.henry753951.airplayremote.launcher.NowPlaying

/**
 * The rules of the watch journal (spec 035 US3): the changes of the media session go in, entries come out. Pure, with
 * unit tests. [save] gets the same entry again when its position moves on.
 */
class WatchJournal(private val save: (WatchEntry) -> Unit) {
    private var open: WatchEntry? = null
    private var playing = false
    private var playedMs = 0L
    private var last = 0L

    fun sample(now: Long, media: NowPlaying?) {
        tick(now)
        val cur = open
        if (media == null || media.title.isBlank()) {
            open = null
            playing = false
            return
        }
        if (cur == null || cur.app != media.packageName || cur.title != media.title) {
            playedMs = 0
            open = WatchEntry(media.packageName, media.title, media.subtitle.ifBlank { null }, now, media.positionMs, media.durationMs)
        } else {
            open = cur.copy(positionMs = media.positionMs, durationMs = maxOf(cur.durationMs, media.durationMs))
        }
        playing = media.playing
        keep()
    }

    /** Counts the time since the last call. The caller also runs it while nothing changes. */
    fun tick(now: Long) {
        val passed = (now - last).coerceAtLeast(0)
        last = now
        val cur = open ?: return
        if (!playing) return
        playedMs += passed
        val end = if (cur.durationMs > 0) cur.durationMs else Long.MAX_VALUE
        open = cur.copy(positionMs = minOf(cur.positionMs + passed, end))
        keep()
    }

    private fun keep() {
        if (playedMs >= MIN_PLAYED_MS) open?.let(save)
    }

    companion object {
        const val MIN_PLAYED_MS = 60_000L
    }
}
