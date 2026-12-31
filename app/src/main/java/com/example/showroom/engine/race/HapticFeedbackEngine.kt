package com.example.showroom.engine.race

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.InputDevice

/**
 * Dual-target tactile haptic engine: drives BOTH the phone motor AND connected
 * Bluetooth/USB gamepad/joystick rumble actuators for crashes, mines, gunfire,
 * shellshock pulses, oil slips, and wall scrapes.
 */
class HapticFeedbackEngine(private val context: Context) {

    private val phoneVibrator: Vibrator? = run {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Throwable) {
            null
        }
    }

    private var lastScrapeMs = 0L
    private var lastImpactMs = 0L
    private var lastTapMs = 0L

    fun triggerCrashDramatic() {
        val now = SystemClock.uptimeMillis()
        if (now - lastImpactMs < 240L) return
        lastImpactMs = now
        // Two-stage heavy wreck pulse: massive crunch -> brief pause -> rolling rumble tail
        val timings = longArrayOf(0L, 140L, 45L, 260L, 40L, 140L)
        val amps = intArrayOf(0, 255, 0, 210, 0, 130)
        emitWaveform(timings, amps, durationFallbackMs = 520L)
    }

    fun triggerExplosion(intensity: Float = 1f) {
        val now = SystemClock.uptimeMillis()
        if (now - lastImpactMs < 140L) return
        lastImpactMs = now
        val ampHigh = (255 * intensity.coerceIn(0.45f, 1f)).toInt()
        val ampTail = (150 * intensity.coerceIn(0.35f, 1f)).toInt()
        emitWaveform(longArrayOf(0L, 110L, 30L, 160L), intArrayOf(0, ampHigh, 0, ampTail), durationFallbackMs = 280L)
    }

    fun triggerImpact(intensity: Float) {
        val now = SystemClock.uptimeMillis()
        if (now - lastImpactMs < 95L) return
        lastImpactMs = now
        val clamped = intensity.coerceIn(0.18f, 1f)
        val ms = (45L + (clamped * 110L)).toLong()
        val amp = (70 + (clamped * 185f)).toInt().coerceIn(40, 255)
        emitOneShot(ms, amp)
    }

    fun triggerGlanceBump(intensity: Float) {
        val now = SystemClock.uptimeMillis()
        if (now - lastImpactMs < 85L) return
        lastImpactMs = now
        val clamped = intensity.coerceIn(0.35f, 1f)
        val ms = (70L + (clamped * 55L)).toLong()
        val amp = (175 + (clamped * 80f)).toInt().coerceIn(150, 255)
        emitOneShot(ms, amp)
    }

    fun triggerScrapeTick(intensity: Float) {
        val now = SystemClock.uptimeMillis()
        if (now - lastScrapeMs < 65L) return
        lastScrapeMs = now
        val clamped = intensity.coerceIn(0f, 1f)
        val amp = (115 + clamped * 115f).toInt().coerceIn(100, 230)
        emitOneShot(46L, amp)
    }

    fun triggerGunshot() {
        val now = SystemClock.uptimeMillis()
        if (now - lastTapMs < 55L) return
        lastTapMs = now
        emitOneShot(32L, 145)
    }

    fun triggerShellshock() {
        emitWaveform(longArrayOf(0L, 80L, 28L, 140L), intArrayOf(0, 200, 0, 150), durationFallbackMs = 220L)
    }

    fun triggerPickup() {
        val now = SystemClock.uptimeMillis()
        if (now - lastTapMs < 60L) return
        lastTapMs = now
        emitOneShot(36L, 110)
    }

    fun triggerUiTick() {
        val now = SystemClock.uptimeMillis()
        if (now - lastTapMs < 35L) return
        lastTapMs = now
        emitOneShot(18L, 65)
    }

    fun cancelAll() {
        try {
            phoneVibrator?.cancel()
        } catch (_: Throwable) {}
        forEachGamepadVibrator { vib ->
            try { vib.cancel() } catch (_: Throwable) {}
        }
    }

    private fun emitOneShot(ms: Long, amp: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = VibrationEffect.createOneShot(ms, amp.coerceIn(1, 255))
            vibrateWithEffect(phoneVibrator, effect, ms)
            forEachGamepadVibrator { vib -> vibrateWithEffect(vib, effect, ms) }
        } else {
            @Suppress("DEPRECATION")
            try { phoneVibrator?.vibrate(ms) } catch (_: Throwable) {}
            @Suppress("DEPRECATION")
            forEachGamepadVibrator { vib -> try { vib.vibrate(ms) } catch (_: Throwable) {} }
        }
    }

    private fun emitWaveform(timings: LongArray, amps: IntArray, durationFallbackMs: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = VibrationEffect.createWaveform(timings, amps, -1)
            vibrateWithEffect(phoneVibrator, effect, durationFallbackMs)
            forEachGamepadVibrator { vib -> vibrateWithEffect(vib, effect, durationFallbackMs) }
        } else {
            @Suppress("DEPRECATION")
            try { phoneVibrator?.vibrate(timings, -1) } catch (_: Throwable) {}
            @Suppress("DEPRECATION")
            forEachGamepadVibrator { vib -> try { vib.vibrate(timings, -1) } catch (_: Throwable) {} }
        }
    }

    private fun vibrateWithEffect(vibrator: Vibrator?, effect: VibrationEffect, fallbackMs: Long) {
        if (vibrator == null || !vibrator.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK)
                    .build()
                vibrator.vibrate(effect, attrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(fallbackMs)
            }
        } catch (_: Throwable) {}
    }

    private inline fun forEachGamepadVibrator(block: (Vibrator) -> Unit) {
        try {
            val ids = InputDevice.getDeviceIds()
            for (id in ids) {
                val dev = InputDevice.getDevice(id) ?: continue
                val isPad = (dev.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                    (dev.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
                if (!isPad) continue
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vib = dev.vibratorManager.defaultVibrator
                    if (vib.hasVibrator()) block(vib)
                } else {
                    @Suppress("DEPRECATION")
                    val vib = dev.vibrator
                    if (vib.hasVibrator()) block(vib)
                }
            }
        } catch (_: Throwable) {}
    }
}
