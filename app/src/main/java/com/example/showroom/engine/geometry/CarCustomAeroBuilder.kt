package com.example.showroom.engine.geometry

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.DecalStyle
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SkirtStyle
import com.example.showroom.engine.model.SpoilerStyle

/**
 * Universal custom aero, side skirts ("Saia"), and vinyl decals/tattoos ("Tatuagens")
 * applied cleanly after each car's base chassis builder so every vehicle in the roster
 * supports all 8 spoilers, 4 side skirt trims, and 5 decal liveries without z-fighting.
 */
object CarCustomAeroBuilder {

    private data class CarFit(
        val deckY: Float,
        val deckZ: Float,
        val deckHalfW: Float,
        val rockerX: Float,
        val rockerY: Float,
        val sillFrontZ: Float,
        val sillRearZ: Float,
        val sideDoorX: Float,
        val sideDoorY: Float,
        val hoodY: Float,
        val hoodZ0: Float,
        val hoodZ1: Float,
        val roofY: Float
    )

    private fun fitFor(car: ShowroomCarId): CarFit = when (car) {
        ShowroomCarId.FORD_GT_2017 -> CarFit(
            deckY = 0.675f, deckZ = -2.14f, deckHalfW = 0.78f,
            rockerX = 0.89f, rockerY = 0.145f, sillFrontZ = 0.86f, sillRearZ = -0.84f,
            sideDoorX = 0.80f, sideDoorY = 0.44f, hoodY = 0.625f, hoodZ0 = 0.90f, hoodZ1 = 1.98f, roofY = 1.11f
        )
        ShowroomCarId.AVENTADOR_SVJ -> CarFit(
            deckY = 0.725f, deckZ = -2.18f, deckHalfW = 0.88f,
            rockerX = 0.93f, rockerY = 0.148f, sillFrontZ = 0.88f, sillRearZ = -0.86f,
            sideDoorX = 0.95f, sideDoorY = 0.46f, hoodY = 0.64f, hoodZ0 = 0.92f, hoodZ1 = 2.04f, roofY = 1.13f
        )
        ShowroomCarId.FERATTI_488_GTX -> CarFit(
            deckY = 0.74f, deckZ = -2.14f, deckHalfW = 0.85f,
            rockerX = 0.91f, rockerY = 0.15f, sillFrontZ = 0.85f, sillRearZ = -0.84f,
            sideDoorX = 0.94f, sideDoorY = 0.47f, hoodY = 0.65f, hoodZ0 = 0.88f, hoodZ1 = 1.98f, roofY = 1.18f
        )
        ShowroomCarId.PORSCHA_911_RS -> CarFit(
            deckY = 0.76f, deckZ = -2.06f, deckHalfW = 0.82f,
            rockerX = 0.89f, rockerY = 0.155f, sillFrontZ = 0.78f, sillRearZ = -0.78f,
            sideDoorX = 0.90f, sideDoorY = 0.49f, hoodY = 0.68f, hoodZ0 = 0.82f, hoodZ1 = 1.88f, roofY = 1.24f
        )
        ShowroomCarId.JAGUARD_FTYPE_R -> CarFit(
            deckY = 0.75f, deckZ = -2.10f, deckHalfW = 0.80f,
            rockerX = 0.89f, rockerY = 0.16f, sillFrontZ = 0.84f, sillRearZ = -0.82f,
            sideDoorX = 0.91f, sideDoorY = 0.49f, hoodY = 0.69f, hoodZ0 = 0.70f, hoodZ1 = 1.96f, roofY = 1.24f
        )
        ShowroomCarId.FERATTI_250_GTR -> CarFit(
            deckY = 0.69f, deckZ = -2.02f, deckHalfW = 0.70f,
            rockerX = 0.81f, rockerY = 0.175f, sillFrontZ = 0.76f, sillRearZ = -0.74f,
            sideDoorX = 0.83f, sideDoorY = 0.49f, hoodY = 0.68f, hoodZ0 = 0.56f, hoodZ1 = 1.82f, roofY = 1.17f
        )
        ShowroomCarId.MERCEDEZ_300_SLX -> CarFit(
            deckY = 0.70f, deckZ = -2.02f, deckHalfW = 0.72f,
            rockerX = 0.82f, rockerY = 0.175f, sillFrontZ = 0.76f, sillRearZ = -0.76f,
            sideDoorX = 0.84f, sideDoorY = 0.51f, hoodY = 0.70f, hoodZ0 = 0.56f, hoodZ1 = 1.82f, roofY = 1.22f
        )
        ShowroomCarId.BMV_507_ROADSTER -> CarFit(
            deckY = 0.69f, deckZ = -2.02f, deckHalfW = 0.70f,
            rockerX = 0.81f, rockerY = 0.18f, sillFrontZ = 0.78f, sillRearZ = -0.76f,
            sideDoorX = 0.84f, sideDoorY = 0.49f, hoodY = 0.69f, hoodZ0 = 0.60f, hoodZ1 = 1.84f, roofY = 1.02f
        )
        ShowroomCarId.KORSEN_V10_LM -> CarFit(
            deckY = 0.715f, deckZ = -2.14f, deckHalfW = 0.86f,
            rockerX = 0.92f, rockerY = 0.145f, sillFrontZ = 0.88f, sillRearZ = -0.84f,
            sideDoorX = 0.90f, sideDoorY = 0.47f, hoodY = 0.60f, hoodZ0 = 0.88f, hoodZ1 = 1.98f, roofY = 1.14f
        )
        else -> CarFit(
            deckY = 0.715f, deckZ = -2.14f, deckHalfW = 0.86f,
            rockerX = 0.89f, rockerY = 0.155f, sillFrontZ = 0.84f, sillRearZ = -0.84f,
            sideDoorX = 0.92f, sideDoorY = 0.47f, hoodY = 0.65f, hoodZ0 = 0.84f, hoodZ1 = 1.98f, roofY = 1.18f
        )
    }

    fun applyCustomExtras(mb: MeshBuilder, config: CarBuildConfig) {
        val fit = fitFor(config.carId)
        val paint = config.paintColor()
        val accent = config.accentColor()
        val caliperAccent = config.caliperColor()
        val paintMat = VertexMaterial(
            metallic = config.paint.metallic,
            roughness = config.paint.roughness,
            emissive = 0f,
            clearCoat = config.paint.clearCoat
        )
        val carbon = Color4.fromHex(0x161B23)
        val darkTrim = Color4.fromHex(0x0D1117)
        val alloy = Color4.fromHex(0xC9D3DF)

        // 1. +5 new custom spoilers (plus GT_WING specifically for Korsen V10 LM which omits a built-in switch)
        if (config.carId == ShowroomCarId.KORSEN_V10_LM && config.spoilerStyle == SpoilerStyle.GT_WING) {
            buildSwanNeckWing(mb, fit, carbon, paint, paintMat, accent)
        } else {
            when (config.spoilerStyle) {
                SpoilerStyle.SWAN_NECK -> buildSwanNeckWing(mb, fit, carbon, paint, paintMat, accent)
                SpoilerStyle.TIME_ATTACK -> buildTimeAttackWing(mb, fit, carbon, paint, paintMat, caliperAccent)
                SpoilerStyle.WHALE_TAIL -> buildWhaleTail(mb, fit, paint, paintMat, darkTrim)
                SpoilerStyle.LOW_CARBON_BLADE -> buildLowCarbonBlade(mb, fit, carbon, alloy)
                SpoilerStyle.TWIN_PLANE_GT -> buildTwinPlaneGtWing(mb, fit, carbon, paint, paintMat, caliperAccent)
                else -> Unit
            }
        }

        // 2. Side Skirts ("Saia")
        when (config.skirtStyle) {
            SkirtStyle.NONE -> Unit
            SkirtStyle.STREET -> buildStreetSkirts(mb, fit, paint, paintMat, carbon)
            SkirtStyle.CARBON_GT -> buildCarbonGtSkirts(mb, fit, carbon, caliperAccent)
            SkirtStyle.WIDE_AERO -> buildWideAeroSkirts(mb, fit, carbon, paint, paintMat, caliperAccent)
        }

        // 3. Decals / Tattoos ("Tatuagens")
        when (config.decalStyle) {
            DecalStyle.NONE -> Unit
            DecalStyle.DUAL_STRIPS -> buildDualStripsDecal(mb, fit, caliperAccent, accent)
            DecalStyle.SIDE_BOLT -> buildSideBoltDecal(mb, fit, caliperAccent, Color4.fromHex(0xF3F6FA))
            DecalStyle.APEX_CHEVRON -> buildApexChevronDecal(mb, fit, caliperAccent, accent)
            DecalStyle.CHECKER_TAIL -> buildCheckerTailDecal(mb, fit, Color4.fromHex(0xF3F6FA), darkTrim)
        }
    }

    private fun buildSwanNeckWing(
        mb: MeshBuilder,
        fit: CarFit,
        carbon: Color4,
        paint: Color4,
        paintMat: VertexMaterial,
        accent: Color4
    ) {
        val wy = fit.deckY + 0.38f
        val wz = fit.deckZ - 0.06f
        val hw = fit.deckHalfW + 0.16f
        // Main top-mounted cambered carbon airfoil
        mb.addChamferedPrism(Vec3(0f, wy, wz), hw, 0.020f, 0.155f, 0.009f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.09f)
        for (sign in listOf(-1f, 1f)) {
            val px = sign * 0.34f
            // Swept swan-neck hooks grabbing the airfoil from ABOVE
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (fit.deckY - 0.04f) to (wz + 0.24f),
                    (wy + 0.085f) to (wz + 0.10f),
                    (wy + 0.09f) to (wz - 0.04f),
                    (wy + 0.015f) to (wz - 0.06f),
                    (wy + 0.015f) to (wz + 0.03f),
                    (wy + 0.045f) to (wz + 0.06f),
                    (fit.deckY - 0.04f) to (wz + 0.13f)
                ),
                x0 = px - 0.018f, x1 = px + 0.018f,
                color = carbon, material = VertexMaterial.CARBON_FIBER
            )
            // Angled sculpted endplates
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (wy - 0.09f) to (wz + 0.16f),
                    (wy + 0.11f) to (wz + 0.12f),
                    (wy + 0.09f) to (wz - 0.22f),
                    (wy - 0.09f) to (wz - 0.19f)
                ),
                x0 = sign * hw - 0.013f, x1 = sign * hw + 0.013f,
                color = paint, material = paintMat
            )
            mb.addChamferedPrism(Vec3(sign * (hw + 0.015f), wy + 0.01f, wz - 0.02f), 0.005f, 0.020f, 0.14f, 0.002f, accent, VertexMaterial.PAINT_TOOL)
        }
    }

    private fun buildTimeAttackWing(
        mb: MeshBuilder,
        fit: CarFit,
        carbon: Color4,
        paint: Color4,
        paintMat: VertexMaterial,
        accent: Color4
    ) {
        val wy = fit.deckY + 0.44f
        val wz = fit.deckZ - 0.12f
        val hw = fit.deckHalfW + 0.24f
        // Ultra-wide high-downforce carbon plane
        mb.addChamferedPrism(Vec3(0f, wy, wz), hw, 0.024f, 0.195f, 0.010f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.14f)
        // Gurney flap along trailing edge
        mb.addChamferedPrism(Vec3(0f, wy + 0.036f, wz - 0.185f), hw - 0.02f, 0.022f, 0.010f, 0.003f, accent, VertexMaterial.PAINT_TOOL)
        for (sign in listOf(-1f, 1f)) {
            val px = sign * 0.44f
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (fit.deckY - 0.05f) to (wz + 0.24f),
                    wy to (wz + 0.08f),
                    wy to (wz - 0.10f),
                    (fit.deckY - 0.05f) to (wz + 0.08f)
                ),
                x0 = px - 0.020f, x1 = px + 0.020f,
                color = carbon, material = VertexMaterial.CARBON_FIBER
            )
            // Oversized Time-Attack endplates with accent lip
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (wy - 0.16f) to (wz + 0.20f),
                    (wy + 0.15f) to (wz + 0.16f),
                    (wy + 0.14f) to (wz - 0.27f),
                    (wy - 0.14f) to (wz - 0.24f)
                ),
                x0 = sign * hw - 0.014f, x1 = sign * hw + 0.014f,
                color = carbon, material = VertexMaterial.CARBON_FIBER
            )
            mb.addChamferedPrism(
                Vec3(sign * (hw + 0.016f), wy - 0.01f, wz - 0.02f),
                0.005f, 0.025f, 0.19f, 0.002f, accent, VertexMaterial.PAINT_TOOL
            )
        }
    }

    private fun buildWhaleTail(
        mb: MeshBuilder,
        fit: CarFit,
        paint: Color4,
        paintMat: VertexMaterial,
        darkTrim: Color4
    ) {
        val wy = fit.deckY + 0.075f
        val wz = fit.deckZ + 0.02f
        val hw = fit.deckHalfW - 0.02f
        // Iconic wide horizontal sculpted turbo tray
        mb.addChamferedPrism(
            Vec3(0f, wy, wz), hw, 0.044f, 0.21f, 0.022f,
            paint, paintMat, taperTopX = 0.94f, taperTopZ = 0.88f, rotX = -0.14f
        )
        // Thick rubberized wrap-around heritage rim
        mb.addChamferedPrism(
            Vec3(0f, wy + 0.036f, wz - 0.14f), hw + 0.015f, 0.034f, 0.075f, 0.018f,
            darkTrim, VertexMaterial.MATTE_RUBBER, rotX = -0.22f
        )
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(
                Vec3(sign * (hw - 0.01f), wy + 0.032f, wz + 0.01f),
                0.042f, 0.038f, 0.20f, 0.016f, darkTrim, VertexMaterial.MATTE_RUBBER, rotX = -0.12f
            )
        }
    }

    private fun buildLowCarbonBlade(
        mb: MeshBuilder,
        fit: CarFit,
        carbon: Color4,
        alloy: Color4
    ) {
        val wy = fit.deckY + 0.16f
        val wz = fit.deckZ - 0.02f
        val hw = fit.deckHalfW + 0.08f
        mb.addChamferedPrism(Vec3(0f, wy, wz), hw, 0.016f, 0.12f, 0.008f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.16f)
        for (sign in listOf(-1f, 1f)) {
            // Short billet aluminum low-mount uprights
            mb.addChamferedPrism(
                Vec3(sign * 0.48f, (fit.deckY + wy) * 0.5f, wz + 0.03f),
                0.016f, (wy - fit.deckY) * 0.52f + 0.02f, 0.055f, 0.006f,
                alloy, VertexMaterial.ALLOY_METAL
            )
            mb.addChamferedPrism(
                Vec3(sign * hw, wy + 0.005f, wz - 0.01f),
                0.012f, 0.048f, 0.145f, 0.005f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.12f
            )
        }
    }

    private fun buildTwinPlaneGtWing(
        mb: MeshBuilder,
        fit: CarFit,
        carbon: Color4,
        paint: Color4,
        paintMat: VertexMaterial,
        accent: Color4
    ) {
        val wyLow = fit.deckY + 0.28f
        val wyTop = fit.deckY + 0.44f
        val wz = fit.deckZ - 0.08f
        val hw = fit.deckHalfW + 0.18f
        // Lower & upper biplane carbon elements
        mb.addChamferedPrism(Vec3(0f, wyLow, wz + 0.03f), hw, 0.017f, 0.13f, 0.008f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.07f)
        mb.addChamferedPrism(Vec3(0f, wyTop, wz - 0.06f), hw, 0.018f, 0.145f, 0.008f, carbon, VertexMaterial.CARBON_FIBER, rotX = -0.14f)
        for (sign in listOf(-1f, 1f)) {
            val px = sign * 0.40f
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (fit.deckY - 0.05f) to (wz + 0.20f),
                    wyTop to (wz + 0.02f),
                    wyTop to (wz - 0.12f),
                    (fit.deckY - 0.05f) to (wz + 0.06f)
                ),
                x0 = px - 0.016f, x1 = px + 0.016f,
                color = paint, material = paintMat
            )
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (wyLow - 0.07f) to (wz + 0.18f),
                    (wyTop + 0.09f) to (wz + 0.10f),
                    (wyTop + 0.08f) to (wz - 0.22f),
                    (wyLow - 0.07f) to (wz - 0.16f)
                ),
                x0 = sign * hw - 0.014f, x1 = sign * hw + 0.014f,
                color = carbon, material = VertexMaterial.CARBON_FIBER
            )
            mb.addChamferedPrism(
                Vec3(sign * (hw + 0.016f), (wyLow + wyTop) * 0.5f, wz - 0.04f),
                0.005f, 0.018f, 0.16f, 0.002f, accent, VertexMaterial.PAINT_TOOL
            )
        }
    }

    // ---------------- SIDE SKIRTS ("SAIA") ----------------

    private fun buildStreetSkirts(mb: MeshBuilder, fit: CarFit, paint: Color4, paintMat: VertexMaterial, carbon: Color4) {
        val cz = (fit.sillFrontZ + fit.sillRearZ) * 0.5f
        val hz = (fit.sillFrontZ - fit.sillRearZ) * 0.5f
        for (sign in listOf(-1f, 1f)) {
            mb.addChamferedPrism(
                Vec3(sign * (fit.rockerX + 0.045f), fit.rockerY, cz),
                0.052f, 0.028f, hz, 0.010f, paint, paintMat
            )
            mb.addChamferedPrism(
                Vec3(sign * (fit.rockerX + 0.078f), fit.rockerY - 0.014f, cz),
                0.028f, 0.014f, hz - 0.02f, 0.006f, carbon, VertexMaterial.CARBON_FIBER
            )
        }
    }

    private fun buildCarbonGtSkirts(mb: MeshBuilder, fit: CarFit, carbon: Color4, accent: Color4) {
        val cz = (fit.sillFrontZ + fit.sillRearZ) * 0.5f
        val hz = (fit.sillFrontZ - fit.sillRearZ) * 0.5f
        for (sign in listOf(-1f, 1f)) {
            // Flat protruding carbon ground-effect blade
            mb.addChamferedPrism(
                Vec3(sign * (fit.rockerX + 0.075f), fit.rockerY - 0.012f, cz),
                0.088f, 0.016f, hz + 0.02f, 0.006f, carbon, VertexMaterial.CARBON_FIBER
            )
            // Accent pinstripe along blade outer edge
            mb.addChamferedPrism(
                Vec3(sign * (fit.rockerX + 0.160f), fit.rockerY - 0.008f, cz),
                0.008f, 0.008f, hz - 0.02f, 0.002f, accent, VertexMaterial.PAINT_TOOL
            )
            // Rear vertical shark finlet ahead of rear tire
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (fit.rockerY - 0.018f) to (fit.sillRearZ + 0.24f),
                    (fit.rockerY + 0.135f) to (fit.sillRearZ + 0.04f),
                    (fit.rockerY + 0.135f) to (fit.sillRearZ - 0.02f),
                    (fit.rockerY - 0.018f) to (fit.sillRearZ - 0.02f)
                ),
                x0 = sign * (fit.rockerX + 0.145f) - 0.009f,
                x1 = sign * (fit.rockerX + 0.145f) + 0.009f,
                color = carbon, material = VertexMaterial.CARBON_FIBER
            )
        }
    }

    private fun buildWideAeroSkirts(
        mb: MeshBuilder,
        fit: CarFit,
        carbon: Color4,
        paint: Color4,
        paintMat: VertexMaterial,
        accent: Color4
    ) {
        val cz = (fit.sillFrontZ + fit.sillRearZ) * 0.5f
        val hz = (fit.sillFrontZ - fit.sillRearZ) * 0.5f
        for (sign in listOf(-1f, 1f)) {
            // Sculpted widebody lower rocker extension
            mb.addChamferedPrism(
                Vec3(sign * (fit.rockerX + 0.072f), fit.rockerY + 0.022f, cz),
                0.075f, 0.044f, hz + 0.03f, 0.014f, paint, paintMat
            )
            // Extended matte carbon splitter plank
            mb.addChamferedPrism(
                Vec3(sign * (fit.rockerX + 0.105f), fit.rockerY - 0.018f, cz),
                0.112f, 0.016f, hz + 0.05f, 0.006f, carbon, VertexMaterial.CARBON_FIBER
            )
            // Twin aero side fins (front & rear)
            for (fz in listOf(fit.sillFrontZ - 0.06f, fit.sillRearZ + 0.04f)) {
                mb.addChamferedPrism(
                    Vec3(sign * (fit.rockerX + 0.195f), fit.rockerY + 0.062f, fz),
                    0.010f, 0.072f, 0.095f, 0.004f, accent, VertexMaterial.PAINT_TOOL
                )
            }
        }
    }

    // ---------------- DECALS / TATTOOS ("TATUAGENS") ----------------

    private fun buildDualStripsDecal(mb: MeshBuilder, fit: CarFit, primary: Color4, secondary: Color4) {
        val mat = VertexMaterial(metallic = 0.25f, roughness = 0.22f, emissive = 0f, clearCoat = 0.90f)
        for (sign in listOf(-1f, 1f)) {
            // Dual center racing stripes along the hood
            val xOff = sign * 0.135f
            val xPin = sign * 0.245f
            mb.addQuad(
                Vec3(xOff - 0.068f, fit.hoodY + 0.012f, fit.hoodZ0),
                Vec3(xOff + 0.068f, fit.hoodY + 0.012f, fit.hoodZ0),
                Vec3(xOff + 0.062f, fit.hoodY - 0.078f, fit.hoodZ1),
                Vec3(xOff - 0.062f, fit.hoodY - 0.078f, fit.hoodZ1),
                primary, mat
            )
            // Thin accent pinstripe hugging each main stripe
            mb.addQuad(
                Vec3(xPin - 0.014f, fit.hoodY + 0.013f, fit.hoodZ0),
                Vec3(xPin + 0.014f, fit.hoodY + 0.013f, fit.hoodZ0),
                Vec3(xPin + 0.014f, fit.hoodY - 0.077f, fit.hoodZ1),
                Vec3(xPin - 0.014f, fit.hoodY - 0.077f, fit.hoodZ1),
                secondary, mat
            )
            // Roof continuation strips on closed-roof cars
            if (fit.roofY > 1.08f) {
                mb.addQuad(
                    Vec3(xOff - 0.065f, fit.roofY + 0.016f, -0.34f),
                    Vec3(xOff + 0.065f, fit.roofY + 0.016f, -0.34f),
                    Vec3(xOff + 0.065f, fit.roofY + 0.016f, 0.34f),
                    Vec3(xOff - 0.065f, fit.roofY + 0.016f, 0.34f),
                    primary, mat
                )
            }
        }
    }

    private fun buildSideBoltDecal(mb: MeshBuilder, fit: CarFit, boltCol: Color4, trimCol: Color4) {
        val mat = VertexMaterial(metallic = 0.22f, roughness = 0.24f, emissive = 0.06f, clearCoat = 0.85f)
        for (sign in listOf(-1f, 1f)) {
            val sx = sign * (fit.sideDoorX + 0.036f)
            val y0 = fit.sideDoorY
            // Dynamic racing lightning slash sweeping front fender -> door -> rear haunch
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (y0 - 0.14f) to 0.72f,
                    (y0 + 0.02f) to 0.18f,
                    (y0 - 0.03f) to 0.14f,
                    (y0 + 0.16f) to -0.68f,
                    (y0 + 0.07f) to -0.72f,
                    (y0 - 0.11f) to 0.06f,
                    (y0 - 0.06f) to 0.12f,
                    (y0 - 0.19f) to 0.64f
                ),
                x0 = sx - 0.005f, x1 = sx + 0.005f,
                color = boltCol, material = mat
            )
            // Secondary crisp speed dart beneath the main bolt
            mb.addExtrudedYZ(
                polygonYZ = listOf(
                    (y0 - 0.18f) to 0.22f,
                    (y0 - 0.04f) to -0.58f,
                    (y0 - 0.09f) to -0.62f,
                    (y0 - 0.21f) to 0.14f
                ),
                x0 = sx - 0.004f, x1 = sx + 0.004f,
                color = trimCol, material = mat
            )
        }
    }

    private fun buildApexChevronDecal(mb: MeshBuilder, fit: CarFit, mainCol: Color4, subCol: Color4) {
        val mat = VertexMaterial(metallic = 0.28f, roughness = 0.22f, emissive = 0.04f, clearCoat = 0.90f)
        for (sign in listOf(-1f, 1f)) {
            val sx = sign * (fit.sideDoorX + 0.036f)
            val y0 = fit.sideDoorY
            // Three forward-swept motorsport chevrons on both flanks
            for (k in 0..2) {
                val zBase = 0.36f - k * 0.34f
                val col = if (k == 0) mainCol else if (k == 1) subCol else Color4.fromHex(0xF3F6FA)
                mb.addExtrudedYZ(
                    polygonYZ = listOf(
                        (y0 - 0.17f) to (zBase - 0.10f),
                        (y0 + 0.00f) to (zBase + 0.14f),
                        (y0 + 0.15f) to (zBase - 0.12f),
                        (y0 + 0.15f) to (zBase - 0.25f),
                        (y0 + 0.00f) to (zBase + 0.00f),
                        (y0 - 0.17f) to (zBase - 0.24f)
                    ),
                    x0 = sx - 0.005f, x1 = sx + 0.005f,
                    color = col, material = mat
                )
            }
        }
    }

    private fun buildCheckerTailDecal(mb: MeshBuilder, fit: CarFit, white: Color4, black: Color4) {
        val mat = VertexMaterial(metallic = 0.10f, roughness = 0.28f, emissive = 0f, clearCoat = 0.85f)
        val cellZ = 0.125f
        val cellY = 0.092f
        for (sign in listOf(-1f, 1f)) {
            val sx = sign * (fit.sideDoorX + 0.036f)
            for (row in 0..2) {
                for (col in 0..4) {
                    val isWhite = (row + col) % 2 == 0
                    val y = fit.sideDoorY - 0.14f + row * cellY
                    val z = -0.05f - col * cellZ
                    mb.addChamferedPrism(
                        Vec3(sx, y, z),
                        0.005f, cellY * 0.48f, cellZ * 0.48f, 0.001f,
                        if (isWhite) white else black, mat
                    )
                }
            }
        }
    }
}
