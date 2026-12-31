package com.example.showroom.engine.geometry

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SpoilerStyle

/**
 * Clean exterior bodywork builder for VULCAN GT3, MONZA RS, and TITAN V8.
 * Zero protruding planks underneath, zero door plaques or clutter — crisp flush automotive contours.
 */
object CarExteriorBuilder {

    private data class BodyStation(
        val z: Float,
        val bottomY: Float,
        val halfWBottom: Float,
        val sillY: Float,
        val halfWSill: Float,
        val midY: Float,
        val halfWMid: Float,
        val fenderY: Float,
        val halfWFender: Float,
        val hoodEdgeY: Float,
        val halfWHood: Float,
        val centerY: Float
    )

    fun build(mb: MeshBuilder, config: CarBuildConfig) {
        val car = config.carId
        val paintColor = config.paintColor()
        val paintMat = VertexMaterial(
            metallic = config.paint.metallic,
            roughness = config.paint.roughness,
            emissive = 0f,
            clearCoat = config.paint.clearCoat
        )
        val accentColor = config.accentColor()
        val carbon = Color4.fromHex(0x161A21)
        val darkTrim = Color4.fromHex(0x0B0E14)
        val chrome = Color4.fromHex(0xCBD4DF)
        val titaniumBlue = Color4.fromHex(0x6D9AE8)
        val headlightColor = Color4.fromHex(0xF6FBFF)
        val drlColor = Color4.fromHex(0xFF9F1C)
        val taillightColor = Color4.fromHex(0xFF1F30)

        val zFront = car.wheelBase * 0.5f
        val zRear = -car.wheelBase * 0.5f
        val rWheel = car.wheelRadius
        val trackX = car.trackHalfWidth

        val stations = when (car) {
            ShowroomCarId.VULCAN_GT3 -> listOf(
                BodyStation(2.29f, 0.14f, 0.52f, 0.20f, 0.66f, 0.26f, 0.74f, 0.365f, 0.74f, 0.41f, 0.56f, 0.41f),
                BodyStation(2.10f, 0.13f, 0.74f, 0.22f, 0.85f, 0.31f, 0.91f, 0.475f, 0.90f, 0.51f, 0.66f, 0.47f),
                BodyStation(1.82f, 0.13f, 0.84f, 0.28f, 0.96f, 0.42f, 0.99f, 0.640f, 0.97f, 0.60f, 0.68f, 0.56f),
                BodyStation(1.56f, 0.14f, 0.82f, 0.38f, 0.96f, 0.54f, 1.03f, 0.735f, 1.00f, 0.68f, 0.71f, 0.63f),
                BodyStation(zFront, 0.14f, 0.74f, 0.45f, 0.92f, 0.61f, 1.05f, 0.768f, 1.02f, 0.71f, 0.73f, 0.66f),
                BodyStation(1.06f, 0.13f, 0.86f, 0.34f, 0.95f, 0.50f, 1.01f, 0.755f, 0.99f, 0.74f, 0.74f, 0.71f),
                BodyStation(0.72f, 0.13f, 0.89f, 0.26f, 0.94f, 0.42f, 0.95f, 0.74f, 0.93f, 0.76f, 0.75f, 0.75f),
                BodyStation(0.24f, 0.13f, 0.89f, 0.25f, 0.92f, 0.41f, 0.91f, 0.74f, 0.91f, 0.78f, 0.76f, 0.77f),
                BodyStation(-0.28f, 0.13f, 0.90f, 0.26f, 0.95f, 0.42f, 0.95f, 0.76f, 0.95f, 0.81f, 0.77f, 0.79f),
                BodyStation(-0.82f, 0.13f, 0.91f, 0.30f, 0.98f, 0.48f, 1.03f, 0.82f, 1.02f, 0.84f, 0.78f, 0.82f),
                BodyStation(-1.14f, 0.14f, 0.86f, 0.40f, 0.95f, 0.58f, 1.05f, 0.85f, 1.03f, 0.85f, 0.77f, 0.82f),
                BodyStation(zRear, 0.15f, 0.76f, 0.46f, 0.92f, 0.63f, 1.06f, 0.86f, 1.02f, 0.85f, 0.76f, 0.82f),
                BodyStation(-1.66f, 0.17f, 0.86f, 0.36f, 0.96f, 0.52f, 1.02f, 0.82f, 0.98f, 0.82f, 0.73f, 0.79f),
                BodyStation(-1.96f, 0.20f, 0.84f, 0.32f, 0.92f, 0.45f, 0.96f, 0.75f, 0.92f, 0.78f, 0.68f, 0.75f),
                BodyStation(-2.14f, 0.24f, 0.78f, 0.36f, 0.85f, 0.46f, 0.88f, 0.69f, 0.85f, 0.74f, 0.62f, 0.72f),
                BodyStation(-2.25f, 0.30f, 0.68f, 0.39f, 0.74f, 0.48f, 0.77f, 0.64f, 0.75f, 0.70f, 0.55f, 0.69f)
            )
            ShowroomCarId.MONZA_RS -> listOf(
                BodyStation(2.28f, 0.14f, 0.48f, 0.19f, 0.62f, 0.24f, 0.70f, 0.345f, 0.73f, 0.39f, 0.54f, 0.40f),
                BodyStation(2.08f, 0.13f, 0.72f, 0.22f, 0.86f, 0.30f, 0.92f, 0.465f, 0.92f, 0.48f, 0.62f, 0.43f),
                BodyStation(1.80f, 0.13f, 0.85f, 0.28f, 0.97f, 0.41f, 1.02f, 0.655f, 1.00f, 0.58f, 0.65f, 0.52f),
                BodyStation(1.54f, 0.14f, 0.82f, 0.39f, 0.97f, 0.56f, 1.05f, 0.750f, 1.03f, 0.66f, 0.67f, 0.59f),
                BodyStation(zFront, 0.14f, 0.74f, 0.46f, 0.94f, 0.62f, 1.07f, 0.776f, 1.05f, 0.69f, 0.69f, 0.62f),
                BodyStation(1.02f, 0.13f, 0.86f, 0.32f, 0.95f, 0.48f, 1.02f, 0.742f, 0.99f, 0.72f, 0.71f, 0.68f),
                BodyStation(0.68f, 0.13f, 0.89f, 0.24f, 0.92f, 0.39f, 0.92f, 0.72f, 0.90f, 0.75f, 0.73f, 0.73f),
                BodyStation(0.18f, 0.13f, 0.90f, 0.24f, 0.91f, 0.38f, 0.89f, 0.73f, 0.90f, 0.78f, 0.74f, 0.75f),
                BodyStation(-0.34f, 0.13f, 0.92f, 0.28f, 0.98f, 0.44f, 1.01f, 0.79f, 1.01f, 0.82f, 0.76f, 0.77f),
                BodyStation(-0.88f, 0.13f, 0.94f, 0.34f, 1.02f, 0.52f, 1.07f, 0.84f, 1.05f, 0.84f, 0.76f, 0.78f),
                BodyStation(-1.16f, 0.14f, 0.88f, 0.43f, 0.98f, 0.60f, 1.08f, 0.86f, 1.06f, 0.85f, 0.76f, 0.78f),
                BodyStation(zRear, 0.15f, 0.78f, 0.48f, 0.94f, 0.65f, 1.08f, 0.87f, 1.05f, 0.84f, 0.75f, 0.79f),
                BodyStation(-1.68f, 0.18f, 0.88f, 0.38f, 0.98f, 0.54f, 1.04f, 0.83f, 1.00f, 0.81f, 0.72f, 0.77f),
                BodyStation(-1.98f, 0.22f, 0.83f, 0.34f, 0.93f, 0.47f, 0.97f, 0.76f, 0.92f, 0.77f, 0.67f, 0.74f),
                BodyStation(-2.15f, 0.26f, 0.76f, 0.37f, 0.85f, 0.47f, 0.88f, 0.70f, 0.85f, 0.72f, 0.61f, 0.70f),
                BodyStation(-2.26f, 0.32f, 0.66f, 0.40f, 0.74f, 0.49f, 0.76f, 0.64f, 0.75f, 0.68f, 0.55f, 0.67f)
            )
            else -> listOf(
                BodyStation(2.29f, 0.17f, 0.66f, 0.25f, 0.78f, 0.36f, 0.85f, 0.56f, 0.85f, 0.62f, 0.72f, 0.65f),
                BodyStation(2.12f, 0.15f, 0.80f, 0.28f, 0.89f, 0.41f, 0.93f, 0.65f, 0.93f, 0.71f, 0.76f, 0.74f),
                BodyStation(1.84f, 0.15f, 0.87f, 0.33f, 0.95f, 0.48f, 0.98f, 0.74f, 0.96f, 0.77f, 0.78f, 0.80f),
                BodyStation(1.58f, 0.16f, 0.83f, 0.42f, 0.95f, 0.58f, 1.02f, 0.79f, 0.99f, 0.80f, 0.79f, 0.83f),
                BodyStation(zFront, 0.16f, 0.76f, 0.47f, 0.92f, 0.63f, 1.03f, 0.81f, 1.00f, 0.81f, 0.79f, 0.84f),
                BodyStation(1.06f, 0.15f, 0.87f, 0.36f, 0.94f, 0.52f, 0.98f, 0.82f, 0.97f, 0.83f, 0.80f, 0.86f),
                BodyStation(0.70f, 0.15f, 0.89f, 0.28f, 0.94f, 0.45f, 0.95f, 0.82f, 0.94f, 0.84f, 0.79f, 0.85f),
                BodyStation(0.20f, 0.15f, 0.89f, 0.27f, 0.93f, 0.44f, 0.94f, 0.83f, 0.94f, 0.85f, 0.79f, 0.85f),
                BodyStation(-0.32f, 0.15f, 0.91f, 0.29f, 0.96f, 0.46f, 0.98f, 0.85f, 0.98f, 0.86f, 0.79f, 0.85f),
                BodyStation(-0.86f, 0.15f, 0.92f, 0.34f, 0.99f, 0.52f, 1.03f, 0.88f, 1.02f, 0.87f, 0.79f, 0.86f),
                BodyStation(-1.16f, 0.16f, 0.86f, 0.42f, 0.95f, 0.60f, 1.04f, 0.89f, 1.03f, 0.88f, 0.78f, 0.87f),
                BodyStation(zRear, 0.17f, 0.77f, 0.48f, 0.92f, 0.65f, 1.05f, 0.89f, 1.02f, 0.88f, 0.78f, 0.87f),
                BodyStation(-1.68f, 0.19f, 0.87f, 0.38f, 0.96f, 0.54f, 1.01f, 0.85f, 0.97f, 0.84f, 0.75f, 0.83f),
                BodyStation(-1.98f, 0.22f, 0.83f, 0.35f, 0.92f, 0.48f, 0.96f, 0.80f, 0.92f, 0.80f, 0.70f, 0.79f),
                BodyStation(-2.16f, 0.26f, 0.78f, 0.38f, 0.86f, 0.48f, 0.88f, 0.74f, 0.86f, 0.76f, 0.65f, 0.75f),
                BodyStation(-2.27f, 0.31f, 0.69f, 0.40f, 0.76f, 0.49f, 0.79f, 0.69f, 0.77f, 0.73f, 0.60f, 0.72f)
            )
        }

        val smoothedStations = ArrayList<BodyStation>()
        val subDivs = 4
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
            val base = listOf(
                Vec3(0f, st.bottomY, st.z),
                Vec3(st.halfWBottom, st.bottomY, st.z),
                Vec3(st.halfWSill, st.sillY, st.z),
                Vec3(st.halfWMid, st.midY, st.z),
                Vec3(st.halfWFender, st.fenderY, st.z),
                Vec3(st.halfWHood, st.hoodEdgeY, st.z),
                Vec3(st.halfWHood * 0.40f, st.centerY + 0.012f, st.z),
                Vec3(0f, st.centerY, st.z),
                Vec3(-st.halfWHood * 0.40f, st.centerY + 0.012f, st.z),
                Vec3(-st.halfWHood, st.hoodEdgeY, st.z),
                Vec3(-st.halfWFender, st.fenderY, st.z),
                Vec3(-st.halfWMid, st.midY, st.z),
                Vec3(-st.halfWSill, st.sillY, st.z),
                Vec3(-st.halfWBottom, st.bottomY, st.z)
            )
            val n = base.size
            val smoothRing = ArrayList<Vec3>(n * 2)
            for (idx in 0 until n) {
                val p0 = base[(idx - 1 + n) % n]
                val p1 = base[idx]
                val p2 = base[(idx + 1) % n]
                val p3 = base[(idx + 2) % n]
                val isSideOrTop = idx in 2..(n - 3)
                if (isSideOrTop) {
                    smoothRing.add(
                        Vec3(
                            p0.x * 0.20f + p1.x * 0.60f + p2.x * 0.20f,
                            p0.y * 0.20f + p1.y * 0.60f + p2.y * 0.20f,
                            p1.z
                        )
                    )
                    smoothRing.add(
                        Vec3(
                            p0.x * 0.05f + p1.x * 0.45f + p2.x * 0.45f + p3.x * 0.05f,
                            p0.y * 0.05f + p1.y * 0.45f + p2.y * 0.45f + p3.y * 0.05f,
                            p1.z
                        )
                    )
                } else {
                    smoothRing.add(p1)
                    smoothRing.add((p1 + p2) * 0.5f)
                }
            }
            smoothRing
        }

        mb.addLoft(
            rings = rings,
            color = paintColor,
            material = paintMat,
            closedRing = true,
            capStart = true,
            capEnd = true,
            ringColorFn = { _, segIdx ->
                val baseSeg = segIdx / 2
                when {
                    baseSeg == 0 || baseSeg == 13 || baseSeg == 1 || baseSeg == 12 -> darkTrim
                    else -> paintColor
                }
            },
            ringMaterialFn = { _, segIdx ->
                val baseSeg = segIdx / 2
                when {
                    baseSeg == 0 || baseSeg == 13 || baseSeg == 1 || baseSeg == 12 -> VertexMaterial.DARK_PLASTIC
                    else -> paintMat
                }
            }
        )

        // Subtle hood detail per car
        if (car == ShowroomCarId.VULCAN_GT3) {
            addCenterHoodStrip(mb, stations, 1..5, 0.145f, carbon, VertexMaterial.CARBON_FIBER)
        } else if (car == ShowroomCarId.TITAN_V8) {
            // Sculpted Camaro/Mustang power-dome hood cowl + twin heat extractors + racing stripes
            mb.addChamferedPrism(Vec3(0f, 0.825f, 1.38f), 0.34f, 0.044f, 0.66f, 0.026f, paintColor.brighten(1.03f), paintMat, taperTopX = 0.72f, taperTopZ = 0.86f, rotX = 0.09f)
            mb.addChamferedPrism(Vec3(0f, 0.858f, 1.44f), 0.14f, 0.016f, 0.50f, 0.008f, carbon, VertexMaterial.CARBON_FIBER, taperTopX = 0.84f, rotX = 0.10f)
            for (sign in listOf(-1f, 1f)) {
                mb.addChamferedPrism(Vec3(sign * 0.25f, 0.818f, 1.56f), 0.068f, 0.014f, 0.11f, 0.005f, darkTrim, VertexMaterial.DARK_PLASTIC, rotX = 0.14f)
                mb.addChamferedPrism(Vec3(sign * 0.25f, 0.824f, 1.56f), 0.058f, 0.006f, 0.018f, 0.002f, carbon, VertexMaterial.CARBON_FIBER, rotX = 0.14f)
            }
            addCenterHoodStrip(mb, stations, 1..4, 0.125f, carbon, VertexMaterial.CARBON_FIBER)
            // Muscle-car rocker side skirts
            for (sign in listOf(-1f, 1f)) {
                mb.addChamferedPrism(Vec3(sign * 0.94f, 0.165f, 0.0f), 0.050f, 0.022f, 0.92f, 0.008f, carbon, VertexMaterial.CARBON_FIBER)
            }
        }

        // Ultra-smooth 40-segment flush OEM stamped wheel lips seamlessly blended into body curves
        val frontMaxY = when (car) {
            ShowroomCarId.VULCAN_GT3 -> 0.768f
            ShowroomCarId.MONZA_RS -> 0.776f
            else -> 0.805f
        }
        val rearMaxY = when (car) {
            ShowroomCarId.VULCAN_GT3 -> 0.835f
            ShowroomCarId.MONZA_RS -> 0.845f
            else -> 0.86f
        }
        val frontArchX = when (car) {
            ShowroomCarId.VULCAN_GT3 -> 0.98f
            ShowroomCarId.MONZA_RS -> 1.01f
            else -> 0.97f
        }
        val rearArchX = when (car) {
            ShowroomCarId.VULCAN_GT3 -> 0.99f
            ShowroomCarId.MONZA_RS -> 1.02f
            else -> 0.98f
        }
        mb.recessWheelWells(zFront, zRear, rWheel, trackX - 0.145f)
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * frontArchX, rWheel, zFront, rWheel + 0.016f, rWheel + 0.040f, 0.068f, 36, paintColor.brighten(1.03f), paintMat, maxTopY = frontMaxY)
            mb.addWheelArchFlare(sign * rearArchX, rWheel, zRear, rWheel + 0.016f, rWheel + 0.044f, 0.076f, 36, paintColor.brighten(1.03f), paintMat, maxTopY = rearMaxY)

            mb.addStrut(Vec3(sign * 0.88f, 0.71f, 0.56f), Vec3(sign * 1.04f, 0.81f, 0.50f), 0.015f, 5, carbon, VertexMaterial.CARBON_FIBER)
            mb.addChamferedPrism(
                Vec3(sign * 1.07f, 0.82f, 0.49f), 0.086f, 0.036f, 0.054f, 0.016f,
                paintColor, paintMat, taperTopX = 0.82f, taperTopZ = 0.76f
            )
            mb.addChamferedPrism(Vec3(sign * 1.07f, 0.82f, 0.44f), 0.068f, 0.024f, 0.008f, 0.003f, chrome, VertexMaterial.CHROME)
        }

        // Fine exterior panel shut-lines, flush door handles, hood seams, side gills & fuel cap
        CarDetailAssembly.buildPanelLinesAndVents(
            mb = mb,
            doorFrontZ = 0.74f,
            doorRearZ = -0.34f,
            sillY = 0.27f,
            midY = 0.44f,
            beltY = if (car == ShowroomCarId.TITAN_V8) 0.80f else 0.72f,
            doorHalfW = if (car == ShowroomCarId.TITAN_V8) 0.98f else 0.96f,
            hoodTipZ = 2.02f,
            hoodBaseZ = 0.92f,
            hoodTipY = if (car == ShowroomCarId.TITAN_V8) 0.74f else 0.49f,
            hoodBaseY = if (car == ShowroomCarId.TITAN_V8) 0.84f else 0.72f,
            hoodHalfW = if (car == ShowroomCarId.TITAN_V8) 0.62f else 0.56f,
            fenderGillZ = 0.96f,
            fenderGillY = 0.56f,
            fenderGillHalfW = if (car == ShowroomCarId.TITAN_V8) 0.97f else 0.99f,
            fuelCapZ = -0.92f,
            fuelCapY = 0.72f,
            fuelCapHalfW = if (car == ShowroomCarId.TITAN_V8) 0.99f else 1.00f,
            addSideGills = true,
            addSideIntakeSlash = (car != ShowroomCarId.TITAN_V8)
        )

        // Finished Front Fascia: bespoke Camaro/Mustang muscle fascia for TITAN_V8, GT splitter/grille for others
        if (car == ShowroomCarId.TITAN_V8) {
            CarDetailAssembly.buildTitanMuscleFascia(
                mb = mb,
                noseZ = 2.28f,
                splitterY = 0.162f,
                paint = paintColor,
                paintMat = paintMat
            )
        } else {
            CarDetailAssembly.buildFrontFascia(
                mb = mb,
                noseZ = if (car == ShowroomCarId.MONZA_RS) 2.27f else 2.28f,
                splitterY = 0.138f,
                intakeCenterY = 0.255f,
                intakeHalfW = 0.64f,
                intakeHalfH = 0.095f,
                splitterHalfW = 0.82f,
                paint = paintColor,
                paintMat = paintMat,
                badgeColor = accentColor.brighten(1.1f),
                addCanards = (car == ShowroomCarId.VULCAN_GT3),
                addSplitterRods = (car != ShowroomCarId.MONZA_RS),
                addTowHook = (car == ShowroomCarId.VULCAN_GT3)
            )
        }

        // Rear diffuser tucked cleanly beneath bumper + hollow exhaust pipes + detailed rear fascia
        mb.addChamferedPrism(Vec3(0f, 0.24f, -2.14f), 0.72f, 0.06f, 0.14f, 0.016f, carbon, VertexMaterial.CARBON_FIBER, rotX = 0.16f)
        for (fx in listOf(-0.52f, -0.26f, 0.26f, 0.52f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.16f to -2.26f, 0.31f to -2.22f, 0.31f to -2.02f, 0.16f to -2.02f),
                x0 = fx - 0.012f, x1 = fx + 0.012f, color = darkTrim, material = VertexMaterial.CARBON_FIBER
            )
        }
        if (car == ShowroomCarId.TITAN_V8) {
            // Quad aggressive chrome muscle-car exhaust tips (2 per side!)
            for (sign in listOf(-1f, 1f)) {
                mb.addPipeZ(Vec3(sign * 0.44f, 0.27f, -2.24f), 0.036f, 0.048f, 0.18f, 14, chrome, darkTrim, VertexMaterial.CHROME, -0.015f)
                mb.addPipeZ(Vec3(sign * 0.56f, 0.27f, -2.23f), 0.036f, 0.048f, 0.18f, 14, chrome, darkTrim, VertexMaterial.CHROME, -0.015f)
            }
        } else if (car == ShowroomCarId.MONZA_RS) {
            // Sculpted proud carbon twin-exit exhaust surround pod cleanly centered BELOW taillights & ABOVE diffuser
            mb.addChamferedPrism(Vec3(0f, 0.455f, -2.266f), 0.21f, 0.078f, 0.038f, 0.016f, carbon, VertexMaterial.CARBON_FIBER)
            mb.addChamferedPrism(Vec3(0f, 0.455f, -2.290f), 0.175f, 0.058f, 0.016f, 0.008f, darkTrim, VertexMaterial.MATTE_RUBBER)
            for (sign in listOf(-1f, 1f)) {
                mb.addPipeZ(
                    Vec3(sign * 0.088f, 0.455f, -2.275f),
                    0.038f, 0.052f, 0.20f, 20,
                    titaniumBlue, darkTrim, VertexMaterial.CHROME, -0.012f
                )
            }
        } else {
            for (sign in listOf(-1f, 1f)) {
                mb.addPipeZ(
                    Vec3(sign * 0.38f, 0.30f, -2.25f),
                    0.044f, 0.058f, 0.20f, 20,
                    titaniumBlue, darkTrim, VertexMaterial.CHROME, -0.015f
                )
            }
        }
        CarDetailAssembly.buildRearFascia(
            mb = mb,
            tailZ = if (car == ShowroomCarId.TITAN_V8) -2.27f else -2.25f,
            diffuserTopY = 0.34f,
            diffuserBotY = 0.16f,
            ventCenterY = if (car == ShowroomCarId.TITAN_V8) 0.62f else 0.57f,
            halfW = if (car == ShowroomCarId.TITAN_V8) 0.76f else 0.74f,
            paint = paintColor,
            paintMat = paintMat,
            badgeColor = chrome,
            skipPlatePocket = (car == ShowroomCarId.MONZA_RS)
        )

        // Properly seated, visible multi-projector headlights aligned strictly OUTSIDE the front surface
        if (car == ShowroomCarId.TITAN_V8) {
            // Iconic Camaro/Mustang recessed deep dual-halo muscle headlights seated cleanly past front nose wall!
            for (sign in listOf(-1f, 1f)) {
                CarDetailAssembly.buildSculptedHeadlight(
                    mb = mb,
                    sideSign = sign,
                    center = Vec3(sign * 0.58f, 0.555f, 2.265f),
                    halfW = 0.168f,
                    halfH = 0.032f,
                    halfD = 0.048f,
                    rotX = 0.04f,
                    rotY = sign * -0.14f,
                    projectorCount = 2,
                    drlStyle = CarDetailAssembly.HeadlightDrlStyle.DUAL_HALO,
                    amberAccent = true
                )
            }
        } else {
            val hlY = if (car == ShowroomCarId.MONZA_RS) 0.535f else 0.575f
            val hlZ = if (car == ShowroomCarId.MONZA_RS) 1.98f else 1.97f
            val hlX = if (car == ShowroomCarId.MONZA_RS) 0.64f else 0.63f
            val hlRotX = if (car == ShowroomCarId.MONZA_RS) 0.28f else 0.29f
            val drlStyle = if (car == ShowroomCarId.VULCAN_GT3) CarDetailAssembly.HeadlightDrlStyle.BROW_SWEEP else CarDetailAssembly.HeadlightDrlStyle.SVJ_Y
            for (sign in listOf(-1f, 1f)) {
                CarDetailAssembly.buildSculptedHeadlight(
                    mb = mb,
                    sideSign = sign,
                    center = Vec3(sign * hlX, hlY, hlZ),
                    halfW = 0.158f,
                    halfH = 0.024f,
                    halfD = 0.088f,
                    rotX = hlRotX,
                    rotY = sign * -0.24f,
                    projectorCount = if (car == ShowroomCarId.MONZA_RS) 3 else 2,
                    drlStyle = drlStyle,
                    amberAccent = (car != ShowroomCarId.MONZA_RS)
                )
            }
        }

        // Detailed Multi-Element Rear Taillight Pods (tri-bar Mustang/Camaro blades on TITAN_V8!)
        if (car == ShowroomCarId.TITAN_V8) {
            mb.addChamferedPrism(Vec3(0f, 0.655f, -2.276f), 0.76f, 0.068f, 0.022f, 0.008f, darkTrim, VertexMaterial.DARK_PLASTIC)
            for (sign in listOf(-1f, 1f)) {
                // Iconic triple vertical crimson LED bars per side
                for (b in 0..2) {
                    mb.addChamferedPrism(
                        Vec3(sign * (0.41f + b * 0.115f), 0.655f, -2.294f),
                        0.026f, 0.050f, 0.016f, 0.004f,
                        taillightColor, VertexMaterial.EMISSIVE_STRONG, rotZ = sign * -0.10f
                    )
                }
            }
        } else {
            val tlY = 0.64f
            val tlZ = -2.265f
            mb.addChamferedPrism(Vec3(0f, tlY, tlZ + 0.008f), 0.75f, 0.044f, 0.022f, 0.008f, darkTrim, VertexMaterial.DARK_PLASTIC)
            mb.addChamferedPrism(Vec3(0f, tlY, tlZ - 0.014f), 0.70f, 0.010f, 0.014f, 0.003f, taillightColor, VertexMaterial.EMISSIVE_STRONG)
            for (sign in listOf(-1f, 1f)) {
                for (b in 0..1) {
                    mb.addChamferedPrism(
                        Vec3(sign * (0.44f + b * 0.17f), tlY, tlZ - 0.018f),
                        0.062f, 0.022f, 0.016f, 0.005f,
                        taillightColor, VertexMaterial.EMISSIVE_STRONG, rotY = sign * 0.10f
                    )
                }
                mb.addChamferedPrism(
                    Vec3(sign * 0.52f, tlY - 0.028f, tlZ - 0.016f),
                    0.10f, 0.006f, 0.012f, 0.002f,
                    drlColor, VertexMaterial.EMISSIVE_SOFT, rotY = sign * 0.10f
                )
            }
        }

        // Firmly grounded spoilers (pylons penetrate below actual trunk deckY so ZERO parts ever float!)
        val actualDeckY = when (car) {
            ShowroomCarId.TITAN_V8 -> 0.745f
            ShowroomCarId.MONZA_RS -> 0.700f
            else -> 0.715f
        }
        val anchorY = actualDeckY - 0.06f
        when (config.spoilerStyle) {
            SpoilerStyle.GT_WING -> {
                val wingY = actualDeckY + 0.30f
                val wingZ = -2.14f
                mb.addChamferedPrism(Vec3(0f, wingY, wingZ), 0.94f, 0.020f, 0.15f, 0.010f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.10f)
                for (sign in listOf(-1f, 1f)) {
                    // Wide seated deck mounting flange + solid carbon pylon reaching cleanly into wing & trunk
                    mb.addChamferedPrism(Vec3(sign * 0.42f, actualDeckY - 0.005f, -2.04f), 0.042f, 0.018f, 0.11f, 0.006f, darkTrim, VertexMaterial.DARK_PLASTIC)
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(anchorY to -1.96f, (wingY + 0.008f) to -2.06f, (wingY + 0.008f) to -2.20f, anchorY to -2.12f),
                        x0 = sign * 0.42f - 0.016f, x1 = sign * 0.42f + 0.016f,
                        color = carbon, material = VertexMaterial.CARBON_FIBER
                    )
                    mb.addExtrudedYZ(
                        polygonYZ = listOf((wingY - 0.10f) to -1.98f, (wingY + 0.10f) to -2.00f, (wingY + 0.09f) to -2.32f, (wingY - 0.09f) to -2.29f),
                        x0 = sign * 0.94f - 0.012f, x1 = sign * 0.94f + 0.012f,
                        color = paintColor, material = paintMat
                    )
                }
            }
            SpoilerStyle.DUCKTAIL -> {
                // Seated solid wedge ducktail integrated right down into the trunk lid
                mb.addChamferedPrism(Vec3(0f, actualDeckY + 0.028f, -2.14f), 0.72f, 0.068f, 0.125f, 0.018f, paintColor, paintMat, taperTopX = 0.88f, taperTopZ = 0.65f, rotX = -0.36f)
            }
            SpoilerStyle.CLEAN_LIP -> {
                mb.addChamferedPrism(Vec3(0f, actualDeckY + 0.002f, -2.15f), 0.68f, 0.028f, 0.062f, 0.008f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.24f)
            }
            else -> Unit
        }
    }

    private fun addCenterHoodStrip(mb: MeshBuilder, stations: List<BodyStation>, range: IntRange, halfW: Float, color: Color4, mat: VertexMaterial) {
        for (i in range) {
            if (i + 1 >= stations.size) break
            val a = stations[i]
            val b = stations[i + 1]
            mb.addQuad(
                Vec3(halfW, a.centerY + 0.015f, a.z),
                Vec3(halfW, b.centerY + 0.015f, b.z),
                Vec3(-halfW, b.centerY + 0.015f, b.z),
                Vec3(-halfW, a.centerY + 0.015f, a.z),
                color, mat
            )
        }
    }

    private fun catmull(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
        val t2 = t * t
        val t3 = t2 * t
        return 0.5f * (
            (2f * p1) +
                (-p0 + p2) * t +
                (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 +
                (-p0 + 3f * p1 - 3f * p2 + p3) * t3
            )
    }

    private fun interpStation(s0: BodyStation, s1: BodyStation, s2: BodyStation, s3: BodyStation, t: Float): BodyStation =
        BodyStation(
            z = catmull(s0.z, s1.z, s2.z, s3.z, t),
            bottomY = catmull(s0.bottomY, s1.bottomY, s2.bottomY, s3.bottomY, t),
            halfWBottom = catmull(s0.halfWBottom, s1.halfWBottom, s2.halfWBottom, s3.halfWBottom, t),
            sillY = catmull(s0.sillY, s1.sillY, s2.sillY, s3.sillY, t),
            halfWSill = catmull(s0.halfWSill, s1.halfWSill, s2.halfWSill, s3.halfWSill, t),
            midY = catmull(s0.midY, s1.midY, s2.midY, s3.midY, t),
            halfWMid = catmull(s0.halfWMid, s1.halfWMid, s2.halfWMid, s3.halfWMid, t),
            fenderY = catmull(s0.fenderY, s1.fenderY, s2.fenderY, s3.fenderY, t),
            halfWFender = catmull(s0.halfWFender, s1.halfWFender, s2.halfWFender, s3.halfWFender, t),
            hoodEdgeY = catmull(s0.hoodEdgeY, s1.hoodEdgeY, s2.hoodEdgeY, s3.hoodEdgeY, t),
            halfWHood = catmull(s0.halfWHood, s1.halfWHood, s2.halfWHood, s3.halfWHood, t),
            centerY = catmull(s0.centerY, s1.centerY, s2.centerY, s3.centerY, t)
        )
}
