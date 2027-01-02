package com.example.showroom.engine.race

import android.opengl.GLES20
import android.opengl.Matrix
import com.example.showroom.engine.gl.GlMeshBuffer
import com.example.showroom.engine.gl.ShaderProgram
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * AAA procedural volumetric Combat Road VFX renderer (zero primitive spheres, cones, cylinders,
 * discs, or boxy rods!). Every power-up, explosion, oil puddle, shockwave, tracer, pickup halo,
 * and smoke plume is rendered via smooth multi-octave FBM & SDF GLSL shaders (uVfxMode 1..10).
 */
class CombatEffects3D(playerPaintHex: Long) {

    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(9)

    private var billboardQuadBuffer: GlMeshBuffer? = null
    private var groundQuadBuffer: GlMeshBuffer? = null
    private var pickupGlyphBuffers: Map<PowerUpType, GlMeshBuffer> = emptyMap()
    private var pickupRimBuffers: Map<PowerUpType, GlMeshBuffer> = emptyMap()
    private var pickupTextures: Map<PowerUpType, Int> = emptyMap()
    private var debrisBuffers: Array<GlMeshBuffer?> = arrayOfNulls(4)

    companion object {
        private const val ICON_TEX_SIZE = 128
        @Volatile
        var iconRgbaLoader: ((PowerUpType) -> ByteArray?)? = null

        fun iconRawName(type: PowerUpType): String = when (type) {
            PowerUpType.MINE -> "pu_mine"
            PowerUpType.ENERGY_BOLT -> "pu_shunt"
            PowerUpType.NITRO -> "pu_nitro"
            PowerUpType.SHELLSHOCK -> "pu_shock"
            PowerUpType.MACHINE_GUN -> "pu_bolt"
            PowerUpType.REPAIR -> "pu_repair"
            PowerUpType.OIL_SLICK -> "pu_oil"
        }
    }

    private val paintColor = Color4.fromHex(playerPaintHex)
    private val cachedPickupColors: Map<PowerUpType, Color4> =
        PowerUpType.entries.associateWith { Color4.fromHex(it.colorHex) }

    // Precomputed billboard basis vectors (zero per-frame allocations)
    private var rightX = 1f
    private var rightY = 0f
    private var rightZ = 0f
    private var upX = 0f
    private var upY = 1f
    private var upZ = 0f
    private var fwdX = 0f
    private var fwdY = 0f
    private var fwdZ = 1f

    fun initGl(enableCombatAssets: Boolean = true) {
        // Tiny reusable UV-mapped [-1..+1] quads driving ALL volumetric shader VFX
        billboardQuadBuffer = GlMeshBuffer(buildBillboardQuadMesh())
        groundQuadBuffer = GlMeshBuffer(buildGroundQuadMesh())

        if (enableCombatAssets) {
            val glyphs = HashMap<PowerUpType, GlMeshBuffer>(PowerUpType.entries.size)
            val rims = HashMap<PowerUpType, GlMeshBuffer>(PowerUpType.entries.size)
            val texMap = HashMap<PowerUpType, Int>(PowerUpType.entries.size)
            val expectedBytes = ICON_TEX_SIZE * ICON_TEX_SIZE * 4
            for (type in PowerUpType.entries) {
                val col = Color4.fromHex(type.colorHex)
                rims[type] = GlMeshBuffer(buildPickupSlabRimMesh(col))
                val rawBytes = try {
                    iconRgbaLoader?.invoke(type)
                        ?: CombatEffects3D::class.java.getResourceAsStream("/${iconRawName(type)}.rgba")?.use { it.readBytes() }
                } catch (_: Throwable) {
                    null
                }
                if (rawBytes != null && rawBytes.size == expectedBytes) {
                    val texId = uploadRgbaTexture(rawBytes, ICON_TEX_SIZE, ICON_TEX_SIZE)
                    if (texId != 0) texMap[type] = texId
                } else {
                    glyphs[type] = GlMeshBuffer(buildPickupGlyphMesh(type, col))
                }
            }
            pickupTextures = texMap
            pickupGlyphBuffers = glyphs
            pickupRimBuffers = rims
        } else {
            pickupTextures = emptyMap()
            pickupGlyphBuffers = emptyMap()
            pickupRimBuffers = emptyMap()
        }

        // Real painted car body / carbon / glass / hot ember debris shards for crashes
        debrisBuffers = arrayOf(
            GlMeshBuffer(buildDebrisShardMesh(paintColor, VertexMaterial(0.55f, 0.30f, 0.12f, 0.6f))),
            GlMeshBuffer(buildDebrisShardMesh(Color4.fromHex(0x252830), VertexMaterial(0.25f, 0.55f, 0f, 0.1f))),
            GlMeshBuffer(buildDebrisShardMesh(Color4.fromHex(0xD8E2EC, 0.9f), VertexMaterial(0.85f, 0.18f, 0.2f, 0.8f))),
            GlMeshBuffer(buildDebrisShardMesh(Color4.fromHex(0xFF8C1A), VertexMaterial(0f, 0.2f, 2.5f, 0f)))
        )
    }

    fun dispose() {
        billboardQuadBuffer?.release()
        groundQuadBuffer?.release()
        pickupGlyphBuffers.values.forEach { it.release() }
        pickupRimBuffers.values.forEach { it.release() }
        if (pickupTextures.isNotEmpty()) {
            val ids = pickupTextures.values.toIntArray()
            GLES20.glDeleteTextures(ids.size, ids, 0)
        }
        for (i in debrisBuffers.indices) {
            debrisBuffers[i]?.release()
            debrisBuffers[i] = null
        }
        releaseReferences()
    }

    fun releaseReferences() {
        billboardQuadBuffer = null
        groundQuadBuffer = null
        pickupGlyphBuffers = emptyMap()
        pickupRimBuffers = emptyMap()
        pickupTextures = emptyMap()
        debrisBuffers = arrayOfNulls(4)
    }

    private fun uploadRgbaTexture(bytes: ByteArray, w: Int, h: Int): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        val texId = ids[0]
        if (texId == 0) return 0
        val buf = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buf.put(bytes)
        buf.position(0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buf)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return texId
    }

    fun draw(
        sceneShader: ShaderProgram,
        vfxShader: ShaderProgram,
        vpMatrix: FloatArray,
        physics: RacePhysicsEngine,
        camPos: Vec3,
        camLook: Vec3,
        elapsedTime: Float,
        isMirror: Boolean = false
    ) {
        val combat = physics.combat
        val isCombat = physics.isCombatMode
        val bbQuad = billboardQuadBuffer ?: return
        val gndQuad = groundQuadBuffer ?: return

        computeCameraBasis(camPos, camLook)

        // 1. Solid tumbling crash debris shards (standard PBR lighting on SCENE shader)
        var hasDebris = false
        for (d in combat.debris) {
            if (d.active) {
                hasDebris = true
                break
            }
        }
        if (hasDebris && !isMirror) {
            GLES20.glUseProgram(sceneShader.programId)
            for (d in combat.debris) {
                if (!d.active) continue
                val buf = debrisBuffers.getOrNull(d.colorKind) ?: continue
                if (!isVisibleRange(d.x, d.z, camPos, 180f, 12f)) continue
                val lifeFrac = (d.life / d.maxLife).coerceIn(0.2f, 1f)
                val s = d.scale * (0.4f + 0.6f * lifeFrac)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, d.x, d.y, d.z)
                Matrix.rotateM(modelMatrix, 0, d.rx, 1f, 0f, 0f)
                Matrix.rotateM(modelMatrix, 0, d.ry, 0f, 1f, 0f)
                Matrix.rotateM(modelMatrix, 0, d.rz, 0f, 0f, 1f)
                Matrix.scaleM(modelMatrix, 0, s, s, s)
                upload(sceneShader, vpMatrix)
                buf.draw(sceneShader)
            }
        }

        // Disable depth writes for ALL translucent & volumetric VFX layers
        GLES20.glUseProgram(vfxShader.programId)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        val maxPickupDist = if (isMirror) 120f else 280f
        val maxHazardDist = if (isMirror) 110f else 240f

        // 2. Alpha-blended ground & core pass (Oil slicks, dark mine core, dark bolt core, dark crash smoke)
        if (isCombat) {
            // 2a. Organic iridescent oil slick puddles melting smoothly into tarmac
            setVfxMode(vfxShader, 8f)
            for (h in combat.hazards) {
                if (!h.active || h.kind != HazardKind.OIL_SLICK) continue
                if (!isVisibleRange(h.position.x, h.position.z, camPos, maxHazardDist, 6f)) continue
                val dryFrac = (h.lifeTimer / h.maxLife).coerceIn(0f, 1f)
                val sc = 3.75f * (0.56f + 0.56f * sqrt(dryFrac))
                setVfxParams(vfxShader, 1f - dryFrac, (h.id * 0.37f) % 10f, 0.98f * dryFrac.coerceIn(0.42f, 1f), 0f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, h.position.x, h.groundY + 0.082f, h.position.z)
                Matrix.rotateM(modelMatrix, 0, (h.id * 53f) % 360f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, sc, 1f, sc * 1.24f)
                upload(vfxShader, vpMatrix)
                gndQuad.draw(vfxShader)
            }

            // 2b. Dark volatile smoky core of Blur Solar Mines
            setVfxMode(vfxShader, 2f)
            for (h in combat.hazards) {
                if (!h.active || h.kind != HazardKind.MINE) continue
                if (!isVisibleRange(h.position.x, h.position.z, camPos, maxHazardDist, 4f)) continue
                val pulse = 0.94f + 0.12f * sin(elapsedTime * 15f + h.id)
                setVfxParams(vfxShader, 0f, (h.id * 0.61f) % 10f, 1.0f, 0f)
                drawBillboard(vfxShader, vpMatrix, bbQuad, h.position.x, h.position.y + 0.25f, h.position.z, 1.65f * pulse, 1.65f * pulse)
            }

            // 2c. Dense dark radioactive singularity core of Blur Energy Bolts
            setVfxMode(vfxShader, 3f)
            for (pr in combat.projectiles) {
                if (!pr.active || pr.kind != ProjectileKind.ENERGY_BOLT) continue
                if (!isVisibleRange(pr.position.x, pr.position.z, camPos, maxHazardDist, 5f)) continue
                val spdBoost = (pr.speedMs / 155.56f).coerceIn(0.55f, 1.25f)
                val pulse = 0.92f + 0.16f * sin(elapsedTime * 28f + pr.id)
                setVfxParams(vfxShader, 0f, (pr.id * 0.73f) % 10f, 1.0f, 0f)
                drawBillboard(vfxShader, vpMatrix, bbQuad, pr.position.x, pr.position.y, pr.position.z, 2.25f * pulse * spdBoost, 2.25f * pulse * spdBoost)
            }
        }

        // 2d. Dark rising crash smoke clouds (skip in mirror for peak FPS)
        if (!isMirror) {
            setVfxMode(vfxShader, 1f)
            for (s in combat.smokePuffs) {
                if (!s.active || s.isFire) continue
                if (!isVisibleRange(s.x, s.z, camPos, 200f, 6f)) continue
                val t = (s.life / s.maxLife).coerceIn(0f, 1f)
                val age = 1f - t
                val sc = s.radius * (1.25f + age * 1.95f)
                setVfxParams(vfxShader, age, (s.radius * 7.3f) % 10f, t * 0.92f, 0f)
                setVfxColors(vfxShader, 0.42f, 0.40f, 0.39f, 0.78f, 0.12f, 0.13f, 0.16f, 0.85f)
                drawBillboard(vfxShader, vpMatrix, bbQuad, s.x, s.y, s.z, sc, sc)
            }
        }

        // 3. Additive luminous volumetric VFX pass
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        if (isCombat) {
            // 3a. Soft Gaussian neon light reflection pools on tarmac (main pass only)
            if (!isMirror) {
                setVfxMode(vfxShader, 8f)
                if (combat.pickupsVisible) {
                    for (p in combat.pickups) {
                        if (p.respawnTimer > 0f) continue
                        if (!isVisibleRange(p.position.x, p.position.z, camPos, 180f, 5f)) continue
                        val col = cachedPickupColors[p.type] ?: continue
                        setVfxParams(vfxShader, 0f, (p.id * 0.43f) % 10f, 0.56f, 1f)
                        setVfxColors(vfxShader, col.r, col.g, col.b, 0.72f, 0f, 0f, 0f, 0f)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, p.position.x, p.position.y - 0.99f, p.position.z)
                        Matrix.scaleM(modelMatrix, 0, 2.35f, 1f, 2.35f)
                        upload(vfxShader, vpMatrix)
                        gndQuad.draw(vfxShader)
                    }
                }
                for (h in combat.hazards) {
                    if (!h.active || h.kind != HazardKind.MINE) continue
                    if (!isVisibleRange(h.position.x, h.position.z, camPos, 180f, 5f)) continue
                    val pulse = 0.92f + 0.18f * sin(elapsedTime * 16f + h.id)
                    setVfxParams(vfxShader, 0f, (h.id * 0.29f) % 10f, 0.92f * pulse, 1f)
                    setVfxColors(vfxShader, 1.0f, 0.40f, 0.06f, 0.90f, 0f, 0f, 0f, 0f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, h.position.x, h.groundY + 0.055f, h.position.z)
                    val sc = 3.1f * pulse
                    Matrix.scaleM(modelMatrix, 0, sc, 1f, sc)
                    upload(vfxShader, vpMatrix)
                    gndQuad.draw(vfxShader)
                }
                for (pr in combat.projectiles) {
                    if (!pr.active || pr.kind != ProjectileKind.ENERGY_BOLT) continue
                    if (!isVisibleRange(pr.position.x, pr.position.z, camPos, 200f, 5f)) continue
                    setVfxParams(vfxShader, 0f, (pr.id * 0.51f) % 10f, 0.95f, 1f)
                    setVfxColors(vfxShader, 1.0f, 0.20f, 0.45f, 0.85f, 0f, 0f, 0f, 0f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, pr.position.x, pr.position.y - 1.12f, pr.position.z)
                    Matrix.scaleM(modelMatrix, 0, 3.6f, 1f, 3.6f)
                    upload(vfxShader, vpMatrix)
                    gndQuad.draw(vfxShader)
                }
                if (physics.repairAuraTimer > 0f && !physics.isCrashing) {
                    val p = physics.renderPosition
                    val fade = sin(((physics.repairAuraTimer / 1.6f).coerceIn(0f, 1f)) * PI.toFloat())
                    setVfxParams(vfxShader, 0f, 1.3f, 0.72f * fade, 1f)
                    setVfxColors(vfxShader, 0.25f, 0.95f, 0.85f, 0.75f, 0f, 0f, 0f, 0f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.x, physics.renderGroundY + 0.06f, p.z)
                    Matrix.scaleM(modelMatrix, 0, 3.2f, 1f, 4.4f)
                    upload(vfxShader, vpMatrix)
                    gndQuad.draw(vfxShader)
                }
            }

            // 3b. STATIC 3D translucent glowing rounded-square Power-Up slabs!
            // Fixed world orientation facing down the track (NO billboarding!), thin yet clearly 3D
            // depth when driving past or orbiting around them, semi-transparent glass sides + dual faces!
            if (combat.pickupsVisible) {
                val slabScale = 1.40f
                val slabHalfThick = 0.14f // scaled by 1.40f -> ~0.39m total 3D depth vs ~2.13m height
                if (vfxShader.uVfxTex >= 0) {
                    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
                    GLES20.glUniform1i(vfxShader.uVfxTex, 0)
                }

                // Pass 1: subtle static colored aura halo lying inside the slab plane (NOT camera-facing!)
                if (!isMirror) {
                    setVfxMode(vfxShader, 9f)
                    for (p in combat.pickups) {
                        if (p.respawnTimer > 0f) continue
                        val dx = p.position.x - camPos.x
                        val dz = p.position.z - camPos.z
                        if (dx * dx + dz * dz > 160f * 160f) continue
                        if (dx * fwdX + dz * fwdZ < -4f) continue
                        val col = cachedPickupColors[p.type] ?: continue
                        val bob = sin(elapsedTime * 2.8f + p.id * 1.1f) * 0.10f
                        val py = p.position.y + 0.40f + bob
                        val pulse = 0.97f + 0.04f * sin(elapsedTime * 4.0f + p.id * 0.67f)
                        setVfxParams(vfxShader, 0f, (p.id * 0.67f) % 10f, 0.34f * pulse, 0f)
                        setVfxColors(vfxShader, col.r, col.g, col.b, 0.58f, 1f, 1f, 1f, 1f)
                        drawStaticPickupQuad(vfxShader, vpMatrix, bbQuad, p.position.x, py, p.position.z, p.yawDeg, p.pitchDeg, p.bankDeg, 0f, false, 2.00f * pulse, 2.00f * pulse)
                    }
                }

                // Pass 2: semi-transparent 3D extruded rounded-square side rim & glowing bevels
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glUseProgram(sceneShader.programId)
                for (p in combat.pickups) {
                    if (p.respawnTimer > 0f) continue
                    val dx = p.position.x - camPos.x
                    val dz = p.position.z - camPos.z
                    if (dx * dx + dz * dz > maxPickupDist * maxPickupDist) continue
                    if (dx * fwdX + dz * fwdZ < -4f) continue
                    val rimBuf = pickupRimBuffers[p.type] ?: continue
                    val bob = sin(elapsedTime * 2.8f + p.id * 1.1f) * 0.10f
                    val py = p.position.y + 0.40f + bob
                    val pulse = 0.97f + 0.04f * sin(elapsedTime * 4.0f + p.id * 0.67f)
                    val s = slabScale * pulse
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, p.position.x, py, p.position.z)
                    Matrix.rotateM(modelMatrix, 0, p.yawDeg, 0f, 1f, 0f)
                    Matrix.rotateM(modelMatrix, 0, p.pitchDeg, 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, p.bankDeg, 0f, 0f, 1f)
                    Matrix.scaleM(modelMatrix, 0, s, s, s)
                    upload(sceneShader, vpMatrix)
                    rimBuf.draw(sceneShader)
                }

                // Pass 3: static front (+Z) & back (-Z, un-mirrored) semi-transparent glowing Blur card faces!
                GLES20.glUseProgram(vfxShader.programId)
                setVfxMode(vfxShader, 11f)
                for (p in combat.pickups) {
                    if (p.respawnTimer > 0f) continue
                    val dx = p.position.x - camPos.x
                    val dz = p.position.z - camPos.z
                    if (dx * dx + dz * dz > maxPickupDist * maxPickupDist) continue
                    if (dx * fwdX + dz * fwdZ < -4f) continue
                    val col = cachedPickupColors[p.type] ?: continue
                    val bob = sin(elapsedTime * 2.8f + p.id * 1.1f) * 0.10f
                    val py = p.position.y + 0.40f + bob
                    val pulse = 0.97f + 0.04f * sin(elapsedTime * 4.0f + p.id * 0.67f)
                    val texId = pickupTextures[p.type]
                    val cardW = slabScale * pulse
                    val zHalf = slabHalfThick * cardW

                    if (texId != null && texId != 0) {
                        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
                        setVfxColors(vfxShader, col.r, col.g, col.b, 1f, 1f, 1f, 1f, 1f)
                        setVfxParams(vfxShader, 0f, 0f, 0.94f, 0f)
                        // Front face (+Z)
                        drawStaticPickupQuad(vfxShader, vpMatrix, bbQuad, p.position.x, py, p.position.z, p.yawDeg, p.pitchDeg, p.bankDeg, zHalf, false, cardW, cardW)
                        // Back face (-Z rotated 180 deg around Y so icon is never mirrored!)
                        drawStaticPickupQuad(vfxShader, vpMatrix, bbQuad, p.position.x, py, p.position.z, p.yawDeg, p.pitchDeg, p.bankDeg, -zHalf, true, cardW, cardW)
                    } else {
                        val glyph = pickupGlyphBuffers[p.type]
                        if (glyph != null) {
                            GLES20.glUseProgram(sceneShader.programId)
                            Matrix.setIdentityM(modelMatrix, 0)
                            Matrix.translateM(modelMatrix, 0, p.position.x, py, p.position.z)
                            Matrix.rotateM(modelMatrix, 0, p.yawDeg, 0f, 1f, 0f)
                            Matrix.rotateM(modelMatrix, 0, p.pitchDeg, 1f, 0f, 0f)
                            Matrix.rotateM(modelMatrix, 0, p.bankDeg, 0f, 0f, 1f)
                            Matrix.scaleM(modelMatrix, 0, pulse, pulse, pulse)
                            upload(sceneShader, vpMatrix)
                            glyph.draw(sceneShader)
                            GLES20.glUseProgram(vfxShader.programId)
                            setVfxMode(vfxShader, 11f)
                        }
                    }
                }
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
            }

            // 3c. Blur Solar Mines — incandescent turbulent orange-white plasma corona + flares + embers!
            setVfxMode(vfxShader, 2f)
            for (h in combat.hazards) {
                if (!h.active || h.kind != HazardKind.MINE) continue
                if (!isVisibleRange(h.position.x, h.position.z, camPos, maxHazardDist, 4f)) continue
                val pulse = 0.94f + 0.18f * sin(elapsedTime * 16f + h.id * 1.7f)
                setVfxParams(vfxShader, 0f, (h.id * 0.61f) % 10f, 1.25f, 1f)
                drawBillboard(vfxShader, vpMatrix, bbQuad, h.position.x, h.position.y + 0.25f, h.position.z, 2.05f * pulse, 2.05f * pulse)

                if (h.isForwardShot && !isMirror) {
                    val spd = sqrt(h.velX * h.velX + h.velZ * h.velZ).coerceAtLeast(1f)
                    val fx = h.velX / spd
                    val fz = h.velZ / spd
                    for (tIdx in 1..2) {
                        val trailDist = tIdx * 1.35f
                        setVfxParams(vfxShader, 0.3f * tIdx, (h.id * 0.61f + tIdx * 1.9f) % 10f, 0.62f / tIdx, 1f)
                        drawBillboard(
                            vfxShader,
                            vpMatrix,
                            bbQuad,
                            h.position.x - fx * trailDist,
                            h.position.y + 0.20f,
                            h.position.z - fz * trailDist,
                            1.18f - tIdx * 0.22f,
                            1.18f - tIdx * 0.22f
                        )
                    }
                }
            }

            // 3d. Blur Energy Bolts (Descarga) — blazing radioactive plasma + whipping arcs + Mach sonic shockwaves!
            setVfxMode(vfxShader, 3f)
            for (pr in combat.projectiles) {
                if (!pr.active || pr.kind != ProjectileKind.ENERGY_BOLT) continue
                if (!isVisibleRange(pr.position.x, pr.position.z, camPos, maxHazardDist, 6f)) continue
                val spdFrac = ((pr.speedMs - 27f) / 128f).coerceIn(0f, 1f)
                val pulse = 0.94f + 0.18f * sin(elapsedTime * 32f + pr.id)
                val scale = (2.65f + spdFrac * 0.55f) * pulse
                setVfxParams(vfxShader, spdFrac, (pr.id * 0.73f) % 10f, 1.28f + spdFrac * 0.28f, 1f)
                setVfxColors(vfxShader, 1.0f, 0.16f, 0.42f, 1.0f, 1.0f, 0.66f, 0.18f, 1.0f)
                drawBillboard(vfxShader, vpMatrix, bbQuad, pr.position.x, pr.position.y, pr.position.z, scale, scale)

                if (!isMirror) {
                    val spd = sqrt(pr.velX * pr.velX + pr.velZ * pr.velZ).coerceAtLeast(1f)
                    val dirX = pr.velX / spd
                    val dirZ = pr.velZ / spd
                    val dirYawDeg = Math.toDegrees(atan2(dirX.toDouble(), dirZ.toDouble())).toFloat()
                    for (mIdx in 0..2) {
                        val phase = ((elapsedTime * 4.5f + mIdx * 0.33f) % 1.0f)
                        val trail = 0.45f + phase * (3.2f + spdFrac * 2.2f)
                        val machRad = 1.25f + phase * (1.85f + spdFrac * 0.9f)
                        setVfxParams(vfxShader, phase, (pr.id * 0.41f + mIdx * 2.1f) % 10f, (1.15f + spdFrac * 0.4f) * (1f - phase * 0.35f), 2f)
                        setVfxColors(vfxShader, 1.0f, 0.26f, 0.56f, 0.95f, 1.0f, 0.95f, 0.80f, 1.0f)
                        Matrix.setIdentityM(modelMatrix, 0)
                        Matrix.translateM(modelMatrix, 0, pr.position.x - dirX * trail, pr.position.y, pr.position.z - dirZ * trail)
                        Matrix.rotateM(modelMatrix, 0, dirYawDeg, 0f, 1f, 0f)
                        Matrix.scaleM(modelMatrix, 0, machRad, machRad, 1f)
                        upload(vfxShader, vpMatrix)
                        bbQuad.draw(vfxShader)
                    }
                }
            }

            // 3e. Machine Gun feathered plasma tracer streaks
            setVfxMode(vfxShader, 7f)
            for (pr in combat.projectiles) {
                if (!pr.active || pr.kind != ProjectileKind.BULLET) continue
                if (!isVisibleRange(pr.position.x, pr.position.z, camPos, maxHazardDist, 4f)) continue
                setVfxParams(vfxShader, 0f, (pr.id * 0.31f) % 10f, 1.35f, 0f)
                setVfxColors(vfxShader, 1.0f, 0.78f, 0.16f, 1.0f, 1.0f, 0.96f, 0.80f, 1.0f)
                drawOrientedStreak(vfxShader, vpMatrix, bbQuad, pr.position, pr.velX, pr.velY, pr.velZ, width = 0.28f, halfLen = 2.4f)
            }

            // 3f. Compact fast Blur Shellshock electromagnetic wave around the car
            setVfxMode(vfxShader, 4f)
            for (sw in combat.shockwaves) {
                if (!sw.active) continue
                if (!isVisibleRange(sw.center.x, sw.center.z, camPos, maxHazardDist, sw.radius)) continue
                val age = (1f - (sw.lifeTimer / sw.maxLife)).coerceIn(0f, 1f)
                val rad = sw.radius * 1.18f
                setVfxParams(vfxShader, age, (sw.id * 0.53f) % 10f, 1.30f, 0f)
                setVfxColors(vfxShader, 0.66f, 0.25f, 1.0f, 1.0f, 0.96f, 0.62f, 1.0f, 1.0f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sw.center.x, sw.center.y - 0.15f, sw.center.z)
                Matrix.rotateM(modelMatrix, 0, elapsedTime * 110f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, rad, 1f, rad)
                upload(vfxShader, vpMatrix)
                gndQuad.draw(vfxShader)
                if (!isMirror) {
                    drawBillboard(vfxShader, vpMatrix, bbQuad, sw.center.x, sw.center.y, sw.center.z, rad * 0.86f, rad * 0.58f)
                }
            }

            // 3g. Refreshing translucent mint-cyan Blur Repair wisps & sparkling motes
            if (!isMirror && physics.repairAuraTimer > 0f && !physics.isCrashing) {
                val p = physics.renderPosition
                val age = 1f - (physics.repairAuraTimer / 1.6f).coerceIn(0f, 1f)
                setVfxMode(vfxShader, 5f)
                setVfxColors(vfxShader, 0.18f, 0.92f, 0.78f, 0.90f, 0.56f, 0.96f, 1.0f, 0.95f)
                for (w in 0..2) {
                    val ang = elapsedTime * 2.1f + w * 2.094f
                    val ox = cos(ang) * 1.15f
                    val oz = sin(ang) * 1.55f
                    setVfxParams(vfxShader, age, w * 2.7f, 0.92f, 0f)
                    drawBillboard(vfxShader, vpMatrix, bbQuad, p.x + ox, p.y + 0.85f + age * 0.55f, p.z + oz, 1.55f, 1.85f)
                }
            }

            // 3g2. Pulsing scarlet-crimson Descarga energy aura enveloping player & rival cars when hit or targeted!
            if (physics.scarletEnergyTimer > 0f) {
                val p = physics.renderPosition
                val fade = (physics.scarletEnergyTimer / 1.65f).coerceIn(0.18f, 1.0f)
                val pulse = 0.92f + 0.22f * sin(elapsedTime * 34f)
                setVfxMode(vfxShader, 3f)
                setVfxColors(vfxShader, 1.0f, 0.08f, 0.18f, 0.95f, 1.0f, 0.42f, 0.28f, 1.0f)
                setVfxParams(vfxShader, (elapsedTime * 0.9f) % 1f, 2.3f, 1.15f * fade * pulse, 1f)
                drawBillboard(vfxShader, vpMatrix, bbQuad, p.x, p.y + 0.95f, p.z, 2.95f * pulse, 2.25f * pulse)
                setVfxMode(vfxShader, 4f)
                setVfxColors(vfxShader, 1.0f, 0.08f, 0.20f, 0.95f, 1.0f, 0.52f, 0.36f, 1.0f)
                setVfxParams(vfxShader, (elapsedTime * 2.4f) % 1f, 4.1f, 1.25f * fade, 0f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.x, p.y + 0.55f, p.z)
                Matrix.rotateM(modelMatrix, 0, elapsedTime * 220f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 3.1f * pulse, 1f, 3.8f * pulse)
                upload(vfxShader, vpMatrix)
                gndQuad.draw(vfxShader)
            }
            for (rIdx in physics.rivals.indices) {
                val r = physics.rivals[rIdx]
                if (r.respawnTimer > 0f) continue
                var isBoltTarget = false
                if (r.scarletEnergyTimer <= 0f) {
                    for (pr in combat.projectiles) {
                        if (pr.active && pr.kind == ProjectileKind.ENERGY_BOLT && pr.targetIndex == rIdx) {
                            isBoltTarget = true
                            break
                        }
                    }
                }
                if (r.scarletEnergyTimer <= 0f && !isBoltTarget) continue
                if (!isVisibleRange(r.position.x, r.position.z, camPos, maxHazardDist, 6f)) continue
                val strength = if (r.scarletEnergyTimer > 0f) {
                    (r.scarletEnergyTimer / 1.65f).coerceIn(0.28f, 1.0f)
                } else {
                    0.58f + 0.24f * sin(elapsedTime * 18f + rIdx)
                }
                val pulse = 0.92f + 0.20f * sin(elapsedTime * 30f + rIdx * 1.7f)
                setVfxMode(vfxShader, 3f)
                setVfxColors(vfxShader, 1.0f, 0.08f, 0.18f, 0.95f, 1.0f, 0.40f, 0.26f, 1.0f)
                setVfxParams(vfxShader, (elapsedTime * 1.1f + rIdx * 0.23f) % 1f, (rIdx * 1.7f) % 10f, 1.25f * strength, 1f)
                drawBillboard(vfxShader, vpMatrix, bbQuad, r.position.x, r.position.y + 0.95f, r.position.z, 2.85f * pulse, 2.25f * pulse)
                if (!isMirror) {
                    setVfxMode(vfxShader, 4f)
                    setVfxColors(vfxShader, 1.0f, 0.08f, 0.20f, 0.95f, 1.0f, 0.50f, 0.34f, 1.0f)
                    setVfxParams(vfxShader, (elapsedTime * 2.2f + rIdx * 0.31f) % 1f, (rIdx * 2.9f) % 10f, 1.18f * strength, 0f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, r.position.x, r.position.y + 0.48f, r.position.z)
                    Matrix.rotateM(modelMatrix, 0, elapsedTime * 210f + rIdx * 55f, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 2.95f * pulse, 1f, 3.65f * pulse)
                    upload(vfxShader, vpMatrix)
                    gndQuad.draw(vfxShader)
                }
            }

            // 3h. Soft glowing diamond lock-on reticle above locked rival
            if (!isMirror) {
                val lockIdx = combat.events.lockedRivalIndex
                if (lockIdx in physics.rivals.indices && !physics.isCrashing) {
                    val r = physics.rivals[lockIdx]
                    if (isVisibleRange(r.position.x, r.position.z, camPos, 200f, 4f)) {
                        setVfxMode(vfxShader, 10f)
                        setVfxParams(vfxShader, 0f, 0.5f, 1.18f, 0f)
                        setVfxColors(vfxShader, 1.0f, 0.84f, 0.12f, 0.95f, 1f, 1f, 1f, 1f)
                        drawBillboard(vfxShader, vpMatrix, bbQuad, r.position.x, r.position.y + 2.45f, r.position.z, 1.35f, 1.35f)
                    }
                }
            }
        }

        // 3i. Turbulent volumetric explosions
        setVfxMode(vfxShader, 6f)
        for (e in combat.explosions) {
            if (!e.active) continue
            if (!isVisibleRange(e.position.x, e.position.z, camPos, maxHazardDist, e.radius + 4f)) continue
            val age = (1f - (e.life / e.maxLife)).coerceIn(0f, 1f)
            setVfxParams(vfxShader, age, (e.maxRadius * 1.9f) % 10f, 1.25f, 0f)
            when (e.kind) {
                ExplosionKind.FIREBALL -> setVfxColors(vfxShader, 1.0f, 0.42f, 0.06f, 0.98f, 0.18f, 0.06f, 0.04f, 0.9f)
                ExplosionKind.CYAN_ENERGY -> setVfxColors(vfxShader, 1.0f, 0.24f, 0.52f, 0.95f, 0.18f, 0.84f, 1.0f, 0.9f)
                ExplosionKind.PURPLE_DISARM -> setVfxColors(vfxShader, 0.82f, 0.42f, 1.0f, 0.92f, 0.28f, 0.05f, 0.52f, 0.9f)
                ExplosionKind.REPAIR_GREEN -> setVfxColors(vfxShader, 0.36f, 0.95f, 0.86f, 0.82f, 0.08f, 0.52f, 0.65f, 0.8f)
                ExplosionKind.IMPACT_FLASH -> setVfxColors(vfxShader, 1.0f, 0.86f, 0.35f, 0.95f, 1.0f, 0.45f, 0.08f, 0.8f)
            }
            val sc = e.radius * 1.32f
            drawBillboard(vfxShader, vpMatrix, bbQuad, e.position.x, e.position.y, e.position.z, sc, sc)
        }

        // 3j. Billowing fire puffs from explosions / crashes
        if (!isMirror) {
            for (s in combat.smokePuffs) {
                if (!s.active || !s.isFire) continue
                if (!isVisibleRange(s.x, s.z, camPos, 200f, 5f)) continue
                val t = (s.life / s.maxLife).coerceIn(0f, 1f)
                val age = 1f - t
                val sc = s.radius * (1.2f + age * 1.45f)
                setVfxParams(vfxShader, age, (s.radius * 9.7f) % 10f, t * 1.15f, 0f)
                setVfxColors(vfxShader, 1.0f, 0.46f, 0.06f, 0.95f, 0.32f, 0.04f, 0.01f, 0.8f)
                drawBillboard(vfxShader, vpMatrix, bbQuad, s.x, s.y, s.z, sc, sc)
            }
        }

        // Reset blend & restore SCENE shader cleanly for subsequent passes
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
        GLES20.glUseProgram(sceneShader.programId)
    }

    private fun computeCameraBasis(camPos: Vec3, camLook: Vec3) {
        var fx = camLook.x - camPos.x
        var fy = camLook.y - camPos.y
        var fz = camLook.z - camPos.z
        val fLen = sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(0.0001f)
        fx /= fLen; fy /= fLen; fz /= fLen

        // right = normalize(cross(fwd, worldUp))
        var rx = -fz
        var ry = 0f
        var rz = fx
        val rLen = sqrt(rx * rx + rz * rz).coerceAtLeast(0.0001f)
        rx /= rLen; rz /= rLen

        // up = cross(right, fwd)
        val ux = ry * fz - rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy - ry * fx

        rightX = rx; rightY = ry; rightZ = rz
        upX = ux; upY = uy; upZ = uz
        fwdX = fx; fwdY = fy; fwdZ = fz
    }

    private fun drawBillboard(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        quad: GlMeshBuffer,
        cx: Float,
        cy: Float,
        cz: Float,
        scaleX: Float,
        scaleY: Float
    ) {
        modelMatrix[0] = rightX * scaleX; modelMatrix[1] = rightY * scaleX; modelMatrix[2] = rightZ * scaleX; modelMatrix[3] = 0f
        modelMatrix[4] = upX * scaleY;    modelMatrix[5] = upY * scaleY;    modelMatrix[6] = upZ * scaleY;    modelMatrix[7] = 0f
        modelMatrix[8] = -fwdX;           modelMatrix[9] = -fwdY;           modelMatrix[10] = -fwdZ;          modelMatrix[11] = 0f
        modelMatrix[12] = cx;             modelMatrix[13] = cy;             modelMatrix[14] = cz;             modelMatrix[15] = 1f
        upload(shader, vpMatrix)
        quad.draw(shader)
    }

    private fun drawOrientedStreak(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        quad: GlMeshBuffer,
        pos: Vec3,
        vx: Float,
        vy: Float,
        vz: Float,
        width: Float,
        halfLen: Float
    ) {
        val len = sqrt(vx * vx + vy * vy + vz * vz).coerceAtLeast(0.001f)
        val dyX = vx / len; val dyY = vy / len; val dyZ = vz / len
        // side = cross(fwdToCam, streakDir)
        var sx = fwdY * dyZ - fwdZ * dyY
        var sy = fwdZ * dyX - fwdX * dyZ
        var sz = fwdX * dyY - fwdY * dyX
        val sLen = sqrt(sx * sx + sy * sy + sz * sz)
        if (sLen < 0.01f) {
            sx = rightX; sy = rightY; sz = rightZ
        } else {
            sx /= sLen; sy /= sLen; sz /= sLen
        }
        val nx = dyY * sz - dyZ * sy
        val ny = dyZ * sx - dyX * sz
        val nz = dyX * sy - dyY * sx

        modelMatrix[0] = sx * width;    modelMatrix[1] = sy * width;    modelMatrix[2] = sz * width;    modelMatrix[3] = 0f
        modelMatrix[4] = dyX * halfLen; modelMatrix[5] = dyY * halfLen; modelMatrix[6] = dyZ * halfLen; modelMatrix[7] = 0f
        modelMatrix[8] = nx;            modelMatrix[9] = ny;            modelMatrix[10] = nz;           modelMatrix[11] = 0f
        modelMatrix[12] = pos.x;        modelMatrix[13] = pos.y;        modelMatrix[14] = pos.z;        modelMatrix[15] = 1f
        upload(shader, vpMatrix)
        quad.draw(shader)
    }

    private fun setVfxMode(shader: ShaderProgram, mode: Float) {
        if (shader.uVfxMode >= 0) GLES20.glUniform1f(shader.uVfxMode, mode)
    }

    private fun setVfxParams(shader: ShaderProgram, age01: Float, seed: Float, intensity: Float, extra: Float) {
        if (shader.uVfxParams >= 0) GLES20.glUniform4f(shader.uVfxParams, age01, seed, intensity, extra)
    }

    private fun setVfxColors(
        shader: ShaderProgram,
        r1: Float, g1: Float, b1: Float, a1: Float,
        r2: Float, g2: Float, b2: Float, a2: Float
    ) {
        if (shader.uVfxColor >= 0) GLES20.glUniform4f(shader.uVfxColor, r1, g1, b1, a1)
        if (shader.uVfxColor2 >= 0) GLES20.glUniform4f(shader.uVfxColor2, r2, g2, b2, a2)
    }

    private fun isVisibleRange(x: Float, z: Float, camPos: Vec3, maxDist: Float, padBehind: Float): Boolean {
        val dx = x - camPos.x
        val dz = z - camPos.z
        if (dx * dx + dz * dz > maxDist * maxDist) return false
        return (dx * fwdX + dz * fwdZ) >= -padBehind
    }

    private fun upload(shader: ShaderProgram, vpMatrix: FloatArray) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        if (shader.uNormalMatrix >= 0) {
            normalMatrix[0] = modelMatrix[0]; normalMatrix[1] = modelMatrix[1]; normalMatrix[2] = modelMatrix[2]
            normalMatrix[3] = modelMatrix[4]; normalMatrix[4] = modelMatrix[5]; normalMatrix[5] = modelMatrix[6]
            normalMatrix[6] = modelMatrix[8]; normalMatrix[7] = modelMatrix[9]; normalMatrix[8] = modelMatrix[10]
            GLES20.glUniformMatrix3fv(shader.uNormalMatrix, 1, false, normalMatrix, 0)
        }
    }

    // --- Minimal UV-mapped Quad & Debris Builders ---

    private fun buildBillboardQuadMesh() = MeshBuilder().apply {
        val mat = VertexMaterial(0f, 0.2f, emissive = 1f, clearCoat = 0f)
        val white = Color4.fromHex(0xFFFFFF, 1f)
        val n = Vec3(0f, 0f, 1f)
        val bl = Vec3(-1f, -1f, 0f)
        val br = Vec3(1f, -1f, 0f)
        val tr = Vec3(1f, 1f, 0f)
        val tl = Vec3(-1f, 1f, 0f)
        addQuadUv(bl, br, tr, tl, -1f, -1f, 1f, -1f, 1f, 1f, -1f, 1f, white, mat)
        // Double-sided fallback in case culling changes
        addQuadUv(bl, tl, tr, br, -1f, -1f, -1f, 1f, 1f, 1f, 1f, -1f, white, mat)
        @Suppress("UNUSED_VARIABLE") val unused = n
    }.build()

    private fun buildGroundQuadMesh() = MeshBuilder().apply {
        val mat = VertexMaterial(0f, 0.2f, emissive = 1f, clearCoat = 0f)
        val white = Color4.fromHex(0xFFFFFF, 1f)
        val bl = Vec3(-1f, 0f, -1f)
        val br = Vec3(1f, 0f, -1f)
        val tr = Vec3(1f, 0f, 1f)
        val tl = Vec3(-1f, 0f, 1f)
        addQuadUv(bl, br, tr, tl, -1f, -1f, 1f, -1f, 1f, 1f, -1f, 1f, white, mat)
        addQuadUv(bl, tl, tr, br, -1f, -1f, -1f, 1f, 1f, 1f, 1f, -1f, white, mat)
    }.build()

    private fun buildPickupGlyphMesh(type: PowerUpType, color: Color4) = MeshBuilder().apply {
        val neonMat = VertexMaterial(0f, 0.08f, emissive = 4.2f, clearCoat = 0f)
        val hotMat = VertexMaterial(0f, 0.06f, emissive = 4.8f, clearCoat = 0f)
        val neon = color.brighten(1.18f).withAlpha(1.0f)
        val hot = Color4(
            r = (color.r * 0.42f + 0.58f).coerceIn(0f, 1f),
            g = (color.g * 0.42f + 0.58f).coerceIn(0f, 1f),
            b = (color.b * 0.42f + 0.58f).coerceIn(0f, 1f),
            a = 1.0f
        )
        val zOffsets = floatArrayOf(0.06f, -0.06f)
        for (zf in zOffsets) {
            when (type) {
                PowerUpType.NITRO -> {
                    // 3 stacked crisp outlined neon-green upward chevrons
                    for (dy in floatArrayOf(-0.30f, -0.04f, 0.22f)) {
                        addStrut(Vec3(-0.30f, dy - 0.14f, zf), Vec3(0f, dy + 0.16f, zf), 0.046f, 4, neon, neonMat)
                        addStrut(Vec3(0f, dy + 0.16f, zf), Vec3(0.30f, dy - 0.14f, zf), 0.046f, 4, neon, neonMat)
                        addStrut(Vec3(-0.24f, dy - 0.15f, zf + 0.01f), Vec3(0f, dy + 0.09f, zf + 0.01f), 0.024f, 4, hot, hotMat)
                        addStrut(Vec3(0f, dy + 0.09f, zf + 0.01f), Vec3(0.24f, dy - 0.15f, zf + 0.01f), 0.024f, 4, hot, hotMat)
                    }
                }
                PowerUpType.MINE -> {
                    // Spiked sea-mine ring with hollow center + 8 sharp triangular spikes
                    addFlatRing(Vec3(0f, 0f, zf), 0.21f, 0.27f, 16, neon, neonMat)
                    addFlatRing(Vec3(0f, 0f, zf + 0.01f), 0.065f, 0.105f, 12, hot, hotMat)
                    for (i in 0 until 8) {
                        val a = i * (PI.toFloat() / 4f)
                        val perpX = -sin(a) * 0.065f
                        val perpY = cos(a) * 0.065f
                        val bx = cos(a) * 0.26f
                        val by = sin(a) * 0.26f
                        val tx = cos(a) * 0.48f
                        val ty = sin(a) * 0.48f
                        addStrut(Vec3(bx + perpX, by + perpY, zf), Vec3(tx, ty, zf), 0.022f, 4, hot, hotMat)
                        addStrut(Vec3(bx - perpX, by - perpY, zf), Vec3(tx, ty, zf), 0.022f, 4, hot, hotMat)
                    }
                }
                PowerUpType.OIL_SLICK -> {
                    // Teardrop floating over undulating splash puddle
                    val dropTop = Vec3(0f, 0.45f, zf)
                    addStrut(dropTop, Vec3(-0.20f, 0.08f, zf), 0.030f, 4, neon, neonMat)
                    addStrut(dropTop, Vec3(0.20f, 0.08f, zf), 0.030f, 4, neon, neonMat)
                    addFlatRing(Vec3(0f, 0.06f, zf), 0.16f, 0.21f, 14, hot, hotMat)
                    // Wide splash base ellipse + side flicks
                    for (i in 0 until 12) {
                        val a0 = i * (PI.toFloat() * 2f / 12f)
                        val a1 = (i + 1) * (PI.toFloat() * 2f / 12f)
                        addStrut(
                            Vec3(cos(a0) * 0.40f, -0.26f + sin(a0) * 0.11f, zf),
                            Vec3(cos(a1) * 0.40f, -0.26f + sin(a1) * 0.11f, zf),
                            0.026f, 4, neon, neonMat
                        )
                    }
                    addStrut(Vec3(-0.34f, -0.14f, zf), Vec3(-0.44f, 0.02f, zf), 0.020f, 4, hot, hotMat)
                    addStrut(Vec3(0.34f, -0.14f, zf), Vec3(0.44f, 0.02f, zf), 0.020f, 4, hot, hotMat)
                }
                PowerUpType.ENERGY_BOLT -> {
                    // SHUNT: Glowing upper sphere trailing jagged red energy flare spikes downward
                    addFlatRing(Vec3(0f, 0.19f, zf), 0.15f, 0.21f, 14, hot, hotMat)
                    addPolygonDisc(Vec3(0f, 0.19f, zf - 0.005f), 0.15f, 12, neon.withAlpha(0.55f), neonMat)
                    val flareAngles = floatArrayOf(-2.55f, -2.18f, -1.85f, -1.57f, -1.29f, -0.96f, -0.59f)
                    val flareLens = floatArrayOf(0.42f, 0.50f, 0.46f, 0.65f, 0.46f, 0.50f, 0.42f)
                    for (i in flareAngles.indices) {
                        val a = flareAngles[i]
                        val tipR = flareLens[i]
                        addStrut(
                            Vec3(cos(a) * 0.21f, 0.19f + sin(a) * 0.21f, zf),
                            Vec3(cos(a) * tipR, 0.19f + sin(a) * tipR, zf),
                            0.026f, 4, if (i == 3) hot else neon, if (i == 3) hotMat else neonMat
                        )
                    }
                }
                PowerUpType.REPAIR -> {
                    // Outlined medical cross + diagonal open-end wrench in neon yellow
                    val cPts = listOf(
                        Vec3(-0.14f, 0.36f, zf - 0.01f), Vec3(0.14f, 0.36f, zf - 0.01f),
                        Vec3(0.14f, 0.14f, zf - 0.01f), Vec3(0.36f, 0.14f, zf - 0.01f),
                        Vec3(0.36f, -0.14f, zf - 0.01f), Vec3(0.14f, -0.14f, zf - 0.01f),
                        Vec3(0.14f, -0.36f, zf - 0.01f), Vec3(-0.14f, -0.36f, zf - 0.01f),
                        Vec3(-0.14f, -0.14f, zf - 0.01f), Vec3(-0.36f, -0.14f, zf - 0.01f),
                        Vec3(-0.36f, 0.14f, zf - 0.01f), Vec3(-0.14f, 0.14f, zf - 0.01f)
                    )
                    for (i in cPts.indices) {
                        addStrut(cPts[i], cPts[(i + 1) % cPts.size], 0.022f, 4, neon, neonMat)
                    }
                    addStrut(Vec3(-0.24f, -0.24f, zf + 0.01f), Vec3(0.24f, 0.24f, zf + 0.01f), 0.052f, 4, hot, hotMat)
                    addFlatRing(Vec3(0.27f, 0.27f, zf + 0.01f), 0.06f, 0.115f, 10, hot, hotMat)
                    addFlatRing(Vec3(-0.27f, -0.27f, zf + 0.01f), 0.06f, 0.115f, 10, hot, hotMat)
                }
                PowerUpType.MACHINE_GUN -> {
                    // BOLT: 3 vertical neon-cyan missiles/bullets (center taller) with thruster flames
                    val xs = floatArrayOf(-0.27f, 0f, 0.27f)
                    val topYs = floatArrayOf(0.28f, 0.44f, 0.28f)
                    for (i in xs.indices) {
                        val bx = xs[i]
                        val ty = topYs[i]
                        addStrut(Vec3(bx - 0.075f, -0.16f, zf), Vec3(bx - 0.075f, ty - 0.18f, zf), 0.022f, 4, neon, neonMat)
                        addStrut(Vec3(bx + 0.075f, -0.16f, zf), Vec3(bx + 0.075f, ty - 0.18f, zf), 0.022f, 4, neon, neonMat)
                        addStrut(Vec3(bx - 0.075f, ty - 0.18f, zf), Vec3(bx, ty, zf), 0.024f, 4, hot, hotMat)
                        addStrut(Vec3(bx + 0.075f, ty - 0.18f, zf), Vec3(bx, ty, zf), 0.024f, 4, hot, hotMat)
                        addStrut(Vec3(bx - 0.08f, -0.16f, zf), Vec3(bx + 0.08f, -0.16f, zf), 0.022f, 4, hot, hotMat)
                        addStrut(Vec3(bx, -0.18f, zf), Vec3(bx, -0.42f, zf), 0.024f, 4, hot, hotMat)
                    }
                }
                PowerUpType.SHELLSHOCK -> {
                    // SHOCK: Half-dome shield sitting on elliptical base with jagged lightning bolts erupting!
                    for (i in 0 until 12) {
                        val a0 = i * (PI.toFloat() * 2f / 12f)
                        val a1 = (i + 1) * (PI.toFloat() * 2f / 12f)
                        addStrut(
                            Vec3(cos(a0) * 0.34f, -0.22f + sin(a0) * 0.09f, zf),
                            Vec3(cos(a1) * 0.34f, -0.22f + sin(a1) * 0.09f, zf),
                            0.024f, 4, neon, neonMat
                        )
                    }
                    for (i in 0 until 10) {
                        val a0 = i * (PI.toFloat() / 10f)
                        val a1 = (i + 1) * (PI.toFloat() / 10f)
                        addStrut(
                            Vec3(cos(a0) * 0.34f, -0.22f + sin(a0) * 0.34f, zf),
                            Vec3(cos(a1) * 0.34f, -0.22f + sin(a1) * 0.34f, zf),
                            0.028f, 4, hot, hotMat
                        )
                    }
                    // Center & side jagged lightning arcs
                    addStrut(Vec3(0f, 0.12f, zf), Vec3(-0.08f, 0.28f, zf), 0.028f, 4, hot, hotMat)
                    addStrut(Vec3(-0.08f, 0.28f, zf), Vec3(0.06f, 0.32f, zf), 0.028f, 4, hot, hotMat)
                    addStrut(Vec3(0.06f, 0.32f, zf), Vec3(-0.02f, 0.48f, zf), 0.028f, 4, hot, hotMat)
                    addStrut(Vec3(-0.20f, 0.04f, zf), Vec3(-0.34f, 0.22f, zf), 0.022f, 4, neon, neonMat)
                    addStrut(Vec3(-0.34f, 0.22f, zf), Vec3(-0.46f, 0.34f, zf), 0.020f, 4, neon, neonMat)
                    addStrut(Vec3(0.20f, 0.04f, zf), Vec3(0.34f, 0.22f, zf), 0.022f, 4, neon, neonMat)
                    addStrut(Vec3(0.34f, 0.22f, zf), Vec3(0.46f, 0.34f, zf), 0.020f, 4, neon, neonMat)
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

    private fun drawStaticPickupQuad(
        shader: ShaderProgram,
        vpMatrix: FloatArray,
        mesh: GlMeshBuffer,
        px: Float,
        py: Float,
        pz: Float,
        yawDeg: Float,
        pitchDeg: Float,
        bankDeg: Float,
        zOffset: Float,
        flipY180: Boolean,
        sx: Float,
        sy: Float
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, px, py, pz)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, bankDeg, 0f, 0f, 1f)
        if (zOffset != 0f) {
            Matrix.translateM(modelMatrix, 0, 0f, 0f, zOffset)
        }
        if (flipY180) {
            Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
        }
        Matrix.scaleM(modelMatrix, 0, sx, sy, 1f)
        upload(shader, vpMatrix)
        mesh.draw(shader)
    }

    /**
     * Translucent 3D rounded-square acrylic rim matching `sdRoundedBox(uv, vec2(0.76, 0.76), 0.18)`.
     * Features semi-transparent colored side walls, bright chamfered front/back bevel rims, and a
     * glowing inner center seam so orbiting slowly around a pickup clearly reveals its 3D depth!
     */
    private fun buildPickupSlabRimMesh(color: Color4) = MeshBuilder().apply {
        val halfS = 0.76f
        val r = 0.18f
        val halfThick = 0.14f
        val arcSteps = 5
        val contour = ArrayList<Pair<Float, Float>>(4 * (arcSteps + 1))
        val corners = arrayOf(
            Triple(halfS - r, halfS - r, 0f),
            Triple(-halfS + r, halfS - r, (PI * 0.5).toFloat()),
            Triple(-halfS + r, -halfS + r, PI.toFloat()),
            Triple(halfS - r, -halfS + r, (PI * 1.5).toFloat())
        )
        for ((cx, cy, startA) in corners) {
            for (k in 0..arcSteps) {
                val a = startA + (PI * 0.5).toFloat() * (k.toFloat() / arcSteps)
                contour.add((cx + cos(a) * r) to (cy + sin(a) * r))
            }
        }

        val sideMat = VertexMaterial(0.20f, 0.18f, emissive = 1.65f, clearCoat = 0.45f)
        val bevelMat = VertexMaterial(0.10f, 0.12f, emissive = 2.65f, clearCoat = 0.65f)
        val sideCol = color.brighten(1.06f).withAlpha(0.42f)
        val bevelCol = Color4(
            r = (color.r * 0.35f + 0.65f).coerceIn(0f, 1f),
            g = (color.g * 0.35f + 0.65f).coerceIn(0f, 1f),
            b = (color.b * 0.35f + 0.65f).coerceIn(0f, 1f),
            a = 0.78f
        )
        val seamCol = bevelCol.withAlpha(0.68f)

        val bevelIn = 0.96f
        val bevelZ = halfThick * 0.86f
        val n = contour.size
        for (i in 0 until n) {
            val (x0, y0) = contour[i]
            val (x1, y1) = contour[(i + 1) % n]

            // Main translucent acrylic side wall
            addDoubleSidedQuad(
                Vec3(x0, y0, -bevelZ),
                Vec3(x1, y1, -bevelZ),
                Vec3(x1, y1, bevelZ),
                Vec3(x0, y0, bevelZ),
                sideCol,
                sideMat
            )
            // Front luminous chamfer bevel connecting side wall cleanly to front face
            addDoubleSidedQuad(
                Vec3(x0, y0, bevelZ),
                Vec3(x1, y1, bevelZ),
                Vec3(x1 * bevelIn, y1 * bevelIn, halfThick),
                Vec3(x0 * bevelIn, y0 * bevelIn, halfThick),
                bevelCol,
                bevelMat
            )
            // Rear luminous chamfer bevel connecting side wall cleanly to rear face
            addDoubleSidedQuad(
                Vec3(x0 * bevelIn, y0 * bevelIn, -halfThick),
                Vec3(x1 * bevelIn, y1 * bevelIn, -halfThick),
                Vec3(x1, y1, -bevelZ),
                Vec3(x0, y0, -bevelZ),
                bevelCol,
                bevelMat
            )
            // Subtle crisp mid-core glowing line running along the center of the side thickness
            addDoubleSidedQuad(
                Vec3(x0 * 1.005f, y0 * 1.005f, -0.016f),
                Vec3(x1 * 1.005f, y1 * 1.005f, -0.016f),
                Vec3(x1 * 1.005f, y1 * 1.005f, 0.016f),
                Vec3(x0 * 1.005f, y0 * 1.005f, 0.016f),
                seamCol,
                bevelMat
            )
        }
    }.build()

    private fun buildDebrisShardMesh(color: Color4, material: VertexMaterial) = MeshBuilder().apply {
        val p0 = Vec3(-0.22f, -0.04f, -0.18f)
        val p1 = Vec3(0.24f, 0.02f, -0.10f)
        val p2 = Vec3(0.14f, 0.05f, 0.22f)
        val p3 = Vec3(-0.12f, -0.02f, 0.16f)
        addDoubleSidedQuad(p0, p1, p2, p3, color, material)
    }.build()
}
