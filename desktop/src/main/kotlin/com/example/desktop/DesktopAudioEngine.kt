package com.example.desktop

import com.example.showroom.engine.race.RaceHudSnapshot
import org.lwjgl.BufferUtils
import org.lwjgl.openal.AL
import org.lwjgl.openal.AL10
import org.lwjgl.openal.ALC
import org.lwjgl.openal.ALC10
import org.lwjgl.stb.STBVorbis
import org.lwjgl.system.MemoryStack
import org.lwjgl.system.libc.LibCStdlib
import java.nio.ByteBuffer
import kotlin.math.abs

/**
 * Lightweight OpenAL + stb_vorbis audio engine for Windows desktop.
 * Reuses the exact 7 .ogg SFX assets bundled from app/src/main/res/raw/.
 * Fails gracefully if no audio output device is available.
 */
class DesktopAudioEngine {
    private var device: Long = 0L
    private var context: Long = 0L
    private var ready = false

    private var bufEngine = 0
    private var bufScreech = 0
    private var bufNitro = 0
    private var bufCollision = 0
    private var bufShift = 0
    private var bufBeep = 0
    private var bufGo = 0

    private var srcEngine = 0
    private var srcScreech = 0
    private var srcSfx = 0

    private var lastShiftSeq = 0
    private var lastCollisionSeq = 0
    private var lastCountdownLights = 6
    private var wasNitroActive = false
    private var lastAppliedPitch = -1f
    private var lastAppliedVol = -1f
    private var isPaused = false

    fun start() {
        if (ready) return
        try {
            val defaultDeviceName = ALC10.alcGetString(0L, ALC10.ALC_DEFAULT_DEVICE_SPECIFIER)
            device = ALC10.alcOpenDevice(defaultDeviceName)
            if (device == 0L) return

            context = ALC10.alcCreateContext(device, null as IntArray?)
            if (context == 0L) {
                ALC10.alcCloseDevice(device)
                device = 0L
                return
            }
            ALC10.alcMakeContextCurrent(context)
            val alcCaps = ALC.createCapabilities(device)
            AL.createCapabilities(alcCaps)

            bufEngine = loadOggResource("/sfx_engine_loop.ogg")
            bufScreech = loadOggResource("/sfx_tire_screech.ogg")
            bufNitro = loadOggResource("/sfx_nitro.ogg")
            bufCollision = loadOggResource("/sfx_collision.ogg")
            bufShift = loadOggResource("/sfx_shift.ogg")
            bufBeep = loadOggResource("/sfx_countdown_beep.ogg")
            bufGo = loadOggResource("/sfx_countdown_go.ogg")

            srcEngine = AL10.alGenSources()
            srcScreech = AL10.alGenSources()
            srcSfx = AL10.alGenSources()

            if (bufEngine != 0) {
                AL10.alSourcei(srcEngine, AL10.AL_BUFFER, bufEngine)
                AL10.alSourcei(srcEngine, AL10.AL_LOOPING, AL10.AL_TRUE)
                AL10.alSourcef(srcEngine, AL10.AL_GAIN, 0.22f)
                AL10.alSourcePlay(srcEngine)
            }
            if (bufScreech != 0) {
                AL10.alSourcei(srcScreech, AL10.AL_BUFFER, bufScreech)
                AL10.alSourcei(srcScreech, AL10.AL_LOOPING, AL10.AL_TRUE)
                AL10.alSourcef(srcScreech, AL10.AL_GAIN, 0f)
            }
            ready = true
        } catch (_: Throwable) {
            release()
        }
    }

    fun update(snapshot: RaceHudSnapshot, shiftSeq: Int, collisionSeq: Int, collisionIntensity: Float) {
        if (!ready || isPaused) return
        try {
            val rpm = snapshot.rpmNormalized.coerceIn(0.12f, 1.0f)
            val pitch = (0.58f + rpm * 1.28f + if (snapshot.nitroActive) 0.14f else 0f).coerceIn(0.55f, 2.0f)
            val vol = (0.16f + rpm * 0.22f + if (snapshot.nitroActive) 0.08f else 0f).coerceIn(0.14f, 0.48f)

            if (srcEngine != 0 && bufEngine != 0) {
                if (abs(vol - lastAppliedVol) >= 0.02f) {
                    AL10.alSourcef(srcEngine, AL10.AL_GAIN, vol)
                    lastAppliedVol = vol
                }
                if (abs(pitch - lastAppliedPitch) >= 0.025f) {
                    AL10.alSourcef(srcEngine, AL10.AL_PITCH, pitch)
                    lastAppliedPitch = pitch
                }
            }

            if (!snapshot.isRaceStarted && snapshot.countdownLights != lastCountdownLights) {
                lastCountdownLights = snapshot.countdownLights
                if (snapshot.countdownLights in 1..4) playOneShot(bufBeep, 0.45f, 1.0f)
            }
            if (snapshot.isRaceStarted && lastCountdownLights != 0) {
                lastCountdownLights = 0
                playOneShot(bufGo, 0.58f, 1.0f)
            }

            if (shiftSeq != lastShiftSeq) {
                lastShiftSeq = shiftSeq
                if (snapshot.isRaceStarted) playOneShot(bufShift, 0.34f, 0.96f + rpm * 0.12f)
            }

            if (snapshot.nitroActive && !wasNitroActive) {
                playOneShot(bufNitro, 0.58f, 1.0f)
            }
            wasNitroActive = snapshot.nitroActive

            if (collisionSeq != lastCollisionSeq) {
                lastCollisionSeq = collisionSeq
                val hitVol = collisionIntensity.coerceIn(0.24f, 0.80f)
                playOneShot(bufCollision, hitVol, 0.92f + hitVol * 0.18f)
            }

            if (srcScreech != 0 && bufScreech != 0) {
                if (snapshot.isDrifting && snapshot.isRaceStarted) {
                    val sVol = 0.12f + (snapshot.speedKmh / 240f).coerceIn(0f, 1f) * 0.22f
                    AL10.alSourcef(srcScreech, AL10.AL_GAIN, sVol)
                    if (AL10.alGetSourcei(srcScreech, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                        AL10.alSourcePlay(srcScreech)
                    }
                } else if (AL10.alGetSourcei(srcScreech, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING) {
                    AL10.alSourceStop(srcScreech)
                }
            }
        } catch (_: Throwable) {
            // Keep gameplay smooth if audio state hiccups
        }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
        if (!ready) return
        try {
            if (paused) {
                if (srcEngine != 0) AL10.alSourcePause(srcEngine)
                if (srcScreech != 0) AL10.alSourceStop(srcScreech)
            } else {
                if (srcEngine != 0 && bufEngine != 0) AL10.alSourcePlay(srcEngine)
            }
        } catch (_: Throwable) {
        }
    }

    fun resetTracking() {
        lastShiftSeq = 0
        lastCollisionSeq = 0
        lastCountdownLights = 6
        wasNitroActive = false
    }

    fun release() {
        if (ready) {
            try {
                if (srcEngine != 0) AL10.alDeleteSources(srcEngine)
                if (srcScreech != 0) AL10.alDeleteSources(srcScreech)
                if (srcSfx != 0) AL10.alDeleteSources(srcSfx)
                val bufs = intArrayOf(bufEngine, bufScreech, bufNitro, bufCollision, bufShift, bufBeep, bufGo)
                for (b in bufs) if (b != 0) AL10.alDeleteBuffers(b)
            } catch (_: Throwable) {
            }
        }
        srcEngine = 0; srcScreech = 0; srcSfx = 0
        bufEngine = 0; bufScreech = 0; bufNitro = 0; bufCollision = 0; bufShift = 0; bufBeep = 0; bufGo = 0
        if (context != 0L) {
            ALC10.alcMakeContextCurrent(0L)
            ALC10.alcDestroyContext(context)
            context = 0L
        }
        if (device != 0L) {
            ALC10.alcCloseDevice(device)
            device = 0L
        }
        ready = false
    }

    private fun playOneShot(bufferId: Int, gain: Float, pitch: Float) {
        if (bufferId == 0 || srcSfx == 0) return
        AL10.alSourceStop(srcSfx)
        AL10.alSourcei(srcSfx, AL10.AL_BUFFER, bufferId)
        AL10.alSourcef(srcSfx, AL10.AL_GAIN, gain)
        AL10.alSourcef(srcSfx, AL10.AL_PITCH, pitch)
        AL10.alSourcePlay(srcSfx)
    }

    private fun loadOggResource(path: String): Int {
        val bytes = DesktopAudioEngine::class.java.getResourceAsStream(path)?.use { it.readBytes() } ?: return 0
        val vorbisData: ByteBuffer = BufferUtils.createByteBuffer(bytes.size)
        vorbisData.put(bytes)
        vorbisData.flip()

        MemoryStack.stackPush().use { stack ->
            val channelsBuf = stack.mallocInt(1)
            val sampleRateBuf = stack.mallocInt(1)
            val pcm = STBVorbis.stb_vorbis_decode_memory(vorbisData, channelsBuf, sampleRateBuf) ?: return 0
            try {
                val channels = channelsBuf.get(0)
                val sampleRate = sampleRateBuf.get(0)
                val format = when (channels) {
                    1 -> AL10.AL_FORMAT_MONO16
                    2 -> AL10.AL_FORMAT_STEREO16
                    else -> return 0
                }
                val alBuffer = AL10.alGenBuffers()
                AL10.alBufferData(alBuffer, format, pcm, sampleRate)
                return alBuffer
            } finally {
                LibCStdlib.free(pcm)
            }
        }
    }
}
