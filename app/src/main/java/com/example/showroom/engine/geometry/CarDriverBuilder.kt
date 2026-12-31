package com.example.showroom.engine.geometry

import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.MeshData
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Builds an organically sculpted seated vintage racing driver using smooth lofted cross-sections
 * (zero blocky/LEGO cubes!) sized precisely for the BMV 507 Roadster left cockpit seat (+X = +0.30).
 * Rendered only during active races (hidden in the Showroom turntable).
 */
object CarDriverBuilder {

    fun buildBmv507Driver(): MeshData {
        val mb = MeshBuilder()

        val suitMain = Color4.fromHex(0x1D2532)     // Tailored dark navy motorsport jacket
        val suitShade = Color4.fromHex(0x151B24)
        val suitMat = VertexMaterial(metallic = 0.04f, roughness = 0.78f, emissive = 0f, clearCoat = 0.05f)
        val gloveLeather = Color4.fromHex(0x5C341E) // Saddle brown driving gloves
        val skinCol = Color4.fromHex(0xD8A887)
        val skinMat = VertexMaterial(metallic = 0.0f, roughness = 0.65f, emissive = 0f, clearCoat = 0.0f)
        val helmetShell = Color4.fromHex(0xEFECE4)  // Classic ivory lacquer helmet
        val helmetStripe = Color4.fromHex(0xC62828) // Heritage crimson center stripe
        val helmetMat = VertexMaterial(metallic = 0.14f, roughness = 0.18f, emissive = 0f, clearCoat = 0.92f)
        val visorGlass = Color4.fromHex(0x1A2634, 0.96f)
        val visorMat = VertexMaterial(metallic = 0.55f, roughness = 0.08f, emissive = 0f, clearCoat = 1.0f)
        val chrome = Color4.fromHex(0xD9E1EA)
        val trimBlack = Color4.fromHex(0x0E1117)

        val seatX = 0.30f
        val hipZ = -0.06f

        // 1. Organic lofted torso & rounded shoulders (reclined naturally back against seat at -0.18 rad)
        val torsoRings = ArrayList<List<Vec3>>()
        val segs = 14
        data class Slice(val y: Float, val z: Float, val rx: Float, val rz: Float)
        val slices = listOf(
            Slice(0.57f, hipZ + 0.02f, 0.135f, 0.095f),
            Slice(0.64f, hipZ - 0.01f, 0.148f, 0.102f),
            Slice(0.73f, hipZ - 0.04f, 0.168f, 0.110f),
            Slice(0.81f, hipZ - 0.07f, 0.188f, 0.106f), // Broad curved chest
            Slice(0.87f, hipZ - 0.09f, 0.172f, 0.088f), // Rounded sloped shoulders
            Slice(0.90f, hipZ - 0.10f, 0.082f, 0.068f)  // Jacket collar base
        )
        for (sl in slices) {
            val ring = ArrayList<Vec3>(segs)
            for (i in 0 until segs) {
                val a = (i.toFloat() / segs) * (PI * 2.0).toFloat()
                val px = seatX + cos(a) * sl.rx
                // Subtle natural chest forward curve
                val zCurve = sin(a) * sl.rz + (if (sin(a) > 0f) sin(a) * 0.014f else 0f)
                ring.add(Vec3(px, sl.y, sl.z + zCurve))
            }
            torsoRings.add(ring)
        }
        mb.addLoft(torsoRings, suitMain, suitMat, closedRing = true, capStart = true, capEnd = true)

        // Subtle racing collar + V-neck scarf/lapel accent
        addSmoothTube(
            mb = mb,
            points = listOf(
                Vec3(seatX - 0.062f, 0.905f, hipZ - 0.07f),
                Vec3(seatX, 0.892f, hipZ - 0.032f),
                Vec3(seatX + 0.062f, 0.905f, hipZ - 0.07f)
            ),
            radii = listOf(0.018f, 0.022f, 0.018f),
            segments = 8,
            color = suitShade,
            material = suitMat
        )

        // Subtle diagonal shoulder harness straps
        for (s in listOf(-1f, 1f)) {
            addSmoothTube(
                mb = mb,
                points = listOf(
                    Vec3(seatX + s * 0.088f, 0.885f, hipZ - 0.145f),
                    Vec3(seatX + s * 0.086f, 0.865f, hipZ - 0.015f),
                    Vec3(seatX + s * 0.060f, 0.72f, hipZ + 0.048f)
                ),
                radii = listOf(0.015f, 0.015f, 0.014f),
                segments = 6,
                color = trimBlack,
                material = VertexMaterial.MATTE_RUBBER
            )
        }

        // 2. Smooth organic neck
        val headCenter = Vec3(seatX, 1.015f, hipZ - 0.105f)
        addSmoothTube(
            mb = mb,
            points = listOf(
                Vec3(seatX, 0.885f, hipZ - 0.095f),
                Vec3(seatX, 0.945f, hipZ - 0.102f)
            ),
            radii = listOf(0.056f, 0.052f),
            segments = 12,
            color = skinCol,
            material = skinMat
        )

        // 3. Sculpted lower face (smooth tapered jawline & chin visible below classic open-face helmet)
        val faceRings = ArrayList<List<Vec3>>()
        val faceSlices = listOf(
            Triple(-0.088f, 0.048f, 0.060f),
            Triple(-0.055f, 0.068f, 0.076f),
            Triple(-0.018f, 0.078f, 0.084f),
            Triple(0.022f, 0.076f, 0.082f)
        )
        for ((dy, rx, rz) in faceSlices) {
            val ring = ArrayList<Vec3>(12)
            for (i in 0 until 12) {
                val a = (i.toFloat() / 12f) * (PI * 2.0).toFloat()
                ring.add(Vec3(headCenter.x + cos(a) * rx, headCenter.y + dy, headCenter.z + sin(a) * rz))
            }
            faceRings.add(ring)
        }
        mb.addLoft(faceRings, skinCol, skinMat, closedRing = true, capStart = true, capEnd = true)

        // 4. High-detail smooth ovoid classic motorsport helmet dome (16x10 sphere-loft, zero sharp corners!)
        val hSegs = 16
        val hRings = ArrayList<List<Vec3>>()
        val latAngles = floatArrayOf(-0.42f, -0.18f, 0.08f, 0.36f, 0.64f, 0.92f, 1.18f, 1.40f)
        for (lat in latAngles) {
            val cLat = cos(lat)
            val sLat = sin(lat)
            val ring = ArrayList<Vec3>(hSegs)
            for (i in 0 until hSegs) {
                val a = (i.toFloat() / hSegs) * (PI * 2.0).toFloat()
                val rx = 0.098f * cLat
                val rz = 0.112f * cLat
                // Open-face front cut sits higher on the +Z forehead side so face & goggles read cleanly
                val zNorm = sin(a)
                val yLift = if (lat < 0.1f && zNorm > 0.25f) zNorm * 0.042f else 0f
                val zOffset = if (lat < 0.0f && zNorm > 0.2f) -0.018f else 0f
                ring.add(
                    Vec3(
                        headCenter.x + cos(a) * rx,
                        headCenter.y + 0.012f + sLat * 0.106f + yLift,
                        headCenter.z - 0.006f + sin(a) * rz + zOffset
                    )
                )
            }
            hRings.add(ring)
        }
        mb.addLoft(hRings, helmetShell, helmetMat, closedRing = true, capStart = true, capEnd = true)

        // Helmet crimson center stripe arching front-to-back
        val stripePts = ArrayList<Vec3>()
        for (k in 0..6) {
            val t = k / 6f
            val ang = (-0.28f + t * 2.15f)
            stripePts.add(
                Vec3(
                    headCenter.x,
                    headCenter.y + 0.018f + sin(ang) * 0.111f,
                    headCenter.z - 0.006f + cos(ang) * 0.116f
                )
            )
        }
        addSmoothTube(mb, stripePts, List(stripePts.size) { 0.014f }, 6, helmetStripe, helmetMat)

        // Vintage smoked wrap-around racing goggles with chrome bridge & black strap
        for (side in listOf(-1f, 1f)) {
            val eyeC = Vec3(headCenter.x + side * 0.036f, headCenter.y + 0.016f, headCenter.z + 0.095f)
            mb.addStrut(eyeC - Vec3(0f, 0f, 0.014f), eyeC + Vec3(0f, 0f, 0.008f), 0.025f, 12, chrome, VertexMaterial.CHROME)
            mb.addStrut(eyeC - Vec3(0f, 0f, 0.006f), eyeC + Vec3(0f, 0f, 0.011f), 0.020f, 12, visorGlass, visorMat)
        }
        mb.addStrut(
            Vec3(headCenter.x - 0.014f, headCenter.y + 0.016f, headCenter.z + 0.098f),
            Vec3(headCenter.x + 0.014f, headCenter.y + 0.016f, headCenter.z + 0.098f),
            0.006f, 6, chrome, VertexMaterial.CHROME
        )
        // Goggle strap wrapping sides back onto helmet
        val strapPts = listOf(
            Vec3(headCenter.x - 0.062f, headCenter.y + 0.016f, headCenter.z + 0.088f),
            Vec3(headCenter.x - 0.101f, headCenter.y + 0.016f, headCenter.z + 0.012f),
            Vec3(headCenter.x - 0.092f, headCenter.y + 0.014f, headCenter.z - 0.072f),
            Vec3(headCenter.x, headCenter.y + 0.012f, headCenter.z - 0.118f),
            Vec3(headCenter.x + 0.092f, headCenter.y + 0.014f, headCenter.z - 0.072f),
            Vec3(headCenter.x + 0.101f, headCenter.y + 0.016f, headCenter.z + 0.012f),
            Vec3(headCenter.x + 0.062f, headCenter.y + 0.016f, headCenter.z + 0.088f)
        )
        addSmoothTube(mb, strapPts, List(strapPts.size) { 0.009f }, 6, trimBlack, VertexMaterial.MATTE_RUBBER)

        // 5. Smoothly bent upper arms, elbows, forearms & rounded leather driving gloves gripping the steering wheel!
        // Steering wheel center is at (0.30, 0.775, 0.16), radius 0.140
        for (side in listOf(-1f, 1f)) {
            val shoulder = Vec3(seatX + side * 0.172f, 0.842f, hipZ - 0.082f)
            val midUpper = Vec3(seatX + side * 0.198f, 0.778f, hipZ + 0.008f)
            val elbow = Vec3(seatX + side * 0.192f, 0.732f, hipZ + 0.086f)
            val wrist = Vec3(seatX + side * 0.156f, 0.768f, 0.125f)
            val handGrip = Vec3(seatX + side * 0.136f, 0.782f, 0.160f)

            addSmoothTube(
                mb = mb,
                points = listOf(shoulder, midUpper, elbow, wrist),
                radii = listOf(0.056f, 0.048f, 0.042f, 0.032f),
                segments = 10,
                color = suitMain,
                material = suitMat
            )
            // Sculpted rounded glove wrapping the wheel rim
            addSmoothTube(
                mb = mb,
                points = listOf(wrist, handGrip, handGrip + Vec3(-side * 0.010f, 0.016f, 0.014f)),
                radii = listOf(0.031f, 0.034f, 0.024f),
                segments = 10,
                color = gloveLeather,
                material = VertexMaterial.MATTE_RUBBER
            )
        }

        // 6. Sculpted bent thighs tucked neatly into cockpit footwell
        for (side in listOf(-1f, 1f)) {
            addSmoothTube(
                mb = mb,
                points = listOf(
                    Vec3(seatX + side * 0.082f, 0.575f, hipZ + 0.03f),
                    Vec3(seatX + side * 0.088f, 0.588f, 0.14f),
                    Vec3(seatX + side * 0.082f, 0.525f, 0.30f)
                ),
                radii = listOf(0.068f, 0.060f, 0.048f),
                segments = 8,
                color = suitShade,
                material = suitMat
            )
        }

        return mb.build()
    }

    private fun addSmoothTube(
        mb: MeshBuilder,
        points: List<Vec3>,
        radii: List<Float>,
        segments: Int,
        color: Color4,
        material: VertexMaterial
    ) {
        if (points.size < 2) return
        val rings = ArrayList<List<Vec3>>(points.size)
        for (i in points.indices) {
            val prev = if (i > 0) points[i - 1] else points[i]
            val next = if (i < points.lastIndex) points[i + 1] else points[i]
            val tangent = (next - prev).normalized()
            val ref = if (kotlin.math.abs(tangent.y) < 0.9f) Vec3(0f, 1f, 0f) else Vec3(1f, 0f, 0f)
            val right = tangent.cross(ref).normalized()
            val up = right.cross(tangent).normalized()
            val r = radii.getOrElse(i) { radii.last() }
            val ring = ArrayList<Vec3>(segments)
            for (s in 0 until segments) {
                val a = (s.toFloat() / segments) * (PI * 2.0).toFloat()
                ring.add(points[i] + right * (cos(a) * r) + up * (sin(a) * r))
            }
            rings.add(ring)
        }
        mb.addLoft(rings, color, material, closedRing = true, capStart = true, capEnd = true)
    }
}
