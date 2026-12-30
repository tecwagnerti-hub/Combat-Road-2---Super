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
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.model.SHOWROOM_PAINTS
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SpoilerStyle
import com.example.showroom.engine.scene.GameScene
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

private class PreparedTrackChunk(chunk: GeneratedTrackChunk) {
    val index: Int = chunk.index
    val asphaltVerts: Int = chunk.asphalt.vertexCount
    val asphaltBuf = GlMeshBuffer.packToDirectBuffer(chunk.asphalt)
    val detailsVerts: Int = chunk.roadDetails.vertexCount
    val detailsBuf = GlMeshBuffer.packToDirectBuffer(chunk.roadDetails)
    val propsVerts: Int = chunk.props.vertexCount
    val propsBuf = GlMeshBuffer.packToDirectBuffer(chunk.props)
    val emissivesVerts: Int = chunk.emissives.vertexCount
    val emissivesBuf = GlMeshBuffer.packToDirectBuffer(chunk.emissives)
}

private data class RacePrebuiltAssets(
    val horizon: GeneratedHorizon,
    val initialChunks: List<PreparedTrackChunk>,
    val playerMeshes: GeneratedCarMeshes,
    val rivalMeshes: List<GeneratedCarMeshes>
)

private class GlTrackChunk(prepared: PreparedTrackChunk) {
    val index: Int = prepared.index
    val asphalt = GlMeshBuffer(prepared.asphaltVerts, prepared.asphaltBuf)
    val roadDetails = GlMeshBuffer(prepared.detailsVerts, prepared.detailsBuf)
    val props = GlMeshBuffer(prepared.propsVerts, prepared.propsBuf)
    val emissives = GlMeshBuffer(prepared.emissivesVerts, prepared.emissivesBuf)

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

    fun release() {
        body.release()
        wheel.release()
        caliper.release()
        shadow.release()
    }
}

/**
 * High-FPS OpenGL ES race renderer for the Interlagos-inspired test circuit.
 * Renders crisp unlit ground-hugging contact AO shadows aligned to road slope/bank
 * and follows real 3D velocity & drift angles seamlessly.
 */
class RaceRenderer(
    private val playerBuild: CarBuildConfig,
    private val totalLaps: Int = 3,
    private val raceMode: RaceMode = RaceMode.CIRCUIT,
    private val onHudSnapshot: (RaceHudSnapshot) -> Unit,
    private val onAudioTick: (RaceHudSnapshot, Int, Int, Float) -> Unit = { _, _, _, _ -> },
    private val onCombatEvents: (CombatEventState, Float) -> Unit = { _, _ -> },
    private val onLoadingProgress: (Float, String, Boolean) -> Unit = { _, _, _ -> },
    private val autoWarmup: Boolean = true
) : GLSurfaceView.Renderer, GameScene {

    private val shader = ShaderProgram()
    val track = InterlagosTrack()
    val physics = RacePhysicsEngine(track, playerBuild.carId, playerBuild.spoilerStyle, totalLaps, raceMode)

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
    private val bagWorldAnchor = FloatArray(4)
    private val bagClipPos = FloatArray(4)
    private val mirrorProjMatrix = FloatArray(16)
    private val mirrorViewMatrix = FloatArray(16)
    private val mirrorVpMatrix = FloatArray(16)
    private var bagScreenX = 0.5f
    private var bagScreenY = 0.72f
    private var bagScreenVisible = true

    // Scene GPU buffers (chunk-streamed around player!)
    private var horizonBuffer: GlMeshBuffer? = null
    private var skyDomeBuffer: GlMeshBuffer? = null
    private var nitroFlameBuffer: GlMeshBuffer? = null
    private var sparkShardBuffer: GlMeshBuffer? = null
    private var scratchDecalBuffer: GlMeshBuffer? = null
    private var mirrorMaskBuffer: GlMeshBuffer? = null
    private var brakeGlowBuffer: GlMeshBuffer? = null
    private var playerCarBundle: GlCarBundle? = null
    private val rivalBundles = ArrayList<GlCarBundle>(3)
    private val combatEffects = CombatEffects3D(playerBuild.paint.hex)
    private val pendingCombatActions = ConcurrentLinkedQueue<() -> Unit>()
    private var lastCrashBounceSeq = 0

    private val chunkBounds = TrackMeshGenerator.computeChunkBounds(track, TrackMeshGenerator.NUM_CHUNKS)
    private val chunkVisible = BooleanArray(TrackMeshGenerator.NUM_CHUNKS)
    private val activeChunkSlots = arrayOfNulls<GlTrackChunk>(TrackMeshGenerator.NUM_CHUNKS)
    private val pendingChunkUploads = ConcurrentLinkedQueue<PreparedTrackChunk>()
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

    @Volatile private var disposed: Boolean = false
    private var pendingUpdateApplied: Boolean = false
    private var lastRawDt: Float = 1f / 60f

    init {
        if (autoWarmup) {
            startWarmupIfNeeded()
        }
    }

    private fun isInSplineWindow(idx: Int, centerChunk: Int, behind: Int, ahead: Int): Boolean {
        val n = TrackMeshGenerator.NUM_CHUNKS
        val delta = (idx - centerChunk + n) % n
        return delta <= ahead || delta >= (n - behind)
    }

    private fun distSqToChunkEdge(idx: Int, px: Float, pz: Float): Float {
        val b = chunkBounds[idx]
        val dx = px - b.centerX
        val dz = pz - b.centerZ
        val d = sqrt(dx * dx + dz * dz) - b.radius
        return if (d <= 0f) 0f else d * d
    }

    private fun shouldLoadChunk(idx: Int, px: Float, pz: Float, centerChunk: Int): Boolean {
        if (isInSplineWindow(idx, centerChunk, behind = 1, ahead = 3)) return true
        return distSqToChunkEdge(idx, px, pz) <= CHUNK_LOAD_RADIUS_SQ
    }

    private fun shouldKeepChunk(idx: Int, px: Float, pz: Float, centerChunk: Int): Boolean {
        if (isInSplineWindow(idx, centerChunk, behind = 2, ahead = 4)) return true
        return distSqToChunkEdge(idx, px, pz) <= CHUNK_UNLOAD_RADIUS_SQ
    }

    private fun chunkIndexForProgress(progress: Float): Int {
        val n = TrackMeshGenerator.NUM_CHUNKS
        val wrapped = ((progress % 1f) + 1f) % 1f
        return (wrapped * n).toInt().coerceIn(0, n - 1)
    }

    private fun prepareChunkOffThread(idx: Int): PreparedTrackChunk {
        return PreparedTrackChunk(TrackMeshGenerator.generateChunk(track, idx))
    }

    private fun startWarmupIfNeeded() {
        if (disposed || prebuiltAssets != null) return
        if (!warmupRunning.compareAndSet(false, true)) return
        Thread {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            try {
                if (prebuiltAssets == null) {
                    val horizon = TrackMeshGenerator.generateHorizon(track)
                    val startChunk = chunkIndexForProgress(physics.trackProgress)
                    val px = physics.position.x
                    val pz = physics.position.z
                    val initialChunks = ArrayList<PreparedTrackChunk>(12)
                    for (idx in 0 until TrackMeshGenerator.NUM_CHUNKS) {
                        if (shouldLoadChunk(idx, px, pz, startChunk)) {
                            initialChunks.add(prepareChunkOffThread(idx))
                        }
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
    @Volatile var cameraMode: RaceCameraMode = RaceCameraMode.CHASE_CLOSE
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
    private var surfaceWidth = 1280
    private var surfaceHeight = 720

    fun updateInput(input: RaceInput) {
        inputState = input
    }

    fun requestNitro() {
        pendingNitroTrigger = true
    }

    fun requestRestart() {
        pendingReset = true
    }

    fun selectPowerUpSlot(index: Int) {
        if (!physics.isCombatMode) return
        pendingCombatActions.offer { physics.selectPowerUpSlot(index) }
    }

    fun cyclePowerUpSlot(delta: Int) {
        if (!physics.isCombatMode) return
        pendingCombatActions.offer { physics.cyclePowerUpSlot(delta) }
    }

    fun firePowerUp(isForward: Boolean) {
        if (!physics.isCombatMode) return
        pendingCombatActions.offer { physics.firePowerUp(isForward) }
    }

    fun release() {
        chunkExecutor.shutdownNow()
    }

    // --- GameScene lifecycle (strictly isolated Race scene) ---

    override fun load(onProgress: (Float) -> Unit) {
        if (disposed) return
        onProgress(0.05f)
        if (prebuiltAssets != null) {
            onProgress(1.0f)
            return
        }
        val horizon = TrackMeshGenerator.generateHorizon(track)
        if (disposed) return
        onProgress(0.15f)

        val startChunk = chunkIndexForProgress(physics.trackProgress)
        val px = physics.position.x
        val pz = physics.position.z
        val indicesToBuild = ArrayList<Int>(12)
        for (idx in 0 until TrackMeshGenerator.NUM_CHUNKS) {
            if (shouldLoadChunk(idx, px, pz, startChunk)) {
                indicesToBuild.add(idx)
            }
        }
        val initialChunks = ArrayList<PreparedTrackChunk>(indicesToBuild.size)
        val totalChunks = indicesToBuild.size.coerceAtLeast(1)
        for ((i, idx) in indicesToBuild.withIndex()) {
            if (disposed) return
            initialChunks.add(prepareChunkOffThread(idx))
            onProgress(0.15f + ((i + 1).toFloat() / totalChunks.toFloat()) * 0.53f)
        }
        if (disposed) return

        val playerMeshes = CarMeshGenerator.generate(playerBuild)
        onProgress(0.78f)
        if (disposed) return

        val rMeshes = ArrayList<GeneratedCarMeshes>(rivalBuilds.size)
        val rivalCount = rivalBuilds.size.coerceAtLeast(1)
        for ((i, build) in rivalBuilds.withIndex()) {
            if (disposed) return
            rMeshes.add(CarMeshGenerator.generate(build))
            onProgress(0.78f + ((i + 1).toFloat() / rivalCount.toFloat()) * 0.18f)
        }
        if (disposed) return

        prebuiltAssets = RacePrebuiltAssets(horizon, initialChunks, playerMeshes, rMeshes)
        onProgress(1.0f)
    }

    override fun onViewportChanged(width: Int, height: Int) {
        val safeW = if (width <= 0) 1 else width
        val safeH = if (height <= 0) 1 else height
        surfaceWidth = safeW
        surfaceHeight = safeH
        aspectRatio = safeW.toFloat() / safeH.toFloat()
        GLES20.glViewport(0, 0, safeW, safeH)
    }

    override fun onGlContextReset() {
        if (disposed) return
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
        mirrorMaskBuffer = null
        brakeGlowBuffer = null
        playerCarBundle = null
        rivalBundles.clear()
        combatEffects.releaseReferences()
        // EGL context was lost/recreated; drop stale chunk references without deleting dead GL handles
        for (i in activeChunkSlots.indices) activeChunkSlots[i] = null
        pendingChunkUploads.clear()
        inFlightChunks.clear()
        initStage = 0
        lastFrameNanos = System.nanoTime()
        hasInitializedCam = false
        startWarmupIfNeeded()
    }

    override fun update(dt: Float) {
        if (disposed) return
        val rawDt = dt.coerceIn(0.001f, 0.055f)
        lastRawDt = rawDt
        // Smooth camera delta slightly while feeding REAL elapsed time to physics so the clock never lags
        camDtSmoothed += (rawDt - camDtSmoothed) * 0.35f
        val camDt = camDtSmoothed.coerceIn(0.002f, 0.050f)

        if (pendingReset) {
            pendingReset = false
            pendingCombatActions.clear()
            physics.reset()
            hasInitializedCam = false
            for (s in sparks) s.active = false
            sparkSpawnAccum = 0f
            lastCrashBounceSeq = 0
        }

        if (!isPaused) {
            while (true) {
                val cmd = pendingCombatActions.poll() ?: break
                cmd()
            }
            val nitroReq = pendingNitroTrigger
            pendingNitroTrigger = false
            val stepInput = if (nitroReq && !inputState.nitroRequested) {
                inputState.copy(nitroRequested = true)
            } else {
                inputState
            }
            physics.step(rawDt, stepInput)
            elapsedTime += physics.lastScaledDt
            if (physics.crashBounceEventSeq != lastCrashBounceSeq) {
                lastCrashBounceSeq = physics.crashBounceEventSeq
                spawnSparkBurst(physics.scrapeWorldPos, 18)
            }
            updateSparks(physics.lastScaledDt)
        }

        updateCamera(camDt)
        pendingUpdateApplied = true
    }

    /**
     * MUST be called strictly on the OpenGL thread (via queueEvent).
     * Stops background chunk streaming, deletes all chunk VBOs, car bundles, combat effects,
     * auxiliary buffers, shader program, and clears every heavy reference.
     */
    override fun dispose() {
        disposed = true
        chunkExecutor.shutdownNow()
        pendingChunkUploads.clear()
        inFlightChunks.clear()
        pendingCombatActions.clear()

        for (i in activeChunkSlots.indices) {
            activeChunkSlots[i]?.release()
            activeChunkSlots[i] = null
        }
        horizonBuffer?.release()
        skyDomeBuffer?.release()
        nitroFlameBuffer?.release()
        sparkShardBuffer?.release()
        scratchDecalBuffer?.release()
        mirrorMaskBuffer?.release()
        brakeGlowBuffer?.release()
        horizonBuffer = null
        skyDomeBuffer = null
        nitroFlameBuffer = null
        sparkShardBuffer = null
        scratchDecalBuffer = null
        mirrorMaskBuffer = null
        brakeGlowBuffer = null

        playerCarBundle?.release()
        playerCarBundle = null
        for (bundle in rivalBundles) {
            bundle.release()
        }
        rivalBundles.clear()

        combatEffects.dispose()
        shader.release()
        GlMeshBuffer.cleanupGlPipeline()

        prebuiltAssets = null
        initStage = 0
    }

    fun cycleCameraMode(): RaceCameraMode {
        val all = RaceCameraMode.entries
        val next = all[(all.indexOf(cameraMode) + 1) % all.size]
        cameraMode = next
        return next
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) = onGlContextReset()

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) = onViewportChanged(width, height)

    override fun onDrawFrame(gl: GL10?) {
        if (disposed) return
        val now = System.nanoTime()
        val rawDt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.055f)
        lastFrameNanos = now
        if (initStage >= 2 && horizonBuffer != null) {
            update(rawDt)
        }
        render()
    }

    override fun render() {
        if (disposed) return
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        GLES20.glClearColor(0.11f, 0.13f, 0.20f, 1f)

        // When activated as a pre-loaded GameScene, compile shader & upload immediately on first render
        if (!autoWarmup && initStage < 2) {
            shader.compile()
            initStage = 2
        }

        if (initStage == 0) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
            onLoadingProgress(0.22f, "PREPARANDO MOTOR GRÁFICO...", false)
            initStage = 1
            lastFrameNanos = System.nanoTime()
            return
        }
        if (initStage == 1) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
            onLoadingProgress(0.46f, "COMPILANDO SHADERS...", false)
            shader.compile()
            initStage = 2
            lastFrameNanos = System.nanoTime()
            return
        }
        if (horizonBuffer == null) {
            val ready = prebuiltAssets
            if (ready == null) {
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
                onLoadingProgress(0.68f, "GERANDO PISTA E VEÍCULOS...", false)
                return
            }
            prebuiltAssets = null
            onLoadingProgress(0.86f, "ENVIANDO TEXTURAS E MODELOS...", false)
            horizonBuffer = GlMeshBuffer(ready.horizon.horizon)
            skyDomeBuffer = GlMeshBuffer(ready.horizon.skyDome)
            for (i in activeChunkSlots.indices) activeChunkSlots[i] = null
            for (prepared in ready.initialChunks) {
                activeChunkSlots[prepared.index] = GlTrackChunk(prepared)
            }
            nitroFlameBuffer = GlMeshBuffer(buildNitroFlamesMesh())
            sparkShardBuffer = GlMeshBuffer(buildSparkShardMesh())
            scratchDecalBuffer = GlMeshBuffer(buildScratchDecalMesh())
            mirrorMaskBuffer = GlMeshBuffer(buildMirrorTrapezoidMaskMesh())
            brakeGlowBuffer = GlMeshBuffer(buildBrakeGlowMesh())
            playerCarBundle = GlCarBundle(ready.playerMeshes)
            rivalBundles.clear()
            for (rMesh in ready.rivalMeshes) {
                rivalBundles.add(GlCarBundle(rMesh))
            }
            // Optimize GPU memory: skip loading combat pickups/weapons when not in Combat Road!
            combatEffects.initGl(enableCombatAssets = physics.isCombatMode)
            onLoadingProgress(1.0f, "PRONTO!", true)
            lastFrameNanos = System.nanoTime()
        }

        if (!pendingUpdateApplied) {
            val now = System.nanoTime()
            val rawDt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.055f)
            lastFrameNanos = now
            update(rawDt)
        }
        val rawDt = lastRawDt
        pendingUpdateApplied = false

        updateChunkStreaming()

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

        // 2. Horizon + frustum-culled active streamed track chunks ONLY (far fewer draw calls!)
        GLES20.glUniform1f(shader.uFogDensity, 0.00148f)
        Matrix.setIdentityM(modelMatrix, 0)
        uploadMatrices(modelMatrix)

        GLES20.glUniform1f(shader.uRoadPass, 0f)
        horizonBuffer?.draw(shader)

        // Compute chunk visibility once per frame via XZ camera-forward dot-product cull
        var camFwdX = camLook.x - camPos.x
        var camFwdZ = camLook.z - camPos.z
        val camFwdLen = sqrt(camFwdX * camFwdX + camFwdZ * camFwdZ).coerceAtLeast(0.001f)
        camFwdX /= camFwdLen
        camFwdZ /= camFwdLen
        for (i in activeChunkSlots.indices) {
            if (activeChunkSlots[i] == null) {
                chunkVisible[i] = false
                continue
            }
            val b = chunkBounds[i]
            val dot = (b.centerX - camPos.x) * camFwdX + (b.centerZ - camPos.z) * camFwdZ
            chunkVisible[i] = dot >= -(b.radius + 25f)
        }

        GLES20.glUniform1f(shader.uRoadPass, 1f)
        for (i in activeChunkSlots.indices) {
            if (!chunkVisible[i]) continue
            activeChunkSlots[i]?.asphalt?.draw(shader)
        }
        GLES20.glUniform1f(shader.uRoadPass, 0f)
        for (i in activeChunkSlots.indices) {
            if (!chunkVisible[i]) continue
            val chunk = activeChunkSlots[i] ?: continue
            chunk.roadDetails.draw(shader)
            chunk.props.draw(shader)
            chunk.emissives.draw(shader)
        }

        // 3. Draw 3 AI Rival Cars (skip expensive stencil silhouette shadow for rivals far from camera)
        val pPos = physics.renderPosition
        for (idx in physics.rivals.indices) {
            val rival = physics.rivals[idx]
            val bundle = rivalBundles.getOrNull(idx) ?: continue
            val dx = rival.position.x - pPos.x
            val dz = rival.position.z - pPos.z
            val nearCamera = dx * dx + dz * dz <= 75f * 75f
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
                showNitro = false,
                isBraking = rival.isBraking,
                useStencilShadow = nearCamera && rival.airY < 3.5f,
                tumbleWheelsWithBody = rival.airY > 0.08f || abs(rival.flipRollDeg) > 10f || abs(rival.flipPitchDeg) > 10f
            )
        }

        // 4. Draw Player's Customized Car (blinks while intangible after crash recovery; tumbles freely in Crash-Cam!)
        if (physics.isRespawnBlinkVisible) {
            playerCarBundle?.let { bundle ->
                drawCar(
                    bundle = bundle,
                    carId = physics.playerCarId,
                    pos = pPos,
                    groundY = physics.renderGroundY,
                    roadPitchDeg = physics.renderRoadPitchDeg,
                    roadBankDeg = physics.renderRoadBankDeg,
                    yawDeg = physics.renderYawDeg,
                    pitchDeg = physics.renderPitchDeg,
                    rollDeg = physics.renderRollDeg,
                    steerDeg = physics.renderSteerVisualDeg,
                    wheelSpinDeg = physics.wheelSpinDeg,
                    showNitro = physics.nitroActive && !physics.isCrashing,
                    showScratches = true,
                    isBraking = physics.isBraking && !physics.isCrashing,
                    useStencilShadow = !physics.isCrashing || (pPos.y - physics.renderGroundY) < 4.5f,
                    tumbleWheelsWithBody = physics.isCrashing || physics.airY > 0.08f
                )
            }
        }

        // 5. Combat Road 3D Power-Ups, Mines, Oil Slicks, Energy Bolts, Purple Shellshock Spheres, Explosions & Debris!
        combatEffects.draw(shader, vpMatrix, physics, camPos, elapsedTime)

        // 6. Draw bright 3D scrape spark streaks bursting off the guardrail / roof impact
        drawSparks()

        // 6b. Project live 3D floating Blur power-up bag anchor right onto the lower rear bumper!
        if (physics.isCombatMode) {
            if (cameraMode == RaceCameraMode.HOOD) {
                bagScreenX += (0.50f - bagScreenX) * 0.25f
                bagScreenY += (0.80f - bagScreenY) * 0.25f
                bagScreenVisible = true
            } else {
                val yawRad = physics.renderYawDeg * (PI.toFloat() / 180f)
                val carFwdX = sin(yawRad)
                val carFwdZ = cos(yawRad)
                // Anchor cleanly behind & below the rear bumper on the dark road surface (never over taillights/spoiler!)
                val backDist = if (cameraMode == RaceCameraMode.HELI) 2.90f else 2.58f
                val anchorY = if (cameraMode == RaceCameraMode.HELI) pPos.y + 0.55f else pPos.y - 0.14f
                bagWorldAnchor[0] = pPos.x - carFwdX * backDist
                bagWorldAnchor[1] = anchorY
                bagWorldAnchor[2] = pPos.z - carFwdZ * backDist
                bagWorldAnchor[3] = 1.0f
                Matrix.multiplyMV(bagClipPos, 0, vpMatrix, 0, bagWorldAnchor, 0)
                if (bagClipPos[3] > 0.08f) {
                    val ndcX = bagClipPos[0] / bagClipPos[3]
                    val ndcY = bagClipPos[1] / bagClipPos[3]
                    val screenYDrop = if (cameraMode == RaceCameraMode.HELI) 0.03f else 0.056f
                    val targetX = ((ndcX + 1f) * 0.5f).coerceIn(0.30f, 0.70f)
                    val targetY = ((1f - ndcY) * 0.5f + screenYDrop).coerceIn(0.66f, 0.895f)
                    bagScreenX += (targetX - bagScreenX) * 0.36f
                    bagScreenY += (targetY - bagScreenY) * 0.36f
                    bagScreenVisible = true
                } else {
                    bagScreenVisible = false
                }
            }
        }

        // 6c. Real-time scissored 3D Rear-View Mirror pass (zero FBOs, zero extra memory, pixel-synced with Compose bezel!)
        if (!physics.isCrashing && !physics.isFinished && surfaceWidth > 100 && surfaceHeight > 100) {
            drawRearViewMirror(pPos)
        }

        onCombatEvents(physics.combat.events, physics.scrapeIntensity)

        hudTimer += rawDt
        if (hudTimer >= 0.045f) {
            hudTimer = 0f
            val snap = physics.buildHudSnapshot(
                cameraMode = cameraMode,
                bagAnchorX = bagScreenX,
                bagAnchorY = bagScreenY,
                bagAnchorVisible = bagScreenVisible
            )
            onHudSnapshot(snap)
            onAudioTick(snap, physics.shiftEventSeq, physics.collisionEventSeq, physics.lastCollisionIntensity)
        }
    }

    private fun drawRearViewMirror(pPos: Vec3) {
        val mW = (surfaceWidth * MIRROR_WIDTH_FRAC).toInt().coerceAtLeast(32)
        val mH = (surfaceHeight * MIRROR_HEIGHT_FRAC).toInt().coerceAtLeast(16)
        val mX = (surfaceWidth * MIRROR_LEFT_FRAC).toInt()
        // OpenGL viewport/scissor uses bottom-left origin!
        val mY = (surfaceHeight - (surfaceHeight * (MIRROR_TOP_FRAC + MIRROR_HEIGHT_FRAC)).toInt()).coerceAtLeast(0)
        val mAspect = mW.toFloat() / mH.toFloat()

        val yawRad = physics.renderYawDeg * (PI.toFloat() / 180f)
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)

        val eyeX = pPos.x - fwdX * 0.45f
        val eyeY = pPos.y + 1.56f
        val eyeZ = pPos.z - fwdZ * 0.45f
        val lookX = eyeX - fwdX * 42f
        val lookY = eyeY - 0.16f
        val lookZ = eyeZ - fwdZ * 42f

        Matrix.perspectiveM(mirrorProjMatrix, 0, 44f, mAspect, 0.5f, 1500f)
        // Mirror horizontally so left/right match a real car interior rear-view mirror!
        mirrorProjMatrix[0] = -mirrorProjMatrix[0]
        Matrix.setLookAtM(mirrorViewMatrix, 0, eyeX, eyeY, eyeZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(mirrorVpMatrix, 0, mirrorProjMatrix, 0, mirrorViewMatrix, 0)

        GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
        GLES20.glScissor(mX, mY, mW, mH)
        GLES20.glViewport(mX, mY, mW, mH)
        GLES20.glClearStencil(0)
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)

        // Stamp sleek trapezoid mask directly into stencil buffer (zero rectangular corners!)
        val maskBuf = mirrorMaskBuffer
        if (maskBuf != null) {
            Matrix.setIdentityM(mvpMatrix, 0)
            GLES20.glEnable(GLES20.GL_STENCIL_TEST)
            GLES20.glStencilMask(0xFF)
            GLES20.glStencilFunc(GLES20.GL_ALWAYS, 1, 0xFF)
            GLES20.glStencilOp(GLES20.GL_KEEP, GLES20.GL_KEEP, GLES20.GL_REPLACE)
            GLES20.glColorMask(false, false, false, false)
            GLES20.glDepthMask(false)
            GLES20.glUniform1f(shader.uShadowPass, 1f)
            GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, mvpMatrix, 0)
            maskBuf.draw(shader)
            GLES20.glUniform1f(shader.uShadowPass, 0f)
            GLES20.glColorMask(true, true, true, true)
            GLES20.glDepthMask(true)
            GLES20.glStencilFunc(GLES20.GL_EQUAL, 1, 0xFF)
            GLES20.glStencilOp(GLES20.GL_KEEP, GL_KEEP_VAL, GL_KEEP_VAL)
        }

        // Upload mirrored VP for sky dome
        GLES20.glDepthMask(false)
        GLES20.glUniform1f(shader.uFogDensity, 0f)
        GLES20.glUniform1f(shader.uRoadPass, 0f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, eyeX, eyeY - 26f, eyeZ)
        uploadMirrorMatrices(modelMatrix)
        skyDomeBuffer?.draw(shader)
        GLES20.glDepthMask(true)

        // Draw horizon & chunks behind the car
        GLES20.glUniform1f(shader.uFogDensity, 0.00125f)
        Matrix.setIdentityM(modelMatrix, 0)
        uploadMirrorMatrices(modelMatrix)
        horizonBuffer?.draw(shader)

        val rearFwdX = -fwdX
        val rearFwdZ = -fwdZ
        GLES20.glUniform1f(shader.uRoadPass, 1f)
        for (i in activeChunkSlots.indices) {
            val chunk = activeChunkSlots[i] ?: continue
            val b = chunkBounds[i]
            val dot = (b.centerX - eyeX) * rearFwdX + (b.centerZ - eyeZ) * rearFwdZ
            if (dot >= -(b.radius + 25f)) {
                chunk.asphalt.draw(shader)
            }
        }
        GLES20.glUniform1f(shader.uRoadPass, 0f)
        for (i in activeChunkSlots.indices) {
            val chunk = activeChunkSlots[i] ?: continue
            val b = chunkBounds[i]
            val dot = (b.centerX - eyeX) * rearFwdX + (b.centerZ - eyeZ) * rearFwdZ
            if (dot >= -(b.radius + 25f)) {
                chunk.roadDetails.draw(shader)
                chunk.props.draw(shader)
                chunk.emissives.draw(shader)
            }
        }

        // Draw rivals visible behind the car (no stencil shadow inside mirror for peak FPS)
        for (idx in physics.rivals.indices) {
            val rival = physics.rivals[idx]
            val bundle = rivalBundles.getOrNull(idx) ?: continue
            val dx = rival.position.x - eyeX
            val dz = rival.position.z - eyeZ
            val distSq = dx * dx + dz * dz
            if (distSq > 260f * 260f) continue
            if (dx * rearFwdX + dz * rearFwdZ < -8f) continue
            drawMirrorCar(bundle, rival)
        }

        // Render live Combat Road hazards & incoming Energy Bolts right inside the mirror!
        combatEffects.draw(shader, mirrorVpMatrix, physics, Vec3(eyeX, eyeY, eyeZ), elapsedTime)

        // Restore full-screen viewport & stencil state cleanly
        GLES20.glDisable(GLES20.GL_STENCIL_TEST)
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    private fun buildMirrorTrapezoidMaskMesh() = MeshBuilder().apply {
        val mat = VertexMaterial(0f, 0f, emissive = 1f, clearCoat = 0f)
        val white = Color4.fromHex(0xFFFFFF, 1f)
        // NDC quad tapered inward along the top edge (mirrors exact reference screenshot!)
        val bl = Vec3(-0.98f, -0.96f, 0f)
        val br = Vec3(0.98f, -0.96f, 0f)
        val tr = Vec3(0.84f, 0.96f, 0f)
        val tl = Vec3(-0.84f, 0.96f, 0f)
        addDoubleSidedQuad(bl, br, tr, tl, white, mat)
    }.build()

    private fun uploadMirrorMatrices(model: FloatArray) {
        Matrix.multiplyMM(mvpMatrix, 0, mirrorVpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, model, 0)
        normalMatrix[0] = model[0]; normalMatrix[1] = model[1]; normalMatrix[2] = model[2]
        normalMatrix[3] = model[4]; normalMatrix[4] = model[5]; normalMatrix[5] = model[6]
        normalMatrix[6] = model[8]; normalMatrix[7] = model[9]; normalMatrix[8] = model[10]
        GLES20.glUniformMatrix3fv(shader.uNormalMatrix, 1, false, normalMatrix, 0)
    }

    private fun drawMirrorCar(bundle: GlCarBundle, rival: AiRivalState) {
        val carId = rival.carId
        Matrix.setIdentityM(baseCarMatrix, 0)
        Matrix.translateM(baseCarMatrix, 0, rival.position.x, rival.position.y, rival.position.z)
        Matrix.rotateM(baseCarMatrix, 0, rival.yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(baseCarMatrix, 0, rival.pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(baseCarMatrix, 0, rival.rollDeg, 0f, 0f, 1f)
        uploadMirrorMatrices(baseCarMatrix)
        bundle.body.draw(shader)
        val zFront = carId.wheelBase * 0.5f
        val zRear = -carId.wheelBase * 0.5f
        val trackX = carId.trackHalfWidth
        val wheelY = carId.wheelRadius
        for (wIdx in 0 until 4) {
            val isLeft = wIdx == 1 || wIdx == 3
            val isFront = wIdx < 2
            System.arraycopy(baseCarMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, if (isLeft) -trackX else trackX, wheelY, if (isFront) zFront else zRear)
            if (isLeft) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            uploadMirrorMatrices(modelMatrix)
            bundle.wheel.draw(shader)
        }
    }

    private fun updateChunkStreaming() {
        if (disposed || chunkExecutor.isShutdown) return
        val currentChunk = chunkIndexForProgress(physics.trackProgress)
        val px = physics.position.x
        val pz = physics.position.z

        // 1. Upload at most 1 pre-packed buffer per frame -> zero frame-time spike!
        val ready = pendingChunkUploads.poll()
        if (ready != null) {
            inFlightChunks.remove(ready.index)
            if (shouldKeepChunk(ready.index, px, pz, currentChunk) && activeChunkSlots[ready.index] == null) {
                activeChunkSlots[ready.index] = GlTrackChunk(ready)
            }
        }

        // 2. Release GPU VBOs ONLY outside the larger hysteresis unload radius (zero nearby popping!)
        for (i in activeChunkSlots.indices) {
            val chunk = activeChunkSlots[i] ?: continue
            if (!shouldKeepChunk(i, px, pz, currentChunk)) {
                chunk.release()
                activeChunkSlots[i] = null
            }
        }

        // 3. Queue missing chunks inside the 3D load radius / forward spline window
        for (idx in 0 until TrackMeshGenerator.NUM_CHUNKS) {
            if (activeChunkSlots[idx] == null && shouldLoadChunk(idx, px, pz, currentChunk) && inFlightChunks.add(idx)) {
                try {
                    chunkExecutor.execute {
                        if (disposed) {
                            inFlightChunks.remove(idx)
                            return@execute
                        }
                        try {
                            pendingChunkUploads.offer(prepareChunkOffThread(idx))
                        } catch (_: Throwable) {
                            inFlightChunks.remove(idx)
                        }
                    }
                } catch (_: Throwable) {
                    inFlightChunks.remove(idx)
                }
            }
        }
    }

    private fun updateCamera(dt: Float) {
        val targetPos = physics.renderPosition
        if (physics.isCrashing) {
            // Crisp Wreckfest-style tracking Crash-Cam: snappy arc around the real impact point
            val t = physics.crashRealTimer
            val frac = (t / physics.crashDuration.coerceAtLeast(0.5f)).coerceIn(0f, 1f)
            val orbitAngle = frac * 1.45f + 0.55f
            val orbitDist = 7.6f - frac * 1.1f
            val camY = maxOf(physics.renderGroundY + 1.45f, targetPos.y + 1.75f + sin(frac * 3.14f) * 0.55f)
            val shakeAmt = physics.collisionCameraShake
            val crashShake = Vec3(
                sin(t * 92f) * 0.24f * shakeAmt,
                cos(t * 78f) * 0.18f * shakeAmt,
                0f
            )
            camPos = Vec3(
                targetPos.x + cos(orbitAngle) * orbitDist,
                camY,
                targetPos.z + sin(orbitAngle) * orbitDist
            ) + crashShake
            camLook = Vec3(targetPos.x, targetPos.y + 0.42f, targetPos.z)
            camFov += (51f - camFov) * (1f - kotlin.math.exp(-dt * 9.0)).toFloat()
            return
        }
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
        val speedWarp = ((speed - 24f) / 62f).coerceIn(0f, 1.25f)
        val highSpeedVib = ((speed - 36f) / 56f).coerceIn(0f, 1f).let { it * it }
        val colShakeAmt = physics.collisionCameraShake
        val shakeAmpX = 0.006f * highSpeedVib + 0.020f * nitroSurge + 0.11f * colShakeAmt
        val shakeAmpY = 0.005f * highSpeedVib + 0.016f * nitroSurge + 0.08f * colShakeAmt
        val shake = if ((highSpeedVib > 0.01f || physics.nitroActive || colShakeAmt > 0.01f) && !isPaused) {
            Vec3(
                sin(elapsedTime * 62f) * shakeAmpX,
                cos(elapsedTime * 49f) * shakeAmpY,
                0f
            )
        } else {
            Vec3.ZERO
        }

        val targetSlope = -sin(physics.renderRoadPitchDeg * (PI.toFloat() / 180f)) * 2.0f
        val (targetDist, targetHeight, targetLookDist, targetLookY, desiredFov) = when (cameraMode) {
            RaceCameraMode.CHASE_DYNAMIC -> floatArrayOf(
                7.45f + speedWarp * 0.55f + nitroSurge * 0.85f,
                2.68f - speedWarp * 0.28f,
                15.6f,
                0.88f,
                54f + speedWarp * 22.0f + nitroSurge * 9.5f
            )
            RaceCameraMode.CHASE_CLOSE -> floatArrayOf(
                6.25f + speedWarp * 0.45f + nitroSurge * 0.72f,
                2.26f - speedWarp * 0.22f,
                15.8f,
                0.84f,
                55f + speedWarp * 21.0f + nitroSurge * 9.5f
            )
            RaceCameraMode.HOOD -> floatArrayOf(
                -0.62f,
                1.18f,
                25.0f,
                1.02f,
                66f + speedWarp * 16.5f + nitroSurge * 8.0f
            )
            RaceCameraMode.HELI -> floatArrayOf(
                12.6f,
                11.2f,
                6.5f,
                0.6f,
                50f + speedWarp * 8f + nitroSurge * 7f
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
            camFov += (desiredFov.coerceIn(50f, 88f) - camFov) * (1f - kotlin.math.exp(-dt * 8.5)).toFloat()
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
        showScratches: Boolean = false,
        isBraking: Boolean = false,
        useStencilShadow: Boolean = true,
        tumbleWheelsWithBody: Boolean = false
    ) {
        val zFront = carId.wheelBase * 0.5f
        val zRear = -carId.wheelBase * 0.5f
        val trackX = carId.trackHalfWidth
        val wheelY = carId.wheelRadius

        // 1. REAL Stencil-Masked Planar Projected Car-Silhouette Shadow (exact roof, wing, mirrors & 4 wheels!)
        // Road-plane root transform sitting cleanly at groundY beneath the car
        Matrix.setIdentityM(shadowMatrix, 0)
        Matrix.translateM(shadowMatrix, 0, pos.x, groundY + 0.048f, pos.z)
        Matrix.rotateM(shadowMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(shadowMatrix, 0, roadPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(shadowMatrix, 0, roadBankDeg, 0f, 0f, 1f)

        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glPolygonOffset(-2.0f, -2.0f)
        GLES20.glUniform1f(shader.uShadowPass, 1f)

        // Tight 4-tire contact AO patches right beneath the rubber
        uploadMatrices(shadowMatrix)
        bundle.shadow.draw(shader)

        if (useStencilShadow) {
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

            // Project all 4 steering/spinning wheel meshes (zero heap allocation!)
            for (wIdx in 0 until 4) {
                val isLeft = wIdx == 1 || wIdx == 3
                val isFront = wIdx < 2
                val wx = if (isLeft) -trackX else trackX
                val wz = if (isFront) zFront else zRear
                val sDeg = if (isFront) steerDeg else 0f
                System.arraycopy(shadowWheelMatrix, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, wx, wheelY, wz)
                if (sDeg != 0f) Matrix.rotateM(modelMatrix, 0, sDeg, 0f, 1f, 0f)
                if (isLeft) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
                uploadMatrices(modelMatrix)
                bundle.wheel.draw(shader)
            }

            GLES20.glDisable(GLES20.GL_STENCIL_TEST)
        }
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
        if (shader.uCarBodyPass >= 0) GLES20.glUniform1f(shader.uCarBodyPass, 1f)
        if (shader.uBrakeIntensity >= 0) GLES20.glUniform1f(shader.uBrakeIntensity, if (isBraking) 1f else 0f)
        bundle.body.draw(shader)
        if (shader.uCarBodyPass >= 0) GLES20.glUniform1f(shader.uCarBodyPass, 0f)
        if (shader.uBrakeIntensity >= 0) GLES20.glUniform1f(shader.uBrakeIntensity, 0f)

        // Realistic glowing crimson LED brake-light halo behind rear bumper when braking
        if (isBraking) {
            brakeGlowBuffer?.let { bGlow ->
                GLES20.glDepthMask(false)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
                System.arraycopy(baseCarMatrix, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, 0f, 0.72f, -2.38f)
                uploadMatrices(modelMatrix)
                bGlow.draw(shader)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                GLES20.glDepthMask(true)
            }
        }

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

        // 4. Four wheels + calipers: planted flat on road normally, OR attached to tumbling chassis during flip/rollover!
        val wheelRootMatrix = if (tumbleWheelsWithBody) baseCarMatrix else roadCarMatrix
        for (wIdx in 0 until 4) {
            val isLeft = wIdx == 1 || wIdx == 3
            val isFront = wIdx < 2
            val wx = if (isLeft) -trackX else trackX
            val wz = if (isFront) zFront else zRear
            val sDeg = if (isFront) steerDeg else 0f
            System.arraycopy(wheelRootMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, wx, wheelY, wz)
            if (sDeg != 0f) Matrix.rotateM(modelMatrix, 0, sDeg, 0f, 1f, 0f)
            if (isLeft) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            val spinDir = if (isLeft) -wheelSpinDeg else wheelSpinDeg
            Matrix.rotateM(modelMatrix, 0, spinDir, 1f, 0f, 0f)
            uploadMatrices(modelMatrix)
            bundle.wheel.draw(shader)

            System.arraycopy(wheelRootMatrix, 0, modelMatrix, 0, 16)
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

    private fun buildBrakeGlowMesh() = MeshBuilder().apply {
        val coreCol = Color4.fromHex(0xFF4238, 0.58f)
        val outerCol = Color4.fromHex(0xFF0B12, 0.0f)
        val mat = VertexMaterial(0f, 0.1f, emissive = 3.8f, clearCoat = 0f)
        val segs = 14
        for (side in floatArrayOf(-0.62f, 0.62f)) {
            val center = Vec3(side, 0f, 0f)
            for (i in 0 until segs) {
                val a0 = i * (PI.toFloat() * 2f / segs)
                val a1 = (i + 1) * (PI.toFloat() * 2f / segs)
                val rx = 0.42f
                val ry = 0.24f
                val p0 = Vec3(side + cos(a0) * rx, sin(a0) * ry, -0.02f)
                val p1 = Vec3(side + cos(a1) * rx, sin(a1) * ry, -0.02f)
                addTri(center, p0, p1, coreCol, mat)
                addTri(center, p1, p0, outerCol, mat)
            }
        }
    }.build()

    private fun buildSparkShardMesh() = MeshBuilder().apply {
        val coreWhite = Color4.fromHex(0xFFFFFF)
        val midGold = Color4.fromHex(0xFFF6C2)
        val tailOrange = Color4.fromHex(0xFFCC4D)
        val em = VertexMaterial(0f, 0.08f, emissive = 4.6f, clearCoat = 0f)
        // Brighter, hotter white-gold glowing streak oriented along +Z
        addLoft(
            rings = listOf(
                listOf(Vec3(0f, 0.024f, 0.30f), Vec3(0.024f, 0f, 0.30f), Vec3(0f, -0.024f, 0.30f), Vec3(-0.024f, 0f, 0.30f)),
                listOf(Vec3(0f, 0.015f, 0.02f), Vec3(0.015f, 0f, 0.02f), Vec3(0f, -0.015f, 0.02f), Vec3(-0.015f, 0f, 0.02f)),
                listOf(Vec3(0f, 0.005f, -0.34f), Vec3(0.005f, 0f, -0.34f), Vec3(0f, -0.005f, -0.34f), Vec3(-0.005f, 0f, -0.34f))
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

    private fun spawnSparkBurst(origin: Vec3, count: Int) {
        for (i in 0 until count) {
            val s = sparks[sparkCursor]
            sparkCursor = (sparkCursor + 1) % sparks.size
            val ang = nextRand01() * (PI.toFloat() * 2f)
            val spd = 4.0f + nextRand01() * 14.0f
            s.active = true
            s.x = origin.x + (nextRand01() - 0.5f) * 0.6f
            s.y = origin.y + 0.12f + nextRand01() * 0.4f
            s.z = origin.z + (nextRand01() - 0.5f) * 0.6f
            s.vx = cos(ang) * spd
            s.vy = 2.5f + nextRand01() * 8.5f
            s.vz = sin(ang) * spd
            s.maxLife = 0.25f + nextRand01() * 0.35f
            s.life = s.maxLife
        }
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
        for (cIdx in 0 until 4) {
            val wear = when (cIdx) {
                0 -> physics.scratchFL
                1 -> physics.scratchFR
                2 -> physics.scratchRL
                else -> physics.scratchRR
            }
            if (wear <= 0.08f) continue
            val lx = if (cIdx == 0 || cIdx == 2) cw else -cw
            val lz = if (cIdx < 2) czF else czR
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
        val key = Color4.fromHex(0xFFE1B5)
        val fill = Color4.fromHex(0x7DA7D9)
        val rim = Color4.fromHex(0xFF7A28)
        val fog = Color4.fromHex(0xCA7B48)

        GLES20.glUniform3f(shader.uCameraPos, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform4f(shader.uKeyColor, key.r, key.g, key.b, 1.44f)
        GLES20.glUniform4f(shader.uFillColor, fill.r, fill.g, fill.b, 0.58f)
        GLES20.glUniform4f(shader.uRimColor, rim.r, rim.g, rim.b, 1.24f)
        GLES20.glUniform3f(shader.uFogColor, fog.r, fog.g, fog.b)
        GLES20.glUniform1f(shader.uFogDensity, 0.00148f)
        GLES20.glUniform1f(shader.uAmbientStrength, 0.26f)
        GLES20.glUniform1f(shader.uReflectionPass, 0f)
        GLES20.glUniform1f(shader.uShadowPass, 0f)
        GLES20.glUniform1f(shader.uRoadPass, 0f)
        val speedNorm = (physics.speedMs / 92f).coerceIn(0f, 1.35f)
        val yawRad = physics.renderYawDeg * (PI.toFloat() / 180f)
        val carPos = physics.renderPosition
        GLES20.glUniform1f(shader.uSpeedNorm, speedNorm)
        if (shader.uCarPos >= 0) GLES20.glUniform3f(shader.uCarPos, carPos.x, carPos.y, carPos.z)
        if (shader.uSpeed >= 0) GLES20.glUniform1f(shader.uSpeed, physics.speedMs)
        if (shader.uCarBodyPass >= 0) GLES20.glUniform1f(shader.uCarBodyPass, 0f)
        if (shader.uBrakeIntensity >= 0) GLES20.glUniform1f(shader.uBrakeIntensity, 0f)
        GLES20.glUniform2f(shader.uCarForward, sin(yawRad), cos(yawRad))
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

    companion object {
        private const val CHUNK_LOAD_RADIUS_SQ = 460f * 460f
        private const val CHUNK_UNLOAD_RADIUS_SQ = 650f * 650f
        private const val GL_KEEP_VAL = GLES20.GL_KEEP
        const val MIRROR_LEFT_FRAC = 0.340f
        const val MIRROR_WIDTH_FRAC = 0.320f
        const val MIRROR_TOP_FRAC = 0.022f
        const val MIRROR_HEIGHT_FRAC = 0.125f
    }
}
