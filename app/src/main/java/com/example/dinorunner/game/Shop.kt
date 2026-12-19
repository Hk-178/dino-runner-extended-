package com.example.dinorunner.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun ShopPanel(
    player: PlayerSnapshot,
    onBuyCharacter: (CharacterSpec) -> Unit,
    onBuyInvincibility: () -> Unit,
    onBuyBook: (BookOfferUi) -> Unit,
    onClose: () -> Unit
) {
    val tab = remember { mutableStateOf(0) } // 0 characters, 1 items, 2 books
    PanelScaffold("SHOP", onClose) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelText("COINS: ${player.coins}", 10.sp, modifier = Modifier.weight(1f))
            DiamondSprite(18.dp)
            Spacer(Modifier.width(4.dp))
            PixelText("${player.diamonds}", 10.sp)
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PixelButton("CHARACTERS", { tab.value = 0 }, filled = tab.value == 0, size = 8.sp, minWidth = 100.dp)
            PixelButton("ITEMS", { tab.value = 1 }, filled = tab.value == 1, size = 8.sp, minWidth = 84.dp)
            PixelButton("BOOKS", { tab.value = 2 }, filled = tab.value == 2, size = 8.sp, minWidth = 84.dp)
        }
        Spacer(Modifier.height(10.dp))
        when (tab.value) {
            0 -> CharactersShopTab(player, onBuyCharacter)
            1 -> ItemsTab(player, onBuyInvincibility)
            else -> BooksTab(player, onBuyBook)
        }
    }
}

@Composable
private fun ColumnScope.ItemsTab(player: PlayerSnapshot, onBuyInvincibility: () -> Unit) {
    val affordable = player.coins >= Balance.INVINCIBILITY_PRICE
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
                PixelText("5S RAM SHIELD  OWNED x${player.invCount}", 7.sp, DinoUi.Dim)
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
        PixelText("PICKUPS IN RUNS: SHIELD, SLOW, 2X JUMP, MAGNET, NITRO AND RARE DIAMONDS.", 7.sp, DinoUi.Dim)
        Spacer(Modifier.height(4.dp))
        PixelText("DIAMONDS UPGRADE YOUR SPELL BOOKS IN THE LOADOUT.", 7.sp, DinoUi.Dim)
    }
}

@Composable
private fun ColumnScope.BooksTab(player: PlayerSnapshot, onBuyBook: (BookOfferUi) -> Unit) {
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = true), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            PixelText("SPELL BOOKS (NEW OFFERS EACH RUN) - ONE SPELL PER TOME", 7.sp, DinoUi.Dim)
            Spacer(Modifier.height(6.dp))
        }
        val books = player.shopBooks
        if (books.isEmpty()) {
            item { PixelText("NEW BOOKS ARRIVE AFTER YOUR NEXT RUN.", 7.sp, DinoUi.Dim) }
        }
        items(books.size, key = { "shop_${books[it].id}" }) { i ->
            val b = books[i]
            val def = SpellCatalog.forVariant(b.variant)
            val affordable = player.coins >= b.price
            val accent = androidx.compose.ui.graphics.Color(def.color)
            Column(
                modifier = Modifier.fillMaxWidth().pixelFrame(DinoUi.Paper, DinoUi.Ink, 2.dp).padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BookSprite(variant = b.variant, open = false, glow = false, size = 52.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        PixelText(def.name, 9.sp, accent.copy(alpha = 0.95f))
                        Spacer(Modifier.height(2.dp))
                        PixelText("${b.name.uppercase()}  -  ${def.tomeLabel}", 6.sp, DinoUi.Dim)
                        Spacer(Modifier.height(4.dp))
                        PixelText(def.description, 6.sp, DinoUi.Ink.copy(alpha = 0.8f))
                        Spacer(Modifier.height(4.dp))
                        PixelText("L1: ${SpellCatalog.effectSummary(b.variant, 1)}", 6.sp, DinoUi.Dim)
                    }
                    Spacer(Modifier.width(8.dp))
                    PixelButton(
                        text = if (affordable) "BUY ${b.price}" else "NEED ${b.price}",
                        onClick = { onBuyBook(b) },
                        filled = affordable,
                        enabled = affordable,
                        size = 8.sp,
                        minWidth = 88.dp
                    )
                }
            }
        }
        item {
            Spacer(Modifier.height(6.dp))
            PixelText("OWNED BOOKS ARE EQUIPPED AND UPGRADED WITH DIAMONDS IN SPELL LOADOUT ON THE HOME SCREEN.", 6.sp, DinoUi.Dim)
        }
    }
}

@Composable
fun SettingsPanel(
    state: GameState,
    onChange: (GameSettings) -> Unit,
    onCheckUpdates: () -> Unit,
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
                        while (!state.testUnlock && !Balance.isDifficultyUnlocked(next, bestNormal, bestHard) && guard < 8) {
                            idx = (idx + 1) % order.size
                            next = order[idx]
                            guard++
                        }
                        onChange(settings.copy(difficulty = next))
                    },
                    minWidth = 96.dp
                )
            }
            SettingRow("UPDATES") {
                PixelButton("CHECK", onCheckUpdates, minWidth = 96.dp)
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
