package com.example.showroom.engine.geometry

import com.example.showroom.engine.geometry.CarLoftSupport.BodyStation
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.SpoilerStyle

/**
 * Bespoke procedural Feratti 250 GTR (1962 classic Le Mans GT berlinetta):
 *  - Long flowing teardrop hood with raised central carburetor power bulge & intake slot
 *  - Iconic TRIPLE D-shaped nose cooling vents framed above a low oval chrome-ring radiator mouth
 *  - Recessed round headlights with chrome bezels & smooth smoked plexiglass cowlings
 *  - Classic TRIPLE vertical curved front-fender extractor gills & rear quarter vents
 *  - Sweeping curved fastback roofline terminating in an authentic Kamm-tail ducktail lip
 *  - Small vintage chrome corner bumperettes, round classic taillights & quad rear exhaust pipes
 */
object Feratti250GtoBuilder {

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
        val matteBlack = Color4.fromHex(0x161920)
        val chrome = Color4.fromHex(0xDCE4EE)
        val yellowCrest = Color4.fromHex(0xF3C618)
        val amberCol = Color4.fromHex(0xFF9E1C)
        val tailRed = Color4.fromHex(0xE01A24)
        val glassCol = Color4.fromHex(0x0F151D, 1.0f)
        val glassMat = VertexMaterial(metallic = 0.45f, roughness = 0.05f, emissive = 0f, clearCoat = 1.0f)

        val zFront = car.wheelBase * 0.5f // 1.21
        val zRear = -car.wheelBase * 0.5f // -1.21
        val rWheel = car.wheelRadius      // 0.345
        val trackX = car.trackHalfWidth   // 0.87

        // Slender 1960s grand tourer proportions: long tapered nose, tight waist, arched fenders, Kamm tail
        val raw = listOf(
            BodyStation(2.14f, 0.21f, 0.42f, 0.29f, 0.58f, 0.39f, 0.66f, 0.47f, 0.64f, 0.48f, 0.48f, 0.49f),
            BodyStation(1.92f, 0.19f, 0.66f, 0.29f, 0.78f, 0.43f, 0.83f, 0.56f, 0.80f, 0.56f, 0.58f, 0.58f),
            BodyStation(1.62f, 0.18f, 0.74f, 0.34f, 0.84f, 0.51f, 0.88f, 0.68f, 0.86f, 0.64f, 0.60f, 0.67f),
            BodyStation(zFront, 0.18f, 0.69f, 0.44f, 0.82f, 0.61f, 0.90f, 0.765f, 0.88f, 0.71f, 0.62f, 0.74f),
            BodyStation(0.76f, 0.17f, 0.77f, 0.31f, 0.84f, 0.49f, 0.87f, 0.73f, 0.85f, 0.74f, 0.62f, 0.76f),
            BodyStation(0.18f, 0.17f, 0.79f, 0.28f, 0.83f, 0.47f, 0.84f, 0.73f, 0.83f, 0.75f, 0.62f, 0.77f),
            BodyStation(-0.42f, 0.17f, 0.80f, 0.30f, 0.86f, 0.51f, 0.89f, 0.77f, 0.87f, 0.78f, 0.64f, 0.79f),
            BodyStation(-0.92f, 0.18f, 0.83f, 0.36f, 0.90f, 0.56f, 0.93f, 0.81f, 0.91f, 0.81f, 0.65f, 0.81f),
            BodyStation(zRear, 0.18f, 0.74f, 0.44f, 0.85f, 0.61f, 0.94f, 0.825f, 0.92f, 0.81f, 0.65f, 0.81f),
            BodyStation(-1.62f, 0.22f, 0.77f, 0.38f, 0.84f, 0.55f, 0.87f, 0.78f, 0.85f, 0.77f, 0.61f, 0.77f),
            BodyStation(-1.94f, 0.27f, 0.69f, 0.40f, 0.77f, 0.54f, 0.80f, 0.74f, 0.78f, 0.74f, 0.56f, 0.75f),
            BodyStation(-2.12f, 0.31f, 0.60f, 0.42f, 0.69f, 0.54f, 0.72f, 0.76f, 0.70f, 0.76f, 0.52f, 0.76f)
        )
        val smoothed = CarLoftSupport.smoothStations(raw, 8)
        CarLoftSupport.emitBodyLoft(mb, smoothed, paint, paintMat, darkTrim, paint.brighten(0.84f), paintMat, centerCrownBoost = 0.018f)

        // Classic recessed wheel wells & subtle vintage wheel arch rolled lips
        mb.recessWheelWells(zFront, zRear, rWheel, trackX - 0.132f)
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * 0.88f, rWheel, zFront, rWheel + 0.014f, rWheel + 0.032f, 0.048f, 36, paint.brighten(1.04f), paintMat, maxTopY = 0.765f)
            mb.addWheelArchFlare(sign * 0.885f, rWheel, zRear, rWheel + 0.014f, rWheel + 0.034f, 0.052f, 36, paint.brighten(1.04f), paintMat, maxTopY = 0.825f)

            // Signature TRIPLE vertical curved front-fender extractor gills (250 GTO trademark!)
            for (g in 0..2) {
                val gz = 0.68f - g * 0.085f
                mb.addChamferedPrism(
                    Vec3(sign * 0.865f, 0.56f, gz),
                    0.012f, 0.092f, 0.024f, 0.004f,
                    darkTrim, VertexMaterial.DARK_PLASTIC, rotX = -0.14f
                )
            }
            // Twin rear quarter brake-cooling slits behind door
            for (g in 0..1) {
                mb.addChamferedPrism(
                    Vec3(sign * 0.895f, 0.56f, -0.78f - g * 0.072f),
                    0.012f, 0.072f, 0.020f, 0.004f,
                    darkTrim, VertexMaterial.DARK_PLASTIC, rotX = -0.10f
                )
            }
            // Classic yellow Feratti fender shield
            mb.addChamferedPrism(
                Vec3(sign * 0.865f, 0.665f, 0.78f),
                0.008f, 0.028f, 0.022f, 0.004f,
                yellowCrest, VertexMaterial.PAINT_TOOL
            )
            // Classic chrome bullet side mirror on front fender
            mb.addStrut(Vec3(sign * 0.72f, 0.75f, 0.86f), Vec3(sign * 0.78f, 0.81f, 0.84f), 0.009f, 6, chrome, VertexMaterial.CHROME)
            mb.addStrut(Vec3(sign * 0.78f, 0.82f, 0.88f), Vec3(sign * 0.78f, 0.82f, 0.78f), 0.028f, 10, chrome, VertexMaterial.CHROME)
        }

        // Crisp classic door shut-lines, chrome door handles, hood seams & fuel cap
        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.56f,
            doorRearZ = -0.46f,
            sillY = 0.29f,
            midY = 0.50f,
            beltY = 0.76f,
            doorHalfW = 0.86f,
            hoodTipZ = 1.92f,
            hoodBaseZ = 0.74f,
            hoodTipY = 0.54f,
            hoodBaseY = 0.74f,
            hoodHalfW = 0.52f,
            fenderGillZ = 0.70f,
            fenderGillY = 0.56f,
            fenderGillHalfW = 0.87f,
            fuelCapZ = -1.04f,
            fuelCapY = 0.75f,
            fuelCapHalfW = 0.92f,
            addSideGills = false,
            addSideIntakeSlash = false,
            handleCol = chrome,
            handleMat = VertexMaterial.CHROME
        )

        // Raised hood carburetor intake bulge with subtle dark front slot
        mb.addChamferedPrism(Vec3(0f, 0.755f, 1.06f), 0.24f, 0.028f, 0.44f, 0.018f, paint.brighten(1.03f), paintMat, rotX = 0.06f)
        mb.addChamferedPrism(Vec3(0f, 0.742f, 1.50f), 0.16f, 0.014f, 0.025f, 0.004f, darkTrim, VertexMaterial.DARK_PLASTIC)

        // Iconic TRIPLE D-shaped nose cooling vents above the classic oval radiator mouth!
        for (vx in listOf(-0.24f, 0f, 0.24f)) {
            mb.addChamferedPrism(
                Vec3(vx, 0.562f, 1.98f),
                0.072f, 0.022f, 0.056f, 0.008f,
                darkTrim, VertexMaterial.DARK_PLASTIC, rotX = 0.28f
            )
            mb.addChamferedPrism(
                Vec3(vx, 0.566f, 1.98f),
                0.076f, 0.006f, 0.058f, 0.003f,
                chrome, VertexMaterial.CHROME, rotX = 0.28f
            )
        }

        // Oval classic mouth radiator grille with brushed chrome surround & egg-crate crossbars
        mb.addChamferedPrism(Vec3(0f, 0.34f, 2.13f), 0.34f, 0.092f, 0.032f, 0.026f, darkTrim, VertexMaterial.DARK_PLASTIC)
        mb.addChamferedPrism(Vec3(0f, 0.425f, 2.15f), 0.32f, 0.010f, 0.016f, 0.004f, chrome, VertexMaterial.CHROME)
        mb.addChamferedPrism(Vec3(0f, 0.255f, 2.15f), 0.32f, 0.010f, 0.016f, 0.004f, chrome, VertexMaterial.CHROME)
        for (gx in listOf(-0.18f, -0.06f, 0.06f, 0.18f)) {
            mb.addChamferedPrism(Vec3(gx, 0.34f, 2.15f), 0.006f, 0.082f, 0.012f, 0.002f, Color4.fromHex(0x8D97A5), VertexMaterial.CHROME)
        }
        // Small nose crest badge & classic amber fog/marker lights flanking the grille
        mb.addChamferedPrism(Vec3(0f, 0.46f, 2.13f), 0.036f, 0.012f, 0.018f, 0.004f, yellowCrest, VertexMaterial.PAINT_TOOL, rotX = 0.25f)
        for (sign in listOf(-1f, 1f)) {
            mb.addStrut(
                Vec3(sign * 0.46f, 0.38f, 2.08f),
                Vec3(sign * 0.46f, 0.38f, 2.115f),
                radius = 0.028f, sides = 12, color = amberCol, material = VertexMaterial.EMISSIVE_STRONG
            )
            mb.addStrut(
                Vec3(sign * 0.46f, 0.38f, 2.07f),
                Vec3(sign * 0.46f, 0.38f, 2.105f),
                radius = 0.034f, sides = 12, color = chrome, material = VertexMaterial.CHROME
            )
        }

        // Classic split front & rear chrome corner bumperettes
        CarLoftSupport.buildChromeBumperBar(mb, 2.14f, 0.275f, 0.68f, 0.16f, isFront = true, addOverriders = false, addSplitQuarterOnly = true)
        CarLoftSupport.buildChromeBumperBar(mb, -2.12f, 0.32f, 0.66f, 0.14f, isFront = false, addOverriders = false, addSplitQuarterOnly = true)

        // Covered round classic headlights with chrome bezels & teardrop plexiglass fairing trim
        for (sign in listOf(-1f, 1f)) {
            CarLoftSupport.buildRoundHeadlight(
                mb = mb,
                center = Vec3(sign * 0.61f, 0.575f, 1.84f),
                radius = 0.108f,
                tiltBackRad = -0.34f,
                yawRad = sign * 0.14f,
                bezelColor = chrome,
                bulbColor = Color4.fromHex(0xFFF2CC),
                podColor = paint,
                podMat = paintMat
            )
        }

        // Sweeping 1962 berlinetta greenhouse with chrome surrounds (balanced windshield, roof & rear glass)
        val canopyStations = listOf(
            Triple(0.64f, 0.76f, 0.60f),
            Triple(0.36f, 0.99f, 0.54f),
            Triple(0.06f, 1.16f, 0.50f),
            Triple(-0.54f, 1.18f, 0.51f),
            Triple(-1.10f, 0.99f, 0.53f),
            Triple(-1.62f, 0.80f, 0.52f)
        )
        CarDetailAssembly.buildSculptedGreenhouse(
            mb = mb,
            canopyStations = canopyStations,
            glassCol = glassCol,
            glassMat = glassMat,
            beltFloorY = 0.76f,
            sideOutPad = 0.14f,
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
                    Vec3(sign * 0.58f, 0.755f, 0.62f),
                    Vec3(sign * 0.505f, 0.965f, 0.36f),
                    Vec3(sign * 0.46f, 1.125f, 0.06f),
                    Vec3(sign * 0.465f, 1.145f, -0.54f),
                    Vec3(sign * 0.485f, 0.96f, -1.10f),
                    Vec3(sign * 0.50f, 0.78f, -1.60f)
                ),
                widths = listOf(0.040f, 0.036f, 0.038f, 0.046f, 0.054f, 0.060f),
                thicknesses = listOf(0.030f, 0.028f, 0.028f, 0.030f, 0.032f, 0.034f),
                color = paint,
                material = paintMat
            )
        }

        // Authentic Kamm-tail rear panel with integrated upswept spoiler lip, twin round lights & quad chrome pipes!
        mb.addChamferedPrism(Vec3(0f, 0.78f, -2.09f), 0.66f, 0.036f, 0.075f, 0.012f, paint.brighten(1.04f), paintMat, rotX = -0.34f)
        for (sign in listOf(-1f, 1f)) {
            // Classic twin round stacked/side-by-side vintage crimson taillights
            mb.addStrut(Vec3(sign * 0.55f, 0.625f, -2.11f), Vec3(sign * 0.55f, 0.625f, -2.145f), 0.044f, 14, chrome, VertexMaterial.CHROME)
            mb.addStrut(Vec3(sign * 0.55f, 0.625f, -2.12f), Vec3(sign * 0.55f, 0.625f, -2.155f), 0.034f, 12, tailRed, VertexMaterial.EMISSIVE_STRONG)
            mb.addStrut(Vec3(sign * 0.44f, 0.555f, -2.11f), Vec3(sign * 0.44f, 0.555f, -2.145f), 0.032f, 12, chrome, VertexMaterial.CHROME)
            mb.addStrut(Vec3(sign * 0.44f, 0.555f, -2.12f), Vec3(sign * 0.44f, 0.555f, -2.155f), 0.024f, 10, amberCol, VertexMaterial.EMISSIVE_STRONG)
        }
        // Center classic plate & chrome badge
        mb.addChamferedPrism(Vec3(0f, 0.56f, -2.13f), 0.16f, 0.042f, 0.010f, 0.004f, Color4.fromHex(0xDCE3EB), VertexMaterial.DARK_PLASTIC)
        mb.addChamferedPrism(Vec3(0f, 0.68f, -2.13f), 0.038f, 0.014f, 0.010f, 0.003f, yellowCrest, VertexMaterial.CHROME)

        // Classic quad rear chrome exhaust pipes under the Kamm-tail
        for (ex in listOf(-0.42f, -0.32f, 0.32f, 0.42f)) {
            mb.addPipeZ(Vec3(ex, 0.255f, -2.06f), 0.026f, 0.034f, 0.24f, 12, chrome, darkTrim, VertexMaterial.CHROME)
        }

        // Optional GT wing if user switches aero tab
        if (config.spoilerStyle == SpoilerStyle.GT_WING) {
            val wy = 0.99f
            mb.addChamferedPrism(Vec3(0f, wy, -2.04f), 0.78f, 0.016f, 0.12f, 0.008f, matteBlack, VertexMaterial.CARBON_FIBER, rotX = -0.10f)
            for (sign in listOf(-1f, 1f)) {
                mb.addStrut(Vec3(sign * 0.38f, 0.76f, -1.98f), Vec3(sign * 0.38f, wy, -2.04f), 0.012f, 6, matteBlack, VertexMaterial.DARK_PLASTIC)
            }
        }
    }
}
