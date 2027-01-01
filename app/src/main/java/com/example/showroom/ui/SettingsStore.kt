package com.example.showroom.ui

import android.content.Context
import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.AntiAliasingMode
import com.example.showroom.engine.model.AtmosphereQuality
import com.example.showroom.engine.model.GraphicsPreset
import com.example.showroom.engine.model.GraphicsSettings
import com.example.showroom.engine.model.ReflectionQuality
import com.example.showroom.engine.model.ShadowQuality

/**
 * Lightweight client-only SharedPreferences store for graphics settings and AI difficulty.
 */
object SettingsStore {
    private const val PREFS_NAME = "apex_garage_settings"
    private const val KEY_AI_DIFFICULTY = "ai_difficulty"
    private const val KEY_GFX_PRESET = "gfx_preset"
    private const val KEY_DRAW_DISTANCE = "gfx_draw_distance"
    private const val KEY_DETAIL_DENSITY = "gfx_detail_density"
    private const val KEY_AA_MODE = "gfx_aa_mode"
    private const val KEY_SHADOW_QUALITY = "gfx_shadow_quality"
    private const val KEY_REFLECTION_QUALITY = "gfx_reflection_quality"
    private const val KEY_ATMOSPHERE_QUALITY = "gfx_atmosphere_quality"
    private const val KEY_PARTICLE_DENSITY = "gfx_particle_density"
    private const val KEY_MOTION_BLUR_ENABLED = "gfx_motion_blur_enabled"
    private const val KEY_MOTION_BLUR_STRENGTH = "gfx_motion_blur_strength"
    private const val KEY_REAR_MIRROR = "gfx_rear_mirror"
    private const val KEY_RES_SCALE = "gfx_res_scale"
    private const val KEY_BLOOM_GLOW = "gfx_bloom_glow"
    private const val KEY_SHOW_FPS = "gfx_show_fps"
    private const val KEY_SELECTED_TRACK = "selected_track_id"
    private const val KEY_RELENTLESS_UNLOCKED = "pro_beaten_unlocked_relentless"
    private const val KEY_WON_TRACK_IDS = "won_track_ids"

    private inline fun <reified T : Enum<T>> readEnum(raw: String?, fallback: T): T {
        if (raw == null) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    fun isRelentlessUnlocked(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_RELENTLESS_UNLOCKED, false)
    }

    fun unlockRelentless(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_RELENTLESS_UNLOCKED, true)
            .apply()
    }

    fun recordTrackWinAndCheckUnlock(context: Context, trackId: String, allTrackIds: Collection<String>): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getStringSet(KEY_WON_TRACK_IDS, emptySet()) ?: emptySet()
        val updated = existing.toMutableSet().apply { add(trackId) }
        val wasUnlocked = prefs.getBoolean(KEY_RELENTLESS_UNLOCKED, false)
        val completedAll = allTrackIds.isNotEmpty() && updated.containsAll(allTrackIds)
        prefs.edit()
            .putStringSet(KEY_WON_TRACK_IDS, updated)
            .apply {
                if (completedAll && !wasUnlocked) {
                    putBoolean(KEY_RELENTLESS_UNLOCKED, true)
                }
            }
            .apply()
        return completedAll && !wasUnlocked
    }

    fun loadAiDifficulty(context: Context): AiDifficulty {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_AI_DIFFICULTY, null)
        val mapped = when (raw) {
            "NOVATO", "FACIL" -> AiDifficulty.FACIL
            "AMADOR", "INTERMEDIARIO" -> AiDifficulty.INTERMEDIARIO
            "PRO", "ELITE", "PROFISSIONAL" -> AiDifficulty.PROFISSIONAL
            "LENDA", "IMPLACAVEL" -> AiDifficulty.IMPLACAVEL
            else -> AiDifficulty.INTERMEDIARIO
        }
        return if (!mapped.unlockedByDefault && !isRelentlessUnlocked(context)) {
            AiDifficulty.PROFISSIONAL
        } else {
            mapped
        }
    }

    fun saveAiDifficulty(context: Context, difficulty: AiDifficulty) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_AI_DIFFICULTY, difficulty.name)
            .apply()
    }

    fun loadSelectedTrackId(context: Context, fallback: String = "austin"): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SELECTED_TRACK, fallback) ?: fallback
    }

    fun saveSelectedTrackId(context: Context, trackId: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SELECTED_TRACK, trackId)
            .apply()
    }

    fun loadGraphicsSettings(context: Context): GraphicsSettings {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaults = GraphicsSettings.forPreset(GraphicsPreset.ULTRA)
        return GraphicsSettings(
            preset = readEnum(prefs.getString(KEY_GFX_PRESET, null), defaults.preset),
            drawDistanceScale = prefs.getFloat(KEY_DRAW_DISTANCE, defaults.drawDistanceScale).coerceIn(0.55f, 1.65f),
            detailDensity = prefs.getFloat(KEY_DETAIL_DENSITY, defaults.detailDensity).coerceIn(0.40f, 1.40f),
            antiAliasing = readEnum(prefs.getString(KEY_AA_MODE, null), defaults.antiAliasing),
            shadowQuality = readEnum(prefs.getString(KEY_SHADOW_QUALITY, null), defaults.shadowQuality),
            reflectionQuality = readEnum(prefs.getString(KEY_REFLECTION_QUALITY, null), defaults.reflectionQuality),
            atmosphereQuality = readEnum(prefs.getString(KEY_ATMOSPHERE_QUALITY, null), defaults.atmosphereQuality),
            particleDensity = prefs.getFloat(KEY_PARTICLE_DENSITY, defaults.particleDensity).coerceIn(0.25f, 1.50f),
            motionBlurEnabled = prefs.getBoolean(KEY_MOTION_BLUR_ENABLED, defaults.motionBlurEnabled),
            motionBlurStrength = prefs.getFloat(KEY_MOTION_BLUR_STRENGTH, defaults.motionBlurStrength).coerceIn(0.0f, 1.25f),
            rearViewMirrorEnabled = prefs.getBoolean(KEY_REAR_MIRROR, defaults.rearViewMirrorEnabled),
            resolutionScale = prefs.getFloat(KEY_RES_SCALE, defaults.resolutionScale).coerceIn(0.65f, 1.25f),
            bloomGlowStrength = prefs.getFloat(KEY_BLOOM_GLOW, defaults.bloomGlowStrength).coerceIn(0.0f, 1.40f),
            showFpsCounter = prefs.getBoolean(KEY_SHOW_FPS, defaults.showFpsCounter)
        )
    }

    fun saveGraphicsSettings(context: Context, s: GraphicsSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_GFX_PRESET, s.preset.name)
            .putFloat(KEY_DRAW_DISTANCE, s.drawDistanceScale)
            .putFloat(KEY_DETAIL_DENSITY, s.detailDensity)
            .putString(KEY_AA_MODE, s.antiAliasing.name)
            .putString(KEY_SHADOW_QUALITY, s.shadowQuality.name)
            .putString(KEY_REFLECTION_QUALITY, s.reflectionQuality.name)
            .putString(KEY_ATMOSPHERE_QUALITY, s.atmosphereQuality.name)
            .putFloat(KEY_PARTICLE_DENSITY, s.particleDensity)
            .putBoolean(KEY_MOTION_BLUR_ENABLED, s.motionBlurEnabled)
            .putFloat(KEY_MOTION_BLUR_STRENGTH, s.motionBlurStrength)
            .putBoolean(KEY_REAR_MIRROR, s.rearViewMirrorEnabled)
            .putFloat(KEY_RES_SCALE, s.resolutionScale)
            .putFloat(KEY_BLOOM_GLOW, s.bloomGlowStrength)
            .putBoolean(KEY_SHOW_FPS, s.showFpsCounter)
            .apply()
    }

    fun loadAudioSettings(context: Context): com.example.showroom.engine.model.AudioSettings {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return com.example.showroom.engine.model.AudioSettings(
            soundEnabled = p.getBoolean("audio_enabled", true),
            masterVolume = p.getFloat("audio_master", 0.85f).coerceIn(0f, 1f),
            engineVolume = p.getFloat("audio_engine", 1.0f).coerceIn(0f, 1f),
            sfxVolume = p.getFloat("audio_sfx", 0.90f).coerceIn(0f, 1f),
            musicVolume = p.getFloat("audio_music", 0.55f).coerceIn(0f, 1f)
        )
    }

    fun saveAudioSettings(context: Context, s: com.example.showroom.engine.model.AudioSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("audio_enabled", s.soundEnabled)
            .putFloat("audio_master", s.masterVolume)
            .putFloat("audio_engine", s.engineVolume)
            .putFloat("audio_sfx", s.sfxVolume)
            .putFloat("audio_music", s.musicVolume)
            .apply()
    }

    fun loadControlSettings(context: Context): com.example.showroom.engine.model.ControlSettings {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawMode = p.getString("ctrl_steering_mode", null)
        val steerMode = com.example.showroom.engine.model.SteeringControlMode.entries
            .firstOrNull { it.name == rawMode }
            ?: com.example.showroom.engine.model.SteeringControlMode.JOYSTICK
        return com.example.showroom.engine.model.ControlSettings(
            vibrationEnabled = p.getBoolean("ctrl_vib_enabled", true),
            vibrationStrength = p.getFloat("ctrl_vib_strength", 0.80f).coerceIn(0.2f, 1f),
            autoThrottleDefault = p.getBoolean("ctrl_auto_throttle", true),
            steerSensitivity = p.getFloat("ctrl_steer_sens", 1.0f).coerceIn(0.6f, 1.4f),
            semiAutoAssist = p.getBoolean("ctrl_semi_auto", true),
            steeringMode = steerMode
        )
    }

    fun saveControlSettings(context: Context, s: com.example.showroom.engine.model.ControlSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("ctrl_vib_enabled", s.vibrationEnabled)
            .putFloat("ctrl_vib_strength", s.vibrationStrength)
            .putBoolean("ctrl_auto_throttle", s.autoThrottleDefault)
            .putFloat("ctrl_steer_sens", s.steerSensitivity)
            .putBoolean("ctrl_semi_auto", s.semiAutoAssist)
            .putString("ctrl_steering_mode", s.steeringMode.name)
            .apply()
    }

    fun loadPowerUpSettings(context: Context): com.example.showroom.engine.model.PowerUpSettings {
        val p = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return com.example.showroom.engine.model.PowerUpSettings(
            allowNitro = p.getBoolean("pu_nitro", true),
            allowMine = p.getBoolean("pu_mine", true),
            allowOilSlick = p.getBoolean("pu_oil", true),
            allowEnergyBolt = p.getBoolean("pu_bolt", true),
            allowMachineGun = p.getBoolean("pu_gun", true),
            allowShellshock = p.getBoolean("pu_shell", true),
            allowRepair = p.getBoolean("pu_repair", true),
            spawnFrequency = p.getFloat("pu_freq", 1.0f).coerceIn(0.5f, 1.5f)
        )
    }

    fun savePowerUpSettings(context: Context, s: com.example.showroom.engine.model.PowerUpSettings) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("pu_nitro", s.allowNitro)
            .putBoolean("pu_mine", s.allowMine)
            .putBoolean("pu_oil", s.allowOilSlick)
            .putBoolean("pu_bolt", s.allowEnergyBolt)
            .putBoolean("pu_gun", s.allowMachineGun)
            .putBoolean("pu_shell", s.allowShellshock)
            .putBoolean("pu_repair", s.allowRepair)
            .putFloat("pu_freq", s.spawnFrequency)
            .apply()
    }
}

