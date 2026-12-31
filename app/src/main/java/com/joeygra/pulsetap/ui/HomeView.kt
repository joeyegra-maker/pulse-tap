package com.joeygra.pulsetap.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

/** Home screen: coral background, big title, spinning pulse disc, one big PLAY button. */
class HomeView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    interface Listener {
        fun onPlayTapped()
    }

    var listener: Listener? = null

    var bestScore: Int = 0
        set(value) {
            field = value
            invalidate()
        }

    var animT: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    private var pressed = false
    private val ink = Ink(context)
    private val playRect = RectF()
    private val wave = Path()

    override fun onDraw(canvas: Canvas) {
        val c = canvas
        val w = width.toFloat()
        val h = height.toFloat()
        fun dp(v: Float): Float = ink.dp(v)
        if (w <= 0f || h <= 0f) return

        ink.bg(c, Palette.CORAL)

        // Big sun top right and soft shapes behind the content.
        ink.circle(c, w * 0.90f, h * 0.085f, w * 0.33f, Palette.TANGERINE)
        ink.circle(c, w * 0.90f, h * 0.085f, w * 0.215f, Palette.YELLOW)
        ink.circle(c, w * 0.04f, h * 0.67f, w * 0.20f, darken(Palette.CORAL, 0.84f))
        ink.circle(c, w * 0.96f, h * 0.60f, w * 0.065f, Palette.PINK)

        // Confetti.
        ink.circle(c, w * 0.10f, h * 0.41f, dp(7f), Palette.CREAM)
        ink.circle(c, w * 0.155f, h * 0.452f, dp(4f), Palette.INK)
        ink.circle(c, w * 0.90f, h * 0.42f, dp(6f), Palette.INK)
        ink.circle(c, w * 0.835f, h * 0.462f, dp(9f), Palette.MINT)

        // Best score pill.
        val bestLabel = "BEST " + "%,d".format(bestScore)
        val pillSize = dp(17f)
        val pillW = ink.width(bestLabel, pillSize, ink.fonts.body) + dp(42f)
        val pillH = dp(42f)
        val pillL = dp(18f)
        val pillT = dp(16f)
        ink.chunky(c, pillL, pillT, pillL + pillW, pillT + pillH, pillH / 2f, Palette.GRAPE, dp(5f), Palette.INK)
        ink.textMid(c, bestLabel, pillL + pillW / 2f, pillT + pillH / 2f, pillSize, Palette.CREAM, ink.fonts.body, shadowColor = null, shadowDy = 0f)

        // Title.
        ink.textMid(
            c, "PULSE", w * 0.5f, h * 0.162f, w * 0.225f, Palette.CREAM,
            shadowColor = Palette.INK, shadowDx = dp(2f), shadowDy = dp(7f), maxWidth = w * 0.9f
        )

        // Tilted TAP slab.
        c.save()
        c.rotate(-5f, w * 0.5f, h * 0.272f)
        val slabL = w * 0.25f
        val slabR = w * 0.75f
        val slabT = h * 0.224f
        val slabB = h * 0.318f
        ink.chunky(c, slabL, slabT, slabR, slabB, dp(26f), Palette.GRAPE, dp(8f), Palette.INK)
        ink.textMid(c, "TAP", w * 0.5f, (slabT + slabB) / 2f, w * 0.142f, Palette.YELLOW, shadowColor = null, shadowDy = 0f)
        c.restore()

        // The pulse disc.
        val cx = w * 0.5f
        val cy = h * 0.525f
        val discR = w * 0.215f * (1f + 0.025f * sin(animT * 3.2f))
        ink.circle(c, cx, cy + dp(9f), discR, Palette.INK)
        ink.circle(c, cx, cy, discR, Palette.CREAM)
        ink.ring(c, cx + dp(1f), cy, discR * 0.80f, Palette.CORAL, dp(6f))
        ink.circle(c, cx, cy, discR * 0.50f, Palette.GRAPE)

        wave.reset()
        val ww = discR * 0.60f
        wave.moveTo(cx - ww, cy)
        wave.lineTo(cx - ww * 0.45f, cy)
        wave.lineTo(cx - ww * 0.22f, cy - discR * 0.34f)
        wave.lineTo(cx + ww * 0.10f, cy + discR * 0.38f)
        wave.lineTo(cx + ww * 0.36f, cy - discR * 0.10f)
        wave.lineTo(cx + ww * 0.55f, cy)
        wave.lineTo(cx + ww, cy)
        ink.polyline(c, wave, Palette.YELLOW, dp(8f))

        // Little orbit dots around the disc.
        val orbit = animT * 1.6f
        ink.circle(c, cx + discR * 1.30f * cos(orbit), cy - discR * 0.48f + discR * 0.30f * sin(orbit * 1.3f), dp(9f), Palette.MINT)
        ink.circle(c, cx - discR * 1.32f * cos(orbit + 1f), cy + discR * 0.44f + discR * 0.25f * sin(orbit), dp(7f), Palette.SKY)

        // Big PLAY button.
        val btnW = w * 0.76f
        val btnH = h * 0.112f
        val btnL = w * 0.5f - btnW / 2f
        val btnT = h * 0.742f
        val lip = dp(11f)
        playRect.set(btnL, btnT, btnL + btnW, btnT + btnH + lip)
        val lift = if (pressed) lip * 0.8f else 0f
        ink.button(c, btnL, btnT, btnL + btnW, btnT + btnH, dp(34f), Palette.MINT, lip, lift)
        ink.textMid(c, "PLAY", w * 0.5f, btnT + btnH / 2f + lift, btnH * 0.66f, Palette.INK, shadowColor = null, shadowDy = 0f, maxWidth = btnW * 0.8f)

        // Hint.
        ink.textMid(
            c, "TAP TO THE BEAT OF YOUR OWN MUSIC", w * 0.5f, h - dp(26f), dp(13f), Palette.CREAM,
            ink.fonts.body, shadowColor = null, shadowDy = 0f, maxWidth = w * 0.86f
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = playRect.contains(event.x, event.y)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                val was = pressed
                pressed = false
                invalidate()
                if (was && playRect.contains(event.x, event.y)) {
                    performClick()
                    listener?.onPlayTapped()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                pressed = false
                invalidate()
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
