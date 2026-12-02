package io.github.henry753951.airplayremote.ancs

import io.github.henry753951.airplayremote.launcher.NowPlaying
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AmsTest {
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    private fun update(entity: Int, attribute: Int, flags: Int, value: String) =
        bytes(entity, attribute, flags) + value.toByteArray(Charsets.UTF_8)

    @Test fun buildsTheSubscriptions() {
        assertArrayEquals(bytes(0, 0, 1, 2), Ams.subscribe(Ams.ENTITY_PLAYER, Ams.PLAYER_NAME, Ams.PLAYER_PLAYBACK, Ams.PLAYER_VOLUME))
        assertArrayEquals(
            bytes(2, 0, 1, 2, 3),
            Ams.subscribe(Ams.ENTITY_TRACK, Ams.TRACK_ARTIST, Ams.TRACK_ALBUM, Ams.TRACK_TITLE, Ams.TRACK_DURATION),
        )
        assertArrayEquals(bytes(2, 2), Ams.select(Ams.ENTITY_TRACK, Ams.TRACK_TITLE))
        assertArrayEquals(bytes(3), Ams.command(Ams.CMD_NEXT))
    }

    @Test fun parsesAnUpdate() {
        val u = Ams.parseUpdate(update(2, 2, 0, "Песня"))!!
        assertEquals(Ams.ENTITY_TRACK, u.entity)
        assertEquals(Ams.TRACK_TITLE, u.attribute)
        assertFalse(u.truncated)
        assertEquals("Песня", u.value)
    }

    @Test fun readsTheTruncatedFlag() {
        assertTrue(Ams.parseUpdate(update(2, 2, 1, "Long"))!!.truncated)
    }

    @Test fun anEmptyValueIsEmpty() {
        assertEquals("", Ams.parseUpdate(bytes(0, 0, 0))!!.value)
    }

    @Test fun aShortPacketGivesNull() {
        assertNull(Ams.parseUpdate(bytes(0, 0)))
    }

    @Test fun parsesThePlaybackInformation() {
        assertEquals(Ams.Playback(1, 1.0f, 12.345), Ams.parsePlayback("1,1.0,12.345"))
        assertEquals(Ams.Playback(0, 0f, 0.0), Ams.parsePlayback("0,,"))
        assertNull(Ams.parsePlayback(""))
        assertNull(Ams.parsePlayback("x,1,2"))
    }

    @Test fun parsesTheCommands() {
        assertEquals(setOf(0, 1, 2, 3, 200), Ams.parseCommands(bytes(0, 1, 2, 3, 200)))
        assertEquals(emptySet<Int>(), Ams.parseCommands(ByteArray(0)))
    }

    @Test fun buildsTheMediaFromUpdates() {
        val m = listOf(
            Ams.Update(Ams.ENTITY_PLAYER, Ams.PLAYER_NAME, false, "Music"),
            Ams.Update(Ams.ENTITY_PLAYER, Ams.PLAYER_PLAYBACK, false, "1,1.0,30.5"),
            Ams.Update(Ams.ENTITY_PLAYER, Ams.PLAYER_VOLUME, false, "0.5"),
            Ams.Update(Ams.ENTITY_TRACK, Ams.TRACK_ARTIST, false, "Artist"),
            Ams.Update(Ams.ENTITY_TRACK, Ams.TRACK_ALBUM, false, "Album"),
            Ams.Update(Ams.ENTITY_TRACK, Ams.TRACK_TITLE, false, "Title"),
            Ams.Update(Ams.ENTITY_TRACK, Ams.TRACK_DURATION, false, "200.25"),
        ).fold(Ams.Media()) { acc, u -> acc.with(u) }
        assertEquals("Music", m.player)
        assertTrue(m.playing)
        assertEquals(30.5, m.elapsed, 0.001)
        assertEquals(0.5f, m.volume, 0.001f)
        assertEquals("Artist", m.artist)
        assertEquals("Album", m.album)
        assertEquals("Title", m.title)
        assertEquals(200.25, m.durationS, 0.001)
        assertTrue(m.showsOnHome)
    }

    @Test fun aBadValueKeepsTheMedia() {
        val m = Ams.Media(player = "Music", state = Ams.STATE_PLAYING)
        assertSame(m, m.with(Ams.Update(Ams.ENTITY_PLAYER, Ams.PLAYER_PLAYBACK, false, "")))
        assertSame(m, m.with(Ams.Update(Ams.ENTITY_QUEUE, 0, false, "3")))
    }

    @Test fun anEmptyPlayerClearsTheTrack() {
        val m = Ams.Media(player = "Music", title = "Title", artist = "Artist", volume = 0.5f, commands = setOf(Ams.CMD_PLAY))
        val e = m.with(Ams.Update(Ams.ENTITY_PLAYER, Ams.PLAYER_NAME, false, ""))
        assertEquals(Ams.Media(volume = 0.5f, commands = setOf(Ams.CMD_PLAY)), e)
        assertFalse(e.showsOnHome)
    }

    @Test fun noPlayerOrNoTitleShowsNothing() {
        assertFalse(Ams.Media(title = "Title").showsOnHome)
        assertFalse(Ams.Media(player = "Music").showsOnHome)
    }

    @Test fun choosesThePlayPauseCommand() {
        assertEquals(Ams.CMD_TOGGLE, Ams.Media().playPauseCommand())
        assertEquals(Ams.CMD_TOGGLE, Ams.Media(commands = setOf(Ams.CMD_TOGGLE, Ams.CMD_PAUSE)).playPauseCommand())
        assertEquals(Ams.CMD_PAUSE, Ams.Media(state = Ams.STATE_PLAYING, commands = setOf(Ams.CMD_PLAY, Ams.CMD_PAUSE)).playPauseCommand())
        assertEquals(Ams.CMD_PLAY, Ams.Media(state = Ams.STATE_PAUSED, commands = setOf(Ams.CMD_PLAY, Ams.CMD_PAUSE)).playPauseCommand())
    }

    @Test fun findSendsVolumeUpThenPlay() {
        val c = Ams.findCommands()
        assertEquals(Ams.VOLUME_STEPS + 1, c.size)
        assertTrue(c.dropLast(1).all { it == Ams.CMD_VOLUME_UP })
        assertEquals(Ams.CMD_PLAY, c.last())
    }

    @Test fun theTvMediaWinsOnTheHomeCard() {
        val tv = NowPlaying("com.tv", "TV", "", null, playing = true, canNext = false)
        val iphone = Ams.Media(player = "Music", title = "Title", artist = "Artist")
        assertSame(tv, NowPlaying.pick(tv, iphone))
    }

    @Test fun theIphoneMediaShowsWithNoTvMedia() {
        val iphone = Ams.Media(
            player = "Podcasts", state = Ams.STATE_PAUSED, title = "Title", album = "Show",
            durationS = 60.0, elapsed = 1.5, commands = setOf(Ams.CMD_NEXT),
        )
        val np = NowPlaying.pick(null, iphone)!!
        assertEquals("Podcasts", np.iphoneApp)
        assertEquals("Title", np.title)
        assertEquals("Show", np.subtitle)
        assertFalse(np.playing)
        assertTrue(np.canNext)
        assertEquals(60_000L, np.durationMs)
        assertEquals(1_500L, np.positionMs)
        assertNull(NowPlaying.pick(null, Ams.Media(player = "Music")))
        assertNull(NowPlaying.pick(null, null))
    }
}
