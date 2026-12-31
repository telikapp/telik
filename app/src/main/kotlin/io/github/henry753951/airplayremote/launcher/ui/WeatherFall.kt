package io.github.henry753951.airplayremote.launcher.ui

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import androidx.core.graphics.withTranslation
import io.github.henry753951.airplayremote.launcher.ui.WeatherScene.Kind
import java.util.Random
import kotlin.math.floor
import kotlin.math.sin

/** The upper edge of the weather tile in the space of [WeatherSky]. */
internal class WeatherSpot {
    var left = 0f
    var right = 0f
    var top = 0f
}

/** Spec 034 US8: rain, snow and stars at three depths. The near ones are large, quick and soft. */
internal class WeatherFall(private val scene: WeatherScene) {
    private val random = Random(34)
    private val rain = scene.kind == Kind.RAIN || scene.kind == Kind.STORM
    private val drops = if (rain) List(3) { Depth(it, DROPS[it]) } else emptyList()
    private val flakes = if (scene.kind == Kind.SNOW) List(3) { Depth(it, FLAKES[it]) } else emptyList()
    private val stars = if (scene.isDay) null else Depth(0, STARS)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val splash = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB4E1EDF8.toInt() }
    private val flake = List(3) { WeatherSky.spot(0xFFFFFF, FLAKE_LIGHT[it], hard = it == 0) }
    private val star = Paint(Paint.ANTI_ALIAS_FLAG)
    private val meteor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 2.2f
        shader = LinearGradient(0f, 0f, METEOR, 0f, 0x00FFFFFF, 0xE6FFFFFF.toInt(), Shader.TileMode.CLAMP)
    }

    private inner class Depth(val z: Int, count: Int) {
        val x = FloatArray(count) { random.nextFloat() }
        val y = FloatArray(count) { random.nextFloat() }
        val lines = FloatArray(count * 4)
    }

    fun draw(canvas: Canvas, t: Float, spot: WeatherSpot?) {
        for (d in drops) drops(canvas, d, t)
        if (rain && spot != null && spot.right > spot.left) splashes(canvas, t, spot)
        for (d in flakes) flakes(canvas, d, t)
    }

    private fun drops(canvas: Canvas, d: Depth, t: Float) {
        val length = 26f + 34f * d.z
        val span = WeatherSky.HEIGHT + length
        for (i in d.x.indices) {
            val y = wrap(d.y[i] + t * (1.5f + 0.55f * d.z)) * span - length
            val x = d.x[i] * (WeatherSky.WIDTH + span * SLANT) - y * SLANT
            d.lines[i * 4] = x
            d.lines[i * 4 + 1] = y
            d.lines[i * 4 + 2] = x - length * SLANT
            d.lines[i * 4 + 3] = y + length
        }
        line.strokeWidth = 0.9f + 0.6f * d.z
        line.color = ((46 + 26 * d.z) shl 24) or 0xDCE9F5
        canvas.drawLines(d.lines, line)
    }

    /** Small drops jump from the edge of the tile and fall back. */
    private fun splashes(canvas: Canvas, t: Float, spot: WeatherSpot) {
        for (i in 0 until SPLASHES) {
            val life = t * 2.6f + i * 0.37f
            val at = wrap(life)
            val turn = floor(life)
            val x = spot.left + (spot.right - spot.left) * wrap(turn * 0.618f + i * 0.271f)
            val up = 4f * at * (1 - at) * (12f + 14f * wrap(i * 0.53f))
            val side = 16f * at
            val r = 2.4f * (1 - 0.7f * at)
            canvas.drawCircle(x - side, spot.top - up, r, splash)
            canvas.drawCircle(x + side * 0.8f, spot.top - up * 0.8f, r, splash)
        }
    }

    private fun flakes(canvas: Canvas, d: Depth, t: Float) {
        val r = FLAKE_SIZE[d.z]
        for (i in d.x.indices) {
            val y = wrap(d.y[i] + t * (0.045f + 0.05f * d.z)) * (WeatherSky.HEIGHT + 2 * r) - r
            val sway = (14f + 16f * d.z) * sin(t * (0.5f + 0.5f * d.x[i]) + d.y[i] * 20f)
            val x = wrap(d.x[i] - t * 0.006f * (d.z + 1)) * (WeatherSky.WIDTH + 2 * r) - r + sway
            WeatherSky.disc(canvas, flake[d.z], x, y, r * (0.7f + 0.6f * d.x[i]))
        }
    }

    fun stars(canvas: Canvas, t: Float) {
        val d = stars ?: return
        for (i in d.x.indices) {
            val size = d.x[(i + 7) % d.x.size]
            val light = 0.62f + 0.38f * sin(t * (0.6f + 1.8f * size) + i)
            star.color = ((235 * light * (0.35f + 0.65f * size)).toInt() shl 24) or 0xFFFFFF
            // More stars stand near the top.
            canvas.drawCircle(d.x[i] * WeatherSky.WIDTH, d.y[i] * d.y[i] * WeatherSky.HEIGHT * 0.72f, 0.7f + 1.3f * size * size, star)
        }
        meteor(canvas, t)
    }

    private fun meteor(canvas: Canvas, t: Float) {
        val at = (t + 3f) % METEOR_EVERY_S / METEOR_S
        if (at > 1f) return
        val turn = floor((t + 3f) / METEOR_EVERY_S)
        meteor.alpha = (255 * sin(Math.PI * at)).toInt()
        canvas.withTranslation(WeatherSky.WIDTH * (0.15f + 0.6f * wrap(turn * 0.618f)) + 420f * at, 70f + 150f * at) {
            rotate(20f)
            drawLine(0f, 0f, METEOR, 0f, meteor)
        }
    }

    companion object {
        private const val SLANT = 0.10f
        private const val STARS = 150
        private const val SPLASHES = 22
        private const val METEOR = 150f
        private const val METEOR_EVERY_S = 11f
        private const val METEOR_S = 0.8f
        private val DROPS = intArrayOf(170, 90, 34)
        private val FLAKES = intArrayOf(80, 36, 9)
        private val FLAKE_SIZE = floatArrayOf(2.6f, 5.5f, 15f)
        private val FLAKE_LIGHT = floatArrayOf(0.85f, 0.9f, 0.42f)

        /** Always from 0 to 1, so a drop that leaves the screen comes back at the other side. */
        fun wrap(v: Float): Float = v - floor(v)
    }
}
