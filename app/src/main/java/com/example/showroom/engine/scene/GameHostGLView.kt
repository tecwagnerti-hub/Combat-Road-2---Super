package com.example.showroom.engine.scene

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import com.example.showroom.engine.gl.ShowroomRenderer
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.race.ActiveInputSource
import com.example.showroom.engine.race.HapticFeedbackEngine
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
class GameHostGLView(context: Context) : GLSurfaceView(context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    val sceneManager = SceneManager(runOnGlThread = { block -> queueEvent(block) })

    private var raceAudioEngine: RaceAudioEngine? = null
    private var raceHaptics: HapticFeedbackEngine? = null
    private val pendingHud = AtomicReference<RaceHudSnapshot?>(null)
    private var hudCallback: ((RaceHudSnapshot) -> Unit)? = null
    private var togglePauseCallback: (() -> Unit)? = null
    private var isCombatMode = false

    private val dispatchHudRunnable = Runnable {
        val snap = pendingHud.getAndSet(null) ?: return@Runnable
        hudCallback?.invoke(snap)
    }

    @Volatile private var lastCrashSeq = 0
    @Volatile private var lastExplosionSeq = 0
    @Volatile private var lastGunshotSeq = 0
    @Volatile private var lastShellshockSeq = 0
    @Volatile private var lastPickupSeq = 0
    @Volatile private var lastRepairSeq = 0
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
    private var hudBrakeHeld = false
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
    private var activeSource: ActiveInputSource = ActiveInputSource.TOUCH_AUTO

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

            override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
                GLES20.glEnable(GLES20.GL_DEPTH_TEST)
                GLES20.glDepthFunc(GLES20.GL_LEQUAL)
                GLES20.glDisable(GLES20.GL_CULL_FACE)
                GLES20.glEnable(GLES20.GL_BLEND)
                GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
                lastNanos = System.nanoTime()
                sceneManager.onGlContextReset()
            }

            override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
                sceneManager.onViewportChanged(width, height)
            }

            override fun onDrawFrame(gl: GL10?) {
                val now = System.nanoTime()
                val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.055f)
                lastNanos = now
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
        requestFocus()
    }

    private fun activeShowroom(): ShowroomRenderer? = sceneManager.activeScene as? ShowroomRenderer
    private fun activeRace(): RaceRenderer? = sceneManager.activeScene as? RaceRenderer

    private fun releaseRacePeripherals() {
        mainHandler.removeCallbacks(dispatchHudRunnable)
        pendingHud.set(null)
        hudCallback = null
        togglePauseCallback = null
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
        hudBrakeHeld = false
        autoThrottleEnabled = true
        swipePointerId = -1
        swipeFiredThisGesture = false
        pressedKeys.clear()
        gamepadSteer = 0f
        gamepadThrottle = 0f
        gamepadBrake = 0f
        activeSource = ActiveInputSource.TOUCH_AUTO
        lastCrashSeq = 0
        lastExplosionSeq = 0
        lastGunshotSeq = 0
        lastShellshockSeq = 0
        lastPickupSeq = 0
        lastRepairSeq = 0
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
        onProgress: (Float, String) -> Unit,
        onReady: () -> Unit
    ) {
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
                ShowroomRenderer(initialConfig = config, autoWarmup = false).apply {
                    applyCameraPreset(cameraPreset)
                    this.autoOrbit = autoOrbit
                    this.turntableSpin = turntableSpin
                }
            },
            onProgress = { progress, label ->
                mainHandler.post { onProgress(progress, label) }
            },
            onSceneReady = {
                mainHandler.post { onReady() }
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
        onHudSnapshot: (RaceHudSnapshot) -> Unit,
        onTogglePause: () -> Unit,
        onProgress: (Float, String) -> Unit,
        onReady: () -> Unit
    ) {
        isRaceSceneActive = false
        releaseRacePeripherals()
        isCombatMode = raceMode == RaceMode.COMBAT_ROAD
        hudCallback = onHudSnapshot
        togglePauseCallback = onTogglePause

        val appCtx = context.applicationContext
        val audio = RaceAudioEngine(appCtx)
        val haptics = HapticFeedbackEngine(appCtx)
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
                    onHudSnapshot = { snap ->
                        if (pendingHud.getAndSet(snap) == null) {
                            mainHandler.post(dispatchHudRunnable)
                        }
                    },
                    onAudioTick = { snap, shiftSeq, colSeq, colIntensity ->
                        raceAudioEngine?.update(snap, shiftSeq, colSeq, colIntensity)
                    },
                    onCombatEvents = { events, scrapeIntensity ->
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
                mainHandler.post {
                    if (raceAudioEngine === audio) {
                        audio.start()
                        audio.setPaused(false)
                    }
                    isRaceSceneActive = true
                    requestFocus()
                    onReady()
                }
            }
        )
    }

    // --- Lifecycle ---

    override fun onResume() {
        super.onResume()
        val paused = activeRace()?.isPaused ?: true
        raceAudioEngine?.setPaused(paused || !isRaceSceneActive)
    }

    override fun onPause() {
        raceHaptics?.cancelAll()
        raceAudioEngine?.setPaused(true)
        super.onPause()
    }

    fun releaseHost() {
        isRaceSceneActive = false
        releaseRacePeripherals()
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

    fun setPaused(paused: Boolean) {
        if (paused) raceHaptics?.cancelAll()
        activeRace()?.isPaused = paused
        raceAudioEngine?.setPaused(paused)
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

    fun setHudBrakeHeld(held: Boolean) {
        activeSource = ActiveInputSource.TOUCH_AUTO
        hudBrakeHeld = held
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

    fun firePowerUp(isForward: Boolean) {
        if (!isCombatMode) return
        activeRace()?.firePowerUp(isForward)
    }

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
                                firePowerUp(dy < 0f)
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
        val isGamepad = event?.let { (it.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD } == true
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
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_N, KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_BUTTON_L1 -> {
                activeSource = if (isGamepad) ActiveInputSource.GAMEPAD else ActiveInputSource.KEYBOARD
                rr.requestNitro()
                return true
            }
            KeyEvent.KEYCODE_Q -> {
                if (isCombatMode) {
                    cyclePowerUpSlot(-1)
                    return true
                }
            }
            KeyEvent.KEYCODE_E -> {
                if (isCombatMode) {
                    cyclePowerUpSlot(1)
                    return true
                }
            }
            KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_BUTTON_B -> {
                if (isCombatMode) {
                    activeSource = if (isGamepad) ActiveInputSource.GAMEPAD else ActiveInputSource.KEYBOARD
                    firePowerUp(true)
                    return true
                }
            }
            KeyEvent.KEYCODE_G, KeyEvent.KEYCODE_BUTTON_X -> {
                if (isCombatMode) {
                    activeSource = if (isGamepad) ActiveInputSource.GAMEPAD else ActiveInputSource.KEYBOARD
                    firePowerUp(false)
                    return true
                }
            }
            KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_BUTTON_SELECT -> {
                rr.cycleCameraMode()
                return true
            }
            KeyEvent.KEYCODE_R -> {
                restartRace()
                return true
            }
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_START -> {
                togglePauseCallback?.invoke()
                return true
            }
        }
        return false
    }

    fun handleRaceKeyUp(keyCode: Int): Boolean {
        if (!isRaceSceneActive) return false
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

    fun handleRaceJoystickMotion(event: MotionEvent): Boolean {
        if (!isRaceSceneActive) return false
        if ((event.source and InputDevice.SOURCE_JOYSTICK) != InputDevice.SOURCE_JOYSTICK &&
            (event.source and InputDevice.SOURCE_GAMEPAD) != InputDevice.SOURCE_GAMEPAD
        ) {
            return false
        }
        activeSource = ActiveInputSource.GAMEPAD
        val rawX = event.getAxisValue(MotionEvent.AXIS_X)
        val rawZ = event.getAxisValue(MotionEvent.AXIS_HAT_X)
        val stick = if (abs(rawX) > abs(rawZ)) rawX else rawZ
        gamepadSteer = if (abs(stick) > 0.12f) stick.coerceIn(-1f, 1f) else 0f

        val gas = maxOf(
            event.getAxisValue(MotionEvent.AXIS_RTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_GAS)
        )
        val brk = maxOf(
            event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
            event.getAxisValue(MotionEvent.AXIS_BRAKE)
        )
        gamepadThrottle = if (gas > 0.08f) gas.coerceIn(0f, 1f) else 0f
        gamepadBrake = if (brk > 0.08f) brk.coerceIn(0f, 1f) else 0f
        pushInput()
        return true
    }

    private fun pushInput() {
        val rr = activeRace() ?: return
        val keyLeft = pressedKeys.contains(KeyEvent.KEYCODE_A) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_LEFT)
        val keyRight = pressedKeys.contains(KeyEvent.KEYCODE_D) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_RIGHT)
        val keyThrottle = pressedKeys.contains(KeyEvent.KEYCODE_W) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_UP)
        val keyBrake = pressedKeys.contains(KeyEvent.KEYCODE_S) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_DOWN)

        val steerLeft = touchSteerLeft || hudSteerLeft || keyLeft
        val steerRight = touchSteerRight || hudSteerRight || keyRight
        val steer = when {
            abs(gamepadSteer) > 0.12f -> gamepadSteer
            steerLeft && !steerRight -> -1f
            steerRight && !steerLeft -> 1f
            else -> 0f
        }

        val manualThrottle = when {
            gamepadThrottle > 0.08f -> gamepadThrottle
            keyThrottle -> 1f
            else -> 0f
        }

        val brake = when {
            gamepadBrake > 0.08f -> gamepadBrake
            keyBrake || hudBrakeHeld -> 1f
            else -> 0f
        }

        rr.updateInput(
            RaceInput(
                steer = steer,
                throttle = manualThrottle,
                brake = brake,
                autoThrottle = autoThrottleEnabled,
                inputSource = activeSource
            )
        )
    }
}
