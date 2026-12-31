package com.example.showroom.engine.geometry

import com.example.showroom.engine.geometry.CarLoftSupport.BodyStation
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.SpoilerStyle

/**
 * Bespoke procedural Feratti 488 GTX (mid-engine V8 berlinetta):
 *  - Fluid Italian low-nose wedge with muscular sculpted rear haunches
 *  - Large recessed dual side air intakes with horizontal carbon splitter blade
 *  - Vertical swept bi-LED headlights & twin aggressive front splitter ducts
 *  - Transparent glass rear engine bay revealing twin crimson V8 intake plenums
 *  - Iconic twin round crimson halo taillights & twin high-mounted titanium exhausts
 */
object Feratti488Builder {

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
        val chrome = Color4.fromHex(0xD2DBE6)
        val titanium = Color4.fromHex(0x5B6575)
        val engineRed = Color4.fromHex(0xB81922)
        val yellowCrest = Color4.fromHex(0xF3C618)
        val glassCol = Color4.fromHex(0x0A0E15, 1.0f)
        val glassMat = VertexMaterial(metallic = 0.50f, roughness = 0.05f, emissive = 0f, clearCoat = 1.0f)

        val zFront = car.wheelBase * 0.5f // 1.325
        val zRear = -car.wheelBase * 0.5f // -1.325
        val rWheel = car.wheelRadius      // 0.356
        val trackX = car.trackHalfWidth   // 0.99

        val raw = listOf(
            BodyStation(2.26f, 0.14f, 0.52f, 0.22f, 0.70f, 0.30f, 0.78f, 0.38f, 0.76f, 0.40f, 0.58f, 0.39f),
            BodyStation(2.04f, 0.14f, 0.76f, 0.25f, 0.89f, 0.35f, 0.95f, 0.49f, 0.92f, 0.49f, 0.68f, 0.47f),
            BodyStation(1.74f, 0.15f, 0.86f, 0.31f, 0.96f, 0.46f, 1.00f, 0.62f, 0.98f, 0.59f, 0.70f, 0.57f),
            BodyStation(zFront, 0.15f, 0.79f, 0.44f, 0.93f, 0.60f, 1.04f, 0.755f, 1.02f, 0.69f, 0.72f, 0.66f),
            BodyStation(0.92f, 0.14f, 0.88f, 0.31f, 0.95f, 0.49f, 0.99f, 0.72f, 0.97f, 0.72f, 0.71f, 0.71f),
            BodyStation(0.46f, 0.13f, 0.91f, 0.26f, 0.94f, 0.43f, 0.92f, 0.70f, 0.91f, 0.74f, 0.71f, 0.74f),
            BodyStation(-0.08f, 0.13f, 0.92f, 0.26f, 0.95f, 0.44f, 0.93f, 0.73f, 0.93f, 0.78f, 0.72f, 0.77f),
            BodyStation(-0.62f, 0.14f, 0.95f, 0.30f, 1.00f, 0.50f, 1.04f, 0.80f, 1.03f, 0.83f, 0.74f, 0.81f),
            BodyStation(zRear, 0.15f, 0.84f, 0.44f, 0.96f, 0.62f, 1.07f, 0.845f, 1.06f, 0.85f, 0.74f, 0.83f),
            BodyStation(-1.72f, 0.19f, 0.90f, 0.36f, 0.98f, 0.54f, 1.03f, 0.82f, 1.01f, 0.83f, 0.71f, 0.81f),
            BodyStation(-2.06f, 0.24f, 0.84f, 0.35f, 0.93f, 0.51f, 0.97f, 0.78f, 0.95f, 0.79f, 0.66f, 0.77f),
            BodyStation(-2.26f, 0.29f, 0.74f, 0.38f, 0.84f, 0.51f, 0.88f, 0.74f, 0.86f, 0.75f, 0.60f, 0.73f)
        )
        val smoothed = CarLoftSupport.smoothStations(raw, 8)
        CarLoftSupport.emitBodyLoft(mb, smoothed, paint, paintMat, darkTrim, carbon, VertexMaterial.CARBON_FIBER)

        // Wheel arch flares
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * (trackX + 0.01f), rWheel, zFront, rWheel + 0.015f, rWheel + 0.038f, 0.062f, 64, paint.brighten(1.04f), paintMat, maxTopY = 0.755f)
            mb.addWheelArchFlare(sign * (trackX + 0.02f), rWheel, zRear, rWheel + 0.015f, rWheel + 0.042f, 0.070f, 64, paint.brighten(1.04f), paintMat, maxTopY = 0.845f)
        }

        // Crisp panel shut-lines, flush handles & sculpted side intakes
        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.64f,
            doorRearZ = -0.36f,
            sillY = 0.28f,
            midY = 0.46f,
            beltY = 0.71f,
            doorHalfW = 0.92f,
            hoodTipZ = 1.98f,
            hoodBaseZ = 0.92f,
            hoodTipY = 0.49f,
            hoodBaseY = 0.72f,
            hoodHalfW = 0.56f,
            fenderGillZ = 0.90f,
            fenderGillY = 0.54f,
            fenderGillHalfW = 0.96f,
            fuelCapZ = -0.92f,
            fuelCapY = 0.74f,
            fuelCapHalfW = 1.03f,
            addSideGills = false,
            addSideIntakeSlash = false
        )

        // Iconic sculpted Feratti 488 split side air intakes behind doors + yellow fender shield emblem!
        for (sign in listOf(-1f, 1f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.36f to -0.36f, 0.74f to -0.58f, 0.68f to -0.94f, 0.34f to -0.84f),
                x0 = sign * 0.86f, x1 = sign * 1.03f,
                color = darkTrim, material = VertexMaterial.DARK_PLASTIC, bevelScale = 0.84f
            )
            // Signature horizontal body-colored/carbon aero splitter blade dividing the side intake
            mb.addChamferedPrism(
                Vec3(sign * 1.00f, 0.56f, -0.66f),
                0.045f, 0.015f, 0.22f, 0.005f,
                paint.brighten(1.06f), paintMat, rotX = -0.06f
            )
            // Classic yellow Feratti fender crest behind front wheel arch
            mb.addChamferedPrism(
                Vec3(sign * 0.975f, 0.61f, 0.86f),
                0.008f, 0.030f, 0.024f, 0.004f,
                yellowCrest, VertexMaterial.PAINT_TOOL
            )
            // Sleek stalked side mirrors
            mb.addStrut(Vec3(sign * 0.86f, 0.71f, 0.60f), Vec3(sign * 1.04f, 0.83f, 0.52f), 0.014f, 5, paint, paintMat)
            mb.addChamferedPrism(Vec3(sign * 1.07f, 0.845f, 0.50f), 0.082f, 0.034f, 0.050f, 0.014f, paint, paintMat, taperTopX = 0.84f)
            mb.addChamferedPrism(Vec3(sign * 1.07f, 0.845f, 0.452f), 0.062f, 0.022f, 0.008f, 0.003f, chrome, VertexMaterial.CHROME)
        }

        // Curved front fascia with signature twin splitter aero pillar
        CarDetailAssembly.buildFrontFascia(
            mb = mb,
            noseZ = 2.24f,
            splitterY = 0.145f,
            intakeCenterY = 0.255f,
            intakeHalfW = 0.66f,
            intakeHalfH = 0.095f,
            splitterHalfW = 0.82f,
            paint = paint,
            paintMat = paintMat,
            badgeColor = yellowCrest,
            addCanards = false,
            addSplitterRods = false,
            addTowHook = false
        )
        // Center aero nose bridge pillar
        mb.addChamferedPrism(Vec3(0f, 0.255f, 2.24f), 0.024f, 0.10f, 0.042f, 0.006f, carbon, VertexMaterial.CARBON_FIBER)

        // Sculpted teardrop canopy + solid roof panel
        val canopyStations = listOf(
            Triple(0.96f, 0.69f, 0.68f),
            Triple(0.56f, 0.94f, 0.62f),
            Triple(0.14f, 1.13f, 0.56f),
            Triple(-0.28f, 1.15f, 0.55f),
            Triple(-0.74f, 1.04f, 0.57f),
            Triple(-1.18f, 0.90f, 0.56f)
        )
        val cRings = canopyStations.mapIndexed { idx, (z, yTop, hw) ->
            val yBase = if (idx == 0 || idx == canopyStations.lastIndex) yTop - 0.02f else (yTop - 0.34f).coerceAtLeast(0.72f)
            val bw = hw + if (idx in 1..4) 0.15f else 0.06f
            listOf(
                Vec3(bw, yBase, z),
                Vec3(hw * 0.92f, yTop - 0.05f, z),
                Vec3(hw * 0.48f, yTop + 0.015f, z),
                Vec3(0f, yTop + 0.025f, z),
                Vec3(-hw * 0.48f, yTop + 0.015f, z),
                Vec3(-hw * 0.92f, yTop - 0.05f, z),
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

        // Sweeping painted flying C-pillar buttresses framing the glass V8 bay
        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildFlushPillar(
                mb = mb,
                sideSign = sign,
                spinePoints = listOf(
                    Vec3(sign * 0.66f, 0.695f, 0.94f),
                    Vec3(sign * 0.57f, 0.92f, 0.56f),
                    Vec3(sign * 0.51f, 1.10f, 0.14f),
                    Vec3(sign * 0.50f, 1.12f, -0.28f),
                    Vec3(sign * 0.53f, 1.01f, -0.74f),
                    Vec3(sign * 0.57f, 0.86f, -1.24f)
                ),
                widths = listOf(0.058f, 0.048f, 0.044f, 0.048f, 0.062f, 0.072f),
                thicknesses = listOf(0.036f, 0.032f, 0.032f, 0.032f, 0.036f, 0.040f),
                color = paint,
                material = paintMat
            )
        }

        // Transparent V8 engine bay window with signature twin crimson plenum covers underneath!
        mb.addChamferedPrism(Vec3(0f, 0.84f, -1.32f), 0.42f, 0.02f, 0.48f, 0.01f, darkTrim, VertexMaterial.DARK_PLASTIC)
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.16f, 0.865f, -1.30f), 0.09f, 0.032f, 0.34f, 0.012f, engineRed, VertexMaterial.PAINT_TOOL)
            mb.addChamferedPrism(Vec3(sign * 0.16f, 0.892f, -1.30f), 0.075f, 0.008f, 0.022f, 0.002f, chrome, VertexMaterial.CHROME)
        }
        // Dark louver strips framing the engine window
        for (i in 0..3) {
            val z = -1.04f - i * 0.18f
            val y = 0.90f - i * 0.018f
            for (sign in listOf(-1f, 1f)) {
                mb.addChamferedPrism(Vec3(sign * 0.42f, y, z), 0.11f, 0.009f, 0.030f, 0.003f, matteBlack, VertexMaterial.DARK_PLASTIC, rotX = -0.14f)
            }
        }

        // Vertical swept bi-LED headlights hugging the high front fender crests
        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildSculptedHeadlight(
                mb = mb,
                sideSign = sign,
                center = Vec3(sign * 0.66f, 0.565f, 1.88f),
                halfW = 0.125f,
                halfH = 0.030f,
                halfD = 0.105f,
                rotX = 0.34f,
                rotY = sign * -0.22f,
                projectorCount = 2,
                drlStyle = CarDetailAssembly.HeadlightDrlStyle.BROW_SWEEP,
                amberAccent = false
            )
        }

        // Iconic twin round crimson halo taillights (488 signature!)
        for (sign in listOf(-1f, 1f)) {
            CarLoftSupport.buildRoundTaillight(
                mb = mb,
                center = Vec3(sign * 0.61f, 0.645f, -2.26f),
                outerR = 0.088f
            )
        }

        // Wide dark rear honeycomb diffuser with twin high titanium exhaust pipes & vertical strakes
        mb.addChamferedPrism(Vec3(0f, 0.31f, -2.23f), 0.72f, 0.11f, 0.075f, 0.015f, matteBlack, VertexMaterial.CARBON_FIBER)
        for (fx in listOf(-0.56f, -0.32f, 0.0f, 0.32f, 0.56f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.16f to -2.29f, 0.38f to -2.24f, 0.38f to -2.06f, 0.16f to -2.06f),
                x0 = fx - 0.013f, x1 = fx + 0.013f,
                color = carbon, material = VertexMaterial.CARBON_FIBER
            )
        }
        mb.addPipeZ(Vec3(-0.24f, 0.38f, -2.24f), 0.048f, 0.064f, 0.20f, 16, titanium, darkTrim, VertexMaterial.CHROME, -0.01f)
        mb.addPipeZ(Vec3(0.24f, 0.38f, -2.24f), 0.048f, 0.064f, 0.20f, 16, titanium, darkTrim, VertexMaterial.CHROME, -0.01f)

        CarDetailAssembly.buildRearFascia(
            mb = mb,
            tailZ = -2.25f,
            diffuserTopY = 0.42f,
            diffuserBotY = 0.17f,
            ventCenterY = 0.60f,
            halfW = 0.76f,
            paint = paint,
            paintMat = paintMat,
            badgeColor = yellowCrest
        )

        // Optional aero wing
        when (config.spoilerStyle) {
            SpoilerStyle.GT_WING -> {
                val wy = 0.99f
                val wz = -2.14f
                mb.addChamferedPrism(Vec3(0f, wy, wz), 0.92f, 0.018f, 0.145f, 0.008f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.10f)
                for (sign in listOf(-1f, 1f)) {
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(0.74f to -2.02f, wy to -2.08f, wy to -2.20f, 0.74f to -2.16f),
                        x0 = sign * 0.44f - 0.014f, x1 = sign * 0.44f + 0.014f,
                        color = carbon, material = VertexMaterial.CARBON_FIBER
                    )
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(wy - 0.07f to -1.98f, wy + 0.08f to -2.00f, wy + 0.07f to -2.30f, wy - 0.06f to -2.28f),
                        x0 = sign * 0.92f - 0.012f, x1 = sign * 0.92f + 0.012f,
                        color = carbon, material = VertexMaterial.CARBON_FIBER
                    )
                }
            }
            SpoilerStyle.DUCKTAIL -> {
                mb.addChamferedPrism(Vec3(0f, 0.77f, -2.22f), 0.70f, 0.045f, 0.095f, 0.016f, paint, paintMat, rotX = -0.34f)
            }
            SpoilerStyle.CLEAN_LIP -> {
                mb.addChamferedPrism(Vec3(0f, 0.752f, -2.22f), 0.68f, 0.020f, 0.052f, 0.008f, paint, paintMat, rotX = -0.22f)
            }
            else -> Unit
        }
    }
}
