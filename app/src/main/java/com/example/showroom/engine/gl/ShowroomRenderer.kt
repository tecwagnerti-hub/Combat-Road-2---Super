package com.example.showroom.engine.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.showroom.engine.geometry.CarMeshGenerator
import com.example.showroom.engine.geometry.GarageMeshGenerator
import com.example.showroom.engine.math.Color4
import com.example.showroom.engine.geometry.GeneratedCarMeshes
import com.example.showroom.engine.geometry.GeneratedGarageMeshes
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.GarageLightingPreset
import com.example.showroom.engine.model.GraphicsPreset
import com.example.showroom.engine.model.GraphicsSettings
import com.example.showroom.engine.model.ReflectionQuality
import com.example.showroom.engine.scene.GameScene
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-performance OpenGL ES showroom renderer inspired by GRID 2.
 *
 * Rendering pipeline per frame:
 *  1. Clear color / depth / stencil buffers.
 *  2. Mark the concrete floor & turntable area in the stencil buffer.
 *  3. Render inverted car reflection clipped strictly inside the floor stencil mask.
 *  4. Render translucent glossy concrete floor & turntable over the reflection.
 *  5. Render soft contact AO shadow skirt under the car.
 *  6. Render the real car chassis, steering wheels, spinning rims/rotors & upright calipers.
 *  7. Render the industrial garage structure & glowing overhead LED light bars.
 */
class ShowroomRenderer(
    initialConfig: CarBuildConfig = CarBuildConfig(),
    private val autoWarmup: Boolean = true,
    @Volatile var graphicsSettings: GraphicsSettings = GraphicsSettings()
) : GLSurfaceView.Renderer, GameScene {

    fun applyGraphicsSettings(settings: GraphicsSettings) {
        graphicsSettings = settings
    }

    private val shader = ShaderProgram()

    // Reusable matrices (zero allocations per frame!)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(9)
    private val reflMatrix = FloatArray(16)
    private val baseCarMatrix = FloatArray(16)
    private val shadowProjMatrix = FloatArray(16)
    private val shadowRootMatrix = FloatArray(16)

    // Current scene state (updated safely from UI thread via volatile/pending flags)
    @Volatile private var pendingCarConfig: CarBuildConfig? = null
    @Volatile private var pendingLighting: GarageLightingPreset? = null
    @Volatile private var prebuiltCarMeshes: GeneratedCarMeshes? = null
    @Volatile private var prebuiltGarageMeshes: GeneratedGarageMeshes? = null
    @Volatile private var initStage: Int = 0 // 0=fast clear frame, 1=compile shader, 2=ready
    private val warmupRunning = AtomicBoolean(false)
    private var activeConfig: CarBuildConfig = initialConfig
    private var activeLighting: GarageLightingPreset = initialConfig.lighting

    // GPU mesh buffers
    private var carBodyBuffer: GlMeshBuffer? = null
    private var carWheelBuffer: GlMeshBuffer? = null
    private var carCaliperBuffer: GlMeshBuffer? = null
    private var carShadowBuffer: GlMeshBuffer? = null
    private var garageFloorBuffer: GlMeshBuffer? = null
    private var garageStructureBuffer: GlMeshBuffer? = null
    private var garageEmissiveBuffer: GlMeshBuffer? = null

    @Volatile private var disposed: Boolean = false
    private var pendingUpdateApplied: Boolean = false
    private var cachedLightingKey: GarageLightingPreset? = null
    private var cachedBgColor = Color4(0.04f, 0.055f, 0.08f)
    private var cachedKeyColor = Color4(1f, 0.95f, 0.86f)
    private var cachedFillColor = Color4(0.43f, 0.58f, 0.77f)
    private var cachedRimColor = Color4(1f, 0.48f, 0.18f)
    private var cachedFogColor = Color4(0.05f, 0.07f, 0.09f)

    init {
        if (autoWarmup) {
            startWarmupIfNeeded(initialConfig, initialConfig.lighting)
        }
    }

    private fun startWarmupIfNeeded(carCfg: CarBuildConfig, lightingCfg: GarageLightingPreset) {
        if (disposed) return
        if (prebuiltCarMeshes != null && prebuiltGarageMeshes != null) return
        if (!warmupRunning.compareAndSet(false, true)) return
        Thread {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND)
            try {
                if (prebuiltCarMeshes == null) {
                    prebuiltCarMeshes = CarMeshGenerator.generate(carCfg)
                }
                if (prebuiltGarageMeshes == null) {
                    prebuiltGarageMeshes = GarageMeshGenerator.generate(lightingCfg)
                }
            } finally {
                warmupRunning.set(false)
            }
        }.apply {
            name = "ShowroomMeshWarmup"
            isDaemon = true
            start()
        }
    }

    // Camera state (smoothly damped toward target!)
    private var currentYaw = CameraPreset.HERO_THREE_QUARTER.yawDeg
    private var currentPitch = CameraPreset.HERO_THREE_QUARTER.pitchDeg
    private var currentDist = CameraPreset.HERO_THREE_QUARTER.distance
    private var currentTargetX = CameraPreset.HERO_THREE_QUARTER.targetX
    private var currentTargetY = CameraPreset.HERO_THREE_QUARTER.targetY
    private var currentTargetZ = CameraPreset.HERO_THREE_QUARTER.targetZ
    private var currentFov = CameraPreset.HERO_THREE_QUARTER.fovDeg

    @Volatile private var targetYaw = currentYaw
    @Volatile private var targetPitch = currentPitch
    @Volatile private var targetDist = currentDist
    @Volatile private var targetX = currentTargetX
    @Volatile private var targetY = currentTargetY
    @Volatile private var targetZ = currentTargetZ
    @Volatile private var targetFov = currentFov

    @Volatile var autoOrbit: Boolean = true
    @Volatile var turntableSpin: Boolean = true

    // Animation & engine rev physics
    private var elapsedTime = 0f
    private var lastFrameNanos = 0L
    private var carYawAngle = -14f
    private var wheelSpinAngle = 0f
    private var wheelSpinSpeed = 0f
    @Volatile private var revIntensity = 0f
    private var aspectRatio = 0.6f

    // --- Public API for easy import into any Android game ---

    fun updateCarConfig(config: CarBuildConfig) {
        if (config != activeConfig) {
            pendingCarConfig = config
        }
        if (config.lighting != activeLighting) {
            pendingLighting = config.lighting
        }
    }

    fun applyCameraPreset(preset: CameraPreset) {
        targetYaw = preset.yawDeg
        targetPitch = preset.pitchDeg
        targetDist = preset.distance
        targetX = preset.targetX
        targetY = preset.targetY
        targetZ = preset.targetZ
        targetFov = preset.fovDeg
    }

    private var stickOrbitX = 0f
    private var stickOrbitY = 0f

    fun onOrbitDrag(deltaX: Float, deltaY: Float) {
        autoOrbit = false
        targetYaw -= deltaX * 0.28f
        targetPitch = (targetPitch + deltaY * 0.20f).coerceIn(3.5f, 68f)
    }

    fun setStickOrbit(x: Float, y: Float) {
        stickOrbitX = x.coerceIn(-1f, 1f)
        stickOrbitY = y.coerceIn(-1f, 1f)
    }

    fun onZoom(scaleFactor: Float) {
        if (scaleFactor > 0f) {
            targetDist = (targetDist / scaleFactor).coerceIn(2.65f, 7.15f)
        }
    }

    fun triggerRev() {
        revIntensity = 1.0f
        wheelSpinSpeed = 16.0f
    }

    // --- GameScene lifecycle (strictly isolated Showroom scene) ---

    override fun load(onProgress: (Float) -> Unit) {
        if (disposed) return
        onProgress(0.10f)
        if (prebuiltCarMeshes == null) {
            prebuiltCarMeshes = CarMeshGenerator.generate(activeConfig)
        }
        onProgress(0.50f)
        if (disposed) {
            prebuiltCarMeshes = null
            return
        }
        if (prebuiltGarageMeshes == null) {
            prebuiltGarageMeshes = GarageMeshGenerator.generate(activeLighting)
        }
        onProgress(0.95f)
        if (disposed) {
            prebuiltCarMeshes = null
            prebuiltGarageMeshes = null
            return
        }
        onProgress(1.0f)
    }

    override fun onViewportChanged(width: Int, height: Int) {
        val safeH = if (height <= 0) 1 else height
        aspectRatio = width.toFloat() / safeH.toFloat()
        GLES20.glViewport(0, 0, width, safeH)
    }

    override fun onGlContextReset() {
        if (disposed) return
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        // Reset references cleanly (old GL context resources are discarded automatically)
        carBodyBuffer = null
        carWheelBuffer = null
        carCaliperBuffer = null
        carShadowBuffer = null
        garageFloorBuffer = null
        garageStructureBuffer = null
        garageEmissiveBuffer = null
        initStage = 0
        GlMeshBuffer.resetCapabilityCache()
        lastFrameNanos = System.nanoTime()
        startWarmupIfNeeded(activeConfig, activeLighting)
    }

    override fun update(dt: Float) {
        if (disposed) return
        val clampedDt = dt.coerceIn(0.001f, 0.05f)
        elapsedTime += clampedDt

        // Smooth left-analog stick orbit (mirrors touch drag in garage/showroom)
        if (kotlin.math.abs(stickOrbitX) > 0.01f || kotlin.math.abs(stickOrbitY) > 0.01f) {
            autoOrbit = false
            targetYaw -= stickOrbitX * clampedDt * 125f
            targetPitch = (targetPitch + stickOrbitY * clampedDt * 75f).coerceIn(3.5f, 68f)
        } else if (autoOrbit) {
            targetYaw += clampedDt * 7.5f
        }
        if (turntableSpin) {
            carYawAngle += clampedDt * 4.2f
        }
        val damp = (1f - kotlin.math.exp(-clampedDt * 7.0)).toFloat()
        currentYaw += (targetYaw - currentYaw) * damp
        currentPitch += (targetPitch - currentPitch) * damp
        currentDist += (targetDist - currentDist) * damp
        currentTargetX += (targetX - currentTargetX) * damp
        currentTargetY += (targetY - currentTargetY) * damp
        currentTargetZ += (targetZ - currentTargetZ) * damp
        currentFov += (targetFov - currentFov) * damp

        // Engine rev decay (vibrating micro-chassis lift + wheel spin)
        if (revIntensity > 0.001f) {
            revIntensity = (revIntensity - clampedDt * 1.15f).coerceAtLeast(0f)
        }
        if (wheelSpinSpeed > 0.005f) {
            wheelSpinAngle += wheelSpinSpeed * clampedDt * (180f / Math.PI.toFloat())
            wheelSpinSpeed *= (1f - clampedDt * 1.4f).coerceAtLeast(0f)
        }
        pendingUpdateApplied = true
    }

    override fun render() {
        if (disposed) return
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        refreshCachedLightingIfNeeded()
        GLES20.glClearColor(cachedBgColor.r, cachedBgColor.g, cachedBgColor.b, 1f)

        // When invoked as a pre-loaded GameScene, compile shader & upload buffers immediately on first render
        val hasPrebuiltReady = prebuiltCarMeshes != null && prebuiltGarageMeshes != null
        if (!autoWarmup && initStage < 2) {
            shader.compile()
            initStage = 2
        }

        // Stage 0: post an immediate cleared frame so SurfaceSyncGroup marks the surface ready well under 1000ms
        if (initStage == 0) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
            initStage = 1
            lastFrameNanos = System.nanoTime()
            return
        }

        // Stage 1: compile shader on the GL thread after initial window sync has completed
        if (initStage == 1) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
            shader.compile()
            initStage = 2
            lastFrameNanos = System.nanoTime()
            return
        }

        // Upload pre-built initial meshes when ready
        if (carBodyBuffer == null) {
            val readyCar = prebuiltCarMeshes
            if (readyCar != null) {
                prebuiltCarMeshes = null
                uploadCarMeshes(readyCar)
            } else if (!hasPrebuiltReady) {
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
                return
            }
        }
        if (garageFloorBuffer == null) {
            val readyGarage = prebuiltGarageMeshes
            if (readyGarage != null) {
                prebuiltGarageMeshes = null
                uploadGarageMeshes(readyGarage)
            } else if (!hasPrebuiltReady) {
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
                return
            }
        }

        // Hot-swap meshes on the GL thread when user changes car/paint/rims/spoiler/lighting
        pendingCarConfig?.let {
            pendingCarConfig = null
            activeConfig = it
            rebuildCarMeshes(it)
        }
        pendingLighting?.let {
            pendingLighting = null
            activeLighting = it
            rebuildGarageMeshes(it)
        }

        if (!pendingUpdateApplied) {
            val now = System.nanoTime()
            val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            lastFrameNanos = now
            update(dt)
        }
        pendingUpdateApplied = false
        // Compute adaptive portrait framing so the car fills the screen generously in BOTH orientations!
        val effectiveDist = if (aspectRatio < 0.85f) {
            currentDist * (0.98f / aspectRatio.coerceAtLeast(0.45f)).coerceAtMost(1.42f)
        } else {
            currentDist
        }

        val yawRad = Math.toRadians(currentYaw.toDouble()).toFloat()
        val pitchRad = Math.toRadians(currentPitch.toDouble()).toFloat()
        val camX = (currentTargetX + cos(pitchRad) * sin(yawRad) * effectiveDist).coerceIn(-6.7f, 6.7f)
        val camY = (currentTargetY + sin(pitchRad) * effectiveDist).coerceIn(0.35f, 4.65f)
        val camZ = (currentTargetZ + cos(pitchRad) * cos(yawRad) * effectiveDist).coerceIn(-6.9f, 7.6f)

        val adaptiveFov = if (aspectRatio < 0.8f) (currentFov + 8f) else currentFov
        Matrix.perspectiveM(projMatrix, 0, adaptiveFov, aspectRatio, 0.2f, 45f)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, currentTargetX, currentTargetY, currentTargetZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Clear color, depth, stencil
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)

        GLES20.glUseProgram(shader.programId)
        uploadLightingUniforms(camX, camY, camZ)

        // Chassis micro vibration during engine rev
        val revLift = if (revIntensity > 0f) sin(elapsedTime * 54f) * 0.008f * revIntensity else 0f
        val revRoll = if (revIntensity > 0f) sin(elapsedTime * 38f) * 0.65f * revIntensity else 0f

        val gs = graphicsSettings
        val drawFloorReflection = gs.preset != GraphicsPreset.BAIXO &&
            gs.preset != GraphicsPreset.MEDIO &&
            gs.reflectionQuality != ReflectionQuality.LOW &&
            gs.reflectionQuality != ReflectionQuality.MEDIUM
        val drawProjectedShadow = gs.shadowQuality.level >= 2

        // 1 & 2. Render floor reflection strictly inside floor stencil mask (skipped on BAIXO/MEDIO for steady 60 FPS)
        if (drawFloorReflection) {
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glEnable(GLES20.GL_STENCIL_TEST)
            GLES20.glStencilFunc(GLES20.GL_ALWAYS, 1, 0xFF)
            GLES20.glStencilOp(GLES20.GL_KEEP, GLES20.GL_KEEP, GLES20.GL_REPLACE)
            GLES20.glColorMask(false, false, false, false)
            GLES20.glDepthMask(false)
            setIdentityAndUpload()
            garageFloorBuffer?.draw(shader)

            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glColorMask(true, true, true, true)
            GLES20.glDepthMask(true)
            GLES20.glStencilFunc(GLES20.GL_EQUAL, 1, 0xFF)
            GLES20.glStencilOp(GLES20.GL_KEEP, GLES20.GL_KEEP, GLES20.GL_KEEP)
            GLES20.glUniform1f(shader.uReflectionPass, 1f)

            Matrix.setIdentityM(reflMatrix, 0)
            Matrix.scaleM(reflMatrix, 0, 1f, -1f, 1f)
            drawVehicleAssembly(reflMatrix, revLift, revRoll, drawCalipers = false)

            GLES20.glUniform1f(shader.uReflectionPass, 0f)
            if (!drawProjectedShadow) {
                GLES20.glDisable(GLES20.GL_STENCIL_TEST)
            }
        } else if (drawProjectedShadow) {
            GLES20.glDisable(GLES20.GL_BLEND)
            GLES20.glEnable(GLES20.GL_STENCIL_TEST)
            GLES20.glStencilFunc(GLES20.GL_ALWAYS, 1, 0xFF)
            GLES20.glStencilOp(GLES20.GL_KEEP, GLES20.GL_KEEP, GLES20.GL_REPLACE)
            GLES20.glColorMask(false, false, false, false)
            GLES20.glDepthMask(false)
            setIdentityAndUpload()
            garageFloorBuffer?.draw(shader)
            GLES20.glColorMask(true, true, true, true)
            GLES20.glDepthMask(true)
            GLES20.glEnable(GLES20.GL_BLEND)
        }

        // 3. Draw semi-transparent polished concrete floor
        setIdentityAndUpload()
        garageFloorBuffer?.draw(shader)

        // 4. Draw tight 4-tire contact AO + optional stencil-masked projected car-silhouette shadow!
        GLES20.glDepthMask(false)
        GLES20.glUniform1f(shader.uShadowPass, 1f)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.rotateM(modelMatrix, 0, carYawAngle, 0f, 1f, 0f)
        uploadMatrices(modelMatrix, uploadNormals = false)
        carShadowBuffer?.draw(shader)

        if (drawProjectedShadow) {
            // Build planar shadow projection matching the overhead studio key light (0.46, 0.80, 0.39)
            val carYawRad = Math.toRadians(carYawAngle.toDouble()).toFloat()
            val cy = cos(carYawRad); val sy = sin(carYawRad)
            val localSunX = 0.46f * cy - 0.39f * sy
            val localSunZ = 0.46f * sy + 0.39f * cy
            val sx = localSunX / 1.15f
            val sz = localSunZ / 1.15f
            Matrix.setIdentityM(shadowProjMatrix, 0)
            shadowProjMatrix[4] = -sx
            shadowProjMatrix[5] = 0.0f
            shadowProjMatrix[6] = -sz
            shadowProjMatrix[13] = 0.014f

            Matrix.setIdentityM(shadowRootMatrix, 0)
            Matrix.rotateM(shadowRootMatrix, 0, carYawAngle, 0f, 1f, 0f)
            Matrix.multiplyMM(baseCarMatrix, 0, shadowRootMatrix, 0, shadowProjMatrix, 0)

            // Stencil mask = 1 (floor); GL_INCR promotes first drawn shadow pixel to 2 so overlaps NEVER double-darken!
            GLES20.glEnable(GLES20.GL_STENCIL_TEST)
            GLES20.glStencilMask(0xFF)
            GLES20.glStencilFunc(GLES20.GL_EQUAL, 1, 0xFF)
            GLES20.glStencilOp(GLES20.GL_KEEP, GLES20.GL_KEEP, GLES20.GL_INCR)
            val car = activeConfig.carId
            val zFront = car.wheelBase * 0.5f
            val zRear = -car.wheelBase * 0.5f
            val trackX = car.trackHalfWidth
            val wheelY = car.wheelRadius
            uploadMatrices(baseCarMatrix, uploadNormals = false)
            carBodyBuffer?.draw(shader)
            for (wIdx in 0 until 4) {
                val isFront = wIdx < 2
                val isLeft = wIdx == 1 || wIdx == 3
                val wx = if (isLeft) -trackX else trackX
                val wz = if (isFront) zFront else zRear
                val sDeg = if (isFront) 14f else 0f
                System.arraycopy(baseCarMatrix, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, wx, wheelY, wz)
                if (sDeg != 0f) Matrix.rotateM(modelMatrix, 0, sDeg, 0f, 1f, 0f)
                if (isLeft) Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
                uploadMatrices(modelMatrix, uploadNormals = false)
                carWheelBuffer?.draw(shader)
            }
            GLES20.glDisable(GLES20.GL_STENCIL_TEST)
        }
        GLES20.glUniform1f(shader.uShadowPass, 0f)
        GLES20.glDepthMask(true)

        // 5. Draw real opaque garage structure & glowing overhead LED strips (blending off = peak fill-rate!)
        GLES20.glDisable(GLES20.GL_BLEND)
        setIdentityAndUpload()
        garageStructureBuffer?.draw(shader)
        garageEmissiveBuffer?.draw(shader)

        // 6. Draw hero vehicle chassis + spinning wheels + upright calipers
        Matrix.setIdentityM(reflMatrix, 0)
        drawVehicleAssembly(reflMatrix, revLift, revRoll)
        GLES20.glEnable(GLES20.GL_BLEND)
    }

    /**
     * MUST be called strictly on the OpenGL thread (via queueEvent).
     * Deletes every VBO, shader program, VAO/texture state, and drops all heavy mesh references.
     */
    override fun dispose() {
        disposed = true
        carBodyBuffer?.release()
        carWheelBuffer?.release()
        carCaliperBuffer?.release()
        carShadowBuffer?.release()
        garageFloorBuffer?.release()
        garageStructureBuffer?.release()
        garageEmissiveBuffer?.release()
        carBodyBuffer = null
        carWheelBuffer = null
        carCaliperBuffer = null
        carShadowBuffer = null
        garageFloorBuffer = null
        garageStructureBuffer = null
        garageEmissiveBuffer = null
        shader.release()
        GlMeshBuffer.cleanupGlPipeline()
        prebuiltCarMeshes = null
        prebuiltGarageMeshes = null
        pendingCarConfig = null
        pendingLighting = null
        initStage = 0
    }

    // --- GLSurfaceView.Renderer compatibility wrappers ---

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) = onGlContextReset()

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) = onViewportChanged(width, height)

    override fun onDrawFrame(gl: GL10?) {
        if (disposed) return
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now
        if (initStage >= 2 && carBodyBuffer != null && garageFloorBuffer != null) {
            update(dt)
        }
        render()
    }

    private fun drawVehicleAssembly(
        rootTransform: FloatArray,
        revLift: Float,
        revRoll: Float,
        drawCalipers: Boolean = true
    ) {
        val car = activeConfig.carId
        val zFront = car.wheelBase * 0.5f
        val zRear = -car.wheelBase * 0.5f
        val trackX = car.trackHalfWidth
        val wheelY = car.wheelRadius

        System.arraycopy(rootTransform, 0, baseCarMatrix, 0, 16)
        Matrix.rotateM(baseCarMatrix, 0, carYawAngle, 0f, 1f, 0f)

        // Chassis body (with subtle rev torque roll & lift)
        System.arraycopy(baseCarMatrix, 0, modelMatrix, 0, 16)
        Matrix.translateM(modelMatrix, 0, 0f, revLift, 0f)
        Matrix.rotateM(modelMatrix, 0, revRoll, 0f, 0f, 1f)
        uploadMatrices(modelMatrix)
        carBodyBuffer?.draw(shader)

        // 4 Wheels (slight aggressive showroom front steering angle = 14°, zero heap allocation!)
        for (wIdx in 0 until 4) {
            val isFront = wIdx < 2
            val isLeft = wIdx == 1 || wIdx == 3
            val wx = if (isLeft) -trackX else trackX
            val wz = if (isFront) zFront else zRear
            val steerDeg = if (isFront) 14f else 0f
            // Rotating tire + rim + slotted brake disc
            System.arraycopy(baseCarMatrix, 0, modelMatrix, 0, 16)
            Matrix.translateM(modelMatrix, 0, wx, wheelY, wz)
            if (steerDeg != 0f) {
                Matrix.rotateM(modelMatrix, 0, steerDeg, 0f, 1f, 0f)
            }
            if (isLeft) {
                Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
            }
            val spinDir = if (isLeft) -wheelSpinAngle else wheelSpinAngle
            Matrix.rotateM(modelMatrix, 0, spinDir, 1f, 0f, 0f)
            uploadMatrices(modelMatrix)
            carWheelBuffer?.draw(shader)

            // Upright non-rotating brake caliper (skipped in floor reflection for FPS)
            if (drawCalipers) {
                System.arraycopy(baseCarMatrix, 0, modelMatrix, 0, 16)
                Matrix.translateM(modelMatrix, 0, wx, wheelY, wz)
                if (steerDeg != 0f) {
                    Matrix.rotateM(modelMatrix, 0, steerDeg, 0f, 1f, 0f)
                }
                if (isLeft) {
                    Matrix.rotateM(modelMatrix, 0, 180f, 0f, 1f, 0f)
                }
                uploadMatrices(modelMatrix)
                carCaliperBuffer?.draw(shader)
            }
        }
    }

    private fun refreshCachedLightingIfNeeded() {
        val l = activeLighting
        if (cachedLightingKey == l) return
        cachedLightingKey = l
        cachedBgColor = Color4.fromHex(l.skyHex)
        cachedKeyColor = Color4.fromHex(l.keyColorHex)
        cachedFillColor = Color4.fromHex(l.fillColorHex)
        cachedRimColor = Color4.fromHex(l.rimColorHex)
        cachedFogColor = Color4.fromHex(l.fogHex)
    }

    private fun uploadLightingUniforms(camX: Float, camY: Float, camZ: Float) {
        refreshCachedLightingIfNeeded()
        val l = activeLighting
        val key = cachedKeyColor
        val fill = cachedFillColor
        val rim = cachedRimColor
        val fog = cachedFogColor

        GLES20.glUniform3f(shader.uCameraPos, camX, camY, camZ)
        GLES20.glUniform4f(shader.uKeyColor, key.r, key.g, key.b, l.keyIntensity)
        GLES20.glUniform4f(shader.uFillColor, fill.r, fill.g, fill.b, l.fillIntensity)
        GLES20.glUniform4f(shader.uRimColor, rim.r, rim.g, rim.b, l.rimIntensity)
        GLES20.glUniform3f(shader.uFogColor, fog.r, fog.g, fog.b)
        GLES20.glUniform1f(shader.uFogDensity, 0.062f)
        GLES20.glUniform1f(shader.uAmbientStrength, l.ambientStrength)
        GLES20.glUniform1f(shader.uReflectionPass, 0f)
        GLES20.glUniform1f(shader.uShadowPass, 0f)
        GLES20.glUniform1f(shader.uRoadPass, 0f)
        if (shader.uVfxMode >= 0) GLES20.glUniform1f(shader.uVfxMode, 0f)
        if (shader.uSkyPass >= 0) GLES20.glUniform1f(shader.uSkyPass, 0f)
        if (shader.uSunDir >= 0) GLES20.glUniform3f(shader.uSunDir, 0.46f, 0.72f, 0.52f)
        if (shader.uWeatherParams >= 0) GLES20.glUniform4f(shader.uWeatherParams, 0f, 0f, 0f, 0f)
        if (shader.uHorizonColor >= 0) GLES20.glUniform3f(shader.uHorizonColor, 0f, 0f, 0f)
        if (shader.uZenithColor >= 0) GLES20.glUniform3f(shader.uZenithColor, 0f, 0f, 0f)
        GLES20.glUniform1f(shader.uTime, elapsedTime)
        GLES20.glUniform1f(shader.uRevIntensity, revIntensity)
    }

    private fun setIdentityAndUpload() {
        Matrix.setIdentityM(modelMatrix, 0)
        uploadMatrices(modelMatrix)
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

    private fun uploadCarMeshes(meshes: GeneratedCarMeshes) {
        carBodyBuffer?.release()
        carWheelBuffer?.release()
        carCaliperBuffer?.release()
        carShadowBuffer?.release()
        carBodyBuffer = GlMeshBuffer(meshes.body)
        carWheelBuffer = GlMeshBuffer(meshes.wheelSpin)
        carCaliperBuffer = GlMeshBuffer(meshes.caliper)
        carShadowBuffer = GlMeshBuffer(meshes.contactShadow)
    }

    private fun uploadGarageMeshes(meshes: GeneratedGarageMeshes) {
        garageFloorBuffer?.release()
        garageStructureBuffer?.release()
        garageEmissiveBuffer?.release()
        garageFloorBuffer = GlMeshBuffer(meshes.floor)
        garageStructureBuffer = GlMeshBuffer(meshes.structure)
        garageEmissiveBuffer = GlMeshBuffer(meshes.emissives)
    }

    private fun rebuildCarMeshes(config: CarBuildConfig) {
        uploadCarMeshes(CarMeshGenerator.generate(config))
    }

    private fun rebuildGarageMeshes(lighting: GarageLightingPreset) {
        uploadGarageMeshes(GarageMeshGenerator.generate(lighting))
    }
}
