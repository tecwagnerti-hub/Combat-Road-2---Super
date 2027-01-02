package com.example.showroom.engine.race

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.showroom.engine.geometry.CarDriverBuilder
import com.example.showroom.engine.geometry.CarMeshGenerator
import com.example.showroom.engine.geometry.GeneratedCarMeshes
import com.example.showroom.engine.math.MeshData
import com.example.showroom.engine.gl.GlMeshBuffer
import com.example.showroom.engine.gl.ShaderProgram
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.math.MeshBuilder
import com.example.showroom.engine.math.Vec3
import com.example.showroom.engine.math.VertexMaterial
import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.GraphicsSettings
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.model.SHOWROOM_PAINTS
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SpoilerStyle
import com.example.showroom.engine.model.TrackEnvironmentTheme
import com.example.showroom.engine.model.TrackWeather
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

private class TireSmokePuff(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var size: Float = 0.85f,
    var seed: Float = 0f,
    var opacity: Float = 0.55f,
    var life: Float = 0f,
    var maxLife: Float = 0.9f
)

private class PreparedTrackChunk(chunk: GeneratedTrackChunk) {
    val index: Int = chunk.index
    val asphaltVerts: Int = chunk.asphalt.vertexCount
    val asphaltBuf = GlMeshBuffer.packToDirectBuffer(chunk.asphalt)
    val detailsVerts: Int = chunk.roadDetails.vertexCount
    val detailsBuf = GlMeshBuffer.packToDirectBuffer(chunk.roadDetails)
    val propsVerts: Int = chunk.props.vertexCount
    val propsBuf = GlMeshBuffer.packToDirectBuffer(chunk.props)
    val propShadowsVerts: Int = chunk.propShadows.vertexCount
    val propShadowsBuf = GlMeshBuffer.packToDirectBuffer(chunk.propShadows)
    val emissivesVerts: Int = chunk.emissives.vertexCount
    val emissivesBuf = GlMeshBuffer.packToDirectBuffer(chunk.emissives)
}

private data class RacePrebuiltAssets(
    val horizon: GeneratedHorizon,
    val initialChunks: List<PreparedTrackChunk>,
    val playerMeshes: GeneratedCarMeshes,
    val rivalMeshes: List<GeneratedCarMeshes>,
    val bmvDriverMesh: MeshData? = null
)

private class GlTrackChunk(prepared: PreparedTrackChunk) {
    val index: Int = prepared.index
    val asphalt = GlMeshBuffer(prepared.asphaltVerts, prepared.asphaltBuf)
    val roadDetails = GlMeshBuffer(prepared.detailsVerts, prepared.detailsBuf)
    val props = GlMeshBuffer(prepared.propsVerts, prepared.propsBuf)
    val propShadows = GlMeshBuffer(prepared.propShadowsVerts, prepared.propShadowsBuf)
    val emissives = GlMeshBuffer(prepared.emissivesVerts, prepared.emissivesBuf)

    fun release() {
        asphalt.release()
        roadDetails.release()
        props.release()
        propShadows.release()
        emissives.release()
    }
}

private class GlCarBundle(meshes: GeneratedCarMeshes, driverMesh: MeshData? = null) {
    val body = GlMeshBuffer(meshes.body)
    val wheel = GlMeshBuffer(meshes.wheelSpin)
    val caliper = GlMeshBuffer(meshes.caliper)
    val shadow = GlMeshBuffer(meshes.contactShadow)
    val driver: GlMeshBuffer? = driverMesh?.let { GlMeshBuffer(it) }

    fun release() {
        body.release()
        wheel.release()
        caliper.release()
        shadow.release()
        driver?.release()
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
    private val selectedTrackId: String = "austin",
    private val aiDifficulty: AiDifficulty = AiDifficulty.PROFISSIONAL,
    @Volatile var graphicsSettings: GraphicsSettings = GraphicsSettings(),
    private val onHudSnapshot: (RaceHudSnapshot) -> Unit,
    private val onAudioTick: (RaceHudSnapshot, Int, Int, Float) -> Unit = { _, _, _, _ -> },
    private val onCombatEvents: (CombatEventState, Float) -> Unit = { _, _ -> },
    private val onLoadingProgress: (Float, String, Boolean) -> Unit = { _, _, _ -> },
    private val autoWarmup: Boolean = true
) : GLSurfaceView.Renderer, GameScene {

    private val shader = ShaderProgram(ShaderProgram.Variant.SCENE)
    private val skyShader = ShaderProgram(ShaderProgram.Variant.SKY)
    private val vfxShader = ShaderProgram(ShaderProgram.Variant.VFX)
    val track = InterlagosTrack(selectedTrackId)
    val physics = RacePhysicsEngine(track, playerBuild.carId, playerBuild.spoilerStyle, totalLaps, raceMode, aiDifficulty)
    private val theme: TrackEnvironmentTheme get() = track.theme
    private val cachedKeyColor = Color4.fromHex(track.theme.sunColorHex)
    private val cachedFillColor = Color4.fromHex(track.theme.fillColorHex)
    private val cachedRimColor = Color4.fromHex(track.theme.rimColorHex)
    private val cachedFogColor = Color4.fromHex(track.theme.fogColorHex)
    private val cachedHorizonColor = Color4.fromHex(track.theme.skyHorizonHex)
    private val cachedZenithColor = Color4.fromHex(track.theme.skyZenithHex)
    private val cachedSunDir: Vec3 = Vec3(track.theme.sunDirX, track.theme.sunDirY, track.theme.sunDirZ).normalized()
    private val cachedIsNight: Float = if (track.theme.weather == TrackWeather.NEON_NIGHT) 1f else 0f
    private val skyProjMatrix = FloatArray(16)
    private val loopRotMatrix = FloatArray(16)
    private var camUp = Vec3.UP
    private var loopCamBlend: Float = 0f
    private var finishCamLocked: Boolean = false
    private var finishCamPos: Vec3 = Vec3.ZERO
    private var finishCamUp: Vec3 = Vec3.UP

    fun applyGraphicsSettings(settings: GraphicsSettings) {
        graphicsSettings = settings
    }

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
    private val bagCarMat = FloatArray(16)
    private val bagMvpMat = FloatArray(16)
    private val bagLocalLeft = floatArrayOf(0.86f, 0.34f, -2.26f, 1.0f)
    private val bagLocalRight = floatArrayOf(-0.86f, 0.34f, -2.26f, 1.0f)
    private val bagClipLeft = FloatArray(4)
    private val bagClipRight = FloatArray(4)
    private val mirrorProjMatrix = FloatArray(16)
    private val mirrorViewMatrix = FloatArray(16)
    private val mirrorVpMatrix = FloatArray(16)
    private var bagScreenX = 0.5f
    private var bagScreenY = 0.72f
    private var bagScreenVisible = true
    private var bagScale = 1f
    private var bagRollDeg = 0f

    // Scene GPU buffers (chunk-streamed around player!)
    private var horizonBuffer: GlMeshBuffer? = null
    private var skyDomeBuffer: GlMeshBuffer? = null
    private var nitroWarpArcBuffer: GlMeshBuffer? = null
    private var nitroRibbonBuffer: GlMeshBuffer? = null
    private var sparkShardBuffer: GlMeshBuffer? = null
    private var tireSmokeQuadBuffer: GlMeshBuffer? = null
    private var rainStreaksBuffer: GlMeshBuffer? = null
    private var speedStreaksBuffer: GlMeshBuffer? = null
    private var speedStreakDist: Float = 0f
    private var scratchDecalBuffer: GlMeshBuffer? = null
    private var mirrorMaskBuffer: GlMeshBuffer? = null
    private var playerCarBundle: GlCarBundle? = null
    private val rivalBundles = ArrayList<GlCarBundle>(4)
    private val combatEffects = CombatEffects3D(playerBuild.paint.hex)
    private val pendingCombatActions = ConcurrentLinkedQueue<() -> Unit>()
    private var lastCrashBounceSeq = 0
    private val tireSmokePool = Array(48) { TireSmokePuff() }
    private var tireSmokeCursor = 0
    private var tireSmokeAccum = 0f
    private var tireSmokeSeed = 1.37f

    // Temporary 30-second tire skidmark ring-buffer (single zero-GC dynamic VBO!)
    private var skidVboId: Int = 0
    private val skidVerts = FloatArray(MAX_SKID_SEGMENTS * 6 * MeshData.FLOATS_PER_VERTEX)
    private val skidFloatBuf = java.nio.ByteBuffer
        .allocateDirect(skidVerts.size * 4)
        .order(java.nio.ByteOrder.nativeOrder())
        .asFloatBuffer()
    private val skidSpawnTime = FloatArray(MAX_SKID_SEGMENTS)
    private val skidBaseAlpha = FloatArray(MAX_SKID_SEGMENTS)
    private val skidActive = BooleanArray(MAX_SKID_SEGMENTS)
    private var skidCursor = 0
    private var skidHighWaterSeg = 0
    private var skidDirty = false
    private var skidDirtyMinSeg = Int.MAX_VALUE
    private var skidDirtyMaxSeg = -1
    private var skidFadeTimer = 0f
    private var skidAnyActive = false
    // Previous tire ground points for continuous ribbon segments (4 player wheels + up to 4 rivals x 2 rear wheels)
    private val playerSkidPrevX = FloatArray(4)
    private val playerSkidPrevY = FloatArray(4)
    private val playerSkidPrevZ = FloatArray(4)
    private val playerSkidPrevValid = BooleanArray(4)
    private val rivalSkidPrevX = FloatArray(8)
    private val rivalSkidPrevY = FloatArray(8)
    private val rivalSkidPrevZ = FloatArray(8)
    private val rivalSkidPrevValid = BooleanArray(8)
    private val skidIdScratch = IntArray(1)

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
        val fullHex = if ((rival.paintHex and 0xFF000000L) == 0L) (0xFF000000L or rival.paintHex) else rival.paintHex
        val paint = SHOWROOM_PAINTS.firstOrNull { it.hex == fullHex }
            ?: com.example.showroom.engine.model.PaintSwatch(
                id = "ai_${rival.carId.name.lowercase()}",
                label = rival.name,
                hex = fullHex,
                accentHex = 0xFF14181FL,
                caliperHex = 0xFFFFB703L,
                metallic = 0.62f,
                roughness = 0.22f,
                clearCoat = 0.96f
            )
        CarBuildConfig(
            carId = rival.carId,
            paint = paint,
            rimStyle = rival.pilotProfile?.rimStyle ?: rival.carId.defaultRim,
            spoilerStyle = rival.pilotProfile?.spoilerStyle ?: rival.carId.defaultSpoiler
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

    private fun effectiveLoadRadiusSq(): Float {
        val r = 340f * graphicsSettings.drawDistanceScale.coerceIn(0.55f, 1.75f)
        return r * r
    }

    private fun effectiveUnloadRadiusSq(): Float {
        val r = 490f * graphicsSettings.drawDistanceScale.coerceIn(0.55f, 1.75f)
        return r * r
    }

    private fun shouldLoadChunk(idx: Int, px: Float, pz: Float, centerChunk: Int): Boolean {
        val ahead = if (graphicsSettings.drawDistanceScale >= 1.2f) 3 else 2
        if (isInSplineWindow(idx, centerChunk, behind = 1, ahead = ahead)) return true
        return distSqToChunkEdge(idx, px, pz) <= effectiveLoadRadiusSq()
    }

    private fun shouldKeepChunk(idx: Int, px: Float, pz: Float, centerChunk: Int): Boolean {
        val ahead = if (graphicsSettings.drawDistanceScale >= 1.2f) 4 else 3
        if (isInSplineWindow(idx, centerChunk, behind = 2, ahead = ahead)) return true
        return distSqToChunkEdge(idx, px, pz) <= effectiveUnloadRadiusSq()
    }

    private fun chunkIndexForProgress(progress: Float): Int {
        val n = TrackMeshGenerator.NUM_CHUNKS
        val sIdx = track.sampleIndexForProgress(progress)
        return ((sIdx * n) / track.samples.size.coerceAtLeast(1)).coerceIn(0, n - 1)
    }

    private fun prepareChunkOffThread(idx: Int): PreparedTrackChunk {
        return PreparedTrackChunk(TrackMeshGenerator.generateChunk(track, idx, detailDensity = graphicsSettings.detailDensity))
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
                    val needsBmvDriver = playerBuild.carId == ShowroomCarId.BMV_507_ROADSTER ||
                        rivalBuilds.any { it.carId == ShowroomCarId.BMV_507_ROADSTER }
                    val bmvDriver = if (needsBmvDriver) CarDriverBuilder.buildBmv507Driver() else null
                    prebuiltAssets = RacePrebuiltAssets(horizon, initialChunks, playerMeshes, rMeshes, bmvDriver)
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
    private var camFov = 42f
    private var camYawSmoothed = 0f
    private var camDistSmoothed = 5.10f
    private var camHeightSmoothed = 1.56f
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

    fun discardSelectedPowerUp() {
        if (!physics.isCombatMode) return
        pendingCombatActions.offer { physics.discardSelectedPowerUp() }
    }

    fun cycleLockedTarget() {
        if (!physics.isCombatMode) return
        pendingCombatActions.offer { physics.cycleLockedTarget() }
    }

    fun firePowerUp(isForward: Boolean, explicitBack: Boolean = false) {
        if (!physics.isCombatMode) return
        pendingCombatActions.offer { physics.firePowerUp(isForward, explicitBack) }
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

        val needsBmvDriver = playerBuild.carId == ShowroomCarId.BMV_507_ROADSTER ||
            rivalBuilds.any { it.carId == ShowroomCarId.BMV_507_ROADSTER }
        val bmvDriver = if (needsBmvDriver) CarDriverBuilder.buildBmv507Driver() else null
        prebuiltAssets = RacePrebuiltAssets(horizon, initialChunks, playerMeshes, rMeshes, bmvDriver)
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
        nitroWarpArcBuffer = null
        nitroRibbonBuffer = null
        sparkShardBuffer = null
        tireSmokeQuadBuffer = null
        rainStreaksBuffer = null
        speedStreaksBuffer = null
        speedStreakDist = 0f
        scratchDecalBuffer = null
        mirrorMaskBuffer = null
        playerCarBundle = null
        rivalBundles.clear()
        combatEffects.releaseReferences()
        // EGL context was lost/recreated; drop stale chunk references without deleting dead GL handles
        for (i in activeChunkSlots.indices) activeChunkSlots[i] = null
        pendingChunkUploads.clear()
        inFlightChunks.clear()
        GlMeshBuffer.resetCapabilityCache()
        initStage = 0
        lastFrameNanos = System.nanoTime()
        hasInitializedCam = false
        finishCamLocked = false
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
            finishCamLocked = false
            for (s in sparks) s.active = false
            for (ts in tireSmokePool) ts.active = false
            tireSmokeAccum = 0f
            resetSkidMarks()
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
            speedStreakDist += (physics.speedMs + if (physics.nitroActive) 34f else 0f) * physics.lastScaledDt
            if (physics.crashBounceEventSeq != lastCrashBounceSeq) {
                lastCrashBounceSeq = physics.crashBounceEventSeq
                spawnSparkBurst(physics.scrapeWorldPos, 18)
            }
            updateSparks(physics.lastScaledDt)
            updateTireSmoke(physics.lastScaledDt)
            updateSkidMarks()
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
        nitroWarpArcBuffer?.release()
        nitroRibbonBuffer?.release()
        sparkShardBuffer?.release()
        tireSmokeQuadBuffer?.release()
        rainStreaksBuffer?.release()
        speedStreaksBuffer?.release()
        scratchDecalBuffer?.release()
        mirrorMaskBuffer?.release()
        horizonBuffer = null
        skyDomeBuffer = null
        nitroWarpArcBuffer = null
        nitroRibbonBuffer = null
        sparkShardBuffer = null
        tireSmokeQuadBuffer = null
        rainStreaksBuffer = null
        speedStreaksBuffer = null
        scratchDecalBuffer = null
        mirrorMaskBuffer = null
        if (skidVboId != 0) {
            skidIdScratch[0] = skidVboId
            GLES20.glDeleteBuffers(1, skidIdScratch, 0)
            skidVboId = 0
        }

        playerCarBundle?.release()
        playerCarBundle = null
        for (bundle in rivalBundles) {
            bundle.release()
        }
        rivalBundles.clear()

        combatEffects.dispose()
        shader.release()
        skyShader.release()
        vfxShader.release()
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

        GLES20.glClearColor(cachedFogColor.r, cachedFogColor.g, cachedFogColor.b, 1f)

        // When activated as a pre-loaded GameScene, compile shader & upload immediately on first render
        if (!autoWarmup && initStage < 2) {
            shader.compile()
            skyShader.compile()
            vfxShader.compile()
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
            skyShader.compile()
            vfxShader.compile()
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
            nitroWarpArcBuffer = GlMeshBuffer(buildNitroWarpArcMesh())
            nitroRibbonBuffer = GlMeshBuffer(buildNitroSlipstreamRibbonMesh())
            sparkShardBuffer = GlMeshBuffer(buildSparkShardMesh())
            tireSmokeQuadBuffer = GlMeshBuffer(buildTireSmokeQuadMesh())
            rainStreaksBuffer = if (theme.weather.rainIntensity > 0.05f) {
                GlMeshBuffer(buildRainStreaksMesh(theme.weather.rainIntensity))
            } else null
            speedStreaksBuffer = GlMeshBuffer(buildSpeedStreaksMesh())
            scratchDecalBuffer = GlMeshBuffer(buildScratchDecalMesh())
            mirrorMaskBuffer = GlMeshBuffer(buildMirrorTrapezoidMaskMesh())
            initSkidVbo()
            val bmvDriver = ready.bmvDriverMesh
            playerCarBundle = GlCarBundle(
                ready.playerMeshes,
                if (playerBuild.carId == ShowroomCarId.BMV_507_ROADSTER) bmvDriver else null
            )
            rivalBundles.clear()
            for ((rIdx, rMesh) in ready.rivalMeshes.withIndex()) {
                val rCarId = rivalBuilds.getOrNull(rIdx)?.carId
                rivalBundles.add(
                    GlCarBundle(
                        rMesh,
                        if (rCarId == ShowroomCarId.BMV_507_ROADSTER) bmvDriver else null
                    )
                )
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

        val farPlane = graphicsSettings.effectiveDrawFarPlane()
        Matrix.perspectiveM(projMatrix, 0, camFov, aspectRatio, 0.35f, farPlane)
        Matrix.setLookAtM(viewMatrix, 0, camPos.x, camPos.y, camPos.z, camLook.x, camLook.y, camLook.z, camUp.x, camUp.y, camUp.z)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)

        GLES20.glUseProgram(shader.programId)
        uploadGoldenHourUniforms()

        // 1. Opaque world FIRST (blend OFF -> full Adreno Early-Z occlusion!)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDepthMask(true)

        val atmoScale = when (graphicsSettings.atmosphereQuality.level) {
            0 -> 0.72f
            1 -> 0.95f
            else -> 1.0f
        }
        val effectiveFog = (theme.fogDensity * theme.weather.fogDensityScale * atmoScale) /
            graphicsSettings.drawDistanceScale.coerceIn(0.65f, 1.55f)
        GLES20.glUniform1f(shader.uFogDensity, effectiveFog)
        Matrix.setIdentityM(modelMatrix, 0)
        uploadMatrices(modelMatrix)

        GLES20.glUniform1f(shader.uRoadPass, 0f)
        horizonBuffer?.draw(shader)

        // Compute chunk visibility once per frame via XZ camera-forward dot-product + fog-distance cull
        var camFwdX = camLook.x - camPos.x
        var camFwdZ = camLook.z - camPos.z
        val camFwdLen = sqrt(camFwdX * camFwdX + camFwdZ * camFwdZ).coerceAtLeast(0.001f)
        camFwdX /= camFwdLen
        camFwdZ /= camFwdLen
        val maxChunkDrawDist = 365f * graphicsSettings.drawDistanceScale.coerceIn(0.60f, 1.45f)
        for (i in activeChunkSlots.indices) {
            if (activeChunkSlots[i] == null) {
                chunkVisible[i] = false
                continue
            }
            val b = chunkBounds[i]
            val cdx = b.centerX - camPos.x
            val cdz = b.centerZ - camPos.z
            val maxD = maxChunkDrawDist + b.radius
            if (cdx * cdx + cdz * cdz > maxD * maxD) {
                chunkVisible[i] = false
                continue
            }
            val dot = cdx * camFwdX + cdz * camFwdZ
            chunkVisible[i] = dot >= -(b.radius + 32f)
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
            chunk.emissives.draw(shader)
            chunk.props.draw(shader)
        }

        // 2. Seamless 360° Sky Dome AFTER opaque world at depth=1.0 (clip.xyww + GL_LEQUAL -> Early-Z skips occluded sky pixels!)
        if (skyDomeBuffer != null) {
            GLES20.glDepthMask(false)
            Matrix.perspectiveM(skyProjMatrix, 0, camFov, aspectRatio, 0.35f, 2600f)
            Matrix.multiplyMM(vpMatrix, 0, skyProjMatrix, 0, viewMatrix, 0)
            uploadSkyUniforms(camPos.x, camPos.y, camPos.z, vpMatrix)
            skyDomeBuffer?.draw(skyShader)
            GLES20.glDepthMask(true)
            GLES20.glUseProgram(shader.programId)
            Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        }

        // 3. Translucent ground layers: skid marks + separated baked prop ground shadows
        GLES20.glEnable(GLES20.GL_BLEND)
        drawSkidMarks()
        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glPolygonOffset(-2.0f, -2.0f)
        Matrix.setIdentityM(modelMatrix, 0)
        uploadMatrices(modelMatrix, uploadNormals = false)
        for (i in activeChunkSlots.indices) {
            if (!chunkVisible[i]) continue
            activeChunkSlots[i]?.propShadows?.draw(shader)
        }
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glDepthMask(true)

        // 3. Draw AI Rival Cars with smooth frame interpolation & frustum/distance culling (huge FPS win!)
        val pPos = physics.renderPosition
        val rAlpha = physics.renderAlpha
        val shadowLevel = graphicsSettings.shadowQuality.level
        val rivalMaxDist = 320f * graphicsSettings.drawDistanceScale.coerceIn(0.65f, 1.35f)
        val rivalMaxDistSq = rivalMaxDist * rivalMaxDist
        for (idx in physics.rivals.indices) {
            val rival = physics.rivals[idx]
            val bundle = rivalBundles.getOrNull(idx) ?: continue
            val rPos = Vec3.lerp(rival.prevPosition, rival.position, rAlpha)
            val dx = rPos.x - pPos.x
            val dz = rPos.z - pPos.z
            val distSq = dx * dx + dz * dz
            if (distSq > rivalMaxDistSq) continue
            val cdx = rPos.x - camPos.x
            val cdz = rPos.z - camPos.z
            val camDot = cdx * camFwdX + cdz * camFwdZ
            if (camDot < -22f) continue

            val rYaw = rival.prevYawDeg + wrapAngleDeg(rival.yawDeg - rival.prevYawDeg) * rAlpha
            val rPitch = rival.prevPitchDeg + (rival.pitchDeg - rival.prevPitchDeg) * rAlpha
            val rRoll = rival.prevRollDeg + (rival.rollDeg - rival.prevRollDeg) * rAlpha
            val shadowDist = if (shadowLevel >= 3) 38f else 22f
            val nearCamera = distSq <= shadowDist * shadowDist
            drawCar(
                bundle = bundle,
                carId = rival.carId,
                pos = rPos,
                groundY = if (rival.isOnLoop) rPos.y else rival.groundY,
                roadPitchDeg = rival.roadPitchDeg,
                roadBankDeg = rival.roadBankDeg,
                yawDeg = rYaw,
                pitchDeg = rPitch,
                rollDeg = rRoll,
                steerDeg = rival.steerVisualDeg,
                wheelSpinDeg = rival.wheelSpinDeg,
                showNitro = rival.nitroActiveTimer > 0f,
                isBraking = rival.isBraking,
                useStencilShadow = !rival.isOnLoop && shadowLevel >= 2 && nearCamera && rival.airY < 3.5f,
                drawContactShadow = !rival.isOnLoop && shadowLevel >= 1 && distSq <= 135f * 135f,
                tumbleWheelsWithBody = rival.isOnLoop || rival.airY > 0.08f || abs(rival.flipRollDeg) > 10f || abs(rival.flipPitchDeg) > 10f,
                drawCalipers = distSq <= 16f * 16f,
                showDriver = physics.isRaceStarted && distSq <= 26f * 26f,
                useLoopBasis = rival.isOnLoop,
                loopFwdX = rival.trackFwdX, loopFwdY = rival.trackFwdY, loopFwdZ = rival.trackFwdZ,
                loopRightX = rival.trackRightX, loopRightY = rival.trackRightY, loopRightZ = rival.trackRightZ,
                loopUpX = rival.trackUpX, loopUpY = rival.trackUpY, loopUpZ = rival.trackUpZ
            )
        }

        // 4. Draw Player's Customized Car
        if (physics.isRespawnBlinkVisible) {
            playerCarBundle?.let { bundle ->
                drawCar(
                    bundle = bundle,
                    carId = physics.playerCarId,
                    pos = pPos,
                    groundY = if (physics.isPlayerOnLoop) pPos.y else physics.renderGroundY,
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
                    useStencilShadow = !physics.isPlayerOnLoop && shadowLevel >= 2 && (!physics.isCrashing || (pPos.y - physics.renderGroundY) < 4.5f),
                    drawContactShadow = !physics.isPlayerOnLoop && shadowLevel >= 1,
                    tumbleWheelsWithBody = physics.isPlayerOnLoop || physics.isCrashing || physics.airY > 0.08f,
                    showDriver = physics.isRaceStarted,
                    useLoopBasis = physics.isPlayerOnLoop,
                    loopFwdX = physics.playerTrackFwdX, loopFwdY = physics.playerTrackFwdY, loopFwdZ = physics.playerTrackFwdZ,
                    loopRightX = physics.playerTrackRightX, loopRightY = physics.playerTrackRightY, loopRightZ = physics.playerTrackRightZ,
                    loopUpX = physics.playerTrackUpX, loopUpY = physics.playerTrackUpY, loopUpZ = physics.playerTrackUpZ
                )
            }
        }

        // 5. Combat Road 3D Power-Ups & Effects (dedicated VFX + Scene shaders)
        uploadVfxUniforms(camPos.x, camPos.y, camPos.z, effectiveFog)
        combatEffects.draw(shader, vfxShader, vpMatrix, physics, camPos, camLook, elapsedTime, isMirror = false)

        // 5b. Tire smoke scaled by graphicsSettings.particleDensity (dedicated VFX shader)
        if (graphicsSettings.particleDensity > 0.15f) {
            drawTireSmoke(vpMatrix, camPos, camLook, effectiveFog)
        }

        // 6. Scrape spark streaks
        if (graphicsSettings.particleDensity > 0.1f) {
            drawSparks()
        }

        // 6a. Volumetric-style falling rain streaks (2 zero-GC draw calls, only on rainy tracks!)
        if (theme.weather.rainIntensity > 0.05f && graphicsSettings.particleDensity > 0.1f && !physics.isPlayerInTunnel) {
            drawRainStreaks()
        }

        // 6a2. True 3D world-space rushing speed streaks flanking the car at 1:1+ car speed
        if (!physics.isCrashing && !physics.isFinished && (physics.speedMs > 30f || physics.nitroActive)) {
            drawSpeedStreaks()
        }

        // 6b. Project BOTH 3D rear-bumper corners so the floating bag sits dead-level with the bumper & matches car angle/FOV zoom 1:1!
        if (physics.isCombatMode) {
            if (cameraMode == RaceCameraMode.HOOD) {
                bagScreenX += (0.50f - bagScreenX) * 0.35f
                bagScreenY += (0.82f - bagScreenY) * 0.35f
                val hoodZoom = (54f / camFov.coerceAtLeast(42f)).coerceIn(0.65f, 1.15f)
                bagScale += (hoodZoom - bagScale) * 0.35f
                bagRollDeg += (physics.renderRollDeg.coerceIn(-48f, 48f) - bagRollDeg) * 0.45f
                bagScreenVisible = true
            } else {
                val cgY = RacePhysicsEngine.CAR_CG_Y
                Matrix.setIdentityM(bagCarMat, 0)
                Matrix.translateM(bagCarMat, 0, pPos.x, pPos.y + cgY, pPos.z)
                Matrix.rotateM(bagCarMat, 0, physics.renderYawDeg, 0f, 1f, 0f)
                Matrix.rotateM(bagCarMat, 0, physics.renderPitchDeg, 1f, 0f, 0f)
                Matrix.rotateM(bagCarMat, 0, physics.renderRollDeg, 0f, 0f, 1f)
                Matrix.translateM(bagCarMat, 0, 0f, -cgY, 0f)
                Matrix.multiplyMM(bagMvpMat, 0, vpMatrix, 0, bagCarMat, 0)
                Matrix.multiplyMV(bagClipLeft, 0, bagMvpMat, 0, bagLocalLeft, 0)
                Matrix.multiplyMV(bagClipRight, 0, bagMvpMat, 0, bagLocalRight, 0)
                if (bagClipLeft[3] > 0.10f && bagClipRight[3] > 0.10f) {
                    val sxL = (bagClipLeft[0] / bagClipLeft[3] + 1f) * 0.5f
                    val syL = (1f - bagClipLeft[1] / bagClipLeft[3]) * 0.5f
                    val sxR = (bagClipRight[0] / bagClipRight[3] + 1f) * 0.5f
                    val syR = (1f - bagClipRight[1] / bagClipRight[3]) * 0.5f
                    val targetX = ((sxL + sxR) * 0.5f).coerceIn(0.28f, 0.72f)
                    val targetY = ((syL + syR) * 0.5f).coerceIn(0.50f, 0.88f)
                    val wPx = surfaceWidth.coerceAtLeast(1).toFloat()
                    val hPx = surfaceHeight.coerceAtLeast(1).toFloat()
                    val dxPx = (sxR - sxL) * wPx
                    val dyPx = (syR - syL) * hPx
                    val rawRoll = Math.toDegrees(atan2(dyPx.toDouble(), dxPx.toDouble())).toFloat()
                    val targetRoll = rawRoll.coerceIn(-48f, 48f)
                    val bumperSpan = kotlin.math.sqrt(dxPx * dxPx + dyPx * dyPx) / hPx
                    val refSpan = when (cameraMode) {
                        RaceCameraMode.HELI -> 0.17f
                        RaceCameraMode.CHASE_DYNAMIC -> 0.42f
                        else -> 0.48f
                    }
                    val targetScale = (bumperSpan / refSpan).coerceIn(0.45f, 1.35f)
                    bagScreenX += (targetX - bagScreenX) * 0.65f
                    bagScreenY += (targetY - bagScreenY) * 0.65f
                    bagScale += (targetScale - bagScale) * 0.52f
                    bagRollDeg += (targetRoll - bagRollDeg) * 0.60f
                    bagScreenVisible = true
                } else {
                    bagScreenVisible = false
                }
            }
        }

        // 6c. Real-time scissored 3D Rear-View Mirror pass (controlled by GraphicsSettings!)
        if (graphicsSettings.rearViewMirrorEnabled && !physics.isPlayerOnLoop && !physics.isCrashing && !physics.isFinished && surfaceWidth > 100 && surfaceHeight > 100) {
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
                bagAnchorVisible = bagScreenVisible,
                bagScale = bagScale,
                bagRollDeg = bagRollDeg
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

        Matrix.perspectiveM(mirrorProjMatrix, 0, 44f, mAspect, 0.5f, graphicsSettings.effectiveDrawFarPlane())
        // Mirror horizontally so left/right match a real car interior rear-view mirror!
        mirrorProjMatrix[0] = -mirrorProjMatrix[0]
        Matrix.setLookAtM(mirrorViewMatrix, 0, eyeX, eyeY, eyeZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(mirrorVpMatrix, 0, mirrorProjMatrix, 0, mirrorViewMatrix, 0)

        GLES20.glEnable(GLES20.GL_SCISSOR_TEST)
        GLES20.glScissor(mX, mY, mW, mH)
        GLES20.glViewport(mX, mY, mW, mH)
        GLES20.glClearStencil(0)
        GLES20.glClear(GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)

        // Stamp sleek rounded-rectangle mask directly into stencil buffer (matches reference bezel!)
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

        // Draw opaque world behind the car FIRST (blend OFF -> Adreno Early-Z!)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDepthMask(true)
        val mirrorFog = theme.fogDensity * theme.weather.fogDensityScale
        GLES20.glUniform1f(shader.uFogDensity, mirrorFog)
        Matrix.setIdentityM(modelMatrix, 0)
        uploadMirrorMatrices(modelMatrix)
        horizonBuffer?.draw(shader)

        val rearFwdX = -fwdX
        val rearFwdZ = -fwdZ
        val mirrorMaxDist = if (graphicsSettings.preset.ordinal <= 1) 85f else 110f
        GLES20.glUniform1f(shader.uRoadPass, 1f)
        for (i in activeChunkSlots.indices) {
            val chunk = activeChunkSlots[i] ?: continue
            val b = chunkBounds[i]
            val cdx = b.centerX - eyeX
            val cdz = b.centerZ - eyeZ
            val distLim = mirrorMaxDist + b.radius
            if (cdx * cdx + cdz * cdz > distLim * distLim) continue
            val dot = cdx * rearFwdX + cdz * rearFwdZ
            if (dot >= -(b.radius + 25f)) {
                chunk.asphalt.draw(shader)
            }
        }
        GLES20.glUniform1f(shader.uRoadPass, 0f)
        for (i in activeChunkSlots.indices) {
            val chunk = activeChunkSlots[i] ?: continue
            val b = chunkBounds[i]
            val cdx = b.centerX - eyeX
            val cdz = b.centerZ - eyeZ
            val distLim = mirrorMaxDist + b.radius
            if (cdx * cdx + cdz * cdz > distLim * distLim) continue
            val dot = cdx * rearFwdX + cdz * rearFwdZ
            if (dot >= -(b.radius + 25f)) {
                chunk.roadDetails.draw(shader)
                chunk.emissives.draw(shader)
                chunk.props.draw(shader)
            }
        }

        // Draw rivals visible behind the car (no stencil shadow & blend off inside mirror for peak FPS)
        for (idx in physics.rivals.indices) {
            val rival = physics.rivals[idx]
            val bundle = rivalBundles.getOrNull(idx) ?: continue
            val dx = rival.position.x - eyeX
            val dz = rival.position.z - eyeZ
            val distSq = dx * dx + dz * dz
            if (distSq > 120f * 120f) continue
            if (dx * rearFwdX + dz * rearFwdZ < -8f) continue
            drawMirrorCar(bundle, rival)
        }

        // Draw Sky Dome AFTER opaque world & rivals at depth=1.0 (Early-Z skips occluded sky pixels!)
        if (skyDomeBuffer != null) {
            GLES20.glDepthMask(false)
            uploadSkyUniforms(eyeX, eyeY, eyeZ, mirrorVpMatrix)
            skyDomeBuffer?.draw(skyShader)
            GLES20.glDepthMask(true)
            GLES20.glUseProgram(shader.programId)
        }

        GLES20.glEnable(GLES20.GL_BLEND)

        // Render live Combat Road hazards & incoming Energy Bolts right inside the mirror!
        if (physics.isCombatMode) {
            val mirrorLook = Vec3(lookX, lookY, lookZ)
            val mirrorEye = Vec3(eyeX, eyeY, eyeZ)
            uploadVfxUniforms(eyeX, eyeY, eyeZ, mirrorFog)
            combatEffects.draw(shader, vfxShader, mirrorVpMatrix, physics, mirrorEye, mirrorLook, elapsedTime, isMirror = true)
        }

        // Restore full-screen viewport, depth mask & stencil state cleanly
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_STENCIL_TEST)
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST)
        GLES20.glViewport(0, 0, surfaceWidth, surfaceHeight)
    }

    private fun buildMirrorTrapezoidMaskMesh() = MeshBuilder().apply {
        val mat = VertexMaterial(0f, 0f, emissive = 1f, clearCoat = 0f)
        val white = Color4.fromHex(0xFFFFFF, 1f)
        // Smooth rounded-rectangle fan mask in NDC (corner radii compensated for wide ~3.4:1 mirror aspect!)
        val halfW = 0.985f
        val halfH = 0.96f
        val rx = 0.088f
        val ry = 0.285f
        val arcSteps = 7
        val ring = ArrayList<Vec3>(4 * (arcSteps + 1))
        val corners = arrayOf(
            Triple(halfW - rx, halfH - ry, 0f),                      // top-right
            Triple(-halfW + rx, halfH - ry, (PI * 0.5).toFloat()),   // top-left
            Triple(-halfW + rx, -halfH + ry, PI.toFloat()),          // bottom-left
            Triple(halfW - rx, -halfH + ry, (PI * 1.5).toFloat())    // bottom-right
        )
        for ((cx, cy, startAng) in corners) {
            for (k in 0..arcSteps) {
                val a = startAng + (PI * 0.5).toFloat() * (k.toFloat() / arcSteps)
                ring.add(Vec3(cx + kotlin.math.cos(a) * rx, cy + sin(a) * ry, 0f))
            }
        }
        val center = Vec3(0f, 0f, 0f)
        for (idx in ring.indices) {
            val a = ring[idx]
            val b = ring[(idx + 1) % ring.size]
            addDoubleSidedQuad(center, a, b, center, white, mat)
        }
    }.build()

    private fun uploadMirrorMatrices(model: FloatArray, uploadNormals: Boolean = true) {
        Matrix.multiplyMM(mvpMatrix, 0, mirrorVpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, model, 0)
        if (uploadNormals) {
            normalMatrix[0] = model[0]; normalMatrix[1] = model[1]; normalMatrix[2] = model[2]
            normalMatrix[3] = model[4]; normalMatrix[4] = model[5]; normalMatrix[5] = model[6]
            normalMatrix[6] = model[8]; normalMatrix[7] = model[9]; normalMatrix[8] = model[10]
            GLES20.glUniformMatrix3fv(shader.uNormalMatrix, 1, false, normalMatrix, 0)
        }
    }

    private fun drawMirrorCar(bundle: GlCarBundle, rival: AiRivalState) {
        val carId = rival.carId
        val cgY = RacePhysicsEngine.CAR_CG_Y
        Matrix.setIdentityM(baseCarMatrix, 0)
        Matrix.translateM(baseCarMatrix, 0, rival.position.x, rival.position.y + cgY, rival.position.z)
        Matrix.rotateM(baseCarMatrix, 0, rival.yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(baseCarMatrix, 0, rival.pitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(baseCarMatrix, 0, rival.rollDeg, 0f, 0f, 1f)
        Matrix.translateM(baseCarMatrix, 0, 0f, -cgY, 0f)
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
        if (physics.isFinished) {
            if (!finishCamLocked) {
                val yawRad = physics.renderYawDeg * (PI.toFloat() / 180f)
                val fwd = Vec3(sin(yawRad), 0f, cos(yawRad))
                val right = Vec3(-cos(yawRad), 0f, sin(yawRad))
                // Fixed cinematic finish-line gantry angle slightly ahead and off-line
                finishCamPos = targetPos + fwd * 8.5f + right * 7.8f + Vec3(0f, 3.4f, 0f)
                finishCamUp = Vec3.UP
                finishCamLocked = true
            }
            val panRate = (1f - kotlin.math.exp(-dt * 4.5)).toFloat()
            camPos = Vec3.lerp(camPos, finishCamPos, panRate)
            camLook = Vec3.lerp(camLook, targetPos + Vec3(0f, 0.78f, 0f), (1f - kotlin.math.exp(-dt * 6.0)).toFloat())
            camUp = Vec3.lerp(camUp, finishCamUp, panRate).normalized()
            camFov += (46f - camFov) * (1f - kotlin.math.exp(-dt * 3.5)).toFloat()
            return
        } else if (finishCamLocked) {
            finishCamLocked = false
        }
        if (physics.isCrashing) {
            // Crisp Wreckfest-style tracking Crash-Cam: snappy arc around the real impact point
            val t = physics.crashRealTimer
            val frac = (t / physics.crashDuration.coerceAtLeast(0.5f)).coerceIn(0f, 1f)
            val orbitAngle = frac * 1.45f + 0.55f
            val orbitDist = 7.6f - frac * 1.1f
            val camY = maxOf(physics.renderGroundY + 1.45f, targetPos.y + 1.75f + sin(frac * 3.14f) * 0.55f)
            val shakeAmt = physics.collisionCameraShake.coerceIn(0f, 1.35f)
            val crashShakePos = Vec3(
                (sin(t * 97f) * 0.62f + cos(t * 151f) * 0.24f) * shakeAmt,
                (cos(t * 83f) * 0.44f + sin(t * 137f) * 0.18f) * shakeAmt,
                sin(t * 67f) * 0.28f * shakeAmt
            )
            val crashShakeLook = Vec3(
                (sin(t * 89f + 0.7f) * 0.92f) * shakeAmt,
                (cos(t * 71f + 1.1f) * 0.64f) * shakeAmt,
                cos(t * 61f) * 0.25f * shakeAmt
            )
            camPos = Vec3(
                targetPos.x + cos(orbitAngle) * orbitDist,
                camY,
                targetPos.z + sin(orbitAngle) * orbitDist
            ) + crashShakePos
            camLook = Vec3(targetPos.x, targetPos.y + 0.42f, targetPos.z) + crashShakeLook
            val rollAng = sin(t * 74f) * 0.085f * shakeAmt
            camUp = Vec3(sin(rollAng), cos(rollAng), 0f).normalized()
            camFov += (51f + shakeAmt * 4.5f - camFov) * (1f - kotlin.math.exp(-dt * 9.0)).toFloat()
            return
        }
        val carYaw = physics.renderYawDeg
        // Blur-style dynamic chase camera: blends strongly toward actual travel velocity heading
        // during drifts & tight hairpins so the car visibly rotates 22–38° sideways across frame!
        val speed = physics.speedMs
        val slipAbs = abs(physics.slipAngleDeg)
        val targetYaw = if (speed > 8.5f && physics.forwardSpeedMs > 4.5f && cameraMode != RaceCameraMode.HOOD) {
            val velYawDeg = Math.toDegrees(atan2(physics.velX.toDouble(), physics.velZ.toDouble())).toFloat()
            val driftBlend = ((slipAbs - 3.5f) / 16f).coerceIn(0f, 1f)
            val velWeight = 0.22f + driftBlend * 0.68f
            carYaw + wrapAngleDeg(velYawDeg - carYaw) * velWeight
        } else {
            carYaw
        }

        val nitroSurge = if (physics.nitroActive) 1.0f else 0.0f
        val speedWarp = ((speed - 24f) / 62f).coerceIn(0f, 1.25f)
        val highSpeedVib = ((speed - 36f) / 56f).coerceIn(0f, 1f).let { it * it }
        val colShakeAmt = physics.collisionCameraShake.coerceIn(0f, 1.35f)
        val shakeLat = if (!isPaused) {
            val s1 = sin(elapsedTime * 68f) * 0.65f + cos(elapsedTime * 127f) * 0.35f
            s1 * (0.008f * highSpeedVib + 0.038f * nitroSurge + 0.52f * colShakeAmt)
        } else 0f
        val shakeVert = if (!isPaused) {
            val s2 = cos(elapsedTime * 57f) * 0.68f + sin(elapsedTime * 113f) * 0.32f
            s2 * (0.006f * highSpeedVib + 0.028f * nitroSurge + 0.36f * colShakeAmt)
        } else 0f
        val shakeFwd = if (!isPaused && colShakeAmt > 0.01f) {
            sin(elapsedTime * 81f) * 0.24f * colShakeAmt
        } else 0f
        val shakeLookLat = if (!isPaused && colShakeAmt > 0.01f) {
            (sin(elapsedTime * 73f + 0.8f) * 0.72f + cos(elapsedTime * 131f) * 0.28f) * 1.15f * colShakeAmt
        } else 0f
        val shakeLookVert = if (!isPaused && colShakeAmt > 0.01f) {
            (cos(elapsedTime * 61f + 1.3f) * 0.70f + sin(elapsedTime * 113f) * 0.30f) * 0.82f * colShakeAmt
        } else 0f
        val shakeRollRad = if (!isPaused && colShakeAmt > 0.01f) {
            sin(elapsedTime * 68f + 0.4f) * 0.075f * colShakeAmt
        } else 0f

        val targetSlope = -sin(physics.renderRoadPitchDeg * (PI.toFloat() / 180f)) * 2.0f
        val targetDist: Float
        val targetHeight: Float
        val targetLookDist: Float
        val targetLookY: Float
        val desiredFov: Float
        when (cameraMode) {
            RaceCameraMode.CHASE_DYNAMIC -> {
                targetDist = 5.95f + speedWarp * 0.22f - nitroSurge * 0.16f
                targetHeight = 1.84f - speedWarp * 0.20f - nitroSurge * 0.20f
                targetLookDist = 17.5f + nitroSurge * 3.5f
                targetLookY = 0.78f - nitroSurge * 0.06f
                desiredFov = 44f + speedWarp * 5.5f + nitroSurge * 5.5f
            }
            RaceCameraMode.CHASE_CLOSE -> {
                targetDist = 5.10f + speedWarp * 0.18f - nitroSurge * 0.18f
                targetHeight = 1.56f - speedWarp * 0.18f - nitroSurge * 0.18f
                targetLookDist = 17.0f + nitroSurge * 3.5f
                targetLookY = 0.72f - nitroSurge * 0.06f
                desiredFov = 42f + speedWarp * 5.5f + nitroSurge * 5.5f
            }
            RaceCameraMode.HOOD -> {
                targetDist = -0.62f
                targetHeight = 1.06f - nitroSurge * 0.06f
                targetLookDist = 24.0f + nitroSurge * 4.5f
                targetLookY = 0.94f
                desiredFov = 54f + speedWarp * 5.5f + nitroSurge * 5.5f
            }
            RaceCameraMode.HELI -> {
                targetDist = 11.4f
                targetHeight = 10.2f
                targetLookDist = 6.5f
                targetLookY = 0.6f
                desiredFov = 42f + speedWarp * 3.5f + nitroSurge * 3.5f
            }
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
            val isVisiblyDrifting = slipAbs > 8f && speed > 11f
            val yawFollowRate = when (cameraMode) {
                RaceCameraMode.HOOD -> 26.0
                RaceCameraMode.HELI -> 7.5
                else -> if (isVisiblyDrifting) 5.8 else 9.2
            }
            camYawSmoothed += yawDiff * (1f - kotlin.math.exp(-dt * yawFollowRate)).toFloat()
            val relDamp = (1f - kotlin.math.exp(-dt * (if (physics.nitroActive) 14.5 else 9.0))).toFloat()
            camDistSmoothed += (targetDist - camDistSmoothed) * relDamp
            camHeightSmoothed += (targetHeight - camHeightSmoothed) * relDamp
            camSlopeSmoothed += (targetSlope - camSlopeSmoothed) * relDamp
            val fovRate = if (physics.nitroActive) 11.0 else 7.2
            camFov += (desiredFov.coerceIn(40f, 68f) - camFov) * (1f - kotlin.math.exp(-dt * fovRate)).toFloat()
        }

        val yawRad = camYawSmoothed * (PI.toFloat() / 180f)
        val fwd = Vec3(sin(yawRad), 0f, cos(yawRad))
        val right = Vec3(-cos(yawRad), 0f, sin(yawRad))
        // Subtle lateral swing toward the outside of the drift so the pivoted chassis profile reads vividly
        val driftSideSwing = if (cameraMode == RaceCameraMode.CHASE_DYNAMIC || cameraMode == RaceCameraMode.CHASE_CLOSE) {
            (physics.slipAngleDeg / 32f).coerceIn(-1f, 1f) * ((speed - 11f) / 20f).coerceIn(0f, 1f) * 0.65f
        } else {
            0f
        }
        // Ground-mode camera target with full 3D collision shake (shakes car, road, barriers & sky!)
        val hOffset = if (cameraMode == RaceCameraMode.CHASE_DYNAMIC) -camSlopeSmoothed * 0.35f else 0f
        val groundShakePos = right * shakeLat + Vec3(0f, shakeVert, 0f) + fwd * shakeFwd
        val groundShakeLook = right * shakeLookLat + Vec3(0f, shakeLookVert, 0f)
        val groundCamPos = targetPos - fwd * camDistSmoothed + right * driftSideSwing + Vec3(0f, camHeightSmoothed + hOffset, 0f) + groundShakePos
        val groundCamLook = targetPos + fwd * targetLookDist + Vec3(0f, targetLookY + camSlopeSmoothed * 0.72f, 0f) + groundShakeLook
        val groundBaseUp = if (abs(shakeRollRad) > 0.0005f) {
            (Vec3.UP + right * sin(shakeRollRad)).normalized()
        } else Vec3.UP

        // Dedicated Sonic / Sega All-Stars 360° loop chase camera with smooth exit blend (zero snap/teleport!)
        val targetBlend = if (physics.isPlayerOnLoop) 1f else 0f
        val blendRate = if (physics.isPlayerOnLoop) 12.0 else 4.2
        loopCamBlend += (targetBlend - loopCamBlend) * (1f - kotlin.math.exp(-dt * blendRate)).toFloat()
        if (loopCamBlend < 0.004f) loopCamBlend = 0f
        if (loopCamBlend > 0.996f) loopCamBlend = 1f

        if (loopCamBlend > 0.004f) {
            val lFwd = Vec3(physics.playerTrackFwdX, physics.playerTrackFwdY, physics.playerTrackFwdZ).normalized()
            val lRight = Vec3(physics.playerTrackRightX, physics.playerTrackRightY, physics.playerTrackRightZ).normalized()
            val lUp = Vec3(physics.playerTrackUpX, physics.playerTrackUpY, physics.playerTrackUpZ).normalized()
            val loopShakePos = lRight * shakeLat + lUp * shakeVert + lFwd * shakeFwd
            val loopShakeLook = lRight * shakeLookLat + lUp * shakeLookVert
            val loopCamPos = targetPos - lFwd * 9.6f + lUp * 3.35f + loopShakePos
            val loopCamLook = targetPos + lFwd * 21.0f + lUp * 1.15f + loopShakeLook
            val loopBaseUp = if (abs(shakeRollRad) > 0.0005f) {
                (lUp + lRight * sin(shakeRollRad)).normalized()
            } else lUp

            if (physics.isPlayerOnLoop) {
                val followPos = (1f - kotlin.math.exp(-dt * 14.5)).toFloat()
                val followUp = (1f - kotlin.math.exp(-dt * 10.5)).toFloat()
                camPos = Vec3.lerp(camPos, loopCamPos, followPos) + loopShakePos * 0.45f
                camLook = Vec3.lerp(camLook, loopCamLook, followPos) + loopShakeLook * 0.45f
                camUp = Vec3.lerp(camUp, loopBaseUp, followUp).normalized()
                camFov += (84f + colShakeAmt * 3.2f - camFov) * (1f - kotlin.math.exp(-dt * 8.0)).toFloat()
            } else {
                // Smooth exit glide from the loop camera into the standard chase camera!
                camPos = Vec3.lerp(groundCamPos, camPos, loopCamBlend) + groundShakePos * 0.35f
                camLook = Vec3.lerp(groundCamLook, camLook, loopCamBlend) + groundShakeLook * 0.35f
                camUp = Vec3.lerp(groundBaseUp, camUp, loopCamBlend).normalized()
                camFov += (desiredFov.coerceIn(40f, 68f) + colShakeAmt * 2.8f - camFov) * (1f - kotlin.math.exp(-dt * 6.5)).toFloat()
            }
            return
        }

        // Directly anchored in car-relative coordinates -> 100% stutter-free forward motion + full-world shake!
        camPos = groundCamPos
        camLook = groundCamLook
        camUp = groundBaseUp
        if (colShakeAmt > 0.01f) {
            camFov = (camFov + colShakeAmt * 2.0f).coerceIn(40f, 72f)
        }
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
        drawContactShadow: Boolean = true,
        tumbleWheelsWithBody: Boolean = false,
        drawCalipers: Boolean = true,
        showDriver: Boolean = false,
        useLoopBasis: Boolean = false,
        loopFwdX: Float = 0f, loopFwdY: Float = 0f, loopFwdZ: Float = 1f,
        loopRightX: Float = 1f, loopRightY: Float = 0f, loopRightZ: Float = 0f,
        loopUpX: Float = 0f, loopUpY: Float = 1f, loopUpZ: Float = 0f
    ) {
        val zFront = carId.wheelBase * 0.5f
        val zRear = -carId.wheelBase * 0.5f
        val trackX = carId.trackHalfWidth
        val wheelY = carId.wheelRadius

        // 1. Planar shadow pass (skipped inside 360° loop or when Shadows = OFF)
        Matrix.setIdentityM(shadowMatrix, 0)
        Matrix.translateM(shadowMatrix, 0, pos.x, groundY + 0.058f, pos.z)
        Matrix.rotateM(shadowMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(shadowMatrix, 0, roadPitchDeg, 1f, 0f, 0f)
        Matrix.rotateM(shadowMatrix, 0, roadBankDeg, 0f, 0f, 1f)

        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glPolygonOffset(-2.0f, -2.0f)
        GLES20.glUniform1f(shader.uShadowPass, 1f)

        if (drawContactShadow) {
            uploadMatrices(shadowMatrix, uploadNormals = false)
            bundle.shadow.draw(shader)
        }

        if (useStencilShadow) {
            // Planar shadow projection aligned to the track's sun azimuth (clamped Y so shadows stay crisp)
            val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
            val cy = cos(yawRad); val sy = sin(yawRad)
            val worldSunX = cachedSunDir.x
            val worldSunY = cachedSunDir.y.coerceAtLeast(0.54f)
            val worldSunZ = cachedSunDir.z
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
            val cgY = RacePhysicsEngine.CAR_CG_Y
            Matrix.setIdentityM(suspCarMatrix, 0)
            Matrix.translateM(suspCarMatrix, 0, 0f, suspLift + cgY, 0f)
            Matrix.rotateM(suspCarMatrix, 0, suspPitch, 1f, 0f, 0f)
            Matrix.rotateM(suspCarMatrix, 0, suspRoll, 0f, 0f, 1f)
            Matrix.translateM(suspCarMatrix, 0, 0f, -cgY, 0f)

            // Stencil-masked exact projected car silhouette (GL_INCR turns 0 -> 1 so overlaps NEVER double-darken!)
            GLES20.glEnable(GLES20.GL_STENCIL_TEST)
            GLES20.glStencilMask(0xFF)
            GLES20.glStencilFunc(GLES20.GL_EQUAL, 0, 0xFF)
            GLES20.glStencilOp(GLES20.GL_KEEP, GLES20.GL_KEEP, GLES20.GL_INCR)

            // Project car body mesh
            Matrix.multiplyMM(modelMatrix, 0, shadowMatrix, 0, shadowProjMatrix, 0)
            Matrix.multiplyMM(shadowWheelMatrix, 0, modelMatrix, 0, suspCarMatrix, 0)
            uploadMatrices(shadowWheelMatrix, uploadNormals = false)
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
                uploadMatrices(modelMatrix, uploadNormals = false)
                bundle.wheel.draw(shader)
            }

            GLES20.glDisable(GLES20.GL_STENCIL_TEST)
        }
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glUniform1f(shader.uShadowPass, 0f)
        GLES20.glDepthMask(true)

        // 2. Grounded road-plane matrix OR exact 3D orthonormal matrix inside Silverstone 360° loop!
        if (useLoopBasis) {
            // Note: car mesh local -X = track.right, local +Y = track.up, local +Z = track.forward
            baseCarMatrix[0] = -loopRightX; baseCarMatrix[1] = -loopRightY; baseCarMatrix[2] = -loopRightZ; baseCarMatrix[3] = 0f
            baseCarMatrix[4] = loopUpX;     baseCarMatrix[5] = loopUpY;     baseCarMatrix[6] = loopUpZ;     baseCarMatrix[7] = 0f
            baseCarMatrix[8] = loopFwdX;    baseCarMatrix[9] = loopFwdY;    baseCarMatrix[10] = loopFwdZ;   baseCarMatrix[11] = 0f
            baseCarMatrix[12] = pos.x;      baseCarMatrix[13] = pos.y;      baseCarMatrix[14] = pos.z;      baseCarMatrix[15] = 1f
            System.arraycopy(baseCarMatrix, 0, roadCarMatrix, 0, 16)
        } else {
            Matrix.setIdentityM(roadCarMatrix, 0)
            Matrix.translateM(roadCarMatrix, 0, pos.x, groundY + 0.03f, pos.z)
            Matrix.rotateM(roadCarMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(roadCarMatrix, 0, roadPitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(roadCarMatrix, 0, roadBankDeg, 0f, 0f, 1f)

            val cgY = RacePhysicsEngine.CAR_CG_Y
            Matrix.setIdentityM(baseCarMatrix, 0)
            Matrix.translateM(baseCarMatrix, 0, pos.x, pos.y + cgY, pos.z)
            Matrix.rotateM(baseCarMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(baseCarMatrix, 0, pitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(baseCarMatrix, 0, rollDeg, 0f, 0f, 1f)
            Matrix.translateM(baseCarMatrix, 0, 0f, -cgY, 0f)
        }

        GLES20.glDisable(GLES20.GL_BLEND)
        uploadMatrices(baseCarMatrix)
        if (shader.uCarBodyPass >= 0) GLES20.glUniform1f(shader.uCarBodyPass, 1f)
        if (shader.uBrakeIntensity >= 0) GLES20.glUniform1f(shader.uBrakeIntensity, if (isBraking) 1f else 0f)
        bundle.body.draw(shader)
        if (showDriver) {
            bundle.driver?.draw(shader)
        }
        if (shader.uCarBodyPass >= 0) GLES20.glUniform1f(shader.uCarBodyPass, 0f)
        if (shader.uBrakeIntensity >= 0) GLES20.glUniform1f(shader.uBrakeIntensity, 0f)

        // 4. Four wheels + calipers (always bolted rigidly to baseCarMatrix so wheels NEVER detach or stay flat!)
        val wheelRootMatrix = baseCarMatrix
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

            if (drawCalipers) {
                System.arraycopy(wheelRootMatrix, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, wx, wheelY, wz)
                if (sDeg != 0f) Matrix.rotateM(modelMatrix, 0, sDeg, 0f, 1f, 0f)
                if (isLeft) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
                uploadMatrices(modelMatrix)
                bundle.caliper.draw(shader)
            }
        }
        GLES20.glEnable(GLES20.GL_BLEND)

        // 3. Dynamic translucent aerodynamic speed-distortion VFX (curved shock arcs + slipstream ribbons; zero fake discs!)
        if (showNitro) {
            drawNitroDistortionVfx()
        }

        // 3b. Bare-metal scraped corner scuffs revealed cleanly after brushing guardrails
        if (showScratches) {
            drawCornerScratches(carId)
        }
    }

    private fun drawNitroDistortionVfx() {
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        // Two staggered aerodynamic shock/pressure arcs sweeping cleanly from nose to rear wake
        nitroWarpArcBuffer?.let { arcBuf ->
            for (k in 0..1) {
                val phase = ((elapsedTime * 4.9f + k * 0.5f) % 1.0f)
                val zPos = 1.95f - phase * 5.25f
                val expand = 0.88f + phase * 0.58f
                val stretchZ = 0.75f + phase * 1.15f
                val yLift = 0.36f + sin(phase * PI.toFloat()) * 0.08f
                System.arraycopy(baseCarMatrix, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, 0f, yLift, zPos)
                Matrix.scaleM(modelMatrix, 0, expand, 0.88f + phase * 0.36f, stretchZ)
                uploadMatrices(modelMatrix)
                arcBuf.draw(shader)
            }
        }

        // Tapered translucent slipstream air ribbons hugging both flanks & diffuser
        nitroRibbonBuffer?.let { ribbonBuf ->
            val pulse = 0.88f + 0.24f * sin(elapsedTime * 42f)
            val swayX = 1.0f + 0.05f * sin(elapsedTime * 31f)
            val driftZ = -0.15f * ((elapsedTime * 11f) % 1.0f)
            System.arraycopy(baseCarMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, 0f, 0.42f, driftZ)
            Matrix.scaleM(modelMatrix, 0, swayX, 1.0f, pulse)
            uploadMatrices(modelMatrix)
            ribbonBuf.draw(shader)
        }

        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    private fun buildNitroWarpArcMesh() = MeshBuilder().apply {
        val segs = 20
        val crestCol = Color4.fromHex(0xB8F6FF, 0.40f)
        val midCol = Color4.fromHex(0x38BDF8, 0.16f)
        val tailCol = Color4.fromHex(0x0EA5E9, 0.0f)
        val frontCol = Color4.fromHex(0xE0FCFF, 0.0f)
        val mat = VertexMaterial(0f, 0.10f, emissive = 3.2f, clearCoat = 0f)
        for (i in 0 until segs) {
            val t0 = i.toFloat() / segs.toFloat()
            val t1 = (i + 1).toFloat() / segs.toFloat()
            val a0 = -0.10f * PI.toFloat() + t0 * (1.20f * PI.toFloat())
            val a1 = -0.10f * PI.toFloat() + t1 * (1.20f * PI.toFloat())
            val rx = 1.24f
            val ry = 0.92f
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val n0 = Vec3(c0, s0, 0.25f).normalized()
            val n1 = Vec3(c1, s1, 0.25f).normalized()

            val f0 = Vec3(c0 * rx * 0.92f, s0 * ry * 0.90f, 0.28f)
            val f1 = Vec3(c1 * rx * 0.92f, s1 * ry * 0.90f, 0.28f)
            val p0 = Vec3(c0 * rx, s0 * ry, 0.0f)
            val p1 = Vec3(c1 * rx, s1 * ry, 0.0f)
            val m0 = Vec3(c0 * rx * 1.12f, s0 * ry * 1.10f, -0.58f)
            val m1 = Vec3(c1 * rx * 1.12f, s1 * ry * 1.10f, -0.58f)
            val r0 = Vec3(c0 * rx * 1.26f, s0 * ry * 1.22f, -1.42f)
            val r1 = Vec3(c1 * rx * 1.26f, s1 * ry * 1.22f, -1.42f)

            // Soft feathered leading edge -> bright Mach crest
            addVertex(f0, n0, frontCol, mat); addVertex(f1, n1, frontCol, mat); addVertex(p1, n1, crestCol, mat)
            addVertex(f0, n0, frontCol, mat); addVertex(p1, n1, crestCol, mat); addVertex(p0, n0, crestCol, mat)
            // Crest -> translucent ice-blue wash
            addVertex(p0, n0, crestCol, mat); addVertex(p1, n1, crestCol, mat); addVertex(m1, n1, midCol, mat)
            addVertex(p0, n0, crestCol, mat); addVertex(m1, n1, midCol, mat); addVertex(m0, n0, midCol, mat)
            // Mid wash -> invisible trailing fade
            addVertex(m0, n0, midCol, mat); addVertex(m1, n1, midCol, mat); addVertex(r1, n1, tailCol, mat)
            addVertex(m0, n0, midCol, mat); addVertex(r1, n1, tailCol, mat); addVertex(r0, n0, tailCol, mat)
        }
    }.build()

    private fun buildNitroSlipstreamRibbonMesh() = MeshBuilder().apply {
        val mat = VertexMaterial(0f, 0.12f, emissive = 3.0f, clearCoat = 0f)
        val headZero = Color4.fromHex(0xFFFFFF, 0.0f)
        val coreGlow = Color4.fromHex(0xCCF7FF, 0.34f)
        val trailBlue = Color4.fromHex(0x38BDF8, 0.14f)
        val fadeZero = Color4.fromHex(0x0284C7, 0.0f)

        val zStops = floatArrayOf(1.65f, 0.55f, -0.75f, -2.15f, -3.95f)
        val widths = floatArrayOf(0.03f, 0.09f, 0.12f, 0.17f, 0.02f)
        val colors = arrayOf(headZero, coreGlow, coreGlow, trailBlue, fadeZero)

        // Two sleek flank ribbons + two higher mirror/shoulder wind streaks
        for (sign in floatArrayOf(-1f, 1f)) {
            for (tier in 0..1) {
                val baseX = sign * (if (tier == 0) 1.06f else 0.78f)
                val baseY = if (tier == 0) 0.12f else 0.56f
                val outFlare = sign * (if (tier == 0) 0.14f else 0.08f)
                val dropY = if (tier == 0) -0.05f else 0.04f
                for (i in 0 until zStops.lastIndex) {
                    val t0 = i.toFloat() / zStops.lastIndex.toFloat()
                    val t1 = (i + 1).toFloat() / zStops.lastIndex.toFloat()
                    val cx0 = baseX + outFlare * t0 * t0
                    val cy0 = baseY + dropY * t0
                    val cx1 = baseX + outFlare * t1 * t1
                    val cy1 = baseY + dropY * t1
                    val z0 = zStops[i]; val z1 = zStops[i + 1]
                    val w0 = widths[i]; val w1 = widths[i + 1]
                    val n = Vec3(sign, 0.3f, 0f).normalized()
                    val a0 = Vec3(cx0, cy0 - w0, z0)
                    val b0 = Vec3(cx0, cy0 + w0, z0)
                    val a1 = Vec3(cx1, cy1 - w1, z1)
                    val b1 = Vec3(cx1, cy1 + w1, z1)
                    // Vertical-ish ribbon
                    addVertex(a0, n, colors[i], mat); addVertex(b0, n, colors[i], mat); addVertex(b1, n, colors[i + 1], mat)
                    addVertex(a0, n, colors[i], mat); addVertex(b1, n, colors[i + 1], mat); addVertex(a1, n, colors[i + 1], mat)
                    // Cross-angled sheet so ribbon reads clearly from chase & side cameras alike
                    val upN = Vec3(0f, 1f, 0f)
                    val c0 = Vec3(cx0 - w0 * 0.9f, cy0, z0)
                    val d0 = Vec3(cx0 + w0 * 0.9f, cy0, z0)
                    val c1 = Vec3(cx1 - w1 * 0.9f, cy1, z1)
                    val d1 = Vec3(cx1 + w1 * 0.9f, cy1, z1)
                    addVertex(c0, upN, colors[i], mat); addVertex(d0, upN, colors[i], mat); addVertex(d1, upN, colors[i + 1], mat)
                    addVertex(c0, upN, colors[i], mat); addVertex(d1, upN, colors[i + 1], mat); addVertex(c1, upN, colors[i + 1], mat)
                }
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

    private fun buildTireSmokeQuadMesh() = MeshBuilder().apply {
        val mat = VertexMaterial(0f, 0.2f, emissive = 1f, clearCoat = 0f)
        val white = Color4.fromHex(0xFFFFFF, 1f)
        val bl = Vec3(-1f, -1f, 0f)
        val br = Vec3(1f, -1f, 0f)
        val tr = Vec3(1f, 1f, 0f)
        val tl = Vec3(-1f, 1f, 0f)
        addQuadUv(bl, br, tr, tl, -1f, -1f, 1f, -1f, 1f, 1f, -1f, 1f, white, mat)
        addQuadUv(bl, tl, tr, br, -1f, -1f, -1f, 1f, 1f, 1f, 1f, -1f, white, mat)
    }.build()

    private fun emitRearTireSmoke(
        pos: Vec3,
        groundY: Float,
        yawDeg: Float,
        wheelBase: Float,
        trackHalfWidth: Float,
        velX: Float,
        velZ: Float,
        intensity: Float
    ) {
        val yawRad = yawDeg * (PI.toFloat() / 180f)
        val fwdX = sin(yawRad)
        val fwdZ = cos(yawRad)
        val rightX = -cos(yawRad)
        val rightZ = sin(yawRad)
        val rearZ = -wheelBase * 0.50f
        for (side in -1..1 step 2) {
            val p = tireSmokePool[tireSmokeCursor]
            tireSmokeCursor = (tireSmokeCursor + 1) % tireSmokePool.size
            val lat = side * trackHalfWidth * 0.96f
            p.active = true
            p.x = pos.x + fwdX * rearZ + rightX * lat + (nextRand01() - 0.5f) * 0.16f
            p.y = groundY + 0.24f + nextRand01() * 0.08f
            p.z = pos.z + fwdZ * rearZ + rightZ * lat + (nextRand01() - 0.5f) * 0.16f
            p.vx = velX * 0.08f - fwdX * (0.8f + nextRand01() * 0.9f) + (nextRand01() - 0.5f) * 0.7f
            p.vy = 0.28f + nextRand01() * 0.42f
            p.vz = velZ * 0.08f - fwdZ * (0.8f + nextRand01() * 0.9f) + (nextRand01() - 0.5f) * 0.7f
            p.size = 0.34f + intensity * 0.28f + nextRand01() * 0.10f
            tireSmokeSeed = (tireSmokeSeed + 1.731f) % 10f
            p.seed = tireSmokeSeed
            p.opacity = (0.10f + intensity * 0.16f).coerceIn(0.08f, 0.26f)
            p.maxLife = 0.26f + intensity * 0.22f + nextRand01() * 0.10f
            p.life = p.maxLife
        }
    }

    private fun updateTireSmoke(dt: Float) {
        if (!physics.isCrashing) {
            val slipAbs = abs(physics.slipAngleDeg)
            // Light translucent asphalt wisps on drift, lock-up braking, hard launch wheelspin, or oil spin
            val driftSmoke = if (physics.speedMs > 15f && slipAbs > 10.5f) ((slipAbs - 10.5f) / 22f).coerceIn(0f, 0.78f) else 0f
            val brakeSmoke = if (physics.isBraking && physics.speedMs > 26f && slipAbs > 3.5f) ((physics.speedMs - 26f) / 36f).coerceIn(0f, 0.38f) else 0f
            val launchSmoke = if (physics.wheelspinIntensity > 0.25f) (physics.wheelspinIntensity * 0.45f).coerceIn(0f, 0.42f) else 0f
            val oilSmoke = if (physics.oilSlipTimer > 0f && physics.speedMs > 6f) 0.48f else 0f
            val playerIntensity = maxOf(driftSmoke, maxOf(brakeSmoke, maxOf(launchSmoke, oilSmoke)))
            if (playerIntensity > 0.12f) {
                tireSmokeAccum += dt * (3.2f + playerIntensity * 6.0f)
                while (tireSmokeAccum >= 1f) {
                    tireSmokeAccum -= 1f
                    emitRearTireSmoke(
                        pos = physics.renderPosition,
                        groundY = physics.renderGroundY,
                        yawDeg = physics.renderYawDeg,
                        wheelBase = physics.playerCarId.wheelBase,
                        trackHalfWidth = physics.playerCarId.trackHalfWidth,
                        velX = physics.velX,
                        velZ = physics.velZ,
                        intensity = playerIntensity
                    )
                }
            } else {
                tireSmokeAccum = 0f
            }

            // Nearby AI rivals only emit subtle smoke on oil/spin or extreme slide (not casual braking)
            for (i in physics.rivals.indices) {
                val r = physics.rivals[i]
                if (r.respawnTimer > 0f || r.speedMs < 16f) continue
                val dx = r.position.x - physics.position.x
                val dz = r.position.z - physics.position.z
                if (dx * dx + dz * dz > 75f * 75f) continue
                val rInt = when {
                    r.oilSlipTimer > 0f || r.spinTimer > 0f -> 0.56f
                    r.isDrifting -> ((abs(r.slipAngleDeg) - 7f) / 20f).coerceIn(0.28f, 0.72f)
                    abs(r.steerVisualDeg) > 19f && r.speedMs > 30f -> 0.28f
                    else -> 0f
                }
                if (rInt > 0.12f && nextRand01() < dt * (3.5f + rInt * 6.5f)) {
                    emitRearTireSmoke(
                        pos = r.position,
                        groundY = r.groundY,
                        yawDeg = r.yawDeg,
                        wheelBase = r.carId.wheelBase,
                        trackHalfWidth = r.carId.trackHalfWidth,
                        velX = r.velX,
                        velZ = r.velZ,
                        intensity = rInt
                    )
                }
            }
        }

        for (p in tireSmokePool) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            val drag = kotlin.math.exp((-dt * 2.2f).toDouble()).toFloat()
            p.vx *= drag
            p.vz *= drag
            p.vy *= kotlin.math.exp((-dt * 0.9f).toDouble()).toFloat()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
        }
    }

    private fun drawTireSmoke(targetVp: FloatArray, eye: Vec3, look: Vec3, fogDensity: Float) {
        val quad = tireSmokeQuadBuffer ?: return
        var anyActive = false
        for (p in tireSmokePool) {
            if (p.active) {
                anyActive = true
                break
            }
        }
        if (!anyActive) return

        var fx = look.x - eye.x
        var fy = look.y - eye.y
        var fz = look.z - eye.z
        val fLen = sqrt(fx * fx + fy * fy + fz * fz).coerceAtLeast(0.0001f)
        fx /= fLen; fy /= fLen; fz /= fLen

        var rx = -fz
        var rz = fx
        val rLen = sqrt(rx * rx + rz * rz).coerceAtLeast(0.0001f)
        rx /= rLen; rz /= rLen

        val ux = -rz * fy
        val uy = rz * fx - rx * fz
        val uz = rx * fy

        uploadVfxUniforms(eye.x, eye.y, eye.z, fogDensity)
        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        if (vfxShader.uVfxMode >= 0) GLES20.glUniform1f(vfxShader.uVfxMode, 1f)
        if (vfxShader.uVfxColor >= 0) GLES20.glUniform4f(vfxShader.uVfxColor, 0.96f, 0.93f, 0.89f, 0.72f)
        if (vfxShader.uVfxColor2 >= 0) GLES20.glUniform4f(vfxShader.uVfxColor2, 0.56f, 0.53f, 0.52f, 0.65f)

        for (p in tireSmokePool) {
            if (!p.active) continue
            val t = (p.life / p.maxLife).coerceIn(0f, 1f)
            val age = 1f - t
            val sc = p.size * (0.95f + age * 2.15f)
            val fade = (if (age < 0.14f) age / 0.14f else 1f) * t * sqrt(t)
            val alpha = p.opacity * fade
            if (alpha < 0.01f) continue

            if (vfxShader.uVfxParams >= 0) GLES20.glUniform4f(vfxShader.uVfxParams, age, p.seed, alpha, 0f)
            modelMatrix[0] = rx * sc; modelMatrix[1] = 0f;      modelMatrix[2] = rz * sc; modelMatrix[3] = 0f
            modelMatrix[4] = ux * sc; modelMatrix[5] = uy * sc; modelMatrix[6] = uz * sc; modelMatrix[7] = 0f
            modelMatrix[8] = -fx;     modelMatrix[9] = -fy;     modelMatrix[10] = -fz;    modelMatrix[11] = 0f
            modelMatrix[12] = p.x;    modelMatrix[13] = p.y;    modelMatrix[14] = p.z;    modelMatrix[15] = 1f
            Matrix.multiplyMM(mvpMatrix, 0, targetVp, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(vfxShader.uMvpMatrix, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(vfxShader.uModelMatrix, 1, false, modelMatrix, 0)
            quad.draw(vfxShader)
        }

        if (vfxShader.uVfxMode >= 0) GLES20.glUniform1f(vfxShader.uVfxMode, 0f)
        GLES20.glDepthMask(true)
        GLES20.glUseProgram(shader.programId)
    }

    private fun buildRainStreaksMesh(intensity: Float): MeshData = MeshBuilder().apply {
        val count = (160 + (intensity * 180f).toInt()).coerceIn(140, 340)
        val spanX = 36f
        val spanY = 18f
        val spanZ = 38f
        val mat = VertexMaterial(0f, 0.1f, emissive = 1.15f, clearCoat = 0f)
        val isNight = theme.weather == TrackWeather.NEON_NIGHT
        val topCol = if (isNight) Color4(0.68f, 0.88f, 1.0f, 0.0f) else Color4(0.86f, 0.93f, 0.98f, 0.0f)
        val midCol = if (isNight) Color4(0.74f, 0.90f, 1.0f, 0.34f + intensity * 0.16f) else Color4(0.88f, 0.95f, 1.0f, 0.28f + intensity * 0.22f)
        var seed = 918273u
        fun rnd(): Float {
            seed = seed * 1664525u + 1013904223u
            return ((seed shr 8) and 0xFFFFu).toFloat() / 65535f
        }
        val nUp = Vec3(0f, 1f, 0f)
        for (i in 0 until count) {
            val rx = (rnd() - 0.5f) * spanX
            val ry = rnd() * spanY
            val rz = (rnd() - 0.5f) * spanZ
            val len = 0.78f + rnd() * 0.72f + intensity * 0.35f
            val w = 0.011f + rnd() * 0.009f
            val tiltX = 0.10f + (rnd() - 0.5f) * 0.05f
            val tiltZ = -0.14f - rnd() * 0.10f
            val b0 = Vec3(rx - w, ry, rz)
            val b1 = Vec3(rx + w, ry, rz)
            val t0 = Vec3(rx - w + tiltX, ry + len, rz + tiltZ)
            val t1 = Vec3(rx + w + tiltX, ry + len, rz + tiltZ)
            addVertex(b0, nUp, midCol, mat)
            addVertex(b1, nUp, midCol, mat)
            addVertex(t1, nUp, topCol, mat)
            addVertex(b0, nUp, midCol, mat)
            addVertex(t1, nUp, topCol, mat)
            addVertex(t0, nUp, topCol, mat)
        }
    }.build()

    private fun drawRainStreaks() {
        val buf = rainStreaksBuffer ?: return
        val intensity = theme.weather.rainIntensity
        val boxY = 18f
        val fallSpeed = 24f + intensity * 14f
        val windX = sin(elapsedTime * 0.7f) * 0.6f
        val phaseY = (elapsedTime * fallSpeed) % boxY

        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glUniform1f(shader.uFogDensity, 0.025f)

        // Two staggered vertical tiles wrapped continuously around the camera (only 2 draw calls!)
        for (layer in 0..1) {
            val yOff = -phaseY + layer * boxY - 6f
            val xOff = windX + if (layer == 1) 4.2f else 0f
            val zOff = if (layer == 1) 5.5f else 0f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, camPos.x + xOff, camPos.y + yOff, camPos.z + zOff)
            uploadMatrices(modelMatrix, uploadNormals = false)
            buf.draw(shader)
        }

        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(true)
    }

    /**
     * Low-altitude & flank 3D aerodynamic slipstream/asphalt-rush streaks anchored in world space
     * so objects physically tear past the camera at 1:1+ car speed without fish-eye FOV distortion!
     */
    private fun buildSpeedStreaksMesh(): MeshData = MeshBuilder().apply {
        val count = 132
        val spanZ = 42f
        val mat = VertexMaterial(0f, 0.1f, emissive = 1.65f, clearCoat = 0f)
        val tailCol = Color4(0.86f, 0.96f, 1.0f, 0.0f)
        val coreCol = Color4(0.95f, 0.99f, 1.0f, 0.44f)
        val warmCol = Color4(1.0f, 0.92f, 0.78f, 0.36f)
        var seed = 427193u
        fun rnd(): Float {
            seed = seed * 1664525u + 1013904223u
            return ((seed shr 8) and 0xFFFFu).toFloat() / 65535f
        }
        val nUp = Vec3(0f, 1f, 0f)
        for (i in 0 until count) {
            val side = if (i % 2 == 0) 1f else -1f
            // Keep the center 2.2m clear around the car so streaks whip cleanly past fenders & screen edges!
            val rx = side * (2.3f + rnd() * 9.8f)
            val ry = 0.14f + rnd() * 3.8f
            val rz = rnd() * spanZ
            val len = 3.2f + rnd() * 5.8f
            val w = 0.018f + rnd() * 0.022f
            val cMid = if (i % 4 == 0) warmCol else coreCol
            // Horizontal flat ribbon + slight vertical tilt so visible from both low chase & angled cameras
            val f0 = Vec3(rx - w, ry, rz)
            val f1 = Vec3(rx + w, ry, rz)
            val b0 = Vec3(rx - w, ry + 0.02f, rz - len)
            val b1 = Vec3(rx + w, ry + 0.02f, rz - len)
            addVertex(f0, nUp, cMid, mat)
            addVertex(f1, nUp, cMid, mat)
            addVertex(b1, nUp, tailCol, mat)
            addVertex(f0, nUp, cMid, mat)
            addVertex(b1, nUp, tailCol, mat)
            addVertex(b0, nUp, tailCol, mat)
        }
    }.build()

    private fun drawSpeedStreaks() {
        val buf = speedStreaksBuffer ?: return
        val speedMs = physics.speedMs
        val intensity = (((speedMs - 30f) / 68f).coerceIn(0f, 1.0f) + if (physics.nitroActive) 0.48f else 0f).coerceIn(0f, 1.35f)
        if (intensity <= 0.04f) return
        val spanZ = 42f
        val phaseZ = ((speedStreakDist % spanZ) + spanZ) % spanZ
        val yawDeg = physics.renderYawDeg
        val pPos = physics.renderPosition

        GLES20.glDepthMask(false)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)
        GLES20.glUniform1f(shader.uFogDensity, 0.022f)
        val stretchZ = (0.72f + intensity * 0.85f).coerceIn(0.72f, 2.0f)

        // Two seamlessly wrapped longitudinal corridors traveling right past the car (2 zero-GC draw calls)
        for (layer in 0..1) {
            val zOff = -phaseZ + layer * spanZ - spanZ * 0.35f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, pPos.x, pPos.y, pPos.z)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, zOff)
            Matrix.scaleM(modelMatrix, 0, 1.0f, 1.0f, stretchZ)
            uploadMatrices(modelMatrix, uploadNormals = false)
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
        val key = cachedKeyColor
        val fill = cachedFillColor
        val rim = cachedRimColor
        val fog = cachedFogColor
        val reflScale = graphicsSettings.reflectionQuality.factor
        val motionScale = if (graphicsSettings.motionBlurEnabled) graphicsSettings.motionBlurStrength else 0f

        GLES20.glUniform3f(shader.uCameraPos, camPos.x, camPos.y, camPos.z)
        GLES20.glUniform4f(shader.uKeyColor, key.r, key.g, key.b, theme.keyIntensity * (0.85f + reflScale * 0.15f))
        GLES20.glUniform4f(shader.uFillColor, fill.r, fill.g, fill.b, 0.64f * (0.75f + reflScale * 0.25f))
        GLES20.glUniform4f(shader.uRimColor, rim.r, rim.g, rim.b, 1.18f * (0.7f + graphicsSettings.bloomGlowStrength * 0.35f))
        GLES20.glUniform3f(shader.uFogColor, fog.r, fog.g, fog.b)
        GLES20.glUniform1f(shader.uFogDensity, theme.fogDensity * theme.weather.fogDensityScale)
        GLES20.glUniform1f(shader.uAmbientStrength, theme.ambientStrength)
        GLES20.glUniform1f(shader.uReflectionPass, 0f)
        GLES20.glUniform1f(shader.uShadowPass, 0f)
        GLES20.glUniform1f(shader.uRoadPass, 0f)
        if (shader.uVfxMode >= 0) GLES20.glUniform1f(shader.uVfxMode, 0f)
        if (shader.uSkyPass >= 0) GLES20.glUniform1f(shader.uSkyPass, 0f)
        if (shader.uSunDir >= 0) GLES20.glUniform3f(shader.uSunDir, cachedSunDir.x, cachedSunDir.y, cachedSunDir.z)
        if (shader.uWeatherParams >= 0) {
            GLES20.glUniform4f(
                shader.uWeatherParams,
                theme.weather.rainIntensity,
                cachedIsNight,
                theme.weather.cloudCoverage,
                theme.weather.wetness
            )
        }
        if (shader.uHorizonColor >= 0) GLES20.glUniform3f(shader.uHorizonColor, cachedHorizonColor.r, cachedHorizonColor.g, cachedHorizonColor.b)
        if (shader.uZenithColor >= 0) GLES20.glUniform3f(shader.uZenithColor, cachedZenithColor.r, cachedZenithColor.g, cachedZenithColor.b)
        val speedNorm = (physics.speedMs / 92f).coerceIn(0f, 1.35f) * (0.4f + motionScale * 0.75f)
        val yawRad = physics.renderYawDeg * (PI.toFloat() / 180f)
        val carPos = physics.renderPosition
        GLES20.glUniform1f(shader.uSpeedNorm, speedNorm)
        if (shader.uCarPos >= 0) GLES20.glUniform3f(shader.uCarPos, carPos.x, carPos.y, carPos.z)
        if (shader.uSpeed >= 0) GLES20.glUniform1f(shader.uSpeed, physics.speedMs)
        if (shader.uCarBodyPass >= 0) GLES20.glUniform1f(shader.uCarBodyPass, 0f)
        if (shader.uBrakeIntensity >= 0) GLES20.glUniform1f(shader.uBrakeIntensity, 0f)
        val fx = sin(yawRad)
        val fz = cos(yawRad)
        GLES20.glUniform2f(shader.uCarForward, fx, fz)
        GLES20.glUniform1f(shader.uTime, elapsedTime)
        val nitroOn = physics.nitroActive && !physics.isCrashing
        GLES20.glUniform1f(shader.uRevIntensity, if (nitroOn) 0.9f else 0f)
        if (shader.uNitroActive >= 0) GLES20.glUniform1f(shader.uNitroActive, if (nitroOn) 1f else 0f)

        // Headlights activate naturally at night/dusk, inside tunnels, in rain/wetness, or in heavy fog (OFF in clear daylight!)
        val weatherBeam = maxOf(
            if (theme.weather.rainIntensity > 0.15f) (theme.weather.rainIntensity * 0.78f).coerceIn(0.45f, 0.74f) else 0f,
            if (theme.weather.wetness > 0.20f) (theme.weather.wetness * 0.72f).coerceIn(0.42f, 0.64f) else 0f,
            if (theme.weather.fogDensityScale > 1.08f) ((theme.weather.fogDensityScale - 0.92f) * 0.85f).coerceIn(0.38f, 0.62f) else 0f
        )
        val headlightOn = when {
            theme.isNightOrDusk || physics.isPlayerInTunnel -> 0.86f
            weatherBeam > 0f -> weatherBeam
            else -> 0.0f
        }
        if (shader.uHeadlightStrength >= 0) GLES20.glUniform1f(shader.uHeadlightStrength, headlightOn)

        // Real physical taillight spill (strictly when actually braking!) + headlight origin slots
        // for player (slot 0) + 3 closest AI rivals (slots 1..3) with zero allocations.
        val pStrength = if (physics.isBraking && !physics.isCrashing) 1.0f else 0.0f
        if (shader.uBrakePos0 >= 0) GLES20.glUniform4f(shader.uBrakePos0, carPos.x, carPos.y, carPos.z, pStrength)
        if (shader.uBrakeFwd0 >= 0) GLES20.glUniform2f(shader.uBrakeFwd0, fx, fz)

        var i0 = -1; var d0 = Float.POSITIVE_INFINITY
        var i1 = -1; var d1 = Float.POSITIVE_INFINITY
        var i2 = -1; var d2 = Float.POSITIVE_INFINITY
        val rivalsList = physics.rivals
        for (ri in rivalsList.indices) {
            val rv = rivalsList[ri]
            val dx = rv.position.x - carPos.x
            val dz = rv.position.z - carPos.z
            val d2s = dx * dx + dz * dz
            if (d2s < d0) {
                i2 = i1; d2 = d1
                i1 = i0; d1 = d0
                i0 = ri; d0 = d2s
            } else if (d2s < d1) {
                i2 = i1; d2 = d1
                i1 = ri; d1 = d2s
            } else if (d2s < d2) {
                i2 = ri; d2 = d2s
            }
        }

        uploadRivalLightSlot(i0, shader.uBrakePos1, shader.uBrakeFwd1)
        uploadRivalLightSlot(i1, shader.uBrakePos2, shader.uBrakeFwd2)
        uploadRivalLightSlot(i2, shader.uBrakePos3, shader.uBrakeFwd3)
    }

    private fun uploadSkyUniforms(eyeX: Float, eyeY: Float, eyeZ: Float, targetVp: FloatArray) {
        GLES20.glUseProgram(skyShader.programId)
        val key = cachedKeyColor
        val rim = cachedRimColor
        val fog = cachedFogColor
        val reflScale = graphicsSettings.reflectionQuality.factor
        if (skyShader.uCameraPos >= 0) GLES20.glUniform3f(skyShader.uCameraPos, eyeX, eyeY, eyeZ)
        if (skyShader.uKeyColor >= 0) GLES20.glUniform4f(skyShader.uKeyColor, key.r, key.g, key.b, theme.keyIntensity * (0.85f + reflScale * 0.15f))
        if (skyShader.uRimColor >= 0) GLES20.glUniform4f(skyShader.uRimColor, rim.r, rim.g, rim.b, 1.18f * (0.7f + graphicsSettings.bloomGlowStrength * 0.35f))
        if (skyShader.uFogColor >= 0) GLES20.glUniform3f(skyShader.uFogColor, fog.r, fog.g, fog.b)
        if (skyShader.uTime >= 0) GLES20.glUniform1f(skyShader.uTime, elapsedTime)
        if (skyShader.uSunDir >= 0) GLES20.glUniform3f(skyShader.uSunDir, cachedSunDir.x, cachedSunDir.y, cachedSunDir.z)
        if (skyShader.uWeatherParams >= 0) {
            GLES20.glUniform4f(
                skyShader.uWeatherParams,
                theme.weather.rainIntensity,
                cachedIsNight,
                theme.weather.cloudCoverage,
                theme.weather.wetness
            )
        }
        if (skyShader.uHorizonColor >= 0) GLES20.glUniform3f(skyShader.uHorizonColor, cachedHorizonColor.r, cachedHorizonColor.g, cachedHorizonColor.b)
        if (skyShader.uZenithColor >= 0) GLES20.glUniform3f(skyShader.uZenithColor, cachedZenithColor.r, cachedZenithColor.g, cachedZenithColor.b)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, eyeX, eyeY, eyeZ)
        Matrix.multiplyMM(mvpMatrix, 0, targetVp, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(skyShader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(skyShader.uModelMatrix, 1, false, modelMatrix, 0)
    }

    private fun uploadVfxUniforms(eyeX: Float, eyeY: Float, eyeZ: Float, fogDensity: Float) {
        GLES20.glUseProgram(vfxShader.programId)
        if (vfxShader.uCameraPos >= 0) GLES20.glUniform3f(vfxShader.uCameraPos, eyeX, eyeY, eyeZ)
        if (vfxShader.uFogDensity >= 0) GLES20.glUniform1f(vfxShader.uFogDensity, fogDensity)
        if (vfxShader.uTime >= 0) GLES20.glUniform1f(vfxShader.uTime, elapsedTime)
    }

    private fun uploadRivalLightSlot(rIdx: Int, posLoc: Int, fwdLoc: Int) {
        if (posLoc < 0) return
        if (rIdx >= 0) {
            val rv = physics.rivals[rIdx]
            val ry = rv.yawDeg * (PI.toFloat() / 180f)
            GLES20.glUniform4f(posLoc, rv.position.x, rv.position.y, rv.position.z, if (rv.isBraking) 1.0f else 0.0f)
            if (fwdLoc >= 0) GLES20.glUniform2f(fwdLoc, sin(ry), cos(ry))
        } else {
            GLES20.glUniform4f(posLoc, 0f, -999f, 0f, 0f)
        }
    }

    private fun uploadMatrices(model: FloatArray, uploadNormals: Boolean = true) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, model, 0)

        if (uploadNormals) {
            normalMatrix[0] = model[0]; normalMatrix[1] = model[1]; normalMatrix[2] = model[2]
            normalMatrix[3] = model[4]; normalMatrix[4] = model[5]; normalMatrix[5] = model[6]
            normalMatrix[6] = model[8]; normalMatrix[7] = model[9]; normalMatrix[8] = model[10]
            GLES20.glUniformMatrix3fv(shader.uNormalMatrix, 1, false, normalMatrix, 0)
        }
    }

    private fun wrapAngleDeg(deg: Float): Float {
        var a = deg % 360f
        if (a > 180f) a -= 360f
        if (a < -180f) a += 360f
        return a
    }

    private fun initSkidVbo() {
        GLES20.glGenBuffers(1, skidIdScratch, 0)
        skidVboId = skidIdScratch[0]
        if (skidVboId != 0) {
            skidFloatBuf.position(0)
            skidFloatBuf.put(skidVerts)
            skidFloatBuf.position(0)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, skidVboId)
            GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, skidVerts.size * 4, skidFloatBuf, GLES20.GL_DYNAMIC_DRAW)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    private fun markSkidDirty(seg: Int) {
        if (seg < skidDirtyMinSeg) skidDirtyMinSeg = seg
        if (seg > skidDirtyMaxSeg) skidDirtyMaxSeg = seg
        skidDirty = true
    }

    private fun resetSkidMarks() {
        skidVerts.fill(0f)
        skidActive.fill(false)
        skidSpawnTime.fill(0f)
        skidBaseAlpha.fill(0f)
        playerSkidPrevValid.fill(false)
        rivalSkidPrevValid.fill(false)
        skidCursor = 0
        skidHighWaterSeg = 0
        skidFadeTimer = 0f
        skidAnyActive = false
        skidDirtyMinSeg = 0
        skidDirtyMaxSeg = MAX_SKID_SEGMENTS - 1
        skidDirty = true
    }

    private fun writeSkidVertex(offset: Int, x: Float, y: Float, z: Float, alpha: Float) {
        skidVerts[offset] = x
        skidVerts[offset + 1] = y
        skidVerts[offset + 2] = z
        skidVerts[offset + 3] = 0f
        skidVerts[offset + 4] = 1f
        skidVerts[offset + 5] = 0f
        skidVerts[offset + 6] = 0.032f
        skidVerts[offset + 7] = 0.034f
        skidVerts[offset + 8] = 0.040f
        skidVerts[offset + 9] = alpha
        skidVerts[offset + 10] = 0f
        skidVerts[offset + 11] = 0.90f
        skidVerts[offset + 12] = 0f
        skidVerts[offset + 13] = 0f
        skidVerts[offset + 14] = 0f
        skidVerts[offset + 15] = 0f
    }

    private fun emitSkidSegment(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        halfWidth: Float,
        alpha: Float
    ) {
        val dx = x1 - x0
        val dz = z1 - z0
        val lenSq = dx * dx + dz * dz
        if (lenSq < 0.04f || lenSq > 36f) return
        val invLen = 1f / sqrt(lenSq)
        val rx = -dz * invLen * halfWidth
        val rz = dx * invLen * halfWidth
        val seg = skidCursor
        skidCursor = (skidCursor + 1) % MAX_SKID_SEGMENTS
        if (seg + 1 > skidHighWaterSeg) skidHighWaterSeg = seg + 1
        skidActive[seg] = true
        skidSpawnTime[seg] = elapsedTime
        skidBaseAlpha[seg] = alpha
        val base = seg * 6 * MeshData.FLOATS_PER_VERTEX
        val fpv = MeshData.FLOATS_PER_VERTEX
        val py0 = y0 + 0.045f
        val py1 = y1 + 0.045f
        // Two flat world-space triangles forming one rubber track segment
        writeSkidVertex(base, x0 - rx, py0, z0 - rz, alpha)
        writeSkidVertex(base + fpv, x0 + rx, py0, z0 + rz, alpha)
        writeSkidVertex(base + fpv * 2, x1 + rx, py1, z1 + rz, alpha)
        writeSkidVertex(base + fpv * 3, x0 - rx, py0, z0 - rz, alpha)
        writeSkidVertex(base + fpv * 4, x1 + rx, py1, z1 + rz, alpha)
        writeSkidVertex(base + fpv * 5, x1 - rx, py1, z1 - rz, alpha)
        skidAnyActive = true
        markSkidDirty(seg)
    }

    private fun updateSkidMarks() {
        val slipAbs = abs(physics.slipAngleDeg)
        val pOnGround = !physics.isCrashing && !physics.isPlayerOnLoop && physics.airY < 0.14f
        val rearIntensity = if (!pOnGround || physics.speedMs < 2.2f) 0f else {
            val driftMark = if (slipAbs > 6.5f) ((slipAbs - 6.5f) / 14f).coerceIn(0f, 0.72f) else 0f
            val brakeMark = if (physics.isBraking && physics.speedMs > 10f) 0.56f else 0f
            val launchMark = if (physics.wheelspinIntensity > 0.18f) (physics.wheelspinIntensity * 0.62f).coerceIn(0f, 0.62f) else 0f
            val oilMark = if (physics.oilSlipTimer > 0f) 0.66f else 0f
            maxOf(driftMark, maxOf(brakeMark, maxOf(launchMark, oilMark)))
        }
        val frontIntensity = if (!pOnGround || physics.speedMs < 8f) 0f else {
            val fBrake = if (physics.isBraking && physics.speedMs > 14f) 0.52f else 0f
            val fDrift = if (slipAbs > 12f) ((slipAbs - 12f) / 18f).coerceIn(0f, 0.45f) else 0f
            maxOf(fBrake, fDrift)
        }
        val pYawRad = physics.renderYawDeg * (PI.toFloat() / 180f)
        val pFwdX = sin(pYawRad); val pFwdZ = cos(pYawRad)
        val pRightX = -cos(pYawRad); val pRightZ = sin(pYawRad)
        val pHalfWb = physics.playerCarId.wheelBase * 0.5f
        val pTrack = physics.playerCarId.trackHalfWidth
        val pTireW = 0.125f
        val pPos = physics.renderPosition
        val pGy = physics.renderGroundY

        for (w in 0..3) {
            val intensity = if (w < 2) rearIntensity else frontIntensity
            if (intensity <= 0.08f) {
                playerSkidPrevValid[w] = false
                continue
            }
            val zOff = if (w < 2) -pHalfWb else pHalfWb
            val side = if (w % 2 == 0) -1f else 1f
            val wx = pPos.x + pFwdX * zOff + pRightX * (side * pTrack)
            val wz = pPos.z + pFwdZ * zOff + pRightZ * (side * pTrack)
            if (playerSkidPrevValid[w]) {
                val dx = wx - playerSkidPrevX[w]
                val dz = wz - playerSkidPrevZ[w]
                if (dx * dx + dz * dz >= 0.42f * 0.42f) {
                    emitSkidSegment(playerSkidPrevX[w], playerSkidPrevY[w], playerSkidPrevZ[w], wx, pGy, wz, pTireW, intensity)
                    playerSkidPrevX[w] = wx; playerSkidPrevY[w] = pGy; playerSkidPrevZ[w] = wz
                }
            } else {
                playerSkidPrevX[w] = wx; playerSkidPrevY[w] = pGy; playerSkidPrevZ[w] = wz
                playerSkidPrevValid[w] = true
            }
        }

        // Nearby AI rivals leave rear skidmarks when drifting, braking hard, or spinning on oil
        val maxRivals = minOf(physics.rivals.size, 4)
        for (i in 0 until maxRivals) {
            val r = physics.rivals[i]
            val slotBase = i * 2
            val dxP = r.position.x - pPos.x
            val dzP = r.position.z - pPos.z
            val near = dxP * dxP + dzP * dzP <= 95f * 95f
            val rInt = if (!near || r.respawnTimer > 0f || r.isOnLoop || r.airY > 0.14f || r.speedMs < 8f) 0f else {
                when {
                    r.oilSlipTimer > 0f || r.spinTimer > 0f -> 0.58f
                    r.isDrifting -> ((abs(r.slipAngleDeg) - 6f) / 16f).coerceIn(0.28f, 0.62f)
                    r.isBraking && r.speedMs > 18f -> 0.42f
                    else -> 0f
                }
            }
            if (rInt <= 0.08f) {
                rivalSkidPrevValid[slotBase] = false
                rivalSkidPrevValid[slotBase + 1] = false
                continue
            }
            val rYawRad = r.yawDeg * (PI.toFloat() / 180f)
            val rFwdX = sin(rYawRad); val rFwdZ = cos(rYawRad)
            val rRightX = -cos(rYawRad); val rRightZ = sin(rYawRad)
            val rRearZ = -r.carId.wheelBase * 0.5f
            val rTrack = r.carId.trackHalfWidth
            for (s in 0..1) {
                val sl = slotBase + s
                val side = if (s == 0) -1f else 1f
                val wx = r.position.x + rFwdX * rRearZ + rRightX * (side * rTrack)
                val wz = r.position.z + rFwdZ * rRearZ + rRightZ * (side * rTrack)
                if (rivalSkidPrevValid[sl]) {
                    val dx = wx - rivalSkidPrevX[sl]
                    val dz = wz - rivalSkidPrevZ[sl]
                    if (dx * dx + dz * dz >= 0.55f * 0.55f) {
                        emitSkidSegment(rivalSkidPrevX[sl], rivalSkidPrevY[sl], rivalSkidPrevZ[sl], wx, r.groundY, wz, 0.12f, rInt)
                        rivalSkidPrevX[sl] = wx; rivalSkidPrevY[sl] = r.groundY; rivalSkidPrevZ[sl] = wz
                    }
                } else {
                    rivalSkidPrevX[sl] = wx; rivalSkidPrevY[sl] = r.groundY; rivalSkidPrevZ[sl] = wz
                    rivalSkidPrevValid[sl] = true
                }
            }
        }

        // Smooth 30-second lifetime fade-out (throttled to ~8 Hz + bounded to high-water mark)
        if (!skidAnyActive) return
        skidFadeTimer += physics.lastScaledDt
        if (skidFadeTimer < 0.12f) return
        skidFadeTimer = 0f
        val fpv = MeshData.FLOATS_PER_VERTEX
        var stillActive = false
        val scanLimit = skidHighWaterSeg.coerceAtMost(MAX_SKID_SEGMENTS)
        for (i in 0 until scanLimit) {
            if (!skidActive[i]) continue
            val age = elapsedTime - skidSpawnTime[i]
            val base = i * 6 * fpv
            if (age >= SKID_LIFETIME_SEC || age < 0f) {
                skidActive[i] = false
                for (v in 0..5) {
                    skidVerts[base + v * fpv + 9] = 0f
                }
                markSkidDirty(i)
            } else {
                stillActive = true
                if (age > SKID_FADE_START_SEC) {
                    val fade = (1f - (age - SKID_FADE_START_SEC) / (SKID_LIFETIME_SEC - SKID_FADE_START_SEC)).coerceIn(0f, 1f)
                    val a = skidBaseAlpha[i] * fade
                    for (v in 0..5) {
                        skidVerts[base + v * fpv + 9] = a
                    }
                    markSkidDirty(i)
                }
            }
        }
        skidAnyActive = stillActive
    }

    private fun drawSkidMarks() {
        val vbo = skidVboId
        if (vbo == 0 || (!skidAnyActive && !skidDirty)) return
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        if (skidDirty && skidDirtyMaxSeg >= skidDirtyMinSeg) {
            val minSeg = skidDirtyMinSeg.coerceIn(0, MAX_SKID_SEGMENTS - 1)
            val maxSeg = skidDirtyMaxSeg.coerceIn(minSeg, MAX_SKID_SEGMENTS - 1)
            val startFloat = minSeg * 6 * MeshData.FLOATS_PER_VERTEX
            val countFloats = (maxSeg - minSeg + 1) * 6 * MeshData.FLOATS_PER_VERTEX
            skidFloatBuf.position(0)
            skidFloatBuf.put(skidVerts, startFloat, countFloats)
            skidFloatBuf.position(0)
            GLES20.glBufferSubData(GLES20.GL_ARRAY_BUFFER, startFloat * 4, countFloats * 4, skidFloatBuf)
            skidDirtyMinSeg = Int.MAX_VALUE
            skidDirtyMaxSeg = -1
            skidDirty = false
        }
        if (!skidAnyActive || skidHighWaterSeg <= 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            return
        }
        Matrix.setIdentityM(modelMatrix, 0)
        uploadMatrices(modelMatrix, uploadNormals = false)
        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glPolygonOffset(-2.0f, -2.0f)
        val stride = MeshData.FLOATS_PER_VERTEX * 4
        GLES20.glEnableVertexAttribArray(shader.aPosition)
        GLES20.glVertexAttribPointer(shader.aPosition, 3, GLES20.GL_FLOAT, false, stride, 0)
        GLES20.glEnableVertexAttribArray(shader.aNormal)
        GLES20.glVertexAttribPointer(shader.aNormal, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
        GLES20.glEnableVertexAttribArray(shader.aColor)
        GLES20.glVertexAttribPointer(shader.aColor, 4, GLES20.GL_FLOAT, false, stride, 6 * 4)
        GLES20.glEnableVertexAttribArray(shader.aMaterial)
        GLES20.glVertexAttribPointer(shader.aMaterial, 4, GLES20.GL_FLOAT, false, stride, 10 * 4)
        if (shader.aTrackUV >= 0) {
            GLES20.glEnableVertexAttribArray(shader.aTrackUV)
            GLES20.glVertexAttribPointer(shader.aTrackUV, 2, GLES20.GL_FLOAT, false, stride, 14 * 4)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, skidHighWaterSeg * 6)
        if (shader.aTrackUV >= 0) GLES20.glDisableVertexAttribArray(shader.aTrackUV)
        GLES20.glDisableVertexAttribArray(shader.aPosition)
        GLES20.glDisableVertexAttribArray(shader.aNormal)
        GLES20.glDisableVertexAttribArray(shader.aColor)
        GLES20.glDisableVertexAttribArray(shader.aMaterial)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glDepthMask(true)
    }

    companion object {
        private const val CHUNK_LOAD_RADIUS_SQ = 340f * 340f
        private const val CHUNK_UNLOAD_RADIUS_SQ = 480f * 480f
        private const val MAX_SKID_SEGMENTS = 900
        private const val SKID_LIFETIME_SEC = 30.0f
        private const val SKID_FADE_START_SEC = 22.0f
        private const val GL_KEEP_VAL = GLES20.GL_KEEP
        const val MIRROR_LEFT_FRAC = 0.305f
        const val MIRROR_WIDTH_FRAC = 0.390f
        const val MIRROR_TOP_FRAC = 0.022f
        const val MIRROR_HEIGHT_FRAC = 0.114f
    }
}
