package com.example.showroom.engine.race

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.example.R
import com.example.showroom.engine.model.AudioSettings

/**
 * Lightweight looping .ogg background music player for the Main Menu/Showroom and every Race stage.
 * Automatically respects AudioSettings (soundEnabled, masterVolume, musicVolume) and lifecycle pause.
 */
class GameMusicPlayer(context: Context) {
    private val appContext = context.applicationContext
    private var mediaPlayer: MediaPlayer? = null
    private var currentResId: Int = 0
    private var isPaused: Boolean = false
    private var isReleased: Boolean = false
    private var audioSettings: AudioSettings = AudioSettings()

    fun applyAudioSettings(settings: AudioSettings) {
        audioSettings = settings
        updateVolume()
    }

    fun playMenuMusic() {
        playTrack(R.raw.music_menu)
    }

    fun playRaceMusic(trackId: String, isCombatMode: Boolean) {
        val resId = when {
            isCombatMode -> R.raw.music_race_hyper
            trackId == "silverstone_metro_loop" || trackId == "monaco" || trackId == "long_beach_docks" -> R.raw.music_race_night
            trackId == "monza" || trackId == "interlagos" || trackId == "suzuka" || trackId == "sepang" -> R.raw.music_race_classic
            else -> R.raw.music_race_gp
        }
        playTrack(resId)
    }

    fun playTrack(resId: Int) {
        if (isReleased) return
        if (currentResId == resId && mediaPlayer != null) {
            updateVolume()
            if (!isPaused && audioSettings.soundEnabled) {
                try {
                    if (mediaPlayer?.isPlaying == false) mediaPlayer?.start()
                } catch (_: Throwable) {
                }
            }
            return
        }
        stop()
        currentResId = resId
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            val afd = appContext.resources.openRawResourceFd(resId) ?: return
            afd.use {
                mp.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            mp.isLooping = true
            mp.setOnPreparedListener { prepared ->
                if (isReleased || prepared !== mediaPlayer) return@setOnPreparedListener
                updateVolume()
                if (!isPaused && audioSettings.soundEnabled) {
                    try {
                        prepared.start()
                    } catch (_: Throwable) {
                    }
                }
            }
            mp.setOnErrorListener { _, _, _ -> true }
            mediaPlayer = mp
            mp.prepareAsync()
        } catch (_: Throwable) {
            stop()
        }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
        val mp = mediaPlayer ?: return
        try {
            if (paused) {
                if (mp.isPlaying) mp.pause()
            } else if (audioSettings.soundEnabled) {
                updateVolume()
                if (!mp.isPlaying) mp.start()
            }
        } catch (_: Throwable) {
        }
    }

    private fun updateVolume() {
        val mp = mediaPlayer ?: return
        val vol = if (!audioSettings.soundEnabled) {
            0f
        } else {
            (audioSettings.masterVolume * audioSettings.musicVolume * 0.95f).coerceIn(0f, 1f)
        }
        try {
            mp.setVolume(vol, vol)
            if (vol <= 0.001f && mp.isPlaying) {
                mp.pause()
            } else if (vol > 0.001f && !isPaused && !mp.isPlaying) {
                mp.start()
            }
        } catch (_: Throwable) {
        }
    }

    fun stop() {
        val mp = mediaPlayer
        mediaPlayer = null
        currentResId = 0
        if (mp != null) {
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: Throwable) {
            }
            try {
                mp.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun release() {
        isReleased = true
        stop()
    }
}
