package io.github.henry753951.airplayremote.launcher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopBarTest {
    // The TV of the check: 1358 px for the pills, 1314 px of pills, the timer pill grows by 129 px with "30 min".
    // The label of the Telik pill adds 186 px.
    private val viewport = 1358
    private val label = 186

    @Test fun pillsThatFitKeepTheLabel() {
        assertFalse(TopBar.telikIconOnly(viewport, 1314, iconOnly = false, label = 0))
        assertFalse(TopBar.telikIconOnly(viewport, viewport, iconOnly = false, label = 0))
    }

    @Test fun timerThatPushesThePillsHidesTheLabel() {
        assertTrue(TopBar.telikIconOnly(viewport, 1314 + 129, iconOnly = false, label = 0))
    }

    @Test fun labelStaysHiddenWhileItWouldNotFit() {
        // Icon only: 1443 - 186 = 1257 px. With the label it is 1443 again.
        assertTrue(TopBar.telikIconOnly(viewport, 1257, iconOnly = true, label = label))
    }

    @Test fun labelReturnsWhenTheTimerEnds() {
        // The timer pill is short again: 1314 - 186 = 1128 px without the label.
        assertFalse(TopBar.telikIconOnly(viewport, 1128, iconOnly = true, label = label))
    }

    @Test fun noLoopAtTheEdge() {
        // With the label the pills fill the place exactly: show it, and then it fits and stays.
        assertFalse(TopBar.telikIconOnly(viewport, viewport - label, iconOnly = true, label = label))
        assertFalse(TopBar.telikIconOnly(viewport, viewport, iconOnly = false, label = 0))
    }

    @Test fun unknownSizesChangeNothing() {
        assertTrue(TopBar.telikIconOnly(0, 1400, iconOnly = true, label = label))
        assertFalse(TopBar.telikIconOnly(viewport, 0, iconOnly = false, label = 0))
        assertTrue(TopBar.telikIconOnly(viewport, 1000, iconOnly = true, label = 0))
    }
}
