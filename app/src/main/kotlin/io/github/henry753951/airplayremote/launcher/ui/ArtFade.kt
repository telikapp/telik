package io.github.henry753951.airplayremote.launcher.ui

import android.content.Context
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val LARGE_WAIT_MS = 1_500L
private const val NONE_WAIT_MS = 600L
/** The pictures, the glow and the title use one time. */
internal const val FADE_MS = 450

/** Loads outlive their caller: a blocked read must not hold the change of the title. */
private val loads = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * One picture for each link, ready to draw: the large one, or the [card] size when the large one does not come in time.
 * After this, [rememberSettledArt] and the backdrop find it at once, so the text and the picture change together.
 */
internal suspend fun settleArt(context: Context, uri: String, card: Bitmap?): Bitmap? {
    val app = context.applicationContext
    val art = PosterCache.peekLarge(uri)
        ?: withTimeoutOrNull(LARGE_WAIT_MS) { loads.async { PosterCache.loadLarge(app, uri) }.await() }
        ?: (card ?: withTimeoutOrNull(LARGE_WAIT_MS) { loads.async { PosterCache.load(app, uri)?.bitmap }.await() })
            ?.also { PosterCache.settle(uri, it) }
    if (art != null) withContext(Dispatchers.Default) { ShelfBake.prepare(art) }
    return art
}

/** The settled picture of [uri]. The value carries its link. */
@Composable
internal fun rememberSettledArt(uri: String?, card: Bitmap?): State<Pair<String, Bitmap?>?> {
    val ctx = LocalContext.current.applicationContext
    return produceState<Pair<String, Bitmap?>?>(uri?.let { u -> PosterCache.peekLarge(u)?.let { u to it } }, uri) {
        if (uri == null || value?.first == uri) return@produceState
        value = uri to settleArt(ctx, uri, card)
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
