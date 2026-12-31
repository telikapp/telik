package io.github.henry753951.airplayremote.launcher.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private const val LARGE_WAIT_MS = 1_500L
private const val NONE_WAIT_MS = 600L
private const val FADE_MS = 450

/**
 * One picture for each link: the large one, or the [card] size when the large one does not come in time. A picture on the
 * screen is never replaced by another size of itself. The value carries its link.
 */
@Composable
internal fun rememberSettledArt(uri: String?, card: Bitmap?): State<Pair<String, Bitmap?>?> {
    val ctx = LocalContext.current.applicationContext
    return produceState<Pair<String, Bitmap?>?>(uri?.let { u -> PosterCache.peekLarge(u)?.let { u to it } }, uri) {
        if (uri == null || value?.first == uri) return@produceState
        val large = PosterCache.peekLarge(uri) ?: run {
            val load = async(Dispatchers.IO) { PosterCache.loadLarge(ctx, uri) }
            withTimeoutOrNull(LARGE_WAIT_MS) { load.await() }
        }
        value = uri to (large ?: card ?: async(Dispatchers.IO) { PosterCache.load(ctx, uri)?.bitmap }.await())
    }
}

/** The two pictures of a cross-fade. */
internal class ArtFade(first: ImageBitmap?) {
    var from by mutableStateOf<ImageBitmap?>(null)
    var to by mutableStateOf(first)
    val progress = Animatable(1f)
}

/** Goes smoothly to [image]. While the next picture is [loading], or for a moment without one, the last one stays. */
@Composable
internal fun rememberArtFade(image: ImageBitmap?, loading: Boolean, fancy: Boolean): ArtFade {
    val fade = remember { ArtFade(null) }
    LaunchedEffect(image, loading) {
        if (loading || image === fade.to) return@LaunchedEffect
        if (image == null) delay(NONE_WAIT_MS)
        fade.from = fade.to
        fade.to = image
        fade.progress.snapTo(0f)
        fade.progress.animateTo(1f, tween(if (fancy) FADE_MS else 0))
        fade.from = null
    }
    return fade
}
