package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.showroom.crash.CrashReporter
import com.example.showroom.engine.scene.GameHostGLView
import com.example.showroom.ui.ShowroomScreen
import com.example.showroom.ui.UpdateDialogOverlay
import com.example.showroom.update.AppUpdateManager
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var activeGameView: GameHostGLView? = null
    private var menuKeyHandler: ((KeyEvent) -> Boolean)? = null
    private var menuMotionHandler: ((MotionEvent) -> Boolean)? = null
    private lateinit var updateManager: AppUpdateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(applicationContext)
        enableEdgeToEdge()

        // Immersive sticky fullscreen landscape experience for GRID 2 style presentation
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        updateManager = AppUpdateManager(applicationContext, lifecycleScope)

        setContent {
            val updateState by updateManager.state.collectAsStateWithLifecycle()
            MyApplicationTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    ShowroomScreen(
                        onActiveGameViewChanged = { view ->
                            activeGameView = view
                        },
                        onMenuKeyHandlerChanged = { handler ->
                            menuKeyHandler = handler
                        },
                        onMenuMotionHandlerChanged = { handler ->
                            menuMotionHandler = handler
                        }
                    )
                    UpdateDialogOverlay(
                        state = updateState,
                        onUpdateNow = { updateManager.startDownload(it) },
                        onIgnore = { updateManager.ignoreUpdate(it) },
                        onCancelDownload = { updateManager.cancelDownload() },
                        onOpenPermissionSettings = { updateManager.openInstallPermissionSettings() },
                        onInstallReady = { update, file -> updateManager.triggerInstall(update, file) },
                        onDismiss = { updateManager.dismiss() }
                    )
                }
            }
        }

        // Discreet background check delayed so startup and first GL frame stay instant
        lifecycleScope.launch {
            delay(2200L)
            updateManager.checkForUpdatesSilently()
        }
    }

    override fun onResume() {
        super.onResume()
        if (::updateManager.isInitialized) {
            updateManager.onHostResume()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val gameView = activeGameView
        val routeToRace = gameView != null && gameView.isRaceSceneActive && !gameView.isOptionsModalOpen
        if (routeToRace) {
            val handled = when (event.action) {
                KeyEvent.ACTION_DOWN -> gameView.handleRaceKeyDown(event.keyCode, event)
                KeyEvent.ACTION_UP -> gameView.handleRaceKeyUp(event.keyCode)
                else -> false
            }
            if (handled) return true
        } else if (menuKeyHandler?.invoke(event) == true) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val gameView = activeGameView
        val routeToRace = gameView != null && gameView.isRaceSceneActive && !gameView.isOptionsModalOpen
        if (routeToRace && gameView.handleRaceJoystickMotion(ev)) {
            return true
        } else if (!routeToRace && menuMotionHandler?.invoke(ev) == true) {
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }
}
