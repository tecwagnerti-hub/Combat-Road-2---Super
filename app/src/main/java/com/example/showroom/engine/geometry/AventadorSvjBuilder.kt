package com.example.showroom.engine.geometry

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.SpoilerStyle

/**
 * Bespoke procedural Lamborghini Aventador SVJ low-poly model faithfully sculpted from photo 2:
 *  - Razor-sharp stealth-fighter angular wedge fuselage with massively flared rear haunches
 *  - Dark opaque glossy wedge canopy (ZERO interior clutter!)
 *  - Black-and-red angled rear-quarter / C-pillar intake cowls & flush side air intakes
 *  - Signature black louvered V12 engine deck cover with tiered slats & spine ribs
 *  - High-mounted twin round titanium exhausts inside hexagonal rear honeycomb grille
 *  - Triple-chevron horizontal Y-arrow LED taillights & tall 6-fin sculpted rear diffuser
 *  - Iconic ALA 2.0 triple-pylon rear wing with sharp carbon airfoil & angled endplates
 */
object AventadorSvjBuilder {

    private data class Station(
        val z: Float,
        val bottomY: Float,
        val hwBottom: Float,
        val sillY: Float,
        val hwSill: Float,
        val midY: Float,
        val hwMid: Float,
        val shoulderY: Float,
        val hwShoulder: Float,
        val hoodEdgeY: Float,
        val hwHood: Float,
        val centerY: Float
    )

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
        val titanium = Color4.fromHex(0x4E5766)
        val chrome = Color4.fromHex(0xC6D0DB)
        val glassCol = Color4.fromHex(0x0A0E14, 1.0f)
        val glassMat = VertexMaterial(metallic = 0.50f, roughness = 0.05f, emissive = 0f, clearCoat = 1.0f)
        val ledWhite = Color4.fromHex(0xF6FBFF)
        val tailRed = Color4.fromHex(0xFF1A2A)

        val zFront = car.wheelBase * 0.5f // 1.35
        val zRear = -car.wheelBase * 0.5f // -1.35
        val rWheel = car.wheelRadius      // 0.368
        val trackX = car.trackHalfWidth   // 1.01

        // 1. Sculpted 15-station angular wedge silhouette with raised smooth front fender crown (matches real Aventador photo!)
        val rawStations = listOf(
            Station(2.40f, 0.14f, 0.56f, 0.21f, 0.72f, 0.28f, 0.80f, 0.355f, 0.79f, 0.38f, 0.60f, 0.36f),
            Station(2.22f, 0.14f, 0.78f, 0.24f, 0.90f, 0.33f, 0.96f, 0.460f, 0.94f, 0.47f, 0.70f, 0.44f),
            Station(1.92f, 0.14f, 0.88f, 0.30f, 0.98f, 0.44f, 1.02f, 0.585f, 1.00f, 0.58f, 0.72f, 0.56f),
            Station(1.62f, 0.15f, 0.86f, 0.38f, 0.98f, 0.54f, 1.05f, 0.695f, 1.04f, 0.66f, 0.73f, 0.64f),
            Station(zFront, 0.15f, 0.78f, 0.45f, 0.94f, 0.61f, 1.07f, 0.768f, 1.05f, 0.71f, 0.74f, 0.68f),
            Station(0.98f, 0.14f, 0.88f, 0.32f, 0.96f, 0.49f, 1.03f, 0.735f, 1.01f, 0.73f, 0.73f, 0.72f),
            Station(0.56f, 0.13f, 0.91f, 0.26f, 0.96f, 0.42f, 0.95f, 0.715f, 0.93f, 0.75f, 0.73f, 0.75f),
            Station(0.06f, 0.13f, 0.92f, 0.25f, 0.95f, 0.41f, 0.93f, 0.72f, 0.92f, 0.78f, 0.74f, 0.78f),
            Station(-0.46f, 0.13f, 0.94f, 0.28f, 1.00f, 0.46f, 1.04f, 0.77f, 1.03f, 0.82f, 0.77f, 0.82f),
            Station(-0.96f, 0.14f, 0.96f, 0.35f, 1.04f, 0.53f, 1.10f, 0.835f, 1.08f, 0.86f, 0.78f, 0.85f),
            Station(zRear, 0.15f, 0.82f, 0.47f, 0.96f, 0.63f, 1.11f, 0.865f, 1.09f, 0.87f, 0.77f, 0.86f),
            Station(-1.72f, 0.18f, 0.90f, 0.37f, 1.00f, 0.54f, 1.07f, 0.84f, 1.05f, 0.85f, 0.75f, 0.83f),
            Station(-2.04f, 0.22f, 0.86f, 0.34f, 0.96f, 0.49f, 1.01f, 0.79f, 0.99f, 0.81f, 0.70f, 0.79f),
            Station(-2.24f, 0.26f, 0.80f, 0.37f, 0.89f, 0.50f, 0.94f, 0.74f, 0.92f, 0.76f, 0.65f, 0.75f),
            Station(-2.36f, 0.31f, 0.72f, 0.40f, 0.80f, 0.51f, 0.84f, 0.70f, 0.83f, 0.72f, 0.60f, 0.71f)
        )

        val subDivs = 10
        val smoothedStations = ArrayList<Station>()
        for (i in 0 until rawStations.size - 1) {
            val s0 = rawStations[(i - 1).coerceAtLeast(0)]
            val s1 = rawStations[i]
            val s2 = rawStations[i + 1]
            val s3 = rawStations[(i + 2).coerceAtMost(rawStations.lastIndex)]
            for (k in 0 until subDivs) {
                smoothedStations.add(interpStation(s0, s1, s2, s3, k.toFloat() / subDivs))
            }
        }
        smoothedStations.add(rawStations.last())

        val rings = smoothedStations.map { st ->
            listOf(
                Vec3(0f, st.bottomY, st.z),
                Vec3(st.hwBottom, st.bottomY, st.z),
                Vec3(st.halfWSillSafe, st.sillY, st.z),
                Vec3(st.hwMid, st.midY, st.z),
                Vec3(st.hwShoulder, st.shoulderY, st.z),
                Vec3(st.hwHood, st.hoodEdgeY, st.z),
                Vec3(st.hwHood * 0.44f, st.centerY + 0.012f, st.z),
                Vec3(0f, st.centerY, st.z),
                Vec3(-st.hwHood * 0.44f, st.centerY + 0.012f, st.z),
                Vec3(-st.hwHood, st.hoodEdgeY, st.z),
                Vec3(-st.hwShoulder, st.shoulderY, st.z),
                Vec3(-st.hwMid, st.midY, st.z),
                Vec3(-st.halfWSillSafe, st.sillY, st.z),
                Vec3(-st.hwBottom, st.bottomY, st.z)
            )
        }

        mb.addLoft(
            rings = rings,
            color = paint,
            material = paintMat,
            closedRing = true,
            capStart = true,
            capEnd = true,
            ringColorFn = { rIdx, segIdx ->
                val origSpan = rIdx / subDivs
                when {
                    segIdx == 0 || segIdx == 13 -> darkTrim
                    segIdx == 1 || segIdx == 12 -> matteBlack
                    // Recessed dark V12 engine deck trough
                    origSpan in 8..12 && segIdx in 6..7 -> matteBlack
                    else -> paint
                }
            },
            ringMaterialFn = { rIdx, segIdx ->
                val origSpan = rIdx / subDivs
                when {
                    segIdx == 0 || segIdx == 13 || segIdx == 1 || segIdx == 12 -> VertexMaterial.DARK_PLASTIC
                    origSpan in 8..12 && segIdx in 6..7 -> VertexMaterial.DARK_PLASTIC
                    else -> paintMat
                }
            }
        )

        // 2. Ultra-smooth 40-segment flush OEM stamped fender lips (just like the real Aventador photo!)
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * (trackX + 0.02f), rWheel, zFront, rWheel + 0.016f, rWheel + 0.040f, 0.068f, 64, paint.brighten(1.03f), paintMat, maxTopY = 0.768f)
            mb.addWheelArchFlare(sign * (trackX + 0.03f), rWheel, zRear, rWheel + 0.016f, rWheel + 0.044f, 0.076f, 64, paint.brighten(1.03f), paintMat, maxTopY = 0.85f)
        }

        // Exterior panel shut-lines, flush door handles, hood seams, side gills & fuel cap
        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.68f,
            doorRearZ = -0.38f,
            sillY = 0.27f,
            midY = 0.44f,
            beltY = 0.71f,
            doorHalfW = 0.94f,
            hoodTipZ = 2.08f,
            hoodBaseZ = 0.98f,
            hoodTipY = 0.47f,
            hoodBaseY = 0.72f,
            hoodHalfW = 0.62f,
            fenderGillZ = 0.94f,
            fenderGillY = 0.54f,
            fenderGillHalfW = 0.99f,
            fuelCapZ = -0.96f,
            fuelCapY = 0.74f,
            fuelCapHalfW = 1.07f,
            addSideGills = true,
            addSideIntakeSlash = true
        )

        // 3. Finished Angular Aventador SVJ Front Fascia (splitter, endplates, framed radiator grille, side intakes & canards!)
        CarDetailAssembly.buildFrontFascia(
            mb = mb,
            noseZ = 2.38f,
            splitterY = 0.14f,
            intakeCenterY = 0.245f,
            intakeHalfW = 0.68f,
            intakeHalfH = 0.09f,
            splitterHalfW = 0.85f,
            paint = paint,
            paintMat = paintMat,
            badgeColor = Color4.fromHex(0xE6C229),
            addCanards = true,
            addSplitterRods = true,
            addTowHook = false
        )

        // 4. Dark Opaque Angular Stealth Wedge Canopy (ZERO interior geometry!)
        val canopyStations = listOf(
            Triple(1.02f, 0.68f, 0.70f),
            Triple(0.68f, 0.89f, 0.64f),
            Triple(0.32f, 1.07f, 0.58f),
            Triple(-0.08f, 1.125f, 0.55f),
            Triple(-0.48f, 1.10f, 0.56f),
            Triple(-0.92f, 0.99f, 0.60f),
            Triple(-1.42f, 0.87f, 0.58f)
        )
        val cRings = canopyStations.mapIndexed { idx, (z, yTop, hw) ->
            val yBase = when (idx) {
                0 -> yTop - 0.02f
                canopyStations.lastIndex -> yTop - 0.02f
                else -> (yTop - 0.34f).coerceAtLeast(0.72f)
            }
            val bw = hw + if (idx in 1..5) 0.16f else 0.08f
            listOf(
                Vec3(bw, yBase, z),
                Vec3(hw * 0.94f, yTop - 0.05f, z),
                Vec3(hw * 0.48f, yTop + 0.01f, z),
                Vec3(0f, yTop + 0.02f, z),
                Vec3(-hw * 0.48f, yTop + 0.01f, z),
                Vec3(-hw * 0.94f, yTop - 0.05f, z),
                Vec3(-bw, yBase, z)
            )
        }
        mb.addLoft(
            rings = cRings,
            color = glassCol,
            material = glassMat,
            closedRing = false,
            capStart = true,
            capEnd = true
        )
        // Real, thick, sculpted, watertight painted SVJ roof panel!
        CarDetailAssembly.buildSolidRoofCap(
            mb = mb,
            stations = canopyStations.subList(2, 6).map { (z, yTop, hw) -> Triple(z, yTop, hw * 0.96f) },
            paint = paint,
            paintMat = paintMat,
            railColor = carbon,
            railMat = VertexMaterial.CARBON_FIBER,
            thickness = 0.058f,
            addAntennaFin = false
        )

        // Flush lofted continuous A-pillar -> roof rail & signature BLACK angular C-pillar intake cowls!
        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildFlushPillar(
                mb = mb,
                sideSign = sign,
                spinePoints = listOf(
                    Vec3(sign * 0.72f, 0.68f, 1.01f),
                    Vec3(sign * 0.625f, 0.865f, 0.68f),
                    Vec3(sign * 0.54f, 1.045f, 0.32f),
                    Vec3(sign * 0.515f, 1.09f, -0.08f),
                    Vec3(sign * 0.525f, 1.065f, -0.48f)
                ),
                widths = listOf(0.060f, 0.048f, 0.044f, 0.042f, 0.052f),
                thicknesses = listOf(0.038f, 0.034f, 0.032f, 0.030f, 0.034f),
                color = paint,
                material = paintMat
            )
            // Iconic SVJ matte-black angular shoulder cowl bridging C-pillar to rear haunch (seen clearly in photo 2!)
            mb.addExtrudedYZ(
                polygonYZ = listOf(1.06f to -0.50f, 0.99f to -0.94f, 0.84f to -1.16f, 0.80f to -0.56f),
                x0 = sign * 0.58f, x1 = sign * 0.76f,
                color = carbon, material = VertexMaterial.CARBON_FIBER, bevelScale = 0.82f
            )
            // Signature flush angled BLACK side air intake surround tucked smoothly behind door!
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.24f to -0.44f, 0.68f to -0.62f, 0.56f to -0.90f, 0.22f to -0.82f),
                x0 = sign * 0.90f, x1 = sign * 1.08f,
                color = matteBlack, material = VertexMaterial.DARK_PLASTIC, bevelScale = 0.88f
            )
            // Subtle Italian tricolor stripe accent (green/white/red) inside SVJ side intake triangle from photo 2!
            mb.addChamferedPrism(Vec3(sign * 1.082f, 0.52f, -0.61f), 0.012f, 0.014f, 0.018f, 0.003f, Color4.fromHex(0x009246), VertexMaterial.PAINT_TOOL)
            mb.addChamferedPrism(Vec3(sign * 1.082f, 0.52f, -0.648f), 0.012f, 0.014f, 0.018f, 0.003f, Color4.fromHex(0xF1F2F1), VertexMaterial.PAINT_TOOL)
            mb.addChamferedPrism(Vec3(sign * 1.082f, 0.52f, -0.686f), 0.012f, 0.014f, 0.018f, 0.003f, Color4.fromHex(0xCE2B37), VertexMaterial.PAINT_TOOL)

            // Clean sleek black-capped stalked mirrors at base of A-pillar
            mb.addStrut(
                Vec3(sign * 0.88f, 0.72f, 0.62f),
                Vec3(sign * 1.05f, 0.84f, 0.54f),
                radius = 0.015f, sides = 5, color = matteBlack, material = VertexMaterial.DARK_PLASTIC
            )
            mb.addChamferedPrism(
                Vec3(sign * 1.09f, 0.855f, 0.52f),
                0.088f, 0.036f, 0.056f, 0.016f,
                carbon, VertexMaterial.CARBON_FIBER, taperTopX = 0.84f, taperTopZ = 0.76f
            )
            mb.addChamferedPrism(
                Vec3(sign * 1.09f, 0.855f, 0.468f),
                0.068f, 0.025f, 0.008f, 0.003f,
                chrome, VertexMaterial.CHROME
            )
        }
        // Single sleek windshield wiper blade
        mb.addStrut(Vec3(0.06f, 0.70f, 0.99f), Vec3(-0.20f, 0.86f, 0.76f), 0.010f, 4, darkTrim, VertexMaterial.DARK_PLASTIC)

        // 5. Signature Black Louvered V12 Engine Deck Cover (iconic detail from photo 2!)
        mb.addChamferedPrism(Vec3(0f, 0.865f, -1.24f), 0.56f, 0.016f, 0.58f, 0.010f, darkTrim, VertexMaterial.DARK_PLASTIC)
        for (i in 0..4) {
            val z = -0.78f - i * 0.22f
            val y = 0.950f - i * 0.022f
            val hw = 0.52f - i * 0.018f
            for (sign in listOf(-1f, 1f)) {
                mb.addChamferedPrism(
                    Vec3(sign * (hw * 0.54f), y, z),
                    hw * 0.42f, 0.018f, 0.052f, 0.006f,
                    carbon, VertexMaterial.CARBON_FIBER, rotX = -0.18f, rotZ = sign * -0.06f
                )
            }
            // Sculpted red center spine slat bridging engine cover
            mb.addChamferedPrism(
                Vec3(0f, y + 0.010f, z - 0.04f),
                0.10f, 0.014f, 0.055f, 0.005f,
                paint, paintMat, rotX = -0.16f
            )
        }

        // 6. Ultra-flush recessed stealth angular headlights seated cleanly ON the SVJ nose slope
        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildSculptedHeadlight(
                mb = mb,
                sideSign = sign,
                center = Vec3(sign * 0.68f, 0.562f, 2.02f),
                halfW = 0.165f,
                halfH = 0.024f,
                halfD = 0.088f,
                rotX = 0.28f,
                rotY = sign * -0.24f,
                projectorCount = 2,
                drlStyle = CarDetailAssembly.HeadlightDrlStyle.SVJ_Y,
                amberAccent = false
            )
        }

        // 7. Signature Aventador SVJ Rear (photo 2): Triple-Chevron Y Taillights, High Twin Exhausts & 6-Fin Diffuser!
        // Recessed dark taillight band framing the horizontal Y-arrow LEDs (cleanly past -2.36 bumper cap!)
        mb.addChamferedPrism(Vec3(0f, 0.65f, -2.368f), 0.78f, 0.058f, 0.026f, 0.010f, darkTrim, VertexMaterial.DARK_PLASTIC)
        for (sign in listOf(-1f, 1f)) {
            // 3 sharp horizontal crimson chevron blades per side (exact Aventador SVJ signature!)
            for (c in 0..2) {
                val cx = sign * (0.36f + c * 0.135f)
                mb.addChamferedPrism(
                    Vec3(cx, 0.662f, -2.388f + c * 0.008f),
                    0.048f, 0.012f, 0.018f, 0.004f,
                    tailRed, VertexMaterial.EMISSIVE_STRONG, rotZ = sign * -0.36f
                )
                mb.addChamferedPrism(
                    Vec3(cx, 0.634f, -2.388f + c * 0.008f),
                    0.048f, 0.012f, 0.018f, 0.004f,
                    tailRed, VertexMaterial.EMISSIVE_STRONG, rotZ = sign * 0.36f
                )
            }
        }
        // High-mounted twin round titanium exhaust cannons inside the wide hexagonal honeycomb grille!
        mb.addPipeZ(Vec3(-0.24f, 0.54f, -2.30f), 0.062f, 0.082f, 0.24f, 16, titanium, darkTrim, VertexMaterial.CHROME, -0.015f)
        mb.addPipeZ(Vec3(0.24f, 0.54f, -2.30f), 0.062f, 0.082f, 0.24f, 16, titanium, darkTrim, VertexMaterial.CHROME, -0.015f)

        // Sculpted red lower bumper framing line surrounding rear grille (distinctive SVJ shape!)
        mb.addChamferedPrism(Vec3(0f, 0.42f, -2.370f), 0.64f, 0.024f, 0.036f, 0.010f, paint, paintMat)
        for (sign in listOf(-1f, 1f)) {
            mb.addStrut(Vec3(sign * 0.58f, 0.42f, -2.36f), Vec3(sign * 0.78f, 0.56f, -2.30f), 0.024f, 5, paint, paintMat)
        }

        // Tall sculpted 6-fin vertical black rear diffuser + finished rear fascia & louvers!
        mb.addChamferedPrism(Vec3(0f, 0.27f, -2.28f), 0.74f, 0.07f, 0.14f, 0.018f, matteBlack, VertexMaterial.CARBON_FIBER, rotX = 0.18f)
        for (fx in listOf(-0.62f, -0.38f, -0.14f, 0.14f, 0.38f, 0.62f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.14f to -2.40f, 0.36f to -2.35f, 0.36f to -2.14f, 0.14f to -2.14f),
                x0 = fx - 0.014f, x1 = fx + 0.014f,
                color = carbon, material = VertexMaterial.CARBON_FIBER
            )
        }
        CarDetailAssembly.buildRearFascia(
            mb = mb,
            tailZ = -2.36f,
            diffuserTopY = 0.36f,
            diffuserBotY = 0.16f,
            ventCenterY = 0.59f,
            halfW = 0.80f,
            paint = paint,
            paintMat = paintMat,
            badgeColor = Color4.fromHex(0xE6C229)
        )

        // 8. Iconic ALA 2.0 Triple-Pylon Rear Wing (photo 2!)
        when (config.spoilerStyle) {
            SpoilerStyle.GT_WING -> {
                val wy = 0.99f
                val wz = -2.18f
                // Razor-sharp wide carbon airfoil blade
                mb.addChamferedPrism(
                    Vec3(0f, wy, wz), 0.96f, 0.020f, 0.155f, 0.010f,
                    carbon, VertexMaterial.CARBON_FIBER, taperTopX = 0.98f, taperTopZ = 0.85f, rotX = -0.10f
                )
                // Sculpted red swept central arch pedestal (trademark SVJ ALA 2.0 wing support!)
                mb.addExtrudedYZ(
                    polygonYZ = listOf(0.70f to -1.94f, wy to -2.06f, wy to -2.22f, 0.70f to -2.14f),
                    x0 = -0.14f, x1 = -0.09f, color = paint, material = paintMat
                )
                mb.addExtrudedYZ(
                    polygonYZ = listOf(0.70f to -1.94f, wy to -2.06f, wy to -2.22f, 0.70f to -2.14f),
                    x0 = 0.09f, x1 = 0.14f, color = paint, material = paintMat
                )
                // Two slim outer carbon struts & sharp angular endplates
                for (sign in listOf(-1f, 1f)) {
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(0.74f to -2.06f, wy to -2.10f, wy to -2.24f, 0.74f to -2.20f),
                        x0 = sign * 0.56f - 0.014f, x1 = sign * 0.56f + 0.014f,
                        color = carbon, material = VertexMaterial.CARBON_FIBER
                    )
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(wy - 0.08f to -2.02f, wy + 0.09f to -2.04f, wy + 0.08f to -2.35f, wy - 0.07f to -2.32f),
                        x0 = sign * 0.96f - 0.012f, x1 = sign * 0.96f + 0.012f,
                        color = carbon, material = VertexMaterial.CARBON_FIBER
                    )
                }
            }
            SpoilerStyle.DUCKTAIL -> {
                mb.addChamferedPrism(
                    Vec3(0f, 0.745f, -2.26f), 0.74f, 0.056f, 0.115f, 0.018f,
                    paint, paintMat, taperTopX = 0.90f, taperTopZ = 0.70f, rotX = -0.34f
                )
            }
            SpoilerStyle.CLEAN_LIP -> {
                mb.addChamferedPrism(
                    Vec3(0f, 0.728f, -2.26f), 0.72f, 0.024f, 0.060f, 0.008f,
                    carbon, VertexMaterial.CARBON_FIBER, rotX = -0.24f
                )
            }
            else -> Unit
        }
    }

    private val Station.halfWSillSafe: Float get() = hwSill

    private fun catmull(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
        val t2 = t * t
        val t3 = t2 * t
        return 0.5f * ((2f * p1) + (-p0 + p2) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 + (-p0 + 3f * p1 - 3f * p2 + p3) * t3)
    }

    private fun interpStation(s0: Station, s1: Station, s2: Station, s3: Station, t: Float) = Station(
        z = catmull(s0.z, s1.z, s2.z, s3.z, t),
        bottomY = catmull(s0.bottomY, s1.bottomY, s2.bottomY, s3.bottomY, t),
        hwBottom = catmull(s0.hwBottom, s1.hwBottom, s2.hwBottom, s3.hwBottom, t),
        sillY = catmull(s0.sillY, s1.sillY, s2.sillY, s3.sillY, t),
        hwSill = catmull(s0.hwSill, s1.hwSill, s2.hwSill, s3.hwSill, t),
        midY = catmull(s0.midY, s1.midY, s2.midY, s3.midY, t),
        hwMid = catmull(s0.hwMid, s1.hwMid, s2.hwMid, s3.hwMid, t),
        shoulderY = catmull(s0.shoulderY, s1.shoulderY, s2.shoulderY, s3.shoulderY, t),
        hwShoulder = catmull(s0.hwShoulder, s1.hwShoulder, s2.hwShoulder, s3.hwShoulder, t),
        hoodEdgeY = catmull(s0.hoodEdgeY, s1.hoodEdgeY, s2.hoodEdgeY, s3.hoodEdgeY, t),
        hwHood = catmull(s0.hwHood, s1.hwHood, s2.hwHood, s3.hwHood, t),
        centerY = catmull(s0.centerY, s1.centerY, s2.centerY, s3.centerY, t)
    )
}
