package io.github.henry753951.airplayremote.launcher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopBarTest {
    // The TV of the check: the place for the pills is 1358 px, and 1229 px when the timer pill shows "30 min".
    // The pills are 1314 px with the Telik label and 1035 px without it: the Telik pill is 351 px or 72 px.
    private val place = 1358
    private val placeWithTimer = 1229
    private val pills = 1314
    private val pillsShort = 1035
    private val label = 279

    @Test fun pillsThatFitKeepTheLabel() {
        assertFalse(TopBar.telikIconOnly(place, pills, iconOnly = false, label = 0))
        assertFalse(TopBar.telikIconOnly(pills, pills, iconOnly = false, label = 0))
    }

    @Test fun timerThatPushesThePillsHidesTheLabel() {
        assertTrue(TopBar.telikIconOnly(placeWithTimer, pills, iconOnly = false, label = 0))
    }

    @Test fun labelStaysHiddenWhileItWouldNotFit() {
        assertTrue(TopBar.telikIconOnly(placeWithTimer, pillsShort, iconOnly = true, label = label))
    }

    @Test fun labelReturnsWhenTheTimerEnds() {
        assertFalse(TopBar.telikIconOnly(place, pillsShort, iconOnly = true, label = label))
    }

    @Test fun noLoopAtTheEdge() {
        // With the label the pills fill the place exactly: show it, and then it fits and stays.
        assertFalse(TopBar.telikIconOnly(pills, pillsShort, iconOnly = true, label = label))
        assertFalse(TopBar.telikIconOnly(pills, pills, iconOnly = false, label = 0))
    }

    @Test fun unknownSizesChangeNothing() {
        assertTrue(TopBar.telikIconOnly(0, pills, iconOnly = true, label = label))
        assertFalse(TopBar.telikIconOnly(place, 0, iconOnly = false, label = 0))
        assertTrue(TopBar.telikIconOnly(place, pillsShort, iconOnly = true, label = 0))
    }

    @Test fun fitGetsTheLabelBackAfterCallbacksInAnyOrder() {
        // The pills overflow before the Telik pill reports its size.
        val fit = TopBar.Fit()
        fit.content(pills)
        assertTrue(fit.viewport(placeWithTimer))
        assertTrue(fit.telik(351))
        assertTrue(fit.content(pillsShort))
        assertTrue(fit.telik(72))
        // The timer ends.
        assertFalse(fit.viewport(place))
        assertFalse(fit.telik(351))
        assertFalse(fit.content(pills))
    }

    @Test fun fitStaysShortWhileTheTimerRuns() {
        val fit = TopBar.Fit()
        fit.telik(351)
        fit.content(pills)
        assertFalse(fit.viewport(place))
        assertTrue(fit.viewport(placeWithTimer))
        assertTrue(fit.telik(72))
        assertTrue(fit.content(pillsShort))
        assertTrue(fit.iconOnly)
    }
}
