package io.github.henry753951.airplayremote.launcher

import io.github.henry753951.airplayremote.launcher.HomeRole.Route
import io.github.henry753951.airplayremote.launcher.HomeRole.Row
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeRoleTest {
    @Test
    fun `role dialog comes first`() {
        assertEquals(Route.ROLE, HomeRole.route(roleAvailable = true, roleHeld = false, homeSettings = true))
        assertEquals(Route.ROLE, HomeRole.route(roleAvailable = true, roleHeld = false, homeSettings = false))
    }

    @Test
    fun `home settings when the role is missing or held`() {
        assertEquals(Route.HOME_SETTINGS, HomeRole.route(roleAvailable = false, roleHeld = false, homeSettings = true))
        assertEquals(Route.HOME_SETTINGS, HomeRole.route(roleAvailable = true, roleHeld = true, homeSettings = true))
    }

    @Test
    fun `chooser as the last way`() {
        assertEquals(Route.CHOOSER, HomeRole.route(roleAvailable = false, roleHeld = false, homeSettings = false))
        assertEquals(Route.CHOOSER, HomeRole.route(roleAvailable = true, roleHeld = true, homeSettings = false))
    }

    @Test
    fun `make default shows only while another app is home`() {
        assertEquals(listOf(Row.MAKE_DEFAULT, Row.GLASS, Row.RESTORE), HomeRole.rows(isDefault = false))
        assertEquals(listOf(Row.GLASS, Row.RESTORE), HomeRole.rows(isDefault = true))
    }
}
