package com.example.showroom.engine.geometry

import com.example.showroom.engine.geometry.CarLoftSupport.BodyStation
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.SpoilerStyle

/**
 * Bespoke procedural Jaguard F-Type R (British front-engine V8 grand touring coupe):
 *  - Long muscular clamshell hood with twin recessed dark cooling vents
 *  - Signature wide oval honeycomb front grille with brushed chrome surround
 *  - Sharp slim swept-back J-blade LED headlights & large flanking air curtains
 *  - Graceful low fastback coupe roofline flowing over wide rear shoulders
 *  - Slim wrap-around rear LED taillights & signature quad chrome exhaust pipes
 */
object JaguardFTypeBuilder {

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
        val brgBadge = Color4.fromHex(0x134B32)
        val tailRed = Color4.fromHex(0xFF1F30)
        val glassCol = Color4.fromHex(0x0A0E15, 1.0f)
        val glassMat = VertexMaterial(metallic = 0.50f, roughness = 0.05f, emissive = 0f, clearCoat = 1.0f)

        val zFront = car.wheelBase * 0.5f // 1.31
        val zRear = -car.wheelBase * 0.5f // -1.31
        val rWheel = car.wheelRadius      // 0.358
        val trackX = car.trackHalfWidth   // 0.96

        val raw = listOf(
            BodyStation(2.24f, 0.15f, 0.56f, 0.25f, 0.74f, 0.38f, 0.80f, 0.50f, 0.78f, 0.52f, 0.60f, 0.54f),
            BodyStation(2.00f, 0.15f, 0.78f, 0.28f, 0.90f, 0.44f, 0.94f, 0.60f, 0.91f, 0.61f, 0.68f, 0.62f),
            BodyStation(1.68f, 0.15f, 0.85f, 0.35f, 0.95f, 0.53f, 0.98f, 0.71f, 0.96f, 0.69f, 0.70f, 0.70f),
            BodyStation(zFront, 0.15f, 0.78f, 0.46f, 0.92f, 0.64f, 1.00f, 0.80f, 0.98f, 0.76f, 0.72f, 0.76f),
            BodyStation(0.84f, 0.145f, 0.87f, 0.33f, 0.94f, 0.52f, 0.96f, 0.78f, 0.94f, 0.79f, 0.71f, 0.80f),
            BodyStation(0.28f, 0.14f, 0.90f, 0.29f, 0.94f, 0.49f, 0.94f, 0.79f, 0.92f, 0.82f, 0.70f, 0.82f),
            BodyStation(-0.34f, 0.14f, 0.91f, 0.30f, 0.96f, 0.52f, 0.98f, 0.83f, 0.96f, 0.85f, 0.71f, 0.85f),
            BodyStation(-0.88f, 0.15f, 0.93f, 0.35f, 1.00f, 0.57f, 1.03f, 0.87f, 1.01f, 0.87f, 0.71f, 0.86f),
            BodyStation(zRear, 0.16f, 0.82f, 0.45f, 0.94f, 0.63f, 1.04f, 0.885f, 1.02f, 0.87f, 0.71f, 0.86f),
            BodyStation(-1.74f, 0.20f, 0.86f, 0.38f, 0.94f, 0.55f, 0.98f, 0.84f, 0.96f, 0.83f, 0.68f, 0.82f),
            BodyStation(-2.06f, 0.26f, 0.78f, 0.39f, 0.87f, 0.54f, 0.91f, 0.79f, 0.89f, 0.78f, 0.62f, 0.77f),
            BodyStation(-2.24f, 0.31f, 0.68f, 0.42f, 0.79f, 0.54f, 0.83f, 0.74f, 0.80f, 0.74f, 0.56f, 0.73f)
        )
        val smoothed = CarLoftSupport.smoothStations(raw, 8)
        CarLoftSupport.emitBodyLoft(mb, smoothed, paint, paintMat, darkTrim, carbon, VertexMaterial.CARBON_FIBER, centerCrownBoost = 0.016f)

        // Wheel arch flares + twin clamshell hood vents + side fender vents
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * (trackX + 0.01f), rWheel, zFront, rWheel + 0.015f, rWheel + 0.036f, 0.058f, 64, paint.brighten(1.04f), paintMat, maxTopY = 0.80f)
            mb.addWheelArchFlare(sign * (trackX + 0.02f), rWheel, zRear, rWheel + 0.015f, rWheel + 0.040f, 0.066f, 64, paint.brighten(1.04f), paintMat, maxTopY = 0.885f)
            // Long hood twin recessed R-spec heat extractors
            mb.addChamferedPrism(Vec3(sign * 0.30f, 0.745f, 1.38f), 0.095f, 0.010f, 0.16f, 0.004f, matteBlack, VertexMaterial.DARK_PLASTIC, rotX = 0.12f)
            mb.addChamferedPrism(Vec3(sign * 0.30f, 0.752f, 1.38f), 0.082f, 0.005f, 0.012f, 0.002f, chrome, VertexMaterial.CHROME, rotX = 0.12f)
            // Signature vertical brushed chrome side fender gill
            mb.addChamferedPrism(Vec3(sign * 0.96f, 0.62f, 0.78f), 0.010f, 0.085f, 0.042f, 0.004f, matteBlack, VertexMaterial.DARK_PLASTIC)
            mb.addChamferedPrism(Vec3(sign * 0.968f, 0.62f, 0.78f), 0.008f, 0.072f, 0.012f, 0.002f, chrome, VertexMaterial.CHROME)
            // Mirrors
            mb.addStrut(Vec3(sign * 0.87f, 0.78f, 0.44f), Vec3(sign * 1.03f, 0.88f, 0.36f), 0.014f, 5, paint, paintMat)
            mb.addChamferedPrism(Vec3(sign * 1.06f, 0.895f, 0.34f), 0.080f, 0.034f, 0.048f, 0.014f, paint, paintMat, taperTopX = 0.84f)
            mb.addChamferedPrism(Vec3(sign * 1.06f, 0.895f, 0.292f), 0.060f, 0.022f, 0.008f, 0.003f, chrome, VertexMaterial.CHROME)
        }

        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.56f,
            doorRearZ = -0.44f,
            sillY = 0.31f,
            midY = 0.52f,
            beltY = 0.80f,
            doorHalfW = 0.92f,
            hoodTipZ = 2.02f,
            hoodBaseZ = 0.74f,
            hoodTipY = 0.60f,
            hoodBaseY = 0.80f,
            hoodHalfW = 0.60f,
            fenderGillZ = 0.82f,
            fenderGillY = 0.62f,
            fenderGillHalfW = 0.96f,
            fuelCapZ = -0.96f,
            fuelCapY = 0.78f,
            fuelCapHalfW = 1.01f,
            addSideGills = false,
            addSideIntakeSlash = false
        )

        // Bespoke Jaguard oval honeycomb front grille with chrome ring & twin air curtains!
        mb.addChamferedPrism(Vec3(0f, 0.34f, 2.22f), 0.44f, 0.125f, 0.032f, 0.022f, darkTrim, VertexMaterial.DARK_PLASTIC)
        // Brushed chrome upper & lower grille surround bars
        mb.addChamferedPrism(Vec3(0f, 0.465f, 2.242f), 0.42f, 0.014f, 0.020f, 0.005f, chrome, VertexMaterial.CHROME)
        mb.addChamferedPrism(Vec3(0f, 0.215f, 2.242f), 0.42f, 0.012f, 0.020f, 0.005f, chrome, VertexMaterial.CHROME)
        for (row in -1..1) {
            mb.addChamferedPrism(Vec3(0f, 0.34f + row * 0.048f, 2.244f), 0.40f, 0.006f, 0.012f, 0.002f, Color4.fromHex(0x28303B), VertexMaterial.STEEL_STRUCT)
        }
        // Center green & silver Jaguard oval crest inside the grille!
        mb.addChamferedPrism(Vec3(0f, 0.345f, 2.256f), 0.058f, 0.026f, 0.010f, 0.005f, chrome, VertexMaterial.CHROME)
        mb.addChamferedPrism(Vec3(0f, 0.345f, 2.262f), 0.046f, 0.018f, 0.008f, 0.004f, brgBadge, VertexMaterial.PAINT_TOOL)
        // Flanking deep front bumper air curtains + slim carbon chin lip
        mb.addChamferedPrism(Vec3(0f, 0.155f, 2.20f), 0.78f, 0.016f, 0.11f, 0.008f, carbon, VertexMaterial.CARBON_FIBER)
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.62f, 0.33f, 2.12f), 0.15f, 0.11f, 0.028f, 0.008f, darkTrim, VertexMaterial.DARK_PLASTIC, rotY = sign * -0.40f)
            mb.addChamferedPrism(Vec3(sign * 0.62f, 0.33f, 2.14f), 0.135f, 0.010f, 0.016f, 0.003f, chrome, VertexMaterial.CHROME, rotY = sign * -0.40f)
        }

        // Low sweeping British fastback glasshouse (cab-backward grand tourer proportions!)
        val canopyStations = listOf(
            Triple(0.76f, 0.79f, 0.66f),
            Triple(0.32f, 1.07f, 0.60f),
            Triple(-0.18f, 1.24f, 0.56f),
            Triple(-0.70f, 1.20f, 0.56f),
            Triple(-1.24f, 1.04f, 0.58f),
            Triple(-1.72f, 0.86f, 0.56f)
        )
        val cRings = canopyStations.mapIndexed { idx, (z, yTop, hw) ->
            val yBase = if (idx == 0 || idx == canopyStations.lastIndex) yTop - 0.02f else (yTop - 0.34f).coerceAtLeast(0.80f)
            val bw = hw + if (idx in 1..4) 0.16f else 0.06f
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
            stations = canopyStations.subList(1, 5).map { (z, yTop, hw) -> Triple(z, yTop, hw * 0.96f) },
            paint = paint,
            paintMat = paintMat,
            railColor = chrome,
            railMat = VertexMaterial.CHROME,
            thickness = 0.058f
        )

        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildFlushPillar(
                mb = mb,
                sideSign = sign,
                spinePoints = listOf(
                    Vec3(sign * 0.65f, 0.785f, 0.74f),
                    Vec3(sign * 0.555f, 1.035f, 0.32f),
                    Vec3(sign * 0.515f, 1.195f, -0.18f),
                    Vec3(sign * 0.515f, 1.165f, -0.70f),
                    Vec3(sign * 0.535f, 1.01f, -1.24f),
                    Vec3(sign * 0.545f, 0.84f, -1.70f)
                ),
                widths = listOf(0.056f, 0.046f, 0.044f, 0.050f, 0.058f, 0.064f),
                thicknesses = listOf(0.034f, 0.032f, 0.032f, 0.032f, 0.036f, 0.038f),
                color = paint,
                material = paintMat
            )
        }

        // Sharp slim swept-back J-blade LED headlights seated cleanly proud onto the fender/hood slope!
        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildSculptedHeadlight(
                mb = mb,
                sideSign = sign,
                center = Vec3(sign * 0.67f, 0.648f, 1.99f),
                halfW = 0.168f,
                halfH = 0.028f,
                halfD = 0.110f,
                rotX = 0.30f,
                rotY = sign * -0.26f,
                projectorCount = 2,
                drlStyle = CarDetailAssembly.HeadlightDrlStyle.STACKED_BLADE,
                amberAccent = false
            )
        }

        // Slim iconic wrap-around rear LED taillights (chicane curve!)
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.56f, 0.695f, -2.238f), 0.21f, 0.026f, 0.020f, 0.006f, darkTrim, VertexMaterial.DARK_PLASTIC)
            mb.addChamferedPrism(Vec3(sign * 0.56f, 0.695f, -2.256f), 0.19f, 0.011f, 0.014f, 0.003f, tailRed, VertexMaterial.EMISSIVE_STRONG)
            // Classic round accent inner eye
            mb.addStrut(
                Vec3(sign * 0.44f, 0.695f, -2.240f),
                Vec3(sign * 0.44f, 0.695f, -2.264f),
                radius = 0.022f, sides = 12, color = tailRed, material = VertexMaterial.EMISSIVE_STRONG
            )
        }

        // Glossy black rear diffuser + signature QUAD chrome exhaust pipes (2 each side!)
        mb.addChamferedPrism(Vec3(0f, 0.28f, -2.20f), 0.72f, 0.095f, 0.08f, 0.014f, matteBlack, VertexMaterial.DARK_PLASTIC)
        for (ex in listOf(-0.52f, -0.40f, 0.40f, 0.52f)) {
            mb.addPipeZ(Vec3(ex, 0.29f, -2.22f), 0.036f, 0.048f, 0.19f, 14, chrome, darkTrim, VertexMaterial.CHROME)
        }
        CarDetailAssembly.buildRearFascia(
            mb = mb,
            tailZ = -2.23f,
            diffuserTopY = 0.38f,
            diffuserBotY = 0.18f,
            ventCenterY = 0.57f,
            halfW = 0.74f,
            paint = paint,
            paintMat = paintMat,
            badgeColor = chrome
        )

        // Optional rear spoiler
        when (config.spoilerStyle) {
            SpoilerStyle.GT_WING -> {
                val wy = 1.00f
                val wz = -2.10f
                mb.addChamferedPrism(Vec3(0f, wy, wz), 0.88f, 0.018f, 0.14f, 0.008f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.10f)
                for (sign in listOf(-1f, 1f)) {
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(0.74f to -1.98f, wy to -2.04f, wy to -2.16f, 0.74f to -2.12f),
                        x0 = sign * 0.42f - 0.014f, x1 = sign * 0.42f + 0.014f,
                        color = carbon, material = VertexMaterial.CARBON_FIBER
                    )
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(wy - 0.06f to -1.95f, wy + 0.08f to -1.98f, wy + 0.07f to -2.24f, wy - 0.06f to -2.22f),
                        x0 = sign * 0.88f - 0.012f, x1 = sign * 0.88f + 0.012f,
                        color = carbon, material = VertexMaterial.CARBON_FIBER
                    )
                }
            }
            SpoilerStyle.DUCKTAIL -> {
                mb.addChamferedPrism(Vec3(0f, 0.775f, -2.18f), 0.66f, 0.044f, 0.095f, 0.016f, paint, paintMat, rotX = -0.32f)
            }
            SpoilerStyle.CLEAN_LIP -> {
                mb.addChamferedPrism(Vec3(0f, 0.752f, -2.19f), 0.64f, 0.018f, 0.048f, 0.006f, paint, paintMat, rotX = -0.20f)
            }
            else -> Unit
        }
    }
}
