package io.github.henry753951.airplayremote.library

import io.github.henry753951.airplayremote.mcp.UiNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class KinoPubReaderTest {
    private fun node(id: String, text: String? = null, desc: String? = null, left: Int = 0, right: Int = 300) =
        UiNode("android.widget.TextView", text, desc, "watch.kino:id/$id", left, 0, right, 50)

    private fun row(title: String?, part: String?, date: String?) =
        listOfNotNull(title?.let { node("title", it) }, part?.let { node("part", it) }, date?.let { node("seenDate", it) })

    private fun at(d: Int, h: Int, m: Int) = LocalDateTime.of(2027, 1, d, h, m).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun seen(title: String, part: String?, at: Long) = WatchEntry("watch.kino", title, part, at)

    /** The app: a start screen with a menu button, the menu, then the pages of one list. */
    private class FakeApp(val start: List<UiNode>, val menu: List<UiNode>, val list: List<UiNode>, val pages: List<List<UiNode>>) : AppScreen {
        var time = 0L
        var front = "watch.kino"
        var backs = 0
        var page = -1
        private var screen = start
        private var deep = false
        private var splashUntil = 0L

        fun startSlow(ms: Long) { startDeep(); splashUntil = ms }

        fun startDeep() { deep = true; screen = listOf(UiNode("View", "player", null, null, 0, 0, 9, 9)) }
        override fun app() = front
        override fun nodes() = screen
        override fun launch(pkg: String) = Unit
        override fun click(index: Int): Boolean {
            if (screen === menu) show(0) else if (screen[index].desc == "open") screen = menu
            return true
        }
        override fun scroll(index: Int): Boolean = (page + 1 < pages.size).also { if (it) show(page + 1) }
        override fun back() { backs++; if (deep) { deep = false; screen = start } }
        override fun settle(timeoutMs: Long) {
            time += 500
            if (splashUntil > 0 && time >= splashUntil) { deep = false; splashUntil = 0; screen = start }
        }
        override fun now() = time
        private fun show(i: Int) { page = i; screen = list + pages[i] }
    }

    private fun history(vararg pages: List<UiNode>) = FakeApp(
        listOf(UiNode("ImageButton", null, "open", null, 0, 0, 99, 99)), listOf(node("nav_isee"), node("nav_history")),
        listOf(node("recyclerView")), pages.toList(),
    )

    private val reader = { app: AppScreen -> KinoPubReader(app, ZoneOffset.UTC) }

    @Test fun joinsARowThatTheScreenEdgeCuts() {
        val app = history(
            row("Блуи (2019)", "S3E49", "01.01.27 09:56") + row("Аватар (2026)", "S1E2", null),
            row(null, "S1E2", "01.01.27 08:54") + row("Фильм (2020)", null, "01.01.27 07:00"),
        )
        val r = reader(app).history(emptySet(), 60_000)
        assertTrue(r.complete)
        assertEquals(
            listOf(seen("Блуи (2019)", "S3E49", at(1, 9, 56)), seen("Аватар (2026)", "S1E2", at(1, 8, 54)), seen("Фильм (2020)", null, at(1, 7, 0))),
            r.items,
        )
    }

    @Test fun aRestOfAWholeRowGivesNoSecondEntry() {
        val app = history(row("А", "S1E1", "01.01.27 09:00"), row(null, null, "01.01.27 09:00") + row("Б", null, "01.01.27 08:00"))
        assertEquals(listOf("А", "Б"), reader(app).history(emptySet(), 60_000).items.map { it.title })
    }

    @Test fun stopsAtAKnownEntry() {
        val app = history(row("Новое", null, "02.01.27 10:00") + row("Старое", null, "01.01.27 10:00"), row("Дальше", null, "01.01.27 09:00"))
        val r = reader(app).history(setOf(seen("Старое", null, at(1, 10, 0))), 60_000)
        assertEquals(listOf("Новое"), r.items.map { it.title })
        assertTrue(r.complete)
        assertEquals(0, app.page)
    }

    @Test fun aTimeLimitLeavesTheReadIncomplete() {
        val app = history(*Array(50) { i -> row("Т$i", null, "01.01.27 10:${10 + i}") })
        val r = reader(app).history(emptySet(), 5_000)
        assertFalse(r.complete)
        assertTrue(r.items.size in 2..20)
    }

    @Test fun goesBackFromADeepScreen() {
        val app = history(row("А", null, "01.01.27 09:00")).apply { startDeep() }
        assertEquals(1, reader(app).history(emptySet(), 60_000).items.size)
        assertEquals(1, app.backs)
    }

    @Test fun waitsForTheStartScreenAndDoesNotCloseTheApp() {
        val app = history(row("А", null, "01.01.27 09:00")).apply { startSlow(4_000) }
        assertEquals(1, reader(app).history(emptySet(), 60_000).items.size)
        assertEquals(0, app.backs)
    }

    @Test fun stopsWhenAnotherAppComesToTheFront() {
        val app = history(row("А", null, "01.01.27 09:00"))
        val ui = object : AppScreen by app {
            override fun app() = if (app.page >= 0) "dev.telik.tv" else "watch.kino"
        }
        assertThrows(ReaderError::class.java) { reader(ui).history(emptySet(), 60_000) }
    }

    @Test fun readsTheUnwatchedCountOfEachSeries() {
        val cut = listOf(node("badge_notification", "20", left = 200, right = 290))
        val app = FakeApp(
            listOf(UiNode("ImageButton", null, "open", null, 0, 0, 99, 99)), listOf(node("nav_isee")), listOf(node("type_spinner"), node("gridview")),
            listOf(
                listOf(node("text", "Блуи"), node("text2"), node("badge_notification", "5", left = 250, right = 290), node("text", "Конец", left = 300, right = 600)) + cut,
                listOf(node("text", "Симпсоны"), node("badge_notification", "23", left = 250, right = 290)),
            ),
        )
        assertEquals(
            listOf(SeriesEntry("Блуи", 5), SeriesEntry("Конец", null), SeriesEntry("Симпсоны", 23)),
            reader(app).series(60_000).items,
        )
    }
}
