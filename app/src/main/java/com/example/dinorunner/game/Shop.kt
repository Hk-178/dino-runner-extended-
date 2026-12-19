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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun ShopPanel(state: GameState, onBuy: (SkinDef) -> Unit, onClose: () -> Unit) {
    state.uiTick // re-read when skins change
    PanelScaffold("SHOP", onClose) {
        PixelText("COINS: ${state.coinsBank}", 11.sp)
        Spacer(Modifier.height(10.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            else -> "LOCKED"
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
}

@Composable
fun AchievementsPanel(state: GameState, onClaim: (String) -> Unit, onClose: () -> Unit) {
    state.uiTick // re-read when progress or claims change
    PanelScaffold("ACHIEVEMENTS", onClose) {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.missions, key = { it.id }) { m ->
                val fraction = m.progress.toFloat() / m.target.toFloat()
                Column(
                    Modifier
                        .fillMaxWidth()
                        .pixelFrame(DinoUi.Paper, DinoUi.Ink, 2.dp)
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            PixelText(m.title.uppercase(), 10.sp)
                            Spacer(Modifier.height(4.dp))
                            PixelText(m.description.uppercase(), 7.sp, DinoUi.Dim)
                        }
                        when {
                            m.claimed -> PixelText("DONE", 9.sp)
                            m.completed -> PixelButton(
                                "CLAIM +${m.reward}",
                                { onClaim(m.id) },
                                filled = true,
                                size = 8.sp
                            )
                            else -> PixelText("${minOf(m.progress, m.target)}/${m.target}", 9.sp, DinoUi.Dim)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PixelProgress(fraction)
                }
            }
        }
    }
}

@Composable
fun SettingsPanel(
    state: GameState,
    onChange: (GameSettings) -> Unit,
    onOpenSprites: () -> Unit,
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
            SettingRow("SPRITES") {
                PixelButton("VIEW", onOpenSprites, minWidth = 96.dp)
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
