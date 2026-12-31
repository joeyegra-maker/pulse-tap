package com.joeygra.pulsetap

import android.net.Uri
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.joeygra.pulsetap.audio.Track
import com.joeygra.pulsetap.game.GameEngine
import com.joeygra.pulsetap.game.RunResult
import com.joeygra.pulsetap.ui.HomeView
import com.joeygra.pulsetap.ui.LoadingView
import com.joeygra.pulsetap.ui.PickerView
import com.joeygra.pulsetap.ui.PlayView
import com.joeygra.pulsetap.ui.ResultView
import org.junit.Rule
import org.junit.Test

/** Paparazzi screenshot tests for every visual screen. */
class ScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        theme = "android:Theme.Material.NoActionBar",
        maxPercentDifference = 0.5
    )

    private fun sampleTracks(): List<Track> = listOf(
        Track(1, "Last Last", "Burna Boy", 172_000, Uri.EMPTY),
        Track(2, "Calm Down", "Rema", 239_000, Uri.EMPTY),
        Track(3, "Essence", "Wizkid feat. Tems", 248_000, Uri.EMPTY),
        Track(4, "Sunflower", "Post Malone, Swae Lee", 158_000, Uri.EMPTY),
        Track(5, "Ojuelegba (Remix) With A Very Long Song Title That Must Be Cut", "Wizkid", 213_000, Uri.EMPTY),
        Track(6, "Sungba", "Asake", 185_000, Uri.EMPTY),
        Track(7, "Rush", "Ayra Starr", 180_000, Uri.EMPTY),
        Track(8, "Ku Lo Sa", "Oxlade", 154_000, Uri.EMPTY)
    )

    @Test
    fun home() {
        val view = paparazzi.inflate<HomeView>(R.layout.view_home)
        view.bestScore = 12_450
        view.animT = 0.5f
        paparazzi.snapshot(view, "home")
    }

    @Test
    fun picker() {
        val view = paparazzi.inflate<PickerView>(R.layout.view_picker)
        view.tracks = sampleTracks()
        paparazzi.snapshot(view, "picker")
    }

    @Test
    fun pickerEmpty() {
        val view = paparazzi.inflate<PickerView>(R.layout.view_picker)
        view.permissionDenied = false
        view.animT = 0.4f
        paparazzi.snapshot(view, "picker_empty")
    }

    @Test
    fun pickerMusicLocked() {
        val view = paparazzi.inflate<PickerView>(R.layout.view_picker)
        view.permissionDenied = true
        view.animT = 0.4f
        paparazzi.snapshot(view, "picker_music_locked")
    }

    @Test
    fun loading() {
        val view = paparazzi.inflate<LoadingView>(R.layout.view_loading)
        view.title = "Burna Boy - Last Last"
        view.animT = 0.35f
        paparazzi.snapshot(view, "loading")
    }

    @Test
    fun play() {
        val view = paparazzi.inflate<PlayView>(R.layout.view_play)
        val notes = listOf(2000L, 2600L, 3200L, 3900L, 4600L, 5200L, 5900L, 6600L, 7300L, 8000L, 8800L, 9600L)
        val engine = GameEngine(notes)
        engine.advance(2000L)
        engine.tap(2000L)
        engine.advance(2600L)
        engine.tap(2600L)
        engine.advance(2740L)
        view.engine = engine
        view.songTitle = "Burna Boy - Last Last"
        view.approachMs = 1500f
        view.nowMs = 2740L
        paparazzi.snapshot(view, "play")
    }

    @Test
    fun playAfterMiss() {
        val view = paparazzi.inflate<PlayView>(R.layout.view_play)
        val notes = listOf(2000L, 2600L, 3200L, 3900L, 4600L, 5200L, 5900L, 6600L, 7300L, 8000L)
        val engine = GameEngine(notes)
        engine.advance(2000L)
        engine.tap(2000L)
        engine.advance(2000L)
        engine.tap(2500L)
        engine.advance(2740L)
        engine.advance(3420L)
        view.engine = engine
        view.songTitle = "Rema - Calm Down"
        view.approachMs = 1500f
        view.nowMs = 3440L
        paparazzi.snapshot(view, "play_miss")
    }

    @Test
    fun resultNewBest() {
        val view = paparazzi.inflate<ResultView>(R.layout.view_result)
        view.result = RunResult(
            score = 12_450, best = 12_450, isNewBest = true,
            perfects = 98, goods = 12, misses = 4, maxCombo = 64,
            songTitle = "Burna Boy - Last Last"
        )
        view.animT = 0.3f
        paparazzi.snapshot(view, "result_new_best")
    }

    @Test
    fun resultNoBest() {
        val view = paparazzi.inflate<ResultView>(R.layout.view_result)
        view.result = RunResult(
            score = 8_200, best = 12_450, isNewBest = false,
            perfects = 60, goods = 35, misses = 19, maxCombo = 27,
            songTitle = "Rema - Calm Down"
        )
        view.animT = 0.3f
        paparazzi.snapshot(view, "result")
    }
}
