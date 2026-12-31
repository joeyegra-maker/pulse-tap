package com.joeygra.pulsetap

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Choreographer
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import com.joeygra.pulsetap.audio.AudioRepository
import com.joeygra.pulsetap.audio.BeatSource
import com.joeygra.pulsetap.audio.Track
import com.joeygra.pulsetap.data.ScoreStore
import com.joeygra.pulsetap.game.GameEngine
import com.joeygra.pulsetap.game.RunResult
import com.joeygra.pulsetap.ui.HomeView
import com.joeygra.pulsetap.ui.LoadingView
import com.joeygra.pulsetap.ui.PickerView
import com.joeygra.pulsetap.ui.PlayView
import com.joeygra.pulsetap.ui.ResultView

/**
 * One activity, four chunky screens: home, song picker, play, result.
 * No Material widgets anywhere; every screen is a custom drawn view.
 */
class MainActivity : Activity(),
    HomeView.Listener, PickerView.Listener, ResultView.Listener, PlayView.Listener {

    private enum class Screen { HOME, PICKER, LOADING, PLAY, RESULT }

    private lateinit var root: FrameLayout
    private var screen = Screen.HOME

    private var homeView: HomeView? = null
    private var pickerView: PickerView? = null
    private var loadingView: LoadingView? = null
    private var playView: PlayView? = null
    private var resultView: ResultView? = null

    private var store: ScoreStore? = null
    private var tracks: List<Track> = emptyList()
    private var currentTrack: Track? = null

    private var player: MediaPlayer? = null
    private var playerReady = false
    private var audioEnded = false
    private var fallbackStartMs = 0L

    private var engine: GameEngine? = null
    private var finishing = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private var animStartNs = 0L
    private var frameScheduled = false

    private val frame = Choreographer.FrameCallback { frameTimeNanos ->
        frameScheduled = false
        if (animStartNs == 0L) animStartNs = frameTimeNanos
        val t = (frameTimeNanos - animStartNs) / 1_000_000_000f
        when (screen) {
            Screen.HOME -> {
                homeView?.animT = t
                scheduleFrame()
            }
            Screen.LOADING -> {
                loadingView?.animT = t
                scheduleFrame()
            }
            Screen.RESULT -> {
                resultView?.animT = t
                scheduleFrame()
            }
            Screen.PLAY -> {
                tickPlay()
                if (screen == Screen.PLAY) scheduleFrame()
            }
            Screen.PICKER -> {}
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ScoreStore(this)
        root = FrameLayout(this)
        setContentView(root)
        applyImmersive()
        showHome()
    }

    private fun scheduleFrame() {
        if (!frameScheduled) {
            frameScheduled = true
            Choreographer.getInstance().postFrameCallback(frame)
        }
    }

    private fun setRoot(view: View) {
        root.removeAllViews()
        root.addView(view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    @Suppress("DEPRECATION")
    private fun applyImmersive() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    // ---------- Screens ----------

    private fun showHome() {
        releasePlayer()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        screen = Screen.HOME
        clearScreens()
        val v = HomeView(this)
        v.listener = this
        v.bestScore = store?.bestScore ?: 0
        homeView = v
        setRoot(v)
        scheduleFrame()
    }

    private fun clearScreens() {
        homeView = null
        pickerView = null
        loadingView = null
        playView = null
        resultView = null
    }

    private fun openPicker() {
        releasePlayer()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        screen = Screen.PICKER
        clearScreens()
        tracks = if (hasAudioPermission()) AudioRepository.loadTracks(this) else emptyList()
        val v = PickerView(this)
        v.listener = this
        v.permissionDenied = !hasAudioPermission()
        v.tracks = tracks
        pickerView = v
        setRoot(v)
    }

    private fun startSong(track: Track) {
        releasePlayer()
        currentTrack = track
        screen = Screen.LOADING
        clearScreens()
        val v = LoadingView(this)
        v.title = track.title
        loadingView = v
        setRoot(v)
        scheduleFrame()

        Thread {
            val beats = BeatSource.beatTimes(applicationContext, track.uri)
            val chart = GameEngine.buildChart(beats)
            mainHandler.post {
                if (!isFinishing && screen == Screen.LOADING && currentTrack?.id == track.id) {
                    beginPlay(track, chart)
                }
            }
        }.start()
    }

    private fun beginPlay(track: Track, chartMs: List<Long>) {
        val notes = chartMs.map { it + LEAD_IN_MS }
        val eng = GameEngine(notes, approachMs = APPROACH_MS, leadInMs = LEAD_IN_MS)
        engine = eng
        audioEnded = false
        finishing = false
        playerReady = false
        fallbackStartMs = SystemClock.elapsedRealtime()

        screen = Screen.PLAY
        clearScreens()
        val v = PlayView(this)
        v.listener = this
        v.engine = eng
        v.songTitle = track.title
        v.approachMs = APPROACH_MS.toFloat()
        v.nowMs = 0L
        playView = v
        setRoot(v)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        scheduleFrame()

        val mp = MediaPlayer()
        try {
            @Suppress("DEPRECATION")
            mp.setAudioStreamType(AudioManager.STREAM_MUSIC)
            mp.setDataSource(this, track.uri)
            mp.setOnCompletionListener {
                audioEnded = true
                mainHandler.post { if (screen == Screen.PLAY) finishSong() }
            }
            mp.setOnErrorListener { _, _, _ ->
                mainHandler.post { if (screen == Screen.PLAY) finishSong() }
                true
            }
            mp.setOnPreparedListener {
                if (screen == Screen.PLAY) {
                    it.start()
                    playerReady = true
                } else {
                    try {
                        it.release()
                    } catch (_: Throwable) {
                    }
                }
            }
            mp.prepareAsync()
            player = mp
        } catch (_: Throwable) {
            try {
                mp.release()
            } catch (_: Throwable) {
            }
            player = null
        }
    }

    private fun tickPlay() {
        val eng = engine ?: return
        val v = playView ?: return
        val now = if (playerReady && player != null) {
            player!!.currentPosition.toLong() + LEAD_IN_MS
        } else {
            SystemClock.elapsedRealtime() - fallbackStartMs + LEAD_IN_MS
        }
        eng.advance(now)
        v.nowMs = now
        if ((eng.finished && now > eng.lastNoteTime + 900L) || audioEnded) {
            finishSong()
        }
    }

    private fun finishSong() {
        if (finishing || screen != Screen.PLAY) return
        finishing = true
        val eng = engine
        releasePlayer()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val score = eng?.score ?: 0
        val (best, isNew) = store?.submit(score) ?: (score to false)
        val res = RunResult(
            score = score,
            best = best,
            isNewBest = isNew && score > 0,
            perfects = eng?.perfects ?: 0,
            goods = eng?.goods ?: 0,
            misses = eng?.misses ?: 0,
            maxCombo = eng?.maxCombo ?: 0,
            songTitle = currentTrack?.title ?: "Unknown song"
        )
        showResult(res)
    }

    private fun showResult(res: RunResult) {
        screen = Screen.RESULT
        clearScreens()
        val v = ResultView(this)
        v.listener = this
        v.result = res
        resultView = v
        setRoot(v)
        scheduleFrame()
    }

    private fun releasePlayer() {
        val mp = player
        player = null
        playerReady = false
        if (mp != null) {
            try {
                mp.setOnCompletionListener(null)
                mp.setOnErrorListener(null)
                mp.setOnPreparedListener(null)
                mp.stop()
            } catch (_: Throwable) {
            }
            try {
                mp.release()
            } catch (_: Throwable) {
            }
        }
    }

    // ---------- Listeners ----------

    override fun onPlayTapped() {
        if (hasAudioPermission()) {
            openPicker()
        } else {
            requestPermissions(arrayOf(audioPermission()), REQ_AUDIO)
        }
    }

    override fun onTrackPicked(index: Int) {
        val track = tracks.getOrNull(index) ?: return
        startSong(track)
    }

    override fun onBackTapped() {
        showHome()
    }

    override fun onRetryTapped() {
        if (!hasAudioPermission()) {
            requestPermissions(arrayOf(audioPermission()), REQ_AUDIO)
        } else {
            tracks = AudioRepository.loadTracks(this)
            pickerView?.permissionDenied = false
            pickerView?.tracks = tracks
        }
    }

    override fun onPlayAgainTapped() {
        val track = currentTrack
        if (track != null) startSong(track) else showHome()
    }

    override fun onHomeTapped() {
        showHome()
    }

    override fun onExitTapped() {
        finishSong()
    }

    // ---------- Permissions and lifecycle ----------

    private fun audioPermission(): String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

    private fun hasAudioPermission(): Boolean =
        checkSelfPermission(audioPermission()) == PackageManager.PERMISSION_GRANTED

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_AUDIO) {
            openPicker()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when (screen) {
            Screen.PLAY -> finishSong()
            Screen.PICKER, Screen.RESULT -> showHome()
            else -> {}
        }
    }

    override fun onPause() {
        super.onPause()
        if (screen == Screen.PLAY) finishSong()
    }

    override fun onDestroy() {
        releasePlayer()
        super.onDestroy()
    }

    private companion object {
        const val REQ_AUDIO = 101
        const val LEAD_IN_MS = 1500L
        const val APPROACH_MS = 1500L
    }
}
