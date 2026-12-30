package com.example.showroom.engine.race

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.showroom.engine.gl.GlMeshBuffer
import com.example.showroom.engine.gl.ShaderProgram
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-impact, zero-allocation OpenGL ES 2.0 renderer for Combat Road visuals:
 *  - Rotating Blur-style track pickup pods + road halo rings
 *  - Armed spiked Mines with pulsing crimson warning core
 *  - Glossy dark iridescent Oil Slicks (shrink softly as they dry over 16s)
 *  - Homing Energy Bolts & golden Machine Gun bullet tracers
 *  - Expanding semi-transparent purple SHELLSHOCK sphere + glowing shock rings
 *  - Repair aura ring, rival target-lock diamond reticle, explosions, debris shards & smoke/fire puffs
 */
class CombatEffects3D(playerPaintHex: Long) {

    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(9)

    private var pickupRingBuffers: Map<PowerUpType, GlMeshBuffer> = emptyMap()
    private var pickupIconBuffers: Map<PowerUpType, GlMeshBuffer> = emptyMap()
    private var pickupBeaconBuffers: Map<PowerUpType, GlMeshBuffer> = emptyMap()
    private var pickupGlowBuffers: Map<PowerUpType, GlMeshBuffer> = emptyMap()
    private var mineBodyBuffer: GlMeshBuffer? = null
    private var mineBeaconBuffer: GlMeshBuffer? = null
    private var oilSlickBuffer: GlMeshBuffer? = null
    private var boltCoreBuffer: GlMeshBuffer? = null
    private var boltAuraBuffer: GlMeshBuffer? = null
    private var bulletTracerBuffer: GlMeshBuffer? = null
    private var shellshockSphereBuffer: GlMeshBuffer? = null
    private var shellshockRingBuffer: GlMeshBuffer? = null
    private var repairRingBuffer: GlMeshBuffer? = null
    private var lockDiamondBuffer: GlMeshBuffer? = null
    private var expFireBuffer: GlMeshBuffer? = null
    private var expCyanBuffer: GlMeshBuffer? = null
    private var expPurpleBuffer: GlMeshBuffer? = null
    private var expGreenBuffer: GlMeshBuffer? = null
    private var expFlashBuffer: GlMeshBuffer? = null
    private var debrisBuffers: Array<GlMeshBuffer?> = arrayOfNulls(4)
    private var smokeDarkBuffer: GlMeshBuffer? = null
    private var firePuffBuffer: GlMeshBuffer? = null

    private val paintColor = Color4.fromHex(playerPaintHex)

    fun initGl(enableCombatAssets: Boolean = true) {
        if (enableCombatAssets) {
            val rings = HashMap<PowerUpType, GlMeshBuffer>(PowerUpType.entries.size)
            val icons = HashMap<PowerUpType, GlMeshBuffer>(PowerUpType.entries.size)
            val beacons = HashMap<PowerUpType, GlMeshBuffer>(PowerUpType.entries.size)
            val glows = HashMap<PowerUpType, GlMeshBuffer>(PowerUpType.entries.size)
            for (type in PowerUpType.entries) {
                val col = Color4.fromHex(type.colorHex)
                rings[type] = GlMeshBuffer(buildHaloRingMesh(radius = 1.65f, tube = 0.11f, segments = 22, color = col.withAlpha(0.85f), emissive = 2.2f))
                icons[type] = GlMeshBuffer(buildPowerUpIconPanelMesh(type, col))
                beacons[type] = GlMeshBuffer(buildBeaconColumnMesh(radius = 0.48f, height = 3.8f, color = col))
                glows[type] = GlMeshBuffer(buildRoadGlowDiscMesh(radius = 2.45f, color = col))
            }
            pickupRingBuffers = rings
            pickupIconBuffers = icons
            pickupBeaconBuffers = beacons
            pickupGlowBuffers = glows

            mineBodyBuffer = GlMeshBuffer(buildMineBodyMesh())
            mineBeaconBuffer = GlMeshBuffer(buildSphereMesh(radius = 0.16f, latSteps = 6, lonSteps = 10, color = Color4.fromHex(0xFF2200, 0.96f), emissive = 2.8f))
            oilSlickBuffer = GlMeshBuffer(buildOilSlickMesh())
            boltCoreBuffer = GlMeshBuffer(buildSphereMesh(radius = 0.36f, latSteps = 7, lonSteps = 12, color = Color4.fromHex(0xFFE6EE, 0.98f), emissive = 3.0f))
            boltAuraBuffer = GlMeshBuffer(buildSphereMesh(radius = 0.68f, latSteps = 7, lonSteps = 12, color = Color4.fromHex(0xFF2E63, 0.50f), emissive = 2.4f))
            bulletTracerBuffer = GlMeshBuffer(buildBulletTracerMesh())

            // Signature semi-transparent purple SHELLSHOCK sphere + bright neon equator rings
            shellshockSphereBuffer = GlMeshBuffer(
                buildSphereMesh(radius = 1.0f, latSteps = 12, lonSteps = 20, color = Color4.fromHex(0xA855F7, 0.30f), emissive = 1.9f)
            )
            shellshockRingBuffer = GlMeshBuffer(
                buildHaloRingMesh(radius = 1.0f, tube = 0.042f, segments = 28, color = Color4.fromHex(0xE9D5FF, 0.72f), emissive = 2.5f)
            )

            repairRingBuffer = GlMeshBuffer(
                buildHaloRingMesh(radius = 2.4f, tube = 0.12f, segments = 24, color = Color4.fromHex(0x22C55E, 0.78f), emissive = 2.4f)
            )
            lockDiamondBuffer = GlMeshBuffer(
                buildHaloRingMesh(radius = 1.15f, tube = 0.10f, segments = 4, color = Color4.fromHex(0xFACC15, 0.92f), emissive = 2.8f)
            )
            expCyanBuffer = GlMeshBuffer(buildSphereMesh(radius = 1.0f, latSteps = 8, lonSteps = 12, color = Color4.fromHex(0x22D3EE, 0.62f), emissive = 2.6f))
            expPurpleBuffer = GlMeshBuffer(buildSphereMesh(radius = 1.0f, latSteps = 8, lonSteps = 12, color = Color4.fromHex(0xC084FC, 0.62f), emissive = 2.5f))
            expGreenBuffer = GlMeshBuffer(buildSphereMesh(radius = 1.0f, latSteps = 8, lonSteps = 12, color = Color4.fromHex(0x4ADE80, 0.56f), emissive = 2.3f))
        } else {
            pickupRingBuffers = emptyMap()
            pickupIconBuffers = emptyMap()
            pickupBeaconBuffers = emptyMap()
            pickupGlowBuffers = emptyMap()
            mineBodyBuffer = null
            mineBeaconBuffer = null
            oilSlickBuffer = null
            boltCoreBuffer = null
            boltAuraBuffer = null
            bulletTracerBuffer = null
            shellshockSphereBuffer = null
            shellshockRingBuffer = null
            repairRingBuffer = null
            lockDiamondBuffer = null
            expCyanBuffer = null
            expPurpleBuffer = null
            expGreenBuffer = null
        }

        // Crash VFX buffers are always initialized (used by realistic collisions in all modes!)
        expFireBuffer = GlMeshBuffer(buildSphereMesh(radius = 1.0f, latSteps = 8, lonSteps = 12, color = Color4.fromHex(0xFF6B1A, 0.68f), emissive = 2.6f))
        expFlashBuffer = GlMeshBuffer(buildSphereMesh(radius = 1.0f, latSteps = 7, lonSteps = 10, color = Color4.fromHex(0xFFF6D6, 0.76f), emissive = 3.2f))

        debrisBuffers = arrayOf(
            GlMeshBuffer(buildDebrisShardMesh(paintColor, VertexMaterial(0.55f, 0.30f, 0.12f, 0.6f))),
            GlMeshBuffer(buildDebrisShardMesh(Color4.fromHex(0x252830), VertexMaterial(0.25f, 0.55f, 0f, 0.1f))),
            GlMeshBuffer(buildDebrisShardMesh(Color4.fromHex(0xD8E2EC, 0.9f), VertexMaterial(0.85f, 0.18f, 0.2f, 0.8f))),
            GlMeshBuffer(buildDebrisShardMesh(Color4.fromHex(0xFF8C1A), VertexMaterial(0f, 0.2f, 2.5f, 0f)))
        )

        smokeDarkBuffer = GlMeshBuffer(buildSphereMesh(radius = 1.0f, latSteps = 6, lonSteps = 8, color = Color4.fromHex(0x262930, 0.52f), emissive = 0.22f))
        firePuffBuffer = GlMeshBuffer(buildSphereMesh(radius = 1.0f, latSteps = 6, lonSteps = 8, color = Color4.fromHex(0xFF5A00, 0.78f), emissive = 2.8f))
    }

    fun releaseReferences() {
        pickupRingBuffers = emptyMap()
        pickupIconBuffers = emptyMap()
        pickupBeaconBuffers = emptyMap()
        pickupGlowBuffers = emptyMap()
        mineBodyBuffer = null
        mineBeaconBuffer = null
        oilSlickBuffer = null
        boltCoreBuffer = null
        boltAuraBuffer = null
        bulletTracerBuffer = null
        shellshockSphereBuffer = null
        shellshockRingBuffer = null
        repairRingBuffer = null
        lockDiamondBuffer = null
        expFireBuffer = null
        expCyanBuffer = null
        expPurpleBuffer = null
        expGreenBuffer = null
        expFlashBuffer = null
        debrisBuffers = arrayOfNulls(4)
        smokeDarkBuffer = null
        firePuffBuffer = null
    }

    fun draw(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        physics: RacePhysicsEngine,
        camPos: Vec3,
        elapsedTime: Float
    ) {
        val combat = physics.combat
        val isCombat = physics.isCombatMode

        // 1. Opaque solid objects (mines only in Combat Road; tumbling crash debris always!)
        if (isCombat) {
            mineBodyBuffer?.let { mineMesh ->
                for (h in combat.hazards) {
                    if (!h.active || h.kind != HazardKind.MINE) continue
                    if (!isWithinRange(h.position, camPos, 240f)) continue
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, h.position.x, h.position.y, h.position.z)
                    Matrix.rotateM(modelMatrix, 0, elapsedTime * (if (h.armTimer > 0f) 180f else 48f), 0f, 1f, 0f)
                    upload(shader, vpMatrix)
                    mineMesh.draw(shader)
                }
            }
        }

        // Tumbling 3D debris shards (paint, carbon, glass, hot embers)
        for (d in combat.debris) {
            if (!d.active) continue
            val buf = debrisBuffers.getOrNull(d.colorKind) ?: continue
            val lifeFrac = (d.life / d.maxLife).coerceIn(0.2f, 1f)
            val s = d.scale * (0.4f + 0.6f * lifeFrac)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, d.x, d.y, d.z)
            Matrix.rotateM(modelMatrix, 0, d.rx, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, d.ry, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, d.rz, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, s, s, s)
            upload(shader, vpMatrix)
            buf.draw(shader)
        }

        // 2. Translucent & glowing pass (no depth writes so spheres & rings blend crisply!)
        GLES20.glDepthMask(false)

        if (isCombat) {
            // 2a. Oil slick puddles (shrink smoothly as they dry up over 16s!)
            oilSlickBuffer?.let { oilMesh ->
                for (h in combat.hazards) {
                    if (!h.active || h.kind != HazardKind.OIL_SLICK) continue
                    if (!isWithinRange(h.position, camPos, 240f)) continue
                    val dryFrac = (h.lifeTimer / h.maxLife).coerceIn(0f, 1f)
                    val sc = 0.45f + 0.65f * sqrt(dryFrac)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, h.position.x, h.groundY + 0.065f, h.position.z)
                    Matrix.scaleM(modelMatrix, 0, sc, 1f, sc)
                    upload(shader, vpMatrix)
                    oilMesh.draw(shader)
                }
            }

            // 2b. Track pickup holographic ICON panels (billboarded to camera — NO orbs!)
            for (p in combat.pickups) {
                if (p.respawnTimer > 0f) continue
                if (!isWithinRange(p.position, camPos, 320f)) continue
                val ringBuf = pickupRingBuffers[p.type] ?: continue
                val iconBuf = pickupIconBuffers[p.type] ?: continue
                val beaconBuf = pickupBeaconBuffers[p.type]
                val glowBuf = pickupGlowBuffers[p.type]
                val bob = sin(elapsedTime * 3.6f + p.id * 1.1f) * 0.14f
                val pulse = 0.94f + 0.09f * sin(elapsedTime * 5.0f + p.id)
                val ringScale = 0.90f + 0.12f * sin(elapsedTime * 4.8f + p.id)
                val faceYawDeg = Math.toDegrees(
                    atan2((camPos.x - p.position.x).toDouble(), (camPos.z - p.position.z).toDouble())
                ).toFloat()

                // Soft colored light reflection pool on asphalt beneath the icon card
                if (glowBuf != null) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.position.x, p.position.y - 0.98f, p.position.z)
                    upload(shader, vpMatrix)
                    glowBuf.draw(shader)
                }

                // Crisp halo ring on road plane
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.position.x, p.position.y - 0.95f, p.position.z)
                Matrix.scaleM(modelMatrix, 0, ringScale, 1f, ringScale)
                upload(shader, vpMatrix)
                ringBuf.draw(shader)

                // Subtle vertical light beacon so every lane icon reads cleanly from far away
                if (beaconBuf != null) {
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.position.x, p.position.y - 0.95f, p.position.z)
                    upload(shader, vpMatrix)
                    beaconBuf.draw(shader)
                }

                // Camera-facing glowing holographic ICON panel
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.position.x, p.position.y + 0.30f + bob, p.position.z)
                Matrix.rotateM(modelMatrix, 0, faceYawDeg, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, pulse, pulse, 1f)
                upload(shader, vpMatrix)
                iconBuf.draw(shader)
            }

            // 2c. Pulsing mine warning beacons
            mineBeaconBuffer?.let { beacon ->
                val pulse = 0.75f + 0.55f * (0.5f + 0.5f * sin(elapsedTime * 16f))
                for (h in combat.hazards) {
                    if (!h.active || h.kind != HazardKind.MINE) continue
                    if (!isWithinRange(h.position, camPos, 240f)) continue
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, h.position.x, h.position.y + 0.24f, h.position.z)
                    Matrix.scaleM(modelMatrix, 0, pulse, pulse, pulse)
                    upload(shader, vpMatrix)
                    beacon.draw(shader)
                }
            }
        }

        // 2d. Dark rising smoke puffs (standard alpha blend)
        smokeDarkBuffer?.let { smoke ->
            for (s in combat.smokePuffs) {
                if (!s.active || s.isFire) continue
                val t = (s.life / s.maxLife).coerceIn(0.1f, 1f)
                val sc = s.radius * (0.65f + (1f - t) * 0.65f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, s.x, s.y, s.z)
                Matrix.scaleM(modelMatrix, 0, sc, sc, sc)
                upload(shader, vpMatrix)
                smoke.draw(shader)
            }
        }

        if (isCombat) {
            // 2e. Locked-on rival diamond reticle (Machine Gun 100m auto-lock!)
            val lockIdx = combat.events.lockedRivalIndex
            if (lockIdx in physics.rivals.indices && !physics.isCrashing) {
                lockDiamondBuffer?.let { diamond ->
                    val r = physics.rivals[lockIdx]
                    val pulse = 0.85f + 0.22f * sin(elapsedTime * 12f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, r.position.x, r.position.y + 2.35f, r.position.z)
                    Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, elapsedTime * 140f, 0f, 0f, 1f)
                    Matrix.scaleM(modelMatrix, 0, pulse, pulse, pulse)
                    upload(shader, vpMatrix)
                    diamond.draw(shader)
                }
            }

            // 2f. Active semi-transparent PURPLE SHELLSHOCK spheres!
            val swSphere = shellshockSphereBuffer
            val swRing = shellshockRingBuffer
            if (swSphere != null && swRing != null) {
                for (sw in combat.shockwaves) {
                    if (!sw.active) continue
                    val r = sw.radius
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, sw.center.x, sw.center.y, sw.center.z)
                    Matrix.scaleM(modelMatrix, 0, r, r, r)
                    upload(shader, vpMatrix)
                    swSphere.draw(shader)

                    Matrix.rotateM(modelMatrix, 0, elapsedTime * 160f, 0f, 1f, 0f)
                    upload(shader, vpMatrix)
                    swRing.draw(shader)

                    Matrix.rotateM(modelMatrix, 0, 58f, 1f, 0f, 0f)
                    upload(shader, vpMatrix)
                    swRing.draw(shader)
                }
            }
        }

        // 2g. Additive emissive pass: Energy Bolts, Bullet Tracers, Repair Aura, Explosions & Fire puffs
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        if (isCombat && physics.repairAuraTimer > 0f && !physics.isCrashing) {
            repairRingBuffer?.let { ring ->
                val p = physics.renderPosition
                val lift = (1f - (physics.repairAuraTimer / 1.6f).coerceIn(0f, 1f)) * 1.4f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.x, physics.renderGroundY + 0.15f + lift, p.z)
                Matrix.scaleM(modelMatrix, 0, 1.0f + lift * 0.15f, 1f, 1.0f + lift * 0.15f)
                upload(shader, vpMatrix)
                ring.draw(shader)
            }
        }

        if (isCombat) for (pr in combat.projectiles) {
            if (!pr.active) continue
            if (pr.kind == ProjectileKind.ENERGY_BOLT) {
                val auraSc = 0.85f + 0.30f * sin(elapsedTime * 28f + pr.id)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pr.position.x, pr.position.y, pr.position.z)
                Matrix.scaleM(modelMatrix, 0, auraSc, auraSc, auraSc)
                upload(shader, vpMatrix)
                boltAuraBuffer?.draw(shader)
                boltCoreBuffer?.draw(shader)
            } else {
                val yaw = Math.toDegrees(atan2(pr.velX.toDouble(), pr.velZ.toDouble())).toFloat()
                val horiz = sqrt(pr.velX * pr.velX + pr.velZ * pr.velZ).coerceAtLeast(0.1f)
                val pitch = -Math.toDegrees(atan2(pr.velY.toDouble(), horiz.toDouble())).toFloat()
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pr.position.x, pr.position.y, pr.position.z)
                Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
                upload(shader, vpMatrix)
                bulletTracerBuffer?.draw(shader)
            }
        }

        for (e in combat.explosions) {
            if (!e.active) continue
            val buf = when (e.kind) {
                ExplosionKind.FIREBALL -> expFireBuffer
                ExplosionKind.CYAN_ENERGY -> expCyanBuffer
                ExplosionKind.PURPLE_DISARM -> expPurpleBuffer
                ExplosionKind.REPAIR_GREEN -> expGreenBuffer
                ExplosionKind.IMPACT_FLASH -> expFlashBuffer
            } ?: continue
            val r = e.radius
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, e.position.x, e.position.y, e.position.z)
            Matrix.scaleM(modelMatrix, 0, r, r * 0.85f, r)
            upload(shader, vpMatrix)
            buf.draw(shader)

            // Inner white-hot flash core during first half of explosion
            if (e.life > e.maxLife * 0.45f) {
                val coreR = r * 0.52f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, e.position.x, e.position.y, e.position.z)
                Matrix.scaleM(modelMatrix, 0, coreR, coreR, coreR)
                upload(shader, vpMatrix)
                expFlashBuffer?.draw(shader)
            }
        }

        firePuffBuffer?.let { fire ->
            for (s in combat.smokePuffs) {
                if (!s.active || !s.isFire) continue
                val t = (s.life / s.maxLife).coerceIn(0.1f, 1f)
                val sc = s.radius * t * 1.15f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, s.x, s.y, s.z)
                Matrix.scaleM(modelMatrix, 0, sc, sc, sc)
                upload(shader, vpMatrix)
                fire.draw(shader)
            }
        }

        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    private fun isWithinRange(pos: Vec3, camPos: Vec3, maxDist: Float): Boolean {
        val dx = pos.x - camPos.x
        val dz = pos.z - camPos.z
        return dx * dx + dz * dz <= maxDist * maxDist
    }

    private fun upload(shader: ShaderProgram, vpMatrix: FloatArray) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        normalMatrix[0] = modelMatrix[0]; normalMatrix[1] = modelMatrix[1]; normalMatrix[2] = modelMatrix[2]
        normalMatrix[3] = modelMatrix[4]; normalMatrix[4] = modelMatrix[5]; normalMatrix[5] = modelMatrix[6]
        normalMatrix[6] = modelMatrix[8]; normalMatrix[7] = modelMatrix[9]; normalMatrix[8] = modelMatrix[10]
        GLES20.glUniformMatrix3fv(shader.uNormalMatrix, 1, false, normalMatrix, 0)
    }

    // --- Procedural Mesh Builders ---

    private fun buildPowerUpIconPanelMesh(type: PowerUpType, color: Color4) = MeshBuilder().apply {
        val backingMat = VertexMaterial(0f, 0.15f, emissive = 1.65f, clearCoat = 0.2f)
        val frameMat = VertexMaterial(0f, 0.10f, emissive = 2.85f, clearCoat = 0f)
        val glyphMat = VertexMaterial(0f, 0.10f, emissive = 3.25f, clearCoat = 0f)
        val white = Color4.fromHex(0xFFFFFF, 0.98f)
        val frameCol = color.brighten(1.35f).withAlpha(0.95f)
        val bgCol = color.withAlpha(0.30f)

        val hs = 0.72f
        val cut = 0.18f
        // Octagonal rounded-bevel translucent glass backing card (double-sided)
        val cardCenter = Vec3(0f, 0f, 0f)
        val outer = listOf(
            Vec3(-hs + cut, hs, 0f),
            Vec3(hs - cut, hs, 0f),
            Vec3(hs, hs - cut, 0f),
            Vec3(hs, -hs + cut, 0f),
            Vec3(hs - cut, -hs, 0f),
            Vec3(-hs + cut, -hs, 0f),
            Vec3(-hs, -hs + cut, 0f),
            Vec3(-hs, hs - cut, 0f)
        )
        for (i in outer.indices) {
            val j = (i + 1) % outer.size
            addTri(cardCenter, outer[i], outer[j], bgCol, backingMat)
            addTri(cardCenter, outer[j], outer[i], bgCol, backingMat)
            // Crisp neon glowing outer frame border
            addStrut(outer[i], outer[j], radius = 0.052f, sides = 4, color = frameCol, material = frameMat)
        }

        // Bold front-and-back white/neon icon glyph so every track pickup is instantly recognizable!
        val zOffsets = floatArrayOf(0.055f, -0.055f)
        for (zf in zOffsets) {
            when (type) {
                PowerUpType.NITRO -> {
                    // Iconic Blur double upward chevron / nitro boost arrows
                    addStrut(Vec3(-0.34f, -0.26f, zf), Vec3(0f, 0.12f, zf), 0.068f, 4, white, glyphMat)
                    addStrut(Vec3(0f, 0.12f, zf), Vec3(0.34f, -0.26f, zf), 0.068f, 4, white, glyphMat)
                    addStrut(Vec3(-0.28f, 0.04f, zf), Vec3(0f, 0.38f, zf), 0.062f, 4, white, glyphMat)
                    addStrut(Vec3(0f, 0.38f, zf), Vec3(0.28f, 0.04f, zf), 0.062f, 4, white, glyphMat)
                    addStrut(Vec3(-0.26f, -0.34f, zf), Vec3(0.26f, -0.34f, zf), 0.045f, 4, frameCol, frameMat)
                }
                PowerUpType.MINE -> {
                    // Spiked radial naval/road mine icon
                    for (i in 0 until 8) {
                        val a = i * (PI.toFloat() / 4f)
                        addStrut(
                            Vec3(cos(a) * 0.14f, sin(a) * 0.14f, zf),
                            Vec3(cos(a) * 0.44f, sin(a) * 0.44f, zf),
                            0.048f, 4, white, glyphMat
                        )
                    }
                    addPolygonDisc(Vec3(0f, 0f, zf), 0.25f, 10, white, glyphMat)
                }
                PowerUpType.OIL_SLICK -> {
                    // Bold droplet silhouette
                    addTri(Vec3(0f, 0.46f, zf), Vec3(-0.30f, -0.02f, zf), Vec3(0.30f, -0.02f, zf), white, glyphMat)
                    addTri(Vec3(0f, 0.46f, zf), Vec3(0.30f, -0.02f, zf), Vec3(-0.30f, -0.02f, zf), white, glyphMat)
                    addPolygonDisc(Vec3(0f, -0.10f, zf), 0.30f, 10, white, glyphMat)
                }
                PowerUpType.ENERGY_BOLT -> {
                    // Aggressive zig-zag lightning bolt
                    addStrut(Vec3(0.14f, 0.46f, zf), Vec3(-0.22f, 0.02f, zf), 0.072f, 4, white, glyphMat)
                    addStrut(Vec3(-0.22f, 0.02f, zf), Vec3(0.16f, 0.02f, zf), 0.068f, 4, white, glyphMat)
                    addStrut(Vec3(0.16f, 0.02f, zf), Vec3(-0.18f, -0.46f, zf), 0.072f, 4, white, glyphMat)
                }
                PowerUpType.REPAIR -> {
                    // Crisp medical/repair cross
                    addStrut(Vec3(0f, -0.40f, zf), Vec3(0f, 0.40f, zf), 0.125f, 4, white, glyphMat)
                    addStrut(Vec3(-0.40f, 0f, zf), Vec3(0.40f, 0f, zf), 0.125f, 4, white, glyphMat)
                }
                PowerUpType.MACHINE_GUN -> {
                    // Triple vertical rounds
                    for (bx in floatArrayOf(-0.28f, 0f, 0.28f)) {
                        addStrut(Vec3(bx, -0.34f, zf), Vec3(bx, 0.18f, zf), 0.075f, 5, white, glyphMat)
                        addStrut(Vec3(bx, 0.18f, zf), Vec3(bx, 0.38f, zf), 0.045f, 4, frameCol, frameMat)
                    }
                }
                PowerUpType.SHELLSHOCK -> {
                    // Concentric sonic rings + bright core
                    addFlatRing(Vec3(0f, 0f, zf), 0.38f, 0.46f, 14, white, glyphMat)
                    addFlatRing(Vec3(0f, 0f, zf), 0.21f, 0.28f, 12, Color4.fromHex(0xE9D5FF, 0.96f), frameMat)
                    addPolygonDisc(Vec3(0f, 0f, zf), 0.11f, 8, white, glyphMat)
                }
            }
        }
    }.build()

    private fun MeshBuilder.addPolygonDisc(center: Vec3, radius: Float, sides: Int, color: Color4, mat: VertexMaterial) {
        for (i in 0 until sides) {
            val a0 = i * (PI.toFloat() * 2f / sides)
            val a1 = (i + 1) * (PI.toFloat() * 2f / sides)
            val p0 = Vec3(center.x + cos(a0) * radius, center.y + sin(a0) * radius, center.z)
            val p1 = Vec3(center.x + cos(a1) * radius, center.y + sin(a1) * radius, center.z)
            addTri(center, p0, p1, color, mat)
            addTri(center, p1, p0, color, mat)
        }
    }

    private fun MeshBuilder.addFlatRing(center: Vec3, innerR: Float, outerR: Float, sides: Int, color: Color4, mat: VertexMaterial) {
        for (i in 0 until sides) {
            val a0 = i * (PI.toFloat() * 2f / sides)
            val a1 = (i + 1) * (PI.toFloat() * 2f / sides)
            val p0 = Vec3(center.x + cos(a0) * innerR, center.y + sin(a0) * innerR, center.z)
            val p1 = Vec3(center.x + cos(a0) * outerR, center.y + sin(a0) * outerR, center.z)
            val p2 = Vec3(center.x + cos(a1) * outerR, center.y + sin(a1) * outerR, center.z)
            val p3 = Vec3(center.x + cos(a1) * innerR, center.y + sin(a1) * innerR, center.z)
            addDoubleSidedQuad(p0, p1, p2, p3, color, mat)
        }
    }

    private fun buildBeaconColumnMesh(radius: Float, height: Float, color: Color4) = MeshBuilder().apply {
        val mat = VertexMaterial(0f, 0.1f, emissive = 2.1f, clearCoat = 0f)
        val sides = 6
        val botCol = color.withAlpha(0.24f)
        val topCol = color.withAlpha(0.0f)
        for (i in 0 until sides) {
            val a0 = i * (PI.toFloat() * 2f / sides)
            val a1 = (i + 1) * (PI.toFloat() * 2f / sides)
            val x0 = cos(a0) * radius; val z0 = sin(a0) * radius
            val x1 = cos(a1) * radius; val z1 = sin(a1) * radius
            val p0 = Vec3(x0, 0f, z0)
            val p1 = Vec3(x1, 0f, z1)
            val p2 = Vec3(x1 * 0.55f, height, z1 * 0.55f)
            val p3 = Vec3(x0 * 0.55f, height, z0 * 0.55f)
            // Tapered translucent energy pillar fading smoothly upward
            addTri(p0, p1, p2, botCol, mat)
            addTri(p0, p2, p3, topCol, mat)
            addTri(p0, p2, p1, botCol, mat)
            addTri(p0, p3, p2, topCol, mat)
        }
    }.build()

    private fun buildRoadGlowDiscMesh(radius: Float, color: Color4) = MeshBuilder().apply {
        val mat = VertexMaterial(0f, 0.2f, emissive = 2.0f, clearCoat = 0f)
        val n = 16
        val center = Vec3(0f, 0.02f, 0f)
        val innerCol = color.withAlpha(0.32f)
        val outerCol = color.withAlpha(0.0f)
        for (i in 0 until n) {
            val a0 = i * (PI.toFloat() * 2f / n)
            val a1 = (i + 1) * (PI.toFloat() * 2f / n)
            val p0 = Vec3(cos(a0) * radius, 0.01f, sin(a0) * radius)
            val p1 = Vec3(cos(a1) * radius, 0.01f, sin(a1) * radius)
            addTri(center, p1, p0, innerCol, mat)
            addTri(center, p0, p1, outerCol, mat)
        }
    }.build()

    private fun buildHaloRingMesh(radius: Float, tube: Float, segments: Int, color: Color4, emissive: Float) = MeshBuilder().apply {
        val mat = VertexMaterial(0f, 0.2f, emissive = emissive, clearCoat = 0f)
        val innerR = (radius - tube).coerceAtLeast(0.05f)
        val outerR = radius + tube
        for (i in 0 until segments) {
            val a0 = i * (PI.toFloat() * 2f / segments)
            val a1 = (i + 1) * (PI.toFloat() * 2f / segments)
            val p0 = Vec3(cos(a0) * innerR, 0f, sin(a0) * innerR)
            val p1 = Vec3(cos(a0) * outerR, 0f, sin(a0) * outerR)
            val p2 = Vec3(cos(a1) * outerR, 0f, sin(a1) * outerR)
            val p3 = Vec3(cos(a1) * innerR, 0f, sin(a1) * innerR)
            addDoubleSidedQuad(p0, p1, p2, p3, color, mat)
        }
    }.build()

    private fun buildMineBodyMesh() = MeshBuilder().apply {
        val metal = Color4.fromHex(0x2F333B)
        val orange = Color4.fromHex(0xFF6B1A)
        val metalMat = VertexMaterial(0.85f, 0.30f, 0f, 0.4f)
        val ringMat = VertexMaterial(0f, 0.2f, 1.9f, 0f)
        val n = 10
        val bot = List(n) { i ->
            val a = i * (PI.toFloat() * 2f / n)
            Vec3(cos(a) * 0.72f, 0f, sin(a) * 0.72f)
        }
        val top = List(n) { i ->
            val a = i * (PI.toFloat() * 2f / n)
            Vec3(cos(a) * 0.56f, 0.24f, sin(a) * 0.56f)
        }
        addLoft(listOf(bot, top), metal, metalMat, closedRing = true, capStart = true, capEnd = true)
        // Outer glowing orange warning band + 4 metallic spikes
        for (i in 0 until 4) {
            val a = i * (PI.toFloat() * 0.5f)
            val sx = cos(a) * 0.54f
            val sz = sin(a) * 0.54f
            addStrut(Vec3(sx, 0.14f, sz), Vec3(sx * 1.45f, 0.30f, sz * 1.45f), radius = 0.05f, sides = 4, color = orange, material = ringMat)
        }
    }.build()

    private fun buildOilSlickMesh() = MeshBuilder().apply {
        val centerCol = Color4.fromHex(0x0D1114, 0.88f)
        val rimCol = Color4.fromHex(0x2B3A2C, 0.72f)
        val oilMat = VertexMaterial(metallic = 0.0f, roughness = 0.12f, emissive = 0.22f, clearCoat = 1.0f)
        val n = 14
        val c = Vec3(0f, 0.02f, 0f)
        val ring = List(n) { i ->
            val a = i * (PI.toFloat() * 2f / n)
            val wobble = 2.75f + 0.55f * sin(a * 3f) + 0.30f * cos(a * 5f)
            Vec3(cos(a) * wobble, 0.01f, sin(a) * (wobble * 1.25f))
        }
        for (i in 0 until n) {
            val j = (i + 1) % n
            addTri(c, ring[j], ring[i], if (i % 3 == 0) rimCol else centerCol, oilMat)
        }
    }.build()

    private fun buildBulletTracerMesh() = MeshBuilder().apply {
        val tip = Color4.fromHex(0xFFFBE0)
        val tail = Color4.fromHex(0xFACC15, 0.75f)
        val mat = VertexMaterial(0f, 0.1f, emissive = 3.2f, clearCoat = 0f)
        addStrut(Vec3(0f, 0f, 0.95f), Vec3(0f, 0f, -1.65f), radius = 0.075f, sides = 5, color = tip, material = mat)
        addStrut(Vec3(0f, 0f, 0.15f), Vec3(0f, 0f, -2.1f), radius = 0.04f, sides = 5, color = tail, material = mat)
    }.build()

    private fun buildDebrisShardMesh(color: Color4, material: VertexMaterial) = MeshBuilder().apply {
        val p0 = Vec3(-0.22f, -0.04f, -0.18f)
        val p1 = Vec3(0.24f, 0.02f, -0.10f)
        val p2 = Vec3(0.14f, 0.05f, 0.22f)
        val p3 = Vec3(-0.12f, -0.02f, 0.16f)
        addDoubleSidedQuad(p0, p1, p2, p3, color, material)
    }.build()

    private fun buildSphereMesh(
        radius: Float,
        latSteps: Int,
        lonSteps: Int,
        color: Color4,
        emissive: Float
    ) = MeshBuilder().apply {
        val mat = VertexMaterial(metallic = 0f, roughness = 0.2f, emissive = emissive, clearCoat = 0f)
        val rings = ArrayList<List<Vec3>>(latSteps + 1)
        for (i in 0..latSteps) {
            val phi = PI.toFloat() * (i.toFloat() / latSteps) - (PI.toFloat() * 0.5f)
            val y = sin(phi) * radius
            val r = cos(phi) * radius
            val safeR = r.coerceAtLeast(0.004f)
            rings.add(
                List(lonSteps) { j ->
                    val theta = j * (PI.toFloat() * 2f / lonSteps)
                    Vec3(cos(theta) * safeR, y, sin(theta) * safeR)
                }
            )
        }
        addLoft(rings, color, mat, closedRing = true, capStart = false, capEnd = false)
    }.build()
}
