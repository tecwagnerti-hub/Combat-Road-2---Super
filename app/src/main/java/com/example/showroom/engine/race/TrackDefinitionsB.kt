package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.model.TrackBiome
import com.example.showroom.engine.model.TrackEnvironmentTheme
import com.example.showroom.engine.model.TrackWeather

internal object TrackDefinitionsB {

    private fun cp(
        x: Float, y: Float, z: Float, hw: Float, sector: String,
        bridge: Boolean = false, tunnel: Boolean = false, bank: Float? = null
    ) = TrackControlPoint(Vec3(x, y, z), hw, sector, bridge, tunnel, false, bank)

    /**
     * 5. Monte Carlo — Circuit de Monaco
     * Tight harbor street circuit, Sainte Dévote, Casino Square, Mirabeau/Fairmont hairpin,
     * covered Tunnel with amber ceiling lights, Swimming Pool chicane, Rascasse.
     */
    val MONACO = TrackDefinition(
        id = "monaco",
        name = "Monte Carlo",
        theme = TrackEnvironmentTheme(
            biome = TrackBiome.MONACO_HARBOR,
            weather = TrackWeather.CLEAR_DAY,
            skyZenithHex = 0x1655A6,
            skyMidHex = 0x4E9BE0,
            skyHorizonHex = 0xD2EAFA,
            sunColorHex = 0xFFF7E5,
            sunDirX = 0.50f, sunDirY = 0.72f, sunDirZ = -0.48f,
            fillColorHex = 0x70B7EA,
            rimColorHex = 0xFFE3B3,
            fogColorHex = 0xBDD8EE,
            fogDensity = 0.00044f,
            ambientStrength = 0.48f,
            keyIntensity = 1.62f,
            grassNearHex = 0x206896, // Mediterranean harbor water!
            grassFarHex = 0x144B73,
            cliffHex = 0xC9B99F,
            kerbPrimaryHex = 0xD62424,
            kerbSecondaryHex = 0xFFFFFF,
            barrierHex = 0xB8C2CC,
            accentGlowHex = 0xFF9F1C,
            secondaryGlowHex = 0x38BDF8,
            asphaltTintHex = 0x272B33,
            isNightOrDusk = false,
            gripMultiplier = 0.96f // street asphalt
        ),
        horizontalScale = 1.85f,
        elevationScale = 1.45f,
        widthScale = 1.02f, // narrower thrilling street circuit!
        subdivisionsPerSpan = 30,
        hasTunnel = true,
        terrainBankStrength = 0.95f,
        controlPoints = listOf(
            // Pit straight along harborfront
            cp(0f, 3f, -120f, 10.6f, "RETA DO PORTO"),
            cp(0f, 3f, -25f, 10.6f, "LARGADA / CHEGADA"),
            cp(0f, 4f, 65f, 10.4f, "SAINTE DÉVOTE"),
            // Sainte Dévote sharp right uphill climb
            cp(28f, 9f, 125f, 10.0f, "SAINTE DÉVOTE"),
            cp(52f, 18f, 195f, 10.2f, "BEAURIVAGE"),
            // Casino Square sweeping crest
            cp(105f, 24f, 232f, 10.2f, "PRAÇA DO CASSINO"),
            cp(168f, 23f, 212f, 10.0f, "PRAÇA DO CASSINO"),
            // Mirabeau drop into Fairmont Hairpin
            cp(195f, 17f, 162f, 9.8f, "MIRABEAU"),
            cp(162f, 12f, 122f, 9.6f, "HAIRPIN FAIRMONT"),
            cp(122f, 9f, 145f, 9.6f, "HAIRPIN FAIRMONT"),
            cp(145f, 6f, 82f, 9.8f, "PORTIER"),
            cp(195f, 4f, 32f, 10.0f, "ENTRADA DO TÚNEL", tunnel = true),
            // Iconic covered Monaco Tunnel curving along seafront!
            cp(202f, 4f, -45f, 10.4f, "TÚNEL DE MÔNACO", tunnel = true),
            cp(168f, 4f, -125f, 10.4f, "TÚNEL DE MÔNACO", tunnel = true),
            cp(115f, 3.5f, -172f, 10.4f, "TÚNEL DE MÔNACO", tunnel = true),
            // Nouvelle Chicane exit
            cp(68f, 3f, -182f, 10.2f, "NOUVELLE CHICANE"),
            cp(32f, 3f, -155f, 10.0f, "TABAC"),
            // Swimming Pool harbor chicane
            cp(-28f, 3f, -185f, 10.0f, "PISCINA"),
            cp(-72f, 3f, -162f, 10.0f, "PISCINA"),
            // Rascasse tight harbor hairpin
            cp(-92f, 3f, -212f, 9.8f, "LA RASCASSE"),
            cp(-48f, 3f, -242f, 9.8f, "LA RASCASSE"),
            cp(-2f, 3f, -210f, 10.4f, "ANTHONY NOGHÈS")
        )
    )

    /**
     * 6. Autodromo Nazionale Monza (Italy)
     * The Temple of Speed! High-speed forest straightaways, chicanes, Lesmo 1 & 2, Ascari, Parabolica.
     */
    val MONZA = TrackDefinition(
        id = "monza",
        name = "Autodromo di Monza",
        theme = TrackEnvironmentTheme(
            biome = TrackBiome.MONZA_ROYAL_PARK,
            weather = TrackWeather.CLEAR_DAY,
            skyZenithHex = 0x1D5BA8,
            skyMidHex = 0x5C98D9,
            skyHorizonHex = 0xDAE7F2,
            sunColorHex = 0xFFF3D1,
            sunDirX = 0.60f, sunDirY = 0.62f, sunDirZ = 0.50f,
            fillColorHex = 0x7BAFD6,
            rimColorHex = 0xFFCE73,
            fogColorHex = 0xC6D8E3,
            fogDensity = 0.00048f,
            ambientStrength = 0.45f,
            keyIntensity = 1.62f,
            grassNearHex = 0x2F662B,
            grassFarHex = 0x244E20,
            cliffHex = 0x56684E,
            kerbPrimaryHex = 0x0F8A43, // Italian flag kerb!
            kerbSecondaryHex = 0xDC2626,
            barrierHex = 0xE2E8F0,
            accentGlowHex = 0x10B981,
            secondaryGlowHex = 0xEF4444,
            asphaltTintHex = 0x23272E,
            isNightOrDusk = false,
            gripMultiplier = 1.03f
        ),
        horizontalScale = 2.65f,
        elevationScale = 1.05f,
        widthScale = 1.22f,
        subdivisionsPerSpan = 28,
        terrainBankStrength = 1.10f,
        controlPoints = listOf(
            // Enormous Rettifilo Tribune main straight
            cp(0f, 3f, -195f, 12.6f, "RETA PRINCIPAL"),
            cp(0f, 3f, -45f, 12.6f, "LARGADA / CHEGADA"),
            cp(0f, 3f, 105f, 12.6f, "RETA PRINCIPAL"),
            cp(0f, 3f, 245f, 12.2f, "VARIANTE DEL RETTIFILO"),
            // Chicane 1 (tight right-left)
            cp(28f, 3f, 278f, 11.4f, "VARIANTE DEL RETTIFILO"),
            cp(18f, 3f, 322f, 11.8f, "CURVA GRANDE"),
            // Iconic flat-out sweeping Curva Grande
            cp(72f, 4f, 385f, 12.2f, "CURVA GRANDE"),
            cp(165f, 4f, 392f, 12.2f, "CURVA GRANDE"),
            cp(248f, 3f, 338f, 12.0f, "VARIANTE DELLA ROGGIA"),
            // Roggia chicane
            cp(255f, 3f, 278f, 11.4f, "VARIANTE DELLA ROGGIA"),
            cp(288f, 3f, 242f, 11.8f, "LESMO 1"),
            // Lesmo 1 & Lesmo 2 (fast double right through forest)
            cp(328f, 4f, 185f, 11.8f, "LESMO 1"),
            cp(312f, 4f, 125f, 11.6f, "LESMO 2"),
            cp(262f, 3f, 82f, 11.6f, "LESMO 2"),
            // Serraglio high-speed straight downhill
            cp(228f, 2.5f, -35f, 12.2f, "CURVA DEL SERRAGLIO"),
            cp(215f, 2.5f, -152f, 12.2f, "VARIANTE ASCARI"),
            // Ascari flowing left-right-left chicane
            cp(185f, 3f, -212f, 11.8f, "VARIANTE ASCARI"),
            cp(212f, 3f, -268f, 11.8f, "VARIANTE ASCARI"),
            cp(175f, 3f, -328f, 12.2f, "RETA OPOSTA"),
            // Long back straight toward Parabolica
            cp(105f, 3f, -368f, 12.4f, "RETA OPOSTA"),
            cp(28f, 3f, -385f, 12.4f, "CURVA PARABOLICA"),
            // Iconic sweeping Parabolica back to main straight
            cp(-25f, 3.5f, -365f, 12.4f, "CURVA PARABOLICA"),
            cp(-38f, 3.5f, -305f, 12.4f, "CURVA PARABOLICA"),
            cp(-12f, 3f, -252f, 12.6f, "RETA PRINCIPAL")
        )
    )

    /**
     * 7. Suzuka Circuit (Japan)
     * Authentic Figure-8 layout with an elevated CROSSOVER BRIDGE, S-curves, Dunlop, Degner,
     * Hairpin, Spoon, flat-out 130R, and Casio Triangle! Sunset Japanese dusk atmosphere.
     */
    val SUZUKA = TrackDefinition(
        id = "suzuka",
        name = "Suzuka Circuit",
        theme = TrackEnvironmentTheme(
            biome = TrackBiome.SUZUKA_JAPAN,
            weather = TrackWeather.SUNSET_GLOW,
            skyZenithHex = 0x202759,
            skyMidHex = 0x7A4770,
            skyHorizonHex = 0xF08B56,
            sunColorHex = 0xFFAC66,
            sunDirX = -0.68f, sunDirY = 0.22f, sunDirZ = 0.70f,
            fillColorHex = 0x6C5A96,
            rimColorHex = 0xFF8C42,
            fogColorHex = 0xBA7262,
            fogDensity = 0.00056f,
            ambientStrength = 0.39f,
            keyIntensity = 1.48f,
            grassNearHex = 0x2E5934,
            grassFarHex = 0x2B4236,
            cliffHex = 0x5C4D4B,
            kerbPrimaryHex = 0xE63946,
            kerbSecondaryHex = 0xF8FAFC,
            barrierHex = 0xE2E8F0,
            accentGlowHex = 0xFF7B54,
            secondaryGlowHex = 0xF472B6, // cherry blossom accent!
            asphaltTintHex = 0x22252E,
            isNightOrDusk = true,
            gripMultiplier = 1.02f
        ),
        horizontalScale = 2.35f,
        elevationScale = 1.35f,
        widthScale = 1.18f,
        subdivisionsPerSpan = 30,
        hasBridgeOverpass = true,
        hasTunnel = true,
        terrainBankStrength = 1.05f,
        controlPoints = listOf(
            // Main straight descending to T1-T2
            cp(0f, 7f, -135f, 12.0f, "RETA DOS BOXES"),
            cp(0f, 5f, -15f, 12.0f, "LARGADA / CHEGADA"),
            cp(2f, 4f, 115f, 12.0f, "CURVA 1-2"),
            cp(52f, 4f, 185f, 11.4f, "CURVA 1-2"),
            // Famous rhythmic S-Curves climbing up
            cp(115f, 6f, 162f, 11.0f, "S DE SUZUKA"),
            cp(138f, 8f, 108f, 11.0f, "S DE SUZUKA"),
            cp(195f, 10f, 92f, 11.0f, "S DE SUZUKA"),
            cp(218f, 12f, 32f, 11.2f, "CURVA DUNLOP"),
            // Dunlop sweeping uphill right -> Degner 1 & 2
            cp(248f, 14f, -45f, 11.2f, "CURVA DUNLOP"),
            cp(212f, 13f, -112f, 11.0f, "DEGNER 1-2"),
            // Passing UNDER the Crossover Bridge at (125, y=3.5, z=-115) -> Illuminated Mountain Tunnel!
            cp(165f, 5f, -115f, 11.4f, "SOB A PONTE EM 8"),
            cp(122f, 3.5f, -115f, 11.4f, "SOB A PONTE EM 8"),
            cp(78f, 4f, -115f, 11.4f, "TÚNEL DA MONTANHA", tunnel = true),
            // West Loop: illuminated concrete tunnel replacing clipping hillside -> Hairpin
            cp(32f, 6f, -162f, 11.2f, "TÚNEL DA MONTANHA", tunnel = true),
            cp(55f, 8f, -218f, 11.2f, "200R"),
            cp(125f, 9f, -255f, 11.4f, "200R"),
            cp(195f, 10f, -295f, 11.6f, "SPOON CURVE"),
            cp(225f, 11f, -245f, 11.6f, "SPOON CURVE"),
            cp(215f, 14f, -185f, 11.8f, "SUBIDA DA PONTE", bridge = true),
            // ELEVATED CROSSOVER BRIDGE flying RIGHT OVER (122, y=19, z=-115)! (~15.5m vertical clearance!)
            cp(145f, 19f, -135f, 11.8f, "PONTE DE SUZUKA", bridge = true),
            cp(122f, 19.5f, -115f, 11.8f, "PONTE DE SUZUKA", bridge = true),
            cp(95f, 18.5f, -92f, 11.8f, "PONTE DE SUZUKA", bridge = true),
            cp(52f, 14f, -62f, 11.8f, "RETA 130R", bridge = true),
            // High-speed 130R left-hander into Casio Triangle chicane
            cp(-28f, 10f, -25f, 11.8f, "CURVA 130R"),
            cp(-112f, 8f, -55f, 11.8f, "CURVA 130R"),
            cp(-142f, 8f, -115f, 11.4f, "CASIO TRIANGLE"),
            cp(-92f, 8f, -148f, 11.4f, "CASIO TRIANGLE"),
            cp(-32f, 7.5f, -168f, 12.0f, "RETA DOS BOXES")
        )
    )

    /**
     * 8. Silverstone Metro 360° — Futuristic Giant Metropolis
     * High-speed Silverstone GP-inspired flow with a GIANT 360° VERTICAL STEEL LOOP ("Globo da Morte")
     * where cars drive fully upside-down, nitro boost pads EVERYWHERE, glowing skyscrapers, neon night!
     */
    val SILVERSTONE_METRO_LOOP = TrackDefinition(
        id = "silverstone_metro_loop",
        name = "Silverstone Metro 360°",
        theme = TrackEnvironmentTheme(
            biome = TrackBiome.SILVERSTONE_METRO,
            weather = TrackWeather.NEON_NIGHT,
            skyZenithHex = 0x060A18,
            skyMidHex = 0x101E3F,
            skyHorizonHex = 0x264475,
            sunColorHex = 0x7CE7FF,
            sunDirX = 0.25f, sunDirY = 0.55f, sunDirZ = 0.80f,
            fillColorHex = 0x3B82F6,
            rimColorHex = 0xFF5E1A,
            fogColorHex = 0x142240,
            fogDensity = 0.00046f,
            ambientStrength = 0.36f,
            keyIntensity = 1.38f,
            grassNearHex = 0x0E1629,
            grassFarHex = 0x0A1020,
            cliffHex = 0x1F2D4A,
            kerbPrimaryHex = 0x00E5FF,
            kerbSecondaryHex = 0xFF6B00,
            barrierHex = 0x22D3EE,
            accentGlowHex = 0x00E5FF,
            secondaryGlowHex = 0xFF5E1A,
            asphaltTintHex = 0x161B26,
            isNightOrDusk = true,
            gripMultiplier = 1.08f // futuristic high-downforce magnetic asphalt!
        ),
        horizontalScale = 2.4f,
        elevationScale = 1.2f,
        widthScale = 1.32f,
        subdivisionsPerSpan = 28,
        hasLoop360 = true,
        boostPadSpacingMeters = 195f, // Nitro boost pads EVERYWHERE across the metropolis!
        terrainBankStrength = 0.70f,
        loopSpec = Loop360Spec(
            afterControlIndex = 2, // right down the main skyline straight for pure spectacle!
            radius = 62f,
            lateralShift = 67.2f,
            segments = 96,
            halfWidth = 14.4f,
            sectorName = "LOOPING 360° GLOBO DA MORTE"
        ),
        controlPoints = listOf(
            // Hamilton Straight accelerating straight into the GIANT 360° LOOP!
            cp(0f, 3f, -210f, 14.4f, "RETA HAMILTON"),
            cp(0f, 3f, -75f, 14.4f, "LARGADA / CHEGADA"),
            cp(0f, 3f, 65f, 14.4f, "ACESSO AO LOOP 360°"),
            // ---> Analytical 360° vertical loop injected here (lateral shift = +67.2m world = +28.0f unscaled) <---
            cp(28f, 3f, 195f, 14.2f, "SAÍDA DO LOOP 360°"),
            // Abbey & Farm ultra-fast sweepers through skyscraper canyon
            cp(68f, 4f, 295f, 13.4f, "ABBEY METRO"),
            cp(145f, 5f, 325f, 13.0f, "VILLAGE & LOOP"),
            cp(215f, 6f, 275f, 12.8f, "BROOKLANDS"),
            // Wellington Straight with full nitro strips
            cp(265f, 6f, 175f, 13.4f, "RETA WELLINGTON"),
            cp(275f, 5f, 35f, 13.4f, "RETA WELLINGTON"),
            // Luffield & Woodcote glowing plaza
            cp(235f, 5f, -72f, 13.0f, "LUFFIELD PLAZA"),
            cp(165f, 4f, -62f, 12.8f, "WOODCOTE"),
            // Copse -> Maggotts -> Becketts high-speed neon Esses
            cp(152f, 6f, -155f, 13.0f, "COPSE NEON"),
            cp(205f, 8f, -242f, 13.0f, "MAGGOTTS"),
            cp(148f, 7f, -315f, 13.0f, "BECKETTS"),
            cp(78f, 5f, -285f, 13.0f, "CHAPEL"),
            // Hangar Straight -> Stowe -> Vale -> Club back to skyline straight
            cp(15f, 4f, -355f, 13.6f, "HANGAR STRAIGHT"),
            cp(-115f, 4f, -372f, 13.6f, "HANGAR STRAIGHT"),
            cp(-205f, 5f, -312f, 13.2f, "STOWE TOWER"),
            cp(-185f, 4f, -215f, 12.8f, "VALE & CLUB"),
            cp(-118f, 3f, -248f, 13.0f, "CLUB CHICANE"),
            cp(-45f, 3f, -268f, 13.8f, "RETA HAMILTON")
        )
    )
}
