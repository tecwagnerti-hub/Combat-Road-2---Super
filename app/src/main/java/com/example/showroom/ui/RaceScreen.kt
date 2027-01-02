package com.example.showroom.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.showroom.engine.model.CarBuildConfig
import com.example.showroom.engine.model.RaceMode
import com.example.showroom.engine.race.RaceGLView
import com.example.showroom.engine.race.RaceHudSnapshot
import kotlinx.coroutines.delay

/**
 * Fullscreen landscape Interlagos-inspired test circuit racing experience.
 * Binds lifecycle, keyboard/gamepad view reference, modern GRID 2 HUD,
 * and situation-specific cinematic loading transitions gated on real GL readiness.
 */
@Composable
fun RaceScreen(
    playerBuild: CarBuildConfig,
    totalLaps: Int,
    raceMode: RaceMode = RaceMode.CIRCUIT,
    onActiveRaceViewChanged: (RaceGLView?) -> Unit,
    onExitToGarage: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hudSnapshot by remember(totalLaps, raceMode) {
        mutableStateOf(
            RaceHudSnapshot(
                totalLaps = totalLaps,
                isCombatMode = raceMode == RaceMode.COMBAT_ROAD
            )
        )
    }
    var isPaused by remember { mutableStateOf(false) }
    var loadProgress by remember(playerBuild, totalLaps, raceMode) { mutableFloatStateOf(0.08f) }
    var loadStage by remember(playerBuild, totalLaps, raceMode) { mutableStateOf("INICIANDO PISTA...") }
    var isSceneReady by remember(playerBuild, totalLaps, raceMode) { mutableStateOf(false) }
    var showMinIntro by remember(playerBuild, totalLaps, raceMode) { mutableStateOf(true) }
    var isRestartTransition by remember { mutableStateOf(false) }

    val baseSituation = remember(raceMode) {
        if (raceMode == RaceMode.COMBAT_ROAD) LoadingSituation.COMBAT_ROAD
        else LoadingSituation.CLASSIC_RACE
    }

    LaunchedEffect(playerBuild, totalLaps, raceMode) {
        showMinIntro = true
        delay(550L)
        showMinIntro = false
    }

    LaunchedEffect(isRestartTransition) {
        if (isRestartTransition) {
            loadProgress = 0.25f
            loadStage = "REPOSICIONANDO VEÍCULOS..."
            delay(280L)
            loadProgress = 0.72f
            loadStage = "PREPARANDO LARGADA..."
            delay(360L)
            loadProgress = 1.0f
            loadStage = "PRONTO!"
            delay(180L)
            isRestartTransition = false
        }
    }

    val raceView = remember(playerBuild, totalLaps, raceMode) {
        RaceGLView(
            context = context,
            playerBuild = playerBuild,
            totalLaps = totalLaps,
            raceMode = raceMode,
            onHudSnapshot = { snap -> hudSnapshot = snap },
            onTogglePause = {
                isPaused = !isPaused
            },
            onLoadingProgress = { progress, stageLabel, ready ->
                if (!isRestartTransition) {
                    loadProgress = progress
                    loadStage = stageLabel
                    if (ready) isSceneReady = true
                }
            }
        )
    }

    // Keep Activity input forwarding wired to the live RaceGLView
    DisposableEffect(raceView) {
        onActiveRaceViewChanged(raceView)
        onDispose {
            onActiveRaceViewChanged(null)
        }
    }

    DisposableEffect(lifecycleOwner, raceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> raceView.onResume()
                Lifecycle.Event.ON_PAUSE -> raceView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            raceView.onPause()
        }
    }

    BackHandler {
        if (isPaused) {
            onExitToGarage()
        } else {
            isPaused = true
            raceView.setPaused(true)
        }
    }

    val showLoading = !isSceneReady || showMinIntro || isRestartTransition

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { raceView },
            update = { view -> view.setPaused(isPaused || isRestartTransition) },
            modifier = Modifier.fillMaxSize()
        )

        if (!showLoading) {
            RaceHudOverlay(
                hud = hudSnapshot,
                isPaused = isPaused,
                onSteerLeftChanged = { held -> raceView.setHudSteerLeftHeld(held) },
                onSteerRightChanged = { held -> raceView.setHudSteerRightHeld(held) },
                onBrakeChanged = { held -> raceView.setHudBrakeHeld(held) },
                onGasChanged = { held -> raceView.setHudGasHeld(held) },
                onDriftChanged = { held -> raceView.setHudHandbrakeHeld(held) },
                onToggleAutoThrottle = {
                    raceView.setAutoThrottle(!hudSnapshot.autoThrottle)
                },
                onNitroTap = { raceView.triggerNitro() },
                onSwitchCamera = { raceView.cycleCamera() },
                onTogglePause = {
                    val next = !isPaused
                    isPaused = next
                    raceView.setPaused(next)
                },
                onRestart = {
                    isPaused = false
                    isRestartTransition = true
                    raceView.restartRace()
                },
                onReturnGarage = onExitToGarage,
                onSelectBagSlot = { idx -> raceView.selectPowerUpSlot(idx) },
                onCycleBagSlot = { delta -> raceView.cyclePowerUpSlot(delta) },
                onFirePowerUp = { forward -> raceView.firePowerUp(forward) }
            )
        }

        AnimatedVisibility(
            visible = showLoading,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LoadingTransitionScreen(
                situation = if (isRestartTransition) LoadingSituation.RESTARTING else baseSituation,
                progress = loadProgress,
                stageLabel = loadStage
            )
        }
    }
}
