package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.model.TrackBiome
import com.example.showroom.engine.model.TrackEnvironmentTheme
import com.example.showroom.engine.model.TrackWeather

/**
 * Pure Kotlin track control point with per-segment ecosystem metadata.
 */
data class TrackControlPoint(
    val pos: Vec3,
    val halfWidth: Float,
    val sector: String,
    val isBridge: Boolean = false,
    val isTunnel: Boolean = false,
    val isLoop: Boolean = false,
    val bankingOverride: Float? = null
)

/**
 * Analytical 360-degree vertical loop ("Globo da Morte" structural steel bridge)
 * inserted directly into the spline between two points for perfect circular geometry.
 */
data class Loop360Spec(
    val afterControlIndex: Int,
    val radius: Float = 56f,
    val lateralShift: Float = 30f,
    val segments: Int = 96,
    val halfWidth: Float = 13.5f,
    val sectorName: String = "LOOPING METRO 360°"
)

/**
 * On-track nitro boost pad placed at a continuous progress [0..1) and lateral offset.
 */
data class TrackBoostPad(
    val progress: Float,
    val lateralOffset: Float,
    val halfWidth: Float = 2.6f,
    val halfLength: Float = 9.0f
)

data class TrackDefinition(
    val id: String,
    val name: String,
    val theme: TrackEnvironmentTheme,
    val controlPoints: List<TrackControlPoint>,
    val horizontalScale: Float = 2.2f,
    val elevationScale: Float = 1.25f,
    val widthScale: Float = 1.15f,
    val subdivisionsPerSpan: Int = 30,
    val hasLoop360: Boolean = false,
    val hasBridgeOverpass: Boolean = false,
    val hasTunnel: Boolean = false,
    val loopSpec: Loop360Spec? = null,
    val boostPadSpacingMeters: Float = 0f,
    val terrainBankStrength: Float = 1.0f,
    val defaultGridSector: String = "LARGADA / CHEGADA"
)

internal object TrackDefinitionsA {

    private fun cp(
        x: Float, y: Float, z: Float, hw: Float, sector: String,
        bridge: Boolean = false, tunnel: Boolean = false, bank: Float? = null
    ) = TrackControlPoint(Vec3(x, y, z), hw, sector, bridge, tunnel, false, bank)

    /**
     * 1. Austin — Circuit of the Americas (USA)
     * Iconic steep uphill Turn 1 hairpin, flowing high-speed Esses, long back straight, Stadium section.
     * Golden afternoon Texas Hill Country atmosphere.
     */
    val AUSTIN = TrackDefinition(
        id = "austin",
        name = "Circuit of the Americas",
        theme = TrackEnvironmentTheme(
            biome = TrackBiome.TEXAS_HILLS,
            weather = TrackWeather.GOLDEN_HOUR,
            skyZenithHex = 0x1D3B6B,
            skyMidHex = 0x6E8EB0,
            skyHorizonHex = 0xE6A971,
            sunColorHex = 0xFFD293,
            sunDirX = 0.62f, sunDirY = 0.34f, sunDirZ = 0.70f,
            fillColorHex = 0x7BA1C7,
            rimColorHex = 0xFF9F5A,
            fogColorHex = 0xD79E6B,
            fogDensity = 0.00058f,
            ambientStrength = 0.42f,
            keyIntensity = 1.55f,
            grassNearHex = 0x68723D,
            grassFarHex = 0x7E744B,
            cliffHex = 0x9C6847,
            kerbPrimaryHex = 0xC8242C,
            kerbSecondaryHex = 0xEEF1F4,
            barrierHex = 0x1D4C96,
            accentGlowHex = 0xFFB703,
            secondaryGlowHex = 0xEF4444,
            asphaltTintHex = 0x262930,
            isNightOrDusk = false,
            gripMultiplier = 1.02f
        ),
        horizontalScale = 2.4f,
        elevationScale = 1.55f,
        widthScale = 1.18f,
        subdivisionsPerSpan = 28,
        terrainBankStrength = 1.25f,
        controlPoints = listOf(
            // Pit straight climbing sharply toward Turn 1
            cp(0f, 4f, -155f, 12.2f, "RETA DOS BOXES"),
            cp(0f, 7f, -45f, 12.2f, "LARGADA / CHEGADA"),
            cp(0f, 15f, 75f, 12.0f, "SUBIDA CURVA 1"),
            cp(2f, 25f, 185f, 11.8f, "CURVA 1 BIG RED"),
            // Steep Turn 1 left hairpin crest
            cp(-22f, 26f, 248f, 11.8f, "CURVA 1 BIG RED"),
            cp(-72f, 19f, 242f, 11.4f, "CURVA 2"),
            // Flowing Esses (T3–T6) downhill
            cp(-118f, 13f, 200f, 11.0f, "ESSES T3-T6"),
            cp(-102f, 9f, 138f, 10.8f, "ESSES T3-T6"),
            cp(-156f, 7f, 96f, 10.8f, "ESSES T3-T6"),
            cp(-142f, 6f, 32f, 10.8f, "ESSES T3-T6"),
            cp(-198f, 8f, -18f, 11.0f, "CURVA 7-9"),
            cp(-265f, 11f, -68f, 11.2f, "CURVA 10"),
            // Turn 11 tight hairpin onto massive back straight
            cp(-345f, 9f, -120f, 11.6f, "HAIRPIN T11"),
            cp(-365f, 7f, -192f, 11.6f, "HAIRPIN T11"),
            cp(-305f, 6f, -242f, 11.8f, "RETA OPOSTA"),
            // Massive back straight heading east-southeast
            cp(-165f, 5f, -278f, 12.0f, "RETA OPOSTA"),
            cp(-15f, 4f, -318f, 12.0f, "RETA OPOSTA"),
            cp(135f, 5f, -342f, 12.0f, "ZONA DE FRENAGEM T12"),
            // Stadium complex (T12–T15) cleanly spaced from final turn
            cp(258f, 7f, -318f, 11.4f, "STADIUM T12-T15"),
            cp(286f, 8f, -238f, 11.0f, "STADIUM T12-T15"),
            cp(236f, 8f, -184f, 10.8f, "STADIUM T12-T15"),
            cp(176f, 7f, -228f, 10.8f, "STADIUM T12-T15"),
            cp(126f, 6f, -192f, 10.8f, "STADIUM T12-T15"),
            // Sweeping triple-apex Turn 16-18
            cp(132f, 5f, -118f, 11.2f, "CURVA 16-18"),
            cp(196f, 4f, -72f, 11.4f, "CURVA 16-18"),
            cp(218f, 3f, 2f, 11.4f, "CURVA 19"),
            cp(174f, 3f, 52f, 11.4f, "CURVA 19"),
            // Wide sweeping Final Turn 20 cleanly clearing Stadium and main grandstands
            cp(116f, 3f, 22f, 11.6f, "CURVA 20"),
            cp(92f, 3.5f, -68f, 12.0f, "CURVA 20"),
            cp(94f, 4f, -175f, 12.2f, "CURVA 20"),
            cp(68f, 4f, -248f, 12.2f, "CURVA 20"),
            cp(24f, 4f, -256f, 12.2f, "RETA DOS BOXES"),
            cp(2f, 4f, -218f, 12.2f, "RETA DOS BOXES")
        )
    )

    /**
     * 2. Catalunya — Circuit de Barcelona-Catalunya (Spain)
     * High-speed Mediterranean track with sweeping right-handers (Renault, Campsa, Catalunya).
     */
    val CATALUNYA = TrackDefinition(
        id = "catalunya",
        name = "Catalunha GP",
        theme = TrackEnvironmentTheme(
            biome = TrackBiome.MEDITERRANEAN,
            weather = TrackWeather.CLEAR_DAY,
            skyZenithHex = 0x19539E,
            skyMidHex = 0x4E8CD1,
            skyHorizonHex = 0xC6DCF0,
            sunColorHex = 0xFFF2D6,
            sunDirX = 0.45f, sunDirY = 0.68f, sunDirZ = 0.58f,
            fillColorHex = 0x7EB4E8,
            rimColorHex = 0xFFD99A,
            fogColorHex = 0xB8CFE3,
            fogDensity = 0.00046f,
            ambientStrength = 0.48f,
            keyIntensity = 1.60f,
            grassNearHex = 0x587B3A,
            grassFarHex = 0x8F8A5A,
            cliffHex = 0xB08D68,
            kerbPrimaryHex = 0xD9381E,
            kerbSecondaryHex = 0xF5D033,
            barrierHex = 0xDDE2E8,
            accentGlowHex = 0xF5B700,
            secondaryGlowHex = 0xD9381E,
            asphaltTintHex = 0x2B2F36,
            isNightOrDusk = false,
            gripMultiplier = 1.04f
        ),
        horizontalScale = 2.3f,
        elevationScale = 1.25f,
        widthScale = 1.20f,
        subdivisionsPerSpan = 30,
        terrainBankStrength = 1.15f,
        controlPoints = listOf(
            cp(0f, 3f, -150f, 12.2f, "RETA DOS BOXES"),
            cp(0f, 3f, -35f, 12.2f, "LARGADA / CHEGADA"),
            cp(0f, 4f, 95f, 12.0f, "RETA DOS BOXES"),
            cp(0f, 5f, 215f, 12.0f, "ELF T1-T2"),
            // Elf right-left chicane into huge sweeping T3 Renault
            cp(42f, 5f, 265f, 11.4f, "ELF T1-T2"),
            cp(105f, 6f, 285f, 11.4f, "CURVA RENAULT T3"),
            cp(175f, 8f, 255f, 11.6f, "CURVA RENAULT T3"),
            cp(208f, 9f, 188f, 11.6f, "CURVA RENAULT T3"),
            // Repsol T4 sweeping right downhill
            cp(202f, 8f, 122f, 11.4f, "REPSOL T4"),
            cp(158f, 6f, 84f, 11.2f, "SEAT T5"),
            // Seat hairpin left (widened cleanly)
            cp(102f, 4f, 112f, 11.2f, "SEAT T5"),
            cp(62f, 3f, 66f, 11.2f, "WURTH T7-T8"),
            cp(88f, 5f, -5f, 11.2f, "WURTH T7-T8"),
            // Campsa (fast uphill sweeping right T9)
            cp(155f, 9f, -35f, 11.6f, "CAMPSA T9"),
            cp(215f, 12f, -95f, 11.8f, "CAMPSA T9"),
            cp(218f, 10f, -185f, 11.8f, "RETA TRASEIRA"),
            cp(172f, 7f, -272f, 11.6f, "LA CAIXA T10"),
            // Clean flowing Stadium sweep into fast Final Turn 14
            cp(96f, 5f, -304f, 11.6f, "ESTÁDIO T11-T13"),
            cp(24f, 3.5f, -274f, 11.8f, "CURVA FINAL T14"),
            cp(2f, 3f, -218f, 12.2f, "RETA DOS BOXES")
        )
    )

    /**
     * 3. Sepang International Circuit (Malaysia)
     * Iconic twin parallel straights separated by tight hairpin, sweeping jungle bends, humid monsoon feel.
     */
    val SEPANG = TrackDefinition(
        id = "sepang",
        name = "Sepang International",
        theme = TrackEnvironmentTheme(
            biome = TrackBiome.TROPICAL_JUNGLE,
            weather = TrackWeather.HUMID_MONSOON,
            skyZenithHex = 0x263B48,
            skyMidHex = 0x526D73,
            skyHorizonHex = 0x9BB0A8,
            sunColorHex = 0xE7ECDB,
            sunDirX = -0.35f, sunDirY = 0.56f, sunDirZ = 0.75f,
            fillColorHex = 0x62807A,
            rimColorHex = 0xB8E0C0,
            fogColorHex = 0x7A918A,
            fogDensity = 0.00072f,
            ambientStrength = 0.44f,
            keyIntensity = 1.25f,
            grassNearHex = 0x234D2A,
            grassFarHex = 0x1A3D22,
            cliffHex = 0x4A543E,
            kerbPrimaryHex = 0xD42A2F,
            kerbSecondaryHex = 0xE6ECEF,
            barrierHex = 0x2563EB,
            accentGlowHex = 0x10B981,
            secondaryGlowHex = 0xF59E0B,
            asphaltTintHex = 0x1E2328,
            isNightOrDusk = false,
            gripMultiplier = 0.94f // slightly damp humid monsoon grip
        ),
        horizontalScale = 2.4f,
        elevationScale = 1.15f,
        widthScale = 1.28f, // Sepang is famously super wide!
        subdivisionsPerSpan = 28,
        terrainBankStrength = 1.20f,
        controlPoints = listOf(
            cp(-42f, 3f, -185f, 13.4f, "RETA DOS BOXES"),
            cp(-42f, 3f, -55f, 13.4f, "LARGADA / CHEGADA"),
            cp(-42f, 3f, 88f, 13.4f, "RETA DOS BOXES"),
            cp(-42f, 4f, 222f, 13.0f, "CURVA 1"),
            cp(2f, 4f, 278f, 12.4f, "CURVA 1-2"),
            cp(62f, 4f, 245f, 12.0f, "CURVA 2"),
            cp(122f, 4f, 282f, 12.4f, "CURVA 3"),
            cp(205f, 5f, 272f, 12.4f, "CURVA 3"),
            cp(262f, 6f, 205f, 12.2f, "CURVA 4"),
            cp(248f, 7f, 118f, 12.0f, "ESSES T5-T6"),
            cp(195f, 7f, 55f, 12.0f, "ESSES T5-T6"),
            cp(255f, 6f, -18f, 12.0f, "CURVA 7-8"),
            cp(242f, 5f, -112f, 12.2f, "CURVA 8"),
            cp(175f, 4f, -138f, 12.0f, "HAIRPIN T9"),
            cp(132f, 4f, -68f, 11.8f, "CURVA 10-11"),
            cp(148f, 5f, 22f, 11.8f, "CURVA 12"),
            cp(118f, 5f, 108f, 12.2f, "CURVA 13"),
            cp(64f, 4f, 138f, 12.8f, "CURVA 14"),
            // Parallel Back Straight heading South (-Z) at X = +42 (84m away from Main Straight at X = -42!)
            cp(42f, 3f, 28f, 13.0f, "RETA TRASEIRA"),
            cp(42f, 3f, -95f, 13.0f, "RETA TRASEIRA"),
            cp(42f, 3f, -212f, 13.0f, "RETA TRASEIRA"),
            // Iconic tight final Hairpin T15 connecting back straight to main straight
            cp(24f, 3f, -268f, 12.8f, "HAIRPIN FINAL T15"),
            cp(-22f, 3f, -262f, 12.8f, "HAIRPIN FINAL T15")
        )
    )

    /**
     * 4. Shanghai International Circuit (China)
     * Iconic snail-shell Turn 1-3 spiral, flowing middle sector, enormous 1.2km back straight into hairpin.
     */
    val SHANGHAI = TrackDefinition(
        id = "shanghai",
        name = "Shanghai Int'l",
        theme = TrackEnvironmentTheme(
            biome = TrackBiome.MODERN_SHANGHAI,
            weather = TrackWeather.TWILIGHT_CITY,
            skyZenithHex = 0x162038,
            skyMidHex = 0x3D4C6E,
            skyHorizonHex = 0xA8858C,
            sunColorHex = 0xF0A88A,
            sunDirX = -0.55f, sunDirY = 0.24f, sunDirZ = 0.80f,
            fillColorHex = 0x6278A3,
            rimColorHex = 0xFF6B5A,
            fogColorHex = 0x7A7385,
            fogDensity = 0.00064f,
            ambientStrength = 0.36f,
            keyIntensity = 1.32f,
            grassNearHex = 0x2F4C39,
            grassFarHex = 0x293D38,
            cliffHex = 0x4E535E,
            kerbPrimaryHex = 0xCC1E2C,
            kerbSecondaryHex = 0xF1F5F9,
            barrierHex = 0xCBD5E1,
            accentGlowHex = 0xEF4444,
            secondaryGlowHex = 0x38BDF8,
            asphaltTintHex = 0x20242C,
            isNightOrDusk = true,
            gripMultiplier = 0.99f
        ),
        horizontalScale = 2.4f,
        elevationScale = 1.20f,
        widthScale = 1.25f,
        subdivisionsPerSpan = 28,
        terrainBankStrength = 1.15f,
        controlPoints = listOf(
            // Main straight
            cp(0f, 3f, -155f, 13.0f, "RETA DOS BOXES"),
            cp(0f, 3f, -35f, 13.0f, "LARGADA / CHEGADA"),
            cp(0f, 4f, 110f, 13.0f, "RETA DOS BOXES"),
            // Iconic sweeping Snail Spiral (T1-T2-T3) -> wide smooth exit into T4-T6
            cp(12f, 5f, 215f, 12.6f, "ESPIRAL T1-T3"),
            cp(72f, 6f, 265f, 12.2f, "ESPIRAL T1-T3"),
            cp(148f, 5f, 248f, 12.0f, "ESPIRAL T1-T3"),
            cp(176f, 4f, 185f, 12.0f, "ESPIRAL T1-T3"),
            cp(152f, 3.5f, 128f, 12.0f, "CURVA 4"),
            cp(128f, 3.5f, 82f, 12.0f, "CURVA 5"),
            // Flowing transition out to wide Hairpin T6
            cp(168f, 4.5f, 42f, 12.0f, "CURVA 5"),
            cp(218f, 5.5f, 58f, 12.0f, "HAIRPIN T6"),
            cp(258f, 6f, 26f, 12.0f, "HAIRPIN T6"),
            cp(254f, 5f, -32f, 12.0f, "ESSES T7-T8"),
            cp(224f, 6f, -78f, 12.0f, "ESSES T7-T8"),
            cp(265f, 7f, -136f, 12.0f, "CURVA 9-10"),
            // Sweeping Turn 11-13 banked onto giant back straight
            cp(248f, 6f, -218f, 12.2f, "CURVA 11-12"),
            cp(185f, 4f, -268f, 12.4f, "CURVA 13"),
            // Enormous Shanghai back straight heading West
            cp(75f, 3f, -285f, 12.8f, "RETÃO XANGAI"),
            cp(-75f, 3f, -285f, 12.8f, "RETÃO XANGAI"),
            cp(-205f, 3f, -278f, 12.8f, "RETÃO XANGAI"),
            // Heavy braking T14 hairpin
            cp(-268f, 4f, -242f, 12.2f, "HAIRPIN T14"),
            cp(-248f, 4f, -182f, 12.0f, "HAIRPIN T14"),
            cp(-165f, 3f, -172f, 12.2f, "CURVA 15"),
            cp(-92f, 3f, -205f, 12.4f, "CURVA 16"),
            cp(-28f, 3f, -208f, 12.8f, "RETA DOS BOXES")
        )
    )
}
