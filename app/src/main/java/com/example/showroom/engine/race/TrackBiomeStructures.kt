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

    fun buildGrandstand(
        mb: MeshBuilder,
        mbEm: MeshBuilder,
        origin: Vec3,
        rotY: Float,
        accent: Color4,
        biome: TrackBiome
    ) {
        fun p(local: Vec3): Vec3 = local.rotateY(rotY) + origin
        val baseH = (origin.y - VALLEY_Y).coerceAtLeast(1f)
        val matte = VertexMaterial.CONCRETE_MATTE
        val steel = VertexMaterial.STEEL_STRUCT
        val paint = VertexMaterial.PAINT_TOOL
        val em = VertexMaterial.EMISSIVE_STRONG

        when (biome) {
            TrackBiome.TROPICAL_JUNGLE -> {
                // Sepang iconic white sweeping twin-wing cantilevered grandstand!
                val white = Color4.fromHex(0xF1F5F9)
                val deck = Color4.fromHex(0x2E3B46)
                mb.addChamferedPrism(p(Vec3(-4.6f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 21f, 0.2f, deck, matte, rotY = rotY)
                for (t in 0 until 5) {
                    mb.addChamferedPrism(p(Vec3(-(t * 2.0f), 0.7f + t * 1.25f, 0f)), 1.5f, 0.65f + t * 0.3f, 20f, 0.14f, if (t % 2 == 0) Color4.fromHex(0x10B981) else deck, matte, rotY = rotY)
                }
                mb.addChamferedPrism(p(Vec3(-3.0f, 11.4f, 0f)), 8.2f, 0.42f, 22.5f, 0.22f, white, paint, rotZ = 0.20f, rotY = rotY)
                mb.addChamferedPrism(p(Vec3(-9.5f, 12.6f, 0f)), 4.6f, 0.35f, 22.0f, 0.18f, white, paint, rotZ = -0.18f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(4.5f, 12.8f, 0f)), 0.18f, 0.24f, 22.0f, 0.04f, Color4.fromHex(0x10B981), em, rotY = rotY)
            }
            TrackBiome.MODERN_SHANGHAI -> {
                // Shanghai futuristic tiered grandstand with crisp red lotus ribs
                val shell = Color4.fromHex(0xE2E8F0)
                val dark = Color4.fromHex(0x1E293B)
                val crimson = Color4.fromHex(0xDC2626)
                mb.addChamferedPrism(p(Vec3(-4.5f, -baseH * 0.5f, 0f)), 6.0f, baseH * 0.5f, 20.5f, 0.25f, dark, matte, rotY = rotY)
                for (t in 0 until 6) {
                    mb.addChamferedPrism(p(Vec3(-(t * 1.75f), 0.7f + t * 1.3f, 0f)), 1.35f, 0.7f + t * 0.3f, 19.5f, 0.12f, if (t % 2 == 0) shell else crimson, matte, rotY = rotY)
                }
                mb.addChamferedPrism(p(Vec3(-4.6f, 12.2f, 0f)), 7.2f, 0.48f, 21.8f, 0.25f, shell, steel, rotZ = -0.12f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(2.2f, 11.4f, 0f)), 0.22f, 0.28f, 21.5f, 0.04f, crimson, em, rotY = rotY)
            }
            TrackBiome.MONACO_HARBOR -> {
                // Monaco coastal stepped white/terracotta VIP terrace stand
                val ivory = Color4.fromHex(0xF5EFE6)
                val azure = Color4.fromHex(0x1D6FB8)
                val roof = Color4.fromHex(0xB85C3E)
                mb.addChamferedPrism(p(Vec3(-4.0f, -baseH * 0.5f, 0f)), 5.4f, baseH * 0.5f, 17.5f, 0.2f, ivory, matte, rotY = rotY)
                for (t in 0 until 4) {
                    mb.addChamferedPrism(p(Vec3(-(t * 2.1f), 0.8f + t * 1.45f, 0f)), 1.4f, 0.7f, 17.0f, 0.12f, if (t % 2 == 0) ivory else azure, matte, rotY = rotY)
                }
                mb.addChamferedPrism(p(Vec3(-3.6f, 8.8f, 0f)), 5.4f, 0.38f, 18.0f, 0.14f, roof, matte, rotZ = -0.10f, rotY = rotY)
            }
            TrackBiome.MONZA_ROYAL_PARK -> {
                // Monza classic Italian brick-and-concrete tribune with green/white/red stripes
                val brick = Color4.fromHex(0x8C3B2B)
                val stone = Color4.fromHex(0xC9C2B6)
                val green = Color4.fromHex(0x0F8A43)
                val red = Color4.fromHex(0xDC2626)
                mb.addChamferedPrism(p(Vec3(-4.4f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 20.5f, 0.2f, brick, matte, rotY = rotY)
                for (t in 0 until 5) {
                    val col = when (t % 3) { 0 -> green; 1 -> stone; else -> red }
                    mb.addChamferedPrism(p(Vec3(-(t * 1.9f), 0.7f + t * 1.35f, 0f)), 1.4f, 0.65f + t * 0.35f, 19.8f, 0.14f, col, matte, rotY = rotY)
                }
                mb.addChamferedPrism(p(Vec3(-4.4f, 10.6f, 0f)), 6.4f, 0.4f, 21.0f, 0.12f, stone, matte, rotY = rotY)
            }
            TrackBiome.SUZUKA_JAPAN -> {
                // Suzuka tiered Japanese stand with sloped charcoal pagoda-inspired roof & sakura trim
                val darkWood = Color4.fromHex(0x2E3440)
                val plaster = Color4.fromHex(0xE8E4DF)
                val roof = Color4.fromHex(0x202733)
                mb.addChamferedPrism(p(Vec3(-4.5f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 19.5f, 0.2f, darkWood, matte, rotY = rotY)
                for (t in 0 until 5) {
                    mb.addChamferedPrism(p(Vec3(-(t * 1.9f), 0.7f + t * 1.35f, 0f)), 1.45f, 0.65f + t * 0.35f, 18.8f, 0.12f, if (t % 2 == 0) plaster else Color4.fromHex(0xE63946), matte, rotY = rotY)
                }
                mb.addChamferedPrism(p(Vec3(-4.4f, 10.8f, 0f)), 6.8f, 0.42f, 20.5f, 0.14f, roof, steel, rotZ = -0.18f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(1.8f, 9.6f, 0f)), 0.18f, 0.24f, 19.8f, 0.04f, Color4.fromHex(0xFF7B54), em, rotY = rotY)
            }
            TrackBiome.SILVERSTONE_METRO -> {
                // Futuristic neon-lit glass skybox tribune for Silverstone Metro 360°!
                val glass = Color4.fromHex(0x10223D)
                val frame = Color4.fromHex(0x22334F)
                mb.addChamferedPrism(p(Vec3(-4.6f, -baseH * 0.5f, 0f)), 6.0f, baseH * 0.5f, 20.5f, 0.3f, frame, steel, rotY = rotY)
                mb.addChamferedPrism(p(Vec3(-4.2f, 4.4f, 0f)), 5.2f, 4.2f, 19.8f, 0.28f, glass, VertexMaterial.GLASS, rotY = rotY)
                mb.addChamferedPrism(p(Vec3(-4.2f, 10.2f, 0f)), 6.8f, 0.45f, 21.4f, 0.18f, frame, steel, rotZ = -0.12f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(2.2f, 9.6f, 0f)), 0.20f, 0.25f, 21.0f, 0.04f, Color4.fromHex(0x00E5FF), em, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(1.2f, 5.2f, 0f)), 0.16f, 0.18f, 19.8f, 0.02f, Color4.fromHex(0xFF5E1A), em, rotY = rotY)
            }
            TrackBiome.MEDITERRANEAN -> {
                // Catalunya warm sandstone base, curved dark canopy & red/yellow Catalan stripes
                val sand = Color4.fromHex(0xC9B496)
                val yellow = Color4.fromHex(0xEAB308)
                val red = Color4.fromHex(0xDC2626)
                val roof = Color4.fromHex(0x2A323F)
                mb.addChamferedPrism(p(Vec3(-4.4f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 19.5f, 0.2f, sand, matte, rotY = rotY)
                for (t in 0 until 5) {
                    mb.addChamferedPrism(p(Vec3(-(t * 1.9f), 0.7f + t * 1.35f, 0f)), 1.4f, 0.65f + t * 0.35f, 18.8f, 0.14f, if (t % 2 == 0) red else yellow, matte, rotY = rotY)
                }
                mb.addChamferedPrism(p(Vec3(-4.3f, 10.6f, 0f)), 6.6f, 0.38f, 20.4f, 0.14f, roof, steel, rotZ = -0.15f, rotY = rotY)
            }
            TrackBiome.TEXAS_HILLS -> {
                // Austin modern Texas limestone & crimson shade-sail grandstand
                val lime = Color4.fromHex(0xC7B69B)
                val steelDark = Color4.fromHex(0x262B33)
                val texRed = Color4.fromHex(0xC8242C)
                mb.addChamferedPrism(p(Vec3(-4.4f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 19.5f, 0.2f, lime, matte, rotY = rotY)
                for (t in 0 until 5) {
                    mb.addChamferedPrism(p(Vec3(-(t * 1.9f), 0.7f + t * 1.35f, 0f)), 1.4f, 0.65f + t * 0.35f, 18.8f, 0.14f, if (t % 2 == 0) steelDark else Color4.fromHex(0xF1F5F9), matte, rotY = rotY)
                }
                mb.addChamferedPrism(p(Vec3(-4.2f, 10.8f, 0f)), 6.4f, 0.32f, 20.0f, 0.12f, Color4.fromHex(0xF5EFE6), paint, rotZ = -0.16f, rotY = rotY)
                mbEm.addChamferedPrism(p(Vec3(1.8f, 9.8f, 0f)), 0.16f, 0.24f, 19.5f, 0.04f, texRed, em, rotY = rotY)
            }
        }
    }

    fun buildPitGarageBuilding(
        mb: MeshBuilder,
        mbEm: MeshBuilder,
        origin: Vec3,
        rotY: Float,
        accent: Color4,
        biome: TrackBiome
    ) {
        fun p(local: Vec3): Vec3 = local.rotateY(rotY) + origin
        val baseH = (origin.y - VALLEY_Y).coerceAtLeast(1f)
        val wallHex = when (biome) {
            TrackBiome.MONZA_ROYAL_PARK -> 0x9C4432L
            TrackBiome.MONACO_HARBOR -> 0xF2EAE0L
            TrackBiome.TEXAS_HILLS -> 0xC9B99FL
            TrackBiome.MEDITERRANEAN -> 0xD2BFA3L
            TrackBiome.MODERN_SHANGHAI -> 0xDDE5EFL
            TrackBiome.TROPICAL_JUNGLE -> 0xE6ECEFL
            TrackBiome.SUZUKA_JAPAN -> 0x3A404CL
            TrackBiome.SILVERSTONE_METRO -> 0x162238L
        }
        val body = Color4.fromHex(wallHex)
        val trim = if (biome == TrackBiome.SILVERSTONE_METRO) Color4.fromHex(0x00E5FF) else Color4.fromHex(0x364152)
        val glass = if (biome == TrackBiome.SILVERSTONE_METRO) Color4.fromHex(0x0D3554) else Color4.fromHex(0x1E3A54)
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
        biome: TrackBiome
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
            else -> Color4.fromHex(0x2D3746)
        }
        val beamCol = when (biome) {
            TrackBiome.TROPICAL_JUNGLE -> Color4.fromHex(0xF1F5F9)
            TrackBiome.MODERN_SHANGHAI -> Color4.fromHex(0xDC2626)
            TrackBiome.TEXAS_HILLS -> Color4.fromHex(0xC8242C)
            TrackBiome.SUZUKA_JAPAN -> Color4.fromHex(0x262C38)
            else -> Color4.fromHex(0x171D26)
        }

        for (base in listOf(leftBase, rightBase)) {
            mbProps.addIBeam(Vec3(base.x, VALLEY_Y, base.z), base + Vec3(0f, gantryH, 0f), 0.72f, 0.72f, 0.12f, 0.14f, pillarCol, VertexMaterial.STEEL_STRUCT)
            mbProps.addChamferedPrism(base + Vec3(0f, 0.4f, 0f), 0.88f, 0.4f, 0.88f, 0.1f, pillarCol, VertexMaterial.CONCRETE_MATTE)
        }
        mbProps.addIBeam(leftBase + Vec3(0f, gantryH - 0.6f, 0f), rightBase + Vec3(0f, gantryH - 0.6f, 0f), 0.9f, 1.3f, 0.16f, 0.18f, pillarCol, VertexMaterial.STEEL_STRUCT)
        mbProps.addChamferedPrism(gs.position + Vec3(0f, gantryH + 0.25f, 0f), span + 0.8f, 0.78f, 1.25f, 0.18f, beamCol, VertexMaterial.STEEL_STRUCT, rotY = yaw)
        mbEmissives.addChamferedPrism(gs.position + Vec3(0f, gantryH - 0.55f, 0f), gs.halfWidth + 5.2f, 0.22f, 1.36f, 0.04f, accentCol, VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
    }

    fun buildFloodlight(
        mbProps: MeshBuilder,
        mbEmissives: MeshBuilder,
        base: Vec3,
        glowLamp: Color4,
        biome: TrackBiome
    ) {
        val steel = when (biome) {
            TrackBiome.MONZA_ROYAL_PARK -> Color4.fromHex(0x3E464D)
            TrackBiome.MONACO_HARBOR -> Color4.fromHex(0x94A3B8)
            TrackBiome.SILVERSTONE_METRO -> Color4.fromHex(0x1E2F4A)
            else -> Color4.fromHex(0x2D3746)
        }
        val poleH = if (biome == TrackBiome.MONACO_HARBOR) 11.5f else 16.5f
        val top = base + Vec3(0f, poleH, 0f)
        val poleBaseY = (VALLEY_Y - base.y).coerceAtMost(0f)
        mbProps.addLatheY(
            Vec3(base.x, base.y + poleBaseY, base.z),
            listOf(0.54f to 0f, 0.36f to -poleBaseY + poleH * 0.4f, 0.20f to -poleBaseY + poleH),
            segments = 6, color = steel, material = VertexMaterial.STEEL_STRUCT, capTop = true
        )
        val headCol = if (biome == TrackBiome.SILVERSTONE_METRO) Color4.fromHex(0x00E5FF) else glowLamp
        mbProps.addChamferedPrism(top + Vec3(0f, 0.35f, 0f), 1.9f, 0.65f, 0.45f, 0.10f, steel, VertexMaterial.STEEL_STRUCT)
        mbEmissives.addChamferedPrism(top + Vec3(0f, 0.35f, 0f), 1.65f, 0.40f, 0.50f, 0.06f, headCol, VertexMaterial.EMISSIVE_STRONG)
    }

    /**
     * Historic red-brick arched bridge for Monza's royal park straightaway & Shanghai red lotus media bridge!
     */
    fun buildBiomeOverpassBridges(
        mbProps: MeshBuilder,
        mbEmissives: MeshBuilder,
        track: InterlagosTrack,
        chunkStart: Int,
        chunkEnd: Int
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
                        mbProps.addChamferedPrism(lPillar + Vec3(0f, 5.2f, 0f), 2.4f, 6.2f, 4.5f, 0.2f, brick, VertexMaterial.CONCRETE_MATTE, rotY = yaw)
                        mbProps.addChamferedPrism(rPillar + Vec3(0f, 5.2f, 0f), 2.4f, 6.2f, 4.5f, 0.2f, brick, VertexMaterial.CONCRETE_MATTE, rotY = yaw)
                        mbProps.addChamferedPrism(s.position + Vec3(0f, 11.4f, 0f), span + 2.5f, 1.9f, 4.8f, 0.25f, brick, VertexMaterial.CONCRETE_MATTE, rotY = yaw)
                        mbProps.addChamferedPrism(s.position + Vec3(0f, 13.4f, 0f), span + 2.8f, 0.35f, 5.1f, 0.08f, trim, VertexMaterial.CONCRETE_MATTE, rotY = yaw)
                    }
                }
            }
            TrackBiome.MODERN_SHANGHAI -> {
                // Iconic red-lit lotus petal media bridge spanning the pit straight!
                val idx = (n * 0.08f).toInt() % n
                if (idx in chunkStart until chunkEnd) {
                    val s = samples[idx]
                    val yaw = atan2(s.forward.x, s.forward.z)
                    val span = s.halfWidth + 24f
                    val bridgePos = s.position + Vec3(0f, 16.5f, 0f)
                    mbProps.addChamferedPrism(bridgePos, span, 3.8f, 8.2f, 0.9f, Color4.fromHex(0xEDF2F7), VertexMaterial.STEEL_STRUCT, rotY = yaw)
                    mbEmissives.addChamferedPrism(bridgePos + Vec3(0f, -3.5f, 0f), span * 0.92f, 0.50f, 8.5f, 0.08f, Color4.fromHex(0xEF4444), VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
                    mbEmissives.addChamferedPrism(bridgePos + Vec3(0f, 3.9f, 0f), span * 0.85f, 0.38f, 8.4f, 0.06f, Color4.fromHex(0xEF4444), VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
                }
            }
            else -> Unit
        }
    }
}
