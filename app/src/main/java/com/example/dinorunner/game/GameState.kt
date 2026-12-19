package com.example.dinorunner.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.random.Random

// --- Constants (sourced from Balance) ---
const val BASE_SPEED = 520f          // fallback; actual start comes from Balance.tuning()
const val MAX_SPEED = 1400f
const val SPEED_GAIN = 0.18f
const val GRAVITY = Balance.GRAVITY
const val JUMP_VELOCITY = Balance.JUMP_VELOCITY
const val JUMP_HOLD_BOOST = Balance.JUMP_HOLD_BOOST
const val JUMP_HOLD_MAX_MS = Balance.JUMP_HOLD_MAX_MS
const val FAST_FALL_VELOCITY = Balance.FAST_FALL_VELOCITY
const val GROUND_HEIGHT = Balance.GROUND_HEIGHT
const val DINO_X = Balance.DINO_X
const val DINO_W = Balance.DINO_W
const val DINO_H = Balance.DINO_H
const val DINO_DUCK_H = Balance.DINO_DUCK_H
const val DINO_DUCK_W = Balance.DINO_DUCK_W
const val DAY_NIGHT_PERIOD = Balance.DAY_NIGHT_PERIOD

enum class GamePhase { READY, RUNNING, PAUSED, GAME_OVER }

enum class ObstacleType { SMALL_CACTUS, LARGE_CACTUS, CACTUS_CLUSTER, BIRD_LOW, BIRD_MID, BIRD_HIGH }

enum class PowerUpType { SHIELD, SLOW_MO, DOUBLE_JUMP, MAGNET }

data class Dino(
    var x: Float = DINO_X,
    var y: Float = 0f,           // top of dino; set relative to ground at runtime
    var vy: Float = 0f,
    var width: Float = DINO_W,
    var height: Float = DINO_H,
    var onGround: Boolean = true,
    var ducking: Boolean = false,
    var jumpHeld: Boolean = false,
    var jumpHoldMs: Float = 0f,
    var legFrame: Int = 0,
    var legTimer: Float = 0f,
    var dead: Boolean = false
) {
    fun hitbox(): Rect {
        val insetX = width * 0.18f
        val insetY = height * 0.08f
        return Rect(x + insetX, y + insetY, x + width - insetX, y + height - insetY)
    }
}

data class Obstacle(
    val type: ObstacleType,
    var x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    var passed: Boolean = false,
    var wingFrame: Int = 0,
    var wingTimer: Float = 0f
) {
    fun hitbox(): Rect {
        val pad = 6f
        return Rect(x + pad, y + pad, x + width - pad, y + height - pad)
    }
}

data class PowerUp(
    val type: PowerUpType,
    var x: Float,
    var y: Float,
    val size: Float = 44f,
    var collected: Boolean = false
) {
    fun hitbox(): Rect = Rect(x, y, x + size, y + size)
}

data class CoinItem(
    var x: Float,
    var y: Float,
    val radius: Float = 14f,
    var collected: Boolean = false,
    var bob: Float = Random.nextFloat() * 6.28f
) {
    fun hitbox(): Rect = Rect(x - radius, y - radius, x + radius, y + radius)
}

data class Cloud(var x: Float, var y: Float, val scale: Float, val speed: Float)
data class Star(val x: Float, val y: Float, val r: Float, val phase: Float)

data class ActivePower(
    val type: PowerUpType,
    var remainingMs: Float // -1 for shield (until hit)
)

data class Mission(
    val id: String,
    val title: String,
    val description: String,
    val target: Int,
    var progress: Int = 0,
    var completed: Boolean = false,
    var claimed: Boolean = false,
    val reward: Int = 50
)

data class SkinDef(
    val id: String,
    val name: String,
    val price: Int,
    val body: Long,
    val belly: Long,
    val eye: Long
)

val SKINS = listOf(
    SkinDef("classic", "Classic", 0, 0xFF535353, 0xFF7A7A7A, 0xFFFFFFFF),
    SkinDef("mint", "Mint", 150, 0xFF2E8B6E, 0xFF6FD6B3, 0xFFFFFFFF),
    SkinDef("blaze", "Blaze", 300, 0xFFD35400, 0xFFFFB070, 0xFFFFFFFF),
    SkinDef("royal", "Royal", 500, 0xFF4A4FD6, 0xFF9AA0FF, 0xFFFFFFFF),
    SkinDef("ghost", "Ghost", 700, 0xFFD8D8D8, 0xFFF5F5F5, 0xFF535353),
    SkinDef("gold", "Gold", 900, 0xFFD4A017, 0xFFFFE082, 0xFF5A3A00),
    SkinDef("neon", "Neon", 1200, 0xFF00C853, 0xFFB9F6CA, 0xFF003300),
    SkinDef("lava", "Lava", 1500, 0xFFB71C1C, 0xFFFF7043, 0xFFFFF8E1)
)

fun defaultMissions(): MutableList<Mission> = mutableListOf(
    Mission("run500", "Runner", "Run 500m in one game", 500),
    Mission("coins50", "Collector", "Collect 50 coins total", 50),
    Mission("birds20", "Bird Dodger", "Dodge 20 birds total", 20),
    Mission("score1000", "High Flyer", "Score 1000 in one game", 1000)
)

data class GameSettings(
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val buttonScale: Float = 1.0f, // 0.75 .. 1.4
    val leftHanded: Boolean = false, // false = controls bottom-right (default), true = bottom-left
    val selectedSkin: String = "classic",
    val difficulty: Balance.Difficulty = Balance.Difficulty.NORMAL
)

data class World(
    var width: Float = 0f,
    var height: Float = 0f,
    var groundY: Float = 0f
)

class GameState {
    // Snapshot state: anything the Compose UI must react to.
    var phase by mutableStateOf(GamePhase.READY)
    var settings by mutableStateOf(GameSettings())
    var highScore by mutableIntStateOf(0) // legacy/global (kept for migration)
    var coinsBank by mutableIntStateOf(0)
    /** Bumped when non-observable data (skins, missions) changes so panels refresh. */
    var uiTick by mutableIntStateOf(0)
    /** Bumped to force one canvas redraw while the game loop is idle. */
    var redrawTick by mutableIntStateOf(0)
    val dino = Dino()
    val obstacles = mutableListOf<Obstacle>()
    val powerUps = mutableListOf<PowerUp>()
    val coinsOnField = mutableListOf<CoinItem>()
    val clouds = mutableListOf<Cloud>()
    val stars = mutableListOf<Star>()
    val particles = mutableListOf<Particle>()
    val activePowers = mutableListOf<ActivePower>()
    val world = World()

    // Per-difficulty best scores
    val bestByDifficulty: MutableMap<Balance.Difficulty, Int> = mutableMapOf(
        Balance.Difficulty.CHILL to 0,
        Balance.Difficulty.NORMAL to 0,
        Balance.Difficulty.HARD to 0,
        Balance.Difficulty.INSANE to 0
    )

    var score: Int = 0
    var scoreAccum: Float = 0f
    var coinsRun: Int = 0
    var distanceRun: Float = 0f // meters-ish (score units)
    var scroll: Float = 0f      // world scroll in px, drives ground + parallax

    var speed: Float = BASE_SPEED
    var nightFactor: Float = 0f // 0 day, 1 night
    var targetNight: Float = 0f

    var spawnCooldown: Float = 0f
    var coinCooldown: Float = 0f
    var powerCooldown: Float = 0f

    var shakeMs: Float = 0f
    var shakeMag: Float = 0f
    var flashMs: Float = 0f
    var milestoneBlinkMs: Float = 0f

    var missions: MutableList<Mission> = defaultMissions()
    var ownedSkins: MutableSet<String> = mutableSetOf("classic")

    // stats for missions (lifetime within session persisted separately)
    var birdsDodgedRun: Int = 0
    var totalBirdsDodged: Int = 0
    var totalCoinsCollected: Int = 0

    fun groundTop(): Float = world.groundY

    fun tuning(): Balance.DiffTuning = Balance.tuning(settings.difficulty)
    fun bestForCurrent(): Int = bestByDifficulty[settings.difficulty] ?: 0
    fun coinMultiplier(): Float = settings.difficulty.coinMultiplier

    fun resetForRun() {
        val t = tuning()
        phase = GamePhase.RUNNING
        dino.x = DINO_X
        dino.y = world.groundY - DINO_H
        dino.vy = 0f
        dino.width = DINO_W
        dino.height = DINO_H
        dino.onGround = true
        dino.ducking = false
        dino.jumpHeld = false
        dino.jumpHoldMs = 0f
        dino.legFrame = 0
        dino.legTimer = 0f
        dino.dead = false
        obstacles.clear()
        powerUps.clear()
        coinsOnField.clear()
        particles.clear()
        activePowers.clear()
        score = 0
        scoreAccum = 0f
        coinsRun = 0
        distanceRun = 0f
        scroll = 0f
        speed = t.startSpeed
        spawnCooldown = 800f
        coinCooldown = 1500f
        powerCooldown = t.powerCooldownMs
        shakeMs = 0f
        flashMs = 0f
        milestoneBlinkMs = 0f
        birdsDodgedRun = 0
        nightFactor = 0f
        targetNight = 0f
    }

    fun resetToReady() {
        phase = GamePhase.READY
        obstacles.clear()
        powerUps.clear()
        coinsOnField.clear()
        particles.clear()
        activePowers.clear()
        dino.x = DINO_X
        dino.vy = 0f
        dino.width = DINO_W
        dino.height = DINO_H
        dino.onGround = true
        dino.ducking = false
        dino.jumpHeld = false
        dino.dead = false
        dino.y = world.groundY - DINO_H
        score = 0
        scoreAccum = 0f
        scroll = 0f
        speed = tuning().startSpeed
        nightFactor = 0f
        targetNight = 0f
        shakeMs = 0f
        flashMs = 0f
        milestoneBlinkMs = 0f
        redrawTick++
    }

    fun requestRedraw() { redrawTick++ }

    /** True while something on screen still animates; the loop may sleep otherwise. */
    fun hasActiveEffects(): Boolean =
        shakeMs > 0f || flashMs > 0f || milestoneBlinkMs > 0f ||
            particles.isNotEmpty() || abs(nightFactor - targetNight) > 0.001f

    fun ensureWorld(w: Float, h: Float) {
        if (world.width == w && world.height == h) return
        world.width = w
        world.height = h
        world.groundY = h - GROUND_HEIGHT
        if (clouds.isEmpty()) {
            val rng = Random(42)
            repeat(5) { i ->
                clouds.add(
                    Cloud(
                        x = rng.nextFloat() * w,
                        y = h * 0.12f + rng.nextFloat() * h * 0.25f,
                        scale = 0.6f + rng.nextFloat() * 0.8f,
                        speed = 18f + rng.nextFloat() * 22f
                    )
                )
            }
            repeat(40) {
                stars.add(
                    Star(
                        x = rng.nextFloat() * w,
                        y = rng.nextFloat() * (h * 0.55f),
                        r = 1.5f + rng.nextFloat() * 2.5f,
                        phase = rng.nextFloat() * 6.28f
                    )
                )
            }
        }
        if (phase == GamePhase.READY) {
            dino.y = world.groundY - DINO_H
        }
    }

    fun hasPower(type: PowerUpType): Boolean = activePowers.any { it.type == type }
    fun speedMultiplier(): Float = if (hasPower(PowerUpType.SLOW_MO)) 0.55f else 1f
    fun currentSkin(): SkinDef = SKINS.find { it.id == settings.selectedSkin } ?: SKINS.first()
}
