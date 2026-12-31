package com.example.showroom.engine.math

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Packed interleaved vertex buffer data:
 * stride = 16 floats per vertex:
 * [px, py, pz,  nx, ny, nz,  r, g, b, a,  metallic, roughness, emissive, clearCoat,  u, v]
 */
class MeshData(val vertices: FloatArray, val vertexCount: Int) {
    companion object {
        const val FLOATS_PER_VERTEX = 16
    }
}

/**
 * Senior-level procedural low-poly mesh builder.
 * Every helper produces chamfered, beveled, lofted, or revolved geometry —
 * intentionally avoiding raw single 8-vertex cubes across the entire scene.
 */
class MeshBuilder {
    private var data = FloatArray(16384)
    private var size = 0
    private var vertexCount = 0

    private fun ensureCapacity(extra: Int) {
        val needed = size + extra
        if (needed > data.size) {
            var newCap = data.size * 2
            while (newCap < needed) newCap *= 2
            data = data.copyOf(newCap)
        }
    }

    fun addVertex(p: Vec3, n: Vec3, c: Color4, m: VertexMaterial, u: Float = 0f, v: Float = 0f) {
        ensureCapacity(MeshData.FLOATS_PER_VERTEX)
        val arr = data
        var i = size
        arr[i++] = p.x; arr[i++] = p.y; arr[i++] = p.z
        arr[i++] = n.x; arr[i++] = n.y; arr[i++] = n.z
        arr[i++] = c.r; arr[i++] = c.g; arr[i++] = c.b; arr[i++] = c.a
        arr[i++] = m.metallic; arr[i++] = m.roughness; arr[i++] = m.emissive; arr[i++] = m.clearCoat
        arr[i++] = u; arr[i++] = v
        size = i
        vertexCount++
    }

    /**
     * Emits a flat-faceted triangle with optional micro-variation for crisp low-poly planes.
     */
    fun addTri(a: Vec3, b: Vec3, c: Vec3, color: Color4, material: VertexMaterial, customNormal: Vec3? = null) {
        val n = customNormal ?: Vec3.computeNormal(a, b, c)
        addVertex(a, n, color, material)
        addVertex(b, n, color, material)
        addVertex(c, n, color, material)
    }

    /**
     * Emits a flat-faceted triangle with explicit track-space UV coordinates per corner.
     */
    fun addTriUv(
        a: Vec3, b: Vec3, c: Vec3,
        ua: Float, va: Float,
        ub: Float, vb: Float,
        uc: Float, vc: Float,
        color: Color4,
        material: VertexMaterial,
        customNormal: Vec3? = null
    ) {
        val n = customNormal ?: Vec3.computeNormal(a, b, c)
        addVertex(a, n, color, material, ua, va)
        addVertex(b, n, color, material, ub, vb)
        addVertex(c, n, color, material, uc, vc)
    }

    /**
     * Emits a flat-faceted quad (split cleanly into two co-planar or crisp faceted triangles).
     */
    fun addQuad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, color: Color4, material: VertexMaterial, flipDiagonal: Boolean = false) {
        if (!flipDiagonal) {
            addTri(a, b, c, color, material)
            addTri(a, c, d, color, material)
        } else {
            addTri(a, b, d, color, material)
            addTri(b, c, d, color, material)
        }
    }

    /**
     * Emits a flat-faceted quad with explicit track-space UV coordinates per corner.
     */
    fun addQuadUv(
        a: Vec3, b: Vec3, c: Vec3, d: Vec3,
        ua: Float, va: Float,
        ub: Float, vb: Float,
        uc: Float, vc: Float,
        ud: Float, vd: Float,
        color: Color4,
        material: VertexMaterial,
        flipDiagonal: Boolean = false
    ) {
        if (!flipDiagonal) {
            addTriUv(a, b, c, ua, va, ub, vb, uc, vc, color, material)
            addTriUv(a, c, d, ua, va, uc, vc, ud, vd, color, material)
        } else {
            addTriUv(a, b, d, ua, va, ub, vb, ud, vd, color, material)
            addTriUv(b, c, d, ub, vb, uc, vc, ud, vd, color, material)
        }
    }

    /**
     * Adds a triangle and automatically mirrors it across X = 0 with corrected winding order.
     */
    fun addMirroredTri(a: Vec3, b: Vec3, c: Vec3, color: Color4, material: VertexMaterial) {
        addTri(a, b, c, color, material)
        addTri(a.mirrorX(), c.mirrorX(), b.mirrorX(), color, material)
    }

    /**
     * Adds a quad and mirrors it cleanly across X = 0 with inverted winding order.
     */
    fun addMirroredQuad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, color: Color4, material: VertexMaterial) {
        addQuad(a, b, c, d, color, material)
        addQuad(a.mirrorX(), d.mirrorX(), c.mirrorX(), b.mirrorX(), color, material)
    }

    /**
     * Adds a double-sided quad (useful for thin aero blades, wing endplates, louvers).
     */
    fun addDoubleSidedQuad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, color: Color4, material: VertexMaterial) {
        addQuad(a, b, c, d, color, material)
        addQuad(a, d, c, b, color, material)
    }

    /**
     * Lofts across a list of closed or open vertex rings, building sculpted chassis/fuselage geometry.
     * Each ring must contain the same number of vertices.
     */
    fun addLoft(
        rings: List<List<Vec3>>,
        color: Color4,
        material: VertexMaterial,
        closedRing: Boolean = false,
        capStart: Boolean = false,
        capEnd: Boolean = false,
        ringColorFn: ((ringIdx: Int, segIdx: Int) -> Color4)? = null,
        ringMaterialFn: ((ringIdx: Int, segIdx: Int) -> VertexMaterial)? = null
    ) {
        if (rings.size < 2) return
        val n = rings[0].size
        for (i in 0 until rings.size - 1) {
            val r0 = rings[i]
            val r1 = rings[i + 1]
            val limit = if (closedRing) n else n - 1
            for (j in 0 until limit) {
                val jNext = (j + 1) % n
                val col = ringColorFn?.invoke(i, j) ?: color
                val mat = ringMaterialFn?.invoke(i, j) ?: material
                addQuad(r0[j], r1[j], r1[jNext], r0[jNext], col, mat)
            }
        }
        if (capStart && rings.first().size >= 3) {
            val first = rings.first()
            val center = first.fold(Vec3.ZERO) { acc, v -> acc + v } * (1f / first.size)
            for (j in first.indices) {
                val jNext = (j + 1) % first.size
                val col = ringColorFn?.invoke(0, j) ?: color
                val mat = ringMaterialFn?.invoke(0, j) ?: material
                addTri(center, first[jNext], first[j], col, mat)
            }
        }
        if (capEnd && rings.last().size >= 3) {
            val last = rings.last()
            val endIdx = (rings.size - 2).coerceAtLeast(0)
            val center = last.fold(Vec3.ZERO) { acc, v -> acc + v } * (1f / last.size)
            for (j in last.indices) {
                val jNext = (j + 1) % last.size
                val col = ringColorFn?.invoke(endIdx, j) ?: color
                val mat = ringMaterialFn?.invoke(endIdx, j) ?: material
                addTri(center, last[j], last[jNext], col, mat)
            }
        }
    }

    /**
     * Builds a beveled/chamfered extruded octagonal prism (replaces raw 8-vertex cubes everywhere).
     * Creates realistic specular edge catches on every structural part, cabinet, pillar, and trim!
     */
    fun addChamferedPrism(
        center: Vec3,
        halfX: Float,
        halfY: Float,
        halfZ: Float,
        bevel: Float,
        color: Color4,
        material: VertexMaterial,
        taperTopX: Float = 1f,
        taperTopZ: Float = 1f,
        rotY: Float = 0f,
        rotX: Float = 0f,
        rotZ: Float = 0f
    ) {
        val bx = bevel.coerceAtMost(halfX * 0.45f)
        val by = bevel.coerceAtMost(halfY * 0.45f)
        val bz = bevel.coerceAtMost(halfZ * 0.45f)

        fun xform(v: Vec3): Vec3 {
            var p = v
            if (rotX != 0f) p = p.rotateX(rotX)
            if (rotZ != 0f) p = p.rotateZ(rotZ)
            if (rotY != 0f) p = p.rotateY(rotY)
            return p + center
        }

        fun ringAt(y: Float, sx: Float, sz: Float, insetX: Float, insetZ: Float): List<Vec3> {
            val hx = (halfX * sx - insetX).coerceAtLeast(0.001f)
            val hz = (halfZ * sz - insetZ).coerceAtLeast(0.001f)
            val cx = (hx - bx * 0.85f).coerceAtLeast(0.0005f)
            val cz = (hz - bz * 0.85f).coerceAtLeast(0.0005f)
            return listOf(
                xform(Vec3(-cx, y, hz)),
                xform(Vec3(cx, y, hz)),
                xform(Vec3(hx, y, cz)),
                xform(Vec3(hx, y, -cz)),
                xform(Vec3(cx, y, -hz)),
                xform(Vec3(-cx, y, -hz)),
                xform(Vec3(-hx, y, -cz)),
                xform(Vec3(-hx, y, cz))
            )
        }

        val rings = listOf(
            ringAt(-halfY, 1f, 1f, bx * 0.7f, bz * 0.7f),
            ringAt(-halfY + by, 1f, 1f, 0f, 0f),
            ringAt(halfY - by, taperTopX, taperTopZ, 0f, 0f),
            ringAt(halfY, taperTopX, taperTopZ, bx * 0.7f, bz * 0.7f)
        )
        addLoft(rings, color, material, closedRing = true, capStart = true, capEnd = true)
    }

    /**
     * Revolves a 2D radial profile around the X axis (for wheels, tires, brake discs, rims)
     * or Y axis (for turntable podium, bollards, overhead spotlight housings).
     */
    fun addLatheY(
        center: Vec3,
        profileRZ: List<Pair<Float, Float>>, // (radius, yOffset)
        segments: Int,
        color: Color4,
        material: VertexMaterial,
        startAngle: Float = 0f,
        sweepAngle: Float = (PI * 2.0).toFloat(),
        closed: Boolean = true,
        capBottom: Boolean = false,
        capTop: Boolean = false,
        colorFn: ((profileIdx: Int, segIdx: Int) -> Color4)? = null
    ) {
        val rings = ArrayList<List<Vec3>>(profileRZ.size)
        val count = if (closed) segments else segments + 1
        for ((r, y) in profileRZ) {
            val ring = ArrayList<Vec3>(count)
            for (s in 0 until count) {
                val frac = s.toFloat() / segments
                val angle = startAngle + frac * sweepAngle
                ring.add(Vec3(center.x + cos(angle) * r, center.y + y, center.z + sin(angle) * r))
            }
            rings.add(ring)
        }
        addLoft(
            rings = rings,
            color = color,
            material = material,
            closedRing = closed,
            capStart = capBottom,
            capEnd = capTop,
            ringColorFn = colorFn
        )
    }

    /**
     * Revolves a 2D radial profile around the X axis (ideal for wheels, tires, discs, exhaust pipes).
     */
    fun addLatheX(
        center: Vec3,
        profileRX: List<Pair<Float, Float>>, // (radius, xOffset)
        segments: Int,
        color: Color4,
        material: VertexMaterial,
        capStart: Boolean = false,
        capEnd: Boolean = false,
        colorFn: ((profileIdx: Int, segIdx: Int) -> Color4)? = null
    ) {
        val rings = ArrayList<List<Vec3>>(profileRX.size)
        for ((r, xOff) in profileRX) {
            val ring = ArrayList<Vec3>(segments)
            for (s in 0 until segments) {
                val angle = (s.toFloat() / segments) * (PI * 2.0).toFloat()
                ring.add(Vec3(center.x + xOff, center.y + sin(angle) * r, center.z + cos(angle) * r))
            }
            rings.add(ring)
        }
        addLoft(
            rings = rings,
            color = color,
            material = material,
            closedRing = true,
            capStart = capStart,
            capEnd = capEnd,
            ringColorFn = colorFn
        )
    }

    /**
     * Extrudes a 2D polygon in the YZ plane symmetrically along X from x0 to x1 (great for aero fins,
     * swan-neck wing pylons, structural gussets, brake calipers).
     */
    fun addExtrudedYZ(
        polygonYZ: List<Pair<Float, Float>>, // (y, z)
        x0: Float,
        x1: Float,
        color: Color4,
        material: VertexMaterial,
        bevelScale: Float = 0f,
        mirrorAcrossX: Boolean = false
    ) {
        if (polygonYZ.size < 3) return
        val n = polygonYZ.size
        val cy = polygonYZ.sumOf { it.first.toDouble() }.toFloat() / n
        val cz = polygonYZ.sumOf { it.second.toDouble() }.toFloat() / n

        fun emitOneSide(xa: Float, xb: Float) {
            val r0 = polygonYZ.map { Vec3(xa, it.first, it.second) }
            val r1 = polygonYZ.map { Vec3(xb, it.first, it.second) }
            if (bevelScale > 0f) {
                val r0b = polygonYZ.map { Vec3(xa, cy + (it.first - cy) * bevelScale, cz + (it.second - cz) * bevelScale) }
                val r1b = polygonYZ.map { Vec3(xb, cy + (it.first - cy) * bevelScale, cz + (it.second - cz) * bevelScale) }
                val midA = xa + (xb - xa) * 0.16f
                val midB = xa + (xb - xa) * 0.84f
                val m0 = polygonYZ.map { Vec3(midA, it.first, it.second) }
                val m1 = polygonYZ.map { Vec3(midB, it.first, it.second) }
                addLoft(listOf(r0b, m0, m1, r1b), color, material, closedRing = true, capStart = true, capEnd = true)
            } else {
                addLoft(listOf(r0, r1), color, material, closedRing = true, capStart = true, capEnd = true)
            }
        }

        val low = minOf(x0, x1)
        val high = maxOf(x0, x1)
        emitOneSide(low, high)
        if (mirrorAcrossX) {
            emitOneSide(-high, -low)
        }
    }

    /**
     * Builds an angled tubular strut between two 3D points (roll-cages, trusses, mirror stems, exhaust runs).
     */
    fun addStrut(
        start: Vec3,
        end: Vec3,
        radius: Float,
        sides: Int = 6,
        color: Color4,
        material: VertexMaterial
    ) {
        val dir = (end - start)
        if (dir.length() < 1e-5f) return
        val fwd = dir.normalized()
        val ref = if (kotlin.math.abs(fwd.y) < 0.9f) Vec3.UP else Vec3.RIGHT
        val u = fwd.cross(ref).normalized()
        val v = fwd.cross(u).normalized()

        val r0 = ArrayList<Vec3>(sides)
        val r1 = ArrayList<Vec3>(sides)
        for (i in 0 until sides) {
            val angle = (i.toFloat() / sides) * (PI * 2.0).toFloat()
            val offset = (u * cos(angle) + v * sin(angle)) * radius
            r0.add(start + offset)
            r1.add(end + offset)
        }
        addLoft(listOf(r0, r1), color, material, closedRing = true, capStart = true, capEnd = true)
    }

    /**
     * Builds an architectural flanged I-beam between start and end (for authentic garage steel frames).
     */
    fun addIBeam(
        start: Vec3,
        end: Vec3,
        width: Float,
        depth: Float,
        flangeThickness: Float,
        webThickness: Float,
        color: Color4,
        material: VertexMaterial
    ) {
        val delta = end - start
        val len = delta.length()
        if (len < 1e-4f) return
        val fwd = delta * (1f / len)
        val ref = if (kotlin.math.abs(fwd.y) < 0.9f) Vec3.UP else Vec3.FORWARD
        val right = fwd.cross(ref).normalized()
        val up = right.cross(fwd).normalized()

        val hw = width * 0.5f
        val hd = depth * 0.5f
        val hweb = webThickness * 0.5f
        val ft = flangeThickness

        // 12-vertex I-beam cross-section profile (CCW)
        val profile = listOf(
            -hw to -hd, hw to -hd, hw to (-hd + ft), hweb to (-hd + ft),
            hweb to (hd - ft), hw to (hd - ft), hw to hd, -hw to hd,
            -hw to (hd - ft), -hweb to (hd - ft), -hweb to (-hd + ft), -hw to (-hd + ft)
        )
        val r0 = profile.map { (rx, ry) -> start + right * rx + up * ry }
        val r1 = profile.map { (rx, ry) -> end + right * rx + up * ry }
        addLoft(listOf(r0, r1), color, material, closedRing = true, capStart = true, capEnd = true)
    }

    /**
     * Builds a hollow cylinder/pipe oriented along Z (perfect for sculpted exhaust tips & spotlight shrouds).
     */
    fun addPipeZ(
        center: Vec3,
        innerR: Float,
        outerR: Float,
        length: Float,
        segments: Int,
        outerColor: Color4,
        innerColor: Color4,
        material: VertexMaterial,
        slantTopZ: Float = 0f
    ) {
        val hz = length * 0.5f
        val outer0 = ArrayList<Vec3>(segments)
        val outer1 = ArrayList<Vec3>(segments)
        val inner0 = ArrayList<Vec3>(segments)
        val inner1 = ArrayList<Vec3>(segments)

        for (i in 0 until segments) {
            val a = (i.toFloat() / segments) * (PI * 2.0).toFloat()
            val c = cos(a)
            val s = sin(a)
            val slant = s * slantTopZ
            outer0.add(Vec3(center.x + c * outerR, center.y + s * outerR, center.z - hz))
            outer1.add(Vec3(center.x + c * outerR, center.y + s * outerR, center.z + hz + slant))
            inner0.add(Vec3(center.x + c * innerR, center.y + s * innerR, center.z - hz))
            inner1.add(Vec3(center.x + c * innerR, center.y + s * innerR, center.z + hz + slant))
        }
        addLoft(listOf(outer0, outer1), outerColor, material, closedRing = true)
        // Visible rear tip bevel lip (outer0 -> inner0 at z - hz facing backward)
        addLoft(listOf(inner0, outer0), outerColor.brighten(0.88f), material, closedRing = true)
        // Dark matte soot-lined inner pipe wall
        val sootCol = Color4.fromHex(0x050608)
        addLoft(listOf(inner1, inner0), sootCol, VertexMaterial.MATTE_RUBBER, closedRing = true)
        // Recessed opaque matte-black baffle disc inside the bore so body paint NEVER shows through!
        val plugZ = center.z - hz + (length * 0.34f).coerceIn(0.025f, length * 0.72f)
        val plugRing = ArrayList<Vec3>(segments)
        for (i in 0 until segments) {
            val a = (i.toFloat() / segments) * (PI * 2.0).toFloat()
            plugRing.add(Vec3(center.x + cos(a) * innerR * 0.99f, center.y + sin(a) * innerR * 0.99f, plugZ))
        }
        val plugCenter = Vec3(center.x, center.y, plugZ)
        for (i in 0 until segments) {
            val p0 = plugRing[i]
            val p1 = plugRing[(i + 1) % segments]
            addTri(plugCenter, p1, p0, sootCol, VertexMaterial.MATTE_RUBBER)
        }
    }

    /**
     * Builds a sleek, razor-clean, 32-segment flush-cut OEM stamped fender lip
     * matching real supercar front/rear wheel arches (smooth subtle rolled edge
     * with a tight recessed inner shadow liner — zero puffy glued-on bubble flares!).
     */
    fun addWheelArchFlare(
        centerX: Float,
        centerY: Float,
        centerZ: Float,
        innerRadius: Float,
        outerRadius: Float,
        width: Float,
        segments: Int,
        color: Color4,
        material: VertexMaterial,
        maxTopY: Float = centerY + outerRadius + 0.01f,
        wellDepth: Float = 0.125f
    ) {
        val sign = if (centerX >= 0f) 1f else -1f
        val smoothSegs = segments.coerceAtLeast(36)

        // Match the inner wheel-well liner to a darkened shadow tint of the car's own paint
        // so seams blend naturally with the bodywork instead of showing a stark black slab.
        val wellColor = Color4(
            (color.r * 0.34f).coerceIn(0.03f, 0.45f),
            (color.g * 0.34f).coerceIn(0.03f, 0.45f),
            (color.b * 0.34f).coerceIn(0.03f, 0.45f),
            1f
        )
        val wellMat = VertexMaterial(
            metallic = (material.metallic * 0.42f).coerceAtMost(0.28f),
            roughness = 0.56f,
            emissive = 0f,
            clearCoat = 0.16f
        )

        // Slim, crisp OEM stamped fender lip with subtle sculpted relief ("relevo")
        val sleekLipThickness = (outerRadius - innerRadius).coerceIn(0.010f, 0.018f)
        val sleekOutRoll = (width * 0.18f).coerceIn(0.010f, 0.018f)
        val archTopClear = centerY + innerRadius + 0.004f
        val safeCapY = maxOf(maxTopY, archTopClear)
        // Shallow compact recess — just deep enough to tuck behind the outer rim/wheel face
        // without piercing tapered noses, hoods, or rear quarter panels.
        val effectiveDepth = wellDepth.coerceIn(0.09f, 0.14f)

        val anchorRings = ArrayList<List<Vec3>>(smoothSegs + 1)
        val linerRings = ArrayList<List<Vec3>>(smoothSegs + 1)
        for (i in 0..smoothSegs) {
            val t = i.toFloat() / smoothSegs
            // Tight semi-circular sweep terminating neatly at the rocker sill & lower bumper
            val angle = (-0.03f + t * 1.06f) * PI.toFloat()
            val cz = cos(angle)
            val sy = sin(angle)

            // Quintic smoothstep feather melts both ends seamlessly into the body sheetmetal
            val endBlend = sin(t * PI.toFloat()).coerceIn(0f, 1f)
            val smoothTaper = endBlend * endBlend * endBlend * (endBlend * (endBlend * 6f - 15f) + 10f)
            val rollOut = sleekOutRoll * smoothTaper

            val rBlend = innerRadius + sleekLipThickness * (0.50f + 0.50f * smoothTaper)
            val rBrow = innerRadius + sleekLipThickness * (0.24f + 0.28f * smoothTaper)
            val rLip = innerRadius + 0.004f
            val rInner = innerRadius - 0.002f
            val rLiner = (innerRadius - 0.004f).coerceAtLeast(0.12f)
            // Taper the shallow inner edge slightly inward so it always stays concealed beneath the fender skin
            val rBack = (innerRadius - 0.016f).coerceAtLeast(0.11f)

            val xDeepBody = centerX - sign * 0.022f
            val xMid = centerX + sign * (rollOut * 0.52f)
            val xLip = centerX + sign * (rollOut + 0.006f)
            val xReturn = centerX + sign * (rollOut - 0.008f)
            val xWellBack = centerX - sign * effectiveDepth

            val yBlend = (centerY + sy * rBlend).coerceIn(0.145f, safeCapY + 0.002f)
            val yBrow = (centerY + sy * rBrow).coerceIn(0.145f, safeCapY + 0.001f)
            val yLip = (centerY + sy * rLip).coerceIn(0.145f, safeCapY)
            val yInner = (centerY + sy * rInner).coerceIn(0.145f, (yLip - 0.004f).coerceAtLeast(0.145f))
            val yLiner = (centerY + sy * rLiner).coerceIn(0.145f, safeCapY - 0.006f)
            val yBack = (centerY + sy * rBack).coerceIn(0.150f, safeCapY - 0.018f)

            val pAnchor = Vec3(xDeepBody, yBlend, centerZ + cz * rBlend)
            val pMid = Vec3(xMid, yBrow, centerZ + cz * rBrow)
            val pLip = Vec3(xLip, yLip, centerZ + cz * rLip)
            val pReturn = Vec3(xReturn, yInner, centerZ + cz * rInner)
            val pWellRim = Vec3(xReturn - sign * 0.014f, yLiner, centerZ + cz * rLiner)

            // Winding verified so outer painted lip normals face cleanly OUTWARD (+sign X / +Y)
            if (sign > 0f) {
                anchorRings.add(listOf(pAnchor, pWellRim, pReturn, pLip, pMid))
            } else {
                anchorRings.add(listOf(pAnchor, pMid, pLip, pReturn, pWellRim))
            }

            // Thin, shallow curved inner arch liner ("caixa de roda") facing inward toward the tire
            val lOuter = Vec3(xReturn - sign * 0.006f, yLiner, centerZ + cz * rLiner)
            val lBack = Vec3(xWellBack, yBack, centerZ + cz * (rBack * 0.95f))
            if (sign > 0f) {
                linerRings.add(listOf(lBack, lOuter))
            } else {
                linerRings.add(listOf(lOuter, lBack))
            }
        }

        // Crisp body-painted stamped fender lip; only the tucked underside return uses shadowed wellColor
        addLoft(
            rings = anchorRings,
            color = color,
            material = material,
            closedRing = true,
            capStart = true,
            capEnd = true,
            ringColorFn = { _, segIdx ->
                if (sign > 0f) {
                    if (segIdx == 1) wellColor else color
                } else {
                    if (segIdx == 3) wellColor else color
                }
            },
            ringMaterialFn = { _, segIdx ->
                if (sign > 0f) {
                    if (segIdx == 1) wellMat else material
                } else {
                    if (segIdx == 3) wellMat else material
                }
            }
        )

        // Single-sided inward-facing shallow liner strip (no unnecessary double-sided outer wall)
        addLoft(
            rings = linerRings,
            color = wellColor,
            material = wellMat,
            closedRing = false
        )

        // Compact recessed backing plate tucked strictly inside the tapered inner arch rim
        val xWall = centerX - sign * effectiveDepth
        val wellCenter = Vec3(xWall, centerY, centerZ)
        val rBackCap = (innerRadius - 0.016f).coerceAtLeast(0.11f)
        for (i in 0 until smoothSegs) {
            val t0 = i.toFloat() / smoothSegs
            val t1 = (i + 1).toFloat() / smoothSegs
            val a0 = (-0.03f + t0 * 1.06f) * PI.toFloat()
            val a1 = (-0.03f + t1 * 1.06f) * PI.toFloat()
            val p0 = Vec3(
                xWall,
                (centerY + sin(a0) * rBackCap).coerceIn(0.150f, safeCapY - 0.018f),
                centerZ + cos(a0) * (rBackCap * 0.95f)
            )
            val p1 = Vec3(
                xWall,
                (centerY + sin(a1) * rBackCap).coerceIn(0.150f, safeCapY - 0.018f),
                centerZ + cos(a1) * (rBackCap * 0.95f)
            )
            if (sign > 0f) {
                addTri(wellCenter, p1, p0, wellColor, wellMat)
            } else {
                addTri(wellCenter, p0, p1, wellColor, wellMat)
            }
        }
    }

    /**
     * Smoothly molds lower vertical body-loft side flank vertices inward strictly inside the
     * front and rear wheel openings so tires clear the chassis cleanly, while preserving the
     * car's own paint color, upper fender crowns, hood tops, doors, and underbody pans.
     */
    fun recessWheelWells(
        zFront: Float,
        zRear: Float,
        wheelRadius: Float,
        wellInnerHalfWidth: Float,
        startVertex: Int = 0
    ) {
        val fpv = MeshData.FLOATS_PER_VERTEX
        val rFull = wheelRadius + 0.006f
        val rOuter = wheelRadius + 0.034f
        val rOuterSq = rOuter * rOuter
        val minY = 0.165f
        val maxY = wheelRadius * 2f + 0.004f
        val total = vertexCount
        val safeStart = startVertex.coerceIn(0, total)
        for (v in safeStart until total) {
            val base = v * fpv
            val x = data[base]
            val y = data[base + 1]
            val z = data[base + 2]
            val absX = if (x >= 0f) x else -x
            if (absX <= wellInnerHalfWidth || y <= minY || y >= maxY) continue
            // Only mold near-vertical lower side flanks — NEVER deform sloped fender shoulders or hoods!
            val absNx = kotlin.math.abs(data[base + 3])
            if (absNx < 0.55f) continue

            val dy = y - wheelRadius
            val dzF = z - zFront
            val dSqF = dy * dy + dzF * dzF
            val dzR = z - zRear
            val dSqR = dy * dy + dzR * dzR
            val dSq = if (dSqF < dSqR) dSqF else dSqR
            if (dSq >= rOuterSq) continue

            val dist = kotlin.math.sqrt(dSq)
            val blend = if (dist <= rFull) {
                1f
            } else {
                val u = 1f - (dist - rFull) / (rOuter - rFull)
                u * u * (3f - 2f * u)
            }
            val sign = if (x >= 0f) 1f else -1f
            val targetAbsX = absX + (wellInnerHalfWidth - absX) * blend
            data[base] = sign * targetAbsX
            // Subtle body-color ambient occlusion only inside deeply tucked inner wheel cavity
            if (blend > 0.50f && absNx >= 0.65f && dist < wheelRadius + 0.004f && (absX - targetAbsX) > 0.020f) {
                val shade = 0.42f + (1f - blend) * 0.45f
                data[base + 6] = (data[base + 6] * shade).coerceIn(0.03f, 1f)
                data[base + 7] = (data[base + 7] * shade).coerceIn(0.03f, 1f)
                data[base + 8] = (data[base + 8] * shade).coerceIn(0.03f, 1f)
                data[base + 10] *= 0.45f // soften metallic
                data[base + 11] = maxOf(data[base + 11], 0.56f) // satin liner roughness
                data[base + 13] *= 0.25f // soften clearCoat
            }
        }
    }

    fun build(): MeshData = MeshData(data.copyOf(size), vertexCount)
}
