package com.jigsawworld.app.feature.daily

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.jigsawworld.app.domain.DailyPuzzleSpec
import com.jigsawworld.app.domain.DailyTheme
import com.jigsawworld.app.domain.MonthlyDaily
import com.jigsawworld.gameengine.random.SplitMix64
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Generates the daily puzzle artwork on-device, offline, for any date.
 *
 * The date's seed drives a layered procedural scene: one of 12 themes
 * (mountain lake, desert oasis, city night, space, garden, ...) in one of
 * 8 palettes, with seeded composition — sun/moon position, mountain and
 * hill shapes, tree/flower/star/window placement, colours — plus fine
 * detail everywhere (speckles, grass, sparkles, birds) so every puzzle
 * piece has something to match. Same date always renders the identical
 * image at any size; different dates/months/years never repeat.
 */
object DailyArtworkGenerator {

    const val DESIGN_WIDTH = 1200f
    const val DESIGN_HEIGHT = 900f

    private const val MAX_CACHED = 48
    private val cache = object : LinkedHashMap<String, Bitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>): Boolean =
            size > MAX_CACHED
    }

    /** Bitmap for [spec] at the requested size (cached, shared: do not recycle). */
    fun bitmap(spec: DailyPuzzleSpec, width: Int = 1200, height: Int = 900): Bitmap {
        val key = "${spec.isoDate}@${width}x$height"
        synchronized(cache) { cache[key]?.let { return it } }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(width / DESIGN_WIDTH, height / DESIGN_HEIGHT)
        ScenePainter(spec).paint(canvas)
        synchronized(cache) { cache[key] = bitmap }
        return bitmap
    }

    fun bitmapForIso(isoDate: String, width: Int, height: Int): Bitmap? =
        MonthlyDaily.specForIso(isoDate)?.let { bitmap(it, width, height) }
}

private data class Palette(
    val skyTop: Int,
    val skyMid: Int,
    val skyBottom: Int,
    val sun: Int,
    val far: Int,
    val mid: Int,
    val near: Int,
    val ground: Int,
    val accent: Int,
    val accent2: Int,
    val water: Int,
)

private val PALETTES = listOf(
    // Dawn peach
    Palette(0xFF3B4A8C.toInt(), 0xFFB565A7.toInt(), 0xFFFFC98B.toInt(), 0xFFFFE3A3.toInt(),
        0xFF6C5B9E.toInt(), 0xFF4A4E7A.toInt(), 0xFF2E3357.toInt(), 0xFF3E6B4F.toInt(),
        0xFFFF8FA3.toInt(), 0xFFFFD166.toInt(), 0xFF5E8FC4.toInt()),
    // Fresh morning
    Palette(0xFF4FA8E0.toInt(), 0xFF9AD6F5.toInt(), 0xFFE8F9FF.toInt(), 0xFFFFF3B0.toInt(),
        0xFF7FB6A4.toInt(), 0xFF4E8D6E.toInt(), 0xFF2F6B4F.toInt(), 0xFF58A05C.toInt(),
        0xFFFF6B81.toInt(), 0xFFFFC93C.toInt(), 0xFF3FA7D6.toInt()),
    // Golden sunset
    Palette(0xFF2E2A6B.toInt(), 0xFFC94F6D.toInt(), 0xFFFF9E5E.toInt(), 0xFFFFD97D.toInt(),
        0xFF7A4A6B.toInt(), 0xFF54365E.toInt(), 0xFF35244A.toInt(), 0xFF4A5D3A.toInt(),
        0xFFFFB35C.toInt(), 0xFFE4572E.toInt(), 0xFF7A6BA5.toInt()),
    // Teal lagoon
    Palette(0xFF0F5E68.toInt(), 0xFF2AA8A0.toInt(), 0xFFBFF3E4.toInt(), 0xFFFFF6C9.toInt(),
        0xFF2E7D74.toInt(), 0xFF1F5C54.toInt(), 0xFF14423E.toInt(), 0xFF3E9B6B.toInt(),
        0xFFFF7B6B.toInt(), 0xFFFFD166.toInt(), 0xFF27B8C4.toInt()),
    // Violet dusk
    Palette(0xFF241447.toInt(), 0xFF5B2A86.toInt(), 0xFFC86DD7.toInt(), 0xFFF6E7FF.toInt(),
        0xFF4A2A6B.toInt(), 0xFF35205C.toInt(), 0xFF21153F.toInt(), 0xFF2E4A3E.toInt(),
        0xFFFF9DE2.toInt(), 0xFF8CE8FF.toInt(), 0xFF5B5EA6.toInt()),
    // Autumn ember
    Palette(0xFF7A3B2E.toInt(), 0xFFD97B4A.toInt(), 0xFFFFD9A0.toInt(), 0xFFFFE8B0.toInt(),
        0xFF9E5A3C.toInt(), 0xFF7A4230.toInt(), 0xFF54301F.toInt(), 0xFF8A6B35.toInt(),
        0xFFE4572E.toInt(), 0xFFF2A541.toInt(), 0xFF6B8E9E.toInt()),
    // Mint spring
    Palette(0xFF6BC5A8.toInt(), 0xFFB8EAD9.toInt(), 0xFFFFF6D9.toInt(), 0xFFFFF0A0.toInt(),
        0xFF8FCB9B.toInt(), 0xFF5FA87A.toInt(), 0xFF3E7D57.toInt(), 0xFF7AC74F.toInt(),
        0xFFFF8FAB.toInt(), 0xFFB388FF.toInt(), 0xFF5EC8D8.toInt()),
    // Deep night
    Palette(0xFF0B1035.toInt(), 0xFF1D2A6B.toInt(), 0xFF3E5C9E.toInt(), 0xFFF4F1DE.toInt(),
        0xFF2A3566.toInt(), 0xFF1E274D.toInt(), 0xFF131A38.toInt(), 0xFF1E3A34.toInt(),
        0xFFFFD166.toInt(), 0xFF8CE8FF.toInt(), 0xFF2A4A7F.toInt()),
)

private class ScenePainter(private val spec: DailyPuzzleSpec) {

    private val rng = SplitMix64(spec.seed xor (spec.theme.ordinal.toLong() shl 40))
    private val palette: Palette = PALETTES[spec.paletteIndex % PALETTES.size]
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val w = DailyArtworkGenerator.DESIGN_WIDTH
    private val h = DailyArtworkGenerator.DESIGN_HEIGHT

    private fun f(min: Float, max: Float): Float =
        min + rng.nextDouble().toFloat() * (max - min)

    private fun i(min: Int, max: Int): Int = min + rng.nextInt(max - min + 1)

    private fun chance(p: Double): Boolean = rng.nextDouble() < p

    private fun <T> pick(items: List<T>): T = items[rng.nextInt(items.size)]

    fun paint(canvas: Canvas) {
        when (spec.theme) {
            DailyTheme.MOUNTAIN_LAKE -> mountainLake(canvas)
            DailyTheme.DESERT_OASIS -> desertOasis(canvas)
            DailyTheme.FOREST -> forest(canvas)
            DailyTheme.LIGHTHOUSE_COAST -> lighthouseCoast(canvas)
            DailyTheme.CITY_NIGHT -> cityNight(canvas)
            DailyTheme.SPACE -> space(canvas)
            DailyTheme.GARDEN -> garden(canvas)
            DailyTheme.AUTUMN_HILLS -> autumnHills(canvas)
            DailyTheme.WINTER_VILLAGE -> winterVillage(canvas)
            DailyTheme.TROPICAL_ISLAND -> tropicalIsland(canvas)
            DailyTheme.CANYON_RIVER -> canyonRiver(canvas)
            DailyTheme.MEADOW_WINDMILL -> meadowWindmill(canvas)
        }
        detailOverlay(canvas)
    }

    // --- colour helpers ----------------------------------------------------

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun shade(color: Int, factor: Float): Int = Color.rgb(
        (Color.red(color) * factor).toInt().coerceIn(0, 255),
        (Color.green(color) * factor).toInt().coerceIn(0, 255),
        (Color.blue(color) * factor).toInt().coerceIn(0, 255),
    )

    private fun lerpColor(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt(),
        (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt(),
        (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt(),
    )

    private fun fill(canvas: Canvas, color: Int, alpha: Int = 255) {
        paint.style = Paint.Style.FILL
        paint.color = withAlpha(color, alpha)
        paint.shader = null
    }

    // --- shared primitives -------------------------------------------------

    private fun sky(canvas: Canvas, top: Int = palette.skyTop, mid: Int = palette.skyMid,
                    bottom: Int = palette.skyBottom) {
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(top, mid, bottom), floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }

    private fun stars(canvas: Canvas, count: Int, maxY: Float = 520f, alpha: Int = 220) {
        for (n in 0 until count) {
            val x = f(0f, w)
            val y = f(0f, maxY) * f(0.2f, 1f)
            val r = f(1.2f, 3.6f)
            fill(canvas, Color.WHITE, (alpha * f(0.35f, 1f)).toInt())
            canvas.drawCircle(x, y, r, paint)
            if (chance(0.08)) { // sparkle cross
                paint.strokeWidth = 1.6f
                paint.style = Paint.Style.STROKE
                canvas.drawLine(x - r * 3.4f, y, x + r * 3.4f, y, paint)
                canvas.drawLine(x, y - r * 3.4f, x, y + r * 3.4f, paint)
            }
        }
    }

    private fun sun(canvas: Canvas, x: Float, y: Float, r: Float, color: Int = palette.sun) {
        for (ring in 4 downTo 1) {
            fill(canvas, color, 26)
            canvas.drawCircle(x, y, r * (1f + ring * 0.55f), paint)
        }
        fill(canvas, color)
        canvas.drawCircle(x, y, r, paint)
        fill(canvas, Color.WHITE, 160)
        canvas.drawCircle(x - r * 0.28f, y - r * 0.28f, r * 0.42f, paint)
    }

    private fun moon(canvas: Canvas, x: Float, y: Float, r: Float) {
        for (ring in 3 downTo 1) {
            fill(canvas, 0xFFF4F1DE.toInt(), 22)
            canvas.drawCircle(x, y, r * (1f + ring * 0.5f), paint)
        }
        fill(canvas, 0xFFF7F3E3.toInt())
        canvas.drawCircle(x, y, r, paint)
        fill(canvas, 0xFFDDD6BC.toInt(), 170)
        repeat(7) {
            canvas.drawCircle(
                x + f(-r * 0.6f, r * 0.6f), y + f(-r * 0.6f, r * 0.6f), f(r * 0.08f, r * 0.2f), paint,
            )
        }
        if (chance(0.5)) { // crescent shadow
            fill(canvas, palette.skyMid, 150)
            canvas.drawCircle(x + r * 0.55f, y - r * 0.3f, r * 0.82f, paint)
        }
    }

    private fun cloud(canvas: Canvas, x: Float, y: Float, scale: Float, color: Int, alpha: Int) {
        fill(canvas, color, alpha)
        val puffs = i(4, 7)
        for (n in 0 until puffs) {
            val px = x + (n - puffs / 2f) * 34f * scale + f(-10f, 10f) * scale
            val py = y + f(-12f, 12f) * scale
            canvas.drawOval(
                RectF(px - 52f * scale, py - 26f * scale, px + 52f * scale, py + 26f * scale),
                paint,
            )
        }
    }

    private fun clouds(canvas: Canvas, count: Int, yMax: Float = 340f, alpha: Int = 200) {
        repeat(count) {
            cloud(canvas, f(60f, w - 60f), f(50f, yMax), f(0.7f, 1.7f),
                if (chance(0.4)) palette.skyBottom else Color.WHITE, (alpha * f(0.5f, 1f)).toInt())
        }
    }

    private fun birds(canvas: Canvas, count: Int, color: Int = 0xFF263238.toInt()) {
        paint.style = Paint.Style.STROKE
        paint.color = withAlpha(color, 200)
        repeat(count) {
            val x = f(60f, w - 60f)
            val y = f(60f, 380f)
            val s = f(9f, 20f)
            paint.strokeWidth = f(2.2f, 3.6f)
            val path = Path().apply {
                moveTo(x - s, y)
                quadTo(x - s * 0.4f, y - s * 0.55f, x, y)
                quadTo(x + s * 0.4f, y - s * 0.55f, x + s, y)
            }
            canvas.drawPath(path, paint)
        }
    }

    private fun mountainRange(canvas: Canvas, baseY: Float, maxHeight: Float, color: Int,
                              snow: Boolean, alpha: Int = 255) {
        val peaks = i(5, 8)
        val path = Path().apply { moveTo(-40f, baseY) }
        val peakPoints = mutableListOf<Pair<Float, Float>>()
        for (n in 0..peaks) {
            val x = -40f + (w + 80f) * n / peaks + f(-50f, 50f)
            val y = baseY - f(maxHeight * 0.35f, maxHeight)
            peakPoints += x to y
            path.lineTo(x, y)
            if (n < peaks) path.lineTo(x + (w / peaks) * f(0.35f, 0.6f), baseY - f(10f, maxHeight * 0.28f))
        }
        path.lineTo(w + 40f, baseY)
        path.close()
        fill(canvas, color, alpha)
        canvas.drawPath(path, paint)
        // Facet shading + snow caps + ridge speckles for texture.
        for ((px, py) in peakPoints) {
            fill(canvas, shade(color, 0.82f), alpha)
            val facet = Path().apply {
                moveTo(px, py)
                lineTo(px + f(40f, 110f), baseY)
                lineTo(px + f(5f, 40f), baseY)
                close()
            }
            canvas.drawPath(facet, paint)
            if (snow && py < baseY - maxHeight * 0.55f) {
                fill(canvas, Color.WHITE, 235)
                val cap = Path().apply {
                    moveTo(px - f(26f, 44f), py + f(38f, 58f))
                    lineTo(px, py)
                    lineTo(px + f(26f, 44f), py + f(38f, 58f))
                    lineTo(px + f(6f, 16f), py + f(30f, 44f))
                    lineTo(px - f(4f, 14f), py + f(42f, 56f))
                    close()
                }
                canvas.drawPath(cap, paint)
            }
        }
        speckles(canvas, 130, 0f, baseY - maxHeight * 0.8f, w, baseY, shade(color, 1.25f), 90)
    }

    private fun hills(canvas: Canvas, baseY: Float, amplitude: Float, color: Int, alpha: Int = 255) {
        val path = Path().apply { moveTo(-40f, h + 40f); lineTo(-40f, baseY + f(-amplitude, amplitude)) }
        var x = -40f
        var y = baseY
        while (x < w + 40f) {
            val nextX = x + f(180f, 320f)
            val nextY = baseY + f(-amplitude, amplitude)
            path.cubicTo(x + 90f, y - amplitude * f(0.4f, 1f), nextX - 90f, nextY + amplitude * f(0.4f, 1f), nextX, nextY)
            x = nextX
            y = nextY
        }
        path.lineTo(w + 40f, h + 40f)
        path.close()
        fill(canvas, color, alpha)
        canvas.drawPath(path, paint)
    }

    private fun pine(canvas: Canvas, x: Float, y: Float, s: Float, color: Int) {
        fill(canvas, 0xFF5D4037.toInt())
        canvas.drawRect(x - 4f * s, y - 16f * s, x + 4f * s, y, paint)
        for (tier in 0..2) {
            val tierY = y - (14f + tier * 30f) * s
            val half = (34f - tier * 8f) * s
            fill(canvas, shade(color, 0.85f + tier * 0.12f))
            val path = Path().apply {
                moveTo(x - half, tierY)
                lineTo(x, tierY - 52f * s)
                lineTo(x + half, tierY)
                close()
            }
            canvas.drawPath(path, paint)
        }
    }

    private fun roundTree(canvas: Canvas, x: Float, y: Float, s: Float, leaf: Int,
                          fruit: Int? = null) {
        fill(canvas, 0xFF6D4C41.toInt())
        val trunk = Path().apply {
            moveTo(x - 7f * s, y)
            quadTo(x - 3f * s, y - 52f * s, x - 14f * s, y - 84f * s)
            lineTo(x - 6f * s, y - 88f * s)
            quadTo(x, y - 58f * s, x + 8f * s, y - 90f * s)
            lineTo(x + 15f * s, y - 84f * s)
            quadTo(x + 5f * s, y - 50f * s, x + 8f * s, y)
            close()
        }
        canvas.drawPath(trunk, paint)
        repeat(i(6, 9)) {
            val cx = x + f(-44f, 44f) * s
            val cy = y - f(78f, 138f) * s
            fill(canvas, shade(leaf, f(0.8f, 1.2f)), 245)
            canvas.drawCircle(cx, cy, f(24f, 42f) * s, paint)
        }
        if (fruit != null) {
            fill(canvas, fruit)
            repeat(i(8, 16)) {
                canvas.drawCircle(x + f(-52f, 52f) * s, y - f(70f, 145f) * s, f(3.5f, 6f) * s, paint)
            }
        }
    }

    private fun flowers(canvas: Canvas, y0: Float, y1: Float, count: Int, colors: List<Int>) {
        repeat(count) {
            val x = f(8f, w - 8f)
            val y = f(y0, y1)
            val scale = 0.55f + (y - y0) / maxOf(1f, y1 - y0) * 1.15f
            val color = pick(colors)
            paint.style = Paint.Style.STROKE
            paint.color = withAlpha(shade(palette.ground, 0.75f), 230)
            paint.strokeWidth = 2.4f * scale
            canvas.drawLine(x, y, x + f(-4f, 4f), y - 16f * scale, paint)
            fill(canvas, color)
            repeat(5) { petal ->
                val angle = petal * 2.0 * PI / 5.0
                canvas.drawCircle(
                    x + (cos(angle) * 6.5 * scale).toFloat(),
                    y - 18f * scale + (sin(angle) * 6.5 * scale).toFloat(),
                    5.2f * scale, paint,
                )
            }
            fill(canvas, 0xFFFFF3B0.toInt())
            canvas.drawCircle(x, y - 18f * scale, 3.6f * scale, paint)
        }
    }

    private fun grass(canvas: Canvas, y0: Float, y1: Float, count: Int, color: Int) {
        paint.style = Paint.Style.STROKE
        repeat(count) {
            val x = f(0f, w)
            val y = f(y0, y1)
            val len = f(12f, 34f) * (0.6f + (y - y0) / maxOf(1f, y1 - y0))
            paint.color = withAlpha(shade(color, f(0.75f, 1.25f)), 220)
            paint.strokeWidth = f(2f, 3.6f)
            val lean = f(-9f, 9f)
            canvas.drawLine(x, y, x + lean, y - len, paint)
            canvas.drawLine(x + 5f, y, x + 5f + lean * 1.3f, y - len * 0.75f, paint)
        }
    }

    private fun speckles(canvas: Canvas, count: Int, x0: Float, y0: Float, x1: Float, y1: Float,
                         color: Int, alpha: Int) {
        repeat(count) {
            fill(canvas, color, (alpha * f(0.4f, 1f)).toInt())
            canvas.drawCircle(f(x0, x1), f(y0, y1), f(1.4f, 4.2f), paint)
        }
    }

    private fun water(canvas: Canvas, y: Float, color: Int, sunX: Float? = null) {
        paint.style = Paint.Style.FILL
        paint.shader = LinearGradient(
            0f, y, 0f, h,
            intArrayOf(lerpColor(color, Color.WHITE, 0.25f), color, shade(color, 0.72f)),
            null, Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, y, w, h, paint)
        paint.shader = null
        // Wave sparkles.
        paint.style = Paint.Style.STROKE
        repeat(150) {
            val wy = f(y + 8f, h - 8f)
            val wx = f(0f, w - 60f)
            val len = f(14f, 62f) * (0.6f + (wy - y) / maxOf(1f, h - y))
            paint.color = withAlpha(Color.WHITE, i(50, 170))
            paint.strokeWidth = f(1.8f, 3.4f)
            canvas.drawLine(wx, wy, wx + len, wy, paint)
        }
        if (sunX != null) { // glitter column under the sun/moon
            repeat(90) {
                val wy = f(y + 6f, h - 10f)
                val spread = 26f + (wy - y) * 0.22f
                val wx = sunX + f(-spread, spread)
                paint.color = withAlpha(palette.sun, i(90, 220))
                paint.strokeWidth = f(2.4f, 4.4f)
                canvas.drawLine(wx - f(8f, 30f), wy, wx + f(8f, 30f), wy, paint)
            }
        }
    }

    private fun house(canvas: Canvas, x: Float, y: Float, s: Float, wall: Int, roof: Int,
                      litWindows: Boolean = false) {
        fill(canvas, wall)
        canvas.drawRect(x - 52f * s, y - 74f * s, x + 52f * s, y, paint)
        fill(canvas, shade(wall, 0.88f))
        canvas.drawRect(x + 18f * s, y - 74f * s, x + 52f * s, y, paint)
        fill(canvas, roof)
        val roofPath = Path().apply {
            moveTo(x - 64f * s, y - 72f * s)
            lineTo(x, y - 122f * s)
            lineTo(x + 64f * s, y - 72f * s)
            close()
        }
        canvas.drawPath(roofPath, paint)
        fill(canvas, shade(roof, 0.8f))
        canvas.drawRect(x + 26f * s, y - 112f * s, x + 40f * s, y - 84f * s, paint) // chimney
        fill(canvas, 0xFF6D4C41.toInt())
        canvas.drawRect(x - 11f * s, y - 44f * s, x + 11f * s, y, paint) // door
        for (wx in listOf(-36f, 28f)) {
            fill(canvas, if (litWindows) 0xFFFFD97D.toInt() else 0xFFBFE8FF.toInt())
            canvas.drawRect(x + (wx - 10f) * s, y - 58f * s, x + (wx + 10f) * s, y - 34f * s, paint)
            paint.style = Paint.Style.STROKE
            paint.color = withAlpha(0xFF5D4037.toInt(), 200)
            paint.strokeWidth = 2.4f * s
            canvas.drawLine(x + wx * s, y - 58f * s, x + wx * s, y - 34f * s, paint)
            canvas.drawLine(x + (wx - 10f) * s, y - 46f * s, x + (wx + 10f) * s, y - 46f * s, paint)
        }
    }

    private fun rainbow(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val colors = listOf(0xFFFF6B6B.toInt(), 0xFFFFA94D.toInt(), 0xFFFFD93D.toInt(),
            0xFF6BCB77.toInt(), 0xFF4D96FF.toInt(), 0xFF9B5DE5.toInt())
        paint.style = Paint.Style.STROKE
        colors.forEachIndexed { index, color ->
            paint.color = withAlpha(color, 150)
            paint.strokeWidth = 17f
            val rr = r - index * 17f
            canvas.drawArc(RectF(cx - rr, cy - rr, cx + rr, cy + rr), 180f, 180f, false, paint)
        }
    }

    private fun balloons(canvas: Canvas, count: Int) {
        val colors = listOf(palette.accent, palette.accent2, 0xFFFF6B81.toInt(),
            0xFF4D96FF.toInt(), 0xFF6BCB77.toInt(), 0xFFB388FF.toInt())
        repeat(count) {
            val x = f(70f, w - 70f)
            val y = f(90f, 380f)
            val s = f(0.7f, 1.35f)
            val color = pick(colors)
            // Striped envelope.
            for (stripe in -2..2) {
                fill(canvas, if (stripe % 2 == 0) color else Color.WHITE, 245)
                canvas.drawOval(
                    RectF(x + stripe * 17f * s - 18f * s, y - 52f * s,
                        x + stripe * 17f * s + 18f * s, y + 34f * s),
                    paint,
                )
            }
            fill(canvas, shade(color, 0.75f))
            val neck = Path().apply {
                moveTo(x - 16f * s, y + 30f * s); lineTo(x + 16f * s, y + 30f * s)
                lineTo(x + 10f * s, y + 48f * s); lineTo(x - 10f * s, y + 48f * s); close()
            }
            canvas.drawPath(neck, paint)
            fill(canvas, 0xFF8D6E63.toInt())
            canvas.drawRect(x - 13f * s, y + 56f * s, x + 13f * s, y + 74f * s, paint)
            paint.style = Paint.Style.STROKE
            paint.color = withAlpha(0xFF4E342E.toInt(), 200)
            paint.strokeWidth = 2f * s
            canvas.drawLine(x - 12f * s, y + 44f * s, x - 12f * s, y + 58f * s, paint)
            canvas.drawLine(x + 12f * s, y + 44f * s, x + 12f * s, y + 58f * s, paint)
        }
    }

    private fun detailOverlay(canvas: Canvas) {
        // Fine grain everywhere + soft vignette: no flat, empty piece areas.
        speckles(canvas, 700, 0f, 0f, w, h, Color.WHITE, 34)
        speckles(canvas, 500, 0f, 0f, w, h, Color.BLACK, 30)
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            w / 2f, h / 2f, w * 0.72f,
            intArrayOf(Color.TRANSPARENT, withAlpha(Color.BLACK, 52)),
            floatArrayOf(0.62f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null
    }

    // --- themes ------------------------------------------------------------

    private fun mountainLake(canvas: Canvas) {
        sky(canvas)
        val sunX = f(220f, 980f)
        val sunY = f(120f, 260f)
        if (chance(0.35)) { stars(canvas, 90, 380f); moon(canvas, sunX, sunY, f(44f, 62f)) }
        else sun(canvas, sunX, sunY, f(52f, 76f))
        clouds(canvas, i(4, 7))
        birds(canvas, i(4, 9))
        mountainRange(canvas, 560f, f(300f, 400f), palette.far, snow = true)
        mountainRange(canvas, 620f, f(200f, 290f), palette.mid, snow = chance(0.6))
        water(canvas, 620f, palette.water, sunX)
        // Pine shoreline silhouettes left/right.
        for (side in listOf(0f, w)) {
            var x = side
            val dir = if (side == 0f) 1f else -1f
            repeat(i(6, 10)) {
                pine(canvas, x + dir * f(6f, 40f), f(640f, 760f), f(0.9f, 1.7f), palette.near)
                x += dir * f(26f, 58f)
            }
        }
        // Little boat.
        if (chance(0.8)) {
            val bx = f(300f, 900f)
            val by = f(700f, 800f)
            fill(canvas, 0xFF8D5524.toInt())
            val hull = Path().apply {
                moveTo(bx - 62f, by); lineTo(bx + 62f, by); lineTo(bx + 40f, by + 26f)
                lineTo(bx - 40f, by + 26f); close()
            }
            canvas.drawPath(hull, paint)
            fill(canvas, Color.WHITE, 240)
            val sail = Path().apply {
                moveTo(bx, by - 6f); lineTo(bx, by - 96f); lineTo(bx + 52f, by - 8f); close()
            }
            canvas.drawPath(sail, paint)
            fill(canvas, palette.accent, 240)
            val sail2 = Path().apply {
                moveTo(bx - 4f, by - 6f); lineTo(bx - 4f, by - 78f); lineTo(bx - 42f, by - 8f); close()
            }
            canvas.drawPath(sail2, paint)
        }
        speckles(canvas, 160, 0f, 620f, w, h, Color.WHITE, 90)
    }

    private fun desertOasis(canvas: Canvas) {
        sky(canvas, 0xFF3E7CB1.toInt(), 0xFFF2C078.toInt(), 0xFFFFE3B3.toInt())
        val sunX = f(200f, 1000f)
        sun(canvas, sunX, f(110f, 220f), f(58f, 84f), 0xFFFFDF8E.toInt())
        clouds(canvas, i(2, 5), 260f, 150)
        birds(canvas, i(3, 7))
        // Layered dunes with crest lines.
        val duneColors = listOf(0xFFE8B06E.toInt(), 0xFFDE9A52.toInt(), 0xFFD18A3E.toInt(), 0xFFBE7530.toInt())
        duneColors.forEachIndexed { index, color ->
            val baseY = 430f + index * 105f
            hills(canvas, baseY, 66f, color)
            paint.style = Paint.Style.STROKE
            paint.color = withAlpha(shade(color, 0.78f), 150)
            paint.strokeWidth = 3f
            repeat(9) {
                val y = baseY + f(6f, 92f)
                canvas.drawLine(f(0f, 500f), y, f(650f, w), y + f(-16f, 16f), paint)
            }
            speckles(canvas, 120, 0f, baseY - 40f, w, baseY + 110f, shade(color, 1.18f), 110)
        }
        // Oasis pond + palms.
        val pondX = f(380f, 820f)
        fill(canvas, 0xFF2AA8A0.toInt())
        canvas.drawOval(RectF(pondX - 230f, 742f, pondX + 230f, 862f), paint)
        fill(canvas, 0xFF7FE0D4.toInt(), 200)
        canvas.drawOval(RectF(pondX - 180f, 758f, pondX + 150f, 830f), paint)
        speckles(canvas, 90, pondX - 210f, 750f, pondX + 210f, 855f, Color.WHITE, 170)
        repeat(i(4, 7)) { palm(canvas, pondX + f(-300f, 300f), f(760f, 850f), f(0.8f, 1.35f)) }
        repeat(i(3, 6)) { cactus(canvas, f(50f, w - 50f), f(560f, 860f), f(0.7f, 1.4f)) }
        // Rocks + dry grass.
        repeat(26) {
            fill(canvas, shade(0xFF9E7B5A.toInt(), f(0.8f, 1.15f)))
            val rx = f(20f, w - 20f)
            val ry = f(600f, 880f)
            canvas.drawOval(RectF(rx, ry, rx + f(18f, 52f), ry + f(10f, 24f)), paint)
        }
        grass(canvas, 620f, 890f, 130, 0xFFB89B4E.toInt())
    }

    private fun palm(canvas: Canvas, x: Float, y: Float, s: Float) {
        paint.style = Paint.Style.STROKE
        paint.color = 0xFF8D6E63.toInt()
        paint.strokeWidth = 13f * s
        val lean = f(-46f, 46f) * s
        val trunk = Path().apply {
            moveTo(x, y)
            quadTo(x + lean * 0.4f, y - 90f * s, x + lean, y - 168f * s)
        }
        canvas.drawPath(trunk, paint)
        val topX = x + lean
        val topY = y - 168f * s
        paint.color = 0xFF2E8B57.toInt()
        repeat(9) { frond ->
            val angle = PI * (0.08 + frond * 0.105)
            val len = f(88f, 128f) * s
            paint.strokeWidth = 7f * s
            val path = Path().apply {
                moveTo(topX, topY)
                quadTo(
                    topX + (cos(angle) * len * 0.6).toFloat(),
                    topY - (sin(angle) * len * 0.75).toFloat(),
                    topX + (cos(angle) * len).toFloat(),
                    topY - (sin(angle) * len * 0.35).toFloat() + 34f * s,
                )
            }
            canvas.drawPath(path, paint)
        }
        fill(canvas, 0xFF6D4C41.toInt())
        repeat(4) { canvas.drawCircle(topX + f(-14f, 14f) * s, topY + f(2f, 16f) * s, 7f * s, paint) }
    }

    private fun cactus(canvas: Canvas, x: Float, y: Float, s: Float) {
        val green = shade(0xFF2E8B57.toInt(), f(0.85f, 1.1f))
        fill(canvas, green)
        canvas.drawRoundRect(RectF(x - 15f * s, y - 128f * s, x + 15f * s, y), 15f * s, 15f * s, paint)
        canvas.drawRoundRect(RectF(x - 44f * s, y - 92f * s, x - 14f * s, y - 68f * s), 12f * s, 12f * s, paint)
        canvas.drawRoundRect(RectF(x - 46f * s, y - 122f * s, x - 28f * s, y - 74f * s), 9f * s, 9f * s, paint)
        canvas.drawRoundRect(RectF(x + 14f * s, y - 104f * s, x + 44f * s, y - 80f * s), 12f * s, 12f * s, paint)
        canvas.drawRoundRect(RectF(x + 28f * s, y - 138f * s, x + 46f * s, y - 86f * s), 9f * s, 9f * s, paint)
        paint.style = Paint.Style.STROKE
        paint.color = withAlpha(shade(green, 0.7f), 200)
        paint.strokeWidth = 2.4f * s
        canvas.drawLine(x, y - 120f * s, x, y - 8f * s, paint)
        if (chance(0.7)) {
            fill(canvas, palette.accent)
            canvas.drawCircle(x, y - 134f * s, 9f * s, paint)
            fill(canvas, 0xFFFFF3B0.toInt())
            canvas.drawCircle(x, y - 134f * s, 4f * s, paint)
        }
    }

    private fun forest(canvas: Canvas) {
        sky(canvas, shade(palette.skyTop, 0.9f), palette.skyMid, palette.skyBottom)
        val sunX = f(240f, 960f)
        sun(canvas, sunX, f(110f, 230f), f(48f, 70f))
        clouds(canvas, i(3, 6), 300f, 170)
        birds(canvas, i(5, 10))
        mountainRange(canvas, 520f, f(220f, 320f), palette.far, snow = chance(0.4), alpha = 210)
        hills(canvas, 500f, 54f, shade(palette.mid, 1.05f))
        // Back tree line.
        var x = -20f
        while (x < w + 20f) {
            pine(canvas, x, f(560f, 620f), f(0.8f, 1.25f), palette.mid)
            x += f(34f, 62f)
        }
        hills(canvas, 640f, 46f, palette.ground)
        // Winding path.
        val pathX = f(380f, 820f)
        fill(canvas, 0xFFD9BE8C.toInt(), 235)
        val path = Path().apply {
            moveTo(pathX - 26f, 640f)
            cubicTo(pathX - 90f, 730f, pathX + 70f, 790f, pathX - 70f, h)
            lineTo(pathX + 110f, h)
            cubicTo(pathX + 120f, 790f, pathX + 30f, 720f, pathX + 30f, 640f)
            close()
        }
        canvas.drawPath(path, paint)
        speckles(canvas, 120, pathX - 90f, 650f, pathX + 120f, h, 0xFFB89B6A.toInt(), 160)
        // Front trees, bushes, mushrooms, flowers.
        repeat(i(7, 11)) {
            val tx = f(30f, w - 30f)
            if (chance(0.55)) pine(canvas, tx, f(720f, 880f), f(1.15f, 1.9f), palette.near)
            else roundTree(canvas, tx, f(740f, 885f), f(0.9f, 1.45f), shade(palette.ground, 0.9f),
                if (chance(0.5)) palette.accent else null)
        }
        repeat(30) {
            fill(canvas, shade(palette.ground, f(0.7f, 1.15f)), 240)
            val bx = f(10f, w - 10f)
            val by = f(680f, 885f)
            canvas.drawOval(RectF(bx, by, bx + f(44f, 96f), by + f(24f, 44f)), paint)
        }
        repeat(i(6, 12)) { // mushrooms
            val mx = f(30f, w - 30f)
            val my = f(760f, 885f)
            fill(canvas, 0xFFF3E5D8.toInt())
            canvas.drawRect(mx - 5f, my - 16f, mx + 5f, my, paint)
            fill(canvas, 0xFFE4572E.toInt())
            canvas.drawArc(RectF(mx - 20f, my - 34f, mx + 20f, my - 4f), 180f, 180f, true, paint)
            fill(canvas, Color.WHITE, 230)
            repeat(3) { canvas.drawCircle(mx + f(-12f, 12f), my - f(14f, 26f), 2.6f, paint) }
        }
        flowers(canvas, 700f, 890f, 90, listOf(palette.accent, palette.accent2, Color.WHITE, 0xFFFF8FAB.toInt()))
        grass(canvas, 660f, 895f, 220, palette.ground)
        // Fireflies / light motes.
        speckles(canvas, 110, 0f, 300f, w, h, 0xFFFFF3B0.toInt(), 150)
    }

    private fun lighthouseCoast(canvas: Canvas) {
        sky(canvas)
        val sunX = f(200f, 1000f)
        val dusk = chance(0.45)
        if (dusk) { stars(canvas, 110, 420f); moon(canvas, sunX, f(110f, 210f), 52f) }
        else sun(canvas, sunX, f(110f, 230f), f(54f, 76f))
        clouds(canvas, i(4, 7))
        birds(canvas, i(6, 12))
        water(canvas, 540f, palette.water, sunX)
        // Rocky headland.
        val rockX = if (chance(0.5)) f(90f, 300f) else f(900f, 1110f)
        fill(canvas, shade(palette.near, 1.05f))
        val rock = Path().apply {
            moveTo(rockX - 240f, h)
            lineTo(rockX - 150f, 640f)
            lineTo(rockX - 60f, 560f)
            lineTo(rockX + 90f, 545f)
            lineTo(rockX + 190f, 660f)
            lineTo(rockX + 250f, h)
            close()
        }
        canvas.drawPath(rock, paint)
        speckles(canvas, 180, rockX - 220f, 560f, rockX + 230f, h, shade(palette.near, 1.5f), 130)
        grass(canvas, 560f, 700f, 70, palette.ground)
        // Lighthouse with stripes + beam.
        val lx = rockX
        val ly = 552f
        val beamDir = if (rockX < w / 2) 1f else -1f
        fill(canvas, 0xFFFFF3B0.toInt(), 70)
        val beam = Path().apply {
            moveTo(lx, ly - 252f)
            lineTo(lx + beamDir * f(520f, 760f), ly - f(330f, 420f))
            lineTo(lx + beamDir * f(520f, 760f), ly - f(120f, 190f))
            close()
        }
        canvas.drawPath(beam, paint)
        for (stripe in 0..4) {
            fill(canvas, if (stripe % 2 == 0) Color.WHITE else 0xFFE4572E.toInt())
            val topY = ly - 56f - stripe * 44f
            val halfTop = 40f - stripe * 3.4f
            val halfBottom = 40f - (stripe - 1) * 3.4f
            val seg = Path().apply {
                moveTo(lx - halfBottom, topY + 44f)
                lineTo(lx - halfTop, topY)
                lineTo(lx + halfTop, topY)
                lineTo(lx + halfBottom, topY + 44f)
                close()
            }
            canvas.drawPath(seg, paint)
        }
        fill(canvas, 0xFF37474F.toInt())
        canvas.drawRect(lx - 30f, ly - 292f, lx + 30f, ly - 272f, paint)
        fill(canvas, 0xFFFFE082.toInt())
        canvas.drawRect(lx - 20f, ly - 272f, lx + 20f, ly - 240f, paint)
        fill(canvas, 0xFFE4572E.toInt())
        val cap = Path().apply {
            moveTo(lx - 34f, ly - 292f); lineTo(lx, ly - 330f); lineTo(lx + 34f, ly - 292f); close()
        }
        canvas.drawPath(cap, paint)
        house(canvas, lx + beamDir * -130f, ly + 6f, 0.72f, 0xFFFFF8E7.toInt(), 0xFFB34747.toInt(), dusk)
        // Sailboats + foam.
        repeat(i(2, 4)) {
            val bx = f(120f, w - 120f)
            val by = f(620f, 820f)
            if (kotlin.math.abs(bx - rockX) < 260f) return@repeat
            fill(canvas, shade(0xFF8D5524.toInt(), f(0.85f, 1.1f)))
            val hull = Path().apply {
                moveTo(bx - 48f, by); lineTo(bx + 48f, by); lineTo(bx + 30f, by + 20f)
                lineTo(bx - 30f, by + 20f); close()
            }
            canvas.drawPath(hull, paint)
            fill(canvas, Color.WHITE, 245)
            val sail = Path().apply {
                moveTo(bx, by - 4f); lineTo(bx, by - 82f); lineTo(bx + 44f, by - 6f); close()
            }
            canvas.drawPath(sail, paint)
        }
        speckles(canvas, 170, 0f, 545f, w, h, Color.WHITE, 110)
    }

    private fun cityNight(canvas: Canvas) {
        sky(canvas, 0xFF0B1035.toInt(), 0xFF27306B.toInt(), 0xFF6B4A8C.toInt())
        stars(canvas, 260, 560f)
        moon(canvas, f(180f, 1020f), f(100f, 220f), f(46f, 66f))
        clouds(canvas, i(3, 6), 300f, 110)
        // Far skyline.
        skyline(canvas, 700f, 0xFF232A52.toInt(), 0.75f, lit = 0.35)
        // Near skyline with lit windows.
        skyline(canvas, h, 0xFF141A38.toInt(), 1.15f, lit = 0.62)
        // Street glow + lamps.
        fill(canvas, 0xFFFFD97D.toInt(), 46)
        canvas.drawRect(0f, h - 66f, w, h, paint)
        var lampX = 60f
        while (lampX < w) {
            paint.style = Paint.Style.STROKE
            paint.color = 0xFF0E1330.toInt()
            paint.strokeWidth = 6f
            canvas.drawLine(lampX, h, lampX, h - 92f, paint)
            fill(canvas, 0xFFFFE082.toInt(), 90)
            canvas.drawCircle(lampX, h - 100f, 30f, paint)
            fill(canvas, 0xFFFFF3B0.toInt())
            canvas.drawCircle(lampX, h - 100f, 10f, paint)
            lampX += f(150f, 230f)
        }
        speckles(canvas, 120, 0f, h - 70f, w, h, 0xFFFFD97D.toInt(), 120)
    }

    private fun skyline(canvas: Canvas, baseY: Float, color: Int, scale: Float, lit: Double) {
        var x = -30f
        while (x < w + 30f) {
            val bw = f(74f, 150f) * scale
            val bh = f(210f, 520f) * scale
            fill(canvas, shade(color, f(0.85f, 1.18f)))
            canvas.drawRect(x, baseY - bh, x + bw, baseY, paint)
            if (chance(0.4)) { // rooftop block / antenna
                canvas.drawRect(x + bw * 0.3f, baseY - bh - 26f * scale, x + bw * 0.7f, baseY - bh, paint)
            }
            if (chance(0.3)) {
                paint.style = Paint.Style.STROKE
                paint.color = withAlpha(color, 255)
                paint.strokeWidth = 4f
                canvas.drawLine(x + bw / 2, baseY - bh, x + bw / 2, baseY - bh - f(40f, 90f) * scale, paint)
                fill(canvas, 0xFFFF5252.toInt())
                canvas.drawCircle(x + bw / 2, baseY - bh - 52f * scale, 5f, paint)
            }
            // Windows grid.
            val cols = (bw / (26f * scale)).toInt().coerceAtLeast(2)
            val rows = (bh / (38f * scale)).toInt().coerceAtLeast(3)
            for (col in 0 until cols) {
                for (row in 0 until rows) {
                    val wx = x + 12f * scale + col * 26f * scale
                    val wy = baseY - bh + 16f * scale + row * 38f * scale
                    if (chance(lit)) {
                        fill(canvas, pick(listOf(0xFFFFD97D.toInt(), 0xFFFFF3B0.toInt(), 0xFFBFE8FF.toInt())), i(170, 255))
                    } else {
                        fill(canvas, shade(color, 1.45f), 150)
                    }
                    canvas.drawRect(wx, wy, wx + 13f * scale, wy + 18f * scale, paint)
                }
            }
            x += bw + f(4f, 26f)
        }
    }

    private fun space(canvas: Canvas) {
        sky(canvas, 0xFF05071F.toInt(), 0xFF141B4D.toInt(), 0xFF2E2A6B.toInt())
        // Nebula blobs.
        repeat(9) {
            val nx = f(0f, w)
            val ny = f(0f, h * 0.75f)
            val nr = f(120f, 320f)
            paint.style = Paint.Style.FILL
            paint.shader = RadialGradient(
                nx, ny, nr,
                intArrayOf(withAlpha(pick(listOf(palette.accent, palette.accent2, 0xFF7B61FF.toInt())), 74), Color.TRANSPARENT),
                null, Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(nx, ny, nr, paint)
            paint.shader = null
        }
        stars(canvas, 420, h, 255)
        // Big ringed planet.
        val px = f(320f, 880f)
        val py = f(240f, 420f)
        val pr = f(120f, 175f)
        val planetColors = listOf(0xFFE8B06E.toInt(), 0xFF7FB6D9.toInt(), 0xFFC86DD7.toInt(), 0xFF8FD0A8.toInt())
        val planet = pick(planetColors)
        paint.style = Paint.Style.STROKE
        for (ring in 0..3) {
            paint.color = withAlpha(shade(planet, 1.25f - ring * 0.14f), 190 - ring * 32)
            paint.strokeWidth = 15f - ring * 2.6f
            canvas.drawOval(
                RectF(px - pr * (1.55f + ring * 0.17f), py - pr * 0.42f - ring * 7f,
                    px + pr * (1.55f + ring * 0.17f), py + pr * 0.42f + ring * 7f),
                paint,
            )
        }
        fill(canvas, planet)
        canvas.drawCircle(px, py, pr, paint)
        // Planet bands + storm spot, clipped to the disc.
        canvas.save()
        val clip = Path().apply { addCircle(px, py, pr, Path.Direction.CW) }
        canvas.clipPath(clip)
        var bandY = py - pr
        while (bandY < py + pr) {
            val bandH = f(16f, 42f)
            fill(canvas, shade(planet, f(0.78f, 1.22f)), 190)
            canvas.drawRect(px - pr, bandY, px + pr, bandY + bandH, paint)
            bandY += bandH
        }
        fill(canvas, shade(planet, 0.68f), 210)
        canvas.drawOval(RectF(px + pr * 0.12f, py + pr * 0.18f, px + pr * 0.62f, py + pr * 0.48f), paint)
        fill(canvas, Color.WHITE, 70)
        canvas.drawCircle(px - pr * 0.42f, py - pr * 0.45f, pr * 0.55f, paint)
        canvas.restore()
        // Small moons / planets.
        repeat(i(2, 4)) {
            val mx = f(80f, w - 80f)
            val my = f(70f, 560f)
            if (kotlin.math.abs(mx - px) < pr + 130f && kotlin.math.abs(my - py) < pr + 90f) return@repeat
            val mr = f(24f, 58f)
            fill(canvas, pick(planetColors + Color.WHITE))
            canvas.drawCircle(mx, my, mr, paint)
            fill(canvas, Color.BLACK, 56)
            canvas.drawCircle(mx + mr * 0.42f, my - mr * 0.2f, mr * 0.85f, paint)
            speckles(canvas, 12, mx - mr, my - mr, mx + mr, my + mr, shade(planet, 0.8f), 120)
        }
        // Rocket with flame trail.
        if (chance(0.85)) {
            val rx = f(180f, 1020f)
            val ry = f(520f, 720f)
            val angle = f(-0.7f, -0.25f)
            canvas.save()
            canvas.translate(rx, ry)
            canvas.rotate(Math.toDegrees(angle.toDouble()).toFloat())
            fill(canvas, 0xFFFF9E5E.toInt(), 220)
            val flame = Path().apply {
                moveTo(-58f, -13f); lineTo(-118f, 0f); lineTo(-58f, 13f); close()
            }
            canvas.drawPath(flame, paint)
            fill(canvas, 0xFFFFD97D.toInt(), 240)
            val flame2 = Path().apply {
                moveTo(-58f, -8f); lineTo(-92f, 0f); lineTo(-58f, 8f); close()
            }
            canvas.drawPath(flame2, paint)
            fill(canvas, Color.WHITE)
            val body = Path().apply {
                moveTo(66f, 0f)
                quadTo(30f, -30f, -34f, -26f)
                lineTo(-58f, -14f); lineTo(-58f, 14f); lineTo(-34f, 26f)
                quadTo(30f, 30f, 66f, 0f)
                close()
            }
            canvas.drawPath(body, paint)
            fill(canvas, 0xFFE4572E.toInt())
            val fin = Path().apply {
                moveTo(-34f, -22f); lineTo(-64f, -46f); lineTo(-58f, -12f); close()
            }
            canvas.drawPath(fin, paint)
            val fin2 = Path().apply {
                moveTo(-34f, 22f); lineTo(-64f, 46f); lineTo(-58f, 12f); close()
            }
            canvas.drawPath(fin2, paint)
            fill(canvas, 0xFF4D96FF.toInt())
            canvas.drawCircle(22f, 0f, 14f, paint)
            fill(canvas, Color.WHITE, 200)
            canvas.drawCircle(17f, -5f, 5f, paint)
            canvas.restore()
            speckles(canvas, 60, rx - 260f, ry - 40f, rx - 60f, ry + 90f, 0xFFFFD97D.toInt(), 170)
        }
        // Alien ground with craters + crystals.
        hills(canvas, 800f, 40f, 0xFF2A3566.toInt())
        repeat(16) {
            fill(canvas, 0xFF1E274D.toInt(), 220)
            val cx = f(20f, w - 80f)
            val cy = f(810f, 885f)
            canvas.drawOval(RectF(cx, cy, cx + f(36f, 96f), cy + f(12f, 24f)), paint)
        }
        repeat(i(6, 12)) {
            val cx = f(40f, w - 40f)
            val cy = f(830f, 895f)
            val ch = f(34f, 84f)
            fill(canvas, pick(listOf(0xFF8CE8FF.toInt(), 0xFFFF9DE2.toInt(), 0xFFB388FF.toInt())), 235)
            val crystal = Path().apply {
                moveTo(cx - 13f, cy); lineTo(cx, cy - ch); lineTo(cx + 13f, cy); close()
            }
            canvas.drawPath(crystal, paint)
            fill(canvas, Color.WHITE, 150)
            val shine = Path().apply {
                moveTo(cx - 4f, cy); lineTo(cx, cy - ch); lineTo(cx + 5f, cy); close()
            }
            canvas.drawPath(shine, paint)
        }
    }

    private fun garden(canvas: Canvas) {
        sky(canvas, 0xFF5FB2E8.toInt(), 0xFFA8DCF5.toInt(), 0xFFFFF3D6.toInt())
        val sunX = f(220f, 980f)
        sun(canvas, sunX, f(105f, 215f), f(52f, 74f))
        if (chance(0.55)) rainbow(canvas, f(420f, 780f), 640f, f(430f, 560f))
        clouds(canvas, i(4, 7), 320f, 210)
        birds(canvas, i(4, 9))
        hills(canvas, 470f, 52f, shade(palette.mid, 1.12f))
        hills(canvas, 580f, 48f, palette.ground)
        // Flower beds: coloured drifts.
        val bedColors = listOf(palette.accent, palette.accent2, 0xFFFF8FAB.toInt(),
            0xFFB388FF.toInt(), 0xFFFF6B6B.toInt(), Color.WHITE)
        repeat(7) {
            val bx = f(-60f, w - 200f)
            val by = f(600f, 800f)
            fill(canvas, shade(palette.ground, 0.86f), 235)
            canvas.drawOval(RectF(bx, by, bx + f(260f, 430f), by + f(64f, 110f)), paint)
            flowers(canvas, by + 8f, by + 92f, 42, bedColors)
        }
        // Trees + cottage + fence.
        repeat(i(3, 6)) {
            roundTree(canvas, f(60f, w - 60f), f(600f, 720f), f(0.95f, 1.5f),
                shade(palette.ground, 0.92f), pick(bedColors))
        }
        if (chance(0.8)) {
            house(canvas, f(200f, 1000f), f(640f, 720f), f(0.95f, 1.25f),
                0xFFFFF8E7.toInt(), pick(listOf(0xFFB34747.toInt(), 0xFF7A4A8C.toInt(), 0xFF2E7D74.toInt())))
        }
        paint.style = Paint.Style.FILL
        var fx = 10f
        val fenceY = f(790f, 845f)
        while (fx < w - 10f) {
            fill(canvas, Color.WHITE, 245)
            val picket = Path().apply {
                moveTo(fx, fenceY); lineTo(fx + 9f, fenceY - 14f); lineTo(fx + 18f, fenceY)
                lineTo(fx + 18f, fenceY + 52f); lineTo(fx, fenceY + 52f); close()
            }
            canvas.drawPath(picket, paint)
            fx += 42f
        }
        fill(canvas, Color.WHITE, 245)
        canvas.drawRect(0f, fenceY + 12f, w, fenceY + 22f, paint)
        canvas.drawRect(0f, fenceY + 36f, w, fenceY + 46f, paint)
        flowers(canvas, 700f, 895f, 150, bedColors)
        grass(canvas, 640f, 895f, 240, palette.ground)
        // Butterflies.
        repeat(i(5, 10)) {
            val bx = f(60f, w - 60f)
            val by = f(300f, 700f)
            val color = pick(bedColors)
            fill(canvas, color, 240)
            canvas.drawOval(RectF(bx - 22f, by - 14f, bx - 2f, by + 8f), paint)
            canvas.drawOval(RectF(bx + 2f, by - 14f, bx + 22f, by + 8f), paint)
            canvas.drawOval(RectF(bx - 17f, by + 2f, bx - 2f, by + 18f), paint)
            canvas.drawOval(RectF(bx + 2f, by + 2f, bx + 17f, by + 18f), paint)
            fill(canvas, 0xFF37474F.toInt())
            canvas.drawOval(RectF(bx - 3f, by - 12f, bx + 3f, by + 18f), paint)
        }
    }

    private fun autumnHills(canvas: Canvas) {
        sky(canvas, 0xFF8C5A7A.toInt(), 0xFFE08A5A.toInt(), 0xFFFFD9A0.toInt())
        val sunX = f(220f, 980f)
        sun(canvas, sunX, f(120f, 250f), f(56f, 80f), 0xFFFFDF8E.toInt())
        clouds(canvas, i(3, 6), 320f, 180)
        birds(canvas, i(6, 12))
        mountainRange(canvas, 540f, f(220f, 330f), 0xFF9E6B7A.toInt(), snow = false, alpha = 220)
        val hillColors = listOf(0xFFC97B3D.toInt(), 0xFFB85C33.toInt(), 0xFF9E4A2E.toInt())
        hillColors.forEachIndexed { index, color ->
            hills(canvas, 520f + index * 110f, 52f, color)
            speckles(canvas, 200, 0f, 500f + index * 110f, w, 640f + index * 110f,
                pick(listOf(0xFFF2A541.toInt(), 0xFFE4572E.toInt(), 0xFFFFD166.toInt())), 150)
        }
        // Autumn trees in red/orange/gold.
        val leafColors = listOf(0xFFE4572E.toInt(), 0xFFF2A541.toInt(), 0xFFD94F30.toInt(),
            0xFFFFC93C.toInt(), 0xFFB34747.toInt())
        repeat(i(9, 14)) {
            roundTree(canvas, f(40f, w - 40f), f(620f, 885f), f(0.85f, 1.6f), pick(leafColors))
        }
        repeat(i(3, 6)) { pine(canvas, f(40f, w - 40f), f(660f, 880f), f(1f, 1.7f), 0xFF3E5C3A.toInt()) }
        if (chance(0.7)) {
            house(canvas, f(220f, 980f), f(700f, 790f), f(0.9f, 1.2f),
                0xFFFFF1DC.toInt(), 0xFF8C4A2F.toInt(), litWindows = true)
        }
        // Falling leaves everywhere.
        repeat(190) {
            val lx = f(0f, w)
            val ly = f(180f, h)
            fill(canvas, pick(leafColors), i(150, 240))
            canvas.save()
            canvas.translate(lx, ly)
            canvas.rotate(f(0f, 360f))
            canvas.drawOval(RectF(-9f, -5f, 9f, 5f), paint)
            canvas.restore()
        }
        grass(canvas, 700f, 895f, 150, 0xFFB89B4E.toInt())
    }

    private fun winterVillage(canvas: Canvas) {
        sky(canvas, 0xFF2A3A6B.toInt(), 0xFF6B7FB8.toInt(), 0xFFD9E4F5.toInt())
        stars(canvas, 140, 420f, 190)
        moon(canvas, f(200f, 1000f), f(100f, 210f), f(46f, 64f))
        // Aurora bands.
        repeat(3) { band ->
            paint.style = Paint.Style.STROKE
            paint.color = withAlpha(
                pick(listOf(0xFF6BFFB8.toInt(), 0xFF8CE8FF.toInt(), 0xFFB388FF.toInt())), 62,
            )
            paint.strokeWidth = f(34f, 60f)
            val path = Path().apply {
                moveTo(-40f, 150f + band * 62f)
                cubicTo(320f, 60f + band * 62f, 760f, 250f + band * 62f, w + 40f, 110f + band * 62f)
            }
            canvas.drawPath(path, paint)
        }
        clouds(canvas, i(2, 5), 300f, 130)
        mountainRange(canvas, 560f, f(260f, 370f), 0xFF8FA3C8.toInt(), snow = true)
        hills(canvas, 590f, 44f, 0xFFEAF1FB.toInt())
        hills(canvas, 700f, 40f, 0xFFF7FAFF.toInt())
        // Village houses with lit windows + snow roofs.
        val houseCount = i(4, 6)
        for (n in 0 until houseCount) {
            val hx = 130f + n * (w - 260f) / maxOf(1, houseCount - 1) + f(-36f, 36f)
            val hy = f(720f, 820f)
            val s = f(0.95f, 1.4f)
            house(canvas, hx, hy, s,
                pick(listOf(0xFFFFE8D6.toInt(), 0xFFD6E8FF.toInt(), 0xFFFFD6E0.toInt(), 0xFFE3F2D6.toInt())),
                pick(listOf(0xFF8C4A5A.toInt(), 0xFF4A5A8C.toInt(), 0xFF6B4A8C.toInt())),
                litWindows = true)
            fill(canvas, Color.WHITE, 245)
            val snowRoof = Path().apply {
                moveTo(hx - 66f * s, hy - 74f * s)
                lineTo(hx, hy - 126f * s)
                lineTo(hx + 66f * s, hy - 74f * s)
                lineTo(hx + 40f * s, hy - 82f * s)
                lineTo(hx, hy - 112f * s)
                lineTo(hx - 40f * s, hy - 82f * s)
                close()
            }
            canvas.drawPath(snowRoof, paint)
            // Chimney smoke curls.
            repeat(4) { puff ->
                fill(canvas, Color.WHITE, 110 - puff * 20)
                canvas.drawCircle(
                    hx + 33f * s + puff * f(7f, 15f), hy - 122f * s - puff * 24f,
                    (9f + puff * 5f) * s, paint,
                )
            }
        }
        // Snowy pines.
        repeat(i(8, 13)) {
            val tx = f(30f, w - 30f)
            val ty = f(660f, 890f)
            val s = f(0.95f, 1.8f)
            pine(canvas, tx, ty, s, 0xFF2E5C4A.toInt())
            fill(canvas, Color.WHITE, 225)
            repeat(5) {
                canvas.drawOval(
                    RectF(tx + f(-30f, 8f) * s, ty - f(40f, 130f) * s,
                        tx + f(12f, 38f) * s, ty - f(28f, 118f) * s),
                    paint,
                )
            }
        }
        // Snowman.
        if (chance(0.85)) {
            val sx = f(140f, 1060f)
            val sy = f(830f, 885f)
            fill(canvas, Color.WHITE)
            canvas.drawCircle(sx, sy - 34f, 40f, paint)
            canvas.drawCircle(sx, sy - 96f, 29f, paint)
            canvas.drawCircle(sx, sy - 140f, 21f, paint)
            fill(canvas, 0xFF263238.toInt())
            canvas.drawCircle(sx - 7f, sy - 146f, 3.4f, paint)
            canvas.drawCircle(sx + 7f, sy - 146f, 3.4f, paint)
            canvas.drawCircle(sx, sy - 102f, 4f, paint)
            canvas.drawCircle(sx, sy - 84f, 4f, paint)
            fill(canvas, 0xFFFF8C42.toInt())
            val nose = Path().apply {
                moveTo(sx, sy - 140f); lineTo(sx + 30f, sy - 135f); lineTo(sx, sy - 131f); close()
            }
            canvas.drawPath(nose, paint)
            fill(canvas, palette.accent)
            canvas.drawRect(sx - 20f, sy - 124f, sx + 20f, sy - 112f, paint)
            canvas.drawRect(sx + 8f, sy - 112f, sx + 20f, sy - 78f, paint)
        }
        // Falling snow.
        repeat(340) {
            fill(canvas, Color.WHITE, i(120, 255))
            canvas.drawCircle(f(0f, w), f(0f, h), f(1.8f, 5.2f), paint)
        }
        speckles(canvas, 160, 0f, 640f, w, h, 0xFFBFD4F2.toInt(), 150)
    }

    private fun tropicalIsland(canvas: Canvas) {
        sky(canvas, 0xFF2E9BD6.toInt(), 0xFF7FD4F2.toInt(), 0xFFFFF3D6.toInt())
        val sunX = f(220f, 980f)
        sun(canvas, sunX, f(105f, 215f), f(56f, 80f))
        clouds(canvas, i(4, 7), 320f, 215)
        birds(canvas, i(6, 12))
        water(canvas, 500f, 0xFF1FA8C9.toInt(), sunX)
        // Island sand + green mound.
        val islandX = f(420f, 780f)
        fill(canvas, 0xFFF7DC9A.toInt())
        canvas.drawOval(RectF(islandX - 400f, 640f, islandX + 400f, 830f), paint)
        fill(canvas, 0xFF4CAF6B.toInt())
        canvas.drawOval(RectF(islandX - 290f, 590f, islandX + 290f, 760f), paint)
        speckles(canvas, 220, islandX - 380f, 650f, islandX + 380f, 820f, 0xFFE8C87A.toInt(), 170)
        grass(canvas, 620f, 780f, 170, 0xFF3E9B5C.toInt())
        repeat(i(5, 8)) { palm(canvas, islandX + f(-270f, 270f), f(690f, 800f), f(0.95f, 1.5f)) }
        repeat(i(3, 6)) {
            roundTree(canvas, islandX + f(-240f, 240f), f(700f, 800f), f(0.8f, 1.2f),
                0xFF2E8B57.toInt(), 0xFFFF8FAB.toInt())
        }
        if (chance(0.75)) { // beach hut
            house(canvas, islandX + f(-150f, 150f), 760f, 0.92f, 0xFFFFF3DC.toInt(), 0xFFB89B4E.toInt())
        }
        // Umbrella + beach dots in foreground water/sand.
        val ux = f(140f, 1060f)
        paint.style = Paint.Style.STROKE
        paint.color = 0xFF8D6E63.toInt()
        paint.strokeWidth = 6f
        canvas.drawLine(ux, 880f, ux + 14f, 790f, paint)
        for (seg in 0..5) {
            fill(canvas, if (seg % 2 == 0) palette.accent else Color.WHITE, 250)
            canvas.drawArc(
                RectF(ux + 14f - 92f, 716f, ux + 14f + 92f, 846f),
                180f + seg * 30f, 30f, true, paint,
            )
        }
        flowers(canvas, 700f, 885f, 70, listOf(0xFFFF8FAB.toInt(), 0xFFFFD166.toInt(), Color.WHITE))
        speckles(canvas, 200, 0f, 510f, w, h, Color.WHITE, 120)
    }

    private fun canyonRiver(canvas: Canvas) {
        sky(canvas, 0xFF7A4A8C.toInt(), 0xFFE08A5A.toInt(), 0xFFFFD9A0.toInt())
        val sunX = f(240f, 960f)
        sun(canvas, sunX, f(110f, 230f), f(54f, 78f), 0xFFFFDF8E.toInt())
        clouds(canvas, i(3, 6), 300f, 180)
        birds(canvas, i(5, 10))
        // Mesa layers with strata lines.
        val mesaColors = listOf(0xFFC97B5A.toInt(), 0xFFB85C40.toInt(), 0xFF9E4A30.toInt(), 0xFF843C28.toInt())
        mesaColors.forEachIndexed { index, color ->
            val topY = 360f + index * 92f
            var x = -40f
            val path = Path().apply { moveTo(-40f, h + 40f); lineTo(-40f, topY + f(0f, 60f)) }
            while (x < w + 40f) {
                val plateau = f(190f, 380f)
                val py = topY + f(-26f, 40f)
                path.lineTo(x + plateau * 0.25f, py)
                path.lineTo(x + plateau * 0.8f, py)
                path.lineTo(x + plateau, py + f(36f, 80f))
                x += plateau
            }
            path.lineTo(w + 40f, h + 40f)
            path.close()
            fill(canvas, color)
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.STROKE
            repeat(12) {
                paint.color = withAlpha(shade(color, f(0.72f, 1.28f)), 170)
                paint.strokeWidth = f(3f, 7f)
                val ly = topY + f(18f, 96f)
                canvas.drawLine(f(0f, 420f), ly, f(700f, w), ly + f(-12f, 12f), paint)
            }
            speckles(canvas, 130, 0f, topY, w, topY + 110f, shade(color, 1.22f), 120)
        }
        // River winding to the horizon.
        val riverX = f(430f, 770f)
        fill(canvas, 0xFF2AA8C9.toInt(), 245)
        val river = Path().apply {
            moveTo(riverX - 22f, 470f)
            cubicTo(riverX - 150f, 620f, riverX + 130f, 720f, riverX - 170f, h)
            lineTo(riverX + 190f, h)
            cubicTo(riverX + 190f, 720f, riverX + 60f, 610f, riverX + 26f, 470f)
            close()
        }
        canvas.drawPath(river, paint)
        speckles(canvas, 190, riverX - 180f, 500f, riverX + 200f, h, Color.WHITE, 165)
        repeat(i(4, 8)) { cactus(canvas, f(50f, w - 50f), f(640f, 885f), f(0.75f, 1.45f)) }
        repeat(30) {
            fill(canvas, shade(0xFF8C5A44.toInt(), f(0.8f, 1.2f)))
            val rx = f(16f, w - 60f)
            val ry = f(680f, 885f)
            canvas.drawOval(RectF(rx, ry, rx + f(24f, 70f), ry + f(13f, 30f)), paint)
        }
        grass(canvas, 700f, 895f, 130, 0xFFB89B4E.toInt())
    }

    private fun meadowWindmill(canvas: Canvas) {
        sky(canvas, 0xFF4FA8E0.toInt(), 0xFF9AD6F5.toInt(), 0xFFFFF6D9.toInt())
        val sunX = f(220f, 980f)
        sun(canvas, sunX, f(105f, 215f), f(52f, 74f))
        if (chance(0.4)) rainbow(canvas, f(420f, 780f), 660f, f(440f, 570f))
        clouds(canvas, i(4, 8), 330f, 215)
        birds(canvas, i(5, 10))
        if (chance(0.6)) balloons(canvas, i(2, 4))
        hills(canvas, 500f, 56f, shade(palette.mid, 1.15f))
        // Tulip field stripes in perspective bands.
        val stripeColors = listOf(0xFFFF6B81.toInt(), 0xFFFFD166.toInt(), 0xFFFF8FAB.toInt(),
            0xFFB388FF.toInt(), 0xFFFF9E5E.toInt(), Color.WHITE)
        var bandY = 580f
        var bandIndex = 0
        while (bandY < h) {
            val bandH = 34f + (bandY - 580f) * 0.16f
            fill(canvas, if (bandIndex % 2 == 0) palette.ground else shade(palette.ground, 0.88f))
            canvas.drawRect(0f, bandY, w, bandY + bandH, paint)
            flowers(canvas, bandY + 6f, bandY + bandH + 14f, 64, listOf(stripeColors[bandIndex % stripeColors.size]))
            bandY += bandH
            bandIndex++
        }
        // Windmill.
        val mx = f(240f, 960f)
        val my = 660f
        fill(canvas, 0xFFF3E5D8.toInt())
        val tower = Path().apply {
            moveTo(mx - 62f, my); lineTo(mx - 34f, my - 250f)
            lineTo(mx + 34f, my - 250f); lineTo(mx + 62f, my); close()
        }
        canvas.drawPath(tower, paint)
        fill(canvas, shade(0xFFF3E5D8.toInt(), 0.88f))
        val towerShade = Path().apply {
            moveTo(mx + 6f, my); lineTo(mx + 12f, my - 250f)
            lineTo(mx + 34f, my - 250f); lineTo(mx + 62f, my); close()
        }
        canvas.drawPath(towerShade, paint)
        fill(canvas, 0xFF8C4A2F.toInt())
        val roof = Path().apply {
            moveTo(mx - 46f, my - 248f); lineTo(mx, my - 312f); lineTo(mx + 46f, my - 248f); close()
        }
        canvas.drawPath(roof, paint)
        fill(canvas, 0xFF6D4C41.toInt())
        canvas.drawRect(mx - 15f, my - 58f, mx + 15f, my, paint)
        fill(canvas, 0xFFBFE8FF.toInt())
        canvas.drawRect(mx - 13f, my - 150f, mx + 13f, my - 116f, paint)
        canvas.drawRect(mx - 11f, my - 222f, mx + 11f, my - 196f, paint)
        // Four lattice sails at a seeded angle.
        val hubY = my - 272f
        val baseAngle = f(0f, (PI / 2).toFloat())
        for (blade in 0..3) {
            val angle = baseAngle + blade * (PI / 2).toFloat()
            canvas.save()
            canvas.translate(mx, hubY)
            canvas.rotate(Math.toDegrees(angle.toDouble()).toFloat())
            fill(canvas, Color.WHITE, 242)
            canvas.drawRect(14f, -196f, 62f, -26f, paint)
            paint.style = Paint.Style.STROKE
            paint.color = withAlpha(0xFF8D6E63.toInt(), 230)
            paint.strokeWidth = 5f
            canvas.drawRect(14f, -196f, 62f, -26f, paint)
            paint.strokeWidth = 3f
            var latticeY = -196f
            while (latticeY < -26f) {
                canvas.drawLine(14f, latticeY, 62f, latticeY, paint)
                latticeY += 28f
            }
            canvas.drawLine(38f, -196f, 38f, -26f, paint)
            canvas.restore()
        }
        fill(canvas, 0xFF6D4C41.toInt())
        canvas.drawCircle(mx, hubY, 17f, paint)
        repeat(i(3, 6)) {
            roundTree(canvas, f(50f, w - 50f), f(640f, 800f), f(0.85f, 1.35f),
                shade(palette.ground, 0.92f), palette.accent)
        }
        grass(canvas, 640f, 895f, 180, palette.ground)
    }
}
