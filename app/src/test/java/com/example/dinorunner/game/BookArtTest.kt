package com.example.dinorunner.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookArtTest {

    @Test fun legacyVariantIsDeterministicAndInRange() {
        for (id in listOf("book_1_0", "book_999_2", "fulltest_book_3", "legacy:book")) {
            val v1 = BookArt.legacyVariant(id)
            val v2 = BookArt.legacyVariant(id)
            assertEquals(v1, v2)
            assertTrue(v1 in 0 until BookArt.VARIANTS)
        }
    }

    @Test fun shopBooksSpreadEvenlyAcrossSpriteVariantsWithoutRepeats() {
        val offers = generateShopBooks(42L)
        assertEquals(Balance.BOOK_SHOP_SLOTS, offers.size)
        assertEquals(offers.size, offers.map { it.variant }.toSet().size)
        assertTrue(offers.all { it.variant in 0 until BookArt.VARIANTS })
        // Every slot appears over a full rotation of seeds.
        val seen = mutableSetOf<Int>()
        for (s in 0L until 30L) seen.addAll(generateShopBooks(s).map { it.variant })
        assertEquals((0 until BookArt.VARIANTS).toSet(), seen)
    }

    @Test fun testUnlockDoesNotEarnCollectorCharsAchievement() {
        val state = GameState()
        state.ownedSkins.clear()
        for (c in CharacterCatalog.all) state.ownedSkins.add(c.id)
        state.testUnlock = true
        val values = AchievementLogic.lifetimeValues(state).toMap()
        assertEquals(0, values["collector_chars"])
        AchievementLogic.syncAll(state)
        val p = state.achievementProgress("collector_chars")!!
        assertEquals(0, p.progress)
        assertEquals(0, p.level)

        // Normal build: owned characters count as usual.
        state.testUnlock = false
        AchievementLogic.syncAll(state)
        assertEquals(CharacterCatalog.all.size, state.achievementProgress("collector_chars")!!.progress)
    }
}
