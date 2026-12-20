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
    const val INVINCIBILITY_PRICE = 250
    const val INVINCIBILITY_DURATION_MS = 5000f
    const val INVINCIBILITY_WARN_MS = 1000f
    const val INVINCIBILITY_RAM_COIN = 2
    const val INVINCIBILITY_MAX_PER_RUN = 1

    const val NITRO_DURATION_MS = 4000f
    const val NITRO_SPEED_MULT = 1.5f
    const val NITRO_SCORE_MULT = 2f
    const val NITRO_EASE_OUT_MS = 800f
    const val NITRO_PICKUP_CHANCE = 0.10f // rarer than shield within powerup picks

    // Skills / spell books (M3, reworked v1.5)
    const val ARROW_COOLDOWN_MS = 7000f
    const val ARROW_COOLDOWN_L5_MS = 5500f
    const val ARROW_VOLLEY_L1 = 3
    const val ARROW_VOLLEY_L3 = 5
    const val ARROW_VOLLEY_L5 = 8
    const val ARROW_FLASH_MS = 300f
    const val CAST_SLOWMO_MS = 420f          // brief slow-motion whenever a book is opened/cast
    const val CAST_SLOWMO_MULT = 0.30f
    const val CAST_BANNER_MS = 700f          // book-open cast banner overlay
    const val CAST_FLASH_MS = 220f

    // Spell tuning (all six books share these levels)
    val SPELL_UPGRADE_COSTS = listOf(10, 20, 30, 40)   // diamonds: L1->2, L2->3, L3->4, L4->5
    const val METEOR_FALL_MS = 420f
    const val METEOR_RADIUS = 84f
    const val THUNDER_STRIKE_MS = 220f
    const val THUNDER_RADIUS = 62f
    const val LASER_BEAM_MS = 380f
    const val LASER_BLOCK_BASE_MS = 2000f          // "no enemy for 2 sec" at level 1
    const val LASER_BLOCK_PER_LEVEL_MS = 250f
    const val FLOAT_DURATION_BASE_MS = 4000f
    const val FLOAT_DURATION_PER_LEVEL_MS = 750f
    const val FLOAT_HOVER_PX = 124f
    const val FLOAT_MAGNET_RADIUS = 460f
    const val NOVA_BASE_RADIUS = 260f
    const val NOVA_RADIUS_PER_LEVEL = 45f
    const val NOVA_SHOCK_MS = 420f

    // Rare diamonds (v1.5): spawn rarely during a run, used for spell upgrades
    const val DIAMOND_FIRST_MS = 7000f
    const val DIAMOND_SPAWN_MIN_MS = 11000f
    const val DIAMOND_SPAWN_MAX_MS = 17000f

    // Enemies
    const val RAPTOR_SCORE = 300
    const val BAT_SCORE = 600
    const val BOULDER_SCORE = 900
    const val HAWK_SCORE = 1500
    const val ENEMY_WARN_MS = 600f
    const val ENEMY_KILL_COIN = 3
    const val HAWK_DIVE_SPEED = 520f

    // Insane-only thunder strikes (pressure-based scheduler). All tunables here.
    object Thunder {
        const val WARN_MS = 600f
        const val STRIKE_MS = 260f
        const val FLASH_MS = 150f
        const val AFTERMATH_MS = 700f
        const val SCORCH_FADE_MS = 2000f
        const val BOLT_WIDTH = 54f
        const val GROUND_KILL_HEIGHT = 96f // lethal zone height from ground up (jump to avoid)
        const val BASE_INTERVAL_MIN_MS = 6000f
        const val BASE_INTERVAL_MAX_MS = 10000f
        const val MIN_GAP_MS = 1800f          // hard minimum between strike impacts
        const val PRESSURE_SCORE_DIV = 2500f   // higher score -> shorter interval
        const val PRESSURE_SPEED_DIV = 2200f
        const val MIN_INTERVAL_MS = 2600f
        const val AIM_AHEAD_MIN_PX = 180f
        const val AIM_AHEAD_MAX_PX = 520f
        const val AIM_RANDOM_PX = 90f
        const val DOUBLE_GAP_MS = 500f
        const val BURST_GAP_MS = 420f
        const val BURST_COUNT_MIN = 3
        const val BURST_COUNT_MAX = 4
        const val BURST_CHANCE = 0.18f
        const val DOUBLE_CHANCE = 0.28f
        const val BURST_COOLDOWN_EXTRA_MS = 3500f
        const val SHAKE_MS = 180f
        const val SHAKE_MAG = 7f
        const val DARKEN_MAX = 0.22f
    }

    // Books (M3; v1.5 spells + diamonds). BOOK_STUDY_COINS kept for old-save field fallback only.
    const val BOOK_PRICE = 120 // legacy fallback
    const val BOOK_STUDY_COINS = 80
    const val BOOK_SHOP_SLOTS = 3

    // Coin multiplier power-up
    const val COIN_MULT_DURATION_MS = 4500f
    const val COIN_MULT_PICKUP_CHANCE = 0.10f // similar rarity to nitro

    object BookEconomy {
        enum class UnlockType { THUNDER_DEATHS, THUNDER_SURVIVES, BIRDS_HIT, JUMPS, GROUND_ANIMAL_DEATHS, DIAMONDS_COLLECTED }
        data class BookRule(val variant: Int, val priceCoins: Int, val unlockType: UnlockType, val unlockGoal: Int, val unlockLabel: String)
        val RULES = listOf(
            BookRule(0, 1500, UnlockType.THUNDER_DEATHS, 3, "Get killed by thunder 3 times"),
            BookRule(1, 1200, UnlockType.THUNDER_SURVIVES, 10, "Survive 10 thunder strikes in Insane mode"),
            BookRule(2, 800, UnlockType.BIRDS_HIT, 100, "Hit or kill 100 birds"),
            BookRule(3, 600, UnlockType.JUMPS, 1000, "Do 1,000 total jumps"),
            BookRule(4, 900, UnlockType.GROUND_ANIMAL_DEATHS, 10, "Get killed by ground animals 10 times"),
            BookRule(5, 400, UnlockType.DIAMONDS_COLLECTED, 25, "Collect 25 diamonds"),
        )
        fun ruleFor(variant: Int) = RULES.firstOrNull { it.variant == variant } ?: RULES.first()
        fun priceFor(variant: Int) = ruleFor(variant).priceCoins
    }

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
    // v1.5: 6 spell books (one per variant) and 6 books x 5 levels = 30 max spell levels
    val ACH_SCHOLAR = listOf(1, 2, 3, 4, 6)                       // spell books owned
    val ACH_SKILL_MASTER = listOf(1, 3, 6, 10, 18)                // total spell levels
    val ACH_COLLECTOR_CHARS = listOf(2, 4, 7, 10, 13)             // characters owned (v1.4)
    val ACH_UNLUCKY = listOf(5, 10, 50, 75, 100)                  // deaths with score < 100
    val ACH_DIAMOND_HUNTER = listOf(1, 5, 15, 30, 60)             // lifetime diamonds collected
    val ACH_SPELLCASTER = listOf(10, 30, 75, 150, 300)            // spells cast
    val ACH_BOOK_MASTER = listOf(1, 2, 3, 4, 6)                   // spell books maxed
    val ACH_NIGHT_OWL = listOf(5, 15, 40, 80, 150)                // night cycles survived

    fun isDifficultyUnlocked(d: Difficulty, bestNormal: Int, bestHard: Int): Boolean = when (d) {
        Difficulty.CHILL, Difficulty.NORMAL -> true
        Difficulty.HARD -> bestNormal >= HARD_UNLOCK_NORMAL_SCORE
        Difficulty.INSANE -> bestHard >= INSANE_UNLOCK_HARD_SCORE
    }
}
