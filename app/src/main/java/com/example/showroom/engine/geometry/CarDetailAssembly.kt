package com.example.showroom.engine.geometry

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Modular senior-level automotive exterior detail assembly.
 * Provides watertight sculpted roof panels, recessed multi-element headlights,
 * finished front fascias/splitters/grilles/canards, and detailed rear fascias/diffusers/vents.
 * Zero raw cubes — every part is lofted, beveled, extruded, or revolved.
 */
object CarDetailAssembly {

    private val darkTrim = Color4.fromHex(0x0B0E14)
    private val matteBlack = Color4.fromHex(0x14171D)
    private val carbon = Color4.fromHex(0x1B1F27)
    private val chrome = Color4.fromHex(0xCED7E2)
    private val brushedAlu = Color4.fromHex(0x8D97A5)
    private val ledWhite = Color4.fromHex(0xF6FBFF)
    private val ledAmber = Color4.fromHex(0xFF9F1C)
    private val tailRed = Color4.fromHex(0xFF1F30)
    private val reverseWhite = Color4.fromHex(0xE8EEF5)
    private val lensSmoked = Color4.fromHex(0x0D1219)
    private val redAccent = Color4.fromHex(0xD9262A)

    /**
     * Builds a thick, solid, sculpted roof panel with integrated front/rear headers,
     * side drip-channel rails, and optional twin racing stripes or shark-fin antenna.
     * Eliminates missing roof bodywork and glass-material bleed on ALL vehicles!
     */
    fun buildSolidRoofCap(
        mb: MeshBuilder,
        stations: List<Triple<Float, Float, Float>>, // (z, yTop, halfWidth) along roof length
        paint: Color4,
        paintMat: VertexMaterial,
        railColor: Color4 = paint.brighten(0.92f),
        railMat: VertexMaterial = paintMat,
        thickness: Float = 0.038f,
        addAntennaFin: Boolean = false
    ) {
        if (stations.size < 2) return
        // Gentle monotone subdivision so the roof panel stays sleek and NEVER balloons upward!
        val subDivs = 3
        val smooth = ArrayList<Triple<Float, Float, Float>>((stations.size - 1) * subDivs + 1)
        for (i in 0 until stations.size - 1) {
            val s0 = stations[(i - 1).coerceAtLeast(0)]
            val s1 = stations[i]
            val s2 = stations[i + 1]
            val s3 = stations[(i + 2).coerceAtMost(stations.lastIndex)]
            val minY = minOf(s1.second, s2.second) - 0.004f
            val maxY = maxOf(s1.second, s2.second) + 0.004f
            for (k in 0 until subDivs) {
                val t = k.toFloat() / subDivs
                val z = CarLoftSupport.catmull(s0.first, s1.first, s2.first, s3.first, t)
                val y = CarLoftSupport.catmull(s0.second, s1.second, s2.second, s3.second, t).coerceIn(minY, maxY)
                val hw = CarLoftSupport.catmull(s0.third, s1.third, s2.third, s3.third, t)
                smooth.add(Triple(z, y, hw))
            }
        }
        smooth.add(stations.last())

        // Sleek low-profile crown hugging the greenhouse tightly (no puffy dome / afro overhang, no exposed forehead!)
        val effectiveThickness = thickness.coerceIn(0.032f, 0.046f)
        val rings = smooth.mapIndexed { idx, (z, yTop, hw) ->
            val h = yTop + 0.005f
            val hBot = h - effectiveThickness
            val shoulderW = hw * 0.96f
            val frontTaper = if (idx == 0) 0.97f else 1.0f
            listOf(
                Vec3(shoulderW * 0.99f * frontTaper, hBot, z),
                Vec3(shoulderW * 1.01f * frontTaper, h - 0.018f, z),
                Vec3(shoulderW * 0.87f * frontTaper, h + 0.004f, z),
                Vec3(shoulderW * 0.54f * frontTaper, h + 0.010f, z),
                Vec3(0f, h + 0.013f, z),
                Vec3(-shoulderW * 0.54f * frontTaper, h + 0.010f, z),
                Vec3(-shoulderW * 0.87f * frontTaper, h + 0.004f, z),
                Vec3(-shoulderW * 1.01f * frontTaper, h - 0.018f, z),
                Vec3(-shoulderW * 0.99f * frontTaper, hBot, z),
                Vec3(0f, hBot + 0.004f, z)
            )
        }
        mb.addLoft(
            rings = rings,
            color = paint,
            material = paintMat,
            closedRing = true,
            capStart = true,
            capEnd = true,
            ringColorFn = { _, segIdx ->
                when (segIdx) {
                    0, 7, 8, 9 -> darkTrim
                    1, 6 -> railColor
                    else -> paint
                }
            },
            ringMaterialFn = { _, segIdx ->
                when (segIdx) {
                    0, 7, 8, 9 -> VertexMaterial.DARK_PLASTIC
                    1, 6 -> railMat
                    else -> paintMat
                }
            }
        )

        // Crisp flush header weatherstrips along windshield & rear glass seams
        val front = smooth.first()
        val rear = smooth.last()
        mb.addChamferedPrism(
            Vec3(0f, front.second + 0.001f, front.first + 0.008f),
            front.third * 0.91f, 0.009f, 0.016f, 0.003f,
            darkTrim, VertexMaterial.DARK_PLASTIC
        )
        mb.addChamferedPrism(
            Vec3(0f, rear.second + 0.001f, rear.first - 0.008f),
            rear.third * 0.91f, 0.009f, 0.016f, 0.003f,
            darkTrim, VertexMaterial.DARK_PLASTIC
        )

        // Flush side drip-channel trim rails
        for (sign in listOf(-1f, 1f)) {
            for (i in 0 until smooth.size - 1) {
                val (z0, y0, hw0) = smooth[i]
                val (z1, y1, hw1) = smooth[i + 1]
                mb.addStrut(
                    Vec3(sign * (hw0 * 0.87f), y0 + 0.007f, z0),
                    Vec3(sign * (hw1 * 0.87f), y1 + 0.007f, z1),
                    radius = 0.0055f, sides = 5,
                    color = matteBlack, material = VertexMaterial.DARK_PLASTIC
                )
            }
        }

        if (addAntennaFin) {
            val fz = rear.first + 0.14f
            val fy = rear.second + 0.022f
            mb.addExtrudedYZ(
                polygonYZ = listOf(fy to (fz + 0.07f), (fy + 0.044f) to (fz - 0.05f), fy to (fz - 0.06f)),
                x0 = -0.011f, x1 = 0.011f,
                color = carbon, material = VertexMaterial.CARBON_FIBER, bevelScale = 0.72f
            )
        }
    }

    /**
     * Builds a smooth, high-resolution curved glass greenhouse with clamped longitudinal
     * and transverse interpolation, flush B-pillar window dividers, and beltline weatherstrips.
     */
    fun buildSculptedGreenhouse(
        mb: MeshBuilder,
        canopyStations: List<Triple<Float, Float, Float>>,
        glassCol: Color4,
        glassMat: VertexMaterial,
        beltFloorY: Float,
        sideOutPad: Float = 0.15f,
        endPad: Float = 0.06f,
        dividerCol: Color4 = darkTrim,
        dividerMat: VertexMaterial = VertexMaterial.DARK_PLASTIC,
        trimCol: Color4 = matteBlack,
        trimMat: VertexMaterial = VertexMaterial.DARK_PLASTIC,
        longSubDivs: Int = 3,
        bPillarFraction: Float = 0.54f,
        addBPillar: Boolean = true,
        addWindowTrim: Boolean = true
    ) {
        if (canopyStations.size < 3) return
        val lastIdx = canopyStations.lastIndex
        val smooth = ArrayList<Pair<Triple<Float, Float, Float>, Float>>((lastIdx) * longSubDivs + 1)
        for (i in 0 until lastIdx) {
            val s0 = canopyStations[(i - 1).coerceAtLeast(0)]
            val s1 = canopyStations[i]
            val s2 = canopyStations[i + 1]
            val s3 = canopyStations[(i + 2).coerceAtMost(lastIdx)]
            val minY = minOf(s1.second, s2.second) - 0.004f
            val maxY = maxOf(s1.second, s2.second) + 0.004f
            for (k in 0 until longSubDivs) {
                val t = k.toFloat() / longSubDivs
                val uGlobal = (i + t) / lastIdx.toFloat()
                val z = CarLoftSupport.catmull(s0.first, s1.first, s2.first, s3.first, t)
                val y = CarLoftSupport.catmull(s0.second, s1.second, s2.second, s3.second, t).coerceIn(minY, maxY)
                val hw = CarLoftSupport.catmull(s0.third, s1.third, s2.third, s3.third, t)
                smooth.add(Triple(z, y, hw) to uGlobal)
            }
        }
        smooth.add(canopyStations.last() to 1f)

        val cRings = smooth.map { (st, uGlobal) ->
            val (z, yTop, hw) = st
            // Fuller envelope keeps lower side windows seated firmly into the door beltline
            val endSine = sin(uGlobal * PI).toFloat().coerceIn(0f, 1f)
            val endDrop = kotlin.math.sqrt(endSine)
            val yBase = (yTop - (0.04f + 0.56f * endDrop)).coerceAtLeast(beltFloorY)
            val bw = hw + endPad + (sideOutPad - endPad) * endDrop
            val h = (yTop - yBase).coerceAtLeast(0.02f)
            // Continuous rounded tumblehome arch (13 verts — same GPU budget, zero boxy facets)
            val samples = listOf(
                1.00f to 0.00f,
                0.985f to 0.22f,
                0.955f to 0.44f,
                0.910f to 0.65f,
                0.840f to 0.82f,
                0.680f to 0.94f,
                0.420f to 0.992f
            )
            val ring = ArrayList<Vec3>(13)
            for ((wf, hf) in samples) {
                val x = (if (hf < 0.78f) bw * wf else hw * (wf / 0.84f).coerceAtMost(0.96f))
                val y = yBase + h * hf + if (hf > 0.95f) 0.003f else 0f
                ring.add(Vec3(x, y, z))
            }
            ring.add(Vec3(0f, yTop + 0.004f, z))
            for (k in samples.lastIndex downTo 0) {
                val (wf, hf) = samples[k]
                val x = -(if (hf < 0.78f) bw * wf else hw * (wf / 0.84f).coerceAtMost(0.96f))
                val y = yBase + h * hf + if (hf > 0.95f) 0.003f else 0f
                ring.add(Vec3(x, y, z))
            }
            ring
        }
        mb.addLoft(cRings, glassCol, glassMat, closedRing = false, capStart = true, capEnd = true)

        // Add visible B-pillar side-window divider separating front door glass & rear quarter glass!
        if (addBPillar) {
            val targetIdx = (smooth.lastIndex * bPillarFraction.coerceIn(0.35f, 0.72f)).toInt().coerceIn(2, smooth.lastIndex - 2)
            val (stB, uB) = smooth[targetIdx]
            val (zB, yTopB, hwB) = stB
            val endDropB = kotlin.math.sqrt(sin(uB * PI).toFloat().coerceIn(0f, 1f))
            val yBaseB = (yTopB - (0.04f + 0.56f * endDropB)).coerceAtLeast(beltFloorY)
            val bwB = hwB + endPad + (sideOutPad - endPad) * endDropB
            for (sign in listOf(-1f, 1f)) {
                buildFlushPillar(
                    mb = mb,
                    sideSign = sign,
                    spinePoints = listOf(
                        Vec3(sign * (bwB + 0.004f), yBaseB + 0.005f, zB - 0.032f),
                        Vec3(sign * (bwB * 0.945f + 0.006f), (yBaseB + yTopB) * 0.52f, zB - 0.010f),
                        Vec3(sign * (hwB * 0.915f + 0.004f), yTopB - 0.016f, zB + 0.010f)
                    ),
                    widths = listOf(0.044f, 0.040f, 0.036f),
                    thicknesses = listOf(0.028f, 0.026f, 0.026f),
                    color = dividerCol,
                    material = dividerMat
                )
            }
        }

        // Flush side beltline window weatherstrip sills delineating door glass cleanly
        if (addWindowTrim) {
            for (sign in listOf(-1f, 1f)) {
                for (i in 1 until smooth.size - 2) {
                    val (st0, u0) = smooth[i]
                    val (st1, u1) = smooth[i + 1]
                    val e0 = kotlin.math.sqrt(sin(u0 * PI).toFloat().coerceIn(0f, 1f))
                    val e1 = kotlin.math.sqrt(sin(u1 * PI).toFloat().coerceIn(0f, 1f))
                    val y0 = (st0.second - (0.04f + 0.56f * e0)).coerceAtLeast(beltFloorY) + 0.009f
                    val y1 = (st1.second - (0.04f + 0.56f * e1)).coerceAtLeast(beltFloorY) + 0.009f
                    val x0 = sign * (st0.third + endPad + (sideOutPad - endPad) * e0 + 0.008f)
                    val x1 = sign * (st1.third + endPad + (sideOutPad - endPad) * e1 + 0.008f)
                    mb.addStrut(Vec3(x0, y0, st0.first), Vec3(x1, y1, st1.first), 0.0090f, 5, trimCol, trimMat)
                }
            }
        }
    }

    /**
     * Builds a sleek, ultra-flush, low-profile recessed multi-element headlight pod
     * that hugs the sloped hood/fender surface with zero floating flaps or protruding struts.
     */
    fun buildSculptedHeadlight(
        mb: MeshBuilder,
        sideSign: Float,
        center: Vec3,
        halfW: Float,
        halfH: Float,
        halfD: Float,
        rotX: Float,
        rotY: Float,
        projectorCount: Int = 2,
        drlStyle: HeadlightDrlStyle = HeadlightDrlStyle.SVJ_Y,
        amberAccent: Boolean = false
    ) {
        fun xform(local: Vec3): Vec3 =
            local.rotateX(rotX).rotateY(rotY) + center

        val slimH = halfH.coerceAtMost(0.032f)
        val slimD = halfD.coerceAtMost(0.105f)

        // 1. Low-profile smoked recessed optical housing nestled flush into the nose
        mb.addChamferedPrism(
            center = center + Vec3(0f, -0.012f, -0.014f),
            halfX = halfW, halfY = slimH * 0.92f, halfZ = slimD,
            bevel = (slimH * 0.36f).coerceAtLeast(0.006f),
            color = lensSmoked, material = VertexMaterial.DARK_PLASTIC,
            taperTopX = 0.94f, taperTopZ = 0.90f,
            rotX = rotX, rotY = rotY
        )

        // 2. Thin top chrome brow bezel hugging the upper aperture edge (no clunky boxy frame!)
        mb.addStrut(
            xform(Vec3(-halfW * 0.92f, slimH * 0.72f, slimD * 0.72f)),
            xform(Vec3(halfW * 0.92f, slimH * 0.72f, slimD * 0.72f)),
            radius = 0.005f, sides = 5, color = brushedAlu, material = VertexMaterial.STEEL_STRUCT
        )

        // 3. Multi-element projector barrels + crisp bi-LED optical lenses tucked cleanly inside
        val spacing = if (projectorCount > 1) (halfW * 1.12f) / (projectorCount - 1) else 0f
        for (p in 0 until projectorCount) {
            val ox = if (projectorCount == 1) 0f else (-halfW * 0.56f + p * spacing)
            val lensR = (slimH * 0.54f).coerceIn(0.013f, 0.024f)
            val pBack = xform(Vec3(ox, 0.002f, slimD * 0.25f))
            val pFront = xform(Vec3(ox, 0.002f, slimD * 0.88f))

            mb.addStrut(pBack, pFront, radius = lensR * 1.22f, sides = 10, color = chrome, material = VertexMaterial.CHROME)
            mb.addStrut(
                xform(Vec3(ox, 0.002f, slimD * 0.76f)),
                xform(Vec3(ox, 0.002f, slimD * 0.96f)),
                radius = lensR * 0.94f, sides = 10, color = darkTrim, material = VertexMaterial.DARK_PLASTIC
            )
            mb.addStrut(
                xform(Vec3(ox, 0.002f, slimD * 0.84f)),
                xform(Vec3(ox, 0.002f, slimD * 1.00f)),
                radius = lensR * 0.70f, sides = 10, color = ledWhite, material = VertexMaterial.EMISSIVE_STRONG
            )
        }

        // 4. Car-specific sharp flush LED DRL light guide signature
        when (drlStyle) {
            HeadlightDrlStyle.SVJ_Y -> {
                val pIn = xform(Vec3(-sideSign * halfW * 0.80f, -slimH * 0.34f, slimD * 0.96f))
                val pMid = xform(Vec3(sideSign * halfW * 0.14f, -slimH * 0.08f, slimD * 0.98f))
                val pUp = xform(Vec3(sideSign * halfW * 0.82f, slimH * 0.44f, slimD * 0.90f))
                val pLow = xform(Vec3(sideSign * halfW * 0.84f, -slimH * 0.46f, slimD * 0.90f))
                mb.addStrut(pIn, pMid, 0.008f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
                mb.addStrut(pMid, pUp, 0.007f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
                mb.addStrut(pMid, pLow, 0.007f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
            }
            HeadlightDrlStyle.STACKED_BLADE -> {
                val pBot = xform(Vec3(-sideSign * halfW * 0.68f, -slimH * 0.56f, slimD * 0.94f))
                val pCor = xform(Vec3(sideSign * halfW * 0.74f, -slimH * 0.46f, slimD * 0.92f))
                val pTop = xform(Vec3(sideSign * halfW * 0.76f, slimH * 0.52f, slimD * 0.86f))
                mb.addStrut(pBot, pCor, 0.0075f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
                mb.addStrut(pCor, pTop, 0.0075f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
            }
            HeadlightDrlStyle.BROW_SWEEP -> {
                val p0 = xform(Vec3(-sideSign * halfW * 0.84f, slimH * 0.46f, slimD * 0.94f))
                val p1 = xform(Vec3(sideSign * halfW * 0.12f, slimH * 0.52f, slimD * 0.96f))
                val p2 = xform(Vec3(sideSign * halfW * 0.86f, slimH * 0.34f, slimD * 0.90f))
                mb.addStrut(p0, p1, 0.008f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
                mb.addStrut(p1, p2, 0.007f, 5, if (amberAccent) ledAmber else ledWhite, VertexMaterial.EMISSIVE_STRONG)
            }
            HeadlightDrlStyle.DUAL_HALO -> {
                for (ox in listOf(-halfW * 0.45f, halfW * 0.45f)) {
                    val hr = slimH * 0.64f
                    val segs = 10
                    for (i in 0 until segs) {
                        val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
                        val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
                        mb.addStrut(
                            xform(Vec3(ox + cos(a0) * hr, sin(a0) * hr, slimD * 0.96f)),
                            xform(Vec3(ox + cos(a1) * hr, sin(a1) * hr, slimD * 0.96f)),
                            radius = 0.0055f, sides = 4,
                            color = ledAmber, material = VertexMaterial.EMISSIVE_STRONG
                        )
                    }
                }
            }
        }

        // 5. Slim amber corner marker flush with housing edge
        if (amberAccent) {
            mb.addStrut(
                xform(Vec3(sideSign * halfW * 0.90f, -slimH * 0.38f, slimD * 0.68f)),
                xform(Vec3(sideSign * halfW * 0.90f, slimH * 0.34f, slimD * 0.52f)),
                radius = 0.0055f, sides = 4, color = ledAmber, material = VertexMaterial.EMISSIVE_STRONG
            )
        }
    }

    /**
     * Crisp narrow exterior body panel shut-lines, flush door handles, hood seams,
     * cowl vent slats, front-fender side air-extractor gills, and circular fuel cap ring.
     */
    fun buildPanelLinesAndVents(
        mb: MeshBuilder,
        doorFrontZ: Float,
        doorRearZ: Float,
        sillY: Float,
        midY: Float,
        beltY: Float,
        doorHalfW: Float,
        hoodTipZ: Float,
        hoodBaseZ: Float,
        hoodTipY: Float,
        hoodBaseY: Float,
        hoodHalfW: Float,
        fenderGillZ: Float,
        fenderGillY: Float,
        fenderGillHalfW: Float,
        fuelCapZ: Float,
        fuelCapY: Float,
        fuelCapHalfW: Float,
        addSideGills: Boolean = true,
        addSideIntakeSlash: Boolean = true,
        handleCol: Color4 = carbon,
        handleMat: VertexMaterial = VertexMaterial.CARBON_FIBER
    ) {
        // Soft slate-graphite satin shut-lines so door/hood gaps look subtle and natural instead of ink outlines
        val seamCol = Color4.fromHex(0x2E3642)
        val seamMat = VertexMaterial(metallic = 0.24f, roughness = 0.56f, emissive = 0f, clearCoat = 0.25f)
        val pocketCol = Color4.fromHex(0x151A22)

        for (sign in listOf(-1f, 1f)) {
            val sx = sign * (doorHalfW + 0.016f)
            // 1. Subtle narrow front & rear door opening shut-lines
            val fMidX = sx - sign * 0.010f
            val fTopX = sx - sign * 0.022f
            mb.addStrut(Vec3(sx, sillY, doorFrontZ), Vec3(fMidX, midY, doorFrontZ - 0.02f), 0.0046f, 4, seamCol, seamMat)
            mb.addStrut(Vec3(fMidX, midY, doorFrontZ - 0.02f), Vec3(fTopX, beltY, doorFrontZ - 0.08f), 0.0046f, 4, seamCol, seamMat)

            val rMidX = sx - sign * 0.008f
            val rTopX = sx - sign * 0.020f
            mb.addStrut(Vec3(sx, sillY, doorRearZ), Vec3(rMidX, midY, doorRearZ - 0.05f), 0.0046f, 4, seamCol, seamMat)
            mb.addStrut(Vec3(rMidX, midY, doorRearZ - 0.05f), Vec3(rTopX, beltY, doorRearZ - 0.02f), 0.0046f, 4, seamCol, seamMat)

            // Bottom door seam & rocker crease line + subtle upper beltline character crease
            mb.addStrut(Vec3(sx + sign * 0.003f, sillY + 0.020f, doorFrontZ), Vec3(sx + sign * 0.003f, sillY + 0.020f, doorRearZ), 0.0040f, 4, seamCol, seamMat)
            mb.addStrut(Vec3(fTopX + sign * 0.004f, beltY - 0.032f, doorFrontZ - 0.07f), Vec3(rTopX + sign * 0.004f, beltY - 0.032f, doorRearZ - 0.02f), 0.0034f, 4, seamCol, seamMat)
            // Subtle mid-door sculpted flank accent line connecting front & rear seams
            mb.addStrut(Vec3(fMidX + sign * 0.004f, midY + 0.02f, doorFrontZ - 0.02f), Vec3(rMidX + sign * 0.004f, midY + 0.035f, doorRearZ - 0.04f), 0.0030f, 4, seamCol, seamMat)

            // 2. Sculpted proud door handle with recessed dark finger pocket, pull bar & lock cylinder
            val hz = doorRearZ + 0.22f
            val hy = beltY - 0.088f
            val hx = sx - sign * 0.004f
            mb.addChamferedPrism(
                Vec3(hx, hy, hz), 0.011f, 0.020f, 0.092f, 0.005f,
                pocketCol, VertexMaterial.DARK_PLASTIC
            )
            mb.addChamferedPrism(
                Vec3(hx + sign * 0.012f, hy + 0.002f, hz), 0.009f, 0.012f, 0.076f, 0.004f,
                handleCol, handleMat
            )
            // Keyhole dot just aft of handle bar
            mb.addStrut(
                Vec3(hx + sign * 0.005f, hy, hz - 0.056f),
                Vec3(hx + sign * 0.014f, hy, hz - 0.056f),
                radius = 0.006f, sides = 6, color = brushedAlu, material = VertexMaterial.STEEL_STRUCT
            )

            // 3. Narrow side beltline air-intake slash / side blade groove
            if (addSideIntakeSlash) {
                val sz0 = doorRearZ + 0.02f
                val sz1 = doorRearZ - 0.24f
                mb.addStrut(
                    Vec3(sx + sign * 0.008f, midY + 0.05f, sz0),
                    Vec3(sx + sign * 0.034f, midY + 0.16f, sz1),
                    radius = 0.0055f, sides = 4, color = seamCol, material = seamMat
                )
                mb.addStrut(
                    Vec3(sx + sign * 0.006f, midY - 0.04f, sz0 + 0.03f),
                    Vec3(sx + sign * 0.030f, midY + 0.06f, sz1 + 0.02f),
                    radius = 0.0048f, sides = 4, color = seamCol, material = seamMat
                )
            }

            // 4. Front fender side air-extractor gills (3 angled narrow louver vents behind front wheel!)
            if (addSideGills) {
                val gx = sign * (fenderGillHalfW + 0.016f)
                for (g in 0..2) {
                    val gz = fenderGillZ - g * 0.056f
                    mb.addStrut(
                        Vec3(gx, fenderGillY + 0.055f, gz - 0.024f),
                        Vec3(gx + sign * 0.008f, fenderGillY - 0.065f, gz + 0.022f),
                        radius = 0.0052f, sides = 4, color = seamCol, material = seamMat
                    )
                    // Fine metallic louver edge highlight
                    mb.addStrut(
                        Vec3(gx + sign * 0.008f, fenderGillY + 0.048f, gz - 0.020f),
                        Vec3(gx + sign * 0.014f, fenderGillY - 0.058f, gz + 0.026f),
                        radius = 0.0030f, sides = 4, color = brushedAlu, material = VertexMaterial.STEEL_STRUCT
                    )
                }
            }

            // 5. Hood / frunk longitudinal shut-line seam
            mb.addStrut(
                Vec3(sign * (hoodHalfW * 0.78f), hoodTipY + 0.012f, hoodTipZ),
                Vec3(sign * hoodHalfW, hoodBaseY + 0.012f, hoodBaseZ),
                radius = 0.0038f, sides = 4, color = seamCol, material = seamMat
            )
        }

        // Front hood nose leading-edge shut-line & recessed windshield-base cowl intake strip
        mb.addStrut(
            Vec3(-hoodHalfW * 0.78f, hoodTipY + 0.012f, hoodTipZ),
            Vec3(hoodHalfW * 0.78f, hoodTipY + 0.012f, hoodTipZ),
            radius = 0.0038f, sides = 4, color = seamCol, material = seamMat
        )
        mb.addChamferedPrism(
            Vec3(0f, hoodBaseY + 0.007f, hoodBaseZ + 0.02f),
            hoodHalfW * 0.74f, 0.007f, 0.032f, 0.002f,
            matteBlack, VertexMaterial.DARK_PLASTIC
        )
        // Subtle twin hood heat-extractor seam slots
        val slotZ = (hoodTipZ + hoodBaseZ) * 0.50f
        val slotY = (hoodTipY + hoodBaseY) * 0.50f + 0.012f
        val slotSlope = kotlin.math.atan2((hoodBaseY - hoodTipY).toDouble(), (hoodTipZ - hoodBaseZ).toDouble()).toFloat()
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(
                Vec3(sign * (hoodHalfW * 0.42f), slotY, slotZ),
                0.085f, 0.006f, 0.048f, 0.002f,
                seamCol, seamMat, rotX = slotSlope.coerceIn(0.05f, 0.35f)
            )
            mb.addChamferedPrism(
                Vec3(sign * (hoodHalfW * 0.42f), slotY + 0.005f, slotZ),
                0.075f, 0.004f, 0.009f, 0.001f,
                brushedAlu, VertexMaterial.STEEL_STRUCT, rotX = slotSlope.coerceIn(0.05f, 0.35f)
            )
        }

        // 6. Circular brushed-metal / dark-ring fuel filler cap on driver's rear quarter panel
        val capC = Vec3(fuelCapHalfW + 0.018f, fuelCapY, fuelCapZ)
        val capR = 0.048f
        for (i in 0 until 10) {
            val a0 = (i.toFloat() / 10f) * (PI * 2.0).toFloat()
            val a1 = ((i + 1).toFloat() / 10f) * (PI * 2.0).toFloat()
            mb.addStrut(
                capC + Vec3(0f, sin(a0) * capR, cos(a0) * capR),
                capC + Vec3(0f, sin(a1) * capR, cos(a1) * capR),
                radius = 0.0040f, sides = 4, color = seamCol, material = seamMat
            )
        }
        mb.addStrut(capC - Vec3(0.005f, 0f, 0f), capC + Vec3(0.006f, 0f, 0f), capR * 0.80f, 10, brushedAlu, VertexMaterial.STEEL_STRUCT)
    }

    /**
     * Builds sleek painted roof-cap stations starting cleanly right after the windshield top header
     * (prevents BOTH puffy afro-dome overhangs AND big exposed glass foreheads).
     */
    fun roofSpanWithHeader(
        canopy: List<Triple<Float, Float, Float>>,
        startIdx: Int,
        endIdxExclusive: Int,
        frontLeadTowardPrev: Float = 0.38f,
        widthScale: Float = 0.96f
    ): List<Triple<Float, Float, Float>> {
        val core = canopy.subList(startIdx, endIdxExclusive).map { (z, y, hw) ->
            Triple(z, y, hw * widthScale)
        }
        if (startIdx <= 0 || frontLeadTowardPrev <= 0.01f) return core
        val prev = canopy[startIdx - 1]
        val first = canopy[startIdx]
        val t = frontLeadTowardPrev.coerceIn(0.05f, 0.55f)
        val leadStation = Triple(
            first.first + (prev.first - first.first) * t,
            first.second + (prev.second - first.second) * t - 0.002f,
            (first.third + (prev.third - first.third) * t) * widthScale
        )
        return listOf(leadStation) + core
    }

    /**
     * Rich finished front fascia: sculpted carbon splitter + endplates + tie-rods,
     * recessed lower grille cavity framed by painted trim, horizontal slats & vertical vanes,
     * flanking brake-duct intakes + aero canards + emblem + tow ring.
     */
    fun buildFrontFascia(
        mb: MeshBuilder,
        noseZ: Float,
        splitterY: Float,
        intakeCenterY: Float,
        intakeHalfW: Float,
        intakeHalfH: Float,
        splitterHalfW: Float,
        paint: Color4,
        paintMat: VertexMaterial,
        badgeColor: Color4 = chrome,
        addCanards: Boolean = true,
        addSplitterRods: Boolean = true,
        addTowHook: Boolean = false
    ) {
        // 1. Sculpted front carbon aero splitter lip (extends slightly forward & beveled cleanly)
        mb.addChamferedPrism(
            center = Vec3(0f, splitterY, noseZ - 0.06f),
            halfX = splitterHalfW, halfY = 0.015f, halfZ = 0.14f,
            bevel = 0.009f, color = carbon, material = VertexMaterial.CARBON_FIBER,
            taperTopX = 0.97f, taperTopZ = 0.88f
        )
        // Painted/accent leading splitter pinstripe trim
        mb.addChamferedPrism(
            center = Vec3(0f, splitterY + 0.002f, noseZ + 0.072f),
            halfX = splitterHalfW * 0.92f, halfY = 0.008f, halfZ = 0.012f,
            bevel = 0.003f, color = paint.brighten(1.06f), material = paintMat
        )

        // Upturned side splitter endplates / dive-plane winglets
        for (sign in listOf(-1f, 1f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (splitterY - 0.01f) to (noseZ + 0.05f),
                    (splitterY + 0.095f) to (noseZ - 0.02f),
                    (splitterY + 0.085f) to (noseZ - 0.22f),
                    (splitterY - 0.01f) to (noseZ - 0.20f)
                ),
                x0 = sign * (splitterHalfW - 0.015f), x1 = sign * (splitterHalfW + 0.008f),
                color = carbon, material = VertexMaterial.CARBON_FIBER, bevelScale = 0.85f
            )
            if (addCanards) {
                mb.addChamferedPrism(
                    center = Vec3(sign * (splitterHalfW + 0.02f), intakeCenterY + 0.14f, noseZ - 0.24f),
                    halfX = 0.055f, halfY = 0.009f, halfZ = 0.10f,
                    bevel = 0.004f, color = carbon, material = VertexMaterial.CARBON_FIBER,
                    rotZ = sign * 0.26f, rotY = sign * -0.24f
                )
            }
        }

        // 2. Center recessed front radiator grille frame (body-colored outer bezel wrapping a dark cavity!)
        val gZ = noseZ - 0.045f
        val gW = intakeHalfW * 0.60f
        // Recessed dark radiator mesh cavity
        mb.addChamferedPrism(
            Vec3(0f, intakeCenterY, gZ - 0.022f),
            gW, intakeHalfH, 0.030f, 0.008f,
            darkTrim, VertexMaterial.DARK_PLASTIC
        )
        // Outer body-colored bumper intake bezel framing all 4 edges (prevents "chopped plastic" look!)
        mb.addChamferedPrism(Vec3(0f, intakeCenterY + intakeHalfH + 0.012f, gZ + 0.015f), gW + 0.025f, 0.015f, 0.024f, 0.006f, paint, paintMat)
        mb.addChamferedPrism(Vec3(0f, intakeCenterY - intakeHalfH - 0.006f, gZ + 0.015f), gW + 0.025f, 0.012f, 0.024f, 0.005f, matteBlack, VertexMaterial.DARK_PLASTIC)
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(Vec3(sign * (gW + 0.016f), intakeCenterY, gZ + 0.014f), 0.018f, intakeHalfH + 0.012f, 0.026f, 0.006f, paint, paintMat)
        }
        // Horizontal radiator grille crossbars + subtle intercooler sheen behind
        mb.addChamferedPrism(Vec3(0f, intakeCenterY, gZ - 0.008f), gW * 0.90f, intakeHalfH * 0.72f, 0.010f, 0.003f, Color4.fromHex(0x3B4452), VertexMaterial.STEEL_STRUCT)
        for (row in -1..1) {
            mb.addChamferedPrism(
                Vec3(0f, intakeCenterY + row * (intakeHalfH * 0.45f), gZ + 0.008f),
                gW * 0.94f, 0.007f, 0.014f, 0.003f,
                carbon, VertexMaterial.CARBON_FIBER
            )
        }
        // Vertical grille splitter vanes
        for (vx in listOf(-gW * 0.48f, 0f, gW * 0.48f)) {
            mb.addChamferedPrism(
                Vec3(vx, intakeCenterY, gZ + 0.010f),
                0.008f, intakeHalfH * 0.94f, 0.016f, 0.003f,
                matteBlack, VertexMaterial.DARK_PLASTIC
            )
        }

        // 3. Flanking side brake-duct intakes / air curtains (swept inward along nose corners)
        for (sign in listOf(-1f, 1f)) {
            val sx = sign * (gW + 0.19f)
            val sz = noseZ - 0.135f
            val rotY = sign * -0.44f
            mb.addChamferedPrism(
                Vec3(sx, intakeCenterY + 0.015f, sz),
                0.15f, intakeHalfH * 0.92f, 0.028f, 0.008f,
                darkTrim, VertexMaterial.DARK_PLASTIC, rotY = rotY
            )
            // Angled carbon air-curtain splitter blade bisecting the side intake
            mb.addChamferedPrism(
                Vec3(sx + sign * 0.008f, intakeCenterY + 0.022f, sz + 0.016f),
                0.14f, 0.010f, 0.020f, 0.004f,
                carbon, VertexMaterial.CARBON_FIBER, rotY = rotY
            )
            // Vertical air-curtain fin
            mb.addChamferedPrism(
                Vec3(sx + sign * 0.065f, intakeCenterY + 0.015f, sz + 0.018f),
                0.009f, intakeHalfH * 0.88f, 0.024f, 0.003f,
                paint, paintMat, rotY = rotY
            )
        }

        // 4. Twin angled stainless front splitter support tie-rods
        if (addSplitterRods) {
            for (sign in listOf(-1f, 1f)) {
                mb.addStrut(
                    Vec3(sign * (gW * 0.56f), splitterY + 0.012f, noseZ + 0.04f),
                    Vec3(sign * (gW * 0.52f), intakeCenterY + intakeHalfH * 0.60f, noseZ - 0.03f),
                    radius = 0.0055f, sides = 5, color = chrome, material = VertexMaterial.CHROME
                )
            }
        }

        // 5. Metallic nose crest emblem above the front grille
        mb.addChamferedPrism(
            Vec3(0f, intakeCenterY + intakeHalfH + 0.125f, noseZ - 0.095f),
            0.044f, 0.010f, 0.020f, 0.004f,
            badgeColor, VertexMaterial.CHROME, rotX = 0.30f
        )

        // 6. Optional track tow-hook ring (for GT3 / race look)
        if (addTowHook) {
            val thC = Vec3(-gW * 0.72f, intakeCenterY - 0.02f, noseZ + 0.042f)
            val r = 0.022f
            for (i in 0 until 8) {
                val a0 = (i.toFloat() / 8f) * (PI * 2.0).toFloat()
                val a1 = ((i + 1).toFloat() / 8f) * (PI * 2.0).toFloat()
                mb.addStrut(
                    thC + Vec3(cos(a0) * r, 0f, sin(a0) * r),
                    thC + Vec3(cos(a1) * r, 0f, sin(a1) * r),
                    0.005f, 4, redAccent, VertexMaterial.PAINT_TOOL
                )
            }
        }
    }

    /**
     * Rich finished rear fascia: body-colored bumper frame around recessed dark mesh vents,
     * angled heat-extractor louvers, central license-plate/emblem recess, rear corner reflectors,
     * and F1-style glowing central rain/brake light in the diffuser.
     */
    fun buildRearFascia(
        mb: MeshBuilder,
        tailZ: Float,
        diffuserTopY: Float,
        diffuserBotY: Float,
        ventCenterY: Float,
        halfW: Float,
        paint: Color4,
        paintMat: VertexMaterial,
        rainLightColor: Color4 = tailRed,
        badgeColor: Color4 = chrome,
        skipPlatePocket: Boolean = false
    ) {
        // 1. Body-colored rear bumper frame bars framing the dark lower diffuser & rear mesh vents
        mb.addChamferedPrism(
            Vec3(0f, diffuserTopY + 0.028f, tailZ - 0.012f),
            halfW * 0.94f, 0.022f, 0.026f, 0.008f,
            paint, paintMat
        )
        if (!skipPlatePocket) {
            // Recessed license-plate / rear badge pocket + subtle metallic emblem bar
            mb.addChamferedPrism(
                Vec3(0f, ventCenterY - 0.14f, tailZ - 0.014f),
                0.22f, 0.048f, 0.014f, 0.005f,
                matteBlack, VertexMaterial.DARK_PLASTIC
            )
            mb.addChamferedPrism(
                Vec3(0f, ventCenterY - 0.14f, tailZ - 0.022f),
                0.16f, 0.032f, 0.008f, 0.003f,
                Color4.fromHex(0xDCE3EB), VertexMaterial.DARK_PLASTIC
            )
            mb.addChamferedPrism(
                Vec3(0f, ventCenterY - 0.14f, tailZ - 0.027f),
                0.16f, 0.007f, 0.005f, 0.002f,
                redAccent, VertexMaterial.PAINT_TOOL
            )
        }
        // Metallic rear brand badge centered cleanly above bumper seam
        mb.addChamferedPrism(
            Vec3(0f, ventCenterY + 0.068f, tailZ - 0.016f),
            0.095f, 0.012f, 0.012f, 0.004f,
            badgeColor, VertexMaterial.CHROME
        )

        // 2. Flanking rear heat-extractor mesh grilles with louvered slats & vertical corner reflectors
        for (sign in listOf(-1f, 1f)) {
            val vx = sign * (halfW * 0.68f)
            mb.addChamferedPrism(
                Vec3(vx, ventCenterY - 0.10f, tailZ + 0.020f),
                0.14f, 0.068f, 0.022f, 0.006f,
                darkTrim, VertexMaterial.DARK_PLASTIC, rotY = sign * 0.22f
            )
            // Horizontal extractor louvers inside vent
            for (l in -1..1) {
                mb.addChamferedPrism(
                    Vec3(vx, ventCenterY - 0.10f + l * 0.028f, tailZ + 0.006f),
                    0.125f, 0.006f, 0.014f, 0.002f,
                    brushedAlu, VertexMaterial.STEEL_STRUCT, rotY = sign * 0.22f
                )
            }
            // Crisp rear bumper safety reflector strip + tiny clear reverse LED accent
            mb.addChamferedPrism(
                Vec3(sign * (halfW * 0.80f), diffuserTopY + 0.004f, tailZ + 0.004f),
                0.085f, 0.010f, 0.012f, 0.003f,
                tailRed, VertexMaterial.EMISSIVE_SOFT, rotY = sign * 0.26f
            )
            mb.addChamferedPrism(
                Vec3(sign * (halfW * 0.42f), ventCenterY - 0.048f, tailZ - 0.018f),
                0.042f, 0.008f, 0.010f, 0.002f,
                reverseWhite, VertexMaterial.EMISSIVE_SOFT
            )
        }

        // 3. Central F1-style LED rain / rear fog brake light nestled inside the diffuser!
        val rlY = (diffuserTopY + diffuserBotY) * 0.50f
        mb.addChamferedPrism(
            Vec3(0f, rlY, tailZ - 0.018f),
            0.052f, 0.026f, 0.016f, 0.005f,
            darkTrim, VertexMaterial.DARK_PLASTIC
        )
        mb.addChamferedPrism(
            Vec3(0f, rlY, tailZ - 0.028f),
            0.036f, 0.016f, 0.010f, 0.003f,
            rainLightColor, VertexMaterial.EMISSIVE_STRONG
        )
    }

    /**
     * Builds a smooth, continuous, beveled ribbon-loft pillar (A-pillar, roof rail, C-pillar)
     * that hugs the curved canopy silhouette seamlessly with ZERO blunt pole tips or loose gaps.
     */
    fun buildFlushPillar(
        mb: MeshBuilder,
        sideSign: Float,
        spinePoints: List<Vec3>,
        widths: List<Float>,
        thicknesses: List<Float>,
        color: Color4,
        material: VertexMaterial
    ) {
        if (spinePoints.size < 2 || spinePoints.size != widths.size || spinePoints.size != thicknesses.size) return
        // Subdivide spine with Catmull-Rom so A/C-pillars curve smoothly and stay glued to glass edge
        val subDivs = 3
        val sPts = ArrayList<Vec3>((spinePoints.size - 1) * subDivs + 1)
        val sW = ArrayList<Float>((spinePoints.size - 1) * subDivs + 1)
        val sT = ArrayList<Float>((spinePoints.size - 1) * subDivs + 1)
        for (i in 0 until spinePoints.size - 1) {
            val i0 = (i - 1).coerceAtLeast(0)
            val i3 = (i + 2).coerceAtMost(spinePoints.lastIndex)
            val p0 = spinePoints[i0]; val p1 = spinePoints[i]; val p2 = spinePoints[i + 1]; val p3 = spinePoints[i3]
            val w0 = widths[i0]; val w1 = widths[i]; val w2 = widths[i + 1]; val w3 = widths[i3]
            val t0 = thicknesses[i0]; val t1 = thicknesses[i]; val t2 = thicknesses[i + 1]; val t3 = thicknesses[i3]
            for (k in 0 until subDivs) {
                val u = k.toFloat() / subDivs
                sPts.add(
                    Vec3(
                        CarLoftSupport.catmull(p0.x, p1.x, p2.x, p3.x, u),
                        CarLoftSupport.catmull(p0.y, p1.y, p2.y, p3.y, u),
                        CarLoftSupport.catmull(p0.z, p1.z, p2.z, p3.z, u)
                    )
                )
                sW.add(CarLoftSupport.catmull(w0, w1, w2, w3, u).coerceAtLeast(0.016f))
                sT.add(CarLoftSupport.catmull(t0, t1, t2, t3, u).coerceAtLeast(0.016f))
            }
        }
        sPts.add(spinePoints.last())
        sW.add(widths.last())
        sT.add(thicknesses.last())

        val rings = ArrayList<List<Vec3>>(sPts.size)
        for (i in sPts.indices) {
            // Pull pillar slightly inward toward the glass center so zero daylight gap ever shows between glass & pillar
            val p = sPts[i] + Vec3(-sideSign * 0.018f, -0.010f, 0f)
            val prev = sPts[(i - 1).coerceAtLeast(0)]
            val next = sPts[(i + 1).coerceAtMost(sPts.lastIndex)]
            val tangent = (next - prev).normalized()
            val outDir = Vec3(sideSign * 0.90f, 0.44f, 0f).normalized()
            val sideAxis = tangent.cross(outDir).normalized().let {
                if (it.length() < 0.1f) Vec3(0f, 1f, 0f) else it
            }
            val normal = sideAxis.cross(tangent).normalized().let {
                if (it.x * sideSign < 0f) it * -1f else it
            }
            val hw = sW[i] * 0.56f
            val htIn = sT[i] * 1.10f // deeper inward bite seats solidly into the glass loft
            val htOut = sT[i] * 0.42f
            val r = listOf(
                p + sideAxis * -hw + normal * -htIn,
                p + sideAxis * (hw * 0.72f) + normal * -htIn,
                p + sideAxis * hw + normal * (htOut * 0.05f),
                p + sideAxis * (hw * 0.65f) + normal * htOut,
                p + sideAxis * (-hw * 0.65f) + normal * htOut,
                p + sideAxis * -hw + normal * (htOut * 0.05f)
            )
            rings.add(if (sideSign > 0f) r else r.reversed())
        }
        mb.addLoft(rings, color, material, closedRing = true, capStart = true, capEnd = true)
    }

    /**
     * Bespoke American muscle-car front fascia inspired by Camaro ZL1 / Mustang GT500:
     * bold upper recessed grille with twin LED halo / fang lights, aggressive deep lower radiator mouth,
     * sculpted front splitter with vertical dive endplates, corner brake ducts, and hood extractors.
     */
    fun buildTitanMuscleFascia(
        mb: MeshBuilder,
        noseZ: Float,
        splitterY: Float,
        paint: Color4,
        paintMat: VertexMaterial
    ) {
        // 1. Wide aggressive front carbon chin splitter + upturned corner endplates
        mb.addChamferedPrism(
            Vec3(0f, splitterY, noseZ - 0.03f),
            0.84f, 0.017f, 0.145f, 0.008f,
            carbon, VertexMaterial.CARBON_FIBER, taperTopX = 0.96f, taperTopZ = 0.90f
        )
        mb.addChamferedPrism(
            Vec3(0f, splitterY + 0.002f, noseZ + 0.106f),
            0.79f, 0.007f, 0.010f, 0.003f,
            paint.brighten(1.08f), paintMat
        )
        for (sign in listOf(-1f, 1f)) {
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (splitterY - 0.01f) to (noseZ + 0.09f),
                    (splitterY + 0.095f) to (noseZ + 0.01f),
                    (splitterY + 0.085f) to (noseZ - 0.18f),
                    (splitterY - 0.01f) to (noseZ - 0.16f)
                ),
                x0 = sign * 0.825f, x1 = sign * 0.848f,
                color = carbon, material = VertexMaterial.CARBON_FIBER, bevelScale = 0.85f
            )
            // Stainless splitter support tie-rods
            mb.addStrut(
                Vec3(sign * 0.34f, splitterY + 0.014f, noseZ + 0.08f),
                Vec3(sign * 0.31f, 0.39f, noseZ + 0.01f),
                radius = 0.006f, sides = 6, color = chrome, material = VertexMaterial.CHROME
            )
        }

        // 2. Deep aggressive lower muscle-car radiator mouth (hexagonal honeycomb frame)
        mb.addChamferedPrism(
            Vec3(0f, 0.315f, noseZ - 0.015f),
            0.50f, 0.112f, 0.036f, 0.010f,
            darkTrim, VertexMaterial.DARK_PLASTIC
        )
        // Painted bumper crash bar dividing upper & lower grilles
        mb.addChamferedPrism(
            Vec3(0f, 0.455f, noseZ + 0.006f),
            0.74f, 0.036f, 0.042f, 0.010f,
            paint, paintMat
        )
        // Brushed intercooler core glint + black grille slats inside lower mouth
        mb.addChamferedPrism(Vec3(0f, 0.315f, noseZ + 0.004f), 0.42f, 0.078f, 0.008f, 0.002f, Color4.fromHex(0x3B4452), VertexMaterial.STEEL_STRUCT)
        for (row in -2..2) {
            mb.addChamferedPrism(Vec3(0f, 0.315f + row * 0.036f, noseZ + 0.016f), 0.47f, 0.007f, 0.014f, 0.003f, carbon, VertexMaterial.CARBON_FIBER)
        }
        for (vx in listOf(-0.24f, 0f, 0.24f)) {
            mb.addChamferedPrism(Vec3(vx, 0.315f, noseZ + 0.018f), 0.009f, 0.105f, 0.016f, 0.003f, matteBlack, VertexMaterial.DARK_PLASTIC)
        }

        // 3. Signature wide slim upper muscle-car grille pocket spanning between the headlights
        mb.addChamferedPrism(
            Vec3(0f, 0.548f, noseZ - 0.018f),
            0.40f, 0.056f, 0.034f, 0.009f,
            darkTrim, VertexMaterial.DARK_PLASTIC
        )
        // Twin Mustang/Camaro angled vertical grille fangs inside upper opening
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(
                Vec3(sign * 0.29f, 0.548f, noseZ + 0.012f),
                0.016f, 0.052f, 0.020f, 0.004f,
                paint.brighten(1.06f), paintMat, rotZ = sign * 0.28f
            )
            // Corner LED daytime fog blades inside flanking vertical brake ducts
            val sx = sign * 0.67f
            mb.addChamferedPrism(
                Vec3(sx, 0.335f, noseZ - 0.055f),
                0.135f, 0.105f, 0.036f, 0.009f,
                darkTrim, VertexMaterial.DARK_PLASTIC, rotY = sign * -0.28f
            )
            mb.addChamferedPrism(
                Vec3(sx + sign * 0.015f, 0.335f, noseZ - 0.032f),
                0.010f, 0.072f, 0.014f, 0.003f,
                ledWhite, VertexMaterial.EMISSIVE_STRONG, rotY = sign * -0.28f
            )
            mb.addChamferedPrism(
                Vec3(sx - sign * 0.025f, 0.335f, noseZ - 0.032f),
                0.10f, 0.010f, 0.016f, 0.003f,
                carbon, VertexMaterial.CARBON_FIBER, rotY = sign * -0.28f
            )
        }
        // Center upper grille crest badge + chrome bowtie/shield bar
        mb.addChamferedPrism(Vec3(0f, 0.548f, noseZ + 0.014f), 0.38f, 0.007f, 0.012f, 0.002f, carbon, VertexMaterial.CARBON_FIBER)
        mb.addChamferedPrism(Vec3(0f, 0.550f, noseZ + 0.022f), 0.068f, 0.022f, 0.012f, 0.004f, redAccent, VertexMaterial.CHROME)
        mb.addChamferedPrism(Vec3(0f, 0.550f, noseZ + 0.028f), 0.046f, 0.012f, 0.008f, 0.002f, chrome, VertexMaterial.CHROME)
    }

    enum class HeadlightDrlStyle {
        SVJ_Y,
        STACKED_BLADE,
        BROW_SWEEP,
        DUAL_HALO
    }
}
