package com.example.showroom.engine.geometry

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.MeshData
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.RimStyle
import com.example.showroom.engine.model.ShowroomCarId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Museum-grade procedural wheel, slick tire, floating brake rotor & 6-piston caliper builder.
 * Uses 36 radial segments for silky-round close-up silhouettes.
 */
object CarWheelBuilder {

    fun buildWheel(config: CarBuildConfig): MeshData {
        val mb = MeshBuilder()
        val r = config.carId.wheelRadius
        val halfWidth = when (config.carId) {
            ShowroomCarId.FERATTI_250_GTR,
            ShowroomCarId.MERCEDEZ_300_SLX,
            ShowroomCarId.BMV_507_ROADSTER -> 0.116f
            else -> 0.132f
        }
        val rimOuterR = r * 0.71f
        val rimInnerR = r * 0.59f
        val tireColor = Color4.fromHex(0x18191C)
        val tireSidewall = Color4.fromHex(0x1E1F23)
        val treadGroove = Color4.fromHex(0x09090B)
        val alloyColor = when (config.rimStyle) {
            RimStyle.SPLIT_FIVE -> Color4.fromHex(0xCCD5E0)
            RimStyle.TURBOFAN -> Color4.fromHex(0x272D38)
            RimStyle.DEEP_MESH -> Color4.fromHex(0xD8B442)
            RimStyle.BBS_MESH -> Color4.fromHex(0xC9B17B)
            RimStyle.TE37_SIX -> Color4.fromHex(0x9C714A)
            RimStyle.CENTERLOCK_GT3 -> Color4.fromHex(0x1F242D)
            RimStyle.TURBINE_AERO -> Color4.fromHex(0x98A5B5)
            RimStyle.DEEP_DISH_FIVE -> Color4.fromHex(0xE2E8F0)
        }
        val barrelColor = Color4.fromHex(0x282E3A)
        val accent = config.accentColor()

        // 1. Optimized 24-segment lathed low-profile tire with crisp circumferential rain grooves
        val tireProfile = listOf(
            (rimOuterR - 0.012f) to -halfWidth * 0.90f,
            (r * 0.86f) to -halfWidth * 0.99f,
            (r * 0.985f) to -halfWidth * 0.84f,
            r to -halfWidth * 0.42f,
            (r - 0.008f) to -halfWidth * 0.34f,
            (r - 0.008f) to 0.0f,
            (r - 0.008f) to halfWidth * 0.34f,
            r to halfWidth * 0.42f,
            (r * 0.985f) to halfWidth * 0.84f,
            (r * 0.86f) to halfWidth * 0.99f,
            (rimOuterR - 0.012f) to halfWidth * 0.90f
        )
        mb.addLatheX(
            center = Vec3.ZERO,
            profileRX = tireProfile,
            segments = 40,
            color = tireColor,
            material = VertexMaterial.MATTE_RUBBER,
            colorFn = { pIdx, _ ->
                when (pIdx) {
                    4, 5, 6 -> treadGroove
                    1, 9 -> tireSidewall
                    else -> tireColor
                }
            }
        )

        // Subtle matte motorsport sidewall stencil arcs (ZERO gloss!)
        val matteStencilMat = VertexMaterial.MATTE_RUBBER
        for (arcStart in listOf(0.0f, PI.toFloat())) {
            val segs = 10
            val rIn = r * 0.835f
            val rOut = r * 0.865f
            val xFace = halfWidth * 0.988f + 0.003f
            for (s in 0 until segs) {
                val a0 = arcStart + (s.toFloat() / segs) * 0.72f
                val a1 = arcStart + ((s + 1).toFloat() / segs) * 0.72f
                mb.addQuad(
                    Vec3(xFace, sin(a0) * rIn, cos(a0) * rIn),
                    Vec3(xFace, sin(a1) * rIn, cos(a1) * rIn),
                    Vec3(xFace, sin(a1) * rOut, cos(a1) * rOut),
                    Vec3(xFace, sin(a0) * rOut, cos(a0) * rOut),
                    if (s % 2 == 0) accent.brighten(0.75f) else Color4.fromHex(0x8E939A),
                    matteStencilMat
                )
            }
        }

        // 2. Stepped deep-dish alloy rim barrel with chamfered flange
        val barrelProfile = listOf(
            (rimOuterR + 0.008f) to halfWidth * 0.92f,
            rimOuterR to halfWidth * 0.86f,
            rimOuterR to halfWidth * 0.68f,
            (rimInnerR + 0.015f) to halfWidth * 0.45f,
            rimInnerR to halfWidth * 0.25f,
            rimInnerR to -halfWidth * 0.76f,
            rimOuterR to -halfWidth * 0.86f
        )
        mb.addLatheX(Vec3.ZERO, barrelProfile, 40, barrelColor, VertexMaterial.ALLOY_METAL)

        // Mirror-polished outer rim lip flange
        val lipProfile = listOf(
            (rimOuterR + 0.010f) to halfWidth * 0.935f,
            (rimOuterR - 0.020f) to halfWidth * 0.935f,
            (rimOuterR - 0.022f) to halfWidth * 0.80f
        )
        mb.addLatheX(Vec3.ZERO, lipProfile, 40, alloyColor.brighten(1.10f), VertexMaterial.CHROME)

        // Tire valve stem detail
        mb.addStrut(
            Vec3(halfWidth * 0.84f, rimOuterR - 0.03f, 0f),
            Vec3(halfWidth * 0.89f, rimOuterR - 0.06f, 0f),
            radius = 0.006f, sides = 4, color = Color4.fromHex(0xD0DAE5), material = VertexMaterial.CHROME
        )

        // 3. Detailed center hub & 8 distinct procedural sporty alloy spoke designs
        val hubProfile = listOf(
            0.03f to halfWidth * 0.42f,
            0.088f to halfWidth * 0.40f,
            0.098f to halfWidth * 0.22f
        )
        mb.addLatheX(Vec3.ZERO, hubProfile, 24, barrelColor.brighten(1.15f), VertexMaterial.ALLOY_METAL)

        val spokeMat = VertexMaterial.ALLOY_METAL
        when (config.rimStyle) {
            RimStyle.SPLIT_FIVE -> {
                for (i in 0 until 5) {
                    val baseAngle = (i * 2.0 * PI / 5.0).toFloat()
                    for (sub in listOf(-0.19f, 0.19f)) {
                        val a0 = baseAngle + sub * 0.30f
                        val aMid = baseAngle + sub * 0.72f
                        val a1 = baseAngle + sub
                        val p0 = Vec3(halfWidth * 0.36f, sin(a0) * 0.072f, cos(a0) * 0.072f)
                        val pMid = Vec3(halfWidth * 0.68f, sin(aMid) * (rimOuterR * 0.56f), cos(aMid) * (rimOuterR * 0.56f))
                        val p1 = Vec3(halfWidth * 0.80f, sin(a1) * (rimOuterR - 0.018f), cos(a1) * (rimOuterR - 0.018f))
                        mb.addStrut(p0, pMid, radius = 0.017f, sides = 6, color = alloyColor, material = spokeMat)
                        mb.addStrut(pMid, p1, radius = 0.015f, sides = 6, color = alloyColor.brighten(1.06f), material = spokeMat)
                    }
                    // Accent lug boss between split spokes
                    val lx = halfWidth * 0.44f
                    mb.addChamferedPrism(
                        Vec3(lx, sin(baseAngle) * 0.068f, cos(baseAngle) * 0.068f),
                        0.008f, 0.009f, 0.009f, 0.003f, Color4.fromHex(0xDCE4ED), VertexMaterial.CHROME
                    )
                }
            }
            RimStyle.TURBOFAN -> {
                // Concave carbon aero disc + 18 sculpted directional cooling vanes
                val discProfile = listOf(
                    0.062f to halfWidth * 0.78f,
                    (rimOuterR * 0.62f) to halfWidth * 0.82f,
                    (rimOuterR * 0.90f) to halfWidth * 0.75f
                )
                mb.addLatheX(Vec3.ZERO, discProfile, 24, alloyColor, VertexMaterial.CARBON_FIBER)
                for (i in 0 until 18) {
                    val a = (i * 2.0 * PI / 18.0).toFloat()
                    val innerP = Vec3(halfWidth * 0.83f, sin(a) * (rimOuterR * 0.50f), cos(a) * (rimOuterR * 0.50f))
                    val outerP = Vec3(halfWidth * 0.78f, sin(a + 0.14f) * (rimOuterR * 0.97f), cos(a + 0.14f) * (rimOuterR * 0.97f))
                    mb.addStrut(innerP, outerP, radius = 0.011f, sides = 4, color = accent, material = VertexMaterial.PAINT_TOOL)
                }
                // Outer aero lock ring bolts
                for (i in 0 until 12) {
                    val a = (i * 2.0 * PI / 12.0).toFloat()
                    mb.addChamferedPrism(
                        Vec3(halfWidth * 0.84f, sin(a) * (rimOuterR * 0.84f), cos(a) * (rimOuterR * 0.84f)),
                        0.006f, 0.007f, 0.007f, 0.002f, Color4.fromHex(0xDCE4ED), VertexMaterial.CHROME
                    )
                }
            }
            RimStyle.DEEP_MESH -> {
                for (i in 0 until 10) {
                    val a = (i * 2.0 * PI / 10.0).toFloat()
                    for (sub in listOf(-0.22f, 0.22f)) {
                        val p0 = Vec3(halfWidth * 0.28f, sin(a) * 0.072f, cos(a) * 0.072f)
                        val p1 = Vec3(halfWidth * 0.68f, sin(a + sub) * (rimOuterR - 0.02f), cos(a + sub) * (rimOuterR - 0.02f))
                        mb.addStrut(p0, p1, radius = 0.012f, sides = 4, color = alloyColor, material = spokeMat)
                    }
                }
            }
            RimStyle.BBS_MESH -> {
                // Iconic champagne gold BBS Y-spoke motorsport lattice with chrome lip rivets
                for (i in 0 until 8) {
                    val a = (i * 2.0 * PI / 8.0).toFloat()
                    val stemEnd = Vec3(halfWidth * 0.56f, sin(a) * (rimOuterR * 0.48f), cos(a) * (rimOuterR * 0.48f))
                    val p0 = Vec3(halfWidth * 0.30f, sin(a) * 0.072f, cos(a) * 0.072f)
                    mb.addStrut(p0, stemEnd, radius = 0.013f, sides = 4, color = alloyColor, material = spokeMat)
                    for (sub in listOf(-0.22f, 0.22f)) {
                        val p1 = Vec3(halfWidth * 0.72f, sin(a + sub) * (rimOuterR - 0.022f), cos(a + sub) * (rimOuterR - 0.022f))
                        mb.addStrut(stemEnd, p1, radius = 0.010f, sides = 4, color = alloyColor.brighten(1.06f), material = spokeMat)
                    }
                }
            }
            RimStyle.TE37_SIX -> {
                // Classic deep-concave bronze 6-spoke JDM forged wheel
                for (i in 0 until 6) {
                    val a = (i * 2.0 * PI / 6.0).toFloat()
                    val p0 = Vec3(halfWidth * 0.32f, sin(a) * 0.076f, cos(a) * 0.076f)
                    val p1 = Vec3(halfWidth * 0.80f, sin(a) * (rimOuterR - 0.018f), cos(a) * (rimOuterR - 0.018f))
                    mb.addStrut(p0, p1, radius = 0.026f, sides = 4, color = alloyColor, material = spokeMat)
                }
                mb.addLatheX(
                    Vec3.ZERO,
                    listOf((rimOuterR - 0.028f) to halfWidth * 0.84f, (rimOuterR - 0.008f) to halfWidth * 0.84f),
                    20, accent, VertexMaterial.PAINT_TOOL
                )
            }
            RimStyle.CENTERLOCK_GT3 -> {
                // Matte satin-black 10-spoke endurance GT3 wheel with red centerlock collar
                for (i in 0 until 10) {
                    val a = (i * 2.0 * PI / 10.0).toFloat()
                    val p0 = Vec3(halfWidth * 0.36f, sin(a) * 0.082f, cos(a) * 0.082f)
                    val pMid = Vec3(halfWidth * 0.66f, sin(a) * (rimOuterR * 0.56f), cos(a) * (rimOuterR * 0.56f))
                    val p1 = Vec3(halfWidth * 0.82f, sin(a) * (rimOuterR - 0.018f), cos(a) * (rimOuterR - 0.018f))
                    mb.addStrut(p0, pMid, radius = 0.013f, sides = 4, color = alloyColor, material = spokeMat)
                    mb.addStrut(pMid, p1, radius = 0.011f, sides = 4, color = alloyColor.brighten(1.12f), material = spokeMat)
                }
                mb.addLatheX(
                    Vec3.ZERO,
                    listOf(0.068f to halfWidth * 0.44f, 0.095f to halfWidth * 0.44f, 0.095f to halfWidth * 0.30f),
                    12, Color4.fromHex(0xD9262A), VertexMaterial.CHROME
                )
            }
            RimStyle.TURBINE_AERO -> {
                // Swept directional 12-blade gunmetal turbine fan wheel
                for (i in 0 until 12) {
                    val a = (i * 2.0 * PI / 12.0).toFloat()
                    val p0 = Vec3(halfWidth * 0.48f, sin(a) * 0.075f, cos(a) * 0.075f)
                    val pMid = Vec3(halfWidth * 0.78f, sin(a + 0.19f) * (rimOuterR * 0.58f), cos(a + 0.19f) * (rimOuterR * 0.58f))
                    val p1 = Vec3(halfWidth * 0.83f, sin(a + 0.34f) * (rimOuterR - 0.016f), cos(a + 0.34f) * (rimOuterR - 0.016f))
                    mb.addStrut(p0, pMid, radius = 0.015f, sides = 4, color = alloyColor, material = spokeMat)
                    mb.addStrut(pMid, p1, radius = 0.012f, sides = 4, color = alloyColor.brighten(1.10f), material = VertexMaterial.CHROME)
                }
            }
            RimStyle.DEEP_DISH_FIVE -> {
                // Wide chrome deep-dish lip with thick forged star 5 spokes recessed inside
                val dishLip = listOf(
                    (rimOuterR + 0.008f) to halfWidth * 0.94f,
                    (rimOuterR - 0.025f) to halfWidth * 0.94f,
                    (rimOuterR - 0.028f) to halfWidth * 0.56f
                )
                mb.addLatheX(Vec3.ZERO, dishLip, 20, Color4.fromHex(0xE8EEF5), VertexMaterial.CHROME)
                for (i in 0 until 5) {
                    val a = (i * 2.0 * PI / 5.0).toFloat()
                    val p0 = Vec3(halfWidth * 0.28f, sin(a) * 0.072f, cos(a) * 0.072f)
                    val p1 = Vec3(halfWidth * 0.55f, sin(a) * (rimOuterR - 0.026f), cos(a) * (rimOuterR - 0.026f))
                    mb.addStrut(p0, p1, radius = 0.029f, sides = 5, color = alloyColor, material = VertexMaterial.CHROME)
                }
            }
        }

        // 4. Anodized Hexagonal Centerlock Racing Nut
        val nutProfile = listOf(
            0.001f to halfWidth * 0.62f,
            0.042f to halfWidth * 0.62f,
            0.056f to halfWidth * 0.48f,
            0.068f to halfWidth * 0.36f
        )
        mb.addLatheX(Vec3.ZERO, nutProfile, 6, accent, VertexMaterial.CHROME, capStart = true)

        // 5. Floating Slotted & Cross-Drilled Brake Rotor + Anodized Inner Hat + 8 Bobbins
        val rotorR = rimInnerR * 0.94f
        val hatR = rotorR * 0.56f
        val rotorProfile = listOf(
            hatR to 0.026f,
            rotorR to 0.026f,
            rotorR to -0.026f,
            hatR to -0.026f
        )
        mb.addLatheX(Vec3.ZERO, rotorProfile, 24, Color4.fromHex(0x8B94A0), VertexMaterial.BRAKE_DISC)
        // Dark floating anodized aluminum inner hat
        mb.addLatheX(Vec3.ZERO, listOf(0.06f to 0.030f, hatR to 0.030f, hatR to -0.018f), 16, Color4.fromHex(0x282E38), VertexMaterial.ALLOY_METAL)
        // 8 floating steel bobbins & angled rotor cooling slots
        for (i in 0 until 8) {
            val a = (i * 2.0 * PI / 8.0).toFloat()
            mb.addChamferedPrism(
                Vec3(0.030f, sin(a) * hatR, cos(a) * hatR),
                0.007f, 0.009f, 0.009f, 0.003f, Color4.fromHex(0xD2D9E2), VertexMaterial.CHROME
            )
            val sIn = Vec3(0.028f, sin(a + 0.12f) * (hatR + 0.015f), cos(a + 0.12f) * (hatR + 0.015f))
            val sOut = Vec3(0.028f, sin(a + 0.28f) * (rotorR - 0.012f), cos(a + 0.28f) * (rotorR - 0.012f))
            mb.addStrut(sIn, sOut, radius = 0.004f, sides = 4, color = Color4.fromHex(0x3A414C), material = VertexMaterial.DARK_PLASTIC)
        }

        return mb.build()
    }

    /**
     * Sculpted non-rotating 6-piston racing brake caliper with bridge pins & recessed pad slot.
     */
    fun buildCaliper(config: CarBuildConfig): MeshData {
        val mb = MeshBuilder()
        val caliperR = config.carId.wheelRadius * 0.52f
        val calCol = config.caliperColor()
        val dark = Color4.fromHex(0x161920)
        val silver = Color4.fromHex(0xD0DAE5)

        // Outer stepped housing body
        mb.addChamferedPrism(
            center = Vec3(0.032f, caliperR * 0.34f, -caliperR * 0.80f),
            halfX = 0.052f, halfY = 0.105f, halfZ = 0.054f,
            bevel = 0.016f, color = calCol, material = VertexMaterial.CALIPER,
            rotX = 0.34f
        )
        // Upper & lower piston bulge caps
        for (yOff in listOf(-0.055f, 0.055f)) {
            mb.addChamferedPrism(
                center = Vec3(0.072f, caliperR * 0.34f + yOff, -caliperR * 0.80f - yOff * 0.32f),
                halfX = 0.016f, halfY = 0.028f, halfZ = 0.036f,
                bevel = 0.009f, color = calCol.brighten(1.06f), material = VertexMaterial.CALIPER,
                rotX = 0.34f
            )
        }
        // Dark brake pad inspection bridge slot
        mb.addChamferedPrism(
            center = Vec3(0.032f, caliperR * 0.34f, -caliperR * 0.85f),
            halfX = 0.018f, halfY = 0.055f, halfZ = 0.014f,
            bevel = 0.004f, color = dark, material = VertexMaterial.DARK_PLASTIC,
            rotX = 0.34f
        )
        // Twin chrome caliper bridge bolts
        for (bOff in listOf(-0.03f, 0.03f)) {
            mb.addChamferedPrism(
                Vec3(0.076f, caliperR * 0.34f + bOff, -caliperR * 0.85f),
                0.008f, 0.008f, 0.008f, 0.003f, silver, VertexMaterial.CHROME
            )
        }
        return mb.build()
    }

    /**
     * Tight 4-tire ground contact AO patches directly beneath the tire contact patches.
     * The full car-shaped cast shadow is rendered separately via stencil-masked planar projection
     * of the actual 3D chassis and wheel meshes!
     */
    fun buildContactShadow(car: ShowroomCarId): MeshData {
        val mb = MeshBuilder()
        val zFront = car.wheelBase * 0.5f
        val zRear = -car.wheelBase * 0.5f
        val trackX = car.trackHalfWidth
        val y = 0.008f
        val innerColor = Color4(0.01f, 0.012f, 0.018f, 0.85f)
        val outerColor = Color4(0.01f, 0.012f, 0.018f, 0.0f)
        val mat = VertexMaterial(0f, 1f, 0f, 0f)
        val segs = 12

        val wheelCenters = listOf(
            trackX to zFront,
            -trackX to zFront,
            trackX to zRear,
            -trackX to zRear
        )
        for ((wx, wz) in wheelCenters) {
            val rx = 0.24f
            val rz = 0.34f
            val c = Vec3(wx, y, wz)
            for (i in 0 until segs) {
                val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
                val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
                val p0 = Vec3(wx + cos(a0) * rx, y, wz + sin(a0) * rz)
                val p1 = Vec3(wx + cos(a1) * rx, y, wz + sin(a1) * rz)
                mb.addVertex(c, Vec3.UP, innerColor, mat)
                mb.addVertex(p1, Vec3.UP, outerColor, mat)
                mb.addVertex(p0, Vec3.UP, outerColor, mat)
            }
        }
        return mb.build()
    }
}
