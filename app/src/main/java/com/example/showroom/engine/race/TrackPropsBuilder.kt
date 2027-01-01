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
    private fun addGroundShadowDisc(mbShadows: MeshBuilder, base: Vec3, radiusX: Float, radiusZ: Float) {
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
            mbShadows.addTri(center, p1, p0, shadowCol, shadowMat, customNormal = up)
        }
    }

    private fun pickTrees9Species(biome: TrackBiome, seed: Int): Trees9Species {
        val idx = (seed and 0x7FFFFFFF)
        return when (biome) {
            TrackBiome.INTERLAGOS_SP -> when (idx % 6) {
                0 -> Trees9Species.MOSSY_GIANT
                1 -> Trees9Species.JUNGLE_CANOPY
                2 -> Trees9Species.SPRUCE
                3 -> Trees9Species.WALNUT
                4 -> Trees9Species.OAK_SHRUB
                else -> Trees9Species.SONNERAT
            }
            TrackBiome.MONZA_ROYAL_PARK -> when (idx % 5) {
                0 -> Trees9Species.MOSSY_GIANT
                1 -> Trees9Species.WALNUT
                2 -> Trees9Species.REDWOOD
                3 -> Trees9Species.SPRUCE
                else -> Trees9Species.OAK_SHRUB
            }
            TrackBiome.MEDITERRANEAN -> when (idx % 5) {
                0 -> Trees9Species.POPLAR
                1 -> Trees9Species.SONNERAT
                2 -> Trees9Species.SPRUCE
                3 -> Trees9Species.WALNUT
                else -> Trees9Species.OAK_SHRUB
            }
            TrackBiome.TROPICAL_JUNGLE -> when (idx % 5) {
                0 -> Trees9Species.JUNGLE_CANOPY
                1 -> Trees9Species.MOSSY_GIANT
                2 -> Trees9Species.SONNERAT
                3 -> Trees9Species.REDWOOD
                else -> Trees9Species.OAK_SHRUB
            }
            TrackBiome.SUZUKA_JAPAN -> when (idx % 5) {
                0 -> Trees9Species.SPRUCE
                1 -> Trees9Species.REDWOOD
                2 -> Trees9Species.WALNUT
                3 -> Trees9Species.POPLAR
                else -> Trees9Species.OAK_SHRUB
            }
            TrackBiome.TEXAS_HILLS -> when (idx % 5) {
                0 -> Trees9Species.SONNERAT
                1 -> Trees9Species.WALNUT
                2 -> Trees9Species.OAK_SHRUB
                3 -> Trees9Species.MOSSY_GIANT
                else -> Trees9Species.POPLAR
            }
            TrackBiome.MODERN_SHANGHAI -> when (idx % 5) {
                0 -> Trees9Species.SPRUCE
                1 -> Trees9Species.MOSSY_GIANT
                2 -> Trees9Species.POPLAR
                3 -> Trees9Species.WALNUT
                else -> Trees9Species.OAK_SHRUB
            }
            else -> Trees9Species.MOSSY_GIANT
        }
    }

    private fun tintColor(c: Color4, mulR: Float, mulG: Float, mulB: Float): Color4 = Color4(
        (c.r * mulR).coerceIn(0f, 1f),
        (c.g * mulG).coerceIn(0f, 1f),
        (c.b * mulB).coerceIn(0f, 1f),
        1f
    )

    private fun addTaperedBranch(
        mb: MeshBuilder,
        p0: Vec3,
        r0: Float,
        p1: Vec3,
        r1: Float,
        sides: Int,
        color: Color4,
        mat: VertexMaterial
    ) {
        val dir = p1 - p0
        val len = dir.length()
        if (len < 0.05f) return
        val axis = dir * (1f / len)
        val ref = if (kotlin.math.abs(axis.y) < 0.85f) Vec3.UP else Vec3(1f, 0f, 0f)
        val sideU = axis.cross(ref).normalized()
        val sideV = axis.cross(sideU).normalized()

        val ring0 = Array(sides) { Vec3.ZERO }
        val ring1 = Array(sides) { Vec3.ZERO }
        val norms = Array(sides) { Vec3.ZERO }
        for (i in 0 until sides) {
            val a = (i * 2.0 * PI / sides).toFloat()
            val n = sideU * cos(a) + sideV * sin(a)
            norms[i] = n
            ring0[i] = p0 + n * r0
            ring1[i] = p1 + n * r1
        }
        val darkBase = tintColor(color, 0.78f, 0.76f, 0.74f)
        for (i in 0 until sides) {
            val j = (i + 1) % sides
            mb.addVertex(ring0[i], norms[i], darkBase, mat)
            mb.addVertex(ring0[j], norms[j], darkBase, mat)
            mb.addVertex(ring1[j], norms[j], color, mat)

            mb.addVertex(ring0[i], norms[i], darkBase, mat)
            mb.addVertex(ring1[j], norms[j], color, mat)
            mb.addVertex(ring1[i], norms[i], color, mat)
        }
    }

    /** Organic 10-triangle faceted foliage cluster with sunlit crown & shaded underside AO. */
    private fun addFoliagePuff(
        mb: MeshBuilder,
        center: Vec3,
        rx: Float,
        ry: Float,
        rz: Float,
        color: Color4,
        mat: VertexMaterial,
        phaseAngle: Float
    ) {
        val segs = 5
        val topPos = Vec3(center.x, center.y + ry, center.z)
        val botPos = Vec3(center.x, center.y - ry * 0.86f, center.z)
        val topCol = tintColor(color, 1.13f, 1.12f, 1.06f)
        val botCol = tintColor(color, 0.68f, 0.72f, 0.70f)
        val topNorm = Vec3.UP
        val botNorm = Vec3(0f, -1f, 0f)

        val eqPos = Array(segs) { Vec3.ZERO }
        val eqNorm = Array(segs) { Vec3.ZERO }
        val eqCol = Array(segs) { color }
        for (i in 0 until segs) {
            val a = phaseAngle + (i * 2.0 * PI / segs).toFloat()
            val ca = cos(a)
            val sa = sin(a)
            val yBob = if (i % 2 == 0) 0.14f * ry else -0.10f * ry
            eqPos[i] = Vec3(center.x + ca * rx, center.y + yBob, center.z + sa * rz)
            eqNorm[i] = Vec3(ca, 0.34f + (if (i % 2 == 0) 0.12f else -0.08f), sa).normalized()
            val shade = if (i % 2 == 0) 1.02f else 0.90f
            eqCol[i] = tintColor(color, shade, shade, shade)
        }
        for (i in 0 until segs) {
            val j = (i + 1) % segs
            // Upper sunlit cap triangle
            mb.addVertex(topPos, topNorm, topCol, mat)
            mb.addVertex(eqPos[j], eqNorm[j], eqCol[j], mat)
            mb.addVertex(eqPos[i], eqNorm[i], eqCol[i], mat)
            // Lower shaded bowl triangle
            mb.addVertex(botPos, botNorm, botCol, mat)
            mb.addVertex(eqPos[i], eqNorm[i], eqCol[i], mat)
            mb.addVertex(eqPos[j], eqNorm[j], eqCol[j], mat)
        }
    }

    fun buildBiomeTree(
        mb: MeshBuilder,
        base: Vec3,
        biome: TrackBiome,
        scale: Float,
        seed: Int,
        mbShadows: MeshBuilder = mb
    ) {
        if (biome == TrackBiome.MONACO_HARBOR || biome == TrackBiome.SILVERSTONE_METRO || biome == TrackBiome.INDUSTRIAL_DOCKS) {
            // Urban & industrial dock tracks use buildings/skyscrapers/containers instead of forest trees
            return
        }
        val species = pickTrees9Species(biome, seed)
        val model = Trees9Catalog.get(species)
        val matte = VertexMaterial.CONCRETE_MATTE

        // Golden-angle yaw rotation & subtle size/tone variation make every forest tree feel unique
        val rotY = (seed * 2.399963f)
        val cy = cos(rotY)
        val sy = sin(rotY)
        val instScale = scale * (0.90f + ((seed * 7 and 0x7FFFFFFF) % 5) * 0.055f)
        val sr = (model.canopyRadius * instScale).coerceAtLeast(2.4f)
        addGroundShadowDisc(mbShadows, base, sr * 1.18f, sr * 0.96f)

        val barkCol = Color4.fromHex(model.barkHex)
        val isSakura = biome == TrackBiome.SUZUKA_JAPAN && (seed and 0x7FFFFFFF) % 5 == 0
        val jitter = 0.92f + ((seed * 13 and 0x7FFFFFFF) % 7) * 0.025f

        fun xf(x: Float, y: Float, z: Float): Vec3 {
            val sx = x * instScale
            val sz = z * instScale
            return Vec3(
                base.x + sx * cy - sz * sy,
                base.y + y * instScale,
                base.z + sx * sy + sz * cy
            )
        }

        // Branching 3D trunk & limbs extracted from trees9.obj
        for (bi in model.branches.indices) {
            val br = model.branches[bi]
            val p0 = xf(br.x0, br.y0, br.z0)
            val p1 = xf(br.x1, br.y1, br.z1)
            val sides = if (bi == 0) 5 else 4
            addTaperedBranch(mb, p0, br.r0 * instScale, p1, br.r1 * instScale, sides, barkCol, matte)
        }

        // Asymmetric multi-cluster foliage crown sampled from Texture/*.jpg
        for (pi in model.puffs.indices) {
            val pf = model.puffs[pi]
            val rawCol = if (isSakura) {
                if (pi % 2 == 0) Color4.fromHex(0xE89BB5) else Color4.fromHex(0xF5C2D4)
            } else {
                Color4.fromHex(pf.colorHex)
            }
            val puffCol = tintColor(rawCol, jitter, jitter * 1.01f, jitter * 0.98f)
            addFoliagePuff(
                mb = mb,
                center = xf(pf.cx, pf.cy, pf.cz),
                rx = pf.rx * instScale,
                ry = pf.ry * instScale,
                rz = pf.rz * instScale,
                color = puffCol,
                mat = matte,
                phaseAngle = rotY + pi * 0.55f
            )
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

    /** Colorful stacked shipping containers framing the Long Beach harbor apron (low-poly for M55 FPS). */
    fun buildDockContainerStack(
        mbProps: MeshBuilder,
        base: Vec3,
        rotY: Float,
        seed: Int,
        mbShadows: MeshBuilder = mbProps
    ) {
        val palette = longArrayOf(0x9E2A2B, 0x1D5D73, 0xC68B1B, 0x2B4162, 0x3F6A4A, 0x6B3E2E)
        val tiers = 1 + ((seed * 3) % 3)
        val len = 12.2f
        val wid = 2.9f
        val h = 2.8f
        addGroundShadowDisc(mbShadows, base, 6.2f, 8.6f)
        for (t in 0 until tiers) {
            val col = Color4.fromHex(palette[(seed + t * 2) % palette.size])
            val cY = h * 0.5f + t * h
            mbProps.addChamferedPrism(
                base + Vec3(0f, cY, 0f),
                wid * 0.5f, h * 0.48f, len * 0.5f, 0.12f,
                col, VertexMaterial.STEEL_STRUCT, rotY = rotY
            )
            // Twin side-by-side container on lower tiers for dense port yard silhouette
            if (t == 0 && (seed % 2 == 0)) {
                val side = Vec3(3.3f, 0f, 0f).rotateY(rotY)
                val col2 = Color4.fromHex(palette[(seed + 4) % palette.size])
                mbProps.addChamferedPrism(
                    base + side + Vec3(0f, cY, 0f),
                    wid * 0.5f, h * 0.48f, len * 0.5f, 0.12f,
                    col2, VertexMaterial.STEEL_STRUCT, rotY = rotY
                )
            }
        }
    }

    /** Towering harbor gantry crane silhouette inspired by Blur's Docks & Long Beach port. */
    fun buildHarborGantryCrane(
        mbProps: MeshBuilder,
        mbEmissives: MeshBuilder,
        base: Vec3,
        rotY: Float,
        seed: Int
    ) {
        val steelCol = if (seed % 2 == 0) Color4.fromHex(0xB45309) else Color4.fromHex(0x334155)
        val darkCol = Color4.fromHex(0x1E293B)
        fun p(local: Vec3): Vec3 = local.rotateY(rotY) + base
        val craneH = 38f
        // Four grounded A-frame legs
        for (lx in listOf(-6.5f, 6.5f)) {
            for (lz in listOf(-5.5f, 5.5f)) {
                mbProps.addIBeam(
                    p(Vec3(lx, -2f, lz)),
                    p(Vec3(lx * 0.55f, craneH, lz * 0.65f)),
                    0.85f, 0.85f, 0.16f, 0.16f,
                    steelCol, VertexMaterial.STEEL_STRUCT
                )
            }
        }
        // Horizontal portal bridge & long waterfront boom
        mbProps.addChamferedPrism(p(Vec3(0f, 18f, 0f)), 5.8f, 1.4f, 6.0f, 0.2f, darkCol, VertexMaterial.STEEL_STRUCT, rotY = rotY)
        mbProps.addChamferedPrism(p(Vec3(12f, craneH - 1.5f, 0f)), 28f, 1.35f, 2.2f, 0.2f, steelCol, VertexMaterial.STEEL_STRUCT, rotY = rotY)
        // Upper apex mast & amber aviation beacons
        mbProps.addStrut(p(Vec3(-3.5f, craneH, 0f)), p(Vec3(0f, craneH + 14f, 0f)), 0.65f, 6, steelCol, VertexMaterial.STEEL_STRUCT)
        mbProps.addStrut(p(Vec3(3.5f, craneH, 0f)), p(Vec3(0f, craneH + 14f, 0f)), 0.65f, 6, steelCol, VertexMaterial.STEEL_STRUCT)
        mbProps.addStrut(p(Vec3(0f, craneH + 14f, 0f)), p(Vec3(36f, craneH - 1.2f, 0f)), 0.28f, 4, darkCol, VertexMaterial.STEEL_STRUCT)
        mbEmissives.addChamferedPrism(p(Vec3(0f, craneH + 14.5f, 0f)), 0.85f, 0.85f, 0.85f, 0.1f, Color4.fromHex(0xFF6B00), VertexMaterial.EMISSIVE_STRONG)
        mbEmissives.addChamferedPrism(p(Vec3(38f, craneH - 0.5f, 0f)), 0.65f, 0.65f, 0.65f, 0.1f, Color4.fromHex(0xFF3333), VertexMaterial.EMISSIVE_STRONG)
    }

    /**
     * Illuminated arched concrete mountain/harbor tunnel shell (distinct styling for Monaco, Suzuka & Blur Dock warehouse!).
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
        if (theme.biome == TrackBiome.INDUSTRIAL_DOCKS) {
            // Massive Blur-style vaulted steel-truss industrial dock warehouse bay with skylight roof panels & warm floodlights!
            val wallH = 7.6f
            val roofH = 14.8f
            val hw0 = s0.halfWidth + 8.6f
            val hw1 = s1.halfWidth + 8.6f
            val steelFrame = Color4.fromHex(0x28303B)
            val wallDark = if ((i / 2) % 2 == 0) Color4.fromHex(0x3B4148) else Color4.fromHex(0x30363D)
            val roofMetal = Color4.fromHex(0x232A33)
            val skylightGlow = Color4.fromHex(0xB8CBE0)
            val sodiumLamp = Color4.fromHex(0xFFC266)
            val mat = VertexMaterial.STEEL_STRUCT
            val skyMat = VertexMaterial(0f, 0.35f, emissive = 0.78f, clearCoat = 0.3f)

            val lB0 = s0.position - s0.right * hw0
            val lB1 = s1.position - s1.right * hw1
            val lW0 = lB0 + Vec3(0f, wallH, 0f)
            val lW1 = lB1 + Vec3(0f, wallH, 0f)
            val lS0 = s0.position - s0.right * (hw0 * 0.56f) + Vec3(0f, roofH - 1.4f, 0f)
            val lS1 = s1.position - s1.right * (hw1 * 0.56f) + Vec3(0f, roofH - 1.4f, 0f)

            val rB0 = s0.position + s0.right * hw0
            val rB1 = s1.position + s1.right * hw1
            val rW0 = rB0 + Vec3(0f, wallH, 0f)
            val rW1 = rB1 + Vec3(0f, wallH, 0f)
            val rS0 = s0.position + s0.right * (hw0 * 0.56f) + Vec3(0f, roofH - 1.4f, 0f)
            val rS1 = s1.position + s1.right * (hw1 * 0.56f) + Vec3(0f, roofH - 1.4f, 0f)

            val cT0 = s0.position + Vec3(0f, roofH, 0f)
            val cT1 = s1.position + Vec3(0f, roofH, 0f)

            // High warehouse corrugated walls & vaulted ceiling bay
            mbProps.addDoubleSidedQuad(lB0, lB1, lW1, lW0, wallDark, mat)
            mbProps.addDoubleSidedQuad(rW0, rW1, rB1, rB0, wallDark, mat)
            mbProps.addDoubleSidedQuad(lW0, lW1, lS1, lS0, roofMetal, mat)
            mbProps.addDoubleSidedQuad(lS0, lS1, cT1, cT0, if ((i / 3) % 2 == 0) skylightGlow else roofMetal, if ((i / 3) % 2 == 0) skyMat else mat)
            mbProps.addDoubleSidedQuad(cT0, cT1, rS1, rS0, if ((i / 3) % 2 == 0) skylightGlow else roofMetal, if ((i / 3) % 2 == 0) skyMat else mat)
            mbProps.addDoubleSidedQuad(rS0, rS1, rW1, rW0, roofMetal, mat)

            // Ribbed structural steel I-beam arches & warm industrial sodium floodlights!
            if (i % 4 == 0) {
                mbProps.addIBeam(lB0, lW0, 0.72f, 0.72f, 0.14f, 0.16f, steelFrame, mat)
                mbProps.addIBeam(rB0, rW0, 0.72f, 0.72f, 0.14f, 0.16f, steelFrame, mat)
                mbProps.addStrut(lW0, lS0, 0.36f, 4, steelFrame, mat)
                mbProps.addStrut(lS0, cT0, 0.36f, 4, steelFrame, mat)
                mbProps.addStrut(cT0, rS0, 0.36f, 4, steelFrame, mat)
                mbProps.addStrut(rS0, rW0, 0.36f, 4, steelFrame, mat)
                // Cross tie-beam steel truss
                mbProps.addStrut(lW0 + Vec3(0f, 0.6f, 0f), rW0 + Vec3(0f, 0.6f, 0f), 0.24f, 4, steelFrame, mat)

                val yaw = atan2(s0.forward.x, s0.forward.z)
                val lampMid = s0.position + Vec3(0f, roofH - 2.6f, 0f)
                val lampL = s0.position - s0.right * (hw0 * 0.45f) + Vec3(0f, wallH + 2.1f, 0f)
                val lampR = s0.position + s0.right * (hw0 * 0.45f) + Vec3(0f, wallH + 2.1f, 0f)
                mbEmissives.addChamferedPrism(lampMid, 1.8f, 0.16f, 0.85f, 0.04f, sodiumLamp, VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
                mbEmissives.addChamferedPrism(lampL, 1.1f, 0.14f, 0.65f, 0.04f, sodiumLamp, VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
                mbEmissives.addChamferedPrism(lampR, 1.1f, 0.14f, 0.65f, 0.04f, sodiumLamp, VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
                // Bright yellow/orange dock side safety stripes on pillars
                mbEmissives.addChamferedPrism(lB0 + s0.right * 0.6f + Vec3(0f, 2.8f, 0f), 0.16f, 0.24f, 0.72f, 0.02f, Color4.fromHex(0xF59E0B), VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
                mbEmissives.addChamferedPrism(rB0 - s0.right * 0.6f + Vec3(0f, 2.8f, 0f), 0.16f, 0.24f, 0.72f, 0.02f, Color4.fromHex(0xF59E0B), VertexMaterial.EMISSIVE_STRONG, rotY = yaw)
            }
            return
        }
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
            TrackBiome.INDUSTRIAL_DOCKS -> {
                // Iconic twin Long Beach cargo crane landmark beside the harbor straight!
                val idx = (n * 0.18f).toInt() % n
                if (idx in chunkStart until chunkEnd) {
                    val s = samples[idx]
                    val yaw = atan2(s.forward.x, s.forward.z)
                    val base = s.position - s.right * (s.halfWidth + 46f)
                    if (isClearOfTrack(track, base, 20f)) {
                        buildHarborGantryCrane(mbProps, mbEmissives, Vec3(base.x, VALLEY_Y, base.z), yaw + 0.5f, 0)
                        buildHarborGantryCrane(mbProps, mbEmissives, Vec3(base.x + 28f, VALLEY_Y, base.z + 18f), yaw + 0.5f, 1)
                    }
                }
            }
            else -> Unit
        }
    }
}
