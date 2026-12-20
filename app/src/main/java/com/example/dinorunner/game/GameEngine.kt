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
            state.totalJumps++
            updateBookUnlockProgress(state)
            spawnDust(state, d.x + d.width * 0.4f, state.groundTop(), 5)
            LatencyProbe.onApplied("JUMP")
            audio.jump(state.settings.soundEnabled)
            haptic(state)
        } else if (!d.onGround && state.hasPower(PowerUpType.DOUBLE_JUMP) && !extraJumpUsed) {
            d.vy = JUMP_VELOCITY * 0.92f
            d.jumpHeld = true
            d.jumpHoldMs = 0f
            extraJumpUsed = true
            state.totalJumps++
            updateBookUnlockProgress(state)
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
        if (state.phase != GamePhase.RUNNING) {
            // still update particles/fx/shake fade for polish on game over / panels
            updateParticles(state, dtSec)
            updateSpellFx(state, dtSec)
            if (state.castSlowMoMs > 0f) state.castSlowMoMs = max(0f, state.castSlowMoMs - dtSec * 1000f)
            if (state.shakeMs > 0f) state.shakeMs -= dtSec * 1000f
            if (state.flashMs > 0f) state.flashMs -= dtSec * 1000f
            if (state.milestoneBlinkMs > 0f) state.milestoneBlinkMs -= dtSec * 1000f
            if (state.toastMs > 0f) state.toastMs -= dtSec * 1000f
            updateDayNight(state, dtSec)
            return
        }

        val ms = dtSec * 1000f
        state.runMs += ms
        if (state.spellCooldownMs > 0f) state.spellCooldownMs = max(0f, state.spellCooldownMs - ms)
        // Tick cast slow-mo first so the slowdown starts on the frame the book is opened.
        if (state.castSlowMoMs > 0f) state.castSlowMoMs = max(0f, state.castSlowMoMs - ms)

        val speed = state.speed * state.speedMultiplier()
        updateDino(state, dtSec)
        updateWorldScroll(state, dtSec, speed)
        updateSpawns(state, dtSec, speed)
        updateObstacles(state, dtSec, speed)
        updateEnemies(state, dtSec, speed)
        updateArrows(state, dtSec)
        updateCoins(state, dtSec, speed)
        updatePowerUps(state, dtSec, speed)
        updateDiamonds(state, dtSec, speed)
        updateThunder(state, dtSec)
        updateSpellFx(state, dtSec)
        updateParticles(state, dtSec)
        updateActivePowers(state, dtSec)
        updateTimedEffects(state, dtSec)
        updateScore(state, dtSec, speed)
        updateDayNight(state, dtSec)
        checkCollisions(state)

        if (state.shakeMs > 0f) state.shakeMs -= ms
        if (state.flashMs > 0f) state.flashMs -= ms
        if (state.milestoneBlinkMs > 0f) state.milestoneBlinkMs -= ms
        if (state.toastMs > 0f) state.toastMs -= ms
    }

    private fun updateDino(state: GameState, dt: Float) {
        val d = state.dino
        val groundTop = state.groundTop()

        // Gravity Float spell: hover above the course; collisions are skipped while floating.
        if (state.floatMs > 0f) {
            val hoverY = groundTop - DINO_H - Balance.FLOAT_HOVER_PX
            d.vy = 0f
            d.jumpHeld = false
            d.jumpHoldMs = 0f
            d.ducking = false
            d.height = DINO_H
            d.width = DINO_W
            d.onGround = false
            if (d.y > hoverY) d.y = max(hoverY, d.y - 560f * dt) else d.y = hoverY
            advanceRunLeg(state, d, dt)
            return
        }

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
        if (d.onGround && !d.dead) advanceRunLeg(state, d, dt)
    }

    private fun advanceRunLeg(state: GameState, d: Dino, dt: Float) {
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
        state.diamondCooldown -= dt * 1000f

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

        if (state.diamondCooldown <= 0f) {
            spawnDiamond(state)
            state.diamondCooldown = Balance.DIAMOND_SPAWN_MIN_MS +
                Random.nextFloat() * (Balance.DIAMOND_SPAWN_MAX_MS - Balance.DIAMOND_SPAWN_MIN_MS)
        }
    }

    private fun spawnDiamond(state: GameState) {
        val ground = state.groundTop()
        val x = state.world.width + 70f
        val y = ground - 96f - Random.nextFloat() * 96f
        state.diamondsOnField.add(DiamondItem(x, y))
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
        val roll = Random.nextFloat()
        val type = when {
            roll < 0.20f -> PowerUpType.SHIELD
            roll < 0.38f -> PowerUpType.SLOW_MO
            roll < 0.56f -> PowerUpType.DOUBLE_JUMP
            roll < 0.74f -> PowerUpType.MAGNET
            roll < 0.87f -> PowerUpType.NITRO
            else -> PowerUpType.COIN_X2
        }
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
        val magnet = state.hasPower(PowerUpType.MAGNET) || state.floatMs > 0f
        val magnetRadius = if (state.floatMs > 0f) Balance.FLOAT_MAGNET_RADIUS else 260f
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
                if (dist < magnetRadius) {
                    c.x += dx / dist * 560f * dt
                    c.y += dy / dist * 560f * dt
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

    private fun updateDiamonds(state: GameState, dt: Float, speed: Float) {
        val it = state.diamondsOnField.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.x -= speed * dt
            d.bob += dt * 3.2f
            if (d.x < -60f) it.remove()
        }
    }

    private fun updateEnemies(state: GameState, dt: Float, speed: Float) {
        // spawn
        state.enemySpawnCooldown -= dt * 1000f
        if (state.enemyBlockMs > 0f) {
            // Rune Laser: no enemy may spawn while the block field is active.
            state.enemyBlockMs = max(0f, state.enemyBlockMs - dt * 1000f)
            state.enemySpawnCooldown = max(state.enemySpawnCooldown, 400f)
            state.enemyWarnMs = 0f
            state.enemyWarnType = null
        } else if (state.enemySpawnCooldown <= 0f && state.score >= Balance.RAPTOR_SCORE) {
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
            var stopped = false
            val eIt = state.enemies.iterator()
            while (eIt.hasNext()) {
                val e = eIt.next()
                if (!e.alive) continue
                if (a.x >= e.x && a.x <= e.x + e.w && a.y >= e.y && a.y <= e.y + e.h) {
                    e.alive = false
                    eIt.remove()
                    rewardEnemyKill(state, e)
                    if (a.pierce) continue
                    a.hit = true
                    a.hitMs = 150f
                    stopped = true
                    break
                }
            }
            if (stopped || a.hit) continue
            // max-level arrows pierce straight through obstacles too
            if (a.pierce) {
                val oIt = state.obstacles.iterator()
                while (oIt.hasNext()) {
                    val o = oIt.next()
                    if (a.x >= o.x && a.x <= o.x + o.width && a.y >= o.y && a.y <= o.y + o.height) {
                        oIt.remove()
                        spawnHitBurst(state, o.x + o.width / 2f, o.y + o.height / 2f)
                    }
                }
            }
            if (a.y > state.world.height + 50f) it.remove()
        }
    }

    /** Rewards an enemy kill from any source (arrow, spell, ram, invincibility). */
    private fun rewardEnemyKill(state: GameState, e: Enemy) {
        state.totalEnemiesKilled++
        if (e.type == EnemyType.BONE_BAT || e.type == EnemyType.SKY_HAWK) {
            state.totalBirdsHit++
        }
        grantCoins(state, Balance.ENEMY_KILL_COIN)
        updateAchievement(state, "monster_hunter", state.totalEnemiesKilled)
        updateBookUnlockProgress(state)
        spawnHitBurst(state, e.x + e.w / 2f, e.y + e.h / 2f)
    }

    /** Casts the equipped spell book if it is learned and off cooldown. */
    fun castSelectedSpell(state: GameState) {
        if (state.phase != GamePhase.RUNNING) return
        val book = state.selectedBook() ?: return
        if (state.spellCooldownMs > 0f) return
        val def = SpellCatalog.forVariant(book.variant)
        val lvl = state.bookLevel(book)

        // Every cast opens the book in a brief slow-motion beat with a banner overlay.
        state.spellCooldownMs = SpellCatalog.cooldownMs(book.variant, lvl)
        state.castSlowMoMs = Balance.CAST_SLOWMO_MS
        state.castMs = Balance.CAST_BANNER_MS
        state.castVariant = book.variant
        state.castName = def.name
        state.spellFlashMs = Balance.CAST_FLASH_MS
        state.spellFlashColor = def.color
        when (book.variant) {
            0 -> castMeteorStorm(state, lvl)
            1 -> castChainThunder(state, lvl)
            2 -> castRuneLaser(state, lvl)
            3 -> castGravityFloat(state, lvl)
            4 -> castArrowStorm(state, lvl)
            else -> castTidalNova(state, lvl)
        }
        state.totalSpellsCast++
        updateAchievement(state, "spellcaster", state.totalSpellsCast)
        audio.powerUp(state.settings.soundEnabled)
        haptic(state)
    }

    /** Obstacles + enemies currently on screen ahead of the player, sorted left to right. */
    private fun frontTargets(state: GameState): List<Float> {
        val out = mutableListOf<Float>()
        val left = state.dino.x + state.dino.width * 0.5f
        val right = (if (state.world.width > 0f) state.world.width else 1200f) + 60f
        for (e in state.enemies) if (e.alive && e.x + e.w >= left && e.x <= right) out.add(e.x + e.w / 2f)
        for (o in state.obstacles) if (o.x + o.width >= left && o.x <= right) out.add(o.x + o.width / 2f)
        out.sort()
        return out
    }

    private fun fallbackX(state: GameState, index: Int, count: Int): Float {
        val w = if (state.world.width > 0f) state.world.width else 1200f
        val start = (state.dino.x + state.dino.width + 120f).coerceAtMost(w - 40f)
        val usable = (w - 48f - start).coerceAtLeast(60f)
        return start + usable * (index + 1f) / (count + 1f)
    }

    private fun targetYFor(state: GameState, x: Float): Float {
        state.enemies.firstOrNull { abs((it.x + it.w / 2f) - x) < 28f }?.let { return it.y + it.h / 2f }
        state.obstacles.firstOrNull { abs((it.x + it.width / 2f) - x) < 30f }?.let { return it.y + it.height / 2f }
        return state.groundTop() - 64f
    }

    // ---- Red Tome: METEOR STORM
    private fun castMeteorStorm(state: GameState, lvl: Int) {
        val count = SpellCatalog.meteorCount(lvl)
        val targets = frontTargets(state)
        val ground = state.groundTop()
        for (i in 0 until count) {
            val x = if (i < targets.size) targets[i] else fallbackX(state, i, count)
            state.meteors.add(
                MeteorFx(
                    x = x, groundY = ground,
                    delayMs = 70f * i, fallMs = Balance.METEOR_FALL_MS
                )
            )
        }
    }

    private fun meteorImpact(state: GameState, x: Float) {
        val radius = Balance.METEOR_RADIUS
        val oIt = state.obstacles.iterator()
        while (oIt.hasNext()) {
            val o = oIt.next()
            val ox = o.x + o.width / 2f
            if (abs(ox - x) <= radius + o.width * 0.35f) {
                oIt.remove()
                spawnHitBurst(state, ox, o.y + o.height / 2f)
            }
        }
        val eIt = state.enemies.iterator()
        while (eIt.hasNext()) {
            val e = eIt.next()
            val ex = e.x + e.w / 2f
            if (abs(ex - x) <= radius + e.w * 0.35f) {
                eIt.remove()
                rewardEnemyKill(state, e)
            }
        }
        spawnHitBurst(state, x, state.groundTop() - 22f)
        state.shakeMs = max(state.shakeMs, 150f)
        state.shakeMag = max(state.shakeMag, 5f)
    }

    // ---- Purple Spellbook: CHAIN THUNDER
    private fun castChainThunder(state: GameState, lvl: Int) {
        val count = SpellCatalog.thunderCount(lvl)
        val targets = frontTargets(state)
        for (i in 0 until count) {
            val x = if (i < targets.size) targets[i] else fallbackX(state, i, count)
            state.lightnings.add(
                LightningFx(
                    x = x, targetY = targetYFor(state, x),
                    delayMs = 60f * i, strikeMs = Balance.Thunder.STRIKE_MS,
                    seed = (i + 1) * 37 + Random.nextInt(23)
                )
            )
        }
    }

    private fun thunderImpact(state: GameState, x: Float) {
        val radius = Balance.THUNDER_RADIUS
        val oIt = state.obstacles.iterator()
        while (oIt.hasNext()) {
            val o = oIt.next()
            val ox = o.x + o.width / 2f
            if (abs(ox - x) <= radius + o.width * 0.25f) {
                oIt.remove()
                spawnHitBurst(state, ox, o.y + o.height / 2f)
            }
        }
        val eIt = state.enemies.iterator()
        while (eIt.hasNext()) {
            val e = eIt.next()
            val ex = e.x + e.w / 2f
            if (abs(ex - x) <= radius + e.w * 0.25f) {
                eIt.remove()
                rewardEnemyKill(state, e)
            }
        }
        state.shakeMs = max(state.shakeMs, 110f)
        state.shakeMag = max(state.shakeMag, 4f)
    }

    // ---- Rune Book: RUNE LASER
    private fun castRuneLaser(state: GameState, lvl: Int) {
        val d = state.dino
        val frontX = d.x + d.width * 0.55f
        val oIt = state.obstacles.iterator()
        while (oIt.hasNext()) {
            val o = oIt.next()
            if (o.x + o.width >= frontX) {
                oIt.remove()
                spawnHitBurst(state, o.x + o.width / 2f, o.y + o.height / 2f)
            }
        }
        val eIt = state.enemies.iterator()
        while (eIt.hasNext()) {
            val e = eIt.next()
            if (e.x + e.w >= frontX) {
                eIt.remove()
                rewardEnemyKill(state, e)
            }
        }
        state.laserMs = Balance.LASER_BEAM_MS
        state.enemyBlockMs = SpellCatalog.laserBlockMs(lvl)
        state.enemyWarnMs = 0f
        state.enemyWarnType = null
        // Push the next spawn past the no-enemy window.
        state.enemySpawnCooldown = max(state.enemySpawnCooldown, state.enemyBlockMs + 450f)
        state.shakeMs = max(state.shakeMs, 150f)
        state.shakeMag = max(state.shakeMag, 5f)
    }

    // ---- Starfield Atlas: GRAVITY FLOAT
    private fun castGravityFloat(state: GameState, lvl: Int) {
        state.floatMs = SpellCatalog.floatDurationMs(lvl)
        state.dino.ducking = false
        spawnSparkle(state, state.dino.x + state.dino.width / 2f, state.dino.y + state.dino.height / 2f, 0xFF7FE7FF)
    }

    // ---- Emerald Grimoire: ARROW STORM (legacy Arrow From God)
    private fun castArrowStorm(state: GameState, lvl: Int) {
        val count = SpellCatalog.arrowVolley(lvl)
        val targets = mutableListOf<Float>()
        val left = state.dino.x + state.dino.width * 0.5f
        val right = (if (state.world.width > 0f) state.world.width else 1200f) + 60f
        for (e in state.enemies) if (e.alive && e.x + e.w >= left && e.x <= right) targets.add(e.x + e.w / 2f)
        for (o in state.obstacles) if (o.type.name.startsWith("BIRD") && o.x + o.width >= left && o.x <= right) targets.add(o.x + o.width / 2f)
        targets.sort()
        state.totalArrowsFired += count
        updateAchievement(state, "archer", state.totalArrowsFired)
        val pierce = lvl >= 5
        for (i in 0 until count) {
            // Always fires a visible volley, even with an empty screen: misses land ahead.
            val tx = if (targets.isNotEmpty()) {
                targets[i % targets.size] + (Random.nextFloat() - 0.5f) * 48f
            } else {
                fallbackX(state, i, count) + (Random.nextFloat() - 0.5f) * 36f
            }
            state.arrows.add(
                ArrowShot(
                    x = tx, y = -40f - i * 28f,
                    vy = 1500f + Random.nextFloat() * 200f,
                    pierce = pierce
                )
            )
        }
    }

    // ---- Azure Codex: TIDAL NOVA
    private fun castTidalNova(state: GameState, lvl: Int) {
        val d = state.dino
        val cx = d.x + d.width / 2f
        val cy = d.y + d.height / 2f
        val radius = SpellCatalog.novaRadius(lvl)
        state.shockwaves.add(ShockwaveFx(cx, cy, Balance.NOVA_SHOCK_MS, Balance.NOVA_SHOCK_MS, radius))
        val oIt = state.obstacles.iterator()
        while (oIt.hasNext()) {
            val o = oIt.next()
            val ox = o.x + o.width / 2f
            val oy = o.y + o.height / 2f
            val dx = ox - cx
            val dy = oy - cy
            if (dx * dx + dy * dy <= (radius + o.width * 0.3f) * (radius + o.width * 0.3f)) {
                oIt.remove()
                spawnHitBurst(state, ox, oy)
            }
        }
        val eIt = state.enemies.iterator()
        while (eIt.hasNext()) {
            val e = eIt.next()
            val dx = (e.x + e.w / 2f) - cx
            val dy = (e.y + e.h / 2f) - cy
            val reach = radius + e.w * 0.3f
            if (dx * dx + dy * dy <= reach * reach) {
                eIt.remove()
                rewardEnemyKill(state, e)
            }
        }
        if (!state.hasPower(PowerUpType.SHIELD)) state.activePowers.add(ActivePower(PowerUpType.SHIELD, -1f))
        state.shakeMs = max(state.shakeMs, 170f)
        state.shakeMag = max(state.shakeMag, 6f)
    }

    /** Advances spell visuals, cast banner/timers and delayed impacts (meteor/thunder). */
    private fun updateSpellFx(state: GameState, dt: Float) {
        val ms = dt * 1000f
        if (state.castMs > 0f) state.castMs = max(0f, state.castMs - ms)
        if (state.spellFlashMs > 0f) state.spellFlashMs = max(0f, state.spellFlashMs - ms)
        if (state.laserMs > 0f) state.laserMs = max(0f, state.laserMs - ms)
        if (state.floatMs > 0f) state.floatMs = max(0f, state.floatMs - ms)
        val active = state.phase == GamePhase.RUNNING

        val mit = state.meteors.iterator()
        while (mit.hasNext()) {
            val m = mit.next()
            if (m.delayMs > 0f) { m.delayMs -= ms; continue }
            if (!m.impacted) {
                m.fallMs -= ms
                if (m.fallMs <= 0f) {
                    m.impacted = true
                    m.lifeMs = 300f
                    if (active) meteorImpact(state, m.x)
                }
            } else {
                m.lifeMs -= ms
                if (m.lifeMs <= 0f) mit.remove()
            }
        }

        val lit = state.lightnings.iterator()
        while (lit.hasNext()) {
            val l = lit.next()
            if (l.delayMs > 0f) { l.delayMs -= ms; continue }
            if (!l.impacted) {
                l.strikeMs -= ms
                if (l.strikeMs <= 0f) {
                    l.impacted = true
                    l.fadeMs = 200f
                    if (active) thunderImpact(state, l.x)
                }
            } else {
                l.fadeMs -= ms
                if (l.fadeMs <= 0f) lit.remove()
            }
        }

        val sit = state.shockwaves.iterator()
        while (sit.hasNext()) {
            val s = sit.next()
            s.lifeMs -= ms
            if (s.lifeMs <= 0f) sit.remove()
        }
    }

    private fun updateThunder(state: GameState, dt: Float) {
        val ms = dt * 1000f
        // fade scorch marks (always, so they don't linger across mode/session changes)
        val sit = state.thunderScorches.iterator()
        while (sit.hasNext()) {
            val sc = sit.next()
            sc.lifeMs -= ms
            if (sc.lifeMs <= 0f) sit.remove()
        }

        if (state.settings.difficulty != Balance.Difficulty.INSANE) {
            state.thunders.clear()
            state.thunderScorches.clear()
            state.thunderQueued.clear()
            state.thunderCooldownMs = 2500f
            state.thunderFlashMs = 0f
            state.thunderDark = 0f
            return
        }
        if (state.thunderFlashMs > 0f) state.thunderFlashMs = max(0f, state.thunderFlashMs - ms)

        // pressure-based interval (shorter as score/speed rise)
        val pressure = (state.score / Balance.Thunder.PRESSURE_SCORE_DIV) + (state.speed / Balance.Thunder.PRESSURE_SPEED_DIV)
        val baseMin = (Balance.Thunder.BASE_INTERVAL_MIN_MS - pressure * 350f).coerceAtLeast(Balance.Thunder.MIN_INTERVAL_MS)
        val baseMax = (Balance.Thunder.BASE_INTERVAL_MAX_MS - pressure * 450f).coerceAtLeast(baseMin + 600f)
        state.thunderDark = ((pressure / 6f).coerceIn(0f, 1f) * Balance.Thunder.DARKEN_MAX)

        state.thunderCooldownMs -= ms
        if (state.thunderCooldownMs <= 0f && state.thunderQueued.isEmpty() && state.thunders.none { it.warnMs > 0f }) {
            scheduleThunderPattern(state, baseMin, baseMax)
        }
        // release queued follow-up strikes
        if (state.thunderQueued.isNotEmpty()) {
            val next = state.thunderQueued[0] - ms
            if (next <= 0f) {
                state.thunderQueued.removeAt(0)
                spawnThunderStrike(state)
            } else {
                state.thunderQueued[0] = next
            }
        }

        val it = state.thunders.iterator()
        while (it.hasNext()) {
            val t = it.next()
            if (t.warnMs > 0f) {
                if (!t.rumbled) {
                    t.rumbled = true
                    audio.thunderRumble(state.settings.soundEnabled)
                }
                t.warnMs -= ms
                continue
            }
            if (t.strikeMs > 0f) {
                val before = t.strikeMs
                t.strikeMs -= ms
                if (!t.struck) {
                    t.struck = true
                    onThunderImpact(state, t.x)
                }
                // strike active frames
                if (t.strikeMs <= 0f) {
                    // enter aftermath scorch (fades out)
                    state.thunderScorches.add(ThunderScorch(t.x, Balance.Thunder.SCORCH_FADE_MS, Balance.Thunder.SCORCH_FADE_MS))
                }
                continue
            }
            t.afterglowMs -= ms
            if (t.afterglowMs <= 0f) it.remove()
        }
    }

    private fun scheduleThunderPattern(state: GameState, baseMin: Float, baseMax: Float) {
        val rng = state.thunderRng
        val roll = rng.nextFloat()
        val gap = baseMin + rng.nextFloat() * (baseMax - baseMin)
        when {
            roll < Balance.Thunder.BURST_CHANCE -> {
                val count = Balance.Thunder.BURST_COUNT_MIN + rng.nextInt(Balance.Thunder.BURST_COUNT_MAX - Balance.Thunder.BURST_COUNT_MIN + 1)
                spawnThunderStrike(state)
                for (i in 1 until count) state.thunderQueued.add(Balance.Thunder.BURST_GAP_MS * i)
                state.thunderCooldownMs = gap + Balance.Thunder.BURST_COOLDOWN_EXTRA_MS
            }
            roll < Balance.Thunder.BURST_CHANCE + Balance.Thunder.DOUBLE_CHANCE -> {
                spawnThunderStrike(state)
                state.thunderQueued.add(Balance.Thunder.DOUBLE_GAP_MS)
                state.thunderCooldownMs = gap
            }
            else -> {
                spawnThunderStrike(state)
                state.thunderCooldownMs = gap
            }
        }
        // enforce minimum gap from now to next possible impact (warn + min gap)
        state.thunderCooldownMs = max(state.thunderCooldownMs, Balance.Thunder.MIN_GAP_MS)
    }

    private fun spawnThunderStrike(state: GameState) {
        val rng = state.thunderRng
        val w = if (state.world.width > 0f) state.world.width else 1200f
        val d = state.dino
        val ahead = Balance.Thunder.AIM_AHEAD_MIN_PX + rng.nextFloat() * (Balance.Thunder.AIM_AHEAD_MAX_PX - Balance.Thunder.AIM_AHEAD_MIN_PX)
        val offset = (rng.nextFloat() * 2f - 1f) * Balance.Thunder.AIM_RANDOM_PX
        // Aim slightly ahead of dino (screen space). Clamp to screen.
        var x = d.x + d.width / 2f + ahead + offset
        val minX = w * 0.12f
        val maxX = w * 0.92f
        x = x.coerceIn(minX, maxX)
        // ensure not overlapping an already-queued/warning strike too closely
        val tooClose = state.thunders.any { abs(it.x - x) < Balance.Thunder.BOLT_WIDTH * 1.6f && (it.warnMs > 0f || it.strikeMs > 0f) }
        if (tooClose) x = (x + w * 0.25f).let { if (it > maxX) it - w * 0.5f else it }.coerceIn(minX, maxX)
        state.thunders.add(ThunderStrike(x = x, warnMs = Balance.Thunder.WARN_MS))
    }

    private fun onThunderImpact(state: GameState, x: Float) {
        // sound + flash + shake
        audio.thunderCrack(state.settings.soundEnabled)
        state.thunderFlashMs = Balance.Thunder.FLASH_MS
        state.flashMs = max(state.flashMs, 90f)
        state.shakeMs = max(state.shakeMs, Balance.Thunder.SHAKE_MS)
        state.shakeMag = max(state.shakeMag, Balance.Thunder.SHAKE_MAG)
        spawnHitBurst(state, x, state.groundTop() - 16f)

        // destroy enemies inside zone
        val eIt = state.enemies.iterator()
        while (eIt.hasNext()) {
            val e = eIt.next()
            val ex = e.x + e.w / 2f
            if (abs(ex - x) <= Balance.Thunder.BOLT_WIDTH * 0.8f + e.w * 0.3f) {
                eIt.remove()
                rewardEnemyKill(state, e)
            }
        }

        // kill dino if in zone (ground-impact lethal zone; jumping avoids it)
        val d = state.dino
        val boltRect = androidx.compose.ui.geometry.Rect(
            x - Balance.Thunder.BOLT_WIDTH / 2f,
            state.groundTop() - Balance.Thunder.GROUND_KILL_HEIGHT,
            x + Balance.Thunder.BOLT_WIDTH / 2f,
            state.groundTop()
        )
        val dRect = d.hitbox(state.currentCharacter())
        if (overlaps(dRect, boltRect) && state.invincibilityMs <= 0f && state.floatMs <= 0f) {
            if (state.hasPower(PowerUpType.SHIELD)) {
                state.activePowers.removeAll { p -> p.type == PowerUpType.SHIELD }
                state.flashMs = 180f
                audio.hit(state.settings.soundEnabled)
                // survived (shield)
                state.totalThunderSurvivedInsane++
                updateBookUnlockProgress(state)
            } else {
                state.totalThunderDeaths++
                updateBookUnlockProgress(state)
                killDino(state)
            }
        } else {
            // strike happened but player was not in lethal zone / was invincible
            state.totalThunderSurvivedInsane++
            updateBookUnlockProgress(state)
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
        if (state.invincibilityUsedThisRun >= Balance.INVINCIBILITY_MAX_PER_RUN) {
            showToast(state, "INVINCIBILITY USED", 1400f)
            return
        }
        state.invincibilityCount--
        state.invincibilityMs = Balance.INVINCIBILITY_DURATION_MS
        state.invincibilityUsedThisRun++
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
        val wasNight = state.targetNight > 0.5f
        state.targetNight = if (cycle >= DAY_NIGHT_PERIOD) 1f else 0f
        if (!wasNight && state.targetNight > 0.5f) {
            state.totalNightCycles++
            updateAchievement(state, "night_owl", state.totalNightCycles)
        }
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
                spawnSparkle(state, c.x, c.y, 0xFFFFD54F)
                audio.coin(state.settings.soundEnabled)
            }
        }

        // rare diamonds (spell upgrade currency), collected the same way as coins
        val dit = state.diamondsOnField.iterator()
        while (dit.hasNext()) {
            val dm = dit.next()
            if (overlaps(dRect, dm.hitbox())) {
                dit.remove()
                state.diamonds++
                state.totalDiamondsCollected++
                state.uiTick++
                updateAchievement(state, "diamond_hunter", state.totalDiamondsCollected)
                updateBookUnlockProgress(state)
                spawnSparkle(state, dm.x, dm.y, 0xFF80DEEA)
                audio.coin(state.settings.soundEnabled)
                haptic(state)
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

        // obstacles (Gravity Float passes harmlessly above the course)
        if (state.floatMs <= 0f) {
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
        }

        // enemies (nitro does NOT protect against enemies per spec; float glides over them)
        if (state.floatMs > 0f) return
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
                    if (e.type == EnemyType.BONE_BAT || e.type == EnemyType.SKY_HAWK) state.totalBirdsHit++
                    grantCoins(state, Balance.ENEMY_KILL_COIN)
                    updateAchievement(state, "monster_hunter", state.totalEnemiesKilled)
                    updateBookUnlockProgress(state)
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
                    if (e.type == EnemyType.RAPTOR) {
                        state.totalGroundAnimalDeaths++
                        updateBookUnlockProgress(state)
                    }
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
            PowerUpType.COIN_X2 -> {
                // refresh timer, no stacking
                state.activePowers.removeAll { it.type == PowerUpType.COIN_X2 }
                state.activePowers.add(ActivePower(PowerUpType.COIN_X2, Balance.COIN_MULT_DURATION_MS))
                showToast(state, "COINS x2!")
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
        if (state.score < 100) {
            state.totalUnluckyDeaths++
            updateAchievement(state, "unlucky", state.totalUnluckyDeaths)
        }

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
        val safe = if (text.contains("ClaimOutcome") || text.contains("outcome=")) return else text
        state.toastText = safe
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
        val def = state.achievementDef(id)
        val name = def?.title?.uppercase() ?: "REWARD"
        val msg = when {
            out.bonus > 0 && out.allSetsComplete -> "CLAIMED: $name +$total  TITLE!"
            out.bonus > 0 -> "CLAIMED: $name +$total"
            else -> "CLAIMED: $name +$out.reward"
        }
        showToast(state, msg, 1800f)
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

    /** Buys a spell book: makes you own it (sealed). Unlock happens after meeting the goal. */
    fun buyBook(state: GameState, offer: BookOffer): Boolean {
        if (state.coinsBank < offer.price) return false
        if (state.library.any { it.id == offer.id || it.variant == offer.variant }) return false
        state.coinsBank -= offer.price
        val def = SpellCatalog.forVariant(offer.variant)
        val rule = Balance.BookEconomy.ruleFor(offer.variant)
        val base = bookUnlockCounter(state, rule.unlockType)
        val newBook = OwnedBook(
            id = offer.id, name = offer.name, skillId = def.skillId,
            runsStudied = Balance.BOOK_STUDY_COINS,
            requiredRuns = Balance.BOOK_STUDY_COINS,
            studied = true, revealed = true,
            variant = offer.variant,
            unlocked = false,
            unlockProgressBase = base,
            unlockNotified = false
        )
        state.library = (state.library + newBook).toMutableList()
        state.shopBooks = state.shopBooks.filter { it.id != offer.id }.toMutableList()
        showToast(state, "BOUGHT: ${def.name} (SEALED)", 1800f)
        syncBookProgress(state)
        state.uiTick++
        onSave(state)
        return true
    }

    /** Equips an owned spell book for the next run (loadout selection, outside a run only). */
    fun equipBook(state: GameState, bookId: String): Boolean {
        if (state.phase == GamePhase.RUNNING || state.phase == GamePhase.PAUSED) return false
        val b = state.library.find { it.id == bookId } ?: return false
        if (!b.unlocked) { showToast(state, "BOOK IS SEALED", 1400f); return false }
        if (state.selectedBookId == b.id) return false
        state.selectedBookId = b.id
        state.spellCooldownMs = 0f
        state.uiTick++
        onSave(state)
        return true
    }

    /** Upgrades an owned spell book one level using rare diamonds (L1..L5). */
    fun upgradeBook(state: GameState, bookId: String): Boolean {
        val b = state.library.find { it.id == bookId } ?: return false
        if (!b.unlocked) { showToast(state, "UNLOCK BOOK FIRST", 1400f); return false }
        val def = SpellCatalog.forVariant(b.variant)
        val sk = state.skills.firstOrNull { it.id == def.skillId } ?: return false
        if (!sk.learned) return false
        val lvl = sk.level.coerceIn(1, SpellCatalog.MAX_LEVEL)
        val cost = SpellCatalog.upgradeCost(lvl)
        if (cost <= 0 || state.diamonds < cost) return false
        state.diamonds -= cost
        val upgraded = sk.copy(level = (lvl + 1).coerceAtMost(SpellCatalog.MAX_LEVEL))
        state.skills = state.skills.map { if (it.id == sk.id) upgraded else it }.toMutableList()
        state.library = state.library.map { if (it.id == b.id) b.copy(studied = true, revealed = true) else it }.toMutableList()
        showToast(state, "UPGRADED: ${def.name} LV ${upgraded.level}", 1800f)
        syncBookProgress(state)
        state.uiTick++
        onSave(state)
        return true
    }

    private fun bookUnlockCounter(state: GameState, type: Balance.BookEconomy.UnlockType): Int = when (type) {
        Balance.BookEconomy.UnlockType.THUNDER_DEATHS -> state.totalThunderDeaths
        Balance.BookEconomy.UnlockType.THUNDER_SURVIVES -> state.totalThunderSurvivedInsane
        Balance.BookEconomy.UnlockType.BIRDS_HIT -> state.totalBirdsHit
        Balance.BookEconomy.UnlockType.JUMPS -> state.totalJumps
        Balance.BookEconomy.UnlockType.GROUND_ANIMAL_DEATHS -> state.totalGroundAnimalDeaths
        Balance.BookEconomy.UnlockType.DIAMONDS_COLLECTED -> state.totalDiamondsCollected
    }

    private fun updateBookUnlockProgress(state: GameState) {
        for (i in state.library.indices) {
            val b = state.library[i]
            if (b.unlocked) continue
            val rule = Balance.BookEconomy.ruleFor(b.variant)
            val progress = (bookUnlockCounter(state, rule.unlockType) - b.unlockProgressBase).coerceAtLeast(0)
            if (progress >= rule.unlockGoal) {
                b.unlocked = true
                b.unlockNotified = false
                val def = SpellCatalog.forVariant(b.variant)
                val sk = state.skills.firstOrNull { it.id == def.skillId }
                if (sk != null) {
                    sk.learned = true
                    if (sk.level <= 0) sk.level = 1
                } else {
                    state.skills.add(SkillState(def.skillId, learned = true, level = 1))
                }
                if (state.selectedBookId == null) state.selectedBookId = b.id
                showToast(state, "UNLOCKED: ${def.name.uppercase()}!", 2200f)
                state.shakeMs = max(state.shakeMs, 120f)
                audio.powerUp(state.settings.soundEnabled)
                state.uiTick++
                onSave(state)
            }
        }
    }

    private fun syncBookProgress(state: GameState) {
        state.totalBooksStudied = maxOf(state.totalBooksStudied, state.library.map { it.variant }.distinct().size)
        state.totalSkillLevels = maxOf(state.totalSkillLevels, state.totalSpellLevels())
        updateAchievement(state, "scholar", state.totalBooksStudied)
        updateAchievement(state, "skill_master", state.totalSkillLevels)
    }

    fun studyBooksOnRunEnd(state: GameState) {
        // refresh shop offers after each run
        state.shopBooks = generateShopBooks(System.currentTimeMillis(), state.library.map { it.variant }.toSet())
        state.uiTick++
    }

    /** Buys (if needed) and equips a character. Cosmetic only: no effect on physics or hitbox rules. */
    fun buyOrEquipCharacter(state: GameState, spec: CharacterSpec): Boolean {
        if (state.ownedSkins.contains(spec.id)) {
            if (state.settings.selectedSkin != spec.id) {
                state.settings = state.settings.copy(selectedSkin = spec.id)
                showToast(state, "EQUIPPED: ${spec.name.uppercase()}", 1200f)
                state.uiTick++
                onSave(state)
            }
            return true
        }
        if (spec.costsDiamonds) {
            if (state.diamonds < spec.priceDiamonds) return false
            state.diamonds -= spec.priceDiamonds
        } else {
            if (state.coinsBank < spec.price) return false
            state.coinsBank -= spec.price
        }
        state.ownedSkins = (state.ownedSkins + spec.id).toMutableSet()
        state.settings = state.settings.copy(selectedSkin = spec.id)
        state.uiTick++
        updateAchievement(state, "collector_chars", state.ownedSkins.size)
        showToast(state, "BOUGHT: ${spec.name.uppercase()}", 1800f)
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
    PowerUpType.COIN_X2 -> 0xFFFFB300
}

fun powerLabel(type: PowerUpType): String = when (type) {
    PowerUpType.SHIELD -> "SHIELD"
    PowerUpType.SLOW_MO -> "SLOW"
    PowerUpType.DOUBLE_JUMP -> "2x JUMP"
    PowerUpType.MAGNET -> "MAGNET"
    PowerUpType.NITRO -> "NITRO"
    PowerUpType.COIN_X2 -> "COINS x2"
}
