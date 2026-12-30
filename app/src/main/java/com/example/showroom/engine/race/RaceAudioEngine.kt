package com.example.showroom.engine.race

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.SoundPool
import com.example.R

/**
 * Pure Android OGG Vorbis audio engine for racing sound effects (res/raw/ OGG files):
 *  - Seamless RPM-modulated supercar engine loop (MediaPlayer + PlaybackParams)
 *  - Dynamic drift tire screech loop (SoundPool)
 *  - Nitro turbine boost whoosh, guardrail metallic impact, sequential shift pop,
 *    and 5-light start gantry countdown beeps.
 */
class RaceAudioEngine(private val context: Context) {

    private var enginePlayer: MediaPlayer? = null
    private var soundPool: SoundPool? = null

    private var screechSoundId = 0
    private var screechStreamId = 0
    private var nitroSoundId = 0
    private var collisionSoundId = 0
    private var shiftSoundId = 0
    private var beepSoundId = 0
    private var goSoundId = 0

    private var lastShiftSeq = 0
    private var lastCollisionSeq = 0
    private var lastCountdownLights = 6
    private var wasNitroActive = false
    private var isPaused = false
    private var isReleased = false
    private var isStarted = false

    fun start() {
        if (isStarted || isReleased) return
        isStarted = true

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attrs)
            .build().apply {
                screechSoundId = load(context, R.raw.sfx_tire_screech, 1)
                nitroSoundId = load(context, R.raw.sfx_nitro, 1)
                collisionSoundId = load(context, R.raw.sfx_collision, 1)
                shiftSoundId = load(context, R.raw.sfx_shift, 1)
                beepSoundId = load(context, R.raw.sfx_countdown_beep, 1)
                goSoundId = load(context, R.raw.sfx_countdown_go, 1)
            }

        var mp: MediaPlayer? = null
        try {
            mp = MediaPlayer()
            mp.setAudioAttributes(attrs)
            context.resources.openRawResourceFd(R.raw.sfx_engine_loop)?.use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                mp.isLooping = true
                mp.prepare()
                mp.setVolume(0.24f, 0.24f)
                mp.start()
                enginePlayer = mp
            } ?: run {
                mp.release()
            }
        } catch (_: Throwable) {
            try { mp?.release() } catch (_: Throwable) {}
            // Gracefully stay silent if device audio hardware is busy
        }
    }

    fun update(snapshot: RaceHudSnapshot, shiftSeq: Int, collisionSeq: Int, collisionIntensity: Float) {
        if (isReleased || !isStarted || isPaused) return

        // 1. Dynamic RPM-pitched engine loop
        val rpm = snapshot.rpmNormalized.coerceIn(0.12f, 1.0f)
        val pitch = (0.58f + rpm * 1.28f + if (snapshot.nitroActive) 0.14f else 0f).coerceIn(0.55f, 2.0f)
        val vol = (0.18f + rpm * 0.24f + if (snapshot.nitroActive) 0.08f else 0f).coerceIn(0.15f, 0.50f)
        enginePlayer?.let { mp ->
            try {
                if (!mp.isPlaying) mp.start()
                mp.setVolume(vol, vol)
                val params = PlaybackParams().setPitch(pitch).setSpeed(pitch)
                mp.playbackParams = params
            } catch (_: Throwable) {
                // Ignore transient AudioTrack state errors during pause/resume
            }
        }

        val sp = soundPool ?: return

        // 2. Countdown starting gantry lights beeps
        if (!snapshot.isRaceStarted && snapshot.countdownLights != lastCountdownLights) {
            lastCountdownLights = snapshot.countdownLights
            if (snapshot.countdownLights in 1..4) {
                sp.play(beepSoundId, 0.48f, 0.48f, 2, 0, 1.0f)
            }
        }
        if (snapshot.isRaceStarted && lastCountdownLights != 0) {
            lastCountdownLights = 0
            sp.play(goSoundId, 0.60f, 0.60f, 3, 0, 1.0f)
        }

        // 3. Gear upshift pop
        if (shiftSeq != lastShiftSeq) {
            lastShiftSeq = shiftSeq
            if (snapshot.isRaceStarted) {
                sp.play(shiftSoundId, 0.36f, 0.36f, 1, 0, 0.96f + (rpm * 0.12f))
            }
        }

        // 4. Nitro activation whoosh
        if (snapshot.nitroActive && !wasNitroActive) {
            sp.play(nitroSoundId, 0.62f, 0.62f, 3, 0, 1.0f)
        }
        wasNitroActive = snapshot.nitroActive

        // 5. Guardrail metallic impact
        if (collisionSeq != lastCollisionSeq) {
            lastCollisionSeq = collisionSeq
            val hitVol = collisionIntensity.coerceIn(0.25f, 0.85f)
            sp.play(collisionSoundId, hitVol, hitVol, 3, 0, 0.92f + hitVol * 0.18f)
        }

        // 6. Drift tire screech loop
        if (snapshot.isDrifting && snapshot.isRaceStarted) {
            val sVol = (0.14f + (snapshot.speedKmh / 240f).coerceIn(0f, 1f) * 0.24f)
            if (screechStreamId == 0) {
                screechStreamId = sp.play(screechSoundId, sVol, sVol, 1, -1, 1.0f)
            } else {
                sp.setVolume(screechStreamId, sVol, sVol)
            }
        } else if (screechStreamId != 0) {
            sp.stop(screechStreamId)
            screechStreamId = 0
        }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
        if (paused) {
            try {
                enginePlayer?.pause()
            } catch (_: Throwable) {}
            if (screechStreamId != 0) {
                soundPool?.stop(screechStreamId)
                screechStreamId = 0
            }
        } else if (isStarted && !isReleased) {
            try {
                enginePlayer?.start()
            } catch (_: Throwable) {}
        }
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        try {
            enginePlayer?.stop()
            enginePlayer?.release()
        } catch (_: Throwable) {}
        enginePlayer = null
        try {
            soundPool?.release()
        } catch (_: Throwable) {}
        soundPool = null
    }
}
