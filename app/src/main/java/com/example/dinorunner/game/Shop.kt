package com.example.dinorunner.game

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun ShopPanel(
    state: GameState,
    onBuySkin: (SkinDef) -> Unit,
    onBuyInvincibility: () -> Unit,
    onBuyBook: (BookOffer) -> Unit,
    onClose: () -> Unit
) {
    state.uiTick
    val tab = remember { mutableStateOf(0) } // 0 skins,1 items,2 books
    PanelScaffold("SHOP", onClose) {
        PixelText("COINS: ${state.coinsBank}", 11.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton("SKINS", { tab.value = 0 }, filled = tab.value == 0, size = 8.sp, minWidth = 84.dp)
            PixelButton("ITEMS", { tab.value = 1 }, filled = tab.value == 1, size = 8.sp, minWidth = 84.dp)
            PixelButton("BOOKS", { tab.value = 2 }, filled = tab.value == 2, size = 8.sp, minWidth = 84.dp)
        }
        Spacer(Modifier.height(10.dp))
        when (tab.value) {
            0 -> SkinsTab(state, onBuySkin)
            1 -> ItemsTab(state, onBuyInvincibility)
            else -> BooksTab(state, onBuyBook)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.SkinsTab(state: GameState, onBuy: (SkinDef) -> Unit) {
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = true), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(SKINS, key = { it.id }) { skin ->
            val owned = state.ownedSkins.contains(skin.id)
            val selected = state.settings.selectedSkin == skin.id
            val affordable = state.coinsBank >= skin.price
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pixelFrame(if (selected) DinoUi.Soft else DinoUi.Paper, DinoUi.Ink, 2.dp)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(34.dp)
                        .background(Color(skin.body))
                        .border(2.dp, DinoUi.Ink)
                        .padding(6.dp)
                        .background(Color(skin.belly))
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    PixelText(skin.name.uppercase(), 11.sp)
                    Spacer(Modifier.height(4.dp))
                    PixelText(
                        when {
                            selected -> "EQUIPPED"
                            owned -> "OWNED"
                            else -> "${skin.price} COINS"
                        },
                        8.sp,
                        DinoUi.Dim
                    )
                }
                PixelButton(
                    text = when {
                        selected -> "EQUIPPED"
                        owned -> "EQUIP"
                        affordable -> "BUY"
                        else -> "LOCKED ${skin.price}"
                    },
                    onClick = { onBuy(skin) },
                    filled = !selected && !owned && affordable,
                    enabled = !selected && (owned || affordable),
                    size = 9.sp,
                    minWidth = 96.dp
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.ItemsTab(state: GameState, onBuyInvincibility: () -> Unit) {
    val affordable = state.coinsBank >= Balance.INVINCIBILITY_PRICE
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pixelFrame(DinoUi.Paper, DinoUi.Ink, 2.dp)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(34.dp).pixelFrame(DinoUi.Soft, DinoUi.Ink, 2.dp), contentAlignment = Alignment.Center) {
                PixelText("INV", 8.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                PixelText("INVINCIBILITY", 10.sp)
                Spacer(Modifier.height(4.dp))
                PixelText("5S RAM SHIELD  OWNED x${state.invincibilityCount}", 7.sp, DinoUi.Dim)
            }
            PixelButton(
                text = if (affordable) "BUY ${Balance.INVINCIBILITY_PRICE}" else "LOCKED ${Balance.INVINCIBILITY_PRICE}",
                onClick = onBuyInvincibility,
                filled = affordable,
                enabled = affordable,
                size = 8.sp,
                minWidth = 96.dp
            )
        }
        PixelText("NITRO IS FOUND IN RUNS", 7.sp, DinoUi.Dim)
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.BooksTab(state: GameState, onBuyBook: (BookOffer) -> Unit) {
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = true), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PixelText("MYSTIC BOOKS (REFRESH EACH RUN)", 7.sp, DinoUi.Dim)
            Spacer(Modifier.height(6.dp))
        }
        val books = state.shopBooks.toList()
        items(books.size, key = { books[it].id }) { i ->
            val b = books[i]
            val affordable = state.coinsBank >= b.price
            Row(
                modifier = Modifier.fillMaxWidth().pixelFrame(DinoUi.Paper, DinoUi.Ink, 2.dp).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    PixelText(b.name.uppercase(), 9.sp)
                    Spacer(Modifier.height(4.dp))
                    PixelText("MYSTERY SKILL  ${b.price}C", 7.sp, DinoUi.Dim)
                }
                PixelButton(
                    text = if (affordable) "BUY ${b.price}" else "LOCKED ${b.price}",
                    onClick = { onBuyBook(b) },
                    filled = affordable,
                    enabled = affordable,
                    size = 8.sp,
                    minWidth = 96.dp
                )
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            PixelText("LIBRARY", 9.sp)
            Spacer(Modifier.height(6.dp))
        }
        val lib = state.library.toList()
        if (lib.isEmpty()) {
            item { PixelText("NO BOOKS YET.", 7.sp, DinoUi.Dim) }
        } else {
            items(lib.size, key = { lib[it].id }) { i ->
                val b = lib[i]
                val status = when {
                    b.revealed && b.studied -> "MASTERED"
                    b.studied -> "READY"
                    else -> "STUDY ${b.runsStudied}/${b.requiredRuns} COINS"
                }
                Row(
                    modifier = Modifier.fillMaxWidth().pixelFrame(DinoUi.Soft, DinoUi.Ink, 2.dp).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        PixelText(b.name.uppercase(), 8.sp)
                        Spacer(Modifier.height(4.dp))
                        PixelText(status, 7.sp, DinoUi.Dim)
                    }
                    if (b.revealed) PixelText("OPEN", 8.sp, DinoUi.Dim)
                }
            }
        }
    }
}

@Composable
fun AchievementsPanel(
    state: GameState,
    onClaim: (String) -> Unit,
    onOpenCollection: () -> Unit = {},
    onClose: () -> Unit
) {
    state.uiTick
    PanelScaffold("ACHIEVEMENTS", onClose) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PixelText("BADGES ${AchievementLogic.earnedBadgeCount(state)}/${AchievementLogic.totalBadges()}", 8.sp, DinoUi.Dim)
                    Spacer(Modifier.weight(1f))
                    PixelButton("COLLECTION", onOpenCollection, size = 8.sp)
                }
            }
            items(ACHIEVEMENTS, key = { it.id }) { def ->
                val p = state.achievementProgress(def.id) ?: AchievementProgress(def.id)
                val maxed = p.isMaxed(def)
                val target = p.currentTarget(def)
                val fraction = if (maxed) 1f else (p.progress.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                val canClaim = p.canClaim(def)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .pixelFrame(DinoUi.Paper, DinoUi.Ink, 2.dp)
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            PixelText(def.title.uppercase(), 10.sp)
                            Spacer(Modifier.height(4.dp))
                            PixelText(def.description.uppercase(), 7.sp, DinoUi.Dim)
                        }
                        when {
                            canClaim -> PixelButton("CLAIM +${p.rewardForLevel(p.level)}", { onClaim(def.id) }, filled = true, size = 8.sp)
                            maxed -> PixelText("MAX", 9.sp)
                            else -> PixelText("LV${p.level + 1}/5", 9.sp, DinoUi.Dim)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    PixelProgress(fraction)
                    Spacer(Modifier.height(6.dp))
                    val shown = minOf(p.progress, target)
                    PixelText(if (maxed) "DONE" else "$shown/$target", 7.sp, DinoUi.Dim)
                }
            }
        }
    }
}

@Composable
fun SettingsPanel(
    state: GameState,
    onChange: (GameSettings) -> Unit,
    onClose: () -> Unit
) {
    val settings = state.settings
    PanelScaffold("SETTINGS", onClose) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingRow("SOUND") {
                PixelToggle(settings.soundEnabled) { onChange(settings.copy(soundEnabled = it)) }
            }
            SettingRow("VIBRATION") {
                PixelToggle(settings.vibrationEnabled) { onChange(settings.copy(vibrationEnabled = it)) }
            }
            SettingRow("CONTROLS") {
                PixelButton(
                    text = if (settings.leftHanded) "LEFT" else "RIGHT",
                    onClick = { onChange(settings.copy(leftHanded = !settings.leftHanded)) },
                    minWidth = 96.dp
                )
            }
            SettingRow("BUTTON SIZE") {
                val pct = (settings.buttonScale * 100).roundToInt()
                PixelStepper(
                    valueLabel = "$pct%",
                    onMinus = { onChange(settings.copy(buttonScale = stepScale(settings.buttonScale, -0.1f))) },
                    onPlus = { onChange(settings.copy(buttonScale = stepScale(settings.buttonScale, 0.1f))) }
                )
            }
            SettingRow("DIFFICULTY") {
                val order = Balance.Difficulty.entries
                PixelButton(
                    text = settings.difficulty.label,
                    onClick = {
                        val cur = settings.difficulty
                        var idx = (order.indexOf(cur) + 1) % order.size
                        var next = order[idx]
                        val bestNormal = state.bestByDifficulty[Balance.Difficulty.NORMAL] ?: 0
                        val bestHard = state.bestByDifficulty[Balance.Difficulty.HARD] ?: 0
                        var guard = 0
                        while (!Balance.isDifficultyUnlocked(next, bestNormal, bestHard) && guard < 8) {
                            idx = (idx + 1) % order.size
                            next = order[idx]
                            guard++
                        }
                        onChange(settings.copy(difficulty = next))
                    },
                    minWidth = 96.dp
                )
            }
        }
    }
}

private fun stepScale(current: Float, delta: Float): Float =
    (((current + delta) * 10f).roundToInt() / 10f).coerceIn(0.7f, 1.4f)

@Composable
private fun SettingRow(label: String, control: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        PixelText(label, 10.sp, modifier = Modifier.weight(1f))
        control()
    }
}
