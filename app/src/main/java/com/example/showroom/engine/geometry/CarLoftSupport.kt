package com.example.showroom.engine.geometry

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Shared Catmull-Rom smooth loft station & classic/modern detail helpers for bespoke car builders.
 * Eliminates boilerplate while keeping every vehicle sculpted cleanly with silky-smooth body curvature.
 */
object CarLoftSupport {

    data class BodyStation(
        val z: Float,
        val bottomY: Float,
        val hwBottom: Float,
        val sillY: Float,
        val hwSill: Float,
        val midY: Float,
        val hwMid: Float,
        val shoulderY: Float,
        val hwShoulder: Float,
        val hoodEdgeY: Float,
        val hwHood: Float,
        val centerY: Float
    )

    fun catmull(p0: Float, p1: Float, p2: Float, p3: Float, t: Float): Float {
        val t2 = t * t
        val t3 = t2 * t
        return 0.5f * ((2f * p1) + (-p0 + p2) * t + (2f * p0 - 5f * p1 + 4f * p2 - p3) * t2 + (-p0 + 3f * p1 - 3f * p2 + p3) * t3)
    }

    fun smoothStations(raw: List<BodyStation>, subDivs: Int = 4): List<BodyStation> {
        val out = ArrayList<BodyStation>((raw.size - 1) * subDivs + 1)
        for (i in 0 until raw.size - 1) {
            val s0 = raw[(i - 1).coerceAtLeast(0)]
            val s1 = raw[i]
            val s2 = raw[i + 1]
            val s3 = raw[(i + 2).coerceAtMost(raw.lastIndex)]
            for (k in 0 until subDivs) {
                val t = k.toFloat() / subDivs
                out.add(
                    BodyStation(
                        z = catmull(s0.z, s1.z, s2.z, s3.z, t),
                        bottomY = catmull(s0.bottomY, s1.bottomY, s2.bottomY, s3.bottomY, t),
                        hwBottom = catmull(s0.hwBottom, s1.hwBottom, s2.hwBottom, s3.hwBottom, t),
                        sillY = catmull(s0.sillY, s1.sillY, s2.sillY, s3.sillY, t),
                        hwSill = catmull(s0.hwSill, s1.hwSill, s2.hwSill, s3.hwSill, t),
                        midY = catmull(s0.midY, s1.midY, s2.midY, s3.midY, t),
                        hwMid = catmull(s0.hwMid, s1.hwMid, s2.hwMid, s3.hwMid, t),
                        shoulderY = catmull(s0.shoulderY, s1.shoulderY, s2.shoulderY, s3.shoulderY, t),
                        hwShoulder = catmull(s0.hwShoulder, s1.hwShoulder, s2.hwShoulder, s3.hwShoulder, t),
                        hoodEdgeY = catmull(s0.hoodEdgeY, s1.hoodEdgeY, s2.hoodEdgeY, s3.hoodEdgeY, t),
                        hwHood = catmull(s0.hwHood, s1.hwHood, s2.hwHood, s3.hwHood, t),
                        centerY = catmull(s0.centerY, s1.centerY, s2.centerY, s3.centerY, t)
                    )
                )
            }
        }
        out.add(raw.last())
        return out
    }

    private fun subdivideClosedRing(base: List<Vec3>): List<Vec3> {
        val n = base.size
        val out = ArrayList<Vec3>(n * 2)
        for (i in 0 until n) {
            val p0 = base[(i - 1 + n) % n]
            val p1 = base[i]
            val p2 = base[(i + 1) % n]
            val p3 = base[(i + 2) % n]
            // Anchor flat underbody/sill seam (0, 1, n-2, n-1); round lateral shoulders & hood corners smoothly
            // with zero overshoot so sides never look pointy or pinched!
            val isSideOrTop = i in 2..(n - 3)
            if (isSideOrTop) {
                out.add(
                    Vec3(
                        p0.x * 0.20f + p1.x * 0.60f + p2.x * 0.20f,
                        p0.y * 0.20f + p1.y * 0.60f + p2.y * 0.20f,
                        p1.z
                    )
                )
                out.add(
                    Vec3(
                        p0.x * 0.05f + p1.x * 0.45f + p2.x * 0.45f + p3.x * 0.05f,
                        p0.y * 0.05f + p1.y * 0.45f + p2.y * 0.45f + p3.y * 0.05f,
                        p1.z
                    )
                )
            } else {
                out.add(p1)
                out.add((p1 + p2) * 0.5f)
            }
        }
        return out
    }

    fun emitBodyLoft(
        mb: MeshBuilder,
        smoothed: List<BodyStation>,
        paint: Color4,
        paintMat: VertexMaterial,
        darkTrim: Color4 = Color4.fromHex(0x0B0E14),
        sillColor: Color4 = Color4.fromHex(0x14171D),
        sillMat: VertexMaterial = VertexMaterial.DARK_PLASTIC,
        centerCrownBoost: Float = 0.012f,
        extraColorFn: ((rIdx: Int, segIdx: Int) -> Color4?)? = null,
        extraMatFn: ((rIdx: Int, segIdx: Int) -> VertexMaterial?)? = null
    ) {
        val rings = smoothed.map { st ->
            val base = listOf(
                Vec3(0f, st.bottomY, st.z),
                Vec3(st.hwBottom, st.bottomY, st.z),
                Vec3(st.hwSill, st.sillY, st.z),
                Vec3(st.hwMid, st.midY, st.z),
                Vec3(st.hwShoulder, st.shoulderY, st.z),
                Vec3(st.hwHood, st.hoodEdgeY, st.z),
                Vec3(st.hwHood * 0.44f, st.centerY + centerCrownBoost, st.z),
                Vec3(0f, st.centerY, st.z),
                Vec3(-st.hwHood * 0.44f, st.centerY + centerCrownBoost, st.z),
                Vec3(-st.hwHood, st.hoodEdgeY, st.z),
                Vec3(-st.hwShoulder, st.shoulderY, st.z),
                Vec3(-st.hwMid, st.midY, st.z),
                Vec3(-st.hwSill, st.sillY, st.z),
                Vec3(-st.hwBottom, st.bottomY, st.z)
            )
            subdivideClosedRing(base)
        }
        mb.addLoft(
            rings = rings,
            color = paint,
            material = paintMat,
            closedRing = true,
            capStart = true,
            capEnd = true,
            ringColorFn = { rIdx, segIdx ->
                val baseSeg = segIdx / 2
                extraColorFn?.invoke(rIdx, baseSeg) ?: when (baseSeg) {
                    0, 13 -> darkTrim
                    1, 12 -> sillColor
                    else -> paint
                }
            },
            ringMaterialFn = { rIdx, segIdx ->
                val baseSeg = segIdx / 2
                extraMatFn?.invoke(rIdx, baseSeg) ?: when (baseSeg) {
                    0, 13 -> VertexMaterial.DARK_PLASTIC
                    1, 12 -> sillMat
                    else -> paintMat
                }
            }
        )
    }

    /**
     * Deep 3D sculpted round classic/911 headlamp pod with solid painted rear fender bucket/cowl,
     * recessed dark reflector dish, inner projector barrel, chrome bezel ring, and optional 4-point LED DRLs.
     */
    fun buildRoundHeadlight(
        mb: MeshBuilder,
        center: Vec3,
        radius: Float,
        tiltBackRad: Float,
        yawRad: Float,
        bezelColor: Color4 = Color4.fromHex(0xD4DCE6),
        bulbColor: Color4 = Color4.fromHex(0xFFF6DC),
        addHaloRing: Boolean = false,
        fourPointDrl: Boolean = false,
        podColor: Color4? = null,
        podMat: VertexMaterial = VertexMaterial.PAINT_TOOL
    ) {
        fun xform(local: Vec3): Vec3 = local.rotateX(tiltBackRad).rotateY(yawRad) + center
        val segs = 18
        val darkHousing = Color4.fromHex(0x10151C)
        val reflectorChrome = Color4.fromHex(0xB8C4D4)

        // 1. Solid deep 3D rear housing barrel / painted fender cowl so headlight NEVER looks like a flat coin!
        if (podColor != null) {
            val cowlDepth = radius * 3.1f
            val cowlStations = listOf(
                Triple(0.012f, radius * 1.07f, 0f),
                Triple(-radius * 0.65f, radius * 1.13f, -radius * 0.04f),
                Triple(-radius * 1.65f, radius * 1.16f, -radius * 0.14f),
                Triple(-cowlDepth, radius * 0.96f, -radius * 0.28f)
            )
            val cowlRings = cowlStations.map { (lz, lr, ly) ->
                (0 until segs).map { i ->
                    val a = (i.toFloat() / segs) * (PI * 2.0).toFloat()
                    xform(Vec3(cos(a) * lr, sin(a) * lr * 0.94f + ly, lz))
                }
            }
            mb.addLoft(cowlRings, podColor, podMat, closedRing = true, capStart = false, capEnd = true)
        } else {
            // Solid dark anodized bucket extending deep into the fender cavity
            mb.addStrut(
                xform(Vec3(0f, 0f, -radius * 1.85f)),
                xform(Vec3(0f, 0f, 0.010f)),
                radius = radius * 1.04f, sides = segs,
                color = darkHousing, material = VertexMaterial.DARK_PLASTIC
            )
        }

        // 2. Stepped recessed inner reflector bowl (dark rim -> curved silvered dish -> deep projector recess)
        val bowlStations = listOf(
            radius * 0.98f to 0.012f,
            radius * 0.88f to -0.018f,
            radius * 0.72f to -radius * 0.42f,
            radius * 0.48f to -radius * 0.62f,
            radius * 0.24f to -radius * 0.68f
        )
        val bowlRings = bowlStations.map { (lr, lz) ->
            (0 until segs).map { i ->
                val a = (i.toFloat() / segs) * (PI * 2.0).toFloat()
                xform(Vec3(cos(a) * lr, sin(a) * lr, lz))
            }
        }
        mb.addLoft(
            rings = bowlRings,
            color = reflectorChrome,
            material = VertexMaterial.CHROME,
            closedRing = true,
            capStart = false,
            capEnd = true,
            ringColorFn = { rIdx, _ -> if (rIdx == 0) darkHousing else reflectorChrome },
            ringMaterialFn = { rIdx, _ -> if (rIdx == 0) VertexMaterial.DARK_PLASTIC else VertexMaterial.CHROME }
        )

        // 3. Outer sculpted chrome bezel ring (28 segments, silky round!)
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            mb.addStrut(
                xform(Vec3(c0 * radius * 0.99f, s0 * radius * 0.99f, 0.014f)),
                xform(Vec3(c1 * radius * 0.99f, s1 * radius * 0.99f, 0.014f)),
                radius = radius * 0.11f, sides = 6,
                color = bezelColor, material = VertexMaterial.CHROME
            )
            if (addHaloRing && !fourPointDrl) {
                mb.addStrut(
                    xform(Vec3(c0 * radius * 0.72f, s0 * radius * 0.72f, 0.016f)),
                    xform(Vec3(c1 * radius * 0.72f, s1 * radius * 0.72f, 0.016f)),
                    radius = radius * 0.055f, sides = 5,
                    color = Color4.fromHex(0xF6FBFF), material = VertexMaterial.EMISSIVE_STRONG
                )
            }
        }

        // 4. Deep central bi-LED projector barrel + chrome shroud + bright convex glass lens
        mb.addStrut(
            xform(Vec3(0f, 0f, -radius * 0.64f)),
            xform(Vec3(0f, 0f, -0.004f)),
            radius = radius * 0.44f, sides = 12,
            color = darkHousing, material = VertexMaterial.DARK_PLASTIC
        )
        mb.addStrut(
            xform(Vec3(0f, 0f, -radius * 0.12f)),
            xform(Vec3(0f, 0f, 0.010f)),
            radius = radius * 0.40f, sides = 12,
            color = bezelColor, material = VertexMaterial.CHROME
        )
        mb.addStrut(
            xform(Vec3(0f, 0f, -0.002f)),
            xform(Vec3(0f, 0f, 0.022f)),
            radius = radius * 0.32f, sides = 20,
            color = bulbColor, material = VertexMaterial.EMISSIVE_STRONG
        )

        // 5. Optional Porscha 911 signature 4-point matrix LED DRLs around the central projector
        if (fourPointDrl) {
            val drlColor = Color4.fromHex(0xF6FBFF)
            for (angDeg in listOf(45f, 135f, 225f, 315f)) {
                val a = angDeg * (PI / 180.0).toFloat()
                val pIn = xform(Vec3(cos(a) * radius * 0.46f, sin(a) * radius * 0.46f, 0.004f))
                val pOut = xform(Vec3(cos(a) * radius * 0.72f, sin(a) * radius * 0.72f, 0.018f))
                mb.addStrut(pIn, pOut, radius = radius * 0.095f, sides = 8, color = drlColor, material = VertexMaterial.EMISSIVE_STRONG)
            }
        }
    }

    /**
     * Sculpted round crimson taillight pod (iconic for Feratti 488 twin rings & classic GTs).
     */
    fun buildRoundTaillight(
        mb: MeshBuilder,
        center: Vec3,
        outerR: Float,
        bezelColor: Color4 = Color4.fromHex(0x181C24),
        ringColor: Color4 = Color4.fromHex(0xFF1A2A),
        innerColor: Color4 = Color4.fromHex(0x2B090E)
    ) {
        val segs = 28
        mb.addStrut(
            center + Vec3(0f, 0f, 0.032f),
            center + Vec3(0f, 0f, -0.020f),
            radius = outerR * 1.08f, sides = segs,
            color = bezelColor, material = VertexMaterial.DARK_PLASTIC
        )
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
            mb.addStrut(
                center + Vec3(cos(a0) * outerR * 0.80f, sin(a0) * outerR * 0.80f, -0.022f),
                center + Vec3(cos(a1) * outerR * 0.80f, sin(a1) * outerR * 0.80f, -0.022f),
                radius = outerR * 0.22f, sides = 6,
                color = ringColor, material = VertexMaterial.EMISSIVE_STRONG
            )
        }
        mb.addStrut(
            center + Vec3(0f, 0f, 0.008f),
            center + Vec3(0f, 0f, -0.024f),
            radius = outerR * 0.50f, sides = 18,
            color = innerColor, material = VertexMaterial.DARK_PLASTIC
        )
    }

    /**
     * Sweeping curved chrome vintage bumper bar with twin vertical overrider bumperettes.
     */
    fun buildChromeBumperBar(
        mb: MeshBuilder,
        zCenter: Float,
        y: Float,
        halfWidth: Float,
        curveBackZ: Float,
        isFront: Boolean,
        addOverriders: Boolean = true,
        addSplitQuarterOnly: Boolean = false
    ) {
        val chrome = Color4.fromHex(0xDCE4EE)
        val signZ = if (isFront) -1f else 1f
        if (!addSplitQuarterOnly) {
            val pts = listOf(
                Vec3(-halfWidth, y, zCenter + signZ * curveBackZ),
                Vec3(-halfWidth * 0.70f, y, zCenter + signZ * curveBackZ * 0.22f),
                Vec3(0f, y, zCenter),
                Vec3(halfWidth * 0.70f, y, zCenter + signZ * curveBackZ * 0.22f),
                Vec3(halfWidth, y, zCenter + signZ * curveBackZ)
            )
            for (i in 0 until pts.size - 1) {
                mb.addStrut(pts[i], pts[i + 1], radius = 0.032f, sides = 10, color = chrome, material = VertexMaterial.CHROME)
            }
        } else {
            // Classic corner bumperettes (300 SLX / 250 GTR style)
            for (side in listOf(-1f, 1f)) {
                val p0 = Vec3(side * halfWidth * 0.44f, y, zCenter + signZ * curveBackZ * 0.08f)
                val p1 = Vec3(side * halfWidth * 0.80f, y, zCenter + signZ * curveBackZ * 0.32f)
                val p2 = Vec3(side * halfWidth, y, zCenter + signZ * curveBackZ)
                mb.addStrut(p0, p1, 0.028f, 9, chrome, VertexMaterial.CHROME)
                mb.addStrut(p1, p2, 0.028f, 9, chrome, VertexMaterial.CHROME)
            }
        }
        if (addOverriders) {
            for (side in listOf(-1f, 1f)) {
                mb.addChamferedPrism(
                    Vec3(side * (halfWidth * 0.46f), y + 0.026f, zCenter - signZ * 0.022f),
                    0.028f, 0.068f, 0.034f, 0.012f,
                    chrome, VertexMaterial.CHROME
                )
            }
        }
    }
}
