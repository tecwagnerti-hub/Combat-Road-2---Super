package com.example.showroom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.showroom.engine.gl.ShowroomGLView
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.CarBuildConfig

/**
 * Drop-in Jetpack Compose wrapper for the standalone 3D Garage Showroom engine.
 * Import this composable plus the `showroom/engine` package into any Compose Android game.
 */
@Composable
fun Showroom3DViewport(
    carBuild: CarBuildConfig,
    cameraPreset: CameraPreset,
    autoOrbit: Boolean,
    turntableSpin: Boolean,
    revTriggerCount: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val glView = remember {
        ShowroomGLView(context = context, initialConfig = carBuild)
    }

    LaunchedEffect(carBuild) {
        glView.setCarBuild(carBuild)
    }
    LaunchedEffect(cameraPreset) {
        glView.setCameraPreset(cameraPreset)
    }
    LaunchedEffect(autoOrbit) {
        glView.setAutoOrbit(autoOrbit)
    }
    LaunchedEffect(turntableSpin) {
        glView.setTurntableSpin(turntableSpin)
    }
    LaunchedEffect(revTriggerCount) {
        if (revTriggerCount > 0) {
            glView.revEngine()
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    AndroidView(
        factory = { glView },
        modifier = modifier
    )
}
