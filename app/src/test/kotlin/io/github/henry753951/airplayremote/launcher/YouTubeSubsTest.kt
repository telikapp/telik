package io.github.henry753951.airplayremote.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeSubsTest {
    private val yt = "com.google.android.youtube.tv"
    private val a = "UCSMOQeBJ2RAnuFungnQOxLg"
    private val b = "UC_x5XG1OV2P6uZZ5FSM9Ttw"

    private fun v(id: String, ch: String = a, at: String = "2026-12-0${id.last()}T10:00:00+00:00", short: Boolean = false) =
        YtVideo(id.padEnd(11, 'x'), ch, "T$id", at, short)

    private fun preview(pkg: String, title: String) = PreviewItem(pkg, title, "https://x/$title.jpg", null, 0)

    @Test fun parsesIdsLinksHandlesAndTakeoutRows() {
        val text = """
            Channel Id,Channel Url,Channel Title
            $a,http://www.youtube.com/channel/$a,Blender @notahandle
            https://www.youtube.com/@LinusTechTips
            @mkbhd, @Veritasium
            https://youtube.com/channel/$b?sub_confirmation=1
            mail me at someone@example.com
            nothing here
        """.trimIndent()
        assertEquals(listOf(a, "@LinusTechTips", "@mkbhd", "@Veritasium", b), YouTubeSubs.parseInput(text))
    }

    @Test fun inputDropsRepeatsAndKeepsAtMost200() {
        assertEquals(listOf("@Abc"), YouTubeSubs.parseInput("@Abc\n@abc\nhttps://www.youtube.com/@ABC"))
        assertEquals(listOf(a, b), YouTubeSubs.parseInput("$a, $b, $a"))
        val many = (1..250).joinToString("\n") { "@chan$it" }
        assertEquals(200, YouTubeSubs.parseInput(many).size)
    }

    @Test fun parsesAFeed() {
        val xml = """<?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns:yt="http://www.youtube.com/xml/schemas/2015"><title>Blender</title>
             <entry>
              <id>yt:video:x-IFZHHKrW8</id><yt:videoId>x-IFZHHKrW8</yt:videoId><yt:channelId>$a</yt:channelId>
              <title>PAINT &amp; Bye 2026! &#8212; &#x41;</title>
              <link rel="alternate" href="https://www.youtube.com/watch?v=x-IFZHHKrW8"/>
              <published>2026-11-24T17:49:58+00:00</published>
             </entry>
             <entry>
              <yt:videoId>shortsVid01</yt:videoId><yt:channelId>$a</yt:channelId><title>A short</title>
              <link rel="alternate" href="https://www.youtube.com/shorts/shortsVid01"/>
              <published>2026-11-25T10:00:00+00:00</published>
             </entry>
             <entry><yt:videoId>bad id</yt:videoId><yt:channelId>$a</yt:channelId><title>Bad</title></entry>
            </feed>"""
        val out = YouTubeSubs.parseFeed(xml)
        assertEquals(2, out.size)
        assertEquals(YtVideo("x-IFZHHKrW8", a, "PAINT & Bye 2026! — A", "2026-11-24T17:49:58+00:00", false), out[0])
        assertTrue(out[1].short)
    }

    @Test fun findsTheChannelIdOnAHandlePage() {
        assertEquals(a, YouTubeSubs.channelIdFromPage("""<head><link rel="canonical" href="https://www.youtube.com/channel/$a"></head>"""))
        assertEquals(b, YouTubeSubs.channelIdFromPage("""{"metadata":{"externalId":"$b","title":"x"}}"""))
        assertNull(YouTubeSubs.channelIdFromPage("<html>consent</html>"))
    }

    @Test fun pickTakesNewestWithoutShortsAndTwoPerChannel() {
        val videos = listOf(v("1"), v("2"), v("3"), v("4", short = true), v("5", ch = b), v("6", ch = b, at = "2025-01-01T00:00:00+00:00"))
        assertEquals(listOf("5", "3", "2", "6"), YouTubeSubs.pick(videos).map { it.title.removePrefix("T") })
        assertEquals(1, YouTubeSubs.pick(videos, max = 1).size)
    }

    @Test fun shelfDropsYouTubeChannelsAndUsesSubscriptions() {
        val previews = mapOf(yt to listOf(preview(yt, "Selo gori")), "other" to listOf(preview("other", "Film")))
        val out = YouTubeSubs.shelf(previews, listOf(v("1"), v("2", ch = b)), setOf(yt, "other"))
        assertEquals(listOf("T2", "T1"), out.getValue(yt).map { it.title })
        assertEquals("https://i.ytimg.com/vi/2xxxxxxxxxx/hqdefault.jpg", out.getValue(yt)[0].artUri)
        assertEquals("intent://www.youtube.com/watch?v=2xxxxxxxxxx#Intent;scheme=https;package=$yt;end", out.getValue(yt)[0].intentUri)
        assertEquals(listOf("Film"), out.getValue("other").map { it.title })
    }

    @Test fun withoutSubscriptionsYouTubeGetsWatchNext() {
        val previews = mapOf(yt to listOf(preview(yt, "Selo gori")))
        val shelf = YouTubeSubs.shelf(previews, emptyList(), setOf(yt))
        assertTrue(yt !in shelf)
        val watchNext = WatchNextItem(1, yt, "My video", null, null, null, "https://i.ytimg.com/vi/abc/hq.jpg", "https://www.youtube.com/watch?v=abc", 1, 0, 0)
        assertEquals(listOf("My video"), AppPreviews.withWatchNext(shelf, listOf(watchNext)).getValue(yt).map { it.title })
    }

    @Test fun videosSurviveTheCacheJson() {
        val videos = listOf(v("1"), v("2", ch = b, short = true))
        assertEquals(videos, YouTubeSubs.videosFromJson(org.json.JSONArray(YouTubeSubs.videosToJson(videos).toString())))
    }
}
