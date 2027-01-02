package io.github.henry753951.airplayremote.launcher.ui

import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.withTranslation
import io.github.henry753951.airplayremote.launcher.ui.WeatherScene.Kind
import kotlin.math.PI
import kotlin.math.sin

/**
 * Spec 034 US8: the sky of the weather on the whole screen: the light, clouds that go by at two depths, and what falls.
 * It draws in a space of [WIDTH] by [HEIGHT]. A frame allocates nothing. Make it on a background thread.
 */
internal class WeatherSky(private val scene: WeatherScene) {
    private val falls = WeatherFall(scene)
    private val sky = Paint().apply {
        shader = LinearGradient(0f, 0f, 0f, HEIGHT, skyOf(scene), floatArrayOf(0f, 0.42f, 0.72f, 1f), Shader.TileMode.CLAMP)
    }
    private val clouds: BitmapShader? = lookOf(scene)?.let {
        BitmapShader(CloudTexture.draw(it), Shader.TileMode.REPEAT, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
    }
    private val far = Paint().apply { shader = clouds; alpha = 150 }
    private val near = Paint().apply { shader = clouds }
    private val matrix = Matrix()
    private val glow = spot(if (scene.isDay) 0xFFF1CC else 0xB9C6FF, 0.55f)
    private val core = spot(0xFFFFFF, 1f)
    private val flare = spot(0xFFE9C4, 0.16f, hard = true)
    private val bolt = spot(0xCFC8FF, 0.85f)

    /** Draws the moment [ms]. Drops break on [spot], the upper edge of the weather tile. */
    fun draw(canvas: Canvas, ms: Long, spot: WeatherSpot?) {
        val t = ms / 1000f
        canvas.drawRect(0f, 0f, WIDTH, HEIGHT, sky)
        val open = scene.kind == Kind.CLEAR || scene.kind == Kind.PARTLY
        if (open && scene.isDay) sun(canvas, t)
        if (open && !scene.isDay) falls.stars(canvas, t)
        if (scene.kind == Kind.STORM) lightning(canvas, t)
        if (clouds != null) {
            layer(canvas, far, 1.9f, -0.02f * HEIGHT, t * 5f + 700f)
            layer(canvas, near, 2.8f, -0.10f * HEIGHT, t * 11f)
        }
        falls.draw(canvas, t, spot)
    }

    private fun layer(canvas: Canvas, paint: Paint, size: Float, top: Float, shift: Float) {
        matrix.setScale(size, size * 0.77f)
        matrix.postTranslate(shift, top)
        paint.shader.setLocalMatrix(matrix)
        canvas.drawRect(0f, 0f, WIDTH, top + CloudTexture.H * size * 0.77f, paint)
    }

    private fun sun(canvas: Canvas, t: Float) {
        val breath = 1f + 0.03f * sin(t * 0.7f)
        disc(canvas, glow, SUN_X, SUN_Y, 760f * breath)
        disc(canvas, glow, SUN_X, SUN_Y, 330f * breath)
        disc(canvas, core, SUN_X, SUN_Y, 120f)
        if (scene.kind != Kind.CLEAR) return
        // The reflections of a lens lie on the line from the sun through the middle of the screen.
        val sway = 0.02f * sin(t * 0.35f)
        for (i in FLARE_AT.indices) {
            val at = FLARE_AT[i] + sway
            disc(canvas, flare, SUN_X + (WIDTH / 2 - SUN_X) * at, SUN_Y + (HEIGHT / 2 - SUN_Y) * at, FLARE_SIZE[i])
        }
    }

    /** One light in the clouds in [FLASH_EVERY_S] seconds: far below three in a second, the limit for photosensitivity. */
    private fun lightning(canvas: Canvas, t: Float) {
        val at = t % FLASH_EVERY_S
        if (at > FLASH_S) return
        val turn = (t / FLASH_EVERY_S).toInt()
        bolt.alpha = (255 * sin(PI * at / FLASH_S)).toInt()
        disc(canvas, bolt, WIDTH * (0.25f + 0.27f * (turn % 3)), HEIGHT * 0.24f, 520f)
    }

    companion object {
        const val WIDTH = 1497f
        const val HEIGHT = 842f
        private const val SUN_X = 1130f
        private const val SUN_Y = 150f
        private const val FLASH_EVERY_S = 7f
        private const val FLASH_S = 0.7f
        private val FLARE_AT = floatArrayOf(0.55f, 0.9f, 1.35f, 1.8f)
        private val FLARE_SIZE = floatArrayOf(34f, 70f, 26f, 110f)

        /** A round light with the radius 1. [disc] gives it a place and a size. */
        fun spot(rgb: Int, light: Float, hard: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            val full = ((255 * light).toInt() shl 24) or rgb
            val half = ((255 * light * (if (hard) 0.8f else 0.32f)).toInt() shl 24) or rgb
            shader = RadialGradient(0f, 0f, 1f, intArrayOf(full, half, rgb), floatArrayOf(0f, if (hard) 0.88f else 0.38f, 1f), Shader.TileMode.CLAMP)
        }

        fun disc(canvas: Canvas, paint: Paint, x: Float, y: Float, r: Float) = canvas.withTranslation(x, y) {
            scale(r, r)
            drawCircle(0f, 0f, 1f, paint)
        }

        private fun colors(vararg c: Int) = IntArray(c.size) { c[it] or (0xFF shl 24) }

        /** From the top to the lower edge. The lower part is darker, because white text stands there. */
        private fun skyOf(s: WeatherScene): IntArray = when (s.kind) {
            Kind.CLEAR, Kind.PARTLY ->
                if (s.isDay) colors(0x1F5FA8, 0x4C8FCB, 0x4A83B5, 0x1E3F60) else colors(0x04071A, 0x141D40, 0x28335C, 0x10162C)
            Kind.CLOUDS -> if (s.isDay) colors(0x5E7C96, 0x7F98AC, 0x5F7689, 0x2A3845) else colors(0x0D121D, 0x232C3D, 0x303B4F, 0x121822)
            Kind.FOG -> if (s.isDay) colors(0x7C8A95, 0x98A3AB, 0x78848D, 0x3A434B) else colors(0x14181F, 0x2C333D, 0x3A424D, 0x171B21)
            Kind.RAIN -> if (s.isDay) colors(0x38495A, 0x556879, 0x455666, 0x1E2831) else colors(0x080C14, 0x18212E, 0x232E3D, 0x0D1219)
            Kind.SNOW -> if (s.isDay) colors(0x6C8199, 0x93A6BA, 0x72869B, 0x34414F) else colors(0x101728, 0x2A3650, 0x3C4A68, 0x161D2D)
            Kind.STORM -> if (s.isDay) colors(0x222837, 0x3C4457, 0x353C4E, 0x161A24) else colors(0x06080F, 0x141826, 0x20263A, 0x0B0E17)
        }

        private fun lookOf(s: WeatherScene): CloudTexture.Look? {
            fun look(cover: Float, day: Pair<Int, Int>, night: Pair<Int, Int>, soft: Float = 0.20f) =
                (if (s.isDay) day else night).let { CloudTexture.Look(cover, it.first, it.second, soft) }
            return when (s.kind) {
                Kind.CLEAR -> null
                Kind.PARTLY -> look(0.42f, 0xFFFFFF to 0x9DB6CF, 0x7C89A8 to 0x232C47)
                Kind.CLOUDS -> look(0.72f, 0xF4F7FA to 0x75899B, 0x68748A to 0x1A2130)
                Kind.FOG -> look(0.8f, 0xDDE2E5 to 0xA9B3BA, 0x5D6773 to 0x2D343E, soft = 0.5f)
                Kind.RAIN -> look(0.8f, 0xAEBBC7 to 0x3E4C5A, 0x455163 to 0x0F151F)
                Kind.SNOW -> look(0.74f, 0xF2F6FA to 0x8296AB, 0x6C7A96 to 0x1F2940)
                Kind.STORM -> look(0.86f, 0x8A90A4 to 0x232937, 0x3F465C to 0x0A0D16)
            }
        }
    }
}
