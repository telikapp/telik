package io.github.henry753951.airplayremote.launcher.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.withTranslation
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

/** Spec 034 US8: what moves over [WeatherArt]. A frame allocates nothing. */
internal class WeatherMotion(private val scene: WeatherScene) {
    private class Bit(val x: Float, val y: Float, val near: Float)

    private val random = Random(8)
    private val bits = List(count(scene)) { Bit(random.nextFloat(), random.nextFloat(), random.nextFloat()) }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val puff = Paint().apply {
        val color = if (scene.isDay) 0xFFFFFF else 0x9AA6C4
        shader = RadialGradient(0f, 0f, 1f, (0x46 shl 24) or color, color, Shader.TileMode.CLAMP)
    }

    /** Draws the moment [ms] into the space of [WeatherArt.W] by [WeatherArt.H]. */
    fun draw(canvas: Canvas, ms: Long) {
        val t = ms / 1000f
        when (scene.kind) {
            WeatherScene.Kind.CLEAR -> if (scene.isDay) mist(canvas, t) else stars(canvas, t)
            WeatherScene.Kind.PARTLY, WeatherScene.Kind.CLOUDS, WeatherScene.Kind.FOG -> mist(canvas, t)
            WeatherScene.Kind.RAIN -> rain(canvas, t)
            WeatherScene.Kind.STORM -> { flash(canvas, t); rain(canvas, t) }
            WeatherScene.Kind.SNOW -> snow(canvas, t)
        }
    }

    private fun rain(canvas: Canvas, t: Float) {
        paint.strokeCap = Paint.Cap.ROUND
        bits.forEach { b ->
            val length = 20f + 46f * b.near
            val y = wrap(b.y + t * (0.9f + 0.9f * b.near)) * (HEIGHT + length) - length
            val x = b.x * (WIDTH + HEIGHT * SLANT) - y * SLANT
            paint.strokeWidth = 1.3f + 1.9f * b.near
            paint.color = Color.argb(60 + (120 * b.near).toInt(), 220, 235, 247)
            canvas.drawLine(x, y, x - length * SLANT, y + length, paint)
        }
    }

    private fun snow(canvas: Canvas, t: Float) = bits.forEach { b ->
        val r = 2f + 6f * b.near * b.near
        val y = wrap(b.y + t * (0.05f + 0.10f * b.near)) * (HEIGHT + 2 * r) - r
        val x = b.x * WIDTH + (12f + 22f * b.near) * sin(t * (0.5f + b.x) + b.y * 6f)
        paint.color = Color.argb(230 - (90 * b.near).toInt(), 255, 255, 255)
        canvas.drawCircle(x, y, r, paint)
    }

    private fun stars(canvas: Canvas, t: Float) = bits.forEach { b ->
        val light = 0.5f + 0.5f * sin(t * (0.7f + 1.6f * b.near) + b.x * 40f)
        paint.color = Color.argb((235 * light).toInt(), 255, 255, 255)
        canvas.drawCircle(b.x * WIDTH, b.y * HEIGHT * 0.55f, 1.4f + 1.7f * b.near, paint)
    }

    /** Thin clouds that go slowly to the right. */
    private fun mist(canvas: Canvas, t: Float) = bits.forEach { b ->
        val r = 170f + 190f * b.near
        val x = wrap(b.x + t * (0.008f + 0.012f * b.near)) * (WIDTH + 4 * r) - 2 * r
        canvas.withTranslation(x, HEIGHT * (0.08f + 0.5f * b.y)) {
            scale(r * 1.9f, r * 0.42f)
            drawCircle(0f, 0f, 1f, puff)
        }
    }

    /** One soft flash in [FLASH_EVERY_S]: far below three in a second, the limit for people with photosensitivity. */
    private fun flash(canvas: Canvas, t: Float) {
        val at = t % FLASH_EVERY_S
        if (at > FLASH_S) return
        canvas.drawColor(Color.argb((60 * sin(PI * at / FLASH_S)).toInt(), 214, 208, 255))
    }

    companion object {
        private const val WIDTH = WeatherArt.W.toFloat()
        private const val HEIGHT = WeatherArt.H.toFloat()
        private const val SLANT = 0.26f
        private const val FLASH_EVERY_S = 7f
        private const val FLASH_S = 0.7f

        /** Always from 0 to 1, so a drop that leaves the screen comes back at the other side. */
        fun wrap(v: Float): Float = v - kotlin.math.floor(v)

        fun count(scene: WeatherScene): Int = when (scene.kind) {
            WeatherScene.Kind.RAIN, WeatherScene.Kind.STORM -> 130
            WeatherScene.Kind.SNOW -> 110
            WeatherScene.Kind.CLEAR -> if (scene.isDay) 2 else 45
            WeatherScene.Kind.PARTLY -> 3
            WeatherScene.Kind.CLOUDS, WeatherScene.Kind.FOG -> 5
        }
    }
}
