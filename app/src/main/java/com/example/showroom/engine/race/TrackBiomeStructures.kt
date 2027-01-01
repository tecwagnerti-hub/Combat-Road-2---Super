package com.example.showroom.engine.race

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.TrackBiome
import kotlin.math.atan2

/**
 * Distinct architectural builders per country/biome matching the NanoBanana visual references:
 * Austin, Catalunya, Sepang, Shanghai, Monte Carlo, Monza, Suzuka, and Silverstone Metro.
 */
internal object TrackBiomeStructures {

    private const val VALLEY_Y = -2.0f

    private fun addRoofSupportColumns(
        mb: MeshBuilder,
        p: (Vec3) -> Vec3,
        xBack: Float,
        roofHeight: Float,
        col: Color4,
        halfLen: Float = 17.0f
    ) {
        val zPositions = listOf(-halfLen, -halfLen * 0.5f, 0f, halfLen * 0.5f, halfLen)
        for (z in zPositions) {
            mb.addIBeam(
                p(Vec3(xBack, -1.5f, z)),
                p(Vec3(xBack, roofHeight, z)),
                0.56f, 0.56f, 0.10f, 0.12f,
                col, VertexMaterial.STEEL_STRUCT
            )
            // Cantilever roof truss diagonal strut
            mb.addStrut(
                p(Vec3(xBack, roofHeight - 2.6f, z)),
                p(Vec3(xBack + 4.4f, roofHeight - 0.3f, z)),
                radius = 0.14f, sides = 6, color = col, material = VertexMaterial.STEEL_STRUCT
            )
        }
        // Horizontal longitudinal bracing beam + glass VIP press box fascia band
        mb.addStrut(
            p(Vec3(xBack, roofHeight - 1.2f, -halfLen)),
            p(Vec3(xBack, roofHeight - 1.2f, halfLen)),
            radius = 0.18f, sides = 6, color = col, material = VertexMaterial.STEEL_STRUCT
        )
        mb.addChamferedPrism(
            p(Vec3(xBack + 1.2f, roofHeight - 2.2f, 0f)),
            1.1f, 0.85f, halfLen * 0.78f, 0.12f,
            Color4.fromHex(0x16293F), VertexMaterial.GLASS
        )
    }

    fun buildGrandstand(
        mb: MeshBuilder,
        mbEm: MeshBuilder,
        origin: Vec3,
        rotY: Float,
        accent: Color4,
        biome: TrackBiome,
        mbShadows: MeshBuilder = mb
    ) {
        fun p(local: Vec3): Vec3 = local.rotateY(rotY) + origin
        val baseBottomY = minOf(origin.y, VALLEY_Y) - 6.0f
        val baseH = (origin.y - baseBottomY).coerceAtLeast(8.0f)
        val matte = VertexMaterial.CONCRETE_MATTE
        val steel = VertexMaterial.STEEL_STRUCT
        val paint = VertexMaterial.PAINT_TOOL
        val em = VertexMaterial.EMISSIVE_STRONG

        // Lightweight baked unlit ground AO/shadow apron (1 quad, zero runtime cost!)
        val shCol = Color4(0.02f, 0.03f, 0.05f, 0.58f)
        val shMat = VertexMaterial(0f, 1.0f, emissive = -1.0f, clearCoat = 0f)
        val shY = 0.14f
        mbShadows.addQuad(
            p(Vec3(-14.5f, shY, -25.0f)),
            p(Vec3(7.5f, shY, -25.0f)),
            p(Vec3(7.5f, shY, 25.0f)),
            p(Vec3(-14.5f, shY, 25.0f)),
            shCol, shMat
        )

        when (biome) {
            TrackBiome.TROPICAL_JUNGLE -> {
                // Sepang iconic white sweeping twin-wing cantilevered grandstand with grounded columns!
                val white = Color4.fromHex(0xF1F5F9)
                val deck = Color4.fromHex(0x2E3B46)
                val colSteel = Color4.fromHex(0x334155)
                mb.addChamferedPrism(p(Vec3(-4.6f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 21f, 0.2f, deck, matte, rotY = rotY)
                for (t in 0 until 5) {
                    mb.addChamferedPrism(p(Vec3(-(t * 2.0f), 0.7f + t * 1.25f, 0f)), 1.5f, 0.65f + t * 0.3f, 20f, 0.14f, if (t % 2 == 0) Color4.fromHex(0x10B981) else deck, matte, rotY = rotY)
                }
                addRoofSupportColumns(mb, ::p, -8.8f, 12.2f, colSteel, 18.5f)
                addRoofSupportColumns(mb, ::p, -4.6f, 11.2f, colSteel, 18.5f)
                mb.addChamferedPrism(p(Vec3(-3.0f, 11.4f, 0f)), 8.2f, 0.42f, 22.5f, 0.22f, white, paint, rotZ = 0.20f, rotY = rotY)
                mb.addChamferedPrism(p(Vec3(-9.5f, 12.6f, 0f)), 4.6f, 0.35f, 22.0f, 0.18f, white, paint, rotZ = -0.18f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(4.5f, 12.8f, 0f)), 0.18f, 0.24f, 22.0f, 0.04f, Color4.fromHex(0x10B981), em, rotY = rotY)
            }
            TrackBiome.MODERN_SHANGHAI -> {
                // Shanghai futuristic tiered grandstand with crisp red lotus ribs and solid steel columns
                val shell = Color4.fromHex(0xE2E8F0)
                val dark = Color4.fromHex(0x1E293B)
                val crimson = Color4.fromHex(0xDC2626)
                mb.addChamferedPrism(p(Vec3(-4.5f, -baseH * 0.5f, 0f)), 6.0f, baseH * 0.5f, 20.5f, 0.25f, dark, matte, rotY = rotY)
                for (t in 0 until 6) {
                    mb.addChamferedPrism(p(Vec3(-(t * 1.75f), 0.7f + t * 1.3f, 0f)), 1.35f, 0.7f + t * 0.3f, 19.5f, 0.12f, if (t % 2 == 0) shell else crimson, matte, rotY = rotY)
                }
                addRoofSupportColumns(mb, ::p, -9.2f, 12.8f, dark, 18.0f)
                mb.addChamferedPrism(p(Vec3(-4.6f, 12.2f, 0f)), 7.2f, 0.48f, 21.8f, 0.25f, shell, steel, rotZ = -0.12f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(2.2f, 11.4f, 0f)), 0.22f, 0.28f, 21.5f, 0.04f, crimson, em, rotY = rotY)
            }
            TrackBiome.MONACO_HARBOR -> {
                // Monaco coastal stepped white/terracotta VIP terrace stand with steel roof columns
                val ivory = Color4.fromHex(0xF5EFE6)
                val azure = Color4.fromHex(0x1D6FB8)
                val roof = Color4.fromHex(0xB85C3E)
                val colTone = Color4.fromHex(0x64748B)
                mb.addChamferedPrism(p(Vec3(-4.0f, -baseH * 0.5f, 0f)), 5.4f, baseH * 0.5f, 17.5f, 0.2f, ivory, matte, rotY = rotY)
                for (t in 0 until 4) {
                    mb.addChamferedPrism(p(Vec3(-(t * 2.1f), 0.8f + t * 1.45f, 0f)), 1.4f, 0.7f, 17.0f, 0.12f, if (t % 2 == 0) ivory else azure, matte, rotY = rotY)
                }
                addRoofSupportColumns(mb, ::p, -7.8f, 9.2f, colTone, 15.2f)
                mb.addChamferedPrism(p(Vec3(-3.6f, 8.8f, 0f)), 5.4f, 0.38f, 18.0f, 0.14f, roof, matte, rotZ = -0.10f, rotY = rotY)
            }
            TrackBiome.MONZA_ROYAL_PARK -> {
                // Monza classic Italian brick-and-concrete tribune with green/white/red stripes & columns
                val brick = Color4.fromHex(0x8C3B2B)
                val stone = Color4.fromHex(0xC9C2B6)
                val green = Color4.fromHex(0x0F8A43)
                val red = Color4.fromHex(0xDC2626)
                mb.addChamferedPrism(p(Vec3(-4.4f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 20.5f, 0.2f, brick, matte, rotY = rotY)
                for (t in 0 until 5) {
                    val col = when (t % 3) { 0 -> green; 1 -> stone; else -> red }
                    mb.addChamferedPrism(p(Vec3(-(t * 1.9f), 0.7f + t * 1.35f, 0f)), 1.4f, 0.65f + t * 0.35f, 19.8f, 0.14f, col, matte, rotY = rotY)
                }
                addRoofSupportColumns(mb, ::p, -8.8f, 10.6f, brick, 17.8f)
                mb.addChamferedPrism(p(Vec3(-4.4f, 10.6f, 0f)), 6.4f, 0.4f, 21.0f, 0.12f, stone, matte, rotY = rotY)
            }
            TrackBiome.SUZUKA_JAPAN -> {
                // Suzuka tiered Japanese stand with sloped charcoal roof & grounded steel columns
                val darkWood = Color4.fromHex(0x2E3440)
                val plaster = Color4.fromHex(0xE8E4DF)
                val roof = Color4.fromHex(0x202733)
                mb.addChamferedPrism(p(Vec3(-4.5f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 19.5f, 0.2f, darkWood, matte, rotY = rotY)
                for (t in 0 until 5) {
                    mb.addChamferedPrism(p(Vec3(-(t * 1.9f), 0.7f + t * 1.35f, 0f)), 1.45f, 0.65f + t * 0.35f, 18.8f, 0.12f, if (t % 2 == 0) plaster else Color4.fromHex(0xE63946), matte, rotY = rotY)
                }
                addRoofSupportColumns(mb, ::p, -8.8f, 11.4f, roof, 17.0f)
                mb.addChamferedPrism(p(Vec3(-4.4f, 10.8f, 0f)), 6.8f, 0.42f, 20.5f, 0.14f, roof, steel, rotZ = -0.18f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(1.8f, 9.6f, 0f)), 0.18f, 0.24f, 19.8f, 0.04f, Color4.fromHex(0xFF7B54), em, rotY = rotY)
            }
            TrackBiome.SILVERSTONE_METRO -> {
                // Futuristic neon-lit glass skybox tribune with steel roof columns
                val glass = Color4.fromHex(0x10223D)
                val frame = Color4.fromHex(0x22334F)
                mb.addChamferedPrism(p(Vec3(-4.6f, -baseH * 0.5f, 0f)), 6.0f, baseH * 0.5f, 20.5f, 0.3f, frame, steel, rotY = rotY)
                mb.addChamferedPrism(p(Vec3(-4.2f, 4.4f, 0f)), 5.2f, 4.2f, 19.8f, 0.28f, glass, VertexMaterial.GLASS, rotY = rotY)
                addRoofSupportColumns(mb, ::p, -9.0f, 10.8f, frame, 18.0f)
                mb.addChamferedPrism(p(Vec3(-4.2f, 10.2f, 0f)), 6.8f, 0.45f, 21.4f, 0.18f, frame, steel, rotZ = -0.12f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(2.2f, 9.6f, 0f)), 0.20f, 0.25f, 21.0f, 0.04f, Color4.fromHex(0x00E5FF), em, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(1.2f, 5.2f, 0f)), 0.16f, 0.18f, 19.8f, 0.02f, Color4.fromHex(0xFF5E1A), em, rotY = rotY)
            }
            TrackBiome.MEDITERRANEAN -> {
                // Catalunya warm sandstone base, curved dark canopy & red/yellow stripes with columns
                val sand = Color4.fromHex(0xC9B496)
                val yellow = Color4.fromHex(0xEAB308)
                val red = Color4.fromHex(0xDC2626)
                val roof = Color4.fromHex(0x2A323F)
                mb.addChamferedPrism(p(Vec3(-4.4f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 19.5f, 0.2f, sand, matte, rotY = rotY)
                for (t in 0 until 5) {
                    mb.addChamferedPrism(p(Vec3(-(t * 1.9f), 0.7f + t * 1.35f, 0f)), 1.4f, 0.65f + t * 0.35f, 18.8f, 0.14f, if (t % 2 == 0) red else yellow, matte, rotY = rotY)
                }
                addRoofSupportColumns(mb, ::p, -8.8f, 11.2f, roof, 17.0f)
                mb.addChamferedPrism(p(Vec3(-4.3f, 10.6f, 0f)), 6.6f, 0.38f, 20.4f, 0.14f, roof, steel, rotZ = -0.15f, rotY = rotY)
            }
            TrackBiome.TEXAS_HILLS -> {
                // Austin modern Texas limestone & crimson shade-sail grandstand with steel columns
                val lime = Color4.fromHex(0xC7B69B)
                val steelDark = Color4.fromHex(0x262B33)
                val texRed = Color4.fromHex(0xC8242C)
                mb.addChamferedPrism(p(Vec3(-4.4f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 19.5f, 0.2f, lime, matte, rotY = rotY)
                for (t in 0 until 5) {
                    mb.addChamferedPrism(p(Vec3(-(t * 1.9f), 0.7f + t * 1.35f, 0f)), 1.4f, 0.65f + t * 0.35f, 18.8f, 0.14f, if (t % 2 == 0) steelDark else Color4.fromHex(0xF1F5F9), matte, rotY = rotY)
                }
                addRoofSupportColumns(mb, ::p, -8.8f, 11.4f, steelDark, 17.0f)
                mb.addChamferedPrism(p(Vec3(-4.2f, 10.8f, 0f)), 6.4f, 0.32f, 20.0f, 0.12f, Color4.fromHex(0xF5EFE6), paint, rotZ = -0.16f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(1.8f, 9.8f, 0f)), 0.16f, 0.24f, 19.5f, 0.04f, texRed, em, rotY = rotY)
            }
            TrackBiome.INTERLAGOS_SP -> {
                // Interlagos São Paulo iconic Setor A/B concrete grandstands in green, yellow & white!
                val concrete = Color4.fromHex(0xCFD6DE)
                val brasilGreen = Color4.fromHex(0x0B8A3E)
                val brasilYellow = Color4.fromHex(0xFACC15)
                val canopy = Color4.fromHex(0x1E293B)
                mb.addChamferedPrism(p(Vec3(-4.5f, -baseH * 0.5f, 0f)), 6.0f, baseH * 0.5f, 20.2f, 0.2f, concrete, matte, rotY = rotY)
                for (t in 0 until 6) {
                    val col = when (t % 3) { 0 -> brasilGreen; 1 -> brasilYellow; else -> Color4.fromHex(0xF8FAFC) }
                    mb.addChamferedPrism(p(Vec3(-(t * 1.78f), 0.7f + t * 1.28f, 0f)), 1.4f, 0.65f + t * 0.32f, 19.6f, 0.14f, col, matte, rotY = rotY)
                }
                addRoofSupportColumns(mb, ::p, -9.2f, 11.8f, canopy, 18.0f)
                mb.addChamferedPrism(p(Vec3(-4.4f, 11.2f, 0f)), 6.8f, 0.42f, 21.0f, 0.14f, canopy, steel, rotZ = -0.14f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(2.0f, 10.2f, 0f)), 0.18f, 0.24f, 20.2f, 0.04f, brasilYellow, em, rotY = rotY)
            }
            TrackBiome.INDUSTRIAL_DOCKS -> {
                // Industrial steel corrugated port tribune with hazard amber safety strip & floodlit canopy
                val steelWall = Color4.fromHex(0x36414E)
                val rustAccent = Color4.fromHex(0x8C3D2B)
                val hazardAmber = Color4.fromHex(0xF59E0B)
                val roof = Color4.fromHex(0x222933)
                mb.addChamferedPrism(p(Vec3(-4.5f, -baseH * 0.5f, 0f)), 6.0f, baseH * 0.5f, 20.5f, 0.2f, steelWall, matte, rotY = rotY)
                for (t in 0 until 5) {
                    mb.addChamferedPrism(p(Vec3(-(t * 1.9f), 0.7f + t * 1.35f, 0f)), 1.4f, 0.65f + t * 0.3f, 19.6f, 0.12f, if (t % 2 == 0) steelWall else rustAccent, steel, rotY = rotY)
                }
                addRoofSupportColumns(mb, ::p, -9.0f, 11.6f, roof, 18.0f)
                mb.addChamferedPrism(p(Vec3(-4.2f, 11.4f, 0f)), 6.8f, 0.40f, 21.2f, 0.14f, roof, steel, rotZ = -0.10f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(2.1f, 10.6f, 0f)), 0.18f, 0.24f, 20.5f, 0.04f, hazardAmber, em, rotY = rotY)
            }
        }
    }

    fun buildPitGarageBuilding(
        mb: MeshBuilder,
        mbEm: MeshBuilder,
        origin: Vec3,
        rotY: Float,
        accent: Color4,
        biome: TrackBiome,
        mbShadows: MeshBuilder = mb
    ) {
        fun p(local: Vec3): Vec3 = local.rotateY(rotY) + origin
        val baseBottomY = minOf(origin.y, VALLEY_Y) - 6.0f
        val baseH = (origin.y - baseBottomY).coerceAtLeast(8.0f)
        val wallHex = when (biome) {
            TrackBiome.MONZA_ROYAL_PARK -> 0x9C4432L
            TrackBiome.MONACO_HARBOR -> 0xF2EAE0L
            TrackBiome.TEXAS_HILLS -> 0xC9B99FL
            TrackBiome.MEDITERRANEAN -> 0xD2BFA3L
            TrackBiome.MODERN_SHANGHAI -> 0xDDE5EFL
            TrackBiome.TROPICAL_JUNGLE -> 0xE6ECEFL
            TrackBiome.SUZUKA_JAPAN -> 0x3A404CL
            TrackBiome.SILVERSTONE_METRO -> 0x162238L
            TrackBiome.INTERLAGOS_SP -> 0xE2E8F0L
            TrackBiome.INDUSTRIAL_DOCKS -> 0x47525EL
        }
        val body = Color4.fromHex(wallHex)
        val trim = when (biome) {
            TrackBiome.SILVERSTONE_METRO -> Color4.fromHex(0x00E5FF)
            TrackBiome.INTERLAGOS_SP -> Color4.fromHex(0x0B8A3E)
            TrackBiome.INDUSTRIAL_DOCKS -> Color4.fromHex(0xF59E0B)
            else -> Color4.fromHex(0x364152)
        }
        val glass = if (biome == TrackBiome.SILVERSTONE_METRO) Color4.fromHex(0x0D3554) else Color4.fromHex(0x1E3A54)
        val shCol = Color4(0.02f, 0.03f, 0.05f, 0.56f)
        val shMat = VertexMaterial(0f, 1.0f, emissive = -1.0f, clearCoat = 0f)
        mbShadows.addQuad(
            p(Vec3(-3.2f, 0.12f, -22.5f)),
            p(Vec3(12.2f, 0.12f, -22.5f)),
            p(Vec3(12.2f, 0.12f, 22.5f)),
            p(Vec3(-3.2f, 0.12f, 22.5f)),
            shCol, shMat
        )
        mb.addChamferedPrism(p(Vec3(5.0f, -baseH * 0.5f, 0f)), 5.2f, baseH * 0.5f, 19.8f, 0.2f, body, VertexMaterial.CONCRETE_MATTE, rotY = rotY)
        mb.addChamferedPrism(p(Vec3(5.0f, 3.2f, 0f)), 5.0f, 3.2f, 19.5f, 0.25f, body, VertexMaterial.CONCRETE_MATTE, rotY = rotY)
        mb.addChamferedPrism(p(Vec3(5.6f, 7.6f, 0f)), 4.4f, 1.3f, 18.5f, 0.2f, glass, VertexMaterial.GLASS, rotY = rotY)
        mb.addChamferedPrism(p(Vec3(4.5f, 9.15f, 0f)), 6.2f, 0.35f, 20.5f, 0.1f, trim, VertexMaterial.STEEL_STRUCT, rotY = rotY)
        mbEm.addChamferedPrism(p(Vec3(-1.6f, 9.15f, 0f)), 0.18f, 0.26f, 20.2f, 0.04f, accent, VertexMaterial.EMISSIVE_STRONG, rotY = rotY)
    }

    fun buildStartGantry(
        mbProps: MeshBuilder,
        mbEmissives: MeshBuilder,
        gs: TrackSample,
        accentCol: Color4,
        biome: TrackBiome,
        mbShadows: MeshBuilder = mbProps
    ) {
        val span = gs.halfWidth + 6.4f
        val leftBase = gs.position - gs.right * span
        val rightBase = gs.position + gs.right * span
        val gantryH = if (biome == TrackBiome.SILVERSTONE_METRO) 10.6f else 9.4f
        val yaw = atan2(gs.forward.x, gs.forward.z)
        val pillarCol = when (biome) {
            TrackBiome.MONZA_ROYAL_PARK -> Color4.fromHex(0x8C3B2B)
            TrackBiome.MODERN_SHANGHAI -> Color4.fromHex(0xE2E8F0)
            TrackBiome.SILVERSTONE_METRO -> Color4.fromHex(0x1D2D49)
            TrackBiome.INTERLAGOS_SP -> Color4.fromHex(0x0B8A3E)
            TrackBiome.INDUSTRIAL_DOCKS -> Color4.fromHex(0x374151)
            else -> Color4.fromHex(0x2D3746)
        }
        val beamCol = when (biome) {
            TrackBiome.TROPICAL_JUNGLE -> Color4.fromHex(0xF1F5F9)
            TrackBiome.MODERN_SHANGHAI -> Color4.fromHex(0xDC2626)
            TrackBiome.TEXAS_HILLS -> Color4.fromHex(0xC8242C)
            TrackBiome.SUZUKA_JAPAN -> Color4.fromHex(0x262C38)
            TrackBiome.INTERLAGOS_SP -> Color4.fromHex(0x0B8A3E)
            TrackBiome.INDUSTRIAL_DOCKS -> Color4.fromHex(0xB45309)
            else -> Color4.fromHex(0x171D26)
        }

        val footY = minOf(gs.position.y, VALLEY_Y) - 4.0f
        for (base in listOf(leftBase, rightBase)) {
            mbProps.addIBeam(Vec3(base.x, footY, base.z), base + Vec3(0f, gantryH, 0f), 0.72f, 0.72f, 0.12f, 0.14f, pillarCol, VertexMaterial.STEEL_STRUCT)
            mbProps.addChamferedPrism(base + Vec3(0f, 0.45f, 0f), 0.96f, 0.45f, 0.96f, 0.12f, pillarCol, VertexMaterial.CONCRETE_MATTE)
            // Gusset shoulder brace into gantry crossbeam
            mbProps.addChamferedPrism(base + Vec3(0f, gantryH - 1.35f, 0f), 0.82f, 0.72f, 1.08f, 0.14f, pillarCol, VertexMaterial.STEEL_STRUCT, rotY = yaw)
        }
        mbProps.addIBeam(leftBase + Vec3(0f, gantryH - 0.6f, 0f), rightBase + Vec3(0f, gantryH - 0.6f, 0f), 0.9f, 1.3f, 0.16f, 0.18f, pillarCol, VertexMaterial.STEEL_STRUCT)
        mbProps.addChamferedPrism(gs.position + Vec3(0f, gantryH + 0.25f, 0f), span + 0.8f, 0.78f, 1.25f, 0.18f, beamCol, VertexMaterial.STEEL_STRUCT, rotY = yaw)
        // Upper architectural crest rail & twin 5-light F1 starting gantry pods
        mbProps.addChamferedPrism(gs.position + Vec3(0f, gantryH + 1.15f, 0f), span + 1.0f, 0.18f, 0.90f, 0.08f, pillarCol, VertexMaterial.STEEL_STRUCT, rotY = yaw)
        for (li in -2..2) {
            val lp = gs.position + gs.right * (li * 1.65f) + Vec3(0f, gantryH - 1.05f, 0f)
            mbProps.addChamferedPrism(lp, 0.46f, 0.34f, 0.42f, 0.08f, Color4.fromHex(0x11161F), VertexMaterial.DARK_PLASTIC, rotY = yaw)
            mbEmissives.addChamferedPrism(lp + Vec3(0f, -0.02f, 0f), 0.28f, 0.18f, 0.46f, 0.04f, Color4.fromHex(0xFF2B2B), VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
        }
        mbEmissives.addChamferedPrism(gs.position + Vec3(0f, gantryH - 0.55f, 0f), gs.halfWidth + 5.2f, 0.22f, 1.36f, 0.04f, accentCol, VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
        // Cross-track directional shadow band cast across the asphalt & kerbs by the start gantry
        val shCol = Color4(0.02f, 0.03f, 0.05f, 0.48f)
        val shMat = VertexMaterial(0f, 1.0f, emissive = -1.0f, clearCoat = 0f)
        val shOff = Vec3(1.6f, 0.060f, -1.2f)
        val shBandW = 2.6f
        mbShadows.addQuad(
            gs.position - gs.right * span - gs.forward * shBandW + shOff,
            gs.position + gs.right * span - gs.forward * shBandW + shOff,
            gs.position + gs.right * span + gs.forward * shBandW + shOff,
            gs.position - gs.right * span + gs.forward * shBandW + shOff,
            shCol, shMat
        )
    }

    fun buildFloodlight(
        mbProps: MeshBuilder,
        mbEmissives: MeshBuilder,
        base: Vec3,
        glowLamp: Color4,
        biome: TrackBiome,
        mbShadows: MeshBuilder = mbProps
    ) {
        val steel = when (biome) {
            TrackBiome.MONZA_ROYAL_PARK -> Color4.fromHex(0x3E464D)
            TrackBiome.MONACO_HARBOR -> Color4.fromHex(0x94A3B8)
            TrackBiome.SILVERSTONE_METRO -> Color4.fromHex(0x1E2F4A)
            TrackBiome.INTERLAGOS_SP -> Color4.fromHex(0x334155)
            TrackBiome.INDUSTRIAL_DOCKS -> Color4.fromHex(0x475569)
            else -> Color4.fromHex(0x2D3746)
        }
        val poleH = if (biome == TrackBiome.MONACO_HARBOR) 11.5f else if (biome == TrackBiome.INDUSTRIAL_DOCKS) 18.5f else 16.5f
        val top = base + Vec3(0f, poleH, 0f)
        val poleBaseY = (minOf(base.y, VALLEY_Y) - 2.0f - base.y).coerceAtMost(0f)
        mbProps.addLatheY(
            Vec3(base.x, base.y + poleBaseY, base.z),
            listOf(0.58f to 0f, 0.42f to -poleBaseY + poleH * 0.35f, 0.28f to -poleBaseY + poleH * 0.72f, 0.19f to -poleBaseY + poleH),
            segments = 12, color = steel, material = VertexMaterial.STEEL_STRUCT, capTop = true
        )
        // Concrete anchor plinth collar
        mbProps.addLatheY(base, listOf(0.76f to 0f, 0.70f to 0.95f), segments = 12, color = Color4.fromHex(0x64748B), material = VertexMaterial.CONCRETE_MATTE, capTop = true)
        val headCol = if (biome == TrackBiome.SILVERSTONE_METRO) Color4.fromHex(0x00E5FF) else glowLamp
        // Twin tiered stadium luminaire bank
        mbProps.addChamferedPrism(top + Vec3(0f, 0.38f, 0f), 2.1f, 0.72f, 0.46f, 0.10f, steel, VertexMaterial.STEEL_STRUCT)
        mbEmissives.addChamferedPrism(top + Vec3(0f, 0.62f, 0f), 1.85f, 0.20f, 0.52f, 0.04f, headCol, VertexMaterial.EMISSIVE_STRONG)
        mbEmissives.addChamferedPrism(top + Vec3(0f, 0.16f, 0f), 1.85f, 0.20f, 0.52f, 0.04f, headCol, VertexMaterial.EMISSIVE_STRONG)
        // Elongated ground shadow cast by the tall floodlight pole + luminaire head
        val shCol = Color4(0.02f, 0.03f, 0.05f, 0.46f)
        val shMat = VertexMaterial(0f, 1.0f, emissive = -1.0f, clearCoat = 0f)
        val sy = base.y + 0.14f
        mbShadows.addQuad(
            Vec3(base.x - 0.42f, sy, base.z - 0.34f),
            Vec3(base.x + 0.42f, sy, base.z + 0.34f),
            Vec3(base.x + 6.4f, sy, base.z - 4.8f),
            Vec3(base.x + 5.4f, sy, base.z - 5.6f),
            shCol, shMat
        )
    }

    /**
     * Historic red-brick arched bridge for Monza's royal park straightaway & Shanghai red lotus media bridge!
     */
    fun buildBiomeOverpassBridges(
        mbProps: MeshBuilder,
        mbEmissives: MeshBuilder,
        track: InterlagosTrack,
        chunkStart: Int,
        chunkEnd: Int,
        mbShadows: MeshBuilder = mbProps
    ) {
        val samples = track.samples
        val n = samples.size
        when (track.theme.biome) {
            TrackBiome.MONZA_ROYAL_PARK -> {
                for (frac in listOf(0.26f, 0.62f)) {
                    val idx = (n * frac).toInt() % n
                    if (idx in chunkStart until chunkEnd) {
                        val s = samples[idx]
                        val yaw = atan2(s.forward.x, s.forward.z)
                        val span = s.halfWidth + 11.5f
                        val brick = Color4.fromHex(0x9C3D2C)
                        val trim = Color4.fromHex(0xC9BFA9)
                        val lPillar = s.position - s.right * span
                        val rPillar = s.position + s.right * span
                        val botY = minOf(s.position.y, VALLEY_Y) - 6.0f
                        val topY = s.position.y + 11.4f
                        val pMidY = (botY + topY) * 0.5f
                        val pHalfH = ((topY - botY) * 0.5f).coerceAtLeast(6.0f)
                        mbProps.addChamferedPrism(Vec3(lPillar.x, pMidY, lPillar.z), 2.4f, pHalfH, 4.5f, 0.2f, brick, VertexMaterial.CONCRETE_MATTE, rotY = yaw)
                        mbProps.addChamferedPrism(Vec3(rPillar.x, pMidY, rPillar.z), 2.4f, pHalfH, 4.5f, 0.2f, brick, VertexMaterial.CONCRETE_MATTE, rotY = yaw)
                        mbProps.addChamferedPrism(s.position + Vec3(0f, 11.4f, 0f), span + 2.5f, 1.9f, 4.8f, 0.25f, brick, VertexMaterial.CONCRETE_MATTE, rotY = yaw)
                        mbProps.addChamferedPrism(s.position + Vec3(0f, 13.4f, 0f), span + 2.8f, 0.35f, 5.1f, 0.08f, trim, VertexMaterial.CONCRETE_MATTE, rotY = yaw)
                        val shCol = Color4(0.02f, 0.03f, 0.05f, 0.56f)
                        val shMat = VertexMaterial(0f, 1.0f, emissive = -1.0f, clearCoat = 0f)
                        val shOff = Vec3(2.2f, 0.062f, -1.6f)
                        mbShadows.addQuad(
                            s.position - s.right * span - s.forward * 5.6f + shOff,
                            s.position + s.right * span - s.forward * 5.6f + shOff,
                            s.position + s.right * span + s.forward * 5.6f + shOff,
                            s.position - s.right * span + s.forward * 5.6f + shOff,
                            shCol, shMat
                        )
                    }
                }
            }
            TrackBiome.MODERN_SHANGHAI -> {
                // Iconic red-lit lotus petal media bridge spanning the pit straight — WITH grounded steel support piers!
                val idx = (n * 0.08f).toInt() % n
                if (idx in chunkStart until chunkEnd) {
                    val s = samples[idx]
                    val yaw = atan2(s.forward.x, s.forward.z)
                    val span = s.halfWidth + 24f
                    val bridgePos = s.position + Vec3(0f, 16.5f, 0f)
                    val pierColor = Color4.fromHex(0x2D3748)
                    val botY = minOf(s.position.y, VALLEY_Y) - 6.0f
                    val topY = s.position.y + 15.8f
                    val pierMidY = (botY + topY) * 0.5f
                    val pierHalfH = ((topY - botY) * 0.5f).coerceAtLeast(8.0f)
                    val lPier = s.position - s.right * (span - 3.0f)
                    val rPier = s.position + s.right * (span - 3.0f)
                    mbProps.addChamferedPrism(Vec3(lPier.x, pierMidY, lPier.z), 2.8f, pierHalfH, 6.2f, 0.3f, pierColor, VertexMaterial.STEEL_STRUCT, rotY = yaw)
                    mbProps.addChamferedPrism(Vec3(rPier.x, pierMidY, rPier.z), 2.8f, pierHalfH, 6.2f, 0.3f, pierColor, VertexMaterial.STEEL_STRUCT, rotY = yaw)
                    mbProps.addChamferedPrism(bridgePos, span, 3.8f, 8.2f, 0.9f, Color4.fromHex(0xEDF2F7), VertexMaterial.STEEL_STRUCT, rotY = yaw)
                    mbEmissives.addChamferedPrism(bridgePos + Vec3(0f, -3.5f, 0f), span * 0.92f, 0.50f, 8.5f, 0.08f, Color4.fromHex(0xEF4444), VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
                    mbEmissives.addChamferedPrism(bridgePos + Vec3(0f, 3.9f, 0f), span * 0.85f, 0.38f, 8.4f, 0.06f, Color4.fromHex(0xEF4444), VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
                    val shCol = Color4(0.02f, 0.03f, 0.05f, 0.54f)
                    val shMat = VertexMaterial(0f, 1.0f, emissive = -1.0f, clearCoat = 0f)
                    val shOff = Vec3(3.0f, 0.062f, -2.2f)
                    mbShadows.addQuad(
                        s.position - s.right * span - s.forward * 9.0f + shOff,
                        s.position + s.right * span - s.forward * 9.0f + shOff,
                        s.position + s.right * span + s.forward * 9.0f + shOff,
                        s.position - s.right * span + s.forward * 9.0f + shOff,
                        shCol, shMat
                    )
                }
            }
            else -> Unit
        }
    }
}
