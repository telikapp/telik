package io.github.henry753951.airplayremote.launcher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class DockRulesTest {
    @Test fun `one row ends at the lower safe edge`() = assertEquals(330, DockRules.shelfHeight(540, 1, false))

    @Test fun `a title and a second row take their space from the title area`() {
        assertEquals(298, DockRules.shelfHeight(540, 1, true))
        assertEquals(202, DockRules.shelfHeight(540, 2, false))
    }

    @Test fun `the title area keeps its smallest height on a low screen`() = assertEquals(124, DockRules.shelfHeight(300, 2, true))
}
