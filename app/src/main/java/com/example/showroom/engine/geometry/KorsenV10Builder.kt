package com.example.showroom.engine.geometry

import com.example.showroom.engine.geometry.CarLoftSupport.BodyStation
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig

/**
 * Bespoke Le Mans hypercar V10 prototype builder for [com.example.showroom.engine.model.ShowroomCarId.KORSEN_V10_LM].
 * Replaces the generic fallback box with a sharp aero front fascia: twin razor LED DRL headlights,
 * deep carbon brake ducts, extended front splitter with dive-plane canards, Korsen shield crest badge,
 * sculpted hood extractor vent, roof snorkel + LMP dorsal shark fin, side radiator pods,
 * full-width LED rear blade, multi-fin diffuser, and twin center-high hollow titanium exhaust tips.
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
        val ledWhite = Color4.fromHex(0xE8F6FF)
        val ledAmber = Color4.fromHex(0xFF9E1B)
        val tailRed = Color4.fromHex(0xFF1F2B)

        val zFront = car.wheelBase * 0.5f
        val zRear = -car.wheelBase * 0.5f
        val trackX = car.trackHalfWidth
        val rWheel = car.wheelRadius

        // 1. Wide low-slung V10 LM prototype body lofted smoothly front-to-rear
        val raw = listOf(
            BodyStation(2.28f, 0.16f, 0.62f, 0.25f, 0.72f, 0.34f, 0.74f, 0.42f, 0.68f, 0.41f, 0.46f, 0.39f),
            BodyStation(2.02f, 0.15f, 0.80f, 0.27f, 0.90f, 0.42f, 0.92f, 0.54f, 0.84f, 0.50f, 0.54f, 0.47f),
            BodyStation(1.66f, 0.14f, 0.90f, 0.29f, 0.99f, 0.49f, 1.01f, 0.66f, 0.92f, 0.57f, 0.58f, 0.54f),
            BodyStation(1.24f, 0.14f, 0.92f, 0.30f, 1.01f, 0.53f, 1.02f, 0.73f, 0.93f, 0.63f, 0.58f, 0.60f),
            BodyStation(0.76f, 0.14f, 0.88f, 0.29f, 0.95f, 0.51f, 0.95f, 0.71f, 0.86f, 0.68f, 0.58f, 0.68f),
            BodyStation(0.18f, 0.14f, 0.85f, 0.28f, 0.89f, 0.49f, 0.88f, 0.69f, 0.82f, 0.68f, 0.58f, 0.68f),
            BodyStation(-0.42f, 0.14f, 0.88f, 0.29f, 0.93f, 0.51f, 0.92f, 0.72f, 0.86f, 0.70f, 0.58f, 0.70f),
            BodyStation(-0.96f, 0.14f, 0.94f, 0.31f, 1.02f, 0.54f, 1.03f, 0.77f, 0.94f, 0.72f, 0.62f, 0.71f),
            BodyStation(-1.46f, 0.15f, 0.94f, 0.32f, 1.03f, 0.54f, 1.04f, 0.78f, 0.94f, 0.72f, 0.62f, 0.70f),
            BodyStation(-1.92f, 0.18f, 0.88f, 0.34f, 0.96f, 0.52f, 0.96f, 0.74f, 0.88f, 0.70f, 0.60f, 0.68f),
            BodyStation(-2.28f, 0.24f, 0.78f, 0.38f, 0.86f, 0.52f, 0.88f, 0.68f, 0.80f, 0.67f, 0.56f, 0.66f)
        )
        val smoothed = CarLoftSupport.smoothStations(raw, 8)
        CarLoftSupport.emitBodyLoft(mb, smoothed, paint, paintMat, darkTrim, carbon, VertexMaterial.CARBON_FIBER, centerCrownBoost = 0.012f)

        // 2. Sculpted Front Fascia: extended carbon splitter, dive-plane canards, deep intakes & Korsen emblem!
        // Aggressive wrap-around carbon front splitter
        mb.addChamferedPrism(Vec3(0f, 0.138f, 2.18f), 0.94f, 0.020f, 0.26f, 0.008f, carbon, VertexMaterial.CARBON_FIBER)
        mb.addChamferedPrism(Vec3(0f, 0.140f, 2.34f), 0.76f, 0.016f, 0.12f, 0.006f, carbon, VertexMaterial.CARBON_FIBER)
        // Central splitter accent lip & front bumper lower bar
        mb.addChamferedPrism(Vec3(0f, 0.156f, 2.40f), 0.52f, 0.009f, 0.028f, 0.003f, accent.brighten(1.2f), paintMat)

        // Wide center hexagonal radiator grille opening with carbon frame & horizontal aero strakes
        mb.addChamferedPrism(Vec3(0f, 0.265f, 2.27f), 0.36f, 0.095f, 0.036f, 0.012f, Color4.fromHex(0x05070A), VertexMaterial.MATTE_RUBBER)
        mb.addChamferedPrism(Vec3(0f, 0.356f, 2.295f), 0.38f, 0.014f, 0.026f, 0.005f, carbon, VertexMaterial.CARBON_FIBER)
        mb.addChamferedPrism(Vec3(0f, 0.265f, 2.302f), 0.35f, 0.011f, 0.020f, 0.004f, carbon, VertexMaterial.CARBON_FIBER)
        mb.addChamferedPrism(Vec3(0f, 0.195f, 2.298f), 0.34f, 0.010f, 0.020f, 0.004f, carbon, VertexMaterial.CARBON_FIBER)

        // Twin massive side brake cooling ducts, vertical aero blades, splitter winglets & razor LED headlights!
        for (sign in listOf(-1f, 1f)) {
            // Side front intake cavity (dark recessed inside + crisp carbon outer lip)
            mb.addChamferedPrism(Vec3(sign * 0.62f, 0.275f, 2.22f), 0.20f, 0.105f, 0.055f, 0.010f, Color4.fromHex(0x05070A), VertexMaterial.MATTE_RUBBER, rotY = sign * 0.16f)
            mb.addChamferedPrism(Vec3(sign * 0.62f, 0.275f, 2.265f), 0.21f, 0.012f, 0.022f, 0.004f, carbon, VertexMaterial.CARBON_FIBER, rotY = sign * 0.16f)
            // Vertical intake guide vane
            mb.addChamferedPrism(Vec3(sign * 0.56f, 0.275f, 2.26f), 0.012f, 0.105f, 0.032f, 0.004f, carbon, VertexMaterial.CARBON_FIBER, rotY = sign * 0.16f)
            // Twin corner dive-plane canards on front bumper
            mb.addChamferedPrism(Vec3(sign * 0.94f, 0.24f, 2.04f), 0.075f, 0.009f, 0.12f, 0.003f, carbon, VertexMaterial.CARBON_FIBER, rotZ = sign * 0.12f, rotX = -0.10f)
            mb.addChamferedPrism(Vec3(sign * 0.95f, 0.34f, 1.98f), 0.068f, 0.009f, 0.10f, 0.003f, carbon, VertexMaterial.CARBON_FIBER, rotZ = sign * 0.14f, rotX = -0.12f)

            // Razor-thin hexagonal LED DRL headlights proudly seated into front fender slopes
            val hlCenter = Vec3(sign * 0.63f, 0.455f, 2.04f)
            mb.addChamferedPrism(hlCenter, 0.205f, 0.044f, 0.11f, 0.010f, Color4.fromHex(0x0B0F16), VertexMaterial.DARK_PLASTIC, rotX = 0.22f, rotY = sign * 0.24f, rotZ = -sign * 0.14f)
            // Glowing twin laser projector pods
            mb.addStrut(
                hlCenter + Vec3(-sign * 0.04f, 0.008f, 0.065f),
                hlCenter + Vec3(-sign * 0.04f, 0.008f, 0.105f),
                0.022f, 8, ledWhite, VertexMaterial.EMISSIVE_STRONG
            )
            mb.addStrut(
                hlCenter + Vec3(sign * 0.06f, 0.004f, 0.045f),
                hlCenter + Vec3(sign * 0.06f, 0.004f, 0.088f),
                0.018f, 8, ledWhite, VertexMaterial.EMISSIVE_STRONG
            )
            // Boomerang LED DRL signature strip
            mb.addStrut(
                hlCenter + Vec3(-sign * 0.16f, -0.022f, 0.095f),
                hlCenter + Vec3(sign * 0.15f, 0.002f, 0.072f),
                0.0085f, 4, ledWhite, VertexMaterial.EMISSIVE_STRONG
            )
            // Amber outer corner marker accent
            mb.addStrut(
                hlCenter + Vec3(sign * 0.15f, 0.005f, 0.068f),
                hlCenter + Vec3(sign * 0.18f, 0.025f, 0.032f),
                0.007f, 4, ledAmber, VertexMaterial.EMISSIVE_STRONG
            )
        }

        // Korsen Shield Crest Emblem badge mounted prominently on front nose cone!
        val badgePos = Vec3(0f, 0.435f, 2.21f)
        mb.addChamferedPrism(badgePos, 0.056f, 0.068f, 0.018f, 0.010f, Color4.fromHex(0xE8EEF4), VertexMaterial.CHROME, rotX = 0.24f)
        mb.addChamferedPrism(badgePos + Vec3(0f, 0f, 0.010f), 0.042f, 0.052f, 0.012f, 0.006f, Color4.fromHex(0xD9262A), VertexMaterial.PAINT_TOOL, rotX = 0.24f)
        mb.addChamferedPrism(badgePos + Vec3(0f, 0.005f, 0.016f), 0.032f, 0.010f, 0.008f, 0.003f, Color4.fromHex(0xF6C445), VertexMaterial.CHROME, rotX = 0.24f)

        // Deep hood aerodynamic cooling extractor vent
        mb.addChamferedPrism(Vec3(0f, 0.56f, 1.56f), 0.28f, 0.018f, 0.24f, 0.008f, Color4.fromHex(0x06080B), VertexMaterial.MATTE_RUBBER, rotX = 0.14f)
        for (l in -1..1) {
            mb.addChamferedPrism(Vec3(0f, 0.578f + l * 0.012f, 1.56f + l * 0.075f), 0.26f, 0.007f, 0.018f, 0.003f, carbon, VertexMaterial.CARBON_FIBER, rotX = 0.14f)
        }

        // 3. Flush wheel arches + sculpted side pods & carbon aero skirts
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * (trackX + 0.02f), rWheel, zFront, rWheel + 0.016f, rWheel + 0.040f, 0.068f, 64, paint.brighten(1.03f), paintMat, maxTopY = 0.72f)
            mb.addWheelArchFlare(sign * (trackX + 0.03f), rWheel, zRear, rWheel + 0.016f, rWheel + 0.042f, 0.074f, 64, paint.brighten(1.03f), paintMat, maxTopY = 0.76f)
            // Side intake blade recessed smoothly ahead of rear haunch
            mb.addChamferedPrism(Vec3(sign * 0.86f, 0.44f, -0.58f), 0.045f, 0.16f, 0.12f, 0.010f, Color4.fromHex(0x06080B), VertexMaterial.MATTE_RUBBER)
            mb.addChamferedPrism(Vec3(sign * 0.905f, 0.44f, -0.56f), 0.018f, 0.17f, 0.09f, 0.005f, carbon, VertexMaterial.CARBON_FIBER)
            // Sleek wing mirrors on swept stalks
            mb.addStrut(Vec3(sign * 0.72f, 0.71f, 0.48f), Vec3(sign * 0.91f, 0.79f, 0.40f), 0.010f, 5, carbon, VertexMaterial.CARBON_FIBER)
            mb.addChamferedPrism(Vec3(sign * 0.92f, 0.80f, 0.39f), 0.068f, 0.028f, 0.045f, 0.010f, carbon, VertexMaterial.CARBON_FIBER, rotY = sign * 0.18f)
        }

        // 4. Sculpted LMP hypercar cockpit: glass windshield & side glazing framed by SOLID painted roof, A/C-pillars, flying buttresses & louvered V10 engine cover!
        val canopyStations = listOf(
            Triple(0.86f, 0.69f, 0.62f),
            Triple(0.40f, 1.04f, 0.56f),
            Triple(-0.14f, 1.13f, 0.50f),
            Triple(-0.68f, 1.06f, 0.48f),
            Triple(-1.26f, 0.86f, 0.42f),
            Triple(-1.74f, 0.72f, 0.34f)
        )
        val cRings = canopyStations.mapIndexed { idx, (z, yTop, hw) ->
            val yBase = if (idx == 0 || idx == canopyStations.lastIndex) yTop - 0.02f else (yTop - 0.32f).coerceAtLeast(0.68f)
            val bw = hw + if (idx in 1..4) 0.16f else 0.05f
            listOf(
                Vec3(bw, yBase, z),
                Vec3(hw * 0.88f, yTop - 0.045f, z),
                Vec3(hw * 0.42f, yTop + 0.012f, z),
                Vec3(0f, yTop + 0.022f, z),
                Vec3(-hw * 0.42f, yTop + 0.012f, z),
                Vec3(-hw * 0.88f, yTop - 0.045f, z),
                Vec3(-bw, yBase, z)
            )
        }
        mb.addLoft(cRings, glassCol, glassMat, closedRing = false, capStart = true, capEnd = true)

        // Solid sculpted LMP painted roof panel + dark carbon side rails (eliminates giant glass bubble!)
        CarDetailAssembly.buildSolidRoofCap(
            mb = mb,
            stations = canopyStations.subList(1, 4).map { (z, yTop, hw) -> Triple(z, yTop, hw * 0.99f) },
            paint = paint,
            paintMat = paintMat,
            railColor = carbon,
            railMat = VertexMaterial.CARBON_FIBER,
            thickness = 0.058f,
            addAntennaFin = false
        )

        // Continuous flush painted A-pillars -> roof rail -> sculpted C-pillar buttresses
        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildFlushPillar(
                mb = mb,
                sideSign = sign,
                spinePoints = listOf(
                    Vec3(sign * 0.66f, 0.70f, 0.84f),
                    Vec3(sign * 0.56f, 1.02f, 0.40f),
                    Vec3(sign * 0.50f, 1.12f, -0.14f),
                    Vec3(sign * 0.48f, 1.05f, -0.68f),
                    Vec3(sign * 0.46f, 0.85f, -1.26f),
                    Vec3(sign * 0.42f, 0.72f, -1.72f)
                ),
                widths = listOf(0.058f, 0.048f, 0.044f, 0.054f, 0.068f, 0.062f),
                thicknesses = listOf(0.036f, 0.032f, 0.030f, 0.034f, 0.040f, 0.038f),
                color = paint,
                material = paintMat
            )
            // Solid painted engine shroud haunch fairing flanking the cockpit rear & shark fin
            mb.addExtrudedYZ(
                polygonYZ = listOf(1.04f to -0.62f, 0.92f to -1.16f, 0.76f to -1.80f, 0.68f to -1.80f, 0.69f to -0.62f),
                x0 = sign * 0.42f, x1 = sign * 0.64f,
                color = paint, material = paintMat, bevelScale = 0.84f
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
        mb.addChamferedPrism(Vec3(0f, 1.15f, -0.08f), 0.105f, 0.058f, 0.28f, 0.020f, carbon, VertexMaterial.CARBON_FIBER)
        mb.addChamferedPrism(Vec3(0f, 1.15f, 0.21f), 0.078f, 0.036f, 0.020f, 0.006f, Color4.fromHex(0x040608), VertexMaterial.MATTE_RUBBER)
        // LMP Dorsal Shark Fin running smoothly down the rear engine spine
        mb.addExtrudedYZ(
            polygonYZ = listOf(1.13f to -0.32f, 1.11f to -1.10f, 0.96f to -1.96f, 0.72f to -1.96f, 0.74f to -0.32f),
            x0 = -0.016f, x1 = 0.016f,
            color = carbon, material = VertexMaterial.CARBON_FIBER
        )

        // 5. Rear Fascia: dramatic full-width LED blade, multi-fin diffuser & twin center-high hollow titanium exhausts!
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
        // Optional subtle door handles & fender gills flush with body
        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.62f,
            doorRearZ = -0.32f,
            sillY = 0.28f,
            midY = 0.44f,
            beltY = 0.68f,
            doorHalfW = 0.86f,
            hoodTipZ = 2.08f,
            hoodBaseZ = 0.90f,
            hoodTipY = 0.46f,
            hoodBaseY = 0.65f,
            hoodHalfW = 0.50f,
            fenderGillZ = 0.86f,
            fenderGillY = 0.52f,
            fenderGillHalfW = 0.93f,
            fuelCapZ = -0.96f,
            fuelCapY = 0.70f,
            fuelCapHalfW = 0.93f,
            addSideGills = true,
            addSideIntakeSlash = false
        )
    }
}
