package com.joeygra.pulsetap.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.joeygra.pulsetap.audio.Track
import kotlin.math.sin

/** Song picker: reads music files on the phone and starts a song with one tap. */
class PickerView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    interface Listener {
        fun onTrackPicked(index: Int)
        fun onBackTapped()
        fun onRetryTapped()
    }

    var listener: Listener? = null

    var tracks: List<Track> = emptyList()
        set(value) {
            field = value
            scrollY = 0f
            invalidate()
        }

    var permissionDenied: Boolean = false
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
    private val backRect = RectF()
    private val retryRect = RectF()
    private val tri = Path()

    private var scrollY = 0f
    private var downY = 0f
    private var startScroll = 0f
    private var moved = false
    private var pressedIndex = -1
    private var backPressed = false
    private var retryPressed = false

    private fun rowH(): Float = ink.dp(84f)
    private fun gap(): Float = ink.dp(15f)
    private fun listTop(h: Float): Float = h * 0.185f
    private fun listBottom(h: Float): Float = h - ink.dp(30f)

    private fun maxScrollFor(h: Float, n: Int): Float {
        if (n <= 0) return 0f
        val content = n * (rowH() + gap()) - gap()
        return (content - (listBottom(h) - listTop(h))).coerceAtLeast(0f)
    }

    private fun indexAt(y: Float): Int {
        if (tracks.isEmpty()) return -1
        val idx = ((y - listTop(height.toFloat()) + scrollY) / (rowH() + gap())).toInt()
        return if (idx in tracks.indices) idx else -1
    }

    override fun onDraw(canvas: Canvas) {
        val c = canvas
        val w = width.toFloat()
        val h = height.toFloat()
        fun dp(v: Float): Float = ink.dp(v)
        if (w <= 0f || h <= 0f) return

        ink.bg(c, Palette.GRAPE)
        ink.circle(c, w * 0.94f, h * 0.07f, w * 0.26f, darken(Palette.GRAPE, 0.78f))
        ink.circle(c, w * 0.02f, h * 0.96f, w * 0.24f, darken(Palette.GRAPE, 0.78f))
        ink.circle(c, w * 0.94f, h * 0.50f, dp(8f), Palette.PINK)
        ink.circle(c, w * 0.07f, h * 0.33f, dp(6f), Palette.MINT)

        // Back button.
        val backR = dp(25f)
        val bcx = dp(22f) + backR
        val bcy = dp(54f)
        backRect.set(bcx - backR, bcy - backR - dp(5f), bcx + backR, bcy + backR + dp(10f))
        ink.button(c, bcx - backR, bcy - backR, bcx + backR, bcy + backR, backR, Palette.YELLOW, dp(6f), if (backPressed) dp(4f) else 0f)
        ink.line(c, bcx + dp(3f), bcy - dp(9f), bcx - dp(5f), bcy, Palette.INK, dp(5f))
        ink.line(c, bcx - dp(5f), bcy, bcx + dp(3f), bcy + dp(9f), Palette.INK, dp(5f))

        // Title.
        ink.textMid(
            c, "PICK A SONG", w * 0.5f, h * 0.085f, w * 0.102f, Palette.CREAM,
            shadowColor = Palette.INK, shadowDy = dp(5f), maxWidth = w * 0.76f
        )
        val subtitle = when {
            tracks.isNotEmpty() -> "${tracks.size} SONGS ON YOUR PHONE"
            permissionDenied -> "WE NEED YOUR MUSIC FILES"
            else -> "YOUR MUSIC, YOUR BEAT"
        }
        ink.textMid(c, subtitle, w * 0.5f, h * 0.137f, dp(13f), Palette.YELLOW, ink.fonts.body, shadowColor = null, shadowDy = 0f, maxWidth = w * 0.86f)

        if (tracks.isEmpty()) {
            drawEmpty(c, w, h)
            return
        }

        val top = listTop(h)
        val bottom = listBottom(h)
        scrollY = scrollY.coerceIn(0f, maxScrollFor(h, tracks.size))
        val rh = rowH()
        val gp = gap()

        c.save()
        c.clipRect(0f, top - dp(6f), w, bottom + dp(6f))
        for (i in tracks.indices) {
            val rowTop = top + i * (rh + gp) - scrollY
            if (rowTop + rh + dp(14f) < top - dp(6f) || rowTop > bottom + dp(6f)) continue
            drawCard(c, i, rowTop, w, rh)
        }
        c.restore()
    }

    private fun drawCard(c: Canvas, i: Int, top: Float, w: Float, rh: Float) {
        fun dp(v: Float): Float = ink.dp(v)
        val track = tracks[i]
        val l = dp(20f)
        val r = w - dp(20f)
        val face = Palette.CARD_COLORS[i % Palette.CARD_COLORS.size]
        val pressed = pressedIndex == i
        val lift = if (pressed) dp(5f) else 0f
        val lip = dp(7f)
        ink.button(c, l, top, r, top + rh, dp(26f), face, lip, lift)

        // Play badge on the left.
        val cr = rh * 0.30f
        val ccx = l + dp(16f) + cr
        val ccy = top + rh / 2f + lift
        ink.circle(c, ccx, ccy, cr, Palette.INK)
        tri.reset()
        tri.moveTo(ccx - cr * 0.26f, ccy - cr * 0.42f)
        tri.lineTo(ccx + cr * 0.46f, ccy)
        tri.lineTo(ccx - cr * 0.26f, ccy + cr * 0.42f)
        tri.close()
        ink.fillPath(c, tri, face)

        // Title, artist, duration.
        val textL = ccx + cr + dp(14f)
        val durLabel = track.durationLabel
        val durSize = dp(15f)
        val durW = ink.width(durLabel, durSize, ink.fonts.body)
        val maxTitleW = (r - dp(18f) - durW - dp(12f) - textL).coerceAtLeast(dp(40f))
        val title = ink.ellipsize(track.title, maxTitleW, dp(21f), ink.fonts.body)
        ink.textLeft(c, title, textL, top + rh * 0.35f + lift, dp(21f), Palette.INK, ink.fonts.body)
        val artist = ink.ellipsize(track.artist, maxTitleW, dp(14f), ink.fonts.body)
        ink.textLeft(c, artist, textL, top + rh * 0.68f + lift, dp(14f), alpha(Palette.INK, 165), ink.fonts.body)
        ink.textRight(c, durLabel, r - dp(18f), top + rh / 2f + lift, durSize, Palette.INK, ink.fonts.body)
    }

    private fun drawEmpty(c: Canvas, w: Float, h: Float) {
        fun dp(v: Float): Float = ink.dp(v)
        val denied = permissionDenied

        // Pulsing discs in the middle.
        val cx = w * 0.5f
        val cy = h * 0.325f
        val r = w * 0.12f * (1f + 0.04f * sin(animT * 3f))
        ink.circle(c, cx, cy + dp(7f), r, Palette.INK)
        ink.circle(c, cx, cy, r, Palette.CREAM)
        ink.ring(c, cx + dp(1f), cy, r * 0.74f, Palette.CORAL, dp(5f))
        ink.circle(c, cx, cy, r * 0.36f, Palette.GRAPE)
        ink.textMid(c, if (denied) "!" else "?", cx, cy, r * 0.9f, Palette.YELLOW, shadowColor = null, shadowDy = 0f)

        ink.textMid(
            c, if (denied) "MUSIC LOCKED" else "NO SONGS YET", w * 0.5f, h * 0.44f, w * 0.085f, Palette.CREAM,
            shadowColor = Palette.INK, shadowDy = dp(5f), maxWidth = w * 0.86f
        )
        val lines = if (denied) {
            listOf("Pulse Tap needs to read your music.", "Tap ALLOW MUSIC and say yes.")
        } else {
            listOf("Add music to your phone first.", "Then come back and tap REFRESH.")
        }
        var y = h * 0.492f
        for (line in lines) {
            ink.textMid(c, line, w * 0.5f, y, dp(15f), alpha(Palette.CREAM, 215), ink.fonts.body, shadowColor = null, shadowDy = 0f, maxWidth = w * 0.82f)
            y += dp(24f)
        }

        val btnW = w * 0.66f
        val btnH = dp(58f)
        val btnL = w * 0.5f - btnW / 2f
        val btnT = h * 0.60f
        val lip = dp(8f)
        retryRect.set(btnL, btnT, btnL + btnW, btnT + btnH + lip)
        ink.button(c, btnL, btnT, btnL + btnW, btnT + btnH, dp(30f), Palette.MINT, lip, if (retryPressed) lip * 0.8f else 0f)
        ink.textMid(
            c, if (denied) "ALLOW MUSIC" else "REFRESH", w * 0.5f, btnT + btnH / 2f + (if (retryPressed) lip * 0.8f else 0f),
            dp(26f), Palette.INK, shadowColor = null, shadowDy = 0f, maxWidth = btnW * 0.8f
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        fun dp(v: Float): Float = ink.dp(v)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downY = event.y
                startScroll = scrollY
                moved = false
                if (backRect.contains(event.x, event.y)) {
                    backPressed = true
                } else if (tracks.isEmpty() && retryRect.contains(event.x, event.y)) {
                    retryPressed = true
                } else if (tracks.isNotEmpty()) {
                    pressedIndex = indexAt(event.y)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (tracks.isNotEmpty() && !backPressed && !retryPressed) {
                    val dy = event.y - downY
                    if (!moved && Math.abs(dy) > dp(10f)) {
                        moved = true
                        pressedIndex = -1
                    }
                    if (moved) {
                        val max = maxScrollFor(height.toFloat(), tracks.size)
                        scrollY = (startScroll - dy).coerceIn(0f, max)
                    }
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP -> {
                val x = event.x
                val y = event.y
                val wasBack = backPressed
                val wasRetry = retryPressed
                val idx = pressedIndex
                backPressed = false
                retryPressed = false
                pressedIndex = -1
                invalidate()
                when {
                    wasBack -> if (backRect.contains(x, y)) {
                        performClick()
                        listener?.onBackTapped()
                    }
                    wasRetry -> if (retryRect.contains(x, y)) {
                        performClick()
                        listener?.onRetryTapped()
                    }
                    !moved && idx >= 0 && idx == indexAt(y) && idx in tracks.indices -> {
                        performClick()
                        listener?.onTrackPicked(idx)
                    }
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                backPressed = false
                retryPressed = false
                pressedIndex = -1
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
