package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.State
import androidx.compose.ui.platform.LocalContext
import io.github.henry753951.airplayremote.sleep.SleepTimer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.launcher.TelikStatus

/** True while the large title at the top is on screen (the page is not scrolled). */
internal val LocalTitleShown = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }

@Composable
internal fun FocusTitle(
    focusState: State<FocusInfo?>,
    shelfState: State<io.github.henry753951.airplayremote.launcher.PreviewItem?>,
    weatherState: State<io.github.henry753951.airplayremote.weather.WeatherReport?>,
    isDefault: Boolean,
    telik: TelikStatus,
    fancy: Boolean,
) {
    if (focusState.value?.forecast == true) {
        weatherState.value?.let { Forecast(it) }
        return
    }
    val shelf = shelfState.value
    // The program of the Top Shelf goes under the app name.
    val focus = focusState.value?.let { f -> if (shelf != null && f.pkg == shelf.packageName) f.copy(subtitle = shelf.title) else f }
    // A Telik entry shows its live state, not the state at the moment of the focus.
    val info = focus?.entry?.let { e -> telikCardText(e, telik).let { (t, sub, _) -> focus.copy(title = t, subtitle = sub) } } ?: focus
    val title = info?.title ?: stringResource(R.string.tv_home_title)
    val sub = info?.subtitle?.takeIf { it.isNotBlank() } ?: if (!isDefault) stringResource(R.string.home_not_default) else ""
    // FR-019: the text fades as the picture does.
    val spec = tween<Float>(if (fancy) FADE_MS else 0)
    AnimatedContent(
        title to sub,
        transitionSpec = { fadeIn(spec) togetherWith fadeOut(spec) using null },
        contentAlignment = Alignment.BottomStart,
        label = "title",
    ) { (name, line) ->
        Column(Modifier.padding(bottom = 4.dp)) {
            Text(
                name, color = Color.White, fontSize = TvType.Title1,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (line.isNotBlank()) {
                Text(line, color = Color.White.copy(alpha = 0.7f), fontSize = TvType.Body, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** 006 T059: the city and 5 days, in the title area while the weather has the focus. */
@Composable
private fun Forecast(report: io.github.henry753951.airplayremote.weather.WeatherReport) {
    val ctx = LocalContext.current
    val f = io.github.henry753951.airplayremote.weather.Weather.fahrenheit()
    val city = io.github.henry753951.airplayremote.weather.Weather.cityName(ctx) ?: io.github.henry753951.airplayremote.weather.Weather.zoneCity(java.util.TimeZone.getDefault().id).orEmpty()
    val today = stringResource(R.string.home_weather_today)
    // The locale of the configuration: a change of the Telik language shows at once.
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Column(Modifier.padding(bottom = 4.dp)) {
        Text(city, color = Color.White.copy(alpha = 0.7f), fontSize = TvType.Body, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(36.dp)) {
            report.days.take(5).forEachIndexed { i, day ->
                val name = if (i == 0) today else runCatching {
                    java.time.LocalDate.parse(day.date).dayOfWeek
                        .getDisplayName(java.time.format.TextStyle.SHORT, locale)
                        .replaceFirstChar { it.titlecase(locale) }
                }.getOrDefault(day.date)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(name, color = Color.White.copy(alpha = 0.8f), fontSize = TvType.Caption, maxLines = 1)
                    Text(day.symbol, fontSize = TvType.Title3, maxLines = 1)
                    Text(day.range(f), color = Color.White, fontSize = TvType.Caption, maxLines = 1)
                }
            }
        }
    }
}

/** 015: each OK is the next choice. It shows the minutes that remain, and its focus shows the choices in the title area. */
@Composable
internal fun SleepPill(end: Long?, fancy: Boolean, onFocused: (FocusInfo) -> Unit, onClick: () -> Unit) {
    val title = stringResource(R.string.sleep_title)
    val (a, b, c) = SleepTimer.CHOICES
    val info = FocusInfo(title, stringResource(R.string.sleep_hint, a, b, c))
    val minutes = rememberSleepMinutes(end)
    // Spec 023: the minutes are a gray badge, so the control keeps its size.
    RoundControl(
        Icons.Default.Bedtime, if (minutes == null) title else stringResource(R.string.sleep_left, minutes), fancy,
        { onFocused(info) }, badge = minutes?.toString(), badgeColor = Color(0xFF636366), onClick = onClick,
    )
}
