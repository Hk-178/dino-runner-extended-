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
        // dtSec is clamped variable timestep (display refresh rate)
        if (state.revealMs > 0f) state.revealMs = max(0f, state.revealMs - dtSec * 1000f)
        if (state.phase != GamePhase.RUNNING) {
            // still update particles/shake fade for polish on game over
            updateParticles(state, dtSec)
            if (state.shakeMs > 0f) state.shakeMs -= dtSec * 1000f
            if (state.flashMs > 0f) state.flashMs -= dtSec * 1000f
            if (state.milestoneBlinkMs > 0f) state.milestoneBlinkMs -= dtSec * 1000f
            if (state.toastMs > 0f) state.toastMs -= dtSec * 1000f
            updateDayNight(state, dtSec)
            return
        }

        val speed = state.speed * state.speedMultiplier()
        updateDino(state, dtSec)
        updateWorldScroll(state, dtSec, speed)
        updateSpawns(state, dtSec, speed)
        updateObstacles(state, dtSec, speed)
        updateEnemies(state, dtSec, speed)
        updateArrows(state, dtSec)
        updateCoins(state, dtSec, speed)
        updatePowerUps(state, dtSec, speed)
        updateParticles(state, dtSec)
        updateActivePowers(state, dtSec)
        updateTimedEffects(state, dtSec)
        updateScore(state, dtSec, speed)
        updateDayNight(state, dtSec)
        checkCollisions(state)

        if (state.shakeMs > 0f) state.shakeMs -= dtSec * 1000f
        if (state.flashMs > 0f) state.flashMs -= dtSec * 1000f
        if (state.milestoneBlinkMs > 0f) state.milestoneBlinkMs -= dtSec * 1000f
        if (state.toastMs > 0f) state.toastMs -= dtSec * 1000f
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

        // run/duck animation, cadence synced to character fps and world speed
        if (d.onGround && !d.dead) {
            val spec = state.currentCharacter()
            val speedScale = (state.speed / 520f).coerceIn(0.75f, 2.0f)
            val fps = (spec.runFps * speedScale).coerceAtLeast(4f)
            val frameMs = 1000f / fps
            d.legTimer += dt * 1000f
            if (d.legTimer >= frameMs) {
                d.legTimer = 0f
                d.legFrame = (d.legFrame + 1) % max(1, spec.runFrames)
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
                    updateAchievement(state, "bird_dodger", state.totalBirdsDodged)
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

    private fun updateEnemies(state: GameState, dt: Float, speed: Float) {
        // spawn
        state.enemySpawnCooldown -= dt * 1000f
        if (state.enemySpawnCooldown <= 0f && state.score >= Balance.RAPTOR_SCORE) {
            spawnEnemy(state)
            val base = when (state.settings.difficulty) {
                Balance.Difficulty.CHILL -> 4200f
                Balance.Difficulty.NORMAL -> 3200f
                Balance.Difficulty.HARD -> 2400f
                Balance.Difficulty.INSANE -> 1800f
            }
            state.enemySpawnCooldown = base + Random.nextFloat() * 1800f
        }
        if (state.enemyWarnMs > 0f) state.enemyWarnMs = max(0f, state.enemyWarnMs - dt * 1000f)

        val ground = state.groundTop()
        val it = state.enemies.iterator()
        while (it.hasNext()) {
            val e = it.next()
            e.ageMs += dt * 1000f
            e.frameMs += dt * 1000f
            if (e.frameMs > 160f) { e.frameMs = 0f; e.frame = 1 - e.frame }
            val moveSpeed = when (e.type) {
                EnemyType.RAPTOR -> (speed + speed * 0.40f)
                EnemyType.BONE_BAT -> (speed * 1.05f)
                EnemyType.BOULDER -> (speed + 260f)
                EnemyType.SKY_HAWK -> (speed * 0.8f + 120f)
            }
            when (e.type) {
                EnemyType.RAPTOR -> e.x -= moveSpeed * dt
                EnemyType.BONE_BAT -> {
                    e.x -= moveSpeed * dt
                    e.y = e.baseY + kotlin.math.sin(e.ageMs * 0.006f).toFloat() * 42f
                }
                EnemyType.BOULDER -> e.x -= moveSpeed * dt
                EnemyType.SKY_HAWK -> {
                    e.x -= moveSpeed * dt
                    e.y += Balance.HAWK_DIVE_SPEED * dt * 0.45f
                    if (e.y > ground - e.h) e.y = ground - e.h
                }
            }
            // edge warning for fast enemies approaching from right
            val isFast = e.type == EnemyType.RAPTOR || e.type == EnemyType.BOULDER || e.type == EnemyType.SKY_HAWK
            if (isFast && e.x > state.world.width && e.x < state.world.width + moveSpeed * 0.55f) {
                state.enemyWarnMs = 500f
                state.enemyWarnType = e.type
            }
            if (e.x + e.w < -120f || !e.alive) it.remove()
        }
    }

    private fun spawnEnemy(state: GameState) {
        val w = state.world.width
        val ground = state.groundTop()
        val score = state.score
        val candidates = mutableListOf<EnemyType>()
        if (score >= Balance.RAPTOR_SCORE) candidates.add(EnemyType.RAPTOR)
        if (score >= Balance.BAT_SCORE) candidates.add(EnemyType.BONE_BAT)
        if (score >= Balance.BOULDER_SCORE) candidates.add(EnemyType.BOULDER)
        if (score >= Balance.HAWK_SCORE) candidates.add(EnemyType.SKY_HAWK)
        if (candidates.isEmpty()) return
        val type = candidates[Random.nextInt(candidates.size)]
        val e = when (type) {
            EnemyType.RAPTOR -> Enemy(type, w + 80f, ground - 64f, 72f, 64f)
            EnemyType.BONE_BAT -> {
                val y = ground - 110f
                Enemy(type, w + 80f, y, 56f, 36f, baseY = y)
            }
            EnemyType.BOULDER -> Enemy(type, w + 80f, ground - 58f, 58f, 58f)
            EnemyType.SKY_HAWK -> Enemy(type, w + 120f, 40f, 64f, 40f)
        }
        // simple fairness: don't spawn if last obstacle/enemy too close
        val tooClose = state.obstacles.any { kotlin.math.abs(it.x - e.x) < minGap(state) * 0.7f } ||
                state.enemies.any { kotlin.math.abs(it.x - e.x) < minGap(state) * 0.6f }
        if (!tooClose) state.enemies.add(e)
    }

    private fun updateArrows(state: GameState, dt: Float) {
        if (state.arrowFlashMs > 0f) state.arrowFlashMs = max(0f, state.arrowFlashMs - dt * 1000f)
        if (state.arrowCooldownMs > 0f) state.arrowCooldownMs = max(0f, state.arrowCooldownMs - dt * 1000f)
        val it = state.arrows.iterator()
        while (it.hasNext()) {
            val a = it.next()
            if (a.hit) {
                a.hitMs -= dt * 1000f
                if (a.hitMs <= 0f) it.remove()
                continue
            }
            a.y += a.vy * dt
            // hit enemies
            val eIt = state.enemies.iterator()
            var pierced = false
            while (eIt.hasNext()) {
                val e = eIt.next()
                if (!e.alive) continue
                if (a.x >= e.x && a.x <= e.x + e.w && a.y >= e.y && a.y <= e.y + e.h) {
                    e.alive = false
                    eIt.remove()
                    state.totalEnemiesKilled++
                    grantCoins(state, Balance.ENEMY_KILL_COIN)
                    updateAchievement(state, "monster_hunter", state.totalEnemiesKilled)
                    spawnHitBurst(state, e.x + e.w / 2f, e.y + e.h / 2f)
                    if (state.arrowPierces()) {
                        pierced = true
                        continue
                    } else {
                        a.hit = true; a.hitMs = 120f
                        break
                    }
                }
            }
            if (a.hit) continue
            // pierce can also destroy obstacles at level 5
            if (state.arrowPierces()) {
                val oIt = state.obstacles.iterator()
                while (oIt.hasNext()) {
                    val o = oIt.next()
                    if (a.x >= o.x && a.x <= o.x + o.width && a.y >= o.y && a.y <= o.y + o.height) {
                        oIt.remove()
                        spawnHitBurst(state, o.x + o.width / 2f, o.y + o.height / 2f)
                        a.hit = true; a.hitMs = 100f
                        break
                    }
                }
            }
            if (a.y > state.world.height + 50f) it.remove()
        }
    }

    fun useArrowSkill(state: GameState) {
        if (state.phase != GamePhase.RUNNING) return
        val skill = state.arrowSkill() ?: return
        if (!skill.learned) return
        if (state.arrowCooldownMs > 0f) return
        val targets = mutableListOf<Float>()
        for (e in state.enemies) if (e.alive && e.x < state.world.width && e.x + e.w > 0f) targets.add(e.x + e.w / 2f)
        // also target birds? "including birds if they hit" - use obstacle birds
        for (o in state.obstacles) if (o.type.name.startsWith("BIRD") && o.x < state.world.width && o.x + o.width > 0f) targets.add(o.x + o.width / 2f)
        if (targets.isEmpty()) return
        val count = state.arrowVolleyCount()
        state.arrowCooldownMs = state.arrowCooldownMax()
        state.arrowFlashMs = Balance.ARROW_FLASH_MS
        state.totalArrowsFired += count
        updateAchievement(state, "archer", state.totalArrowsFired)
        // spawn arrows across targets (spread)
        for (i in 0 until count) {
            val tx = targets[i % targets.size] + (Random.nextFloat() - 0.5f) * 60f
            state.arrows.add(ArrowShot(x = tx, y = -40f - i * 30f, vy = 1500f + Random.nextFloat() * 200f))
        }
        audio.powerUp(state.settings.soundEnabled)
        haptic(state)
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

    private fun updateTimedEffects(state: GameState, dt: Float) {
        if (state.invincibilityMs > 0f) {
            state.invincibilityMs = max(0f, state.invincibilityMs - dt * 1000f)
        }
        if (state.nitroMs > 0f) {
            state.nitroMs -= dt * 1000f
            if (state.nitroMs <= 0f) {
                state.nitroMs = 0f
                state.nitroEaseMs = Balance.NITRO_EASE_OUT_MS
            }
        } else if (state.nitroEaseMs > 0f) {
            state.nitroEaseMs = max(0f, state.nitroEaseMs - dt * 1000f)
        }
    }

    fun activateInvincibility(state: GameState) {
        if (state.phase != GamePhase.RUNNING) return
        if (state.invincibilityMs > 0f) return
        if (state.invincibilityCount <= 0) return
        state.invincibilityCount--
        state.invincibilityMs = Balance.INVINCIBILITY_DURATION_MS
        state.totalInvincibilityUses++
        updateAchievement(state, "unstoppable", state.totalInvincibilityUses)
        audio.powerUp(state.settings.soundEnabled)
        haptic(state)
    }

    private fun updateScore(state: GameState, dt: Float, speed: Float) {
        val dist = speed * dt / 10f
        state.distanceRun += dist
        // Carry the fractional part: truncating each frame loses all distance below ~600 speed at 60Hz.
        val accumulated = dist + state.distanceCarry
        val whole = accumulated.toInt()
        if (whole > 0) {
            state.totalDistance += whole
            state.distanceCarry = accumulated - whole
        } else {
            state.distanceCarry = accumulated
        }
        state.scoreAccum += speed * dt * 0.04f * state.scoreMultiplier()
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
            // missions / achievements
            updateMission(state, "run500", state.score)
            updateMission(state, "score1000", state.score)
            updateAchievement(state, "runner", state.score)
        }
        updateAchievement(state, "marathon", state.totalDistance)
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
        // Per-character hitbox (tight around the art, same fair gameplay rules for every character).
        val dRect = d.hitbox(state.currentCharacter())

        // coins
        val cit = state.coinsOnField.iterator()
        while (cit.hasNext()) {
            val c = cit.next()
            if (overlaps(dRect, c.hitbox())) {
                cit.remove()
                val gain = 1 // coin value
                val scaled = max(1, kotlin.math.round(gain * state.coinMultiplier()).toInt())
                grantCoins(state, scaled)
                addBookStudyProgress(state, scaled)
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
                if (state.invincibilityMs > 0f || state.nitroMs > 0f) {
                    // ram kill / nitro destroys obstacles
                    oit.remove()
                    state.flashMs = 120f
                    state.shakeMs = 120f
                    state.shakeMag = 4f
                    spawnHitBurst(state, o.x + o.width / 2f, o.y + o.height / 2f)
                    audio.hit(state.settings.soundEnabled)
                    continue
                }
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

        // enemies (nitro does NOT protect against enemies per spec)
        val eit = state.enemies.iterator()
        while (eit.hasNext()) {
            val e = eit.next()
            if (!e.alive) { eit.remove(); continue }
            if (overlaps(dRect, e.hitbox())) {
                if (state.invincibilityMs > 0f) {
                    eit.remove()
                    state.flashMs = 140f
                    state.shakeMs = 140f
                    state.shakeMag = 5f
                    spawnHitBurst(state, e.x + e.w / 2f, e.y + e.h / 2f)
                    state.totalEnemiesKilled++
                    grantCoins(state, Balance.ENEMY_KILL_COIN)
                    updateAchievement(state, "monster_hunter", state.totalEnemiesKilled)
                    audio.hit(state.settings.soundEnabled)
                    continue
                }
                if (state.hasPower(PowerUpType.SHIELD)) {
                    state.activePowers.removeAll { it.type == PowerUpType.SHIELD }
                    eit.remove()
                    state.flashMs = 200f
                    state.shakeMs = 200f
                    state.shakeMag = 6f
                    spawnHitBurst(state, e.x + e.w / 2f, e.y + e.h / 2f)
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
            PowerUpType.NITRO -> {
                state.nitroMs = Balance.NITRO_DURATION_MS
                state.nitroEaseMs = 0f
                state.totalNitroUses++
                updateAchievement(state, "speed_demon", state.totalNitroUses)
                showToast(state, "NITRO!")
            }
        }
    }

    private fun killDino(state: GameState) {
        state.phase = GamePhase.GAME_OVER
        state.dino.dead = true
        state.dino.ducking = false
        state.dino.height = DINO_H
        state.dino.width = DINO_W
        state.dino.y = state.groundTop() - state.dino.height
        state.shakeMs = 280f
        state.shakeMag = 10f
        state.flashMs = 180f
        spawnHitBurst(state, state.dino.x + state.dino.width / 2f, state.dino.y + state.dino.height / 2f)
        audio.hit(state.settings.soundEnabled)
        haptic(state)

        // update missions / achievements
        updateMission(state, "birds20", state.totalBirdsDodged)
        updateAchievement(state, "bird_dodger", state.totalBirdsDodged)
        updateAchievement(state, "collector", state.totalCoinsCollected)
        updateAchievement(state, "marathon", state.totalDistance)

        val diff = state.settings.difficulty
        val prevBest = state.bestByDifficulty[diff] ?: 0
        if (state.score > prevBest) {
            state.bestByDifficulty[diff] = state.score
        }
        val globalBest = state.bestByDifficulty.values.maxOrNull() ?: 0
        if (globalBest > state.highScore) state.highScore = globalBest
        studyBooksOnRunEnd(state)
        onSave(state)
    }

    private fun updateMission(state: GameState, id: String, value: Int) {
        val m = state.missions.find { it.id == id } ?: return
        if (m.completed) return
        if (value > m.progress) m.progress = value
        if (m.progress >= m.target) m.completed = true
    }

    private fun showToast(state: GameState, text: String, ms: Float = 2400f) {
        state.toastText = text
        state.toastMs = ms
    }

    /** Single path for all gameplay coin income so lifetime Collector stays in sync with the bank. */
    private fun grantCoins(state: GameState, amount: Int) {
        if (amount <= 0) return
        state.coinsBank += amount
        state.coinsRun += amount
        state.totalCoinsCollected += amount
        updateMission(state, "coins50", state.totalCoinsCollected)
        updateAchievement(state, "collector", state.totalCoinsCollected)
    }

    private fun announceAchievement(state: GameState, id: String, level: Int) {
        val def = state.achievementDef(id) ?: return
        val name = def.title.uppercase()
        val msg = if (level <= 1) "$name UNLOCKED" else "$name LV$level UNLOCKED"
        showToast(state, msg, 2600f)
    }

    private fun updateAchievement(state: GameState, id: String, value: Int) {
        val reached = AchievementLogic.updateProgress(state, id, value)
        if (reached > 0) announceAchievement(state, id, reached)
    }

    fun syncAchievements(state: GameState, silent: Boolean = false) {
        val announced = AchievementLogic.syncAll(state)
        if (!silent && announced.isNotEmpty()) {
            val (id, lvl) = announced.maxByOrNull { it.second } ?: return
            announceAchievement(state, id, lvl)
        }
    }

    fun claimAchievement(state: GameState, id: String) {
        val out = AchievementLogic.claim(state, id)
        if (!out.claimed) return
        state.uiTick++
        val total = out.reward + out.bonus
        val msg = when {
            out.bonus > 0 && out.allSetsComplete -> "+$total COINS  TITLE UNLOCKED"
            out.bonus > 0 -> "+$total COINS  SET BONUS!"
            else -> "+$out.reward COINS"
        }
        showToast(state, msg, if (out.bonus > 0) 2800f else 1800f)
        onSave(state)
    }

    fun buyInvincibility(state: GameState): Boolean {
        if (state.coinsBank >= Balance.INVINCIBILITY_PRICE) {
            state.coinsBank -= Balance.INVINCIBILITY_PRICE
            state.invincibilityCount++
            state.uiTick++
            onSave(state)
            return true
        }
        return false
    }

    fun ensureShopBooks(state: GameState) {
        if (state.shopBooks.isEmpty()) {
            state.shopBooks = generateShopBooks(System.currentTimeMillis())
        }
    }

    fun buyBook(state: GameState, offer: BookOffer): Boolean {
        if (state.coinsBank < offer.price) return false
        if (state.library.any { it.id == offer.id }) return false
        state.coinsBank -= offer.price
        state.library.add(
            OwnedBook(
                id = offer.id, name = offer.name, skillId = offer.skillId,
                requiredRuns = Balance.BOOK_STUDY_COINS, variant = offer.variant
            )
        )
        state.shopBooks.removeAll { it.id == offer.id }
        state.uiTick++
        onSave(state)
        return true
    }

    fun studyBooksOnRunEnd(state: GameState) {
        // refresh shop offers after each run
        state.shopBooks = generateShopBooks(System.currentTimeMillis())
        state.uiTick++
    }

    fun addBookStudyProgress(state: GameState, coinsEarned: Int) {
        if (coinsEarned <= 0) return
        var changed = false
        for (b in state.library) {
            if (b.studied) continue
            b.runsStudied = (b.runsStudied + coinsEarned).coerceAtMost(b.requiredRuns)
            if (b.runsStudied >= b.requiredRuns) {
                b.studied = true
                revealBook(state, b)
                changed = true
            }
        }
        if (changed) state.uiTick++
    }

    private fun revealBook(state: GameState, b: OwnedBook) {
        b.revealed = true
        val skill = state.arrowSkill()
        if (skill != null) {
            var mastered = false
            if (!skill.learned) {
                skill.learned = true
                skill.level = 1
                showToast(state, "LEARNED: ARROW FROM GOD!")
            } else if (skill.level < 5) {
                skill.level++
                showToast(state, "ARROW LEVEL ${skill.level}!")
            } else {
                val bonus = 120
                mastered = true
                grantCoins(state, bonus)
                showToast(state, "MASTERED! +$bonus COINS")
            }
            // v1.4 book-sprite reveal animation (sprite opens + glows, stays readable)
            state.revealVariant = b.variant
            state.revealLevel = skill.level
            state.revealMastered = mastered
            state.revealBookName = b.name
            state.revealMs = 2200f
            state.totalBooksStudied++
            state.totalSkillLevels = (state.arrowSkill()?.level ?: 0)
            updateAchievement(state, "scholar", state.totalBooksStudied)
            updateAchievement(state, "skill_master", state.totalSkillLevels)
        }
    }

    /** Buys (if needed) and equips a character. Cosmetic only: no effect on physics or hitbox rules. */
    fun buyOrEquipCharacter(state: GameState, spec: CharacterSpec): Boolean {
        if (state.ownedSkins.contains(spec.id)) {
            if (state.settings.selectedSkin != spec.id) {
                state.settings = state.settings.copy(selectedSkin = spec.id)
                state.uiTick++
                onSave(state)
            }
            return true
        }
        if (state.coinsBank < spec.price) return false
        state.coinsBank -= spec.price
        state.ownedSkins.add(spec.id)
        state.settings = state.settings.copy(selectedSkin = spec.id)
        state.uiTick++
        updateAchievement(state, "collector_chars", state.ownedSkins.size)
        haptic(state)
        onSave(state)
        return true
    }

    /** Legacy entry point kept for old callers; routes through the character flow. */
    fun buySkin(state: GameState, skin: SkinDef): Boolean =
        buyOrEquipCharacter(state, CharacterCatalog.byId(skin.id))

    private fun overlaps(a: androidx.compose.ui.geometry.Rect, b: androidx.compose.ui.geometry.Rect): Boolean {
        return a.left < b.right && a.right > b.left && a.top < b.bottom && a.bottom > b.top
    }
}

fun powerColor(type: PowerUpType): Long = when (type) {
    PowerUpType.SHIELD -> 0xFF64B5F6
    PowerUpType.SLOW_MO -> 0xFFBA68C8
    PowerUpType.DOUBLE_JUMP -> 0xFF81C784
    PowerUpType.MAGNET -> 0xFFFFD54F
    PowerUpType.NITRO -> 0xFFFF7043
}

fun powerLabel(type: PowerUpType): String = when (type) {
    PowerUpType.SHIELD -> "SHIELD"
    PowerUpType.SLOW_MO -> "SLOW"
    PowerUpType.DOUBLE_JUMP -> "2x JUMP"
    PowerUpType.MAGNET -> "MAGNET"
    PowerUpType.NITRO -> "NITRO"
}
