package com.example.desktop

import com.example.showroom.engine.gl.ShowroomRenderer
import com.example.showroom.engine.model.AiDifficulty
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.DecalStyle
import com.example.showroom.engine.model.GarageLightingPreset
import com.example.showroom.engine.model.GraphicsPreset
import com.example.showroom.engine.model.GraphicsSettings
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.model.RimStyle
import com.example.showroom.engine.model.SHOWROOM_PAINTS
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SkirtStyle
import com.example.showroom.engine.model.SpoilerStyle
import com.example.showroom.engine.race.ActiveInputSource
import com.example.showroom.engine.race.RaceHudSnapshot
import com.example.showroom.engine.race.RaceInput
import com.example.showroom.engine.race.RaceRenderer
import com.example.showroom.engine.race.TrackCatalog
import com.example.showroom.engine.scene.SceneManager
import org.lwjgl.glfw.Callbacks
import org.lwjgl.glfw.GLFW
import org.lwjgl.glfw.GLFWErrorCallback
import org.lwjgl.opengl.GL
import org.lwjgl.system.MemoryUtil
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.util.Date
import javax.swing.JOptionPane
import kotlin.math.abs
import kotlin.math.pow

private enum class AppScreen { SHOWROOM, RACE }

private fun writeCrashLog(throwable: Throwable): File? {
    val sw = StringWriter()
    throwable.printStackTrace(PrintWriter(sw))
    val log = buildString {
        appendLine("Combat Road 2 - Super 1.6.0 (Windows Desktop)")
        appendLine("Enviar log para: tecwagnerti@gmail.com")
        appendLine("Data: ${Date()}")
        appendLine("OS: ${System.getProperty("os.name")} ${System.getProperty("os.arch")}")
        appendLine("Java: ${System.getProperty("java.version")}")
        appendLine()
        appendLine(sw.toString())
    }
    System.err.println(log)
    val candidates = listOf(
        File("combat_road_crash_log.txt"),
        File(System.getProperty("user.home"), "combat_road_crash_log.txt"),
        File(System.getProperty("java.io.tmpdir"), "combat_road_crash_log.txt")
    )
    for (target in candidates) {
        try {
            target.writeText(log)
            return target
        } catch (_: Throwable) {
        }
    }
    return null
}

private fun showStartupError(throwable: Throwable, logFile: File?) {
    try {
        val loc = logFile?.absolutePath ?: "console"
        val msg = buildString {
            appendLine("Não foi possível iniciar o Combat Road 2 - Super.")
            appendLine()
            appendLine("Erro: ${throwable.message ?: throwable.javaClass.simpleName}")
            appendLine("Log salvo em: $loc")
        }
        JOptionPane.showMessageDialog(null, msg, "Combat Road 2 - Super", JOptionPane.ERROR_MESSAGE)
    } catch (_: Throwable) {
    }
}

fun main() {
    Thread.setDefaultUncaughtExceptionHandler { _, t ->
        val saved = writeCrashLog(t)
        showStartupError(t, saved)
    }
    try {
        runDesktopGame()
    } catch (t: Throwable) {
        val saved = writeCrashLog(t)
        showStartupError(t, saved)
        throw t
    }
}

private fun runDesktopGame() {
    GLFWErrorCallback.createPrint(System.err).set()
    if (!GLFW.glfwInit()) {
        throw IllegalStateException("Unable to initialize GLFW")
    }

    val initialW = 1280
    val initialH = 720
    val window = tryCreateDesktopWindow(initialW, initialH, "Combat Road 2 - Super 1.6.0")
    if (window == MemoryUtil.NULL) {
        GLFW.glfwTerminate()
        throw IllegalStateException("Falha ao criar janela OpenGL. Atualize o driver de vídeo e tente novamente.")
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
    val skirts = SkirtStyle.entries
    val decals = DecalStyle.entries
    val lights = GarageLightingPreset.entries
    val camPresets = CameraPreset.entries
    val raceModes = RaceMode.entries
    val difficulties = listOf(AiDifficulty.FACIL, AiDifficulty.INTERMEDIARIO, AiDifficulty.PROFISSIONAL, AiDifficulty.IMPLACAVEL)
    val trackIds = TrackCatalog.allIds()

    var carIdx = 0
    var paintIdx = cars[0].defaultPaintIndex
    var rimIdx = rims.indexOf(cars[0].defaultRim).coerceAtLeast(0)
    var spoilerIdx = spoilers.indexOf(cars[0].defaultSpoiler).coerceAtLeast(0)
    var skirtIdx = 0
    var decalIdx = 0
    var lightIdx = 0
    var camIdx = 0
    var modeIdx = raceModes.indexOf(RaceMode.COMBAT_ROAD).coerceAtLeast(0)
    var trackIdx = 0
    var diffIdx = 2 // PROFISSIONAL
    var musicEnabled = true
    var latestScrapeIntensity = 0f
    var showOptions = false
    val graphicsPresets = listOf(
        GraphicsPreset.BAIXO,
        GraphicsPreset.MEDIO,
        GraphicsPreset.ALTO,
        GraphicsPreset.ULTRA,
        GraphicsPreset.EXTREMO
    )
    var graphicsSettings = GraphicsSettings.forPreset(GraphicsPreset.EXTREMO)
    var fpsAccum = 0f
    var fpsFrames = 0
    var currentFps = 60

    fun currentConfig() = CarBuildConfig(
        carId = cars[carIdx],
        paint = SHOWROOM_PAINTS[paintIdx % SHOWROOM_PAINTS.size],
        rimStyle = rims[rimIdx % rims.size],
        spoilerStyle = spoilers[spoilerIdx % spoilers.size],
        skirtStyle = skirts[skirtIdx % skirts.size],
        decalStyle = decals[decalIdx % decals.size],
        lighting = lights[lightIdx % lights.size]
    )

    val sceneManager = SceneManager(runOnGlThread = { block -> block() })
    sceneManager.onViewportChanged(fbWidth, fbHeight)

    val hudOverlay = HudOverlayRenderer()
    val audioEngine = DesktopAudioEngine()
    audioEngine.start()

    var latestHud = RaceHudSnapshot()
    var raceLoadProgress = 0f
    var raceLoadText = "CARREGANDO..."
    var raceReady = false
    var racePaused = false

    fun activeShowroom(): ShowroomRenderer? = sceneManager.activeScene as? ShowroomRenderer
    fun activeRace(): RaceRenderer? = sceneManager.activeScene as? RaceRenderer

    fun renderLoadingFrame(progress: Float, text: String) {
        org.lwjgl.opengl.GL11.glClearColor(0.06f, 0.07f, 0.10f, 1f)
        org.lwjgl.opengl.GL11.glClear(
            org.lwjgl.opengl.GL11.GL_COLOR_BUFFER_BIT or
                org.lwjgl.opengl.GL11.GL_DEPTH_BUFFER_BIT or
                org.lwjgl.opengl.GL11.GL_STENCIL_BUFFER_BIT
        )
        hudOverlay.drawRaceHud(
            width = fbWidth,
            height = fbHeight,
            hud = latestHud,
            isPaused = false,
            loadingProgress = progress,
            loadingText = text,
            isReady = false
        )
        GLFW.glfwSwapBuffers(window)
    }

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

    fun enterShowroom() {
        audioEngine.stopEngineAndLoops()
        audioEngine.setPaused(false)
        audioEngine.playMenuMusic()
        racePaused = false
        raceReady = false
        latestScrapeIntensity = 0f
        latestHud = RaceHudSnapshot()
        sceneManager.switchSceneSyncOnGlThread(
            nextFactory = {
                ShowroomRenderer(initialConfig = currentConfig(), autoWarmup = false).apply {
                    applyCameraPreset(camPresets[camIdx])
                }
            },
            onProgress = { progress, text ->
                raceLoadProgress = progress
                raceLoadText = text
                renderLoadingFrame(progress, text)
            }
        )
        screen = AppScreen.SHOWROOM
    }

    fun startRace() {
        val selTrackId = trackIds[trackIdx % trackIds.size]
        val selMode = raceModes[modeIdx]
        val selDiff = difficulties[diffIdx % difficulties.size]
        val cfg = currentConfig()

        raceLoadProgress = 0.05f
        raceLoadText = "LIBERANDO SHOWROOM..."
        raceReady = false
        racePaused = false
        latestScrapeIntensity = 0f
        latestHud = RaceHudSnapshot(isCombatMode = selMode == RaceMode.COMBAT_ROAD)
        renderLoadingFrame(raceLoadProgress, raceLoadText)

        sceneManager.switchSceneSyncOnGlThread(
            nextFactory = {
                RaceRenderer(
                    playerBuild = cfg,
                    totalLaps = 3,
                    raceMode = selMode,
                    selectedTrackId = selTrackId,
                    aiDifficulty = selDiff,
                    graphicsSettings = graphicsSettings,
                    onHudSnapshot = { snap -> latestHud = snap },
                    onAudioTick = { snap, shiftSeq, colSeq, colInt ->
                        audioEngine.update(snap, shiftSeq, colSeq, colInt, latestScrapeIntensity)
                    },
                    onCombatEvents = { _, scrapeInt ->
                        latestScrapeIntensity = scrapeInt
                    },
                    autoWarmup = false
                )
            },
            onProgress = { progress, text ->
                raceLoadProgress = progress
                raceLoadText = text
                renderLoadingFrame(progress, text)
            }
        )
        raceReady = true
        audioEngine.resetTracking()
        audioEngine.selectVehicleEngine(cfg.carId)
        audioEngine.playRaceMusic(selTrackId, selMode == RaceMode.COMBAT_ROAD)
        audioEngine.setPaused(false)
        screen = AppScreen.RACE
    }

    fun handleShowroomAction(id: String) {
        val sr = activeShowroom()
        when (id) {
            "car_next" -> {
                carIdx = (carIdx + 1) % cars.size
                paintIdx = cars[carIdx].defaultPaintIndex
                rimIdx = rims.indexOf(cars[carIdx].defaultRim).coerceAtLeast(0)
                spoilerIdx = spoilers.indexOf(cars[carIdx].defaultSpoiler).coerceAtLeast(0)
                sr?.updateCarConfig(currentConfig())
            }
            "car_prev" -> {
                carIdx = (carIdx - 1 + cars.size) % cars.size
                paintIdx = cars[carIdx].defaultPaintIndex
                rimIdx = rims.indexOf(cars[carIdx].defaultRim).coerceAtLeast(0)
                spoilerIdx = spoilers.indexOf(cars[carIdx].defaultSpoiler).coerceAtLeast(0)
                sr?.updateCarConfig(currentConfig())
            }
            "paint" -> {
                paintIdx = (paintIdx + 1) % SHOWROOM_PAINTS.size
                sr?.updateCarConfig(currentConfig())
            }
            "paint_prev" -> {
                paintIdx = (paintIdx - 1 + SHOWROOM_PAINTS.size) % SHOWROOM_PAINTS.size
                sr?.updateCarConfig(currentConfig())
            }
            "rim" -> {
                rimIdx = (rimIdx + 1) % rims.size
                sr?.updateCarConfig(currentConfig())
            }
            "spoiler" -> {
                spoilerIdx = (spoilerIdx + 1) % spoilers.size
                sr?.updateCarConfig(currentConfig())
            }
            "skirt" -> {
                skirtIdx = (skirtIdx + 1) % skirts.size
                sr?.updateCarConfig(currentConfig())
            }
            "decal" -> {
                decalIdx = (decalIdx + 1) % decals.size
                sr?.updateCarConfig(currentConfig())
            }
            "light" -> {
                lightIdx = (lightIdx + 1) % lights.size
                sr?.updateCarConfig(currentConfig())
            }
            "cam" -> {
                camIdx = (camIdx + 1) % camPresets.size
                sr?.applyCameraPreset(camPresets[camIdx])
            }
            "track" -> trackIdx = (trackIdx + 1) % trackIds.size
            "mode" -> modeIdx = (modeIdx + 1) % raceModes.size
            "diff" -> diffIdx = (diffIdx + 1) % difficulties.size
            "music" -> musicEnabled = audioEngine.toggleMusic()
            "options" -> showOptions = !showOptions
            "opt_diff" -> diffIdx = (diffIdx + 1) % difficulties.size
            "opt_gfx" -> {
                val curIdx = graphicsPresets.indexOf(graphicsSettings.preset).coerceAtLeast(0)
                val nextPreset = graphicsPresets[(curIdx + 1) % graphicsPresets.size]
                graphicsSettings = GraphicsSettings.forPreset(nextPreset).copy(
                    showFpsCounter = graphicsSettings.showFpsCounter
                )
            }
            "opt_mirror" -> graphicsSettings = graphicsSettings.copy(rearViewMirrorEnabled = !graphicsSettings.rearViewMirrorEnabled)
            "opt_blur" -> graphicsSettings = graphicsSettings.copy(motionBlurEnabled = !graphicsSettings.motionBlurEnabled)
            "opt_fps" -> graphicsSettings = graphicsSettings.copy(showFpsCounter = !graphicsSettings.showFpsCounter)
            "rev" -> sr?.triggerRev()
            "start_race" -> startRace()
        }
    }

    fun handleRaceButton(id: String) {
        val renderer = activeRace() ?: return
        when (id) {
            "pause" -> {
                racePaused = !racePaused
                renderer.isPaused = racePaused
                audioEngine.setPaused(racePaused)
            }
            "cam" -> renderer.cycleCameraMode()
            "resume" -> {
                if (latestHud.isFinished) {
                    renderer.requestRestart()
                    audioEngine.resetTracking()
                }
                racePaused = false
                renderer.isPaused = false
                audioEngine.setPaused(false)
            }
            "restart" -> {
                renderer.requestRestart()
                audioEngine.resetTracking()
                racePaused = false
                renderer.isPaused = false
                audioEngine.setPaused(false)
            }
            "garage" -> enterShowroom()
        }
    }

    enterShowroom()

    var dragging = false
    var lastMouseX = 0.0
    var lastMouseY = 0.0

    GLFW.glfwSetFramebufferSizeCallback(window) { _, w, h ->
        fbWidth = w.coerceAtLeast(1)
        fbHeight = h.coerceAtLeast(1)
        sceneManager.onViewportChanged(fbWidth, fbHeight)
    }

    GLFW.glfwSetMouseButtonCallback(window) { _, button, action, _ ->
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return@glfwSetMouseButtonCallback
        val cx = DoubleArray(1); val cy = DoubleArray(1)
        GLFW.glfwGetCursorPos(window, cx, cy)
        val winW = IntArray(1); val winH = IntArray(1)
        GLFW.glfwGetWindowSize(window, winW, winH)
        val mx = (cx[0] * fbWidth / winW[0].coerceAtLeast(1)).toFloat()
        val my = (cy[0] * fbHeight / winH[0].coerceAtLeast(1)).toFloat()

        if (action == GLFW.GLFW_PRESS) {
            if (screen == AppScreen.SHOWROOM) {
                val hit = hudOverlay.showroomButtons.firstOrNull { it.contains(mx, my) }
                if (hit != null) {
                    handleShowroomAction(hit.id)
                    return@glfwSetMouseButtonCallback
                }
                dragging = true
                lastMouseX = cx[0]; lastMouseY = cy[0]
            } else {
                val hit = hudOverlay.raceButtons.firstOrNull { it.contains(mx, my) }
                if (hit != null) {
                    handleRaceButton(hit.id)
                    return@glfwSetMouseButtonCallback
                }
            }
        } else {
            dragging = false
        }
    }

    GLFW.glfwSetCursorPosCallback(window) { _, x, y ->
        if (dragging && screen == AppScreen.SHOWROOM) {
            val dx = (x - lastMouseX).toFloat()
            val dy = (y - lastMouseY).toFloat()
            lastMouseX = x; lastMouseY = y
            activeShowroom()?.onOrbitDrag(dx, dy)
        }
    }

    GLFW.glfwSetScrollCallback(window) { _, _, yOffset ->
        if (screen == AppScreen.SHOWROOM) {
            val factor = 1.12f.pow(yOffset.toFloat())
            activeShowroom()?.onZoom(factor)
        }
    }

    GLFW.glfwSetKeyCallback(window) { _, key, _, action, _ ->
        if (action != GLFW.GLFW_PRESS) return@glfwSetKeyCallback

        if (key == GLFW.GLFW_KEY_F11) {
            toggleFullscreen()
            return@glfwSetKeyCallback
        }
        if (key == GLFW.GLFW_KEY_U) {
            musicEnabled = audioEngine.toggleMusic()
            return@glfwSetKeyCallback
        }

        if (screen == AppScreen.SHOWROOM) {
            val sr = activeShowroom()
            when (key) {
                GLFW.GLFW_KEY_ESCAPE -> GLFW.glfwSetWindowShouldClose(window, true)
                GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> startRace()
                GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_D -> handleShowroomAction("car_next")
                GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_A -> handleShowroomAction("car_prev")
                GLFW.GLFW_KEY_P -> handleShowroomAction("paint")
                GLFW.GLFW_KEY_W -> handleShowroomAction("rim")
                GLFW.GLFW_KEY_S -> handleShowroomAction("spoiler")
                GLFW.GLFW_KEY_K -> handleShowroomAction("skirt")
                GLFW.GLFW_KEY_L -> handleShowroomAction("light")
                GLFW.GLFW_KEY_C -> handleShowroomAction("cam")
                GLFW.GLFW_KEY_T -> handleShowroomAction("track")
                GLFW.GLFW_KEY_M -> handleShowroomAction("mode")
                GLFW.GLFW_KEY_I -> handleShowroomAction("diff")
                GLFW.GLFW_KEY_O -> if (sr != null) sr.autoOrbit = !sr.autoOrbit
                GLFW.GLFW_KEY_R -> handleShowroomAction("rev")
                GLFW.GLFW_KEY_V -> handleShowroomAction("decal")
            }
        } else {
            val renderer = activeRace() ?: return@glfwSetKeyCallback
            when (key) {
                GLFW.GLFW_KEY_P -> handleRaceButton("pause")
                GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    if (racePaused || latestHud.isFinished) handleRaceButton("resume")
                }
                GLFW.GLFW_KEY_ESCAPE -> {
                    if (racePaused || latestHud.isFinished) enterShowroom()
                    else {
                        racePaused = true
                        renderer.isPaused = true
                        audioEngine.setPaused(true)
                    }
                }
                GLFW.GLFW_KEY_BACKSPACE -> enterShowroom()
                GLFW.GLFW_KEY_R -> handleRaceButton("restart")
                GLFW.GLFW_KEY_C -> renderer.cycleCameraMode()
                GLFW.GLFW_KEY_Q -> renderer.cyclePowerUpSlot(-1)
                GLFW.GLFW_KEY_E -> renderer.cyclePowerUpSlot(1)
                GLFW.GLFW_KEY_X -> renderer.discardSelectedPowerUp()
                GLFW.GLFW_KEY_TAB -> renderer.cycleLockedTarget()
                GLFW.GLFW_KEY_1 -> renderer.selectPowerUpSlot(0)
                GLFW.GLFW_KEY_2 -> renderer.selectPowerUpSlot(1)
                GLFW.GLFW_KEY_3 -> renderer.selectPowerUpSlot(2)
                GLFW.GLFW_KEY_F -> {
                    val upHeld = isPressed(window, GLFW.GLFW_KEY_UP) || isPressed(window, GLFW.GLFW_KEY_W)
                    val downHeld = isPressed(window, GLFW.GLFW_KEY_DOWN) || isPressed(window, GLFW.GLFW_KEY_S)
                    renderer.firePowerUp(isForward = upHeld, explicitBack = downHeld)
                }
                GLFW.GLFW_KEY_LEFT_SHIFT, GLFW.GLFW_KEY_RIGHT_SHIFT, GLFW.GLFW_KEY_N -> {
                    renderer.requestNitro()
                }
                GLFW.GLFW_KEY_G -> renderer.firePowerUp(isForward = false, explicitBack = true)
            }
        }
    }

    GLFW.glfwShowWindow(window)
    var lastFrameNanos = System.nanoTime()

    var lastPadR1Down = false
    var lastLeftDirX = 0
    var lastLeftDirY = 0
    var lastLeftNavNanos = 0L
    val padState = org.lwjgl.glfw.GLFWGamepadState.create()

    fun shapeDesktopTrigger(raw: Float, dz: Float = 0.03f, exp: Float = 1.75f): Float {
        if (raw <= dz) return 0f
        val norm = ((raw - dz) / (1f - dz)).coerceIn(0f, 1f)
        return norm.pow(exp)
    }

    while (!GLFW.glfwWindowShouldClose(window)) {
        GLFW.glfwPollEvents()
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.055f)
        lastFrameNanos = now

        fpsAccum += dt
        fpsFrames++
        if (fpsAccum >= 0.5f) {
            currentFps = (fpsFrames / fpsAccum).toInt().coerceAtLeast(1)
            fpsAccum = 0f
            fpsFrames = 0
        }

        val hasPad = GLFW.glfwJoystickIsGamepad(GLFW.GLFW_JOYSTICK_1) &&
            GLFW.glfwGetGamepadState(GLFW.GLFW_JOYSTICK_1, padState)

        if (screen == AppScreen.SHOWROOM) {
            val sr = activeShowroom()
            if (sr != null) {
                if (hasPad && !showOptions) {
                    // RIGHT analog stick rotates car & garage camera
                    val rx = padState.axes(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_X)
                    val ry = padState.axes(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_Y)
                    val dx = if (abs(rx) > 0.14f) rx else 0f
                    val dy = if (abs(ry) > 0.14f) ry else 0f
                    sr.setStickOrbit(dx, dy)

                    // LEFT analog stick switches car (L/R) & paint color (U/D) directly on main screen
                    val lx = padState.axes(GLFW.GLFW_GAMEPAD_AXIS_LEFT_X)
                    val ly = padState.axes(GLFW.GLFW_GAMEPAD_AXIS_LEFT_Y)
                    val dirX = when {
                        lx > 0.55f -> 1
                        lx < -0.55f -> -1
                        else -> 0
                    }
                    val dirY = when {
                        ly < -0.55f -> 1
                        ly > 0.55f -> -1
                        else -> 0
                    }
                    if (dirX != 0 || dirY != 0) {
                        val edgeChanged = dirX != lastLeftDirX || dirY != lastLeftDirY
                        if (edgeChanged || (now - lastLeftNavNanos) >= 260_000_000L) {
                            if (dirX > 0) handleShowroomAction("car_next")
                            else if (dirX < 0) handleShowroomAction("car_prev")
                            if (dirY > 0) handleShowroomAction("paint")
                            else if (dirY < 0) handleShowroomAction("paint_prev")
                            lastLeftNavNanos = now
                        }
                    }
                    lastLeftDirX = dirX
                    lastLeftDirY = dirY
                } else {
                    lastLeftDirX = 0
                    lastLeftDirY = 0
                    sr.setStickOrbit(0f, 0f)
                }
            }
            sceneManager.updateAndRender(dt)
            val trackName = TrackCatalog.getDefinition(trackIds[trackIdx % trackIds.size]).name
            hudOverlay.drawShowroomHud(
                width = fbWidth,
                height = fbHeight,
                config = currentConfig(),
                raceMode = raceModes[modeIdx],
                trackName = trackName,
                aiDifficulty = difficulties[diffIdx % difficulties.size],
                cameraPreset = camPresets[camIdx],
                autoOrbit = sr?.autoOrbit ?: true,
                musicEnabled = musicEnabled,
                graphicsSettings = graphicsSettings,
                showOptions = showOptions
            )
        } else {
            val renderer = activeRace()
            if (renderer != null) {
                val left = isPressed(window, GLFW.GLFW_KEY_LEFT) || isPressed(window, GLFW.GLFW_KEY_A)
                val right = isPressed(window, GLFW.GLFW_KEY_RIGHT) || isPressed(window, GLFW.GLFW_KEY_D)
                val up = isPressed(window, GLFW.GLFW_KEY_UP) || isPressed(window, GLFW.GLFW_KEY_W)
                val down = isPressed(window, GLFW.GLFW_KEY_DOWN) || isPressed(window, GLFW.GLFW_KEY_S)
                val space = isPressed(window, GLFW.GLFW_KEY_SPACE) || isPressed(window, GLFW.GLFW_KEY_B)

                val padSteer = if (hasPad) {
                    val lx = padState.axes(GLFW.GLFW_GAMEPAD_AXIS_LEFT_X)
                    if (abs(lx) > 0.12f) lx else 0f
                } else 0f
                val rawPadThrottle = if (hasPad) ((padState.axes(GLFW.GLFW_GAMEPAD_AXIS_RIGHT_TRIGGER) + 1f) * 0.5f).coerceIn(0f, 1f) else 0f
                val rawPadBrake = if (hasPad) ((padState.axes(GLFW.GLFW_GAMEPAD_AXIS_LEFT_TRIGGER) + 1f) * 0.5f).coerceIn(0f, 1f) else 0f
                val padThrottle = shapeDesktopTrigger(rawPadThrottle, dz = 0.03f, exp = 1.75f)
                val padBrake = shapeDesktopTrigger(rawPadBrake, dz = 0.03f, exp = 1.45f)
                val padB = hasPad && padState.buttons(GLFW.GLFW_GAMEPAD_BUTTON_B).toInt() == GLFW.GLFW_PRESS
                val padR1 = hasPad && padState.buttons(GLFW.GLFW_GAMEPAD_BUTTON_RIGHT_BUMPER).toInt() == GLFW.GLFW_PRESS
                if (padR1 && !lastPadR1Down) {
                    renderer.requestNitro()
                }
                lastPadR1Down = padR1

                val kbSteer = (if (right) 1f else 0f) - (if (left) 1f else 0f)
                val steer = if (abs(padSteer) > 0.12f) padSteer else kbSteer
                val brake = maxOf(if (down) 1f else 0f, padBrake)
                val handbrake = if (space || padB) 1f else 0f
                val throttle = maxOf(if (up) 1f else 0f, padThrottle)
                val source = if (hasPad && (abs(padSteer) > 0.12f || padThrottle > 0.01f || padBrake > 0.01f)) {
                    ActiveInputSource.GAMEPAD
                } else {
                    ActiveInputSource.KEYBOARD
                }
                renderer.updateInput(
                    RaceInput(
                        steer = steer,
                        throttle = throttle,
                        brake = brake,
                        handbrake = handbrake,
                        autoThrottle = false,
                        nitroHeld = false,
                        nitroHoldControl = false,
                        inputSource = source
                    )
                )
                sceneManager.updateAndRender(dt)
                hudOverlay.drawRaceHud(
                    width = fbWidth,
                    height = fbHeight,
                    hud = latestHud,
                    isPaused = racePaused,
                    loadingProgress = raceLoadProgress,
                    loadingText = raceLoadText,
                    isReady = raceReady,
                    showFps = graphicsSettings.showFpsCounter,
                    fps = currentFps
                )
            }
        }

        GLFW.glfwSwapBuffers(window)
    }

    padState.free()
    hudOverlay.dispose()
    sceneManager.activeScene?.dispose()
    audioEngine.release()
    Callbacks.glfwFreeCallbacks(window)
    GLFW.glfwDestroyWindow(window)
    GLFW.glfwTerminate()
}

private fun tryCreateDesktopWindow(width: Int, height: Int, title: String): Long {
    val profiles = listOf(
        Triple(24, 8, 4), // Crisp 4x MSAA + 24-bit depth
        Triple(24, 8, 0), // No MSAA fallback for older Windows GPUs
        Triple(16, 8, 0), // 16-bit depth fallback
        Triple(-1, -1, 0) // Default driver context hints
    )
    for ((depth, stencil, samples) in profiles) {
        GLFW.glfwDefaultWindowHints()
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE)
        GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, GLFW.GLFW_TRUE)
        if (depth > 0) {
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 2)
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 1)
            GLFW.glfwWindowHint(GLFW.GLFW_DEPTH_BITS, depth)
            GLFW.glfwWindowHint(GLFW.GLFW_STENCIL_BITS, stencil)
            GLFW.glfwWindowHint(GLFW.GLFW_SAMPLES, samples)
        }
        val win = GLFW.glfwCreateWindow(width, height, title, MemoryUtil.NULL, MemoryUtil.NULL)
        if (win != MemoryUtil.NULL) return win
    }
    return MemoryUtil.NULL
}

private fun isPressed(window: Long, key: Int): Boolean {
    return GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS
}
