package com.example.showroom.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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

/**
 * Fullscreen landscape Interlagos-inspired test circuit racing experience.
 * Binds lifecycle, keyboard/gamepad view reference, and GRID 2 HUD cleanly.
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

    val raceView = remember(playerBuild, totalLaps, raceMode) {
        RaceGLView(
            context = context,
            playerBuild = playerBuild,
            totalLaps = totalLaps,
            raceMode = raceMode,
            onHudSnapshot = { snap -> hudSnapshot = snap },
            onTogglePause = {
                isPaused = !isPaused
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

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { raceView },
            update = { view -> view.setPaused(isPaused) },
            modifier = Modifier.fillMaxSize()
        )

        RaceHudOverlay(
            hud = hudSnapshot,
            isPaused = isPaused,
            onSteerLeftChanged = { held -> raceView.setHudSteerLeftHeld(held) },
            onSteerRightChanged = { held -> raceView.setHudSteerRightHeld(held) },
            onBrakeChanged = { held -> raceView.setHudBrakeHeld(held) },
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
                raceView.restartRace()
            },
            onReturnGarage = onExitToGarage,
            onSelectBagSlot = { idx -> raceView.selectPowerUpSlot(idx) },
            onCycleBagSlot = { delta -> raceView.cyclePowerUpSlot(delta) },
            onFirePowerUp = { forward -> raceView.firePowerUp(forward) }
        )
    }
}
