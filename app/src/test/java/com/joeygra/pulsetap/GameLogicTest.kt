package com.joeygra.pulsetap

import com.joeygra.pulsetap.game.BeatDetector
import com.joeygra.pulsetap.game.GameEngine
import com.joeygra.pulsetap.game.Judgement
import com.joeygra.pulsetap.game.RunResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameLogicTest {

    @Test
    fun perfectTapsBuildComboAndScore() {
        val engine = GameEngine(listOf(2000L, 2600L, 3200L))
        assertEquals(Judgement.PERFECT, engine.tap(2010L))
        assertEquals(Judgement.PERFECT, engine.tap(2590L))
        assertEquals(2, engine.combo)
        assertEquals(2, engine.maxCombo)
        assertEquals(2, engine.perfects)
        // 100 + (100 + 25) for the second perfect with combo 2
        assertEquals(225, engine.score)
        assertFalse(engine.finished)
    }

    @Test
    fun tapInsideGoodWindowIsGoodAndOutsideIsIgnored() {
        val engine = GameEngine(listOf(2000L, 3000L))
        assertEquals(Judgement.NONE, engine.tap(1000L))
        assertEquals(0, engine.combo)
        assertEquals(Judgement.GOOD, engine.tap(2110L))
        assertEquals(1, engine.goods)
        assertEquals(1, engine.combo)
        assertEquals(Judgement.NONE, engine.tap(2500L))
        assertEquals(1, engine.combo)
    }

    @Test
    fun missedNoteBreaksCombo() {
        val engine = GameEngine(listOf(2000L, 3000L, 4000L))
        engine.tap(2000L)
        engine.tap(3010L)
        assertEquals(2, engine.combo)
        engine.advance(4300L)
        assertEquals(1, engine.misses)
        assertEquals(0, engine.combo)
        assertEquals(Judgement.MISS, engine.lastJudge)
        assertEquals(2, engine.maxCombo)
    }

    @Test
    fun fullMissRunFinishes() {
        val engine = GameEngine(listOf(2000L, 2500L))
        engine.advance(5000L)
        assertEquals(2, engine.misses)
        assertTrue(engine.finished)
        assertEquals(0, engine.score)
    }

    @Test
    fun chartKeepsNotesFairlySpaced() {
        // 16th notes at 160 BPM would be 94ms apart: too dense, must thin out.
        val dense = (0 until 64).map { 1000L + it * 94L }
        val chart = GameEngine.buildChart(dense)
        assertTrue(chart.size >= 8)
        for (i in 1 until chart.size) {
            assertTrue("gap too small at $i", chart[i] - chart[i - 1] >= 230L)
        }
        for (i in 4 until chart.size) {
            assertTrue("too many notes per second at $i", chart[i] - chart[i - 4] >= 1000L)
        }
    }

    @Test
    fun sparseBeatsStillFillTheLane() {
        val chart = GameEngine.buildChart(listOf(1000L, 1400L, 2100L, 6000L))
        assertEquals(96, chart.size)
        for (i in 1 until chart.size) assertEquals(500L, chart[i] - chart[i - 1])
    }

    @Test
    fun energyPeaksFindClicks() {
        // 10 seconds of 10ms RMS frames. A loud click every 500ms (50 frames).
        val frames = 1000
        val energy = DoubleArray(frames) { 0.03 }
        var t = 500
        while (t < 9800) {
            val i = t / 10
            energy[i] = 0.70
            if (i + 1 < frames) energy[i + 1] = 0.35
            if (i + 2 < frames) energy[i + 2] = 0.18
            if (i + 3 < frames) energy[i + 3] = 0.09
            t += 500
        }
        val beats = BeatDetector.detect(energy)
        assertTrue("expected many beats, got ${beats.size}", beats.size >= 16)
        val expected = (500..9500 step 500).map { it.toLong() }
        var matched = 0
        for (e in expected) {
            if (beats.any { kotlin.math.abs(it - e) <= 60L }) matched++
        }
        assertTrue("matched $matched of ${expected.size}", matched >= expected.size - 1)
        // No two beats too close.
        for (i in 1 until beats.size) assertTrue(beats[i] - beats[i - 1] >= 200L)
    }

    @Test
    fun silentAudioHasNoBeats() {
        val beats = BeatDetector.detect(DoubleArray(500) { 0.0 })
        assertTrue(beats.isEmpty())
    }

    @Test
    fun rankFollowsAccuracy() {
        assertEquals("SICK!", RunResult(1000, 1000, true, 98, 2, 0, 60, "Song").rank)
        assertEquals("FIRE!", RunResult(1000, 1000, true, 85, 15, 5, 60, "Song").rank)
        assertEquals("NICE!", RunResult(1000, 1000, true, 40, 40, 20, 60, "Song").rank)
    }
}
