package com.joeygra.pulsetap.game

/** Result of the last tap or automatic miss. */
enum class Judgement { PERFECT, GOOD, MISS, NONE }

/**
 * The whole game loop, free of Android code, so it can be tested on the JVM.
 *
 * Notes are single-lane and sorted by time. The engine judges taps against the
 * nearest note inside the good window and auto-misses notes that pass by.
 */
class GameEngine(
    val noteTimes: List<Long>,
    val approachMs: Long = 1500L,
    val leadInMs: Long = 1500L,
    val perfectMs: Long = 80L,
    val goodMs: Long = 160L
) {
    private val judged = BooleanArray(noteTimes.size)
    private val noteJudgements = arrayOfNulls<Judgement>(noteTimes.size)
    private val noteJudgedAt = LongArray(noteTimes.size)
    private var cursor = 0

    var score: Int = 0
        private set
    var combo: Int = 0
        private set
    var maxCombo: Int = 0
        private set
    var perfects: Int = 0
        private set
    var goods: Int = 0
        private set
    var misses: Int = 0
        private set

    var lastJudge: Judgement = Judgement.NONE
        private set
    var lastJudgeTime: Long = -100_000L
        private set
    var lastJudgeNote: Int = -1
        private set

    val total: Int get() = noteTimes.size
    val judgedCount: Int get() = perfects + goods + misses
    val finished: Boolean get() = judgedCount >= total
    val lastNoteTime: Long get() = noteTimes.lastOrNull() ?: 0L

    /** 0..1, share of the chart that was hit. */
    val accuracy: Float
        get() {
            if (total == 0) return 0f
            return (perfects + goods * 0.5f) / total
        }

    fun judgementOf(index: Int): Judgement? = noteJudgements[index]
    fun judgedAt(index: Int): Long = noteJudgedAt[index]

    /** Marks notes that fell past the hit window as misses. Call every frame. */
    fun advance(nowMs: Long) {
        while (cursor < noteTimes.size && judged[cursor]) cursor++
        while (cursor < noteTimes.size && nowMs > noteTimes[cursor] + goodMs) {
            if (!judged[cursor]) {
                judged[cursor] = true
                noteJudgements[cursor] = Judgement.MISS
                noteJudgedAt[cursor] = nowMs
                misses++
                combo = 0
                lastJudge = Judgement.MISS
                lastJudgeTime = nowMs
                lastJudgeNote = cursor
            }
            cursor++
            while (cursor < noteTimes.size && judged[cursor]) cursor++
        }
    }

    /** Player tapped the screen at [nowMs]. Returns the judgement, or NONE if no note was near. */
    fun tap(nowMs: Long): Judgement {
        var best = -1
        var bestDist = Long.MAX_VALUE
        var i = cursor
        while (i < noteTimes.size) {
            val t = noteTimes[i]
            if (t - nowMs > goodMs) break
            if (!judged[i]) {
                val dist = Math.abs(t - nowMs)
                if (dist <= goodMs && dist < bestDist) {
                    bestDist = dist
                    best = i
                }
            }
            i++
        }
        if (best < 0) return Judgement.NONE

        val judgement = if (bestDist <= perfectMs) Judgement.PERFECT else Judgement.GOOD
        judged[best] = true
        noteJudgements[best] = judgement
        noteJudgedAt[best] = nowMs
        combo++
        if (combo > maxCombo) maxCombo = combo
        if (judgement == Judgement.PERFECT) {
            perfects++
            score += 100 + 25 * Math.min(combo - 1, 8)
        } else {
            goods++
            score += 40 + 10 * Math.min(combo - 1, 6)
        }
        lastJudge = judgement
        lastJudgeTime = nowMs
        lastJudgeNote = best
        return judgement
    }

    /** Index range of notes that can be visible at [nowMs] with [approachMs]. */
    fun visibleRange(nowMs: Long, approachMs: Long): IntRange {
        var from = -1
        var to = -1
        for (i in noteTimes.indices) {
            val dt = noteTimes[i] - nowMs
            if (dt in -goodMs..approachMs) {
                if (from < 0) from = i
                to = i
            } else if (dt > approachMs) {
                break
            }
        }
        return if (from < 0) IntRange.EMPTY else from..to
    }

    companion object {
        /**
         * Turns beat times (ms from the start of the song) into a playable chart.
         * Notes that are too close together are thinned so the chart stays fair.
         */
        fun buildChart(onsetTimesMs: List<Long>, minGapMs: Long = 230L, maxNotesPerSecond: Int = 4): List<Long> {
            val sorted = onsetTimesMs.filter { it >= 0L }.sorted()
            if (sorted.size < 8) return fallbackChart(sorted.firstOrNull() ?: 600L)

            val picked = ArrayList<Long>()
            var last = Long.MIN_VALUE / 4
            for (t in sorted) {
                if (t - last < minGapMs) continue
                // Keep bursts short: do not allow more than maxNotesPerSecond over any 1s window.
                if (picked.size >= maxNotesPerSecond && t - picked[picked.size - maxNotesPerSecond] < 1000L) continue
                picked.add(t)
                last = t
            }
            // Make sure the very first beat is included if thinning skipped it.
            if (sorted.size >= 3 && picked.size >= 3 && sorted.first() < picked.first() && picked.first() - sorted.first() >= minGapMs) {
                picked.add(0, sorted.first())
            }
            return if (picked.size < 8) fallbackChart(picked.firstOrNull() ?: sorted.first()) else picked
        }

        /** Simple 120 BPM chart, used when the song has no clear beats. */
        fun fallbackChart(startMs: Long = 600L, beats: Int = 96): List<Long> {
            val start = startMs.coerceAtLeast(0L)
            return (0 until beats).map { start + it * 500L }
        }
    }
}

/** Numbers shown on the result screen. */
data class RunResult(
    val score: Int,
    val best: Int,
    val isNewBest: Boolean,
    val perfects: Int,
    val goods: Int,
    val misses: Int,
    val maxCombo: Int,
    val songTitle: String
) {
    val rank: String
        get() {
            val total = perfects + goods + misses
            if (total == 0) return "NICE TRY"
            val acc = (perfects + goods * 0.5f) / total
            return when {
                acc >= 0.95f -> "SICK!"
                acc >= 0.85f -> "FIRE!"
                acc >= 0.7f -> "GREAT!"
                acc >= 0.5f -> "NICE!"
                else -> "KEEP GOING"
            }
        }
}
