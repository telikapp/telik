package io.github.henry753951.airplayremote.launcher.ui

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** The local time, new at each minute. */
@Composable
internal fun rememberLocalTime(): State<LocalDateTime> = produceState(LocalDateTime.now()) {
    while (true) {
        val now = System.currentTimeMillis()
        value = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault())
        delay(ClockRules.untilNextMinute(now))
    }
}

/** Spec 034 US1, US3: the date and the time in large digits, red at night. It takes no focus. */
@Composable
internal fun HomeClock(now: State<LocalDateTime>, modifier: Modifier = Modifier) {
    val at = now.value
    val locale = LocalConfiguration.current.locales[0]
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val pattern = remember(locale) { DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM") }
    val night = ClockRules.isNight(at.toLocalTime())
    Column(modifier, horizontalAlignment = Alignment.End) {
        Text(
            ClockRules.date(at, pattern, locale), color = (if (night) NightRed else Color.White).copy(alpha = 0.8f),
            fontSize = TvType.Body, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false, style = OnArt,
        )
        Text(
            ClockRules.time(at, is24, locale), color = if (night) NightRed else Color.White,
            fontSize = TvType.Clock, lineHeight = TvType.Clock, fontWeight = FontWeight.Medium,
            maxLines = 1, softWrap = false, style = OnArt.copy(fontFeatureSettings = "tnum"),
        )
    }
}

private val NightRed = Color(0xFFFF6961)

/** The clock can be over the art of the Top Shelf. */
private val OnArt = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 12f))
