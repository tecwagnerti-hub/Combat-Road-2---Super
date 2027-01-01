package com.example.showroom.engine.model

import com.example.showroom.engine.math.Color4

/**
 * Pure Kotlin models for the standalone 3D Showroom engine.
 * Can be imported directly into any Android game without Compose dependencies.
 */

enum class ShowroomCarId(
    val displayName: String,
    val manufacturer: String,
    val carClass: String,
    val year: Int,
    val horsepower: Int,
    val topSpeedKmh: Int,
    val zeroToHundred: Float,
    val weightKg: Int,
    val powerScore: Float,
    val speedScore: Float,
    val accelScore: Float,
    val gripScore: Float,
    val defaultPaintIndex: Int,
    val defaultSpoiler: SpoilerStyle,
    val defaultRim: RimStyle,
    val wheelBase: Float,
    val trackHalfWidth: Float,
    val wheelRadius: Float
) {
    FORD_GT_2017(
        displayName = "FORTE GT-R '17",
        manufacturer = "FORTE MOTORSPORT",
        carClass = "SUPERCAR LE MANS",
        year = 2017,
        horsepower = 656,
        topSpeedKmh = 348,
        zeroToHundred = 2.8f,
        weightKg = 1385,
        powerScore = 0.90f,
        speedScore = 0.95f,
        accelScore = 0.93f,
        gripScore = 0.97f,
        defaultPaintIndex = 0,
        defaultSpoiler = SpoilerStyle.GT_WING,
        defaultRim = RimStyle.SPLIT_FIVE,
        wheelBase = 2.71f,
        trackHalfWidth = 0.93f,
        wheelRadius = 0.36f
    ),
    AVENTADOR_SVJ(
        displayName = "VENTADOR SVX",
        manufacturer = "LAMBERO AUTOMOBILI",
        carClass = "HYPER V12",
        year = 2020,
        horsepower = 770,
        topSpeedKmh = 351,
        zeroToHundred = 2.6f,
        weightKg = 1525,
        powerScore = 0.97f,
        speedScore = 0.97f,
        accelScore = 0.98f,
        gripScore = 0.94f,
        defaultPaintIndex = 1,
        defaultSpoiler = SpoilerStyle.GT_WING,
        defaultRim = RimStyle.DEEP_MESH,
        wheelBase = 2.70f,
        trackHalfWidth = 0.965f,
        wheelRadius = 0.368f
    ),
    VULCAN_GT3(
        displayName = "VULCAN GT3",
        manufacturer = "KORSEN MOTORSPORT",
        carClass = "CLASSE GT3",
        year = 2025,
        horsepower = 685,
        topSpeedKmh = 338,
        zeroToHundred = 2.8f,
        weightKg = 1260,
        powerScore = 0.88f,
        speedScore = 0.92f,
        accelScore = 0.94f,
        gripScore = 0.96f,
        defaultPaintIndex = 2,
        defaultSpoiler = SpoilerStyle.GT_WING,
        defaultRim = RimStyle.SPLIT_FIVE,
        wheelBase = 2.74f,
        trackHalfWidth = 0.93f,
        wheelRadius = 0.36f
    ),
    MONZA_RS(
        displayName = "MONZA RS",
        manufacturer = "VALENTINO CORSA",
        carClass = "HYPER STREET",
        year = 2026,
        horsepower = 780,
        topSpeedKmh = 356,
        zeroToHundred = 2.5f,
        weightKg = 1320,
        powerScore = 0.96f,
        speedScore = 0.98f,
        accelScore = 0.98f,
        gripScore = 0.89f,
        defaultPaintIndex = 3,
        defaultSpoiler = SpoilerStyle.DUCKTAIL,
        defaultRim = RimStyle.TURBOFAN,
        wheelBase = 2.70f,
        trackHalfWidth = 0.955f,
        wheelRadius = 0.365f
    ),
    TITAN_V8(
        displayName = "TITAN V8",
        manufacturer = "IRONWORKS R&D",
        carClass = "TRANS-AM PRO",
        year = 2024,
        horsepower = 610,
        topSpeedKmh = 312,
        zeroToHundred = 3.2f,
        weightKg = 1410,
        powerScore = 0.82f,
        speedScore = 0.80f,
        accelScore = 0.85f,
        gripScore = 0.78f,
        defaultPaintIndex = 6,
        defaultSpoiler = SpoilerStyle.CLEAN_LIP,
        defaultRim = RimStyle.DEEP_MESH,
        wheelBase = 2.82f,
        trackHalfWidth = 0.92f,
        wheelRadius = 0.37f
    ),
    FERATTI_488_GTX(
        displayName = "FERATTI 488 GTX",
        manufacturer = "FERATTI CORSA",
        carClass = "SUPERCAR V8",
        year = 2019,
        horsepower = 670,
        topSpeedKmh = 330,
        zeroToHundred = 3.0f,
        weightKg = 1370,
        powerScore = 0.91f,
        speedScore = 0.92f,
        accelScore = 0.92f,
        gripScore = 0.94f,
        defaultPaintIndex = 13,
        defaultSpoiler = SpoilerStyle.CLEAN_LIP,
        defaultRim = RimStyle.SPLIT_FIVE,
        wheelBase = 2.65f,
        trackHalfWidth = 0.94f,
        wheelRadius = 0.356f
    ),
    PORSCHA_911_RS(
        displayName = "PORSCHA 911 RS",
        manufacturer = "PORSCHA STUTTGART",
        carClass = "TRACK COUPE",
        year = 2023,
        horsepower = 525,
        topSpeedKmh = 318,
        zeroToHundred = 3.1f,
        weightKg = 1435,
        powerScore = 0.80f,
        speedScore = 0.88f,
        accelScore = 0.91f,
        gripScore = 0.98f,
        defaultPaintIndex = 10,
        defaultSpoiler = SpoilerStyle.GT_WING,
        defaultRim = RimStyle.SPLIT_FIVE,
        wheelBase = 2.46f,
        trackHalfWidth = 0.915f,
        wheelRadius = 0.356f
    ),
    JAGUARD_FTYPE_R(
        displayName = "JAGUARD F-TYPE R",
        manufacturer = "JAGUARD BRITAIN",
        carClass = "GT COUPE V8",
        year = 2022,
        horsepower = 575,
        topSpeedKmh = 300,
        zeroToHundred = 3.5f,
        weightKg = 1660,
        powerScore = 0.84f,
        speedScore = 0.84f,
        accelScore = 0.86f,
        gripScore = 0.88f,
        defaultPaintIndex = 11,
        defaultSpoiler = SpoilerStyle.DUCKTAIL,
        defaultRim = RimStyle.SPLIT_FIVE,
        wheelBase = 2.62f,
        trackHalfWidth = 0.905f,
        wheelRadius = 0.358f
    ),
    FERATTI_250_GTR(
        displayName = "FERATTI 250 GTR",
        manufacturer = "FERATTI CLASSICO",
        carClass = "CLÁSSICO LE MANS",
        year = 1962,
        horsepower = 300,
        topSpeedKmh = 280,
        zeroToHundred = 5.4f,
        weightKg = 880,
        powerScore = 0.62f,
        speedScore = 0.78f,
        accelScore = 0.66f,
        gripScore = 0.76f,
        defaultPaintIndex = 13,
        defaultSpoiler = SpoilerStyle.CLEAN_LIP,
        defaultRim = RimStyle.DEEP_MESH,
        wheelBase = 2.42f,
        trackHalfWidth = 0.825f,
        wheelRadius = 0.345f
    ),
    MERCEDEZ_300_SLX(
        displayName = "MERCEDEZ 300 SLX",
        manufacturer = "MERCEDEZ WERKS",
        carClass = "ÍCONE GULLWING",
        year = 1955,
        horsepower = 240,
        topSpeedKmh = 260,
        zeroToHundred = 7.2f,
        weightKg = 1295,
        powerScore = 0.52f,
        speedScore = 0.70f,
        accelScore = 0.56f,
        gripScore = 0.70f,
        defaultPaintIndex = 12,
        defaultSpoiler = SpoilerStyle.CLEAN_LIP,
        defaultRim = RimStyle.DEEP_MESH,
        wheelBase = 2.44f,
        trackHalfWidth = 0.83f,
        wheelRadius = 0.348f
    ),
    BMV_507_ROADSTER(
        displayName = "BMV 507 ROADSTER",
        manufacturer = "BMV BAVARIA",
        carClass = "CLÁSSICO ROADSTER",
        year = 1957,
        horsepower = 150,
        topSpeedKmh = 220,
        zeroToHundred = 8.8f,
        weightKg = 1330,
        powerScore = 0.44f,
        speedScore = 0.60f,
        accelScore = 0.48f,
        gripScore = 0.68f,
        defaultPaintIndex = 14,
        defaultSpoiler = SpoilerStyle.CLEAN_LIP,
        defaultRim = RimStyle.DEEP_MESH,
        wheelBase = 2.48f,
        trackHalfWidth = 0.83f,
        wheelRadius = 0.345f
    ),
    KORSEN_V10_LM(
        displayName = "KORSEN V10 LM",
        manufacturer = "KORSEN PROTOTYPE",
        carClass = "HYPER V10 LM",
        year = 2026,
        horsepower = 740,
        topSpeedKmh = 354,
        zeroToHundred = 2.6f,
        weightKg = 1290,
        powerScore = 0.95f,
        speedScore = 0.97f,
        accelScore = 0.96f,
        gripScore = 0.96f,
        defaultPaintIndex = 4,
        defaultSpoiler = SpoilerStyle.GT_WING,
        defaultRim = RimStyle.TURBOFAN,
        wheelBase = 2.72f,
        trackHalfWidth = 0.935f,
        wheelRadius = 0.362f
    )
}

data class PaintSwatch(
    val id: String,
    val label: String,
    val hex: Long,
    val accentHex: Long,
    val caliperHex: Long,
    val metallic: Float,
    val roughness: Float,
    val clearCoat: Float
)

val SHOWROOM_PAINTS: List<PaintSwatch> = listOf(
    PaintSwatch("ford_liquid_blue", "Azul Liquid GT", 0xFF0BA5E0, 0xFF10141B, 0xFFE6C229, metallic = 0.58f, roughness = 0.18f, clearCoat = 1.0f),
    PaintSwatch("svj_rosso_mars", "Rosso SVJ", 0xFFD9262A, 0xFF14171D, 0xFFF2C94C, metallic = 0.55f, roughness = 0.20f, clearCoat = 1.0f),
    PaintSwatch("apex_orange", "Laranja Apex", 0xFFE65319, 0xFF1A1E24, 0xFFFFB703, metallic = 0.65f, roughness = 0.22f, clearCoat = 1.0f),
    PaintSwatch("rosso_corsa", "Vermelho Corsa", 0xFFCC1F2D, 0xFF15171C, 0xFFF2C94C, metallic = 0.55f, roughness = 0.20f, clearCoat = 1.0f),
    PaintSwatch("cobalt_steel", "Azul Cobalto", 0xFF1B65B8, 0xFF0E131B, 0xFFFF6B1A, metallic = 0.78f, roughness = 0.22f, clearCoat = 0.95f),
    PaintSwatch("arctic_pearl", "Branco Pérola", 0xFFDCE3EB, 0xFF1B2029, 0xFFE63946, metallic = 0.35f, roughness = 0.20f, clearCoat = 1.0f),
    PaintSwatch("gunmetal_matte", "Titânio Fosco", 0xFF47515E, 0xFFFF5E1A, 0xFFFF5E1A, metallic = 0.72f, roughness = 0.52f, clearCoat = 0.20f),
    PaintSwatch("acid_lime", "Verde Circuito", 0xFF68B823, 0xFF14181E, 0xFFFFD166, metallic = 0.58f, roughness = 0.24f, clearCoat = 0.95f),
    PaintSwatch("midnight_obsidian", "Ônix Carbono", 0xFF181D26, 0xFFFF5E1A, 0xFF22D3EE, metallic = 0.85f, roughness = 0.28f, clearCoat = 0.90f),
    PaintSwatch("solar_gold", "Ouro Metálico", 0xFFD89A1C, 0xFF1A1D24, 0xFFD92638, metallic = 0.88f, roughness = 0.20f, clearCoat = 1.0f),
    PaintSwatch("guards_yellow", "Amarelo Signal", 0xFFF0B814, 0xFF14181E, 0xFFD9262A, metallic = 0.38f, roughness = 0.20f, clearCoat = 1.0f),
    PaintSwatch("british_racing_green", "Verde Britânico", 0xFF134B32, 0xFFD2DBE3, 0xFFFF6B1A, metallic = 0.70f, roughness = 0.19f, clearCoat = 1.0f),
    PaintSwatch("silver_arrow", "Prata Arrow", 0xFFB8C2CE, 0xFF9E1F2A, 0xFFD9262A, metallic = 0.86f, roughness = 0.18f, clearCoat = 1.0f),
    PaintSwatch("vintage_rosso", "Rosso Clássico", 0xFF9E161E, 0xFFDCE3EB, 0xFFB8C2CE, metallic = 0.46f, roughness = 0.21f, clearCoat = 1.0f),
    PaintSwatch("pearl_ivory", "Marfim Pérola", 0xFFE8E2D5, 0xFF8C5B32, 0xFF4F5966, metallic = 0.28f, roughness = 0.20f, clearCoat = 1.0f)
)

enum class RimStyle(val label: String) {
    SPLIT_FIVE("5 Raios GT"),
    TURBOFAN("Turbofan"),
    DEEP_MESH("Raiada Pro"),
    BBS_MESH("BBS Y-Mesh"),
    TE37_SIX("6 Raios TE"),
    CENTERLOCK_GT3("GT3 Mono"),
    TURBINE_AERO("Turbina Aero"),
    DEEP_DISH_FIVE("Tala Funda 5")
}

enum class SpoilerStyle(val label: String) {
    GT_WING("Asa GT3"),
    DUCKTAIL("Ducktail"),
    CLEAN_LIP("Limpo"),
    SWAN_NECK("Swan-Neck"),
    TIME_ATTACK("Time Attack"),
    WHALE_TAIL("Whale Tail"),
    LOW_CARBON_BLADE("Lâmina Baixa"),
    TWIN_PLANE_GT("Dupla Asa GT")
}

enum class SkirtStyle(val label: String) {
    NONE("Sem Saia"),
    STREET("Street"),
    CARBON_GT("Carbon GT"),
    WIDE_AERO("Wide Aero")
}

enum class DecalStyle(val label: String) {
    NONE("Limpo"),
    DUAL_STRIPS("Faixas Duplas"),
    SIDE_BOLT("Raio Lateral"),
    APEX_CHEVRON("Chevron Apex"),
    CHECKER_TAIL("Quadriculado")
}

enum class CameraPreset(
    val label: String,
    val yawDeg: Float,
    val pitchDeg: Float,
    val distance: Float,
    val targetX: Float = 0f,
    val targetY: Float = 0.62f,
    val targetZ: Float = 0f,
    val fovDeg: Float = 44f
) {
    HERO_THREE_QUARTER("3/4 Herói", 38f, 11f, 5.45f, 0f, 0.56f, 0.12f, 44f),
    FRONT_AGGRESSIVE("Frente", 12f, 7f, 4.75f, 0f, 0.50f, 0.38f, 42f),
    REAR_DIFFUSER("Traseira", 148f, 13f, 5.10f, 0f, 0.58f, -0.25f, 44f),
    WHEEL_DETAIL("Roda", 68f, 4.5f, 3.05f, 0.72f, 0.36f, 1.18f, 36f),
    SIDE_PROFILE("Perfil", 90f, 7.5f, 5.85f, 0f, 0.55f, 0f, 40f),
    TOP_STUDIO("Estúdio", 32f, 44f, 6.20f, 0f, 0.45f, 0f, 42f)
}

enum class GarageLightingPreset(
    val label: String,
    val skyHex: Long,
    val fogHex: Long,
    val keyColorHex: Long,
    val keyIntensity: Float,
    val fillColorHex: Long,
    val fillIntensity: Float,
    val rimColorHex: Long,
    val rimIntensity: Float,
    val floorTintHex: Long,
    val ringGlowHex: Long,
    val ambientStrength: Float,
    val tubeColorHex: Long
) {
    GRID_INDUSTRIAL(
        label = "Garagem Grid",
        skyHex = 0x0A0E14,
        fogHex = 0x0C1118,
        keyColorHex = 0xFFF2DC,
        keyIntensity = 1.35f,
        fillColorHex = 0x6D94C5,
        fillIntensity = 0.58f,
        rimColorHex = 0xFF7B2F,
        rimIntensity = 1.05f,
        floorTintHex = 0x1B212A,
        ringGlowHex = 0xFF651A,
        ambientStrength = 0.28f,
        tubeColorHex = 0xE6F1FF
    ),
    COLD_STUDIO(
        label = "Estúdio Frio",
        skyHex = 0x091018,
        fogHex = 0x0C1520,
        keyColorHex = 0xEBF5FF,
        keyIntensity = 1.45f,
        fillColorHex = 0x4EA8DE,
        fillIntensity = 0.65f,
        rimColorHex = 0x22D3EE,
        rimIntensity = 1.15f,
        floorTintHex = 0x18212D,
        ringGlowHex = 0x22D3EE,
        ambientStrength = 0.30f,
        tubeColorHex = 0xDDF4FF
    ),
    NIGHT_PADDOCK(
        label = "Paddock Noturno",
        skyHex = 0x06070B,
        fogHex = 0x090B12,
        keyColorHex = 0xFFB86C,
        keyIntensity = 1.28f,
        fillColorHex = 0x49567A,
        fillIntensity = 0.45f,
        rimColorHex = 0xFF4757,
        rimIntensity = 1.20f,
        floorTintHex = 0x13161F,
        ringGlowHex = 0xFF3E4D,
        ambientStrength = 0.22f,
        tubeColorHex = 0xFFE2BE
    ),
    GOLDEN_HANGAR(
        label = "Hangar Dourado",
        skyHex = 0x120E0A,
        fogHex = 0x16110C,
        keyColorHex = 0xFFD99C,
        keyIntensity = 1.50f,
        fillColorHex = 0x8AA0B8,
        fillIntensity = 0.48f,
        rimColorHex = 0xFF9F1C,
        rimIntensity = 1.18f,
        floorTintHex = 0x221E1A,
        ringGlowHex = 0xFFB703,
        ambientStrength = 0.29f,
        tubeColorHex = 0xFFF0CF
    )
}

/**
 * Snapshot sent from UI/Game logic into the 3D ShowroomRenderer.
 */
data class CarBuildConfig(
    val carId: ShowroomCarId = ShowroomCarId.FORD_GT_2017,
    val paint: PaintSwatch = SHOWROOM_PAINTS[0],
    val rimStyle: RimStyle = RimStyle.SPLIT_FIVE,
    val spoilerStyle: SpoilerStyle = SpoilerStyle.GT_WING,
    val skirtStyle: SkirtStyle = SkirtStyle.NONE,
    val decalStyle: DecalStyle = DecalStyle.NONE,
    val lighting: GarageLightingPreset = GarageLightingPreset.GRID_INDUSTRIAL
) {
    fun accentColor(): Color4 = Color4.fromHex(paint.accentHex)
    fun paintColor(): Color4 = Color4.fromHex(paint.hex)
    fun caliperColor(): Color4 = Color4.fromHex(paint.caliperHex)
}

enum class RaceMode(val label: String, val shortDesc: String) {
    CIRCUIT("CIRCUITO", "3 voltas • Grid completo"),
    COMBAT_ROAD("COMBAT ROAD", "Power-ups • Estilo Blur"),
    DUEL("DUELO 1V1", "Eliminação • Reta final"),
    TIME_ATTACK("VOLTA RÁPIDA", "Sem tráfego • Recorde"),
    DRIFT("DRIFT", "Pontuação por ângulo")
}

data class RaceTrack(
    val id: String,
    val name: String,
    val country: String,
    val lengthKm: Float,
    val turns: Int,
    val laps: Int,
    val difficulty: String,
    val timeOfDay: String,
    val weatherLabel: String = "Ensolarado",
    val signatureFeature: String = "",
    val hasLoop360: Boolean = false,
    val hasBridgeOverpass: Boolean = false
)

val SHOWROOM_TRACKS: List<RaceTrack> = listOf(
    RaceTrack(
        id = "austin",
        name = "Circuit of the Americas",
        country = "AUSTIN • EUA",
        lengthKm = 5.51f,
        turns = 20,
        laps = 3,
        difficulty = "PRO",
        timeOfDay = "Golden Hour",
        weatherLabel = "Sol dourado",
        signatureFeature = "Subida Curva 1 & Esses"
    ),
    RaceTrack(
        id = "interlagos",
        name = "Interlagos GP",
        country = "SÃO PAULO • BRA",
        lengthKm = 4.31f,
        turns = 15,
        laps = 3,
        difficulty = "MÉDIO",
        timeOfDay = "Tarde Paulista",
        weatherLabel = "Sol dourado",
        signatureFeature = "S do Senna & Subida dos Boxes"
    ),
    RaceTrack(
        id = "catalunya",
        name = "Catalunha GP",
        country = "BARCELONA • ESP",
        lengthKm = 4.66f,
        turns = 16,
        laps = 3,
        difficulty = "MÉDIO",
        timeOfDay = "Tarde Clara",
        weatherLabel = "Ensolarado",
        signatureFeature = "Curvas longas & Campsa"
    ),
    RaceTrack(
        id = "sepang",
        name = "Sepang International",
        country = "MALÁSIA",
        lengthKm = 5.54f,
        turns = 15,
        laps = 3,
        difficulty = "PRO",
        timeOfDay = "Chuva",
        weatherLabel = "Chuva tropical",
        signatureFeature = "Retas duplas & Palmeiras"
    ),
    RaceTrack(
        id = "shanghai",
        name = "Shanghai Int'l",
        country = "XANGAI • CHN",
        lengthKm = 5.45f,
        turns = 16,
        laps = 3,
        difficulty = "PRO",
        timeOfDay = "Crepúsculo",
        weatherLabel = "Nublado leve",
        signatureFeature = "Espiral T1-T3 & Retão"
    ),
    RaceTrack(
        id = "monaco",
        name = "Monte Carlo",
        country = "MÔNACO",
        lengthKm = 3.34f,
        turns = 19,
        laps = 3,
        difficulty = "ELITE",
        timeOfDay = "Meio-dia",
        weatherLabel = "Brisa marinha",
        signatureFeature = "Túnel, Porto & Iates"
    ),
    RaceTrack(
        id = "monza",
        name = "Autodromo di Monza",
        country = "ITÁLIA",
        lengthKm = 5.79f,
        turns = 11,
        laps = 3,
        difficulty = "MÉDIO",
        timeOfDay = "Manhã",
        weatherLabel = "Céu aberto",
        signatureFeature = "Templo da Velocidade"
    ),
    RaceTrack(
        id = "suzuka",
        name = "Suzuka Circuit",
        country = "JAPÃO",
        lengthKm = 5.81f,
        turns = 18,
        laps = 3,
        difficulty = "ELITE",
        timeOfDay = "Pôr do Sol",
        weatherLabel = "Alaranjado",
        signatureFeature = "Ponte em 8 & 130R",
        hasBridgeOverpass = true
    ),
    RaceTrack(
        id = "silverstone_metro_loop",
        name = "Silverstone Metro 360°",
        country = "METRÓPOLE • UK",
        lengthKm = 6.28f,
        turns = 18,
        laps = 3,
        difficulty = "INSANO",
        timeOfDay = "Noite Neon",
        weatherLabel = "Noite chuvosa",
        signatureFeature = "Looping 360° & Nitro x10",
        hasLoop360 = true
    ),
    RaceTrack(
        id = "long_beach_docks",
        name = "Long Beach — Docas",
        country = "EUA • PORTO",
        lengthKm = 4.62f,
        turns = 12,
        laps = 3,
        difficulty = "PRO",
        timeOfDay = "Crepúsculo",
        weatherLabel = "Névoa portuária",
        signatureFeature = "Galpão Industrial & Cais"
    )
)
