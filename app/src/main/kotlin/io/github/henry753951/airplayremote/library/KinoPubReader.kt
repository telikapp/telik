package io.github.henry753951.airplayremote.library

import io.github.henry753951.airplayremote.mcp.UiNode
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The screen of the TV for a reader. The Android side is in `mcp/TvLibrary.kt`. */
interface AppScreen {
    /** The package in front. */
    fun app(): String?
    fun nodes(): List<UiNode>
    fun launch(pkg: String)
    /** Clicks node [index] of the last [nodes]. */
    fun click(index: Int): Boolean
    /** One page down in node [index] of the last [nodes]. False at the end. */
    fun scroll(index: Int): Boolean
    fun back()
    /** Waits until the screen changed and is quiet, for [timeoutMs] at most. */
    fun settle(timeoutMs: Long)
    fun now(): Long
}

/** A sync that cannot go on. The text goes to the agent. */
class ReaderError(message: String) : Exception(message)

/** [complete]: the reader came to a known entry or to the end of the list. */
data class ReadResult<T>(val items: List<T>, val complete: Boolean)

/**
 * Reads the screens "История" and "Я смотрю" of the KinoPub app (spec 035 FR-002). It uses the login of the app and only
 * the text that the app shows. Pure, with unit tests.
 */
class KinoPubReader(private val ui: AppScreen, private val zone: ZoneId = ZoneId.systemDefault()) {
    /** [marker] is only on this screen: the start screen also has a "gridview" with "text". */
    private class Page(val marker: String, val list: String, val row: String)

    private class Row(val title: String?, var part: String? = null, var date: Long? = null)

    fun history(known: Set<WatchEntry>, deadline: Long): ReadResult<WatchEntry> {
        open("nav_history", deadline)
        val out = LinkedHashSet<WatchEntry>()
        var cut: Row? = null
        val complete = pages(Page("recyclerView", "recyclerView", "seenDate"), deadline) { nodes ->
            val rows = rows(nodes)
            // The screen edge can cut a row: the title is on one page and the date is on the next page.
            val head = rows.firstOrNull()?.takeIf { it.title == null }
            cut?.let { c -> if (head?.date != null) entry(Row(c.title, c.part ?: head.part, head.date))?.let(out::add) }
            rows.mapNotNullTo(out, ::entry)
            cut = rows.lastOrNull()?.takeIf { it.title != null && it.date == null }
            out.any { it in known }
        }
        return ReadResult(out.filter { it !in known }, complete)
    }

    fun series(deadline: Long): ReadResult<SeriesEntry> {
        open("nav_isee", deadline)
        val out = LinkedHashMap<String, SeriesEntry>()
        val complete = pages(Page("type_spinner", "gridview", "text"), deadline) { nodes ->
            for (s in cards(nodes)) if (out[s.title]?.unwatched == null) out[s.title] = s
            false
        }
        return ReadResult(out.values.toList(), complete)
    }

    /** From any screen of the app to a screen of its side menu. */
    private fun open(menuId: String, deadline: Long) {
        ui.launch(APP)
        var backs = 0
        var waitUntil = ui.now() + START_MS
        while (ui.now() < deadline) {
            ui.settle(STEP_MS)
            val nodes = ui.nodes()
            val item = nodes.indexOfFirst { it.visible && id(it) == menuId }
            val menu = nodes.indexOfFirst { it.visible && it.desc == "open" }
            when {
                ui.app() != APP || nodes.none { it.visible } -> Unit
                item >= 0 -> {
                    ui.click(item)
                    return
                }
                menu >= 0 -> ui.click(menu)
                // The start screen has no menu, and Back closes the app there.
                ui.now() < waitUntil -> Unit
                backs++ < MAX_BACKS -> {
                    ui.back()
                    waitUntil = ui.now() + BACK_MS
                }
                else -> throw ReaderError("KinoPub shows no menu: open its main screen and try again")
            }
        }
        throw ReaderError("KinoPub did not open its menu in time")
    }

    /** Gives each page to [page] until it returns true, the list ends, or the time is over. */
    private fun pages(screen: Page, deadline: Long, page: (List<UiNode>) -> Boolean): Boolean {
        awaitRows(screen, deadline)
        var ends = 0
        while (true) {
            val nodes = ui.nodes()
            if (ui.app() != APP || nodes.none { id(it) == screen.marker }) throw ReaderError("stopped: another screen came to the front")
            if (page(nodes)) return true
            if (ui.now() >= deadline) return false
            val list = nodes.indexOfFirst { id(it) == screen.list }
            if (list >= 0 && ui.scroll(list)) ends = 0 else if (++ends > MAX_ENDS) return true
            // At the end, the app can still load the next part of the list.
            ui.settle(if (ends > 0) LOAD_MS else STEP_MS)
        }
    }

    private fun awaitRows(screen: Page, deadline: Long) {
        while (ui.nodes().let { n -> n.none { id(it) == screen.marker } || n.none { id(it) == screen.row } }) {
            if (ui.now() >= deadline) throw ReaderError("KinoPub showed no list in time")
            ui.settle(STEP_MS)
        }
    }

    private fun rows(nodes: List<UiNode>): List<Row> {
        val out = ArrayList<Row>()
        for (n in nodes) {
            val text = n.text?.takeIf { it.isNotBlank() } ?: continue
            when (id(n)) {
                "title" -> out += Row(text.trim())
                "part" -> current(out).part = text.trim()
                "seenDate" -> current(out).date = date(text)
            }
        }
        return out
    }

    private fun current(rows: MutableList<Row>): Row = rows.lastOrNull() ?: Row(null).also { rows += it }

    private fun entry(r: Row): WatchEntry? {
        val title = r.title ?: return null
        return r.date?.let { WatchEntry(APP, title, r.part, it) }
    }

    private fun date(text: String): Long? = runCatching {
        LocalDateTime.parse(text.trim(), DATE).atZone(zone).toInstant().toEpochMilli()
    }.getOrNull()

    /** The badge comes before the next title, with hidden nodes between, and in the column of its title. Only the title or the badge of a cut card can show. */
    private fun cards(nodes: List<UiNode>): List<SeriesEntry> {
        val out = ArrayList<SeriesEntry>()
        nodes.forEachIndexed { i, n ->
            val title = n.text?.trim()
            if (id(n) != "text" || title.isNullOrEmpty()) return@forEachIndexed
            val badge = nodes.drop(i + 1).takeWhile { id(it) != "text" }
                .firstOrNull { id(it) == "badge_notification" && it.left >= n.left && it.left <= n.right }
            out += SeriesEntry(title, badge?.text?.trim()?.toIntOrNull())
        }
        return out
    }

    private fun id(n: UiNode) = n.viewId?.removePrefix("$APP:id/")

    companion object {
        const val APP = "watch.kino"
        private val DATE = DateTimeFormatter.ofPattern("dd.MM.yy HH:mm")
        private const val STEP_MS = 1_200L
        private const val START_MS = 8_000L
        private const val BACK_MS = 1_500L
        private const val LOAD_MS = 2_000L
        private const val MAX_BACKS = 4
        private const val MAX_ENDS = 1
    }
}
