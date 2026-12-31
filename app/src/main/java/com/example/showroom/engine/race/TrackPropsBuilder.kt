package com.example.showroom.engine.race

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.TrackBiome
import com.example.showroom.engine.model.TrackEnvironmentTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure-Kotlin ecosystem, landmark, and special structure builders for all 8 circuits:
 * Austin Tower, Catalunya Cypress, Sepang Twin Roof & Palms, Shanghai Twin Towers,
 * Monaco Harbor Yachts/Tunnel/Buildings, Monza Forest, Suzuka Ferris Wheel & Bridge,
 * and Silverstone Metro 360° Steel Loop Cage + Glowing Skyscrapers + Nitro Boost Strips!
 */
internal object TrackPropsBuilder {

    private const val VALLEY_Y = -2.0f

    private fun isClearOfTrack(track: InterlagosTrack, pos: Vec3, minClearance: Float): Boolean {
        val samples = track.samples
        for (k in samples.indices step 3) {
            val s = samples[k]
            val dx = pos.x - s.position.x
            val dz = pos.z - s.position.z
            val req = s.halfWidth + minClearance
            if (dx * dx + dz * dz < req * req) return false
        }
        return true
    }

    /** Lightweight baked directional ground shadow disc (6 tris, unlit emissive=-1.0f, zero runtime cost!). */
    private fun addGroundShadowDisc(mb: MeshBuilder, base: Vec3, radiusX: Float, radiusZ: Float) {
        val shadowCol = Color4(0.02f, 0.03f, 0.05f, 0.58f)
        val shadowMat = VertexMaterial(0f, 1.0f, emissive = -1.0f, clearCoat = 0f)
        // Offset along sun shadow direction (+X/-Z) so trees look unmistakably grounded by sunlight
        val cx = base.x + radiusX * 0.42f
        val cy = base.y + 0.22f
        val cz = base.z - radiusZ * 0.34f
        val center = Vec3(cx, cy, cz)
        val up = Vec3(0f, 1f, 0f)
        val segs = 6
        for (i in 0 until segs) {
            val a0 = (i * 2.0 * PI / segs).toFloat()
            val a1 = ((i + 1) * 2.0 * PI / segs).toFloat()
            val p0 = Vec3(cx + cos(a0) * radiusX, cy, cz + sin(a0) * radiusZ)
            val p1 = Vec3(cx + cos(a1) * radiusX, cy, cz + sin(a1) * radiusZ)
            mb.addTri(center, p1, p0, shadowCol, shadowMat, customNormal = up)
            mb.addTri(center, p0, p1, shadowCol, shadowMat, customNormal = up)
        }
    }

    fun buildBiomeTree(mb: MeshBuilder, base: Vec3, biome: TrackBiome, scale: Float, seed: Int) {
        val trunk = Color4.fromHex(0x4E3622)
        val matte = VertexMaterial.CONCRETE_MATTE
        if (biome != TrackBiome.MONACO_HARBOR && biome != TrackBiome.SILVERSTONE_METRO) {
            val sr = if (biome == TrackBiome.MEDITERRANEAN) 3.4f * scale else 5.2f * scale
            addGroundShadowDisc(mb, base, sr * 1.32f, sr * 1.06f)
        }
        when (biome) {
            TrackBiome.MEDITERRANEAN -> {
                // Tall slender Mediterranean cypress trees
                val col = if (seed % 2 == 0) Color4.fromHex(0x2B4F2C) else Color4.fromHex(0x366033)
                mb.addLatheY(base, listOf(0.32f * scale to 0f, 0.20f * scale to 2.8f * scale), 5, trunk, matte)
                mb.addLatheY(
                    base + Vec3(0f, 2.2f * scale, 0f),
                    listOf(1.6f * scale to 0f, 1.9f * scale to 4.5f * scale, 0.9f * scale to 10.5f * scale, 0.1f to 13.0f * scale),
                    6, col, matte, capTop = true
                )
            }
            TrackBiome.TROPICAL_JUNGLE -> {
                // Tropical palm / canopy cluster
                val palmLeaf = if (seed % 2 == 0) Color4.fromHex(0x226635) else Color4.fromHex(0x307A3D)
                mb.addLatheY(
                    base,
                    listOf(0.42f * scale to 0f, 0.26f * scale to 6.5f * scale, 0.18f * scale to 10.2f * scale),
                    5, Color4.fromHex(0x6E563B), matte
                )
                mb.addLatheY(
                    base + Vec3(0f, 9.2f * scale, 0f),
                    listOf(4.6f * scale to -0.6f * scale, 3.2f * scale to 1.4f * scale, 0.2f to 2.4f * scale),
                    7, palmLeaf, matte, capTop = true
                )
            }
            TrackBiome.SUZUKA_JAPAN -> {
                // Mix of deep cedar pines and cherry blossom (sakura) trees!
                val isSakura = seed % 4 == 0
                val c1 = if (isSakura) Color4.fromHex(0xE89BB5) else Color4.fromHex(0x1D442B)
                val c2 = if (isSakura) Color4.fromHex(0xF5BDD0) else Color4.fromHex(0x2B5E37)
                mb.addLatheY(base, listOf(0.44f * scale to 0f, 0.28f * scale to 5.2f * scale), 5, trunk, matte)
                mb.addLatheY(
                    base + Vec3(0f, 4.2f * scale, 0f),
                    listOf(3.8f * scale to 0f, 2.5f * scale to 2.0f * scale, 0.1f to 3.8f * scale),
                    7, c1, matte, capTop = true
                )
                mb.addLatheY(
                    base + Vec3(0f, 6.4f * scale, 0f),
                    listOf(2.7f * scale to 0f, 1.5f * scale to 1.8f * scale, 0.1f to 3.0f * scale),
                    7, c2, matte, capTop = true
                )
            }
            TrackBiome.TEXAS_HILLS -> {
                // Warm dry Texas scrub oak & golden foliage
                val c1 = if (seed % 2 == 0) Color4.fromHex(0x4E5B2D) else Color4.fromHex(0x666832)
                mb.addLatheY(base, listOf(0.46f * scale to 0f, 0.30f * scale to 4.0f * scale), 5, trunk, matte)
                mb.addLatheY(
                    base + Vec3(0f, 3.2f * scale, 0f),
                    listOf(4.1f * scale to 0f, 2.8f * scale to 2.4f * scale, 0.2f to 4.0f * scale),
                    6, c1, matte, capTop = true
                )
            }
            TrackBiome.MONACO_HARBOR, TrackBiome.SILVERSTONE_METRO -> {
                // Urban tracks use buildings/skyscrapers instead of forest trees
                return
            }
            TrackBiome.INTERLAGOS_SP -> {
                // Brazilian lush Atlantic forest oaks & occasional palms around São Paulo hills
                val isPalm = seed % 5 == 0
                if (isPalm) {
                    val palmLeaf = if (seed % 2 == 0) Color4.fromHex(0x216E39) else Color4.fromHex(0x2E8540)
                    mb.addLatheY(base, listOf(0.40f * scale to 0f, 0.24f * scale to 6.0f * scale, 0.16f * scale to 9.5f * scale), 5, Color4.fromHex(0x6E563B), matte)
                    mb.addLatheY(base + Vec3(0f, 8.6f * scale, 0f), listOf(4.2f * scale to -0.5f * scale, 2.8f * scale to 1.3f * scale, 0.2f to 2.2f * scale), 7, palmLeaf, matte, capTop = true)
                } else {
                    val leafDark = Color4.fromHex(0x1E5629)
                    val leafLight = Color4.fromHex(0x2E7837)
                    mb.addLatheY(base, listOf(0.46f * scale to 0f, 0.28f * scale to 5.4f * scale), 5, trunk, matte)
                    mb.addLatheY(base + Vec3(0f, 4.4f * scale, 0f), listOf(4.0f * scale to 0f, 2.4f * scale to 2.2f * scale, 0.1f to 3.8f * scale), 7, leafDark, matte, capTop = true)
                    mb.addLatheY(base + Vec3(0f, 6.8f * scale, 0f), listOf(2.8f * scale to 0f, 1.5f * scale to 1.8f * scale, 0.1f to 3.0f * scale), 7, leafLight, matte, capTop = true)
                }
            }
            else -> {
                // Monza royal park tall oaks / Shanghai greenway
                val leafDark = Color4.fromHex(0x1E4B28)
                val leafLight = Color4.fromHex(0x2D6A35)
                val s = if (biome == TrackBiome.MONZA_ROYAL_PARK) scale * 1.25f else scale
                mb.addLatheY(base, listOf(0.48f * s to 0f, 0.30f * s to 6.2f * s), 5, trunk, matte)
                mb.addLatheY(base + Vec3(0f, 5.2f * s, 0f), listOf(4.2f * s to 0f, 2.4f * s to 2.4f * s, 0.1f to 4.2f * s), 7, leafDark, matte, capTop = true)
                mb.addLatheY(base + Vec3(0f, 7.8f * s, 0f), listOf(3.0f * s to 0f, 1.6f * s to 1.9f * s, 0.1f to 3.2f * s), 7, leafLight, matte, capTop = true)
            }
        }
    }

    fun buildMetroSkyscraper(
        mbProps: MeshBuilder,
        mbEmissives: MeshBuilder,
        base: Vec3,
        rotY: Float,
        seed: Int,
        theme: TrackEnvironmentTheme
    ) {
        val width = 12f + (seed % 4) * 4.5f
        val depth = 12f + ((seed / 3) % 3) * 4.5f
        val height = 42f + (seed % 7) * 22f
        val bodyHex = when (seed % 4) {
            0 -> 0x111A2EL
            1 -> 0x162238L
            2 -> 0x0E1626L
            else -> 0x1A243BL
        }
        val bodyCol = Color4.fromHex(bodyHex)
        val glassMat = VertexMaterial(metallic = 0.55f, roughness = 0.25f, emissive = 0f, clearCoat = 0.85f)
        val center = base + Vec3(0f, height * 0.5f, 0f)
        mbProps.addChamferedPrism(center, width * 0.5f, height * 0.5f, depth * 0.5f, 0.6f, bodyCol, glassMat, rotY = rotY)

        // Glowing neon crown & vertical window accent strips!
        val glowHex = if (seed % 3 == 0) theme.secondaryGlowHex else theme.accentGlowHex
        val glowCol = Color4.fromHex(glowHex)
        val emMat = VertexMaterial.EMISSIVE_STRONG
        mbEmissives.addChamferedPrism(
            base + Vec3(0f, height + 0.5f, 0f),
            width * 0.52f, 0.55f, depth * 0.52f, 0.1f, glowCol, emMat, rotY = rotY
        )
        // Lit window band strips along height
        val floors = (height / 14f).toInt().coerceIn(2, 10)
        val winCol = if (seed % 2 == 0) Color4.fromHex(0x8BE9FF) else Color4.fromHex(0xFFE0A3)
        val softEm = VertexMaterial(0f, 0.4f, emissive = 0.85f, clearCoat = 0f)
        for (f in 1..floors) {
            val fy = f * (height / (floors + 1))
            mbEmissives.addChamferedPrism(
                base + Vec3(0f, fy, 0f),
                width * 0.515f, 0.35f, depth * 0.515f, 0.05f, winCol, softEm, rotY = rotY
            )
        }
    }

    fun buildMonacoBuilding(mbProps: MeshBuilder, mbEmissives: MeshBuilder, base: Vec3, rotY: Float, seed: Int) {
        val width = 10f + (seed % 3) * 3.0f
        val depth = 11f + ((seed / 2) % 3) * 2.8f
        val height = 15f + (seed % 4) * 8.5f
        val skirt = (base.y - (VALLEY_Y - 2f)).coerceAtLeast(6f)
        val totalH = height + skirt
        val palette = listOf(0xE8D3BAL, 0xDFBFA3L, 0xE2C9B0L, 0xF0DFCEL, 0xD1C5B4L)
        val wallCol = Color4.fromHex(palette[seed % palette.size])
        val roofCol = Color4.fromHex(0xA8583B)
        mbProps.addChamferedPrism(base + Vec3(0f, (height - skirt) * 0.5f, 0f), width * 0.5f, totalH * 0.5f, depth * 0.5f, 0.18f, wallCol, VertexMaterial.CONCRETE_MATTE, rotY = rotY)
        mbProps.addChamferedPrism(base + Vec3(0f, height + 0.45f, 0f), width * 0.51f, 0.40f, depth * 0.51f, 0.08f, roofCol, VertexMaterial.CONCRETE_MATTE, rotY = rotY)
    }

    fun buildMonacoYacht(mbProps: MeshBuilder, pos: Vec3, rotY: Float, scale: Float) {
        val hull = Color4.fromHex(0xF5F8FC)
        val deck = Color4.fromHex(0x8C6239)
        val glass = Color4.fromHex(0x163959)
        mbProps.addChamferedPrism(pos + Vec3(0f, 1.4f * scale, 0f), 3.4f * scale, 1.3f * scale, 12f * scale, 0.7f * scale, hull, VertexMaterial.PAINT_TOOL, rotY = rotY)
        mbProps.addChamferedPrism(pos + Vec3(0f, 3.2f * scale, -1f * scale), 2.5f * scale, 1.0f * scale, 7.5f * scale, 0.4f * scale, hull, VertexMaterial.PAINT_TOOL, rotY = rotY)
        mbProps.addChamferedPrism(pos + Vec3(0f, 3.6f * scale, 1.5f * scale), 2.55f * scale, 0.45f * scale, 4.2f * scale, 0.2f * scale, glass, VertexMaterial.GLASS, rotY = rotY)
        mbProps.addChamferedPrism(pos + Vec3(0f, 4.6f * scale, -1.8f * scale), 1.9f * scale, 0.7f * scale, 4.5f * scale, 0.3f * scale, deck, VertexMaterial.CONCRETE_MATTE, rotY = rotY)
    }

    /**
     * Illuminated arched concrete mountain/harbor tunnel shell (distinct styling for Monaco & Suzuka!).
     */
    fun buildTunnelArchSegment(
        mbProps: MeshBuilder,
        mbEmissives: MeshBuilder,
        s0: TrackSample,
        s1: TrackSample,
        i: Int,
        theme: TrackEnvironmentTheme,
        track: InterlagosTrack? = null
    ) {
        val isSuzuka = theme.biome == TrackBiome.SUZUKA_JAPAN
        val nearBridgeOverpass = track != null && run {
            val samples = track.samples
            var hit = false
            for (k in samples.indices step 3) {
                val o = samples[k]
                if (!o.isBridge) continue
                val dx = o.position.x - s0.position.x
                val dz = o.position.z - s0.position.z
                if (dx * dx + dz * dz < 46f * 46f && o.position.y > s0.position.y + 4f) {
                    hit = true
                    break
                }
            }
            hit
        }
        val wallH = if (nearBridgeOverpass) 4.2f else 4.6f
        val roofH = if (nearBridgeOverpass) 7.4f else 8.4f
        val hw0 = s0.halfWidth + 4.4f
        val hw1 = s1.halfWidth + 4.4f
        val wallCol = if (isSuzuka) {
            if ((i / 2) % 2 == 0) Color4.fromHex(0x6E737A) else Color4.fromHex(0x5E636A)
        } else {
            if ((i / 2) % 2 == 0) Color4.fromHex(0x3B424D) else Color4.fromHex(0x474F5C)
        }
        val roofCol = if (isSuzuka) Color4.fromHex(0x3A3F47) else Color4.fromHex(0x282E38)
        val mountainShell = if (isSuzuka) Color4.fromHex(0x2E4A32) else Color4.fromHex(0x545963)
        val mat = VertexMaterial.CONCRETE_MATTE

        val lB0 = s0.position - s0.right * hw0
        val lB1 = s1.position - s1.right * hw1
        val lW0 = lB0 + Vec3(0f, wallH, 0f)
        val lW1 = lB1 + Vec3(0f, wallH, 0f)
        val lS0 = s0.position - s0.right * (hw0 * 0.56f) + Vec3(0f, roofH - 0.5f, 0f)
        val lS1 = s1.position - s1.right * (hw1 * 0.56f) + Vec3(0f, roofH - 0.5f, 0f)

        val rB0 = s0.position + s0.right * hw0
        val rB1 = s1.position + s1.right * hw1
        val rW0 = rB0 + Vec3(0f, wallH, 0f)
        val rW1 = rB1 + Vec3(0f, wallH, 0f)
        val rS0 = s0.position + s0.right * (hw0 * 0.56f) + Vec3(0f, roofH - 0.5f, 0f)
        val rS1 = s1.position + s1.right * (hw1 * 0.56f) + Vec3(0f, roofH - 0.5f, 0f)

        val cT0 = s0.position + Vec3(0f, roofH, 0f)
        val cT1 = s1.position + Vec3(0f, roofH, 0f)

        // Smooth 5-panel interior arch (clean concrete shell under bridges!)
        mbProps.addDoubleSidedQuad(lB0, lB1, lW1, lW0, wallCol, mat)
        mbProps.addDoubleSidedQuad(lW0, lW1, lS1, lS0, roofCol, mat)
        mbProps.addDoubleSidedQuad(lS0, lS1, cT1, cT0, roofCol, mat)
        mbProps.addDoubleSidedQuad(cT0, cT1, rS1, rS0, roofCol, mat)
        mbProps.addDoubleSidedQuad(rS0, rS1, rW1, rW0, roofCol, mat)
        mbProps.addDoubleSidedQuad(rW0, rW1, rB1, rB0, wallCol, mat)

        // Only wrap a hillside cap when NO bridge passes overhead
        if (!nearBridgeOverpass) {
            val outerTopL0 = s0.position - s0.right * (hw0 + 16f) + Vec3(0f, -3f, 0f)
            val outerTopL1 = s1.position - s1.right * (hw1 + 16f) + Vec3(0f, -3f, 0f)
            val outerTopR0 = s0.position + s0.right * (hw0 + 16f) + Vec3(0f, -3f, 0f)
            val outerTopR1 = s1.position + s1.right * (hw1 + 16f) + Vec3(0f, -3f, 0f)
            val ridgeL0 = s0.position - s0.right * (hw0 * 0.45f) + Vec3(0f, roofH + 2.8f, 0f)
            val ridgeL1 = s1.position - s1.right * (hw1 * 0.45f) + Vec3(0f, roofH + 2.8f, 0f)
            val ridgeR0 = s0.position + s0.right * (hw0 * 0.45f) + Vec3(0f, roofH + 2.8f, 0f)
            val ridgeR1 = s1.position + s1.right * (hw1 * 0.45f) + Vec3(0f, roofH + 2.8f, 0f)
            mbProps.addDoubleSidedQuad(outerTopL0, outerTopL1, ridgeL1, ridgeL0, mountainShell, mat)
            mbProps.addDoubleSidedQuad(ridgeL0, ridgeL1, ridgeR1, ridgeR0, mountainShell, mat)
            mbProps.addDoubleSidedQuad(ridgeR0, ridgeR1, outerTopR1, outerTopR0, mountainShell, mat)

            // Seal tunnel entry/exit portal end-caps so mountain shells never appear hollow!
            if (track != null) {
                val nSamples = track.samples.size
                val prevIsTunnel = track.samples[(i - 1 + nSamples) % nSamples].isTunnel
                val nextIsTunnel = track.samples[(i + 1) % nSamples].isTunnel
                if (!prevIsTunnel) {
                    mbProps.addDoubleSidedQuad(outerTopL0, lB0, lW0, ridgeL0, wallCol, mat)
                    mbProps.addDoubleSidedQuad(lW0, lS0, cT0, ridgeL0, wallCol, mat)
                    mbProps.addDoubleSidedQuad(ridgeL0, cT0, rS0, ridgeR0, wallCol, mat)
                    mbProps.addDoubleSidedQuad(ridgeR0, rS0, rW0, outerTopR0, wallCol, mat)
                    mbProps.addDoubleSidedQuad(rW0, rB0, outerTopR0, outerTopR0, wallCol, mat)
                }
                if (!nextIsTunnel) {
                    mbProps.addDoubleSidedQuad(outerTopL1, lB1, lW1, ridgeL1, wallCol, mat)
                    mbProps.addDoubleSidedQuad(lW1, lS1, cT1, ridgeL1, wallCol, mat)
                    mbProps.addDoubleSidedQuad(ridgeL1, cT1, rS1, ridgeR1, wallCol, mat)
                    mbProps.addDoubleSidedQuad(ridgeR1, rS1, rW1, outerTopR1, wallCol, mat)
                    mbProps.addDoubleSidedQuad(rW1, rB1, outerTopR1, outerTopR1, wallCol, mat)
                }
            }
        }

        // Continuous warm amber ceiling light strips (matching Suzuka & Monaco references!)
        if (i % 3 == 0) {
            val midPos = (s0.position + s1.position) * 0.5f + Vec3(0f, roofH - 0.35f, 0f)
            val yaw = atan2(s0.forward.x, s0.forward.z)
            mbEmissives.addChamferedPrism(
                midPos, 2.4f, 0.14f, 1.4f, 0.04f,
                Color4.fromHex(0xFFB347), VertexMaterial.EMISSIVE_STRONG, rotY = yaw
            )
            // Side wall marker strips
            if (isSuzuka) {
                val sideL = (s0.position + s1.position) * 0.5f - s0.right * (hw0 - 0.35f) + Vec3(0f, 3.2f, 0f)
                val sideR = (s0.position + s1.position) * 0.5f + s0.right * (hw0 - 0.35f) + Vec3(0f, 3.2f, 0f)
                mbEmissives.addChamferedPrism(sideL, 0.15f, 0.18f, 1.2f, 0.02f, Color4.fromHex(0xFF9F1C), VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
                mbEmissives.addChamferedPrism(sideR, 0.15f, 0.18f, 1.2f, 0.02f, Color4.fromHex(0xFF9F1C), VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
            }
        }
    }

    /**
     * Hollow external steel-truss 360° vertical loop ("Globo da Morte") strictly matching the
     * NanoBanana reference: wide clear interior, glowing cyan/orange arches OUTSIDE the road,
     * and angled outer A-frame foundations far clear of ALL lower deck asphalt!
     */
    fun buildLoop360StructureSegment(
        mbProps: MeshBuilder,
        mbEmissives: MeshBuilder,
        track: InterlagosTrack,
        s0: TrackSample,
        s1: TrackSample,
        i: Int,
        theme: TrackEnvironmentTheme
    ) {
        val hw0 = s0.halfWidth + 1.4f
        val hw1 = s1.halfWidth + 1.4f
        val deckThick = 1.65f
        val steel = Color4.fromHex(0x1C273A)
        val steelLight = Color4.fromHex(0x3B5175)
        val steelMat = VertexMaterial.STEEL_STRUCT

        // Heavy underside structural deck box (smooth underneath & top!)
        val lTop0 = s0.position - s0.right * hw0
        val rTop0 = s0.position + s0.right * hw0
        val lBot0 = lTop0 - s0.up * deckThick
        val rBot0 = rTop0 - s0.up * deckThick

        val lTop1 = s1.position - s1.right * hw1
        val rTop1 = s1.position + s1.right * hw1
        val lBot1 = lTop1 - s1.up * deckThick
        val rBot1 = rTop1 - s1.up * deckThick

        mbProps.addDoubleSidedQuad(lBot0, lBot1, rBot1, rBot0, steel, steelMat)
        mbProps.addDoubleSidedQuad(lBot0, lBot1, lTop1, lTop0, steelLight, steelMat)
        mbProps.addDoubleSidedQuad(rTop0, rTop1, rBot1, rBot0, steelLight, steelMat)

        // Sleek low-profile neon side guardrails (clean sightline like Sonic / Sega All-Stars!)
        val neonCol = if ((i / 4) % 2 == 0) Color4.fromHex(theme.accentGlowHex) else Color4.fromHex(theme.secondaryGlowHex)
        val railH = 1.15f
        val lRailTop0 = lTop0 + s0.up * railH
        val lRailTop1 = lTop1 + s1.up * railH
        val rRailTop0 = rTop0 + s0.up * railH
        val rRailTop1 = rTop1 + s1.up * railH
        mbProps.addDoubleSidedQuad(lTop0, lTop1, lRailTop1, lRailTop0, steelLight, steelMat)
        mbProps.addDoubleSidedQuad(rTop0, rTop1, rRailTop1, rRailTop0, steelLight, steelMat)
        mbEmissives.addDoubleSidedQuad(lTop0 + s0.up * 0.85f, lTop1 + s1.up * 0.85f, lRailTop1 + s1.up * 0.05f, lRailTop0 + s0.up * 0.05f, neonCol, VertexMaterial.EMISSIVE_STRONG)
        mbEmissives.addDoubleSidedQuad(rTop0 + s0.up * 0.85f, rTop1 + s1.up * 0.85f, rRailTop1 + s1.up * 0.05f, rRailTop0 + s0.up * 0.05f, neonCol, VertexMaterial.EMISSIVE_STRONG)

        // Wide, tall, completely open outer structural ribs (ZERO bars blocking the road or chase camera!)
        if (i % 10 == 0) {
            val archH = 26.0f
            val outSpread = 4.6f
            val lBase = lTop0 - s0.right * outSpread
            val rBase = rTop0 + s0.right * outSpread
            val lLegTop = lBase + s0.up * (archH * 0.72f)
            val rLegTop = rBase + s0.up * (archH * 0.72f)
            val lShoulder = s0.position - s0.right * (hw0 * 0.62f) + s0.up * archH
            val rShoulder = s0.position + s0.right * (hw0 * 0.62f) + s0.up * archH
            mbProps.addStrut(lBot0 - s0.right * outSpread, lLegTop, 0.52f, 4, steelLight, steelMat)
            mbProps.addStrut(rBot0 + s0.right * outSpread, rLegTop, 0.52f, 4, steelLight, steelMat)
            mbProps.addStrut(lLegTop, lShoulder, 0.44f, 4, steelLight, steelMat)
            mbProps.addStrut(rLegTop, rShoulder, 0.44f, 4, steelLight, steelMat)
            mbProps.addStrut(lShoulder, rShoulder, 0.42f, 4, steelLight, steelMat)
            // Subtle neon accents along outer vertical side legs only — sky & road stay crystal clear!
            mbEmissives.addStrut(lBase + s0.up * 1.4f, lLegTop - s0.up * 1.4f, 0.22f, 4, neonCol, VertexMaterial.EMISSIVE_STRONG)
            mbEmissives.addStrut(rBase + s0.up * 1.4f, rLegTop - s0.up * 1.4f, 0.22f, 4, neonCol, VertexMaterial.EMISSIVE_STRONG)
        }

        // Angled EXTERNAL A-frame foundation piers FAR OUTSIDE the deck — checked against ALL track samples!
        if (i % 14 == 0 && s0.position.y > 22f) {
            val lAnchor = lBot0 - s0.right * 3.0f
            val rAnchor = rBot0 + s0.right * 3.0f
            val lFoot = Vec3(lAnchor.x - s0.right.x * 16.5f, VALLEY_Y, lAnchor.z - s0.right.z * 16.5f)
            val rFoot = Vec3(rAnchor.x + s0.right.x * 16.5f, VALLEY_Y, rAnchor.z + s0.right.z * 16.5f)
            if (isClearOfTrack(track, lFoot, 12f)) {
                mbProps.addStrut(lFoot, lAnchor, 1.45f, 6, steel, steelMat)
            }
            if (isClearOfTrack(track, rFoot, 12f)) {
                mbProps.addStrut(rFoot, rAnchor, 1.45f, 6, steel, steelMat)
            }
        }
    }

    /**
     * Elevated steel & concrete deck + support columns strictly clear of any crossing lower track!
     */
    fun buildBridgeSupportSegment(
        mbProps: MeshBuilder,
        track: InterlagosTrack,
        s0: TrackSample,
        s1: TrackSample,
        i: Int
    ) {
        val hw0 = s0.halfWidth + 2.2f
        val hw1 = s1.halfWidth + 2.2f
        val concrete = Color4.fromHex(0x525B69)
        val deckThick = 1.65f
        val lBot0 = s0.position - s0.right * hw0 - Vec3(0f, deckThick, 0f)
        val rBot0 = s0.position + s0.right * hw0 - Vec3(0f, deckThick, 0f)
        val lBot1 = s1.position - s1.right * hw1 - Vec3(0f, deckThick, 0f)
        val rBot1 = s1.position + s1.right * hw1 - Vec3(0f, deckThick, 0f)
        mbProps.addDoubleSidedQuad(lBot0, lBot1, rBot1, rBot0, concrete, VertexMaterial.CONCRETE_MATTE)
        mbProps.addDoubleSidedQuad(lBot0, lBot1, s1.position - s1.right * hw1, s0.position - s0.right * hw0, concrete, VertexMaterial.CONCRETE_MATTE)
        mbProps.addDoubleSidedQuad(s0.position + s0.right * hw0, s1.position + s1.right * hw1, rBot1, rBot0, concrete, VertexMaterial.CONCRETE_MATTE)

        // Piers strictly positioned OUTSIDE the deck edge & verified clear of ALL lower track segments!
        if (i % 10 == 0 && s0.position.y > 7f && s0.sectorName != "PONTE DE SUZUKA") {
            val lTop = s0.position - s0.right * (s0.halfWidth + 3.2f) - Vec3(0f, deckThick * 0.6f, 0f)
            val rTop = s0.position + s0.right * (s0.halfWidth + 3.2f) - Vec3(0f, deckThick * 0.6f, 0f)
            val lFoot = Vec3(lTop.x, VALLEY_Y, lTop.z)
            val rFoot = Vec3(rTop.x, VALLEY_Y, rTop.z)
            if (isClearOfTrack(track, lFoot, 10.5f)) {
                mbProps.addStrut(lFoot, lTop, 1.15f, 6, concrete, VertexMaterial.CONCRETE_MATTE)
            }
            if (isClearOfTrack(track, rFoot, 10.5f)) {
                mbProps.addStrut(rFoot, rTop, 1.15f, 6, concrete, VertexMaterial.CONCRETE_MATTE)
            }
        }
    }

    /**
     * Glowing chevron Nitro Boost Strip directly on the asphalt (works upside-down on the 360° loop!).
     */
    fun buildBoostPadMesh(mbEmissives: MeshBuilder, track: InterlagosTrack, pad: TrackBoostPad) {
        val s = track.sampleAtProgress(pad.progress)
        val center = s.position + s.right * pad.lateralOffset + s.up * 0.08f
        val hw = pad.halfWidth
        val hl = pad.halfLength
        val cyan = Color4.fromHex(0x00F0FF)
        val orange = Color4.fromHex(0xFF7B00)
        val emMat = VertexMaterial.EMISSIVE_STRONG

        // 3 forward-pointing chevrons along the pad
        for (c in -1..1) {
            val shift = c * (hl * 0.60f)
            val baseC = center + s.forward * shift
            val tip = baseC + s.forward * (hl * 0.34f)
            val tailL = baseC - s.right * hw - s.forward * (hl * 0.14f)
            val tailR = baseC + s.right * hw - s.forward * (hl * 0.14f)
            val midBack = baseC - s.forward * (hl * 0.02f)
            val col = if (c == 0) orange else cyan
            mbEmissives.addDoubleSidedQuad(tailL, midBack, tip, tip - s.right * 0.35f, col, emMat)
            mbEmissives.addDoubleSidedQuad(midBack, tailR, tip + s.right * 0.35f, tip, col, emMat)
        }
    }

    /**
     * Signature trackside landmark unique to each real-world circuit.
     */
    fun buildCircuitLandmark(
        mbProps: MeshBuilder,
        mbEmissives: MeshBuilder,
        track: InterlagosTrack,
        chunkStart: Int,
        chunkEnd: Int
    ) {
        val samples = track.samples
        val n = samples.size
        when (track.theme.biome) {
            TrackBiome.TEXAS_HILLS -> {
                // Iconic Austin red-and-white spiral Observation Tower — grounded & clear of track!
                val idx = (n * 0.72f).toInt()
                if (idx in chunkStart until chunkEnd) {
                    val s = samples[idx]
                    val pos = s.position - s.right * (s.halfWidth + 52f)
                    if (isClearOfTrack(track, pos, 18f)) {
                        val groundBaseY = minOf(pos.y, VALLEY_Y) - 4.0f
                        val shaftBot = Vec3(pos.x, groundBaseY, pos.z)
                        val shaftH = (pos.y - groundBaseY) + 42f
                        val red = Color4.fromHex(0xC8242C)
                        val white = Color4.fromHex(0xF1F5F9)
                        mbProps.addLatheY(shaftBot, listOf(6.2f to 0f, 3.2f to shaftH, 6.2f to shaftH + 16f, 6.2f to shaftH + 20f, 1.0f to shaftH + 26f), 10, white, VertexMaterial.STEEL_STRUCT, capTop = true)
                        mbProps.addLatheY(pos + Vec3(0f, 18f, 0f), listOf(4.8f to 0f, 5.2f to 2.0f, 2.2f to 46f), 8, red, VertexMaterial.PAINT_TOOL)
                        mbEmissives.addChamferedPrism(pos + Vec3(0f, 61.5f, 0f), 6.5f, 0.8f, 6.5f, 0.1f, Color4.fromHex(0xFFB703), VertexMaterial.EMISSIVE_STRONG)
                    }
                }
            }
            TrackBiome.SUZUKA_JAPAN -> {
                // Iconic illuminated Suzuka Ferris Wheel — legs grounded below VALLEY_Y!
                val idx = (n * 0.12f).toInt()
                if (idx in chunkStart until chunkEnd) {
                    val s = samples[idx]
                    val yaw = atan2(s.forward.x, s.forward.z)
                    val base = s.position + s.right * (s.halfWidth + 68f)
                    val groundBaseY = minOf(base.y, VALLEY_Y) - 4.0f
                    val hub = base + Vec3(0f, 44f, 0f)
                    val steel = Color4.fromHex(0xCBD5E1)
                    val r = 34f
                    val lFoot = Vec3(base.x - s.right.x * 16f, groundBaseY, base.z - s.right.z * 16f)
                    val rFoot = Vec3(base.x + s.right.x * 16f, groundBaseY, base.z + s.right.z * 16f)
                    mbProps.addStrut(lFoot, hub, 1.4f, 6, steel, VertexMaterial.STEEL_STRUCT)
                    mbProps.addStrut(rFoot, hub, 1.4f, 6, steel, VertexMaterial.STEEL_STRUCT)
                    val segs = 18
                    for (k in 0 until segs) {
                        val a0 = (k.toFloat() / segs) * 2f * PI.toFloat()
                        val a1 = ((k + 1).toFloat() / segs) * 2f * PI.toFloat()
                        val p0 = hub + Vec3(cos(a0) * r, sin(a0) * r, 0f).rotateY(yaw)
                        val p1 = hub + Vec3(cos(a1) * r, sin(a1) * r, 0f).rotateY(yaw)
                        mbProps.addStrut(p0, p1, 0.9f, 4, steel, VertexMaterial.STEEL_STRUCT)
                        val glow = if (k % 2 == 0) Color4.fromHex(0xFF7B54) else Color4.fromHex(0xF472B6)
                        mbEmissives.addChamferedPrism(p0, 1.5f, 1.5f, 1.5f, 0.2f, glow, VertexMaterial.EMISSIVE_STRONG)
                    }
                }
            }
            TrackBiome.TROPICAL_JUNGLE -> {
                // Iconic cantilevered curved white grandstand wings — SOLIDLY supported by concrete podium & steel piers!
                val startIdx = samples.indexOfFirst { it.sectorName == "LARGADA / CHEGADA" }.coerceAtLeast(15)
                if (startIdx in chunkStart until chunkEnd) {
                    val s = samples[startIdx]
                    val yaw = atan2(s.forward.x, s.forward.z)
                    val base = s.position - s.right * (s.halfWidth + 32f)
                    val footY = minOf(base.y, VALLEY_Y) - 6.0f
                    val podiumH = (base.y + 4.5f - footY).coerceAtLeast(10f)
                    val steelDark = Color4.fromHex(0x334155)
                    val deckDark = Color4.fromHex(0x2E3B46)
                    // Grounded concrete podium base
                    mbProps.addChamferedPrism(Vec3(base.x, footY + podiumH * 0.5f, base.z), 9.5f, podiumH * 0.5f, 36f, 0.3f, deckDark, VertexMaterial.CONCRETE_MATTE, rotY = yaw)
                    // Heavy steel columns connecting podium up to the cantilevered white wing roof
                    for (zOff in listOf(-30f, -15f, 0f, 15f, 30f)) {
                        val colBot = Vec3(0f, 0f, zOff).rotateY(yaw) + Vec3(base.x, base.y + 2f, base.z)
                        val colTop = Vec3(-2.5f, 15.8f, zOff).rotateY(yaw) + Vec3(base.x, base.y, base.z)
                        mbProps.addIBeam(colBot, colTop, 0.95f, 0.95f, 0.16f, 0.18f, steelDark, VertexMaterial.STEEL_STRUCT)
                    }
                    mbProps.addChamferedPrism(base + Vec3(0f, 16f, 0f), 11f, 0.55f, 38f, 0.2f, Color4.fromHex(0xE8EEF2), VertexMaterial.PAINT_TOOL, rotZ = 0.22f, rotY = yaw)
                    mbEmissives.addChamferedPrism(Vec3(10.2f, 18.2f, 0f).rotateY(yaw) + base, 0.35f, 0.45f, 38f, 0.05f, Color4.fromHex(0x10B981), VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
                }
            }
            else -> Unit
        }
    }
}
