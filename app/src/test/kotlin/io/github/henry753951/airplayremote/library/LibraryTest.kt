package io.github.henry753951.airplayremote.library

import io.github.henry753951.airplayremote.launcher.NowPlaying
import io.github.henry753951.airplayremote.launcher.WatchNextItem
import io.github.henry753951.airplayremote.mcp.LibrarySource
import io.github.henry753951.airplayremote.mcp.NextRow
import io.github.henry753951.airplayremote.mcp.ToolError
import io.github.henry753951.airplayremote.mcp.librarySyncTool
import io.github.henry753951.airplayremote.mcp.libraryTool
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class LibraryTest {
    private val kino = "watch.kino"
    private val day = 86_400_000L
    private val now = 20_000 * day

    private fun item(title: String, episode: String?, season: String? = null, number: String? = null) =
        WatchNextItem(1, kino, title, episode, season, number, null, "x://1", 0, 0, 0)

    @Test fun oneKeyForBothSpellingsOfATitle() {
        assertEquals("блуи", LibraryRules.key("Блуи (2019)"))
        assertEquals("блуи", LibraryRules.key("Блуи / Bluey"))
        assertEquals("елки", LibraryRules.key("Ё\u2060лки"))
    }

    @Test fun findsTheEpisode() {
        assertEquals("S1E2", LibraryRules.part(item("Яга", "ЯГА S1E2 Человек в огне")))
        assertEquals("S3E4", LibraryRules.part(item("X", null, "3", "4")))
        assertEquals("Pilot", LibraryRules.part(item("X", "Pilot")))
        assertNull(LibraryRules.part(item("X", null)))
    }

    @Test fun shortensTheLinksOfYouTube() {
        assertEquals("https://www.youtube.com/watch?v=a-_1", LibraryRules.shortLink("https://www.youtube.com/watch?v=a-_1&launch=launcher&x=y"))
        assertEquals("tvrecommendation://app/playback/0/1", LibraryRules.shortLink("tvrecommendation://app/playback/0/1"))
    }

    @Test fun joinsTheLayers() {
        val history = listOf(WatchEntry(kino, "Блуи (2019)", "S1E2", 200), WatchEntry(kino, "Блуи (2019)", "S1E1", 100))
        val rows = listOf(
            WatchEntry(kino, "Блуи / Bluey", "S1E2", 0, 60, 100, "x://blue"),
            WatchEntry("tv", "Invasion", null, 150, 5, 10, "x://inv"),
            WatchEntry(kino, "Не начато", null, 0, 0, 0, "x://no"),
        )
        val out = LibraryRules.watched(history, emptyList(), rows)
        assertEquals(listOf("S1E2", null, "S1E1"), out.map { it.part })
        assertEquals(60L, out[0].positionMs)
        assertEquals(0L, out[2].positionMs)
        assertEquals("x://blue", out[2].link)
    }

    @Test fun theJournalDoesNotDoubleAView() {
        val history = listOf(WatchEntry(kino, "А", null, 10_000))
        val out = LibraryRules.watched(history, listOf(WatchEntry(kino, "А", null, 20_000, 5, 9), WatchEntry("yt", "Б", null, 30_000)), emptyList())
        assertEquals(listOf("Б", "А"), out.map { it.title })
        assertEquals(5L, out[1].positionMs)
    }

    private fun media(title: String, playing: Boolean = true, pos: Long = 0) = NowPlaying("yt", title, "Channel", null, playing, false, 0, 600_000, pos)

    @Test fun theJournalKeepsAnEntryAfterAMinuteOfPlay() {
        val saved = mutableListOf<WatchEntry>()
        val j = WatchJournal(saved::add)
        j.sample(1_000, media("A"))
        j.tick(50_000)
        j.sample(55_000, media("A", playing = false, pos = 54_000))
        j.tick(500_000)
        assertTrue(saved.isEmpty())
        j.sample(600_000, media("A", pos = 54_000))
        j.sample(620_000, media("B"))
        assertEquals(WatchEntry("yt", "A", "Channel", 1_000, 74_000, 600_000), saved.last())
        j.sample(630_000, null)
        assertEquals(setOf("A"), saved.map { it.title }.toSet())
    }

    @Test fun aGapIsOnlyBetweenTwoSyncs() {
        val a = WatchEntry(kino, "А", null, 1)
        val b = WatchEntry(kino, "Б", null, 2)
        val old = LibraryData(history = listOf(a))
        assertFalse(LibraryRules.gap(LibraryData(), ReadResult(listOf(a), false), full = false))
        assertTrue(LibraryRules.gap(old, ReadResult(listOf(b), false), full = false))
        assertFalse(LibraryRules.gap(old, ReadResult(listOf(b), true), full = false))
        assertTrue(LibraryRules.gap(old.copy(historyGap = true), ReadResult(listOf(b), true), full = false))
        assertFalse(LibraryRules.gap(old, ReadResult(listOf(b, a), false), full = true))
        assertTrue(LibraryRules.gap(old, ReadResult(listOf(b), false), full = true))
    }

    @Test fun theFileKeepsEverything() {
        val d = LibraryData(
            listOf(WatchEntry(kino, "А \"Б\"", "S1E1", 5, 6, 7, "x://1"), WatchEntry(kino, "В", null, 4)), 9, true,
            listOf(SeriesEntry("С", 3), SeriesEntry("Д", null)), 8, listOf(WatchEntry("yt", "J", null, 1)),
        )
        assertEquals(d, LibraryFormat.read(LibraryFormat.write(d)))
    }

    private inner class Source(var d: LibraryData) : LibrarySource {
        var synced: String? = null
        override fun data() = d
        override fun watchNext() = listOf(
            NextRow(WatchEntry("tv", "Movie", null, now - day, 50_000, 100_000, "x://m"), true),
            NextRow(WatchEntry("tv", "Done", null, now - day, 99_000, 100_000, "x://d"), true),
            NextRow(WatchEntry("tv", "Next", "S1E3", 0, 0, 0, "x://n"), false),
        )
        override fun suggested() = listOf(WatchEntry("com.netflix.ninja", "Lupin", null, 0))
        override fun usage(days: Int): Map<String, Long>? = null
        override fun journalOn() = false
        override fun installed() = setOf(kino, "com.netflix.ninja")
        override fun sync(what: String, full: Boolean, seconds: Int) = "$what $full $seconds".also { synced = it }
        override fun forget() { d = LibraryData() }
        override fun now() = now
    }

    private val src = Source(LibraryData(listOf(WatchEntry(kino, "Блуи (2019)", "S1E2", now - 9 * day)), now - 60_000, true, listOf(SeriesEntry("Блуи", 5)), now))
    private fun call(args: String) = libraryTool(src, ZoneOffset.UTC).run(JSONObject(args)).text

    @Test fun theToolAnswersWithTheGaps() {
        val all = call("{}")
        assertTrue(all, all.startsWith("3 watched\n2024-10-03 00:00 tv \"Movie\" pos=0:50 len=1:40 uri=x://m"))
        assertTrue(all, all.contains("read 1 min ago, goes back to 2024-09-25. It can have a gap"))
        assertTrue(all, all.contains("no history from com.netflix.ninja"))
        assertFalse(call("""{"days":3}""").contains("Блуи"))
        assertTrue(call("""{"query":"блу"}""").startsWith("1 watched"))
        assertTrue(call("""{"list":"continue"}""").startsWith("1 unfinished"))
        assertTrue(call("""{"list":"new"}""").contains("watch.kino \"Блуи\" unwatched=5"))
        assertEquals("1 suggested\ncom.netflix.ninja \"Lupin\"", call("""{"list":"suggested"}"""))
        assertThrows(ToolError::class.java) { call("""{"list":"apps"}""") }
    }

    @Test fun theSyncHasALimit() {
        librarySyncTool(src).run(JSONObject("""{"what":"history","seconds":500}"""))
        assertEquals("history false 90", src.synced)
        librarySyncTool(src).run(JSONObject("""{"what":"forget"}"""))
        assertTrue(src.d.history.isEmpty())
    }
}
