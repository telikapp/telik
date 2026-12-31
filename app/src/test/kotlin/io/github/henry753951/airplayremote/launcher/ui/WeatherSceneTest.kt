package io.github.henry753951.airplayremote.launcher.ui

import io.github.henry753951.airplayremote.launcher.ui.WeatherScene.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherSceneTest {
    private fun kind(code: Int) = WeatherScene.of(code, true).kind

    @Test fun `each group of codes has its scene`() {
        assertEquals(Kind.CLEAR, kind(0))
        assertEquals(Kind.PARTLY, kind(2))
        assertEquals(Kind.CLOUDS, kind(3))
        assertEquals(Kind.FOG, kind(48))
        assertEquals(Kind.RAIN, kind(61))
        assertEquals(Kind.RAIN, kind(82))
        assertEquals(Kind.SNOW, kind(75))
        assertEquals(Kind.SNOW, kind(86))
        assertEquals(Kind.STORM, kind(95))
        assertEquals(Kind.CLOUDS, kind(-1))
    }

    @Test fun `a drop that leaves the screen comes back`() {
        listOf(0f, 0.4f, 1f, 7.25f, 9000.5f).forEach { assertTrue(WeatherMotion.wrap(it) in 0f..1f) }
        assertEquals(0.25f, WeatherMotion.wrap(7.25f))
    }
}
