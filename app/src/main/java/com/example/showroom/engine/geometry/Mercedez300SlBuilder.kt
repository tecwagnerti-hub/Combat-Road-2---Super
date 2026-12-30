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
        val smoothed = CarLoftSupport.smoothStations(raw, 4)
        CarLoftSupport.emitBodyLoft(mb, smoothed, paint, paintMat, darkTrim, chrome, VertexMaterial.CHROME, centerCrownBoost = 0.016f)

        // Signature 300SL raised "eyebrow" fender strakes arching over front & rear wheels!
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * (trackX + 0.01f), rWheel, zFront, rWheel + 0.015f, rWheel + 0.036f, 0.056f, 40, paint.brighten(1.06f), paintMat, maxTopY = 0.79f)
            mb.addWheelArchFlare(sign * (trackX + 0.015f), rWheel, zRear, rWheel + 0.015f, rWheel + 0.036f, 0.056f, 40, paint.brighten(1.06f), paintMat, maxTopY = 0.83f)

            // Raised eyebrow horizontal crease above each wheel arch
            mb.addChamferedPrism(Vec3(sign * 0.895f, 0.765f, zFront - 0.02f), 0.028f, 0.016f, 0.36f, 0.008f, paint.brighten(1.08f), paintMat)
            mb.addChamferedPrism(Vec3(sign * 0.905f, 0.785f, zRear + 0.02f), 0.026f, 0.015f, 0.34f, 0.008f, paint.brighten(1.08f), paintMat)

            // Signature twin horizontal chrome side cooling gills behind front wheels!
            mb.addChamferedPrism(Vec3(sign * 0.885f, 0.61f, 0.62f), 0.010f, 0.072f, 0.145f, 0.006f, darkTrim, VertexMaterial.DARK_PLASTIC)
            for (row in -1..1 step 2) {
                mb.addChamferedPrism(Vec3(sign * 0.896f, 0.61f + row * 0.024f, 0.60f), 0.010f, 0.009f, 0.165f, 0.004f, chrome, VertexMaterial.CHROME)
            }
            // Twin hood power-dome twin chrome louver strips
            mb.addChamferedPrism(Vec3(sign * 0.18f, 0.805f, 1.18f), 0.030f, 0.016f, 0.56f, 0.008f, paint.brighten(1.06f), paintMat, rotX = 0.08f)
            // Classic chrome side mirror
            mb.addStrut(Vec3(sign * 0.74f, 0.79f, 0.52f), Vec3(sign * 0.86f, 0.86f, 0.50f), 0.009f, 6, chrome, VertexMaterial.CHROME)
            mb.addStrut(Vec3(sign * 0.86f, 0.87f, 0.54f), Vec3(sign * 0.86f, 0.87f, 0.45f), 0.028f, 10, chrome, VertexMaterial.CHROME)
        }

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
                bulbColor = Color4.fromHex(0xFFF3CF)
            )
            mb.addStrut(Vec3(sign * 0.66f, 0.43f, 2.02f), Vec3(sign * 0.66f, 0.43f, 2.06f), 0.024f, 10, amberCol, VertexMaterial.EMISSIVE_STRONG)
        }

        // Iconic domed Gullwing cabin with subtle crimson leather seats glimpsed inside
        val canopyStations = listOf(
            Triple(0.64f, 0.79f, 0.62f),
            Triple(0.24f, 1.12f, 0.56f),
            Triple(-0.22f, 1.255f, 0.52f),
            Triple(-0.70f, 1.215f, 0.53f),
            Triple(-1.24f, 1.04f, 0.54f),
            Triple(-1.74f, 0.76f, 0.53f)
        )
        // Subtle crimson leather seat headrest hint
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.24f, 0.90f, -0.34f), 0.16f, 0.16f, 0.10f, 0.025f, redLeather, VertexMaterial.MATTE_RUBBER)
        }
        val cRings = canopyStations.mapIndexed { idx, (z, yTop, hw) ->
            val yBase = if (idx == 0 || idx == canopyStations.lastIndex) yTop - 0.02f else (yTop - 0.34f).coerceAtLeast(0.79f)
            val bw = hw + if (idx in 1..4) 0.15f else 0.05f
            listOf(
                Vec3(bw, yBase, z),
                Vec3(hw * 0.90f, yTop - 0.05f, z),
                Vec3(hw * 0.46f, yTop + 0.015f, z),
                Vec3(0f, yTop + 0.025f, z),
                Vec3(-hw * 0.46f, yTop + 0.015f, z),
                Vec3(-hw * 0.90f, yTop - 0.05f, z),
                Vec3(-bw, yBase, z)
            )
        }
        mb.addLoft(cRings, glassCol, glassMat, closedRing = false, capStart = true, capEnd = true)

        CarDetailAssembly.buildSolidRoofCap(
            mb = mb,
            stations = canopyStations.subList(2, 4).map { (z, yTop, hw) -> Triple(z, yTop, hw * 0.98f) },
            paint = paint,
            paintMat = paintMat,
            railColor = chrome,
            railMat = VertexMaterial.CHROME,
            thickness = 0.044f
        )

        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildFlushPillar(
                mb = mb,
                sideSign = sign,
                spinePoints = listOf(
                    Vec3(sign * 0.65f, 0.79f, 0.62f),
                    Vec3(sign * 0.56f, 1.11f, 0.24f),
                    Vec3(sign * 0.52f, 1.24f, -0.22f),
                    Vec3(sign * 0.52f, 1.20f, -0.70f),
                    Vec3(sign * 0.55f, 1.02f, -1.24f),
                    Vec3(sign * 0.57f, 0.76f, -1.72f)
                ),
                widths = listOf(0.038f, 0.034f, 0.036f, 0.044f, 0.054f, 0.058f),
                thicknesses = listOf(0.026f, 0.024f, 0.024f, 0.026f, 0.028f, 0.030f),
                color = chrome,
                material = VertexMaterial.CHROME
            )
        }

        // Classic pill-shaped chrome-bezel rear taillights + trunk plate & handle
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.52f, 0.535f, -2.09f), 0.115f, 0.036f, 0.022f, 0.016f, chrome, VertexMaterial.CHROME)
            mb.addChamferedPrism(Vec3(sign * 0.52f, 0.535f, -2.106f), 0.095f, 0.024f, 0.014f, 0.010f, tailRed, VertexMaterial.EMISSIVE_STRONG)
        }
        mb.addChamferedPrism(Vec3(0f, 0.535f, -2.115f), 0.15f, 0.040f, 0.010f, 0.004f, Color4.fromHex(0xDCE3EB), VertexMaterial.DARK_PLASTIC)
        // Twin classic driver-side exhaust pipes
        mb.addPipeZ(Vec3(-0.34f, 0.27f, -2.04f), 0.026f, 0.034f, 0.26f, 12, chrome, darkTrim, VertexMaterial.CHROME)
        mb.addPipeZ(Vec3(-0.24f, 0.27f, -2.04f), 0.026f, 0.034f, 0.26f, 12, chrome, darkTrim, VertexMaterial.CHROME)

        if (config.spoilerStyle == SpoilerStyle.GT_WING) {
            val wy = 0.94f
            mb.addChamferedPrism(Vec3(0f, wy, -1.98f), 0.74f, 0.016f, 0.11f, 0.008f, chrome, VertexMaterial.CHROME, rotX = -0.08f)
            for (sign in listOf(-1f, 1f)) {
                mb.addStrut(Vec3(sign * 0.34f, 0.70f, -1.94f), Vec3(sign * 0.34f, wy, -1.98f), 0.012f, 6, chrome, VertexMaterial.CHROME)
            }
        }
    }
}
