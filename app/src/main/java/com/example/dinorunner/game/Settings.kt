package com.example.dinorunner.game

import android.content.Context
import com.example.dinorunner.BuildConfig
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

val Context.gameDataStore by preferencesDataStore(name = "dino_runner_prefs")

object PrefKeys {
    val SCHEMA_VERSION = intPreferencesKey("schema_version")
    val HIGH_SCORE = intPreferencesKey("high_score") // legacy global
    val BEST_CHILL = intPreferencesKey("best_chill")
    val BEST_NORMAL = intPreferencesKey("best_normal")
    val BEST_HARD = intPreferencesKey("best_hard")
    val BEST_INSANE = intPreferencesKey("best_insane")
    val DIFFICULTY = stringPreferencesKey("difficulty")
    val COINS = intPreferencesKey("coins_bank")
    val OWNED_SKINS = stringPreferencesKey("owned_skins")
    val SELECTED_SKIN = stringPreferencesKey("selected_skin")
    val SOUND = booleanPreferencesKey("sound_enabled")
    val VIBRATION = booleanPreferencesKey("vibration_enabled")
    val BUTTON_SCALE = floatPreferencesKey("button_scale")
    val LEFT_HANDED = booleanPreferencesKey("left_handed")
    val TOTAL_BIRDS = intPreferencesKey("total_birds_dodged")
    val TOTAL_COINS = intPreferencesKey("total_coins_collected")
    val MISSIONS = stringPreferencesKey("missions_state")
    // v1.3
    val INV_COUNT = intPreferencesKey("inv_count")
    val TOTAL_DISTANCE = intPreferencesKey("total_distance")
    val TOTAL_ENEMIES = intPreferencesKey("total_enemies")
    val TOTAL_INV_USES = intPreferencesKey("total_inv_uses")
    val TOTAL_NITRO_USES = intPreferencesKey("total_nitro_uses")
    val TOTAL_ARROWS = intPreferencesKey("total_arrows")
    val TOTAL_BOOKS = intPreferencesKey("total_books")
    val TOTAL_SKILL_LEVELS = intPreferencesKey("total_skill_levels")
    val ACHIEVEMENTS = stringPreferencesKey("achievements_state")
    val SKILLS = stringPreferencesKey("skills_state")
    val SHOP_BOOKS = stringPreferencesKey("shop_books")
    val LIBRARY = stringPreferencesKey("library_state")
}

class GameRepository(private val context: Context) {

    suspend fun loadInto(state: GameState) {
        val prefs = context.gameDataStore.data.first()
        // v1.4: optional external character sheets (no-op when assets/characters is absent).
        CharacterCatalog.loadExternal(context)
        val legacyHigh = prefs[PrefKeys.HIGH_SCORE] ?: 0
        state.highScore = legacyHigh
        state.coinsBank = prefs[PrefKeys.COINS] ?: 0
        val owned = prefs[PrefKeys.OWNED_SKINS] ?: "classic"
        val legacyOwned = owned.split(",").filter { it.isNotBlank() }.toSet()
        // Old 8 palette skin ids map 1:1 to classic characters; always include the free starter.
        state.ownedSkins = CharacterCatalog.migrateOwned(legacyOwned)
        val selected = CharacterCatalog.legacySkinId(prefs[PrefKeys.SELECTED_SKIN] ?: "classic")
        val diffName = prefs[PrefKeys.DIFFICULTY] ?: Balance.Difficulty.NORMAL.name
        val difficulty = runCatching { Balance.Difficulty.valueOf(diffName) }.getOrDefault(Balance.Difficulty.NORMAL)
        state.settings = GameSettings(
            soundEnabled = prefs[PrefKeys.SOUND] ?: true,
            vibrationEnabled = prefs[PrefKeys.VIBRATION] ?: true,
            buttonScale = prefs[PrefKeys.BUTTON_SCALE] ?: 1.0f,
            leftHanded = prefs[PrefKeys.LEFT_HANDED] ?: false,
            selectedSkin = if (state.ownedSkins.contains(selected)) selected else "classic",
            difficulty = difficulty
        )
        state.totalBirdsDodged = prefs[PrefKeys.TOTAL_BIRDS] ?: 0
        state.totalCoinsCollected = prefs[PrefKeys.TOTAL_COINS] ?: 0

        // Per-difficulty bests (migrate legacy high score into NORMAL)
        val bestNormal = prefs[PrefKeys.BEST_NORMAL] ?: legacyHigh
        state.bestByDifficulty[Balance.Difficulty.CHILL] = prefs[PrefKeys.BEST_CHILL] ?: 0
        state.bestByDifficulty[Balance.Difficulty.NORMAL] = bestNormal
        state.bestByDifficulty[Balance.Difficulty.HARD] = prefs[PrefKeys.BEST_HARD] ?: 0
        state.bestByDifficulty[Balance.Difficulty.INSANE] = prefs[PrefKeys.BEST_INSANE] ?: 0

        val missionsStr = prefs[PrefKeys.MISSIONS]
        if (!missionsStr.isNullOrBlank()) {
            decodeMissions(missionsStr, state.missions)
        }
        // sync mission progress from lifetime stats
        state.missions.find { it.id == "birds20" }?.let { if (!it.completed) it.progress = maxOf(it.progress, state.totalBirdsDodged); if (it.progress >= it.target) it.completed = true }
        state.missions.find { it.id == "coins50" }?.let { if (!it.completed) it.progress = maxOf(it.progress, state.totalCoinsCollected); if (it.progress >= it.target) it.completed = true }

        // v1.3 inventory/stats
        state.invincibilityCount = prefs[PrefKeys.INV_COUNT] ?: 0
        state.totalDistance = prefs[PrefKeys.TOTAL_DISTANCE] ?: 0
        state.totalEnemiesKilled = prefs[PrefKeys.TOTAL_ENEMIES] ?: 0
        state.totalInvincibilityUses = prefs[PrefKeys.TOTAL_INV_USES] ?: 0
        state.totalNitroUses = prefs[PrefKeys.TOTAL_NITRO_USES] ?: 0
        state.totalArrowsFired = prefs[PrefKeys.TOTAL_ARROWS] ?: 0
        state.totalBooksStudied = prefs[PrefKeys.TOTAL_BOOKS] ?: 0
        state.totalSkillLevels = prefs[PrefKeys.TOTAL_SKILL_LEVELS] ?: 0

        val achStr = prefs[PrefKeys.ACHIEVEMENTS]
        if (!achStr.isNullOrBlank()) {
            SaveCodec.decodeAchievements(achStr, state.achievements)
        }
        decodeSkills(prefs[PrefKeys.SKILLS], state.skills)
        decodeShopBooks(prefs[PrefKeys.SHOP_BOOKS], state.shopBooks)
        decodeLibrary(prefs[PrefKeys.LIBRARY], state.library)
        if (state.shopBooks.isEmpty()) state.shopBooks = generateShopBooks(System.currentTimeMillis())
        migrateMissionsToAchievements(state)
        AchievementLogic.normalizeHistory(state)

        // Full-unlock test build: everything unlocked except achievements (left at zero).
        if (BuildConfig.FULL_UNLOCK) applyFullUnlock(state)

        // Ensure migrated bests/saves are persisted under the current schema.
        if (prefs[PrefKeys.SCHEMA_VERSION] == null || (prefs[PrefKeys.SCHEMA_VERSION] ?: 0) < 5) {
            save(state)
        }
    }

    /**
     * Test-build helper (BuildConfig.FULL_UNLOCK only): grants all characters, coins,
     * invincibility items, the maxed Arrow skill and one mastered book per sprite variant.
     * Achievements and lifetime stat counters are deliberately left untouched.
     */
    private fun applyFullUnlock(state: GameState) {
        state.testUnlock = true
        state.coinsBank = maxOf(state.coinsBank, 99_999)
        for (c in CharacterCatalog.all) state.ownedSkins.add(c.id)
        state.invincibilityCount = maxOf(state.invincibilityCount, 99)
        state.arrowSkill()?.let {
            it.learned = true
            it.level = 5
        }
        for (v in 0 until BookArt.VARIANTS) {
            val id = "fulltest_book_$v"
            if (state.library.none { it.id == id }) {
                state.library.add(
                    OwnedBook(
                        id = id,
                        name = generateBookName(9000L, v),
                        skillId = "arrow_from_god",
                        runsStudied = Balance.BOOK_STUDY_COINS,
                        requiredRuns = Balance.BOOK_STUDY_COINS,
                        studied = true,
                        revealed = true,
                        variant = v
                    )
                )
            }
        }
        state.shopBooks = generateShopBooks(9001L)
    }

    /** Call from the main thread: values are captured first, then written by DataStore off-thread. */
    suspend fun save(state: GameState) {
        val high = state.highScore
        val coins = state.coinsBank
        val owned = state.ownedSkins.joinToString(",")
        val st = state.settings
        val birds = state.totalBirdsDodged
        val coinsTotal = state.totalCoinsCollected
        val missions = encodeMissions(state.missions)
        val bestChill = state.bestByDifficulty[Balance.Difficulty.CHILL] ?: 0
        val bestNormal = state.bestByDifficulty[Balance.Difficulty.NORMAL] ?: 0
        val bestHard = state.bestByDifficulty[Balance.Difficulty.HARD] ?: 0
        val bestInsane = state.bestByDifficulty[Balance.Difficulty.INSANE] ?: 0
        val ach = SaveCodec.encodeAchievements(state.achievements)
        val skills = encodeSkills(state.skills)
        val shopBooks = encodeShopBooks(state.shopBooks)
        val library = encodeLibrary(state.library)
        context.gameDataStore.edit { p ->
            p[PrefKeys.SCHEMA_VERSION] = 5
            p[PrefKeys.HIGH_SCORE] = maxOf(high, bestNormal)
            p[PrefKeys.BEST_CHILL] = bestChill
            p[PrefKeys.BEST_NORMAL] = bestNormal
            p[PrefKeys.BEST_HARD] = bestHard
            p[PrefKeys.BEST_INSANE] = bestInsane
            p[PrefKeys.DIFFICULTY] = st.difficulty.name
            p[PrefKeys.COINS] = coins
            p[PrefKeys.OWNED_SKINS] = owned
            p[PrefKeys.SELECTED_SKIN] = st.selectedSkin
            p[PrefKeys.SOUND] = st.soundEnabled
            p[PrefKeys.VIBRATION] = st.vibrationEnabled
            p[PrefKeys.BUTTON_SCALE] = st.buttonScale
            p[PrefKeys.LEFT_HANDED] = st.leftHanded
            p[PrefKeys.TOTAL_BIRDS] = birds
            p[PrefKeys.TOTAL_COINS] = coinsTotal
            p[PrefKeys.MISSIONS] = missions
            p[PrefKeys.INV_COUNT] = state.invincibilityCount
            p[PrefKeys.TOTAL_DISTANCE] = state.totalDistance
            p[PrefKeys.TOTAL_ENEMIES] = state.totalEnemiesKilled
            p[PrefKeys.TOTAL_INV_USES] = state.totalInvincibilityUses
            p[PrefKeys.TOTAL_NITRO_USES] = state.totalNitroUses
            p[PrefKeys.TOTAL_ARROWS] = state.totalArrowsFired
            p[PrefKeys.TOTAL_BOOKS] = state.totalBooksStudied
            p[PrefKeys.TOTAL_SKILL_LEVELS] = state.totalSkillLevels
            p[PrefKeys.ACHIEVEMENTS] = ach
            p[PrefKeys.SKILLS] = skills
            p[PrefKeys.SHOP_BOOKS] = shopBooks
            p[PrefKeys.LIBRARY] = library
        }
    }

    private fun encodeMissions(missions: List<Mission>): String {
        // format: id:progress:completed:claimed|...
        return missions.joinToString("|") { m ->
            "${m.id}:${m.progress}:${m.completed}:${m.claimed}"
        }
    }

    private fun decodeMissions(s: String, missions: MutableList<Mission>) {
        val parts = s.split("|")
        for (part in parts) {
            val f = part.split(":")
            if (f.size < 4) continue
            val id = f[0]
            val m = missions.find { it.id == id } ?: continue
            m.progress = f[1].toIntOrNull() ?: m.progress
            m.completed = f[2].toBooleanStrictOrNull() ?: m.completed
            m.claimed = f[3].toBooleanStrictOrNull() ?: m.claimed
        }
    }

    private fun encodeSkills(list: List<SkillState>): String =
        list.joinToString("|") { "${it.id}:${it.learned}:${it.level}" }

    private fun decodeSkills(s: String?, list: MutableList<SkillState>) {
        if (s.isNullOrBlank()) return
        for (part in s.split("|")) {
            val f = part.split(":")
            if (f.size < 3) continue
            val sk = list.find { it.id == f[0] } ?: continue
            sk.learned = f[1].toBooleanStrictOrNull() ?: sk.learned
            sk.level = f[2].toIntOrNull() ?: sk.level
        }
    }

    private fun encodeShopBooks(list: List<BookOffer>): String =
        list.joinToString("|") { "${it.id}~${it.name.replace("|"," ").replace("~"," ").replace(":"," ")}~${it.price}~${it.skillId}~${it.variant}" }

    private fun decodeShopBooks(s: String?, out: MutableList<BookOffer>) {
        if (s.isNullOrBlank()) return
        out.clear()
        for (part in s.split("|")) {
            val f = part.split("~")
            if (f.size < 4) continue
            out.add(
                BookOffer(
                    id = f[0], name = f[1], price = f[2].toIntOrNull() ?: Balance.BOOK_PRICE, skillId = f[3],
                    variant = f.getOrNull(4)?.toIntOrNull()?.coerceIn(0, BookArt.VARIANTS - 1) ?: BookArt.legacyVariant(f[0])
                )
            )
        }
    }

    private fun encodeLibrary(list: List<OwnedBook>): String =
        list.joinToString("|") { b ->
            "${b.id}~${b.name.replace("|"," ").replace("~"," ").replace(":"," ")}~${b.skillId}~${b.runsStudied}~${b.requiredRuns}~${b.studied}~${b.revealed}~${b.variant}"
        }

    private fun decodeLibrary(s: String?, out: MutableList<OwnedBook>) {
        if (s.isNullOrBlank()) return
        out.clear()
        for (part in s.split("|")) {
            val f = part.split("~")
            if (f.size < 7) continue
            out.add(
                OwnedBook(
                    id = f[0], name = f[1], skillId = f[2],
                    runsStudied = f[3].toIntOrNull() ?: 0,
                    requiredRuns = f[4].toIntOrNull() ?: Balance.BOOK_STUDY_COINS,
                    studied = f[5].toBooleanStrictOrNull() ?: false,
                    revealed = f[6].toBooleanStrictOrNull() ?: false,
                    variant = f.getOrNull(7)?.toIntOrNull()?.coerceIn(0, BookArt.VARIANTS - 1) ?: BookArt.legacyVariant(f[0])
                )
            )
        }
    }

    private fun migrateMissionsToAchievements(state: GameState) {
        // Map old mission progress into leveled achievements (best-effort).
        fun setProg(id: String, value: Int) {
            val a = state.achievementProgress(id) ?: return
            if (a.progress < value) a.progress = value
        }
        setProg("runner", state.bestByDifficulty.values.maxOrNull() ?: 0)
        setProg("collector", state.totalCoinsCollected)
        setProg("bird_dodger", state.totalBirdsDodged)
        setProg("marathon", state.totalDistance)
        setProg("monster_hunter", state.totalEnemiesKilled)
        setProg("unstoppable", state.totalInvincibilityUses)
        setProg("speed_demon", state.totalNitroUses)
        setProg("archer", state.totalArrowsFired)
        setProg("scholar", state.totalBooksStudied)
        setProg("skill_master", state.totalSkillLevels)
    }
}
