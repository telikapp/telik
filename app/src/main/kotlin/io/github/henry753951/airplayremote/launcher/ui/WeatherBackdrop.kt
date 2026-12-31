package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.core.graphics.withScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Spec 034 US8: the weather on the whole screen. It moves only while it shows and with effects on. */
@Composable
internal fun WeatherBackdrop(scene: WeatherScene, spot: WeatherSpot?, fancy: Boolean) {
    val made by produceState<WeatherSky?>(null, scene) { value = withContext(Dispatchers.Default) { WeatherSky(scene) } }
    val sky = made ?: return
    val time = remember { mutableLongStateOf(0L) }
    val shown = remember { Animatable(if (fancy) 0f else 1f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(350)) }
    LaunchedEffect(fancy) {
        if (!fancy) return@LaunchedEffect
        val start = withFrameMillis { it } - time.longValue
        while (true) withFrameMillis { time.longValue = it - start }
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }) {
        drawIntoCanvas {
            it.nativeCanvas.withScale(size.width / WeatherSky.WIDTH, size.height / WeatherSky.HEIGHT) { sky.draw(this, time.longValue, spot) }
        }
    }
}
