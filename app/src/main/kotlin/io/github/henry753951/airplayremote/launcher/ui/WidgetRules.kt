package io.github.henry753951.airplayremote.launcher.ui

/** Spec 034 US4: the rules of the widget tiles. They have no Android code. */
internal object WidgetRules {
    enum class Sky { CLEAR, NIGHT, CLOUDS, RAIN, SNOW }

    /** The background of the weather tile for a WMO code of Open-Meteo. */
    fun sky(code: Int, isDay: Boolean): Sky = when (code) {
        in 71..77, 85, 86 -> Sky.SNOW
        in 51..67, in 80..82, in 95..99 -> Sky.RAIN
        0, 1, 2 -> if (isDay) Sky.CLEAR else Sky.NIGHT
        else -> if (isDay) Sky.CLOUDS else Sky.NIGHT
    }

    /** True: the widgets end the row of favorites. False: they have a row of their own, so none is off the screen. */
    fun besideFavorites(favorites: Int, widgets: Int): Boolean = favorites > 0 && favorites + widgets <= Columns
}
