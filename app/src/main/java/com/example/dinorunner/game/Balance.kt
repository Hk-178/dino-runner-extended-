package com.example.dinorunner.game

/** All tuneable balance numbers live here. */
object Balance {
    // Difficulty
    enum class Difficulty(val label: String, val coinMultiplier: Float) {
        CHILL("CHILL", 0.75f),
        NORMAL("NORMAL", 1.0f),
        HARD("HARD", 1.5f),
        INSANE("INSANE", 2.0f)
    }

    data class DiffTuning(
        val startSpeed: Float,
        val maxSpeed: Float,
        val speedGainPerPoint: Float,
        val minGapPx: Float,
        val gapRandomPx: Float,
        val birdSpawnChance: Float,      // chance a spawn is a bird (when birds allowed)
        val enemySpawnChance: Float,     // reserved for M3
        val powerCooldownMs: Float
    )

    fun tuning(d: Difficulty): DiffTuning = when (d) {
        Difficulty.CHILL -> DiffTuning(
            startSpeed = 430f, maxSpeed = 1100f, speedGainPerPoint = 0.12f,
            minGapPx = 340f, gapRandomPx = 260f, birdSpawnChance = 0.28f,
            enemySpawnChance = 0.0f, powerCooldownMs = 7000f
        )
        Difficulty.NORMAL -> DiffTuning(
            startSpeed = 520f, maxSpeed = 1400f, speedGainPerPoint = 0.18f,
            minGapPx = 280f, gapRandomPx = 220f, birdSpawnChance = 0.34f,
            enemySpawnChance = 0.0f, powerCooldownMs = 8000f
        )
        Difficulty.HARD -> DiffTuning(
            startSpeed = 620f, maxSpeed = 1600f, speedGainPerPoint = 0.24f,
            minGapPx = 240f, gapRandomPx = 180f, birdSpawnChance = 0.40f,
            enemySpawnChance = 0.0f, powerCooldownMs = 9500f
        )
        Difficulty.INSANE -> DiffTuning(
            startSpeed = 740f, maxSpeed = 1850f, speedGainPerPoint = 0.32f,
            minGapPx = 210f, gapRandomPx = 150f, birdSpawnChance = 0.48f,
            enemySpawnChance = 0.0f, powerCooldownMs = 11000f
        )
    }

    // Unlock rules
    const val HARD_UNLOCK_NORMAL_SCORE = 500
    const val INSANE_UNLOCK_HARD_SCORE = 1000

    // Physics (shared)
    const val GRAVITY = 2600f
    const val JUMP_VELOCITY = -1050f
    const val JUMP_HOLD_BOOST = -520f
    const val JUMP_HOLD_MAX_MS = 180f
    const val FAST_FALL_VELOCITY = 1800f

    // World
    const val GROUND_HEIGHT = 90f
    const val DINO_X = 140f
    const val DINO_W = 72f
    const val DINO_H = 84f
    const val DINO_DUCK_H = 44f
    const val DINO_DUCK_W = 92f
    const val DAY_NIGHT_PERIOD = 700

    // Items (M2)
    const val INVINCIBILITY_PRICE = 40
    const val INVINCIBILITY_DURATION_MS = 5000f
    const val INVINCIBILITY_WARN_MS = 1000f
    const val INVINCIBILITY_RAM_COIN = 2

    const val NITRO_DURATION_MS = 4000f
    const val NITRO_SPEED_MULT = 1.5f
    const val NITRO_SCORE_MULT = 2f
    const val NITRO_EASE_OUT_MS = 800f
    const val NITRO_PICKUP_CHANCE = 0.10f // rarer than shield within powerup picks

    // Skills (M3)
    const val ARROW_COOLDOWN_MS = 5000f
    const val ARROW_COOLDOWN_L5_MS = 4000f
    const val ARROW_VOLLEY_L1 = 3
    const val ARROW_VOLLEY_L3 = 5
    const val ARROW_VOLLEY_L5 = 8
    const val ARROW_FLASH_MS = 300f

    // Enemies
    const val RAPTOR_SCORE = 300
    const val BAT_SCORE = 600
    const val BOULDER_SCORE = 900
    const val HAWK_SCORE = 1500
    const val ENEMY_WARN_MS = 600f
    const val ENEMY_KILL_COIN = 3
    const val HAWK_DIVE_SPEED = 520f

    // Books (M3)
    const val BOOK_PRICE = 120
    const val BOOK_STUDY_COINS = 80
    const val BOOK_SHOP_SLOTS = 3

    // Achievement level rewards
    val ACHIEVEMENT_REWARDS = listOf(25, 50, 100, 200, 400)
    const val ACHIEVEMENT_SET_BONUS = 500
    const val ACHIEVEMENT_TITLE = "LEGEND OF THE RUN"

    // Leveled achievement targets (5 levels each)
    val ACH_RUNNER = listOf(300, 700, 1200, 2000, 3500)          // best score in one run
    val ACH_MARATHON = listOf(2000, 6000, 15000, 30000, 60000)    // lifetime distance
    val ACH_COLLECTOR = listOf(50, 150, 400, 900, 1800)           // lifetime coins
    val ACH_BIRD_DODGER = listOf(10, 30, 70, 150, 300)            // lifetime birds dodged
    val ACH_MONSTER_HUNTER = listOf(5, 15, 40, 90, 180)           // enemies killed
    val ACH_UNSTOPPABLE = listOf(1, 5, 15, 35, 70)                // invincibility uses
    val ACH_SPEED_DEMON = listOf(1, 5, 15, 35, 70)                // nitro uses
    val ACH_ARCHER = listOf(5, 20, 60, 140, 300)                  // arrows fired
    val ACH_SCHOLAR = listOf(1, 2, 4, 7, 10)                      // books studied
    val ACH_SKILL_MASTER = listOf(1, 2, 3, 4, 5)                  // skill levels total
    val ACH_COLLECTOR_CHARS = listOf(2, 4, 7, 10, 13)             // characters owned (v1.4)

    fun isDifficultyUnlocked(d: Difficulty, bestNormal: Int, bestHard: Int): Boolean = when (d) {
        Difficulty.CHILL, Difficulty.NORMAL -> true
        Difficulty.HARD -> bestNormal >= HARD_UNLOCK_NORMAL_SCORE
        Difficulty.INSANE -> bestHard >= INSANE_UNLOCK_HARD_SCORE
    }
}
