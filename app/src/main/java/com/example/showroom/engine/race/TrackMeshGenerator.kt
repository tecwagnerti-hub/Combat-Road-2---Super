package com.example.showroom.engine.race

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.MeshData
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class GeneratedHorizon(
    val horizon: MeshData,
    val skyDome: MeshData
)

data class TrackChunkBounds(
    val index: Int,
    val centerX: Float,
    val centerZ: Float,
    val radius: Float
)

data class GeneratedTrackChunk(
    val index: Int,
    val asphalt: MeshData,
    val roadDetails: MeshData,
    val props: MeshData,
    val emissives: MeshData
)

/**
 * Chunk-streaming procedural circuit generator for the 2.5x Interlagos-inspired track (~7.0 km).
 * Uses 20 compact chunks (~350m each) with 3D bounding spheres for hitch-free distance streaming,
 * plus dashed centerline stripes and grounded roadside bollards/trees for crisp high-speed optical flow.
 */
object TrackMeshGenerator {

    const val NUM_CHUNKS = 20

    private const val VALLEY_Y = -2.0f
    private const val FLOODLIGHT_STEP = 26
    private const val FLOODLIGHT_OFFSET = 10.6f
    private const val TREE_STEP = 12
    private const val BOLLARD_STEP = 8

    fun computeChunkBounds(
        track: InterlagosTrack,
        numChunks: Int = NUM_CHUNKS
    ): Array<TrackChunkBounds> {
        val samples = track.samples
        val n = samples.size
        return Array(numChunks) { idx ->
            val startIdx = (idx * n) / numChunks
            val endIdx = ((idx + 1) * n) / numChunks
            var minX = Float.POSITIVE_INFINITY
            var maxX = Float.NEGATIVE_INFINITY
            var minZ = Float.POSITIVE_INFINITY
            var maxZ = Float.NEGATIVE_INFINITY
            for (i in startIdx until endIdx) {
                val p = samples[i].position
                if (p.x < minX) minX = p.x
                if (p.x > maxX) maxX = p.x
                if (p.z < minZ) minZ = p.z
                if (p.z > maxZ) maxZ = p.z
            }
            val cx = (minX + maxX) * 0.5f
            val cz = (minZ + maxZ) * 0.5f
            var maxR = 24f
            for (i in startIdx until endIdx) {
                val s = samples[i]
                val dx = s.position.x - cx
                val dz = s.position.z - cz
                val r = sqrt(dx * dx + dz * dz) + s.halfWidth + 36f
                if (r > maxR) maxR = r
            }
            TrackChunkBounds(index = idx, centerX = cx, centerZ = cz, radius = maxR)
        }
    }

    fun generateHorizon(track: InterlagosTrack): GeneratedHorizon {
        return GeneratedHorizon(
            horizon = buildHorizonMesh(track),
            skyDome = buildSkyDome()
        )
    }

    fun generateChunk(
        track: InterlagosTrack,
        chunkIndex: Int,
        numChunks: Int = NUM_CHUNKS
    ): GeneratedTrackChunk {
        val samples = track.samples
        val n = samples.size
        val safeIdx = ((chunkIndex % numChunks) + numChunks) % numChunks
        val startIdx = (safeIdx * n) / numChunks
        val endIdx = ((safeIdx + 1) * n) / numChunks

        val mbAsphalt = MeshBuilder()
        val mbDetails = MeshBuilder()
        val mbProps = MeshBuilder()
        val mbEmissives = MeshBuilder()

        val asphaltDark = Color4.fromHex(0x1C2026)
        val asphaltLight = Color4.fromHex(0x21262D)
        val grooveCol = Color4.fromHex(0x16191F)
        val asphaltLine = Color4.fromHex(0xDCE3EB)
        val centerDash = Color4.fromHex(0xA4B0BE)
        val kerbGreen = Color4.fromHex(0x1F8A4C)
        val kerbYellow = Color4.fromHex(0xF2C12E)
        val kerbWhite = Color4.fromHex(0xE8EEF5)
        val grassNear = Color4.fromHex(0x2A4728)
        val grassAlt = Color4.fromHex(0x223A21)
        val grassDeep = Color4.fromHex(0x1A2F1C)
        val cliffRock = Color4.fromHex(0x3D434B)
        val cliffWarm = Color4.fromHex(0x4E4742)
        val ridgeGreen = Color4.fromHex(0x243E25)
        val ridgeHigh = Color4.fromHex(0x2E3B32)
        val gravel = Color4.fromHex(0x6D6659)
        val barrierTop = Color4.fromHex(0xBAC5D4)
        val barrierDark = Color4.fromHex(0x525D6D)
        val steelCol = Color4.fromHex(0x2D3746)
        val accentOrange = Color4.fromHex(0xFF5E1A)
        val glowAmber = Color4.fromHex(0xFF9F1C)
        val glowCyan = Color4.fromHex(0xD8F2FF)
        val reflectorOrange = Color4.fromHex(0xFF8A2B)

        val roadMat = VertexMaterial(metallic = 0f, roughness = 0.98f, emissive = 0f, clearCoat = 0f)
        val kerbMat = VertexMaterial(metallic = 0f, roughness = 0.85f, emissive = 0f, clearCoat = 0f)
        val grassMat = VertexMaterial(metallic = 0f, roughness = 0.96f, emissive = 0f, clearCoat = 0f)
        val railMat = VertexMaterial.STEEL_STRUCT
        val matteMat = VertexMaterial.CONCRETE_MATTE

        val startFinishIdx = samples.indexOfFirst { it.sectorName == "LARGADA / CHEGADA" }.coerceAtLeast(15)

        for (i in startIdx until endIdx) {
            val s0 = samples[i]
            val s1 = samples[(i + 1) % n]

            val hw0 = s0.halfWidth
            val hw1 = s1.halfWidth
            val r0 = s0.right
            val r1 = s1.right

            // Pure matte asphalt ribbon (3 lateral strips for subtle racing groove)
            val baseCol = if ((i / 2) % 2 == 0) asphaltDark else asphaltLight
            val inner0 = hw0 * 0.46f
            val inner1 = hw1 * 0.46f
            val lineW = 0.38f

            val p0LL = s0.position - r0 * hw0
            val p0IL = s0.position - r0 * inner0
            val p0IR = s0.position + r0 * inner0
            val p0RR = s0.position + r0 * hw0

            val p1LL = s1.position - r1 * hw1
            val p1IL = s1.position - r1 * inner1
            val p1IR = s1.position + r1 * inner1
            val p1RR = s1.position + r1 * hw1

            val d0 = s0.distance
            val d1 = if (s1.distance < s0.distance) track.totalLength else s1.distance

            mbAsphalt.addQuadUv(
                p0LL, p1LL, p1IL, p0IL,
                -hw0, d0, -hw1, d1, -inner1, d1, -inner0, d0,
                baseCol, roadMat
            )
            mbAsphalt.addQuadUv(
                p0IL, p1IL, p1IR, p0IR,
                -inner0, d0, -inner1, d1, inner1, d1, inner0, d0,
                grooveCol, roadMat
            )
            mbAsphalt.addQuadUv(
                p0IR, p1IR, p1RR, p0RR,
                inner0, d0, inner1, d1, hw1, d1, hw0, d0,
                baseCol, roadMat
            )

            // Crisp white track edge boundary lines
            val yOff = Vec3(0f, 0.032f, 0f)
            mbDetails.addQuad(
                p0LL + yOff, p1LL + yOff,
                s1.position - r1 * (hw1 - lineW) + yOff,
                s0.position - r0 * (hw0 - lineW) + yOff,
                asphaltLine, kerbMat
            )
            mbDetails.addQuad(
                s0.position + r0 * (hw0 - lineW) + yOff,
                s1.position + r1 * (hw1 - lineW) + yOff,
                p1RR + yOff, p0RR + yOff,
                asphaltLine, kerbMat
            )

            // Subtle dashed centerline markers for strong optical speed cues at 250+ km/h
            if (i % 4 < 2 && i != startFinishIdx && i != (startFinishIdx + 1) % n) {
                val dashHW = 0.16f
                val yDash = Vec3(0f, 0.030f, 0f)
                mbDetails.addQuad(
                    s0.position - r0 * dashHW + yDash,
                    s1.position - r1 * dashHW + yDash,
                    s1.position + r1 * dashHW + yDash,
                    s0.position + r0 * dashHW + yDash,
                    centerDash, kerbMat
                )
            }

            // Start / Finish checkered strip across Reta dos Boxes
            if (i == startFinishIdx || i == (startFinishIdx + 1) % n) {
                val cols = 10
                for (c in 0 until cols) {
                    val t0 = -1f + (c * 2f / cols)
                    val t1 = -1f + ((c + 1) * 2f / cols)
                    val sqCol = if ((c + i) % 2 == 0) asphaltLine else Color4.fromHex(0x111419)
                    val yCheck = Vec3(0f, 0.055f, 0f)
                    mbDetails.addQuad(
                        s0.position + r0 * (hw0 * t0) + yCheck,
                        s1.position + r1 * (hw1 * t0) + yCheck,
                        s1.position + r1 * (hw1 * t1) + yCheck,
                        s0.position + r0 * (hw0 * t1) + yCheck,
                        sqCol, kerbMat
                    )
                }
            }

            // Iconic Interlagos-inspired Green / Yellow / White Vibradores (kerbs)
            val kerbW = 1.55f
            val kerbLift = Vec3(0f, 0.13f, 0f)
            val kColor = when (i % 3) {
                0 -> kerbGreen
                1 -> kerbYellow
                else -> kerbWhite
            }
            if (s0.kerbLeft) {
                mbDetails.addQuad(
                    s0.position - r0 * (hw0 + kerbW) + kerbLift,
                    s1.position - r1 * (hw1 + kerbW) + kerbLift,
                    p1LL, p0LL, kColor, kerbMat
                )
            }
            if (s0.kerbRight) {
                mbDetails.addQuad(
                    p0RR, p1RR,
                    s1.position + r1 * (hw1 + kerbW) + kerbLift,
                    s0.position + r0 * (hw0 + kerbW) + kerbLift,
                    kColor, kerbMat
                )
            }

            // Runoff gravel / grass shoulder aprons
            val apronW = 6.2f
            val yApron = Vec3(0f, -0.02f, 0f)
            val shoulderCol = if (s0.kerbLeft || s0.kerbRight) gravel else if ((i / 4) % 2 == 0) grassNear else grassAlt

            val apL0 = s0.position - r0 * (hw0 + apronW) + yApron
            val apL1 = s1.position - r1 * (hw1 + apronW) + yApron
            val apR0 = s0.position + r0 * (hw0 + apronW) + yApron
            val apR1 = s1.position + r1 * (hw1 + apronW) + yApron

            mbDetails.addQuad(apL0, apL1, p1LL + yApron, p0LL + yApron, shoulderCol, grassMat)
            mbDetails.addQuad(p0RR + yApron, p1RR + yApron, apR1, apR0, shoulderCol, grassMat)

            // Raised canyon hillsides & rocky embankments flanking BOTH sides of the track!
            // Keeps the circuit nestled at or BELOW surrounding terrain (only rare brief openings rise above it),
            // hiding distant curves/straights naturally behind mountains & foliage while avoiding hairpin clipping.
            val iNext = (i + 1) % n
            val isPitStraight = s0.sectorName == "RETA DOS BOXES" || s0.sectorName == "LARGADA / CHEGADA"
            val isPitStraight1 = s1.sectorName == "RETA DOS BOXES" || s1.sectorName == "LARGADA / CHEGADA"

            val midDist = 17.5f
            val crestDist = 42.0f
            val outerDist = 92.0f

            val leftMidH0 = computeBankHeight(track, s0, -1f, midDist, isPitStraight, 0.45f)
            val leftMidH1 = computeBankHeight(track, s1, -1f, midDist, isPitStraight1, 0.45f)
            val leftCrestH0 = computeBankHeight(track, s0, -1f, crestDist, isPitStraight, 1.0f)
            val leftCrestH1 = computeBankHeight(track, s1, -1f, crestDist, isPitStraight1, 1.0f)

            val rightMidH0 = computeBankHeight(track, s0, 1f, midDist, isPitStraight, 0.45f)
            val rightMidH1 = computeBankHeight(track, s1, 1f, midDist, isPitStraight1, 0.45f)
            val rightCrestH0 = computeBankHeight(track, s0, 1f, crestDist, isPitStraight, 1.0f)
            val rightCrestH1 = computeBankHeight(track, s1, 1f, crestDist, isPitStraight1, 1.0f)

            val lMid0 = Vec3(s0.position.x - r0.x * (hw0 + midDist), leftMidH0, s0.position.z - r0.z * (hw0 + midDist))
            val lMid1 = Vec3(s1.position.x - r1.x * (hw1 + midDist), leftMidH1, s1.position.z - r1.z * (hw1 + midDist))
            val lCrest0 = Vec3(s0.position.x - r0.x * (hw0 + crestDist), leftCrestH0, s0.position.z - r0.z * (hw0 + crestDist))
            val lCrest1 = Vec3(s1.position.x - r1.x * (hw1 + crestDist), leftCrestH1, s1.position.z - r1.z * (hw1 + crestDist))
            val lOut0 = Vec3(s0.position.x - r0.x * (hw0 + outerDist), minOf(leftCrestH0 - 4f, VALLEY_Y), s0.position.z - r0.z * (hw0 + outerDist))
            val lOut1 = Vec3(s1.position.x - r1.x * (hw1 + outerDist), minOf(leftCrestH1 - 4f, VALLEY_Y), s1.position.z - r1.z * (hw1 + outerDist))

            val rMid0 = Vec3(s0.position.x + r0.x * (hw0 + midDist), rightMidH0, s0.position.z + r0.z * (hw0 + midDist))
            val rMid1 = Vec3(s1.position.x + r1.x * (hw1 + midDist), rightMidH1, s1.position.z + r1.z * (hw1 + midDist))
            val rCrest0 = Vec3(s0.position.x + r0.x * (hw0 + crestDist), rightCrestH0, s0.position.z + r0.z * (hw0 + crestDist))
            val rCrest1 = Vec3(s1.position.x + r1.x * (hw1 + crestDist), rightCrestH1, s1.position.z + r1.z * (hw1 + crestDist))
            val rOut0 = Vec3(s0.position.x + r0.x * (hw0 + outerDist), minOf(rightCrestH0 - 4f, VALLEY_Y), s0.position.z + r0.z * (hw0 + outerDist))
            val rOut1 = Vec3(s1.position.x + r1.x * (hw1 + outerDist), minOf(rightCrestH1 - 4f, VALLEY_Y), s1.position.z + r1.z * (hw1 + outerDist))

            val steepRockL = (leftMidH0 - s0.position.y) > 4.5f
            val steepRockR = (rightMidH0 - s0.position.y) > 4.5f
            val bankColL = if (steepRockL) (if ((i / 3) % 2 == 0) cliffRock else cliffWarm) else (if ((i / 3) % 2 == 0) grassAlt else grassDeep)
            val bankColR = if (steepRockR) (if ((i / 3) % 2 == 0) cliffWarm else cliffRock) else (if ((i / 3) % 2 == 0) grassAlt else grassDeep)
            val crestColL = if ((i / 4) % 2 == 0) ridgeGreen else ridgeHigh
            val crestColR = if ((iNext / 4) % 2 == 0) ridgeGreen else grassDeep

            mbDetails.addQuad(lMid0, lMid1, apL1, apL0, bankColL, grassMat)
            mbDetails.addQuad(lCrest0, lCrest1, lMid1, lMid0, crestColL, grassMat)
            mbDetails.addQuad(lOut0, lOut1, lCrest1, lCrest0, grassDeep, grassMat)

            mbDetails.addQuad(apR0, apR1, rMid1, rMid0, bankColR, grassMat)
            mbDetails.addQuad(rMid0, rMid1, rCrest1, rCrest0, crestColR, grassMat)
            mbDetails.addQuad(rCrest0, rCrest1, rOut1, rOut0, grassDeep, grassMat)

            // Sculpted Armco metallic guardrails along outer runoff edges (at hw + 5.0m, matching physics!)
            val railDist0 = hw0 + 5.0f
            val railDist1 = hw1 + 5.0f
            val rH0 = Vec3(0f, 0.30f, 0f)
            val rH1 = Vec3(0f, 1.18f, 0f)

            val rlB0 = s0.position - r0 * railDist0 + rH0
            val rlT0 = s0.position - r0 * railDist0 + rH1
            val rlB1 = s1.position - r1 * railDist1 + rH0
            val rlT1 = s1.position - r1 * railDist1 + rH1
            val rrB0 = s0.position + r0 * railDist0 + rH0
            val rrT0 = s0.position + r0 * railDist0 + rH1
            val rrB1 = s1.position + r1 * railDist1 + rH0
            val rrT1 = s1.position + r1 * railDist1 + rH1

            mbDetails.addDoubleSidedQuad(rlB0, rlB1, rlT1, rlT0, if ((i / 2) % 2 == 0) barrierTop else barrierDark, railMat)
            mbDetails.addDoubleSidedQuad(rrB0, rrB1, rrT1, rrT0, if ((i / 2) % 2 == 0) barrierTop else barrierDark, railMat)

            // Support posts every 3 segments
            if (i % 3 == 0) {
                mbDetails.addStrut(s0.position - r0 * railDist0, rlT0, 0.10f, 4, barrierDark, railMat)
                mbDetails.addStrut(s0.position + r0 * railDist0, rrT0, 0.10f, 4, barrierDark, railMat)
            }

            // Grounded guardrail-mounted reflector tabs flanking both Armco barriers
            if (i % BOLLARD_STEP == 0) {
                val bDist = hw0 + 5.0f
                val postCol = if ((i / BOLLARD_STEP) % 2 == 0) reflectorOrange else asphaltLine
                val yawB = atan2(s0.forward.x, s0.forward.z)
                val bollardMat = VertexMaterial(0f, 0.45f, emissive = 1.05f, clearCoat = 0f)
                val bL = s0.position - r0 * bDist + Vec3(0f, 1.21f, 0f)
                val bR = s0.position + r0 * bDist + Vec3(0f, 1.21f, 0f)
                mbEmissives.addChamferedPrism(bL, 0.09f, 0.13f, 0.22f, 0.02f, postCol, bollardMat, rotY = yawB)
                mbEmissives.addChamferedPrism(bR, 0.09f, 0.13f, 0.22f, 0.02f, postCol, bollardMat, rotY = yawB)
            }

            // Chunk-local floodlight tower + matched glowing lamp face
            if (i % FLOODLIGHT_STEP == 0) {
                val side = if ((i / FLOODLIGHT_STEP) % 2 == 0) 1f else -1f
                val base = s0.position + r0 * (side * (hw0 + FLOODLIGHT_OFFSET))
                buildFloodlightTower(mbProps, base, steelCol)
                val lampCenter = base + Vec3(0f, 16.9f, 0f)
                mbEmissives.addChamferedPrism(lampCenter, 1.75f, 0.44f, 0.50f, 0.06f, glowCyan, VertexMaterial.EMISSIVE_STRONG)
            }

            // Trees perched naturally along the raised canyon slopes (frames turns & blocks distant road!)
            if (i % TREE_STEP == 0 && s0.sectorName != "RETA DOS BOXES" && s0.sectorName != "LARGADA / CHEGADA") {
                val side = if ((i / TREE_STEP) % 2 == 0) 1f else -1f
                val dist = 12.2f + ((i * 7) % 10)
                val treeBaseY = computeBankHeight(track, s0, side, dist, false, (dist - 6.2f) / 35.8f) - 0.8f
                val treePos = Vec3(
                    s0.position.x + r0.x * (side * (hw0 + dist)),
                    maxOf(treeBaseY, s0.position.y - 0.8f),
                    s0.position.z + r0.z * (side * (hw0 + dist))
                )
                if (isClearOfTrack(track, treePos, 9.0f)) {
                    buildLowPolyTree(mbProps, treePos, scale = 0.95f + ((i % 4) * 0.25f))
                }
            }
        }

        // Start / Finish Truss Gantry Bridge (only in the chunk owning startFinishIdx)
        if (startFinishIdx in startIdx until endIdx) {
            val gs = samples[startFinishIdx]
            val span = gs.halfWidth + 6.4f
            val leftBase = gs.position - gs.right * span
            val rightBase = gs.position + gs.right * span
            val gantryH = 9.4f

            for (base in listOf(leftBase, rightBase)) {
                mbProps.addIBeam(Vec3(base.x, VALLEY_Y, base.z), base + Vec3(0f, gantryH, 0f), 0.7f, 0.7f, 0.12f, 0.14f, steelCol, railMat)
                mbProps.addChamferedPrism(base + Vec3(0f, 0.4f, 0f), 0.85f, 0.4f, 0.85f, 0.1f, Color4.fromHex(0x3B4656), matteMat)
            }
            mbProps.addIBeam(leftBase + Vec3(0f, gantryH - 0.6f, 0f), rightBase + Vec3(0f, gantryH - 0.6f, 0f), 0.9f, 1.3f, 0.16f, 0.18f, steelCol, railMat)
            mbProps.addChamferedPrism(gs.position + Vec3(0f, gantryH + 0.25f, 0f), span + 0.8f, 0.75f, 1.25f, 0.18f, Color4.fromHex(0x171D26), railMat)
            mbProps.addChamferedPrism(gs.position + Vec3(0f, gantryH + 0.15f, -1.32f), span * 0.88f, 0.22f, 0.08f, 0.02f, accentOrange, VertexMaterial.PAINT_TOOL)

            // Gantry glowing racing strip
            mbEmissives.addChamferedPrism(
                gs.position + Vec3(0f, 8.9f, -1.25f),
                gs.halfWidth + 5.2f, 0.16f, 0.12f, 0.02f, glowAmber, VertexMaterial.EMISSIVE_STRONG
            )
        }

        // Tiered Main Grandstands along Reta dos Boxes (left side)
        for (gIdx in 0 until 4) {
            val sIdx = (startFinishIdx - 28 + gIdx * 18 + n) % n
            if (sIdx in startIdx until endIdx) {
                val s = samples[sIdx]
                val yaw = atan2(s.forward.x, s.forward.z)
                val standPos = s.position - s.right * (s.halfWidth + 18.0f)
                buildGrandstand(mbProps, standPos, yaw, accentOrange)
            }
        }

        // Pit Garages & Pit Wall Complex along Reta dos Boxes (right side)
        for (pIdx in 0 until 3) {
            val sIdx = (startFinishIdx - 24 + pIdx * 20 + n) % n
            if (sIdx in startIdx until endIdx) {
                val s = samples[sIdx]
                val yaw = atan2(s.forward.x, s.forward.z)
                val pitPos = s.position + s.right * (s.halfWidth + 17.0f)
                buildPitGarageBuilding(mbProps, pitPos, yaw, accentOrange)
            }
        }

        // Braking zone marker boards approaching major turns
        val brakeMarkerNames = setOf("S DO SENNA", "FERRADURA", "BICO DE PATO", "JUNÇÃO")
        for (i in 0 until n) {
            val prev = samples[(i - 1 + n) % n]
            val curr = samples[i]
            if (curr.sectorName != prev.sectorName && curr.sectorName in brakeMarkerNames) {
                for (mOff in listOf(-8, -4)) {
                    val mIdx = (i + mOff + n) % n
                    if (mIdx in startIdx until endIdx) {
                        val mSample = samples[mIdx]
                        val postPos = mSample.position + mSample.right * (mSample.halfWidth + 5.6f)
                        mbProps.addStrut(postPos, postPos + Vec3(0f, 1.9f, 0f), 0.08f, 4, steelCol, railMat)
                        mbProps.addChamferedPrism(
                            postPos + Vec3(0f, 1.7f, 0f),
                            0.75f, 0.55f, 0.08f, 0.02f, Color4.fromHex(0xF5F7FA), matteMat,
                            rotY = atan2(mSample.forward.x, mSample.forward.z)
                        )
                    }
                }
            }
        }

        return GeneratedTrackChunk(
            index = safeIdx,
            asphalt = mbAsphalt.build(),
            roadDetails = mbDetails.build(),
            props = mbProps.build(),
            emissives = mbEmissives.build()
        )
    }

    /**
     * Computes sculpted canyon/ridge terrain elevation beside the track so the road sits nested
     * inside/below surrounding hills (~85% of the lap), with rare brief open overlooks.
     * Strictly clamps elevation near any other hairpin so terrain NEVER pokes onto asphalt!
     */
    private fun computeBankHeight(
        track: InterlagosTrack,
        s: TrackSample,
        side: Float,
        offsetFromEdge: Float,
        isPitStraight: Boolean,
        slopeFrac: Float
    ): Float {
        val d = s.distance
        val vx = s.position.x + s.right.x * (side * (s.halfWidth + offsetFromEdge))
        val vz = s.position.z + s.right.z * (side * (s.halfWidth + offsetFromEdge))

        // Keep pit/grandstand straight clean and slightly level/bermed behind structures
        val baseNoise = if (isPitStraight) {
            if (offsetFromEdge < 28f) -0.4f else 6.0f + 5.0f * sin(d * 0.011f + side)
        } else {
            // Smooth multi-octave hill profile; only rare troughs dip slightly below road height
            val wave1 = sin(d * 0.0046f + side * 1.4f)
            val wave2 = cos(d * 0.0115f - side * 0.9f)
            val wave3 = sin(d * 0.023f + side * 2.2f)
            val rawRidge = 14.0f + wave1 * 14.0f + wave2 * 8.5f + wave3 * 3.5f
            // Rare scenic overlooks where road peeks slightly above surrounding meadow (~12% of track)
            if (wave1 < -0.78f && wave2 < -0.1f) {
                -2.2f + (wave2 + 1f) * 1.4f
            } else {
                rawRidge.coerceIn(3.5f, 38.0f)
            }
        }

        var targetY = s.position.y + baseNoise * slopeFrac

        // Guarantee NO terrain vertex ever clips above or onto any neighboring hairpin/loop segment!
        val samples = track.samples
        val n = samples.size
        val ownIdx = s.index
        for (k in 0 until n step 5) {
            val idxDiff = kotlin.math.abs(k - ownIdx).let { minOf(it, n - it) }
            if (idxDiff < 18) continue
            val other = samples[k]
            val dx = vx - other.position.x
            val dz = vz - other.position.z
            val edgeDist = sqrt(dx * dx + dz * dz) - other.halfWidth
            if (edgeDist < 22f) {
                val clearance = ((edgeDist - 7.5f) / 14.5f).coerceIn(0f, 1f)
                val safeMax = other.position.y - 0.6f + clearance * 34f
                if (targetY > safeMax) targetY = safeMax
            }
        }

        return targetY
    }

    private fun isClearOfTrack(track: InterlagosTrack, pos: Vec3, minClearanceFromEdge: Float): Boolean {
        val samples = track.samples
        for (i in samples.indices step 6) {
            val s = samples[i]
            val dx = pos.x - s.position.x
            val dz = pos.z - s.position.z
            val req = s.halfWidth + minClearanceFromEdge
            if (dx * dx + dz * dz < req * req) return false
        }
        return true
    }

    private fun buildHorizonMesh(track: InterlagosTrack): MeshData {
        val mb = MeshBuilder()
        val samples = track.samples
        val cx = track.centerX
        val cz = track.centerZ
        val maxR = track.maxRadius

        val valleyCol = Color4.fromHex(0x1A2E1C)
        val valleySegs = 32
        val valleyR = maxR * 1.9f
        for (i in 0 until valleySegs) {
            val a0 = (i.toFloat() / valleySegs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / valleySegs) * (PI * 2.0).toFloat()
            val c = Vec3(cx, VALLEY_Y, cz)
            mb.addTri(
                c,
                Vec3(cx + cos(a1) * valleyR, VALLEY_Y, cz + sin(a1) * valleyR),
                Vec3(cx + cos(a0) * valleyR, VALLEY_Y, cz + sin(a0) * valleyR),
                valleyCol, VertexMaterial(0f, 0.96f, 0f, 0f)
            )
        }

        val hillMat = VertexMaterial(0f, 0.94f, 0f, 0f)
        val numHills = 28
        for (i in 0 until numHills) {
            val a = (i.toFloat() / numHills) * (PI * 2.0).toFloat()
            val rad = 180f + (i % 3) * 52f
            val h = 105f + (i % 4) * 42f
            var dist = maxR + 160f + (i % 3) * 95f
            var hx = cx + cos(a) * dist
            var hz = cz + sin(a) * dist

            var safe = false
            var tries = 0
            while (!safe && tries < 4) {
                safe = true
                for (sIdx in samples.indices step 8) {
                    val sp = samples[sIdx].position
                    val dx = hx - sp.x
                    val dz = hz - sp.z
                    if (sqrt(dx * dx + dz * dz) < rad + 95f) {
                        safe = false
                        dist += 120f
                        hx = cx + cos(a) * dist
                        hz = cz + sin(a) * dist
                        break
                    }
                }
                tries++
            }
            if (safe) {
                val hillCol = if (i % 2 == 0) Color4.fromHex(0x1D3024) else Color4.fromHex(0x16251C)
                mb.addLatheY(
                    center = Vec3(hx, VALLEY_Y - 1f, hz),
                    profileRZ = listOf(rad to 0f, rad * 0.65f to h * 0.56f, rad * 0.18f to h, 0.1f to h + 2f),
                    segments = 7,
                    color = hillCol,
                    material = hillMat,
                    capTop = true
                )
            }
        }

        val lakeCenter = Vec3(-265f * 2.5f, VALLEY_Y + 0.6f, 145f * 2.5f)
        if (isClearOfTrack(track, lakeCenter, 125f)) {
            mb.addLatheY(
                center = lakeCenter,
                profileRZ = listOf(110f to 0f, 72f to 0.05f, 0.1f to 0.06f),
                segments = 16,
                color = Color4.fromHex(0x174C6B),
                material = VertexMaterial(metallic = 0.20f, roughness = 0.22f, emissive = 0f, clearCoat = 0.7f),
                capTop = true
            )
        }

        // Infield occluding mountain peaks nestled strictly in safe voids between circuit loops
        // so looking across hairpins sees tall green/rock peaks instead of distant loaded track!
        val peakMat = VertexMaterial(0f, 0.94f, 0f, 0f)
        val gridCols = 9
        val spanX = (track.maxX - track.minX) * 0.92f
        val spanZ = (track.maxZ - track.minZ) * 0.92f
        var pSeed = 0
        for (gx in 0 until gridCols) {
            for (gz in 0 until gridCols) {
                pSeed++
                val px = track.centerX - spanX * 0.5f + (gx + 0.5f) * (spanX / gridCols)
                val pz = track.centerZ - spanZ * 0.5f + (gz + 0.5f) * (spanZ / gridCols)
                var minClear = Float.POSITIVE_INFINITY
                for (sIdx in samples.indices step 6) {
                    val s = samples[sIdx]
                    val dx = px - s.position.x
                    val dz = pz - s.position.z
                    val d = sqrt(dx * dx + dz * dz) - s.halfWidth
                    if (d < minClear) minClear = d
                }
                if (minClear > 72f) {
                    val rad = (minClear - 16f).coerceIn(52f, 175f)
                    val h = (44f + (pSeed % 4) * 24f + rad * 0.28f).coerceAtMost(148f)
                    val col = when (pSeed % 3) {
                        0 -> Color4.fromHex(0x1E3426)
                        1 -> Color4.fromHex(0x283630)
                        else -> Color4.fromHex(0x3B4148)
                    }
                    mb.addLatheY(
                        center = Vec3(px, VALLEY_Y - 1f, pz),
                        profileRZ = listOf(rad to 0f, rad * 0.68f to h * 0.52f, rad * 0.24f to h * 0.92f, 0.2f to h),
                        segments = 7,
                        color = col,
                        material = peakMat,
                        capTop = true
                    )
                }
            }
        }

        return mb.build()
    }

    private fun buildGrandstand(mb: MeshBuilder, origin: Vec3, rotY: Float, accent: Color4) {
        val concrete = Color4.fromHex(0x2D333F)
        val tierLight = Color4.fromHex(0x414B5C)
        val roof = Color4.fromHex(0x1D2430)
        fun p(local: Vec3): Vec3 = local.rotateY(rotY) + origin

        val baseH = (origin.y - VALLEY_Y).coerceAtLeast(1f)
        mb.addChamferedPrism(p(Vec3(-4.2f, -baseH * 0.5f, 0f)), 5.8f, baseH * 0.5f, 19.0f, 0.2f, concrete, VertexMaterial.CONCRETE_MATTE, rotY = rotY)

        for (t in 0 until 5) {
            val localPos = Vec3(-(t * 1.9f), 0.7f + t * 1.35f, 0f)
            val col = if (t % 2 == 0) tierLight else concrete
            mb.addChamferedPrism(p(localPos), 1.4f, 0.7f + t * 0.4f, 18.0f, 0.16f, col, VertexMaterial.CONCRETE_MATTE, rotY = rotY)
        }
        mb.addChamferedPrism(p(Vec3(-4.2f, 10.6f, 0f)), 6.2f, 0.35f, 19.0f, 0.12f, roof, VertexMaterial.STEEL_STRUCT, rotZ = -0.14f, rotY = rotY)
        mb.addChamferedPrism(p(Vec3(1.8f, 9.75f, 0f)), 0.14f, 0.28f, 18.8f, 0.04f, accent, VertexMaterial.PAINT_TOOL, rotY = rotY)
        for (z in listOf(-15f, -5f, 5f, 15f)) {
            mb.addIBeam(p(Vec3(-8.8f, 0f, z)), p(Vec3(-8.8f, 11.2f, z)), 0.5f, 0.5f, 0.08f, 0.1f, roof, VertexMaterial.STEEL_STRUCT)
        }
    }

    private fun buildPitGarageBuilding(mb: MeshBuilder, origin: Vec3, rotY: Float, accent: Color4) {
        val body = Color4.fromHex(0x1E2530)
        val trim = Color4.fromHex(0x364152)
        val glass = Color4.fromHex(0x19314A)
        fun p(local: Vec3): Vec3 = local.rotateY(rotY) + origin

        val baseH = (origin.y - VALLEY_Y).coerceAtLeast(1f)
        mb.addChamferedPrism(p(Vec3(5.0f, -baseH * 0.5f, 0f)), 5.2f, baseH * 0.5f, 19.8f, 0.2f, body, VertexMaterial.CONCRETE_MATTE, rotY = rotY)

        mb.addChamferedPrism(p(Vec3(5.0f, 3.2f, 0f)), 5.0f, 3.2f, 19.5f, 0.25f, body, VertexMaterial.CONCRETE_MATTE, rotY = rotY)
        mb.addChamferedPrism(p(Vec3(5.6f, 7.6f, 0f)), 4.4f, 1.3f, 18.5f, 0.2f, glass, VertexMaterial.GLASS, rotY = rotY)
        mb.addChamferedPrism(p(Vec3(4.5f, 9.15f, 0f)), 6.2f, 0.35f, 20.5f, 0.1f, trim, VertexMaterial.STEEL_STRUCT, rotY = rotY)
        mb.addChamferedPrism(p(Vec3(-1.6f, 9.15f, 0f)), 0.16f, 0.24f, 20.2f, 0.04f, accent, VertexMaterial.PAINT_TOOL, rotY = rotY)
    }

    private fun buildFloodlightTower(mb: MeshBuilder, base: Vec3, steel: Color4) {
        val top = base + Vec3(0f, 16.5f, 0f)
        val poleBaseY = (VALLEY_Y - base.y).coerceAtMost(0f)
        mb.addLatheY(
            Vec3(base.x, base.y + poleBaseY, base.z),
            listOf(0.58f to 0f, 0.42f to -poleBaseY + 6f, 0.24f to -poleBaseY + 16.5f),
            segments = 6, color = steel, material = VertexMaterial.STEEL_STRUCT, capTop = true
        )
        mb.addChamferedPrism(top + Vec3(0f, 0.4f, 0f), 2.1f, 0.8f, 0.45f, 0.12f, Color4.fromHex(0x1B212C), VertexMaterial.STEEL_STRUCT)
    }

    private fun buildLowPolyTree(mb: MeshBuilder, base: Vec3, scale: Float) {
        val trunk = Color4.fromHex(0x4E3622)
        val leafDark = Color4.fromHex(0x1E4B28)
        val leafLight = Color4.fromHex(0x2D6A35)
        mb.addLatheY(base, listOf(0.45f * scale to 0f, 0.28f * scale to 5.5f * scale), 5, trunk, VertexMaterial.CONCRETE_MATTE)
        mb.addLatheY(base + Vec3(0f, 4.4f * scale, 0f), listOf(3.8f * scale to 0f, 2.2f * scale to 2.2f * scale, 0.1f to 3.8f * scale), 7, leafDark, VertexMaterial.CONCRETE_MATTE, capTop = true)
        mb.addLatheY(base + Vec3(0f, 6.8f * scale, 0f), listOf(2.8f * scale to 0f, 1.4f * scale to 1.8f * scale, 0.1f to 3.0f * scale), 7, leafLight, VertexMaterial.CONCRETE_MATTE, capTop = true)
    }

    private fun buildSkyDome(): MeshData {
        val mb = MeshBuilder()
        val radius = 1850f
        val stacks = 8
        val slices = 28
        val mat = VertexMaterial(0f, 1f, emissive = 1.0f, clearCoat = 0f)

        val ringAngles = listOf(-0.35f, -0.05f, 0.06f, 0.22f, 0.44f, 0.72f, 1.06f, 1.38f, (PI * 0.5).toFloat())
        val ringColors = listOf(
            Color4.fromHex(0x523128),
            Color4.fromHex(0xC96838),
            Color4.fromHex(0xE08448),
            Color4.fromHex(0xA45549),
            Color4.fromHex(0x4E4C6F),
            Color4.fromHex(0x222E4B),
            Color4.fromHex(0x131B30),
            Color4.fromHex(0x0B1020),
            Color4.fromHex(0x070B16)
        )

        for (st in 0 until stacks) {
            val phi0 = ringAngles[st]
            val phi1 = ringAngles[st + 1]
            val y0 = sin(phi0) * radius
            val r0 = cos(phi0) * radius
            val y1 = sin(phi1) * radius
            val r1 = cos(phi1) * radius
            val c0 = ringColors[st]
            val c1 = ringColors[st + 1]

            for (sl in 0 until slices) {
                val a0 = (sl.toFloat() / slices) * (PI * 2.0).toFloat()
                val a1 = ((sl + 1).toFloat() / slices) * (PI * 2.0).toFloat()
                val p00 = Vec3(cos(a0) * r0, y0, sin(a0) * r0)
                val p01 = Vec3(cos(a1) * r0, y0, sin(a1) * r0)
                val p10 = Vec3(cos(a0) * r1, y1, sin(a0) * r1)
                val p11 = Vec3(cos(a1) * r1, y1, sin(a1) * r1)

                mb.addVertex(p00, Vec3.UP, c0, mat)
                mb.addVertex(p10, Vec3.UP, c1, mat)
                mb.addVertex(p11, Vec3.UP, c1, mat)

                mb.addVertex(p00, Vec3.UP, c0, mat)
                mb.addVertex(p11, Vec3.UP, c1, mat)
                mb.addVertex(p01, Vec3.UP, c0, mat)
            }
        }
        return mb.build()
    }
}
