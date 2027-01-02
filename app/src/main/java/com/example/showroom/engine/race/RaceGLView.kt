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
    private val onLoadingProgress: (Float, String, Boolean) -> Unit = { _, _, _ -> },
    private val onConfirm: (() -> Unit)? = null,
    private val onBack: (() -> Unit)? = null
) : GLSurfaceView(context) {

    private val isCombatMode: Boolean = raceMode == RaceMode.COMBAT_ROAD
    private val appCtx = context.applicationContext.also { ctx ->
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
            ctx.resources.openRawResource(resId).use { it.readBytes() }
        }
    }
    private val audioEngine = RaceAudioEngine(appCtx)
    private val haptics = HapticFeedbackEngine(appCtx)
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
    private var hudGasHeld = false
    private var hudHandbrakeHeld = false
    private var hudNitroHeld = false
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
    private var gamepadL2Btn = false
    private var gamepadR2Btn = false
    private var gamepadNitroHeld = false
    private var gamepadHandbrakeHeld = false
    private var gamepadStickUpHeld = false
    private var gamepadStickDownHeld = false
    private var gamepadHatUpHeld = false
    private var gamepadHatDownHeld = false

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
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            defaultFocusHighlightEnabled = false
        }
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
        if (paused) {
            haptics.cancelAll()
            gamepadNitroHeld = false
            hudNitroHeld = false
            pushInput()
        }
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

    fun discardSelectedPowerUp() {
        if (!isCombatMode) return
        haptics.triggerUiTick()
        raceRenderer.discardSelectedPowerUp()
    }

    fun cycleLockedTarget() {
        if (!isCombatMode) return
        haptics.triggerUiTick()
        raceRenderer.cycleLockedTarget()
    }

    fun firePowerUp(isForward: Boolean, explicitBack: Boolean = false) {
        if (!isCombatMode) return
        raceRenderer.firePowerUp(isForward, explicitBack)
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
                                firePowerUp(isForward = dy < 0f, explicitBack = dy > 0f)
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
        val isRepeat = (event?.repeatCount ?: 0) > 0
        val isGamepad = event?.let {
            (it.source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (it.source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        } == true
        val inMenuState = raceRenderer.isPaused || raceRenderer.physics.isFinished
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
            KeyEvent.KEYCODE_N -> {
                activeSource = if (isGamepad) ActiveInputSource.GAMEPAD else ActiveInputSource.KEYBOARD
                pressedKeys.add(keyCode)
                pushInput()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_B -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (inMenuState) {
                    if (!isRepeat) onBack?.invoke()
                } else {
                    gamepadHandbrakeHeld = true
                    pushInput()
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_A -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (isRepeat) return true
                if (inMenuState) {
                    onConfirm?.invoke()
                    return true
                }
                if (isCombatMode) {
                    firePowerUp(isForward = isUpHeld(), explicitBack = isDownHeld())
                    return true
                }
                return false
            }
            KeyEvent.KEYCODE_BUTTON_X -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (!isRepeat && isCombatMode) {
                    cyclePowerUpSlot(1)
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_Y -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (!isRepeat && isCombatMode) {
                    discardSelectedPowerUp()
                }
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L1 -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (!isRepeat) raceRenderer.cycleCameraMode()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_R1 -> {
                activeSource = ActiveInputSource.GAMEPAD
                if (!isRepeat) triggerNitro()
                return true
            }
            KeyEvent.KEYCODE_BUTTON_L2 -> {
                activeSource = ActiveInputSource.GAMEPAD
                gamepadL2Btn = true
                pushInput()
                return true
            }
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
                    onConfirm?.invoke()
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
                if (!isRepeat) raceRenderer.cycleCameraMode()
                return true
            }
            KeyEvent.KEYCODE_R -> {
                if (!isRepeat) restartRace()
                return true
            }
            KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_BUTTON_START -> {
                if (!isRepeat) onTogglePause()
                return true
            }
        }
        return false
    }

    fun handleRaceKeyUp(keyCode: Int): Boolean {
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

        val rawY = event.getAxisValue(MotionEvent.AXIS_Y)
        val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
        gamepadStickUpHeld = rawY < -0.45f
        gamepadStickDownHeld = rawY > 0.45f
        gamepadHatUpHeld = hatY < -0.45f
        gamepadHatDownHeld = hatY > 0.45f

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

        val manualThrottle = maxOf(
            gamepadThrottle,
            if (gamepadR2Btn || keyThrottle || hudGasHeld) 1f else 0f
        )

        val brake = maxOf(
            gamepadBrake,
            if (gamepadL2Btn || keyBrake || hudBrakeHeld) 1f else 0f
        )

        val handbrake = if (gamepadHandbrakeHeld || hudHandbrakeHeld || pressedKeys.contains(KeyEvent.KEYCODE_SPACE)) 1f else 0f

        val nitroHeld = gamepadNitroHeld || hudNitroHeld ||
            pressedKeys.contains(KeyEvent.KEYCODE_SHIFT_LEFT) ||
            pressedKeys.contains(KeyEvent.KEYCODE_SHIFT_RIGHT) ||
            pressedKeys.contains(KeyEvent.KEYCODE_N)

        raceRenderer.updateInput(
            RaceInput(
                steer = steer,
                throttle = manualThrottle,
                brake = brake,
                handbrake = handbrake,
                autoThrottle = autoThrottleEnabled,
                nitroHeld = false,
                nitroHoldControl = false,
                inputSource = activeSource
            )
        )
    }
}
