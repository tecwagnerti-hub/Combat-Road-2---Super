package com.example.showroom.engine.race

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * 100% procedural Kotlin race audio mixer running on a dedicated high-priority audio thread.
 * Uses a SINGLE AudioTrack in MODE_STREAM with >= 3x minimum buffer size and lock-free
 * @Volatile parameter passing so frame-rate drops NEVER cut, stall, or pop the sound.
 */
class RaceAudioEngine(@Suppress("UNUSED_PARAMETER") context: Context) {

    // Lock-free @Volatile parameters written from the physics/GL thread, read by the mixer thread
    @Volatile private var vRpmNorm: Float = 0.15f
    @Volatile private var vThrottle: Float = 0.25f
    @Volatile private var vSpeedKmh: Float = 0f
    @Volatile private var vNitroActive: Boolean = false
    @Volatile private var vIsDrifting: Boolean = false
    @Volatile private var vIsRaceStarted: Boolean = false
    @Volatile private var vCountdownLights: Int = 5
    @Volatile private var vIsFinished: Boolean = false
    @Volatile private var vIsCrashing: Boolean = false
    @Volatile private var vCollisionSeq: Int = 0
    @Volatile private var vCollisionIntensity: Float = 0f
    @Volatile private var vGunshotSeq: Int = 0
    @Volatile private var vRepairSeq: Int = 0
    @Volatile private var vSoundEnabled: Boolean = true
    @Volatile private var vMasterVolume: Float = 0.85f
    @Volatile private var vEngineVolume: Float = 1.0f
    @Volatile private var vSfxVolume: Float = 0.90f

    @Volatile private var isPaused: Boolean = false
    @Volatile private var isReleased: Boolean = false
    @Volatile private var isStarted: Boolean = false
    @Volatile private var mixerThread: Thread? = null

    fun applyAudioSettings(settings: com.example.showroom.engine.model.AudioSettings) {
        vSoundEnabled = settings.soundEnabled
        vMasterVolume = settings.masterVolume.coerceIn(0f, 1f)
        vEngineVolume = settings.engineVolume.coerceIn(0f, 1f)
        vSfxVolume = settings.sfxVolume.coerceIn(0f, 1f)
    }

    fun start() {
        if (isStarted || isReleased) return
        isStarted = true

        val thread = Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
            runMixerLoop()
        }, "ProceduralAudioMixer").apply {
            isDaemon = true
        }
        mixerThread = thread
        thread.start()
    }

    fun update(
        snapshot: RaceHudSnapshot,
        @Suppress("UNUSED_PARAMETER") shiftSeq: Int,
        collisionSeq: Int,
        collisionIntensity: Float
    ) {
        if (isReleased) return
        // Pure lock-free @Volatile writes (zero synchronized blocks, zero allocations)
        val throttleEst = if (snapshot.nitroActive) {
            1.0f
        } else if (snapshot.isRaceStarted && snapshot.autoThrottle) {
            0.88f
        } else {
            (snapshot.rpmNormalized * 0.92f).coerceIn(0.18f, 1.0f)
        }

        vRpmNorm = snapshot.rpmNormalized.coerceIn(0.12f, 1.05f)
        vThrottle = throttleEst
        vSpeedKmh = snapshot.speedKmh.toFloat().coerceAtLeast(0f)
        vNitroActive = snapshot.nitroActive
        vIsDrifting = snapshot.isDrifting
        vIsRaceStarted = snapshot.isRaceStarted
        vCountdownLights = snapshot.countdownLights
        vIsFinished = snapshot.isFinished
        vIsCrashing = snapshot.isCrashing
        vCollisionIntensity = collisionIntensity.coerceIn(0f, 1f)
        // Publish sequence counters last so the mixer reads fresh intensity/state
        vCollisionSeq = collisionSeq
    }

    fun triggerGunshot(seq: Int) {
        if (!isReleased) {
            vGunshotSeq = seq
        }
    }

    fun triggerRepair(seq: Int) {
        if (!isReleased) {
            vRepairSeq = seq
        }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        isPaused = true
        val thread = mixerThread
        mixerThread = null
        thread?.interrupt()
    }

    private fun runMixerLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).let { if (it > 0) it else 4096 }

        // Ensure buffer is at least 3x minimum size to eliminate underruns during GC or CPU spikes
        val bufferSizeBytes = (minBufBytes * 3).coerceAtLeast(CHUNK_FRAMES * 2 * 4)

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val audioFormat = AudioFormat.Builder()
            .setSampleRate(SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(audioAttrs)
                .setAudioFormat(audioFormat)
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                return
            }

            if (!isPaused && !isReleased) {
                track.play()
            }

            val pcm = ShortArray(CHUNK_FRAMES)
            val invSr = 1.0 / SAMPLE_RATE.toDouble()
            val twoPi = 2.0 * PI

            // Oscillator phase accumulators
            var engPhase1 = 0.0
            var engPhase2 = 0.0
            var engSubPhase = 0.0
            var burblePhase = 0.0
            var nitroSubPhase = 0.0
            var tonePhase1 = 0.0
            var tonePhase2 = 0.0
            var impactPhase = 0.0
            var clangPhase = 0.0
            var gunPhase = 0.0
            var repairPhase1 = 0.0
            var repairPhase2 = 0.0

            // Fast deterministic white-noise PRNG (zero allocations)
            var rngState = 0x5A3C9E17

            // State-variable bandpass filter states (tire screech + nitro whoosh)
            var screechLp = 0.0f
            var screechBp = 0.0f
            var nitroLp = 0.0f
            var nitroBp = 0.0f
            var impactLp = 0.0f
            var gunLp = 0.0f
            var gunPrevWhite = 0.0f
            var repairLp = 0.0f

            // Smoothly interpolated parameters (prevents clicks, zipper noise, and sudden jumps)
            var sRpm = 0.16f
            var sThrottle = 0.25f
            var sSpeed = 0f
            var sEngineGain = 0.0f
            var sScreechGain = 0.0f
            var sNitroGain = 0.0f
            var sMasterGain = 0.0f

            // Event tracking
            var handledCollisionSeq = vCollisionSeq
            var handledGunshotSeq = vGunshotSeq
            var handledRepairSeq = vRepairSeq
            var handledCountdown = 6
            var goPlayed = false

            // One-shot envelope timers (in samples remaining)
            var colTimer = 0
            var colTotal = (SAMPLE_RATE * 0.24f).toInt()
            var colAmp = 0f

            var gunTimer = 0
            var gunTotal = (SAMPLE_RATE * 0.125f).toInt()

            var repairTimer = 0
            var repairTotal = (SAMPLE_RATE * 0.34f).toInt()

            var toneTimer = 0
            var toneTotal = (SAMPLE_RATE * 0.12f).toInt()
            var toneFreq1 = 560.0
            var toneFreq2 = 560.0
            var toneIsDual = false

            var trackPlaying = !isPaused && !isReleased

            while (!isReleased) {
                val pausedNow = isPaused
                if (pausedNow) {
                    if (trackPlaying) {
                        // Ramp smoothly down over one short chunk to avoid pause clicks
                        val fadeStep = sMasterGain / CHUNK_FRAMES
                        for (i in 0 until CHUNK_FRAMES) {
                            sMasterGain = (sMasterGain - fadeStep).coerceAtLeast(0f)
                            pcm[i] = 0
                        }
                        try {
                            track.pause()
                            track.flush()
                        } catch (_: Throwable) {
                        }
                        trackPlaying = false
                        sEngineGain = 0f
                        sScreechGain = 0f
                        sNitroGain = 0f
                    }
                    try {
                        Thread.sleep(20L)
                    } catch (_: InterruptedException) {
                        if (isReleased) break
                    }
                    continue
                }

                if (!trackPlaying) {
                    try {
                        track.play()
                        trackPlaying = true
                    } catch (_: Throwable) {
                        try {
                            Thread.sleep(20L)
                        } catch (_: InterruptedException) {
                            if (isReleased) break
                        }
                        continue
                    }
                }

                // Read latest @Volatile telemetry once per small 11.6 ms chunk (lock-free)
                val targetRpm = vRpmNorm
                val targetThrottle = vThrottle
                val targetSpeed = vSpeedKmh
                val nitroActive = vNitroActive
                val isDrifting = vIsDrifting
                val isRaceStarted = vIsRaceStarted
                val countdownLights = vCountdownLights
                val isFinished = vIsFinished
                val isCrashing = vIsCrashing
                val colSeq = vCollisionSeq
                val colIntensity = vCollisionIntensity
                val gunSeq = vGunshotSeq
                val repSeq = vRepairSeq

                // Trigger starting gantry countdown tones
                if (!isRaceStarted && countdownLights != handledCountdown) {
                    handledCountdown = countdownLights
                    if (countdownLights in 1..4) {
                        toneFreq1 = 560.0
                        toneFreq2 = 560.0
                        toneIsDual = false
                        toneTotal = (SAMPLE_RATE * 0.125f).toInt()
                        toneTimer = toneTotal
                        tonePhase1 = 0.0
                    }
                }
                if (isRaceStarted && !goPlayed) {
                    goPlayed = true
                    handledCountdown = 0
                    toneFreq1 = 880.0
                    toneFreq2 = 1108.73
                    toneIsDual = true
                    toneTotal = (SAMPLE_RATE * 0.34f).toInt()
                    toneTimer = toneTotal
                    tonePhase1 = 0.0
                    tonePhase2 = 0.0
                }
                // Reset go flag if a race restart resets countdown
                if (!isRaceStarted && countdownLights >= 4) {
                    goPlayed = false
                }

                // Trigger crisp procedural gunshot
                if (gunSeq != handledGunshotSeq) {
                    handledGunshotSeq = gunSeq
                    gunTotal = (SAMPLE_RATE * 0.13f).toInt()
                    gunTimer = gunTotal
                    gunPhase = 0.0
                    gunLp = 0f
                }

                // Trigger refreshing cooling repair chime & mist
                if (repSeq != handledRepairSeq) {
                    handledRepairSeq = repSeq
                    repairTotal = (SAMPLE_RATE * 0.34f).toInt()
                    repairTimer = repairTotal
                    repairPhase1 = 0.0
                    repairPhase2 = 0.0
                    repairLp = 0f
                }

                // Trigger metallic collision impact
                if (colSeq != handledCollisionSeq) {
                    handledCollisionSeq = colSeq
                    colAmp = colIntensity.coerceIn(0.28f, 0.95f)
                    colTotal = (SAMPLE_RATE * 0.25f).toInt()
                    colTimer = colTotal
                    impactPhase = 0.0
                    clangPhase = 0.0
                }

                val targetEngineGain = when {
                    isCrashing -> 0.14f
                    isFinished -> 0.18f
                    else -> (0.20f + targetRpm * 0.26f + targetThrottle * 0.10f).coerceIn(0.18f, 0.56f)
                }
                val targetScreechGain = if (isDrifting && isRaceStarted && !isCrashing && targetSpeed > 24f) {
                    (0.08f + (targetSpeed / 220f).coerceIn(0f, 1f) * 0.20f)
                } else {
                    0f
                }
                val targetNitroGain = if (nitroActive && isRaceStarted && !isCrashing) 0.34f else 0f
                val targetMasterGain = 0.88f

                // Precompute filter coefficients smoothly per chunk
                val speedNorm = (sSpeed / 280f).coerceIn(0f, 1f)
                val screechCut = (1580f + speedNorm * 720f).coerceIn(1300f, 2600f)
                val screechF = (2.0f * sin((PI * screechCut / SAMPLE_RATE)).toFloat()).coerceIn(0.05f, 0.72f)
                val screechQ = 0.22f

                val nitroCut = (520f + speedNorm * 680f + sNitroGain * 950f).coerceIn(380f, 2200f)
                val nitroF = (2.0f * sin((PI * nitroCut / SAMPLE_RATE)).toFloat()).coerceIn(0.04f, 0.65f)
                val nitroQ = 0.42f

                for (i in 0 until CHUNK_FRAMES) {
                    // Per-sample exponential smoothing (zipper-free frequency & volume transitions)
                    sRpm += (targetRpm - sRpm) * 0.0022f
                    sThrottle += (targetThrottle - sThrottle) * 0.0025f
                    sSpeed += (targetSpeed - sSpeed) * 0.0012f
                    sEngineGain += (targetEngineGain - sEngineGain) * 0.0020f
                    sScreechGain += (targetScreechGain - sScreechGain) * 0.0028f
                    sNitroGain += (targetNitroGain - sNitroGain) * 0.0032f
                    sMasterGain += (targetMasterGain - sMasterGain) * 0.0018f

                    // White noise in [-1, 1]
                    rngState = rngState xor (rngState shl 13)
                    rngState = rngState xor (rngState ushr 17)
                    rngState = rngState xor (rngState shl 5)
                    val white = ((rngState and 0xFFFF) / 32768f) - 1f

                    // 1. Harmonic sport/supercar engine synth
                    val baseFreq = 50.0 + (sRpm * 205.0) + (sNitroGain * 34.0)
                    engPhase1 += baseFreq * invSr
                    if (engPhase1 >= 1.0) engPhase1 -= 1.0
                    engPhase2 += (baseFreq * 1.0048) * invSr
                    if (engPhase2 >= 1.0) engPhase2 -= 1.0
                    engSubPhase += (baseFreq * 0.5) * invSr
                    if (engSubPhase >= 1.0) engSubPhase -= 1.0
                    burblePhase += (16.5 + sRpm * 14.0) * invSr
                    if (burblePhase >= 1.0) burblePhase -= 1.0

                    val p1 = engPhase1 * twoPi
                    val p2 = engPhase2 * twoPi
                    val sub = sin(engSubPhase * twoPi)
                    val h1 = sin(p1) * 0.52 + sin(p2) * 0.24
                    val h2 = sin(p1 * 2.0) * (0.28 + sThrottle * 0.16)
                    val h3 = sin(p1 * 3.0) * (0.14 + sRpm * 0.18)
                    val h4 = sin(p1 * 4.0) * (0.06 + sRpm * 0.12)
                    val burble = 0.88 + 0.12 * cos(burblePhase * twoPi)
                    val rawEng = ((sub * 0.30 + h1 + h2 + h3 + h4) * burble).toFloat()
                    // Warm exhaust saturation
                    val satEng = (rawEng * (1.15f + sThrottle * 0.55f)).let { it / (1f + abs(it) * 0.65f) }
                    var mix = satEng * sEngineGain * vEngineVolume
                    var sfxMix = 0f

                    // 2. Tire screech (SVF bandpass filtered noise)
                    if (sScreechGain > 0.002f) {
                        val screechHp = white - screechLp - screechQ * screechBp
                        screechBp += screechF * screechHp
                        screechLp += screechF * screechBp
                        sfxMix += screechBp * sScreechGain * 0.95f
                    }

                    // 3. Nitro turbine/jet whoosh + sub-bass surge
                    if (sNitroGain > 0.002f) {
                        nitroSubPhase += (74.0 + sRpm * 32.0) * invSr
                        if (nitroSubPhase >= 1.0) nitroSubPhase -= 1.0
                        val nitroHp = white - nitroLp - nitroQ * nitroBp
                        nitroBp += nitroF * nitroHp
                        nitroLp += nitroF * nitroBp
                        val nitroTone = sin(nitroSubPhase * twoPi).toFloat() * 0.35f
                        sfxMix += (nitroBp * 0.85f + nitroTone) * sNitroGain
                    }

                    // 4. Crisp procedural gunshot (sharp supersonic snap + punchy chamber thump + short echo tail)
                    if (gunTimer > 0) {
                        val prog = 1f - (gunTimer.toFloat() / gunTotal.toFloat())
                        val rem = 1f - prog
                        val snapEnv = rem * rem * rem * rem
                        val bodyEnv = rem * rem
                        val tailEnv = rem * rem * 0.45f
                        val thumpFreq = 225.0 - prog * 175.0
                        gunPhase += thumpFreq * invSr
                        if (gunPhase >= 1.0) gunPhase -= 1.0
                        val highCrack = (white - gunPrevWhite) * 0.65f
                        gunPrevWhite = white
                        gunLp += (white - gunLp) * (0.58f - prog * 0.40f)
                        val punch = sin(gunPhase * twoPi).toFloat() * 0.85f
                        val shotRaw = highCrack * snapEnv * 1.15f + (punch * bodyEnv + gunLp * (bodyEnv * 0.95f + tailEnv))
                        // Subtle aggressive muzzle saturation for crisp presence over the engine
                        val shotSat = shotRaw / (1f + abs(shotRaw) * 0.48f)
                        sfxMix += shotSat * 0.82f
                        gunTimer--
                    }

                    // 4b. Refreshing cool repair mist & harmonic shimmer
                    if (repairTimer > 0) {
                        val prog = 1f - (repairTimer.toFloat() / repairTotal.toFloat())
                        val attack = (prog / 0.09f).coerceIn(0f, 1f)
                        val decay = (1f - prog).let { it * it }
                        val env = attack * decay
                        val f1 = 493.88 + prog * 493.88 // B4 -> B5 airy lift
                        val f2 = 739.99 + prog * 587.33 // F#5 -> ~E6 sparkling fifth
                        repairPhase1 += f1 * invSr
                        if (repairPhase1 >= 1.0) repairPhase1 -= 1.0
                        repairPhase2 += f2 * invSr
                        if (repairPhase2 >= 1.0) repairPhase2 -= 1.0
                        // Soft cooling breeze hiss
                        repairLp += (white - repairLp) * 0.24f
                        val mist = (white - repairLp) * 0.36f * env
                        val chime = (sin(repairPhase1 * twoPi).toFloat() * 0.55f +
                            sin(repairPhase2 * twoPi).toFloat() * 0.32f) * env
                        sfxMix += (chime + mist) * 0.44f
                        repairTimer--
                    }

                    // 5. Metallic guardrail/car collision impact
                    if (colTimer > 0) {
                        val prog = 1f - (colTimer.toFloat() / colTotal.toFloat())
                        val env = (1f - prog).let { it * it }
                        val thudFreq = 128.0 - prog * 88.0
                        impactPhase += thudFreq * invSr
                        if (impactPhase >= 1.0) impactPhase -= 1.0
                        clangPhase += (390.0 + sin(impactPhase * twoPi) * 95.0) * invSr
                        if (clangPhase >= 1.0) clangPhase -= 1.0

                        // Low-pass filtered crunch noise
                        impactLp += (white - impactLp) * (0.48f - prog * 0.25f)
                        val thud = sin(impactPhase * twoPi).toFloat() * 0.72f
                        val clang = sin(clangPhase * twoPi).toFloat() * 0.24f * (1f - prog * 0.6f)
                        sfxMix += (thud + clang + impactLp * 0.78f) * env * colAmp * 0.75f
                        colTimer--
                    }

                    // 6. Countdown starting gantry beep / GO chord
                    if (toneTimer > 0) {
                        val prog = 1f - (toneTimer.toFloat() / toneTotal.toFloat())
                        val attack = (prog / 0.06f).coerceIn(0f, 1f)
                        val decay = (1f - prog).coerceIn(0f, 1f)
                        val env = attack * (if (toneIsDual) decay * decay else decay)
                        tonePhase1 += toneFreq1 * invSr
                        if (tonePhase1 >= 1.0) tonePhase1 -= 1.0
                        var tSample = sin(tonePhase1 * twoPi).toFloat() * 0.68f
                        if (toneIsDual) {
                            tonePhase2 += toneFreq2 * invSr
                            if (tonePhase2 >= 1.0) tonePhase2 -= 1.0
                            tSample += sin(tonePhase2 * twoPi).toFloat() * 0.44f
                        }
                        sfxMix += tSample * env * 0.42f
                        toneTimer--
                    }

                    // Master gain + user volume controls + soft limiter to prevent digital clipping
                    val userMaster = if (vSoundEnabled) vMasterVolume else 0f
                    val scaled = (mix + sfxMix * vSfxVolume) * sMasterGain * userMaster
                    val limited = scaled / (1f + abs(scaled) * 0.42f)
                    val sampleInt = (limited * 30500f).toInt().coerceIn(-32767, 32767)
                    pcm[i] = sampleInt.toShort()
                }

                // Blocking write keeps the dedicated thread naturally paced to hardware consumption
                try {
                    val written = track.write(pcm, 0, CHUNK_FRAMES)
                    if (written < 0) {
                        Thread.sleep(10L)
                    }
                } catch (_: Throwable) {
                    if (isReleased) break
                }
            }
        } catch (_: Throwable) {
            // Audio device unavailable or torn down cleanly
        } finally {
            try {
                track?.pause()
                track?.flush()
                track?.stop()
            } catch (_: Throwable) {
            }
            try {
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val CHUNK_FRAMES = 512 // ~11.6 ms low-latency chunks
    }
}
