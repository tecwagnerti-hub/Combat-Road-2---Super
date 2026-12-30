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
                BodyStation(2.29f, 0.14f, 0.52f, 0.20f, 0.66f, 0.26f, 0.74f, 0.36f, 0.74f, 0.41f, 0.56f, 0.41f),
                BodyStation(2.10f, 0.13f, 0.74f, 0.22f, 0.85f, 0.31f, 0.91f, 0.47f, 0.90f, 0.51f, 0.66f, 0.47f),
                BodyStation(1.82f, 0.13f, 0.84f, 0.28f, 0.96f, 0.42f, 0.99f, 0.63f, 0.96f, 0.60f, 0.68f, 0.56f),
                BodyStation(1.56f, 0.14f, 0.82f, 0.38f, 0.96f, 0.54f, 1.03f, 0.72f, 0.99f, 0.68f, 0.71f, 0.63f),
                BodyStation(zFront, 0.14f, 0.74f, 0.45f, 0.92f, 0.60f, 1.04f, 0.75f, 1.01f, 0.71f, 0.73f, 0.66f),
                BodyStation(1.06f, 0.13f, 0.86f, 0.34f, 0.95f, 0.50f, 1.01f, 0.75f, 0.98f, 0.74f, 0.74f, 0.71f),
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
                BodyStation(2.28f, 0.14f, 0.48f, 0.19f, 0.62f, 0.24f, 0.70f, 0.34f, 0.73f, 0.39f, 0.54f, 0.40f),
                BodyStation(2.08f, 0.13f, 0.72f, 0.22f, 0.86f, 0.30f, 0.92f, 0.46f, 0.92f, 0.48f, 0.62f, 0.43f),
                BodyStation(1.80f, 0.13f, 0.85f, 0.28f, 0.97f, 0.41f, 1.02f, 0.65f, 0.99f, 0.58f, 0.65f, 0.52f),
                BodyStation(1.54f, 0.14f, 0.82f, 0.39f, 0.97f, 0.56f, 1.05f, 0.74f, 1.02f, 0.66f, 0.67f, 0.59f),
                BodyStation(zFront, 0.14f, 0.74f, 0.46f, 0.94f, 0.61f, 1.06f, 0.76f, 1.04f, 0.69f, 0.69f, 0.62f),
                BodyStation(1.02f, 0.13f, 0.86f, 0.32f, 0.95f, 0.48f, 1.02f, 0.73f, 0.98f, 0.72f, 0.71f, 0.68f),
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

        val rings = stations.map { st ->
            listOf(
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
        }

        mb.addLoft(
            rings = rings,
            color = paintColor,
            material = paintMat,
            closedRing = true,
            capStart = true,
            capEnd = true,
            ringColorFn = { _, segIdx ->
                when {
                    segIdx == 0 || segIdx == 13 || segIdx == 1 || segIdx == 12 -> darkTrim
                    else -> paintColor
                }
            },
            ringMaterialFn = { _, segIdx ->
                when {
                    segIdx == 0 || segIdx == 13 || segIdx == 1 || segIdx == 12 -> VertexMaterial.DARK_PLASTIC
                    else -> paintMat
                }
            }
        )

        // Subtle hood detail per car
        if (car == ShowroomCarId.VULCAN_GT3) {
            addCenterHoodStrip(mb, stations, 1..5, 0.145f, carbon, VertexMaterial.CARBON_FIBER)
        } else if (car == ShowroomCarId.TITAN_V8) {
            mb.addChamferedPrism(Vec3(0f, 0.84f, 1.25f), 0.34f, 0.048f, 0.64f, 0.028f, paintColor, paintMat, taperTopX = 0.72f, taperTopZ = 0.86f, rotX = 0.06f)
        }

        // Smooth 24-segment flared wheel arches strictly clamped beneath fender/hood crown (zero black poke-through!)
        val frontMaxY = when (car) {
            ShowroomCarId.VULCAN_GT3 -> 0.72f
            ShowroomCarId.MONZA_RS -> 0.72f
            else -> 0.77f
        }
        val rearMaxY = when (car) {
            ShowroomCarId.VULCAN_GT3 -> 0.81f
            ShowroomCarId.MONZA_RS -> 0.81f
            else -> 0.84f
        }
        for (sign in listOf(-1f, 1f)) {
            mb.addWheelArchFlare(sign * (trackX - 0.02f), rWheel, zFront, rWheel + 0.020f, rWheel + 0.056f, 0.095f, 24, paintColor.brighten(1.03f), paintMat, maxTopY = frontMaxY)
            mb.addWheelArchFlare(sign * trackX, rWheel, zRear, rWheel + 0.020f, rWheel + 0.064f, 0.11f, 24, paintColor.brighten(1.03f), paintMat, maxTopY = rearMaxY)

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
            doorHalfW = if (car == ShowroomCarId.TITAN_V8) 0.96f else 0.94f,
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

        // Finished Front Fascia: sculpted splitter, endplates, framed radiator grille, side brake ducts & canards
        CarDetailAssembly.buildFrontFascia(
            mb = mb,
            noseZ = if (car == ShowroomCarId.MONZA_RS) 2.27f else 2.28f,
            splitterY = if (car == ShowroomCarId.TITAN_V8) 0.16f else 0.138f,
            intakeCenterY = if (car == ShowroomCarId.TITAN_V8) 0.34f else 0.255f,
            intakeHalfW = if (car == ShowroomCarId.TITAN_V8) 0.72f else 0.64f,
            intakeHalfH = if (car == ShowroomCarId.TITAN_V8) 0.125f else 0.095f,
            splitterHalfW = if (car == ShowroomCarId.TITAN_V8) 0.80f else 0.82f,
            paint = paintColor,
            paintMat = paintMat,
            badgeColor = accentColor.brighten(1.1f),
            addCanards = (car == ShowroomCarId.VULCAN_GT3),
            addSplitterRods = (car != ShowroomCarId.MONZA_RS),
            addTowHook = (car == ShowroomCarId.VULCAN_GT3)
        )

        // Rear diffuser tucked cleanly beneath bumper + hollow exhaust pipes + detailed rear fascia
        mb.addChamferedPrism(Vec3(0f, 0.24f, -2.14f), 0.72f, 0.06f, 0.14f, 0.016f, carbon, VertexMaterial.CARBON_FIBER, rotX = 0.16f)
        for (fx in listOf(-0.52f, -0.26f, 0.26f, 0.52f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(0.16f to -2.26f, 0.31f to -2.22f, 0.31f to -2.02f, 0.16f to -2.02f),
                x0 = fx - 0.012f, x1 = fx + 0.012f, color = darkTrim, material = VertexMaterial.CARBON_FIBER
            )
        }
        for (sign in listOf(-1f, 1f)) {
            mb.addPipeZ(
                Vec3(sign * if (car == ShowroomCarId.MONZA_RS) 0.10f else 0.38f, if (car == ShowroomCarId.MONZA_RS) 0.56f else 0.30f, -2.22f),
                0.044f, 0.058f, 0.20f, 14,
                if (car == ShowroomCarId.TITAN_V8) chrome else titaniumBlue,
                darkTrim, VertexMaterial.CHROME, -0.02f
            )
        }
        CarDetailAssembly.buildRearFascia(
            mb = mb,
            tailZ = if (car == ShowroomCarId.TITAN_V8) -2.26f else -2.25f,
            diffuserTopY = 0.34f,
            diffuserBotY = 0.16f,
            ventCenterY = if (car == ShowroomCarId.TITAN_V8) 0.62f else 0.57f,
            halfW = if (car == ShowroomCarId.TITAN_V8) 0.76f else 0.74f,
            paint = paintColor,
            paintMat = paintMat,
            badgeColor = chrome
        )

        // Ultra-flush recessed multi-projector headlights angled precisely along the sloped nose contour
        val hlY = when (car) {
            ShowroomCarId.TITAN_V8 -> 0.62f
            ShowroomCarId.MONZA_RS -> 0.50f
            else -> 0.54f
        }
        val hlZ = when (car) {
            ShowroomCarId.TITAN_V8 -> 2.13f
            else -> 1.98f
        }
        val hlX = when (car) {
            ShowroomCarId.MONZA_RS -> 0.64f
            else -> 0.62f
        }
        val hlRotX = when (car) {
            ShowroomCarId.TITAN_V8 -> 0.10f
            ShowroomCarId.MONZA_RS -> 0.30f
            else -> 0.31f
        }
        val hlRotY = when (car) {
            ShowroomCarId.TITAN_V8 -> -0.16f
            else -> -0.24f
        }
        val drlStyle = when (car) {
            ShowroomCarId.TITAN_V8 -> CarDetailAssembly.HeadlightDrlStyle.DUAL_HALO
            ShowroomCarId.VULCAN_GT3 -> CarDetailAssembly.HeadlightDrlStyle.BROW_SWEEP
            else -> CarDetailAssembly.HeadlightDrlStyle.SVJ_Y
        }
        for (sign in listOf(-1f, 1f)) {
            CarDetailAssembly.buildSculptedHeadlight(
                mb = mb,
                sideSign = sign,
                center = Vec3(sign * hlX, hlY, hlZ),
                halfW = if (car == ShowroomCarId.TITAN_V8) 0.165f else 0.158f,
                halfH = if (car == ShowroomCarId.TITAN_V8) 0.032f else 0.024f,
                halfD = 0.088f,
                rotX = hlRotX,
                rotY = sign * hlRotY,
                projectorCount = if (car == ShowroomCarId.MONZA_RS) 3 else 2,
                drlStyle = drlStyle,
                amberAccent = (car != ShowroomCarId.MONZA_RS)
            )
        }

        // Detailed Multi-Element Rear Taillight Pods (housing bezel + layered glowing LED blades!)
        val tlY = if (car == ShowroomCarId.TITAN_V8) 0.66f else 0.64f
        val tlZ = if (car == ShowroomCarId.TITAN_V8) -2.275f else -2.265f
        mb.addChamferedPrism(Vec3(0f, tlY, tlZ + 0.008f), 0.75f, 0.044f, 0.022f, 0.008f, darkTrim, VertexMaterial.DARK_PLASTIC)
        // Thin sweeping LED connecting light bar
        mb.addChamferedPrism(Vec3(0f, tlY, tlZ - 0.014f), 0.70f, 0.010f, 0.014f, 0.003f, taillightColor, VertexMaterial.EMISSIVE_STRONG)
        for (sign in listOf(-1f, 1f)) {
            // Dual outer sculpted LED brake elements per side
            for (b in 0..1) {
                mb.addChamferedPrism(
                    Vec3(sign * (0.44f + b * 0.17f), tlY, tlZ - 0.018f),
                    0.062f, 0.022f, 0.016f, 0.005f,
                    taillightColor, VertexMaterial.EMISSIVE_STRONG, rotY = sign * 0.10f
                )
            }
            // Amber turn-signal accent blade below brake cluster
            mb.addChamferedPrism(
                Vec3(sign * 0.52f, tlY - 0.028f, tlZ - 0.016f),
                0.10f, 0.006f, 0.012f, 0.002f,
                drlColor, VertexMaterial.EMISSIVE_SOFT, rotY = sign * 0.10f
            )
        }

        // Clean spoiler
        val deckY = if (car == ShowroomCarId.TITAN_V8) 0.77f else 0.76f
        when (config.spoilerStyle) {
            SpoilerStyle.GT_WING -> {
                val wingY = deckY + 0.30f
                val wingZ = -2.14f
                mb.addChamferedPrism(Vec3(0f, wingY, wingZ), 0.94f, 0.020f, 0.15f, 0.010f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.10f)
                for (sign in listOf(-1f, 1f)) {
                    mb.addExtrudedYZ(
                        polygonYZ = listOf(deckY to -1.96f, wingY to -2.06f, wingY to -2.20f, deckY to -2.10f),
                        x0 = sign * 0.42f - 0.015f, x1 = sign * 0.42f + 0.015f,
                        color = carbon, material = VertexMaterial.CARBON_FIBER
                    )
                    mb.addExtrudedYZ(
                        polygonYZ = listOf((wingY - 0.11f) to -1.98f, (wingY + 0.10f) to -2.00f, (wingY + 0.09f) to -2.32f, (wingY - 0.09f) to -2.29f),
                        x0 = sign * 0.94f - 0.012f, x1 = sign * 0.94f + 0.012f,
                        color = paintColor, material = paintMat
                    )
                }
            }
            SpoilerStyle.DUCKTAIL -> {
                mb.addChamferedPrism(Vec3(0f, deckY + 0.075f, -2.14f), 0.72f, 0.046f, 0.12f, 0.018f, paintColor, paintMat, taperTopX = 0.88f, taperTopZ = 0.65f, rotX = -0.36f)
            }
            SpoilerStyle.CLEAN_LIP -> {
                mb.addChamferedPrism(Vec3(0f, deckY + 0.024f, -2.14f), 0.68f, 0.016f, 0.058f, 0.008f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.24f)
            }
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
}
