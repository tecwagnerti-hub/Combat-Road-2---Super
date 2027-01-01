package com.example.showroom.engine.model

/**
 * Pure Kotlin AI difficulty tiers and GRID 2-inspired graphics configuration.
 * Shared across Android and Desktop LWJGL modules.
 */

enum class AiDifficulty(
    val label: String,
    val shortDesc: String,
    val unlockedByDefault: Boolean,
    val paceFactor: Float,
    val gripUsage: Float,
    val accelUsage: Float,
    val brakePrecision: Float,
    val cornerLineSkill: Float,
    val slipstreamSkill: Float,
    val defenseSkill: Float,
    val diveBombSkill: Float,
    val nitroUsage: Float,
    val extraNitroSec: Float,
    val mistakeRate: Float,
    val rubberBandStrength: Float
) {
    FACIL(
        label = "FÁCIL",
        shortDesc = "Adapta se você perder",
        unlockedByDefault = true,
        paceFactor = 0.88f,
        gripUsage = 0.88f,
        accelUsage = 0.90f,
        brakePrecision = 0.82f,
        cornerLineSkill = 0.62f,
        slipstreamSkill = 0.30f,
        defenseSkill = 0.18f,
        diveBombSkill = 0.08f,
        nitroUsage = 0.50f,
        extraNitroSec = 0.0f,
        mistakeRate = 0.24f,
        rubberBandStrength = 0.28f
    ),
    INTERMEDIARIO(
        label = "INTERMEDIÁRIO",
        shortDesc = "Competitivo • Ritmo forte",
        unlockedByDefault = true,
        paceFactor = 0.97f,
        gripUsage = 0.99f,
        accelUsage = 1.00f,
        brakePrecision = 0.96f,
        cornerLineSkill = 0.88f,
        slipstreamSkill = 0.78f,
        defenseSkill = 0.68f,
        diveBombSkill = 0.56f,
        nitroUsage = 0.88f,
        extraNitroSec = 0.0f,
        mistakeRate = 0.09f,
        rubberBandStrength = 0.24f
    ),
    PROFISSIONAL(
        label = "PROFISSIONAL",
        shortDesc = "Agressivo • Nitro e apex",
        unlockedByDefault = true,
        paceFactor = 1.02f,
        gripUsage = 1.05f,
        accelUsage = 1.05f,
        brakePrecision = 1.03f,
        cornerLineSkill = 0.98f,
        slipstreamSkill = 0.95f,
        defenseSkill = 0.90f,
        diveBombSkill = 0.86f,
        nitroUsage = 1.00f,
        extraNitroSec = 0.4f,
        mistakeRate = 0.04f,
        rubberBandStrength = 0.20f
    ),
    IMPLACAVEL(
        label = "IMPLACÁVEL",
        shortDesc = "Bloqueado • +1.2s Nitro",
        unlockedByDefault = false,
        paceFactor = 1.05f,
        gripUsage = 1.09f,
        accelUsage = 1.09f,
        brakePrecision = 1.06f,
        cornerLineSkill = 1.00f,
        slipstreamSkill = 1.00f,
        defenseSkill = 1.00f,
        diveBombSkill = 1.00f,
        nitroUsage = 1.00f,
        extraNitroSec = 1.2f,
        mistakeRate = 0.01f,
        rubberBandStrength = 0.16f
    )
}

enum class GraphicsPreset(val label: String) {
    BAIXO("BAIXO"),
    MEDIO("MÉDIO"),
    ALTO("ALTO"),
    ULTRA("ULTRA"),
    EXTREMO("EXTREMO"),
    PERSONALIZADO("CUSTOM")
}

enum class AntiAliasingMode(val label: String, val msaaSamples: Int, val fxaaStrength: Float) {
    OFF("DESLIG.", 0, 0.0f),
    FXAA("FXAA", 0, 0.75f),
    FXAA_HIGH("FXAA+", 0, 1.0f),
    MSAA_4X("MSAA 4X", 4, 0.35f)
}

enum class ShadowQuality(val label: String, val level: Int) {
    OFF("DESLIG.", 0),
    CONTACT("CONTATO", 1),
    STENCIL("DINÂMICA", 2),
    HIGH("ALTA", 3)
}

enum class ReflectionQuality(val label: String, val factor: Float) {
    LOW("BAIXA", 0.45f),
    MEDIUM("MÉDIA", 0.80f),
    HIGH("ALTA", 1.15f),
    ULTRA("ULTRA", 1.45f)
}

enum class AtmosphereQuality(val label: String, val level: Int) {
    BASIC("BÁSICA", 0),
    VOLUMETRIC("DENSA", 1),
    CINEMATIC("CINEMA", 2)
}

data class GraphicsSettings(
    val preset: GraphicsPreset = GraphicsPreset.ULTRA,
    val drawDistanceScale: Float = 1.0f,       // 0.55f .. 1.65f
    val detailDensity: Float = 1.0f,           // 0.40f .. 1.40f
    val antiAliasing: AntiAliasingMode = AntiAliasingMode.FXAA_HIGH,
    val shadowQuality: ShadowQuality = ShadowQuality.HIGH,
    val reflectionQuality: ReflectionQuality = ReflectionQuality.HIGH,
    val atmosphereQuality: AtmosphereQuality = AtmosphereQuality.CINEMATIC,
    val particleDensity: Float = 1.0f,         // 0.25f .. 1.50f
    val motionBlurEnabled: Boolean = true,
    val motionBlurStrength: Float = 0.75f,     // 0.0f .. 1.25f
    val rearViewMirrorEnabled: Boolean = true,
    val resolutionScale: Float = 1.0f,         // 0.65f .. 1.25f
    val bloomGlowStrength: Float = 0.85f,      // 0.0f .. 1.4f
    val showFpsCounter: Boolean = false
) {
    fun effectiveDrawFarPlane(): Float = 2400f + drawDistanceScale * 1700f

    companion object {
        fun forPreset(preset: GraphicsPreset): GraphicsSettings = when (preset) {
            GraphicsPreset.BAIXO -> GraphicsSettings(
                preset = GraphicsPreset.BAIXO,
                drawDistanceScale = 0.60f,
                detailDensity = 0.45f,
                antiAliasing = AntiAliasingMode.OFF,
                shadowQuality = ShadowQuality.CONTACT,
                reflectionQuality = ReflectionQuality.LOW,
                atmosphereQuality = AtmosphereQuality.BASIC,
                particleDensity = 0.35f,
                motionBlurEnabled = false,
                motionBlurStrength = 0.0f,
                rearViewMirrorEnabled = false,
                resolutionScale = 0.75f,
                bloomGlowStrength = 0.25f,
                showFpsCounter = false
            )
            GraphicsPreset.MEDIO -> GraphicsSettings(
                preset = GraphicsPreset.MEDIO,
                drawDistanceScale = 0.82f,
                detailDensity = 0.72f,
                antiAliasing = AntiAliasingMode.FXAA,
                shadowQuality = ShadowQuality.STENCIL,
                reflectionQuality = ReflectionQuality.MEDIUM,
                atmosphereQuality = AtmosphereQuality.BASIC,
                particleDensity = 0.65f,
                motionBlurEnabled = false,
                motionBlurStrength = 0.35f,
                rearViewMirrorEnabled = true,
                resolutionScale = 0.88f,
                bloomGlowStrength = 0.55f,
                showFpsCounter = false
            )
            GraphicsPreset.ALTO -> GraphicsSettings(
                preset = GraphicsPreset.ALTO,
                drawDistanceScale = 1.0f,
                detailDensity = 0.95f,
                antiAliasing = AntiAliasingMode.FXAA_HIGH,
                shadowQuality = ShadowQuality.STENCIL,
                reflectionQuality = ReflectionQuality.HIGH,
                atmosphereQuality = AtmosphereQuality.VOLUMETRIC,
                particleDensity = 0.90f,
                motionBlurEnabled = true,
                motionBlurStrength = 0.60f,
                rearViewMirrorEnabled = true,
                resolutionScale = 1.0f,
                bloomGlowStrength = 0.75f,
                showFpsCounter = false
            )
            GraphicsPreset.ULTRA -> GraphicsSettings(
                preset = GraphicsPreset.ULTRA,
                drawDistanceScale = 1.25f,
                detailDensity = 1.15f,
                antiAliasing = AntiAliasingMode.FXAA_HIGH,
                shadowQuality = ShadowQuality.HIGH,
                reflectionQuality = ReflectionQuality.HIGH,
                atmosphereQuality = AtmosphereQuality.CINEMATIC,
                particleDensity = 1.15f,
                motionBlurEnabled = true,
                motionBlurStrength = 0.80f,
                rearViewMirrorEnabled = true,
                resolutionScale = 1.0f,
                bloomGlowStrength = 0.95f,
                showFpsCounter = false
            )
            GraphicsPreset.EXTREMO -> GraphicsSettings(
                preset = GraphicsPreset.EXTREMO,
                drawDistanceScale = 1.60f,
                detailDensity = 1.38f,
                antiAliasing = AntiAliasingMode.MSAA_4X,
                shadowQuality = ShadowQuality.HIGH,
                reflectionQuality = ReflectionQuality.ULTRA,
                atmosphereQuality = AtmosphereQuality.CINEMATIC,
                particleDensity = 1.45f,
                motionBlurEnabled = true,
                motionBlurStrength = 1.05f,
                rearViewMirrorEnabled = true,
                resolutionScale = 1.15f,
                bloomGlowStrength = 1.20f,
                showFpsCounter = true
            )
            GraphicsPreset.PERSONALIZADO -> GraphicsSettings(preset = GraphicsPreset.PERSONALIZADO)
        }
    }
}

enum class TrackWeather(
    val label: String,
    val wetness: Float,
    val fogDensityScale: Float,
    val rainIntensity: Float = 0f,
    val cloudCoverage: Float = 0.45f
) {
    CLEAR_DAY("Ensolarado", 0.04f, 0.62f, rainIntensity = 0.0f, cloudCoverage = 0.42f),
    GOLDEN_HOUR("Golden Hour", 0.08f, 0.78f, rainIntensity = 0.0f, cloudCoverage = 0.48f),
    SUNSET_GLOW("Pôr do Sol", 0.14f, 0.90f, rainIntensity = 0.0f, cloudCoverage = 0.56f),
    OVERCAST_MIST("Nublado", 0.30f, 1.25f, rainIntensity = 0.18f, cloudCoverage = 0.85f),
    HUMID_MONSOON("Chuva Tropical", 0.88f, 1.26f, rainIntensity = 0.88f, cloudCoverage = 0.90f),
    TWILIGHT_CITY("Crepúsculo", 0.24f, 0.95f, rainIntensity = 0.0f, cloudCoverage = 0.58f),
    NEON_NIGHT("Noite Chuvosa", 0.74f, 0.76f, rainIntensity = 0.38f, cloudCoverage = 0.52f)
}

enum class TrackBiome {
    TEXAS_HILLS,
    MEDITERRANEAN,
    TROPICAL_JUNGLE,
    MODERN_SHANGHAI,
    MONACO_HARBOR,
    MONZA_ROYAL_PARK,
    SUZUKA_JAPAN,
    SILVERSTONE_METRO,
    INTERLAGOS_SP,
    INDUSTRIAL_DOCKS
}

data class TrackEnvironmentTheme(
    val biome: TrackBiome,
    val weather: TrackWeather,
    val skyZenithHex: Long,
    val skyMidHex: Long,
    val skyHorizonHex: Long,
    val sunColorHex: Long,
    val sunDirX: Float,
    val sunDirY: Float,
    val sunDirZ: Float,
    val fillColorHex: Long,
    val rimColorHex: Long,
    val fogColorHex: Long,
    val fogDensity: Float,
    val ambientStrength: Float,
    val keyIntensity: Float,
    val grassNearHex: Long,
    val grassFarHex: Long,
    val cliffHex: Long,
    val kerbPrimaryHex: Long,
    val kerbSecondaryHex: Long,
    val barrierHex: Long,
    val accentGlowHex: Long,
    val secondaryGlowHex: Long,
    val asphaltTintHex: Long,
    val isNightOrDusk: Boolean,
    val gripMultiplier: Float = 1.0f
)

data class AudioSettings(
    val soundEnabled: Boolean = true,
    val masterVolume: Float = 0.85f,
    val engineVolume: Float = 0.42f,
    val sfxVolume: Float = 0.85f,
    val musicVolume: Float = 0.85f
)

enum class SteeringControlMode(val label: String) {
    JOYSTICK("JOYSTICK ANALÓGICO"),
    TOUCH_SIDES("TOQUE NAS LATERAIS")
}

data class ControlSettings(
    val vibrationEnabled: Boolean = true,
    val vibrationStrength: Float = 0.80f,
    val autoThrottleDefault: Boolean = true,
    val steerSensitivity: Float = 1.0f,
    val semiAutoAssist: Boolean = true,
    val steeringMode: SteeringControlMode = SteeringControlMode.JOYSTICK
)

data class PowerUpSettings(
    val allowNitro: Boolean = true,
    val allowMine: Boolean = true,
    val allowOilSlick: Boolean = true,
    val allowEnergyBolt: Boolean = true,
    val allowMachineGun: Boolean = true,
    val allowShellshock: Boolean = true,
    val allowRepair: Boolean = true,
    val spawnFrequency: Float = 1.0f // 0.5f .. 1.5f
) {
    fun isTypeEnabled(typeName: String): Boolean = when (typeName) {
        "NITRO" -> allowNitro
        "MINE" -> allowMine
        "OIL_SLICK" -> allowOilSlick
        "ENERGY_BOLT" -> allowEnergyBolt
        "MACHINE_GUN" -> allowMachineGun
        "SHELLSHOCK" -> allowShellshock
        "REPAIR" -> allowRepair
        else -> true
    }

    fun hasAnyEnabled(): Boolean =
        allowNitro || allowMine || allowOilSlick || allowEnergyBolt || allowMachineGun || allowShellshock || allowRepair
}

