package com.example.showroom.engine.race

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.MeshData
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.TrackBiome
import com.example.showroom.engine.model.TrackEnvironmentTheme
import kotlin.math.PI
import kotlin.math.abs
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
    val emissives: MeshData,
    val propShadows: MeshData
)

/**
 * Multi-circuit chunk-streaming procedural generator supporting all 8 tracks,
 * distinct weather/time-of-day themes, sunken canyon terrain occlusion,
 * Monaco tunnel & harbor yachts, Suzuka figure-8 bridge & Ferris wheel,
 * and Silverstone Metro 360° steel loop cage + nitro boost strips + skyscrapers!
 */
object TrackMeshGenerator {

    const val NUM_CHUNKS = 20

    private const val VALLEY_Y = -2.0f
    private const val FLOODLIGHT_OFFSET = 6.1f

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
            var maxR = 28f
            for (i in startIdx until endIdx) {
                val s = samples[i]
                val dx = s.position.x - cx
                val dz = s.position.z - cz
                val r = sqrt(dx * dx + dz * dz) + s.halfWidth + 56f
                if (r > maxR) maxR = r
            }
            TrackChunkBounds(index = idx, centerX = cx, centerZ = cz, radius = maxR)
        }
    }

    fun generateHorizon(track: InterlagosTrack): GeneratedHorizon {
        return GeneratedHorizon(
            horizon = buildHorizonMesh(track, track.theme),
            skyDome = buildSkyDome(track.theme)
        )
    }

    fun generateChunk(
        track: InterlagosTrack,
        chunkIndex: Int,
        numChunks: Int = NUM_CHUNKS,
        detailDensity: Float = 1.0f
    ): GeneratedTrackChunk {
        val samples = track.samples
        val n = samples.size
        val theme = track.theme
        val biome = theme.biome
        val safeIdx = ((chunkIndex % numChunks) + numChunks) % numChunks
        val startIdx = (safeIdx * n) / numChunks
        val endIdx = ((safeIdx + 1) * n) / numChunks

        val density = detailDensity.coerceIn(0.35f, 1.45f)
        val treeStep = (11f / density).toInt().coerceIn(6, 26)
        val floodlightStep = (10f / density).toInt().coerceIn(7, 20)
        val bollardStep = if (density >= 0.70f) 3 else 6
        val buildingStep = (11f / density).toInt().coerceIn(6, 22)

        val mbAsphalt = MeshBuilder()
        val mbDetails = MeshBuilder()
        val mbProps = MeshBuilder()
        val mbEmissives = MeshBuilder()
        val mbPropShadows = MeshBuilder()

        val asphaltDark = Color4.fromHex(theme.asphaltTintHex)
        val grooveCol = darkenOrLift(asphaltDark, 0.90f)
        val asphaltLine = Color4.fromHex(0xDCE3EB)
        val centerDash = Color4.fromHex(0xA4B0BE)
        val kerbColA = Color4.fromHex(theme.kerbPrimaryHex)
        val kerbColB = Color4.fromHex(theme.kerbSecondaryHex)
        val kerbWhite = Color4.fromHex(0xE8EEF5)
        val grassNear = Color4.fromHex(theme.grassNearHex)
        val grassAlt = darkenOrLift(grassNear, 0.88f)
        val grassDeep = Color4.fromHex(theme.grassFarHex)
        val cliffRock = Color4.fromHex(theme.cliffHex)
        val cliffWarm = darkenOrLift(cliffRock, 1.12f)
        val gravel = if (biome == TrackBiome.TEXAS_HILLS) Color4.fromHex(0x9E7554) else Color4.fromHex(0x6D6659)
        val barrierTop = Color4.fromHex(theme.barrierHex)
        val barrierDark = darkenOrLift(barrierTop, 0.56f)
        val steelCol = Color4.fromHex(0x2D3746)
        val accentCol = Color4.fromHex(theme.accentGlowHex)
        val glowSecondary = Color4.fromHex(theme.secondaryGlowHex)
        val glowLamp = if (theme.isNightOrDusk) Color4.fromHex(0xE2F4FF) else Color4.fromHex(0xFFF3D4)

        val wetness = theme.weather.wetness
        val roadMat = VertexMaterial(
            metallic = (wetness * 0.16f).coerceIn(0f, 0.20f),
            roughness = (0.96f - wetness * 0.46f).coerceIn(0.40f, 0.96f),
            emissive = 0f,
            clearCoat = (wetness * 0.85f).coerceIn(0f, 0.85f)
        )
        val kerbMat = VertexMaterial(
            metallic = 0f,
            roughness = (0.76f - wetness * 0.34f).coerceIn(0.32f, 0.80f),
            emissive = 0f,
            clearCoat = (wetness * 0.45f).coerceIn(0f, 0.40f)
        )
        val grassMat = VertexMaterial(
            metallic = if (biome == TrackBiome.MONACO_HARBOR) 0.16f else 0f,
            roughness = if (biome == TrackBiome.MONACO_HARBOR) 0.25f else if (biome == TrackBiome.INDUSTRIAL_DOCKS) 0.96f else 0.89f,
            emissive = 0f,
            clearCoat = if (biome == TrackBiome.MONACO_HARBOR) 0.65f else 0f
        )
        val railMat = VertexMaterial.STEEL_STRUCT
        val matteMat = VertexMaterial.CONCRETE_MATTE

        val gridSector = track.definition.defaultGridSector
        val startFinishIdx = samples.indexOfFirst { it.sectorName == gridSector }.coerceAtLeast(15)

        for (i in startIdx until endIdx) {
            val s0 = samples[i]
            val s1 = samples[(i + 1) % n]

            val hw0 = s0.halfWidth
            val hw1 = s1.halfWidth
            val r0 = s0.right
            val r1 = s1.right
            val u0 = s0.up
            val u1 = s1.up

            val baseCol = asphaltDark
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

            val isHalfBowl0 = s0.isHalfBowl
            val isHalfBowl1 = s1.isHalfBowl
            val isHalfBowl = isHalfBowl0 || isHalfBowl1
            val isBankedBowl = !isHalfBowl && (abs(s0.bankingRad) > 0.16f || abs(s1.bankingRad) > 0.16f)

            val off0 = u0 * 0.016f
            val off1 = u1 * 0.016f
            val edgeLineCol = if (biome == TrackBiome.SILVERSTONE_METRO) accentCol else asphaltLine

            if (isHalfBowl) {
                // Asymmetric half-banked bowl with uniform asphalt matching the rest of the road
                // (full wet Fresnel reflections, puddles, headlights, brake light spills, and shadows — zero stripes!)
                fun bowlPt(s: TrackSample, isH: Boolean, lat: Float, lift: Float = 0f): Vec3 {
                    val rise = if (isH) InterlagosTrack.halfBowlRise(lat, s.halfWidth, s.bankingRad) else 0f
                    return Vec3(
                        s.position.x + s.right.x * lat,
                        s.position.y + rise + lift,
                        s.position.z + s.right.z * lat
                    )
                }

                val subL = 6
                for (k in 0 until subL) {
                    val uA = (k.toFloat() / subL)
                    val uB = ((k + 1).toFloat() / subL)
                    val lat0A = -hw0 * (1f - uA)
                    val lat0B = -hw0 * (1f - uB)
                    val lat1A = -hw1 * (1f - uA)
                    val lat1B = -hw1 * (1f - uB)
                    val a0 = bowlPt(s0, isHalfBowl0, lat0A)
                    val b0 = bowlPt(s0, isHalfBowl0, lat0B)
                    val a1 = bowlPt(s1, isHalfBowl1, lat1A)
                    val b1 = bowlPt(s1, isHalfBowl1, lat1B)
                    val segCol = if (k >= subL - 2) grooveCol else baseCol
                    mbAsphalt.addQuadUv(a0, a1, b1, b0, lat0A, d0, lat1A, d1, lat1B, d1, lat0B, d0, segCol, roadMat)
                }

                // RIGHT HALF (0..+hw): flat level asphalt lane using identical reflective roadMat
                val c0 = bowlPt(s0, isHalfBowl0, 0f)
                val c1 = bowlPt(s1, isHalfBowl1, 0f)
                val rr0 = bowlPt(s0, isHalfBowl0, hw0)
                val rr1 = bowlPt(s1, isHalfBowl1, hw1)
                val rMid0 = bowlPt(s0, isHalfBowl0, inner0)
                val rMid1 = bowlPt(s1, isHalfBowl1, inner1)
                mbAsphalt.addQuadUv(c0, c1, rMid1, rMid0, 0f, d0, 0f, d1, inner1, d1, inner0, d0, grooveCol, roadMat)
                mbAsphalt.addQuadUv(rMid0, rMid1, rr1, rr0, inner0, d0, inner1, d1, hw1, d1, hw0, d0, baseCol, roadMat)

                // Clean outer edge lines only (matching normal road sections; zero longitudinal stripes on slope!)
                mbDetails.addQuad(
                    bowlPt(s0, isHalfBowl0, -hw0, 0.020f),
                    bowlPt(s1, isHalfBowl1, -hw1, 0.020f),
                    bowlPt(s1, isHalfBowl1, -hw1 + lineW, 0.020f),
                    bowlPt(s0, isHalfBowl0, -hw0 + lineW, 0.020f),
                    edgeLineCol, kerbMat
                )
                mbDetails.addQuad(
                    bowlPt(s0, isHalfBowl0, hw0 - lineW, 0.020f),
                    bowlPt(s1, isHalfBowl1, hw1 - lineW, 0.020f),
                    bowlPt(s1, isHalfBowl1, hw1, 0.020f),
                    bowlPt(s0, isHalfBowl0, hw0, 0.020f),
                    edgeLineCol, kerbMat
                )
            } else {
                // Standard road quad (symmetric flat or loop/bridge)
                if (s0.isLoop || s0.isBridge) {
                    mbAsphalt.addQuadUv(p0LL, p1LL, p1IL, p0IL, -hw0, d0, -hw1, d1, -inner1, d1, -inner0, d0, baseCol, roadMat)
                    mbAsphalt.addQuadUv(p0IL, p1IL, p1IR, p0IR, -inner0, d0, -inner1, d1, inner1, d1, inner0, d0, grooveCol, roadMat)
                    mbAsphalt.addQuadUv(p0IR, p1IR, p1RR, p0RR, inner0, d0, inner1, d1, hw1, d1, hw0, d0, baseCol, roadMat)
                } else {
                    mbAsphalt.addQuadUv(p0LL, p1LL, p1IL, p0IL, -hw0, d0, -hw1, d1, -inner1, d1, -inner0, d0, baseCol, roadMat)
                    mbAsphalt.addQuadUv(p0IL, p1IL, p1IR, p0IR, -inner0, d0, -inner1, d1, inner1, d1, inner0, d0, grooveCol, roadMat)
                    mbAsphalt.addQuadUv(p0IR, p1IR, p1RR, p0RR, inner0, d0, inner1, d1, hw1, d1, hw0, d0, baseCol, roadMat)
                }

                // Road edge lines oriented along local UP vector (works upside-down in 360° loop!)
                mbDetails.addQuad(
                    p0LL + off0, p1LL + off1,
                    s1.position - r1 * (hw1 - lineW) + off1,
                    s0.position - r0 * (hw0 - lineW) + off0,
                    edgeLineCol, kerbMat
                )
                mbDetails.addQuad(
                    s0.position + r0 * (hw0 - lineW) + off0,
                    s1.position + r1 * (hw1 - lineW) + off1,
                    p1RR + off1, p0RR + off0,
                    edgeLineCol, kerbMat
                )

                // Extra sweeping white lane lines on steep symmetric banked bowls
                if (isBankedBowl) {
                    val laneFracs = floatArrayOf(-0.62f, -0.22f, 0.22f, 0.58f)
                    val bLineW = 0.20f
                    for (lf in laneFracs) {
                        mbDetails.addQuad(
                            s0.position + r0 * (hw0 * lf - bLineW) + off0,
                            s1.position + r1 * (hw1 * lf - bLineW) + off1,
                            s1.position + r1 * (hw1 * lf + bLineW) + off1,
                            s0.position + r0 * (hw0 * lf + bLineW) + off0,
                            asphaltLine, kerbMat
                        )
                    }
                }

                // Crisp highway-rhythm short centerline dashes (2.8m dash per segment for real optic flow!)
                if (!isBankedBowl && i != startFinishIdx && i != (startFinishIdx + 1) % n) {
                    val dashHW = if (s0.isLoop) 0.24f else 0.16f
                    val dOff0 = u0 * 0.017f
                    val dEndPos = s0.position + (s1.position - s0.position) * 0.38f
                    val dEndRight = (r0 + r1).normalized()
                    val dEndUp = (u0 + u1).normalized()
                    val dOff1 = dEndUp * 0.017f
                    val dashCol = if (s0.isLoop) glowSecondary else centerDash
                    mbDetails.addQuad(
                        s0.position - r0 * dashHW + dOff0,
                        dEndPos - dEndRight * dashHW + dOff1,
                        dEndPos + dEndRight * dashHW + dOff1,
                        s0.position + r0 * dashHW + dOff0,
                        dashCol, kerbMat
                    )
                }
            }

            // Start / Finish checkered strip
            if (i == startFinishIdx || i == (startFinishIdx + 1) % n) {
                val cols = 10
                for (c in 0 until cols) {
                    val t0 = -1f + (c * 2f / cols)
                    val t1 = -1f + ((c + 1) * 2f / cols)
                    val sqCol = if ((c + i) % 2 == 0) asphaltLine else Color4.fromHex(0x111419)
                    val yCheck0 = u0 * 0.018f
                    val yCheck1 = u1 * 0.018f
                    mbDetails.addDoubleSidedQuad(
                        s0.position + r0 * (hw0 * t0) + yCheck0,
                        s1.position + r1 * (hw1 * t0) + yCheck1,
                        s1.position + r1 * (hw1 * t1) + yCheck1,
                        s0.position + r0 * (hw0 * t1) + yCheck0,
                        sqCol, kerbMat
                    )
                }
            }

            // Special structure branches: 360° loop cage, Suzuka crossover bridge, illuminated mountain/harbor tunnels!
            if (s0.isLoop) {
                TrackPropsBuilder.buildLoop360StructureSegment(mbProps, mbEmissives, track, s0, s1, i, theme)
                continue
            }

            if (s0.isBridge) {
                TrackPropsBuilder.buildBridgeSupportSegment(mbProps, track, s0, s1, i)
            }

            if (s0.isTunnel) {
                TrackPropsBuilder.buildTunnelArchSegment(mbProps, mbEmissives, s0, s1, i, theme, track)
            }

            // Tapered barriers along half-banked bowl — exact match to adjacent normal road rails & physics!
            if (isHalfBowl) {
                val offL0 = if (isHalfBowl0) RacePhysicsEngine.halfBowlWallOffset(s0.bankingRad, true, s0.isBridge, biome) else if (s0.isBridge || biome == TrackBiome.MONACO_HARBOR) 2.2f else 5.0f
                val offL1 = if (isHalfBowl1) RacePhysicsEngine.halfBowlWallOffset(s1.bankingRad, true, s1.isBridge, biome) else if (s1.isBridge || biome == TrackBiome.MONACO_HARBOR) 2.2f else 5.0f
                val offR0 = if (isHalfBowl0) RacePhysicsEngine.halfBowlWallOffset(s0.bankingRad, false, s0.isBridge, biome) else if (s0.isBridge || biome == TrackBiome.MONACO_HARBOR) 2.2f else 5.0f
                val offR1 = if (isHalfBowl1) RacePhysicsEngine.halfBowlWallOffset(s1.bankingRad, false, s1.isBridge, biome) else if (s1.isBridge || biome == TrackBiome.MONACO_HARBOR) 2.2f else 5.0f

                val riseL0 = if (isHalfBowl0) InterlagosTrack.halfBowlRise(-hw0, hw0, s0.bankingRad) else 0f
                val riseL1 = if (isHalfBowl1) InterlagosTrack.halfBowlRise(-hw1, hw1, s1.bankingRad) else 0f
                val tH0 = if (isHalfBowl0) (abs(s0.bankingRad) / 0.16f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) } else 0f
                val tH1 = if (isHalfBowl1) (abs(s1.bankingRad) / 0.16f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) } else 0f
                val parapetH0 = 1.25f + 1.40f * tH0
                val parapetH1 = 1.25f + 1.40f * tH1
                val rightH0 = 1.25f + 0.12f * tH0
                val rightH1 = 1.25f + 0.12f * tH1

                val edgeL0 = Vec3(s0.position.x - r0.x * hw0, s0.position.y + riseL0, s0.position.z - r0.z * hw0)
                val edgeL1 = Vec3(s1.position.x - r1.x * hw1, s1.position.y + riseL1, s1.position.z - r1.z * hw1)
                val wallBaseL0 = Vec3(s0.position.x - r0.x * (hw0 + offL0), s0.position.y + riseL0, s0.position.z - r0.z * (hw0 + offL0))
                val wallBaseL1 = Vec3(s1.position.x - r1.x * (hw1 + offL1), s1.position.y + riseL1, s1.position.z - r1.z * (hw1 + offL1))
                val parapetTop0 = wallBaseL0 + Vec3(0f, parapetH0, 0f)
                val parapetTop1 = wallBaseL1 + Vec3(0f, parapetH1, 0f)
                val darkWallCol = Color4.fromHex(0x2B323B)
                val skirtCol = Color4.fromHex(0x1E242C)
                val shoulderBowlCol = Color4.fromHex(0x242A33)

                // Sealed tapered concrete shoulder filling right up to the vertical wall base (no void, no climbable ledge!)
                mbDetails.addDoubleSidedQuad(wallBaseL0, wallBaseL1, edgeL1, edgeL0, shoulderBowlCol, roadMat)
                // Clean vertical crest parapet wall (height blends seamlessly 1.25m <-> 2.65m)
                mbDetails.addDoubleSidedQuad(wallBaseL0, wallBaseL1, parapetTop1, parapetTop0, darkWallCol, railMat)
                // Grounded backing concrete skirt hiding underside from outer ocean side (starts where wall rises)
                if (tH0 > 0.02f || tH1 > 0.02f) {
                    mbDetails.addDoubleSidedQuad(
                        parapetTop0, parapetTop1,
                        Vec3(parapetTop1.x, VALLEY_Y - 1.5f, parapetTop1.z),
                        Vec3(parapetTop0.x, VALLEY_Y - 1.5f, parapetTop0.z),
                        skirtCol, roadMat
                    )
                }

                // Right side: sealed tapered shoulder + crisp red-and-white barrier blocks seamlessly matching normal rail
                val edgeR0 = s0.position + r0 * hw0
                val edgeR1 = s1.position + r1 * hw1
                val rwCol = if ((i / 2) % 2 == 0) Color4.fromHex(0xE11D24) else Color4.fromHex(0xF8FAFC)
                val b0Bot = s0.position + r0 * (hw0 + offR0)
                val b1Bot = s1.position + r1 * (hw1 + offR1)
                val b0Top = b0Bot + Vec3(0f, rightH0, 0f)
                val b1Top = b1Bot + Vec3(0f, rightH1, 0f)
                val b0OutBot = s0.position + r0 * (hw0 + offR0 + 0.95f)
                val b1OutBot = s1.position + r1 * (hw1 + offR1 + 0.95f)
                val b0OutTop = b0OutBot + Vec3(0f, rightH0, 0f)
                val b1OutTop = b1OutBot + Vec3(0f, rightH1, 0f)
                mbDetails.addDoubleSidedQuad(edgeR0, edgeR1, b1Bot, b0Bot, shoulderBowlCol, roadMat)
                mbDetails.addDoubleSidedQuad(b0Bot, b1Bot, b1Top, b0Top, rwCol, kerbMat)
                mbDetails.addDoubleSidedQuad(b0Top, b1Top, b1OutTop, b0OutTop, rwCol, kerbMat)
                mbDetails.addDoubleSidedQuad(b0OutBot, b1OutBot, b1OutTop, b0OutTop, rwCol, kerbMat)
            } else {
                // Kerbs tinted per circuit (flush along local normal u0/u1 on steep symmetric banked bowls!)
                val kerbW = 1.55f
                val kerbLift0 = if (isBankedBowl) u0 * 0.036f else Vec3(0f, 0.036f, 0f)
                val kerbLift1 = if (isBankedBowl) u1 * 0.036f else Vec3(0f, 0.036f, 0f)
                val kColor = if (isBankedBowl) {
                    if ((i / 2) % 2 == 0) Color4.fromHex(0xDC2626) else Color4.fromHex(0xF8FAFC)
                } else {
                    when (i % 3) {
                        0 -> kerbColA
                        1 -> kerbColB
                        else -> kerbWhite
                    }
                }
                if (s0.kerbLeft || isBankedBowl) {
                    mbDetails.addQuad(
                        s0.position - r0 * (hw0 + kerbW) + kerbLift0,
                        s1.position - r1 * (hw1 + kerbW) + kerbLift1,
                        p1LL, p0LL, kColor, kerbMat
                    )
                }
                if (s0.kerbRight || isBankedBowl) {
                    mbDetails.addQuad(
                        p0RR, p1RR,
                        s1.position + r1 * (hw1 + kerbW) + kerbLift1,
                        s0.position + r0 * (hw0 + kerbW) + kerbLift0,
                        kColor, kerbMat
                    )
                }

                // Guardrails along outer runoff edges (perpendicular to wall on banked bowls!)
                val railDist0 = hw0 + (if (s0.isBridge || biome == TrackBiome.MONACO_HARBOR) 2.2f else if (isBankedBowl) 1.75f else 5.0f)
                val railDist1 = hw1 + (if (s1.isBridge || biome == TrackBiome.MONACO_HARBOR) 2.2f else if (isBankedBowl) 1.75f else 5.0f)
                val railUp0 = if (isBankedBowl) u0 else Vec3.UP
                val railUp1 = if (isBankedBowl) u1 else Vec3.UP
                val railHTop = if (isBankedBowl) 2.45f else 1.25f
                val rH0a = railUp0 * 0.25f
                val rH1a = railUp0 * railHTop
                val rH0b = railUp1 * 0.25f
                val rH1b = railUp1 * railHTop
                val rlB0 = s0.position - r0 * railDist0 + rH0a
                val rlT0 = s0.position - r0 * railDist0 + rH1a
                val rlB1 = s1.position - r1 * railDist1 + rH0b
                val rlT1 = s1.position - r1 * railDist1 + rH1b
                val rrB0 = s0.position + r0 * railDist0 + rH0a
                val rrT0 = s0.position + r0 * railDist0 + rH1a
                val rrB1 = s1.position + r1 * railDist1 + rH0b
                val rrT1 = s1.position + r1 * railDist1 + rH1b

                val bowlStripeCol = if ((i / 2) % 2 == 0) Color4.fromHex(0xDC2626) else Color4.fromHex(0xF8FAFC)
                val outerWallColL = if (isBankedBowl && s0.bankingRad < 0f) Color4.fromHex(0x2D333B) else if (isBankedBowl) bowlStripeCol else if (biome == TrackBiome.INDUSTRIAL_DOCKS && abs(s0.curvature) > 0.011f) bowlStripeCol else (if ((i / 2) % 2 == 0) barrierTop else barrierDark)
                val outerWallColR = if (isBankedBowl && s0.bankingRad > 0f) Color4.fromHex(0x2D333B) else if (isBankedBowl) bowlStripeCol else if (biome == TrackBiome.INDUSTRIAL_DOCKS && abs(s0.curvature) > 0.011f) bowlStripeCol else (if ((i / 2) % 2 == 0) barrierTop else barrierDark)
                mbDetails.addDoubleSidedQuad(rlB0, rlB1, rlT1, rlT0, outerWallColL, railMat)
                mbDetails.addDoubleSidedQuad(rrB0, rrB1, rrT1, rrT0, outerWallColR, railMat)

                // Opaque ground contact AO strip hugging the base of each barrier (zero alpha overdraw!)
                val aoMat = VertexMaterial(0f, 1.0f, emissive = 0f, clearCoat = 0f)
                val aoCol = darkenOrLift(barrierDark, 0.34f)
                val aoLift0 = u0 * 0.012f
                val aoLift1 = u1 * 0.012f
                val aoW = 0.95f
                mbDetails.addQuad(
                    s0.position - r0 * railDist0 + aoLift0,
                    s1.position - r1 * railDist1 + aoLift1,
                    s1.position - r1 * (railDist1 - aoW) + aoLift1,
                    s0.position - r0 * (railDist0 - aoW) + aoLift0,
                    aoCol, aoMat
                )
                mbDetails.addQuad(
                    s0.position + r0 * (railDist0 - aoW) + aoLift0,
                    s1.position + r1 * (railDist1 - aoW) + aoLift1,
                    s1.position + r1 * railDist1 + aoLift1,
                    s0.position + r0 * railDist0 + aoLift0,
                    aoCol, aoMat
                )

                if (i % 3 == 0) {
                    mbDetails.addStrut(s0.position - r0 * railDist0, rlT0, 0.10f, 4, barrierDark, railMat)
                    mbDetails.addStrut(s0.position + r0 * railDist0, rrT0, 0.10f, 4, barrierDark, railMat)
                }

                // Neon guardrail top strip for Silverstone Metro night visibility
                if (biome == TrackBiome.SILVERSTONE_METRO) {
                    val stripCol = if ((i / 4) % 2 == 0) accentCol else glowSecondary
                    mbEmissives.addDoubleSidedQuad(rlT0, rlT1, rlT1 + Vec3(0f, 0.18f, 0f), rlT0 + Vec3(0f, 0.18f, 0f), stripCol, VertexMaterial.EMISSIVE_STRONG)
                    mbEmissives.addDoubleSidedQuad(rrT0, rrT1, rrT1 + Vec3(0f, 0.18f, 0f), rrT0 + Vec3(0f, 0.18f, 0f), stripCol, VertexMaterial.EMISSIVE_STRONG)
                }
            }

            // Skip ground aprons and canyon terrain banks when elevated on a bridge, inside a tunnel, or on banked bowls!
            if (!s0.isBridge && !s1.isBridge && !s0.isTunnel && !s1.isTunnel && !isBankedBowl && !isHalfBowl) {
                val apronW = if (biome == TrackBiome.MONACO_HARBOR) 3.4f else 6.8f
                val yApron = Vec3(0f, -0.01f, 0f)
                val shoulderCol = when {
                    biome == TrackBiome.MONACO_HARBOR -> Color4.fromHex(0x474E57)
                    biome == TrackBiome.SILVERSTONE_METRO -> Color4.fromHex(0x161E30)
                    biome == TrackBiome.INDUSTRIAL_DOCKS -> if ((i / 3) % 2 == 0) Color4.fromHex(0x282E36) else Color4.fromHex(0x21272F)
                    s0.kerbLeft || s0.kerbRight -> gravel
                    (i / 4) % 2 == 0 -> grassNear
                    else -> grassAlt
                }
                val apL0 = s0.position - r0 * (hw0 + apronW) + yApron
                val apL1 = s1.position - r1 * (hw1 + apronW) + yApron
                val apR0 = s0.position + r0 * (hw0 + apronW) + yApron
                val apR1 = s1.position + r1 * (hw1 + apronW) + yApron
                mbDetails.addQuad(apL0, apL1, p1LL + yApron, p0LL + yApron, shoulderCol, grassMat)
                mbDetails.addQuad(p0RR + yApron, p1RR + yApron, apR1, apR0, shoulderCol, grassMat)

                // Raised sunken-track embankments hiding distant circuit segments behind the horizon!
                val isPitStraight = s0.sectorName == gridSector || s0.sectorName == "RETA DOS BOXES" || s0.sectorName == "RETA PRINCIPAL" || s0.sectorName == "RETA DO PORTO" || s0.sectorName == "RETA HAMILTON"
                val isPitStraight1 = s1.sectorName == gridSector || s1.sectorName == "RETA DOS BOXES" || s1.sectorName == "RETA PRINCIPAL" || s1.sectorName == "RETA DO PORTO" || s1.sectorName == "RETA HAMILTON"

                val midDist = 17.5f
                val crestDist = 44.0f
                val outerDist = 96.0f
                val leftMidDist = if (biome == TrackBiome.INDUSTRIAL_DOCKS) 8.2f else midDist
                val leftCrestDist = if (biome == TrackBiome.INDUSTRIAL_DOCKS) 13.5f else crestDist

                val leftMidH0 = computeBankHeight(track, s0, -1f, leftMidDist, isPitStraight, 0.48f)
                val leftMidH1 = computeBankHeight(track, s1, -1f, leftMidDist, isPitStraight1, 0.48f)
                val leftCrestH0 = computeBankHeight(track, s0, -1f, leftCrestDist, isPitStraight, 1.0f)
                val leftCrestH1 = computeBankHeight(track, s1, -1f, leftCrestDist, isPitStraight1, 1.0f)

                val rightMidH0 = computeBankHeight(track, s0, 1f, midDist, isPitStraight, 0.48f)
                val rightMidH1 = computeBankHeight(track, s1, 1f, midDist, isPitStraight1, 0.48f)
                val rightCrestH0 = computeBankHeight(track, s0, 1f, crestDist, isPitStraight, 1.0f)
                val rightCrestH1 = computeBankHeight(track, s1, 1f, crestDist, isPitStraight1, 1.0f)

                val lMid0 = Vec3(s0.position.x - r0.x * (hw0 + leftMidDist), leftMidH0, s0.position.z - r0.z * (hw0 + leftMidDist))
                val lMid1 = Vec3(s1.position.x - r1.x * (hw1 + leftMidDist), leftMidH1, s1.position.z - r1.z * (hw1 + leftMidDist))
                val lCrest0 = Vec3(s0.position.x - r0.x * (hw0 + leftCrestDist), leftCrestH0, s0.position.z - r0.z * (hw0 + leftCrestDist))
                val lCrest1 = Vec3(s1.position.x - r1.x * (hw1 + leftCrestDist), leftCrestH1, s1.position.z - r1.z * (hw1 + leftCrestDist))
                val outYBaseL = if (biome == TrackBiome.INDUSTRIAL_DOCKS) (VALLEY_Y + 0.05f) else minOf(leftCrestH0 - 4f, VALLEY_Y)
                val outYBaseL1 = if (biome == TrackBiome.INDUSTRIAL_DOCKS) (VALLEY_Y + 0.05f) else minOf(leftCrestH1 - 4f, VALLEY_Y)
                val outYBaseR = if (biome == TrackBiome.INDUSTRIAL_DOCKS) (VALLEY_Y + 0.05f) else minOf(rightCrestH0 - 4f, VALLEY_Y)
                val outYBaseR1 = if (biome == TrackBiome.INDUSTRIAL_DOCKS) (VALLEY_Y + 0.05f) else minOf(rightCrestH1 - 4f, VALLEY_Y)
                val leftOuterDist = if (biome == TrackBiome.INDUSTRIAL_DOCKS) 140.0f else outerDist
                val lOut0 = Vec3(s0.position.x - r0.x * (hw0 + leftOuterDist), outYBaseL, s0.position.z - r0.z * (hw0 + leftOuterDist))
                val lOut1 = Vec3(s1.position.x - r1.x * (hw1 + leftOuterDist), outYBaseL1, s1.position.z - r1.z * (hw1 + leftOuterDist))

                val rMid0 = Vec3(s0.position.x + r0.x * (hw0 + midDist), rightMidH0, s0.position.z + r0.z * (hw0 + midDist))
                val rMid1 = Vec3(s1.position.x + r1.x * (hw1 + midDist), rightMidH1, s1.position.z + r1.z * (hw1 + midDist))
                val rCrest0 = Vec3(s0.position.x + r0.x * (hw0 + crestDist), rightCrestH0, s0.position.z + r0.z * (hw0 + crestDist))
                val rCrest1 = Vec3(s1.position.x + r1.x * (hw1 + crestDist), rightCrestH1, s1.position.z + r1.z * (hw1 + crestDist))
                val rOut0 = Vec3(s0.position.x + r0.x * (hw0 + outerDist), outYBaseR, s0.position.z + r0.z * (hw0 + outerDist))
                val rOut1 = Vec3(s1.position.x + r1.x * (hw1 + outerDist), outYBaseR1, s1.position.z + r1.z * (hw1 + outerDist))

                val sunDotRight = r0.x * theme.sunDirX + r0.z * theme.sunDirZ
                val shadeL = if (sunDotRight > 0.08f) 1.04f else 0.72f
                val shadeR = if (sunDotRight < -0.08f) 1.04f else 0.72f
                val steepRockL = (leftMidH0 - s0.position.y) > 4.2f
                val steepRockR = (rightMidH0 - s0.position.y) > 4.2f
                val rawBankL = if (steepRockL) (if ((i / 3) % 2 == 0) cliffRock else cliffWarm) else grassAlt
                val rawBankR = if (steepRockR) (if ((i / 3) % 2 == 0) cliffWarm else cliffRock) else grassAlt
                val bankColL = darkenOrLift(rawBankL, shadeL)
                val bankColR = darkenOrLift(rawBankR, shadeR)
                val rawCrest = if ((i / 4) % 2 == 0) grassDeep else darkenOrLift(grassDeep, 1.08f)
                val crestColL = darkenOrLift(rawCrest, (shadeL + 0.18f).coerceAtMost(1.06f))
                val crestColR = darkenOrLift(rawCrest, (shadeR + 0.18f).coerceAtMost(1.06f))

                if (biome == TrackBiome.INDUSTRIAL_DOCKS) {
                    // Weathered concrete pier deck slabs with expansion-joint contrast, yellow hazard quay edge, and vertical seawall into dark bay water!
                    val slabL = when ((i / 4) % 3) {
                        0 -> Color4.fromHex(0x252B33)
                        1 -> Color4.fromHex(0x2C333D)
                        else -> Color4.fromHex(0x20262E)
                    }
                    val slabR = when (((i + 2) / 4) % 3) {
                        0 -> Color4.fromHex(0x2C333D)
                        1 -> Color4.fromHex(0x222830)
                        else -> Color4.fromHex(0x272D36)
                    }
                    val quayEdgeCol = if ((i / 2) % 2 == 0) Color4.fromHex(0xD49B1A) else Color4.fromHex(0x2B313A)
                    val seawallCol = Color4.fromHex(0x2A3440)
                    val deepWaterCol = when ((i / 5) % 3) {
                        0 -> Color4.fromHex(0x0C3F63)
                        1 -> Color4.fromHex(0x114E78)
                        else -> Color4.fromHex(0x093250)
                    }
                    val foamCol = Color4.fromHex(0x9BCBE0)
                    val waterMat = VertexMaterial(metallic = 0.14f, roughness = 0.34f, emissive = 0f, clearCoat = 0.38f)

                    val lLip0 = Vec3(lCrest0.x, lCrest0.y, lCrest0.z)
                    val lLip1 = Vec3(lCrest1.x, lCrest1.y, lCrest1.z)
                    val lWallBot0 = Vec3(lCrest0.x, VALLEY_Y - 0.15f, lCrest0.z)
                    val lWallBot1 = Vec3(lCrest1.x, VALLEY_Y - 0.15f, lCrest1.z)
                    val lFoam0 = Vec3(s0.position.x - r0.x * (hw0 + leftCrestDist + 2.8f), VALLEY_Y + 0.08f, s0.position.z - r0.z * (hw0 + leftCrestDist + 2.8f))
                    val lFoam1 = Vec3(s1.position.x - r1.x * (hw1 + leftCrestDist + 2.8f), VALLEY_Y + 0.08f, s1.position.z - r1.z * (hw1 + leftCrestDist + 2.8f))
                    val lEdgeIn0 = Vec3(s0.position.x - r0.x * (hw0 + leftCrestDist - 1.2f), leftCrestH0 + 0.03f, s0.position.z - r0.z * (hw0 + leftCrestDist - 1.2f))
                    val lEdgeIn1 = Vec3(s1.position.x - r1.x * (hw1 + leftCrestDist - 1.2f), leftCrestH1 + 0.03f, s1.position.z - r1.z * (hw1 + leftCrestDist - 1.2f))

                    val rLip0 = Vec3(rCrest0.x, rCrest0.y, rCrest0.z)
                    val rLip1 = Vec3(rCrest1.x, rCrest1.y, rCrest1.z)
                    val rWallBot0 = Vec3(rCrest0.x, VALLEY_Y - 0.15f, rCrest0.z)
                    val rWallBot1 = Vec3(rCrest1.x, VALLEY_Y - 0.15f, rCrest1.z)
                    val rEdgeIn0 = Vec3(s0.position.x + r0.x * (hw0 + crestDist - 1.4f), rightCrestH0 + 0.03f, s0.position.z + r0.z * (hw0 + crestDist - 1.4f))
                    val rEdgeIn1 = Vec3(s1.position.x + r1.x * (hw1 + crestDist - 1.4f), rightCrestH1 + 0.03f, s1.position.z + r1.z * (hw1 + crestDist - 1.4f))

                    // Narrow left waterfront pier -> open Pacific sea with white shoreline foam right beside the driver!
                    mbDetails.addQuad(lMid0, lMid1, apL1, apL0, slabL, matteMat)
                    mbDetails.addQuad(lLip0, lLip1, lMid1, lMid0, darkenOrLift(slabL, 0.90f), matteMat)
                    mbDetails.addQuad(lLip0, lLip1, lEdgeIn1, lEdgeIn0, quayEdgeCol, matteMat)
                    mbDetails.addDoubleSidedQuad(lLip0, lLip1, lWallBot1, lWallBot0, seawallCol, matteMat)
                    mbDetails.addQuad(lFoam0, lFoam1, lWallBot1, lWallBot0, foamCol, matteMat)
                    mbDetails.addQuad(lOut0, lOut1, lFoam1, lFoam0, deepWaterCol, waterMat)

                    // Right landward concrete industrial yard deck
                    mbDetails.addQuad(apR0, apR1, rMid1, rMid0, slabR, matteMat)
                    mbDetails.addQuad(rMid0, rMid1, rLip1, rLip0, darkenOrLift(slabR, 0.90f), matteMat)
                    mbDetails.addQuad(rEdgeIn0, rEdgeIn1, rLip1, rLip0, quayEdgeCol, matteMat)
                    mbDetails.addDoubleSidedQuad(rLip0, rLip1, rWallBot1, rWallBot0, seawallCol, matteMat)
                    mbDetails.addQuad(rWallBot0, rWallBot1, rOut1, rOut0, deepWaterCol, waterMat)
                } else {
                    mbDetails.addQuad(lMid0, lMid1, apL1, apL0, bankColL, grassMat)
                    mbDetails.addQuad(lCrest0, lCrest1, lMid1, lMid0, crestColL, grassMat)
                    mbDetails.addQuad(lOut0, lOut1, lCrest1, lCrest0, grassDeep, grassMat)

                    mbDetails.addQuad(apR0, apR1, rMid1, rMid0, bankColR, grassMat)
                    mbDetails.addQuad(rMid0, rMid1, rCrest1, rCrest0, crestColR, grassMat)
                    mbDetails.addQuad(rCrest0, rCrest1, rOut1, rOut0, grassDeep, grassMat)
                }

                // Seal embankment end-caps whenever terrain transitions into/out of a bridge or tunnel (fixes Suzuka hollow mountain!)
                val sPrev = samples[(i - 1 + n) % n]
                val sNext2 = samples[(i + 2) % n]
                val startCap = sPrev.isBridge || sPrev.isTunnel || sPrev.isLoop
                val endCap = sNext2.isBridge || sNext2.isTunnel || sNext2.isLoop
                if (startCap) {
                    val baseY = minOf(s0.position.y, VALLEY_Y) - 4.0f
                    val lbAp = Vec3(apL0.x, baseY, apL0.z)
                    val lbMid = Vec3(lMid0.x, baseY, lMid0.z)
                    val lbCrest = Vec3(lCrest0.x, baseY, lCrest0.z)
                    val lbOut = Vec3(lOut0.x, baseY, lOut0.z)
                    mbDetails.addDoubleSidedQuad(apL0, lMid0, lbMid, lbAp, cliffRock, grassMat)
                    mbDetails.addDoubleSidedQuad(lMid0, lCrest0, lbCrest, lbMid, cliffRock, grassMat)
                    mbDetails.addDoubleSidedQuad(lCrest0, lOut0, lbOut, lbCrest, grassDeep, grassMat)

                    val rbAp = Vec3(apR0.x, baseY, apR0.z)
                    val rbMid = Vec3(rMid0.x, baseY, rMid0.z)
                    val rbCrest = Vec3(rCrest0.x, baseY, rCrest0.z)
                    val rbOut = Vec3(rOut0.x, baseY, rOut0.z)
                    mbDetails.addDoubleSidedQuad(apR0, rMid0, rbMid, rbAp, cliffRock, grassMat)
                    mbDetails.addDoubleSidedQuad(rMid0, rCrest0, rbCrest, rbMid, cliffRock, grassMat)
                    mbDetails.addDoubleSidedQuad(rCrest0, rOut0, rbOut, rbCrest, grassDeep, grassMat)
                }
                if (endCap) {
                    val baseY = minOf(s1.position.y, VALLEY_Y) - 4.0f
                    val lbAp = Vec3(apL1.x, baseY, apL1.z)
                    val lbMid = Vec3(lMid1.x, baseY, lMid1.z)
                    val lbCrest = Vec3(lCrest1.x, baseY, lCrest1.z)
                    val lbOut = Vec3(lOut1.x, baseY, lOut1.z)
                    mbDetails.addDoubleSidedQuad(apL1, lMid1, lbMid, lbAp, cliffRock, grassMat)
                    mbDetails.addDoubleSidedQuad(lMid1, lCrest1, lbCrest, lbMid, cliffRock, grassMat)
                    mbDetails.addDoubleSidedQuad(lCrest1, lOut1, lbOut, lbCrest, grassDeep, grassMat)

                    val rbAp = Vec3(apR1.x, baseY, apR1.z)
                    val rbMid = Vec3(rMid1.x, baseY, rMid1.z)
                    val rbCrest = Vec3(rCrest1.x, baseY, rCrest1.z)
                    val rbOut = Vec3(rOut1.x, baseY, rOut1.z)
                    mbDetails.addDoubleSidedQuad(apR1, rMid1, rbMid, rbAp, cliffRock, grassMat)
                    mbDetails.addDoubleSidedQuad(rMid1, rCrest1, rbCrest, rbMid, cliffRock, grassMat)
                    mbDetails.addDoubleSidedQuad(rCrest1, rOut1, rbOut, rbCrest, grassDeep, grassMat)
                }
            }

            // Guardrail reflector tabs
            if (i % bollardStep == 0 && !s0.isTunnel && !isHalfBowl) {
                val bDist = hw0 + (if (s0.isBridge || biome == TrackBiome.MONACO_HARBOR) 2.2f else if (isBankedBowl) 1.75f else 5.0f)
                val postCol = if ((i / bollardStep) % 2 == 0) accentCol else asphaltLine
                val yawB = atan2(s0.forward.x, s0.forward.z)
                val bollardMat = VertexMaterial(0f, 0.45f, emissive = 1.05f, clearCoat = 0f)
                val bL = s0.position - r0 * bDist + Vec3(0f, 1.28f, 0f)
                val bR = s0.position + r0 * bDist + Vec3(0f, 1.28f, 0f)
                mbEmissives.addChamferedPrism(bL, 0.09f, 0.13f, 0.22f, 0.02f, postCol, bollardMat, rotY = yawB)
                mbEmissives.addChamferedPrism(bR, 0.09f, 0.13f, 0.22f, 0.02f, postCol, bollardMat, rotY = yawB)
            }

            // Biome-styled Floodlights / Street Lamps (on flat right side only along half-banked bowl!)
            if (i % floodlightStep == 0 && !s0.isTunnel && !s0.isBridge) {
                val side = if (isHalfBowl) 1f else if ((i / floodlightStep) % 2 == 0) 1f else -1f
                val base = s0.position + r0 * (side * (hw0 + FLOODLIGHT_OFFSET))
                TrackBiomeStructures.buildFloodlight(mbProps, mbEmissives, base, glowLamp, biome, mbPropShadows)
            }

            // Biome-specific scenery!
            if (biome == TrackBiome.SILVERSTONE_METRO) {
                // Towering futuristic skyscrapers forming dramatic glowing urban canyons!
                if (i % buildingStep == 0 && !s0.isBridge) {
                    val side = if ((i / buildingStep) % 2 == 0) 1f else -1f
                    val dist = 24f + ((i * 11) % 18)
                    val bPos = Vec3(s0.position.x + r0.x * (side * (hw0 + dist)), VALLEY_Y, s0.position.z + r0.z * (side * (hw0 + dist)))
                    if (isClearOfTrack(track, bPos, 16f)) {
                        val yaw = atan2(s0.forward.x, s0.forward.z)
                        TrackPropsBuilder.buildMetroSkyscraper(mbProps, mbEmissives, bPos, yaw, i, theme)
                    }
                    // Second taller back row skyscraper for dense metropolis skyline!
                    if (density >= 0.85f && (i / buildingStep) % 2 == 0) {
                        val dist2 = 62f + ((i * 7) % 22)
                        val bPos2 = Vec3(s0.position.x - r0.x * (side * (hw0 + dist2)), VALLEY_Y, s0.position.z - r0.z * (side * (hw0 + dist2)))
                        if (isClearOfTrack(track, bPos2, 22f)) {
                            TrackPropsBuilder.buildMetroSkyscraper(mbProps, mbEmissives, bPos2, atan2(s0.forward.x, s0.forward.z), i + 17, theme)
                        }
                    }
                }
            } else if (biome == TrackBiome.MONACO_HARBOR) {
                // Optimized Mediterranean buildings & harbor yachts strictly clear of track & hairpins
                val monacoStep = maxOf(buildingStep, 16)
                if (i % monacoStep == 0 && !s0.isTunnel && !s0.isBridge) {
                    val cityPos = Vec3(s0.position.x + r0.x * (hw0 + 26f), s0.position.y - 1f, s0.position.z + r0.z * (hw0 + 26f))
                    if (isClearOfTrack(track, cityPos, 22f)) {
                        TrackPropsBuilder.buildMonacoBuilding(mbProps, mbEmissives, cityPos, atan2(s0.forward.x, s0.forward.z), i)
                    }
                    if (i % (monacoStep * 2) == 0 && s0.position.y < 14f) {
                        val yachtPos = Vec3(s0.position.x - r0.x * (hw0 + 32f), VALLEY_Y + 0.2f, s0.position.z - r0.z * (hw0 + 32f))
                        if (isClearOfTrack(track, yachtPos, 24f)) {
                            TrackPropsBuilder.buildMonacoYacht(mbProps, yachtPos, atan2(s0.forward.x, s0.forward.z) + 0.3f, 0.85f + (i % 3) * 0.22f)
                        }
                    }
                }
            } else if (biome == TrackBiome.INDUSTRIAL_DOCKS) {
                // LEFT (outer ocean side): wide-open Pacific sea, moored giant cargo ships, tugboats & cranes reaching over decks!
                // RIGHT (landward side): coherent cargo warehouses, multi-row container yards, fuel silos & parked semi-trucks!
                val dockStep = maxOf(buildingStep, 12)
                if (i % dockStep == 0 && !s0.isTunnel && !s0.isBridge && !isBankedBowl) {
                    val yawBase = atan2(s0.forward.x, s0.forward.z)
                    val zoneIdx = i / dockStep
                    val sector = s0.sectorName
                    val isOilTerminal = sector == "ENTRADA DA BACIA" || sector == "RETA DO CANAL"
                    val isWarehouseZone = sector == "DOCA LESTE" || sector == "PIER LESTE" || (zoneIdx % 3 == 1 && sector != "LARGADA / CHEGADA")

                    // Landward RIGHT side: aligned cargo terminal architecture
                    val rightDist = if (isWarehouseZone) 24.0f else 19.5f
                    val cPosR = Vec3(s0.position.x + r0.x * (hw0 + rightDist), s0.position.y - 0.16f, s0.position.z + r0.z * (hw0 + rightDist))
                    if (isClearOfTrack(track, cPosR, 14.5f)) {
                        when {
                            isOilTerminal && zoneIdx % 2 == 0 ->
                                TrackPropsBuilder.buildDockFuelSilo(mbProps, mbEmissives, cPosR, yawBase, zoneIdx + 3, mbPropShadows)
                            isWarehouseZone ->
                                TrackPropsBuilder.buildDockWarehouse(mbProps, mbEmissives, cPosR, yawBase, zoneIdx + 1, mbPropShadows)
                            else ->
                                TrackPropsBuilder.buildDockContainerStack(mbProps, cPosR, yawBase, zoneIdx + 5, mbPropShadows)
                        }
                    }

                    // Parked container semi-truck neatly inside the RIGHT concrete apron aisle
                    if (zoneIdx % 2 == 0) {
                        val truckPos = Vec3(s0.position.x + r0.x * (hw0 + 10.6f), s0.position.y - 0.14f, s0.position.z + r0.z * (hw0 + 10.6f))
                        if (isClearOfTrack(track, truckPos, 8.8f)) {
                            TrackPropsBuilder.buildDockCargoTruck(mbProps, mbEmissives, truckPos, yawBase, zoneIdx, mbPropShadows)
                        }
                    }

                    // LEFT waterfront: tall harbor gantry cranes perched on the narrow pier edge reaching OUT over moored ships!
                    if (zoneIdx % 3 == 0) {
                        val cranePos = Vec3(s0.position.x - r0.x * (hw0 + 13.0f), s0.position.y - 0.16f, s0.position.z - r0.z * (hw0 + 13.0f))
                        if (isClearOfTrack(track, cranePos, 11.5f)) {
                            TrackPropsBuilder.buildHarborGantryCrane(mbProps, mbEmissives, cranePos, yawBase, i)
                        }
                    }

                    // Massive ocean-going container cargo ships moored RIGHT beside the open seawall!
                    if (zoneIdx % 5 == 1) {
                        val shipPos = Vec3(s0.position.x - r0.x * (hw0 + 34.0f), VALLEY_Y + 0.05f, s0.position.z - r0.z * (hw0 + 34.0f))
                        if (isClearOfTrack(track, shipPos, 24.0f)) {
                            val shipYaw = yawBase + if (zoneIdx % 10 == 1) 0f else PI.toFloat()
                            val shipScale = if (zoneIdx % 10 == 1) 1.04f else 0.88f
                            TrackPropsBuilder.buildCargoShip(mbProps, mbEmissives, shipPos, shipYaw, zoneIdx, shipScale)
                        }
                    }

                    // Compact harbor tugboats cruising further out in the blue Pacific channel
                    if (zoneIdx % 4 == 3) {
                        val tugPos = Vec3(s0.position.x - r0.x * (hw0 + 68.0f), VALLEY_Y + 0.05f, s0.position.z - r0.z * (hw0 + 68.0f))
                        if (isClearOfTrack(track, tugPos, 48.0f)) {
                            TrackPropsBuilder.buildHarborTugboat(mbProps, mbEmissives, tugPos, yawBase + 0.35f, zoneIdx)
                        }
                    }
                }
                // Large directional curve chevron warning sign barriers (`<<<` / `>>>`) on outer apexes!
                if (!s0.isTunnel && !s0.isBridge && !isHalfBowl && i % 3 == 0) {
                    val isNearRedBridge = s0.sectorName == "PONTE VERMELHA" || (s0.sectorName == "CAIS SHORELINE" && (i < startFinishIdx || i > n - 28))
                    if (abs(s0.curvature) > 0.010f || isNearRedBridge) {
                        val outerSide = if (isNearRedBridge) 1f else if (s0.curvature > 0f) -1f else 1f
                        val boardDist = hw0 + 5.4f
                        val boardPos = s0.position + r0 * (outerSide * boardDist)
                        val boardMat = VertexMaterial(0f, 0.65f, emissive = 0.06f, clearCoat = 0.12f)
                        val signBlack = Color4.fromHex(0x11151B)
                        val signWhite = Color4.fromHex(0xF8FAFC)
                        val poleIron = Color4.fromHex(0x374151)
                        // Twin steel mounting posts grounded below curb height
                        mbProps.addStrut(boardPos + s0.forward * (-1.1f), boardPos + s0.forward * (-1.1f) + Vec3(0f, 3.1f, 0f), 0.11f, 4, poleIron, railMat)
                        mbProps.addStrut(boardPos + s0.forward * 1.1f, boardPos + s0.forward * 1.1f + Vec3(0f, 3.1f, 0f), 0.11f, 4, poleIron, railMat)
                        // Crisp tall black signboard oriented along track tangent facing drivers
                        val sFwd = s0.forward
                        val sIn = r0 * (-outerSide * 0.14f)
                        val halfLen = 1.65f
                        val botY = 1.18f
                        val topY = 3.45f
                        val pBL = boardPos - sFwd * halfLen + Vec3(0f, botY, 0f) + sIn
                        val pBR = boardPos + sFwd * halfLen + Vec3(0f, botY, 0f) + sIn
                        val pTR = boardPos + sFwd * halfLen + Vec3(0f, topY, 0f) + sIn
                        val pTL = boardPos - sFwd * halfLen + Vec3(0f, topY, 0f) + sIn
                        mbProps.addDoubleSidedQuad(pBL, pBR, pTR, pTL, signBlack, boardMat)
                        // Bold thick painted WHITE chevron arrow pointing into the turn direction!
                        val turnDir = if (outerSide < 0f) 1f else -1f
                        val midY = (botY + topY) * 0.5f
                        val tipOff = sFwd * (0.95f * turnDir)
                        val tailOff = sFwd * (-0.85f * turnDir)
                        val arrowLift = sIn * 1.45f
                        val thick = 0.52f
                        // Upper chevron diagonal bar
                        mbProps.addDoubleSidedQuad(
                            boardPos + tipOff + Vec3(0f, midY + 0.02f, 0f) + arrowLift,
                            boardPos + tipOff + Vec3(0f, midY + thick, 0f) + arrowLift,
                            boardPos + tailOff + Vec3(0f, topY - 0.14f, 0f) + arrowLift,
                            boardPos + tailOff + Vec3(0f, topY - 0.14f - thick, 0f) + arrowLift,
                            signWhite, boardMat
                        )
                        // Lower chevron diagonal bar
                        mbProps.addDoubleSidedQuad(
                            boardPos + tipOff + Vec3(0f, midY - thick, 0f) + arrowLift,
                            boardPos + tipOff + Vec3(0f, midY - 0.02f, 0f) + arrowLift,
                            boardPos + tailOff + Vec3(0f, botY + 0.14f + thick, 0f) + arrowLift,
                            boardPos + tailOff + Vec3(0f, botY + 0.14f, 0f) + arrowLift,
                            signWhite, boardMat
                        )
                    }
                }
                // Heavy reflective metallic IRON red overpass bridge ("PONTE VERMELHA") matching reference!
                if (s0.sectorName == "PONTE VERMELHA" && sPrevSectorDiff(samples, i, n)) {
                    val bYaw = atan2(s0.forward.x, s0.forward.z)
                    val redSteel = Color4.fromHex(0xB41E24)
                    val redDeep = Color4.fromHex(0x7A1217)
                    val darkIron = Color4.fromHex(0x3B0C11)
                    val railIron = Color4.fromHex(0x1E242B)
                    val bridgeMat = VertexMaterial(metallic = 0.58f, roughness = 0.28f, emissive = 0f, clearCoat = 0.36f)
                    val flangeMat = VertexMaterial(metallic = 0.68f, roughness = 0.26f, emissive = 0f, clearCoat = 0.28f)
                    val spanHalf = hw0 + 10.6f
                    val clearH = 11.4f
                    val deckDepth = 6.2f
                    val deckHalfH = 1.65f
                    val deckCenter = s0.position + Vec3(0f, clearH, 0f)

                    // 1) Main heavy crimson metallic steel box girder
                    mbProps.addChamferedPrism(deckCenter, spanHalf + 3.2f, deckHalfH, deckDepth, 0.20f, redSteel, bridgeMat, rotY = bYaw)
                    // 2) Dark shadowed underside soffit plate
                    mbProps.addChamferedPrism(deckCenter + Vec3(0f, -deckHalfH + 0.08f, 0f), spanHalf + 2.8f, 0.24f, deckDepth - 0.5f, 0.05f, darkIron, flangeMat, rotY = bYaw)
                    // 3) Protruding dark-iron top & bottom I-beam flanges along front & rear faces
                    val fwdBridge = s0.forward
                    for (faceSign in floatArrayOf(-1f, 1f)) {
                        val fOff = fwdBridge * (faceSign * (deckDepth * 0.5f + 0.24f))
                        mbProps.addChamferedPrism(deckCenter + fOff + Vec3(0f, deckHalfH - 0.22f, 0f), spanHalf + 3.4f, 0.26f, 0.42f, 0.05f, redDeep, flangeMat, rotY = bYaw)
                        mbProps.addChamferedPrism(deckCenter + fOff + Vec3(0f, -deckHalfH + 0.24f, 0f), spanHalf + 3.4f, 0.28f, 0.44f, 0.05f, darkIron, flangeMat, rotY = bYaw)
                        // Vertical iron web stiffener ribs across the span
                        var ribLat = -spanHalf + 2.5f
                        while (ribLat <= spanHalf - 2.0f) {
                            val rPos = deckCenter + r0 * ribLat + fOff
                            mbProps.addChamferedPrism(rPos, 0.22f, deckHalfH - 0.28f, 0.36f, 0.04f, darkIron, flangeMat, rotY = bYaw)
                            ribLat += 5.4f
                        }
                    }
                    // 4) Top dark steel bridge guardrail parapet
                    mbProps.addChamferedPrism(deckCenter + fwdBridge * (deckDepth * 0.48f) + Vec3(0f, deckHalfH + 0.65f, 0f), spanHalf + 3.2f, 0.14f, 0.18f, 0.03f, railIron, flangeMat, rotY = bYaw)
                    mbProps.addChamferedPrism(deckCenter - fwdBridge * (deckDepth * 0.48f) + Vec3(0f, deckHalfH + 0.65f, 0f), spanHalf + 3.2f, 0.14f, 0.18f, 0.03f, railIron, flangeMat, rotY = bYaw)

                    // 5) Massive FLARED TRAPEZOIDAL red right abutment pier (exact monument silhouette from reference!)
                    val pierBaseY = VALLEY_Y - 2.0f
                    val pierTopY = deckCenter.y - deckHalfH + 0.35f
                    val rPierCenter = s0.position + r0 * (hw0 + 6.4f)
                    val topHalfW = 2.65f
                    val botHalfW = 4.15f
                    val topHalfD = 3.10f
                    val botHalfD = 4.35f
                    val pBotRing = listOf(
                        Vec3(rPierCenter.x - r0.x * botHalfW - fwdBridge.x * botHalfD, pierBaseY, rPierCenter.z - r0.z * botHalfW - fwdBridge.z * botHalfD),
                        Vec3(rPierCenter.x + r0.x * botHalfW - fwdBridge.x * botHalfD, pierBaseY, rPierCenter.z + r0.z * botHalfW - fwdBridge.z * botHalfD),
                        Vec3(rPierCenter.x + r0.x * botHalfW + fwdBridge.x * botHalfD, pierBaseY, rPierCenter.z + r0.z * botHalfW + fwdBridge.z * botHalfD),
                        Vec3(rPierCenter.x - r0.x * botHalfW + fwdBridge.x * botHalfD, pierBaseY, rPierCenter.z - r0.z * botHalfW + fwdBridge.z * botHalfD)
                    )
                    val pTopRing = listOf(
                        Vec3(rPierCenter.x - r0.x * topHalfW - fwdBridge.x * topHalfD, pierTopY, rPierCenter.z - r0.z * topHalfW - fwdBridge.z * topHalfD),
                        Vec3(rPierCenter.x + r0.x * topHalfW - fwdBridge.x * topHalfD, pierTopY, rPierCenter.z + r0.z * topHalfW - fwdBridge.z * topHalfD),
                        Vec3(rPierCenter.x + r0.x * topHalfW + fwdBridge.x * topHalfD, pierTopY, rPierCenter.z + r0.z * topHalfW + fwdBridge.z * topHalfD),
                        Vec3(rPierCenter.x - r0.x * topHalfW + fwdBridge.x * topHalfD, pierTopY, rPierCenter.z - r0.z * topHalfW + fwdBridge.z * topHalfD)
                    )
                    mbProps.addLoft(listOf(pBotRing, pTopRing), redDeep, bridgeMat, closedRing = true, capStart = true, capEnd = true)

                    // 6) Heavy left crimson buttress pier anchored firmly behind the yellow bowl crest
                    val pierH = (pierTopY - pierBaseY) * 0.5f
                    val pierMidY = pierBaseY + pierH
                    val lPier = s0.position - r0 * (hw0 + 6.4f)
                    mbProps.addChamferedPrism(Vec3(lPier.x, pierMidY, lPier.z), 3.1f, pierH, 5.4f, 0.22f, redSteel, bridgeMat, rotY = bYaw)

                    // 7) Subtle slim amber warning accent under soffit edge
                    mbEmissives.addChamferedPrism(deckCenter + Vec3(0f, -deckHalfH - 0.08f, 0f), spanHalf - 1.5f, 0.09f, 0.24f, 0.03f, Color4.fromHex(0xFACC15), VertexMaterial.EMISSIVE_STRONG, rotY = bYaw)

                    // 8) Opaque cast shadow strip hugging the exact asymmetric bowl + flat road profile right beneath the deck!
                    val shMat = VertexMaterial(0f, 1.0f, emissive = 0f, clearCoat = 0f)
                    val shCol = Color4.fromHex(0x0D1117, 1f)
                    val shHalfD = 3.8f
                    val shSteps = 8
                    for (sk in 0 until shSteps) {
                        val la = -hw0 + (2f * hw0) * (sk.toFloat() / shSteps)
                        val lb = -hw0 + (2f * hw0) * ((sk + 1).toFloat() / shSteps)
                        val ya = s0.position.y + (if (isHalfBowl0) InterlagosTrack.halfBowlRise(la, hw0, s0.bankingRad) else 0f) + 0.045f
                        val yb = s0.position.y + (if (isHalfBowl0) InterlagosTrack.halfBowlRise(lb, hw0, s0.bankingRad) else 0f) + 0.045f
                        val sa = Vec3(s0.position.x + r0.x * la, ya, s0.position.z + r0.z * la)
                        val sb = Vec3(s0.position.x + r0.x * lb, yb, s0.position.z + r0.z * lb)
                        mbPropShadows.addDoubleSidedQuad(
                            sa - fwdBridge * shHalfD,
                            sa + fwdBridge * shHalfD,
                            sb + fwdBridge * shHalfD,
                            sb - fwdBridge * shHalfD,
                            shCol, shMat
                        )
                    }
                }
            } else if (i % treeStep == 0 && !s0.isBridge && !s0.isTunnel && s0.sectorName != gridSector) {
                val pSamp = samples[(i - 2 + n) % n]
                val nSamp = samples[(i + 2) % n]
                if (!pSamp.isBridge && !nSamp.isBridge && !pSamp.isTunnel && !nSamp.isTunnel) {
                    val side = if ((i / treeStep) % 2 == 0) 1f else -1f
                    val dist = 12.6f + ((i * 7) % 10)
                    val treeBaseY = computeBankHeight(track, s0, side, dist, false, (dist - 6.2f) / 37.8f) - 0.8f
                    val treePos = Vec3(
                        s0.position.x + r0.x * (side * (hw0 + dist)),
                        maxOf(treeBaseY, s0.position.y - 0.8f),
                        s0.position.z + r0.z * (side * (hw0 + dist))
                    )
                    if (isClearOfTrack(track, treePos, 10.5f)) {
                        TrackPropsBuilder.buildBiomeTree(mbProps, treePos, biome, scale = 0.95f + ((i % 4) * 0.24f), seed = i, mbShadows = mbPropShadows)
                    }
                }
            }
        }

        // Biome-distinct Start / Finish Gantry Bridge
        if (startFinishIdx in startIdx until endIdx) {
            TrackBiomeStructures.buildStartGantry(mbProps, mbEmissives, samples[startFinishIdx], accentCol, biome, mbPropShadows)
        }

        // Biome-distinct Main Grandstands & Pit Garages (verified clear of neighboring corners!)
        if (biome != TrackBiome.INDUSTRIAL_DOCKS) {
            for (gIdx in 0 until 4) {
                val sIdx = (startFinishIdx - 28 + gIdx * 18 + n) % n
                if (sIdx in startIdx until endIdx) {
                    val s = samples[sIdx]
                    val yaw = atan2(s.forward.x, s.forward.z)
                    val standPos = s.position - s.right * (s.halfWidth + 19.0f) - Vec3(0f, 0.20f, 0f)
                    if (isClearOfTrackExceptRange(track, standPos, 11.0f, sIdx, 24)) {
                        TrackBiomeStructures.buildGrandstand(mbProps, mbEmissives, standPos, yaw, accentCol, biome, mbPropShadows)
                    }
                }
            }
        }
        for (pIdx in 0 until 3) {
            val sIdx = (startFinishIdx - 24 + pIdx * 20 + n) % n
            if (sIdx in startIdx until endIdx) {
                val s = samples[sIdx]
                val yaw = atan2(s.forward.x, s.forward.z)
                val pitPos = s.position + s.right * (s.halfWidth + 18.0f) - Vec3(0f, 0.20f, 0f)
                if (isClearOfTrackExceptRange(track, pitPos, 11.0f, sIdx, 24)) {
                    TrackBiomeStructures.buildPitGarageBuilding(mbProps, mbEmissives, pitPos, yaw, accentCol, biome, mbPropShadows)
                }
            }
        }

        // Nitro Boost Pads belonging to this chunk (arc-length accurate index!)
        for (pad in track.boostPads) {
            val padIdx = track.sampleIndexForProgress(pad.progress)
            if (padIdx in startIdx until endIdx) {
                TrackPropsBuilder.buildBoostPadMesh(mbEmissives, track, pad)
            }
        }

        // Biome overpass bridges (Monza historic red-brick arches, Shanghai red lotus media bridge)
        TrackBiomeStructures.buildBiomeOverpassBridges(mbProps, mbEmissives, track, startIdx, endIdx, mbPropShadows)

        // Unique signature circuit landmark (Austin Tower, Suzuka Ferris Wheel, Sepang Wing, Shanghai Twin Bridge)
        TrackPropsBuilder.buildCircuitLandmark(mbProps, mbEmissives, track, startIdx, endIdx)

        return GeneratedTrackChunk(
            index = safeIdx,
            asphalt = mbAsphalt.build(),
            roadDetails = mbDetails.build(),
            props = mbProps.build(),
            emissives = mbEmissives.build(),
            propShadows = mbPropShadows.build()
        )
    }

    private fun computeBankHeight(
        track: InterlagosTrack,
        s: TrackSample,
        side: Float,
        offsetFromEdge: Float,
        isPitStraight: Boolean,
        slopeFrac: Float
    ): Float {
        if (track.theme.biome == TrackBiome.INDUSTRIAL_DOCKS) {
            // Completely flat concrete harbor quay out to the pier edge — zero embankments hiding containers or cranes!
            return s.position.y - 0.16f
        }
        val d = s.distance
        val vx = s.position.x + s.right.x * (side * (s.halfWidth + offsetFromEdge))
        val vz = s.position.z + s.right.z * (side * (s.halfWidth + offsetFromEdge))
        val strength = track.definition.terrainBankStrength

        val baseNoise = if (isPitStraight) {
            if (offsetFromEdge < 28f) -0.4f else 6.0f + 4.5f * sin(d * 0.011f + side)
        } else {
            val wave1 = sin(d * 0.0046f + side * 1.4f)
            val wave2 = cos(d * 0.0115f - side * 0.9f)
            val wave3 = sin(d * 0.023f + side * 2.2f)
            val rawRidge = (16.5f + wave1 * 15.0f + wave2 * 9.0f + wave3 * 3.8f) * strength
            if (wave1 < -0.82f && wave2 < -0.15f) {
                -2.0f + (wave2 + 1f) * 1.2f
            } else {
                rawRidge.coerceIn(4.0f, 44.0f)
            }
        }

        var targetY = s.position.y + baseNoise * slopeFrac

        // Guarantee NO terrain/ghost mountain ever clips onto neighboring hairpins, tunnels, or bridge ramps!
        val samples = track.samples
        val n = samples.size
        val ownIdx = s.index
        for (k in 0 until n step 2) {
            val idxDiff = abs(k - ownIdx).let { minOf(it, n - it) }
            if (idxDiff < 14) continue
            val other = samples[k]
            if (other.isLoop) continue
            val dx = vx - other.position.x
            val dz = vz - other.position.z
            val edgeDist = sqrt(dx * dx + dz * dz) - other.halfWidth
            if (edgeDist < 38f) {
                val clearance = ((edgeDist - 14f) / 24f).coerceIn(0f, 1f)
                val safeMax = if (other.isBridge && other.position.y > s.position.y + 4f) {
                    // Never allow embankments to rise anywhere near a bridge deck overhead
                    other.position.y - 4.2f
                } else {
                    other.position.y - 1.2f + clearance * 28f
                }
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

    private fun isClearOfTrackExceptRange(
        track: InterlagosTrack,
        pos: Vec3,
        minClearanceFromEdge: Float,
        excludeCenterIdx: Int,
        excludeWindow: Int
    ): Boolean {
        val samples = track.samples
        val n = samples.size
        for (i in samples.indices step 3) {
            val idxDiff = abs(i - excludeCenterIdx).let { minOf(it, n - it) }
            if (idxDiff <= excludeWindow) continue
            val s = samples[i]
            val dx = pos.x - s.position.x
            val dz = pos.z - s.position.z
            val req = s.halfWidth + minClearanceFromEdge
            if (dx * dx + dz * dz < req * req) return false
        }
        return true
    }

    private fun buildHorizonMesh(track: InterlagosTrack, theme: TrackEnvironmentTheme): MeshData {
        val mb = MeshBuilder()
        val samples = track.samples
        val cx = track.centerX
        val cz = track.centerZ
        val maxR = track.maxRadius
        val biome = theme.biome

        val valleyCol = Color4.fromHex(theme.grassFarHex)
        val valleySegs = 32
        val valleyR = maxR * 3.0f
        val valleyMat = when (biome) {
            TrackBiome.MONACO_HARBOR -> VertexMaterial(metallic = 0.25f, roughness = 0.18f, emissive = 0f, clearCoat = 0.80f)
            TrackBiome.INDUSTRIAL_DOCKS -> VertexMaterial(metallic = 0.14f, roughness = 0.34f, emissive = 0f, clearCoat = 0.38f)
            else -> VertexMaterial(0f, 0.89f, 0f, 0f)
        }
        for (i in 0 until valleySegs) {
            val a0 = (i.toFloat() / valleySegs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / valleySegs) * (PI * 2.0).toFloat()
            val c = Vec3(cx, VALLEY_Y, cz)
            val p1 = Vec3(cx + cos(a1) * valleyR, VALLEY_Y, cz + sin(a1) * valleyR)
            val p0 = Vec3(cx + cos(a0) * valleyR, VALLEY_Y, cz + sin(a0) * valleyR)
            val waterBandCol = if (biome == TrackBiome.INDUSTRIAL_DOCKS && i % 2 == 0) {
                Color4.fromHex(0x0E4B73)
            } else {
                valleyCol
            }
            mb.addTri(c, p1, p0, waterBandCol, valleyMat, customNormal = Vec3.UP)
        }

        // Iconic Interlagos blue lake just outside Descida do Lago / Arquibancada Porto!
        if (biome == TrackBiome.INTERLAGOS_SP && samples.isNotEmpty()) {
            var minX = Float.MAX_VALUE
            var lakeZ = cz
            for (s in samples) {
                if (s.position.x < minX) {
                    minX = s.position.x
                    lakeZ = s.position.z
                }
            }
            val lakeCenter = Vec3(minX - 110f, VALLEY_Y + 0.35f, lakeZ - 75f)
            val lakeRx = 72f
            val lakeRz = 115f
            val lakeRimCol = Color4.fromHex(0x2E7D32)
            val lakeWaterCol = Color4.fromHex(0x0EA5E9)
            val lakeMat = VertexMaterial(metallic = 0.22f, roughness = 0.16f, emissive = 0f, clearCoat = 0.72f)
            val lakeSegs = 20
            for (i in 0 until lakeSegs) {
                val a0 = (i.toFloat() / lakeSegs) * (PI * 2.0).toFloat()
                val a1 = ((i + 1).toFloat() / lakeSegs) * (PI * 2.0).toFloat()
                val p0 = Vec3(lakeCenter.x + cos(a0) * lakeRx, lakeCenter.y, lakeCenter.z + sin(a0) * lakeRz)
                val p1 = Vec3(lakeCenter.x + cos(a1) * lakeRx, lakeCenter.y, lakeCenter.z + sin(a1) * lakeRz)
                val o0 = Vec3(lakeCenter.x + cos(a0) * (lakeRx + 12f), lakeCenter.y - 0.10f, lakeCenter.z + sin(a0) * (lakeRz + 12f))
                val o1 = Vec3(lakeCenter.x + cos(a1) * (lakeRx + 12f), lakeCenter.y - 0.10f, lakeCenter.z + sin(a1) * (lakeRz + 12f))
                mb.addTri(lakeCenter, p1, p0, lakeWaterCol, lakeMat)
                mb.addQuad(p0, p1, o1, o0, lakeRimCol, VertexMaterial(0f, 0.94f, 0f, 0f))
            }
        }

        // Outer skyline ring: hills for natural circuits, giant silhouette towers for Silverstone Metropolis!
        val hillMat = VertexMaterial(0f, 0.89f, 0f, 0f)
        val numHills = 28
        for (i in 0 until numHills) {
            val a = (i.toFloat() / numHills) * (PI * 2.0).toFloat()
            val rad = 165f + (i % 3) * 48f
            val h = if (biome == TrackBiome.SILVERSTONE_METRO) 150f + (i % 5) * 45f else 108f + (i % 4) * 42f
            val dist = maxR + 175f + (i % 3) * 90f
            val hx = cx + cos(a) * dist
            val hz = cz + sin(a) * dist
            val hillCol = if (i % 2 == 0) Color4.fromHex(theme.grassFarHex) else Color4.fromHex(theme.cliffHex)
            if (biome == TrackBiome.SILVERSTONE_METRO) {
                mb.addChamferedPrism(
                    Vec3(hx, h * 0.5f - 2f, hz),
                    42f + (i % 3) * 14f, h * 0.5f, 42f + ((i + 1) % 3) * 14f, 2f,
                    Color4.fromHex(0x0D1528), VertexMaterial.STEEL_STRUCT, rotY = a
                )
            } else if (biome == TrackBiome.INDUSTRIAL_DOCKS) {
                // Distant industrial breakwater & port silhouettes on the southern/eastern harbor edge, leaving the northern/western Pacific horizon OPEN!
                if (sin(a) > -0.15f && i % 2 == 0) {
                    val whH = 24f + (i % 4) * 12f
                    val whCol = if (i % 4 == 0) Color4.fromHex(0x28323D) else Color4.fromHex(0x344252)
                    mb.addChamferedPrism(
                        Vec3(hx, whH * 0.5f - 2f, hz),
                        58f + (i % 3) * 18f, whH * 0.5f, 36f + ((i + 1) % 3) * 12f, 1.5f,
                        whCol, VertexMaterial.STEEL_STRUCT, rotY = a
                    )
                }
            } else {
                val baseHillCol = if (i % 2 == 0) Color4.fromHex(theme.grassFarHex) else Color4.fromHex(theme.cliffHex)
                val sunFacing = (cos(a) * theme.sunDirX + sin(a) * theme.sunDirZ)
                val hillCol = darkenOrLift(baseHillCol, if (sunFacing > 0f) 0.80f else 1.04f)
                mb.addLatheY(
                    center = Vec3(hx, VALLEY_Y - 1f, hz),
                    profileRZ = listOf(rad to 0f, rad * 0.65f to h * 0.56f, rad * 0.18f to h, 0.1f to h + 2f),
                    segments = 7, color = hillCol, material = hillMat, capTop = true
                )
            }
        }

        // Infield occluding mountains (kept safely away from loop/tracks)
        val gridCols = 9
        val spanX = (track.maxX - track.minX) * 0.90f
        val spanZ = (track.maxZ - track.minZ) * 0.90f
        var pSeed = 0
        for (gx in 0 until gridCols) {
            for (gz in 0 until gridCols) {
                pSeed++
                val px = track.centerX - spanX * 0.5f + (gx + 0.5f) * (spanX / gridCols)
                val pz = track.centerZ - spanZ * 0.5f + (gz + 0.5f) * (spanZ / gridCols)
                var minClear = Float.POSITIVE_INFINITY
                for (sIdx in samples.indices step 2) {
                    val s = samples[sIdx]
                    val dx = px - s.position.x
                    val dz = pz - s.position.z
                    val d = sqrt(dx * dx + dz * dz) - s.halfWidth
                    if (d < minClear) minClear = d
                }
                if (minClear > 98f) {
                    val rad = (minClear - 42f).coerceIn(42f, 138f)
                    val h = (44f + (pSeed % 4) * 24f + rad * 0.24f).coerceAtMost(142f)
                    if (biome == TrackBiome.SILVERSTONE_METRO) {
                        val bH = (75f + (pSeed % 5) * 32f).coerceAtMost(220f)
                        mb.addChamferedPrism(
                            Vec3(px, bH * 0.5f - 2f, pz),
                            rad * 0.24f, bH * 0.5f, rad * 0.24f, 1f,
                            Color4.fromHex(0x101A30), VertexMaterial.STEEL_STRUCT
                        )
                    } else if (biome != TrackBiome.MONACO_HARBOR && biome != TrackBiome.INDUSTRIAL_DOCKS) {
                        val col = when (pSeed % 3) {
                            0 -> Color4.fromHex(theme.grassNearHex)
                            1 -> Color4.fromHex(theme.grassFarHex)
                            else -> Color4.fromHex(theme.cliffHex)
                        }
                        mb.addLatheY(
                            center = Vec3(px, VALLEY_Y - 1f, pz),
                            profileRZ = listOf(rad to 0f, rad * 0.68f to h * 0.52f, rad * 0.24f to h * 0.92f, 0.2f to h),
                            segments = 7, color = col, material = hillMat, capTop = true
                        )
                    }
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

    /**
     * Sky Dome radius set to 920m (well inside camera far plane of 2400..5200m)
     * and rendered without depth write/test in RaceRenderer so the horizon NEVER clips to a black hole!
     */
    private fun buildSkyDome(theme: TrackEnvironmentTheme): MeshData {
        val mb = MeshBuilder()
        val radius = 920f
        val stacks = 6
        val slices = 20
        val mat = VertexMaterial(0f, 1f, emissive = 1.0f, clearCoat = 0f)

        val horizon = Color4.fromHex(theme.skyHorizonHex)
        val mid = Color4.fromHex(theme.skyMidHex)
        val zenith = Color4.fromHex(theme.skyZenithHex)
        val lowerFog = Color4.fromHex(theme.fogColorHex)

        val ringAngles = listOf(-0.42f, -0.06f, 0.08f, 0.34f, 0.72f, 1.16f, (PI * 0.5).toFloat())
        val ringColors = listOf(
            lowerFog,
            horizon,
            lerpColor(horizon, mid, 0.5f),
            mid,
            lerpColor(mid, zenith, 0.65f),
            zenith,
            zenith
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

    private fun darkenOrLift(c: Color4, factor: Float): Color4 = Color4(
        (c.r * factor).coerceIn(0f, 1f),
        (c.g * factor).coerceIn(0f, 1f),
        (c.b * factor).coerceIn(0f, 1f),
        c.a
    )

    private fun sPrevSectorDiff(samples: List<TrackSample>, i: Int, n: Int): Boolean {
        val prev = samples[(i - 1 + n) % n]
        return prev.sectorName != samples[i].sectorName
    }

    private fun lerpColor(a: Color4, b: Color4, t: Float): Color4 = Color4(
        a.r + (b.r - a.r) * t,
        a.g + (b.g - a.g) * t,
        a.b + (b.b - a.b) * t,
        1f
    )
}
