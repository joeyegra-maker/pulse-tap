package com.joeygra.pulsetap.data

import android.content.Context

/** Saves the best score on the phone. Works offline. */
class ScoreStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("pulse_tap", Context.MODE_PRIVATE)

    var bestScore: Int
        get() = prefs.getInt(KEY_BEST, 0)
        set(value) = prefs.edit().putInt(KEY_BEST, value).apply()

    var gamesPlayed: Int
        get() = prefs.getInt(KEY_GAMES, 0)
        set(value) = prefs.edit().putInt(KEY_GAMES, value).apply()

    /** Stores [score] if it beats the old best. Returns the best score and whether it is a new record. */
    fun submit(score: Int): Pair<Int, Boolean> {
        val old = bestScore
        gamesPlayed = gamesPlayed + 1
        val isNew = score > old
        if (isNew) bestScore = score
        return (if (isNew) score else old) to isNew
    }

    private companion object {
        const val KEY_BEST = "best_score"
        const val KEY_GAMES = "games_played"
    }
}
