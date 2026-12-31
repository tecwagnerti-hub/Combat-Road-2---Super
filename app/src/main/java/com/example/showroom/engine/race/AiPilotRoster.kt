package com.example.showroom.engine.race

import com.example.showroom.engine.model.RimStyle
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SpoilerStyle

/**
 * Pure Kotlin roster of 12 original fictional racing pilots representing 12 countries,
 * each driving a unique chassis/livery with distinct national-style driving traits.
 * Zero real-world driver names are used.
 */
data class AiPilotProfile(
    val name: String,
    val countryCode: String,
    val preferredCarId: ShowroomCarId,
    val paintHex: Long,
    val rimStyle: RimStyle,
    val spoilerStyle: SpoilerStyle,
    val paceOffset: Float,           // personal speed modifier (0.94..1.04)
    val lineOffsetBias: Float,       // -1..+1 preferred offset on straights
    val brakingAggression: Float,    // 0.85..1.18 (higher = later braking)
    val apexCut: Float,              // 0.65..1.18 (higher = tighter apex clipping)
    val driftTendency: Float,        // 0.0..1.0 (higher = playful rear slip in hairpins)
    val nitroThreshold: Float,       // 18..52 (charge needed before firing nitro)
    val nitroCooldownBias: Float,    // 0.7..1.4 (lower = pops nitro more eagerly)
    val defenseAggression: Float,    // 0.25..1.0
    val overtakeBoldness: Float,     // 0.30..1.0
    val mistakePatternSeed: Int,     // desynchronizes human mistakes across rivals
    val initialNitroCharge: Float    // staggered starting charge so they don't fire together
)

object AiPilotRoster {

    val ALL_PILOTS: List<AiPilotProfile> = listOf(
        // Brasil — late braking, fearless overtaking, expressive rhythm
        AiPilotProfile(
            name = "T. ALMEIDA", countryCode = "BR",
            preferredCarId = ShowroomCarId.FORD_GT_2017,
            paintHex = 0xFF009B3AL, rimStyle = RimStyle.SPLIT_FIVE, spoilerStyle = SpoilerStyle.GT_WING,
            paceOffset = 1.025f, lineOffsetBias = -0.35f, brakingAggression = 1.14f, apexCut = 1.08f,
            driftTendency = 0.68f, nitroThreshold = 24f, nitroCooldownBias = 0.82f,
            defenseAggression = 0.86f, overtakeBoldness = 0.94f, mistakePatternSeed = 11, initialNitroCharge = 46f
        ),
        // Japão — razor precision, clean apexes, smooth exit drift control
        AiPilotProfile(
            name = "H. TAKAHASHI", countryCode = "JP",
            preferredCarId = ShowroomCarId.AVENTADOR_SVJ,
            paintHex = 0xFFEAEEF5L, rimStyle = RimStyle.TURBOFAN, spoilerStyle = SpoilerStyle.GT_WING,
            paceOffset = 1.015f, lineOffsetBias = 0.42f, brakingAggression = 1.06f, apexCut = 1.14f,
            driftTendency = 0.82f, nitroThreshold = 30f, nitroCooldownBias = 0.95f,
            defenseAggression = 0.72f, overtakeBoldness = 0.78f, mistakePatternSeed = 23, initialNitroCharge = 34f
        ),
        // Itália — fiery straight-line passion, aggressive defense, early nitro
        AiPilotProfile(
            name = "G. CONTI", countryCode = "IT",
            preferredCarId = ShowroomCarId.FERATTI_488_GTX,
            paintHex = 0xFFD42027L, rimStyle = RimStyle.DEEP_MESH, spoilerStyle = SpoilerStyle.DUCKTAIL,
            paceOffset = 1.020f, lineOffsetBias = 0.18f, brakingAggression = 1.12f, apexCut = 1.00f,
            driftTendency = 0.56f, nitroThreshold = 20f, nitroCooldownBias = 0.74f,
            defenseAggression = 0.92f, overtakeBoldness = 0.88f, mistakePatternSeed = 37, initialNitroCharge = 58f
        ),
        // Alemanha — surgical metronome consistency, clean braking markers
        AiPilotProfile(
            name = "L. RICHTER", countryCode = "DE",
            preferredCarId = ShowroomCarId.PORSCHA_911_RS,
            paintHex = 0xFFB8C2CEL, rimStyle = RimStyle.SPLIT_FIVE, spoilerStyle = SpoilerStyle.GT_WING,
            paceOffset = 1.010f, lineOffsetBias = -0.18f, brakingAggression = 1.02f, apexCut = 1.16f,
            driftTendency = 0.25f, nitroThreshold = 38f, nitroCooldownBias = 1.08f,
            defenseAggression = 0.76f, overtakeBoldness = 0.66f, mistakePatternSeed = 47, initialNitroCharge = 28f
        ),
        // Reino Unido — fluid momentum & patient slipstream slingshots
        AiPilotProfile(
            name = "O. BENNETT", countryCode = "GB",
            preferredCarId = ShowroomCarId.JAGUARD_FTYPE_R,
            paintHex = 0xFF134B32L, rimStyle = RimStyle.SPLIT_FIVE, spoilerStyle = SpoilerStyle.DUCKTAIL,
            paceOffset = 0.995f, lineOffsetBias = 0.55f, brakingAggression = 0.98f, apexCut = 1.05f,
            driftTendency = 0.42f, nitroThreshold = 34f, nitroCooldownBias = 1.02f,
            defenseAggression = 0.64f, overtakeBoldness = 0.72f, mistakePatternSeed = 59, initialNitroCharge = 40f
        ),
        // França — agile chicane speed & bold dive-bombs
        AiPilotProfile(
            name = "C. MOREAU", countryCode = "FR",
            preferredCarId = ShowroomCarId.VULCAN_GT3,
            paintHex = 0xFF1B65B8L, rimStyle = RimStyle.SPLIT_FIVE, spoilerStyle = SpoilerStyle.GT_WING,
            paceOffset = 1.005f, lineOffsetBias = -0.52f, brakingAggression = 1.10f, apexCut = 1.06f,
            driftTendency = 0.50f, nitroThreshold = 26f, nitroCooldownBias = 0.90f,
            defenseAggression = 0.68f, overtakeBoldness = 0.86f, mistakePatternSeed = 71, initialNitroCharge = 52f
        ),
        // Espanha — tenacious wheel-to-wheel instinct, clever corner defense
        AiPilotProfile(
            name = "D. NAVARRO", countryCode = "ES",
            preferredCarId = ShowroomCarId.MONZA_RS,
            paintHex = 0xFFE65319L, rimStyle = RimStyle.TURBOFAN, spoilerStyle = SpoilerStyle.DUCKTAIL,
            paceOffset = 1.018f, lineOffsetBias = 0.28f, brakingAggression = 1.09f, apexCut = 1.10f,
            driftTendency = 0.58f, nitroThreshold = 28f, nitroCooldownBias = 0.86f,
            defenseAggression = 0.95f, overtakeBoldness = 0.84f, mistakePatternSeed = 83, initialNitroCharge = 36f
        ),
        // Austrália — fearless big-angle drifts & heavy throttle exits
        AiPilotProfile(
            name = "N. CALLAHAN", countryCode = "AU",
            preferredCarId = ShowroomCarId.TITAN_V8,
            paintHex = 0xFFD89A1CL, rimStyle = RimStyle.DEEP_MESH, spoilerStyle = SpoilerStyle.CLEAN_LIP,
            paceOffset = 0.988f, lineOffsetBias = -0.62f, brakingAggression = 1.16f, apexCut = 0.92f,
            driftTendency = 0.92f, nitroThreshold = 22f, nitroCooldownBias = 0.78f,
            defenseAggression = 0.82f, overtakeBoldness = 0.92f, mistakePatternSeed = 97, initialNitroCharge = 60f
        ),
        // Finlândia — ice-cold speed, ultra-low mistakes, fearless 360° loop pace
        AiPilotProfile(
            name = "E. MAKINEN", countryCode = "FI",
            preferredCarId = ShowroomCarId.KORSEN_V10_LM,
            paintHex = 0xFF0BA5E0L, rimStyle = RimStyle.TURBOFAN, spoilerStyle = SpoilerStyle.GT_WING,
            paceOffset = 1.032f, lineOffsetBias = 0.06f, brakingAggression = 1.04f, apexCut = 1.15f,
            driftTendency = 0.64f, nitroThreshold = 32f, nitroCooldownBias = 0.88f,
            defenseAggression = 0.58f, overtakeBoldness = 0.76f, mistakePatternSeed = 109, initialNitroCharge = 42f
        ),
        // Estados Unidos — wide sweeping momentum & roaring straightaway pushes
        AiPilotProfile(
            name = "C. MERCER", countryCode = "US",
            preferredCarId = ShowroomCarId.FERATTI_250_GTR,
            paintHex = 0xFF1E3A8AL, rimStyle = RimStyle.DEEP_MESH, spoilerStyle = SpoilerStyle.CLEAN_LIP,
            paceOffset = 0.975f, lineOffsetBias = 0.64f, brakingAggression = 0.96f, apexCut = 0.88f,
            driftTendency = 0.48f, nitroThreshold = 20f, nitroCooldownBias = 0.76f,
            defenseAggression = 0.78f, overtakeBoldness = 0.80f, mistakePatternSeed = 127, initialNitroCharge = 55f
        ),
        // México — smooth defensive wall, patient tire conservation & late surges
        AiPilotProfile(
            name = "S. MENDOZA", countryCode = "MX",
            preferredCarId = ShowroomCarId.MERCEDEZ_300_SLX,
            paintHex = 0xFF68B823L, rimStyle = RimStyle.DEEP_MESH, spoilerStyle = SpoilerStyle.CLEAN_LIP,
            paceOffset = 0.968f, lineOffsetBias = -0.28f, brakingAggression = 0.94f, apexCut = 0.96f,
            driftTendency = 0.36f, nitroThreshold = 42f, nitroCooldownBias = 1.14f,
            defenseAggression = 0.96f, overtakeBoldness = 0.62f, mistakePatternSeed = 149, initialNitroCharge = 30f
        ),
        // Holanda — relentless aggression, instant straight nitro & daring passes
        AiPilotProfile(
            name = "R. DE VRIES", countryCode = "NL",
            preferredCarId = ShowroomCarId.BMV_507_ROADSTER,
            paintHex = 0xFFFF6B00L, rimStyle = RimStyle.SPLIT_FIVE, spoilerStyle = SpoilerStyle.CLEAN_LIP,
            paceOffset = 1.008f, lineOffsetBias = 0.48f, brakingAggression = 1.18f, apexCut = 1.04f,
            driftTendency = 0.60f, nitroThreshold = 18f, nitroCooldownBias = 0.70f,
            defenseAggression = 0.94f, overtakeBoldness = 0.98f, mistakePatternSeed = 163, initialNitroCharge = 64f
        )
    )

    /**
     * Selects 11 unique AI rivals excluding the player's car so all 12 racers on track
     * drive 12 genuinely distinct cars, countries, colors, and personalities!
     */
    fun buildGridRivals(playerCarId: ShowroomCarId): List<AiRivalState> {
        val selected = ALL_PILOTS.filter { it.preferredCarId != playerCarId }.take(11)
        return selected.mapIndexed { idx, p ->
            val lane = p.lineOffsetBias * 3.8f
            AiRivalState(
                name = "${p.name} [${p.countryCode}]",
                carId = p.preferredCarId,
                paintHex = p.paintHex,
                progress = 0f,
                lap = 1,
                lateralOffset = lane,
                targetLane = lane,
                baseSpeedFactor = p.paceOffset,
                difficulty = p.paceOffset,
                pilotProfile = p,
                nitroCharge = p.initialNitroCharge
            )
        }
    }
}
