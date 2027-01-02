package io.github.henry753951.airplayremote.launcher.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.State
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import io.github.henry753951.airplayremote.ui.accent
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import io.github.henry753951.airplayremote.launcher.Attention
import io.github.henry753951.airplayremote.launcher.NowPlaying
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Backdrop (US8): a glow in the main color of the item in focus, and the art of the media that
 * plays large in the top right (the Top Shelf). It reads the focus here, so a focus change
 * recomposes only this function (FR-022).
 */
@Composable
internal fun Backdrop(
    infoState: State<FocusInfo?>,
    shelfState: State<io.github.henry753951.airplayremote.launcher.PreviewItem?>,
    np: NowPlaying?,
    fancy: Boolean,
    night: State<Boolean>,
    scroll: ScrollState,
) {
    val info = infoState.value
    val shelf = shelfState.value?.takeIf { it.packageName == info?.pkg || (info?.pkg == null && info?.widget != Widget.PLAYING) }
    val shelfCard = rememberPoster(shelf?.artUri).value
    val playing = np?.art
    val npColor by produceState<Int?>(null, playing) {
        value = playing?.let { withContext(Dispatchers.Default) { BannerCache.mainColor(it) } }
    }
    // The art of a focused program wins over the art of the media that plays.
    val uri = if (info?.art != null) info.artUri else shelf?.artUri
    val program by rememberSettledArt(uri, info?.art)
    val npArt = when {
        info?.widget == Widget.WEATHER -> null
        uri != null -> program?.takeIf { it.first == uri }?.second
        else -> info?.art ?: playing
    }
    val loading = uri != null && program?.first != uri
    val pkg = info?.pkg
    val appColor = rememberArt(info?.artKey).value?.color
    val target = when {
        info?.art != null -> info.artColor?.let { Color(it) }
        shelf != null && shelfCard != null -> shelfCard.color?.let { Color(it) }
        playing != null -> npColor?.let { Color(it) }
        pkg != null -> appColor?.let { Color(it) }
        else -> info?.entry?.accent()?.first()
    } ?: IdleGlow
    val glow by animateColorAsState(target, tween(if (fancy) FADE_MS else 0), label = "glow")
    // Spec 034 US3: the night tone.
    val tone = if (night.value) 0.12f else 0.30f
    val shelfAlpha = if (fancy) 0.8f else 0.6f

    Box(
        // One opaque pass over the whole screen (FR-022): near black, with the tone of the item in
        // focus at the top, as on Google TV. The color is read in the draw phase only.
        Modifier.fillMaxSize().drawBehind {
            drawRect(
                Brush.verticalGradient(
                    0f to lerp(BaseColor, glow, tone), 0.5f to lerp(BaseColor, glow, tone / 4), 1f to BaseColor,
                ),
            )
        },
    ) {
        // The fade and the scrim are baked into one bitmap off the main thread, so each frame draws
        // one plain bitmap: the masked shader cost the GPU of the test TV ~110 ms a frame.
        // The value carries its source: produceState keeps the old value when the key changes.
        val bakedState = produceState<Pair<android.graphics.Bitmap, ImageBitmap>?>(npArt?.let { a -> ShelfBake.peek(a)?.let { a to it } }, npArt) {
            value = npArt?.let { art -> art to (ShelfBake.peek(art) ?: withContext(Dispatchers.Default) { ShelfBake.bake(art) }) }
        }
        val image = bakedState.value?.takeIf { it.first === npArt }?.second
        val fade = rememberArtFade(image, loading || (npArt != null && image == null), fancy)
        Box(
            Modifier.align(Alignment.TopEnd).fillMaxWidth(0.68f).fillMaxHeight(0.78f).drawBehind {
                // The art goes away as the rows scroll up. The scroll is read in the draw phase only.
                val a = shelfAlpha * (1f - scroll.value / ShelfHeight.toPx()).coerceIn(0f, 1f)
                fade.from?.let { drawArt(it, a * (1f - fade.progress.value)) }
                fade.to?.let { drawArt(it, a * fade.progress.value) }
            },
        )
        androidx.compose.animation.Crossfade(info?.scene, animationSpec = tween(if (fancy) 450 else 0), label = "weather") { scene ->
            if (scene != null) WeatherBackdrop(scene, info?.spot, fancy)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArt(image: ImageBitmap, alpha: Float) {
    if (alpha <= 0f) return
    val size = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())
    drawImage(image, dstSize = size, alpha = alpha, filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
}

/**
 * The Top Shelf art (US5, US8), cropped to the shelf shape and faded to the left (title) and to
 * the bottom (rows). It is made once for each art, on a background thread, in a software canvas.
 */
internal object ShelfBake {
    private const val W = 1306 // the shelf box in px: 0.68 of 1920 by 0.78 of 1080
    private const val H = 842
    private val cache = object : android.util.LruCache<android.graphics.Bitmap, ImageBitmap>(3) {}

    fun peek(art: android.graphics.Bitmap?): ImageBitmap? = art?.let { cache.get(it) }

    fun prepare(art: android.graphics.Bitmap) {
        if (peek(art) == null) bake(art)
    }

    fun bake(art: android.graphics.Bitmap): ImageBitmap {
        val out = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(out)
        val s = maxOf(W.toFloat() / art.width, H.toFloat() / art.height)
        val m = android.graphics.Matrix().apply {
            setScale(s, s)
            postTranslate((W - art.width * s) / 2f, (H - art.height * s) / 2f)
        }
        canvas.drawBitmap(art, m, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        val clamp = android.graphics.Shader.TileMode.CLAMP
        val black = android.graphics.Color.BLACK
        val clear = android.graphics.Color.TRANSPARENT
        val mask = android.graphics.Paint().apply { blendMode = android.graphics.BlendMode.DST_IN }
        mask.shader = android.graphics.LinearGradient(0f, 0f, W * 0.55f, 0f, clear, black, clamp)
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), mask)
        mask.shader = android.graphics.LinearGradient(0f, H * 0.35f, 0f, H.toFloat(), black, clear, clamp)
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), mask)
        // The scrim, darker to the bottom, on the art only: white text stays readable.
        val scrim = android.graphics.Paint().apply {
            blendMode = android.graphics.BlendMode.SRC_ATOP
            shader = android.graphics.LinearGradient(
                0f, 0f, 0f, H.toFloat(), intArrayOf(0x33000000, 0x73000000, 0xB3000000.toInt()), floatArrayOf(0f, 0.55f, 1f), clamp,
            )
        }
        canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), scrim)
        return out.asImageBitmap().also { cache.put(art, it) }
    }
}

private val IdleGlow = Color(0xFF2B4C7E)
private val BaseColor = Color(0xFF0B0D12)

/** Spec 023: what the title area shows. [kind] keys the cross-fade, so a new track changes the card in place. */
internal data class ShelfContent(
    val attention: Attention?,
    val nowPlaying: NowPlaying?,
    val nowPlayingHint: Boolean,
    val listingsHint: Boolean,
    val topBar: Boolean,
) {
    val kind: Int get() = when {
        topBar -> 5
        attention != null -> 0
        nowPlaying != null -> 1
        nowPlayingHint -> 2
        listingsHint -> 3
        else -> 4
    }
}
