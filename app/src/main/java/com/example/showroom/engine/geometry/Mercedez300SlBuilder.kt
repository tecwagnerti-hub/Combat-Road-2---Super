package com.example.showroom.engine.geometry

import com.example.showroom.engine.geometry.CarLoftSupport.BodyStation
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.SpoilerStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bespoke procedural Mercedez 300 SLX (1955 iconic Gullwing coupe):
 *  - Rounded aerodynamic 1950s fuselage with trademark raised curved "eyebrow" wheel-arch strakes
 *  - Wide horizontal oval chrome grille with bold central spear bar & VARIANT 4-POINTED STAR emblem
 *  - Classic upright round chrome headlights tucked into sculpted front fenders
 *  - Signature twin horizontal chrome side cooling gills behind front wheels
 *  - Iconic low domed gullwing cabin with subtle crimson leather cockpit glow visible inside
 *  - Curved wrap-around chrome front/rear bumpers with twin overriders & pill-shaped taillights
 */
object Mercedez300SlBuilder {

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
        val redLeather = Color4.fromHex(0x8E1B24)
        val tailRed = Color4.fromHex(0xE01A24)
        val amberCol = Color4.fromHex(0xFF9F1C)
        val glassCol = Color4.fromHex(0x141B26, 1.0f)
        val glassMat = VertexMaterial(metallic = 0.42f, roughness = 0.06f, emissive = 0f, clearCoat = 1.0f)

        val zFront = car.wheelBase * 0.5f // 1.22
        val zRear = -car.wheelBase * 0.5f // -1.22
        val rWheel = car.wheelRadius      // 0.348
        val trackX = car.trackHalfWidth   // 0.88

        // Rounded sculptural 1955 Gullwing silhouette
        val raw = listOf(
            BodyStation(2.12f, 0.22f, 0.44f, 0.31f, 0.62f, 0.44f, 0.70f, 0.55f, 0.68f, 0.56f, 0.52f, 0.58f),
            BodyStation(1.88f, 0.20f, 0.68f, 0.31f, 0.80f, 0.47f, 0.85f, 0.62f, 0.83f, 0.62f, 0.60f, 0.66f),
            BodyStation(1.56f, 0.19f, 0.76f, 0.36f, 0.86f, 0.54f, 0.90f, 0.71f, 0.88f, 0.69f, 0.62f, 0.72f),
            BodyStation(zFront, 0.19f, 0.70f, 0.45f, 0.83f, 0.63f, 0.91f, 0.79f, 0.89f, 0.75f, 0.63f, 0.78f),
            BodyStation(0.76f, 0.18f, 0.78f, 0.33f, 0.86f, 0.52f, 0.89f, 0.77f, 0.87f, 0.78f, 0.64f, 0.80f),
            BodyStation(0.18f, 0.18f, 0.80f, 0.30f, 0.85f, 0.50f, 0.87f, 0.78f, 0.86f, 0.80f, 0.64f, 0.81f),
            BodyStation(-0.42f, 0.18f, 0.81f, 0.32f, 0.87f, 0.53f, 0.90f, 0.80f, 0.89f, 0.82f, 0.65f, 0.83f),
            BodyStation(-0.90f, 0.19f, 0.82f, 0.37f, 0.90f, 0.58f, 0.93f, 0.83f, 0.91f, 0.83f, 0.65f, 0.83f),
            BodyStation(zRear, 0.19f, 0.73f, 0.45f, 0.84f, 0.62f, 0.93f, 0.83f, 0.91f, 0.82f, 0.64f, 0.82f),
            BodyStation(-1.62f, 0.23f, 0.76f, 0.39f, 0.83f, 0.56f, 0.87f, 0.77f, 0.84f, 0.76f, 0.60f, 0.76f),
            BodyStation(-1.94f, 0.29f, 0.66f, 0.41f, 0.75f, 0.53f, 0.79f, 0.69f, 0.76f, 0.68f, 0.54f, 0.69f),
            BodyStation(-2.12f, 0.34f, 0.56f, 0.43f, 0.65f, 0.51f, 0.69f, 0.62f, 0.66f, 0.61f, 0.48f, 0.62f)
        )
        val smoothed = CarLoftSupport.smoothStations(raw, 8)
        CarLoftSupport.emitBodyLoft(mb, smoothed, paint, paintMat, darkTrim, chrome, VertexMaterial.CHROME, centerCrownBoost = 0.016f)

        // Signature 300SL recessed wheel wells & raised "eyebrow" fender strakes
        mb.recessWheelWells(zFront, zRear, rWheel, trackX - 0.132f)
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * 0.89f, rWheel, zFront, rWheel + 0.015f, rWheel + 0.036f, 0.056f, 36, paint.brighten(1.06f), paintMat, maxTopY = 0.79f)
            mb.addWheelArchFlare(sign * 0.895f, rWheel, zRear, rWheel + 0.015f, rWheel + 0.036f, 0.056f, 36, paint.brighten(1.06f), paintMat, maxTopY = 0.83f)

            // Raised eyebrow horizontal crease above each wheel arch
            mb.addChamferedPrism(Vec3(sign * 0.895f, 0.765f, zFront - 0.02f), 0.028f, 0.016f, 0.36f, 0.008f, paint.brighten(1.08f), paintMat)
            mb.addChamferedPrism(Vec3(sign * 0.905f, 0.785f, zRear + 0.02f), 0.026f, 0.015f, 0.34f, 0.008f, paint.brighten(1.08f), paintMat)

            // Signature twin horizontal chrome side cooling gills behind front wheels!
            mb.addChamferedPrism(Vec3(sign * 0.885f, 0.61f, 0.62f), 0.010f, 0.072f, 0.145f, 0.006f, darkTrim, VertexMaterial.DARK_PLASTIC)
            for (row in -1..1 step 2) {
                mb.addChamferedPrism(Vec3(sign * 0.896f, 0.61f + row * 0.024f, 0.60f), 0.010f, 0.009f, 0.165f, 0.004f, chrome, VertexMaterial.CHROME)
            }
            // Classic chrome side mirror
            mb.addStrut(Vec3(sign * 0.74f, 0.79f, 0.52f), Vec3(sign * 0.86f, 0.86f, 0.50f), 0.009f, 6, chrome, VertexMaterial.CHROME)
            mb.addStrut(Vec3(sign * 0.86f, 0.87f, 0.54f), Vec3(sign * 0.86f, 0.87f, 0.45f), 0.028f, 10, chrome, VertexMaterial.CHROME)
        }

        // Crisp classic door shut-lines, chrome handles, hood seams & fuel cap
        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.56f,
            doorRearZ = -0.52f,
            sillY = 0.30f,
            midY = 0.52f,
            beltY = 0.79f,
            doorHalfW = 0.87f,
            hoodTipZ = 1.94f,
            hoodBaseZ = 0.72f,
            hoodTipY = 0.58f,
            hoodBaseY = 0.79f,
            hoodHalfW = 0.52f,
            fenderGillZ = 0.64f,
            fenderGillY = 0.61f,
            fenderGillHalfW = 0.89f,
            fuelCapZ = -1.06f,
            fuelCapY = 0.76f,
            fuelCapHalfW = 0.92f,
            addSideGills = false,
            addSideIntakeSlash = false,
            handleCol = chrome,
            handleMat = VertexMaterial.CHROME
        )

        // Wide horizontal oval chrome grille with bold spear bar & VARIANT 4-POINTED STAR emblem!
        mb.addChamferedPrism(Vec3(0f, 0.42f, 2.11f), 0.46f, 0.095f, 0.036f, 0.028f, darkTrim, VertexMaterial.DARK_PLASTIC)
        mb.addChamferedPrism(Vec3(0f, 0.505f, 2.132f), 0.43f, 0.012f, 0.018f, 0.005f, chrome, VertexMaterial.CHROME)
        mb.addChamferedPrism(Vec3(0f, 0.335f, 2.132f), 0.43f, 0.012f, 0.018f, 0.005f, chrome, VertexMaterial.CHROME)
        // Bold horizontal chrome spear bisecting the grille
        mb.addChamferedPrism(Vec3(0f, 0.42f, 2.142f), 0.45f, 0.014f, 0.022f, 0.006f, chrome, VertexMaterial.CHROME)
        // Central circular chrome ring with distinctive 4-pointed compass star (copyright-safe Mercedez variant!)
        val starC = Vec3(0f, 0.42f, 2.155f)
        val starR = 0.074f
        mb.addStrut(starC - Vec3(0f, 0f, 0.016f), starC + Vec3(0f, 0f, 0.008f), starR * 1.02f, 16, darkTrim, VertexMaterial.DARK_PLASTIC)
        for (i in 0 until 16) {
            val a0 = (i.toFloat() / 16f) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / 16f) * (PI * 2.0).toFloat()
            mb.addStrut(
                starC + Vec3(cos(a0) * starR, sin(a0) * starR, 0.010f),
                starC + Vec3(cos(a1) * starR, sin(a1) * starR, 0.010f),
                radius = 0.008f, sides = 5, color = chrome, material = VertexMaterial.CHROME
            )
        }
        // 4 cardinal compass rays (vertical & horizontal)
        mb.addStrut(starC + Vec3(0f, -starR * 0.90f, 0.012f), starC + Vec3(0f, starR * 0.90f, 0.012f), 0.010f, 5, chrome, VertexMaterial.CHROME)
        mb.addStrut(starC + Vec3(-starR * 0.90f, 0f, 0.012f), starC + Vec3(starR * 0.90f, 0f, 0.012f), 0.010f, 5, chrome, VertexMaterial.CHROME)

        // Wrap-around classic chrome front & rear bumpers with overrider bumperettes
        CarLoftSupport.buildChromeBumperBar(mb, 2.17f, 0.285f, 0.78f, 0.20f, isFront = true, addOverriders = true)
        CarLoftSupport.buildChromeBumperBar(mb, -2.16f, 0.34f, 0.74f, 0.18f, isFront = false, addOverriders = true)

        // Upright classic round chrome headlights + amber bullet marker lamps
        for (sign in listOf(-1f, 1f)) {
            CarLoftSupport.buildRoundHeadlight(
                mb = mb,
                center = Vec3(sign * 0.65f, 0.60f, 1.88f),
                radius = 0.115f,
                tiltBackRad = -0.18f,
                yawRad = sign * 0.10f,
                bezelColor = chrome,
                bulbColor = Color4.fromHex(0xFFF3CF),
                podColor = paint,
                podMat = paintMat
            )
            mb.addStrut(Vec3(sign * 0.66f, 0.43f, 2.02f), Vec3(sign * 0.66f, 0.43f, 2.06f), 0.024f, 10, amberCol, VertexMaterial.EMISSIVE_STRONG)
        }

        // Iconic Gullwing cabin with sleek SVJ-matched windshield header & crimson leather seats glimpsed inside
        val canopyStations = listOf(
            Triple(0.66f, 0.79f, 0.62f),
            Triple(0.38f, 1.03f, 0.56f),
            Triple(0.08f, 1.20f, 0.52f),
            Triple(-0.48f, 1.22f, 0.53f),
            Triple(-1.04f, 1.04f, 0.54f),
            Triple(-1.56f, 0.77f, 0.53f)
        )
        // Subtle crimson leather seat headrest hint
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.24f, 0.90f, -0.34f), 0.16f, 0.16f, 0.10f, 0.025f, redLeather, VertexMaterial.MATTE_RUBBER)
        }
        CarDetailAssembly.buildSculptedGreenhouse(
            mb = mb,
            canopyStations = canopyStations,
            glassCol = glassCol,
            glassMat = glassMat,
            beltFloorY = 0.79f,
            sideOutPad = 0.15f,
            endPad = 0.05f,
            dividerCol = chrome,
            dividerMat = VertexMaterial.CHROME,
            trimCol = chrome,
            trimMat = VertexMaterial.CHROME,
            bPillarFraction = 0.50f
        )

        CarDetailAssembly.buildSolidRoofCap(
            mb = mb,
            stations = CarDetailAssembly.roofSpanWithHeader(canopyStations, 2, 4, frontLeadTowardPrev = 0.24f, widthScale = 0.96f),
            paint = paint,
            paintMat = paintMat,
            railColor = chrome,
            railMat = VertexMaterial.CHROME,
            thickness = 0.038f
        )

        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildFlushPillar(
                mb = mb,
                sideSign = sign,
                spinePoints = listOf(
                    Vec3(sign * 0.60f, 0.78f, 0.64f),
                    Vec3(sign * 0.52f, 1.00f, 0.38f),
                    Vec3(sign * 0.48f, 1.165f, 0.08f),
                    Vec3(sign * 0.485f, 1.185f, -0.48f),
                    Vec3(sign * 0.50f, 1.00f, -1.04f),
                    Vec3(sign * 0.52f, 0.755f, -1.54f)
                ),
                widths = listOf(0.042f, 0.036f, 0.038f, 0.048f, 0.058f, 0.062f),
                thicknesses = listOf(0.032f, 0.030f, 0.030f, 0.032f, 0.034f, 0.036f),
                color = chrome,
                material = VertexMaterial.CHROME
            )
        }

        // Classic pill-shaped chrome-bezel rear taillights pushed cleanly proud of -2.12f rear body cap (zero z-fighting!)
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.52f, 0.535f, -2.128f), 0.115f, 0.036f, 0.018f, 0.014f, chrome, VertexMaterial.CHROME)
            mb.addChamferedPrism(Vec3(sign * 0.52f, 0.535f, -2.144f), 0.095f, 0.024f, 0.011f, 0.008f, tailRed, VertexMaterial.EMISSIVE_STRONG)
        }
        mb.addChamferedPrism(Vec3(0f, 0.535f, -2.132f), 0.15f, 0.040f, 0.010f, 0.004f, Color4.fromHex(0xDCE3EB), VertexMaterial.DARK_PLASTIC)
        // Twin classic driver-side exhaust pipes protruding cleanly past rear bumper
        mb.addPipeZ(Vec3(-0.34f, 0.27f, -2.10f), 0.026f, 0.034f, 0.28f, 12, chrome, darkTrim, VertexMaterial.CHROME)
        mb.addPipeZ(Vec3(-0.24f, 0.27f, -2.10f), 0.026f, 0.034f, 0.28f, 12, chrome, darkTrim, VertexMaterial.CHROME)

        if (config.spoilerStyle == SpoilerStyle.GT_WING) {
            val wy = 0.94f
            mb.addChamferedPrism(Vec3(0f, wy, -1.98f), 0.74f, 0.016f, 0.11f, 0.008f, chrome, VertexMaterial.CHROME, rotX = -0.08f)
            for (sign in listOf(-1f, 1f)) {
                mb.addStrut(Vec3(sign * 0.34f, 0.70f, -1.94f), Vec3(sign * 0.34f, wy, -1.98f), 0.012f, 6, chrome, VertexMaterial.CHROME)
            }
        }
    }
}
