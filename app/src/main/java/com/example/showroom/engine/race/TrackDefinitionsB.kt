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
            skyZenithHex = 0x0E60C2,
            skyMidHex = 0x46AAF5,
            skyHorizonHex = 0xDCF2FF,
            sunColorHex = 0xFFF8DF,
            sunDirX = 0.42f, sunDirY = 0.35f, sunDirZ = 0.84f,
            fillColorHex = 0x72C4FF,
            rimColorHex = 0xFFE6AD,
            fogColorHex = 0xC6E3FA,
            fogDensity = 0.00036f,
            ambientStrength = 0.55f,
            keyIntensity = 1.78f,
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
            // Elevated harborfront Pit Straight (cleanly crosses OVER the Piscina underpass tunnel!)
            cp(0f, 11.5f, -120f, 10.6f, "RETA DO PORTO", bridge = true),
            cp(0f, 10.0f, -25f, 10.6f, "LARGADA / CHEGADA"),
            cp(0f, 8.5f, 65f, 10.4f, "SAINTE DÉVOTE"),
            // Sainte Dévote wide uphill climb
            cp(32f, 11f, 130f, 10.2f, "SAINTE DÉVOTE"),
            cp(58f, 18f, 200f, 10.2f, "BEAURIVAGE"),
            // Casino Square sweeping crest
            cp(112f, 24f, 238f, 10.2f, "PRAÇA DO CASSINO"),
            cp(182f, 23f, 218f, 10.2f, "PRAÇA DO CASSINO"),
            // Mirabeau -> wide sweeping Fairmont Hairpin (generous turning radius, zero invading walls!)
            cp(218f, 17f, 165f, 10.0f, "MIRABEAU"),
            cp(196f, 12f, 112f, 10.0f, "HAIRPIN FAIRMONT"),
            cp(142f, 10f, 108f, 10.0f, "HAIRPIN FAIRMONT"),
            cp(148f, 7f, 62f, 10.0f, "PORTIER"),
            cp(202f, 4f, 22f, 10.2f, "ENTRADA DO TÚNEL", tunnel = true),
            // Iconic covered Monaco Tunnel curving along seafront!
            cp(206f, 3.0f, -52f, 10.4f, "TÚNEL DE MÔNACO", tunnel = true),
            cp(172f, 2.5f, -128f, 10.4f, "TÚNEL DE MÔNACO", tunnel = true),
            cp(116f, 2.0f, -172f, 10.4f, "TÚNEL DE MÔNACO", tunnel = true),
            // Nouvelle Chicane -> Tabac underpass diving cleanly UNDER the Pit Straight overpass!
            cp(64f, 1.5f, -178f, 10.2f, "NOUVELLE CHICANE", tunnel = true),
            cp(22f, 1.2f, -162f, 10.2f, "TÚNEL DO PORTO", tunnel = true),
            // Swimming Pool harbor chicane exiting underpass
            cp(-40f, 2.0f, -182f, 10.2f, "PISCINA"),
            cp(-92f, 3.5f, -168f, 10.2f, "PISCINA"),
            // La Rascasse wide sweeping climb back to the Pit Straight deck
            cp(-116f, 7.0f, -218f, 10.0f, "LA RASCASSE"),
            cp(-62f, 10.5f, -252f, 10.2f, "LA RASCASSE"),
            cp(-6f, 12.0f, -214f, 10.4f, "ANTHONY NOGHÈS", bridge = true)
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
            skyZenithHex = 0x1463C4,
            skyMidHex = 0x4EA3F0,
            skyHorizonHex = 0xE2F0FF,
            sunColorHex = 0xFFF4CE,
            sunDirX = 0.40f, sunDirY = 0.32f, sunDirZ = 0.86f,
            fillColorHex = 0x80BBE8,
            rimColorHex = 0xFFD270,
            fogColorHex = 0xCEE2F0,
            fogDensity = 0.00040f,
            ambientStrength = 0.53f,
            keyIntensity = 1.76f,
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
            skyZenithHex = 0x26296B,
            skyMidHex = 0xA84B78,
            skyHorizonHex = 0xFF9C54,
            sunColorHex = 0xFFC470,
            sunDirX = -0.36f, sunDirY = 0.14f, sunDirZ = 0.92f,
            fillColorHex = 0x8062B5,
            rimColorHex = 0xFF8C42,
            fogColorHex = 0xCC7B66,
            fogDensity = 0.00048f,
            ambientStrength = 0.44f,
            keyIntensity = 1.64f,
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
            // Main straight descending cleanly underneath the high crossover bridge exit
            cp(0f, 5.0f, -135f, 12.0f, "RETA DOS BOXES"),
            cp(0f, 3.8f, -15f, 12.0f, "LARGADA / CHEGADA"),
            cp(2f, 3.5f, 115f, 12.0f, "CURVA 1-2"),
            cp(52f, 4.0f, 185f, 11.4f, "CURVA 1-2"),
            // Famous rhythmic S-Curves climbing up
            cp(115f, 6f, 162f, 11.0f, "S DE SUZUKA"),
            cp(138f, 8f, 108f, 11.0f, "S DE SUZUKA"),
            cp(195f, 10f, 92f, 11.0f, "S DE SUZUKA"),
            cp(218f, 12f, 32f, 11.2f, "CURVA DUNLOP"),
            // Dunlop sweeping uphill right -> Degner 1 & 2
            cp(248f, 14f, -45f, 11.2f, "CURVA DUNLOP"),
            cp(212f, 13f, -112f, 11.0f, "DEGNER 1-2"),
            // Passing cleanly UNDER the Crossover Bridge at (122, y=3.0, z=-115) -> low concrete underpass tunnel
            cp(165f, 4.0f, -115f, 11.4f, "SOB A PONTE EM 8"),
            cp(122f, 2.8f, -115f, 11.4f, "SOB A PONTE EM 8"),
            cp(78f, 3.0f, -115f, 11.4f, "TÚNEL DA MONTANHA", tunnel = true),
            // West Loop low tunnel safely below bridge ramps -> Hairpin
            cp(32f, 4.0f, -162f, 11.2f, "TÚNEL DA MONTANHA", tunnel = true),
            cp(55f, 7.5f, -218f, 11.2f, "200R"),
            cp(125f, 9f, -255f, 11.4f, "200R"),
            cp(195f, 10f, -295f, 11.6f, "SPOON CURVE"),
            cp(225f, 11.5f, -245f, 11.6f, "SPOON CURVE"),
            cp(215f, 15.5f, -185f, 11.8f, "SUBIDA DA PONTE", bridge = true),
            // ELEVATED CROSSOVER BRIDGE soaring clearly above road & tunnel (~23m vertical clearance!)
            cp(145f, 20.5f, -135f, 11.8f, "PONTE DE SUZUKA", bridge = true),
            cp(122f, 21.0f, -115f, 11.8f, "PONTE DE SUZUKA", bridge = true),
            cp(95f, 20.2f, -92f, 11.8f, "PONTE DE SUZUKA", bridge = true),
            cp(52f, 17.8f, -62f, 11.8f, "RETA 130R", bridge = true),
            // High-speed 130R left-hander descending smoothly back to ground level
            cp(-28f, 12.5f, -25f, 11.8f, "CURVA 130R", bridge = true),
            cp(-112f, 8.5f, -55f, 11.8f, "CURVA 130R"),
            cp(-142f, 7.5f, -115f, 11.4f, "CASIO TRIANGLE"),
            cp(-92f, 7.0f, -148f, 11.4f, "CASIO TRIANGLE"),
            cp(-32f, 6.0f, -168f, 12.0f, "RETA DOS BOXES")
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
            skyZenithHex = 0x05091F,
            skyMidHex = 0x102452,
            skyHorizonHex = 0x2A5998,
            sunColorHex = 0xB8F0FF,
            sunDirX = 0.28f, sunDirY = 0.24f, sunDirZ = 0.93f,
            fillColorHex = 0x3B98FF,
            rimColorHex = 0xFF5E3A,
            fogColorHex = 0x15284E,
            fogDensity = 0.00040f,
            ambientStrength = 0.40f,
            keyIntensity = 1.50f,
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

    /**
     * 9. Interlagos GP — Autódromo José Carlos Pace (São Paulo, Brasil)
     * Faithful counter-clockwise layout: Reta dos Boxes, S do Senna downhill, Curva do Sol,
     * Reta Oposta, Descida do Lago, Ferradura, Laranjinha, Pinheirinho, Bico de Pato,
     * Mergulho, Junção, and the iconic sweeping uphill Subida dos Boxes!
     */
    val INTERLAGOS = TrackDefinition(
        id = "interlagos",
        name = "Interlagos GP",
        theme = TrackEnvironmentTheme(
            biome = TrackBiome.INTERLAGOS_SP,
            weather = TrackWeather.GOLDEN_HOUR,
            skyZenithHex = 0x1254A8,
            skyMidHex = 0x4A99E3,
            skyHorizonHex = 0xFFE09E,
            sunColorHex = 0xFFEBAB,
            sunDirX = 0.38f, sunDirY = 0.26f, sunDirZ = 0.89f,
            fillColorHex = 0x7DB8EC,
            rimColorHex = 0xFFD470,
            fogColorHex = 0xE6C896,
            fogDensity = 0.00040f,
            ambientStrength = 0.52f,
            keyIntensity = 1.76f,
            grassNearHex = 0x356E31,
            grassFarHex = 0x264D28,
            cliffHex = 0x6E5D48,
            kerbPrimaryHex = 0x0B8A3E,   // Classic Interlagos green / yellow / white kerbs!
            kerbSecondaryHex = 0xFACC15,
            barrierHex = 0xE2E8F0,
            accentGlowHex = 0x22C55E,
            secondaryGlowHex = 0xFACC15,
            asphaltTintHex = 0x242830,
            isNightOrDusk = false,
            gripMultiplier = 1.03f
        ),
        horizontalScale = 1.95f,
        elevationScale = 1.45f,
        widthScale = 1.15f,
        subdivisionsPerSpan = 28,
        terrainBankStrength = 1.10f,
        controlPoints = listOf(
            // Subida dos Boxes & Reta dos Boxes (SW -> NE uphill past Arquibancada A, B, Pit Stop Club, M)
            cp(-18f, 9.6f, -210f, 12.6f, "SUBIDA DOS BOXES"),
            cp(86f, 11.2f, -162f, 12.6f, "SUBIDA DOS BOXES"),
            cp(185f, 12.4f, -108f, 12.8f, "LARGADA / CHEGADA"),
            cp(265f, 12.8f, -42f, 12.6f, "RETA DOS BOXES"),
            // Iconic plunging S do Senna (T1 hard left downhill -> T2 quick right at Bortoleto)
            cp(292f, 10.6f, 16f, 12.2f, "S DO SENNA"),
            cp(252f, 7.2f, 62f, 12.0f, "S DO SENNA"),
            cp(218f, 5.2f, 96f, 12.0f, "S DO SENNA"),
            // Curva do Sol (T3 wide sweeping left at Arquibancada R)
            cp(194f, 4.0f, 150f, 12.2f, "CURVA DO SOL"),
            cp(132f, 3.2f, 182f, 12.2f, "CURVA DO SOL"),
            // Long fast Reta Oposta (W/SW past Arquibancada G)
            cp(40f, 2.8f, 166f, 12.4f, "RETA OPOSTA"),
            cp(-80f, 2.4f, 146f, 12.4f, "RETA OPOSTA"),
            cp(-200f, 2.0f, 126f, 12.4f, "RETA OPOSTA"),
            // Descida do Lago (T4–T5 at Arquibancada Porto beside the iconic blue lake!)
            cp(-262f, 1.6f, 92f, 12.0f, "DESCIDA DO LAGO"),
            cp(-250f, 1.5f, 38f, 12.0f, "DESCIDA DO LAGO"),
            cp(-192f, 2.2f, 8f, 12.0f, "DESCIDA DO LAGO"),
            // Fast infield straight past Heineken Village Gramado & Grand Prix Club
            cp(-95f, 3.4f, -8f, 12.0f, "RETA DO LAGO"),
            cp(20f, 4.4f, -22f, 12.0f, "GRAND PRIX CLUB"),
            cp(118f, 5.4f, -32f, 11.8f, "FERRADURA"),
            // Ferradura (T6–T7 fast right around Orange Tree Club)
            cp(136f, 6.2f, -68f, 11.8f, "FERRADURA"),
            cp(92f, 6.6f, -96f, 11.8f, "FERRADURA"),
            // Laranjinha (T8) -> Pinheirinho (T9) technical infield crest
            cp(52f, 6.4f, -90f, 11.8f, "LARANJINHA"),
            cp(20f, 5.8f, -62f, 11.6f, "LARANJINHA"),
            cp(-16f, 5.4f, -64f, 11.6f, "PINHEIRINHO"),
            cp(-28f, 4.6f, -112f, 11.6f, "PINHEIRINHO"),
            // Bico de Pato (T10) tight right hairpin around Heineken Village Estrela
            cp(-56f, 3.8f, -152f, 11.6f, "BICO DE PATO"),
            cp(-98f, 3.4f, -138f, 11.6f, "BICO DE PATO"),
            cp(-106f, 3.2f, -90f, 11.6f, "BICO DE PATO"),
            // Mergulho (T11) fast sweeping descent looping left outside the green star
            cp(-146f, 2.8f, -66f, 11.8f, "MERGULHO"),
            cp(-206f, 2.4f, -92f, 11.8f, "MERGULHO"),
            cp(-218f, 2.8f, -148f, 12.0f, "MERGULHO"),
            // Junção (T12 at red Arquibancada T) accelerating steeply onto Subida dos Boxes!
            cp(-168f, 4.4f, -198f, 12.2f, "JUNÇÃO"),
            cp(-96f, 7.2f, -218f, 12.4f, "JUNÇÃO")
        )
    )

    /**
     * 10. Long Beach — Docas (LA Docks inspired by Blur's Cargo Run & Pacific Reach!)
     * Waterfront harbor cargo straight, container yard bends, arched steel-truss skylight
     * warehouse cut-through, and a dramatic steep banked concrete bowl ("BACIA DAS DOCAS")
     * curving cleanly underneath an iconic bold red steel overpass bridge!
     */
    val LONG_BEACH_DOCKS = TrackDefinition(
        id = "long_beach_docks",
        name = "Long Beach — Docas",
        theme = TrackEnvironmentTheme(
            biome = TrackBiome.INDUSTRIAL_DOCKS,
            weather = TrackWeather.OVERCAST_MIST,
            skyZenithHex = 0x152A44,
            skyMidHex = 0x35587A,
            skyHorizonHex = 0xB39678,
            sunColorHex = 0xFFD08C,
            sunDirX = 0.45f, sunDirY = 0.28f, sunDirZ = 0.85f,
            fillColorHex = 0x5F84A6,
            rimColorHex = 0xFF9F43,
            fogColorHex = 0x5A748C,
            fogDensity = 0.00038f,
            ambientStrength = 0.46f,
            keyIntensity = 1.54f,
            grassNearHex = 0x262C34, // Dark weathered matte harbor concrete
            grassFarHex = 0x0C3F63,  // Rich deep Pacific ocean blue!
            cliffHex = 0x39414C,     // Aged seawall concrete
            kerbPrimaryHex = 0xDC2626, // Red & white racing kerbs matching Blur bowl reference!
            kerbSecondaryHex = 0xF8FAFC,
            barrierHex = 0x8A96A4,
            accentGlowHex = 0xFFB020,
            secondaryGlowHex = 0xEF4444,
            asphaltTintHex = 0x191E24,
            isNightOrDusk = true,
            gripMultiplier = 1.00f
        ),
        horizontalScale = 2.38f,
        elevationScale = 1.15f,
        widthScale = 1.22f,
        subdivisionsPerSpan = 24,
        hasTunnel = true,
        boostPadSpacingMeters = 280f,
        terrainBankStrength = 0.35f,
        controlPoints = listOf(
            // Long waterfront cargo straight — LEFT side opens directly onto the Pacific Ocean & moored giant cargo ships!
            cp(-230f, 3.0f, -210f, 13.4f, "CAIS SHORELINE", bank = 0f),
            cp(-110f, 3.0f, -210f, 13.6f, "LARGADA / CHEGADA", bank = 0f),
            cp(15f, 3.0f, -210f, 13.4f, "CAIS SHORELINE", bank = 0f),
            cp(140f, 3.0f, -205f, 13.2f, "CAIS SHORELINE", bank = -0.04f),
            // Sweeping Pacific Bay coastal curves & fast lighthouse bend
            cp(245f, 3.4f, -180f, 13.0f, "BAÍA DO PACÍFICO", bank = -0.08f),
            cp(320f, 4.0f, -120f, 13.0f, "BAÍA DO PACÍFICO", bank = -0.09f),
            cp(352f, 4.2f, -38f, 13.0f, "CURVA DO FAROL", bank = -0.08f),
            cp(320f, 4.0f, 42f, 13.0f, "CURVA DO FAROL", bank = 0f),
            // Flowing Canal S-bends (wide, rhythmic, high-speed!)
            cp(245f, 3.8f, 92f, 12.8f, "S DO CANAL", bank = 0.08f),
            cp(208f, 3.6f, 152f, 12.8f, "S DO CANAL", bank = 0.06f),
            cp(268f, 3.6f, 224f, 13.0f, "PIER LESTE", bank = -0.08f),
            // East dockyard sweep into parallel cargo terminal & flowing terminal chicane
            cp(218f, 3.6f, 284f, 13.0f, "DOCA LESTE", bank = -0.08f),
            cp(122f, 3.8f, 290f, 13.0f, "PÁTIO DE CONTÊINERES", bank = -0.02f),
            cp(28f, 3.8f, 260f, 13.0f, "PÁTIO DE CONTÊINERES", bank = 0.06f),
            cp(-42f, 3.8f, 206f, 13.0f, "CHICANE DO TERMINAL", bank = 0.04f),
            cp(-108f, 3.6f, 204f, 13.2f, "ENTRADA DO GALPÃO", bank = 0f),
            // Extended Blur LA Docks steel-truss skylight Warehouse Bay cut-through
            cp(-192f, 3.5f, 224f, 13.4f, "GALPÃO INDUSTRIAL", tunnel = true, bank = 0f),
            cp(-272f, 3.4f, 218f, 13.4f, "GALPÃO INDUSTRIAL", tunnel = true, bank = 0f),
            cp(-342f, 3.4f, 178f, 13.4f, "GALPÃO INDUSTRIAL", tunnel = true, bank = 0f),
            // Fast West Oceanfront sweeping S-bends overlooking the open sea & cargo vessels
            cp(-380f, 3.6f, 108f, 13.2f, "CURVA DO MAR", bank = -0.08f),
            cp(-358f, 3.6f, 28f, 13.2f, "CURVA DO MAR", bank = 0.05f),
            cp(-392f, 3.8f, -48f, 13.4f, "RETA DO CANAL", bank = -0.05f),
            // Sweeping climb into the steep banked concrete bowl ("BACIA DAS DOCAS")
            cp(-382f, 4.0f, -125f, 13.8f, "ENTRADA DA BACIA", bank = -0.22f),
            cp(-338f, 4.6f, -188f, 14.2f, "BACIA DAS DOCAS", bank = -0.48f),
            // Iconic bold RED steel overpass gantry bridge spanning right across the banked bowl exit!
            cp(-286f, 4.1f, -208f, 13.8f, "PONTE VERMELHA", bank = -0.30f)
        )
    )
}
