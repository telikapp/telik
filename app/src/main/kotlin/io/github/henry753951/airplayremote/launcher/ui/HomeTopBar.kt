package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.foundation.focusable
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.launcher.TelikStatus
import kotlinx.coroutines.delay

/** True while the large title at the top is on screen (the page is not scrolled). */
internal val LocalTitleShown = staticCompositionLocalOf<State<Boolean>> { mutableStateOf(false) }

@Composable
internal fun FocusTitle(
    focusState: State<FocusInfo?>,
    shelfState: State<io.github.henry753951.airplayremote.launcher.PreviewItem?>,
    weatherState: State<io.github.henry753951.airplayremote.weather.WeatherReport?>,
    isDefault: Boolean,
    telik: TelikStatus,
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
    Column(Modifier.padding(bottom = 4.dp)) {
        Text(
            info?.title ?: stringResource(R.string.tv_home_title), color = Color.White, fontSize = TvType.Title1,
            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        val sub = info?.subtitle?.takeIf { it.isNotBlank() } ?: if (!isDefault) stringResource(R.string.home_not_default) else ""
        if (sub.isNotBlank()) {
            Text(sub, color = Color.White.copy(alpha = 0.7f), fontSize = TvType.Body, maxLines = 2, overflow = TextOverflow.Ellipsis)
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

@Composable
internal fun Clock(weather: State<io.github.henry753951.airplayremote.weather.WeatherReport?>, fancy: Boolean, onWeatherFocus: () -> Unit) {
    val ctx = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(60_000L - now % 60_000L)
        }
    }
    val text = remember(now) { android.text.format.DateFormat.getTimeFormat(ctx).format(java.util.Date(now)) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        // 006 US9: the weather is focusable; its focus shows the forecast in the title area.
        weather.value?.let { report ->
            Control(fancy, Modifier.height(48.dp), CircleShape, onWeatherFocus, {}) { color ->
                Row(Modifier.padding(horizontal = 16.dp).height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(report.now.text(io.github.henry753951.airplayremote.weather.Weather.fahrenheit()), color = color, fontSize = TvType.Body, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
        Text(text, color = Color.White, fontSize = TvType.Title3, fontWeight = FontWeight.SemiBold,
            maxLines = 1, softWrap = false,
        )
    }
}

/** 015: each OK is the next choice. It shows the minutes that remain, and its focus shows the choices in the title area. */
@Composable
internal fun SleepPill(end: Long?, fancy: Boolean, onFocused: (FocusInfo) -> Unit, onClick: () -> Unit) {
    val title = stringResource(R.string.sleep_title)
    val (a, b, c) = SleepTimer.CHOICES
    val info = FocusInfo(title, stringResource(R.string.sleep_hint, a, b, c))
    val left by produceState(end?.let { SleepTimer.minutesLeft(it, android.os.SystemClock.elapsedRealtime()) }, end) {
        while (true) {
            val now = android.os.SystemClock.elapsedRealtime()
            value = end?.let { SleepTimer.minutesLeft(it, now) }
            delay(SleepTimer.nextMinuteIn(end ?: break, now))
        }
    }
    val minutes = left
    // Spec 023: the minutes are a gray badge, so the control keeps its size.
    RoundControl(
        Icons.Default.Bedtime, if (minutes == null) title else stringResource(R.string.sleep_left, minutes), fancy,
        { onFocused(info) }, badge = minutes?.toString(), badgeColor = Color(0xFF636366), onClick = onClick,
    )
}
