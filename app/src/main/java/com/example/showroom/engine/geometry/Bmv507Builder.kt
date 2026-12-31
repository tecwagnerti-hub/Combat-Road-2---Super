package com.example.showroom.engine.geometry

import com.example.showroom.engine.geometry.CarLoftSupport.BodyStation
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bespoke procedural BMV 507 Roadster (1957 open-top Bavarian classic grand tourer):
 *  - Authentic OPEN-TOP cockpit with saddle-tan leather seats, dual seat humps, dashboard & steering wheel
 *  - Low curved wrap-around chrome-framed glass windshield with twin tiny chrome wipers
 *  - Long sweeping sculpted nose with iconic WIDE HORIZONTAL twin chrome kidney grilles
 *  - Recessed classic round chrome headlights & amber indicator lenses
 *  - Twin horizontal brushed-chrome side fender cooling vent strakes
 *  - Clean tapered rear deck, slim oval chrome taillights, wrap-around chrome bumpers & twin exhausts
 */
object Bmv507Builder {

    fun build(mb: MeshBuilder, config: CarBuildConfig) {
        val car = config.carId
        val paint = config.paintColor()
        val paintMat = VertexMaterial(
            metallic = config.paint.metallic,
            roughness = config.paint.roughness,
            emissive = 0f,
            clearCoat = config.paint.clearCoat
        )
        val darkTrim = Color4.fromHex(0x0B0E14)
        val chrome = Color4.fromHex(0xDCE4EE)
        val tanLeather = Color4.fromHex(0x9C6534)
        val tanDark = Color4.fromHex(0x6E4421)
        val dashIvory = Color4.fromHex(0xDDD6C8)
        val tailRed = Color4.fromHex(0xE01A24)
        val amberCol = Color4.fromHex(0xFF9F1C)
        val glassCol = Color4.fromHex(0x1E2E3E, 1.0f)
        val glassMat = VertexMaterial(metallic = 0.35f, roughness = 0.04f, emissive = 0f, clearCoat = 1.0f)

        val zFront = car.wheelBase * 0.5f // 1.24
        val zRear = -car.wheelBase * 0.5f // -1.24
        val rWheel = car.wheelRadius      // 0.345
        val trackX = car.trackHalfWidth   // 0.88

        // Open-top classic roadster lower hull (long hood, dipped cockpit waist, clean rounded tail)
        val raw = listOf(
            BodyStation(2.14f, 0.22f, 0.44f, 0.30f, 0.62f, 0.42f, 0.69f, 0.51f, 0.67f, 0.52f, 0.50f, 0.54f),
            BodyStation(1.90f, 0.20f, 0.68f, 0.30f, 0.80f, 0.46f, 0.85f, 0.60f, 0.83f, 0.60f, 0.58f, 0.63f),
            BodyStation(1.56f, 0.19f, 0.76f, 0.35f, 0.86f, 0.53f, 0.90f, 0.69f, 0.88f, 0.67f, 0.61f, 0.71f),
            BodyStation(zFront, 0.19f, 0.70f, 0.44f, 0.83f, 0.61f, 0.91f, 0.765f, 0.89f, 0.72f, 0.62f, 0.75f),
            BodyStation(0.74f, 0.18f, 0.77f, 0.31f, 0.85f, 0.50f, 0.88f, 0.74f, 0.86f, 0.74f, 0.62f, 0.76f),
            BodyStation(0.24f, 0.18f, 0.79f, 0.29f, 0.84f, 0.47f, 0.86f, 0.69f, 0.84f, 0.62f, 0.60f, 0.50f),
            BodyStation(-0.28f, 0.18f, 0.79f, 0.29f, 0.84f, 0.47f, 0.86f, 0.69f, 0.84f, 0.60f, 0.59f, 0.48f),
            BodyStation(-0.74f, 0.18f, 0.81f, 0.34f, 0.88f, 0.54f, 0.91f, 0.75f, 0.89f, 0.74f, 0.62f, 0.75f),
            BodyStation(zRear, 0.19f, 0.73f, 0.44f, 0.84f, 0.60f, 0.92f, 0.78f, 0.90f, 0.76f, 0.62f, 0.76f),
            BodyStation(-1.66f, 0.23f, 0.76f, 0.38f, 0.83f, 0.54f, 0.87f, 0.74f, 0.84f, 0.72f, 0.58f, 0.72f),
            BodyStation(-1.96f, 0.28f, 0.67f, 0.40f, 0.76f, 0.52f, 0.79f, 0.67f, 0.76f, 0.65f, 0.52f, 0.66f),
            BodyStation(-2.14f, 0.33f, 0.56f, 0.42f, 0.66f, 0.50f, 0.69f, 0.60f, 0.66f, 0.58f, 0.46f, 0.60f)
        )
        val smoothed = CarLoftSupport.smoothStations(raw, 8)
        CarLoftSupport.emitBodyLoft(
            mb = mb,
            smoothed = smoothed,
            paint = paint,
            paintMat = paintMat,
            darkTrim = darkTrim,
            sillColor = chrome,
            sillMat = VertexMaterial.CHROME,
            centerCrownBoost = 0.014f,
            extraColorFn = { rIdx, segIdx ->
                val origSpan = rIdx / 8
                // Color the recessed open cockpit interior tub warm saddle tan!
                if (origSpan in 5..6 && segIdx in 5..8) tanDark else null
            },
            extraMatFn = { rIdx, segIdx ->
                val origSpan = rIdx / 8
                if (origSpan in 5..6 && segIdx in 5..8) VertexMaterial.MATTE_RUBBER else null
            }
        )

        // Wheel wells, arch flares + iconic twin chrome side fender vents
        mb.recessWheelWells(zFront, zRear, rWheel, trackX - 0.132f)
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * 0.89f, rWheel, zFront, rWheel + 0.014f, rWheel + 0.032f, 0.048f, 36, paint.brighten(1.03f), paintMat, maxTopY = 0.765f)
            mb.addWheelArchFlare(sign * 0.895f, rWheel, zRear, rWheel + 0.014f, rWheel + 0.032f, 0.050f, 36, paint.brighten(1.03f), paintMat, maxTopY = 0.78f)

            // Signature 507 recessed horizontal side fender vent w/ brushed chrome spears
            mb.addChamferedPrism(Vec3(sign * 0.875f, 0.61f, 0.64f), 0.012f, 0.064f, 0.165f, 0.006f, darkTrim, VertexMaterial.DARK_PLASTIC)
            for (row in -1..1 step 2) {
                mb.addChamferedPrism(Vec3(sign * 0.888f, 0.61f + row * 0.020f, 0.64f), 0.010f, 0.009f, 0.155f, 0.004f, chrome, VertexMaterial.CHROME)
            }
            // Classic chrome bullet fender mirror
            mb.addStrut(Vec3(sign * 0.72f, 0.73f, 0.64f), Vec3(sign * 0.82f, 0.80f, 0.62f), 0.009f, 6, chrome, VertexMaterial.CHROME)
            mb.addStrut(Vec3(sign * 0.82f, 0.81f, 0.66f), Vec3(sign * 0.82f, 0.81f, 0.57f), 0.026f, 10, chrome, VertexMaterial.CHROME)
            // Subtle BMV diagonal roundel badge on side fender
            mb.addStrut(Vec3(sign * 0.880f, 0.68f, 0.82f), Vec3(sign * 0.890f, 0.68f, 0.82f), 0.024f, 12, Color4.fromHex(0x1E78C8), VertexMaterial.CHROME)
        }

        // Crisp classic roadster door shut-lines, chrome handles, hood seams & fuel cap
        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.52f,
            doorRearZ = -0.44f,
            sillY = 0.29f,
            midY = 0.48f,
            beltY = 0.69f,
            doorHalfW = 0.855f,
            hoodTipZ = 1.92f,
            hoodBaseZ = 0.72f,
            hoodTipY = 0.58f,
            hoodBaseY = 0.74f,
            hoodHalfW = 0.52f,
            fenderGillZ = 0.68f,
            fenderGillY = 0.61f,
            fenderGillHalfW = 0.875f,
            fuelCapZ = -1.04f,
            fuelCapY = 0.72f,
            fuelCapHalfW = 0.905f,
            addSideGills = false,
            addSideIntakeSlash = false,
            handleCol = chrome,
            handleMat = VertexMaterial.CHROME
        )

        // Authentic OPEN-TOP saddle-tan leather cockpit!
        // Recessed floor & transmission tunnel
        mb.addChamferedPrism(Vec3(0f, 0.44f, 0.02f), 0.56f, 0.04f, 0.56f, 0.01f, tanDark, VertexMaterial.MATTE_RUBBER)
        mb.addChamferedPrism(Vec3(0f, 0.54f, 0.08f), 0.11f, 0.11f, 0.54f, 0.02f, tanLeather, VertexMaterial.MATTE_RUBBER)
        // Twin sculpted saddle-tan bucket seats + rolled vintage bolsters
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.30f, 0.53f, -0.02f), 0.21f, 0.07f, 0.22f, 0.03f, tanLeather, VertexMaterial.MATTE_RUBBER)
            mb.addChamferedPrism(Vec3(sign * 0.30f, 0.72f, -0.28f), 0.20f, 0.24f, 0.075f, 0.032f, tanLeather, VertexMaterial.MATTE_RUBBER, rotX = -0.18f)
            // Subtle sculpted rear deck cockpit cowling headrest roll
            mb.addChamferedPrism(Vec3(sign * 0.30f, 0.785f, -0.52f), 0.18f, 0.06f, 0.18f, 0.035f, tanLeather, VertexMaterial.MATTE_RUBBER)
        }
        // Classic ivory painted dashboard tucked cleanly behind & below curved windshield (zero poke-through!)
        mb.addChamferedPrism(Vec3(0f, 0.625f, 0.34f), 0.54f, 0.068f, 0.085f, 0.016f, dashIvory, paintMat)
        mb.addChamferedPrism(Vec3(0f, 0.682f, 0.34f), 0.56f, 0.018f, 0.095f, 0.009f, tanDark, VertexMaterial.MATTE_RUBBER)
        // Twin chrome gauges positioned on driver side (+X = left seat in right-handed +Z forward!)
        for (dx in listOf(0.22f, 0.36f)) {
            mb.addStrut(Vec3(dx, 0.635f, 0.265f), Vec3(dx, 0.635f, 0.245f), 0.040f, 12, chrome, VertexMaterial.CHROME)
            mb.addStrut(Vec3(dx, 0.635f, 0.255f), Vec3(dx, 0.635f, 0.240f), 0.030f, 10, darkTrim, VertexMaterial.DARK_PLASTIC)
        }
        // Classic thin-rim steering wheel (correct driver side +X = LEFT seat!)
        val swC = Vec3(0.30f, 0.745f, 0.16f)
        val swR = 0.140f
        for (i in 0 until 16) {
            val a0 = (i.toFloat() / 16f) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / 16f) * (PI * 2.0).toFloat()
            mb.addStrut(
                swC + Vec3(cos(a0) * swR, sin(a0) * swR * 0.90f, sin(a0) * swR * 0.42f),
                swC + Vec3(cos(a1) * swR, sin(a1) * swR * 0.90f, sin(a1) * swR * 0.42f),
                radius = 0.011f, sides = 5, color = dashIvory, material = VertexMaterial.PAINT_TOOL
            )
        }
        mb.addStrut(Vec3(0.30f, 0.625f, 0.31f), swC, 0.015f, 6, chrome, VertexMaterial.CHROME)
        mb.addStrut(swC + Vec3(-swR, 0f, 0f), swC + Vec3(swR, 0f, 0f), 0.008f, 5, chrome, VertexMaterial.CHROME)
        mb.addStrut(swC, swC + Vec3(0f, -swR * 0.9f, -swR * 0.42f), 0.008f, 5, chrome, VertexMaterial.CHROME)
        // Chrome gear shifter & leather boot
        mb.addStrut(Vec3(0f, 0.62f, 0.12f), Vec3(0f, 0.78f, 0.06f), 0.008f, 6, chrome, VertexMaterial.CHROME)
        mb.addStrut(Vec3(0f, 0.78f, 0.06f), Vec3(0f, 0.80f, 0.05f), 0.022f, 8, dashIvory, VertexMaterial.PAINT_TOOL)

        // Low sweeping wrap-around chrome-framed glass roadster windshield seated flush into the cowl
        val wsStations = listOf(
            Vec3(-0.68f, 0.625f, 0.42f) to Vec3(-0.60f, 0.890f, 0.19f),
            Vec3(-0.38f, 0.660f, 0.58f) to Vec3(-0.33f, 0.920f, 0.35f),
            Vec3(0.0f, 0.675f, 0.64f) to Vec3(0.0f, 0.935f, 0.41f),
            Vec3(0.38f, 0.660f, 0.58f) to Vec3(0.33f, 0.920f, 0.35f),
            Vec3(0.68f, 0.625f, 0.42f) to Vec3(0.60f, 0.890f, 0.19f)
        )
        val wsRings = wsStations.map { (bot, top) -> listOf(bot, top) }
        mb.addLoft(wsRings, glassCol, glassMat, closedRing = false, capStart = false, capEnd = false)
        // Brushed chrome windshield surround frame
        for (i in 0 until wsStations.size - 1) {
            mb.addStrut(wsStations[i].second, wsStations[i + 1].second, 0.016f, 6, chrome, VertexMaterial.CHROME)
            mb.addStrut(wsStations[i].first, wsStations[i + 1].first, 0.014f, 6, chrome, VertexMaterial.CHROME)
        }
        mb.addStrut(wsStations.first().first, wsStations.first().second, 0.018f, 6, chrome, VertexMaterial.CHROME)
        mb.addStrut(wsStations.last().first, wsStations.last().second, 0.018f, 6, chrome, VertexMaterial.CHROME)
        // Rearview mirror centered at top of glass frame
        mb.addChamferedPrism(Vec3(0f, 0.895f, 0.375f), 0.068f, 0.020f, 0.014f, 0.005f, chrome, VertexMaterial.CHROME)

        // Iconic WIDE HORIZONTAL twin chrome BMV 507 kidney grilles!
        for (sign in listOf(-1f, 1f)) {
            val kx = sign * 0.25f
            mb.addChamferedPrism(Vec3(kx, 0.405f, 2.13f), 0.205f, 0.068f, 0.032f, 0.024f, darkTrim, VertexMaterial.DARK_PLASTIC)
            // Chrome outer ring bars (top, bottom, outer, inner)
            mb.addChamferedPrism(Vec3(kx, 0.468f, 2.150f), 0.19f, 0.010f, 0.016f, 0.004f, chrome, VertexMaterial.CHROME)
            mb.addChamferedPrism(Vec3(kx, 0.342f, 2.150f), 0.19f, 0.010f, 0.016f, 0.004f, chrome, VertexMaterial.CHROME)
            mb.addChamferedPrism(Vec3(kx - sign * 0.195f, 0.405f, 2.150f), 0.012f, 0.062f, 0.016f, 0.004f, chrome, VertexMaterial.CHROME)
            mb.addChamferedPrism(Vec3(kx + sign * 0.195f, 0.405f, 2.150f), 0.012f, 0.062f, 0.016f, 0.004f, chrome, VertexMaterial.CHROME)
            // Vertical chrome kidney grille slats
            for (s in -3..3) {
                mb.addChamferedPrism(
                    Vec3(kx + s * 0.048f, 0.405f, 2.148f),
                    0.006f, 0.056f, 0.012f, 0.002f,
                    chrome, VertexMaterial.CHROME
                )
            }
        }
        // Round BMV diagonal badge right above the twin kidney grilles
        mb.addStrut(Vec3(0f, 0.51f, 2.11f), Vec3(0f, 0.51f, 2.138f), 0.032f, 12, chrome, VertexMaterial.CHROME)
        mb.addStrut(Vec3(0f, 0.51f, 2.116f), Vec3(0f, 0.51f, 2.142f), 0.024f, 12, Color4.fromHex(0x1E78C8), VertexMaterial.CHROME)

        // Recessed classic round chrome headlights & amber turn markers
        for (sign in listOf(-1f, 1f)) {
            CarLoftSupport.buildRoundHeadlight(
                mb = mb,
                center = Vec3(sign * 0.65f, 0.575f, 1.88f),
                radius = 0.112f,
                tiltBackRad = -0.22f,
                yawRad = sign * 0.12f,
                bezelColor = chrome,
                bulbColor = Color4.fromHex(0xFFF3CF),
                podColor = paint,
                podMat = paintMat
            )
            mb.addStrut(Vec3(sign * 0.66f, 0.41f, 2.02f), Vec3(sign * 0.66f, 0.41f, 2.055f), 0.022f, 10, amberCol, VertexMaterial.EMISSIVE_STRONG)
        }

        // Curved classic chrome bumpers with overrider bumperettes
        CarLoftSupport.buildChromeBumperBar(mb, 2.17f, 0.275f, 0.76f, 0.18f, isFront = true, addOverriders = true)
        CarLoftSupport.buildChromeBumperBar(mb, -2.17f, 0.335f, 0.72f, 0.18f, isFront = false, addOverriders = true)

        // Slim classic oval chrome rear taillights pushed cleanly proud of -2.14f rear cap (zero z-fighting!)
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.54f, 0.54f, -2.148f), 0.095f, 0.032f, 0.018f, 0.014f, chrome, VertexMaterial.CHROME)
            mb.addChamferedPrism(Vec3(sign * 0.54f, 0.54f, -2.164f), 0.078f, 0.020f, 0.011f, 0.008f, tailRed, VertexMaterial.EMISSIVE_STRONG)
        }
        mb.addChamferedPrism(Vec3(0f, 0.535f, -2.148f), 0.15f, 0.038f, 0.010f, 0.004f, Color4.fromHex(0xDCE3EB), VertexMaterial.DARK_PLASTIC)
        mb.addPipeZ(Vec3(-0.34f, 0.265f, -2.12f), 0.025f, 0.033f, 0.28f, 12, chrome, darkTrim, VertexMaterial.CHROME)
        mb.addPipeZ(Vec3(0.34f, 0.265f, -2.12f), 0.025f, 0.033f, 0.28f, 12, chrome, darkTrim, VertexMaterial.CHROME)
    }
}
