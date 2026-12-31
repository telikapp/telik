package io.github.henry753951.airplayremote.launcher.ui

import io.github.henry753951.airplayremote.launcher.ui.WidgetRules.Sky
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
    }
}
