package io.github.henry753951.airplayremote.launcher.ui

import io.github.henry753951.airplayremote.launcher.ui.WidgetRules.Sky
import io.github.henry753951.airplayremote.launcher.NowPlaying
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetRulesTest {
    @Test fun `sky follows the code and the time of day`() {
        assertEquals(Sky.CLEAR, WidgetRules.sky(0, true))
        assertEquals(Sky.NIGHT, WidgetRules.sky(2, false))
        assertEquals(Sky.CLOUDS, WidgetRules.sky(3, true))
        assertEquals(Sky.RAIN, WidgetRules.sky(61, false))
        assertEquals(Sky.RAIN, WidgetRules.sky(95, true))
        assertEquals(Sky.SNOW, WidgetRules.sky(75, true))
        assertEquals(Sky.CLOUDS, WidgetRules.sky(-1, true))
    }

    @Test fun `widgets stay beside the favorites while all fit in five columns`() {
        assertTrue(WidgetRules.besideFavorites(3, 2))
        assertFalse(WidgetRules.besideFavorites(4, 2))
        assertFalse(WidgetRules.besideFavorites(0, 2))
        assertFalse(WidgetRules.besideFavorites(5, 0))
    }

    @Test fun `full sleep dial is one hour`() {
        assertEquals(1f, WidgetRules.sleepDial(90))
        assertEquals(0.5f, WidgetRules.sleepDial(30))
    }

    @Test fun `progress moves only while the media plays`() {
        val np = NowPlaying("a", "t", "", null, playing = true, canNext = false, durationMs = 100_000, positionMs = 20_000)
        assertEquals(0.5f, WidgetRules.progress(np, 30_000))
        assertEquals(0.2f, WidgetRules.progress(np.copy(playing = false), 30_000))
        assertEquals(1f, WidgetRules.progress(np, 900_000))
        assertEquals(null, WidgetRules.progress(np.copy(durationMs = 0), 30_000))
    }
}
