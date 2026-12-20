package com.example.dinorunner.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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

enum class PowerUpType { SHIELD, SLOW_MO, DOUBLE_JUMP, MAGNET, NITRO, COIN_X2 }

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

    /** Per-character tight hitbox (run vs duck) from the character manifest/catalog. */
    fun hitbox(spec: CharacterSpec): Rect {
        val b = if (ducking) spec.duckHitbox else spec.runHitbox
        return Rect(
            x + width * b.left,
            y + height * b.top,
            x + width * b.right,
            y + height * b.bottom
        )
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

enum class EnemyType { RAPTOR, BONE_BAT, BOULDER, SKY_HAWK }

data class Enemy(
    val type: EnemyType,
    var x: Float,
    var y: Float,
    var w: Float,
    var h: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var hp: Int = 1,
    var alive: Boolean = true,
    var frame: Int = 0,
    var frameMs: Float = 0f,
    var ageMs: Float = 0f,
    var baseY: Float = 0f,
    var warned: Boolean = false
) {
    fun hitbox(): Rect {
        val pad = 6f
        return Rect(x + pad, y + pad, x + w - pad, y + h - pad)
    }
}

data class ArrowShot(
    var x: Float,
    var y: Float,
    var vy: Float = 1400f,
    var alive: Boolean = true,
    var hit: Boolean = false,
    var hitMs: Float = 0f,
    val pierce: Boolean = false
)

/** Rare collectible currency used to upgrade spell books. x/y are the sprite centre. */
data class DiamondItem(
    var x: Float,
    var y: Float,
    var bob: Float = Random.nextFloat() * 6.28f
) {
    fun hitbox(): Rect = Rect(x - 16f, y - 16f, x + 16f, y + 16f)
}

/** Falling meteor visual + delayed area impact for the Red Tome spell. */
data class MeteorFx(
    val x: Float,
    val groundY: Float,
    var delayMs: Float,
    var fallMs: Float,
    var impacted: Boolean = false,
    var lifeMs: Float = 0f
)

/** Jagged sky bolt for the Purple Spellbook; strikes when [strikeMs] runs out. */
data class LightningFx(
    val x: Float,
    val targetY: Float,
    var delayMs: Float,
    var strikeMs: Float,
    var impacted: Boolean = false,
    var fadeMs: Float = 0f,
    val seed: Int = 0
)

/** Expanding azure blast ring for the Azure Codex. */
data class ShockwaveFx(
    val cx: Float,
    val cy: Float,
    var lifeMs: Float,
    val maxLifeMs: Float,
    val maxRadius: Float
)

data class ThunderStrike(
    val x: Float,
    var warnMs: Float,
    var strikeMs: Float = Balance.Thunder.STRIKE_MS,
    var afterglowMs: Float = Balance.Thunder.AFTERMATH_MS,
    var struck: Boolean = false,
    var rumbled: Boolean = false
)

data class ThunderScorch(
    val x: Float,
    var lifeMs: Float,
    val maxLifeMs: Float
)

data class BookOffer(
    val id: String,
    val name: String,
    val price: Int = Balance.BOOK_PRICE,
    val skillId: String = SpellCatalog.SKILL_METEOR,
    val variant: Int = 0 // persistent book sprite variant (0 until BookArt.VARIANTS-1)
)

data class OwnedBook(
    val id: String,
    val name: String,
    val skillId: String = SpellCatalog.SKILL_METEOR,
    var runsStudied: Int = 0, // legacy v1.4 study field (kept for save compatibility)
    var requiredRuns: Int = Balance.BOOK_STUDY_COINS,
    var studied: Boolean = true,
    var revealed: Boolean = true,
    val variant: Int = 0, // persistent book sprite variant carried from the shop offer
    var unlocked: Boolean = true, // default true for migration of existing saves
    var unlockProgressBase: Int = 0, // lifetime counter value at time of purchase
    var unlockNotified: Boolean = true // true for migrated/old books
)

data class SkillState(
    val id: String,
    var learned: Boolean = false,
    var level: Int = 0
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

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val targets: List<Int>
)

data class AchievementProgress(
    val id: String,
    var level: Int = 0,          // levels claimed (0-5)
    var progress: Int = 0,       // best stat value ever seen
    var notifiedLevel: Int = 0,  // highest reached level already announced by toast
    val earnedAt: MutableList<Long> = mutableListOf(),   // claim timestamp per claimed level
    val earnedStat: MutableList<Int> = mutableListOf(),  // stat value at claim time
    var setBonusClaimed: Boolean = false                 // one-time bonus for all 5 levels
) {
    fun isMaxed(def: AchievementDef): Boolean = level >= def.targets.size
    fun currentTarget(def: AchievementDef): Int = if (isMaxed(def)) def.targets.last() else def.targets[level]
    fun rewardForLevel(levelIndex: Int): Int = Balance.ACHIEVEMENT_REWARDS.getOrElse(levelIndex) { 400 }
    fun canClaim(def: AchievementDef): Boolean = !isMaxed(def) && progress >= def.targets[level]
}

/** Pure achievement tracking/claim rules shared by the engine and JVM unit tests. */
object AchievementLogic {
    data class ClaimOutcome(
        val claimed: Boolean = false,
        val reward: Int = 0,
        val bonus: Int = 0,
        val level: Int = 0,
        val allSetsComplete: Boolean = false
    )

    /** Raise progress monotonically; returns the reached level when a new badge becomes claimable. */
    fun updateProgress(state: GameState, id: String, value: Int): Int {
        val def = state.achievementDef(id) ?: return 0
        val p = state.achievementProgress(id) ?: return 0
        if (value > p.progress) p.progress = value
        if (p.notifiedLevel < p.level) p.notifiedLevel = p.level
        val reached = def.targets.count { p.progress >= it }
        if (reached > p.notifiedLevel) {
            p.notifiedLevel = reached
            return reached
        }
        return 0
    }

    /** Sync every achievement from lifetime counters; silent sync still advances notifiedLevel. */
    fun syncAll(state: GameState): List<Pair<String, Int>> {
        val announced = mutableListOf<Pair<String, Int>>()
        for ((id, value) in lifetimeValues(state)) {
            val lvl = updateProgress(state, id, value)
            if (lvl > 0) announced.add(id to lvl)
        }
        grantPendingSetBonuses(state)
        return announced
    }

    fun lifetimeValues(state: GameState): List<Pair<String, Int>> = listOf(
        "runner" to (state.bestByDifficulty.values.maxOrNull() ?: 0),
        "marathon" to state.totalDistance,
        "collector" to state.totalCoinsCollected,
        "bird_dodger" to state.totalBirdsDodged,
        "monster_hunter" to state.totalEnemiesKilled,
        "unstoppable" to state.totalInvincibilityUses,
        "speed_demon" to state.totalNitroUses,
        "archer" to state.totalArrowsFired,
        "scholar" to state.totalBooksStudied,
        "skill_master" to state.totalSkillLevels,
        "collector_chars" to if (state.testUnlock) 0 else state.ownedSkins.size,
        "unlucky" to state.totalUnluckyDeaths,
        "diamond_hunter" to state.totalDiamondsCollected,
        "spellcaster" to state.totalSpellsCast,
        "book_master" to state.skills.count { it.learned && it.level >= SpellCatalog.MAX_LEVEL },
        "night_owl" to state.totalNightCycles
    )

    fun claim(state: GameState, id: String, nowMs: Long = System.currentTimeMillis()): ClaimOutcome {
        val def = state.achievementDef(id) ?: return ClaimOutcome()
        val p = state.achievementProgress(id) ?: return ClaimOutcome()
        if (!p.canClaim(def)) return ClaimOutcome()
        val tier = p.level
        val statAtTime = p.progress
        val newLevel = tier + 1
        val reward = p.rewardForLevel(tier)
        val newEarnedAt = p.earnedAt + nowMs
        val newEarnedStat = p.earnedStat + statAtTime
        var bonus = 0
        var setBonusClaimed = p.setBonusClaimed
        if (newLevel >= def.targets.size && !p.setBonusClaimed) {
            setBonusClaimed = true
            bonus = Balance.ACHIEVEMENT_SET_BONUS
        }
        val updated = p.copy(
            level = newLevel,
            notifiedLevel = maxOf(p.notifiedLevel, newLevel),
            earnedAt = newEarnedAt.toMutableList(),
            earnedStat = newEarnedStat.toMutableList(),
            setBonusClaimed = setBonusClaimed
        )
        state.achievements = state.achievements.map { if (it.id == id) updated else it }.toMutableList()
        state.coinsBank += reward + bonus
        state.uiTick++
        return ClaimOutcome(
            claimed = true,
            reward = reward,
            bonus = bonus,
            level = newLevel,
            allSetsComplete = allSetsComplete(state)
        )
    }

    /** Legacy v1.3 saves could already have level 5 before set bonuses existed. */
    fun grantPendingSetBonuses(state: GameState) {
        for (def in ACHIEVEMENTS) {
            val p = state.achievementProgress(def.id) ?: continue
            if (p.level >= def.targets.size && !p.setBonusClaimed) {
                p.setBonusClaimed = true
                state.coinsBank += Balance.ACHIEVEMENT_SET_BONUS
            }
        }
    }

    fun allSetsComplete(state: GameState): Boolean =
        ACHIEVEMENTS.all { def ->
            val p = state.achievementProgress(def.id)
            p != null && p.level >= def.targets.size
        }

    fun earnedBadgeCount(state: GameState): Int =
        ACHIEVEMENTS.sumOf { def -> state.achievementProgress(def.id)?.level ?: 0 }

    fun totalBadges(): Int = ACHIEVEMENTS.sumOf { it.targets.size }

    /** Fill legacy badge history if an old save had claimed levels but no timestamps. */
    fun normalizeHistory(state: GameState) {
        for (def in ACHIEVEMENTS) {
            val p = state.achievementProgress(def.id) ?: continue
            p.level = p.level.coerceIn(0, def.targets.size)
            while (p.earnedAt.size < p.level) p.earnedAt.add(0L)
            while (p.earnedStat.size < p.level) p.earnedStat.add(p.progress)
            while (p.earnedAt.size > p.level) p.earnedAt.removeAt(p.earnedAt.size - 1)
            while (p.earnedStat.size > p.level) p.earnedStat.removeAt(p.earnedStat.size - 1)
            if (p.notifiedLevel < p.level) p.notifiedLevel = p.level
        }
    }
}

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

val ACHIEVEMENTS: List<AchievementDef> = listOf(
    AchievementDef("runner", "Runner", "Best score in one run", Balance.ACH_RUNNER),
    AchievementDef("marathon", "Marathon", "Lifetime distance", Balance.ACH_MARATHON),
    AchievementDef("collector", "Collector", "Lifetime coins", Balance.ACH_COLLECTOR),
    AchievementDef("bird_dodger", "Bird Dodger", "Birds dodged", Balance.ACH_BIRD_DODGER),
    AchievementDef("monster_hunter", "Monster Hunter", "Enemies killed", Balance.ACH_MONSTER_HUNTER),
    AchievementDef("unstoppable", "Unstoppable", "Invincibility uses", Balance.ACH_UNSTOPPABLE),
    AchievementDef("speed_demon", "Speed Demon", "Nitro uses", Balance.ACH_SPEED_DEMON),
    AchievementDef("archer", "Archer", "Arrows fired", Balance.ACH_ARCHER),
    AchievementDef("scholar", "Scholar", "Spell books owned", Balance.ACH_SCHOLAR),
    AchievementDef("skill_master", "Skill Master", "Total spell levels", Balance.ACH_SKILL_MASTER),
    AchievementDef("collector_chars", "Character Collector", "Characters owned", Balance.ACH_COLLECTOR_CHARS),
    AchievementDef("unlucky", "Unlucky As Hell", "Die with score under 100", Balance.ACH_UNLUCKY),
    AchievementDef("diamond_hunter", "Diamond Hunter", "Diamonds collected", Balance.ACH_DIAMOND_HUNTER),
    AchievementDef("spellcaster", "Spellcaster", "Spells cast", Balance.ACH_SPELLCASTER),
    AchievementDef("book_master", "Book Master", "Spell books maxed", Balance.ACH_BOOK_MASTER),
    AchievementDef("night_owl", "Night Owl", "Night cycles survived", Balance.ACH_NIGHT_OWL)
)

fun defaultAchievements(): MutableList<AchievementProgress> = ACHIEVEMENTS.map { AchievementProgress(it.id) }.toMutableList()

private val BOOK_PREFIX = listOf("Tome of", "Codex", "Grimoire of", "Scroll of", "Book of")
private val BOOK_A = listOf("Vael", "Myth", "Ash", "Lum", "Zor", "Eld", "Nyx", "Or", "Qua", "Rav")
private val BOOK_B = listOf("orun", "raxis", "en", "irael", "ath", "wyn", "ion", "ara", "ek", "oth")

fun bookUnlockProgress(state: GameState, book: OwnedBook): Pair<Int, Int> {
    val rule = Balance.BookEconomy.ruleFor(book.variant)
    val total = when (rule.unlockType) {
        Balance.BookEconomy.UnlockType.THUNDER_DEATHS -> state.totalThunderDeaths
        Balance.BookEconomy.UnlockType.THUNDER_SURVIVES -> state.totalThunderSurvivedInsane
        Balance.BookEconomy.UnlockType.BIRDS_HIT -> state.totalBirdsHit
        Balance.BookEconomy.UnlockType.JUMPS -> state.totalJumps
        Balance.BookEconomy.UnlockType.GROUND_ANIMAL_DEATHS -> state.totalGroundAnimalDeaths
        Balance.BookEconomy.UnlockType.DIAMONDS_COLLECTED -> state.totalDiamondsCollected
    }
    val progress = (total - book.unlockProgressBase).coerceAtLeast(0)
    return progress.coerceAtMost(rule.unlockGoal) to rule.unlockGoal
}

fun generateBookName(seed: Long, index: Int): String {
    val r = kotlin.random.Random(seed + index * 1013L)
    val pre = BOOK_PREFIX[r.nextInt(BOOK_PREFIX.size)]
    val a = BOOK_A[r.nextInt(BOOK_A.size)]
    val b = BOOK_B[r.nextInt(BOOK_B.size)]
    val mid = if (r.nextBoolean()) "'" else ""
    return "$pre $a$mid$b"
}

fun generateShopBooks(seed: Long, ownedVariants: Set<Int> = emptySet()): MutableList<BookOffer> {
    val list = mutableListOf<BookOffer>()
    val variants = BookArt.VARIANTS
    val available = (0 until variants).filter { it !in ownedVariants }
    if (available.isEmpty()) return list
    val slots = minOf(Balance.BOOK_SHOP_SLOTS, available.size)
    // Seeded rotation with a stride coprime to 6 (5) so every refresh offers unique
    // variants, never repeats inside one batch and covers all 6 over a rotation of seeds.
    val start = kotlin.random.Random(seed).nextInt(variants)
    var i = 0
    for (step in 0 until variants) {
        if (list.size >= slots) break
        val variant = (start + step * 5) % variants
        if (variant !in available) continue
        val def = SpellCatalog.forVariant(variant)
        list.add(
            BookOffer(
                id = "book_${seed}_${i}",
                name = generateBookName(seed, i),
                price = Balance.BookEconomy.priceFor(variant),
                skillId = def.skillId,
                variant = variant
            )
        )
        i++
    }
    return list
}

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
    var distanceCarry: Float = 0f
    var runMs: Float = 0f // fractional lifetime distance so 60/120Hz both count accurately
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
    var achievements: MutableList<AchievementProgress> = defaultAchievements()
    var ownedSkins: MutableSet<String> = mutableSetOf("classic")

    // inventory
    var invincibilityCount: Int = 0

    // in-run timed effects (ms remaining)
    var invincibilityMs: Float = 0f
    var nitroMs: Float = 0f
    var nitroEaseMs: Float = 0f
    var invincibilityUsedThisRun: Int = 0

    // toast
    var toastText: String = ""
    var toastMs: Float = 0f

    // v1.5 spell books / diamonds
    var diamonds by mutableIntStateOf(0)
    var selectedBookId: String? = null
    val diamondsOnField = mutableListOf<DiamondItem>()
    var diamondCooldown: Float = Balance.DIAMOND_FIRST_MS
    var spellCooldownMs by mutableFloatStateOf(0f)
    var castSlowMoMs: Float = 0f
    var castMs: Float = 0f
    var castVariant: Int = 0
    var castName: String = ""
    var spellFlashMs: Float = 0f
    var spellFlashColor: Long = 0xFFFFF59D
    var laserMs: Float = 0f
    var floatMs: Float = 0f
    var enemyBlockMs: Float = 0f
    val meteors = mutableListOf<MeteorFx>()
    val lightnings = mutableListOf<LightningFx>()
    val shockwaves = mutableListOf<ShockwaveFx>()
    val thunders = mutableListOf<ThunderStrike>()
    val thunderScorches = mutableListOf<ThunderScorch>()
    var thunderCooldownMs: Float = 2500f
    var thunderFlashMs: Float = 0f
    var thunderDark: Float = 0f
    var thunderRunSeed: Long = 0L
    var thunderRng: kotlin.random.Random = kotlin.random.Random(0)
    var thunderQueued: MutableList<Float> = mutableListOf() // queued strike delays (ms)

    // M3 enemies/skills/books
    val enemies = mutableListOf<Enemy>()
    val arrows = mutableListOf<ArrowShot>()
    var enemySpawnCooldown: Float = 2500f
    var enemyWarnMs: Float = 0f
    var enemyWarnType: EnemyType? = null
    var skills: MutableList<SkillState> = SpellCatalog.defaultSkills()
    var shopBooks: MutableList<BookOffer> = mutableListOf()
    var library: MutableList<OwnedBook> = mutableListOf()

    // debug overlay (v1.4): draw run/duck hitboxes during a run
    var debugHitboxes: Boolean = false

    // non-persisted: true only in the FULL_UNLOCK test build (keeps achievements unearned)
    var testUnlock: Boolean = false

    // stats (lifetime)
    var birdsDodgedRun: Int = 0
    var totalBirdsDodged: Int = 0
    var totalCoinsCollected: Int = 0
    var totalDistance: Int = 0
    var totalEnemiesKilled: Int = 0
    var totalInvincibilityUses: Int = 0
    var totalNitroUses: Int = 0
    var totalArrowsFired: Int = 0
    var totalBooksStudied: Int = 0
    var totalSkillLevels: Int = 0
    var totalUnluckyDeaths: Int = 0
    var totalDiamondsCollected: Int = 0
    var totalSpellsCast: Int = 0
    var totalNightCycles: Int = 0
    // Book-unlock lifetime counters (from the moment a book is bought; baselines stored per book)
    var totalThunderDeaths: Int = 0
    var totalThunderSurvivedInsane: Int = 0
    var totalBirdsHit: Int = 0
    var totalJumps: Int = 0
    var totalGroundAnimalDeaths: Int = 0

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
        invincibilityMs = 0f
        nitroMs = 0f
        nitroEaseMs = 0f
        invincibilityUsedThisRun = 0
        toastText = ""
        toastMs = 0f
        enemies.clear()
        arrows.clear()
        diamondsOnField.clear()
        diamondCooldown = Balance.DIAMOND_FIRST_MS
        spellCooldownMs = 0f
        castSlowMoMs = 0f
        castMs = 0f
        spellFlashMs = 0f
        laserMs = 0f
        floatMs = 0f
        enemyBlockMs = 0f
        meteors.clear()
        lightnings.clear()
        shockwaves.clear()
        enemySpawnCooldown = 2500f
        enemyWarnMs = 0f
        enemyWarnType = null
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
        invincibilityMs = 0f
        nitroMs = 0f
        nitroEaseMs = 0f
        toastText = ""
        toastMs = 0f
        enemies.clear()
        arrows.clear()
        diamondsOnField.clear()
        diamondCooldown = Balance.DIAMOND_FIRST_MS
        spellCooldownMs = 0f
        castSlowMoMs = 0f
        castMs = 0f
        spellFlashMs = 0f
        laserMs = 0f
        floatMs = 0f
        enemyBlockMs = 0f
        meteors.clear()
        lightnings.clear()
        shockwaves.clear()
        enemyWarnMs = 0f
        enemyWarnType = null
        redrawTick++
    }

    fun requestRedraw() { redrawTick++ }

    /** True while something on screen still animates; the loop may sleep otherwise. */
    fun hasActiveEffects(): Boolean =
        shakeMs > 0f || flashMs > 0f || milestoneBlinkMs > 0f ||
            particles.isNotEmpty() || abs(nightFactor - targetNight) > 0.001f ||
            toastMs > 0f || spellFlashMs > 0f || arrows.isNotEmpty() ||
            castMs > 0f || castSlowMoMs > 0f || laserMs > 0f || floatMs > 0f ||
            meteors.isNotEmpty() || lightnings.isNotEmpty() || shockwaves.isNotEmpty() ||
            diamondsOnField.isNotEmpty() || enemyBlockMs > 0f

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
    fun isInvincible(): Boolean = invincibilityMs > 0f || nitroMs > 0f
    fun isNitro(): Boolean = nitroMs > 0f
    fun speedMultiplier(): Float {
        var m = if (hasPower(PowerUpType.SLOW_MO)) 0.55f else 1f
        if (nitroMs > 0f) {
            m *= Balance.NITRO_SPEED_MULT
        } else if (nitroEaseMs > 0f) {
            val ease = (nitroEaseMs / Balance.NITRO_EASE_OUT_MS).coerceIn(0f, 1f)
            m *= (1f + (Balance.NITRO_SPEED_MULT - 1f) * ease)
        }
        // Opening a book briefly slows the world: the cast reads as a slow-motion beat.
        if (castSlowMoMs > 0f) m *= Balance.CAST_SLOWMO_MULT
        return m
    }
    fun scoreMultiplier(): Float = if (nitroMs > 0f) Balance.NITRO_SCORE_MULT else 1f
    /** Legacy palette-skin accessor kept for the classic dino sprites. */
    fun currentSkin(): SkinDef = SKINS.find { it.id == settings.selectedSkin } ?: SKINS.first()

    /** Active character (one of the 8 classic dino skins or a v1.4 original character). */
    fun currentCharacter(): CharacterSpec = CharacterCatalog.byId(settings.selectedSkin)

    fun achievementDef(id: String): AchievementDef? = ACHIEVEMENTS.find { it.id == id }
    fun achievementProgress(id: String): AchievementProgress? = achievements.find { it.id == id }

    fun skill(id: String): SkillState? = skills.find { it.id == id }
    fun arrowSkill(): SkillState? = skill(SpellCatalog.SKILL_ARROW)

    /** The single owned spell book equipped for the next/current run. */
    fun selectedBook(): OwnedBook? = selectedBookId?.let { id -> library.find { it.id == id } }
    fun selectedSpell(): SpellDef? = selectedBook()?.let { SpellCatalog.forVariant(it.variant) }
    fun selectedBookVariant(): Int = selectedBook()?.variant ?: -1

    /** Owned book for a variant, preferring the equipped copy if several legacy copies exist. */
    fun bookForVariant(variant: Int): OwnedBook? =
        selectedBook()?.takeIf { it.variant == variant } ?: library.lastOrNull { it.variant == variant }

    fun bookLevel(book: OwnedBook): Int {
        val sk = skill(book.skillId) ?: return 1
        return if (sk.learned) sk.level.coerceIn(1, SpellCatalog.MAX_LEVEL) else 1
    }

    /** Sum of levels across owned spell books (max 6 books x 5 = 30). */
    fun totalSpellLevels(): Int = library.distinctBy { it.variant }.sumOf { bookLevel(it) }

    fun selectedSpellCooldownMax(): Float =
        selectedBook()?.let { SpellCatalog.cooldownMs(it.variant, bookLevel(it)) } ?: 0f
}
