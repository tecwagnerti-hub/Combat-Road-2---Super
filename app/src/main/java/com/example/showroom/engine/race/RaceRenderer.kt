package com.example.showroom.engine.race

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.showroom.engine.geometry.CarMeshGenerator
import com.example.showroom.engine.geometry.GeneratedCarMeshes
import com.example.showroom.engine.gl.GlMeshBuffer
import com.example.showroom.engine.gl.ShaderProgram
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.SHOWROOM_PAINTS
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SpoilerStyle
import java.util.Collections
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private class SparkParticle(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.35f
)

private data class RacePrebuiltAssets(
    val horizon: GeneratedHorizon,
    val initialChunks: List<GeneratedTrackChunk>,
    val playerMeshes: GeneratedCarMeshes,
    val rivalMeshes: List<GeneratedCarMeshes>
)

private class GlTrackChunk(chunk: GeneratedTrackChunk) {
    val index: Int = chunk.index
    val asphalt = GlMeshBuffer(chunk.asphalt)
    val roadDetails = GlMeshBuffer(chunk.roadDetails)
    val props = GlMeshBuffer(chunk.props)
    val emissives = GlMeshBuffer(chunk.emissives)

    fun release() {
        asphalt.release()
        roadDetails.release()
        props.release()
        emissives.release()
    }
}

private class GlCarBundle(meshes: GeneratedCarMeshes) {
    val body = GlMeshBuffer(meshes.body)
    val wheel = GlMeshBuffer(meshes.wheelSpin)
    val caliper = GlMeshBuffer(meshes.caliper)
    val shadow = GlMeshBuffer(meshes.contactShadow)
}

/**
 * High-FPS OpenGL ES race renderer for the Interlagos-inspired test circuit.
 * Renders crisp unlit ground-hugging contact AO shadows aligned to road slope/bank
 * and follows real 3D velocity & drift angles seamlessly.
 */
class RaceRenderer(
    private val playerBuild: CarBuildConfig,
    private val totalLaps: Int = 3,
    private val onHudSnapshot: (RaceHudSnapshot) -> Unit,
    private val onAudioTick: (RaceHudSnapshot, Int, Int, Float) -> Unit = { _, _, _, _ -> }
) : GLSurfaceView.Renderer {

    private val shader = ShaderProgram()
    val track = InterlagosTrack()
    val physics = RacePhysicsEngine(track, playerBuild.carId, playerBuild.spoilerStyle, totalLaps)

    // Reusable matrices (zero per-frame heap allocations)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val shadowMatrix = FloatArray(16)
    private val shadowProjMatrix = FloatArray(16)
    private val shadowWheelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(9)
    private val baseCarMatrix = FloatArray(16)
    private val roadCarMatrix = FloatArray(16)
    private val suspCarMatrix = FloatArray(16)

    // Scene GPU buffers (chunk-streamed around player!)
    private var horizonBuffer: GlMeshBuffer? = null
    private var skyDomeBuffer: GlMeshBuffer? = null
    private var nitroFlameBuffer: GlMeshBuffer? = null
    private var sparkShardBuffer: GlMeshBuffer? = null
    private var scratchDecalBuffer: GlMeshBuffer? = null
    private var playerCarBundle: GlCarBundle? = null
    private val rivalBundles = ArrayList<GlCarBundle>(3)

    private val activeChunks = HashMap<Int, GlTrackChunk>(8)
    private val pendingChunkUploads = ConcurrentLinkedQueue<GeneratedTrackChunk>()
    private val inFlightChunks = Collections.synchronizedSet(HashSet<Int>())
    private val chunkExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            runnable.run()
        }.apply {
            name = "RaceChunkStreamer"
            isDaemon = true
        }
    }

    @Volatile private var prebuiltAssets: RacePrebuiltAssets? = null
    @Volatile private var initStage: Int = 0 // 0=fast clear frame, 1=compile shader, 2=ready
    private val warmupRunning = AtomicBoolean(false)
    private val rivalBuilds: List<CarBuildConfig> = physics.rivals.map { rival ->
        val paint = SHOWROOM_PAINTS.firstOrNull { it.hex == rival.paintHex } ?: SHOWROOM_PAINTS[1]
        CarBuildConfig(
            carId = rival.carId,
            paint = paint,
            rimStyle = rival.carId.defaultRim,
            spoilerStyle = SpoilerStyle.GT_WING
        )
    }

    init {
        startWarmupIfNeeded()
    }

    private fun activeChunkWindow(centerChunk: Int): Set<Int> {
        val n = TrackMeshGenerator.NUM_CHUNKS
        val set = HashSet<Int>(6)
        for (offset in -1..3) {
            set.add((centerChunk + offset + n) % n)
        }
        return set
    }

    private fun chunkIndexForProgress(progress: Float): Int {
        val n = TrackMeshGenerator.NUM_CHUNKS
        val wrapped = ((progress % 1f) + 1f) % 1f
        return (wrapped * n).toInt().coerceIn(0, n - 1)
    }

    private fun startWarmupIfNeeded() {
        if (prebuiltAssets != null) return
        if (!warmupRunning.compareAndSet(false, true)) return
        Thread {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            try {
                if (prebuiltAssets == null) {
                    val horizon = TrackMeshGenerator.generateHorizon(track)
                    val startChunk = chunkIndexForProgress(physics.trackProgress)
                    val initialChunks = activeChunkWindow(startChunk).map { idx ->
                        TrackMeshGenerator.generateChunk(track, idx)
                    }
                    val playerMeshes = CarMeshGenerator.generate(playerBuild)
                    val rMeshes = rivalBuilds.map { CarMeshGenerator.generate(it) }
                    prebuiltAssets = RacePrebuiltAssets(horizon, initialChunks, playerMeshes, rMeshes)
                }
            } finally {
                warmupRunning.set(false)
            }
        }.apply {
            name = "RaceMeshWarmup"
            isDaemon = true
            start()
        }
    }

    // Zero-allocation spark particle pool & emitter timer
    private val sparks = Array(56) { SparkParticle() }
    private var sparkSpawnAccum = 0f
    private var sparkCursor = 0
    private var sparkSeed = 1337u

    // Camera state
    @Volatile var cameraMode: RaceCameraMode = RaceCameraMode.CHASE_DYNAMIC
    @Volatile var isPaused: Boolean = false
    @Volatile private var inputState: RaceInput = RaceInput()
    @Volatile private var pendingNitroTrigger: Boolean = false
    @Volatile private var pendingReset: Boolean = false

    private var camPos = Vec3(0f, 18f, 40f)
    private var camLook = Vec3(0f, 15f, 65f)
    private var camFov = 54f
    private var camYawSmoothed = 0f
    private var camDistSmoothed = 6.95f
    private var camHeightSmoothed = 2.68f
    private var camSlopeSmoothed = 0f
    private var camDtSmoothed = 1f / 60f
    private var hasInitializedCam = false

    private var lastFrameNanos = 0L
    private var elapsedTime = 0f
    private var hudTimer = 0f
    private var aspectRatio = 1.77f

    fun updateInput(input: RaceInput) {
        inputState = input
    }

    fun requestNitro() {
        pendingNitroTrigger = true
    }

    fun requestRestart() {
        pendingReset = true
    }

    fun release() {
        chunkExecutor.shutdownNow()
    }

    fun cycleCameraMode(): RaceCameraMode {
        val all = RaceCameraMode.entries
        val next = all[(all.indexOf(cameraMode) + 1) % all.size]
        cameraMode = next
        return next
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        horizonBuffer = null
        skyDomeBuffer = null
        nitroFlameBuffer = null
        sparkShardBuffer = null
        scratchDecalBuffer = null
        playerCarBundle = null
        rivalBundles.clear()
        // EGL context was lost/recreated; drop stale chunk references without deleting dead GL handles
        activeChunks.clear()
        pendingChunkUploads.clear()
        inFlightChunks.clear()
        initStage = 0
        lastFrameNanos = System.nanoTime()
        hasInitializedCam = false
        startWarmupIfNeeded()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val safeH = if (height <= 0) 1 else height
        aspectRatio = width.toFloat() / safeH.toFloat()
        GLES20.glViewport(0, 0, width, safeH)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClearColor(0.11f, 0.13f, 0.20f, 1f)
        if (initStage == 0) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
            initStage = 1
            lastFrameNanos = System.nanoTime()
            return
        }
        if (initStage == 1) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
            shader.compile()
            initStage = 2
            lastFrameNanos = System.nanoTime()
            return
        }
        if (horizonBuffer == null) {
            val ready = prebuiltAssets
            if (ready == null) {
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
                return
            }
            prebuiltAssets = null
            horizonBuffer = GlMeshBuffer(ready.horizon.horizon)
            skyDomeBuffer = GlMeshBuffer(ready.horizon.skyDome)
            activeChunks.clear()
            for (chunkData in ready.initialChunks) {
                activeChunks[chunkData.index] = GlTrackChunk(chunkData)
            }
            nitroFlameBuffer = GlMeshBuffer(buildNitroFlamesMesh())
            sparkShardBuffer = GlMeshBuffer(buildSparkShardMesh())
            scratchDecalBuffer = GlMeshBuffer(buildScratchDecalMesh())
            playerCarBundle = GlCarBundle(ready.playerMeshes)
            rivalBundles.clear()
            for (rMesh in ready.rivalMeshes) {
                rivalBundles.add(GlCarBundle(rMesh))
            }
            lastFrameNanos = System.nanoTime()
        }

        val now = System.nanoTime()
        val rawDt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.002f, 0.045f)
        lastFrameNanos = now
        // Smooth frame-time micro-jitter so physics & camera advance fluidly on every refresh rate
        camDtSmoothed += (rawDt - camDtSmoothed) * 0.25f
        val dt = camDtSmoothed.coerceIn(0.004f, 0.040f)

        if (pendingReset) {
            pendingReset = false
            physics.reset()
            hasInitializedCam = false
            for (s in sparks) s.active = false
            sparkSpawnAccum = 0f
        }

        if (!isPaused) {
            elapsedTime += dt
            val nitroReq = pendingNitroTrigger
            pendingNitroTrigger = false
            physics.step(dt, inputState.copy(nitroRequested = nitroReq || inputState.nitroRequested))
            updateSparks(dt)
        }

        updateChunkStreaming()
        updateCamera(dt)

        Matrix.perspectiveM(projMatrix, 0, camFov, aspectRatio, 0.35f, 2800f)
        Matrix.setLookAtM(viewMatrix, 0, camPos.x, camPos.y, camPos.z, camLook.x, camLook.y, camLook.z, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)

        GLES20.glUseProgram(shader.programId)
        uploadGoldenHourUniforms()

        // 1. Seamless 360° Sunset Sky Dome centered on camera (no depth write, zero fog!)
        GLES20.glDepthMask(false)
        GLES20.glUniform1f(shader.uFogDensity, 0f)
        GLES20.glUniform1f(shader.uRoadPass, 0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camPos.x, camPos.y - 28f, camPos.z)
        uploadMatrices(modelMatrix)
        skyDomeBuffer?.draw(shader)
        GLES20.glDepthMask(true)

        // 2. Horizon + active streamed track chunks ONLY (5 of 18 chunks loaded around car!)
        GLES20.glUniform1f(shader.uFogDensity, 0.00085f)
        Matrix.setIdentityM(modelMatrix, 0)
        uploadMatrices(modelMatrix)

        GLES20.glUniform1f(shader.uRoadPass, 0f)
        horizonBuffer?.draw(shader)

        GLES20.glUniform1f(shader.uRoadPass, 1f)
        for (chunk in activeChunks.values) {
            chunk.asphalt.draw(shader)
        }
        GLES20.glUniform1f(shader.uRoadPass, 0f)
        for (chunk in activeChunks.values) {
            chunk.roadDetails.draw(shader)
            chunk.props.draw(shader)
            chunk.emissives.draw(shader)
        }

        // 3. Draw 3 AI Rival Cars
        physics.rivals.forEachIndexed { idx, rival ->
            val bundle = rivalBundles.getOrNull(idx) ?: return@forEachIndexed
            drawCar(
                bundle = bundle,
                carId = rival.carId,
                pos = rival.position,
                groundY = rival.groundY,
                roadPitchDeg = rival.roadPitchDeg,
                roadBankDeg = rival.roadBankDeg,
                yawDeg = rival.yawDeg,
                pitchDeg = rival.pitchDeg,
                rollDeg = rival.rollDeg,
                steerDeg = rival.steerVisualDeg,
                wheelSpinDeg = rival.wheelSpinDeg,
                showNitro = false
            )
        }

        // 4. Draw Player's Customized Car (blinks while intangible during hard-crash recovery!)
        if (physics.isRespawnBlinkVisible) {
            playerCarBundle?.let { bundle ->
                drawCar(
                    bundle = bundle,
                    carId = physics.playerCarId,
                    pos = physics.renderPosition,
                    groundY = physics.renderGroundY,
                    roadPitchDeg = physics.renderRoadPitchDeg,
                    roadBankDeg = physics.renderRoadBankDeg,
                    yawDeg = physics.renderYawDeg,
                    pitchDeg = physics.renderPitchDeg,
                    rollDeg = physics.renderRollDeg,
                    steerDeg = physics.renderSteerVisualDeg,
                    wheelSpinDeg = physics.wheelSpinDeg,
                    showNitro = physics.nitroActive,
                    showScratches = true
                )
            }
        }

        // 5. Draw bright 3D scrape spark streaks bursting off the guardrail contact corner
        drawSparks()

        hudTimer += dt
        if (hudTimer >= 0.048f) {
            hudTimer = 0f
            val snap = physics.buildHudSnapshot(cameraMode)
            onHudSnapshot(snap)
            onAudioTick(snap, physics.shiftEventSeq, physics.collisionEventSeq, physics.lastCollisionIntensity)
        }
    }

    private fun updateChunkStreaming() {
        val currentChunk = chunkIndexForProgress(physics.trackProgress)
        val needed = activeChunkWindow(currentChunk)

        // 1. Upload at most 1 queued chunk per frame to avoid frame spikes
        val ready = pendingChunkUploads.poll()
        if (ready != null) {
            inFlightChunks.remove(ready.index)
            if (ready.index in needed && !activeChunks.containsKey(ready.index)) {
                activeChunks[ready.index] = GlTrackChunk(ready)
            }
        }

        // 2. Release GPU VBOs for distant chunks outside the active window
        val it = activeChunks.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next()
            if (entry.key !in needed) {
                entry.value.release()
                it.remove()
            }
        }

        // 3. Request missing chunks inside the active window on the background worker
        for (idx in needed) {
            if (!activeChunks.containsKey(idx) && inFlightChunks.add(idx)) {
                chunkExecutor.execute {
                    try {
                        val generated = TrackMeshGenerator.generateChunk(track, idx)
                        pendingChunkUploads.offer(generated)
                    } catch (_: Throwable) {
                        inFlightChunks.remove(idx)
                    }
                }
            }
        }
    }

    private fun updateCamera(dt: Float) {
        val targetPos = physics.renderPosition
        val carYaw = physics.renderYawDeg
        // NFS / Blur style chase camera: stays locked onto chassis heading with gentle drift swing
        // and ZERO world-space lag along the forward axis (eliminates forward/back jitter completely!).
        val speed = physics.speedMs
        val targetYaw = if (speed > 10f && physics.forwardSpeedMs > 5f && cameraMode != RaceCameraMode.HOOD) {
            val velYawDeg = Math.toDegrees(atan2(physics.velX.toDouble(), physics.velZ.toDouble())).toFloat()
            val driftSwing = ((abs(physics.slipAngleDeg) - 8f) / 24f).coerceIn(0f, 1f) * 0.22f
            carYaw + wrapAngleDeg(velYawDeg - carYaw) * driftSwing
        } else {
            carYaw
        }

        val nitroSurge = if (physics.nitroActive) 1.0f else 0.0f
        val colShakeAmt = physics.collisionCameraShake
        val shake = if ((physics.nitroActive || colShakeAmt > 0.01f) && !isPaused) {
            Vec3(
                sin(elapsedTime * 68f) * (0.025f * nitroSurge + 0.12f * colShakeAmt),
                cos(elapsedTime * 52f) * (0.020f * nitroSurge + 0.08f * colShakeAmt),
                0f
            )
        } else {
            Vec3.ZERO
        }

        val targetSlope = -sin(physics.renderRoadPitchDeg * (PI.toFloat() / 180f)) * 2.0f
        val (targetDist, targetHeight, targetLookDist, targetLookY, desiredFov) = when (cameraMode) {
            RaceCameraMode.CHASE_DYNAMIC -> floatArrayOf(
                6.85f + nitroSurge * 0.55f + (speed * 0.008f).coerceAtMost(0.65f),
                2.64f,
                12.5f,
                1.08f,
                52f + (speed * 0.14f) + (nitroSurge * 10f)
            )
            RaceCameraMode.CHASE_CLOSE -> floatArrayOf(
                5.15f + nitroSurge * 0.35f,
                2.04f,
                13.0f,
                0.96f,
                57f + (speed * 0.13f) + (nitroSurge * 11f)
            )
            RaceCameraMode.HOOD -> floatArrayOf(
                -0.62f,
                1.24f,
                24.0f,
                1.05f,
                66f + (nitroSurge * 9f)
            )
            RaceCameraMode.HELI -> floatArrayOf(
                12.6f,
                11.2f,
                6.5f,
                0.6f,
                50f + (nitroSurge * 7f)
            )
        }

        if (!hasInitializedCam) {
            camYawSmoothed = targetYaw
            camDistSmoothed = targetDist
            camHeightSmoothed = targetHeight
            camSlopeSmoothed = targetSlope
            camFov = desiredFov
            hasInitializedCam = true
        } else {
            val yawDiff = wrapAngleDeg(targetYaw - camYawSmoothed)
            val yawFollowRate = when (cameraMode) {
                RaceCameraMode.HOOD -> 26.0
                RaceCameraMode.HELI -> 7.5
                else -> 14.0 // Firm crisp follow — car turns immediately on screen!
            }
            camYawSmoothed += yawDiff * (1f - kotlin.math.exp(-dt * yawFollowRate)).toFloat()
            val relDamp = (1f - kotlin.math.exp(-dt * 10.0)).toFloat()
            camDistSmoothed += (targetDist - camDistSmoothed) * relDamp
            camHeightSmoothed += (targetHeight - camHeightSmoothed) * relDamp
            camSlopeSmoothed += (targetSlope - camSlopeSmoothed) * relDamp
            camFov += (desiredFov.coerceIn(48f, 76f) - camFov) * (1f - kotlin.math.exp(-dt * 8.0)).toFloat()
        }

        val yawRad = camYawSmoothed * (PI.toFloat() / 180f)
        val fwd = Vec3(sin(yawRad), 0f, cos(yawRad))
        // Directly anchored in car-relative coordinates -> 100% stutter-free forward motion!
        val hOffset = if (cameraMode == RaceCameraMode.CHASE_DYNAMIC) -camSlopeSmoothed * 0.35f else 0f
        camPos = targetPos - fwd * camDistSmoothed + Vec3(0f, camHeightSmoothed + hOffset, 0f) + shake
        camLook = targetPos + fwd * targetLookDist + Vec3(0f, targetLookY + camSlopeSmoothed * 0.72f, 0f)
    }

    private fun drawCar(
        bundle: GlCarBundle,
        carId: ShowroomCarId,
        pos: Vec3,
        groundY: Float,
        roadPitchDeg: Float,
        roadBankDeg: Float,
        yawDeg: Float,
        pitchDeg: Float,
        rollDeg: Float,
        steerDeg: Float,
        wheelSpinDeg: Float,
        showNitro: Boolean,
        showScratches: Boolean = false
    ) {
        val zFront = carId.wheelBase * 0.5f
        val zRear = -carId.wheelBase * 0.5f
        val trackX = carId.trackHalfWidth
        val wheelY = carId.wheelRadius
        val wheelOffsets = listOf(
            Triple(trackX, zFront, steerDeg),
            Triple(-trackX, zFront, steerDeg),
            Triple(trackX, zRear, 0f),
            Triple(-trackX, zRear, 0f)
        )

        // 1. REAL Stencil-Masked Planar Projected Car-Silhouette Shadow (exact roof, wing, mirrors & 4 wheels!)
        // Road-plane root transform sitting cleanly at groundY beneath the car
        Matrix.setIdentityM(shadowMatrix, 0)
        Matrix.translateM(shadowMatrix, 0, pos.x, groundY + 0.048f, pos.z)
        Matrix.rotateM(shadowMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(shadowMatrix, 0, roadPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(shadowMatrix, 0, roadBankDeg, 0f, 0f, 1f)

        // Build planar sun-projection skew in car-local frame (matches Lsun = 0.46, 0.80, 0.39)
        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val cy = cos(yawRad); val sy = sin(yawRad)
        val worldSunX = 0.46f; val worldSunY = 0.80f; val worldSunZ = 0.39f
        val localSunX = worldSunX * cy - worldSunZ * sy
        val localSunZ = worldSunX * sy + worldSunZ * cy
        val sx = localSunX / worldSunY
        val sz = localSunZ / worldSunY

        Matrix.setIdentityM(shadowProjMatrix, 0)
        shadowProjMatrix[4] = -sx   // x' = x - sx * y
        shadowProjMatrix[5] = 0.0f  // flatten onto road tangent plane y' = 0
        shadowProjMatrix[6] = -sz   // z' = z - sz * y

        // Include dynamic suspension lift/squat/roll in the cast shadow!
        val suspLift = (pos.y - groundY).coerceAtLeast(0.02f)
        val suspPitch = pitchDeg - roadPitchDeg
        val suspRoll = rollDeg - roadBankDeg
        Matrix.setIdentityM(suspCarMatrix, 0)
        Matrix.translateM(suspCarMatrix, 0, 0f, suspLift, 0f)
        Matrix.rotateM(suspCarMatrix, 0, suspPitch, 1f, 0f, 0f)
        Matrix.rotateM(suspCarMatrix, 0, suspRoll, 0f, 0f, 1f)

        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glPolygonOffset(-2.0f, -2.0f)
        GLES20.glUniform1f(shader.uShadowPass, 1f)

        // Tight 4-tire contact AO patches right beneath the rubber
        uploadMatrices(shadowMatrix)
        bundle.shadow.draw(shader)

        // Stencil-masked exact projected car silhouette (GL_INCR turns 0 -> 1 so overlaps NEVER double-darken!)
        GLES20.glEnable(GLES20.GL_STENCIL_TEST)
        GLES20.glStencilMask(0xFF)
        GLES20.glStencilFunc(GLES20.GL_EQUAL, 0, 0xFF)
        GLES20.glStencilOp(GLES20.GL_KEEP, GLES20.GL_KEEP, GLES20.GL_INCR)

        // Project car body mesh
        Matrix.multiplyMM(modelMatrix, 0, shadowMatrix, 0, shadowProjMatrix, 0)
        Matrix.multiplyMM(shadowWheelMatrix, 0, modelMatrix, 0, suspCarMatrix, 0)
        uploadMatrices(shadowWheelMatrix)
        bundle.body.draw(shader)

        // Project all 4 steering/spinning wheel meshes
        for ((wx, wz, sDeg) in wheelOffsets) {
            val isLeft = wx < 0f
            System.arraycopy(shadowWheelMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, wx, wheelY, wz)
            if (sDeg != 0f) Matrix.rotateM(modelMatrix, 0, sDeg, 0f, 1f, 0f)
            if (isLeft) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            uploadMatrices(modelMatrix)
            bundle.wheel.draw(shader)
        }

        GLES20.glDisable(GLES20.GL_STENCIL_TEST)
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glUniform1f(shader.uShadowPass, 0f)
        GLES20.glDepthMask(true)

        // 2. Grounded road-plane matrix for the 4 wheels + calipers (tires stay planted flat on asphalt!)
        Matrix.setIdentityM(roadCarMatrix, 0)
        Matrix.translateM(roadCarMatrix, 0, pos.x, groundY + 0.03f, pos.z)
        Matrix.rotateM(roadCarMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(roadCarMatrix, 0, roadPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(roadCarMatrix, 0, roadBankDeg, 0f, 0f, 1f)

        // 2b. Sprung chassis matrix (subtle supercar squat, dive & roll above the grounded tires!)
        Matrix.setIdentityM(baseCarMatrix, 0)
        Matrix.translateM(baseCarMatrix, 0, pos.x, pos.y, pos.z)
        Matrix.rotateM(baseCarMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(baseCarMatrix, 0, pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(baseCarMatrix, 0, rollDeg, 0f, 0f, 1f)

        uploadMatrices(baseCarMatrix)
        bundle.body.draw(shader)

        // 3. NFS-style glowing twin exhaust Nitro flames shooting straight backward along -Z
        if (showNitro) {
            val flicker = 0.85f + 0.35f * sin(elapsedTime * 75f)
            System.arraycopy(baseCarMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, 0f, 0.30f, -2.26f)
            Matrix.scaleM(modelMatrix, 0, 1f, 1f, flicker)
            uploadMatrices(modelMatrix)
            nitroFlameBuffer?.draw(shader)
        }

        // 3b. Bare-metal scraped corner scuffs revealed cleanly after brushing guardrails
        if (showScratches) {
            drawCornerScratches(carId)
        }

        // 4. Four grounded wheels + upright brake calipers
        for ((wx, wz, sDeg) in wheelOffsets) {
            val isLeft = wx < 0f
            System.arraycopy(roadCarMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, wx, wheelY, wz)
            if (sDeg != 0f) Matrix.rotateM(modelMatrix, 0, sDeg, 0f, 1f, 0f)
            if (isLeft) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            val spinDir = if (isLeft) -wheelSpinDeg else wheelSpinDeg
            Matrix.rotateM(modelMatrix, 0, spinDir, 1f, 0f, 0f)
            uploadMatrices(modelMatrix)
            bundle.wheel.draw(shader)

            System.arraycopy(roadCarMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, wx, wheelY, wz)
            if (sDeg != 0f) Matrix.rotateM(modelMatrix, 0, sDeg, 0f, 1f, 0f)
            if (isLeft) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            uploadMatrices(modelMatrix)
            bundle.caliper.draw(shader)
        }
    }

    private fun buildNitroFlamesMesh() = MeshBuilder().apply {
        val outerCyan = Color4.fromHex(0x22D3EE)
        val coreWhite = Color4.fromHex(0xF0FCFF)
        val emStrong = VertexMaterial(0f, 0.2f, emissive = 2.4f, clearCoat = 0f)
        for (sign in listOf(-1f, 1f)) {
            val ox = sign * 0.34f
            addStrut(Vec3(ox, 0f, 0.04f), Vec3(ox, 0f, -1.35f), radius = 0.072f, sides = 6, color = outerCyan, material = emStrong)
            addStrut(Vec3(ox, 0f, 0.04f), Vec3(ox, 0f, -0.78f), radius = 0.042f, sides = 6, color = coreWhite, material = emStrong)
        }
    }.build()

    private fun buildSparkShardMesh() = MeshBuilder().apply {
        val coreWhite = Color4.fromHex(0xFFFBE0)
        val midGold = Color4.fromHex(0xFFC12E)
        val tailOrange = Color4.fromHex(0xFF5A00)
        val em = VertexMaterial(0f, 0.1f, emissive = 3.2f, clearCoat = 0f)
        // Tapered glowing streak oriented along +Z (no raw cube!)
        addLoft(
            rings = listOf(
                listOf(Vec3(0f, 0.018f, 0.24f), Vec3(0.018f, 0f, 0.24f), Vec3(0f, -0.018f, 0.24f), Vec3(-0.018f, 0f, 0.24f)),
                listOf(Vec3(0f, 0.012f, 0.02f), Vec3(0.012f, 0f, 0.02f), Vec3(0f, -0.012f, 0.02f), Vec3(-0.012f, 0f, 0.02f)),
                listOf(Vec3(0f, 0.004f, -0.26f), Vec3(0.004f, 0f, -0.26f), Vec3(0f, -0.004f, -0.26f), Vec3(-0.004f, 0f, -0.26f))
            ),
            color = midGold,
            material = em,
            closedRing = true,
            capStart = true,
            capEnd = true,
            ringColorFn = { rIdx, _ ->
                when (rIdx) {
                    0 -> coreWhite
                    1 -> midGold
                    else -> tailOrange
                }
            }
        )
    }.build()

    private fun buildScratchDecalMesh() = MeshBuilder().apply {
        val bareMetal = Color4.fromHex(0xC2C9D2)
        val deepScuff = Color4.fromHex(0x454B54)
        val metalMat = VertexMaterial(metallic = 0.85f, roughness = 0.34f, emissive = 0f, clearCoat = 0f)
        val scuffMat = VertexMaterial(metallic = 0.22f, roughness = 0.82f, emissive = 0f, clearCoat = 0f)
        // Cluster of 4 sleek horizontal scrape streaks hugging the bumper corner flank
        for (i in 0..3) {
            val yOff = -0.048f + i * 0.032f
            val len = 0.14f + (i % 2) * 0.07f
            addStrut(
                Vec3(0f, yOff, -len),
                Vec3(0f, yOff + (i - 1.5f) * 0.008f, len),
                radius = if (i % 2 == 0) 0.009f else 0.006f,
                sides = 4,
                color = if (i % 2 == 0) bareMetal else deepScuff,
                material = if (i % 2 == 0) metalMat else scuffMat
            )
        }
    }.build()

    private fun nextRand01(): Float {
        sparkSeed = sparkSeed * 1664525u + 1013904223u
        return ((sparkSeed shr 8) and 0xFFFFu).toFloat() / 65535f
    }

    private fun updateSparks(dt: Float) {
        val intensity = physics.scrapeIntensity
        if (intensity > 0.06f) {
            sparkSpawnAccum += dt * (28f + intensity * 85f)
            val origin = physics.scrapeWorldPos
            val nx = physics.scrapeNormalX
            val nz = physics.scrapeNormalZ
            val tx = physics.scrapeTangentX
            val tz = physics.scrapeTangentZ
            while (sparkSpawnAccum >= 1f) {
                sparkSpawnAccum -= 1f
                val s = sparks[sparkCursor]
                sparkCursor = (sparkCursor + 1) % sparks.size
                val spreadN = 1.8f + nextRand01() * 5.2f * intensity
                val spreadT = 7.0f + nextRand01() * 14.0f * intensity
                val spreadY = 1.6f + nextRand01() * 4.8f * intensity
                s.active = true
                s.x = origin.x + (nextRand01() - 0.5f) * 0.16f
                s.y = origin.y + (nextRand01() - 0.5f) * 0.18f
                s.z = origin.z + (nextRand01() - 0.5f) * 0.16f
                s.vx = tx * spreadT + nx * spreadN + (nextRand01() - 0.5f) * 2.2f
                s.vy = spreadY
                s.vz = tz * spreadT + nz * spreadN + (nextRand01() - 0.5f) * 2.2f
                s.maxLife = 0.16f + nextRand01() * 0.24f
                s.life = s.maxLife
            }
        } else {
            sparkSpawnAccum = 0f
        }

        val roadBaseY = physics.groundY + 0.06f
        for (s in sparks) {
            if (!s.active) continue
            s.life -= dt
            if (s.life <= 0f) {
                s.active = false
                continue
            }
            s.vy -= 14.5f * dt
            s.x += s.vx * dt
            s.y += s.vy * dt
            s.z += s.vz * dt
            if (s.y < roadBaseY) {
                s.y = roadBaseY
                s.vy = kotlin.math.abs(s.vy) * 0.42f
                s.vx *= 0.80f
                s.vz *= 0.80f
            }
        }
    }

    private fun drawSparks() {
        val buf = sparkShardBuffer ?: return
        var anyActive = false
        for (s in sparks) {
            if (s.active) {
                anyActive = true
                break
            }
        }
        if (!anyActive) return

        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        for (s in sparks) {
            if (!s.active) continue
            val speed = sqrt(s.vx * s.vx + s.vy * s.vy + s.vz * s.vz).coerceAtLeast(0.1f)
            val horiz = sqrt(s.vx * s.vx + s.vz * s.vz).coerceAtLeast(0.01f)
            val yaw = Math.toDegrees(atan2(s.vx.toDouble(), s.vz.toDouble())).toFloat()
            val pitch = -Math.toDegrees(atan2(s.vy.toDouble(), horiz.toDouble())).toFloat()
            val lifeFrac = (s.life / s.maxLife).coerceIn(0.1f, 1f)
            val lenScale = (speed / 12f).coerceIn(0.55f, 2.35f) * (0.4f + 0.6f * lifeFrac)

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, s.x, s.y, s.z)
            Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
            Matrix.scaleM(modelMatrix, 0, lifeFrac, lifeFrac, lenScale)
            uploadMatrices(modelMatrix)
            buf.draw(shader)
        }
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    private fun drawCornerScratches(carId: ShowroomCarId) {
        val buf = scratchDecalBuffer ?: return
        val cw = carId.trackHalfWidth + 0.045f
        val czF = 1.90f
        val czR = -1.90f
        val cy = 0.42f

        // Note: in physics engine +right = (-cos(yaw), sin(yaw)) = mesh -X, so Left = +meshX, Right = -meshX
        val entries = arrayOf(
            Triple(cw, czF, physics.scratchFL),   // Front Left
            Triple(-cw, czF, physics.scratchFR),  // Front Right
            Triple(cw, czR, physics.scratchRL),   // Rear Left
            Triple(-cw, czR, physics.scratchRR)   // Rear Right
        )
        for ((lx, lz, wear) in entries) {
            if (wear <= 0.08f) continue
            val sc = (0.55f + wear * 0.85f).coerceAtMost(1.35f)
            System.arraycopy(baseCarMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, lx, cy, lz)
            val angleY = if (lz > 0f) (if (lx > 0f) -18f else 18f) else (if (lx > 0f) 16f else -16f)
            Matrix.rotateM(modelMatrix, 0, angleY, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 1f, 0.7f + wear * 0.5f, sc)
            uploadMatrices(modelMatrix)
            buf.draw(shader)
        }
    }

    private fun uploadGoldenHourUniforms() {
        val key = Color4.fromHex(0xFFE0B2)
        val fill = Color4.fromHex(0x7DA7D9)
        val rim = Color4.fromHex(0xFF7B2F)
        val fog = Color4.fromHex(0xB56E52)

        GLES20.glUniform3f(shader.uCameraPos, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform4f(shader.uKeyColor, key.r, key.g, key.b, 1.38f)
        GLES20.glUniform4f(shader.uFillColor, fill.r, fill.g, fill.b, 0.62f)
        GLES20.glUniform4f(shader.uRimColor, rim.r, rim.g, rim.b, 0.92f)
        GLES20.glUniform3f(shader.uFogColor, fog.r, fog.g, fog.b)
        GLES20.glUniform1f(shader.uFogDensity, 0.00085f)
        GLES20.glUniform1f(shader.uAmbientStrength, 0.28f)
        GLES20.glUniform1f(shader.uReflectionPass, 0f)
        GLES20.glUniform1f(shader.uShadowPass, 0f)
        GLES20.glUniform1f(shader.uRoadPass, 0f)
        GLES20.glUniform1f(shader.uTime, elapsedTime)
        GLES20.glUniform1f(shader.uRevIntensity, if (physics.nitroActive) 0.9f else 0f)
    }

    private fun uploadMatrices(model: FloatArray) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, model, 0)

        normalMatrix[0] = model[0]; normalMatrix[1] = model[1]; normalMatrix[2] = model[2]
        normalMatrix[3] = model[4]; normalMatrix[4] = model[5]; normalMatrix[5] = model[6]
        normalMatrix[6] = model[8]; normalMatrix[7] = model[9]; normalMatrix[8] = model[10]
        GLES20.glUniformMatrix3fv(shader.uNormalMatrix, 1, false, normalMatrix, 0)
    }

    private fun wrapAngleDeg(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }
}
