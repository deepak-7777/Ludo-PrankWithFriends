package com.deepakdk.ludomaster

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.media.MediaPlayer
import com.deepakdk.ludomaster.R

@SuppressLint("StaticFieldLeak")
object MusicManager {
    private var mediaPlayer: MediaPlayer? = null
    private var currentActivity: Activity? = null
    private var isVideoPlaying = false
    private val gameActivities = setOf(
        "LudoPage",
        "LudoCompPage",
        "PrankPage",
        "SnakePage",
        "RushPage"
    )

    fun onActivityResumed(activity: Activity) {
        currentActivity = activity
        updateMusic(activity)
    }

    fun onActivityPaused(activity: Activity) {
        if (currentActivity === activity) {
            currentActivity = null
            pauseMusic()
        }
    }

    // Called whenever the Music ON/OFF setting changes.
    fun refresh(context: Context) {
        currentActivity?.let { activity ->
            updateMusic(activity)
        }
    }

    // Call when promo video starts.
    fun onVideoStarted() {
        isVideoPlaying = true
        pauseMusic()
    }

    // Call when promo video finishes or closes.
    fun onVideoFinished() {
        isVideoPlaying = false
        currentActivity?.let { activity ->
            updateMusic(activity)
        }
    }

    private fun updateMusic(activity: Activity) {

        val prefs = activity.getSharedPreferences(
            "game_settings",
            Context.MODE_PRIVATE
        )

        val musicEnabled = prefs.getBoolean("music_on", true)

        val isGameScreen =
            activity.javaClass.simpleName in gameActivities

        if (!musicEnabled || isGameScreen || isVideoPlaying) {
            pauseMusic()
            return
        }

        try {
            if (mediaPlayer == null) {
                mediaPlayer = MediaPlayer.create(
                    activity.applicationContext,
                    R.raw.ludo_bg_music
                )?.apply {
                    isLooping = true
                    setVolume(0.35f, 0.35f)
                }
            }

            mediaPlayer?.let {
                if (!it.isPlaying) {
                    it.start()
                }
            }

        } catch (e: Exception) {
            e.printStackTrace()
            releasePlayer()
        }
    }

    private fun pauseMusic() {
        try {
            mediaPlayer?.let {
                if (it.isPlaying) {
                    it.pause()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun releasePlayer() {
        try {
            mediaPlayer?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        }

        mediaPlayer = null
    }
}
