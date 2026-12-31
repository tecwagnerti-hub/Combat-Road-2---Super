package com.example.showroom.engine.geometry

import com.example.showroom.engine.geometry.CarLoftSupport.BodyStation
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.SpoilerStyle

/**
 * Bespoke procedural Porscha 911 RS (rear-engine fastback track coupe):
 *  - Unmistakable sloping fastback roofline curving smoothly down into wide rear haunches
 *  - Iconic raised circular tilted bug-eye LED headlights with chrome rings
 *  - Triple-section deep front GT bumper intakes & front carbon aero splitter
 *  - Signature full-width seamless crimson LED rear light bar across the tail
 *  - Recessed vertical black engine deck cooling slats & twin center titanium exhausts
 *  - Dramatic swan-neck motorsport GT wing (selectable with ducktail/clean lip)
 */
object Porscha911Builder {

    fun build(mb: MeshBuilder, config: CarBuildConfig) {
        val car = config.carId
        val paint = config.paintColor()
        val paintMat = VertexMaterial(
            metallic = config.paint.metallic,
            roughness = config.paint.roughness,
            emissive = 0f,
            clearCoat = config.paint.clearCoat
        )
        val carbon = Color4.fromHex(0x161920)
        val matteBlack = Color4.fromHex(0x0E1117)
        val darkTrim = Color4.fromHex(0x0A0C10)
        val chrome = Color4.fromHex(0xD4DCE6)
        val titanium = Color4.fromHex(0x5B6575)
        val goldCrest = Color4.fromHex(0xDDA828)
        val tailRed = Color4.fromHex(0xFF1A2A)
        val glassCol = Color4.fromHex(0x0A0E15, 1.0f)
        val glassMat = VertexMaterial(metallic = 0.50f, roughness = 0.05f, emissive = 0f, clearCoat = 1.0f)

        val zFront = car.wheelBase * 0.5f // 1.23
        val zRear = -car.wheelBase * 0.5f // -1.23
        val rWheel = car.wheelRadius      // 0.356
        val trackX = car.trackHalfWidth   // 0.97

        // Iconic 911 silhouette: low rounded sloping hood, upright front fenders, wide muscular rear hips
        val raw = listOf(
            BodyStation(2.14f, 0.145f, 0.54f, 0.23f, 0.72f, 0.34f, 0.79f, 0.44f, 0.77f, 0.45f, 0.58f, 0.43f),
            BodyStation(1.94f, 0.145f, 0.76f, 0.26f, 0.88f, 0.41f, 0.93f, 0.55f, 0.90f, 0.53f, 0.66f, 0.49f),
            BodyStation(1.66f, 0.15f, 0.85f, 0.33f, 0.94f, 0.51f, 0.98f, 0.67f, 0.95f, 0.61f, 0.67f, 0.58f),
            BodyStation(zFront, 0.15f, 0.78f, 0.44f, 0.91f, 0.62f, 1.00f, 0.78f, 0.97f, 0.69f, 0.68f, 0.65f),
            BodyStation(0.84f, 0.14f, 0.86f, 0.32f, 0.93f, 0.50f, 0.96f, 0.75f, 0.94f, 0.74f, 0.69f, 0.73f),
            BodyStation(0.32f, 0.135f, 0.88f, 0.28f, 0.92f, 0.47f, 0.92f, 0.75f, 0.91f, 0.77f, 0.69f, 0.77f),
            BodyStation(-0.24f, 0.135f, 0.91f, 0.29f, 0.96f, 0.50f, 0.98f, 0.78f, 0.97f, 0.80f, 0.71f, 0.80f),
            BodyStation(-0.76f, 0.145f, 0.95f, 0.33f, 1.01f, 0.55f, 1.06f, 0.84f, 1.04f, 0.85f, 0.72f, 0.84f),
            BodyStation(zRear, 0.155f, 0.84f, 0.45f, 0.96f, 0.63f, 1.08f, 0.875f, 1.06f, 0.87f, 0.72f, 0.85f),
            BodyStation(-1.62f, 0.19f, 0.89f, 0.37f, 0.97f, 0.55f, 1.02f, 0.84f, 1.00f, 0.84f, 0.69f, 0.82f),
            BodyStation(-1.94f, 0.25f, 0.82f, 0.37f, 0.91f, 0.53f, 0.95f, 0.78f, 0.93f, 0.78f, 0.64f, 0.76f),
            BodyStation(-2.14f, 0.30f, 0.72f, 0.40f, 0.82f, 0.53f, 0.86f, 0.73f, 0.84f, 0.73f, 0.58f, 0.72f)
        )
        val smoothed = CarLoftSupport.smoothStations(raw, 8)
        CarLoftSupport.emitBodyLoft(mb, smoothed, paint, paintMat, darkTrim, matteBlack, VertexMaterial.DARK_PLASTIC, centerCrownBoost = 0.008f)

        // Wheel arch flares (prominent front fenders & ultra-wide 911 RS rear hips)
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * (trackX + 0.01f), rWheel, zFront, rWheel + 0.015f, rWheel + 0.036f, 0.062f, 64, paint.brighten(1.03f), paintMat, maxTopY = 0.78f)
            mb.addWheelArchFlare(sign * (trackX + 0.04f), rWheel, zRear, rWheel + 0.016f, rWheel + 0.044f, 0.072f, 64, paint.brighten(1.03f), paintMat, maxTopY = 0.875f)
            // Classic front fender RS carbon wheel-arch vent gills
            for (g in 0..2) {
                mb.addChamferedPrism(
                    Vec3(sign * (0.94f), 0.772f, zFront + 0.14f - g * 0.07f),
                    0.042f, 0.006f, 0.014f, 0.002f,
                    matteBlack, VertexMaterial.DARK_PLASTIC, rotX = 0.16f
                )
            }
            // Side mirrors
            mb.addStrut(Vec3(sign * 0.87f, 0.74f, 0.54f), Vec3(sign * 1.03f, 0.85f, 0.46f), 0.014f, 5, paint, paintMat)
            mb.addChamferedPrism(Vec3(sign * 1.06f, 0.865f, 0.44f), 0.080f, 0.035f, 0.048f, 0.014f, paint, paintMat, taperTopX = 0.82f)
            mb.addChamferedPrism(Vec3(sign * 1.06f, 0.865f, 0.392f), 0.060f, 0.022f, 0.008f, 0.003f, chrome, VertexMaterial.CHROME)
        }

        // Crisp shut-lines, flush handles & front frunk seam
        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.62f,
            doorRearZ = -0.34f,
            sillY = 0.29f,
            midY = 0.49f,
            beltY = 0.75f,
            doorHalfW = 0.91f,
            hoodTipZ = 1.92f,
            hoodBaseZ = 0.84f,
            hoodTipY = 0.49f,
            hoodBaseY = 0.74f,
            hoodHalfW = 0.54f,
            fenderGillZ = 0.82f,
            fenderGillY = 0.56f,
            fenderGillHalfW = 0.95f,
            fuelCapZ = 0.98f,
            fuelCapY = 0.70f,
            fuelCapHalfW = 0.95f,
            addSideGills = false,
            addSideIntakeSlash = false
        )

        // Deep front GT bumper triple intake + carbon splitter
        CarDetailAssembly.buildFrontFascia(
            mb = mb,
            noseZ = 2.12f,
            splitterY = 0.145f,
            intakeCenterY = 0.265f,
            intakeHalfW = 0.66f,
            intakeHalfH = 0.095f,
            splitterHalfW = 0.82f,
            paint = paint,
            paintMat = paintMat,
            badgeColor = goldCrest,
            addCanards = false,
            addSplitterRods = false,
            addTowHook = true
        )

        // Iconic continuous sweeping 911 fastback roofline glasshouse
        val canopyStations = listOf(
            Triple(0.88f, 0.73f, 0.66f),
            Triple(0.46f, 1.04f, 0.60f),
            Triple(0.02f, 1.245f, 0.55f),
            Triple(-0.46f, 1.225f, 0.55f),
            Triple(-0.96f, 1.07f, 0.58f),
            Triple(-1.48f, 0.89f, 0.58f)
        )
        val cRings = canopyStations.mapIndexed { idx, (z, yTop, hw) ->
            val yBase = if (idx == 0 || idx == canopyStations.lastIndex) yTop - 0.02f else (yTop - 0.36f).coerceAtLeast(0.76f)
            val bw = hw + if (idx in 1..4) 0.17f else 0.07f
            listOf(
                Vec3(bw, yBase, z),
                Vec3(hw * 0.90f, yTop - 0.055f, z),
                Vec3(hw * 0.46f, yTop + 0.015f, z),
                Vec3(0f, yTop + 0.025f, z),
                Vec3(-hw * 0.46f, yTop + 0.015f, z),
                Vec3(-hw * 0.90f, yTop - 0.055f, z),
                Vec3(-bw, yBase, z)
            )
        }
        mb.addLoft(cRings, glassCol, glassMat, closedRing = false, capStart = true, capEnd = true)

        CarDetailAssembly.buildSolidRoofCap(
            mb = mb,
            stations = canopyStations.subList(1, 5).map { (z, yTop, hw) -> Triple(z, yTop, hw * 0.96f) },
            paint = paint,
            paintMat = paintMat,
            railColor = paint.brighten(0.92f),
            railMat = paintMat,
            thickness = 0.058f
        )

        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildFlushPillar(
                mb = mb,
                sideSign = sign,
                spinePoints = listOf(
                    Vec3(sign * 0.65f, 0.73f, 0.86f),
                    Vec3(sign * 0.555f, 1.005f, 0.46f),
                    Vec3(sign * 0.505f, 1.20f, 0.02f),
                    Vec3(sign * 0.505f, 1.185f, -0.46f),
                    Vec3(sign * 0.535f, 1.04f, -0.96f),
                    Vec3(sign * 0.555f, 0.87f, -1.46f)
                ),
                widths = listOf(0.056f, 0.046f, 0.044f, 0.048f, 0.058f, 0.064f),
                thicknesses = listOf(0.034f, 0.032f, 0.032f, 0.032f, 0.036f, 0.038f),
                color = paint,
                material = paintMat
            )
        }

        // Recessed rear deck vertical engine cooling slats
        mb.addChamferedPrism(Vec3(0f, 0.835f, -1.52f), 0.44f, 0.015f, 0.24f, 0.008f, darkTrim, VertexMaterial.DARK_PLASTIC, rotX = -0.18f)
        for (i in -4..4) {
            mb.addChamferedPrism(
                Vec3(i * 0.088f, 0.848f, -1.52f),
                0.010f, 0.016f, 0.22f, 0.003f,
                matteBlack, VertexMaterial.DARK_PLASTIC, rotX = -0.18f
            )
        }
        // High-mounted vertical twin brake light strips inside rear louver deck
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.06f, 0.865f, -1.36f), 0.010f, 0.014f, 0.075f, 0.002f, tailRed, VertexMaterial.EMISSIVE_STRONG, rotX = -0.22f)
        }

        // Iconic tilted round bug-eye LED headlights nestled on front fenders!
        for (sign in listOf(-1f, 1f)) {
            CarLoftSupport.buildRoundHeadlight(
                mb = mb,
                center = Vec3(sign * 0.70f, 0.638f, 1.80f),
                radius = 0.118f,
                tiltBackRad = -0.48f,
                yawRad = sign * 0.14f,
                bezelColor = chrome,
                bulbColor = Color4.fromHex(0xF6FBFF),
                addHaloRing = false,
                fourPointDrl = true,
                podColor = paint,
                podMat = paintMat
            )
            // Slim amber/white bumper DRL strips
            mb.addChamferedPrism(
                Vec3(sign * 0.64f, 0.405f, 2.04f),
                0.125f, 0.010f, 0.018f, 0.003f,
                Color4.fromHex(0xF6FBFF), VertexMaterial.EMISSIVE_STRONG, rotY = sign * -0.28f
            )
        }

        // Iconic full-width seamless crimson LED rear taillight bar
        mb.addChamferedPrism(Vec3(0f, 0.675f, -2.14f), 0.77f, 0.036f, 0.022f, 0.008f, darkTrim, VertexMaterial.DARK_PLASTIC)
        mb.addChamferedPrism(Vec3(0f, 0.675f, -2.162f), 0.74f, 0.016f, 0.014f, 0.004f, tailRed, VertexMaterial.EMISSIVE_STRONG)
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.62f, 0.675f, -2.155f), 0.14f, 0.026f, 0.018f, 0.005f, tailRed, VertexMaterial.EMISSIVE_STRONG)
        }

        // Rear diffuser + twin centered titanium exhaust pipes
        mb.addChamferedPrism(Vec3(0f, 0.27f, -2.10f), 0.68f, 0.09f, 0.09f, 0.014f, matteBlack, VertexMaterial.CARBON_FIBER)
        for (fx in listOf(-0.48f, -0.28f, 0.28f, 0.48f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.16f to -2.16f, 0.34f to -2.12f, 0.34f to -1.96f, 0.16f to -1.96f),
                x0 = fx - 0.012f, x1 = fx + 0.012f,
                color = carbon, material = VertexMaterial.CARBON_FIBER
            )
        }
        mb.addPipeZ(Vec3(-0.088f, 0.285f, -2.12f), 0.044f, 0.058f, 0.20f, 16, titanium, darkTrim, VertexMaterial.CHROME)
        mb.addPipeZ(Vec3(0.088f, 0.285f, -2.12f), 0.044f, 0.058f, 0.20f, 16, titanium, darkTrim, VertexMaterial.CHROME)

        CarDetailAssembly.buildRearFascia(
            mb = mb,
            tailZ = -2.13f,
            diffuserTopY = 0.37f,
            diffuserBotY = 0.17f,
            ventCenterY = 0.56f,
            halfW = 0.74f,
            paint = paint,
            paintMat = paintMat,
            badgeColor = goldCrest
        )

        // Iconic tall swan-neck GT3 RS rear wing!
        when (config.spoilerStyle) {
            SpoilerStyle.GT_WING -> {
                val wy = 1.12f
                val wz = -2.06f
                mb.addChamferedPrism(Vec3(0f, wy, wz), 0.94f, 0.022f, 0.165f, 0.010f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.09f)
                // Twin tall swan-neck uprights mounted from top of wing!
                for (sign in listOf(-1f, 1f)) {
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(0.80f to -1.86f, wy + 0.04f to -1.96f, wy + 0.04f to -2.10f, 0.80f to -1.98f),
                        x0 = sign * 0.38f - 0.016f, x1 = sign * 0.38f + 0.016f,
                        color = carbon, material = VertexMaterial.CARBON_FIBER
                    )
                    // Painted outer endplates
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(wy - 0.08f to -1.90f, wy + 0.11f to -1.94f, wy + 0.10f to -2.24f, wy - 0.08f to -2.20f),
                        x0 = sign * 0.94f - 0.014f, x1 = sign * 0.94f + 0.014f,
                        color = paint, material = paintMat
                    )
                }
            }
            SpoilerStyle.DUCKTAIL -> {
                mb.addChamferedPrism(Vec3(0f, 0.79f, -2.08f), 0.68f, 0.056f, 0.11f, 0.018f, paint, paintMat, rotX = -0.36f)
            }
            SpoilerStyle.CLEAN_LIP -> {
                mb.addChamferedPrism(Vec3(0f, 0.75f, -2.10f), 0.66f, 0.022f, 0.058f, 0.008f, matteBlack, VertexMaterial.DARK_PLASTIC, rotX = -0.22f)
            }
            else -> Unit
        }
    }
}
