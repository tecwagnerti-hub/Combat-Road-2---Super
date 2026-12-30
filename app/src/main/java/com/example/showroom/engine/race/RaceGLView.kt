package com.example.showroom.engine.race

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.RaceMode
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs

/**
 * Full-featured, reusable GLSurfaceView for racing on the Interlagos test circuit.
 * Supports seamlessly:
 *  - Virtual HUD touch controls: left/right steering pads on the left, BRAKE and NITRO on the right.
 *  - Keyboard: A/D or Arrow keys to steer, W/Up throttle, S/Down brake/drift, Space/Shift/N Nitro,
 *    C camera, R restart, Esc pause.
 *  - Joystick / Gamepad: analog left stick (AXIS_X / AXIS_Z), triggers (RTRIGGER/GAS, LTRIGGER/BRAKE),
 *    A/X/R1/L1 Nitro, Y/Select camera, Start pause.
 */
@SuppressLint("ViewConstructor")
class RaceGLView(
    context: Context,
    playerBuild: CarBuildConfig,
    totalLaps: Int = 3,
    private val raceMode: RaceMode = RaceMode.CIRCUIT,
    private val onHudSnapshot: (RaceHudSnapshot) -> Unit,
    private val onTogglePause: () -> Unit,
    private val onLoadingProgress: (Float, String, Boolean) -> Unit = { _, _, _ -> }
) : GLSurfaceView(context) {

    private val isCombatMode: Boolean = raceMode == RaceMode.COMBAT_ROAD
    private val audioEngine = RaceAudioEngine(context.applicationContext)
    private val haptics = HapticFeedbackEngine(context.applicationContext)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingHud = AtomicReference<RaceHudSnapshot?>(null)
    private val dispatchHudRunnable = Runnable {
        pendingHud.getAndSet(null)?.let(onHudSnapshot)
    }

    @Volatile private var lastCrashSeq = 0
    @Volatile private var lastExplosionSeq = 0
    @Volatile private var lastGunshotSeq = 0
    @Volatile private var lastShellshockSeq = 0
    @Volatile private var lastPickupSeq = 0
    @Volatile private var lastRepairSeq = 0
    @Volatile private var lastScrapeHapticMs = 0L

    val raceRenderer = RaceRenderer(
        playerBuild = playerBuild,
        totalLaps = totalLaps,
        raceMode = raceMode,
        onHudSnapshot = { snap ->
            if (pendingHud.getAndSet(snap) == null) {
                mainHandler.post(dispatchHudRunnable)
            }
        },
        onAudioTick = { snap, shiftSeq, colSeq, colIntensity ->
            audioEngine.update(snap, shiftSeq, colSeq, colIntensity)
        },
        onCombatEvents = { events, scrapeIntensity ->
            if (events.crashSeq != lastCrashSeq) {
                lastCrashSeq = events.crashSeq
                haptics.triggerCrashDramatic()
            } else if (events.explosionSeq != lastExplosionSeq) {
                lastExplosionSeq = events.explosionSeq
                haptics.triggerExplosion(events.explosionIntensity)
            }
            if (events.gunshotSeq != lastGunshotSeq) {
                lastGunshotSeq = events.gunshotSeq
                audioEngine.triggerGunshot(events.gunshotSeq)
                haptics.triggerGunshot()
            }
            if (events.shellshockSeq != lastShellshockSeq) {
                lastShellshockSeq = events.shellshockSeq
                haptics.triggerShellshock()
            }
            if (events.pickupSeq != lastPickupSeq) {
                lastPickupSeq = events.pickupSeq
                haptics.triggerPickup()
            }
            if (events.repairSeq != lastRepairSeq) {
                lastRepairSeq = events.repairSeq
                audioEngine.triggerRepair(events.repairSeq)
            }
            if (scrapeIntensity > 0.22f) {
                val now = System.currentTimeMillis()
                if (now - lastScrapeHapticMs > 70L) {
                    lastScrapeHapticMs = now
                    haptics.triggerScrapeTick(scrapeIntensity)
                }
            }
        },
        onLoadingProgress = { progress, stageLabel, ready ->
            mainHandler.post {
                onLoadingProgress(progress, stageLabel, ready)
            }
        }
    )

    // Multi-touch tracking + full-screen Combat Road swipe gesture state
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

    // Keyboard tracking
    private val pressedKeys = HashSet<Int>()

    // Gamepad tracking
    private var gamepadSteer = 0f
    private var gamepadThrottle = 0f
    private var gamepadBrake = 0f

    private var activeSource: ActiveInputSource = ActiveInputSource.TOUCH_AUTO

    init {
        val supportsEs3 = (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
            ?.deviceConfigurationInfo?.reqGlEsVersion?.let { it >= 0x30000 } == true
        setEGLContextClientVersion(if (supportsEs3) 3 else 2)
        // RGBA8888 + 16-bit depth + 8-bit stencil for exact car-silhouette cast shadows!
        setEGLConfigChooser(8, 8, 8, 8, 16, 8)
        setRenderer(raceRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
        isFocusable = true
        isFocusableInTouchMode = true
        requestFocus()
        audioEngine.start()
    }

    override fun onResume() {
        super.onResume()
        audioEngine.setPaused(raceRenderer.isPaused)
    }

    override fun onPause() {
        haptics.cancelAll()
        audioEngine.setPaused(true)
        super.onPause()
    }

    override fun onDetachedFromWindow() {
        mainHandler.removeCallbacks(dispatchHudRunnable)
        pendingHud.set(null)
        haptics.cancelAll()
        raceRenderer.release()
        audioEngine.release()
        super.onDetachedFromWindow()
    }

    fun setPaused(paused: Boolean) {
        if (paused) haptics.cancelAll()
        raceRenderer.isPaused = paused
        audioEngine.setPaused(paused)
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
        raceRenderer.requestNitro()
    }

    fun selectPowerUpSlot(index: Int) {
        if (!isCombatMode) return
        haptics.triggerUiTick()
        raceRenderer.selectPowerUpSlot(index)
    }

    fun cyclePowerUpSlot(delta: Int) {
        if (!isCombatMode) return
        haptics.triggerUiTick()
        raceRenderer.cyclePowerUpSlot(delta)
    }

    fun firePowerUp(isForward: Boolean) {
        if (!isCombatMode) return
        raceRenderer.firePowerUp(isForward)
    }

    fun restartRace() {
        lastCrashSeq = 0
        lastExplosionSeq = 0
        lastGunshotSeq = 0
        lastShellshockSeq = 0
        lastPickupSeq = 0
        lastRepairSeq = 0
        raceRenderer.requestRestart()
        raceRenderer.isPaused = false
    }

    fun cycleCamera(): RaceCameraMode = raceRenderer.cycleCameraMode()

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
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
                                // Swipe UP -> fire forward, Swipe DOWN -> fire backward
                                firePowerUp(dy < 0f)
                            } else {
                                // Swipe LEFT / RIGHT -> cycle bag slot anywhere on screen!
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

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (handleRaceKeyDown(keyCode, event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (handleRaceKeyUp(keyCode)) return true
        return super.onKeyUp(keyCode, event)
    }

    fun handleRaceKeyDown(keyCode: Int, event: KeyEvent? = null): Boolean {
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
                raceRenderer.requestNitro()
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
                raceRenderer.cycleCameraMode()
                return true
            }
            KeyEvent.KEYCODE_R -> {
                restartRace()
                return true
            }
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_START -> {
                onTogglePause()
                return true
            }
        }
        return false
    }

    fun handleRaceKeyUp(keyCode: Int): Boolean {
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

        raceRenderer.updateInput(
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
