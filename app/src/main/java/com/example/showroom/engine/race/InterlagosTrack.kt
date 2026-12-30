package com.example.showroom.engine.race

import com.example.showroom.engine.math.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Sampled cross-section frame along the closed Interlagos-inspired racing spline.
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
    val sectorName: String
)

/**
 * Continuously interpolated projection of a 3D world point onto the circuit spline.
 * Eliminates all stair-stepping on climbs, descents, and banked curves.
 */
data class TrackProjection(
    val sample: TrackSample,
    val sampleIndex: Int,
    val distanceAlong: Float,
    val lateralOffset: Float, // positive = right of centerline (along sample.right), negative = left
    val groundY: Float,
    val groundPoint: Vec3,
    val progress: Float // 0..1 around the closed loop
)

/**
 * Reusable zero-allocation sample frame filled during 120Hz physics ticks.
 */
class MutableTrackSample {
    var posX = 0f; var posY = 0f; var posZ = 0f
    var fwdX = 0f; var fwdY = 0f; var fwdZ = 1f
    var rightX = 1f; var rightY = 0f; var rightZ = 0f
    var halfWidth = 11f
    var bankingRad = 0f
    var curvature = 0f
    var sectorName = "LARGADA / CHEGADA"
}

/**
 * Reusable zero-allocation projection result filled during 120Hz physics ticks.
 */
class MutableTrackProjection {
    val sample = MutableTrackSample()
    var sampleIndex = 0
    var lateralOffset = 0f
    var groundY = 0f
    var progress = 0f
}

/**
 * Non-overlapping, continuously interpolated closed-loop test circuit inspired by Interlagos.
 * Scaled 2.5x longer (~7.0 km) with generous high-speed sweepers and technical infield hairpins.
 * Counter-clockwise layout:
 *   Reta dos Boxes -> S do Senna -> Curva do Sol -> Reta Oposta -> Descida do Lago ->
 *   Ferradura -> Laranjinha -> Pinheirinho -> Bico de Pato -> Mergulho -> Junção -> Subida dos Boxes.
 */
class InterlagosTrack {

    val samples: List<TrackSample>
    val totalLength: Float
    val minX: Float
    val maxX: Float
    val minZ: Float
    val maxZ: Float
    val centerX: Float
    val centerZ: Float
    val maxRadius: Float
    val normalizedMinimapPoints: List<Pair<Float, Float>>

    init {
        val horizontalScale = 2.5f
        val elevationScale = 1.35f
        val widthScale = 1.15f

        val baseControlPoints = listOf(
            // Reta dos Boxes (uphill straight)
            Triple(Vec3(0f, 12.0f, -185f), 11.8f, "RETA DOS BOXES"),
            Triple(Vec3(0f, 13.8f, -60f), 11.8f, "RETA DOS BOXES"),
            Triple(Vec3(0f, 15.0f, 65f), 11.6f, "LARGADA / CHEGADA"),
            Triple(Vec3(-2f, 14.5f, 185f), 11.4f, "S DO SENNA"),
            // S do Senna (smooth sweeping downhill Left-Right)
            Triple(Vec3(-38f, 10.2f, 268f), 11.0f, "S DO SENNA"),
            Triple(Vec3(-105f, 6.2f, 275f), 10.8f, "S DO SENNA"),
            Triple(Vec3(-162f, 3.8f, 322f), 11.0f, "S DO SENNA"),
            // Curva do Sol (wide banked left)
            Triple(Vec3(-252f, 2.0f, 342f), 11.4f, "CURVA DO SOL"),
            Triple(Vec3(-345f, 1.2f, 288f), 11.4f, "CURVA DO SOL"),
            Triple(Vec3(-398f, 1.4f, 192f), 11.2f, "CURVA DO SOL"),
            // Reta Oposta (fast back straight)
            Triple(Vec3(-415f, 0.8f, 55f), 11.2f, "RETA OPOSTA"),
            Triple(Vec3(-410f, 0.0f, -95f), 11.2f, "RETA OPOSTA"),
            // Descida do Lago (double-apex sweeping left)
            Triple(Vec3(-385f, 0.6f, -228f), 11.0f, "DESCIDA DO LAGO"),
            Triple(Vec3(-328f, 1.8f, -328f), 10.8f, "DESCIDA DO LAGO"),
            Triple(Vec3(-242f, 3.0f, -352f), 10.8f, "DESCIDA DO LAGO"),
            // Ferradura (wide clean right bend into infield)
            Triple(Vec3(-218f, 4.2f, -268f), 10.5f, "FERRADURA"),
            Triple(Vec3(-268f, 5.2f, -198f), 10.5f, "FERRADURA"),
            // Laranjinha (technical sweeping right)
            Triple(Vec3(-318f, 5.8f, -125f), 10.4f, "LARANJINHA"),
            Triple(Vec3(-282f, 6.2f, -45f), 10.4f, "LARANJINHA"),
            // Pinheirinho (wide left bowl turn)
            Triple(Vec3(-188f, 6.0f, -12f), 10.5f, "PINHEIRINHO"),
            Triple(Vec3(-108f, 5.4f, -78f), 10.4f, "PINHEIRINHO"),
            // Bico de Pato (clean wide hairpin right)
            Triple(Vec3(-102f, 4.5f, -162f), 10.5f, "BICO DE PATO"),
            Triple(Vec3(-138f, 3.4f, -238f), 10.6f, "BICO DE PATO"),
            // Mergulho -> Junção (sweeping plunge & climb)
            Triple(Vec3(-92f, 1.8f, -322f), 10.8f, "MERGULHO"),
            Triple(Vec3(-12f, 1.4f, -360f), 11.0f, "JUNÇÃO"),
            Triple(Vec3(68f, 3.2f, -355f), 11.2f, "JUNÇÃO"),
            // Subida dos Boxes (fast sweeping uphill return)
            Triple(Vec3(112f, 6.0f, -295f), 11.5f, "SUBIDA DOS BOXES"),
            Triple(Vec3(82f, 8.8f, -232f), 11.8f, "SUBIDA DOS BOXES"),
            Triple(Vec3(28f, 10.6f, -205f), 11.8f, "SUBIDA DOS BOXES")
        )

        val controlPoints = baseControlPoints.map { (pos, hw, sector) ->
            Triple(
                Vec3(pos.x * horizontalScale, pos.y * elevationScale, pos.z * horizontalScale),
                hw * widthScale,
                sector
            )
        }

        // High density subdivision (1044 samples -> ~6.7m per segment!) for buttery-smooth 2.5x circuit
        val subdivisionsPerSpan = 36
        val rawPositions = ArrayList<Vec3>(controlPoints.size * subdivisionsPerSpan)
        val rawWidths = ArrayList<Float>(controlPoints.size * subdivisionsPerSpan)
        val rawSectors = ArrayList<String>(controlPoints.size * subdivisionsPerSpan)
        val n = controlPoints.size

        for (i in 0 until n) {
            val p0 = controlPoints[(i - 1 + n) % n].first
            val p1 = controlPoints[i].first
            val p2 = controlPoints[(i + 1) % n].first
            val p3 = controlPoints[(i + 2) % n].first
            val w1 = controlPoints[i].second
            val w2 = controlPoints[(i + 1) % n].second
            val sector = controlPoints[i].third

            for (s in 0 until subdivisionsPerSpan) {
                val t = s.toFloat() / subdivisionsPerSpan
                rawPositions.add(catmullRom(p0, p1, p2, p3, t))
                rawWidths.add(w1 + (w2 - w1) * t)
                rawSectors.add(sector)
            }
        }

        val count = rawPositions.size
        val builtSamples = ArrayList<TrackSample>(count)
        var accumDist = 0f

        var loX = Float.POSITIVE_INFINITY
        var hiX = Float.NEGATIVE_INFINITY
        var loZ = Float.POSITIVE_INFINITY
        var hiZ = Float.NEGATIVE_INFINITY

        for (i in 0 until count) {
            val prev = rawPositions[(i - 1 + count) % count]
            val curr = rawPositions[i]
            val next = rawPositions[(i + 1) % count]

            if (i > 0) {
                accumDist += (curr - prev).length()
            }

            val fwd = (next - prev).normalized()
            val flatRight = fwd.cross(Vec3.UP).normalized()

            // Signed horizontal curvature for banking & kerbs
            val vIn = curr - prev
            val vOut = next - curr
            val crossY = vIn.z * vOut.x - vIn.x * vOut.z
            val segLen = (vIn.length() * vOut.length()).coerceAtLeast(1e-3f)
            val curvature = (crossY / segLen).coerceIn(-0.45f, 0.45f)

            val bankingRad = (curvature * 0.16f).coerceIn(-0.075f, 0.075f)
            val bankedRight = Vec3(
                flatRight.x,
                (flatRight.y + sin(bankingRad)).coerceIn(-0.14f, 0.14f),
                flatRight.z
            ).normalized()
            val bankedUp = bankedRight.cross(fwd).normalized()

            val absCurv = abs(curvature)
            val kerbLeft = curvature > 0.011f || absCurv > 0.036f
            val kerbRight = curvature < -0.011f || absCurv > 0.036f

            if (curr.x < loX) loX = curr.x
            if (curr.x > hiX) hiX = curr.x
            if (curr.z < loZ) loZ = curr.z
            if (curr.z > hiZ) hiZ = curr.z

            builtSamples.add(
                TrackSample(
                    index = i,
                    distance = accumDist,
                    position = curr,
                    forward = fwd,
                    right = bankedRight,
                    up = bankedUp,
                    halfWidth = rawWidths[i],
                    bankingRad = bankingRad,
                    curvature = curvature,
                    kerbLeft = kerbLeft,
                    kerbRight = kerbRight,
                    sectorName = rawSectors[i]
                )
            )
        }

        val closingDist = (rawPositions.first() - rawPositions.last()).length()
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

        val spanX = (maxX - minX).coerceAtLeast(1f)
        val spanZ = (maxZ - minZ).coerceAtLeast(1f)
        val maxSpan = maxOf(spanX, spanZ)
        val padX = (maxSpan - spanX) * 0.5f
        val padZ = (maxSpan - spanZ) * 0.5f
        val mapStep = (count / 116).coerceAtLeast(1)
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

    /**
     * Smoothly linearly interpolated TrackSample at any continuous progress in [0, 1).
     * Eliminates AI car stair-stepping completely!
     */
    fun sampleAtProgress(progress: Float): TrackSample {
        val wrapped = ((progress % 1f) + 1f) % 1f
        val fIdx = wrapped * samples.size
        val i0 = fIdx.toInt() % samples.size
        val i1 = (i0 + 1) % samples.size
        val t = fIdx - fIdx.toInt()
        return interpolateSamples(samples[i0], samples[i1], t)
    }

    /**
     * Projects any world XZ coordinate onto the nearest continuous spline segment [i -> i+1].
     * Searches strictly locally when hintIndex is valid so adjacent hairpins never steal focus!
     */
    fun project(pos: Vec3, hintIndex: Int = -1): TrackProjection {
        val count = samples.size
        var bestIdx = 0
        var bestT = 0f
        var bestDistSq = Float.POSITIVE_INFINITY

        fun evalSegment(i: Int) {
            val a = samples[i].position
            val b = samples[(i + 1) % count].position
            val abx = b.x - a.x
            val abz = b.z - a.z
            val abLenSq = (abx * abx + abz * abz).coerceAtLeast(1e-5f)
            val apx = pos.x - a.x
            val apz = pos.z - a.z
            val t = ((apx * abx + apz * abz) / abLenSq).coerceIn(0f, 1f)
            val cx = a.x + abx * t
            val cz = a.z + abz * t
            val dx = pos.x - cx
            val dz = pos.z - cz
            val d2 = dx * dx + dz * dz
            if (d2 < bestDistSq) {
                bestDistSq = d2
                bestIdx = i
                bestT = t
            }
        }

        if (hintIndex in 0 until count) {
            for (offset in -24..24) {
                evalSegment((hintIndex + offset + count) % count)
            }
        } else {
            for (i in 0 until count) {
                evalSegment(i)
            }
        }

        if (bestDistSq > 3200f) {
            for (i in 0 until count) {
                evalSegment(i)
            }
        }

        val s0 = samples[bestIdx]
        val s1 = samples[(bestIdx + 1) % count]
        val interp = interpolateSamples(s0, s1, bestT)

        val delta = pos - interp.position
        val lateral = delta.x * interp.right.x + delta.z * interp.right.z
        val groundY = interp.position.y + lateral * sin(interp.bankingRad)
        val groundPoint = Vec3(pos.x, groundY, pos.z)

        val segDist = if (bestIdx < count - 1) {
            s0.distance + (s1.distance - s0.distance) * bestT
        } else {
            val tail = (totalLength - s0.distance).coerceAtLeast(0f)
            s0.distance + tail * bestT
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

    /**
     * Zero-allocation track sample interpolation into [out].
     */
    fun sampleInto(progress: Float, out: MutableTrackSample) {
        val count = samples.size
        val wrapped = ((progress % 1f) + 1f) % 1f
        val fIdx = wrapped * count
        val i0 = fIdx.toInt() % count
        val i1 = (i0 + 1) % count
        val t = fIdx - fIdx.toInt()
        interpolateInto(samples[i0], samples[i1], t, out)
    }

    /**
     * Zero-allocation local XZ spline projection into [out] for hitch-free 120Hz physics.
     */
    fun projectInto(posX: Float, posZ: Float, hintIndex: Int, out: MutableTrackProjection) {
        val count = samples.size
        var bestIdx = 0
        var bestT = 0f
        var bestDistSq = Float.POSITIVE_INFINITY

        if (hintIndex in 0 until count) {
            for (offset in -24..24) {
                val i = (hintIndex + offset + count) % count
                val a = samples[i].position
                val b = samples[(i + 1) % count].position
                val abx = b.x - a.x
                val abz = b.z - a.z
                val abLenSq = (abx * abx + abz * abz).coerceAtLeast(1e-5f)
                val t = (((posX - a.x) * abx + (posZ - a.z) * abz) / abLenSq).coerceIn(0f, 1f)
                val dx = posX - (a.x + abx * t)
                val dz = posZ - (a.z + abz * t)
                val d2 = dx * dx + dz * dz
                if (d2 < bestDistSq) {
                    bestDistSq = d2
                    bestIdx = i
                    bestT = t
                }
            }
        } else {
            bestDistSq = Float.POSITIVE_INFINITY
        }

        if (bestDistSq > 3200f) {
            for (i in 0 until count) {
                val a = samples[i].position
                val b = samples[(i + 1) % count].position
                val abx = b.x - a.x
                val abz = b.z - a.z
                val abLenSq = (abx * abx + abz * abz).coerceAtLeast(1e-5f)
                val t = (((posX - a.x) * abx + (posZ - a.z) * abz) / abLenSq).coerceIn(0f, 1f)
                val dx = posX - (a.x + abx * t)
                val dz = posZ - (a.z + abz * t)
                val d2 = dx * dx + dz * dz
                if (d2 < bestDistSq) {
                    bestDistSq = d2
                    bestIdx = i
                    bestT = t
                }
            }
        }

        val s0 = samples[bestIdx]
        val s1 = samples[(bestIdx + 1) % count]
        val ms = out.sample
        interpolateInto(s0, s1, bestT, ms)

        val lateral = (posX - ms.posX) * ms.rightX + (posZ - ms.posZ) * ms.rightZ
        val groundY = ms.posY + lateral * sin(ms.bankingRad)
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
        var fx = af.x + (bf.x - af.x) * t
        var fy = af.y + (bf.y - af.y) * t
        var fz = af.z + (bf.z - af.z) * t
        val fl = sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(1e-6f)
        out.fwdX = fx / fl; out.fwdY = fy / fl; out.fwdZ = fz / fl

        val ar = a.right; val br = b.right
        var rx = ar.x + (br.x - ar.x) * t
        var ry = ar.y + (br.y - ar.y) * t
        var rz = ar.z + (br.z - ar.z) * t
        val rl = sqrt(rx * rx + ry * ry + rz * rz).coerceAtLeast(1e-6f)
        out.rightX = rx / rl; out.rightY = ry / rl; out.rightZ = rz / rl

        out.halfWidth = a.halfWidth + (b.halfWidth - a.halfWidth) * t
        out.bankingRad = a.bankingRad + (b.bankingRad - a.bankingRad) * t
        out.curvature = a.curvature + (b.curvature - a.curvature) * t
        out.sectorName = if (t < 0.5f) a.sectorName else b.sectorName
    }

    private fun interpolateSamples(a: TrackSample, b: TrackSample, t: Float): TrackSample {
        val pos = Vec3.lerp(a.position, b.position, t)
        val fwd = Vec3.lerp(a.forward, b.forward, t).normalized()
        val right = Vec3.lerp(a.right, b.right, t).normalized()
        val up = right.cross(fwd).normalized()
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
            sectorName = if (t < 0.5f) a.sectorName else b.sectorName
        )
    }

    fun getStartGridTransform(slotIndex: Int): Pair<Vec3, Float> {
        val startIdx = samples.indexOfFirst { it.sectorName == "LARGADA / CHEGADA" }.coerceAtLeast(24)
        val startDist = samples[startIdx].distance
        val backMeters = (slotIndex / 2) * 11.5f + if (slotIndex == 0) 0f else 7.5f
        val targetDist = ((startDist - backMeters) % totalLength + totalLength) % totalLength
        val sample = sampleAtProgress((targetDist / totalLength).coerceIn(0f, 0.9999f))
        val sideOffset = if (slotIndex % 2 == 0) -3.8f else 3.8f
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
}
