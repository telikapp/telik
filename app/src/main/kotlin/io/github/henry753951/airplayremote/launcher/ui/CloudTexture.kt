package io.github.henry753951.airplayremote.launcher.ui

import android.graphics.Bitmap
import kotlin.math.exp
import kotlin.math.floor

/** Spec 034 US8: a cloud picture from noise that repeats from side to side, so it can go past the screen without end. */
internal object CloudTexture {
    const val W = 768
    const val H = 352
    private const val OCTAVES = 6
    private const val CELLS = 5
    private const val LIGHT_STEPS = 7
    private const val BUMP = 10
    private const val RELIEF = 2.6f

    /** [cover] is from 0 (no cloud) to 1 (closed). [lit] is the side to the light and [shade] is the other side. */
    class Look(val cover: Float, val lit: Int, val shade: Int, val soft: Float = 0.20f, val seed: Int = 7)

    /** Takes some 100 ms: call it on a background thread. */
    fun draw(look: Look): Bitmap {
        val shape = FloatArray(W * H)
        val density = density(look, shape)
        val pixels = IntArray(W * H)
        for (y in 0 until H) for (x in 0 until W) {
            val d = density[y * W + x]
            if (d <= 0f) continue
            // A bump that turns to the light is bright, so a closed sky is not flat.
            val bump = shape[y * W + x] - shape[(y - BUMP).coerceAtLeast(0) * W + (x + BUMP / 2) % W]
            val light = (0.22f + 0.78f * exp(-0.34f * above(density, x, y)) + RELIEF * bump).coerceIn(0f, 1f)
            pixels[y * W + x] = ((255 * d).toInt() shl 24) or mix(look.shade, look.lit, light)
        }
        return Bitmap.createBitmap(pixels, W, H, Bitmap.Config.ARGB_8888)
    }

    /** The cloud between the point and the light, which is up and to the right. */
    private fun above(density: FloatArray, x: Int, y: Int): Float {
        var sum = 0f
        for (i in 1..LIGHT_STEPS) {
            val row = y - i * 5
            if (row < 0) break
            sum += density[row * W + (x + i * 3) % W]
        }
        return sum
    }

    private fun density(look: Look, shape: FloatArray): FloatArray {
        val out = FloatArray(W * H)
        for (y in 0 until H) {
            val v = y / H.toFloat()
            // The clouds end softly at the lower edge, and an open sky has fewer of them at the top.
            val edge = smooth(1f, 0.62f, v) * (if (look.cover < 0.6f) smooth(0f, 0.16f, v) else 1f)
            for (x in 0 until W) {
                val n = fbm(x * CELLS / W.toFloat(), v * 3.4f, look.seed)
                shape[y * W + x] = n
                out[y * W + x] = smooth(0.72f - 0.5f * look.cover, 0.72f - 0.5f * look.cover + look.soft, n) * edge
            }
        }
        return out
    }

    private fun fbm(x: Float, y: Float, seed: Int): Float {
        var sum = 0f
        var size = 0.5f
        var step = 1
        repeat(OCTAVES) {
            sum += size * noise(x * step, y * step, CELLS * step, seed + it)
            size *= 0.5f
            step *= 2
        }
        return sum
    }

    /** Smooth noise from 0 to 1 that repeats after [period] cells in x. */
    internal fun noise(x: Float, y: Float, period: Int, seed: Int): Float {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = (x - x0).let { it * it * (3 - 2 * it) }
        val fy = (y - y0).let { it * it * (3 - 2 * it) }
        val left = x0.mod(period)
        val right = (x0 + 1).mod(period)
        val top = hash(left, y0, seed) * (1 - fx) + hash(right, y0, seed) * fx
        val low = hash(left, y0 + 1, seed) * (1 - fx) + hash(right, y0 + 1, seed) * fx
        return top * (1 - fy) + low * fy
    }

    private fun hash(x: Int, y: Int, seed: Int): Float {
        var h = x * 374761393 + y * 668265263 + seed * 1274126177
        h = (h xor (h ushr 13)) * 1274126177
        return ((h xor (h ushr 16)) and 0xFFFF) / 65535f
    }

    private fun smooth(from: Float, to: Float, v: Float): Float {
        val t = ((v - from) / (to - from)).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }

    private fun mix(a: Int, b: Int, t: Float): Int {
        fun part(shift: Int) = ((a ushr shift and 0xFF) * (1 - t) + (b ushr shift and 0xFF) * t).toInt() shl shift
        return part(16) or part(8) or part(0)
    }
}
