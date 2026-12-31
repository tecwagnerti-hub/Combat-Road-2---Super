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

    @Volatile var enabled: Boolean = true
    @Volatile var strengthScale: Float = 1.0f

    private var lastScrapeMs = 0L
    private var lastImpactMs = 0L
    private var lastTapMs = 0L

    private fun scaledAmp(raw: Int): Int {
        if (!enabled || strengthScale <= 0.02f) return 0
        return (raw * strengthScale).toInt().coerceIn(1, 255)
    }

    fun triggerCrashDramatic() {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastImpactMs < 240L) return
        lastImpactMs = now
        val timings = longArrayOf(0L, 120L, 42L, 210L, 38L, 110L)
        val amps = intArrayOf(0, scaledAmp(255), 0, scaledAmp(195), 0, scaledAmp(115))
        emitWaveform(timings, amps, durationFallbackMs = 460L)
    }

    fun triggerExplosion(intensity: Float = 1f) {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastImpactMs < 140L) return
        lastImpactMs = now
        val ampHigh = scaledAmp((230 * intensity.coerceIn(0.40f, 1f)).toInt())
        val ampTail = scaledAmp((130 * intensity.coerceIn(0.30f, 1f)).toInt())
        emitWaveform(longArrayOf(0L, 95L, 28L, 130L), intArrayOf(0, ampHigh, 0, ampTail), durationFallbackMs = 240L)
    }

    fun triggerImpact(intensity: Float) {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastImpactMs < 95L) return
        lastImpactMs = now
        val clamped = intensity.coerceIn(0.15f, 1f)
        val ms = (32L + (clamped * 68L)).toLong()
        val amp = scaledAmp((52 + (clamped * 128f)).toInt().coerceIn(36, 200))
        if (amp > 0) emitOneShot(ms, amp)
    }

    fun triggerGlanceBump(intensity: Float) {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastImpactMs < 90L) return
        lastImpactMs = now
        val clamped = intensity.coerceIn(0.10f, 1f)
        val ms = (28L + (clamped * 28L)).toLong()
        val amp = scaledAmp((55 + (clamped * 65f)).toInt().coerceIn(45, 130))
        if (amp > 0) emitOneShot(ms, amp)
    }

    fun triggerScrapeTick(intensity: Float) {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastScrapeMs < 85L) return
        lastScrapeMs = now
        val clamped = intensity.coerceIn(0f, 1f)
        val amp = scaledAmp((42 + clamped * 56f).toInt().coerceIn(38, 105))
        if (amp > 0) emitOneShot(24L, amp)
    }

    fun triggerGunshot() {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTapMs < 55L) return
        lastTapMs = now
        val amp = scaledAmp(120)
        if (amp > 0) emitOneShot(26L, amp)
    }

    fun triggerShellshock() {
        if (!enabled) return
        emitWaveform(longArrayOf(0L, 70L, 28L, 120L), intArrayOf(0, scaledAmp(185), 0, scaledAmp(135)), durationFallbackMs = 190L)
    }

    fun triggerPickup() {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTapMs < 60L) return
        lastTapMs = now
        val amp = scaledAmp(90)
        if (amp > 0) emitOneShot(28L, amp)
    }

    fun triggerUiTick() {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTapMs < 35L) return
        lastTapMs = now
        val amp = scaledAmp(55)
        if (amp > 0) emitOneShot(16L, amp)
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
        if (!enabled || amp <= 0) return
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
