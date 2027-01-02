package com.example.showroom.engine.scene

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.SurfaceHolder
import com.example.showroom.engine.gl.ShowroomRenderer
import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.GraphicsSettings
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.race.ActiveInputSource
import com.example.showroom.engine.race.CombatEffects3D
import com.example.showroom.engine.race.HapticFeedbackEngine
import com.example.showroom.engine.race.PowerUpType
import com.example.showroom.engine.race.RaceAudioEngine
import com.example.showroom.engine.race.RaceCameraMode
import com.example.showroom.engine.race.RaceHudSnapshot
import com.example.showroom.engine.race.RaceInput
import com.example.showroom.engine.race.RaceRenderer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * Single persistent OpenGL ES 3.0/2.0 host sharing one EGL context for the entire app.
 * Uses [SceneManager] so transitioning between Showroom/Menu and Race ALWAYS executes
 * previousScene.dispose() inside queueEvent (on the GL thread) before allocating or
 * generating any procedural data for the next scene.
 */
@SuppressLint("ViewConstructor")
class GameHostGLView(
    context: Context,
    initialGraphicsSettings: GraphicsSettings = GraphicsSettings()
) : GLSurfaceView(context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    val sceneManager = SceneManager(runOnGlThread = { block -> queueEvent(block) })

    private var raceAudioEngine: RaceAudioEngine? = null
    private val gameMusicPlayer = com.example.showroom.engine.race.GameMusicPlayer(context.applicationContext)
    private var raceHaptics: HapticFeedbackEngine? = null
    private val pendingHud = AtomicReference<RaceHudSnapshot?>(null)
    private var hudCallback: ((RaceHudSnapshot) -> Unit)? = null
    private var fpsCallback: ((Int) -> Unit)? = null
    private var togglePauseCallback: (() -> Unit)? = null
    private var confirmCallback: (() -> Unit)? = null
    private var backCallback: (() -> Unit)? = null
    private var menuDirectionCallback: ((Int, Int) -> Unit)? = null
    private var isCombatMode = false
    @Volatile var isOptionsModalOpen: Boolean = false
    private var lastMenuDirX = 0
    private var lastMenuDirY = 0
    private var lastMenuRepeatMs = 0L

    private val dispatchHudRunnable = Runnable {
        val snap = pendingHud.getAndSet(null) ?: return@Runnable
        hudCallback?.invoke(snap)
    }

    fun setOnFpsChanged(callback: ((Int) -> Unit)?) {
        fpsCallback = callback
    }

    fun setOnMenuDirection(callback: ((Int, Int) -> Unit)?) {
        menuDirectionCallback = callback
    }

    @Volatile private var lastCrashSeq = 0
    @Volatile private var lastExplosionSeq = 0
    @Volatile private var lastGunshotSeq = 0
    @Volatile private var lastShellshockSeq = 0
    @Volatile private var lastPickupSeq = 0
    @Volatile private var lastRepairSeq = 0
    @Volatile private var lastCollisionHapticSeq = 0
    @Volatile private var lastScrapeHapticMs = 0L

    // Showroom gesture tracking
    private var lastX = 0f
    private var lastY = 0f
    private var isDragging = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                activeShowroom()?.onZoom(detector.scaleFactor)
                return true
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                activeShowroom()?.let { sr ->
                    sr.applyCameraPreset(CameraPreset.HERO_THREE_QUARTER)
                    sr.autoOrbit = true
                }
                return true
            }
        }
    )

    // Race input tracking (matches RaceGLView mechanics & controls 1:1)
    private var touchSteerLeft = false
    private var touchSteerRight = false
    private var hudSteerLeft = false
    private var hudSteerRight = false
    private var hudAnalogSteer = 0f
    private var hudBrakeHeld = false
    private var hudGasHeld = false
    private var hudHandbrakeHeld = false
    private var hudNitroHeld = false
    private var autoThrottleEnabled = true
    private var swipePointerId = -1
    private var swipeStartX = 0f
    private var swipeStartY = 0f
    private var swipeFiredThisGesture = false
    private val swipeThresholdPx = (34f * context.resources.displayMetrics.density).coerceAtLeast(36f)
    private val pressedKeys = HashSet<Int>()
    private var gamepadSteer = 0f
    private var gamepadThrottle = 0f
    private var gamepadBrake = 0f
    private var gamepadL2Btn = false
    private var gamepadR2Btn = false
    private var hasAnalogThrottle = false
    private var hasAnalogBrake = false
    private var gamepadNitroHeld = false
    private var gamepadHandbrakeHeld = false
    private var gamepadStickUpHeld = false
    private var gamepadStickDownHeld = false
    private var gamepadHatUpHeld = false
    private var gamepadHatDownHeld = false
    private var activeSource: ActiveInputSource = ActiveInputSource.TOUCH_AUTO
    private var nativeLayoutWidth: Int = 0
    private var nativeLayoutHeight: Int = 0
    private var currentSurfaceWidth: Int = 0
    private var currentSurfaceHeight: Int = 0
    private var isSurfaceLive: Boolean = false
    private var isHostResumed: Boolean = false
    private var appliedResolutionScale: Float = -1f
    private var latestGraphicsSettings: GraphicsSettings = initialGraphicsSettings
    private var latestAudioSettings: com.example.showroom.engine.model.AudioSettings =
        com.example.showroom.engine.model.AudioSettings()
    private var latestControlSettings: com.example.showroom.engine.model.ControlSettings =
        com.example.showroom.engine.model.ControlSettings()
    private var latestPowerUpSettings: com.example.showroom.engine.model.PowerUpSettings =
        com.example.showroom.engine.model.PowerUpSettings()

    @Volatile var isRaceSceneActive: Boolean = false
        private set

    init {
        val supportsEs3 = (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
            ?.deviceConfigurationInfo?.reqGlEsVersion?.let { it >= 0x30000 } == true
        setEGLContextClientVersion(if (supportsEs3) 3 else 2)
        // RGBA8888 + 16-bit depth + 8-bit stencil for planar floor reflections & silhouette shadows
        setEGLConfigChooser(8, 8, 8, 8, 16, 8)
        setRenderer(object : Renderer {
            private var lastNanos = System.nanoTime()
            private var fpsWindowStart = System.nanoTime()
            private var fpsFrames = 0

            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                GLES20.glEnable(GLES20.GL_DEPTH_TEST)
                GLES20.glDepthFunc(GLES20.GL_LEQUAL)
                GLES20.glDisable(GLES20.GL_CULL_FACE)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                lastNanos = System.nanoTime()
                fpsWindowStart = lastNanos
                fpsFrames = 0
                sceneManager.onGlContextReset()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                sceneManager.onViewportChanged(width, height)
            }

            override fun onDrawFrame(gl: GL10?) {
                val now = System.nanoTime()
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.055f)
                lastNanos = now
                fpsFrames++
                val elapsed = now - fpsWindowStart
                if (elapsed >= 500_000_000L) {
                    val fps = ((fpsFrames * 1_000_000_000.0) / elapsed.toDouble()).toInt().coerceIn(0, 240)
                    fpsFrames = 0
                    fpsWindowStart = now
                    val cb = fpsCallback
                    if (cb != null) {
                        mainHandler.post { cb(fps) }
                    }
                }
                if (sceneManager.isTransitioning || sceneManager.activeScene == null) {
                    GLES20.glClearColor(0.06f, 0.07f, 0.10f, 1f)
                    GLES20.glClear(
                        GLES20.GL_COLOR_BUFFER_BIT or
                            GLES20.GL_DEPTH_BUFFER_BIT or
                            GLES20.GL_STENCIL_BUFFER_BIT
                    )
                    return
                }
                sceneManager.updateAndRender(dt)
            }
        })
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
        isFocusable = true
        isFocusableInTouchMode = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            defaultFocusHighlightEnabled = false
        }
        requestFocus()
    }

    private fun activeShowroom(): ShowroomRenderer? = sceneManager.activeScene as? ShowroomRenderer
    private fun activeRace(): RaceRenderer? = sceneManager.activeScene as? RaceRenderer

    private fun releaseRacePeripherals() {
        mainHandler.removeCallbacks(dispatchHudRunnable)
        pendingHud.set(null)
        hudCallback = null
        togglePauseCallback = null
        confirmCallback = null
        backCallback = null
        raceHaptics?.cancelAll()
        raceHaptics = null
        raceAudioEngine?.release()
        raceAudioEngine = null
        resetRaceInputState()
    }

    private fun resetRaceInputState() {
        touchSteerLeft = false
        touchSteerRight = false
        hudSteerLeft = false
        hudSteerRight = false
        hudAnalogSteer = 0f
        hudBrakeHeld = false
        hudGasHeld = false
        hudHandbrakeHeld = false
        hudNitroHeld = false
        autoThrottleEnabled = true
        swipePointerId = -1
        swipeFiredThisGesture = false
        pressedKeys.clear()
        gamepadSteer = 0f
        gamepadThrottle = 0f
        gamepadBrake = 0f
        gamepadL2Btn = false
        gamepadR2Btn = false
        hasAnalogThrottle = false
        hasAnalogBrake = false
        gamepadNitroHeld = false
        gamepadHandbrakeHeld = false
        gamepadStickUpHeld = false
        gamepadStickDownHeld = false
        gamepadHatUpHeld = false
        gamepadHatDownHeld = false
        activeSource = ActiveInputSource.TOUCH_AUTO
        lastCrashSeq = 0
        lastExplosionSeq = 0
        lastGunshotSeq = 0
        lastShellshockSeq = 0
        lastPickupSeq = 0
        lastRepairSeq = 0
        lastCollisionHapticSeq = 0
        lastScrapeHapticMs = 0L
    }

    /**
     * Switches cleanly to an isolated Showroom scene.
     * Any previous Race scene is completely disposed on the GL thread BEFORE the Showroom is built.
     */
    fun showShowroom(
        config: CarBuildConfig,
        cameraPreset: CameraPreset,
        autoOrbit: Boolean,
        turntableSpin: Boolean,
        graphicsSettings: GraphicsSettings = latestGraphicsSettings,
        onProgress: (Float, String) -> Unit,
        onReady: () -> Unit
    ) {
        latestGraphicsSettings = graphicsSettings
        applyResolutionScaleIfNeeded(graphicsSettings.resolutionScale)
        isRaceSceneActive = false
        isCombatMode = false
        releaseRacePeripherals()
        val disposeText = if (sceneManager.activeScene is RaceRenderer) {
            "LIBERANDO PISTA E BUFFERS..."
        } else {
            "PREPARANDO ESTÚDIO..."
        }
        sceneManager.transitionTo(
            disposeLabel = disposeText,
            loadLabel = "CARREGANDO SHOWROOM 3D...",
            nextFactory = {
                ShowroomRenderer(
                    initialConfig = config,
                    autoWarmup = false,
                    graphicsSettings = graphicsSettings
                ).apply {
                    applyCameraPreset(cameraPreset)
                    this.autoOrbit = autoOrbit
                    this.turntableSpin = turntableSpin
                }
            },
            onProgress = { progress, label ->
                mainHandler.post { onProgress(progress, label) }
            },
            onSceneReady = {
                mainHandler.post {
                    gameMusicPlayer.applyAudioSettings(latestAudioSettings)
                    gameMusicPlayer.setPaused(false)
                    gameMusicPlayer.playMenuMusic()
                    onReady()
                }
            }
        )
    }

    /**
     * Switches cleanly to an isolated Race scene.
     * Any previous Showroom scene is completely disposed on the GL thread BEFORE track/car meshes are built.
     */
    fun startRace(
        playerBuild: CarBuildConfig,
        totalLaps: Int,
        raceMode: RaceMode,
        selectedTrackId: String = "austin",
        aiDifficulty: AiDifficulty = AiDifficulty.PROFISSIONAL,
        graphicsSettings: GraphicsSettings = GraphicsSettings(),
        onHudSnapshot: (RaceHudSnapshot) -> Unit,
        onTogglePause: () -> Unit,
        onProgress: (Float, String) -> Unit,
        onReady: () -> Unit,
        onConfirm: (() -> Unit)? = null,
        onBack: (() -> Unit)? = null
    ) {
        isRaceSceneActive = false
        releaseRacePeripherals()
        isCombatMode = raceMode == RaceMode.COMBAT_ROAD
        hudCallback = onHudSnapshot
        togglePauseCallback = onTogglePause
        confirmCallback = onConfirm
        backCallback = onBack

        val appCtx = context.applicationContext
        CombatEffects3D.iconRgbaLoader = { type ->
            val resId = when (type) {
                PowerUpType.MINE -> com.example.R.raw.pu_mine
                PowerUpType.ENERGY_BOLT -> com.example.R.raw.pu_shunt
                PowerUpType.NITRO -> com.example.R.raw.pu_nitro
                PowerUpType.SHELLSHOCK -> com.example.R.raw.pu_shock
                PowerUpType.MACHINE_GUN -> com.example.R.raw.pu_bolt
                PowerUpType.REPAIR -> com.example.R.raw.pu_repair
                PowerUpType.OIL_SLICK -> com.example.R.raw.pu_oil
            }
            appCtx.resources.openRawResource(resId).use { it.readBytes() }
        }
        val audio = RaceAudioEngine(appCtx).apply {
            configureVehicle(playerBuild.carId)
            applyAudioSettings(latestAudioSettings)
        }
        val haptics = HapticFeedbackEngine(appCtx).apply {
            enabled = latestControlSettings.vibrationEnabled
            strengthScale = latestControlSettings.vibrationStrength
        }
        autoThrottleEnabled = latestControlSettings.autoThrottleDefault
        raceAudioEngine = audio
        raceHaptics = haptics

        sceneManager.transitionTo(
            disposeLabel = "LIBERANDO MEMÓRIA DO SHOWROOM...",
            loadLabel = if (isCombatMode) "CARREGANDO COMBAT ROAD..." else "GERANDO PISTA E VEÍCULOS...",
            nextFactory = {
                RaceRenderer(
                    playerBuild = playerBuild,
                    totalLaps = totalLaps,
                    raceMode = raceMode,
                    selectedTrackId = selectedTrackId,
                    aiDifficulty = aiDifficulty,
                    graphicsSettings = graphicsSettings,
                    onHudSnapshot = { snap ->
                        if (pendingHud.getAndSet(snap) == null) {
                            mainHandler.post(dispatchHudRunnable)
                        }
                    },
                    onAudioTick = { snap, shiftSeq, colSeq, colIntensity ->
                        raceAudioEngine?.update(snap, shiftSeq, colSeq, colIntensity)
                        if (colSeq != lastCollisionHapticSeq) {
                            lastCollisionHapticSeq = colSeq
                            if (colIntensity >= 0.45f) {
                                raceHaptics?.triggerImpact(colIntensity)
                            } else if (colIntensity > 0.06f) {
                                raceHaptics?.triggerGlanceBump(colIntensity)
                            }
                        }
                    },
                    onCombatEvents = { events, scrapeIntensity ->
                        raceAudioEngine?.updateScrapeIntensity(scrapeIntensity)
                        val vib = raceHaptics ?: return@RaceRenderer
                        if (events.crashSeq != lastCrashSeq) {
                            lastCrashSeq = events.crashSeq
                            vib.triggerCrashDramatic()
                        } else if (events.explosionSeq != lastExplosionSeq) {
                            lastExplosionSeq = events.explosionSeq
                            vib.triggerExplosion(events.explosionIntensity)
                        }
                        if (events.gunshotSeq != lastGunshotSeq) {
                            lastGunshotSeq = events.gunshotSeq
                            raceAudioEngine?.triggerGunshot(events.gunshotSeq)
                            vib.triggerGunshot()
                        }
                        if (events.shellshockSeq != lastShellshockSeq) {
                            lastShellshockSeq = events.shellshockSeq
                            vib.triggerShellshock()
                        }
                        if (events.pickupSeq != lastPickupSeq) {
                            lastPickupSeq = events.pickupSeq
                            vib.triggerPickup()
                        }
                        if (events.repairSeq != lastRepairSeq) {
                            lastRepairSeq = events.repairSeq
                            raceAudioEngine?.triggerRepair(events.repairSeq)
                        }
                        if (scrapeIntensity > 0.22f) {
                            val now = System.currentTimeMillis()
                            if (now - lastScrapeHapticMs > 70L) {
                                lastScrapeHapticMs = now
                                vib.triggerScrapeTick(scrapeIntensity)
                            }
                        }
                    },
                    autoWarmup = false
                )
            },
            onProgress = { progress, label ->
                mainHandler.post { onProgress(progress, label) }
            },
            onSceneReady = {
                activeRace()?.physics?.combat?.applyPowerUpSettings(latestPowerUpSettings)
                mainHandler.post {
                    if (raceAudioEngine === audio) {
                        audio.start()
                        audio.setPaused(false)
                    }
                    gameMusicPlayer.applyAudioSettings(latestAudioSettings)
                    gameMusicPlayer.setPaused(false)
                    gameMusicPlayer.playRaceMusic(selectedTrackId, isCombatMode)
                    isRaceSceneActive = true
                    requestFocus()
                    onReady()
                }
            }
        )
    }

    // --- Lifecycle ---

    override fun surfaceCreated(holder: SurfaceHolder) {
        isSurfaceLive = true
        super.surfaceCreated(holder)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
        currentSurfaceWidth = w
        currentSurfaceHeight = h
        super.surfaceChanged(holder, format, w, h)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isSurfaceLive = false
        currentSurfaceWidth = 0
        currentSurfaceHeight = 0
        super.surfaceDestroyed(holder)
    }

    override fun onResume() {
        isHostResumed = true
        super.onResume()
        val paused = activeRace()?.isPaused ?: true
        raceAudioEngine?.setPaused(paused || !isRaceSceneActive)
        gameMusicPlayer.setPaused(isRaceSceneActive && paused)
    }

    override fun onPause() {
        isHostResumed = false
        raceHaptics?.cancelAll()
        raceAudioEngine?.setPaused(true)
        gameMusicPlayer.setPaused(true)
        super.onPause()
    }

    fun releaseHost() {
        isRaceSceneActive = false
        releaseRacePeripherals()
        gameMusicPlayer.release()
        sceneManager.disposeActiveOnGlThread()
    }

    override fun onDetachedFromWindow() {
        releaseHost()
        super.onDetachedFromWindow()
    }

    // --- Showroom controls ---

    fun setCarBuild(config: CarBuildConfig) {
        activeShowroom()?.updateCarConfig(config)
    }

    fun setCameraPreset(preset: CameraPreset) {
        activeShowroom()?.applyCameraPreset(preset)
    }

    fun setAutoOrbit(enabled: Boolean) {
        activeShowroom()?.autoOrbit = enabled
    }

    fun setTurntableSpin(enabled: Boolean) {
        activeShowroom()?.turntableSpin = enabled
    }

    fun revEngine() {
        activeShowroom()?.triggerRev()
    }

    // --- Race controls ---

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w > 0 && h > 0 && (w != nativeLayoutWidth || h != nativeLayoutHeight)) {
            nativeLayoutWidth = w
            nativeLayoutHeight = h
            appliedResolutionScale = -1f
            applyResolutionScaleIfNeeded(latestGraphicsSettings.resolutionScale)
        }
    }

    private fun applyResolutionScaleIfNeeded(rawScale: Float) {
        val scale = rawScale.coerceIn(0.60f, 1.25f)
        if (nativeLayoutWidth <= 0 || nativeLayoutHeight <= 0) return
        if (kotlin.math.abs(scale - appliedResolutionScale) < 0.01f) return
        appliedResolutionScale = scale
        val useNative = scale in 0.98f..1.02f
        val targetW = if (useNative) nativeLayoutWidth else (nativeLayoutWidth * scale).toInt().coerceAtLeast(320)
        val targetH = if (useNative) nativeLayoutHeight else (nativeLayoutHeight * scale).toInt().coerceAtLeast(240)
        if (currentSurfaceWidth == targetW && currentSurfaceHeight == targetH) return
        // Pause GLThread synchronously before changing SurfaceHolder fixed size so EGL destroys
        // the old-sized surface and BLASTBufferQueue never rejects an in-flight buffer of the previous size.
        val shouldBounceGl = isSurfaceLive && isHostResumed
        if (shouldBounceGl) {
            super.onPause()
        }
        try {
            if (useNative) {
                holder.setSizeFromLayout()
            } else {
                holder.setFixedSize(targetW, targetH)
            }
        } finally {
            if (shouldBounceGl) {
                super.onResume()
            }
        }
    }

    fun applyGraphicsSettings(settings: GraphicsSettings) {
        latestGraphicsSettings = settings
        applyResolutionScaleIfNeeded(settings.resolutionScale)
        activeRace()?.applyGraphicsSettings(settings)
        activeShowroom()?.applyGraphicsSettings(settings)
    }

    fun applyAudioSettings(settings: com.example.showroom.engine.model.AudioSettings) {
        latestAudioSettings = settings
        raceAudioEngine?.applyAudioSettings(settings)
        gameMusicPlayer.applyAudioSettings(settings)
    }

    fun applyControlSettings(settings: com.example.showroom.engine.model.ControlSettings) {
        latestControlSettings = settings
        autoThrottleEnabled = settings.autoThrottleDefault
        raceHaptics?.let {
            it.enabled = settings.vibrationEnabled
            it.strengthScale = settings.vibrationStrength
        }
        pushInput()
    }

    fun applyPowerUpSettings(settings: com.example.showroom.engine.model.PowerUpSettings) {
        latestPowerUpSettings = settings
        activeRace()?.physics?.combat?.applyPowerUpSettings(settings)
    }

    fun isRacePausedOrFinished(): Boolean {
        val rr = activeRace() ?: return false
        return rr.isPaused || rr.physics.isFinished
    }

    fun setPaused(paused: Boolean) {
        if (paused) {
            raceHaptics?.cancelAll()
            gamepadNitroHeld = false
            hudNitroHeld = false
            pushInput()
        }
        activeRace()?.isPaused = paused
        raceAudioEngine?.setPaused(paused)
        gameMusicPlayer.setPaused(paused)
    }

    fun setHudSteerLeftHeld(held: Boolean) {
        activeSource = ActiveInputSource.TOUCH_AUTO
        hudSteerLeft = held
        pushInput()
    }

    fun setHudSteerRightHeld(held: Boolean) {
        activeSource = ActiveInputSource.TOUCH_AUTO
        hudSteerRight = held
        pushInput()
    }

    fun setHudAnalogSteer(value: Float) {
        activeSource = ActiveInputSource.TOUCH_AUTO
        hudAnalogSteer = value.coerceIn(-1f, 1f)
        pushInput()
    }

    fun setHudBrakeHeld(held: Boolean) {
        activeSource = ActiveInputSource.TOUCH_AUTO
        hudBrakeHeld = held
        pushInput()
    }

    fun setHudGasHeld(held: Boolean) {
        activeSource = ActiveInputSource.TOUCH_AUTO
        hudGasHeld = held
        pushInput()
    }

    fun setHudHandbrakeHeld(held: Boolean) {
        activeSource = ActiveInputSource.TOUCH_AUTO
        hudHandbrakeHeld = held
        pushInput()
    }

    fun setHudNitroHeld(held: Boolean) {
        activeSource = ActiveInputSource.TOUCH_AUTO
        hudNitroHeld = held
        pushInput()
    }

    fun setAutoThrottle(enabled: Boolean) {
        autoThrottleEnabled = enabled
        pushInput()
    }

    fun triggerNitro() {
        activeRace()?.requestNitro()
    }

    fun selectPowerUpSlot(index: Int) {
        if (!isCombatMode) return
        raceHaptics?.triggerUiTick()
        activeRace()?.selectPowerUpSlot(index)
    }

    fun cyclePowerUpSlot(delta: Int) {
        if (!isCombatMode) return
        raceHaptics?.triggerUiTick()
        activeRace()?.cyclePowerUpSlot(delta)
    }

    fun discardSelectedPowerUp() {
        if (!isCombatMode) return
        raceHaptics?.triggerUiTick()
        activeRace()?.discardSelectedPowerUp()
    }

    fun cycleLockedTarget() {
        if (!isCombatMode) return
        raceHaptics?.triggerUiTick()
        activeRace()?.cycleLockedTarget()
    }

    fun firePowerUp(isForward: Boolean, explicitBack: Boolean = false) {
        if (!isCombatMode) return
        activeRace()?.firePowerUp(isForward, explicitBack)
    }

    private fun isUpHeld(): Boolean =
        pressedKeys.contains(KeyEvent.KEYCODE_W) ||
            pressedKeys.contains(KeyEvent.KEYCODE_DPAD_UP) ||
            gamepadStickUpHeld ||
            gamepadHatUpHeld

    private fun isDownHeld(): Boolean =
        pressedKeys.contains(KeyEvent.KEYCODE_S) ||
            pressedKeys.contains(KeyEvent.KEYCODE_DPAD_DOWN) ||
            gamepadStickDownHeld ||
            gamepadHatDownHeld

    fun restartRace() {
        lastCrashSeq = 0
        lastExplosionSeq = 0
        lastGunshotSeq = 0
        lastShellshockSeq = 0
        lastPickupSeq = 0
        lastRepairSeq = 0
        activeRace()?.let {
            it.requestRestart()
            it.isPaused = false
        }
    }

    fun cycleCamera(): RaceCameraMode? = activeRace()?.cycleCameraMode()

    // --- Touch routing ---

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (sceneManager.isTransitioning) return true
        if (isRaceSceneActive && activeRace() != null) {
            return handleRaceTouch(event)
        }
        if (activeShowroom() != null) {
            return handleShowroomTouch(event)
        }
        return true
    }

    private fun handleShowroomTouch(event: MotionEvent): Boolean {
        val sr = activeShowroom() ?: return true
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        if (scaleDetector.isInProgress) {
            isDragging = false
            return true
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                isDragging = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging && event.pointerCount == 1) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    sr.onOrbitDrag(dx, dy)
                    lastX = event.x
                    lastY = event.y
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
            }
        }
        return true
    }

    private fun handleRaceTouch(event: MotionEvent): Boolean {
        val action = event.actionMasked
        val halfWidth = width.coerceAtLeast(1) * 0.5f

        when (action) {
            MotionEvent.ACTION_DOWN -> {
                activeSource = ActiveInputSource.TOUCH_AUTO
                if (isCombatMode) {
                    swipePointerId = event.getPointerId(0)
                    swipeStartX = event.getX(0)
                    swipeStartY = event.getY(0)
                    swipeFiredThisGesture = false
                }
                updateTouchSteering(event, halfWidth)
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                updateTouchSteering(event, halfWidth)
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isCombatMode && !swipeFiredThisGesture && swipePointerId != -1) {
                    val pIdx = event.findPointerIndex(swipePointerId)
                    if (pIdx >= 0) {
                        val dx = event.getX(pIdx) - swipeStartX
                        val dy = event.getY(pIdx) - swipeStartY
                        val adx = abs(dx)
                        val ady = abs(dy)
                        if (maxOf(adx, ady) >= swipeThresholdPx) {
                            swipeFiredThisGesture = true
                            if (ady >= adx) {
                                firePowerUp(isForward = dy < 0f, explicitBack = dy > 0f)
                            } else {
                                cyclePowerUpSlot(if (dx > 0f) 1 else -1)
                            }
                        }
                    }
                }
                updateTouchSteering(event, halfWidth)
                return true
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val upIndex = event.actionIndex
                if (isCombatMode && event.getPointerId(upIndex) == swipePointerId) {
                    swipePointerId = -1
                    swipeFiredThisGesture = false
                }
                updateTouchSteering(event, halfWidth, ignoreIndex = upIndex)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                swipePointerId = -1
                swipeFiredThisGesture = false
                touchSteerLeft = false
                touchSteerRight = false
                pushInput()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun updateTouchSteering(event: MotionEvent, halfWidth: Float, ignoreIndex: Int = -1) {
        var left = false
        var right = false
        for (i in 0 until event.pointerCount) {
            if (i == ignoreIndex) continue
            val x = event.getX(i)
            if (x < halfWidth) left = true else right = true
        }
        touchSteerLeft = left
        touchSteerRight = right
        pushInput()
    }

    // --- Keyboard & Gamepad ---

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (handleRaceKeyDown(keyCode, event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (handleRaceKeyUp(keyCode)) return true
        return super.onKeyUp(keyCode, event)
    }

    fun handleRaceKeyDown(keyCode: Int, event: KeyEvent? = null): Boolean {
        if (!isRaceSceneActive) return false
        val rr = activeRace() ?: return false
        val isRepeat = (event?.repeatCount ?: 0) > 0
        val isGamepad = event?.let {
            (it.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (it.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        } == true
        val inMenuState = rr.isPaused || rr.physics.isFinished
        if (inMenuState) {
            when (keyCode) {
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> {
                    if (!isRepeat) menuDirectionCallback?.invoke(0, -1)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> {
                    if (!isRepeat) menuDirectionCallback?.invoke(0, 1)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
                    if (!isRepeat) menuDirectionCallback?.invoke(-1, 0)
                    return true
                }
                KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
                    if (!isRepeat) menuDirectionCallback?.invoke(1, 0)
                    return true
                }
            }
        }
        when (keyCode) {
            KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> {
                activeSource = if (isGamepad) ActiveInputSource.GAMEPAD else ActiveInputSource.KEYBOARD
                pressedKeys.add(keyCode)
                pushInput()
                return true
            }
            // Keyboard toggle Nitro (press once to activate, press again to deactivate)
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_N -> {
                activeSource = if (isGamepad) ActiveInputSource.GAMEPAD else ActiveInputSource.KEYBOARD
                if (!isRepeat) triggerNitro()
                return true
            }
            KeyEvent.KEYCODE_SPACE -> {
                activeSource = if (isGamepad) ActiveInputSource.GAMEPAD else ActiveInputSource.KEYBOARD
                pressedKeys.add(keyCode)
                pushInput()
                return true
            }
            // Joystick B = Handbrake (smooth drift!) / Back-Cancel in pause & finish
            KeyEvent.KEYCODE_BUTTON_B -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (inMenuState) {
                    if (!isRepeat) backCallback?.invoke()
                } else {
                    gamepadHandbrakeHeld = true
                    pushInput()
                }
                return true
            }
            // Joystick A = use Power-Up (forward ONLY if Up is held; default behind for Mine!) / Confirm in menus
            KeyEvent.KEYCODE_BUTTON_A -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (isRepeat) return true
                if (inMenuState) {
                    confirmCallback?.invoke()
                    return true
                }
                if (isCombatMode) {
                    firePowerUp(isForward = isUpHeld(), explicitBack = isDownHeld())
                    return true
                }
                return false
            }
            // Joystick X = cycle Power-Up
            KeyEvent.KEYCODE_BUTTON_X -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (!isRepeat && isCombatMode) {
                    cyclePowerUpSlot(1)
                }
                return true
            }
            // Joystick Y = discard selected Power-Up
            KeyEvent.KEYCODE_BUTTON_Y -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (!isRepeat && isCombatMode) {
                    discardSelectedPowerUp()
                }
                return true
            }
            // Joystick L1 = switch camera
            KeyEvent.KEYCODE_BUTTON_L1 -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (!isRepeat) rr.cycleCameraMode()
                return true
            }
            // Joystick R1 = toggle Nitro on/off
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (!isRepeat) triggerNitro()
                return true
            }
            // Joystick L2 = brake
            KeyEvent.KEYCODE_BUTTON_L2 -> {
                activeSource = ActiveInputSource.GAMEPAD
                gamepadL2Btn = true
                pushInput()
                return true
            }
            // Joystick R2 = throttle
            KeyEvent.KEYCODE_BUTTON_R2 -> {
                activeSource = ActiveInputSource.GAMEPAD
                gamepadR2Btn = true
                pushInput()
                return true
            }
            KeyEvent.KEYCODE_Q -> {
                if (!isRepeat && isCombatMode) {
                    cyclePowerUpSlot(-1)
                    return true
                }
            }
            KeyEvent.KEYCODE_E -> {
                if (!isRepeat && isCombatMode) {
                    cyclePowerUpSlot(1)
                    return true
                }
            }
            KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_ENTER -> {
                if (isRepeat) return true
                if (inMenuState && keyCode == KeyEvent.KEYCODE_ENTER) {
                    confirmCallback?.invoke()
                    return true
                }
                if (isCombatMode) {
                    activeSource = if (isGamepad) ActiveInputSource.GAMEPAD else ActiveInputSource.KEYBOARD
                    firePowerUp(isForward = isUpHeld(), explicitBack = isDownHeld())
                    return true
                }
            }
            KeyEvent.KEYCODE_G -> {
                if (!isRepeat && isCombatMode) {
                    activeSource = if (isGamepad) ActiveInputSource.GAMEPAD else ActiveInputSource.KEYBOARD
                    firePowerUp(isForward = false, explicitBack = true)
                    return true
                }
            }
            KeyEvent.KEYCODE_X -> {
                if (!isRepeat && isCombatMode) {
                    discardSelectedPowerUp()
                    return true
                }
            }
            KeyEvent.KEYCODE_TAB -> {
                if (!isRepeat && isCombatMode) {
                    cycleLockedTarget()
                    return true
                }
            }
            KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_BUTTON_SELECT -> {
                if (!isRepeat) rr.cycleCameraMode()
                return true
            }
            KeyEvent.KEYCODE_R -> {
                if (!isRepeat) restartRace()
                return true
            }
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_START -> {
                if (!isRepeat) togglePauseCallback?.invoke()
                return true
            }
        }
        return false
    }

    fun handleRaceKeyUp(keyCode: Int): Boolean {
        if (!isRaceSceneActive) return false
        when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_B -> {
                gamepadHandbrakeHeld = false
                pushInput()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L2 -> {
                gamepadL2Btn = false
                pushInput()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R2 -> {
                gamepadR2Btn = false
                pushInput()
                return true
            }
        }
        if (pressedKeys.remove(keyCode)) {
            pushInput()
            return true
        }
        return false
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (handleRaceJoystickMotion(event)) return true
        return super.onGenericMotionEvent(event)
    }

    fun setShowroomStickOrbit(x: Float, y: Float) {
        activeShowroom()?.setStickOrbit(x, y)
    }

    fun handleMenuJoystickMotion(event: MotionEvent): Boolean {
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK &&
            (event.source and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD
        ) {
            return false
        }
        val rawX = event.getAxisValue(MotionEvent.AXIS_X)
        val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val axisX = if (abs(rawX) > abs(hatX)) rawX else hatX
        val rawY = event.getAxisValue(MotionEvent.AXIS_Y)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        val axisY = if (abs(rawY) > abs(hatY)) rawY else hatY

        val dirX = when {
            axisX < -0.55f -> -1
            axisX > 0.55f -> 1
            else -> 0
        }
        val dirY = when {
            axisY < -0.55f -> -1
            axisY > 0.55f -> 1
            else -> 0
        }

        val nowMs = System.currentTimeMillis()
        val changed = dirX != lastMenuDirX || dirY != lastMenuDirY
        val canRepeat = (dirX != 0 || dirY != 0) && (nowMs - lastMenuRepeatMs > 230L)
        if (changed || canRepeat) {
            lastMenuDirX = dirX
            lastMenuDirY = dirY
            if (dirX != 0 || dirY != 0) {
                lastMenuRepeatMs = nowMs
                menuDirectionCallback?.invoke(dirX, dirY)
            }
        }
        return true
    }

    fun handleRaceJoystickMotion(event: MotionEvent): Boolean {
        if (!isRaceSceneActive) return false
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK &&
            (event.source and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD
        ) {
            return false
        }
        if (isRacePausedOrFinished()) {
            return handleMenuJoystickMotion(event)
        }
        activeSource = ActiveInputSource.GAMEPAD
        val rawX = event.getAxisValue(MotionEvent.AXIS_X)
        val rawZ = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val stick = if (abs(rawX) > abs(rawZ)) rawX else rawZ
        gamepadSteer = if (abs(stick) > 0.12f) stick.coerceIn(-1f, 1f) else 0f

        val rawY = event.getAxisValue(MotionEvent.AXIS_Y)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        gamepadStickUpHeld = rawY < -0.45f
        gamepadStickDownHeld = rawY > 0.45f
        gamepadHatUpHeld = hatY < -0.45f
        gamepadHatDownHeld = hatY > 0.45f

        val gas = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS)
        ).coerceIn(0f, 1f)
        val brk = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE)
        ).coerceIn(0f, 1f)
        if (gas > 0.01f) hasAnalogThrottle = true
        if (brk > 0.01f) hasAnalogBrake = true
        gamepadThrottle = shapeTrigger(gas, dz = 0.03f, exp = 1.75f)
        gamepadBrake = shapeTrigger(brk, dz = 0.03f, exp = 1.45f)
        pushInput()
        return true
    }

    private fun shapeTrigger(raw: Float, dz: Float, exp: Float): Float {
        if (raw <= dz) return 0f
        val norm = ((raw - dz) / (1f - dz)).coerceIn(0f, 1f)
        return Math.pow(norm.toDouble(), exp.toDouble()).toFloat()
    }

    private fun pushInput() {
        val rr = activeRace() ?: return
        val keyLeft = pressedKeys.contains(KeyEvent.KEYCODE_A) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_LEFT)
        val keyRight = pressedKeys.contains(KeyEvent.KEYCODE_D) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_RIGHT)
        val keyThrottle = pressedKeys.contains(KeyEvent.KEYCODE_W) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_UP)
        val keyBrake = pressedKeys.contains(KeyEvent.KEYCODE_S) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_DOWN)

        val steerLeft = touchSteerLeft || hudSteerLeft || keyLeft
        val steerRight = touchSteerRight || hudSteerRight || keyRight
        val rawSteer = when {
            abs(gamepadSteer) > 0.12f -> gamepadSteer
            abs(hudAnalogSteer) > 0.02f -> hudAnalogSteer
            steerLeft && !steerRight -> -1f
            steerRight && !steerLeft -> 1f
            else -> 0f
        }
        val steer = (rawSteer * latestControlSettings.steerSensitivity).coerceIn(-1f, 1f)

        val manualThrottle = maxOf(
            gamepadThrottle,
            if ((!hasAnalogThrottle && gamepadR2Btn) || keyThrottle || hudGasHeld) 1f else 0f
        )

        val brake = maxOf(
            gamepadBrake,
            if ((!hasAnalogBrake && gamepadL2Btn) || keyBrake || hudBrakeHeld) 1f else 0f
        )

        val handbrake = if (gamepadHandbrakeHeld || hudHandbrakeHeld || pressedKeys.contains(KeyEvent.KEYCODE_SPACE)) 1f else 0f

        val nitroHeld = gamepadNitroHeld || hudNitroHeld ||
            pressedKeys.contains(KeyEvent.KEYCODE_SHIFT_LEFT) ||
            pressedKeys.contains(KeyEvent.KEYCODE_SHIFT_RIGHT) ||
            pressedKeys.contains(KeyEvent.KEYCODE_N)

        val semiAutoEnabled =
            rr.physics.aiDifficulty == com.example.showroom.engine.model.AiDifficulty.FACIL &&
                latestControlSettings.semiAutoAssist

        rr.updateInput(
            RaceInput(
                steer = steer,
                throttle = manualThrottle,
                brake = brake,
                handbrake = handbrake,
                autoThrottle = autoThrottleEnabled,
                nitroHeld = false,
                nitroHoldControl = false,
                inputSource = activeSource,
                semiAutoAssist = semiAutoEnabled
            )
        )
    }
}
