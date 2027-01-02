package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.model.TrackEnvironmentTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Sampled 3D cross-section frame along any closed circuit spline.
 * Supports arbitrary 3D orientation (elevation, banking, figure-8 bridges, and 360° vertical loops).
 */
data class TrackSample(
    val index: Int,
    val distance: Float,
    val position: Vec3,
    val forward: Vec3,
    val right: Vec3,
    val up: Vec3,
    val halfWidth: Float,
    val bankingRad: Float,
    val curvature: Float,
    val kerbLeft: Boolean,
    val kerbRight: Boolean,
    val sectorName: String,
    val isBridge: Boolean = false,
    val isTunnel: Boolean = false,
    val isLoop: Boolean = false,
    val loopAngleRad: Float = 0f,
    val isHalfBowl: Boolean = false
)

data class TrackProjection(
    val sample: TrackSample,
    val sampleIndex: Int,
    val distanceAlong: Float,
    val lateralOffset: Float,
    val groundY: Float,
    val groundPoint: Vec3,
    val progress: Float
)

/**
 * Zero-allocation reusable sample frame filled during 120Hz physics ticks.
 */
class MutableTrackSample {
    var posX = 0f; var posY = 0f; var posZ = 0f
    var fwdX = 0f; var fwdY = 0f; var fwdZ = 1f
    var rightX = 1f; var rightY = 0f; var rightZ = 0f
    var upX = 0f; var upY = 1f; var upZ = 0f
    var halfWidth = 11f
    var bankingRad = 0f
    var curvature = 0f
    var sectorName = "LARGADA / CHEGADA"
    var isBridge = false
    var isTunnel = false
    var isLoop = false
    var loopAngleRad = 0f
    var isHalfBowl = false
}

class MutableTrackProjection {
    val sample = MutableTrackSample()
    var sampleIndex = 0
    var lateralOffset = 0f
    var groundY = 0f
    var progress = 0f
}

/**
 * Multi-circuit closed-loop spline engine supporting all 8 circuits:
 * Austin, Catalunya, Sepang, Shanghai, Monte Carlo (tunnel), Monza, Suzuka (figure-8 bridge),
 * and Silverstone Metro 360° (analytical vertical loop with parallel transport + nitro strips).
 *
 * Class name `InterlagosTrack` preserved for backward compatibility with CombatEngine & Desktop module.
 */
class InterlagosTrack(val trackId: String = "austin") {

    val definition: TrackDefinition = TrackCatalog.getDefinition(trackId)
    val theme: TrackEnvironmentTheme = definition.theme
    val hasLoop360: Boolean = definition.hasLoop360
    val hasBridgeOverpass: Boolean = definition.hasBridgeOverpass
    val hasTunnel: Boolean = definition.hasTunnel

    val samples: List<TrackSample>
    val boostPads: List<TrackBoostPad>
    val totalLength: Float
    val minX: Float
    val maxX: Float
    val minZ: Float
    val maxZ: Float
    val centerX: Float
    val centerZ: Float
    val maxRadius: Float
    val normalizedMinimapPoints: List<Pair<Float, Float>>
    val loopCenter: Vec3?
    val loopRadius: Float
    val startFinishIdx: Int
    val startLineProgress: Float

    private class RawNode(
        val pos: Vec3,
        val halfWidth: Float,
        val sector: String,
        val isBridge: Boolean,
        val isTunnel: Boolean,
        val isLoop: Boolean,
        val loopAngleRad: Float,
        val overrideFwd: Vec3? = null,
        val overrideUp: Vec3? = null,
        val overrideBankRad: Float? = null
    )

    init {
        val hScale = definition.horizontalScale
        val eScale = definition.elevationScale
        val wScale = definition.widthScale
        val sub = definition.subdivisionsPerSpan
        val cps = definition.controlPoints
        val n = cps.size
        val loopSpec = definition.loopSpec

        val scaled = cps.map { cp ->
            cp.copy(
                pos = Vec3(cp.pos.x * hScale, cp.pos.y * eScale, cp.pos.z * hScale),
                halfWidth = cp.halfWidth * wScale
            )
        }

        val rawNodes = ArrayList<RawNode>(n * sub + (loopSpec?.segments ?: 0))
        var computedLoopCenter: Vec3? = null
        var computedLoopRadius = 0f

        for (i in 0 until n) {
            val cPrev = scaled[(i - 1 + n) % n]
            val c0 = scaled[i]
            val c1 = scaled[(i + 1) % n]
            val cNext = scaled[(i + 2) % n]

            if (loopSpec != null && i == loopSpec.afterControlIndex) {
                // Smooth straight entry -> analytical 360° vertical corkscrew loop -> straight exit!
                val entry = c0.pos
                val exit = c1.pos
                val midZ = (entry.z + exit.z) * 0.5f
                val baseY = entry.y
                val r = loopSpec.radius
                val latShift = exit.x - entry.x
                computedLoopCenter = Vec3((entry.x + exit.x) * 0.5f, baseY + r, midZ)
                computedLoopRadius = r

                // Lead-in straight run
                val leadSteps = 14
                for (k in 0 until leadSteps) {
                    val t = k.toFloat() / leadSteps
                    val z = entry.z + (midZ - entry.z) * t
                    val hw = c0.halfWidth + (loopSpec.halfWidth - c0.halfWidth) * t
                    rawNodes.add(
                        RawNode(
                            pos = Vec3(entry.x, baseY, z),
                            halfWidth = hw,
                            sector = c0.sector,
                            isBridge = true,
                            isTunnel = false,
                            isLoop = false,
                            loopAngleRad = 0f,
                            overrideFwd = Vec3(0f, 0f, 1f),
                            overrideUp = Vec3(0f, 1f, 0f)
                        )
                    )
                }

                // Exact 360° vertical circle with gentle smoothstep lateral shift so entry & exit clear cleanly
                val segs = loopSpec.segments
                for (k in 0..segs) {
                    val u = k.toFloat() / segs
                    val theta = u * (2f * PI.toFloat())
                    val smooth = u * u * (3f - 2f * u)
                    val dSmoothDu = 6f * u * (1f - u)
                    val x = entry.x + latShift * smooth
                    val y = baseY + r * (1f - cos(theta))
                    val z = midZ + r * sin(theta)

                    // Exact analytical derivative tangent -> zero kink, perfect 360° framing!
                    val dx = (latShift * dSmoothDu) / (2f * PI.toFloat())
                    val dy = r * sin(theta)
                    val dz = r * cos(theta)
                    val fwd = Vec3(dx, dy, dz).normalized()
                    // Radial inward vector pointing straight at loop center!
                    val radialUp = Vec3(0f, cos(theta), -sin(theta)).normalized()
                    // Orthogonalize up against slight lateral tilt
                    val right = fwd.cross(radialUp).normalized()
                    val orthoUp = right.cross(fwd).normalized()

                    rawNodes.add(
                        RawNode(
                            pos = Vec3(x, y, z),
                            halfWidth = loopSpec.halfWidth,
                            sector = loopSpec.sectorName,
                            isBridge = true,
                            isTunnel = false,
                            isLoop = true,
                            loopAngleRad = theta,
                            overrideFwd = fwd,
                            overrideUp = orthoUp
                        )
                    )
                }

                // Lead-out straight run
                val exitSteps = 14
                for (k in 1 until exitSteps) {
                    val t = k.toFloat() / exitSteps
                    val z = midZ + (exit.z - midZ) * t
                    val hw = loopSpec.halfWidth + (c1.halfWidth - loopSpec.halfWidth) * t
                    rawNodes.add(
                        RawNode(
                            pos = Vec3(exit.x, exit.y, z),
                            halfWidth = hw,
                            sector = c1.sector,
                            isBridge = true,
                            isTunnel = false,
                            isLoop = false,
                            loopAngleRad = 0f,
                            overrideFwd = Vec3(0f, 0f, 1f),
                            overrideUp = Vec3(0f, 1f, 0f)
                        )
                    )
                }
                continue
            }

            // Use clamped straight tangents around the loop lead-in / lead-out so Catmull-Rom never kinks
            val p0 = if (loopSpec != null && i == loopSpec.afterControlIndex + 1) {
                Vec3(c0.pos.x, c0.pos.y, c0.pos.z - 60f)
            } else cPrev.pos
            val p3 = if (loopSpec != null && i == (loopSpec.afterControlIndex - 1 + n) % n) {
                Vec3(c1.pos.x, c1.pos.y, c1.pos.z + 60f)
            } else cNext.pos

            for (s in 0 until sub) {
                val t = s.toFloat() / sub
                val pos = catmullRom(p0, c0.pos, c1.pos, p3, t)
                val hw = c0.halfWidth + (c1.halfWidth - c0.halfWidth) * t
                val bridge = if (t < 0.5f) c0.isBridge else c1.isBridge
                val tunnel = if (t < 0.5f) c0.isTunnel else c1.isTunnel
                val sector = c0.sector
                val bank0 = c0.bankingOverride
                val bank1 = c1.bankingOverride
                val overrideBank = if (bank0 != null || bank1 != null) {
                    val b0 = bank0 ?: 0f
                    val b1 = bank1 ?: 0f
                    val ease = t * t * (3f - 2f * t)
                    b0 + (b1 - b0) * ease
                } else {
                    null
                }
                rawNodes.add(RawNode(pos, hw, sector, bridge, tunnel, false, 0f, overrideBankRad = overrideBank))
            }
        }

        loopCenter = computedLoopCenter
        loopRadius = computedLoopRadius

        val count = rawNodes.size
        val builtSamples = ArrayList<TrackSample>(count)
        var accumDist = 0f

        var loX = Float.POSITIVE_INFINITY
        var hiX = Float.NEGATIVE_INFINITY
        var loZ = Float.POSITIVE_INFINITY
        var hiZ = Float.NEGATIVE_INFINITY

        var prevUp = Vec3.UP

        for (i in 0 until count) {
            val prev = rawNodes[(i - 1 + count) % count]
            val curr = rawNodes[i]
            val next = rawNodes[(i + 1) % count]

            if (i > 0) {
                accumDist += (curr.pos - prev.pos).length()
            }

            val fwd = curr.overrideFwd ?: (next.pos - prev.pos).normalized()

            // Horizontal curvature for realistic banking & kerbs
            val vIn = curr.pos - prev.pos
            val vOut = next.pos - curr.pos
            val crossY = vIn.z * vOut.x - vIn.x * vOut.z
            val segLen = (vIn.length() * vOut.length()).coerceAtLeast(1e-3f)
            val curvature = if (curr.isLoop) 0f else (crossY / segLen).coerceIn(-0.45f, 0.45f)

            val right: Vec3
            val up: Vec3
            val bankingRad: Float

            if (curr.overrideUp != null) {
                // Analytical loop / transition frame — ZERO gimbal lock even at 90° and 180° inverted!
                up = curr.overrideUp
                right = fwd.cross(up).normalized()
                bankingRad = 0f
                prevUp = up
            } else {
                // Parallel-transport smooth up fallback blended softly toward world UP outside loops
                val flatRight = fwd.cross(Vec3.UP).normalized()
                val overrideB = curr.overrideBankRad
                val rawBank = if (overrideB != null) {
                    overrideB.coerceIn(-0.56f, 0.56f)
                } else if (curr.isTunnel || curr.isBridge) {
                    (curvature * 0.08f).coerceIn(-0.04f, 0.04f)
                } else {
                    (curvature * 0.16f).coerceIn(-0.075f, 0.075f)
                }
                bankingRad = rawBank
                if (isHalfBankedBowl(bankingRad, curr.isLoop)) {
                    // Asymmetric half-banked bowl: keep centerline frame flat/horizontal so the right lane stays level
                    // while the left half curves smoothly upward via halfBowlRise()!
                    right = flatRight
                    up = Vec3.UP
                    prevUp = Vec3.UP
                } else {
                    val maxRightY = if (overrideB != null) 0.58f else 0.14f
                    val bankedRight = Vec3(
                        flatRight.x,
                        (flatRight.y + sin(bankingRad)).coerceIn(-maxRightY, maxRightY),
                        flatRight.z
                    ).normalized()
                    val bankedUp = bankedRight.cross(fwd).normalized()
                    right = bankedRight
                    up = bankedUp
                    prevUp = bankedUp
                }
            }

            val absCurv = abs(curvature)
            val kerbLeft = !curr.isLoop && (curvature > 0.011f || absCurv > 0.036f)
            val kerbRight = !curr.isLoop && (curvature < -0.011f || absCurv > 0.036f)

            if (curr.pos.x < loX) loX = curr.pos.x
            if (curr.pos.x > hiX) hiX = curr.pos.x
            if (curr.pos.z < loZ) loZ = curr.pos.z
            if (curr.pos.z > hiZ) hiZ = curr.pos.z

            builtSamples.add(
                TrackSample(
                    index = i,
                    distance = accumDist,
                    position = curr.pos,
                    forward = fwd,
                    right = right,
                    up = up,
                    halfWidth = curr.halfWidth,
                    bankingRad = bankingRad,
                    curvature = curvature,
                    kerbLeft = kerbLeft,
                    kerbRight = kerbRight,
                    sectorName = curr.sector,
                    isBridge = curr.isBridge,
                    isTunnel = curr.isTunnel,
                    isLoop = curr.isLoop,
                    loopAngleRad = curr.loopAngleRad,
                    isHalfBowl = false
                )
            )
        }

        // Propagate isHalfBowl smoothly across every contiguous negative-bank ramp reaching <= -0.16f
        // so entry and exit transition seamlessly from 0.00m rise (flat!) with ZERO cliff/hill step!
        val nBuilt = builtSamples.size
        val halfBowlMask = BooleanArray(nBuilt)
        for (i in 0 until nBuilt) {
            val s = builtSamples[i]
            if (!s.isLoop && s.bankingRad <= -0.16f) {
                halfBowlMask[i] = true
                var b = (i - 1 + nBuilt) % nBuilt
                var steps = 0
                while (steps < 80 && !builtSamples[b].isLoop && builtSamples[b].bankingRad < -0.001f) {
                    halfBowlMask[b] = true
                    b = (b - 1 + nBuilt) % nBuilt
                    steps++
                }
                var f = (i + 1) % nBuilt
                steps = 0
                while (steps < 80 && !builtSamples[f].isLoop && builtSamples[f].bankingRad < -0.001f) {
                    halfBowlMask[f] = true
                    f = (f + 1) % nBuilt
                    steps++
                }
            }
        }
        for (i in 0 until nBuilt) {
            if (halfBowlMask[i]) {
                val s = builtSamples[i]
                val fLen = sqrt(s.forward.x * s.forward.x + s.forward.z * s.forward.z).coerceAtLeast(1e-4f)
                val flatRight = Vec3(-s.forward.z / fLen, 0f, s.forward.x / fLen)
                builtSamples[i] = s.copy(right = flatRight, up = Vec3.UP, isHalfBowl = true)
            }
        }

        val closingDist = (rawNodes.first().pos - rawNodes.last().pos).length()
        totalLength = accumDist + closingDist
        samples = builtSamples
        minX = loX
        maxX = hiX
        minZ = loZ
        maxZ = hiZ
        centerX = (loX + hiX) * 0.5f
        centerZ = (loZ + hiZ) * 0.5f

        var maxR = 0f
        for (s in builtSamples) {
            val dx = s.position.x - centerX
            val dz = s.position.z - centerZ
            val r = sqrt(dx * dx + dz * dz) + s.halfWidth + 28f
            if (r > maxR) maxR = r
        }
        maxRadius = maxR
        startFinishIdx = builtSamples.indexOfFirst { it.sectorName == definition.defaultGridSector }.coerceAtLeast(15)
        startLineProgress = (builtSamples[startFinishIdx].distance / totalLength).coerceIn(0f, 0.999f)

        // Generate nitro boost pads (Silverstone Metro 360° has nitro EVERYWHERE, especially into & inside the loop!)
        val pads = ArrayList<TrackBoostPad>()
        if (definition.boostPadSpacingMeters > 0f) {
            val step = definition.boostPadSpacingMeters
            var d = 95f
            var idx = 0
            while (d < totalLength - 60f) {
                val prog = (d / totalLength).coerceIn(0f, 0.999f)
                val sIdx = sampleIndexForDistance(d)
                val s = builtSamples[sIdx]
                if (s.isLoop) {
                    // Giant center boost strips throughout the 360° loop so players fly upside-down!
                    pads.add(TrackBoostPad(prog, 0f, halfWidth = 4.5f, halfLength = 12f))
                } else {
                    val lat = when (idx % 3) {
                        0 -> 0f
                        1 -> -s.halfWidth * 0.36f
                        else -> s.halfWidth * 0.36f
                    }
                    pads.add(TrackBoostPad(prog, lat, halfWidth = 3.2f, halfLength = 10.5f))
                }
                d += step
                idx++
            }
            // Extra guaranteed boost pad right before loop entry so players always hit 360° at hyper-speed!
            val loopStartIdx = builtSamples.indexOfFirst { it.isLoop }
            if (loopStartIdx > 10) {
                val entryProg = (builtSamples[(loopStartIdx - 8).coerceAtLeast(0)].distance / totalLength).coerceIn(0f, 0.999f)
                pads.add(TrackBoostPad(entryProg, 0f, halfWidth = 6.0f, halfLength = 16.0f))
                val midLoopIdx = builtSamples.indexOfFirst { it.isLoop && it.loopAngleRad > 2.4f }
                if (midLoopIdx > 0) {
                    val apexProg = (builtSamples[midLoopIdx].distance / totalLength).coerceIn(0f, 0.999f)
                    pads.add(TrackBoostPad(apexProg, 0f, halfWidth = 6.0f, halfLength = 14.0f))
                }
            }
        }
        boostPads = pads

        // Minimap projection
        val spanX = (maxX - minX).coerceAtLeast(1f)
        val spanZ = (maxZ - minZ).coerceAtLeast(1f)
        val maxSpan = maxOf(spanX, spanZ)
        val padX = (maxSpan - spanX) * 0.5f
        val padZ = (maxSpan - spanZ) * 0.5f
        val mapStep = (count / 128).coerceAtLeast(1)
        val mapPts = ArrayList<Pair<Float, Float>>()
        for (i in 0 until count step mapStep) {
            val p = samples[i].position
            mapPts.add(
                ((p.x - minX + padX) / maxSpan) to
                    (1f - ((p.z - minZ + padZ) / maxSpan))
            )
        }
        normalizedMinimapPoints = mapPts
    }

    fun getMinimapCoord(pos: Vec3): Pair<Float, Float> {
        val spanX = (maxX - minX).coerceAtLeast(1f)
        val spanZ = (maxZ - minZ).coerceAtLeast(1f)
        val maxSpan = maxOf(spanX, spanZ)
        val padX = (maxSpan - spanX) * 0.5f
        val padZ = (maxSpan - spanZ) * 0.5f
        return ((pos.x - minX + padX) / maxSpan) to
            (1f - ((pos.z - minZ + padZ) / maxSpan))
    }

    private fun sampleIndexForDistance(dist: Float): Int {
        val count = samples.size
        var lo = 0
        var hi = count - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (samples[mid].distance <= dist) lo = mid else hi = mid - 1
        }
        return lo
    }

    fun sampleIndexForProgress(progress: Float): Int {
        val wrapped = ((progress % 1f) + 1f) % 1f
        return sampleIndexForDistance(wrapped * totalLength)
    }

    private fun interpolateProgressBracket(progress: Float, outIdxAndT: FloatArray): Int {
        val count = samples.size
        val wrapped = ((progress % 1f) + 1f) % 1f
        val targetDist = wrapped * totalLength
        val i0 = sampleIndexForDistance(targetDist)
        val i1 = (i0 + 1) % count
        val d0 = samples[i0].distance
        val d1 = if (i0 < count - 1) samples[i1].distance else totalLength
        val span = (d1 - d0).coerceAtLeast(1e-4f)
        outIdxAndT[0] = ((targetDist - d0) / span).coerceIn(0f, 1f)
        return i0
    }

    /**
     * Progress normalized relative to the real checkered start/finish gantry (0.0f = crossing line).
     */
    fun relativeProgress(rawProgress: Float): Float {
        return (((rawProgress - startLineProgress) % 1f) + 1f) % 1f
    }

    fun sampleAtProgress(progress: Float): TrackSample {
        val count = samples.size
        val wrapped = ((progress % 1f) + 1f) % 1f
        val targetDist = wrapped * totalLength
        val i0 = sampleIndexForDistance(targetDist)
        val i1 = (i0 + 1) % count
        val d0 = samples[i0].distance
        val d1 = if (i0 < count - 1) samples[i1].distance else totalLength
        val t = ((targetDist - d0) / (d1 - d0).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
        return interpolateSamples(samples[i0], samples[i1], t)
    }

    fun project(pos: Vec3, hintIndex: Int = -1): TrackProjection {
        val count = samples.size
        var bestIdx = 0
        var bestT = 0f
        var bestDistSq = Float.POSITIVE_INFINITY
        val use3D = hasLoop360 || hasBridgeOverpass

        fun evalSegment(i: Int) {
            val a = samples[i].position
            val b = samples[(i + 1) % count].position
            if (use3D) {
                val abx = b.x - a.x; val aby = b.y - a.y; val abz = b.z - a.z
                val abLenSq = (abx * abx + aby * aby + abz * abz).coerceAtLeast(1e-5f)
                val t = (((pos.x - a.x) * abx + (pos.y - a.y) * aby + (pos.z - a.z) * abz) / abLenSq).coerceIn(0f, 1f)
                val dx = pos.x - (a.x + abx * t)
                val dy = pos.y - (a.y + aby * t)
                val dz = pos.z - (a.z + abz * t)
                val d2 = dx * dx + dy * dy + dz * dz
                if (d2 < bestDistSq) {
                    bestDistSq = d2; bestIdx = i; bestT = t
                }
            } else {
                val abx = b.x - a.x; val abz = b.z - a.z
                val abLenSq = (abx * abx + abz * abz).coerceAtLeast(1e-5f)
                val t = (((pos.x - a.x) * abx + (pos.z - a.z) * abz) / abLenSq).coerceIn(0f, 1f)
                val dx = pos.x - (a.x + abx * t)
                val dz = pos.z - (a.z + abz * t)
                val d2 = dx * dx + dz * dz
                if (d2 < bestDistSq) {
                    bestDistSq = d2; bestIdx = i; bestT = t
                }
            }
        }

        if (hintIndex in 0 until count) {
            for (offset in -26..26) {
                evalSegment((hintIndex + offset + count) % count)
            }
        } else {
            for (i in 0 until count) evalSegment(i)
        }

        if (bestDistSq > 3600f && !use3D) {
            for (i in 0 until count) evalSegment(i)
        } else if (bestDistSq > 8500f) {
            for (i in 0 until count) evalSegment(i)
        }

        val s0 = samples[bestIdx]
        val s1 = samples[(bestIdx + 1) % count]
        val interp = interpolateSamples(s0, s1, bestT)

        val delta = pos - interp.position
        val lateral: Float
        val groundY: Float
        val groundPoint: Vec3
        if (interp.isLoop) {
            lateral = delta.x * interp.right.x + delta.y * interp.right.y + delta.z * interp.right.z
            groundPoint = interp.position + interp.right * lateral
            groundY = groundPoint.y
        } else {
            val fLen = sqrt(interp.forward.x * interp.forward.x + interp.forward.z * interp.forward.z).coerceAtLeast(1e-4f)
            val flatRightX = -interp.forward.z / fLen
            val flatRightZ = interp.forward.x / fLen
            val horizLat = delta.x * flatRightX + delta.z * flatRightZ
            if (interp.isHalfBowl) {
                lateral = horizLat
                groundY = interp.position.y + halfBowlRise(horizLat, interp.halfWidth, interp.bankingRad)
                groundPoint = Vec3(interp.position.x + flatRightX * horizLat, groundY, interp.position.z + flatRightZ * horizLat)
            } else {
                val cosB = cos(interp.bankingRad).coerceAtLeast(0.75f)
                lateral = horizLat / cosB
                groundY = interp.position.y + horizLat * tan(interp.bankingRad)
                groundPoint = interp.position + interp.right * lateral
            }
        }

        val segDist = if (bestIdx < count - 1) {
            s0.distance + (s1.distance - s0.distance) * bestT
        } else {
            s0.distance + (totalLength - s0.distance).coerceAtLeast(0f) * bestT
        }

        return TrackProjection(
            sample = interp,
            sampleIndex = bestIdx,
            distanceAlong = segDist,
            lateralOffset = lateral,
            groundY = groundY,
            groundPoint = groundPoint,
            progress = (segDist / totalLength).coerceIn(0f, 0.9999f)
        )
    }

    fun sampleInto(progress: Float, out: MutableTrackSample) {
        val count = samples.size
        val wrapped = ((progress % 1f) + 1f) % 1f
        val targetDist = wrapped * totalLength
        val i0 = sampleIndexForDistance(targetDist)
        val i1 = (i0 + 1) % count
        val d0 = samples[i0].distance
        val d1 = if (i0 < count - 1) samples[i1].distance else totalLength
        val t = ((targetDist - d0) / (d1 - d0).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
        interpolateInto(samples[i0], samples[i1], t, out)
    }

    /**
     * Backward-compatible 2D XZ projection overload (used by CombatEngine).
     */
    fun projectInto(posX: Float, posZ: Float, hintIndex: Int, out: MutableTrackProjection) {
        val hintY = if (hintIndex in samples.indices) samples[hintIndex].position.y else 0f
        projectInto(posX, hintY, posZ, hintIndex, out)
    }

    /**
     * Zero-allocation 3D local spline projection so stacked bridges (Suzuka) and 360° loops
     * (Silverstone Metro) never steal focus from each other during 120Hz physics.
     */
    fun projectInto(posX: Float, posY: Float, posZ: Float, hintIndex: Int, out: MutableTrackProjection) {
        val count = samples.size
        var bestIdx = 0
        var bestT = 0f
        var bestDistSq = Float.POSITIVE_INFINITY
        val use3D = hasLoop360 || hasBridgeOverpass

        if (hintIndex in 0 until count) {
            val window = if (use3D) 22 else 26
            for (offset in -window..window) {
                val i = (hintIndex + offset + count) % count
                val a = samples[i].position
                val b = samples[(i + 1) % count].position
                val abx = b.x - a.x
                val abz = b.z - a.z
                if (use3D) {
                    val aby = b.y - a.y
                    val abLenSq = (abx * abx + aby * aby + abz * abz).coerceAtLeast(1e-5f)
                    val t = (((posX - a.x) * abx + (posY - a.y) * aby + (posZ - a.z) * abz) / abLenSq).coerceIn(0f, 1f)
                    val dx = posX - (a.x + abx * t)
                    val dy = posY - (a.y + aby * t)
                    val dz = posZ - (a.z + abz * t)
                    val d2 = dx * dx + dy * dy + dz * dz
                    if (d2 < bestDistSq) { bestDistSq = d2; bestIdx = i; bestT = t }
                } else {
                    val abLenSq = (abx * abx + abz * abz).coerceAtLeast(1e-5f)
                    val t = (((posX - a.x) * abx + (posZ - a.z) * abz) / abLenSq).coerceIn(0f, 1f)
                    val dx = posX - (a.x + abx * t)
                    val dz = posZ - (a.z + abz * t)
                    val d2 = dx * dx + dz * dz
                    if (d2 < bestDistSq) { bestDistSq = d2; bestIdx = i; bestT = t }
                }
            }
        }

        val fallbackThreshold = if (use3D) 14000f else 3600f
        if (bestDistSq > fallbackThreshold || hintIndex !in 0 until count) {
            for (i in 0 until count) {
                val a = samples[i].position
                val b = samples[(i + 1) % count].position
                val abx = b.x - a.x
                val abz = b.z - a.z
                if (use3D) {
                    val aby = b.y - a.y
                    val abLenSq = (abx * abx + aby * aby + abz * abz).coerceAtLeast(1e-5f)
                    val t = (((posX - a.x) * abx + (posY - a.y) * aby + (posZ - a.z) * abz) / abLenSq).coerceIn(0f, 1f)
                    val dx = posX - (a.x + abx * t)
                    val dy = posY - (a.y + aby * t)
                    val dz = posZ - (a.z + abz * t)
                    val d2 = dx * dx + dy * dy + dz * dz
                    if (d2 < bestDistSq) { bestDistSq = d2; bestIdx = i; bestT = t }
                } else {
                    val abLenSq = (abx * abx + abz * abz).coerceAtLeast(1e-5f)
                    val t = (((posX - a.x) * abx + (posZ - a.z) * abz) / abLenSq).coerceIn(0f, 1f)
                    val dx = posX - (a.x + abx * t)
                    val dz = posZ - (a.z + abz * t)
                    val d2 = dx * dx + dz * dz
                    if (d2 < bestDistSq) { bestDistSq = d2; bestIdx = i; bestT = t }
                }
            }
        }

        val s0 = samples[bestIdx]
        val s1 = samples[(bestIdx + 1) % count]
        val ms = out.sample
        interpolateInto(s0, s1, bestT, ms)

        val lateral: Float
        val groundY: Float
        if (ms.isLoop) {
            lateral = (posX - ms.posX) * ms.rightX + (posY - ms.posY) * ms.rightY + (posZ - ms.posZ) * ms.rightZ
            groundY = ms.posY + lateral * ms.rightY
        } else {
            val fLen = sqrt(ms.fwdX * ms.fwdX + ms.fwdZ * ms.fwdZ).coerceAtLeast(1e-4f)
            val flatRightX = -ms.fwdZ / fLen
            val flatRightZ = ms.fwdX / fLen
            val horizLat = (posX - ms.posX) * flatRightX + (posZ - ms.posZ) * flatRightZ
            if (ms.isHalfBowl) {
                lateral = horizLat
                groundY = ms.posY + halfBowlRise(horizLat, ms.halfWidth, ms.bankingRad)
            } else {
                val cosB = cos(ms.bankingRad).coerceAtLeast(0.75f)
                lateral = horizLat / cosB
                groundY = ms.posY + horizLat * tan(ms.bankingRad)
            }
        }
        val segDist = if (bestIdx < count - 1) {
            s0.distance + (s1.distance - s0.distance) * bestT
        } else {
            s0.distance + (totalLength - s0.distance).coerceAtLeast(0f) * bestT
        }

        out.sampleIndex = bestIdx
        out.lateralOffset = lateral
        out.groundY = groundY
        out.progress = (segDist / totalLength).coerceIn(0f, 0.9999f)
    }

    private fun interpolateInto(a: TrackSample, b: TrackSample, t: Float, out: MutableTrackSample) {
        val ap = a.position; val bp = b.position
        out.posX = ap.x + (bp.x - ap.x) * t
        out.posY = ap.y + (bp.y - ap.y) * t
        out.posZ = ap.z + (bp.z - ap.z) * t

        val af = a.forward; val bf = b.forward
        val fx = af.x + (bf.x - af.x) * t
        val fy = af.y + (bf.y - af.y) * t
        val fz = af.z + (bf.z - af.z) * t
        val fl = sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(1e-6f)
        out.fwdX = fx / fl; out.fwdY = fy / fl; out.fwdZ = fz / fl

        val ar = a.right; val br = b.right
        val rx = ar.x + (br.x - ar.x) * t
        val ry = ar.y + (br.y - ar.y) * t
        val rz = ar.z + (br.z - ar.z) * t
        val rl = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-6f)
        out.rightX = rx / rl; out.rightY = ry / rl; out.rightZ = rz / rl

        val au = a.up; val bu = b.up
        val ux = au.x + (bu.x - au.x) * t
        val uy = au.y + (bu.y - au.y) * t
        val uz = au.z + (bu.z - au.z) * t
        val ul = sqrt(ux * ux + uy * uy + uz * uz).coerceAtLeast(1e-6f)
        out.upX = ux / ul; out.upY = uy / ul; out.upZ = uz / ul

        out.halfWidth = a.halfWidth + (b.halfWidth - a.halfWidth) * t
        out.bankingRad = a.bankingRad + (b.bankingRad - a.bankingRad) * t
        out.curvature = a.curvature + (b.curvature - a.curvature) * t
        out.sectorName = if (t < 0.5f) a.sectorName else b.sectorName
        out.isBridge = if (t < 0.5f) a.isBridge else b.isBridge
        out.isTunnel = if (t < 0.5f) a.isTunnel else b.isTunnel
        val exitingLoop = a.isLoop && !b.isLoop
        out.isLoop = if (exitingLoop) (t < 0.995f) else if (t < 0.5f) a.isLoop else b.isLoop
        out.isHalfBowl = a.isHalfBowl || b.isHalfBowl
        out.loopAngleRad = if (exitingLoop) {
            a.loopAngleRad + ((2f * PI.toFloat()) - a.loopAngleRad) * t
        } else {
            a.loopAngleRad + (b.loopAngleRad - a.loopAngleRad) * t
        }
    }

    private fun interpolateSamples(a: TrackSample, b: TrackSample, t: Float): TrackSample {
        val pos = Vec3.lerp(a.position, b.position, t)
        val fwd = Vec3.lerp(a.forward, b.forward, t).normalized()
        val right = Vec3.lerp(a.right, b.right, t).normalized()
        val up = Vec3.lerp(a.up, b.up, t).normalized()
        val exitingLoop = a.isLoop && !b.isLoop
        val loopFlag = if (exitingLoop) (t < 0.995f) else if (t < 0.5f) a.isLoop else b.isLoop
        val loopAng = if (exitingLoop) {
            a.loopAngleRad + ((2f * PI.toFloat()) - a.loopAngleRad) * t
        } else {
            a.loopAngleRad + (b.loopAngleRad - a.loopAngleRad) * t
        }
        return TrackSample(
            index = a.index,
            distance = a.distance,
            position = pos,
            forward = fwd,
            right = right,
            up = up,
            halfWidth = a.halfWidth + (b.halfWidth - a.halfWidth) * t,
            bankingRad = a.bankingRad + (b.bankingRad - a.bankingRad) * t,
            curvature = a.curvature + (b.curvature - a.curvature) * t,
            kerbLeft = a.kerbLeft,
            kerbRight = a.kerbRight,
            sectorName = if (t < 0.5f) a.sectorName else b.sectorName,
            isBridge = if (t < 0.5f) a.isBridge else b.isBridge,
            isTunnel = if (t < 0.5f) a.isTunnel else b.isTunnel,
            isLoop = loopFlag,
            loopAngleRad = loopAng,
            isHalfBowl = a.isHalfBowl || b.isHalfBowl
        )
    }

    fun getStartGridTransform(slotIndex: Int): Pair<Vec3, Float> {
        val startDist = samples[startFinishIdx].distance
        val backMeters = (slotIndex / 2) * 9.8f + if (slotIndex == 0) 0f else 6.8f
        val targetDist = ((startDist - backMeters) % totalLength + totalLength) % totalLength
        val sample = sampleAtProgress((targetDist / totalLength).coerceIn(0f, 0.9999f))
        val safeSide = (sample.halfWidth * 0.42f).coerceIn(2.8f, 4.1f)
        val sideOffset = if (slotIndex % 2 == 0) -safeSide else safeSide
        val pos = sample.position + sample.right * sideOffset + Vec3(0f, 0.04f, 0f)
        val yawRad = atan2(sample.forward.x, sample.forward.z)
        return pos to (yawRad * 180f / PI.toFloat())
    }

    private fun catmullRom(p0: Vec3, p1: Vec3, p2: Vec3, p3: Vec3, t: Float): Vec3 {
        val t2 = t * t
        val t3 = t2 * t
        val x = 0.5f * ((2f * p1.x) +
            (-p0.x + p2.x) * t +
            (2f * p0.x - 5f * p1.x + 4f * p2.x - p3.x) * t2 +
            (-p0.x + 3f * p1.x - 3f * p2.x + p3.x) * t3)
        val y = 0.5f * ((2f * p1.y) +
            (-p0.y + p2.y) * t +
            (2f * p0.y - 5f * p1.y + 4f * p2.y - p3.y) * t2 +
            (-p0.y + 3f * p1.y - 3f * p2.y + p3.y) * t3)
        val z = 0.5f * ((2f * p1.z) +
            (-p0.z + p2.z) * t +
            (2f * p0.z - 5f * p1.z + 4f * p2.z - p3.z) * t2 +
            (-p0.z + 3f * p1.z - 3f * p2.z + p3.z) * t3)
        return Vec3(x, y, z)
    }

    companion object {
        /** True when a track section uses the asymmetric half-banked bowl (flat right lane + curved left wall). */
        fun isHalfBankedBowl(bankingRad: Float, isLoop: Boolean): Boolean =
            !isLoop && bankingRad <= -0.16f

        private fun halfBowlMaxRise(halfWidth: Float, bankingRad: Float): Float {
            val mag = abs(bankingRad)
            if (mag <= 0.001f || halfWidth <= 0.1f) return 0f
            // Smooth C1 ramp from 0.00m at bankingRad = 0 up to full ~37 deg bowl wall at bankingRad = -0.48f!
            val t = (mag / 0.48f).coerceIn(0f, 1f)
            val smooth = t * t * (3f - 2f * t)
            val peakRise = (halfWidth * tan(0.48f) * 0.72f).coerceIn(2.0f, 8.8f)
            return peakRise * smooth
        }

        /** Exact vertical rise above centerline Y for the asymmetric half-banked bowl. Right half stays flat at 0m! */
        fun halfBowlRise(horizLat: Float, halfWidth: Float, bankingRad: Float): Float {
            if (horizLat >= 0f || halfWidth <= 0.1f) return 0f
            val u = (-horizLat / halfWidth).coerceIn(0f, 1.15f)
            return halfBowlMaxRise(halfWidth, bankingRad) * u * u
        }

        /** Exact local roll angle in radians (negative = tilts LEFT UP) matching halfBowlRise() tangent. */
        fun halfBowlSlopeRad(horizLat: Float, halfWidth: Float, bankingRad: Float): Float {
            if (horizLat >= 0f || halfWidth <= 0.1f) return 0f
            val u = (-horizLat / halfWidth).coerceIn(0f, 1.15f)
            val maxRise = halfBowlMaxRise(halfWidth, bankingRad)
            val slope = (2f * maxRise * u) / halfWidth
            return -atan2(slope, 1f)
        }
    }
}
