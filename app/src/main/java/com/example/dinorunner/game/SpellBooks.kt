package com.example.dinorunner.game

import kotlin.math.roundToInt

/**
 * v1.5 spell books: every one of the 6 book sprite variants is a distinct active spell.
 * Buying a book in the shop unlocks its spell; levels are upgraded with rare diamonds.
 * All balance numbers live in [Balance]; these helpers stay pure so JVM tests can audit them.
 */
data class SpellDef(
    val variant: Int,
    val skillId: String,
    val name: String,
    val tomeLabel: String,
    val description: String,
    val color: Long,
    val baseCooldownMs: Float
)

object SpellCatalog {
    const val MAX_LEVEL = 5

    const val SKILL_METEOR = "meteor_storm"
    const val SKILL_THUNDER = "chain_thunder"
    const val SKILL_LASER = "rune_laser"
    const val SKILL_FLOAT = "gravity_float"
    const val SKILL_ARROW = "arrow_from_god" // legacy id kept so v1.4 saves keep their arrow level
    const val SKILL_NOVA = "tidal_nova"

    val defs: List<SpellDef> = listOf(
        SpellDef(
            variant = 0,
            skillId = SKILL_METEOR,
            name = "METEOR STORM",
            tomeLabel = "RED TOME",
            description = "Calls burning meteors down on obstacles and enemies ahead. Every impact blasts a small area and pays kill coins.",
            color = 0xFFFF7043,
            baseCooldownMs = 9000f
        ),
        SpellDef(
            variant = 1,
            skillId = SKILL_THUNDER,
            name = "CHAIN THUNDER",
            tomeLabel = "PURPLE SPELLBOOK",
            description = "Calls jagged lightning bolts from the sky onto obstacles and enemies, clearing each strike point.",
            color = 0xFFB388FF,
            baseCooldownMs = 10000f
        ),
        SpellDef(
            variant = 2,
            skillId = SKILL_LASER,
            name = "RUNE LASER",
            tomeLabel = "RUNE BOOK",
            description = "Fires a rune beam from your body that erases everything in front of you, then blocks all enemy spawns.",
            color = 0xFF4DD0E1,
            baseCooldownMs = 11000f
        ),
        SpellDef(
            variant = 3,
            skillId = SKILL_FLOAT,
            name = "GRAVITY FLOAT",
            tomeLabel = "STARFIELD ATLAS",
            description = "Lifts you into the air to glide over obstacles and enemies while pulling in every nearby coin.",
            color = 0xFF7FE7FF,
            baseCooldownMs = 12000f
        ),
        SpellDef(
            variant = 4,
            skillId = SKILL_ARROW,
            name = "ARROW STORM",
            tomeLabel = "EMERALD GRIMOIRE",
            description = "Looses a glowing volley of arrows at enemies and birds on screen. Max level arrows pierce through everything.",
            color = 0xFFFFD54F,
            baseCooldownMs = 7000f
        ),
        SpellDef(
            variant = 5,
            skillId = SKILL_NOVA,
            name = "TIDAL NOVA",
            tomeLabel = "AZURE CODEX",
            description = "Bursts a shockwave of azure water around you, shattering nearby threats and raising a one-hit shield.",
            color = 0xFF40C4FF,
            baseCooldownMs = 12000f
        )
    )

    fun all(): List<SpellDef> = defs

    fun forVariant(variant: Int): SpellDef = defs[((variant % defs.size) + defs.size) % defs.size]

    fun bySkillId(id: String?): SpellDef? = defs.find { it.skillId == id }

    fun defaultSkills(): MutableList<SkillState> = defs.map { SkillState(it.skillId) }.toMutableList()

    /** Diamonds needed to go from [currentLevel] to the next level; 0 means maxed. */
    fun upgradeCost(currentLevel: Int): Int =
        if (currentLevel >= MAX_LEVEL) 0 else Balance.SPELL_UPGRADE_COSTS.getOrElse(currentLevel - 1) { 999 }

    fun cooldownMs(variant: Int, level: Int): Float {
        val lvl = level.coerceIn(1, MAX_LEVEL)
        val raw = forVariant(variant).baseCooldownMs * (1f - 0.05f * (lvl - 1))
        return ((raw / 100f).roundToInt() * 100).toFloat().coerceAtLeast(1000f)
    }

    fun meteorCount(level: Int): Int = 1 + level.coerceIn(1, MAX_LEVEL)             // 2..6
    fun thunderCount(level: Int): Int = 1 + level.coerceIn(1, MAX_LEVEL)            // 2..6
    fun laserBlockMs(level: Int): Float =
        Balance.LASER_BLOCK_BASE_MS + Balance.LASER_BLOCK_PER_LEVEL_MS * (level.coerceIn(1, MAX_LEVEL) - 1)

    fun floatDurationMs(level: Int): Float =
        Balance.FLOAT_DURATION_BASE_MS + Balance.FLOAT_DURATION_PER_LEVEL_MS * (level.coerceIn(1, MAX_LEVEL) - 1)

    fun arrowVolley(level: Int): Int = when {
        level >= 5 -> Balance.ARROW_VOLLEY_L5
        level >= 3 -> Balance.ARROW_VOLLEY_L3
        else -> Balance.ARROW_VOLLEY_L1
    }

    fun novaRadius(level: Int): Float =
        Balance.NOVA_BASE_RADIUS + Balance.NOVA_RADIUS_PER_LEVEL * (level.coerceIn(1, MAX_LEVEL) - 1)

    fun effectSummary(variant: Int, level: Int): String {
        val lvl = level.coerceIn(1, MAX_LEVEL)
        val cd = cooldownMs(variant, lvl) / 1000f
        val cdText = String.format(java.util.Locale.US, "%.1fS", cd)
        return when (variant) {
            0 -> "METEORS ${meteorCount(lvl)}  BLAST AREA  COOLDOWN $cdText"
            1 -> "BOLTS ${thunderCount(lvl)}  TIGHT STRIKE  COOLDOWN $cdText"
            2 -> "CLEARS AHEAD  NO ENEMIES ${String.format(java.util.Locale.US, "%.1f", laserBlockMs(lvl) / 1000f)}S  COOLDOWN $cdText"
            3 -> "HOVER ${String.format(java.util.Locale.US, "%.1f", floatDurationMs(lvl) / 1000f)}S  WIDE MAGNET  COOLDOWN $cdText"
            4 -> "ARROWS ${arrowVolley(lvl)}${if (lvl >= 5) "  PIERCE" else ""}  COOLDOWN $cdText"
            else -> "BLAST ${novaRadius(lvl).toInt()}PX  SHIELD 1 HIT  COOLDOWN $cdText"
        }
    }
}

/** Save migration / sanity helpers shared by the repository and engine. */
object SpellLogic {
    /**
     * Normalises old v1.4 saves into the v1.5 spell system without touching lifetime
     * counters downward: every owned book teaches its variant's spell at level >= 1,
     * lifetime totals catch up to what the player owns, and a book is auto-selected.
     */
    fun normalize(state: GameState) {
        for (def in SpellCatalog.all()) {
            if (state.skills.none { it.id == def.skillId }) state.skills.add(SkillState(def.skillId))
        }
        for (b in state.library) {
            val def = SpellCatalog.forVariant(b.variant)
            val sk = state.skills.first { it.id == def.skillId }
            if (!sk.learned) sk.learned = true
            sk.level = sk.level.coerceIn(1, SpellCatalog.MAX_LEVEL)
        }
        val books = state.library.map { it.variant }.distinct().size
        if (books > state.totalBooksStudied) state.totalBooksStudied = books
        val levels = state.totalSpellLevels()
        if (levels > state.totalSkillLevels) state.totalSkillLevels = levels
        val sel = state.selectedBookId
        if (sel == null || state.library.none { it.id == sel }) {
            state.selectedBookId = state.library.firstOrNull()?.id
        }
    }

    /** Books the player does not own yet, in variant order. */
    fun unownedVariants(owned: Collection<OwnedBook>): List<Int> {
        val have = owned.map { it.variant }.toSet()
        return (0 until BookArt.VARIANTS).filter { it !in have }
    }
}
