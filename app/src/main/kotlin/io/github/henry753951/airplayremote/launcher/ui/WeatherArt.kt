package io.github.henry753951.airplayremote.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.core.graphics.createBitmap
import java.util.Random
import kotlin.math.sin

/** The weather that [WeatherArt] draws. */
internal data class WeatherScene(val kind: Kind, val isDay: Boolean) {
    enum class Kind { CLEAR, PARTLY, CLOUDS, FOG, RAIN, SNOW, STORM }

    companion object {
        /** For a WMO code of Open-Meteo. */
        fun of(code: Int, isDay: Boolean) = WeatherScene(
            when (code) {
                0 -> Kind.CLEAR
                1, 2 -> Kind.PARTLY
                45, 48 -> Kind.FOG
                in 51..67, in 80..82 -> Kind.RAIN
                in 71..77, 85, 86 -> Kind.SNOW
                in 95..99 -> Kind.STORM
                else -> Kind.CLOUDS
            },
            isDay,
        )
    }
}

/**
 * Spec 034 US8: a full screen landscape for each weather, drawn with code, so the app has no picture files. The sun and
 * the moon stand at the right, over the clock. [WeatherMotion] adds what moves.
 */
internal object WeatherArt {
    /** The drawing space. The bitmap is a little smaller than the screen: the picture is soft, and this saves memory. */
    const val W = 1497
    const val H = 842
    private const val SCALE = 720f / H
    private var last: Pair<WeatherScene, Bitmap>? = null

    /** Takes some 100 ms: call it on a background thread. It keeps the last picture. */
    @Synchronized
    fun get(scene: WeatherScene): Bitmap = last?.takeIf { it.first == scene }?.second ?: draw(scene).also { last = scene to it }

    /** The glow of the backdrop around the picture. */
    fun glow(scene: WeatherScene): Int = sky(scene)[1]

    fun draw(scene: WeatherScene): Bitmap {
        val out = createBitmap(1280, 720)
        out.setHasAlpha(false)
        Scenery(Canvas(out).apply { scale(SCALE, SCALE) }, scene).paint()
        return out
    }

    private fun sky(s: WeatherScene): IntArray = when (s.kind) {
        WeatherScene.Kind.CLEAR, WeatherScene.Kind.PARTLY ->
            if (s.isDay) colors(0xFF1E6FC8, 0xFF63AEEA, 0xFFFFDDA8) else colors(0xFF060B22, 0xFF1B2A5E, 0xFF5A4C86)
        WeatherScene.Kind.CLOUDS -> if (s.isDay) colors(0xFF5B7690, 0xFF93A9BC, 0xFFD5DCE0) else colors(0xFF0C1220, 0xFF27324A, 0xFF4B546B)
        WeatherScene.Kind.FOG -> if (s.isDay) colors(0xFF8C9AA5, 0xFFB4BEC4, 0xFFDADDDC) else colors(0xFF141A24, 0xFF333C4A, 0xFF5A6370)
        WeatherScene.Kind.RAIN -> if (s.isDay) colors(0xFF34495C, 0xFF5E7688, 0xFF93A4AE) else colors(0xFF080E18, 0xFF1C2A3C, 0xFF36475A)
        WeatherScene.Kind.SNOW -> if (s.isDay) colors(0xFF7D98B4, 0xFFB2C6D8, 0xFFE9EEF2) else colors(0xFF0D1730, 0xFF2C3E66, 0xFF63749A)
        WeatherScene.Kind.STORM -> if (s.isDay) colors(0xFF1F2638, 0xFF454C66, 0xFF7C7890) else colors(0xFF070912, 0xFF1F2238, 0xFF45405E)
    }

    private fun colors(vararg c: Long) = IntArray(c.size) { c[it].toInt() }

    private class Scenery(private val canvas: Canvas, private val scene: WeatherScene) {
        private val random = Random(34)
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        private val sky = sky(scene)

        fun paint() {
            paint.shader = LinearGradient(0f, 0f, 0f, H * 0.72f, sky, null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
            paint.shader = null
            val kind = scene.kind
            val open = kind == WeatherScene.Kind.CLEAR || kind == WeatherScene.Kind.PARTLY
            if (open && scene.isDay) sun()
            if (open && !scene.isDay) { stars(); moon() }
            if (!open) disk()
            if (kind == WeatherScene.Kind.STORM) lightning()
            clouds()
            hills()
            if (kind == WeatherScene.Kind.FOG) fog()
            scrim()
        }

        /** White text stays readable: darker at the lower edge and a little at the top. */
        private fun scrim() {
            val shade = intArrayOf(0x40000000, 0, 0x4D000000, 0xB8000000.toInt())
            paint.shader = LinearGradient(0f, 0f, 0f, H.toFloat(), shade, floatArrayOf(0f, 0.25f, 0.55f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, W.toFloat(), H.toFloat(), paint)
            paint.shader = null
        }

        private fun glow(x: Float, y: Float, r: Float, color: Int, alpha: Int) {
            paint.shader = RadialGradient(x, y, r, withAlpha(color, alpha), withAlpha(color, 0), Shader.TileMode.CLAMP)
            canvas.drawCircle(x, y, r, paint)
            paint.shader = null
        }

        private fun sun() {
            glow(SUN_X, SUN_Y, 520f, 0xFFFFE9B0.toInt(), 170)
            glow(SUN_X, SUN_Y, 210f, 0xFFFFF4D6.toInt(), 230)
            paint.color = 0xFFFFFBEF.toInt()
            canvas.drawCircle(SUN_X, SUN_Y, 74f, paint)
        }

        /** The sun or the moon behind closed clouds: only a light spot. */
        private fun disk() = glow(SUN_X, SUN_Y, 380f, WHITE, if (scene.isDay) 90 else 34)

        private fun stars() = repeat(230) {
            val r = 0.7f + random.nextFloat() * random.nextFloat() * 2.4f
            val x = random.nextFloat() * W
            val y = random.nextFloat() * H * 0.62f
            if (r > 2.1f) glow(x, y, r * 5, WHITE, 60)
            paint.color = withAlpha(WHITE, 90 + random.nextInt(165))
            canvas.drawCircle(x, y, r, paint)
        }

        private fun moon() {
            glow(SUN_X, SUN_Y, 330f, 0xFFBFCBFF.toInt(), 95)
            val full = Path().apply { addCircle(SUN_X, SUN_Y, 72f, Path.Direction.CW) }
            val cut = Path().apply { addCircle(SUN_X - 34f, SUN_Y - 20f, 64f, Path.Direction.CW) }
            full.op(cut, Path.Op.DIFFERENCE)
            paint.color = 0xFFF6F2E2.toInt()
            canvas.drawPath(full, paint)
        }

        private fun clouds() {
            val dark = scene.kind == WeatherScene.Kind.RAIN || scene.kind == WeatherScene.Kind.STORM
            val top = if (scene.isDay) (if (dark) 0xFF9AA8B4 else 0xFFFFFFFF) else (if (dark) 0xFF3B485C else 0xFF77839F)
            val base = if (scene.isDay) (if (dark) 0xFF4A5868 else 0xFFB9C7D4) else (if (dark) 0xFF141C2A else 0xFF2D3852)
            when (scene.kind) {
                WeatherScene.Kind.CLEAR -> Unit
                WeatherScene.Kind.PARTLY -> {
                    cloud(850f, 330f, 1.15f, top.toInt(), base.toInt())
                    cloud(1330f, 200f, 0.7f, top.toInt(), base.toInt())
                }
                WeatherScene.Kind.FOG -> cloud(1120f, 180f, 1.3f, top.toInt(), base.toInt())
                else -> {
                    val small = listOf(620f to 110f, 950f to 70f, 1380f to 100f, 330f to 190f, 90f to 120f)
                    small.forEach { (x, y) -> cloud(x, y, 1.1f, top.toInt(), base.toInt()) }
                    cloud(780f, 270f, 1.35f, top.toInt(), base.toInt())
                    cloud(1240f, 250f, 1.5f, top.toInt(), base.toInt())
                }
            }
        }

        /** A heap of soft balls with a flat base: the lower layer is dark, the upper one is light. */
        private fun cloud(cx: Float, cy: Float, size: Float, top: Int, base: Int) {
            val balls = listOf(-170f to 52f, -105f to 82f, -30f to 112f, 55f to 96f, 125f to 70f, 185f to 44f)
            for ((color, lift) in listOf(base to 0f, top to 16f)) {
                balls.forEach { (dx, r) ->
                    val radius = r * size
                    val x = cx + dx * size
                    val y = cy - radius * 0.62f - lift * size
                    paint.shader = RadialGradient(
                        x - radius * 0.1f, y - radius * 0.15f, radius,
                        intArrayOf(color, withAlpha(color, 235), withAlpha(color, 0)), floatArrayOf(0f, 0.68f, 1f), Shader.TileMode.CLAMP,
                    )
                    canvas.drawCircle(x, y, radius, paint)
                }
            }
            paint.shader = null
        }

        private fun hills() {
            val far = mix(sky[2], if (scene.isDay) 0xFF4C6C86.toInt() else 0xFF0B1226.toInt(), 0.45f)
            val near = when {
                scene.kind == WeatherScene.Kind.SNOW -> if (scene.isDay) 0xFFF4F8FB.toInt() else 0xFF8393B4.toInt()
                scene.isDay -> 0xFF274A42.toInt()
                else -> 0xFF070C16.toInt()
            }
            repeat(LAYERS) { i ->
                val part = i / (LAYERS - 1f)
                val y = H * (0.50f + 0.13f * i)
                val height = 78f - 16f * i
                fun ridge(x: Float) = y - height * (sin(x / (150f + 55 * i) + i * 2.1f) + 0.45f * sin(x / (61f + 13 * i) + i) + 0.12f * sin(x / 17f + i))
                val path = Path().apply {
                    moveTo(0f, H.toFloat())
                    for (x in 0..W step 6) lineTo(x.toFloat(), ridge(x.toFloat()))
                    lineTo(W.toFloat(), H.toFloat())
                    close()
                }
                paint.color = mix(far, near, part)
                canvas.drawPath(path, paint)
                if (i == LAYERS - 1) trees(::ridge)
            }
        }

        private fun trees(ridge: (Float) -> Float) = repeat(60) {
            val x = W * random.nextFloat()
            val h = 46f + random.nextFloat() * 62f
            val y = ridge(x) + 10f
            paint.color = if (scene.isDay) 0xFF17332F.toInt() else 0xFF04070E.toInt()
            repeat(3) { part -> fir(x, y - h * 0.26f * part, h * (0.62f - 0.13f * part)) }
            if (scene.kind == WeatherScene.Kind.SNOW) {
                paint.color = withAlpha(WHITE, if (scene.isDay) 225 else 130)
                fir(x, y - h * 0.62f, h * 0.24f)
            }
        }

        private fun fir(x: Float, y: Float, h: Float) = canvas.drawPath(
            Path().apply { moveTo(x - h * 0.34f, y); lineTo(x, y - h); lineTo(x + h * 0.34f, y); close() }, paint,
        )

        private fun fog() = repeat(5) { i ->
            val y = H * (0.36f + 0.10f * i)
            val color = withAlpha(if (scene.isDay) 0xFFF1F3F3.toInt() else 0xFF7C8796.toInt(), 150)
            paint.shader = LinearGradient(0f, y - 60f, 0f, y + 60f, intArrayOf(0, color, 0), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, y - 60f, W.toFloat(), y + 60f, paint)
            paint.shader = null
        }

        private fun lightning() {
            glow(1060f, 330f, 420f, 0xFFC9C2FF.toInt(), 150)
            val bolt = Path().apply {
                moveTo(1090f, 170f)
                listOf(1040f to 290f, 1080f to 296f, 1018f to 420f, 1058f to 424f, 995f to 560f).forEach { (x, y) -> lineTo(x, y) }
            }
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.MITER
            for ((width, color) in listOf(22f to 0x40D9D2FF, 7f to 0xFFFFFBE8.toInt())) {
                paint.strokeWidth = width
                paint.color = color
                canvas.drawPath(bolt, paint)
            }
            paint.style = Paint.Style.FILL
        }
    }

    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val LAYERS = 3
    private const val SUN_X = 1080f
    private const val SUN_Y = 225f

    private fun withAlpha(color: Int, alpha: Int) = (color and 0xFFFFFF) or (alpha shl 24)

    private fun mix(a: Int, b: Int, t: Float): Int {
        fun part(shift: Int) = ((a ushr shift and 0xFF) * (1 - t) + (b ushr shift and 0xFF) * t).toInt() shl shift
        return (0xFF shl 24) or part(16) or part(8) or part(0)
    }
}
