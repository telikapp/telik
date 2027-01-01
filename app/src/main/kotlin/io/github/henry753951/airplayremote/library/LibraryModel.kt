package io.github.henry753951.airplayremote.library

import io.github.henry753951.airplayremote.launcher.WatchNextItem

/** One title that the user watched (spec 035). [at] is the time in ms, 0 when the app gives none. */
data class WatchEntry(
    val app: String,
    val title: String,
    val part: String?,
    val at: Long,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val link: String? = null,
)

/** A series of the KinoPub list "Я смотрю". [unwatched] is the badge, null when the card shows none. */
data class SeriesEntry(val title: String, val unwatched: Int?)

/** The join of the layers. Pure, with unit tests. */
object LibraryRules {
    private val INVISIBLE = Regex("[\u2060\u200B\u200C\u200D\uFEFF\u00AD]")
    private val YEAR = Regex("""\s*\(\d{4}\)\s*$""")
    private val EPISODE = Regex("""S(\d+)E(\d+)""", RegexOption.IGNORE_CASE)
    private val YOUTUBE = Regex("""^https://www\.youtube\.com/watch\?v=[\w-]+""")
    private const val SAME_VIEW_MS = 3 * 3_600_000L
    /** From this part on, a title counts as finished: the rest is the end titles. */
    private const val FINISHED = 0.95

    /** KinoPub writes "Блуи (2019)" in its history and "Блуи / Bluey" in TV Provider. Both give "блуи". */
    fun key(title: String): String =
        YEAR.replace(INVISIBLE.replace(title, "").substringBefore(" / "), "").trim().lowercase().replace('ё', 'е')

    /** "S1E2" from "ЯГА S1E2 Человек в огне" or from the season and episode numbers. */
    fun part(item: WatchNextItem): String? {
        item.episodeTitle?.let(EPISODE::find)?.let { m -> return "S${m.groupValues[1].toInt()}E${m.groupValues[2].toInt()}" }
        return if (item.season != null && item.episode != null) "S${item.season}E${item.episode}" else item.episodeTitle
    }

    fun entry(item: WatchNextItem) = WatchEntry(
        item.packageName, item.title, part(item), item.lastEngagedMillis, item.positionMillis, item.durationMillis, item.intentUri?.let(::shortLink),
    )

    /** YouTube adds long tracking parameters that the link does not need. */
    fun shortLink(uri: String): String = YOUTUBE.find(uri)?.value ?: uri

    /** True when entries can be missing between two syncs. Entries older than the first sync are no gap. */
    fun gap(old: LibraryData, read: ReadResult<WatchEntry>, full: Boolean): Boolean = when {
        read.complete -> !full && old.historyGap
        full -> old.history.isNotEmpty() && read.items.none { it in old.history }
        else -> old.history.isNotEmpty()
    }

    fun finished(e: WatchEntry): Boolean = e.durationMs > 0 && e.positionMs >= e.durationMs * FINISHED

    /**
     * The watched titles, newest first. An entry of TV Provider or of the journal adds its position and link to the
     * history entry of the same view, and stays on its own when there is none.
     */
    fun watched(history: List<WatchEntry>, journal: List<WatchEntry>, rows: List<WatchEntry>): List<WatchEntry> {
        val out = history.toMutableList()
        for (j in journal) {
            val i = out.indexOfFirst { same(it, j) && kotlin.math.abs(it.at - j.at) <= SAME_VIEW_MS }
            if (i >= 0) out[i] = fill(out[i], j) else out += j
        }
        for (r in rows.filter { it.positionMs > 0 }) {
            val i = out.indices.filter { same(out[it], r) && (r.part == null || out[it].part == null || r.part == out[it].part) }
                .maxByOrNull { out[it].at }
            if (i != null) out[i] = fill(out[i], r) else out += r
        }
        // A link opens the title, so it is good for each episode of it.
        val links = rows.filter { it.link != null }.associate { (it.app to key(it.title)) to it.link }
        return out.map { if (it.link == null) it.copy(link = links[it.app to key(it.title)]) else it }.sortedByDescending { it.at }
    }

    private fun same(a: WatchEntry, b: WatchEntry) = a.app == b.app && key(a.title) == key(b.title)

    private fun fill(a: WatchEntry, b: WatchEntry) = a.copy(
        part = a.part ?: b.part,
        positionMs = if (a.positionMs > 0) a.positionMs else b.positionMs,
        durationMs = if (a.durationMs > 0) a.durationMs else b.durationMs,
        link = a.link ?: b.link,
    )
}
