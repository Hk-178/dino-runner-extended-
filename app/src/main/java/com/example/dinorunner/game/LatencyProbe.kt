package com.example.dinorunner.game

import android.os.SystemClock
import android.util.Log

/**
 * Lightweight instrumentation for touch-to-frame latency.
 * Enable with adb shell setprop log.tag.DinoLatency VERBOSE (or just watch logcat).
 */
object LatencyProbe {
    private const val TAG = "DinoLatency"
    @Volatile var touchDownMs: Long = 0L
    @Volatile var applyMs: Long = 0L
    @Volatile var pendingDraw: Boolean = false

    fun onTouchDown(action: String) {
        touchDownMs = SystemClock.uptimeMillis()
        applyMs = 0L
        pendingDraw = true
        Log.d(TAG, "$action touchDown ts=${touchDownMs}ms")
    }

    fun onApplied(action: String) {
        applyMs = SystemClock.uptimeMillis()
        val gap = if (touchDownMs > 0) applyMs - touchDownMs else -1
        Log.d(TAG, "$action applied ts=${applyMs}ms touch->apply=${gap}ms")
    }

    fun onDrawIfPending(action: String) {
        if (!pendingDraw || applyMs == 0L) return
        val drawMs = SystemClock.uptimeMillis()
        val touchToDraw = if (touchDownMs > 0) drawMs - touchDownMs else -1
        val applyToDraw = drawMs - applyMs
        Log.d(TAG, "$action firstDraw ts=${drawMs}ms touch->draw=${touchToDraw}ms apply->draw=${applyToDraw}ms")
        pendingDraw = false
    }
}
