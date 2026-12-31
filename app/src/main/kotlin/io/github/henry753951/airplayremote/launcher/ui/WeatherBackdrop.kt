package io.github.henry753951.airplayremote.launcher.ui

import android.graphics.Bitmap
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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.withScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Spec 034 US8: the landscape of the weather on the whole screen. It moves only while it shows and with effects on. */
@Composable
internal fun WeatherBackdrop(scene: WeatherScene, fancy: Boolean) {
    val art by produceState<Bitmap?>(null, scene) { value = withContext(Dispatchers.Default) { WeatherArt.get(scene) } }
    val image = art?.let { remember(it) { it.asImageBitmap() } } ?: return
    val motion = remember(scene) { WeatherMotion(scene) }
    val time = remember { mutableLongStateOf(0L) }
    val shown = remember { Animatable(if (fancy) 0f else 1f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(350)) }
    LaunchedEffect(fancy) {
        if (!fancy) return@LaunchedEffect
        val start = withFrameMillis { it } - time.longValue
        while (true) withFrameMillis { time.longValue = it - start }
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }) {
        drawImage(image, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Low)
        drawIntoCanvas {
            it.nativeCanvas.withScale(size.width / WeatherArt.W, size.height / WeatherArt.H) { motion.draw(this, time.longValue) }
        }
    }
}
