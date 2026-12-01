package io.github.henry753951.airplayremote.launcher.ui

import android.content.ComponentName
import android.graphics.Bitmap
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import io.github.henry753951.airplayremote.launcher.Ambient
import io.github.henry753951.airplayremote.launcher.ArtKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Small own cache for tile art (FR-013, no image library). Decoding runs on the IO
 * dispatcher, so the main thread never waits for an icon (FR-018).
 */
object BannerCache {
    private const val W = 320
    private const val H = 180

    /** [color] is the main color of the art (US8), null for gray art. */
    class Art(val image: ImageBitmap, val isBanner: Boolean, val color: Int?)
    private val arts = HashMap<ArtKey, Art>()

    fun peek(key: ArtKey): Art? = synchronized(arts) { arts[key] }

    fun load(context: Context, key: ArtKey): Art? {
        peek(key)?.let { return it }
        val pm = context.packageManager
        return try {
            val component = ComponentName(key.packageName, key.activity)
            val banner = pm.getActivityBanner(component) ?: pm.getApplicationBanner(key.packageName)
            val art = if (banner != null) {
                val bmp = banner.toBitmap(W, H)
                Art(bmp.asImageBitmap(), true, mainColor(bmp))
            } else {
                val bmp = pm.getActivityIcon(component).toBitmap(H, H)
                Art(bmp.asImageBitmap(), false, mainColor(bmp))
            }
            synchronized(arts) {
                if (arts.size >= 48) arts.remove(arts.keys.first())
                arts[key] = art
            }
            art
        } catch (_: Exception) {
            null
        }
    }

    fun mainColor(bmp: Bitmap): Int? {
        val small = Bitmap.createScaledBitmap(bmp, 24, 14, true)
        val px = IntArray(24 * 14)
        small.getPixels(px, 0, 24, 0, 0, 24, 14)
        if (small !== bmp) small.recycle()
        return Ambient.pick(px)
    }
}

@Composable
fun rememberArt(key: ArtKey?): State<BannerCache.Art?> {
    val ctx = LocalContext.current.applicationContext
    return rememberLoaded(key, BannerCache::peek) { withContext(Dispatchers.IO) { BannerCache.load(ctx, it) } }
}
