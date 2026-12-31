package com.joeygra.pulsetap.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.joeygra.pulsetap.game.GameEngine
import com.joeygra.pulsetap.game.Judgement

/**
 * The play screen: one lane, notes fall to a chunky pad, tap anywhere to hit.
 * All timing comes from [nowMs], which the activity sets from the audio clock.
 */
class PlayView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    interface Listener {
        fun onExitTapped()
    }

    var listener: Listener? = null

    var engine: GameEngine? = null
        set(value) {
            field = value
            invalidate()
        }

    var songTitle: String = ""

    var approachMs: Float = 1500f

    var nowMs: Long = 0L
        set(value) {
            field = value
            invalidate()
        }

    private val ink = Ink(context)
    private val exitRect = RectF()
    private var exitPressed = false

    override fun onDraw(canvas: Canvas) {
        val c = canvas
        val w = width.toFloat()
        val h = height.toFloat()
        fun dp(v: Float): Float = ink.dp(v)
        if (w <= 0f || h <= 0f) return

        val eng = engine
        val now = nowMs
        val topPad = dp(34f)

        ink.bg(c, Palette.PLUM)

        val laneW = minOf(w * 0.46f, dp(200f))
        val laneL = w / 2f - laneW / 2f
        val laneR = w / 2f + laneW / 2f
        val laneTop = topPad + dp(92f)
        val hitY = h * 0.795f

        val pulse = if (eng != null) (1f - (now - eng.lastJudgeTime) / 260f).coerceIn(0f, 1f) else 0f
        val judge = eng?.lastJudge ?: Judgement.NONE
        val judgeColor = when (judge) {
            Judgement.PERFECT -> Palette.MINT
            Judgement.GOOD -> Palette.SKY
            Judgement.MISS -> Palette.CORAL
            Judgement.NONE -> Palette.CREAM
        }

        // Soft glow behind the lane.
        if (pulse > 0f) {
            ink.circle(c, w / 2f, hitY, laneW * (1.0f + 0.18f * (1f - pulse)), alpha(Palette.CREAM, (10 + 22 * pulse).toInt()))
        }

        // Header: score, title, exit button, progress.
        val scoreText = "%,d".format(eng?.score ?: 0)
        ink.textLeft(
            c, scoreText, dp(22f), topPad + dp(22f), dp(38f), Palette.CREAM, ink.fonts.display,
            shadowColor = Palette.INK, shadowDy = dp(4f), maxWidth = w * 0.5f
        )
        val title = ink.ellipsize(songTitle.uppercase(), w - dp(230f), dp(12f), ink.fonts.body)
        ink.textMid(c, title, w / 2f, topPad + dp(24f), dp(12f), alpha(Palette.CREAM, 190), ink.fonts.body, shadowColor = null, shadowDy = 0f)

        val exitR = dp(24f)
        val exitCx = w - dp(46f)
        val exitCy = topPad + dp(22f)
        exitRect.set(exitCx - exitR, exitCy - exitR - dp(5f), exitCx + exitR, exitCy + exitR + dp(10f))
        ink.button(c, exitCx - exitR, exitCy - exitR, exitCx + exitR, exitCy + exitR, exitR, Palette.CREAM, dp(6f), if (exitPressed) dp(4f) else 0f)
        val xs = exitR * 0.42f
        ink.line(c, exitCx - xs, exitCy - xs, exitCx + xs, exitCy + xs, Palette.INK, dp(4.5f))
        ink.line(c, exitCx + xs, exitCy - xs, exitCx - xs, exitCy + xs, Palette.INK, dp(4.5f))

        val barL = dp(22f)
        val barR = w - dp(22f)
        val barY = topPad + dp(58f)
        val barH = dp(9f)
        val progress = if (eng != null && eng.total > 0) eng.judgedCount / eng.total.toFloat() else 0f
        ink.round(c, barL, barY, barR, barY + barH, barH / 2f, alpha(Palette.CREAM, 40))
        if (progress > 0f) {
            ink.round(c, barL, barY, barL + (barR - barL) * progress.coerceIn(0f, 1f), barY + barH, barH / 2f, Palette.MINT)
        }

        // Lane.
        ink.round(c, laneL, laneTop - dp(10f), laneR, hitY + dp(34f), laneW * 0.28f, alpha(Palette.CREAM, 16))

        // Notes.
        if (eng != null) {
            val noteH = dp(34f)
            val noteW = laneW * 0.86f
            val noteL = w / 2f - noteW / 2f
            val travel = hitY - laneTop
            val range = eng.visibleRange(now, approachMs.toLong())
            c.save()
            c.clipRect(laneL, laneTop - dp(4f), laneR, hitY + dp(26f))
            for (i in range) {
                val j = eng.judgementOf(i)
                if (j == Judgement.PERFECT || j == Judgement.GOOD) continue
                val y = hitY - ((eng.noteTimes[i] - now) / approachMs) * travel
                if (y > hitY + dp(30f)) continue
                val color = Palette.NOTE_COLORS[i % Palette.NOTE_COLORS.size]
                val a = if (j == Judgement.MISS) 0.35f else 1f
                ink.chunky(
                    c, noteL, y - noteH / 2f, noteL + noteW, y + noteH / 2f, noteH / 2f,
                    alpha(color, (255 * a).toInt()), dp(5f), alpha(darken(color, 0.55f), (255 * a).toInt())
                )
            }
            c.restore()
        }

        // Hit pad.
        val padW = laneW * 1.08f
        val padH = dp(34f)
        val padL = w / 2f - padW / 2f
        val padT = hitY - padH / 2f
        val padFace = if (pulse > 0.05f && judge != Judgement.MISS) Palette.MINT else Palette.CREAM
        ink.chunky(c, padL, padT, padL + padW, padT + padH, padH / 2f, padFace, dp(7f), Palette.INK)
        ink.round(
            c, w / 2f - padW * 0.22f, padT + padH * 0.30f, w / 2f + padW * 0.22f, padT + padH * 0.30f + dp(5f),
            dp(3f), alpha(Palette.CREAM, 150)
        )

        // Hit ring.
        if (pulse > 0f) {
            val ringR = padW * 0.5f + (1f - pulse) * dp(34f)
            ink.ring(c, w / 2f, hitY, ringR, alpha(judgeColor, (pulse * 210).toInt()), dp(2f) + dp(6f) * pulse)
        }

        // Combo, big in the middle of the lane.
        if (eng != null && eng.combo >= 2) {
            val pop = 1f + 0.22f * (1f - (now - eng.lastJudgeTime) / 160f).coerceIn(0f, 1f)
            val cy = laneTop + (hitY - laneTop) * 0.40f
            ink.textMid(
                c, "x${eng.combo}", w / 2f, cy, laneW * 0.46f * pop, Palette.YELLOW,
                shadowColor = Palette.INK, shadowDx = 0f, shadowDy = dp(5f), maxWidth = w * 0.9f
            )
        }

        // Judgement popup above the pad.
        if (eng != null) {
            val elapsed = now - eng.lastJudgeTime
            if (elapsed in 0..700 && judge != Judgement.NONE) {
                val f = elapsed / 700f
                val col = alpha(judgeColor, (255 * (1f - f * f)).toInt().coerceIn(0, 255))
                val text = when (judge) {
                    Judgement.PERFECT -> "PERFECT!"
                    Judgement.GOOD -> "GOOD"
                    Judgement.MISS -> "MISS"
                    Judgement.NONE -> ""
                }
                val cy = hitY - dp(74f) - f * dp(26f)
                ink.textMid(c, text, w / 2f, cy, dp(34f) * (1.12f - 0.12f * f), col, shadowColor = Palette.INK, shadowDy = dp(4f), maxWidth = w * 0.9f)
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (exitRect.contains(event.x, event.y)) {
                    exitPressed = true
                    invalidate()
                } else {
                    tap()
                }
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                tap()
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (exitPressed) {
                    exitPressed = false
                    invalidate()
                    if (exitRect.contains(event.x, event.y)) {
                        performClick()
                        listener?.onExitTapped()
                    }
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                exitPressed = false
                invalidate()
            }
        }
        return true
    }

    private fun tap() {
        val eng = engine ?: return
        eng.tap(nowMs)
        invalidate()
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}
