package com.joeygra.pulsetap.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.joeygra.pulsetap.game.RunResult
import kotlin.math.sin

/** End screen: hero score, best score, a few stats, and two buttons. */
class ResultView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    interface Listener {
        fun onPlayAgainTapped()
        fun onHomeTapped()
    }

    var listener: Listener? = null

    var result: RunResult? = null
        set(value) {
            field = value
            invalidate()
        }

    var animT: Float = 0f
        set(value) {
            field = value
            invalidate()
        }

    private val ink = Ink(context)
    private val againRect = RectF()
    private val homeRect = RectF()
    private var pressed = 0 // 0 none, 1 play again, 2 home

    override fun onDraw(canvas: Canvas) {
        val c = canvas
        val w = width.toFloat()
        val h = height.toFloat()
        fun dp(v: Float): Float = ink.dp(v)
        if (w <= 0f || h <= 0f) return
        val r = result ?: return

        ink.bg(c, Palette.YELLOW)

        // Playful background shapes.
        ink.circle(c, w * 0.06f, h * 0.05f, w * 0.24f, Palette.TANGERINE)
        ink.circle(c, w * 0.96f, h * 0.30f, w * 0.14f, Palette.CREAM)
        ink.circle(c, w * 0.97f, h * 0.93f, w * 0.22f, Palette.CORAL)
        ink.circle(c, w * 0.05f, h * 0.60f, dp(8f), Palette.PINK)
        ink.circle(c, w * 0.92f, h * 0.52f, dp(7f), Palette.GRAPE)
        ink.circle(c, w * 0.10f, h * 0.47f, dp(5f), Palette.INK)

        // Top pill.
        val pillLabel = if (r.isNewBest) "NEW BEST!" else "SONG DONE"
        val pillSize = dp(20f)
        val pillW = ink.width(pillLabel, pillSize, ink.fonts.display) + dp(56f)
        val pillH = dp(46f)
        val pillT = h * 0.052f
        val pillColor = if (r.isNewBest) Palette.PINK else Palette.GRAPE
        ink.chunky(c, w / 2f - pillW / 2f, pillT, w / 2f + pillW / 2f, pillT + pillH, pillH / 2f, pillColor, dp(6f), Palette.INK)
        ink.textMid(c, pillLabel, w / 2f, pillT + pillH / 2f, pillSize, Palette.CREAM, shadowColor = null, shadowDy = 0f)

        // Song title.
        val title = ink.ellipsize(r.songTitle.uppercase(), w * 0.84f, dp(14f), ink.fonts.body)
        ink.textMid(c, title, w / 2f, h * 0.122f, dp(14f), alpha(Palette.INK, 190), ink.fonts.body, shadowColor = null, shadowDy = 0f)

        // "SCORE" label and the hero number.
        ink.textMid(c, "SCORE", w * 0.5f, h * 0.168f, dp(18f), Palette.INK, ink.fonts.body, shadowColor = null, shadowDy = 0f)
        val scoreText = "%,d".format(r.score)
        val heroSize = ink.textSizeFor(scoreText, w * 0.86f, w * 0.33f, ink.fonts.display)
        ink.textMid(c, scoreText, w * 0.5f, h * 0.292f, heroSize, Palette.CORAL, shadowColor = null, shadowDy = 0f, maxWidth = w * 0.86f)
        ink.textMid(c, scoreText, w * 0.5f, h * 0.292f - dp(7f), heroSize, Palette.INK, shadowColor = null, shadowDy = 0f, maxWidth = w * 0.86f)

        // Rank pill, slightly tilted.
        c.save()
        c.rotate(-4f, w * 0.5f, h * 0.452f)
        val rankSize = dp(22f)
        val rankW = ink.width(r.rank, rankSize, ink.fonts.display) + dp(52f)
        val rankH = dp(48f)
        val rankT = h * 0.452f - rankH / 2f
        ink.chunky(c, w / 2f - rankW / 2f, rankT, w / 2f + rankW / 2f, rankT + rankH, rankH / 2f, Palette.MINT, dp(6f), Palette.INK)
        ink.textMid(c, r.rank, w / 2f, rankT + rankH / 2f, rankSize, Palette.INK, shadowColor = null, shadowDy = 0f)
        c.restore()

        // Best score pill.
        val bestLabel = "BEST " + "%,d".format(r.best)
        val bestSize = dp(19f)
        val bestW = ink.width(bestLabel, bestSize, ink.fonts.body) + dp(56f)
        val bestH = dp(48f)
        val bestT = h * 0.535f - bestH / 2f
        ink.chunky(c, w / 2f - bestW / 2f, bestT, w / 2f + bestW / 2f, bestT + bestH, bestH / 2f, Palette.GRAPE, dp(6f), Palette.INK)
        ink.textMid(c, bestLabel, w / 2f, bestT + bestH / 2f, bestSize, Palette.CREAM, ink.fonts.body, shadowColor = null, shadowDy = 0f)

        // Stat tiles.
        val margin = dp(24f)
        val gap = dp(12f)
        val tileW = (w - 2f * margin - 2f * gap) / 3f
        val tileT = h * 0.595f
        val tileH = h * 0.086f
        drawStat(c, 0, margin, tileT, tileW, tileH, Palette.MINT, "PERFECT", r.perfects)
        drawStat(c, 1, margin + tileW + gap, tileT, tileW, tileH, Palette.SKY, "GOOD", r.goods)
        drawStat(c, 2, margin + 2f * (tileW + gap), tileT, tileW, tileH, Palette.CORAL, "MISS", r.misses)

        // Max combo.
        ink.textMid(c, "MAX COMBO x${r.maxCombo}", w * 0.5f, h * 0.727f, dp(16f), Palette.INK, ink.fonts.body, shadowColor = null, shadowDy = 0f)

        // PLAY AGAIN button.
        val againW = w * 0.76f
        val againH = h * 0.095f
        val againL = w * 0.5f - againW / 2f
        val againT = h * 0.762f
        val lip = dp(11f)
        againRect.set(againL, againT, againL + againW, againT + againH + lip)
        val lift1 = if (pressed == 1) lip * 0.8f else 0f
        ink.button(c, againL, againT, againL + againW, againT + againH, dp(34f), Palette.MINT, lip, lift1)
        ink.textMid(c, "PLAY AGAIN", w * 0.5f, againT + againH / 2f + lift1, againH * 0.52f, Palette.INK, shadowColor = null, shadowDy = 0f, maxWidth = againW * 0.8f)

        // HOME button.
        val homeW = w * 0.52f
        val homeH = h * 0.058f
        val homeL = w * 0.5f - homeW / 2f
        val homeT = h * 0.898f
        val lip2 = dp(8f)
        homeRect.set(homeL, homeT, homeL + homeW, homeT + homeH + lip2)
        val lift2 = if (pressed == 2) lip2 * 0.8f else 0f
        ink.button(c, homeL, homeT, homeL + homeW, homeT + homeH, dp(26f), Palette.CREAM, lip2, lift2)
        ink.textMid(c, "HOME", w * 0.5f, homeT + homeH / 2f + lift2, homeH * 0.58f, Palette.INK, shadowColor = null, shadowDy = 0f, maxWidth = homeW * 0.7f)

        // Tiny sparkle on a new best.
        if (r.isNewBest) {
            val tw = 0.7f + 0.3f * sin(animT * 5f)
            val sx = w * 0.80f
            val sy = h * 0.19f
            val sr = dp(15f) * tw
            ink.line(c, sx - sr, sy, sx + sr, sy, Palette.PINK, dp(5f))
            ink.line(c, sx, sy - sr, sx, sy + sr, Palette.PINK, dp(5f))
            ink.line(c, sx - sr * 0.6f, sy - sr * 0.6f, sx + sr * 0.6f, sy + sr * 0.6f, Palette.PINK, dp(5f))
            ink.line(c, sx + sr * 0.6f, sy - sr * 0.6f, sx - sr * 0.6f, sy + sr * 0.6f, Palette.PINK, dp(5f))
        }
    }

    private fun drawStat(c: Canvas, index: Int, l: Float, t: Float, tw: Float, th: Float, color: Int, label: String, value: Int) {
        fun dp(v: Float): Float = ink.dp(v)
        ink.chunky(c, l, t, l + tw, t + th, dp(20f), color, dp(6f), Palette.INK)
        ink.textMid(c, value.toString(), l + tw / 2f, t + th * 0.38f, th * 0.42f, Palette.INK, ink.fonts.display, shadowColor = null, shadowDy = 0f, maxWidth = tw * 0.8f)
        ink.textMid(c, label, l + tw / 2f, t + th * 0.74f, dp(11f), Palette.INK, ink.fonts.body, shadowColor = null, shadowDy = 0f, maxWidth = tw * 0.82f)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = when {
                    againRect.contains(event.x, event.y) -> 1
                    homeRect.contains(event.x, event.y) -> 2
                    else -> 0
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                val was = pressed
                pressed = 0
                invalidate()
                if (was == 1 && againRect.contains(event.x, event.y)) {
                    performClick()
                    listener?.onPlayAgainTapped()
                } else if (was == 2 && homeRect.contains(event.x, event.y)) {
                    performClick()
                    listener?.onHomeTapped()
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                pressed = 0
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
