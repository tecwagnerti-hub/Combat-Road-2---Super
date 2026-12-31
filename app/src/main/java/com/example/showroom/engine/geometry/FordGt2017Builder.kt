package com.example.showroom.engine.geometry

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
 * Bespoke procedural 2017 Ford GT low-poly model faithfully sculpted from the reference photo:
 *  - Rounded low teardrop fuselage with twin glossy black racing stripes (nose → hood → roof → wing)
 *  - Deep sculpted hood air-exit tunnels with dark honeycomb vents
 *  - Iconic HOLLOW flying buttresses bridging roof to flared rear haunches (real open air channel!)
 *  - Wide trapezoidal front intake & flush chin trim (NO protruding planks)
 *  - Teardrop stacked LED headlights, dark opaque glossy glass (NO interior), circular ring taillights
 *  - High-mounted twin center round titanium exhausts & active painted dual-pylon rear wing
 */
object FordGt2017Builder {

    private data class Station(
        val z: Float,
        val bottomY: Float,
        val hwBottom: Float,
        val sillY: Float,
        val hwSill: Float,
        val midY: Float,
        val hwMid: Float,
        val fenderY: Float,
        val hwFender: Float,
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
        val stripeCol = Color4.fromHex(0x0E1117)
        val stripeMat = VertexMaterial(metallic = 0.35f, roughness = 0.16f, emissive = 0f, clearCoat = 1.0f)
        val carbon = Color4.fromHex(0x161A21)
        val darkTrim = Color4.fromHex(0x0B0E14)
        val chrome = Color4.fromHex(0xC6D0DB)
        val titanium = Color4.fromHex(0x5B6675)
        val glassCol = Color4.fromHex(0x090D14, 1.0f)
        val glassMat = VertexMaterial(metallic = 0.52f, roughness = 0.05f, emissive = 0f, clearCoat = 1.0f)
        val ledWhite = Color4.fromHex(0xF6FBFF)
        val tailRed = Color4.fromHex(0xFF1F30)

        val zFront = car.wheelBase * 0.5f // 1.355
        val zRear = -car.wheelBase * 0.5f // -1.355
        val rWheel = car.wheelRadius      // 0.36
        val trackX = car.trackHalfWidth   // 0.98

        // 1. Sculpted 15-station teardrop fuselage with Catmull-Rom smoothing & raised front fender crown
        val stations = listOf(
            Station(2.36f, 0.15f, 0.50f, 0.21f, 0.64f, 0.27f, 0.72f, 0.345f, 0.72f, 0.38f, 0.52f, 0.38f),
            Station(2.20f, 0.14f, 0.72f, 0.23f, 0.84f, 0.32f, 0.91f, 0.455f, 0.90f, 0.46f, 0.64f, 0.43f),
            Station(1.90f, 0.14f, 0.84f, 0.29f, 0.96f, 0.43f, 1.00f, 0.605f, 0.97f, 0.56f, 0.65f, 0.52f),
            Station(1.58f, 0.15f, 0.84f, 0.38f, 0.97f, 0.54f, 1.03f, 0.715f, 1.00f, 0.64f, 0.66f, 0.59f),
            Station(zFront, 0.15f, 0.76f, 0.45f, 0.92f, 0.60f, 1.05f, 0.758f, 1.02f, 0.68f, 0.67f, 0.63f),
            Station(1.02f, 0.14f, 0.86f, 0.32f, 0.95f, 0.48f, 1.01f, 0.728f, 0.97f, 0.70f, 0.66f, 0.69f),
            Station(0.64f, 0.13f, 0.88f, 0.24f, 0.92f, 0.39f, 0.92f, 0.695f, 0.88f, 0.72f, 0.64f, 0.72f),
            Station(0.16f, 0.13f, 0.86f, 0.24f, 0.88f, 0.39f, 0.86f, 0.68f, 0.82f, 0.73f, 0.60f, 0.73f),
            // Narrow teardrop fuselage through the rear mid-engine bay (creates genuine air gap under buttresses!)
            Station(-0.34f, 0.14f, 0.74f, 0.25f, 0.75f, 0.40f, 0.72f, 0.68f, 0.68f, 0.74f, 0.52f, 0.74f),
            Station(-0.84f, 0.15f, 0.66f, 0.28f, 0.68f, 0.44f, 0.66f, 0.70f, 0.62f, 0.76f, 0.50f, 0.76f),
            Station(-1.26f, 0.16f, 0.68f, 0.33f, 0.72f, 0.48f, 0.72f, 0.72f, 0.70f, 0.75f, 0.54f, 0.75f),
            Station(-1.68f, 0.18f, 0.78f, 0.32f, 0.88f, 0.47f, 0.94f, 0.72f, 0.94f, 0.74f, 0.62f, 0.73f),
            Station(-2.00f, 0.22f, 0.76f, 0.33f, 0.88f, 0.46f, 0.93f, 0.68f, 0.91f, 0.72f, 0.60f, 0.71f),
            Station(-2.22f, 0.27f, 0.70f, 0.37f, 0.82f, 0.48f, 0.86f, 0.65f, 0.83f, 0.69f, 0.55f, 0.68f),
            Station(-2.34f, 0.32f, 0.62f, 0.40f, 0.72f, 0.49f, 0.75f, 0.62f, 0.73f, 0.66f, 0.49f, 0.66f)
        )

        val smoothedStations = ArrayList<Station>()
        val subDivs = 14
        for (i in 0 until stations.size - 1) {
            val s0 = stations[(i - 1).coerceAtLeast(0)]
            val s1 = stations[i]
            val s2 = stations[i + 1]
            val s3 = stations[(i + 2).coerceAtMost(stations.lastIndex)]
            for (k in 0 until subDivs) {
                smoothedStations.add(interpStation(s0, s1, s2, s3, k.toFloat() / subDivs))
            }
        }
        smoothedStations.add(stations.last())

        val rings = smoothedStations.map { st ->
            listOf(
                Vec3(0f, st.bottomY, st.z),
                Vec3(st.hwBottom, st.bottomY, st.z),
                Vec3(st.hwSill, st.sillY, st.z),
                Vec3(st.hwMid, st.midY, st.z),
                Vec3(st.hwFender, st.fenderY, st.z),
                Vec3(st.hwHood, st.hoodEdgeY, st.z),
                Vec3(st.hwHood * 0.42f, st.centerY + 0.008f, st.z),
                Vec3(0f, st.centerY, st.z),
                Vec3(-st.hwHood * 0.42f, st.centerY + 0.008f, st.z),
                Vec3(-st.hwHood, st.hoodEdgeY, st.z),
                Vec3(-st.hwFender, st.fenderY, st.z),
                Vec3(-st.hwMid, st.midY, st.z),
                Vec3(-st.hwSill, st.sillY, st.z),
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
            ringColorFn = { _, segIdx ->
                when {
                    segIdx == 0 || segIdx == 13 -> darkTrim
                    segIdx == 1 || segIdx == 12 -> darkTrim
                    else -> paint
                }
            },
            ringMaterialFn = { _, segIdx ->
                when {
                    segIdx == 0 || segIdx == 13 || segIdx == 1 || segIdx == 12 -> VertexMaterial.DARK_PLASTIC
                    else -> paintMat
                }
            }
        )

        // 2. Muscular Rear Fender Haunch Pods (separate from pinched cabin → genuine hollow air tunnels!)
        for (sign in listOf(-1f, 1f)) {
            val haunchStations = listOf(
                Triple(-0.66f, 0.80f, 0.14f), // leading aero lip behind door
                Triple(-0.98f, 0.96f, 0.19f),
                Triple(zRear, 1.01f, 0.21f),  // over rear wheel center
                Triple(-1.72f, 0.94f, 0.20f),
                Triple(-2.08f, 0.84f, 0.16f)
            )
            val hRings = haunchStations.mapIndexed { idx, (z, outerX, widthX) ->
                val inX = outerX - widthX
                val yBot = when (idx) {
                    0 -> 0.24f
                    2 -> 0.48f
                    else -> 0.22f
                }
                val yMid = when (idx) {
                    2 -> 0.68f
                    else -> 0.56f
                }
                val yTop = when (idx) {
                    0 -> 0.68f
                    1 -> 0.77f
                    2 -> 0.79f
                    3 -> 0.76f
                    else -> 0.70f
                }
                if (sign > 0f) {
                    listOf(
                        Vec3(inX, yBot, z),
                        Vec3(outerX, yBot + 0.04f, z),
                        Vec3(outerX + 0.03f, yMid, z),
                        Vec3(outerX - 0.04f, yTop, z),
                        Vec3(inX - 0.02f, yTop - 0.02f, z)
                    )
                } else {
                    listOf(
                        Vec3(-inX, yBot, z),
                        Vec3(-inX + 0.02f, yTop - 0.02f, z),
                        Vec3(-outerX + 0.04f, yTop, z),
                        Vec3(-outerX - 0.03f, yMid, z),
                        Vec3(-outerX, yBot + 0.04f, z)
                    )
                }
            }
            mb.addLoft(hRings, paint, paintMat, closedRing = true, capStart = true, capEnd = true)

            // Sleek organic sculpted teardrop side radiator duct (integrated flush into rear haunch curvature)
            // Built exclusively with smooth lofts — ZERO boxy slabs!
            val outerShellRings = listOf(
                // (z, inX, outX, yBot, yTop) flowing seamlessly from door shoulder into haunch pod
                floatArrayOf(-0.28f, 0.725f, 0.795f, 0.30f, 0.655f),
                floatArrayOf(-0.42f, 0.695f, 0.875f, 0.275f, 0.675f),
                floatArrayOf(-0.62f, 0.675f, 0.925f, 0.265f, 0.700f),
                floatArrayOf(-0.84f, 0.690f, 0.960f, 0.265f, 0.725f),
                floatArrayOf(-1.02f, 0.760f, 0.980f, 0.275f, 0.745f)
            ).map { (z, inX, outX, yBot, yTop) ->
                val yMid = (yBot + yTop) * 0.5f
                val lipX = outX + 0.018f
                val pts = listOf(
                    Vec3(sign * inX, yBot + 0.015f, z),
                    Vec3(sign * (outX - 0.03f), yBot, z),
                    Vec3(sign * lipX, yBot + 0.06f, z),
                    Vec3(sign * (lipX + 0.014f), yMid, z),
                    Vec3(sign * lipX, yTop - 0.05f, z),
                    Vec3(sign * (outX - 0.03f), yTop, z),
                    Vec3(sign * inX, yTop - 0.015f, z),
                    Vec3(sign * (inX + 0.018f), yMid, z)
                )
                if (sign > 0f) pts else pts.reversed()
            }
            // Dark recessed interior duct cavity wall tucked just inside the sculpted outer haunch lip
            val cavityRings = listOf(
                floatArrayOf(-0.34f, 0.705f, 0.842f, 0.31f, 0.635f),
                floatArrayOf(-0.56f, 0.680f, 0.892f, 0.29f, 0.660f),
                floatArrayOf(-0.82f, 0.690f, 0.915f, 0.295f, 0.680f)
            ).map { (z, inX, outX, yBot, yTop) ->
                val yMid = (yBot + yTop) * 0.5f
                val pts = listOf(
                    Vec3(sign * inX, yBot, z),
                    Vec3(sign * outX, yBot + 0.025f, z),
                    Vec3(sign * (outX + 0.008f), yMid, z),
                    Vec3(sign * outX, yTop - 0.025f, z),
                    Vec3(sign * inX, yTop, z)
                )
                if (sign > 0f) pts else pts.reversed()
            }
            mb.addLoft(
                rings = outerShellRings,
                color = paint.brighten(1.02f),
                material = paintMat,
                closedRing = true,
                capStart = false,
                capEnd = true,
                ringColorFn = { _, segIdx ->
                    if (segIdx == 6 || segIdx == 7 || segIdx == 0) Color4.fromHex(0x090C12) else paint.brighten(1.02f)
                },
                ringMaterialFn = { _, segIdx ->
                    if (segIdx == 6 || segIdx == 7 || segIdx == 0) VertexMaterial.MATTE_RUBBER else paintMat
                }
            )
            mb.addLoft(
                rings = cavityRings,
                color = Color4.fromHex(0x06080C),
                material = VertexMaterial.MATTE_RUBBER,
                closedRing = false,
                capStart = false,
                capEnd = true
            )
            // Single razor-thin curved carbon aero splitter vane inside the teardrop scoop mouth
            val vaneRings = listOf(
                Triple(-0.34f, 0.720f, 0.858f),
                Triple(-0.52f, 0.695f, 0.908f),
                Triple(-0.74f, 0.700f, 0.930f)
            ).map { (z, xIn, xOut) ->
                val y = 0.475f - (z + 0.34f) * 0.04f
                val pts = listOf(
                    Vec3(sign * xIn, y - 0.007f, z),
                    Vec3(sign * xOut, y - 0.005f, z),
                    Vec3(sign * xOut, y + 0.005f, z),
                    Vec3(sign * xIn, y + 0.007f, z)
                )
                if (sign > 0f) pts else pts.reversed()
            }
            mb.addLoft(vaneRings, carbon, VertexMaterial.CARBON_FIBER, closedRing = true, capStart = true, capEnd = true)
        }

        // 3. Ultra-smooth 40-segment flush OEM stamped wheel lips
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * (trackX + 0.02f), rWheel, zFront, rWheel + 0.016f, rWheel + 0.040f, 0.068f, 64, paint.brighten(1.03f), paintMat, maxTopY = 0.758f)
            mb.addWheelArchFlare(sign * (trackX + 0.03f), rWheel, zRear, rWheel + 0.016f, rWheel + 0.042f, 0.074f, 64, paint.brighten(1.03f), paintMat, maxTopY = 0.79f)
        }

        // Exterior panel shut-lines hugged tightly to the Forte GT-R's pinched waist (zero floating "macarrão" seams!)
        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.66f,
            doorRearZ = -0.30f,
            sillY = 0.26f,
            midY = 0.42f,
            beltY = 0.67f,
            doorHalfW = 0.755f,
            hoodTipZ = 2.04f,
            hoodBaseZ = 0.96f,
            hoodTipY = 0.46f,
            hoodBaseY = 0.69f,
            hoodHalfW = 0.54f,
            fenderGillZ = 0.92f,
            fenderGillY = 0.54f,
            fenderGillHalfW = 0.90f,
            fuelCapZ = -0.96f,
            fuelCapY = 0.68f,
            fuelCapHalfW = 0.91f,
            addSideGills = true,
            addSideIntakeSlash = false
        )

        // 4. Twin Glossy Black Racing Stripes (continuous nose → hood → roof → rear deck!)
        val stripeOffsetInner = 0.032f
        val stripeOffsetOuter = 0.155f
        for (sign in listOf(-1f, 1f)) {
            val lo = minOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
            val hi = maxOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
            // Nose bumper & hood between deep cooling tunnels
            for (i in 0..4) {
                val a = stations[i]
                val b = stations[i + 1]
                mb.addQuad(
                    Vec3(lo, a.centerY + 0.014f, a.z),
                    Vec3(hi, a.centerY + 0.014f, a.z),
                    Vec3(hi, b.centerY + 0.014f, b.z),
                    Vec3(lo, b.centerY + 0.014f, b.z),
                    stripeCol, stripeMat
                )
            }
            // Rear deck center spine
            for (i in 8..13) {
                val a = stations[i]
                val b = stations[i + 1]
                mb.addQuad(
                    Vec3(lo, a.centerY + 0.012f, a.z),
                    Vec3(hi, a.centerY + 0.012f, a.z),
                    Vec3(hi, b.centerY + 0.012f, b.z),
                    Vec3(lo, b.centerY + 0.012f, b.z),
                    stripeCol, stripeMat
                )
            }
        }
        // Iconic blue oval nose badge tucked between twin stripes at tip of nose
        mb.addChamferedPrism(Vec3(0f, 0.415f, 2.31f), 0.048f, 0.010f, 0.022f, 0.004f, Color4.fromHex(0x0B3C7A), VertexMaterial.CHROME, rotX = 0.25f)

        // 5. Twin Deep Sculpted Hood Air-Exit Tunnels (trademark of 2017 Ford GT!)
        for (sign in listOf(-1f, 1f)) {
            // Recessed dark honeycomb duct exit opening flanking twin black stripes
            mb.addQuad(
                Vec3(sign * 0.19f, 0.582f, 1.72f),
                Vec3(sign * 0.45f, 0.602f, 1.74f),
                Vec3(sign * 0.47f, 0.654f, 1.44f),
                Vec3(sign * 0.20f, 0.642f, 1.42f),
                darkTrim, VertexMaterial.DARK_PLASTIC
            )
            // Raised sculpted hood duct inner fairing lip
            mb.addChamferedPrism(
                Vec3(sign * 0.33f, 0.658f, 1.38f),
                0.145f, 0.018f, 0.10f, 0.009f,
                paint.brighten(1.03f), paintMat, taperTopX = 0.85f, rotX = 0.18f
            )
            // Inner duct louver divider
            mb.addChamferedPrism(
                Vec3(sign * 0.32f, 0.625f, 1.58f),
                0.115f, 0.008f, 0.024f, 0.003f,
                carbon, VertexMaterial.CARBON_FIBER, rotX = 0.22f
            )
        }

        // 6. Finished Front Fascia: carbon splitter, tie-rods, framed grille, side ducts & canards
        CarDetailAssembly.buildFrontFascia(
            mb = mb,
            noseZ = 2.34f,
            splitterY = 0.135f,
            intakeCenterY = 0.24f,
            intakeHalfW = 0.62f,
            intakeHalfH = 0.088f,
            splitterHalfW = 0.80f,
            paint = paint,
            paintMat = paintMat,
            badgeColor = Color4.fromHex(0x0B3C7A),
            addCanards = false,
            addSplitterRods = true,
            addTowHook = false
        )

        // 7. Dark Opaque Teardrop Greenhouse Canopy (ZERO interior geometry!) + Painted Roof + Stripes
        val canopyStations = listOf(
            Triple(0.98f, 0.68f, 0.63f),
            Triple(0.68f, 0.89f, 0.57f),
            Triple(0.36f, 1.055f, 0.52f),
            Triple(0.08f, 1.105f, 0.49f),
            Triple(-0.28f, 1.10f, 0.48f),
            Triple(-0.66f, 1.01f, 0.46f),
            Triple(-1.12f, 0.88f, 0.43f),
            Triple(-1.58f, 0.76f, 0.38f)
        )
        val cRings = canopyStations.mapIndexed { idx, (z, yTop, hw) ->
            val yBase = when (idx) {
                0 -> yTop - 0.02f
                canopyStations.lastIndex -> yTop - 0.02f
                else -> (yTop - 0.35f).coerceAtLeast(0.70f)
            }
            val bw = hw + if (idx in 1..5) 0.14f else 0.08f
            listOf(
                Vec3(bw, yBase, z),
                Vec3(hw * 0.96f, yTop - 0.05f, z),
                Vec3(hw * 0.50f, yTop + 0.01f, z),
                Vec3(0f, yTop + 0.025f, z),
                Vec3(-hw * 0.50f, yTop + 0.01f, z),
                Vec3(-hw * 0.96f, yTop - 0.05f, z),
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
        // Real, thick, sculpted, watertight painted roof panel!
        CarDetailAssembly.buildSolidRoofCap(
            mb = mb,
            stations = canopyStations.subList(2, 6).map { (z, yTop, hw) -> Triple(z, yTop, hw * 0.96f) },
            paint = paint,
            paintMat = paintMat,
            railColor = paint.brighten(0.95f),
            railMat = paintMat,
            thickness = 0.058f,
            addAntennaFin = false
        )
        // Twin black racing stripes seamlessly continuing across the solid roof panel!
        for (sign in listOf(-1f, 1f)) {
            val lo = minOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
            val hi = maxOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
            for (rIdx in 2..4) {
                val (z0, y0, _) = canopyStations[rIdx]
                val (z1, y1, _) = canopyStations[rIdx + 1]
                mb.addQuad(
                    Vec3(lo, y0 + 0.048f, z0),
                    Vec3(hi, y0 + 0.048f, z0),
                    Vec3(hi, y1 + 0.048f, z1),
                    Vec3(lo, y1 + 0.048f, z1),
                    stripeCol, stripeMat
                )
            }
        }
        // Smooth flush-lofted continuous A-pillar -> roof arch & single clean windshield wiper
        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildFlushPillar(
                mb = mb,
                sideSign = sign,
                spinePoints = listOf(
                    Vec3(sign * 0.65f, 0.67f, 0.97f),
                    Vec3(sign * 0.555f, 0.865f, 0.68f),
                    Vec3(sign * 0.485f, 1.025f, 0.36f),
                    Vec3(sign * 0.455f, 1.075f, 0.08f),
                    Vec3(sign * 0.445f, 1.068f, -0.28f)
                ),
                widths = listOf(0.056f, 0.048f, 0.044f, 0.042f, 0.048f),
                thicknesses = listOf(0.036f, 0.032f, 0.030f, 0.029f, 0.032f),
                color = paint,
                material = paintMat
            )
        }
        mb.addStrut(Vec3(0.08f, 0.71f, 0.95f), Vec3(-0.18f, 0.86f, 0.72f), 0.008f, 4, darkTrim, VertexMaterial.DARK_PLASTIC)

        // 8. ICONIC HOLLOW FLYING BUTTRESSES (real air tunnel bridging roof to rear fenders!)
        for (sign in listOf(-1f, 1f)) {
            val buttressStations = listOf(
                Pair(Vec3(sign * 0.46f, 1.07f, -0.26f), Vec3(sign * 0.57f, 1.01f, -0.26f)),
                Pair(Vec3(sign * 0.58f, 0.99f, -0.58f), Vec3(sign * 0.74f, 0.91f, -0.58f)),
                Pair(Vec3(sign * 0.70f, 0.88f, -0.94f), Vec3(sign * 0.89f, 0.80f, -0.94f)),
                Pair(Vec3(sign * 0.74f, 0.78f, -1.28f), Vec3(sign * 0.95f, 0.72f, -1.28f))
            )
            val bRings = buttressStations.map { (inP, outP) ->
                val thick = 0.055f
                if (sign > 0f) {
                    listOf(
                        inP - Vec3(0f, thick, 0f),
                        outP - Vec3(0f, thick, 0f),
                        outP + Vec3(0f, thick * 0.55f, 0f),
                        inP + Vec3(0f, thick * 0.65f, 0f)
                    )
                } else {
                    listOf(
                        inP - Vec3(0f, thick, 0f),
                        inP + Vec3(0f, thick * 0.65f, 0f),
                        outP + Vec3(0f, thick * 0.55f, 0f),
                        outP - Vec3(0f, thick, 0f)
                    )
                }
            }
            mb.addLoft(bRings, paint, paintMat, closedRing = true, capStart = true, capEnd = true)

            // Clean sculpted Ford GT body-colored wing mirrors on slim stalks (matching photo!)
            mb.addStrut(
                Vec3(sign * 0.82f, 0.70f, 0.56f),
                Vec3(sign * 1.02f, 0.83f, 0.48f),
                radius = 0.015f, sides = 5, color = darkTrim, material = VertexMaterial.DARK_PLASTIC
            )
            mb.addChamferedPrism(
                Vec3(sign * 1.06f, 0.84f, 0.47f),
                0.088f, 0.036f, 0.055f, 0.018f,
                paint, paintMat, taperTopX = 0.82f, taperTopZ = 0.76f
            )
            mb.addChamferedPrism(
                Vec3(sign * 1.06f, 0.84f, 0.42f),
                0.068f, 0.025f, 0.008f, 0.003f,
                chrome, VertexMaterial.CHROME
            )
        }

        // 9. Ultra-flush recessed multi-projector teardrop headlights seated cleanly ON the Ford GT nose slope
        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildSculptedHeadlight(
                mb = mb,
                sideSign = sign,
                center = Vec3(sign * 0.68f, 0.588f, 1.92f),
                halfW = 0.135f,
                halfH = 0.024f,
                halfD = 0.092f,
                rotX = 0.34f,
                rotY = sign * -0.18f,
                projectorCount = 3,
                drlStyle = CarDetailAssembly.HeadlightDrlStyle.STACKED_BLADE,
                amberAccent = true
            )
        }

        // 10. Signature Ford GT Rear: Circular Ring LED Taillights & High Twin Center Exhausts
        for (sign in listOf(-1f, 1f)) {
            // Circular glowing LED ring taillight housing (16-segment hollow ring placed cleanly outside -2.34 bumper!)
            val centerTL = Vec3(sign * 0.54f, 0.60f, -2.356f)
            val segs = 16
            val rIn = 0.062f
            val rOut = 0.094f
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
                val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
                mb.addQuad(
                    centerTL + Vec3(cos(a0) * rIn, sin(a0) * rIn, 0f),
                    centerTL + Vec3(cos(a1) * rIn, sin(a1) * rIn, 0f),
                    centerTL + Vec3(cos(a1) * rOut, sin(a1) * rOut, 0f),
                    centerTL + Vec3(cos(a0) * rOut, sin(a0) * rOut, 0f),
                    tailRed, VertexMaterial.EMISSIVE_STRONG
                )
                // Vertical dark center disc facing -Z
                mb.addTri(
                    centerTL + Vec3(0f, 0f, 0.004f),
                    centerTL + Vec3(cos(a1) * rIn, sin(a1) * rIn, 0.004f),
                    centerTL + Vec3(cos(a0) * rIn, sin(a0) * rIn, 0.004f),
                    darkTrim, VertexMaterial.DARK_PLASTIC
                )
            }
        }
        // High-mounted twin round titanium center exhaust cannons
        mb.addPipeZ(Vec3(-0.11f, 0.56f, -2.28f), 0.052f, 0.070f, 0.24f, 16, titanium, darkTrim, VertexMaterial.CHROME, -0.01f)
        mb.addPipeZ(Vec3(0.11f, 0.56f, -2.28f), 0.052f, 0.070f, 0.24f, 16, titanium, darkTrim, VertexMaterial.CHROME, -0.01f)

        // Clean tucked rear diffuser with 4 crisp vertical fins + detailed finished rear fascia!
        mb.addChamferedPrism(Vec3(0f, 0.27f, -2.26f), 0.62f, 0.06f, 0.14f, 0.018f, carbon, VertexMaterial.CARBON_FIBER, rotX = 0.18f)
        for (fx in listOf(-0.46f, -0.18f, 0.18f, 0.46f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.18f to -2.38f, 0.34f to -2.34f, 0.34f to -2.14f, 0.18f to -2.14f),
                x0 = fx - 0.012f, x1 = fx + 0.012f,
                color = darkTrim, material = VertexMaterial.CARBON_FIBER
            )
        }
        CarDetailAssembly.buildRearFascia(
            mb = mb,
            tailZ = -2.34f,
            diffuserTopY = 0.35f,
            diffuserBotY = 0.18f,
            ventCenterY = 0.58f,
            halfW = 0.72f,
            paint = paint,
            paintMat = paintMat,
            badgeColor = Color4.fromHex(0x0B3C7A)
        )

        // 11. Active Painted Dual-Pylon Rear Wing matching the twin black racing stripes!
        when (config.spoilerStyle) {
            SpoilerStyle.GT_WING -> {
                val wy = 0.99f
                val wz = -2.14f
                // Painted sleek airfoil blade
                mb.addChamferedPrism(
                    Vec3(0f, wy, wz), 0.78f, 0.020f, 0.145f, 0.010f,
                    paint, paintMat, taperTopX = 0.97f, taperTopZ = 0.85f, rotX = -0.10f
                )
                // Twin black racing stripes seamlessly continuing across the active wing!
                for (sign in listOf(-1f, 1f)) {
                    val lo = minOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
                    val hi = maxOf(sign * stripeOffsetInner, sign * stripeOffsetOuter)
                    mb.addQuad(
                        Vec3(lo, wy + 0.023f, wz + 0.13f),
                        Vec3(hi, wy + 0.023f, wz + 0.13f),
                        Vec3(hi, wy - 0.005f, wz - 0.13f),
                        Vec3(lo, wy - 0.005f, wz - 0.13f),
                        stripeCol, stripeMat
                    )
                    // Deeply seated hydraulic twin wing pylons + subtle aero endplates
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(0.63f to -2.02f, (wy + 0.008f) to -2.08f, (wy + 0.008f) to -2.20f, 0.63f to -2.14f),
                        x0 = sign * 0.24f - 0.017f, x1 = sign * 0.24f + 0.017f,
                        color = darkTrim, material = VertexMaterial.DARK_PLASTIC
                    )
                    mb.addExtrudedYZ(
                        polygonYZ = listOf((wy - 0.048f) to -2.01f, (wy + 0.055f) to -2.03f, (wy + 0.048f) to -2.27f, (wy - 0.042f) to -2.24f),
                        x0 = sign * 0.78f - 0.010f, x1 = sign * 0.78f + 0.010f,
                        color = carbon, material = VertexMaterial.CARBON_FIBER
                    )
                }
            }
            SpoilerStyle.DUCKTAIL -> {
                mb.addChamferedPrism(
                    Vec3(0f, 0.71f, -2.22f), 0.66f, 0.052f, 0.11f, 0.016f,
                    paint, paintMat, taperTopX = 0.90f, taperTopZ = 0.70f, rotX = -0.34f
                )
            }
            SpoilerStyle.CLEAN_LIP -> {
                mb.addChamferedPrism(
                    Vec3(0f, 0.692f, -2.24f), 0.64f, 0.022f, 0.054f, 0.007f,
                    carbon, VertexMaterial.CARBON_FIBER, rotX = -0.24f
                )
            }
            else -> Unit
        }
    }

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
        fenderY = catmull(s0.fenderY, s1.fenderY, s2.fenderY, s3.fenderY, t),
        hwFender = catmull(s0.hwFender, s1.hwFender, s2.hwFender, s3.hwFender, t),
        hoodEdgeY = catmull(s0.hoodEdgeY, s1.hoodEdgeY, s2.hoodEdgeY, s3.hoodEdgeY, t),
        hwHood = catmull(s0.hwHood, s1.hwHood, s2.hwHood, s3.hwHood, t),
        centerY = catmull(s0.centerY, s1.centerY, s2.centerY, s3.centerY, t)
    )
}
