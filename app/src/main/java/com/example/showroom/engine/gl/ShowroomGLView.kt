package com.example.showroom.engine.gl

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.opengl.GLSurfaceView
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import com.example.showroom.engine.model.CameraPreset
import com.example.showroom.engine.model.CarBuildConfig

/**
 * Drop-in importable Android GLSurfaceView displaying the 3D GRID 2 garage showroom.
 *
 * Usage in XML/Activity:
 * ```kotlin
 * val showroomView = ShowroomGLView(context).apply {
 *     setCarBuild(CarBuildConfig(carId = ShowroomCarId.VULCAN_GT3))
 *     setCameraPreset(CameraPreset.HERO_THREE_QUARTER)
 * }
 * ```
 * Supports single-finger drag orbit, pinch-to-zoom, and double-tap camera reset out of the box.
 */
class ShowroomGLView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    initialConfig: CarBuildConfig = CarBuildConfig()
) : GLSurfaceView(context, attrs) {

    val showroomRenderer: ShowroomRenderer = ShowroomRenderer(initialConfig)

    private var lastX = 0f
    private var lastY = 0f
    private var isDragging = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                showroomRenderer.onZoom(detector.scaleFactor)
                return true
            }
        }
    )

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                showroomRenderer.applyCameraPreset(CameraPreset.HERO_THREE_QUARTER)
                showroomRenderer.autoOrbit = true
                return true
            }
        }
    )

    init {
        val supportsEs3 = (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
            ?.deviceConfigurationInfo?.reqGlEsVersion?.let { it >= 0x30000 } == true
        setEGLContextClientVersion(if (supportsEs3) 3 else 2)
        // RGBA8888 + 16-bit depth + 8-bit stencil for crisp planar floor reflections!
        setEGLConfigChooser(8, 8, 8, 8, 16, 8)
        setRenderer(showroomRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
        preserveEGLContextOnPause = true
    }

    fun setCarBuild(config: CarBuildConfig) {
        showroomRenderer.updateCarConfig(config)
    }

    fun setCameraPreset(preset: CameraPreset) {
        showroomRenderer.applyCameraPreset(preset)
    }

    fun setAutoOrbit(enabled: Boolean) {
        showroomRenderer.autoOrbit = enabled
    }

    fun setTurntableSpin(enabled: Boolean) {
        showroomRenderer.turntableSpin = enabled
    }

    fun revEngine() {
        showroomRenderer.triggerRev()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)

        if (scaleDetector.isInProgress) {
            isDragging = false
            return true
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                isDragging = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging && event.pointerCount == 1) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    showroomRenderer.onOrbitDrag(dx, dy)
                    lastX = event.x
                    lastY = event.y
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
            }
        }
        return true
    }
}
