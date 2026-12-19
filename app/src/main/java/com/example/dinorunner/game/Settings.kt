package com.example.dinorunner.game

import android.content.Context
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
}

class GameRepository(private val context: Context) {

    suspend fun loadInto(state: GameState) {
        val prefs = context.gameDataStore.data.first()
        val legacyHigh = prefs[PrefKeys.HIGH_SCORE] ?: 0
        state.highScore = legacyHigh
        state.coinsBank = prefs[PrefKeys.COINS] ?: 0
        val owned = prefs[PrefKeys.OWNED_SKINS] ?: "classic"
        state.ownedSkins = owned.split(",").filter { it.isNotBlank() }.toMutableSet()
        if (state.ownedSkins.isEmpty()) state.ownedSkins.add("classic")
        val selected = prefs[PrefKeys.SELECTED_SKIN] ?: "classic"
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

        // Ensure migrated bests are persisted
        if (prefs[PrefKeys.SCHEMA_VERSION] == null) {
            save(state)
        }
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
        context.gameDataStore.edit { p ->
            p[PrefKeys.SCHEMA_VERSION] = 2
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
}
