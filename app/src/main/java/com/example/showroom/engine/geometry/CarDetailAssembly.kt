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
        thickness: Float = 0.048f,
        addAntennaFin: Boolean = false
    ) {
        if (stations.size < 2) return
        val rings = stations.map { (z, yTop, hw) ->
            val h = yTop + 0.024f
            val hBot = h - thickness
            listOf(
                Vec3(hw * 0.99f, hBot, z),
                Vec3(hw * 1.02f, h - 0.026f, z),
                Vec3(hw * 0.86f, h + 0.012f, z),
                Vec3(hw * 0.44f, h + 0.026f, z),
                Vec3(0f, h + 0.030f, z),
                Vec3(-hw * 0.44f, h + 0.026f, z),
                Vec3(-hw * 0.86f, h + 0.012f, z),
                Vec3(-hw * 1.02f, h - 0.026f, z),
                Vec3(-hw * 0.99f, hBot, z),
                Vec3(0f, hBot + 0.008f, z)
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

        // Crisp front windshield header seal & rear glass header seal
        val front = stations.first()
        val rear = stations.last()
        mb.addChamferedPrism(
            Vec3(0f, front.second + 0.012f, front.first + 0.008f),
            front.third * 0.96f, 0.016f, 0.026f, 0.006f,
            darkTrim, VertexMaterial.DARK_PLASTIC
        )
        mb.addChamferedPrism(
            Vec3(0f, rear.second + 0.012f, rear.first - 0.008f),
            rear.third * 0.96f, 0.016f, 0.026f, 0.006f,
            darkTrim, VertexMaterial.DARK_PLASTIC
        )

        // Subtle sculpted side roof drip channels / weatherstrip moldings
        for (sign in listOf(-1f, 1f)) {
            for (i in 0 until stations.size - 1) {
                val (z0, y0, hw0) = stations[i]
                val (z1, y1, hw1) = stations[i + 1]
                mb.addStrut(
                    Vec3(sign * (hw0 * 0.94f), y0 + 0.026f, z0),
                    Vec3(sign * (hw1 * 0.94f), y1 + 0.026f, z1),
                    radius = 0.011f, sides = 5,
                    color = matteBlack, material = VertexMaterial.DARK_PLASTIC
                )
            }
        }

        if (addAntennaFin) {
            val fz = rear.first + 0.14f
            val fy = rear.second + 0.056f
            mb.addExtrudedYZ(
                polygonYZ = listOf(fy to (fz + 0.07f), (fy + 0.048f) to (fz - 0.05f), fy to (fz - 0.06f)),
                x0 = -0.012f, x1 = 0.012f,
                color = carbon, material = VertexMaterial.CARBON_FIBER, bevelScale = 0.72f
            )
        }
    }

    /**
     * Builds a sculpted, recessed multi-element headlight pod with:
     *  - dark recessed housing bucket + chrome perimeter trim bezel
     *  - circular chrome projector barrels with bi-LED optical lenses
     *  - crisp angular LED DRL light signature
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

        // 1. Dark recessed optical housing bucket (sunk deep into nose contour to prevent gaps!)
        mb.addChamferedPrism(
            center = center + Vec3(0f, -0.008f, -0.026f),
            halfX = halfW, halfY = halfH, halfZ = halfD,
            bevel = (halfH * 0.35f).coerceAtLeast(0.008f),
            color = lensSmoked, material = VertexMaterial.DARK_PLASTIC,
            rotX = rotX, rotY = rotY
        )

        // 2. Sculpted outer metallic trim rim framing the headlight aperture
        val rimThick = 0.010f
        val rCorners = listOf(
            xform(Vec3(-halfW, -halfH, halfD * 0.85f)),
            xform(Vec3(halfW, -halfH, halfD * 0.85f)),
            xform(Vec3(halfW, halfH, halfD * 0.85f)),
            xform(Vec3(-halfW, halfH, halfD * 0.85f))
        )
        for (i in 0 until 4) {
            mb.addStrut(rCorners[i], rCorners[(i + 1) % 4], rimThick, 5, matteBlack, VertexMaterial.CARBON_FIBER)
        }

        // 3. Multi-element projector barrels + glowing bi-LED optical lenses
        val spacing = if (projectorCount > 1) (halfW * 1.16f) / (projectorCount - 1) else 0f
        for (p in 0 until projectorCount) {
            val ox = if (projectorCount == 1) 0f else (-halfW * 0.58f + p * spacing)
            val lensR = (halfH * 0.56f).coerceIn(0.018f, 0.036f)
            val pCenter = xform(Vec3(ox, 0.002f, halfD * 0.62f))
            val pFront = xform(Vec3(ox, 0.002f, halfD * 0.96f))

            // Chrome projector shroud barrel
            mb.addStrut(pCenter, pFront, radius = lensR * 1.24f, sides = 10, color = chrome, material = VertexMaterial.CHROME)
            // Inner dark optical ring
            mb.addStrut(
                xform(Vec3(ox, 0.002f, halfD * 0.88f)),
                xform(Vec3(ox, 0.002f, halfD * 1.02f)),
                radius = lensR * 0.96f, sides = 10, color = darkTrim, material = VertexMaterial.DARK_PLASTIC
            )
            // Crisp bright bi-LED projector lens core
            mb.addStrut(
                xform(Vec3(ox, 0.002f, halfD * 0.94f)),
                xform(Vec3(ox, 0.002f, halfD * 1.06f)),
                radius = lensR * 0.72f, sides = 10, color = ledWhite, material = VertexMaterial.EMISSIVE_STRONG
            )
        }

        // 4. Car-specific sharp LED DRL light guide signature
        when (drlStyle) {
            HeadlightDrlStyle.SVJ_Y -> {
                val pIn = xform(Vec3(-sideSign * halfW * 0.78f, -halfH * 0.42f, halfD * 1.05f))
                val pMid = xform(Vec3(sideSign * halfW * 0.14f, -halfH * 0.10f, halfD * 1.06f))
                val pUp = xform(Vec3(sideSign * halfW * 0.84f, halfH * 0.52f, halfD * 1.00f))
                val pLow = xform(Vec3(sideSign * halfW * 0.86f, -halfH * 0.60f, halfD * 0.98f))
                mb.addStrut(pIn, pMid, 0.011f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
                mb.addStrut(pMid, pUp, 0.009f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
                mb.addStrut(pMid, pLow, 0.009f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
            }
            HeadlightDrlStyle.STACKED_BLADE -> {
                val pBot = xform(Vec3(-sideSign * halfW * 0.65f, -halfH * 0.68f, halfD * 1.02f))
                val pCor = xform(Vec3(sideSign * halfW * 0.72f, -halfH * 0.58f, halfD * 1.00f))
                val pTop = xform(Vec3(sideSign * halfW * 0.76f, halfH * 0.68f, halfD * 0.95f))
                mb.addStrut(pBot, pCor, 0.010f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
                mb.addStrut(pCor, pTop, 0.010f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
            }
            HeadlightDrlStyle.BROW_SWEEP -> {
                val p0 = xform(Vec3(-sideSign * halfW * 0.86f, halfH * 0.56f, halfD * 1.02f))
                val p1 = xform(Vec3(sideSign * halfW * 0.10f, halfH * 0.64f, halfD * 1.05f))
                val p2 = xform(Vec3(sideSign * halfW * 0.88f, halfH * 0.42f, halfD * 0.98f))
                mb.addStrut(p0, p1, 0.011f, 5, ledWhite, VertexMaterial.EMISSIVE_STRONG)
                mb.addStrut(p1, p2, 0.010f, 5, if (amberAccent) ledAmber else ledWhite, VertexMaterial.EMISSIVE_STRONG)
            }
            HeadlightDrlStyle.DUAL_HALO -> {
                for (ox in listOf(-halfW * 0.45f, halfW * 0.45f)) {
                    val hr = halfH * 0.68f
                    val segs = 10
                    for (i in 0 until segs) {
                        val a0 = (i.toFloat() / segs) * (PI * 2.0).toFloat()
                        val a1 = ((i + 1).toFloat() / segs) * (PI * 2.0).toFloat()
                        mb.addStrut(
                            xform(Vec3(ox + cos(a0) * hr, sin(a0) * hr, halfD * 1.04f)),
                            xform(Vec3(ox + cos(a1) * hr, sin(a1) * hr, halfD * 1.04f)),
                            radius = 0.007f, sides = 4,
                            color = ledAmber, material = VertexMaterial.EMISSIVE_STRONG
                        )
                    }
                }
            }
        }

        // 5. Outer amber side marker strip
        if (amberAccent) {
            mb.addStrut(
                xform(Vec3(sideSign * halfW * 0.92f, -halfH * 0.55f, halfD * 0.72f)),
                xform(Vec3(sideSign * halfW * 0.92f, halfH * 0.35f, halfD * 0.52f)),
                radius = 0.008f, sides = 4, color = ledAmber, material = VertexMaterial.EMISSIVE_STRONG
            )
        }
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
        badgeColor: Color4 = chrome
    ) {
        // 1. Body-colored rear bumper frame bars framing the dark lower diffuser & rear mesh vents
        mb.addChamferedPrism(
            Vec3(0f, diffuserTopY + 0.028f, tailZ - 0.012f),
            halfW * 0.94f, 0.022f, 0.026f, 0.008f,
            paint, paintMat
        )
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

    enum class HeadlightDrlStyle {
        SVJ_Y,
        STACKED_BLADE,
        BROW_SWEEP,
        DUAL_HALO
    }
}
