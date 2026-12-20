package com.example.dinorunner.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Low-latency SFX using SoundPool. Short WAV samples are generated once into the
 * app cache (no bundled asset files) and loaded into the pool.
 */
class GameAudio(private val context: Context) {
    private var pool: SoundPool? = null
    private val ids = IntArray(10)
    private var loaded = BooleanArray(10)
    private var ready = false
    private var duckUntilMs: Long = 0L

    private companion object {
        const val JUMP = 0
        const val DUCK = 1
        const val COIN = 2
        const val POWER = 3
        const val HIT = 4
        const val MILESTONE = 5
        const val THUNDER_RUMBLE = 6
        const val THUNDER_CRACK_1 = 7
        const val THUNDER_CRACK_2 = 8
        const val THUNDER_CRACK_3 = 9
        const val SAMPLE_RATE = 22050
    }

    fun init() {
        if (ready) return
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val sp = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build()
            sp.setOnLoadCompleteListener { _, sampleId, status ->
                val idx = ids.indexOf(sampleId)
                if (idx >= 0) loaded[idx] = status == 0
            }
            pool = sp
            val dir = File(context.cacheDir, "sfx").apply { mkdirs() }
            ids[JUMP] = load(sp, dir, "jump.wav") { genTone(880.0, 1200.0, 90, 0.7f, square = false) }
            ids[DUCK] = load(sp, dir, "duck.wav") { genTone(220.0, 160.0, 60, 0.45f, square = true) }
            ids[COIN] = load(sp, dir, "coin.wav") { genTone(1200.0, 1800.0, 80, 0.6f, square = false) }
            ids[POWER] = load(sp, dir, "power.wav") { genTone(523.0, 1046.0, 160, 0.6f, square = false) }
            ids[HIT] = load(sp, dir, "hit.wav") { genNoise(180, 0.75f) }
            ids[MILESTONE] = load(sp, dir, "milestone.wav") { genTone(988.0, 1320.0, 140, 0.6f, square = false) }
            ids[THUNDER_RUMBLE] = load(sp, dir, "thunder_rumble.wav") { genRumble(520, 0.55f) }
            ids[THUNDER_CRACK_1] = load(sp, dir, "thunder_crack1.wav") { genThunderCrack(220, 0.9f, 37) }
            ids[THUNDER_CRACK_2] = load(sp, dir, "thunder_crack2.wav") { genThunderCrack(260, 0.85f, 73) }
            ids[THUNDER_CRACK_3] = load(sp, dir, "thunder_crack3.wav") { genThunderCrack(200, 0.95f, 19) }
            ready = true
        } catch (_: Throwable) {
            ready = false
        }
    }

    fun release() {
        try { pool?.release() } catch (_: Throwable) {}
        pool = null
        ready = false
        loaded = BooleanArray(10)
        duckUntilMs = 0L
    }

    private fun play(index: Int, volume: Float = 1f, rate: Float = 1f) {
        val sp = pool ?: return
        val id = ids[index]
        if (id == 0) return
        // play even if load callback hasn't flipped yet; SoundPool will queue if needed
        try {
            val now = android.os.SystemClock.uptimeMillis()
            val duck = if (now < duckUntilMs && index != THUNDER_CRACK_1 && index != THUNDER_CRACK_2 && index != THUNDER_CRACK_3 && index != THUNDER_RUMBLE) 0.25f else 1f
            sp.play(id, volume * duck, volume * duck, 1, 0, rate)
        } catch (_: Throwable) {
        }
    }

    fun jump(enabled: Boolean) { if (enabled) play(JUMP, 0.7f, 1.0f) }
    fun duck(enabled: Boolean) { if (enabled) play(DUCK, 0.45f, 1.0f) }
    fun coin(enabled: Boolean) { if (enabled) play(COIN, 0.55f, 1.05f) }
    fun powerUp(enabled: Boolean) { if (enabled) play(POWER, 0.65f, 1.0f) }
    fun hit(enabled: Boolean) { if (enabled) play(HIT, 0.8f, 0.9f) }
    fun milestone(enabled: Boolean) { if (enabled) play(MILESTONE, 0.7f, 1.0f) }

    fun thunderRumble(enabled: Boolean) {
        if (!enabled) return
        val rate = 0.92f + kotlin.random.Random.nextFloat() * 0.16f
        val vol = 0.28f + kotlin.random.Random.nextFloat() * 0.12f
        play(THUNDER_RUMBLE, vol, rate)
    }

    fun thunderCrack(enabled: Boolean) {
        if (!enabled) return
        duckUntilMs = android.os.SystemClock.uptimeMillis() + 180L
        val variant = when (kotlin.random.Random.nextInt(3)) {
            0 -> THUNDER_CRACK_1
            1 -> THUNDER_CRACK_2
            else -> THUNDER_CRACK_3
        }
        val rate = 0.9f + kotlin.random.Random.nextFloat() * 0.22f
        val vol = 0.72f + kotlin.random.Random.nextFloat() * 0.2f
        play(variant, vol, rate)
        // low rolling tail layered after crack
        play(THUNDER_RUMBLE, 0.22f + kotlin.random.Random.nextFloat() * 0.1f, 0.85f + kotlin.random.Random.nextFloat() * 0.1f)
    }

    private fun load(sp: SoundPool, dir: File, name: String, samples: () -> ShortArray): Int {
        return try {
            val f = File(dir, name)
            if (!f.exists() || f.length() < 44) {
                writeWav(f, samples())
            }
            sp.load(f.absolutePath, 1)
        } catch (_: Throwable) {
            0
        }
    }

    private fun genTone(startHz: Double, endHz: Double, ms: Int, amp: Float, square: Boolean): ShortArray {
        val n = (SAMPLE_RATE * ms) / 1000
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / n
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = (1.0 - t) * (1.0 - exp(-i * 0.05))
            val s = sin(phase)
            val v = if (square) (if (s >= 0) 1.0 else -1.0) * 0.6 else s
            out[i] = (v * env * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun genNoise(ms: Int, amp: Float): ShortArray {
        val n = (SAMPLE_RATE * ms) / 1000
        val out = ShortArray(n)
        var seed = 123456789
        for (i in 0 until n) {
            seed = seed * 1103515245 + 12345
            val r = ((seed ushr 16) and 0x7fff) / 32767.0 * 2.0 - 1.0
            val t = i.toDouble() / n
            val env = (1.0 - t) * (1.0 - t)
            out[i] = (r * env * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun genRumble(ms: Int, amp: Float): ShortArray {
        val n = (SAMPLE_RATE * ms) / 1000
        val out = ShortArray(n)
        var seed = 246813579
        var low = 0.0
        for (i in 0 until n) {
            seed = seed * 1103515245 + 12345
            val r = ((seed ushr 16) and 0x7fff) / 32767.0 * 2.0 - 1.0
            low = low * 0.96 + r * 0.04
            val t = i.toDouble() / n
            val env = min(1.0, i / 400.0) * (1.0 - t) * (1.0 - t)
            out[i] = (low * env * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun genThunderCrack(ms: Int, amp: Float, seed0: Int): ShortArray {
        val n = (SAMPLE_RATE * ms) / 1000
        val out = ShortArray(n)
        var seed = seed0 * 110351 + 77
        var low = 0.0
        for (i in 0 until n) {
            seed = seed * 1103515245 + 12345
            val r = ((seed ushr 16) and 0x7fff) / 32767.0 * 2.0 - 1.0
            low = low * 0.85 + r * 0.15
            val t = i.toDouble() / n
            val crack = exp(-i * 0.015)
            val tail = (1.0 - t) * 0.35
            val env = (crack * 0.85 + tail).coerceAtMost(1.0)
            val v = (r * 0.65 + low * 0.75) * env * amp
            out[i] = (v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun writeWav(file: File, samples: ShortArray) {
        val dataSize = samples.size * 2
        val totalSize = 36 + dataSize
        val bb = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray(Charsets.US_ASCII))
        bb.putInt(totalSize)
        bb.put("WAVE".toByteArray(Charsets.US_ASCII))
        bb.put("fmt ".toByteArray(Charsets.US_ASCII))
        bb.putInt(16) // PCM chunk size
        bb.putShort(1) // PCM format
        bb.putShort(1) // mono
        bb.putInt(SAMPLE_RATE)
        bb.putInt(SAMPLE_RATE * 2) // byte rate
        bb.putShort(2) // block align
        bb.putShort(16) // bits per sample
        bb.put("data".toByteArray(Charsets.US_ASCII))
        bb.putInt(dataSize)
        for (s in samples) bb.putShort(s)
        FileOutputStream(file).use { it.write(bb.array()) }
    }
}
