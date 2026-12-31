package com.joeygra.pulsetap.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface

/** Bold flat colours, one main colour per screen. */
object Palette {
    const val CORAL = 0xFFFF5A5F.toInt()
    const val TANGERINE = 0xFFFF8A2B.toInt()
    const val YELLOW = 0xFFFFD23F.toInt()
    const val MINT = 0xFF3DDC97.toInt()
    const val SKY = 0xFF39B8FF.toInt()
    const val PINK = 0xFFFF4D9A.toInt()
    const val LIME = 0xFFB8F14A.toInt()
    const val GRAPE = 0xFF2B1B5A.toInt()
    const val PLUM = 0xFF1B1238.toInt()
    const val INK = 0xFF150E2E.toInt()
    const val CREAM = 0xFFFFF6E3.toInt()

    val NOTE_COLORS = intArrayOf(CORAL, YELLOW, MINT, SKY, PINK, LIME, TANGERINE)
    val CARD_COLORS = intArrayOf(MINT, YELLOW, SKY, PINK, LIME, TANGERINE)
}

fun darken(color: Int, f: Float): Int = Color.rgb(
    (Color.red(color) * f).toInt().coerceIn(0, 255),
    (Color.green(color) * f).toInt().coerceIn(0, 255),
    (Color.blue(color) * f).toInt().coerceIn(0, 255)
)

fun lighten(color: Int, f: Float): Int = Color.rgb(
    (Color.red(color) + (255 - Color.red(color)) * f).toInt().coerceIn(0, 255),
    (Color.green(color) + (255 - Color.green(color)) * f).toInt().coerceIn(0, 255),
    (Color.blue(color) + (255 - Color.blue(color)) * f).toInt().coerceIn(0, 255)
)

fun alpha(color: Int, a: Int): Int = (color and 0x00FFFFFF) or (a.coerceIn(0, 255) shl 24)

/** Bundled playful fonts, with a system fallback if an asset is missing. */
class Fonts private constructor(context: Context) {
    val display: Typeface
    val body: Typeface

    init {
        display = load(context, "fonts/LuckiestGuy.ttf", Typeface.create("sans-serif-black", Typeface.BOLD))
        val raw = load(context, "fonts/Fredoka.ttf", Typeface.create("sans-serif", Typeface.NORMAL))
        body = try {
            Typeface.create(raw, Typeface.BOLD)
        } catch (_: Throwable) {
            raw
        }
    }

    private fun load(context: Context, path: String, fallback: Typeface): Typeface =
        try {
            Typeface.createFromAsset(context.assets, path)
        } catch (_: Throwable) {
            fallback
        }

    companion object {
        @Volatile
        private var instance: Fonts? = null

        fun get(context: Context): Fonts =
            instance ?: synchronized(this) {
                instance ?: Fonts(context.applicationContext ?: context).also { instance = it }
            }
    }
}

/** Drawing helper: chunky slabs, lip shadows, big type. */
class Ink(context: Context) {
    val fonts = Fonts.get(context)
    val d = context.resources.displayMetrics.density.coerceAtLeast(1f)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val tp = Paint(Paint.ANTI_ALIAS_FLAG)

    fun dp(v: Float): Float = v * d

    fun bg(c: Canvas, color: Int) {
        c.drawColor(color)
    }

    fun round(c: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, color: Int) {
        fill.color = color
        c.drawRoundRect(l, t, r, b, rad, rad, fill)
    }

    fun circle(c: Canvas, cx: Float, cy: Float, rad: Float, color: Int) {
        fill.color = color
        c.drawCircle(cx, cy, rad, fill)
    }

    fun ring(c: Canvas, cx: Float, cy: Float, rad: Float, color: Int, w: Float) {
        stroke.color = color
        stroke.strokeWidth = w
        c.drawCircle(cx, cy, rad, stroke)
    }

    fun line(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) {
        stroke.color = color
        stroke.strokeWidth = width
        c.drawLine(x1, y1, x2, y2, stroke)
    }

    fun polyline(c: Canvas, path: Path, color: Int, width: Float) {
        stroke.color = color
        stroke.strokeWidth = width
        c.drawPath(path, stroke)
    }

    fun fillPath(c: Canvas, path: Path, color: Int) {
        fill.color = color
        c.drawPath(path, fill)
    }

    /** Rounded slab with a darker lip under it, like a chunky game button. */
    fun chunky(
        c: Canvas,
        l: Float,
        t: Float,
        r: Float,
        b: Float,
        rad: Float,
        face: Int,
        lip: Float,
        lipColor: Int = darken(face, 0.58f),
        gloss: Boolean = true
    ) {
        round(c, l, t + lip, r, b + lip, rad, lipColor)
        round(c, l, t, r, b, rad, face)
        if (gloss) {
            val gh = ((b - t) * 0.13f).coerceAtMost(dp(7f))
            round(c, l + rad * 0.6f, t + rad * 0.28f, r - rad * 0.6f, t + rad * 0.28f + gh, gh / 2f, lighten(face, 0.38f))
        }
    }

    /** Chunky button whose face sinks into its lip by [lift] when pressed. */
    fun button(c: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, face: Int, lip: Float, lift: Float) {
        round(c, l, t + lip, r, b + lip, rad, darken(face, 0.55f))
        round(c, l, t + lift, r, b + lift, rad, face)
        val gh = ((b - t) * 0.13f).coerceAtMost(dp(7f))
        round(c, l + rad * 0.6f, t + lift + rad * 0.28f, r - rad * 0.6f, t + lift + rad * 0.28f + gh, gh / 2f, lighten(face, 0.38f))
    }

    fun width(s: String, size: Float, font: Typeface): Float {
        tp.typeface = font
        tp.textSize = size
        return tp.measureText(s)
    }

    fun textSizeFor(s: String, maxWidth: Float, size: Float, font: Typeface): Float {
        val w = width(s, size, font)
        return if (w <= maxWidth || w <= 0f) size else (size * maxWidth / w).coerceAtLeast(dp(8f))
    }

    fun ellipsize(s: String, maxWidth: Float, size: Float, font: Typeface): String {
        tp.typeface = font
        tp.textSize = size
        if (tp.measureText(s) <= maxWidth) return s
        var end = s.length
        while (end > 1 && tp.measureText(s.substring(0, end) + "…") > maxWidth) end--
        return s.substring(0, end).trimEnd() + "…"
    }

    /** Text centered at cx, vertically centered at cy. Returns the drawn width. */
    fun textMid(
        c: Canvas,
        s: String,
        cx: Float,
        cy: Float,
        size: Float,
        color: Int,
        font: Typeface = fonts.display,
        shadowColor: Int? = Palette.INK,
        shadowDx: Float = 0f,
        shadowDy: Float = dp(3f),
        maxWidth: Float = 0f
    ): Float {
        val sz = if (maxWidth > 0f) textSizeFor(s, maxWidth, size, font) else size
        tp.typeface = font
        tp.textSize = sz
        val fm = tp.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        val w = tp.measureText(s)
        val x = cx - w / 2f
        if (shadowColor != null) {
            tp.color = shadowColor
            c.drawText(s, x + shadowDx, baseline + shadowDy, tp)
        }
        tp.color = color
        c.drawText(s, x, baseline, tp)
        return w
    }

    /** Text left aligned at x, vertically centered at cy. Returns the drawn width. */
    fun textLeft(
        c: Canvas,
        s: String,
        x: Float,
        cy: Float,
        size: Float,
        color: Int,
        font: Typeface = fonts.body,
        shadowColor: Int? = null,
        shadowDx: Float = 0f,
        shadowDy: Float = 0f,
        maxWidth: Float = 0f
    ): Float {
        val sz = if (maxWidth > 0f) textSizeFor(s, maxWidth, size, font) else size
        tp.typeface = font
        tp.textSize = sz
        val fm = tp.fontMetrics
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        if (shadowColor != null) {
            tp.color = shadowColor
            c.drawText(s, x + shadowDx, baseline + shadowDy, tp)
        }
        tp.color = color
        c.drawText(s, x, baseline, tp)
        return tp.measureText(s)
    }

    /** Text right aligned at right, vertically centered at cy. Returns the drawn width. */
    fun textRight(
        c: Canvas,
        s: String,
        right: Float,
        cy: Float,
        size: Float,
        color: Int,
        font: Typeface = fonts.body,
        shadowColor: Int? = null,
        shadowDx: Float = 0f,
        shadowDy: Float = 0f
    ): Float {
        val w = width(s, size, font)
        textLeft(c, s, right - w, cy, size, color, font, shadowColor, shadowDx, shadowDy)
        return w
    }
}
