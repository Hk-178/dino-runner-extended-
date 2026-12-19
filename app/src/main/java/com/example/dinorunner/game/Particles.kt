package com.example.dinorunner.game

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    var maxLife: Float,
    var size: Float,
    val color: Long
) {
    val alpha: Float get() = (life / maxLife).coerceIn(0f, 1f)
}

const val MAX_PARTICLES = 140

fun spawnDust(state: GameState, x: Float, y: Float, count: Int = 6) {
    repeat(count) {
        if (state.particles.size >= MAX_PARTICLES) return@repeat
        val a = -Math.PI.toFloat() / 2f + (Random.nextFloat() - 0.5f) * 1.2f
        val sp = 40f + Random.nextFloat() * 120f
        state.particles.add(
            Particle(
                x = x + Random.nextFloat() * 10f - 5f,
                y = y + Random.nextFloat() * 4f,
                vx = cos(a) * sp * 0.4f - Random.nextFloat() * 60f,
                vy = sin(a) * sp,
                life = 350f + Random.nextFloat() * 250f,
                maxLife = 600f,
                size = 3f + Random.nextFloat() * 4f,
                color = 0xFFBBAA88
            )
        )
    }
}

fun spawnHitBurst(state: GameState, x: Float, y: Float) {
    repeat(18) {
        if (state.particles.size >= MAX_PARTICLES) return@repeat
        val a = Random.nextFloat() * Math.PI.toFloat() * 2f
        val sp = 80f + Random.nextFloat() * 260f
        state.particles.add(
            Particle(
                x = x, y = y,
                vx = cos(a) * sp,
                vy = sin(a) * sp,
                life = 400f + Random.nextFloat() * 300f,
                maxLife = 700f,
                size = 3f + Random.nextFloat() * 5f,
                color = if (Random.nextBoolean()) 0xFFFF6655 else 0xFFFFCC55
            )
        )
    }
}

fun spawnSparkle(state: GameState, x: Float, y: Float, color: Long) {
    repeat(8) {
        if (state.particles.size >= MAX_PARTICLES) return@repeat
        val a = Random.nextFloat() * Math.PI.toFloat() * 2f
        val sp = 30f + Random.nextFloat() * 120f
        state.particles.add(
            Particle(
                x = x, y = y,
                vx = cos(a) * sp,
                vy = sin(a) * sp - 40f,
                life = 300f + Random.nextFloat() * 200f,
                maxLife = 500f,
                size = 2f + Random.nextFloat() * 3f,
                color = color
            )
        )
    }
}

fun updateParticles(state: GameState, dt: Float) {
    val it = state.particles.iterator()
    while (it.hasNext()) {
        val p = it.next()
        p.x += p.vx * dt
        p.y += p.vy * dt
        p.vy += 300f * dt
        p.life -= dt * 1000f
        if (p.life <= 0f) it.remove()
    }
}
