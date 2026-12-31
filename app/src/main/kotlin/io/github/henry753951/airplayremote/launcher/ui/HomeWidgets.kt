package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Earbuds
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.henry753951.airplayremote.R
import io.github.henry753951.airplayremote.battery.BatteryRules
import io.github.henry753951.airplayremote.launcher.NowPlaying
import io.github.henry753951.airplayremote.weather.Weather
import io.github.henry753951.airplayremote.weather.WeatherReport

/**
 * Spec 034 US2, US4: the widgets that have something to show, each as large as an app tile. The live ones come first, so
 * a widget that comes or goes moves only the tiles at the end of the row.
 */
@Composable
internal fun WidgetTiles(
    state: HomeState, playing: NowPlaying?, weather: WeatherReport?, fancy: Boolean,
    onFocused: (FocusInfo) -> Unit, onPlayPause: () -> Unit, onSleep: () -> Unit,
) {
    if (playing != null) PlayingTile(playing, fancy, onFocused, onPlayPause)
    if (state.sleepEnd != null) SleepTile(state.sleepEnd, fancy, onFocused, onSleep)
    if (weather != null) WeatherTile(weather, fancy, onFocused)
    if (state.batteries.isNotEmpty()) BatteryTile(state.batteries, fancy, onFocused)
}

/** The weather now. In focus, the title area shows the forecast. */
@Composable
private fun WeatherTile(report: WeatherReport, fancy: Boolean, onFocused: (FocusInfo) -> Unit) {
    val fahrenheit = Weather.fahrenheit()
    val city = Weather.cityName(LocalContext.current) ?: Weather.zoneCity(java.util.TimeZone.getDefault().id).orEmpty()
    val spot = remember { WeatherSpot() }
    val info = FocusInfo("", "", forecast = true, widget = Widget.WEATHER, scene = WeatherScene.of(report.now.code, report.now.isDay), spot = spot)
    var focused by remember { mutableStateOf(false) }
    ReportChange(info, { focused }, onFocused)
    val sky = skyColors(WidgetRules.sky(report.now.code, report.now.isDay))
    FocusTile(
        fancy, Modifier.onFocusChanged { focused = it.hasFocus }.onGloballyPositioned { spot.place(it) }.size(TileW, TileH),
        false, { onFocused(info) }, {}, null,
        grow = FocusGrow, glow = sky.first(),
    ) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(sky)).padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                city, Modifier.align(Alignment.TopStart), color = Color.White, fontSize = TvType.Caption,
                fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                report.now.degrees(fahrenheit), Modifier.align(Alignment.BottomStart), color = Color.White,
                fontSize = WidgetNumber, lineHeight = WidgetNumber, fontWeight = FontWeight.Medium, maxLines = 1,
            )
            Column(Modifier.align(Alignment.BottomEnd), horizontalAlignment = Alignment.End) {
                Text(report.now.symbol, color = Color.White, fontSize = TvType.Title3, maxLines = 1)
                report.days.firstOrNull()?.let {
                    Text(it.range(fahrenheit), color = Color.White.copy(alpha = 0.85f), fontSize = TvType.Caption, maxLines = 1)
                }
            }
        }
    }
}

private fun skyColors(sky: WidgetRules.Sky): List<Color> = when (sky) {
    WidgetRules.Sky.CLEAR -> listOf(Color(0xFF2F7FD6), Color(0xFF5AA2E0))
    WidgetRules.Sky.NIGHT -> listOf(Color(0xFF0F1838), Color(0xFF33406F))
    WidgetRules.Sky.CLOUDS -> listOf(Color(0xFF4A6480), Color(0xFF74889C))
    WidgetRules.Sky.RAIN -> listOf(Color(0xFF2E4258), Color(0xFF526A80))
    WidgetRules.Sky.SNOW -> listOf(Color(0xFF55708C), Color(0xFF8299B0))
}

/** The rings of iOS: one device shows a large number, more devices show a ring each. */
@Composable
private fun BatteryTile(pills: List<BatteryRules.Pill>, fancy: Boolean, onFocused: (FocusInfo) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val levels = pills.map { pill -> pill.name + " " + BatteryRules.compact(pill).map { levelText(it) }.joinToString(" ") }
    val info = FocusInfo(stringResource(R.string.battery_title), levels.joinToString(" · "), widget = Widget.BATTERY)
    ReportChange(info, { focused }, onFocused)
    FocusTile(
        fancy, Modifier.onFocusChanged { focused = it.hasFocus }.size(TileW, TileH), false, { onFocused(info) }, {}, null, grow = FocusGrow,
    ) {
        Row(
            Modifier.fillMaxSize().background(WidgetFace).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        ) {
            val one = pills.singleOrNull()
            if (one != null) {
                Ring(one, 56.dp)
                BatteryRules.lowest(one)?.let {
                    Text(levelText(it), color = if (it.low) Low else Color.White, fontSize = 28.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                }
            } else {
                pills.take(MAX_RINGS).forEach { pill ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Ring(pill, 38.dp)
                        BatteryRules.lowest(pill)?.let {
                            Text(
                                stringResource(R.string.battery_percent, it.percent), Modifier.padding(top = 4.dp),
                                color = if (it.low) Low else Color.White, fontSize = TvType.Caption, fontWeight = FontWeight.Medium, maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Ring(pill: BatteryRules.Pill, size: Dp) {
    val level = BatteryRules.lowest(pill)
    val label = if (level?.charging == true) pill.name + ", " + stringResource(R.string.battery_charging) else pill.name
    val icon = when {
        level?.charging == true -> Icons.Default.Bolt
        pill.device == BatteryRules.Device.IPHONE -> Icons.Default.PhoneIphone
        pill.device == BatteryRules.Device.BUDS -> Icons.Default.Earbuds
        else -> Icons.Default.Headphones
    }
    WidgetRing((level?.percent ?: 0) / 100f, if (level?.low == true) Low else ActiveDot, icon, label, size)
}

/** A ring that [part] of the circle fills, with an icon inside. */
@Composable
internal fun WidgetRing(part: Float, color: Color, icon: ImageVector, label: String, size: Dp) {
    Box(
        Modifier.size(size).drawBehind {
            val line = Stroke(this.size.width * 0.1f, cap = StrokeCap.Round)
            val start = Offset(line.width / 2, line.width / 2)
            val arc = Size(this.size.width - line.width, this.size.height - line.width)
            drawArc(Color.White.copy(alpha = 0.16f), 0f, 360f, false, start, arc, style = line)
            if (part > 0f) drawArc(color, -90f, 360f * part, false, start, arc, style = line)
        },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, Modifier.size(size * 0.48f), tint = Color.White) }
}

@Composable
private fun levelText(level: BatteryRules.Level): String = when (level.part) {
    BatteryRules.Part.LEFT -> stringResource(R.string.battery_left, level.percent)
    BatteryRules.Part.RIGHT -> stringResource(R.string.battery_right, level.percent)
    BatteryRules.Part.CASE -> stringResource(R.string.battery_case, level.percent)
    BatteryRules.Part.LEVEL -> stringResource(R.string.battery_percent, level.percent)
}

/** The dark face of a widget without a picture. */
internal val WidgetFace = Brush.verticalGradient(listOf(Color(0xFF2C2C2E), Color(0xFF1C1C1E)))

private const val MAX_RINGS = 3
private val WidgetNumber = 36.sp
private val Low = Color(0xFFFF453A)

/** The tile grows in focus, so its edge is a little outside its place. */
private fun WeatherSpot.place(tile: androidx.compose.ui.layout.LayoutCoordinates) {
    val scale = WeatherSky.HEIGHT / tile.findRootCoordinates().size.height
    val at = tile.positionInRoot()
    val more = (FocusGrow - 1f) / 2
    left = (at.x - tile.size.width * more) * scale + CORNER
    right = (at.x + tile.size.width * (1 + more)) * scale - CORNER
    top = (at.y - tile.size.height * more) * scale
}

private const val CORNER = 14f
