package com.example.showroom.engine.geometry

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.MeshData
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.GarageLightingPreset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class GeneratedGarageMeshes(
    val floor: MeshData,
    val structure: MeshData,
    val emissives: MeshData
)

/**
 * Procedural GRID 2 industrial concrete & steel showroom garage.
 * Built with I-beam columns, corrugated ribbed walls, roof trusses, roller shutter bay door,
 * beveled tool cabinet, stacked lathed racing tires, safety bollards, and hanging LED light bars.
 * Zero raw unit cubes anywhere.
 */
object GarageMeshGenerator {

    fun generate(lighting: GarageLightingPreset): GeneratedGarageMeshes {
        val floor = buildFloorMesh(lighting)
        val structure = buildStructureMesh(lighting)
        val emissives = buildEmissiveMesh(lighting)
        return GeneratedGarageMeshes(floor, structure, emissives)
    }

    /**
     * Semi-translucent polished concrete floor + turntable podium deck so the mirrored car reflection
     * shows crisply beneath it for the signature GRID 2 wet-floor showroom aesthetic.
     */
    private fun buildFloorMesh(lighting: GarageLightingPreset): MeshData {
        val mb = MeshBuilder()
        val floorBase = Color4.fromHex(lighting.floorTintHex, 0.80f)
        val tileAlt = floorBase.brighten(1.12f)
        val podiumTop = Color4.fromHex(lighting.floorTintHex).brighten(1.22f).withAlpha(0.76f)
        val floorMat = VertexMaterial.CONCRETE_GLOSS

        // Main tiled garage floor grid (16m x 18m)
        val tilesX = 8
        val tilesZ = 9
        val tileW = 2.0f
        val startX = -8.0f
        val startZ = -9.0f
        for (ix in 0 until tilesX) {
            for (iz in 0 until tilesZ) {
                val x0 = startX + ix * tileW + 0.01f
                val x1 = x0 + tileW - 0.02f
                val z0 = startZ + iz * tileW + 0.01f
                val z1 = z0 + tileW - 0.02f
                val col = if ((ix + iz) % 2 == 0) floorBase else tileAlt
                mb.addQuad(
                    Vec3(x0, 0f, z1),
                    Vec3(x1, 0f, z1),
                    Vec3(x1, 0f, z0),
                    Vec3(x0, 0f, z0),
                    col, floorMat
                )
            }
        }

        // Translucent octagonal/circular showroom turntable center surface (flush slightly above concrete)
        val segs = 32
        val r = 2.86f
        val center = Vec3(0f, 0.002f, 0f)
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
            mb.addTri(
                center,
                Vec3(cos(a1) * r, 0.002f, sin(a1) * r),
                Vec3(cos(a0) * r, 0.002f, sin(a0) * r),
                podiumTop,
                VertexMaterial(metallic = 0.25f, roughness = 0.22f, emissive = 0f, clearCoat = 0.85f)
            )
        }

        return mb.build()
    }

    private fun buildStructureMesh(lighting: GarageLightingPreset): MeshData {
        val mb = MeshBuilder()
        val wallDark = Color4.fromHex(0x161B24)
        val wallRib = Color4.fromHex(0x1D2430)
        val steelBeam = Color4.fromHex(0x28303D)
        val accentStripe = Color4.fromHex(lighting.ringGlowHex)
        val steelMat = VertexMaterial.STEEL_STRUCT
        val wallMat = VertexMaterial.CONCRETE_MATTE

        val halfW = 7.4f
        val zBack = -7.6f
        val zFront = 8.4f
        val wallH = 5.4f

        // 1. Beveled steel turntable curb ring + floor drainage gratings
        val ringProfile = listOf(
            2.82f to 0.0f,
            2.84f to 0.028f,
            3.02f to 0.028f,
            3.14f to 0.0f
        )
        mb.addLatheY(Vec3.ZERO, ringProfile, 32, Color4.fromHex(0x232934), steelMat)

        // Subtle outer painted safety circle segments
        val hazardSegments = 16
        for (i in 0 until hazardSegments) {
            if (i % 2 == 0) continue
            val aStart = (i.toFloat() / hazardSegments) * (PI * 2.0).toFloat()
            val sweep = (0.72f / hazardSegments) * (PI * 2.0).toFloat()
            mb.addLatheY(
                center = Vec3.ZERO,
                profileRZ = listOf(3.26f to 0.006f, 3.36f to 0.006f),
                segments = 3,
                color = accentStripe.brighten(0.85f),
                material = VertexMaterial.CONCRETE_MATTE,
                startAngle = aStart,
                sweepAngle = sweep,
                closed = false
            )
        }

        // 2. Corrugated ribbed side walls (trapezoidal low-poly steel siding!)
        for (sign in listOf(-1f, 1f)) {
            val wallX = sign * halfW
            val ribCount = 24
            val ribSpacing = (zFront - zBack) / ribCount
            for (i in 0 until ribCount) {
                val z0 = zBack + i * ribSpacing
                val z1 = z0 + ribSpacing
                val inX = wallX - sign * 0.14f
                val za = z0 + ribSpacing * 0.2f
                val zb = z1 - ribSpacing * 0.2f
                if (sign < 0f) {
                    mb.addQuad(Vec3(wallX, 0f, z0), Vec3(wallX, 0f, za), Vec3(wallX, wallH, za), Vec3(wallX, wallH, z0), wallDark, wallMat)
                    mb.addQuad(Vec3(wallX, 0f, za), Vec3(inX, 0f, za + 0.05f), Vec3(inX, wallH, za + 0.05f), Vec3(wallX, wallH, za), wallRib, wallMat)
                    mb.addQuad(Vec3(inX, 0f, za + 0.05f), Vec3(inX, 0f, zb - 0.05f), Vec3(inX, wallH, zb - 0.05f), Vec3(inX, wallH, za + 0.05f), wallRib.brighten(1.06f), wallMat)
                    mb.addQuad(Vec3(inX, 0f, zb - 0.05f), Vec3(wallX, 0f, zb), Vec3(wallX, wallH, zb), Vec3(inX, wallH, zb - 0.05f), wallRib, wallMat)
                    mb.addQuad(Vec3(wallX, 0f, zb), Vec3(wallX, 0f, z1), Vec3(wallX, wallH, z1), Vec3(wallX, wallH, zb), wallDark, wallMat)
                } else {
                    mb.addQuad(Vec3(wallX, 0f, z1), Vec3(wallX, 0f, zb), Vec3(wallX, wallH, zb), Vec3(wallX, wallH, z1), wallDark, wallMat)
                    mb.addQuad(Vec3(wallX, 0f, zb), Vec3(inX, 0f, zb - 0.05f), Vec3(inX, wallH, zb - 0.05f), Vec3(wallX, wallH, zb), wallRib, wallMat)
                    mb.addQuad(Vec3(inX, 0f, zb - 0.05f), Vec3(inX, 0f, za + 0.05f), Vec3(inX, wallH, za + 0.05f), Vec3(inX, wallH, zb - 0.05f), wallRib.brighten(1.06f), wallMat)
                    mb.addQuad(Vec3(inX, 0f, za + 0.05f), Vec3(wallX, 0f, za), Vec3(wallX, wallH, za), Vec3(inX, wallH, za + 0.05f), wallRib, wallMat)
                    mb.addQuad(Vec3(wallX, 0f, za), Vec3(wallX, 0f, z0), Vec3(wallX, wallH, z0), Vec3(wallX, wallH, za), wallDark, wallMat)
                }
            }
            // Horizontal motorsport accent stripe band running cleanly proud of corrugated side ribs (zero z-fighting!)
            mb.addChamferedPrism(
                Vec3(wallX - sign * 0.22f, 1.38f, (zBack + zFront) * 0.5f),
                0.025f, 0.11f, (zFront - zBack) * 0.5f - 0.05f, 0.008f, accentStripe.brighten(0.75f), VertexMaterial.PAINT_TOOL
            )
            // Lower concrete dado curb
            mb.addChamferedPrism(
                Vec3(wallX - sign * 0.22f, 0.26f, (zBack + zFront) * 0.5f),
                0.14f, 0.26f, (zFront - zBack) * 0.5f, 0.03f, Color4.fromHex(0x212732), wallMat
            )
        }

        // 3. Rear feature wall + slatted industrial roller shutter bay door
        mb.addChamferedPrism(Vec3(-5.1f, wallH * 0.5f, zBack), 2.35f, wallH * 0.5f, 0.20f, 0.04f, wallDark, wallMat)
        mb.addChamferedPrism(Vec3(5.1f, wallH * 0.5f, zBack), 2.35f, wallH * 0.5f, 0.20f, 0.04f, wallDark, wallMat)
        mb.addChamferedPrism(Vec3(0f, 4.45f, zBack), 2.85f, 0.95f, 0.22f, 0.04f, wallDark, wallMat)
        // Roller shutter horizontal slats
        for (i in 0 until 15) {
            val y = 0.14f + i * 0.23f
            val col = if (i % 2 == 0) Color4.fromHex(0x202733) else Color4.fromHex(0x27303E)
            mb.addChamferedPrism(Vec3(0f, y, zBack - 0.14f), 2.74f, 0.105f, 0.06f, 0.02f, col, steelMat)
        }
        // Shutter hood casing above bay door
        mb.addChamferedPrism(Vec3(0f, 3.62f, zBack + 0.16f), 2.95f, 0.24f, 0.26f, 0.06f, Color4.fromHex(0x1B212C), steelMat)

        // Front wall (encloses the 360° orbit so camera never sees void!)
        mb.addChamferedPrism(Vec3(0f, wallH * 0.5f, zFront), halfW + 0.2f, wallH * 0.5f, 0.20f, 0.04f, Color4.fromHex(0x13171F), wallMat)
        mb.addChamferedPrism(Vec3(0f, 1.38f, zFront - 0.245f), halfW - 0.15f, 0.10f, 0.024f, 0.008f, accentStripe.brighten(0.75f), VertexMaterial.PAINT_TOOL)

        // Ceiling dark deck
        mb.addQuad(
            Vec3(-halfW, wallH, zBack),
            Vec3(halfW, wallH, zBack),
            Vec3(halfW, wallH, zFront),
            Vec3(-halfW, wallH, zFront),
            Color4.fromHex(0x0E1219), wallMat
        )

        // 4. Flanged Steel I-Beam Columns & Overhead Pitched Trusses
        val bayZs = listOf(-6.2f, -2.4f, 1.4f, 5.2f)
        for (bz in bayZs) {
            for (sign in listOf(-1f, 1f)) {
                val colX = sign * (halfW - 0.34f)
                // Base gusset plate
                mb.addChamferedPrism(Vec3(colX, 0.05f, bz), 0.32f, 0.05f, 0.32f, 0.02f, Color4.fromHex(0x343E4E), steelMat)
                // Flanged I-beam upright
                mb.addIBeam(
                    start = Vec3(colX, 0.10f, bz),
                    end = Vec3(colX, wallH, bz),
                    width = 0.30f, depth = 0.34f, flangeThickness = 0.05f, webThickness = 0.06f,
                    color = steelBeam, material = steelMat
                )
                // Angled knee-brace gusset strut supporting roof truss
                mb.addStrut(
                    Vec3(colX, 3.65f, bz),
                    Vec3(colX - sign * 1.45f, 4.95f, bz),
                    radius = 0.075f, sides = 6, color = steelBeam.brighten(1.12f), material = steelMat
                )
            }
            // Horizontal steel roof truss chord
            mb.addIBeam(
                start = Vec3(-(halfW - 0.34f), 4.95f, bz),
                end = Vec3(halfW - 0.34f, 4.95f, bz),
                width = 0.22f, depth = 0.28f, flangeThickness = 0.04f, webThickness = 0.05f,
                color = steelBeam, material = steelMat
            )
            // Diagonal lattice truss webbing
            for (i in -3..2) {
                val x0 = i * 2.0f
                val x1 = x0 + 2.0f
                mb.addStrut(Vec3(x0, 4.95f, bz), Vec3(x0 + 1.0f, 5.38f, bz), 0.04f, 4, steelBeam.brighten(1.1f), steelMat)
                mb.addStrut(Vec3(x0 + 1.0f, 5.38f, bz), Vec3(x1, 4.95f, bz), 0.04f, 4, steelBeam.brighten(1.1f), steelMat)
            }
        }

        // 5. Overhead Hanging Light Bar Housings (4 dramatic studio softbox strips)
        val rigPositions = listOf(
            Vec3(-2.1f, 3.85f, 0.2f),
            Vec3(2.1f, 3.85f, 0.2f),
            Vec3(0f, 4.10f, -2.5f),
            Vec3(0f, 4.10f, 2.8f)
        )
        for ((idx, pos) in rigPositions.withIndex()) {
            val isSide = idx < 2
            val hx = if (isSide) 0.18f else 2.25f
            val hz = if (isSide) 2.35f else 0.18f
            val rotZ = when (idx) {
                0 -> -0.32f
                1 -> 0.32f
                else -> 0f
            }
            mb.addChamferedPrism(pos, hx, 0.055f, hz, 0.02f, Color4.fromHex(0x1D232E), steelMat, rotZ = rotZ)
            // Suspension cable struts up to ceiling truss
            if (isSide) {
                mb.addStrut(pos + Vec3(0f, 0.05f, -1.8f), pos + Vec3(0f, 1.35f, -1.8f), 0.018f, 4, steelBeam, steelMat)
                mb.addStrut(pos + Vec3(0f, 0.05f, 1.8f), pos + Vec3(0f, 1.35f, 1.8f), 0.018f, 4, steelBeam, steelMat)
            } else {
                mb.addStrut(pos + Vec3(-1.7f, 0.05f, 0f), pos + Vec3(-1.7f, 1.15f, 0f), 0.018f, 4, steelBeam, steelMat)
                mb.addStrut(pos + Vec3(1.7f, 0.05f, 0f), pos + Vec3(1.7f, 1.15f, 0f), 0.018f, 4, steelBeam, steelMat)
            }
        }

        // 6. Authentic Garage Props (Rolling Tool Cabinet, Tire Rack + Stacked Slicks, Bollards)
        buildToolCabinet(mb, Vec3(4.95f, 0f, -5.2f), rotY = -0.38f, accentStripe)
        buildTireRack(mb, Vec3(-5.1f, 0f, -5.3f), rotY = 0.42f, accentStripe)
        buildTireStack(mb, Vec3(-5.6f, 0f, -2.1f))
        buildTireStack(mb, Vec3(-6.1f, 0f, -1.2f), count = 3)
        buildSafetyBollard(mb, Vec3(-3.35f, 0f, -6.5f), accentStripe)
        buildSafetyBollard(mb, Vec3(3.35f, 0f, -6.5f), accentStripe)

        // 7. Hanging angled spotlight cans targeting the center turntable
        val spotCoords = listOf(
            Vec3(-3.6f, 4.45f, 2.2f),
            Vec3(3.6f, 4.45f, 2.2f),
            Vec3(-3.6f, 4.45f, -2.8f),
            Vec3(3.6f, 4.45f, -2.8f)
        )
        for (sp in spotCoords) {
            mb.addStrut(sp + Vec3(0f, 0.55f, 0f), sp, 0.025f, 6, steelBeam, steelMat)
            mb.addLatheY(
                center = sp,
                profileRZ = listOf(0.06f to 0.14f, 0.12f to 0.06f, 0.16f to -0.14f, 0.14f to -0.14f),
                segments = 10,
                color = Color4.fromHex(0x1E242E),
                material = steelMat,
                capTop = true
            )
        }

        return mb.build()
    }

    private fun buildToolCabinet(mb: MeshBuilder, origin: Vec3, rotY: Float, accent: Color4) {
        val red = Color4.fromHex(0xB8232E)
        val dark = Color4.fromHex(0x181D25)
        val chrome = Color4.fromHex(0xC5CFD9)
        fun p(local: Vec3): Vec3 = local.rotateY(rotY) + origin

        // 4 caster wheels
        for (cx in listOf(-0.65f, 0.65f)) {
            for (cz in listOf(-0.26f, 0.26f)) {
                mb.addChamferedPrism(p(Vec3(cx, 0.06f, cz)), 0.04f, 0.06f, 0.055f, 0.015f, dark, VertexMaterial.MATTE_RUBBER, rotY = rotY)
            }
        }
        // Main beveled cabinet chest
        mb.addChamferedPrism(p(Vec3(0f, 0.62f, 0f)), 0.80f, 0.50f, 0.34f, 0.03f, red, VertexMaterial.PAINT_TOOL, rotY = rotY)
        // Black worktop mat with raised edge lip
        mb.addChamferedPrism(p(Vec3(0f, 1.14f, 0f)), 0.83f, 0.03f, 0.36f, 0.012f, dark, VertexMaterial.DARK_PLASTIC, rotY = rotY)
        // 5 drawer faces + brushed aluminum pull handles
        for (i in 0 until 5) {
            val y = 0.26f + i * 0.185f
            mb.addChamferedPrism(p(Vec3(0f, y, 0.34f)), 0.72f, 0.072f, 0.020f, 0.008f, red.brighten(0.92f), VertexMaterial.PAINT_TOOL, rotY = rotY)
            mb.addChamferedPrism(p(Vec3(0f, y + 0.025f, 0.368f)), 0.62f, 0.014f, 0.014f, 0.005f, chrome, VertexMaterial.CHROME, rotY = rotY)
        }
        // Side tool handle bar
        mb.addStrut(p(Vec3(0.84f, 0.96f, -0.22f)), p(Vec3(0.84f, 0.96f, 0.22f)), 0.02f, 6, accent, VertexMaterial.CHROME)
    }

    private fun buildTireRack(mb: MeshBuilder, origin: Vec3, rotY: Float, accent: Color4) {
        val steel = Color4.fromHex(0x2F3847)
        val tireCol = Color4.fromHex(0x14171D)
        fun p(local: Vec3): Vec3 = local.rotateY(rotY) + origin

        // Vertical corner steel posts
        for (x in listOf(-1.05f, 1.05f)) {
            for (z in listOf(-0.34f, 0.34f)) {
                mb.addStrut(p(Vec3(x, 0f, z)), p(Vec3(x, 2.05f, z)), 0.038f, 6, steel, VertexMaterial.STEEL_STRUCT)
            }
        }
        // Shelf horizontal bars
        for (y in listOf(0.55f, 1.48f)) {
            for (z in listOf(-0.34f, 0.34f)) {
                mb.addStrut(p(Vec3(-1.05f, y, z)), p(Vec3(1.05f, y, z)), 0.032f, 6, accent.brighten(0.75f), VertexMaterial.STEEL_STRUCT)
            }
        }
        // 5 upright lathed racing slick tires stored on each rack tier
        for (tierY in listOf(0.92f, 1.85f)) {
            for (i in 0 until 5) {
                val tx = -0.78f + i * 0.39f
                val localCenter = Vec3(tx, tierY, 0f)
                val tireWorld = p(localCenter)
                val tireProfile = listOf(
                    0.22f to -0.145f,
                    0.35f to -0.16f,
                    0.37f to -0.11f,
                    0.37f to 0.11f,
                    0.35f to 0.16f,
                    0.22f to 0.145f
                )
                mb.addLatheX(tireWorld, tireProfile, 14, tireCol, VertexMaterial.MATTE_RUBBER)
            }
        }
    }

    private fun buildTireStack(mb: MeshBuilder, origin: Vec3, count: Int = 4) {
        val tireCol = Color4.fromHex(0x13161C)
        val tireProfile = listOf(
            0.22f to 0.0f,
            0.35f to 0.0f,
            0.37f to 0.05f,
            0.37f to 0.25f,
            0.35f to 0.30f,
            0.22f to 0.30f
        )
        for (i in 0 until count) {
            val jitter = Vec3(if (i % 2 == 0) 0f else 0.03f, i * 0.305f, if (i % 2 == 0) 0.02f else -0.02f)
            mb.addLatheY(origin + jitter, tireProfile, 14, tireCol, VertexMaterial.MATTE_RUBBER)
        }
    }

    private fun buildSafetyBollard(mb: MeshBuilder, origin: Vec3, accent: Color4) {
        val body = Color4.fromHex(0x28303E)
        val profile = listOf(
            0.14f to 0.0f,
            0.14f to 0.08f,
            0.095f to 0.10f,
            0.090f to 0.72f,
            0.070f to 0.84f,
            0.001f to 0.87f
        )
        mb.addLatheY(origin, profile, 10, body, VertexMaterial.STEEL_STRUCT, capTop = true)
        mb.addLatheY(origin + Vec3(0f, 0.56f, 0f), listOf(0.094f to 0f, 0.094f to 0.11f), 10, accent, VertexMaterial.EMISSIVE_SOFT)
    }

    /**
     * Separate emissive geometry pass for glowing overhead LED tubes, turntable halo ring,
     * and rear architectural wall light pylons.
     */
    private fun buildEmissiveMesh(lighting: GarageLightingPreset): MeshData {
        val mb = MeshBuilder()
        val tubeCol = Color4.fromHex(lighting.tubeColorHex)
        val glowCol = Color4.fromHex(lighting.ringGlowHex)
        val tubeMat = VertexMaterial.EMISSIVE_STRONG
        val softMat = VertexMaterial.EMISSIVE_SOFT

        // 1. Glowing LED ring recessed into the turntable podium edge
        mb.addLatheY(
            center = Vec3.ZERO,
            profileRZ = listOf(2.85f to 0.030f, 2.93f to 0.030f, 2.93f to 0.006f),
            segments = 36,
            color = glowCol,
            material = tubeMat
        )

        // 2. Overhead hanging linear LED tube panels matching rig housings
        val rigPositions = listOf(
            Triple(Vec3(-2.1f, 3.79f, 0.2f), true, -0.32f),
            Triple(Vec3(2.1f, 3.79f, 0.2f), true, 0.32f),
            Triple(Vec3(0f, 4.04f, -2.5f), false, 0f),
            Triple(Vec3(0f, 4.04f, 2.8f), false, 0f)
        )
        for ((pos, isSide, rotZ) in rigPositions) {
            val hx = if (isSide) 0.11f else 2.12f
            val hz = if (isSide) 2.22f else 0.11f
            mb.addChamferedPrism(pos, hx, 0.020f, hz, 0.006f, tubeCol, tubeMat, rotZ = rotZ)
        }

        // 3. Vertical accent LED light pylons flanking the rear roller shutter bay door
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * 3.12f, 1.85f, -7.42f), 0.048f, 1.65f, 0.035f, 0.01f, glowCol, softMat)
            // Side wall bay marker strips
            for (bz in listOf(-4.3f, -0.5f, 3.3f)) {
                mb.addChamferedPrism(Vec3(sign * 7.22f, 2.65f, bz), 0.03f, 0.04f, 0.75f, 0.008f, tubeCol.brighten(0.9f), softMat)
            }
        }
        // Horizontal glowing header bar above shutter door
        mb.addChamferedPrism(Vec3(0f, 3.92f, -7.36f), 2.85f, 0.045f, 0.03f, 0.01f, glowCol, tubeMat)

        return mb.build()
    }
}
