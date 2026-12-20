package com.example.dinorunner.game

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Immutable UI snapshot for shop/collection/loadout/characters screens. */
data class AchievementUi(
    val id: String,
    val progress: Int,
    val level: Int,
    val notifiedLevel: Int,
    val earnedAt: List<Long>,
    val earnedStat: List<Int>,
    val setBonusClaimed: Boolean
)

data class SkillUi(val id: String, val learned: Boolean, val level: Int)

data class OwnedBookUi(
    val id: String,
    val name: String,
    val skillId: String,
    val variant: Int,
    val studied: Boolean,
    val revealed: Boolean,
    val unlocked: Boolean = true,
    val unlockProgress: Int = 0,
    val unlockGoal: Int = 0,
    val unlockLabel: String = ""
)

data class BookOfferUi(
    val id: String,
    val name: String,
    val price: Int,
    val skillId: String,
    val variant: Int
)

data class PlayerSnapshot(
    val coins: Int = 0,
    val diamonds: Int = 0,
    val invCount: Int = 0,
    val ownedSkins: Set<String> = setOf("classic"),
    val selectedSkin: String = "classic",
    val selectedBookId: String? = null,
    val achievements: List<AchievementUi> = emptyList(),
    val skills: List<SkillUi> = emptyList(),
    val library: List<OwnedBookUi> = emptyList(),
    val shopBooks: List<BookOfferUi> = emptyList(),
    val testUnlock: Boolean = false
) {
    fun achievement(id: String): AchievementUi? = achievements.find { it.id == id }
    fun skill(id: String): SkillUi? = skills.find { it.id == id }
    fun bookById(id: String): OwnedBookUi? = library.find { it.id == id }
    fun selectedBook(): OwnedBookUi? = selectedBookId?.let { id -> library.find { it.id == id } }
    fun bookLevel(book: OwnedBookUi): Int = skill(book.skillId)?.level?.coerceIn(1, SpellCatalog.MAX_LEVEL) ?: 1
    fun canAffordCoins(price: Int): Boolean = coins >= price
    fun canAffordDiamonds(price: Int): Boolean = diamonds >= price
}

/** Single source of truth for player-facing UI. */
class PlayerStore {
    private val _state = MutableStateFlow(PlayerSnapshot())
    val state: StateFlow<PlayerSnapshot> = _state.asStateFlow()

    fun publishFrom(gs: GameState) {
        _state.value = PlayerSnapshot(
            coins = gs.coinsBank,
            diamonds = gs.diamonds,
            invCount = gs.invincibilityCount,
            ownedSkins = gs.ownedSkins.toSet(),
            selectedSkin = gs.settings.selectedSkin,
            selectedBookId = gs.selectedBookId,
            achievements = gs.achievements.map {
                AchievementUi(it.id, it.progress, it.level, it.notifiedLevel, it.earnedAt.toList(), it.earnedStat.toList(), it.setBonusClaimed)
            },
            skills = gs.skills.map { SkillUi(it.id, it.learned, it.level) },
            library = gs.library.map { b ->
                val rule = Balance.BookEconomy.ruleFor(b.variant)
                val (prog, goal) = bookUnlockProgress(gs, b)
                OwnedBookUi(b.id, b.name, b.skillId, b.variant, b.studied, b.revealed, b.unlocked, prog, goal, rule.unlockLabel)
            },
            shopBooks = gs.shopBooks.map { BookOfferUi(it.id, it.name, it.price, it.skillId, it.variant) },
            testUnlock = gs.testUnlock
        )
    }
}
