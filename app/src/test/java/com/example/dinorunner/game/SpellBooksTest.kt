package com.example.dinorunner.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpellBooksTest {

    @Test fun sixBooksAreSixDifferentSpellsWithDescriptions() {
        assertEquals(BookArt.VARIANTS, SpellCatalog.all().size)
        assertEquals(BookArt.VARIANTS, SpellCatalog.all().map { it.variant }.toSet().size)
        assertEquals(BookArt.VARIANTS, SpellCatalog.all().map { it.skillId }.toSet().size)
        assertEquals(BookArt.VARIANTS, SpellCatalog.all().map { it.name }.toSet().size)
        for (def in SpellCatalog.all()) {
            assertTrue(def.description.length > 20)
            assertTrue(def.name.isNotBlank())
            assertEquals(def, SpellCatalog.forVariant(def.variant))
            assertEquals(def, SpellCatalog.bySkillId(def.skillId))
        }
        // Not every book casts arrow-from-god any more.
        assertTrue(SpellCatalog.all().count { it.skillId == SpellCatalog.SKILL_ARROW } == 1)
        assertEquals(SpellCatalog.all().map { it.skillId }.toSet(), SpellCatalog.defaultSkills().map { it.id }.toSet())
        assertTrue(SpellCatalog.defaultSkills().none { it.learned })
    }

    @Test fun cooldownAndUpgradeCurvesAreMonotonicAndSane() {
        assertEquals(0, SpellCatalog.upgradeCost(SpellCatalog.MAX_LEVEL))
        var prev = 0
        for (lvl in 1 until SpellCatalog.MAX_LEVEL) {
            val cost = SpellCatalog.upgradeCost(lvl)
            assertTrue("upgrade cost must grow", cost > prev)
            assertTrue(cost in Balance.SPELL_UPGRADE_COSTS)
            prev = cost
        }
        for (def in SpellCatalog.all()) {
            var lastCd = Float.MAX_VALUE
            for (lvl in 1..SpellCatalog.MAX_LEVEL) {
                val cd = SpellCatalog.cooldownMs(def.variant, lvl)
                assertTrue("cooldown too short", cd >= 5000f)
                assertTrue("cooldown must drop with level", cd <= lastCd)
                lastCd = cd
            }
        }
        // Level curves grow with upgrades.
        assertTrue(SpellCatalog.meteorCount(5) > SpellCatalog.meteorCount(1))
        assertTrue(SpellCatalog.thunderCount(5) > SpellCatalog.thunderCount(1))
        assertTrue(SpellCatalog.arrowVolley(5) > SpellCatalog.arrowVolley(1))
        assertTrue(SpellCatalog.laserBlockMs(1) >= 2000f)
        assertTrue(SpellCatalog.laserBlockMs(5) > SpellCatalog.laserBlockMs(1))
        assertTrue(SpellCatalog.floatDurationMs(5) > SpellCatalog.floatDurationMs(1))
        assertTrue(SpellCatalog.novaRadius(5) > SpellCatalog.novaRadius(1))
    }

    @Test fun legacyV14BooksMigrateToTheirVariantSpellAndAutoSelect() {
        val state = GameState()
        state.totalBooksStudied = 0
        state.totalSkillLevels = 0
        state.library.add(OwnedBook("b0", "Tome of A", skillId = "arrow_from_god", variant = 0))
        state.library.add(OwnedBook("b4", "Tome of B", skillId = "arrow_from_god", variant = 4))
        SpellLogic.normalize(state)
        assertTrue(state.skill(SpellCatalog.SKILL_METEOR)!!.learned)
        assertTrue(state.skill(SpellCatalog.SKILL_ARROW)!!.learned)
        assertEquals(1, state.skill(SpellCatalog.SKILL_METEOR)!!.level)
        assertFalse(state.skill(SpellCatalog.SKILL_THUNDER)!!.learned)
        assertEquals(2, state.library.map { it.variant }.distinct().size)
        assertNotNull(state.selectedBook())
        assertTrue(state.selectedBookId == "b0" || state.selectedBookId == "b4")
        assertTrue(state.totalBooksStudied >= 2)
        assertTrue(state.totalSpellLevels() >= 2)
        // Idempotent.
        SpellLogic.normalize(state)
        assertEquals(2, state.totalSpellLevels())
        assertEquals(listOf(1, 2, 3, 5), SpellLogic.unownedVariants(state.library))
    }

    @Test fun shopNeverOffersOwnedVariantsOrDuplicates() {
        assertEquals(listOf(5), generateShopBooks(7L, setOf(0, 1, 2, 3, 4)).map { it.variant })
        assertTrue(generateShopBooks(99L, (0 until BookArt.VARIANTS).toSet()).isEmpty())
        for (seed in 0L until 25L) {
            val offers = generateShopBooks(seed, setOf(0, 3))
            assertTrue(offers.isNotEmpty())
            assertEquals(offers.size, offers.map { it.variant }.toSet().size)
            assertTrue(offers.none { it.variant == 0 || it.variant == 3 })
            assertTrue(offers.all { it.skillId == SpellCatalog.forVariant(it.variant).skillId })
        }
    }

    @Test fun powerUpTypesAllHaveDistinctLabelsAndColors() {
        val types = PowerUpType.entries
        assertEquals(6, types.size)
        assertEquals(types.size, types.map { powerLabel(it) }.toSet().size)
        assertEquals(types.size, types.map { powerColor(it) }.toSet().size)
    }
}
