package com.example.showroom.engine.geometry

import com.example.showroom.engine.geometry.CarLoftSupport.BodyStation
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig

/**
 * Bespoke Le Mans hypercar V10 prototype builder for [com.example.showroom.engine.model.ShowroomCarId.KORSEN_V10_LM].
 * Sculpted LMP front end: high muscular fender crowns wrapping cleanly over the front & rear wheels
 * (zero protruding wheel-arch rings), recessed central nose valley with slope-aligned hood cooling
 * extractor, tapered wrap-around carbon splitter, flush multi-projector LED headlights, flowing
 * flying-buttress rear haunches, roof snorkel + dorsal shark fin, full-width LED rear blade,
 * multi-fin diffuser, and twin center-high hollow titanium exhaust tips.
 */
object KorsenV10Builder {

    fun build(mb: MeshBuilder, config: CarBuildConfig) {
        val car = config.carId
        val paint = config.paintColor()
        val paintMat = VertexMaterial(
            metallic = config.paint.metallic,
            roughness = config.paint.roughness,
            emissive = 0f,
            clearCoat = config.paint.clearCoat
        )
        val accent = Color4.fromHex(config.paint.accentHex)
        val carbon = Color4.fromHex(0x14181F)
        val darkTrim = Color4.fromHex(0x090C11)
        val glassCol = Color4.fromHex(0x09111B, 0.96f)
        val glassMat = VertexMaterial(metallic = 0.85f, roughness = 0.05f, emissive = 0f, clearCoat = 1.0f)
        val titanium = Color4.fromHex(0xA8B4C2)
        val tailRed = Color4.fromHex(0xFF1F2B)

        val zFront = car.wheelBase * 0.5f  // 1.36f
        val zRear = -car.wheelBase * 0.5f  // -1.36f
        val trackX = car.trackHalfWidth    // 0.935f
        val rWheel = car.wheelRadius       // 0.362f (top of tire = 0.724f)

        // 1. Sculpted LMP prototype body loft: raised muscular fender crowns cleanly clear both axles
        //    even after CarLoftSupport.subdivideClosedRing smooths the shoulder/hood corners (~0.768f front, ~0.782f rear).
        val raw = listOf(
            BodyStation(2.26f, 0.16f, 0.62f, 0.25f, 0.72f, 0.35f, 0.75f, 0.48f, 0.71f, 0.45f, 0.50f, 0.42f),
            BodyStation(2.00f, 0.15f, 0.80f, 0.27f, 0.91f, 0.44f, 0.95f, 0.61f, 0.90f, 0.53f, 0.68f, 0.48f),
            BodyStation(1.68f, 0.14f, 0.86f, 0.31f, 0.97f, 0.55f, 1.03f, 0.76f, 0.99f, 0.63f, 0.74f, 0.55f),
            BodyStation(zFront, 0.14f, 0.82f, 0.36f, 0.96f, 0.62f, 1.06f, 0.84f, 1.03f, 0.70f, 0.78f, 0.60f),
            BodyStation(1.02f, 0.14f, 0.88f, 0.30f, 0.96f, 0.54f, 1.01f, 0.78f, 0.97f, 0.68f, 0.74f, 0.64f),
            BodyStation(0.66f, 0.14f, 0.88f, 0.28f, 0.94f, 0.49f, 0.94f, 0.73f, 0.89f, 0.69f, 0.66f, 0.68f),
            BodyStation(0.14f, 0.14f, 0.86f, 0.28f, 0.90f, 0.49f, 0.89f, 0.72f, 0.84f, 0.69f, 0.64f, 0.68f),
            BodyStation(-0.44f, 0.14f, 0.88f, 0.29f, 0.94f, 0.52f, 0.94f, 0.75f, 0.88f, 0.71f, 0.66f, 0.70f),
            BodyStation(-0.96f, 0.14f, 0.92f, 0.32f, 1.01f, 0.58f, 1.04f, 0.82f, 0.99f, 0.73f, 0.72f, 0.71f),
            BodyStation(zRear, 0.15f, 0.90f, 0.36f, 1.00f, 0.62f, 1.06f, 0.85f, 1.03f, 0.74f, 0.76f, 0.70f),
            BodyStation(-1.84f, 0.18f, 0.88f, 0.34f, 0.97f, 0.54f, 0.98f, 0.78f, 0.94f, 0.71f, 0.68f, 0.69f),
            BodyStation(-2.28f, 0.24f, 0.78f, 0.38f, 0.86f, 0.52f, 0.88f, 0.70f, 0.82f, 0.67f, 0.58f, 0.66f)
        )
        val smoothed = CarLoftSupport.smoothStations(raw, 8)
        CarLoftSupport.emitBodyLoft(
            mb,
            smoothed,
            paint,
            paintMat,
            darkTrim,
            carbon,
            VertexMaterial.CARBON_FIBER,
            centerCrownBoost = 0.012f
        )

        // 2. Tapered Wrap-Around Front Carbon Splitter (matches nose contour, zero protruding plank!)
        mb.addChamferedPrism(Vec3(0f, 0.136f, 2.04f), 0.80f, 0.018f, 0.18f, 0.008f, carbon, VertexMaterial.CARBON_FIBER)
        mb.addChamferedPrism(Vec3(0f, 0.138f, 2.21f), 0.67f, 0.016f, 0.095f, 0.006f, carbon, VertexMaterial.CARBON_FIBER)
        mb.addChamferedPrism(Vec3(0f, 0.140f, 2.295f), 0.48f, 0.014f, 0.045f, 0.006f, carbon, VertexMaterial.CARBON_FIBER)
        // Subtle leading-edge accent lip
        mb.addChamferedPrism(Vec3(0f, 0.150f, 2.332f), 0.42f, 0.007f, 0.018f, 0.002f, accent.brighten(1.25f), paintMat)

        // Sculpted center radiator mouth with clean carbon frame & horizontal aero strakes
        mb.addChamferedPrism(Vec3(0f, 0.258f, 2.255f), 0.34f, 0.088f, 0.032f, 0.010f, Color4.fromHex(0x05070A), VertexMaterial.MATTE_RUBBER)
        mb.addChamferedPrism(Vec3(0f, 0.344f, 2.275f), 0.36f, 0.012f, 0.022f, 0.004f, carbon, VertexMaterial.CARBON_FIBER)
        mb.addChamferedPrism(Vec3(0f, 0.260f, 2.282f), 0.33f, 0.010f, 0.018f, 0.004f, carbon, VertexMaterial.CARBON_FIBER)
        mb.addChamferedPrism(Vec3(0f, 0.194f, 2.278f), 0.32f, 0.009f, 0.018f, 0.004f, carbon, VertexMaterial.CARBON_FIBER)

        // Twin flanking brake-duct intakes, corner canards, and flush multi-element LED headlights
        for (sign in listOf(-1f, 1f)) {
            // Side front intake cavity recessed into bumper corners
            mb.addChamferedPrism(
                Vec3(sign * 0.54f, 0.264f, 2.20f),
                0.17f, 0.092f, 0.044f, 0.009f,
                Color4.fromHex(0x05070A), VertexMaterial.MATTE_RUBBER,
                rotY = sign * -0.22f
            )
            mb.addChamferedPrism(
                Vec3(sign * 0.54f, 0.264f, 2.238f),
                0.178f, 0.011f, 0.018f, 0.004f,
                carbon, VertexMaterial.CARBON_FIBER,
                rotY = sign * -0.22f
            )
            // Vertical intake guide vane
            mb.addChamferedPrism(
                Vec3(sign * 0.49f, 0.264f, 2.234f),
                0.011f, 0.092f, 0.026f, 0.004f,
                carbon, VertexMaterial.CARBON_FIBER,
                rotY = sign * -0.22f
            )
            // Sleek lower corner dive-plane canards hugging the curved nose flank
            mb.addChamferedPrism(
                Vec3(sign * 0.85f, 0.23f, 2.02f),
                0.056f, 0.008f, 0.10f, 0.003f,
                carbon, VertexMaterial.CARBON_FIBER,
                rotZ = sign * 0.12f, rotY = sign * -0.22f, rotX = -0.08f
            )
            mb.addChamferedPrism(
                Vec3(sign * 0.90f, 0.33f, 1.94f),
                0.050f, 0.008f, 0.085f, 0.003f,
                carbon, VertexMaterial.CARBON_FIBER,
                rotZ = sign * 0.14f, rotY = sign * -0.20f, rotX = -0.10f
            )

            // Flush multi-projector teardrop LED headlights seated cleanly ON the sloped front fenders!
            CarDetailAssembly.buildSculptedHeadlight(
                mb = mb,
                sideSign = sign,
                center = Vec3(sign * 0.65f, 0.568f, 1.93f),
                halfW = 0.128f,
                halfH = 0.022f,
                halfD = 0.088f,
                rotX = 0.36f,
                rotY = sign * -0.18f,
                projectorCount = 3,
                drlStyle = CarDetailAssembly.HeadlightDrlStyle.STACKED_BLADE,
                amberAccent = true
            )
        }

        // Korsen Shield Crest Emblem badge seated cleanly on the center nose slope
        val badgePos = Vec3(0f, 0.448f, 2.185f)
        mb.addChamferedPrism(badgePos, 0.052f, 0.062f, 0.014f, 0.008f, Color4.fromHex(0xE8EEF4), VertexMaterial.CHROME, rotX = 0.32f)
        mb.addChamferedPrism(badgePos + Vec3(0f, 0f, 0.008f), 0.038f, 0.048f, 0.010f, 0.005f, Color4.fromHex(0xD9262A), VertexMaterial.PAINT_TOOL, rotX = 0.32f)
        mb.addChamferedPrism(badgePos + Vec3(0f, 0.004f, 0.014f), 0.028f, 0.009f, 0.006f, 0.003f, Color4.fromHex(0xF6C445), VertexMaterial.CHROME, rotX = 0.32f)

        // Sleek flush hood cooling extractor vent aligned precisely to the center hood slope (z=1.36 y=0.61 -> z=1.68 y=0.56)
        val ventZ = 1.56f
        val ventY = 0.578f
        val ventSlope = 0.18f
        mb.addChamferedPrism(Vec3(0f, ventY, ventZ), 0.23f, 0.012f, 0.18f, 0.006f, carbon, VertexMaterial.CARBON_FIBER, rotX = ventSlope)
        mb.addChamferedPrism(Vec3(0f, ventY - 0.002f, ventZ), 0.195f, 0.014f, 0.155f, 0.006f, Color4.fromHex(0x05070A), VertexMaterial.MATTE_RUBBER, rotX = ventSlope)
        for (l in -1..1) {
            val dz = l * 0.058f
            val dy = -dz * 0.18f + 0.008f
            mb.addChamferedPrism(
                Vec3(0f, ventY + dy, ventZ + dz),
                0.19f, 0.006f, 0.015f, 0.002f,
                carbon, VertexMaterial.CARBON_FIBER,
                rotX = ventSlope + 0.06f
            )
        }

        // 3. Recessed wheel wells + flush wheel-arch lips tucked cleanly INSIDE the sculpted fenders
        mb.recessWheelWells(zFront, zRear, rWheel, trackX - 0.145f)
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(
                sign * 0.962f, rWheel, zFront,
                rWheel + 0.012f, rWheel + 0.032f, 0.088f, 36,
                paint.brighten(1.03f), paintMat, maxTopY = 0.722f
            )
            mb.addWheelArchFlare(
                sign * 0.972f, rWheel, zRear,
                rWheel + 0.012f, rWheel + 0.034f, 0.094f, 36,
                paint.brighten(1.03f), paintMat, maxTopY = 0.742f
            )
            // Side intake blade recessed smoothly ahead of rear haunch
            mb.addChamferedPrism(Vec3(sign * 0.86f, 0.45f, -0.58f), 0.042f, 0.15f, 0.11f, 0.010f, Color4.fromHex(0x06080B), VertexMaterial.MATTE_RUBBER)
            mb.addChamferedPrism(Vec3(sign * 0.90f, 0.45f, -0.56f), 0.016f, 0.16f, 0.085f, 0.005f, carbon, VertexMaterial.CARBON_FIBER)
            // Sleek wing mirrors on swept stalks
            mb.addStrut(Vec3(sign * 0.72f, 0.71f, 0.48f), Vec3(sign * 0.91f, 0.79f, 0.40f), 0.010f, 5, carbon, VertexMaterial.CARBON_FIBER)
            mb.addChamferedPrism(Vec3(sign * 0.92f, 0.80f, 0.39f), 0.068f, 0.028f, 0.045f, 0.010f, carbon, VertexMaterial.CARBON_FIBER, rotY = sign * 0.18f)
        }

        // 4. Sculpted LMP hypercar cockpit: balanced canopy rake + solid painted roof, A/C-pillars & louvered V10 cover
        val canopyStations = listOf(
            Triple(0.90f, 0.68f, 0.62f),
            Triple(0.58f, 0.90f, 0.57f),
            Triple(0.28f, 1.08f, 0.52f),
            Triple(-0.34f, 1.115f, 0.49f),
            Triple(-0.88f, 0.94f, 0.44f),
            Triple(-1.46f, 0.74f, 0.36f)
        )
        CarDetailAssembly.buildSculptedGreenhouse(
            mb = mb,
            canopyStations = canopyStations,
            glassCol = glassCol,
            glassMat = glassMat,
            beltFloorY = 0.68f,
            sideOutPad = 0.16f,
            endPad = 0.05f,
            dividerCol = carbon,
            dividerMat = VertexMaterial.CARBON_FIBER,
            bPillarFraction = 0.48f
        )

        // Solid sculpted LMP painted roof panel strictly over cabin roof (leaves crisp front windshield open!)
        CarDetailAssembly.buildSolidRoofCap(
            mb = mb,
            stations = CarDetailAssembly.roofSpanWithHeader(canopyStations, 2, 4, frontLeadTowardPrev = 0.22f, widthScale = 0.98f),
            paint = paint,
            paintMat = paintMat,
            railColor = carbon,
            railMat = VertexMaterial.CARBON_FIBER,
            thickness = 0.038f,
            addAntennaFin = false
        )

        // Continuous flush painted A-pillars -> roof rail -> sculpted C-pillar buttresses
        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildFlushPillar(
                mb = mb,
                sideSign = sign,
                spinePoints = listOf(
                    Vec3(sign * 0.66f, 0.69f, 0.88f),
                    Vec3(sign * 0.57f, 0.88f, 0.58f),
                    Vec3(sign * 0.515f, 1.06f, 0.28f),
                    Vec3(sign * 0.49f, 1.09f, -0.34f),
                    Vec3(sign * 0.46f, 0.92f, -0.88f),
                    Vec3(sign * 0.42f, 0.73f, -1.44f)
                ),
                widths = listOf(0.058f, 0.048f, 0.044f, 0.054f, 0.068f, 0.062f),
                thicknesses = listOf(0.036f, 0.032f, 0.030f, 0.034f, 0.040f, 0.038f),
                color = paint,
                material = paintMat
            )
            // Flowing swept rear flying-buttress fairing (smooth ramp behind cockpit, zero boxy vertical step!)
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    0.72f to -0.42f,
                    0.94f to -0.78f,
                    0.88f to -1.24f,
                    0.74f to -1.90f,
                    0.68f to -1.90f,
                    0.69f to -0.42f
                ),
                x0 = sign * 0.42f, x1 = sign * 0.62f,
                color = paint, material = paintMat, bevelScale = 0.80f
            )
        }

        // Solid dark carbon rear engine deck cover with twin heat-extractor louver banks flanking dorsal fin
        mb.addChamferedPrism(Vec3(0f, 0.82f, -1.32f), 0.44f, 0.024f, 0.56f, 0.012f, darkTrim, VertexMaterial.DARK_PLASTIC, rotX = -0.22f)
        for (i in 0..4) {
            val z = -0.82f - i * 0.21f
            val y = 0.97f - i * 0.044f
            for (sign in listOf(-1f, 1f)) {
                mb.addChamferedPrism(
                    Vec3(sign * 0.21f, y, z),
                    0.16f, 0.012f, 0.040f, 0.004f,
                    carbon, VertexMaterial.CARBON_FIBER, rotX = -0.22f
                )
            }
        }

        // Roof air intake snorkel seated solidly on the painted roof panel
        mb.addChamferedPrism(Vec3(0f, 1.135f, -0.16f), 0.105f, 0.058f, 0.28f, 0.020f, carbon, VertexMaterial.CARBON_FIBER)
        mb.addChamferedPrism(Vec3(0f, 1.135f, 0.13f), 0.078f, 0.036f, 0.020f, 0.006f, Color4.fromHex(0x040608), VertexMaterial.MATTE_RUBBER)
        // LMP Dorsal Shark Fin running smoothly down the rear engine spine
        mb.addExtrudedYZ(
            polygonYZ = listOf(1.13f to -0.32f, 1.11f to -1.10f, 0.96f to -1.96f, 0.72f to -1.96f, 0.74f to -0.32f),
            x0 = -0.016f, x1 = 0.016f,
            color = carbon, material = VertexMaterial.CARBON_FIBER
        )

        // 5. Rear Fascia: dramatic full-width LED blade, multi-fin diffuser & twin center-high hollow titanium exhausts
        mb.addChamferedPrism(Vec3(0f, 0.56f, -2.285f), 0.78f, 0.068f, 0.028f, 0.012f, Color4.fromHex(0x06080B), VertexMaterial.MATTE_RUBBER)
        mb.addChamferedPrism(Vec3(0f, 0.565f, -2.306f), 0.74f, 0.016f, 0.014f, 0.006f, tailRed, VertexMaterial.EMISSIVE_STRONG)
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 0.58f, 0.59f, -2.308f), 0.14f, 0.018f, 0.014f, 0.006f, tailRed, VertexMaterial.EMISSIVE_STRONG, rotZ = sign * 0.16f)
        }
        // Diffuser + 5 sharp vertical strakes
        mb.addChamferedPrism(Vec3(0f, 0.23f, -2.27f), 0.72f, 0.08f, 0.08f, 0.012f, carbon, VertexMaterial.CARBON_FIBER)
        for (s in -2..2) {
            mb.addChamferedPrism(Vec3(s * 0.22f, 0.21f, -2.31f), 0.012f, 0.075f, 0.095f, 0.004f, carbon, VertexMaterial.CARBON_FIBER)
        }
        // Twin center-high hollow titanium exhausts protruding cleanly past rear deck
        for (sign in listOf(-1f, 1f)) {
            mb.addPipeZ(Vec3(sign * 0.12f, 0.44f, -2.26f), 0.042f, 0.056f, 0.28f, 14, titanium, darkTrim, VertexMaterial.CHROME)
        }
        // Subtle door panel lines & fender gills flush with sculpted flank
        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.62f,
            doorRearZ = -0.32f,
            sillY = 0.28f,
            midY = 0.46f,
            beltY = 0.68f,
            doorHalfW = 0.89f,
            hoodTipZ = 2.02f,
            hoodBaseZ = 0.90f,
            hoodTipY = 0.48f,
            hoodBaseY = 0.65f,
            hoodHalfW = 0.48f,
            fenderGillZ = 0.86f,
            fenderGillY = 0.54f,
            fenderGillHalfW = 0.95f,
            fuelCapZ = -0.96f,
            fuelCapY = 0.72f,
            fuelCapHalfW = 0.95f,
            addSideGills = true,
            addSideIntakeSlash = false
        )
    }
}
