package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.showroom.engine.race.RaceGLView
import com.example.showroom.ui.ShowroomScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private var activeRaceView: RaceGLView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Immersive sticky fullscreen landscape experience for GRID 2 style presentation
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())

        setContent {
            MyApplicationTheme {
                ShowroomScreen(
                    onActiveRaceViewChanged = { view ->
                        activeRaceView = view
                    }
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val raceView = activeRaceView
        if (raceView != null) {
            val handled = when (event.action) {
                KeyEvent.ACTION_DOWN -> raceView.handleRaceKeyDown(event.keyCode, event)
                KeyEvent.ACTION_UP -> raceView.handleRaceKeyUp(event.keyCode)
                else -> false
            }
            if (handled) return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val raceView = activeRaceView
        if (raceView != null && raceView.handleRaceJoystickMotion(ev)) {
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }
}
