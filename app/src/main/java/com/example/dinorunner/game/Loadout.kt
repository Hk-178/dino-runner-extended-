package com.example.dinorunner.game

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Pre-run loadout: pick one spell book to bring into the next run, read exactly what each
 * spell does at every level, and spend rare diamonds to upgrade owned books (L1..L5).
 */
@Composable
fun LoadoutPanel(
    player: PlayerSnapshot,
    onEquip: (String) -> Unit,
    onUpgrade: (String) -> Unit,
    onClose: () -> Unit
) {
    val equipped = player.selectedBook()
    PanelScaffold("SPELL LOADOUT", onClose) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelText("COINS ${player.coins}", 8.sp, DinoUi.Dim)
            Spacer(Modifier.width(14.dp))
            DiamondSprite(18.dp)
            Spacer(Modifier.width(4.dp))
            PixelText("${player.diamonds} DIAMONDS", 8.sp)
            Spacer(Modifier.weight(1f))
            PixelText(
                if (equipped != null && equipped.unlocked) "EQUIPPED: ${SpellCatalog.forVariant(equipped.variant).name}" else "NO BOOK EQUIPPED",
                7.sp,
                DinoUi.Dim
            )
        }
        Spacer(Modifier.height(6.dp))
        PixelText("ONE BOOK PER RUN. SEALED BOOKS MUST BE UNLOCKED FIRST.", 6.sp, DinoUi.Dim)
        Spacer(Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            items(SpellCatalog.all().size, key = { "spell_${SpellCatalog.all()[it].variant}" }) { i ->
                val def = SpellCatalog.all()[i]
                val book = player.library.firstOrNull { it.variant == def.variant }
                val skill = player.skill(def.skillId)
                val owned = book != null
                val unlocked = book?.unlocked == true && skill?.learned == true
                val level = if (unlocked) player.bookLevel(book!!) else 0
                val equippedHere = equipped?.variant == def.variant && unlocked
                val nextCost = if (unlocked) SpellCatalog.upgradeCost(level) else 0
                val canUpgrade = unlocked && nextCost > 0 && player.diamonds >= nextCost
                SpellRow(
                    def = def,
                    bookName = book?.name ?: "NOT OWNED",
                    owned = owned,
                    unlocked = unlocked,
                    unlockProgress = book?.unlockProgress ?: 0,
                    unlockGoal = book?.unlockGoal ?: Balance.BookEconomy.ruleFor(def.variant).unlockGoal,
                    unlockLabel = book?.unlockLabel ?: Balance.BookEconomy.ruleFor(def.variant).unlockLabel,
                    level = level,
                    equipped = equippedHere,
                    nextCost = nextCost,
                    canUpgrade = canUpgrade,
                    onEquip = { book?.let { onEquip(it.id) } },
                    onUpgrade = { book?.let { onUpgrade(it.id) } }
                )
            }
            item {
                Spacer(Modifier.height(4.dp))
                PixelText("DIAMONDS DROP RARELY DURING RUNS. BUY NEW BOOKS IN THE SHOP.", 6.sp, DinoUi.Dim)
            }
        }
    }
}

@Composable
private fun SpellRow(
    def: SpellDef,
    bookName: String,
    owned: Boolean,
    unlocked: Boolean,
    unlockProgress: Int,
    unlockGoal: Int,
    unlockLabel: String,
    level: Int,
    equipped: Boolean,
    nextCost: Int,
    canUpgrade: Boolean,
    onEquip: () -> Unit,
    onUpgrade: () -> Unit
) {
    val accent = androidx.compose.ui.graphics.Color(def.color)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pixelFrame(if (equipped) DinoUi.Paper else DinoUi.Soft, if (equipped) accent else DinoUi.Ink, if (equipped) 3.dp else 2.dp)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BookSprite(
                variant = def.variant,
                open = unlocked,
                glow = equipped,
                size = 54.dp,
                glowColor = accent
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                PixelText(def.name, 10.sp, if (owned) DinoUi.Ink else DinoUi.Dim)
                Spacer(Modifier.height(3.dp))
                PixelText("${def.tomeLabel}  -  ${bookName.uppercase()}", 6.sp, DinoUi.Dim)
                Spacer(Modifier.height(4.dp))
                val status = when {
                    !owned -> "LOCKED - BUY THIS BOOK IN THE SHOP"
                    !unlocked -> "OWNED (SEALED) - UNLOCK TO USE"
                    else -> "LEVEL $level/${SpellCatalog.MAX_LEVEL}  " + SpellCatalog.effectSummary(def.variant, level)
                }
                PixelText(status, 6.sp, if (unlocked) accent.copy(alpha = 0.95f) else DinoUi.Dim)
            }
            Spacer(Modifier.width(8.dp))
            when {
                unlocked -> {
                    PixelButton(
                        text = if (equipped) "EQUIPPED" else "EQUIP",
                        onClick = onEquip,
                        filled = equipped,
                        enabled = !equipped,
                        size = 7.sp,
                        minWidth = 76.dp
                    )
                }
                owned -> PixelText("SEALED", 7.sp, DinoUi.Dim)
                else -> PixelText("LOCKED", 7.sp, DinoUi.Dim)
            }
        }
        Spacer(Modifier.height(8.dp))
        PixelText(def.description, 6.sp, DinoUi.Ink.copy(alpha = 0.82f))
        Spacer(Modifier.height(6.dp))
        PixelText("HOW IT WORKS", 6.sp, DinoUi.Dim)
        Spacer(Modifier.height(2.dp))
        PixelText(howItWorks(def.variant), 6.sp, DinoUi.Ink.copy(alpha = 0.72f))

        if (owned && !unlocked) {
            Spacer(Modifier.height(8.dp))
            PixelText("UNLOCK GOAL: ${unlockLabel.uppercase()}", 6.sp, accent)
            Spacer(Modifier.height(4.dp))
            val frac = if (unlockGoal <= 0) 0f else (unlockProgress.toFloat() / unlockGoal.toFloat()).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(10.dp).pixelFrame(DinoUi.Soft, DinoUi.Ink, 1.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth(frac)
                        .height(10.dp)
                        .pixelFrame(accent.copy(alpha = 0.55f), accent, 1.dp)
                ) {}
            }
            Spacer(Modifier.height(3.dp))
            PixelText("$unlockProgress/$unlockGoal", 6.sp, DinoUi.Dim)
        }

        if (unlocked) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (level < SpellCatalog.MAX_LEVEL) {
                    PixelText("NEXT L${level + 1}: ${SpellCatalog.effectSummary(def.variant, level + 1)}", 6.sp, DinoUi.Dim, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    DiamondSprite(14.dp)
                    Spacer(Modifier.width(3.dp))
                    PixelButton(
                        text = if (canUpgrade) "UPGRADE $nextCost" else "NEED $nextCost",
                        onClick = onUpgrade,
                        filled = canUpgrade,
                        enabled = canUpgrade,
                        size = 7.sp,
                        minWidth = 88.dp
                    )
                } else {
                    PixelText("MAX LEVEL - SPELL MASTERED", 6.sp, accent)
                }
            }
        }
    }
}

private fun howItWorks(variant: Int): String = when (variant) {
    0 -> "CALLS METEORS ON THE NEAREST TARGETS AHEAD. EACH IMPACT CLEARS A SMALL BLAST AREA AND PAYS COINS FOR ENEMY KILLS."
    1 -> "SUMMONS LIGHTNING BOLTS ON THE NEAREST TARGETS AHEAD. EACH BOLT STRIKES A TIGHT AREA AT THE TARGET."
    2 -> "FIRES A BEAM FROM YOUR BODY THAT ERASES EVERY OBSTACLE AND ENEMY IN FRONT OF YOU, AND BLOCKS ALL ENEMY SPAWNS FOR A FEW SECONDS."
    3 -> "YOU HOVER ABOVE THE COURSE AND GLIDE THROUGH OBSTACLES AND ENEMIES HARMLESSLY, PULLING IN ALL NEARBY COINS WITH A WIDE MAGNET."
    4 -> "LOOSES A VOLLEY OF LARGE GLOWING ARROWS AT ENEMIES AND BIRDS ON SCREEN. AT LEVEL 5 ARROWS PIERCE ENEMIES AND OBSTACLES."
    else -> "BURSTS A TIDAL SHOCKWAVE AROUND YOU THAT BREAKS EVERYTHING NEARBY AND GRANTS A ONE-HIT SHIELD."
}
