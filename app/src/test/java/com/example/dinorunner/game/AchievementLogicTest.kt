package com.example.dinorunner.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementLogicTest {

    private fun newState() = GameState()

    @Test fun everyAchievementLevelTargetIsReachableAndPaysExactlyOnce() {
        for (def in ACHIEVEMENTS) {
            val state = newState()
            for (tier in def.targets.indices) {
                val p = state.achievementProgress(def.id)!!
                val target = def.targets[tier]
                if (target > 1) {
                    AchievementLogic.updateProgress(state, def.id, target - 1)
                    assertFalse("${def.id} lv${tier + 1} claimable early", state.achievementProgress(def.id)!!.canClaim(def))
                }
                val announced = AchievementLogic.updateProgress(state, def.id, target)
                assertEquals("${def.id} lv${tier + 1} announcement", tier + 1, announced)
                val p2 = state.achievementProgress(def.id)!!
                assertTrue("${def.id} lv${tier + 1} claimable", p2.canClaim(def))

                val bankBefore = state.coinsBank
                val out = AchievementLogic.claim(state, def.id, nowMs = 1_000L + tier)
                assertTrue(out.claimed)
                assertEquals(Balance.ACHIEVEMENT_REWARDS[tier], out.reward)
                val expectedBonus = if (tier == 4) Balance.ACHIEVEMENT_SET_BONUS else 0
                assertEquals(expectedBonus, out.bonus)
                assertEquals(bankBefore + out.reward + expectedBonus, state.coinsBank)
                val claimed = state.achievementProgress(def.id)!!
                assertEquals(tier + 1, claimed.level)
                assertEquals(1_000L + tier, claimed.earnedAt[tier])
                assertEquals(target, claimed.earnedStat[tier])

                // A second tap on the same badge level must never pay twice.
                val again = AchievementLogic.claim(state, def.id, nowMs = 9_999L)
                assertFalse("${def.id} lv${tier + 1} double claim", again.claimed)
                assertEquals(bankBefore + out.reward + expectedBonus, state.coinsBank)
                assertEquals(tier + 1, state.achievementProgress(def.id)!!.level)
            }
            val done = state.achievementProgress(def.id)!!
            assertTrue("${def.id} maxed", done.isMaxed(def))
            assertTrue("${def.id} set bonus flagged", done.setBonusClaimed)
            assertFalse("maxed cannot claim", done.canClaim(def))
        }
    }

    @Test fun progressIsMonotonicAndToastAnnouncesEachReachedLevelOnlyOnce() {
        val state = newState()
        val id = "runner"
        assertEquals(1, AchievementLogic.updateProgress(state, id, 300))
        assertEquals(0, AchievementLogic.updateProgress(state, id, 300)) // same value: no repeat toast
        assertEquals(0, AchievementLogic.updateProgress(state, id, 250)) // lower value never rolls back
        assertEquals(300, state.achievementProgress(id)!!.progress)
        assertEquals(0, AchievementLogic.updateProgress(state, id, 400)) // within same tier
        assertEquals(2, AchievementLogic.updateProgress(state, id, 700)) // crosses into tier 2
        assertEquals(0, AchievementLogic.updateProgress(state, id, 701)) // no repeated tier-2 toast
        assertEquals(0, AchievementLogic.updateProgress(state, id, 1199))
        assertEquals(3, AchievementLogic.updateProgress(state, id, 1200))
    }

    @Test fun claimWithoutReachingTargetDoesNothing() {
        val state = newState()
        val p = state.achievementProgress("collector")!!
        AchievementLogic.updateProgress(state, "collector", 49)
        val out = AchievementLogic.claim(state, "collector", nowMs = 123L)
        assertFalse(out.claimed)
        assertEquals(0, state.coinsBank)
        assertEquals(0, p.level)
        assertTrue(p.earnedAt.isEmpty())
        assertTrue(p.earnedStat.isEmpty())
    }

    @Test fun lifetimeCountersMapToEveryAchievementAndPersistProgress() {
        val state = newState()
        state.bestByDifficulty[Balance.Difficulty.NORMAL] = 1234
        state.totalDistance = 4321
        state.totalCoinsCollected = 777
        state.totalBirdsDodged = 11
        state.totalEnemiesKilled = 9
        state.totalInvincibilityUses = 3
        state.totalNitroUses = 2
        state.totalArrowsFired = 21
        state.totalBooksStudied = 2
        state.totalSkillLevels = 3
        state.ownedSkins = mutableSetOf("classic", "mint", "blaze")
        state.totalUnluckyDeaths = 5
        state.totalDiamondsCollected = 1
        state.totalSpellsCast = 10
        state.totalNightCycles = 5
        // book_master derives from maxed learned skills
        repeat(1) {
            val sk = state.skills.firstOrNull { it.id == SpellCatalog.SKILL_METEOR } ?: SkillState(SpellCatalog.SKILL_METEOR).also { state.skills.add(it) }
            sk.learned = true; sk.level = SpellCatalog.MAX_LEVEL
        }
        val announced = AchievementLogic.syncAll(state)
        assertEquals(ACHIEVEMENTS.size, announced.size)
        assertEquals(1234, state.achievementProgress("runner")!!.progress)
        assertEquals(4321, state.achievementProgress("marathon")!!.progress)
        assertEquals(777, state.achievementProgress("collector")!!.progress)
        assertEquals(11, state.achievementProgress("bird_dodger")!!.progress)
        assertEquals(9, state.achievementProgress("monster_hunter")!!.progress)
        assertEquals(3, state.achievementProgress("unstoppable")!!.progress)
        assertEquals(2, state.achievementProgress("speed_demon")!!.progress)
        assertEquals(21, state.achievementProgress("archer")!!.progress)
        assertEquals(2, state.achievementProgress("scholar")!!.progress)
        assertEquals(3, state.achievementProgress("skill_master")!!.progress)
        assertEquals(3, state.achievementProgress("collector_chars")!!.progress)
        assertEquals(5, state.achievementProgress("unlucky")!!.progress)
        assertEquals(1, state.achievementProgress("diamond_hunter")!!.progress)
        assertEquals(10, state.achievementProgress("spellcaster")!!.progress)
        assertEquals(1, state.achievementProgress("book_master")!!.progress)
        assertEquals(5, state.achievementProgress("night_owl")!!.progress)
        assertTrue(AchievementLogic.syncAll(state).isEmpty())
    }

    @Test fun legacyOwnedSkinsMigrateToClassicCharactersAndCountForCollector() {
        val migrated = CharacterCatalog.migrateOwned(setOf("classic", "mint", "gold", "unknown_skin"))
        assertEquals(setOf("classic", "mint", "gold"), migrated)
        assertEquals(13, CharacterCatalog.all.size)
        assertEquals(CharacterCatalog.all.size, Balance.ACH_COLLECTOR_CHARS.last())
        // Owned characters are the lifetime counter for the new achievement.
        val state = newState()
        state.ownedSkins = migrated
        AchievementLogic.syncAll(state)
        val p = state.achievementProgress("collector_chars")!!
        assertEquals(3, p.progress)
        val def = ACHIEVEMENTS.first { it.id == "collector_chars" }
        assertTrue(p.canClaim(def)) // 3 owned reaches level 1 (2) but not level 2 (4)
        assertEquals(1, def.targets.count { p.progress >= it })
    }

    @Test fun completingEverySetUnlocksTitleAfterAllAchievementsMaxed() {
        val state = newState()
        var lastOut: AchievementLogic.ClaimOutcome? = null
        for (def in ACHIEVEMENTS) {
            for (tier in def.targets.indices) {
                AchievementLogic.updateProgress(state, def.id, def.targets[tier])
                lastOut = AchievementLogic.claim(state, def.id, nowMs = 5_000L + tier)
                val allDone = ACHIEVEMENTS.all { d ->
                    (state.achievementProgress(d.id)?.level ?: 0) >= d.targets.size
                }
                assertEquals(allDone, lastOut.allSetsComplete)
            }
        }
        assertTrue(AchievementLogic.allSetsComplete(state))
        assertTrue(lastOut?.allSetsComplete == true)
        assertEquals(AchievementLogic.totalBadges(), AchievementLogic.earnedBadgeCount(state))
        // Set bonus is never paid again.
        val bank = state.coinsBank
        AchievementLogic.grantPendingSetBonuses(state)
        assertEquals(bank, state.coinsBank)
    }

    @Test fun legacyV13AchievementStringDecodesAndRoundTrips() {
        val state = newState()
        // v1.3 format was id:level:progress (no notified flag, dates, stats or bonus flag).
        SaveCodec.decodeAchievements("runner:2:1200|scholar:1:1|unknown:4:99", state.achievements)
        val runner = state.achievementProgress("runner")!!
        assertEquals(2, runner.level)
        assertEquals(1200, runner.progress)
        assertEquals(2, runner.notifiedLevel)
        assertFalse(runner.setBonusClaimed)
        AchievementLogic.normalizeHistory(state)
        assertEquals(listOf(0L, 0L), runner.earnedAt)
        assertEquals(listOf(1200, 1200), runner.earnedStat)

        val updated = SaveCodec.encodeAchievements(state.achievements)
        val restored = defaultAchievements()
        SaveCodec.decodeAchievements(updated, restored)
        val r2 = restored.first { it.id == "runner" }
        assertEquals(2, r2.level)
        assertEquals(1200, r2.progress)
        assertEquals(2, r2.notifiedLevel)
        assertEquals(listOf(0L, 0L), r2.earnedAt)
        assertEquals(listOf(1200, 1200), r2.earnedStat)
        val sc = restored.first { it.id == "scholar" }
        assertEquals(1, sc.level)
        assertEquals(1, sc.progress)
    }

    @Test fun badgeHistoryAndSetBonusRoundTripAndLegacyMaxedGetsBonusOnce() {
        val state = newState()
        val runner = state.achievementProgress("runner")!!
        runner.level = 5
        runner.progress = 4000
        runner.notifiedLevel = 5
        for (i in 0 until 5) {
            runner.earnedAt.add(10_000L + i)
            runner.earnedStat.add(4000 + i)
        }
        runner.setBonusClaimed = true
        val encoded = SaveCodec.encodeAchievements(state.achievements)
        val decoded = defaultAchievements()
        SaveCodec.decodeAchievements(encoded, decoded)
        val r = decoded.first { it.id == "runner" }
        assertEquals(5, r.level)
        assertEquals(5, r.notifiedLevel)
        assertTrue(r.setBonusClaimed)
        assertEquals(listOf(10_000L, 10_001L, 10_002L, 10_003L, 10_004L), r.earnedAt)
        assertEquals(listOf(4000, 4001, 4002, 4003, 4004), r.earnedStat)

        // Legacy v1.3 save with level 5 but no set-bonus flag: pay once, never twice.
        val legacy = newState()
        SaveCodec.decodeAchievements("marathon:5:60000", legacy.achievements)
        AchievementLogic.normalizeHistory(legacy)
        val bank = legacy.coinsBank
        AchievementLogic.grantPendingSetBonuses(legacy)
        assertEquals(bank + Balance.ACHIEVEMENT_SET_BONUS, legacy.coinsBank)
        AchievementLogic.grantPendingSetBonuses(legacy)
        assertEquals(bank + Balance.ACHIEVEMENT_SET_BONUS, legacy.coinsBank)
    }
}
