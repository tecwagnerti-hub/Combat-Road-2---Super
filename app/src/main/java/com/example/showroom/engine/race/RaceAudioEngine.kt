package com.example.showroom.engine.race

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.SoundPool
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import com.example.R
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * Pure Android OGG Vorbis audio engine executing ALL MediaPlayer/SoundPool binder IPC
 * on a dedicated background HandlerThread so the OpenGL render thread NEVER stalls.
 */
class RaceAudioEngine(private val context: Context) {

    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null

    private var enginePlayer: MediaPlayer? = null
    private var soundPool: SoundPool? = null
    private var reusableParams: PlaybackParams? = null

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
    private var lastAppliedPitch = -1f
    private var lastAppliedVol = -1f
    private var lastParamUpdateMs = 0L
    private var lastScreechVol = -1f

    @Volatile private var isPaused = false
    @Volatile private var isReleased = false
    @Volatile private var isStarted = false

    // Coalesced lock-free snapshot passed from GL thread -> audio worker thread (zero GL allocations)
    private val updateLock = Any()
    private var pRpmNorm = 0.15f
    private var pNitroActive = false
    private var pIsRaceStarted = false
    private var pCountdownLights = 5
    private var pIsDrifting = false
    private var pSpeedKmh = 0
    private var pShiftSeq = 0
    private var pCollisionSeq = 0
    private var pCollisionIntensity = 0f
    private val dispatchQueued = AtomicBoolean(false)

    private val applyAudioRunnable = Runnable {
        dispatchQueued.set(false)
        if (isReleased || !isStarted || isPaused) return@Runnable

        val rpmNorm: Float
        val nitroActive: Boolean
        val isRaceStarted: Boolean
        val countdownLights: Int
        val isDrifting: Boolean
        val speedKmh: Int
        val shiftSeq: Int
        val collisionSeq: Int
        val collisionIntensity: Float
        synchronized(updateLock) {
            rpmNorm = pRpmNorm
            nitroActive = pNitroActive
            isRaceStarted = pIsRaceStarted
            countdownLights = pCountdownLights
            isDrifting = pIsDrifting
            speedKmh = pSpeedKmh
            shiftSeq = pShiftSeq
            collisionSeq = pCollisionSeq
            collisionIntensity = pCollisionIntensity
        }

        // 1. Dynamic RPM-pitched engine loop (throttled & delta-gated to avoid blocking AudioFlinger)
        val rpm = rpmNorm.coerceIn(0.12f, 1.0f)
        val pitch = (0.58f + rpm * 1.28f + if (nitroActive) 0.14f else 0f).coerceIn(0.55f, 2.0f)
        val vol = (0.18f + rpm * 0.24f + if (nitroActive) 0.08f else 0f).coerceIn(0.15f, 0.50f)
        val nowMs = SystemClock.uptimeMillis()

        enginePlayer?.let { mp ->
            try {
                if (abs(vol - lastAppliedVol) >= 0.025f) {
                    mp.setVolume(vol, vol)
                    lastAppliedVol = vol
                }
                if (abs(pitch - lastAppliedPitch) >= 0.035f && nowMs - lastParamUpdateMs >= 110L) {
                    val params = reusableParams ?: PlaybackParams().also { reusableParams = it }
                    params.setPitch(pitch).setSpeed(pitch)
                    mp.playbackParams = params
                    lastAppliedPitch = pitch
                    lastParamUpdateMs = nowMs
                }
            } catch (_: Throwable) {
                // Ignore transient AudioTrack state errors during pause/resume
            }
        }

        val sp = soundPool ?: return@Runnable

        // 2. Countdown starting gantry lights beeps
        if (!isRaceStarted && countdownLights != lastCountdownLights) {
            lastCountdownLights = countdownLights
            if (countdownLights in 1..4) {
                sp.play(beepSoundId, 0.48f, 0.48f, 2, 0, 1.0f)
            }
        }
        if (isRaceStarted && lastCountdownLights != 0) {
            lastCountdownLights = 0
            sp.play(goSoundId, 0.60f, 0.60f, 3, 0, 1.0f)
        }

        // 3. Gear upshift pop
        if (shiftSeq != lastShiftSeq) {
            lastShiftSeq = shiftSeq
            if (isRaceStarted) {
                sp.play(shiftSoundId, 0.36f, 0.36f, 1, 0, 0.96f + (rpm * 0.12f))
            }
        }

        // 4. Nitro activation whoosh
        if (nitroActive && !wasNitroActive) {
            sp.play(nitroSoundId, 0.62f, 0.62f, 3, 0, 1.0f)
        }
        wasNitroActive = nitroActive

        // 5. Guardrail metallic impact
        if (collisionSeq != lastCollisionSeq) {
            lastCollisionSeq = collisionSeq
            val hitVol = collisionIntensity.coerceIn(0.25f, 0.85f)
            sp.play(collisionSoundId, hitVol, hitVol, 3, 0, 0.92f + hitVol * 0.18f)
        }

        // 6. Drift tire screech loop
        if (isDrifting && isRaceStarted) {
            val sVol = (0.14f + (speedKmh / 240f).coerceIn(0f, 1f) * 0.24f)
            if (screechStreamId == 0) {
                screechStreamId = sp.play(screechSoundId, sVol, sVol, 1, -1, 1.0f)
                lastScreechVol = sVol
            } else if (abs(sVol - lastScreechVol) >= 0.03f) {
                sp.setVolume(screechStreamId, sVol, sVol)
                lastScreechVol = sVol
            }
        } else if (screechStreamId != 0) {
            sp.stop(screechStreamId)
            screechStreamId = 0
            lastScreechVol = -1f
        }
    }

    fun start() {
        if (isStarted || isReleased) return
        isStarted = true

        val thread = HandlerThread("RaceAudioWorker", Process.THREAD_PRIORITY_AUDIO)
        thread.start()
        workerThread = thread
        val handler = Handler(thread.looper)
        workerHandler = handler

        handler.post {
            if (isReleased) return@post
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
                    lastAppliedVol = 0.24f
                    if (!isPaused && !isReleased) {
                        mp.start()
                    }
                    enginePlayer = mp
                } ?: run {
                    mp.release()
                }
            } catch (_: Throwable) {
                try { mp?.release() } catch (_: Throwable) {}
            }
        }
    }

    fun update(snapshot: RaceHudSnapshot, shiftSeq: Int, collisionSeq: Int, collisionIntensity: Float) {
        if (isReleased || !isStarted || isPaused) return
        val handler = workerHandler ?: return
        synchronized(updateLock) {
            pRpmNorm = snapshot.rpmNormalized
            pNitroActive = snapshot.nitroActive
            pIsRaceStarted = snapshot.isRaceStarted
            pCountdownLights = snapshot.countdownLights
            pIsDrifting = snapshot.isDrifting
            pSpeedKmh = snapshot.speedKmh
            pShiftSeq = shiftSeq
            pCollisionSeq = collisionSeq
            pCollisionIntensity = collisionIntensity
        }
        if (dispatchQueued.compareAndSet(false, true)) {
            handler.post(applyAudioRunnable)
        }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
        workerHandler?.post {
            if (isReleased) return@post
            if (paused) {
                try {
                    enginePlayer?.pause()
                } catch (_: Throwable) {}
                if (screechStreamId != 0) {
                    soundPool?.stop(screechStreamId)
                    screechStreamId = 0
                    lastScreechVol = -1f
                }
            } else if (isStarted) {
                try {
                    enginePlayer?.start()
                } catch (_: Throwable) {}
            }
        }
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        val handler = workerHandler
        val thread = workerThread
        workerHandler = null
        workerThread = null
        if (handler != null) {
            handler.removeCallbacksAndMessages(null)
            handler.post {
                try {
                    enginePlayer?.stop()
                    enginePlayer?.release()
                } catch (_: Throwable) {}
                enginePlayer = null
                reusableParams = null
                try {
                    soundPool?.release()
                } catch (_: Throwable) {}
                soundPool = null
                thread?.quitSafely()
            }
        } else {
            thread?.quitSafely()
        }
    }
}
