package io.github.henry753951.airplayremote.launcher.ui

/** The weather that [WeatherSky] draws. */
internal data class WeatherScene(val kind: Kind, val isDay: Boolean) {
    enum class Kind { CLEAR, PARTLY, CLOUDS, FOG, RAIN, SNOW, STORM }

    companion object {
        /** For a WMO code of Open-Meteo. */
        fun of(code: Int, isDay: Boolean) = WeatherScene(
            when (code) {
                0 -> Kind.CLEAR
                1, 2 -> Kind.PARTLY
                45, 48 -> Kind.FOG
                in 51..67, in 80..82 -> Kind.RAIN
                in 71..77, 85, 86 -> Kind.SNOW
                in 95..99 -> Kind.STORM
                else -> Kind.CLOUDS
            },
            isDay,
        )
    }
}
