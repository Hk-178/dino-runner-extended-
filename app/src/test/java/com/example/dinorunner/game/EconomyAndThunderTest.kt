package com.example.dinorunner.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EconomyAndThunderTest {

    @Test fun bookEconomyHasDistinctPricesGoalsAndThresholds() {
        val rules = Balance.BookEconomy.RULES
        assertEquals(6, rules.size)
        assertEquals((0..5).toSet(), rules.map { it.variant }.toSet())
        assertEquals(rules.size, rules.map { it.priceCoins }.toSet().size)
        assertTrue(rules.all { it.priceCoins in 400..1500 })
        assertTrue(rules.all { it.unlockGoal > 0 })
        assertTrue(rules.all { it.unlockLabel.isNotBlank() })
        // strongest/most impactful spells cost most (meteor > others here)
        assertEquals(1500, Balance.BookEconomy.priceFor(0))
        assertEquals(400, Balance.BookEconomy.priceFor(5))
    }

    @Test fun upgradeCostsAndInvincibilityEconomyUpdated() {
        assertEquals(listOf(10, 20, 30, 40), Balance.SPELL_UPGRADE_COSTS)
        assertEquals(10, SpellCatalog.upgradeCost(1))
        assertEquals(40, SpellCatalog.upgradeCost(4))
        assertEquals(0, SpellCatalog.upgradeCost(5))
        assertEquals(250, Balance.INVINCIBILITY_PRICE)
        assertEquals(1, Balance.INVINCIBILITY_MAX_PER_RUN)
    }

    @Test fun thunderStrikesAreAvoidableAndIntervalsRespectMinGap() {
        // Lethal zone is ground-only: jumping clears it (dino can jump higher than the ground kill zone).
        val maxJumpHeight = (Balance.JUMP_VELOCITY * Balance.JUMP_VELOCITY) / (2f * Balance.GRAVITY)
        assertTrue("ground kill zone must be jump-clearable", Balance.Thunder.GROUND_KILL_HEIGHT < maxJumpHeight)
        assertTrue("warn time gives reaction window", Balance.Thunder.WARN_MS >= 500f)
        assertTrue(Balance.Thunder.BOLT_WIDTH > 0f)

        // Simulate pressure-based scheduler intervals like GameEngine does.
        val rng = kotlin.random.Random(12345L)
        var lastImpactMs = 0f
        var nowMs = 0f
        for (score in listOf(0, 500, 1500, 3000, 6000)) {
            for (speed in listOf(520f, 900f, 1400f)) {
                val pressure = (score / Balance.Thunder.PRESSURE_SCORE_DIV) + (speed / Balance.Thunder.PRESSURE_SPEED_DIV)
                val baseMin = (Balance.Thunder.BASE_INTERVAL_MIN_MS - pressure * 350f).coerceAtLeast(Balance.Thunder.MIN_INTERVAL_MS)
                val baseMax = (Balance.Thunder.BASE_INTERVAL_MAX_MS - pressure * 450f).coerceAtLeast(baseMin + 600f)
                repeat(20) {
                    val gap = baseMin + rng.nextFloat() * (baseMax - baseMin)
                    val scheduledGap = maxOf(gap, Balance.Thunder.MIN_GAP_MS)
                    assertTrue("interval must respect min gap", scheduledGap >= Balance.Thunder.MIN_GAP_MS)
                    assertTrue("interval must be >= min interval", scheduledGap >= Balance.Thunder.MIN_INTERVAL_MS)
                    nowMs += scheduledGap
                    val impactMs = nowMs + Balance.Thunder.WARN_MS
                    assertTrue("impacts must be spaced", impactMs - lastImpactMs >= Balance.Thunder.MIN_GAP_MS || lastImpactMs == 0f)
                    lastImpactMs = impactMs
                }
            }
        }
    }

    @Test fun sealedBookUnlocksOnlyAfterProgressBeyondPurchaseBaseline() {
        val state = GameState()
        state.totalJumps = 1200
        val rule = Balance.BookEconomy.ruleFor(3) // Gravity Float: 1000 jumps
        val book = OwnedBook(
            id = "b3", name = "t", skillId = rule.let { SpellCatalog.forVariant(3).skillId },
            variant = 3, unlocked = false, unlockProgressBase = 1200
        )
        var (prog, goal) = bookUnlockProgress(state, book)
        assertEquals(0, prog)
        assertEquals(1000, goal)
        state.totalJumps = 2199
        prog = bookUnlockProgress(state, book).first
        assertEquals(999, prog)
        state.totalJumps = 2200
        prog = bookUnlockProgress(state, book).first
        assertEquals(1000, prog)
    }
}
