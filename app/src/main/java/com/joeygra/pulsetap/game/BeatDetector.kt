package com.joeygra.pulsetap.game

import kotlin.math.sqrt

/**
 * Simple beat detector: energy onset peaks.
 *
 * The audio is cut into short frames. For each frame we take the RMS loudness.
 * A beat is a sharp rise in loudness that stands above the local average.
 */
object BeatDetector {
    private const val HOP_MS = 10.0
    private const val MIN_GAP_MS = 200L

    /**
     * @param rmsEnergy RMS loudness per frame (one frame = HOP_MS)
     * @return beat times in ms from the start of the audio
     */
    fun detect(rmsEnergy: DoubleArray): List<Long> {
        val n = rmsEnergy.size
        if (n < 20) return emptyList()

        // Smooth the loudness curve a little so single noisy frames do not win.
        val env = DoubleArray(n) { i ->
            val a = rmsEnergy[(i - 1).coerceAtLeast(0)]
            val b = rmsEnergy[i]
            val c = rmsEnergy[(i + 1).coerceAtMost(n - 1)]
            (a + 2.0 * b + c) / 4.0
        }

        // Onset strength: only rises count.
        val flux = DoubleArray(n)
        for (i in 1 until n) {
            val rise = sqrt(env[i]) - sqrt(env[i - 1])
            flux[i] = if (rise > 0.0) rise else 0.0
        }

        // Prefix sums for a fast moving average.
        val prefix = DoubleArray(n + 1)
        for (i in 0 until n) prefix[i + 1] = prefix[i] + flux[i]

        val window = (450.0 / HOP_MS).toInt().coerceAtLeast(12)
        val beats = ArrayList<Long>()
        var lastBeat = -1_000_000L

        for (i in 1 until n - 1) {
            val f = flux[i]
            if (f <= 0.0) continue
            if (f < flux[i - 1] || f < flux[i + 1]) continue // local maximum only

            val from = (i - window).coerceAtLeast(0)
            val mean = (prefix[i] - prefix[from]) / (i - from).toDouble()
            val threshold = mean * 1.55 + 0.004
            if (f < threshold) continue

            val timeMs = (i * HOP_MS).toLong()
            if (timeMs - lastBeat < MIN_GAP_MS) continue
            beats.add(timeMs)
            lastBeat = timeMs
        }
        return beats
    }

    /** Number of frames per second of audio. */
    fun framesPerSecond(): Double = 1000.0 / HOP_MS
}
