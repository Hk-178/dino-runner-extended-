package com.example.dinorunner.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class GameEngine(
    private val audio: GameAudio,
    private val onSave: (GameState) -> Unit
) {
    private var extraJumpUsed = false

    fun startOrRestart(state: GameState) {
        state.resetForRun()
        extraJumpUsed = false
        audio.init()
    }

    fun pause(state: GameState) {
        if (state.phase == GamePhase.RUNNING) state.phase = GamePhase.PAUSED
    }

    fun resume(state: GameState) {
        if (state.phase == GamePhase.PAUSED) state.phase = GamePhase.RUNNING
    }

    fun goHome(state: GameState) {
        state.resetToReady()
        extraJumpUsed = false
    }

    fun togglePause(state: GameState) {
        when (state.phase) {
            GamePhase.RUNNING -> pause(state)
            GamePhase.PAUSED -> resume(state)
            else -> {}
        }
    }

    fun onJumpPressed(state: GameState) {
        if (state.phase == GamePhase.READY) {
            startOrRestart(state)
            doJump(state)
            return
        }
        if (state.phase == GamePhase.GAME_OVER) return
        if (state.phase == GamePhase.PAUSED) return
        doJump(state)
    }

    fun onJumpReleased(state: GameState) {
        state.dino.jumpHeld = false
    }

    private fun doJump(state: GameState) {
        val d = state.dino
        if (d.onGround && !d.ducking) {
            d.vy = JUMP_VELOCITY
            d.onGround = false
            d.jumpHeld = true
            d.jumpHoldMs = 0f
            extraJumpUsed = false
            spawnDust(state, d.x + d.width * 0.4f, state.groundTop(), 5)
            LatencyProbe.onApplied("JUMP")
            audio.jump(state.settings.soundEnabled)
            haptic(state)
        } else if (!d.onGround && state.hasPower(PowerUpType.DOUBLE_JUMP) && !extraJumpUsed) {
            d.vy = JUMP_VELOCITY * 0.92f
            d.jumpHeld = true
            d.jumpHoldMs = 0f
            extraJumpUsed = true
            spawnSparkle(state, d.x + d.width / 2f, d.y + d.height / 2f, 0xFF7CFFB2)
            LatencyProbe.onApplied("DOUBLE_JUMP")
            audio.jump(state.settings.soundEnabled)
            haptic(state)
        }
    }

    fun onDuckPressed(state: GameState) {
        if (state.phase != GamePhase.RUNNING) return
        val d = state.dino
        if (!d.onGround) {
            // fast fall
            d.vy = max(d.vy, FAST_FALL_VELOCITY)
            d.jumpHeld = false
            LatencyProbe.onApplied("FAST_FALL")
        } else {
            if (!d.ducking) {
                audio.duck(state.settings.soundEnabled)
                haptic(state)
            }
            d.ducking = true
            applyDuckSize(state)
            LatencyProbe.onApplied("DUCK")
        }
    }

    fun onDuckReleased(state: GameState) {
        val d = state.dino
        d.ducking = false
        if (d.onGround) applyStandSize(state)
    }

    private fun applyDuckSize(state: GameState) {
        val d = state.dino
        val wasH = d.height
        d.height = DINO_DUCK_H
        d.width = DINO_DUCK_W
        if (d.onGround) d.y = state.groundTop() - d.height
        else d.y += (wasH - d.height) // keep feet stable-ish
    }

    private fun applyStandSize(state: GameState) {
        val d = state.dino
        val wasH = d.height
        d.height = DINO_H
        d.width = DINO_W
        if (d.onGround) d.y = state.groundTop() - d.height
        else d.y += (wasH - d.height)
    }

    // called from UI for vibration hook; actual vibration done in Controls/MainActivity
    var hapticCallback: (() -> Unit)? = null
    private fun haptic(state: GameState) {
        if (state.settings.vibrationEnabled) hapticCallback?.invoke()
    }

    fun update(state: GameState, dtSec: Float) {
        // dtSec is fixed (1/60)
        if (state.phase != GamePhase.RUNNING) {
            // still update particles/shake fade for polish on game over
            updateParticles(state, dtSec)
            if (state.shakeMs > 0f) state.shakeMs -= dtSec * 1000f
            if (state.flashMs > 0f) state.flashMs -= dtSec * 1000f
            if (state.milestoneBlinkMs > 0f) state.milestoneBlinkMs -= dtSec * 1000f
            updateDayNight(state, dtSec)
            return
        }

        val speed = state.speed * state.speedMultiplier()
        updateDino(state, dtSec)
        updateWorldScroll(state, dtSec, speed)
        updateSpawns(state, dtSec, speed)
        updateObstacles(state, dtSec, speed)
        updateCoins(state, dtSec, speed)
        updatePowerUps(state, dtSec, speed)
        updateParticles(state, dtSec)
        updateActivePowers(state, dtSec)
        updateScore(state, dtSec, speed)
        updateDayNight(state, dtSec)
        checkCollisions(state)

        if (state.shakeMs > 0f) state.shakeMs -= dtSec * 1000f
        if (state.flashMs > 0f) state.flashMs -= dtSec * 1000f
        if (state.milestoneBlinkMs > 0f) state.milestoneBlinkMs -= dtSec * 1000f
    }

    private fun updateDino(state: GameState, dt: Float) {
        val d = state.dino
        val groundTop = state.groundTop()

        // variable jump height: while holding jump and moving up, soften gravity
        if (d.jumpHeld && !d.onGround && d.vy < 0 && d.jumpHoldMs < JUMP_HOLD_MAX_MS) {
            d.vy += (GRAVITY + JUMP_HOLD_BOOST) * dt
            d.jumpHoldMs += dt * 1000f
        } else {
            d.vy += GRAVITY * dt
        }

        d.y += d.vy * dt

        val targetH = if (d.ducking && d.onGround) DINO_DUCK_H else if (!d.onGround && d.ducking) DINO_DUCK_H else DINO_H
        val targetW = if (d.ducking) DINO_DUCK_W else DINO_W
        if (d.height != targetH || d.width != targetW) {
            val wasH = d.height
            d.height = targetH
            d.width = targetW
            d.y += (wasH - targetH)
        }

        val floorY = groundTop - d.height
        if (d.y >= floorY) {
            if (!d.onGround) {
                // landed
                spawnDust(state, d.x + d.width * 0.3f, groundTop, 4)
            }
            d.y = floorY
            d.vy = 0f
            d.onGround = true
            d.jumpHoldMs = 0f
            if (!d.ducking) {
                d.height = DINO_H
                d.width = DINO_W
                d.y = groundTop - d.height
            } else {
                d.height = DINO_DUCK_H
                d.width = DINO_DUCK_W
                d.y = groundTop - d.height
            }
        } else {
            d.onGround = false
        }

        // leg animation
        if (d.onGround && !d.dead) {
            d.legTimer += dt * 1000f
            val frameMs = max(60f, 140f - state.speed * 0.05f)
            if (d.legTimer >= frameMs) {
                d.legTimer = 0f
                d.legFrame = (d.legFrame + 1) % 2
            }
        }
    }

    private fun updateWorldScroll(state: GameState, dt: Float, speed: Float) {
        state.scroll += speed * dt
        // clouds
        for (c in state.clouds) {
            c.x -= c.speed * dt * (0.4f + speed / 1200f)
            if (c.x < -120f) {
                c.x = state.world.width + Random.nextFloat() * 120f
                c.y = state.world.height * 0.10f + Random.nextFloat() * state.world.height * 0.25f
            }
        }
    }

    private fun minGap(state: GameState): Float {
        // Fair gap: must be jumpable at current speed.
        val tAir = 0.85f // approx total air time seconds
        return state.speed * tAir * 0.75f + 260f
    }

    private fun updateSpawns(state: GameState, dt: Float, speed: Float) {
        state.spawnCooldown -= dt * 1000f
        state.coinCooldown -= dt * 1000f
        state.powerCooldown -= dt * 1000f

        if (state.spawnCooldown <= 0f) {
            spawnObstacle(state)
            val gap = minGap(state)
            // convert gap to time; add randomness
            val extra = Random.nextFloat() * state.tuning().gapRandomPx
            state.spawnCooldown = ((gap + extra) / speed) * 1000f
        }

        if (state.coinCooldown <= 0f) {
            spawnCoins(state)
            state.coinCooldown = 1800f + Random.nextFloat() * 2200f
        }

        if (state.powerCooldown <= 0f && state.activePowers.size < 2) {
            spawnPowerUp(state)
            val t = state.tuning()
            state.powerCooldown = t.powerCooldownMs + Random.nextFloat() * 4000f
        }
    }

    private fun spawnObstacle(state: GameState) {
        val w = state.world.width
        val ground = state.groundTop()
        val r = Random.nextFloat()
        val allowBirds = state.score > 150
        val birdChance = state.tuning().birdSpawnChance
        val type = when {
            allowBirds && r < birdChance * 0.42f -> ObstacleType.BIRD_LOW
            allowBirds && r < birdChance * 0.78f -> ObstacleType.BIRD_MID
            allowBirds && r < birdChance -> ObstacleType.BIRD_HIGH
            r < birdChance + (1f - birdChance) * 0.35f -> ObstacleType.SMALL_CACTUS
            r < birdChance + (1f - birdChance) * 0.72f -> ObstacleType.LARGE_CACTUS
            else -> ObstacleType.CACTUS_CLUSTER
        }

        val obs = when (type) {
            ObstacleType.SMALL_CACTUS -> {
                val h = 48f + Random.nextFloat() * 18f
                Obstacle(type, w + 40f, ground - h, 28f + Random.nextFloat() * 10f, h)
            }
            ObstacleType.LARGE_CACTUS -> {
                val h = 72f + Random.nextFloat() * 18f
                Obstacle(type, w + 40f, ground - h, 36f + Random.nextFloat() * 12f, h)
            }
            ObstacleType.CACTUS_CLUSTER -> {
                val h = 58f + Random.nextFloat() * 16f
                Obstacle(type, w + 40f, ground - h, 80f + Random.nextFloat() * 30f, h)
            }
            ObstacleType.BIRD_LOW -> {
                // low bird: jump over or duck under? low means near ground - must jump over
                val bh = 34f
                Obstacle(type, w + 40f, ground - bh - 10f, 52f, bh)
            }
            ObstacleType.BIRD_MID -> {
                // mid bird: duck under (head level)
                val bh = 34f
                Obstacle(type, w + 40f, ground - DINO_H - 6f, 52f, bh)
            }
            ObstacleType.BIRD_HIGH -> {
                // high bird: can run under
                val bh = 34f
                Obstacle(type, w + 40f, ground - DINO_H - 70f, 52f, bh)
            }
        }
        state.obstacles.add(obs)
    }

    private fun spawnCoins(state: GameState) {
        val ground = state.groundTop()
        val pattern = Random.nextInt(3)
        val baseX = state.world.width + 60f
        when (pattern) {
            0 -> { // line on ground level
                val y = ground - 60f
                for (i in 0 until 5) state.coinsOnField.add(CoinItem(baseX + i * 44f, y))
            }
            1 -> { // arc
                val yBase = ground - 70f
                val ys = listOf(0f, -30f, -50f, -30f, 0f)
                for (i in ys.indices) state.coinsOnField.add(CoinItem(baseX + i * 44f, yBase + ys[i]))
            }
            else -> { // high line (encourage jump)
                val y = ground - 150f
                for (i in 0 until 4) state.coinsOnField.add(CoinItem(baseX + i * 48f, y))
            }
        }
    }

    private fun spawnPowerUp(state: GameState) {
        val type = PowerUpType.entries[Random.nextInt(PowerUpType.entries.size)]
        val ground = state.groundTop()
        val y = ground - 70f - Random.nextFloat() * 100f
        state.powerUps.add(PowerUp(type, state.world.width + 60f, y))
    }

    private fun updateObstacles(state: GameState, dt: Float, speed: Float) {
        val it = state.obstacles.iterator()
        while (it.hasNext()) {
            val o = it.next()
            o.x -= speed * dt
            if (o.type == ObstacleType.BIRD_LOW || o.type == ObstacleType.BIRD_MID || o.type == ObstacleType.BIRD_HIGH) {
                o.wingTimer += dt * 1000f
                if (o.wingTimer > 180f) { o.wingTimer = 0f; o.wingFrame = 1 - o.wingFrame }
            }
            // score when passed
            if (!o.passed && o.x + o.width < state.dino.x) {
                o.passed = true
                if (o.type.name.startsWith("BIRD")) {
                    state.birdsDodgedRun++
                    state.totalBirdsDodged++
                    updateMission(state, "birds20", state.totalBirdsDodged)
                }
            }
            if (o.x + o.width < -60f) it.remove()
        }
    }

    private fun updateCoins(state: GameState, dt: Float, speed: Float) {
        val magnet = state.hasPower(PowerUpType.MAGNET)
        val d = state.dino
        val cx = d.x + d.width / 2f
        val cy = d.y + d.height / 2f
        val it = state.coinsOnField.iterator()
        while (it.hasNext()) {
            val c = it.next()
            c.bob += dt * 5f
            c.x -= speed * dt
            if (magnet) {
                val dx = cx - c.x
                val dy = cy - c.y
                val dist = max(1f, kotlin.math.sqrt(dx * dx + dy * dy))
                if (dist < 260f) {
                    c.x += dx / dist * 520f * dt
                    c.y += dy / dist * 520f * dt
                }
            }
            if (c.x < -60f) it.remove()
        }
    }

    private fun updatePowerUps(state: GameState, dt: Float, speed: Float) {
        val it = state.powerUps.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x -= speed * dt
            if (p.x + p.size < -60f) it.remove()
        }
    }

    private fun updateActivePowers(state: GameState, dt: Float) {
        val it = state.activePowers.iterator()
        while (it.hasNext()) {
            val ap = it.next()
            if (ap.remainingMs > 0) {
                ap.remainingMs -= dt * 1000f
                if (ap.remainingMs <= 0) it.remove()
            }
        }
    }

    private fun updateScore(state: GameState, dt: Float, speed: Float) {
        state.distanceRun += speed * dt / 10f
        state.scoreAccum += speed * dt * 0.04f
        val newScore = state.scoreAccum.toInt()
        if (newScore > state.score) {
            val old = state.score
            state.score = newScore
            if (state.score / 100 != old / 100) {
                state.milestoneBlinkMs = 600f
                audio.milestone(state.settings.soundEnabled)
            }
            // speed ramp
            val t = state.tuning()
            state.speed = min(t.maxSpeed, t.startSpeed + state.score * t.speedGainPerPoint)
            // missions
            updateMission(state, "run500", state.score)
            updateMission(state, "score1000", state.score)
        }
    }

    private fun updateDayNight(state: GameState, dt: Float) {
        val cycle = state.score % (DAY_NIGHT_PERIOD * 2)
        state.targetNight = if (cycle >= DAY_NIGHT_PERIOD) 1f else 0f
        val diff = state.targetNight - state.nightFactor
        if (abs(diff) > 0.001f) {
            state.nightFactor += diff.coerceIn(-dt * 0.35f, dt * 0.35f)
        } else {
            state.nightFactor = state.targetNight
        }
    }

    private fun checkCollisions(state: GameState) {
        val d = state.dino
        val dRect = d.hitbox()

        // coins
        val cit = state.coinsOnField.iterator()
        while (cit.hasNext()) {
            val c = cit.next()
            if (overlaps(dRect, c.hitbox())) {
                cit.remove()
                val gain = 1 // coin value
                val scaled = max(1, kotlin.math.round(gain * state.coinMultiplier()).toInt())
                state.coinsRun += scaled
                state.coinsBank += scaled
                state.totalCoinsCollected += scaled
                updateMission(state, "coins50", state.totalCoinsCollected)
                spawnSparkle(state, c.x, c.y, 0xFFFFD54F)
                audio.coin(state.settings.soundEnabled)
            }
        }

        // powerups
        val pit = state.powerUps.iterator()
        while (pit.hasNext()) {
            val p = pit.next()
            if (overlaps(dRect, p.hitbox())) {
                pit.remove()
                activatePower(state, p.type)
                spawnSparkle(state, p.x + p.size / 2f, p.y + p.size / 2f, powerColor(p.type))
                audio.powerUp(state.settings.soundEnabled)
                haptic(state)
            }
        }

        // obstacles
        val oit = state.obstacles.iterator()
        while (oit.hasNext()) {
            val o = oit.next()
            if (overlaps(dRect, o.hitbox())) {
                if (state.hasPower(PowerUpType.SHIELD)) {
                    // consume shield
                    state.activePowers.removeAll { it.type == PowerUpType.SHIELD }
                    oit.remove()
                    state.flashMs = 200f
                    state.shakeMs = 200f
                    state.shakeMag = 6f
                    spawnHitBurst(state, o.x + o.width / 2f, o.y + o.height / 2f)
                    audio.hit(state.settings.soundEnabled)
                } else {
                    killDino(state)
                }
                return
            }
        }
    }

    private fun activatePower(state: GameState, type: PowerUpType) {
        when (type) {
            PowerUpType.SHIELD -> {
                state.activePowers.removeAll { it.type == PowerUpType.SHIELD }
                state.activePowers.add(ActivePower(type, -1f))
            }
            PowerUpType.SLOW_MO -> {
                state.activePowers.removeAll { it.type == PowerUpType.SLOW_MO }
                state.activePowers.add(ActivePower(type, 5000f))
            }
            PowerUpType.DOUBLE_JUMP -> {
                state.activePowers.removeAll { it.type == PowerUpType.DOUBLE_JUMP }
                state.activePowers.add(ActivePower(type, 10000f))
                extraJumpUsed = false
            }
            PowerUpType.MAGNET -> {
                state.activePowers.removeAll { it.type == PowerUpType.MAGNET }
                state.activePowers.add(ActivePower(type, 8000f))
            }
        }
    }

    private fun killDino(state: GameState) {
        state.dino.dead = true
        state.phase = GamePhase.GAME_OVER
        state.shakeMs = 350f
        state.shakeMag = 10f
        state.flashMs = 150f
        spawnHitBurst(state, state.dino.x + state.dino.width / 2f, state.dino.y + state.dino.height / 2f)
        audio.hit(state.settings.soundEnabled)
        val diff = state.settings.difficulty
        val prevBest = state.bestByDifficulty[diff] ?: 0
        if (state.score > prevBest) {
            state.bestByDifficulty[diff] = state.score
        }
        val globalBest = state.bestByDifficulty.values.maxOrNull() ?: 0
        if (globalBest > state.highScore) state.highScore = globalBest
        onSave(state)
    }

    private fun updateMission(state: GameState, id: String, value: Int) {
        val m = state.missions.find { it.id == id } ?: return
        if (m.completed) return
        m.progress = max(m.progress, value)
        if (m.progress >= m.target) {
            m.completed = true
        }
    }

    fun claimMission(state: GameState, id: String) {
        val m = state.missions.find { it.id == id } ?: return
        if (m.completed && !m.claimed) {
            m.claimed = true
            state.coinsBank += m.reward
            onSave(state)
        }
    }

    fun buySkin(state: GameState, skin: SkinDef): Boolean {
        if (state.ownedSkins.contains(skin.id)) {
            state.settings = state.settings.copy(selectedSkin = skin.id)
            onSave(state)
            return true
        }
        if (state.coinsBank >= skin.price) {
            state.coinsBank -= skin.price
            state.ownedSkins.add(skin.id)
            state.settings = state.settings.copy(selectedSkin = skin.id)
            onSave(state)
            return true
        }
        return false
    }

    private fun overlaps(a: androidx.compose.ui.geometry.Rect, b: androidx.compose.ui.geometry.Rect): Boolean {
        return a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top
    }
}

fun powerColor(type: PowerUpType): Long = when (type) {
    PowerUpType.SHIELD -> 0xFF64B5F6
    PowerUpType.SLOW_MO -> 0xFFBA68C8
    PowerUpType.DOUBLE_JUMP -> 0xFF81C784
    PowerUpType.MAGNET -> 0xFFFFD54F
}

fun powerLabel(type: PowerUpType): String = when (type) {
    PowerUpType.SHIELD -> "SHIELD"
    PowerUpType.SLOW_MO -> "SLOW"
    PowerUpType.DOUBLE_JUMP -> "2x JUMP"
    PowerUpType.MAGNET -> "MAGNET"
}
