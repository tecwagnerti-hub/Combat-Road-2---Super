package com.example.showroom.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.BuildConfig
import com.example.R
import com.example.showroom.auth.GoogleAuthManager
import com.example.showroom.auth.findHostActivity
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.GarageLightingPreset
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.model.DecalStyle
import com.example.showroom.engine.model.RimStyle
import com.example.showroom.engine.model.SHOWROOM_PAINTS
import com.example.showroom.engine.model.SHOWROOM_TRACKS
import com.example.showroom.engine.model.ShowroomCarId
import com.example.showroom.engine.model.SkirtStyle
import com.example.showroom.engine.model.SpoilerStyle
import com.example.showroom.engine.race.RaceHudSnapshot
import com.example.showroom.engine.scene.GameHostGLView
import com.example.ui.theme.AsphaltObsidian
import com.example.ui.theme.CarbonPanelGlass
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.RaceAmber
import com.example.ui.theme.RaceOrange
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.TelemetrySubtle
import com.example.ui.theme.TelemetryWhite
import com.example.ui.theme.TrackGreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ShowroomScreen(
    onActiveGameViewChanged: (GameHostGLView?) -> Unit = {},
    onMenuKeyHandlerChanged: ((android.view.KeyEvent) -> Boolean) -> Unit = {},
    onMenuMotionHandlerChanged: ((android.view.MotionEvent) -> Boolean) -> Unit = {},
    vm: ShowroomViewModel = viewModel()
) {
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findHostActivity() }
    val googleAuthManager = remember(context) { GoogleAuthManager(context) }
    val authState by googleAuthManager.authState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    val initialGraphicsSettings = remember(context) { SettingsStore.loadGraphicsSettings(context) }
    val gameHostView = remember(context) { GameHostGLView(context, initialGraphicsSettings) }
    val joystickMenuDecoder = remember { JoystickMenuRepeatDecoder() }

    LaunchedEffect(context) {
        vm.loadPersistedSettings(context)
    }

    var viewportReady by remember { mutableStateOf(false) }
    var hasBootedShowroom by remember { mutableStateOf(false) }
    var sheetCarId by remember { mutableStateOf<ShowroomCarId?>(null) }
    var isTransitionLoading by remember { mutableStateOf(true) }
    var loadSituation by remember { mutableStateOf(LoadingSituation.GARAGE_STARTUP) }
    var loadProgress by remember { mutableFloatStateOf(0.05f) }
    var loadStage by remember { mutableStateOf("PREPARANDO ESTÚDIO...") }
    var isRacePaused by remember { mutableStateOf(false) }
    var isRestartTransition by remember { mutableStateOf(false) }
    var lastRevCount by remember { mutableIntStateOf(uiState.revTriggerCount) }
    var homeFocusIndex by remember { mutableIntStateOf(3) } // 0=options, 1=garage, 2=camera, 3=race
    var garageFocusRow by remember { mutableIntStateOf(1) } // 0=tabs, 1=items
    var raceMenuFocusSection by remember { mutableIntStateOf(1) } // 0=modes, 1=tracks, 2=actions
    var raceMenuActionIndex by remember { mutableIntStateOf(0) } // 0=start, 1=options, 2=back
    var cameraFocusSlot by remember { mutableIntStateOf(0) } // 0=presets, 1=turntable, 2=back
    var optionsFocusedRow by remember { mutableIntStateOf(0) }
    var pauseFocusedIndex by remember { mutableIntStateOf(0) } // 0=resume, 1=options, 2=restart, 3=garage
    var finishFocusedIndex by remember { mutableIntStateOf(0) } // 0=restart, 1=garage

    var raceHudSnapshot by remember {
        mutableStateOf(
            RaceHudSnapshot(
                totalLaps = uiState.selectedTrack.laps,
                isCombatMode = uiState.selectedRaceMode == RaceMode.COMBAT_ROAD
            )
        )
    }

    val isRacing = uiState.mode == ShowroomScreenMode.RACING

    // Sync live FPS counter and modal flag onto GameHostGLView
    LaunchedEffect(gameHostView) {
        gameHostView.setOnFpsChanged { fps -> vm.updateFps(fps) }
    }
    LaunchedEffect(uiState.isOptionsOpen, gameHostView) {
        gameHostView.isOptionsModalOpen = uiState.isOptionsOpen
    }
    LaunchedEffect(uiState.graphicsSettings, gameHostView, isTransitionLoading) {
        if (!isTransitionLoading) {
            gameHostView.applyGraphicsSettings(uiState.graphicsSettings)
        }
    }

    // Pause / finish directional navigation hook from GameHostGLView
    DisposableEffect(gameHostView, isRacePaused, raceHudSnapshot.isFinished, uiState.isOptionsOpen) {
        gameHostView.setOnMenuDirection { dx, dy ->
            if (!uiState.isOptionsOpen) {
                if (isRacePaused && !raceHudSnapshot.isFinished) {
                    if (dy < 0) pauseFocusedIndex = (pauseFocusedIndex - 1 + 4) % 4
                    else if (dy > 0) pauseFocusedIndex = (pauseFocusedIndex + 1) % 4
                    else if (dx != 0) {
                        pauseFocusedIndex = when (pauseFocusedIndex) {
                            2 -> 3
                            3 -> 2
                            else -> pauseFocusedIndex
                        }
                    }
                } else if (raceHudSnapshot.isFinished) {
                    if (dx != 0 || dy != 0) {
                        finishFocusedIndex = 1 - finishFocusedIndex
                    }
                }
            }
        }
        onDispose {
            gameHostView.setOnMenuDirection(null)
        }
    }

    // Unified MenuInputAction dispatcher for ALL menus & modals (keyboard + gamepad + joystick)
    val dispatchMenuAction: (MenuInputAction) -> Boolean = remember(
        uiState,
        isRacing,
        isTransitionLoading,
        homeFocusIndex,
        garageFocusRow,
        raceMenuFocusSection,
        raceMenuActionIndex,
        cameraFocusSlot,
        optionsFocusedRow,
        sheetCarId
    ) {
        action@{ action ->
            if (isTransitionLoading) return@action false
            // 1. Options overlay takes top priority (both from menus and while paused in race!)
            if (uiState.isOptionsOpen) {
                return@action when (action) {
                    MenuInputAction.UP -> {
                        val curIdx = GRAPHICS_OPTION_ROWS.indexOf(optionsFocusedRow).takeIf { it >= 0 } ?: 0
                        val nextIdx = (curIdx - 1 + GRAPHICS_OPTION_ROWS.size) % GRAPHICS_OPTION_ROWS.size
                        optionsFocusedRow = GRAPHICS_OPTION_ROWS[nextIdx]
                        true
                    }
                    MenuInputAction.DOWN -> {
                        val curIdx = GRAPHICS_OPTION_ROWS.indexOf(optionsFocusedRow).takeIf { it >= 0 } ?: 0
                        val nextIdx = (curIdx + 1) % GRAPHICS_OPTION_ROWS.size
                        optionsFocusedRow = GRAPHICS_OPTION_ROWS[nextIdx]
                        true
                    }
                    MenuInputAction.LEFT -> {
                        adjustOptionRow(
                            settings = uiState.graphicsSettings,
                            aiDifficulty = uiState.aiDifficulty,
                            isRelentlessUnlocked = uiState.isRelentlessUnlocked,
                            rowIndex = optionsFocusedRow,
                            delta = -1,
                            onUpdateSettings = { vm.updateGraphicsSettings(it, context) },
                            onSelectAiDifficulty = { vm.selectAiDifficulty(it, context) }
                        )
                        true
                    }
                    MenuInputAction.RIGHT, MenuInputAction.CONFIRM -> {
                        adjustOptionRow(
                            settings = uiState.graphicsSettings,
                            aiDifficulty = uiState.aiDifficulty,
                            isRelentlessUnlocked = uiState.isRelentlessUnlocked,
                            rowIndex = optionsFocusedRow,
                            delta = 1,
                            onUpdateSettings = { vm.updateGraphicsSettings(it, context) },
                            onSelectAiDifficulty = { vm.selectAiDifficulty(it, context) }
                        )
                        true
                    }
                    MenuInputAction.BACK, MenuInputAction.OPTIONS, MenuInputAction.START -> {
                        vm.setOptionsOpen(false)
                        true
                    }
                    else -> true
                }
            }

            if (isRacing) return@action false

            // 2. Active modal dialogs (Turnaround)
            if (sheetCarId != null) {
                if (action == MenuInputAction.BACK || action == MenuInputAction.CONFIRM) {
                    sheetCarId = null
                    return@action true
                }
                return@action false
            }

            // 3. Per-screen complete keyboard + gamepad navigation
            when (uiState.mode) {
                ShowroomScreenMode.HOME -> {
                    when (action) {
                        MenuInputAction.LEFT -> { homeFocusIndex = (homeFocusIndex - 1 + 4) % 4; true }
                        MenuInputAction.RIGHT -> { homeFocusIndex = (homeFocusIndex + 1) % 4; true }
                        MenuInputAction.UP -> { vm.cyclePaint(1); true }
                        MenuInputAction.DOWN -> { vm.cyclePaint(-1); true }
                        MenuInputAction.TAB_PREV -> { vm.cycleCar(-1); true }
                        MenuInputAction.TAB_NEXT -> { vm.cycleCar(1); true }
                        MenuInputAction.OPTIONS -> { vm.setOptionsOpen(true); true }
                        MenuInputAction.START -> { vm.setMode(ShowroomScreenMode.RACE_MENU); true }
                        MenuInputAction.CONFIRM -> {
                            when (homeFocusIndex) {
                                0 -> vm.setOptionsOpen(true)
                                1 -> vm.setMode(ShowroomScreenMode.GARAGE)
                                2 -> vm.setMode(ShowroomScreenMode.CAMERA)
                                else -> vm.setMode(ShowroomScreenMode.RACE_MENU)
                            }
                            true
                        }
                        MenuInputAction.BACK -> false
                    }
                }
                ShowroomScreenMode.GARAGE -> {
                    val tabs = GarageTab.entries
                    when (action) {
                        MenuInputAction.TAB_PREV -> {
                            val next = (tabs.indexOf(uiState.garageTab) - 1 + tabs.size) % tabs.size
                            vm.setGarageTab(tabs[next]); true
                        }
                        MenuInputAction.TAB_NEXT -> {
                            val next = (tabs.indexOf(uiState.garageTab) + 1) % tabs.size
                            vm.setGarageTab(tabs[next]); true
                        }
                        MenuInputAction.UP -> { garageFocusRow = 0; true }
                        MenuInputAction.DOWN -> { garageFocusRow = 1; true }
                        MenuInputAction.LEFT, MenuInputAction.RIGHT -> {
                            val step = if (action == MenuInputAction.RIGHT) 1 else -1
                            if (garageFocusRow == 0) {
                                val next = (tabs.indexOf(uiState.garageTab) + step + tabs.size) % tabs.size
                                vm.setGarageTab(tabs[next])
                            } else {
                                when (uiState.garageTab) {
                                    GarageTab.CARS -> vm.cycleCar(step)
                                    GarageTab.PAINT -> {
                                        val cur = SHOWROOM_PAINTS.indexOfFirst { it.id == uiState.carBuild.paint.id }.coerceAtLeast(0)
                                        val next = (cur + step + SHOWROOM_PAINTS.size) % SHOWROOM_PAINTS.size
                                        vm.selectPaint(SHOWROOM_PAINTS[next])
                                    }
                                    GarageTab.RIMS -> {
                                        val all = RimStyle.entries
                                        val next = (all.indexOf(uiState.carBuild.rimStyle) + step + all.size) % all.size
                                        vm.selectRim(all[next])
                                    }
                                    GarageTab.AERO -> {
                                        val all = SpoilerStyle.entries
                                        val next = (all.indexOf(uiState.carBuild.spoilerStyle) + step + all.size) % all.size
                                        vm.selectSpoiler(all[next])
                                    }
                                    GarageTab.SKIRTS -> {
                                        val all = SkirtStyle.entries
                                        val next = (all.indexOf(uiState.carBuild.skirtStyle) + step + all.size) % all.size
                                        vm.selectSkirt(all[next])
                                    }
                                    GarageTab.DECALS -> {
                                        val all = DecalStyle.entries
                                        val next = (all.indexOf(uiState.carBuild.decalStyle) + step + all.size) % all.size
                                        vm.selectDecal(all[next])
                                    }
                                    GarageTab.LIGHTING -> {
                                        val all = GarageLightingPreset.entries
                                        val next = (all.indexOf(uiState.carBuild.lighting) + step + all.size) % all.size
                                        vm.selectLighting(all[next])
                                    }
                                }
                            }
                            true
                        }
                        MenuInputAction.CONFIRM -> {
                            if (garageFocusRow == 0) garageFocusRow = 1 else vm.navigateBackToHome()
                            true
                        }
                        MenuInputAction.OPTIONS -> { vm.setOptionsOpen(true); true }
                        MenuInputAction.START -> { vm.setMode(ShowroomScreenMode.RACE_MENU); true }
                        MenuInputAction.BACK -> { vm.navigateBackToHome(); true }
                    }
                }
                ShowroomScreenMode.RACE_MENU -> {
                    when (action) {
                        MenuInputAction.UP -> { raceMenuFocusSection = (raceMenuFocusSection - 1 + 3) % 3; true }
                        MenuInputAction.DOWN -> { raceMenuFocusSection = (raceMenuFocusSection + 1) % 3; true }
                        MenuInputAction.TAB_PREV -> {
                            val all = RaceMode.entries
                            val next = (all.indexOf(uiState.selectedRaceMode) - 1 + all.size) % all.size
                            vm.selectRaceMode(all[next]); true
                        }
                        MenuInputAction.TAB_NEXT -> {
                            val all = RaceMode.entries
                            val next = (all.indexOf(uiState.selectedRaceMode) + 1) % all.size
                            vm.selectRaceMode(all[next]); true
                        }
                        MenuInputAction.LEFT, MenuInputAction.RIGHT -> {
                            val step = if (action == MenuInputAction.RIGHT) 1 else -1
                            when (raceMenuFocusSection) {
                                0 -> {
                                    val all = RaceMode.entries
                                    val next = (all.indexOf(uiState.selectedRaceMode) + step + all.size) % all.size
                                    vm.selectRaceMode(all[next])
                                }
                                1 -> {
                                    val cur = SHOWROOM_TRACKS.indexOfFirst { it.id == uiState.selectedTrack.id }.coerceAtLeast(0)
                                    val next = (cur + step + SHOWROOM_TRACKS.size) % SHOWROOM_TRACKS.size
                                    vm.selectTrack(SHOWROOM_TRACKS[next], context)
                                }
                                2 -> {
                                    raceMenuActionIndex = (raceMenuActionIndex + step + 3) % 3
                                }
                            }
                            true
                        }
                        MenuInputAction.OPTIONS -> { vm.setOptionsOpen(true); true }
                        MenuInputAction.START -> { vm.startRaceLaunchPreview(); true }
                        MenuInputAction.CONFIRM -> {
                            when {
                                raceMenuFocusSection == 2 && raceMenuActionIndex == 1 -> vm.setOptionsOpen(true)
                                raceMenuFocusSection == 2 && raceMenuActionIndex == 2 -> vm.navigateBackToHome()
                                else -> vm.startRaceLaunchPreview()
                            }
                            true
                        }
                        MenuInputAction.BACK -> { vm.navigateBackToHome(); true }
                    }
                }
                ShowroomScreenMode.CAMERA -> {
                    val all = CameraPreset.entries
                    when (action) {
                        MenuInputAction.UP -> { cameraFocusSlot = (cameraFocusSlot + 1) % 3; true }
                        MenuInputAction.DOWN -> { cameraFocusSlot = (cameraFocusSlot - 1 + 3) % 3; true }
                        MenuInputAction.LEFT, MenuInputAction.RIGHT,
                        MenuInputAction.TAB_PREV, MenuInputAction.TAB_NEXT -> {
                            val step = if (action == MenuInputAction.RIGHT || action == MenuInputAction.TAB_NEXT) 1 else -1
                            if (cameraFocusSlot == 0) {
                                val next = (all.indexOf(uiState.cameraPreset) + step + all.size) % all.size
                                vm.selectCameraPreset(all[next])
                            } else {
                                cameraFocusSlot = (cameraFocusSlot + step + 3) % 3
                            }
                            true
                        }
                        MenuInputAction.OPTIONS -> { vm.setOptionsOpen(true); true }
                        MenuInputAction.CONFIRM -> {
                            when (cameraFocusSlot) {
                                1 -> vm.toggleTurntable()
                                2 -> vm.navigateBackToHome()
                                else -> {
                                    val next = (all.indexOf(uiState.cameraPreset) + 1) % all.size
                                    vm.selectCameraPreset(all[next])
                                }
                            }
                            true
                        }
                        MenuInputAction.START -> { vm.toggleTurntable(); true }
                        MenuInputAction.BACK -> { vm.navigateBackToHome(); true }
                    }
                }
                ShowroomScreenMode.RACING -> false
            }
        }
    }

    // Forward Activity input & lifecycle strictly to the single persistent GameHostGLView
    DisposableEffect(gameHostView) {
        onActiveGameViewChanged(gameHostView)
        onDispose {
            onActiveGameViewChanged(null)
            gameHostView.releaseHost()
        }
    }

    DisposableEffect(dispatchMenuAction, uiState.mode, uiState.isOptionsOpen, gameHostView) {
        onMenuKeyHandlerChanged { event ->
            val action = keyEventToMenuAction(event) ?: return@onMenuKeyHandlerChanged false
            dispatchMenuAction(action)
        }
        var lastHatDirY = 0
        var lastHatTime = 0L
        onMenuMotionHandlerChanged { event ->
            val canOrbitGarage = !uiState.isOptionsOpen &&
                (uiState.mode == ShowroomScreenMode.GARAGE ||
                    uiState.mode == ShowroomScreenMode.CAMERA ||
                    uiState.mode == ShowroomScreenMode.HOME)
            if (canOrbitGarage) {
                // RIGHT analog stick (AXIS_Z / AXIS_RZ) rotates the car & garage camera
                val rX = event.getAxisValue(android.view.MotionEvent.AXIS_Z)
                val rY = event.getAxisValue(android.view.MotionEvent.AXIS_RZ)
                val rMag = kotlin.math.hypot(rX.toDouble(), rY.toDouble()).toFloat()
                if (rMag > 0.14f) {
                    val scale = ((rMag - 0.14f) / 0.86f).coerceIn(0f, 1f) / rMag
                    gameHostView.setShowroomStickOrbit(rX * scale, rY * scale)
                } else {
                    gameHostView.setShowroomStickOrbit(0f, 0f)
                }

                // On HOME, D-pad HAT Up/Down cycles paint colors and Left Analog strictly navigates L/R buttons
                val hatX = event.getAxisValue(android.view.MotionEvent.AXIS_HAT_X)
                val hatY = event.getAxisValue(android.view.MotionEvent.AXIS_HAT_Y)
                if (uiState.mode == ShowroomScreenMode.HOME) {
                    if (kotlin.math.abs(hatY) > 0.55f) {
                        val dirY = if (hatY < 0f) 1 else -1
                        val now = android.os.SystemClock.uptimeMillis()
                        if (dirY != lastHatDirY || now - lastHatTime >= 240L) {
                            vm.cyclePaint(dirY)
                            lastHatDirY = dirY
                            lastHatTime = now
                        }
                        return@onMenuMotionHandlerChanged true
                    } else {
                        lastHatDirY = 0
                    }
                    if (kotlin.math.abs(hatX) > 0.55f) {
                        val action = joystickMenuDecoder.decode(event) ?: return@onMenuMotionHandlerChanged false
                        return@onMenuMotionHandlerChanged dispatchMenuAction(action)
                    }
                    val action = joystickMenuDecoder.decode(event)
                    if (action == MenuInputAction.LEFT || action == MenuInputAction.RIGHT) {
                        return@onMenuMotionHandlerChanged dispatchMenuAction(action)
                    }
                    return@onMenuMotionHandlerChanged rMag > 0.14f
                }

                lastHatDirY = 0
                if (kotlin.math.abs(hatX) > 0.55f || kotlin.math.abs(hatY) > 0.55f) {
                    val action = joystickMenuDecoder.decode(event) ?: return@onMenuMotionHandlerChanged false
                    return@onMenuMotionHandlerChanged dispatchMenuAction(action)
                }
                if (rMag > 0.14f) return@onMenuMotionHandlerChanged true
                val action = joystickMenuDecoder.decode(event)
                return@onMenuMotionHandlerChanged action != null && dispatchMenuAction(action)
            } else {
                lastHatDirY = 0
                gameHostView.setShowroomStickOrbit(0f, 0f)
            }
            val action = joystickMenuDecoder.decode(event) ?: return@onMenuMotionHandlerChanged false
            dispatchMenuAction(action)
        }
        onDispose {
            gameHostView.setShowroomStickOrbit(0f, 0f)
            onMenuKeyHandlerChanged { false }
            onMenuMotionHandlerChanged { false }
        }
    }

    DisposableEffect(lifecycleOwner, gameHostView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> gameHostView.onResume()
                Lifecycle.Event.ON_PAUSE -> gameHostView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Wait one rendered Compose frame before starting GLThread so VRI finishes SurfaceSyncGroup fast
    LaunchedEffect(Unit) {
        withFrameNanos { }
        viewportReady = true
    }

    // Isolated scene switcher: ALWAYS disposes previous scene on GL thread before loading next
    LaunchedEffect(viewportReady, isRacing) {
        if (!viewportReady) return@LaunchedEffect
        if (isRacing) {
            isRacePaused = false
            isRestartTransition = false
            raceHudSnapshot = RaceHudSnapshot(
                totalLaps = uiState.selectedTrack.laps,
                isCombatMode = uiState.selectedRaceMode == RaceMode.COMBAT_ROAD
            )
            loadSituation = if (uiState.selectedRaceMode == RaceMode.COMBAT_ROAD) {
                LoadingSituation.COMBAT_ROAD
            } else {
                LoadingSituation.CLASSIC_RACE
            }
            loadProgress = 0.04f
            loadStage = "LIBERANDO MEMÓRIA DO SHOWROOM..."
            isTransitionLoading = true
            gameHostView.startRace(
                playerBuild = uiState.carBuild,
                totalLaps = uiState.selectedTrack.laps,
                raceMode = uiState.selectedRaceMode,
                selectedTrackId = uiState.selectedTrack.id,
                aiDifficulty = uiState.aiDifficulty,
                graphicsSettings = uiState.graphicsSettings,
                onHudSnapshot = { snap -> raceHudSnapshot = snap },
                onTogglePause = {
                    val next = !isRacePaused
                    isRacePaused = next
                    if (next) pauseFocusedIndex = 0
                    gameHostView.setPaused(next)
                },
                onProgress = { progress, stage ->
                    loadProgress = progress
                    loadStage = stage
                },
                onReady = {
                    isTransitionLoading = false
                },
                onConfirm = {
                    if (isRacePaused && !raceHudSnapshot.isFinished) {
                        when (pauseFocusedIndex) {
                            0 -> {
                                isRacePaused = false
                                gameHostView.setPaused(false)
                            }
                            1 -> {
                                optionsFocusedRow = 0
                                vm.setOptionsOpen(true)
                            }
                            2 -> {
                                isRacePaused = false
                                isRestartTransition = true
                                gameHostView.restartRace()
                            }
                            3 -> {
                                isRacePaused = false
                                vm.navigateBackToHome()
                            }
                        }
                    } else if (raceHudSnapshot.isFinished) {
                        if (finishFocusedIndex == 0) {
                            isRacePaused = false
                            isRestartTransition = true
                            gameHostView.restartRace()
                        } else {
                            isRacePaused = false
                            vm.navigateBackToHome()
                        }
                    }
                },
                onBack = {
                    if (isRacePaused && !raceHudSnapshot.isFinished) {
                        isRacePaused = false
                        gameHostView.setPaused(false)
                    } else if (raceHudSnapshot.isFinished) {
                        isRacePaused = false
                        vm.navigateBackToHome()
                    }
                }
            )
        } else {
            isRacePaused = false
            isRestartTransition = false
            loadSituation = if (hasBootedShowroom) {
                LoadingSituation.EXIT_TO_GARAGE
            } else {
                LoadingSituation.GARAGE_STARTUP
            }
            loadProgress = 0.04f
            loadStage = if (hasBootedShowroom) "LIBERANDO PISTA E BUFFERS..." else "PREPARANDO ESTÚDIO..."
            isTransitionLoading = true
            gameHostView.showShowroom(
                config = uiState.carBuild,
                cameraPreset = uiState.cameraPreset,
                autoOrbit = uiState.autoOrbit,
                turntableSpin = uiState.turntableSpin,
                graphicsSettings = if (!hasBootedShowroom) initialGraphicsSettings else uiState.graphicsSettings,
                onProgress = { progress, stage ->
                    loadProgress = progress
                    loadStage = stage
                },
                onReady = {
                    hasBootedShowroom = true
                    isTransitionLoading = false
                }
            )
        }
    }

    LaunchedEffect(isRestartTransition) {
        if (isRestartTransition) {
            loadProgress = 0.25f
            loadStage = "REPOSICIONANDO VEÍCULOS..."
            delay(260L)
            loadProgress = 0.72f
            loadStage = "PREPARANDO LARGADA..."
            delay(300L)
            loadProgress = 1.0f
            loadStage = "PRONTO!"
            delay(160L)
            isRestartTransition = false
            gameHostView.setPaused(false)
        }
    }

    LaunchedEffect(raceHudSnapshot.isFinished, raceHudSnapshot.position) {
        if (raceHudSnapshot.isFinished && uiState.mode == ShowroomScreenMode.RACING) {
            val unlockedNow = vm.tryUnlockRelentlessOnFinish(
                trackId = uiState.selectedTrack.id,
                positionRank = raceHudSnapshot.position,
                context = context
            )
            if (unlockedNow) {
                snackbarHostState.showSnackbar("DIFICULDADE IMPLACÁVEL DESBLOQUEADA!")
            }
        }
    }

    // Keep live Showroom controls synced once Showroom scene is active
    LaunchedEffect(uiState.carBuild, isRacing, isTransitionLoading) {
        if (!isRacing && !isTransitionLoading) gameHostView.setCarBuild(uiState.carBuild)
    }
    LaunchedEffect(uiState.cameraPreset, isRacing, isTransitionLoading) {
        if (!isRacing && !isTransitionLoading) gameHostView.setCameraPreset(uiState.cameraPreset)
    }
    LaunchedEffect(uiState.autoOrbit, isRacing, isTransitionLoading) {
        if (!isRacing && !isTransitionLoading) gameHostView.setAutoOrbit(uiState.autoOrbit)
    }
    LaunchedEffect(uiState.turntableSpin, isRacing, isTransitionLoading) {
        if (!isRacing && !isTransitionLoading) gameHostView.setTurntableSpin(uiState.turntableSpin)
    }
    LaunchedEffect(uiState.revTriggerCount, isRacing, isTransitionLoading) {
        if (!isRacing && !isTransitionLoading && uiState.revTriggerCount != lastRevCount) {
            lastRevCount = uiState.revTriggerCount
            gameHostView.revEngine()
        }
    }
    LaunchedEffect(uiState.audioSettings) {
        gameHostView.applyAudioSettings(uiState.audioSettings)
    }
    LaunchedEffect(uiState.controlSettings) {
        gameHostView.applyControlSettings(uiState.controlSettings)
    }
    LaunchedEffect(uiState.powerUpSettings) {
        gameHostView.applyPowerUpSettings(uiState.powerUpSettings)
    }

    // Login silencioso não-bloqueante após o primeiro frame estabilizar
    LaunchedEffect(hostActivity) {
        hostActivity?.let { activity ->
            delay(1200L)
            googleAuthManager.trySilentSignIn(activity)
        }
    }

    // Back press handling for both Race and secondary Showroom views
    if (isRacing) {
        BackHandler {
            if (isRacePaused) {
                isRacePaused = false
                vm.navigateBackToHome()
            } else {
                isRacePaused = true
                gameHostView.setPaused(true)
            }
        }
    } else if (uiState.mode != ShowroomScreenMode.HOME) {
        BackHandler {
            vm.navigateBackToHome()
        }
    }

    val showLoadingOverlay = isTransitionLoading || isRestartTransition

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AsphaltObsidian)
    ) {
        // 1. Single persistent OpenGL ES 3.0/2.0 viewport shared across Showroom and Race scenes
        if (viewportReady) {
            AndroidView(
                factory = { gameHostView },
                update = { view ->
                    if (isRacing) {
                        view.setPaused(isRacePaused || showLoadingOverlay)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // 1b. Race HUD Overlay (only mounted when Race scene is live and loaded)
        if (isRacing && !showLoadingOverlay) {
            RaceHudOverlay(
                hud = raceHudSnapshot,
                isPaused = isRacePaused,
                onSteerLeftChanged = { held -> gameHostView.setHudSteerLeftHeld(held) },
                onSteerRightChanged = { held -> gameHostView.setHudSteerRightHeld(held) },
                onBrakeChanged = { held -> gameHostView.setHudBrakeHeld(held) },
                onGasChanged = { held -> gameHostView.setHudGasHeld(held) },
                onDriftChanged = { held -> gameHostView.setHudHandbrakeHeld(held) },
                onToggleAutoThrottle = {
                    gameHostView.setAutoThrottle(!raceHudSnapshot.autoThrottle)
                },
                onNitroTap = { gameHostView.triggerNitro() },
                onSwitchCamera = { gameHostView.cycleCamera() },
                onTogglePause = {
                    val next = !isRacePaused
                    isRacePaused = next
                    gameHostView.setPaused(next)
                },
                onRestart = {
                    isRacePaused = false
                    isRestartTransition = true
                    gameHostView.restartRace()
                },
                onReturnGarage = {
                    isRacePaused = false
                    vm.navigateBackToHome()
                },
                onSelectBagSlot = { idx -> gameHostView.selectPowerUpSlot(idx) },
                onCycleBagSlot = { delta -> gameHostView.cyclePowerUpSlot(delta) },
                onFirePowerUp = { forward ->
                    gameHostView.firePowerUp(isForward = forward, explicitBack = !forward)
                },
                onDiscardPowerUp = { gameHostView.discardSelectedPowerUp() },
                onAnalogSteerChanged = { value -> gameHostView.setHudAnalogSteer(value) },
                onNitroHeldChanged = null,
                onOpenOptions = {
                    optionsFocusedRow = 0
                    vm.setOptionsOpen(true)
                },
                motionBlurEnabled = uiState.graphicsSettings.motionBlurEnabled,
                motionBlurStrength = uiState.graphicsSettings.motionBlurStrength,
                rearViewMirrorEnabled = uiState.graphicsSettings.rearViewMirrorEnabled,
                steeringMode = uiState.controlSettings.steeringMode,
                showFpsCounter = uiState.graphicsSettings.showFpsCounter,
                fpsValue = uiState.currentFps,
                pauseFocusedIndex = pauseFocusedIndex,
                finishFocusedIndex = finishFocusedIndex
            )
        }

        // 2. Subtle top & bottom vignettes tailored for widescreen landscape (Showroom only)
        if (!isRacing) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(AsphaltObsidian.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
            )
        }
        if (uiState.mode == ShowroomScreenMode.HOME) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, AsphaltObsidian.copy(alpha = 0.90f))
                        )
                    )
            )
        }

        // 3. Top Header Strip (hidden in pure Camera Inspector mode and during Race)
        if (!isRacing && uiState.mode != ShowroomScreenMode.CAMERA) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandHeaderBadge(carClass = uiState.carBuild.carId.carClass)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.mode == ShowroomScreenMode.HOME) {
                        GoogleAccountButton(
                            authState = authState,
                            onSignInClick = {
                                val activity = hostActivity ?: return@GoogleAccountButton
                                scope.launch {
                                    val result = googleAuthManager.signIn(activity)
                                    result.onSuccess { profile ->
                                        snackbarHostState.showSnackbar(
                                            context.getString(R.string.auth_signed_in_message, profile.displayName)
                                        )
                                    }.onFailure { err ->
                                        val msg = err.message
                                            ?: context.getString(R.string.auth_error_message)
                                        snackbarHostState.showSnackbar(msg)
                                        googleAuthManager.clearErrorToSignedOut()
                                    }
                                }
                            },
                            onSignOutClick = {
                                scope.launch {
                                    googleAuthManager.signOut()
                                    snackbarHostState.showSnackbar(
                                        context.getString(R.string.auth_signed_out_message)
                                    )
                                }
                            }
                        )
                    }
                    TopActionIconButton(
                        icon = Icons.Filled.Speed,
                        contentDescription = stringResource(R.string.cd_rev_engine),
                        tint = RaceAmber,
                        testTag = "top_rev_button",
                        onClick = { vm.triggerRev() }
                    )
                    TopActionIconButton(
                        icon = Icons.Filled.Flare,
                        contentDescription = stringResource(R.string.cd_toggle_lights),
                        tint = TelemetryWhite,
                        testTag = "top_lighting_button",
                        onClick = { vm.cycleLighting() }
                    )
                    TopActionIconButton(
                        icon = Icons.Filled.ViewInAr,
                        contentDescription = stringResource(R.string.cd_auto_orbit),
                        tint = if (uiState.autoOrbit) RaceOrange else TelemetrySubtle,
                        testTag = "top_orbit_button",
                        onClick = { vm.toggleAutoOrbit() }
                    )
                    if (carTurnaroundSheetResId(uiState.carBuild.carId) != null) {
                        TopActionIconButton(
                            icon = Icons.Filled.GridView,
                            contentDescription = stringResource(R.string.cd_turnaround_sheet, uiState.carBuild.carId.displayName),
                            tint = RaceAmber,
                            testTag = "top_turnaround_button",
                            onClick = { sheetCarId = uiState.carBuild.carId }
                        )
                    }
                }
            }
        }

        // 4. Side quick car arrows on Home screen (minimum 48dp touch targets)
        if (uiState.mode == ShowroomScreenMode.HOME) {
            IconButton(
                onClick = { vm.cycleCar(-1) },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 10.dp)
                    .testTag("home_prev_car_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(chamferShape(10f))
                        .background(CarbonPanelGlass)
                        .border(1.dp, SteelBorder.copy(alpha = 0.75f), chamferShape(10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.cd_prev_car),
                        tint = TelemetryWhite
                    )
                }
            }

            IconButton(
                onClick = { vm.cycleCar(1) },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .testTag("home_next_car_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(chamferShape(10f))
                        .background(CarbonPanelGlass)
                        .border(1.dp, SteelBorder.copy(alpha = 0.75f), chamferShape(10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.cd_next_car),
                        tint = TelemetryWhite
                    )
                }
            }
        }

        // 5. Mode-specific Foreground Chrome
        AnimatedContent(
            targetState = uiState.mode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "showroom_mode",
            modifier = Modifier.fillMaxSize()
        ) { mode ->
            when (mode) {
                ShowroomScreenMode.HOME -> {
                    LandscapeHomeDock(
                        uiState = uiState,
                        focusedIndex = homeFocusIndex,
                        onOptionsClick = {
                            optionsFocusedRow = 0
                            vm.setOptionsOpen(true)
                        },
                        onRaceClick = { vm.setMode(ShowroomScreenMode.RACE_MENU) },
                        onGarageClick = { vm.setMode(ShowroomScreenMode.GARAGE) },
                        onCameraClick = { vm.setMode(ShowroomScreenMode.CAMERA) }
                    )
                }
                ShowroomScreenMode.GARAGE -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        GarageCustomizationPanel(
                            carBuild = uiState.carBuild,
                            activeTab = uiState.garageTab,
                            focusedRow = garageFocusRow,
                            onSelectTab = vm::setGarageTab,
                            onSelectCar = vm::selectCar,
                            onSelectPaint = vm::selectPaint,
                            onSelectRim = vm::selectRim,
                            onSelectSpoiler = vm::selectSpoiler,
                            onSelectSkirt = vm::selectSkirt,
                            onSelectDecal = vm::selectDecal,
                            onSelectLighting = vm::selectLighting,
                            onViewSheet = { id -> sheetCarId = id },
                            onBack = vm::navigateBackToHome,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
                ShowroomScreenMode.RACE_MENU -> {
                    RaceMenuOverlay(
                        selectedCar = uiState.carBuild.carId,
                        selectedMode = uiState.selectedRaceMode,
                        selectedTrack = uiState.selectedTrack,
                        launchCountdown = uiState.launchCountdown,
                        raceLaunchedBanner = uiState.raceLaunchedBanner,
                        focusedSection = raceMenuFocusSection,
                        focusedActionIndex = raceMenuActionIndex,
                        onSelectMode = vm::selectRaceMode,
                        onSelectTrack = { track -> vm.selectTrack(track, context) },
                        onOpenOptions = {
                            optionsFocusedRow = 0
                            vm.setOptionsOpen(true)
                        },
                        onStartRace = vm::startRaceLaunchPreview,
                        onBack = vm::navigateBackToHome
                    )
                }
                ShowroomScreenMode.CAMERA -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        CameraInspectorBar(
                            activePreset = uiState.cameraPreset,
                            turntableSpin = uiState.turntableSpin,
                            focusedSlot = cameraFocusSlot,
                            onSelectPreset = vm::selectCameraPreset,
                            onToggleTurntable = vm::toggleTurntable,
                            onBack = vm::navigateBackToHome,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
                ShowroomScreenMode.RACING -> Unit
            }
        }

        // 5b. Live FPS readout on Showroom screens when enabled
        if (!isRacing && uiState.graphicsSettings.showFpsCounter) {
            Text(
                text = "${uiState.currentFps} FPS",
                fontFamily = JetBrainsMonoFont,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (uiState.currentFps >= 50) TrackGreen else RaceAmber,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 56.dp, end = 20.dp)
                    .clip(chamferShape(6f))
                    .background(CarbonPanelGlass)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("showroom_fps_counter")
            )
        }

        // 6. 8-Angle Turnaround Reference Sheet Viewer Modal
        sheetCarId?.let { targetCar ->
            TurnaroundSheetDialog(
                carId = targetCar,
                onDismiss = { sheetCarId = null }
            )
        }

        // 6b. Options / Graphics & Difficulty Overlay (accessible from Home, Race Menu, and Pause)
        if (uiState.isOptionsOpen) {
            OptionsOverlay(
                settings = uiState.graphicsSettings,
                aiDifficulty = uiState.aiDifficulty,
                isRelentlessUnlocked = uiState.isRelentlessUnlocked,
                audioSettings = uiState.audioSettings,
                controlSettings = uiState.controlSettings,
                powerUpSettings = uiState.powerUpSettings,
                focusedRow = optionsFocusedRow,
                onFocusRow = { optionsFocusedRow = it },
                onUpdateSettings = { vm.updateGraphicsSettings(it, context) },
                onSelectAiDifficulty = { vm.selectAiDifficulty(it, context) },
                onUpdateAudioSettings = { vm.updateAudioSettings(it, context) },
                onUpdateControlSettings = { vm.updateControlSettings(it, context) },
                onUpdatePowerUpSettings = { vm.updatePowerUpSettings(it, context) },
                onDismiss = { vm.setOptionsOpen(false) }
            )
        }

        // 7. Snackbar Host
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                containerColor = CarbonPanelGlass,
                contentColor = RaceAmber
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        // 8. Real-Progress Scene Transition Loading Screen (Startup, Menu<->Race, Restart)
        AnimatedVisibility(
            visible = showLoadingOverlay,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LoadingTransitionScreen(
                situation = if (isRestartTransition) LoadingSituation.RESTARTING else loadSituation,
                progress = loadProgress,
                stageLabel = loadStage
            )
        }
    }
}

@Composable
private fun LandscapeHomeDock(
    uiState: ShowroomUiState,
    focusedIndex: Int = 3,
    onOptionsClick: () -> Unit,
    onRaceClick: () -> Unit,
    onGarageClick: () -> Unit,
    onCameraClick: () -> Unit
) {
    val car = uiState.carBuild.carId
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Left: Car identity + ultra-compact 4-bar telemetry strip
                Column(modifier = Modifier.weight(1.1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BrandEmblemBadge(
                            carId = car,
                            size = 34.dp,
                            modifier = Modifier.testTag("home_brand_emblem")
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = car.displayName,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontSize = 28.sp,
                                    lineHeight = 28.sp,
                                    letterSpacing = 1.6.sp
                                ),
                                color = TelemetryWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${car.manufacturer} • ${car.year}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RaceAmber,
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TelemetryBar(
                            label = stringResource(R.string.spec_power),
                            valueText = "${car.horsepower} CV",
                            progress = car.powerScore,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryBar(
                            label = stringResource(R.string.spec_speed),
                            valueText = "${car.topSpeedKmh} KM/H",
                            progress = car.speedScore,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryBar(
                            label = stringResource(R.string.spec_accel),
                            valueText = "${car.zeroToHundred}s",
                            progress = car.accelScore,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryBar(
                            label = stringResource(R.string.spec_grip),
                            valueText = "${(car.gripScore * 100).toInt()}%",
                            progress = car.gripScore,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(18.dp))

                // Right: Primary Slanted CORRER + GARAGEM + CÂMERA + OPÇÕES
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MotorsportSecondaryButton(
                        text = "OPÇÕES",
                        icon = Icons.Filled.Tune,
                        onClick = onOptionsClick,
                        testTag = "home_options_button",
                        height = 48.dp,
                        isFocused = focusedIndex == 0
                    )
                    MotorsportSecondaryButton(
                        text = stringResource(R.string.action_garage),
                        icon = Icons.Filled.Build,
                        onClick = onGarageClick,
                        testTag = "home_garage_button",
                        height = 48.dp,
                        isFocused = focusedIndex == 1
                    )
                    MotorsportSecondaryButton(
                        text = stringResource(R.string.action_camera),
                        icon = Icons.Filled.Videocam,
                        onClick = onCameraClick,
                        testTag = "home_camera_button",
                        height = 48.dp,
                        isFocused = focusedIndex == 2
                    )
                    MotorsportPrimaryButton(
                        text = stringResource(R.string.action_race),
                        icon = Icons.Filled.Flag,
                        onClick = onRaceClick,
                        testTag = "home_race_button",
                        height = 50.dp,
                        isFocused = focusedIndex == 3
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Update Version Footer — STRICTLY on the Home Screen only!
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.hint_orbit),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = TelemetrySubtle.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(
                        R.string.footer_version,
                        BuildConfig.APP_DISPLAY_NAME,
                        BuildConfig.VERSION_NAME,
                        BuildConfig.VERSION_CODE
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.sp
                    ),
                    color = TelemetrySubtle.copy(alpha = 0.85f),
                    modifier = Modifier.testTag("home_version_footer")
                )
            }
        }
    }
}

@Composable
private fun TopActionIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(chamferShape(10f))
                .background(CarbonPanelGlass)
                .border(1.dp, SteelBorder.copy(alpha = 0.8f), chamferShape(10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
