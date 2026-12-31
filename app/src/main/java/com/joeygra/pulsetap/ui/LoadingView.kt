package com.joeygra.pulsetap.ui

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin

/** Short loading screen shown while the beat is found in the chosen song. */
class LoadingView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    var title: String = ""

    var animT: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val ink = Ink(context)
    private val colors = intArrayOf(Palette.CORAL, Palette.YELLOW, Palette.MINT, Palette.SKY, Palette.PINK)

    override fun onDraw(canvas: Canvas) {
        val c = canvas
        val w = width.toFloat()
        val h = height.toFloat()
        fun dp(v: Float): Float = ink.dp(v)
        if (w <= 0f || h <= 0f) return

        ink.bg(c, Palette.PLUM)
        ink.circle(c, w * 0.86f, h * 0.14f, w * 0.28f, Palette.GRAPE)
        ink.circle(c, w * 0.10f, h * 0.86f, w * 0.22f, Palette.GRAPE)

        // Five bouncing chunky bars.
        val cx = w / 2f
        val baseY = h * 0.44f
        for (i in 0 until 5) {
            val phase = animT * 6f - i * 0.7f
            val hgt = dp(46f) + dp(46f) * (0.5f + 0.5f * sin(phase))
            val bw = dp(26f)
            val x = cx + (i - 2) * dp(40f)
            ink.chunky(c, x - bw / 2f, baseY - hgt, x + bw / 2f, baseY, bw * 0.45f, colors[i], dp(6f), darken(colors[i], 0.55f), gloss = false)
        }

        ink.textMid(
            c, "FINDING THE BEAT", w * 0.5f, h * 0.56f, w * 0.095f, Palette.CREAM,
            shadowColor = Palette.INK, shadowDy = dp(5f), maxWidth = w * 0.88f
        )
        val sub = ink.ellipsize(title, w * 0.8f, dp(16f), ink.fonts.body)
        ink.textMid(c, sub, w * 0.5f, h * 0.615f, dp(16f), Palette.YELLOW, ink.fonts.body, shadowColor = null, shadowDy = 0f)
    }
}
