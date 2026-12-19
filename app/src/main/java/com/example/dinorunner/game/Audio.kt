package com.example.dinorunner.game

import android.media.AudioManager
import android.media.ToneGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class GameAudio {
    private var tone: ToneGenerator? = null
    private val scope = CoroutineScope(Dispatchers.Default)
    private var lastBeepMs = 0L

    fun init() {
        if (tone == null) {
            try {
                tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
            } catch (_: Throwable) {
                tone = null
            }
        }
    }

    fun release() {
        try { tone?.release() } catch (_: Throwable) {}
        tone = null
    }

    private fun beep(type: Int, durationMs: Int, cooldownMs: Long = 40L) {
        val now = System.currentTimeMillis()
        if (now - lastBeepMs < cooldownMs) return
        lastBeepMs = now
        val t = tone ?: return
        scope.launch {
            try {
                t.startTone(type, durationMs)
            } catch (_: Throwable) {}
        }
    }

    fun jump(enabled: Boolean) {
        if (!enabled) return
        beep(ToneGenerator.TONE_PROP_BEEP, 80, 60)
    }

    fun duck(enabled: Boolean) {
        if (!enabled) return
        beep(ToneGenerator.TONE_PROP_ACK, 40, 80)
    }

    fun coin(enabled: Boolean) {
        if (!enabled) return
        beep(ToneGenerator.TONE_PROP_BEEP2, 60, 30)
    }

    fun powerUp(enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            try {
                tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 120)
            } catch (_: Throwable) {}
        }
    }

    fun hit(enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            try {
                tone?.startTone(ToneGenerator.TONE_SUP_ERROR, 250)
            } catch (_: Throwable) {}
        }
    }

    fun milestone(enabled: Boolean) {
        if (!enabled) return
        scope.launch {
            try {
                tone?.startTone(ToneGenerator.TONE_PROP_ACK, 90)
                delay(110)
                tone?.startTone(ToneGenerator.TONE_PROP_ACK, 140)
            } catch (_: Throwable) {}
        }
    }
}
