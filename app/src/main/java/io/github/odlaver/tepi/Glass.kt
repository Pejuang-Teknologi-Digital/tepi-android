package io.github.odlaver.tepi

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// What the island is made of
class Glass(private val ui: Ui, private val prefs: Prefs) {
    private val body = Paint(Paint.ANTI_ALIAS_FLAG)
    private val veil = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cover = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bounce = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sweep = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pool = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val lip = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val m = Matrix()
    private var liquid = false
    private var frost = false
    private var solid = 255
    private var dense = 255
    private var backdrop: Bitmap? = null
    private var poolOf = 0

    // Second edge inside the first
    val thick get() = liquid || frost

    // Open panels are denser than pills
    fun style(dark: Boolean, base: Int, material: String, panel: Float) {
        liquid = material == "liquid"
        frost = material == "frost"
        solid = prefs.opacity * 255 / 100
        dense = max(solid, (panel * 255).toInt())
        body.color = base
        body.shader = if (thick) LinearGradient(0f, 0f, 0f, 1f, shade(base, if (dark) 0.04f else 0.02f), shade(base, if (dark) 0f else -0.02f), Shader.TileMode.CLAMP) else null
        veil.shader = LinearGradient(0f, 0f, 0f, 1f, intArrayOf(base, clear(base, VEIL)), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
        // Top light, faint bounce at the bottom
        val hi = Color.argb(if (dark) SHEEN else 150, 255, 255, 255)
        val low = Color.argb(if (dark) 16 else 60, 255, 255, 255)
        sheen.shader = if (liquid) LinearGradient(0f, 0f, 0f, 1f, hi, clear(hi, 0f), Shader.TileMode.CLAMP) else null
        bounce.shader = if (liquid) LinearGradient(0f, 0f, 0f, 1f, clear(low, 0f), low, Shader.TileMode.CLAMP) else null
        sweep.shader = LinearGradient(0f, 0f, 1f, 0.35f, intArrayOf(Color.TRANSPARENT, Color.argb(if (dark) 44 else 120, 255, 255, 255), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP)
        rim.strokeWidth = ui.dp(1f)
        // Edge light: bright corner, quiet sides
        rim.shader = if (liquid) LinearGradient(0f, 0f, 1f, 1f, intArrayOf(
            if (dark) Color.argb(170, 255, 255, 255) else Color.argb(240, 255, 255, 255),
            if (dark) Color.argb(16, 255, 255, 255) else Color.argb(28, 0, 0, 0),
            if (dark) Color.argb(16, 255, 255, 255) else Color.argb(28, 0, 0, 0),
            if (dark) Color.argb(80, 255, 255, 255) else Color.argb(170, 255, 255, 255),
        ), floatArrayOf(0f, 0.32f, 0.7f, 1f), Shader.TileMode.CLAMP) else null
        glow.strokeWidth = ui.dp(4f)
        glow.shader = rim.shader
        rim.color = if (dark) Color.argb(if (frost) 40 else 46, 255, 255, 255) else Color.argb(36, 0, 0, 0)
        lip.strokeWidth = ui.dp(0.5f)
        lip.color = if (dark) Color.argb(26, 255, 255, 255) else Color.argb(64, 255, 255, 255)
        poolOf = 0
    }

    // Small blurred cover behind the music panel
    fun backdrop(b: Bitmap?) {
        if (b === backdrop) return
        backdrop = b
        cover.shader = b?.let { BitmapShader(it, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
    }

    // open runs from compact to full panel
    fun draw(c: Canvas, shape: Path, inner: Path, now: RectF, top: Float, a: Float, open: Float, music: Float, edged: Boolean) {
        val w = max(1f, now.width())
        val h = max(1f, now.height())
        body.shader?.let { m.setScale(1f, h); m.postTranslate(0f, now.top); it.setLocalMatrix(m) }
        body.alpha = ((solid + (dense - solid) * open) * a).toInt()
        c.drawPath(shape, body)
        val art = backdrop
        if (art != null && music > 0.01f) {
            val s = max(w, h) / art.width
            m.setScale(s, s)
            m.postTranslate(now.centerX() - art.width * s / 2, now.centerY() - art.height * s / 2)
            cover.shader.setLocalMatrix(m)
            cover.alpha = (255 * a * music).toInt()
            c.drawPath(shape, cover)
            // Full colour at the camera, thinner below
            m.setScale(1f, max(1f, now.bottom - top)); m.postTranslate(0f, top)
            veil.shader.setLocalMatrix(m)
            veil.alpha = (255 * a * music).toInt()
            c.drawPath(shape, veil)
        }
        if (thick && music > 0.01f) {
            if (poolOf != ui.accent) {
                poolOf = ui.accent
                pool.shader = LinearGradient(0f, 0f, 0f, 1f, intArrayOf(clear(ui.accent, 0f), clear(ui.accent, 0f), clear(ui.accent, POOL)), floatArrayOf(0f, 0.66f, 1f), Shader.TileMode.CLAMP)
            }
            m.setScale(1f, h); m.postTranslate(0f, now.top)
            pool.shader.setLocalMatrix(m)
            pool.alpha = (255 * a * music).toInt()
            c.drawPath(shape, pool)
        }
        if (liquid) {
            val lit = min(h * 0.42f, ui.dp(72f))
            light(c, shape, now, sheen, now.top, lit, a * (1f - (1f - LIT) * open))
            val low = min(h * 0.22f, ui.dp(40f))
            light(c, shape, now, bounce, now.bottom - low, low, a)
        }
        // One pass of light while opening
        if (liquid && open > 0.02f && open < 0.98f) {
            val band = w * 0.45f
            m.setScale(band, band)
            m.postTranslate(now.left - band + (w + band) * open, now.top)
            sweep.shader.setLocalMatrix(m)
            sweep.alpha = (255 * a * sin(PI * open).toFloat()).toInt()
            c.drawPath(shape, sweep)
        }
        if (!thick && !edged) return
        rim.shader?.let { m.setScale(w, h); m.postTranslate(now.left, now.top); it.setLocalMatrix(m) }
        // Inner half of a wide stroke
        if (liquid) {
            c.save()
            c.clipPath(shape)
            glow.alpha = (90 * a).toInt()
            c.drawPath(shape, glow)
            c.restore()
        }
        val line = rim.alpha
        rim.alpha = (line * a).toInt()
        c.drawPath(shape, rim)
        rim.alpha = line
        if (thick) {
            val edge = lip.alpha
            lip.alpha = (edge * a).toInt()
            c.drawPath(inner, lip)
            lip.alpha = edge
        }
    }

    // Fills only the lit strip
    private fun light(c: Canvas, shape: Path, now: RectF, p: Paint, y: Float, tall: Float, a: Float) {
        m.setScale(1f, max(1f, tall)); m.postTranslate(0f, y)
        p.shader.setLocalMatrix(m)
        p.alpha = (255 * a).toInt()
        c.save()
        c.clipRect(floor(now.left) - 1f, floor(y), ceil(now.right) + 1f, ceil(y + tall))
        c.drawPath(shape, p)
        c.restore()
    }

    // Floating card only; one bitmap per radius
    private var shadow: Bitmap? = null
    private var shadowOf = 0f
    private val shadowPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val src = Rect()
    private val dst = RectF()

    fun shadow(c: Canvas, card: RectF, radius: Float, a: Float) {
        val blur = ui.dp(14f)
        val r = min(radius, min(card.width(), card.height()) / 2)
        if (shadow == null || shadowOf != radius) { shadow = cast(radius, blur); shadowOf = radius }
        val bmp = shadow ?: return
        if (r < radius) return
        val cut = (blur * 2 + radius).toInt()
        val drop = ui.dp(4f)
        shadowPaint.alpha = (255 * a).toInt()
        val x0 = card.left - blur * 2; val x1 = card.right + blur * 2
        val y0 = card.top - blur * 2 + drop; val y1 = card.bottom + blur * 2 + drop
        for (iy in 0..2) for (ix in 0..2) {
            if (ix == 1 && iy == 1) continue
            src.set(slice(ix, cut, bmp.width), slice(iy, cut, bmp.height), slice(ix + 1, cut, bmp.width), slice(iy + 1, cut, bmp.height))
            dst.set(edge(ix, x0, x1, cut), edge(iy, y0, y1, cut), edge(ix + 1, x0, x1, cut), edge(iy + 1, y0, y1, cut))
            c.drawBitmap(bmp, src, dst, shadowPaint)
        }
    }

    private fun slice(i: Int, cut: Int, side: Int) = when (i) { 0 -> 0; 1 -> cut; 2 -> side - cut; else -> side }
    private fun edge(i: Int, a: Float, b: Float, cut: Int) = when (i) { 0 -> a; 1 -> a + cut; 2 -> b - cut; else -> b }

    private fun cast(radius: Float, blur: Float): Bitmap {
        val pad = blur * 2
        val side = (pad * 2 + radius * 2).toInt() + 4
        val out = Bitmap.createBitmap(side, side, Bitmap.Config.ALPHA_8)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(90, 0, 0, 0); maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL) }
        Canvas(out).drawRoundRect(pad, pad, side - pad, side - pad, radius, radius, p)
        return out
    }

    companion object {
        // Top light, dimmer on open panels
        private const val SHEEN = 52
        private const val LIT = 0.45f
        private const val VEIL = 0.72f
        private const val POOL = 0.14f
        private const val TINY = 24

        // Where small text has the least contrast
        fun worst(dark: Boolean, base: Int, material: String, panel: Float): Int {
            val thick = material == "liquid" || material == "frost"
            val edge = if (thick) shade(base, if (dark) 0.04f else -0.02f) else base
            val seen = Tint.mix(if (dark) Color.WHITE else Color.BLACK, edge, panel)
            return if (dark && material == "liquid") Tint.mix(seen, Color.WHITE, SHEEN * LIT / 255f) else seen
        }

        private fun clear(c: Int, a: Float) = Color.argb((255 * a).toInt(), Color.red(c), Color.green(c), Color.blue(c))

        private fun shade(c: Int, by: Float): Int {
            fun one(v: Int) = (v + 255 * by).toInt().coerceIn(0, 255)
            return Color.rgb(one(Color.red(c)), one(Color.green(c)), one(Color.blue(c)))
        }

        // Tiny, blurred, within readable brightness
        fun soften(art: Bitmap, dark: Boolean): Bitmap? {
            val small = try { Bitmap.createScaledBitmap(art, TINY, TINY, true) } catch (_: Exception) { return null }
            val px = IntArray(TINY * TINY)
            small.getPixels(px, 0, TINY, 0, 0, TINY, TINY)
            val tmp = IntArray(px.size)
            repeat(3) { smear(px, tmp, 1, TINY); smear(tmp, px, TINY, 1) }
            val hsv = FloatArray(3)
            for (i in px.indices) {
                Color.colorToHSV(px[i], hsv)
                if (dark) hsv[2] = min(0.5f, hsv[2] * 0.7f) else { hsv[1] *= 0.5f; hsv[2] = max(0.85f, hsv[2]) }
                px[i] = Color.HSVToColor(hsv)
            }
            return Bitmap.createBitmap(px, TINY, TINY, Bitmap.Config.ARGB_8888)
        }

        // Box blur along one axis, radius 2
        private fun smear(from: IntArray, to: IntArray, step: Int, across: Int) {
            for (row in 0 until TINY) for (i in 0 until TINY) {
                var rr = 0; var gg = 0; var bb = 0
                for (d in -2..2) {
                    val c = from[row * across + (i + d).coerceIn(0, TINY - 1) * step]
                    rr += Color.red(c); gg += Color.green(c); bb += Color.blue(c)
                }
                to[row * across + i * step] = Color.rgb(rr / 5, gg / 5, bb / 5)
            }
        }
    }
}
