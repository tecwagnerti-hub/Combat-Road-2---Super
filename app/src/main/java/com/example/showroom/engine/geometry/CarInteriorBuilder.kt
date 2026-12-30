package com.example.showroom.engine.geometry

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.ShowroomCarId

/**
 * Clean, sleek dark-tinted opaque greenhouse canopy builder for secondary cars.
 * No interior clutter, no roof vortex fins, no double-bubble blocks — pure GRID 2 showroom silhouette.
 */
object CarInteriorBuilder {

    fun build(
        mb: MeshBuilder,
        car: ShowroomCarId,
        paintColor: Color4,
        paintMat: VertexMaterial,
        carbon: Color4,
        darkTrim: Color4
    ) {
        val glassColor = Color4.fromHex(0x0A0E14, 1.0f)
        val glassMat = VertexMaterial(metallic = 0.50f, roughness = 0.05f, emissive = 0f, clearCoat = 1.0f)

        val canopyStations = when (car) {
            ShowroomCarId.VULCAN_GT3 -> listOf(
                Triple(0.92f, 0.72f, 0.72f),
                Triple(0.68f, 0.92f, 0.65f),
                Triple(0.40f, 1.11f, 0.58f),
                Triple(0.18f, 1.165f, 0.54f),
                Triple(-0.22f, 1.17f, 0.53f),
                Triple(-0.56f, 1.12f, 0.54f),
                Triple(-1.08f, 0.94f, 0.60f),
                Triple(-1.68f, 0.80f, 0.54f)
            )
            ShowroomCarId.MONZA_RS -> listOf(
                Triple(1.02f, 0.68f, 0.69f),
                Triple(0.72f, 0.88f, 0.60f),
                Triple(0.42f, 1.06f, 0.53f),
                Triple(0.18f, 1.105f, 0.49f),
                Triple(-0.18f, 1.105f, 0.48f),
                Triple(-0.48f, 1.05f, 0.50f),
                Triple(-0.98f, 0.90f, 0.54f),
                Triple(-1.52f, 0.80f, 0.46f)
            )
            else -> listOf(
                Triple(0.66f, 0.82f, 0.74f),
                Triple(0.48f, 1.01f, 0.68f),
                Triple(0.28f, 1.19f, 0.62f),
                Triple(0.08f, 1.24f, 0.59f),
                Triple(-0.34f, 1.24f, 0.58f),
                Triple(-0.66f, 1.19f, 0.59f),
                Triple(-1.18f, 0.94f, 0.66f),
                Triple(-1.62f, 0.84f, 0.63f)
            )
        }

        val rings = canopyStations.mapIndexed { idx, (z, yTop, halfW) ->
            val yBase = when (idx) {
                0 -> yTop - 0.02f
                canopyStations.lastIndex -> yTop - 0.02f
                else -> (yTop - 0.35f).coerceAtLeast(0.72f)
            }
            val baseW = (halfW + if (idx in 1..6) 0.16f else 0.08f).coerceAtMost(0.84f)
            listOf(
                Vec3(baseW, yBase, z),
                Vec3(halfW * 0.96f, yTop - 0.05f, z),
                Vec3(halfW * 0.50f, yTop + 0.01f, z),
                Vec3(0f, yTop + 0.025f, z),
                Vec3(-halfW * 0.50f, yTop + 0.01f, z),
                Vec3(-halfW * 0.96f, yTop - 0.05f, z),
                Vec3(-baseW, yBase, z)
            )
        }

        mb.addLoft(
            rings = rings,
            color = glassColor,
            material = glassMat,
            closedRing = false,
            capStart = true,
            capEnd = true
        )

        // Real, thick, sculpted, watertight painted roof panel (never missing or glass-shaded!)
        val roofStations = canopyStations.subList(2, 6).map { (z, yTop, hw) ->
            Triple(z, yTop, hw * 0.98f)
        }
        CarDetailAssembly.buildSolidRoofCap(
            mb = mb,
            stations = roofStations,
            paint = if (car == ShowroomCarId.VULCAN_GT3) paintColor else paintColor,
            paintMat = paintMat,
            railColor = carbon,
            railMat = VertexMaterial.CARBON_FIBER,
            thickness = 0.052f,
            addAntennaFin = (car != ShowroomCarId.MONZA_RS)
        )

        // Smooth continuous flush-lofted pillars (A-pillar -> roof arch -> fastback C-pillar)
        // zero blunt cylinder tips, zero gaps, hugging every curve of the canopy!
        val s0 = canopyStations[0]
        val s1 = canopyStations[1]
        val s2 = canopyStations[2]
        val s3 = canopyStations[3]
        val s4 = canopyStations[4]
        val s5 = canopyStations[5]
        val s6 = canopyStations[6]
        val s7 = canopyStations[7]
        for (sign in listOf(-1f, 1f)) {
            val spine = listOf(
                Vec3(sign * (s0.third + 0.06f), s0.second - 0.01f, s0.first),
                Vec3(sign * (s1.third + 0.03f), s1.second - 0.025f, s1.first),
                Vec3(sign * (s2.third + 0.005f), s2.second - 0.018f, s2.first),
                Vec3(sign * (s3.third + 0.002f), s3.second - 0.015f, s3.first),
                Vec3(sign * (s4.third + 0.002f), s4.second - 0.015f, s4.first),
                Vec3(sign * (s5.third + 0.006f), s5.second - 0.018f, s5.first),
                Vec3(sign * (s6.third + 0.06f), s6.second - 0.04f, s6.first),
                Vec3(sign * (s7.third + 0.08f), s7.second - 0.02f, s7.first)
            )
            val widths = if (car == ShowroomCarId.TITAN_V8) {
                // Muscular fastback C-pillar widening toward rear haunch (Mustang/Camaro silhouette!)
                listOf(0.056f, 0.048f, 0.044f, 0.040f, 0.042f, 0.062f, 0.115f, 0.105f)
            } else {
                listOf(0.052f, 0.044f, 0.040f, 0.038f, 0.038f, 0.054f, 0.088f, 0.072f)
            }
            val thicks = listOf(0.034f, 0.030f, 0.028f, 0.026f, 0.026f, 0.032f, 0.042f, 0.036f)
            CarDetailAssembly.buildFlushPillar(mb, sign, spine, widths, thicks, paintColor, paintMat)

            // Flush matte-black B-pillar divider separating door glass from rear quarter glass
            val bMidZ = (s3.first + s4.first) * 0.50f - 0.10f
            val bBotX = sign * ((s4.third + 0.14f).coerceAtMost(0.82f))
            val bTopX = sign * (s4.third - 0.008f)
            CarDetailAssembly.buildFlushPillar(
                mb, sign,
                spinePoints = listOf(Vec3(bBotX, 0.74f, bMidZ - 0.03f), Vec3(bTopX, s4.second - 0.015f, bMidZ)),
                widths = listOf(0.038f, 0.032f),
                thicknesses = listOf(0.022f, 0.020f),
                color = darkTrim, material = VertexMaterial.DARK_PLASTIC
            )
        }

        // Single clean windshield wiper blade tucked along the lower cowl
        mb.addStrut(
            Vec3(0.08f, s0.second + 0.008f, s0.first - 0.02f),
            Vec3(-0.18f, (s0.second + s1.second) * 0.49f, (s0.first + s1.first) * 0.49f),
            radius = 0.008f, sides = 4, color = darkTrim, material = VertexMaterial.DARK_PLASTIC
        )
    }
}
