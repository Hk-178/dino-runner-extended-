package com.example.dinorunner.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BadgeTier(val label: String, val frame: Color, val highlight: Color, val shadow: Color)

val BADGE_TIERS: List<BadgeTier> = listOf(
    BadgeTier("WOOD", Color(0xFF8D6E63), Color(0xFFD7CCC8), Color(0xFF5D4037)),
    BadgeTier("STONE", Color(0xFF9E9E9E), Color(0xFFF5F5F5), Color(0xFF616161)),
    BadgeTier("BRONZE", Color(0xFFCD7F32), Color(0xFFFFE0B2), Color(0xFF8C4A1E)),
    BadgeTier("SILVER", Color(0xFFC0C0C0), Color(0xFFFFFFFF), Color(0xFF808080)),
    BadgeTier("GOLD", Color(0xFFFFD54F), Color(0xFFFFFDE7), Color(0xFFC79100))
)

private val BADGE_MASK = listOf(
    "..############..",
    ".##############.",
    "################",
    "################",
    "################",
    "################",
    "################",
    "################",
    "################",
    "################",
    ".##############.",
    "..############..",
    "...##########...",
    "....########....",
    ".....######.....",
    "......####......"
)

private fun inBadgeMask(x: Int, y: Int): Boolean =
    y in BADGE_MASK.indices && x in BADGE_MASK[y].indices && BADGE_MASK[y][x] == '#'

private fun nearBadgeEdge(x: Int, y: Int): Boolean {
    for (dy in -2..2) for (dx in -2..2) {
        if ((dx != 0 || dy != 0) && !inBadgeMask(x + dx, y + dy)) return true
    }
    return false
}

private val BADGE_ICONS: Map<String, List<String>> = mapOf(
    "runner" to listOf(
        "........",
        "....###.",
        "...###..",
        "..###...",
        ".#####..",
        "########",
        "........",
        "........"
    ),
    "marathon" to listOf(
        "...#....",
        "..###...",
        ".#####..",
        "...#....",
        "...#....",
        "..###...",
        ".#####..",
        "........"
    ),
    "collector" to listOf(
        "..####..",
        ".######.",
        "##.##.##",
        "##.##.##",
        "##.##.##",
        "##.##.##",
        ".######.",
        "..####.."
    ),
    "bird_dodger" to listOf(
        "........",
        "...##...",
        "..#..#..",
        ".#####..",
        "#######.",
        "..###...",
        "...#....",
        "........"
    ),
    "monster_hunter" to listOf(
        ".######.",
        "########",
        "#.##.##.",
        "########",
        ".######.",
        "..#..#..",
        "..#..#..",
        "........"
    ),
    "unstoppable" to listOf(
        "########",
        "#......#",
        "#.####.#",
        "#.####.#",
        ".#.##.#.",
        "..####..",
        "...##...",
        "........"
    ),
    "speed_demon" to listOf(
        "....###.",
        "...###..",
        "..###...",
        ".######.",
        "...###..",
        "..###...",
        ".###....",
        "........"
    ),
    "archer" to listOf(
        "......##",
        ".....##.",
        "....##..",
        "...#....",
        "..#.#...",
        ".#...#..",
        "#.......",
        "........"
    ),
    "scholar" to listOf(
        ".######.",
        "#..#...#",
        "#......#",
        "#..#...#",
        "#......#",
        "#..#...#",
        ".######.",
        "........"
    ),
    "skill_master" to listOf(
        "...##...",
        "...##...",
        ".######.",
        "########",
        ".######.",
        "..####..",
        ".##..##.",
        "........"
    ),
    "collector_chars" to listOf(
        "..##....",
        "..##....",
        ".####...",
        "..##....",
        ".####...",
        "#.##.#..",
        "..##....",
        "........"
    ),
    "unlucky" to listOf(
        "..####..",
        ".#....#.",
        "#..##..#",
        "#.#..#.#",
        "#......#",
        "#..##..#",
        ".#....#.",
        "..####.."
    ),
    "diamond_hunter" to listOf(
        "...##...",
        "..####..",
        ".######.",
        "########",
        ".######.",
        "..####..",
        "...##...",
        "........"
    ),
    "spellcaster" to listOf(
        "...#....",
        "..###...",
        ".#####..",
        "..###...",
        "...#....",
        "..#.#...",
        ".#...#..",
        "........"
    ),
    "book_master" to listOf(
        ".######.",
        ".#....#.",
        ".#.##.#.",
        ".#....#.",
        ".#.##.#.",
        ".#....#.",
        ".######.",
        "........"
    ),
    "night_owl" to listOf(
        "...###..",
        "..#.....",
        ".#...#..",
        ".#..###.",
        ".#...#..",
        "..#.....",
        "...###..",
        "........"
    )
)

/** Draws a genuine pixel badge: 16x16 silhouette, tier-coloured frame, 8x8 achievement icon. */
@Composable
fun PixelBadge(
    achievementId: String,
    tier: Int,
    earned: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp
) {
    Canvas(modifier.size(size)) {
        val cell = minOf(this.size.width, this.size.height) / 16f
        val ox = (this.size.width - cell * 16f) / 2f
        val oy = (this.size.height - cell * 16f) / 2f
        val t = BADGE_TIERS[tier.coerceIn(0, BADGE_TIERS.lastIndex)]
        val icon = BADGE_ICONS[achievementId]
        for (y in 0 until 16) {
            for (x in 0 until 16) {
                if (!inBadgeMask(x, y)) continue
                val topLeft = Offset(ox + x * cell, oy + y * cell)
                val sz = Size(cell + 0.4f, cell + 0.4f)
                if (!earned) {
                    drawRect(Color(0xFF444444).copy(alpha = 0.34f), topLeft, sz)
                    continue
                }
                val edge = nearBadgeEdge(x, y)
                val col = if (edge) {
                    when {
                        x + y <= 11 -> t.highlight
                        x + y >= 21 -> t.shadow
                        else -> t.frame
                    }
                } else {
                    Color(0xFF303030)
                }
                drawRect(col, topLeft, sz)
            }
        }
        if (earned && icon != null) {
            val ix = 4
            val iy = 4
            for (ry in icon.indices) {
                for (cx in icon[ry].indices) {
                    if (icon[ry][cx] != '#') continue
                    val gx = ix + cx
                    val gy = iy + ry
                    if (!inBadgeMask(gx, gy)) continue
                    drawRect(t.highlight, Offset(ox + gx * cell, oy + gy * cell), Size(cell + 0.4f, cell + 0.4f))
                }
            }
        }
    }
}

private fun isMaxed(p: AchievementUi?, def: AchievementDef): Boolean = (p?.level ?: 0) >= def.targets.size
private fun currentTarget(p: AchievementUi?, def: AchievementDef): Int =
    if (isMaxed(p, def)) def.targets.last() else def.targets[p?.level ?: 0]
private fun canClaim(p: AchievementUi?, def: AchievementDef): Boolean =
    !isMaxed(p, def) && (p?.progress ?: 0) >= def.targets[p?.level ?: 0]
private fun rewardForLevel(levelIndex: Int): Int = Balance.ACHIEVEMENT_REWARDS.getOrElse(levelIndex) { 400 }

@Composable
fun CollectionPanel(
    player: PlayerSnapshot,
    onClaim: (String) -> Unit,
    onClose: () -> Unit
) {
    val earnedCount = player.achievements.sumOf { it.level.coerceAtMost(5) }
    val total = AchievementLogic.totalBadges()
    var selected by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val claimable = ACHIEVEMENTS.count { def -> canClaim(player.achievement(def.id), def) }

    fun claimAndAdvance(id: String) {
        onClaim(id)
        val def = ACHIEVEMENTS.find { it.id == id } ?: return
        val p = player.achievement(id)
        val sel = selected
        if (sel != null && sel.first == id) {
            val nextTier = ((p?.level ?: 0) + 1).coerceAtMost(def.targets.lastIndex)
            selected = id to nextTier
        }
    }

    PanelScaffold("COLLECTION", onClose) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelText("BADGES $earnedCount/$total", 9.sp)
            Spacer(Modifier.weight(1f))
            val sets = ACHIEVEMENTS.count { def ->
                (player.achievement(def.id)?.level ?: 0) >= def.targets.size
            }
            PixelText("SETS COMPLETE $sets/${ACHIEVEMENTS.size}", 7.sp, DinoUi.Dim)
        }
        Spacer(Modifier.height(4.dp))
        PixelText(
            if (claimable > 0) "ACHIEVEMENTS & BADGES - $claimable READY TO CLAIM" else "ACHIEVEMENTS & BADGES - TAP A BADGE FOR DETAILS",
            6.sp,
            if (claimable > 0) DinoUi.Ink else DinoUi.Dim
        )
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(ACHIEVEMENTS, key = { it.id }) { def ->
                    val p = player.achievement(def.id)
                    val maxed = isMaxed(p, def)
                    val target = currentTarget(p, def)
                    val progress = p?.progress ?: 0
                    val level = p?.level ?: 0
                    val fraction = if (maxed) 1f else (progress.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val claimableRow = canClaim(p, def)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .pixelFrame(if (claimableRow) DinoUi.Paper else DinoUi.Soft, DinoUi.Ink, 2.dp)
                            .padding(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                PixelText(def.title.uppercase(), 8.sp)
                                Spacer(Modifier.height(2.dp))
                                PixelText("${def.description.uppercase()}  -  LV ${level}/${def.targets.size}", 6.sp, DinoUi.Dim)
                            }
                            when {
                                claimableRow -> PixelButton(
                                    text = "CLAIM +${rewardForLevel(level)}",
                                    onClick = { claimAndAdvance(def.id) },
                                    filled = true,
                                    size = 7.sp,
                                    minWidth = 86.dp
                                )
                                maxed -> PixelText("MAXED", 7.sp, DinoUi.Dim)
                                else -> PixelText("NEXT $target", 6.sp, DinoUi.Dim)
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        PixelProgress(fraction)
                        Spacer(Modifier.height(3.dp))
                        val shown = minOf(progress, target)
                        PixelText(if (maxed) "COMPLETE  $shown/$target" else "PROGRESS $shown/$target", 6.sp, DinoUi.Dim)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (tier in def.targets.indices) {
                                val earned = tier < level
                                val t = BADGE_TIERS[tier]
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .clickable { selected = def.id to tier }
                                        .padding(2.dp)
                                ) {
                                    PixelBadge(
                                        achievementId = def.id,
                                        tier = tier,
                                        earned = earned,
                                        size = 36.dp
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    PixelText(
                                        text = if (earned) t.label else "???",
                                        size = 5.sp,
                                        color = if (earned) DinoUi.Ink else DinoUi.Dim,
                                        align = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val sel = selected
            if (sel != null) {
                val def = ACHIEVEMENTS.find { it.id == sel.first }
                if (def != null) {
                    BadgeDetailCard(
                        def = def,
                        tier = sel.second,
                        player = player,
                        onClaim = { claimAndAdvance(def.id) },
                        onDismiss = { selected = null },
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
            }
        }
    }
}

@Composable
private fun BadgeDetailCard(
    def: AchievementDef,
    tier: Int,
    player: PlayerSnapshot,
    onClaim: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = player.achievement(def.id)
    val level = p?.level ?: 0
    val progress = p?.progress ?: 0
    val earned = tier < level
    val target = def.targets[tier]
    val earnedAt = p?.earnedAt?.getOrNull(tier) ?: 0L
    val earnedStat = p?.earnedStat?.getOrNull(tier) ?: progress
    val claimableNow = canClaim(p, def)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xCC242424))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth(0.72f)
                .pixelFrame(DinoUi.Paper, DinoUi.Ink, 3.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PixelBadge(def.id, tier, earned, size = 72.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    PixelText(if (earned) def.title.uppercase() else "???", 13.sp)
                    Spacer(Modifier.height(4.dp))
                    PixelText(
                        if (earned) "${BADGE_TIERS[tier].label} BADGE" else "LOCKED ${BADGE_TIERS[tier].label} BADGE",
                        7.sp,
                        DinoUi.Dim
                    )
                }
                PixelButton("X", onDismiss, size = 9.sp)
            }
            Spacer(Modifier.height(12.dp))
            PixelText("HOW TO EARN", 7.sp, DinoUi.Dim)
            Spacer(Modifier.height(3.dp))
            PixelText("${def.description.uppercase()} - REACH $target", 8.sp)
            Spacer(Modifier.height(10.dp))
            PixelText("DATE EARNED", 7.sp, DinoUi.Dim)
            Spacer(Modifier.height(3.dp))
            val dateText = when {
                !earned -> "NOT EARNED YET"
                earnedAt <= 0L -> "EARLIER VERSION"
                else -> remember(earnedAt) {
                    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(earnedAt)).uppercase()
                }
            }
            PixelText(dateText, 8.sp)
            Spacer(Modifier.height(10.dp))
            PixelText("STAT AT TIME", 7.sp, DinoUi.Dim)
            Spacer(Modifier.height(3.dp))
            PixelText(
                when {
                    earned -> "$earnedStat"
                    progress >= target -> "READY - CLAIM BELOW"
                    else -> "CURRENT ${minOf(progress, target)}/$target"
                },
                8.sp
            )
            if (claimableNow) {
                Spacer(Modifier.height(12.dp))
                PixelButton(
                    text = "CLAIM +${rewardForLevel(level)} COINS",
                    onClick = onClaim,
                    filled = true,
                    size = 9.sp
                )
            }
        }
    }
}
