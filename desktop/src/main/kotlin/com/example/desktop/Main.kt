package com.example.desktop

import com.example.showroom.engine.gl.ShowroomRenderer
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.GarageLightingPreset
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.model.RimStyle
import com.example.showroom.engine.model.SHOWROOM_PAINTS
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SpoilerStyle
import com.example.showroom.engine.race.ActiveInputSource
import com.example.showroom.engine.race.RaceHudSnapshot
import com.example.showroom.engine.race.RaceInput
import com.example.showroom.engine.race.RaceRenderer
import org.lwjgl.glfw.Callbacks
import org.lwjgl.glfw.GLFW
import org.lwjgl.glfw.GLFWErrorCallback
import org.lwjgl.opengl.GL
import org.lwjgl.system.MemoryUtil
import kotlin.math.pow

private enum class AppScreen { SHOWROOM, RACE }

fun main() {
    GLFWErrorCallback.createPrint(System.err).set()
    if (!GLFW.glfwInit()) {
        throw IllegalStateException("Unable to initialize GLFW")
    }

    GLFW.glfwDefaultWindowHints()
    GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE)
    GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, GLFW.GLFW_TRUE)
    GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 2)
    GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 1)
    GLFW.glfwWindowHint(GLFW.GLFW_DEPTH_BITS, 24)
    GLFW.glfwWindowHint(GLFW.GLFW_STENCIL_BITS, 8)
    GLFW.glfwWindowHint(GLFW.GLFW_SAMPLES, 4)

    val initialW = 1280
    val initialH = 720
    val window = GLFW.glfwCreateWindow(initialW, initialH, "Apex Garage", MemoryUtil.NULL, MemoryUtil.NULL)
    if (window == MemoryUtil.NULL) {
        GLFW.glfwTerminate()
        throw IllegalStateException("Failed to create GLFW window (OpenGL 2.1 required)")
    }

    val vidMode = GLFW.glfwGetVideoMode(GLFW.glfwGetPrimaryMonitor())
    if (vidMode != null) {
        GLFW.glfwSetWindowPos(window, (vidMode.width() - initialW) / 2, (vidMode.height() - initialH) / 2)
    }

    GLFW.glfwMakeContextCurrent(window)
    GLFW.glfwSwapInterval(1) // VSync
    GL.createCapabilities()

    var fbWidth = initialW
    var fbHeight = initialH
    run {
        val wArr = IntArray(1)
        val hArr = IntArray(1)
        GLFW.glfwGetFramebufferSize(window, wArr, hArr)
        fbWidth = wArr[0].coerceAtLeast(1)
        fbHeight = hArr[0].coerceAtLeast(1)
    }

    var screen = AppScreen.SHOWROOM
    var isFullscreen = false
    var savedWinX = 100
    var savedWinY = 100
    var savedWinW = initialW
    var savedWinH = initialH

    val cars = ShowroomCarId.entries
    val rims = RimStyle.entries
    val spoilers = SpoilerStyle.entries
    val lights = GarageLightingPreset.entries
    val camPresets = CameraPreset.entries
    val raceModes = RaceMode.entries

    var carIdx = 0
    var paintIdx = cars[0].defaultPaintIndex
    var rimIdx = rims.indexOf(cars[0].defaultRim).coerceAtLeast(0)
    var spoilerIdx = spoilers.indexOf(cars[0].defaultSpoiler).coerceAtLeast(0)
    var lightIdx = 0
    var camIdx = 0
    var modeIdx = raceModes.indexOf(RaceMode.COMBAT_ROAD).coerceAtLeast(0)

    fun currentConfig() = CarBuildConfig(
        carId = cars[carIdx],
        paint = SHOWROOM_PAINTS[paintIdx % SHOWROOM_PAINTS.size],
        rimStyle = rims[rimIdx % rims.size],
        spoilerStyle = spoilers[spoilerIdx % spoilers.size],
        lighting = lights[lightIdx % lights.size]
    )

    val showroomRenderer = ShowroomRenderer(currentConfig())
    showroomRenderer.onSurfaceCreated(null, null)
    showroomRenderer.onSurfaceChanged(null, fbWidth, fbHeight)

    val hudOverlay = HudOverlayRenderer()
    val audioEngine = DesktopAudioEngine()

    var raceRenderer: RaceRenderer? = null
    var latestHud = RaceHudSnapshot()
    var raceLoadProgress = 0f
    var raceLoadText = "CARREGANDO..."
    var raceReady = false
    var racePaused = false

    fun toggleFullscreen() {
        val monitor = GLFW.glfwGetPrimaryMonitor()
        val mode = GLFW.glfwGetVideoMode(monitor) ?: return
        if (!isFullscreen) {
            val wx = IntArray(1); val wy = IntArray(1)
            val ww = IntArray(1); val wh = IntArray(1)
            GLFW.glfwGetWindowPos(window, wx, wy)
            GLFW.glfwGetWindowSize(window, ww, wh)
            savedWinX = wx[0]; savedWinY = wy[0]; savedWinW = ww[0]; savedWinH = wh[0]
            GLFW.glfwSetWindowMonitor(window, monitor, 0, 0, mode.width(), mode.height(), mode.refreshRate())
            isFullscreen = true
        } else {
            GLFW.glfwSetWindowMonitor(window, MemoryUtil.NULL, savedWinX, savedWinY, savedWinW, savedWinH, GLFW.GLFW_DONT_CARE)
            isFullscreen = false
        }
    }

    fun startRace() {
        raceRenderer?.release()
        raceLoadProgress = 0.08f
        raceLoadText = "PREPARANDO PISTA E VEICULOS..."
        raceReady = false
        racePaused = false
        latestHud = RaceHudSnapshot(isCombatMode = raceModes[modeIdx] == RaceMode.COMBAT_ROAD)
        audioEngine.resetTracking()
        audioEngine.start()
        audioEngine.setPaused(false)

        val renderer = RaceRenderer(
            playerBuild = currentConfig(),
            totalLaps = 3,
            raceMode = raceModes[modeIdx],
            onHudSnapshot = { snap -> latestHud = snap },
            onAudioTick = { snap, shiftSeq, colSeq, colInt ->
                audioEngine.update(snap, shiftSeq, colSeq, colInt)
            },
            onLoadingProgress = { progress, text, ready ->
                raceLoadProgress = progress
                raceLoadText = text
                if (ready) raceReady = true
            }
        )
        renderer.onSurfaceCreated(null, null)
        renderer.onSurfaceChanged(null, fbWidth, fbHeight)
        raceRenderer = renderer
        screen = AppScreen.RACE
    }

    fun returnToShowroom() {
        raceRenderer?.release()
        raceRenderer = null
        audioEngine.setPaused(true)
        racePaused = false
        screen = AppScreen.SHOWROOM
        showroomRenderer.onSurfaceCreated(null, null)
        showroomRenderer.onSurfaceChanged(null, fbWidth, fbHeight)
    }

    // Mouse orbit & zoom for the 3D Showroom
    var dragging = false
    var lastMouseX = 0.0
    var lastMouseY = 0.0

    GLFW.glfwSetFramebufferSizeCallback(window) { _, w, h ->
        fbWidth = w.coerceAtLeast(1)
        fbHeight = h.coerceAtLeast(1)
        showroomRenderer.onSurfaceChanged(null, fbWidth, fbHeight)
        raceRenderer?.onSurfaceChanged(null, fbWidth, fbHeight)
    }

    GLFW.glfwSetMouseButtonCallback(window) { _, button, action, _ ->
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && screen == AppScreen.SHOWROOM) {
            dragging = action == GLFW.GLFW_PRESS
            val cx = DoubleArray(1); val cy = DoubleArray(1)
            GLFW.glfwGetCursorPos(window, cx, cy)
            lastMouseX = cx[0]; lastMouseY = cy[0]
        }
    }

    GLFW.glfwSetCursorPosCallback(window) { _, x, y ->
        if (dragging && screen == AppScreen.SHOWROOM) {
            val dx = (x - lastMouseX).toFloat()
            val dy = (y - lastMouseY).toFloat()
            lastMouseX = x; lastMouseY = y
            showroomRenderer.onOrbitDrag(dx, dy)
        }
    }

    GLFW.glfwSetScrollCallback(window) { _, _, yOffset ->
        if (screen == AppScreen.SHOWROOM) {
            val factor = 1.12f.pow(yOffset.toFloat())
            showroomRenderer.onZoom(factor)
        }
    }

    GLFW.glfwSetKeyCallback(window) { _, key, _, action, _ ->
        if (action != GLFW.GLFW_PRESS) return@glfwSetKeyCallback

        if (key == GLFW.GLFW_KEY_F11) {
            toggleFullscreen()
            return@glfwSetKeyCallback
        }

        if (screen == AppScreen.SHOWROOM) {
            when (key) {
                GLFW.GLFW_KEY_ESCAPE -> GLFW.glfwSetWindowShouldClose(window, true)
                GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> startRace()
                GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> {
                    carIdx = (carIdx + 1) % cars.size
                    paintIdx = cars[carIdx].defaultPaintIndex
                    rimIdx = rims.indexOf(cars[carIdx].defaultRim).coerceAtLeast(0)
                    spoilerIdx = spoilers.indexOf(cars[carIdx].defaultSpoiler).coerceAtLeast(0)
                    showroomRenderer.updateCarConfig(currentConfig())
                }
                GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> {
                    carIdx = (carIdx - 1 + cars.size) % cars.size
                    paintIdx = cars[carIdx].defaultPaintIndex
                    rimIdx = rims.indexOf(cars[carIdx].defaultRim).coerceAtLeast(0)
                    spoilerIdx = spoilers.indexOf(cars[carIdx].defaultSpoiler).coerceAtLeast(0)
                    showroomRenderer.updateCarConfig(currentConfig())
                }
                GLFW.GLFW_KEY_P -> {
                    paintIdx = (paintIdx + 1) % SHOWROOM_PAINTS.size
                    showroomRenderer.updateCarConfig(currentConfig())
                }
                GLFW.GLFW_KEY_W -> {
                    rimIdx = (rimIdx + 1) % rims.size
                    showroomRenderer.updateCarConfig(currentConfig())
                }
                GLFW.GLFW_KEY_S -> {
                    spoilerIdx = (spoilerIdx + 1) % spoilers.size
                    showroomRenderer.updateCarConfig(currentConfig())
                }
                GLFW.GLFW_KEY_L -> {
                    lightIdx = (lightIdx + 1) % lights.size
                    showroomRenderer.updateCarConfig(currentConfig())
                }
                GLFW.GLFW_KEY_C -> {
                    camIdx = (camIdx + 1) % camPresets.size
                    showroomRenderer.applyCameraPreset(camPresets[camIdx])
                }
                GLFW.GLFW_KEY_M -> {
                    modeIdx = (modeIdx + 1) % raceModes.size
                }
                GLFW.GLFW_KEY_O -> {
                    showroomRenderer.autoOrbit = !showroomRenderer.autoOrbit
                }
                GLFW.GLFW_KEY_R -> {
                    showroomRenderer.triggerRev()
                }
            }
        } else {
            val renderer = raceRenderer ?: return@glfwSetKeyCallback
            when (key) {
                GLFW.GLFW_KEY_P -> {
                    racePaused = !racePaused
                    renderer.isPaused = racePaused
                    audioEngine.setPaused(racePaused)
                }
                GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    if (racePaused) {
                        racePaused = false
                        renderer.isPaused = false
                        audioEngine.setPaused(false)
                    } else if (latestHud.isFinished) {
                        renderer.requestRestart()
                        audioEngine.resetTracking()
                    }
                }
                GLFW.GLFW_KEY_ESCAPE -> {
                    if (racePaused || latestHud.isFinished) {
                        returnToShowroom()
                    } else {
                        racePaused = true
                        renderer.isPaused = true
                        audioEngine.setPaused(true)
                    }
                }
                GLFW.GLFW_KEY_BACKSPACE -> returnToShowroom()
                GLFW.GLFW_KEY_R -> {
                    renderer.requestRestart()
                    audioEngine.resetTracking()
                    racePaused = false
                    renderer.isPaused = false
                    audioEngine.setPaused(false)
                }
                GLFW.GLFW_KEY_C -> renderer.cycleCameraMode()
                GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT, GLFW.GLFW_KEY_N -> renderer.requestNitro()
                GLFW.GLFW_KEY_Q -> renderer.cyclePowerUpSlot(-1)
                GLFW.GLFW_KEY_E -> renderer.cyclePowerUpSlot(1)
                GLFW.GLFW_KEY_1 -> renderer.selectPowerUpSlot(0)
                GLFW.GLFW_KEY_2 -> renderer.selectPowerUpSlot(1)
                GLFW.GLFW_KEY_3 -> renderer.selectPowerUpSlot(2)
                GLFW.GLFW_KEY_F -> renderer.firePowerUp(isForward = true)
                GLFW.GLFW_KEY_G -> renderer.firePowerUp(isForward = false)
            }
        }
    }

    GLFW.glfwShowWindow(window)

    while (!GLFW.glfwWindowShouldClose(window)) {
        GLFW.glfwPollEvents()

        if (screen == AppScreen.SHOWROOM) {
            showroomRenderer.onDrawFrame(null)
            hudOverlay.drawShowroomHud(
                width = fbWidth,
                height = fbHeight,
                config = currentConfig(),
                raceMode = raceModes[modeIdx],
                cameraPreset = camPresets[camIdx],
                autoOrbit = showroomRenderer.autoOrbit
            )
        } else {
            val renderer = raceRenderer
            if (renderer != null) {
                val left = isPressed(window, GLFW.GLFW_KEY_LEFT) || isPressed(window, GLFW.GLFW_KEY_A)
                val right = isPressed(window, GLFW.GLFW_KEY_RIGHT) || isPressed(window, GLFW.GLFW_KEY_D)
                val up = isPressed(window, GLFW.GLFW_KEY_UP) || isPressed(window, GLFW.GLFW_KEY_W)
                val down = isPressed(window, GLFW.GLFW_KEY_DOWN) || isPressed(window, GLFW.GLFW_KEY_S)
                val space = isPressed(window, GLFW.GLFW_KEY_SPACE) || isPressed(window, GLFW.GLFW_KEY_B)
                val nitro = isPressed(window, GLFW.GLFW_KEY_LEFT_SHIFT) ||
                    isPressed(window, GLFW.GLFW_KEY_RIGHT_SHIFT) ||
                    isPressed(window, GLFW.GLFW_KEY_N)

                val steer = (if (right) 1f else 0f) - (if (left) 1f else 0f)
                val brake = if (down || space) 1f else 0f
                val throttle = if (up) 1f else 0f
                renderer.updateInput(
                    RaceInput(
                        steer = steer,
                        throttle = throttle,
                        brake = brake,
                        autoThrottle = false,
                        nitroRequested = nitro,
                        inputSource = ActiveInputSource.KEYBOARD
                    )
                )
                renderer.onDrawFrame(null)
                hudOverlay.drawRaceHud(
                    width = fbWidth,
                    height = fbHeight,
                    hud = latestHud,
                    isPaused = racePaused,
                    loadingProgress = raceLoadProgress,
                    loadingText = raceLoadText,
                    isReady = raceReady
                )
            }
        }

        GLFW.glfwSwapBuffers(window)
    }

    raceRenderer?.release()
    audioEngine.release()
    Callbacks.glfwFreeCallbacks(window)
    GLFW.glfwDestroyWindow(window)
    GLFW.glfwTerminate()
}

private fun isPressed(window: Long, key: Int): Boolean {
    return GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS
}
