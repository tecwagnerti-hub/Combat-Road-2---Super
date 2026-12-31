package com.example.desktop

import com.example.showroom.engine.model.ShowroomCarId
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
 * OpenAL + stb_vorbis audio engine for Windows desktop.
 * Reuses ALL .ogg SFX, distinct per-car engine loops, and looping .ogg music tracks from app/src/main/res/raw/.
 * Fails gracefully if no audio output device is available.
 */
class DesktopAudioEngine {
    private var device: Long = 0L
    private var context: Long = 0L
    private var ready = false

    private val engineBuffers = HashMap<String, Int>()
    private val musicBuffers = HashMap<String, Int>()
    private var currentEngineRes: String = ""
    private var currentMusicRes: String = ""

    private var bufScreech = 0
    private var bufScrape = 0
    private var bufNitro = 0
    private var bufCollision = 0
    private var bufShift = 0
    private var bufBeep = 0
    private var bufGo = 0

    private var srcEngine = 0
    private var srcScreech = 0
    private var srcScrape = 0
    private var srcMusic = 0
    private var srcSfx = 0

    private var musicEnabled = true
    private var musicVolume = 0.68f
    private var engineBasePitch = 1.0f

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

            bufScreech = loadOggResource("/sfx_tire_screech.ogg")
            bufScrape = loadOggResource("/sfx_scrape_loop.ogg")
            bufNitro = loadOggResource("/sfx_nitro.ogg")
            bufCollision = loadOggResource("/sfx_collision.ogg")
            bufShift = loadOggResource("/sfx_shift.ogg")
            bufBeep = loadOggResource("/sfx_countdown_beep.ogg")
            bufGo = loadOggResource("/sfx_countdown_go.ogg")

            srcEngine = AL10.alGenSources()
            srcScreech = AL10.alGenSources()
            srcScrape = AL10.alGenSources()
            srcMusic = AL10.alGenSources()
            srcSfx = AL10.alGenSources()

            if (bufScreech != 0) {
                AL10.alSourcei(srcScreech, AL10.AL_BUFFER, bufScreech)
                AL10.alSourcei(srcScreech, AL10.AL_LOOPING, AL10.AL_TRUE)
                AL10.alSourcef(srcScreech, AL10.AL_GAIN, 0f)
            }
            if (bufScrape != 0) {
                AL10.alSourcei(srcScrape, AL10.AL_BUFFER, bufScrape)
                AL10.alSourcei(srcScrape, AL10.AL_LOOPING, AL10.AL_TRUE)
                AL10.alSourcef(srcScrape, AL10.AL_GAIN, 0f)
            }
            ready = true
        } catch (_: Throwable) {
            release()
        }
    }

    fun selectVehicleEngine(carId: ShowroomCarId) {
        if (!ready) start()
        if (!ready) return
        val res = when (carId) {
            ShowroomCarId.AVENTADOR_SVJ, ShowroomCarId.VULCAN_GT3 -> "/sfx_eng_v12.ogg"
            ShowroomCarId.KORSEN_V10_LM -> "/sfx_eng_v10.ogg"
            ShowroomCarId.PORSCHA_911_RS -> "/sfx_eng_v8_flat.ogg"
            ShowroomCarId.MONZA_RS, ShowroomCarId.FERATTI_488_GTX -> "/sfx_eng_v8_flat.ogg"
            ShowroomCarId.TITAN_V8, ShowroomCarId.JAGUARD_FTYPE_R -> "/sfx_eng_v8_muscle.ogg"
            ShowroomCarId.FORD_GT_2017 -> "/sfx_eng_v6_turbo.ogg"
            ShowroomCarId.FERATTI_250_GTR, ShowroomCarId.MERCEDEZ_300_SLX, ShowroomCarId.BMV_507_ROADSTER -> "/sfx_eng_classic.ogg"
        }
        engineBasePitch = when (carId) {
            ShowroomCarId.AVENTADOR_SVJ -> 1.06f
            ShowroomCarId.VULCAN_GT3 -> 1.14f
            ShowroomCarId.KORSEN_V10_LM -> 1.04f
            ShowroomCarId.PORSCHA_911_RS -> 0.86f
            ShowroomCarId.MONZA_RS -> 0.98f
            ShowroomCarId.FERATTI_488_GTX -> 1.08f
            ShowroomCarId.TITAN_V8 -> 0.88f
            ShowroomCarId.JAGUARD_FTYPE_R -> 0.96f
            ShowroomCarId.FORD_GT_2017 -> 0.86f
            ShowroomCarId.FERATTI_250_GTR -> 1.10f
            ShowroomCarId.MERCEDEZ_300_SLX -> 0.95f
            ShowroomCarId.BMV_507_ROADSTER -> 0.86f
        }
        try {
            val buf = engineBuffers.getOrPut(res) { loadOggResource(res) }
            if (buf != 0 && res != currentEngineRes && srcEngine != 0) {
                AL10.alSourceStop(srcEngine)
                AL10.alSourcei(srcEngine, AL10.AL_BUFFER, buf)
                AL10.alSourcei(srcEngine, AL10.AL_LOOPING, AL10.AL_TRUE)
                AL10.alSourcef(srcEngine, AL10.AL_GAIN, 0.09f)
                AL10.alSourcef(srcEngine, AL10.AL_PITCH, engineBasePitch)
                if (!isPaused) AL10.alSourcePlay(srcEngine)
                currentEngineRes = res
            }
        } catch (_: Throwable) {
        }
    }

    fun playMusic(resourcePath: String) {
        if (!ready) start()
        if (!ready || srcMusic == 0) return
        try {
            val buf = musicBuffers.getOrPut(resourcePath) { loadOggResource(resourcePath) }
            if (buf == 0) return
            if (resourcePath != currentMusicRes) {
                AL10.alSourceStop(srcMusic)
                AL10.alSourcei(srcMusic, AL10.AL_BUFFER, buf)
                AL10.alSourcei(srcMusic, AL10.AL_LOOPING, AL10.AL_TRUE)
                currentMusicRes = resourcePath
            }
            AL10.alSourcef(srcMusic, AL10.AL_GAIN, if (musicEnabled && !isPaused) musicVolume else 0f)
            if (musicEnabled && !isPaused && AL10.alGetSourcei(srcMusic, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                AL10.alSourcePlay(srcMusic)
            }
        } catch (_: Throwable) {
        }
    }

    fun playMenuMusic() = playMusic("/music_menu.ogg")

    fun playRaceMusic(trackId: String, isCombatMode: Boolean) {
        val path = when {
            isCombatMode -> "/music_race_hyper.ogg"
            trackId == "silverstone_metro_loop" || trackId == "monaco" -> "/music_race_night.ogg"
            trackId == "monza" || trackId == "interlagos" || trackId == "suzuka" || trackId == "sepang" -> "/music_race_classic.ogg"
            else -> "/music_race_gp.ogg"
        }
        playMusic(path)
    }

    fun toggleMusic(): Boolean {
        musicEnabled = !musicEnabled
        if (ready && srcMusic != 0) {
            try {
                AL10.alSourcef(srcMusic, AL10.AL_GAIN, if (musicEnabled && !isPaused) musicVolume else 0f)
                if (musicEnabled && !isPaused && AL10.alGetSourcei(srcMusic, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                    AL10.alSourcePlay(srcMusic)
                }
            } catch (_: Throwable) {
            }
        }
        return musicEnabled
    }

    fun stopEngineAndLoops() {
        if (!ready) return
        try {
            if (srcEngine != 0) AL10.alSourceStop(srcEngine)
            if (srcScreech != 0) AL10.alSourceStop(srcScreech)
            if (srcScrape != 0) AL10.alSourceStop(srcScrape)
        } catch (_: Throwable) {
        }
    }

    fun update(
        snapshot: RaceHudSnapshot,
        shiftSeq: Int,
        collisionSeq: Int,
        collisionIntensity: Float,
        scrapeIntensity: Float = 0f
    ) {
        if (!ready || isPaused) return
        try {
            val rpm = snapshot.rpmNormalized.coerceIn(0.12f, 1.0f)
            val pitch = (engineBasePitch * (0.58f + rpm * 1.18f + if (snapshot.nitroActive) 0.14f else 0f)).coerceIn(0.50f, 2.0f)
            val vol = (0.08f + rpm * 0.14f + if (snapshot.nitroActive) 0.04f else 0f).coerceIn(0.06f, 0.28f)

            if (srcEngine != 0 && currentEngineRes.isNotEmpty()) {
                if (AL10.alGetSourcei(srcEngine, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                    AL10.alSourcePlay(srcEngine)
                }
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
                val hitVol = collisionIntensity.coerceIn(0.28f, 0.88f)
                playOneShot(bufCollision, hitVol, 0.88f + (1f - hitVol) * 0.22f)
            }

            // Dedicated continuous metallic scrape loop (distinct from impact thud!)
            if (srcScrape != 0 && bufScrape != 0) {
                if (scrapeIntensity > 0.12f && snapshot.isRaceStarted && !snapshot.isCrashing) {
                    val sVol = (scrapeIntensity * 0.42f).coerceIn(0.10f, 0.52f)
                    AL10.alSourcef(srcScrape, AL10.AL_GAIN, sVol)
                    AL10.alSourcef(srcScrape, AL10.AL_PITCH, (0.94f + scrapeIntensity * 0.26f).coerceIn(0.85f, 1.32f))
                    if (AL10.alGetSourcei(srcScrape, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                        AL10.alSourcePlay(srcScrape)
                    }
                } else if (AL10.alGetSourcei(srcScrape, AL10.AL_SOURCE_STATE) == AL10.AL_PLAYING) {
                    AL10.alSourceStop(srcScrape)
                }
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
                if (srcScrape != 0) AL10.alSourceStop(srcScrape)
                if (srcMusic != 0) AL10.alSourcef(srcMusic, AL10.AL_GAIN, 0f)
            } else {
                if (srcMusic != 0 && musicEnabled) AL10.alSourcef(srcMusic, AL10.AL_GAIN, musicVolume)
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
                if (srcScrape != 0) AL10.alDeleteSources(srcScrape)
                if (srcMusic != 0) AL10.alDeleteSources(srcMusic)
                if (srcSfx != 0) AL10.alDeleteSources(srcSfx)
                for (b in engineBuffers.values) if (b != 0) AL10.alDeleteBuffers(b)
                for (b in musicBuffers.values) if (b != 0) AL10.alDeleteBuffers(b)
                val bufs = intArrayOf(bufScreech, bufScrape, bufNitro, bufCollision, bufShift, bufBeep, bufGo)
                for (b in bufs) if (b != 0) AL10.alDeleteBuffers(b)
            } catch (_: Throwable) {
            }
        }
        engineBuffers.clear()
        musicBuffers.clear()
        srcEngine = 0; srcScreech = 0; srcScrape = 0; srcMusic = 0; srcSfx = 0
        bufScreech = 0; bufScrape = 0; bufNitro = 0; bufCollision = 0; bufShift = 0; bufBeep = 0; bufGo = 0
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
