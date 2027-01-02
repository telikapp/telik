package io.github.henry753951.airplayremote.mcp

import io.github.henry753951.airplayremote.library.LibraryData
import io.github.henry753951.airplayremote.library.LibraryRules
import io.github.henry753951.airplayremote.library.WatchEntry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** A program of TV Provider with its kind: a started one, or one that the app offers next. */
class NextRow(val entry: WatchEntry, val started: Boolean)

/** What the library tools need from the TV. The Android side is [TvLibrary]. */
interface LibrarySource {
    fun data(): LibraryData
    fun watchNext(): List<NextRow>
    fun suggested(): List<WatchEntry>
    /** Time in front in ms for each app, or null without usage access. */
    fun usage(days: Int): Map<String, Long>?
    fun journalOn(): Boolean
    /** Apps on this TV, to name those with no history. */
    fun installed(): Set<String>
    /** Reads KinoPub and gives the text of the answer. */
    fun sync(what: String, full: Boolean, seconds: Int): String
    fun forget()
    fun now(): Long
}

/** Spec 035: what the user watched, from all layers in one answer. It changes nothing on the screen. */
internal fun libraryTool(src: LibrarySource, zone: ZoneId = ZoneId.systemDefault()) = McpTool(
    "library",
    "What the user watched, in all apps, with no screen work. list: watched (history with times), continue (unfinished), " +
        "new (next and unwatched episodes), suggested (rows that apps offer), apps (time in each app). KinoPub history " +
        "comes from the last library_sync: the answer gives its age.",
    listOf(
        "list?" to "enum(watched|continue|new|suggested|apps):default watched",
        "package?" to "string:only this app",
        "query?" to "string:part of a title",
        "days?" to "integer:only the last days; for apps default 7",
        "max?" to "integer:default 50, max 500",
    ),
) { a ->
    val days = a.intOrNull("days")?.coerceIn(1, 3650)
    val max = (a.intOrNull("max") ?: 50).coerceIn(1, 500)
    val view = LibraryView(src, zone, a.strOrNull("package"), a.strOrNull("query"), days, max)
    ToolResult(
        when (val list = a.strOrNull("list") ?: "watched") {
            "watched" -> view.watched()
            "continue" -> view.unfinished()
            "new" -> view.news()
            "suggested" -> view.suggested()
            "apps" -> view.apps()
            else -> throw ToolError("unknown list: $list")
        },
    )
}

internal fun librarySyncTool(src: LibrarySource) = McpTool(
    "library_sync",
    "Reads the history and the series list of KinoPub into library. Telik opens the app on the TV for some seconds, then " +
        "goes Home. Not while something plays. Later syncs read only the new part. Call it when library shows old data.",
    listOf(
        "what?" to "enum(all|history|series|forget):default all. forget deletes the stored library",
        "full?" to "boolean:read all the history again, default false",
        "seconds?" to "integer:time limit, 10-90, default 40",
    ),
    action = true,
) { a ->
    when (val what = a.strOrNull("what") ?: "all") {
        "forget" -> {
            src.forget()
            ToolResult("the stored library is deleted")
        }
        "all", "history", "series" -> ToolResult(src.sync(what, a.boolOr("full", false), (a.intOrNull("seconds") ?: 40).coerceIn(10, 90)))
        else -> throw ToolError("unknown what: $what")
    }
}

private class LibraryView(
    private val src: LibrarySource,
    private val zone: ZoneId,
    private val app: String?,
    private val query: String?,
    private val days: Int?,
    private val max: Int,
) {
    private val format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val data = src.data()

    fun watched(): String {
        val rows = src.watchNext().filter { it.started }.map { it.entry }
        return answer("watched", LibraryRules.watched(data.history, data.journal, rows))
    }

    fun unfinished(): String {
        val rows = src.watchNext().filter { it.started && it.entry.positionMs > 0 && !LibraryRules.finished(it.entry) }
        return answer("unfinished", rows.map { it.entry }.sortedByDescending { it.at })
    }

    fun news(): String {
        val next = src.watchNext().filter { !it.started }.map { it.entry }.sortedByDescending { it.at }
        val lines = if (app != null && app != KINOPUB) emptyList() else data.series
            .filter { (it.unwatched ?: 0) > 0 && matches(it.title) }
            .map { "$KINOPUB ${quote(it.title)} unwatched=${it.unwatched}" }
        return answer("next", next) + "\n${lines.size} KinoPub series with unwatched episodes" +
            lines.take(max).joinToString("") { "\n$it" } + "\n" + age("KinoPub series", data.seriesAt)
    }

    fun suggested(): String = answer("suggested", src.suggested(), notes = false)

    fun apps(): String {
        val d = days ?: 7
        val usage = src.usage(d) ?: throw ToolError(NO_USAGE)
        val lines = usage.filter { it.value >= 60_000 && (app == null || it.key == app) }.entries.sortedByDescending { it.value }
            .map { "${it.key} ${it.value / 3_600_000}h ${it.value / 60_000 % 60}m" }
        return "time in apps, last $d days" + lines.take(max).joinToString("") { "\n$it" }
    }

    private fun matches(title: String) = query == null || LibraryRules.key(title).contains(LibraryRules.key(query)) ||
        title.contains(query, ignoreCase = true)

    private fun answer(name: String, all: List<WatchEntry>, notes: Boolean = true): String {
        val since = days?.let { src.now() - it * 86_400_000L }
        val hits = all.filter { (app == null || it.app == app) && matches(it.title) && (since == null || it.at >= since) }
        val head = "${hits.size} $name" + if (hits.size > max) ", $max shown" else ""
        return head + hits.take(max).joinToString("") { "\n" + line(it) } + if (notes) "\n" + notes() else ""
    }

    private fun line(e: WatchEntry): String {
        val at = if (e.at > 0) format.format(Instant.ofEpochMilli(e.at).atZone(zone)) + " " else ""
        return at + e.app + " " + quote(e.title) + (e.part?.let { " " + quote(it) } ?: "") +
            (if (e.positionMs > 0) " pos=" + clock(e.positionMs) else "") +
            (if (e.durationMs >= 1_000) " len=" + clock(e.durationMs) else "") +
            (if (LibraryRules.finished(e)) " finished" else "") + (e.link?.let { " uri=$it" } ?: "")
    }

    /** FR-008: what the answer does not have. */
    private fun notes(): String = buildList {
        if (KINOPUB in src.installed()) {
            val from = data.history.lastOrNull()?.let { ", goes back to " + format.format(Instant.ofEpochMilli(it.at).atZone(zone)).take(10) }.orEmpty()
            add(age("KinoPub history", data.historyAt) + from + if (data.historyGap) ". It can have a gap: call library_sync full=true" else "")
        }
        val silent = NO_HISTORY.filter { it in src.installed() }
        if (silent.isNotEmpty()) {
            val journal = if (src.journalOn()) "the journal on this TV is on" else "the journal on this TV is off (Telik settings)"
            add("no history from ${silent.joinToString()}: $journal")
        }
    }.joinToString("\n")

    private fun age(name: String, at: Long) =
        if (at == 0L) "$name: not read yet, call library_sync" else "$name: read ${(src.now() - at) / 60_000} min ago"

    private fun quote(s: String) = "\"" + UiTree.clean(s).replace('\n', ' ').replace('"', '\'') + "\""

    private fun clock(ms: Long): String {
        val t = ms / 1000
        return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
    }
}

private const val KINOPUB = "watch.kino"
private val NO_HISTORY = listOf("com.netflix.ninja", "com.amazon.amazonvideo.livingroom", "com.google.android.youtube.tvmusic")
internal const val NO_USAGE =
    "Telik has no usage access. Turn it on in the TV settings: Apps > Special app access > Usage access > Telik."
