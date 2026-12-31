package com.example.showroom.engine.race

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import com.example.R
import com.example.showroom.engine.model.AudioSettings
import com.example.showroom.engine.model.ShowroomCarId
import kotlin.math.abs

/**
 * Sample-accurate .ogg audio engine powered by Android SoundPool.
 * - Distinct .ogg engine voice per ShowroomCarId (V12, V10, Flat-6, V8 Flatplane, V8 Muscle, V6 Turbo, Classic)
 * - Strictly separates one-shot heavy impact thud (sfx_collision.ogg) from continuous metallic scrape loop (sfx_scrape_loop.ogg)
 * - Plays crisp .ogg SFX for shift, nitro, tire screech, and countdown lights
 * - Never blocks the GL/physics thread
 */
class RaceAudioEngine(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var soundPool: SoundPool? = null
    private var engineSoundId: Int = 0
    private var engineStreamId: Int = 0
    private var scrapeSoundId: Int = 0
    private var scrapeStreamId: Int = 0
    private var screechSoundId: Int = 0
    private var screechStreamId: Int = 0
    private var collisionSoundId: Int = 0
    private var shiftSoundId: Int = 0
    private var nitroSoundId: Int = 0
    private var beepSoundId: Int = 0
    private var goSoundId: Int = 0

    @Volatile private var enginePitchBase: Float = 1.0f
    @Volatile private var carId: ShowroomCarId = ShowroomCarId.FORD_GT_2017
    @Volatile private var vSoundEnabled: Boolean = true
    @Volatile private var vMasterVolume: Float = 0.85f
    @Volatile private var vEngineVolume: Float = 1.0f
    @Volatile private var vSfxVolume: Float = 0.90f
    @Volatile private var isPaused: Boolean = false
    @Volatile private var isReleased: Boolean = false
    @Volatile private var isStarted: Boolean = false
    @Volatile private var scrapeIntensityTarget: Float = 0f

    private var lastShiftSeq: Int = 0
    private var lastCollisionSeq: Int = 0
    private var lastGunshotSeq: Int = 0
    private var lastRepairSeq: Int = 0
    private var lastCountdownLights: Int = 6
    private var wasNitroActive: Boolean = false
    private var lastEngVol: Float = -1f
    private var lastEngRate: Float = -1f
    private var lastScrapeVol: Float = -1f
    private var lastScreechVol: Float = -1f

    fun configureVehicle(id: ShowroomCarId) {
        carId = id
        enginePitchBase = engineBasePitchForCar(id)
    }

    fun applyAudioSettings(settings: AudioSettings) {
        vSoundEnabled = settings.soundEnabled
        vMasterVolume = settings.masterVolume.coerceIn(0f, 1f)
        vEngineVolume = settings.engineVolume.coerceIn(0f, 1f)
        vSfxVolume = settings.sfxVolume.coerceIn(0f, 1f)
        if (!vSoundEnabled) {
            stopLoops()
        }
    }

    fun start() {
        if (isStarted || isReleased) return
        isStarted = true
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val pool = SoundPool.Builder()
            .setMaxStreams(10)
            .setAudioAttributes(attrs)
            .build()
        soundPool = pool

        val loadedIds = HashSet<Int>()
        pool.setOnLoadCompleteListener { sp, sampleId, status ->
            if (status != 0 || isReleased) return@setOnLoadCompleteListener
            loadedIds.add(sampleId)
            if (sampleId == engineSoundId && !isPaused && vSoundEnabled && engineStreamId == 0) {
                engineStreamId = sp.play(engineSoundId, 0.08f, 0.08f, 1, -1, enginePitchBase)
            }
        }

        engineSoundId = pool.load(appContext, engineResForCar(carId), 1)
        scrapeSoundId = pool.load(appContext, R.raw.sfx_scrape_loop, 1)
        screechSoundId = pool.load(appContext, R.raw.sfx_tire_screech, 1)
        collisionSoundId = pool.load(appContext, R.raw.sfx_collision, 1)
        shiftSoundId = pool.load(appContext, R.raw.sfx_shift, 1)
        nitroSoundId = pool.load(appContext, R.raw.sfx_nitro, 1)
        beepSoundId = pool.load(appContext, R.raw.sfx_countdown_beep, 1)
        goSoundId = pool.load(appContext, R.raw.sfx_countdown_go, 1)
    }

    fun updateScrapeIntensity(intensity: Float) {
        scrapeIntensityTarget = intensity.coerceIn(0f, 1f)
    }

    fun update(
        snapshot: RaceHudSnapshot,
        shiftSeq: Int,
        collisionSeq: Int,
        collisionIntensity: Float
    ) {
        if (isReleased || !isStarted || isPaused) return
        val sp = soundPool ?: return
        if (!vSoundEnabled) {
            stopLoops()
            return
        }

        val master = vMasterVolume
        val engGainScale = master * vEngineVolume
        val sfxGainScale = master * vSfxVolume

        val rpm = snapshot.rpmNormalized.coerceIn(0.14f, 1.0f)
        val engRate = (enginePitchBase * (0.64f + rpm * 1.12f + if (snapshot.nitroActive) 0.14f else 0f))
            .coerceIn(0.55f, 2.00f)
        val engVol = ((0.11f + rpm * 0.18f + if (snapshot.nitroActive) 0.05f else 0f) * engGainScale)
            .coerceIn(0f, 0.36f)

        if (engineSoundId != 0) {
            if (engineStreamId == 0) {
                val sid = sp.play(engineSoundId, engVol, engVol, 2, -1, engRate)
                if (sid != 0) {
                    engineStreamId = sid
                    lastEngVol = engVol
                    lastEngRate = engRate
                }
            } else {
                if (abs(engVol - lastEngVol) >= 0.02f) {
                    sp.setVolume(engineStreamId, engVol, engVol)
                    lastEngVol = engVol
                }
                if (abs(engRate - lastEngRate) >= 0.025f) {
                    sp.setRate(engineStreamId, engRate)
                    lastEngRate = engRate
                }
            }
        }

        // Countdown tones (.ogg)
        if (!snapshot.isRaceStarted && snapshot.countdownLights != lastCountdownLights) {
            lastCountdownLights = snapshot.countdownLights
            if (snapshot.countdownLights in 1..4 && beepSoundId != 0 && sfxGainScale > 0.02f) {
                val vol = (0.62f * sfxGainScale).coerceIn(0f, 1f)
                sp.play(beepSoundId, vol, vol, 2, 0, 1.0f)
            }
        }
        if (snapshot.isRaceStarted && lastCountdownLights != 0) {
            lastCountdownLights = 0
            if (goSoundId != 0 && sfxGainScale > 0.02f) {
                val vol = (0.78f * sfxGainScale).coerceIn(0f, 1f)
                sp.play(goSoundId, vol, vol, 3, 0, 1.0f)
            }
        }

        // Gear shift pop (.ogg)
        if (shiftSeq != lastShiftSeq) {
            lastShiftSeq = shiftSeq
            if (snapshot.isRaceStarted && shiftSoundId != 0 && sfxGainScale > 0.02f) {
                val vol = (0.45f * sfxGainScale).coerceIn(0f, 1f)
                sp.play(shiftSoundId, vol, vol, 1, 0, (0.94f + rpm * 0.16f).coerceIn(0.8f, 1.3f))
            }
        }

        // Nitro burst whoosh (.ogg)
        if (snapshot.nitroActive && !wasNitroActive && nitroSoundId != 0 && sfxGainScale > 0.02f) {
            val vol = (0.70f * sfxGainScale).coerceIn(0f, 1f)
            sp.play(nitroSoundId, vol, vol, 2, 0, 1.0f)
        }
        wasNitroActive = snapshot.nitroActive

        // Strictly ONE-SHOT impact thud (.ogg) — distinct from scraping loop!
        if (collisionSeq != lastCollisionSeq) {
            lastCollisionSeq = collisionSeq
            if (collisionSoundId != 0 && sfxGainScale > 0.02f) {
                val hit = collisionIntensity.coerceIn(0.22f, 1.0f)
                val vol = ((0.38f + hit * 0.56f) * sfxGainScale).coerceIn(0f, 1f)
                val rate = (0.82f + (1f - hit) * 0.24f).coerceIn(0.72f, 1.15f)
                sp.play(collisionSoundId, vol, vol, 3, 0, rate)
            }
        }

        // Dedicated continuous metallic scrape loop (.ogg) — NEVER triggers thud spam!
        val scrapeVol = if (scrapeIntensityTarget > 0.12f && snapshot.isRaceStarted && !snapshot.isCrashing) {
            (scrapeIntensityTarget * 0.56f * sfxGainScale).coerceIn(0f, 0.72f)
        } else {
            0f
        }
        if (scrapeSoundId != 0) {
            if (scrapeVol > 0.02f) {
                if (scrapeStreamId == 0) {
                    scrapeStreamId = sp.play(scrapeSoundId, scrapeVol, scrapeVol, 1, -1, 0.96f + scrapeIntensityTarget * 0.26f)
                } else if (abs(scrapeVol - lastScrapeVol) >= 0.03f) {
                    sp.setVolume(scrapeStreamId, scrapeVol, scrapeVol)
                    sp.setRate(scrapeStreamId, (0.94f + scrapeIntensityTarget * 0.28f).coerceIn(0.85f, 1.35f))
                }
            } else if (scrapeStreamId != 0) {
                sp.stop(scrapeStreamId)
                scrapeStreamId = 0
            }
            lastScrapeVol = scrapeVol
        }

        // Tire screech loop (.ogg)
        val screechVol = if (snapshot.isDrifting && snapshot.isRaceStarted && !snapshot.isCrashing) {
            ((0.18f + (snapshot.speedKmh / 240f).coerceIn(0f, 1f) * 0.28f) * sfxGainScale).coerceIn(0f, 0.52f)
        } else {
            0f
        }
        if (screechSoundId != 0) {
            if (screechVol > 0.02f) {
                if (screechStreamId == 0) {
                    screechStreamId = sp.play(screechSoundId, screechVol, screechVol, 1, -1, 1.0f)
                } else if (abs(screechVol - lastScreechVol) >= 0.03f) {
                    sp.setVolume(screechStreamId, screechVol, screechVol)
                }
            } else if (screechStreamId != 0) {
                sp.stop(screechStreamId)
                screechStreamId = 0
            }
            lastScreechVol = screechVol
        }
    }

    fun triggerGunshot(seq: Int) {
        if (isReleased || !vSoundEnabled || seq == lastGunshotSeq) return
        lastGunshotSeq = seq
        val sp = soundPool ?: return
        if (shiftSoundId != 0) {
            val vol = (0.42f * vMasterVolume * vSfxVolume).coerceIn(0f, 1f)
            sp.play(shiftSoundId, vol, vol, 2, 0, 1.48f)
        }
    }

    fun triggerRepair(seq: Int) {
        if (isReleased || !vSoundEnabled || seq == lastRepairSeq) return
        lastRepairSeq = seq
        val sp = soundPool ?: return
        if (goSoundId != 0) {
            val vol = (0.45f * vMasterVolume * vSfxVolume).coerceIn(0f, 1f)
            sp.play(goSoundId, vol, vol, 2, 0, 1.32f)
        }
    }

    fun setPaused(paused: Boolean) {
        isPaused = paused
        val sp = soundPool ?: return
        if (paused) {
            sp.autoPause()
        } else if (vSoundEnabled) {
            sp.autoResume()
        }
    }

    private fun stopLoops() {
        val sp = soundPool ?: return
        if (engineStreamId != 0) { sp.stop(engineStreamId); engineStreamId = 0 }
        if (scrapeStreamId != 0) { sp.stop(scrapeStreamId); scrapeStreamId = 0 }
        if (screechStreamId != 0) { sp.stop(screechStreamId); screechStreamId = 0 }
        lastEngVol = -1f; lastScrapeVol = -1f; lastScreechVol = -1f
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        isPaused = true
        mainHandler.post {
            stopLoops()
            soundPool?.release()
            soundPool = null
        }
    }

    companion object {
        fun engineResForCar(carId: ShowroomCarId): Int = when (carId) {
            ShowroomCarId.AVENTADOR_SVJ, ShowroomCarId.VULCAN_GT3 -> R.raw.sfx_eng_v12
            ShowroomCarId.KORSEN_V10_LM -> R.raw.sfx_eng_v10
            ShowroomCarId.PORSCHA_911_RS -> R.raw.sfx_eng_v8_flat
            ShowroomCarId.MONZA_RS, ShowroomCarId.FERATTI_488_GTX -> R.raw.sfx_eng_v8_flat
            ShowroomCarId.TITAN_V8, ShowroomCarId.JAGUARD_FTYPE_R -> R.raw.sfx_eng_v8_muscle
            ShowroomCarId.FORD_GT_2017 -> R.raw.sfx_eng_v6_turbo
            ShowroomCarId.FERATTI_250_GTR, ShowroomCarId.MERCEDEZ_300_SLX, ShowroomCarId.BMV_507_ROADSTER -> R.raw.sfx_eng_classic
        }

        fun engineBasePitchForCar(carId: ShowroomCarId): Float = when (carId) {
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
    }
}
