package io.github.henry753951.airplayremote.launcher.ui

import io.github.henry753951.airplayremote.launcher.NowPlaying

/** Spec 034: the widget tiles of the Home screen. */
internal enum class Widget { PLAYING, SLEEP, WEATHER, BATTERY }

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
    fun besideFavorites(favorites: Int, widgets: Int): Boolean = favorites > 0 && favorites + widgets.coerceAtLeast(1) <= Columns

    /** The dial of the sleep timer: the full circle is one hour, as on a kitchen timer. */
    fun sleepDial(minutesLeft: Int): Float = (minutesLeft / 60f).coerceIn(0f, 1f)

    /** The part of the track that is over, [sinceMs] after the position came. Null without a length, as in a live stream. */
    fun progress(np: NowPlaying, sinceMs: Long): Float? {
        if (np.durationMs <= 0) return null
        val at = np.positionMs + if (np.playing) sinceMs else 0L
        return (at.toFloat() / np.durationMs).coerceIn(0f, 1f)
    }
}
