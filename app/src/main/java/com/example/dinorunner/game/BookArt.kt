package com.example.dinorunner.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min
import kotlin.math.sin

/**
 * Original custom pixel-art books inspired by the supplied reference covers:
 * red clasped tome, purple gold-trim spellbook, dark rune book and open starfield atlas,
 * plus an emerald grimoire and azure codex for a total of 6 evenly distributed variants.
 * Every book keeps a persistent variant id, and supports closed / open / glow states.
 */
object BookArt {
    const val VARIANTS = 6

    data class Palette(
        val cover: Color,
        val coverLight: Color,
        val coverDark: Color,
        val trim: Color,
        val trimLight: Color,
        val pages: Color,
        val pagesDark: Color,
        val emblem: Color,
        val gem: Color
    )

    val palettes: List<Palette> = listOf(
        // 0 - Red clasped tome
        Palette(Color(0xFF8E1B1B), Color(0xFFC62828), Color(0xFF520D0D), Color(0xFFE6B34A), Color(0xFFFFE9A8),
            Color(0xFFF3E5C8), Color(0xFFCDBB92), Color(0xFFFFD54F), Color(0xFFE53935)),
        // 1 - Purple spellbook
        Palette(Color(0xFF4A1E6E), Color(0xFF7B3FA6), Color(0xFF2A0F42), Color(0xFFE0C36A), Color(0xFFFFF0B8),
            Color(0xFFEDE3F5), Color(0xFFC7B3DA), Color(0xFFB388FF), Color(0xFFE040FB)),
        // 2 - Dark rune book (glowing cyan runes)
        Palette(Color(0xFF17263A), Color(0xFF274765), Color(0xFF0A121E), Color(0xFF78909C), Color(0xFFCFD8DC),
            Color(0xFFDDEAF2), Color(0xFF9FB6C6), Color(0xFF4DD0E1), Color(0xFF00E5FF)),
        // 3 - Starfield atlas (open pages are a night sky)
        Palette(Color(0xFF0D1B3A), Color(0xFF1B2F5E), Color(0xFF060C1E), Color(0xFFE6B34A), Color(0xFFFFE9A8),
            Color(0xFF0B1230), Color(0xFF060A1C), Color(0xFF7FE7FF), Color(0xFFFFF59D)),
        // 4 - Emerald grimoire
        Palette(Color(0xFF1B5E20), Color(0xFF2E7D32), Color(0xFF0D3511), Color(0xFFD4AF37), Color(0xFFFFE9A8),
            Color(0xFFF1F8E9), Color(0xFFC5D6B8), Color(0xFFFFD54F), Color(0xFF69F0AE)),
        // 5 - Azure codex
        Palette(Color(0xFF123A6B), Color(0xFF1E5AA8), Color(0xFF092040), Color(0xFFB0BEC5), Color(0xFFECEFF1),
            Color(0xFFE8F1FA), Color(0xFFB6C8DA), Color(0xFFE3F2FD), Color(0xFF40C4FF))
    )

    val labels: List<String> = listOf("RED TOME", "PURPLE SPELLBOOK", "RUNE BOOK", "STARFIELD ATLAS", "EMERALD GRIMOIRE", "AZURE CODEX")

    fun palette(variant: Int): Palette = palettes[((variant % VARIANTS) + VARIANTS) % VARIANTS]
    fun label(variant: Int): String = labels[((variant % VARIANTS) + VARIANTS) % VARIANTS]

    /** Stable fallback for legacy saves that stored no variant. */
    fun legacyVariant(seedText: String): Int = (seedText.hashCode() and 0x7fffffff) % VARIANTS
}

/**
 * Draws a pixel book sprite. [open] fans the pages, [glow] adds a soft study/reveal halo.
 * [timeMs] animates the halo/sparkle pulse when non-zero.
 */
@Composable
fun BookSprite(
    variant: Int,
    modifier: Modifier = Modifier,
    open: Boolean = false,
    glow: Boolean = false,
    size: Dp = 56.dp,
    timeMs: Long = 0L
) {
    val pal = BookArt.palette(variant)
    val v = ((variant % BookArt.VARIANTS) + BookArt.VARIANTS) % BookArt.VARIANTS
    Canvas(modifier.then(Modifier.size(size))) {
        val cell = min(this.size.width, this.size.height) / 28f
        val ox = (this.size.width - cell * 28f) / 2f
        val oy = (this.size.height - cell * 28f) / 2f
        val pulse = if (timeMs > 0L) (sin(timeMs * 0.008).toFloat() + 1f) * 0.5f else 0.7f

        fun r(x: Int, y: Int, w: Int, h: Int, c: Color) {
            drawRect(c, Offset(ox + x * cell, oy + y * cell), Size(w * cell + 0.35f, h * cell + 0.35f))
        }

        fun line(x1: Int, y1: Int, x2: Int, y2: Int, w: Int, c: Color) {
            drawLine(c, Offset(ox + (x1 + 0.5f) * cell, oy + (y1 + 0.5f) * cell),
                Offset(ox + (x2 + 0.5f) * cell, oy + (y2 + 0.5f) * cell), strokeWidth = w * cell)
        }

        // ---- glow / study halo behind the book
        if (glow) {
            val halo = pal.emblem.copy(alpha = 0.16f + 0.20f * pulse)
            r(2, 2, 24, 24, halo)
            r(4, 0, 20, 28, halo.copy(alpha = halo.alpha * 0.55f))
            val spark = pal.trimLight.copy(alpha = 0.65f + 0.35f * pulse)
            r(1, 4, 1, 1, spark); r(26, 6, 1, 1, spark); r(2, 23, 1, 1, spark)
            r(25, 24, 1, 1, spark); r(14, 0, 1, 1, spark); r(14, 27, 1, 1, spark)
        }

        if (open) {
            // shadow on the ground
            r(6, 25, 18, 2, Color(0x33000000))
            // cover edges under the pages
            r(1, 8, 13, 18, pal.coverDark)
            r(14, 8, 13, 18, pal.coverDark)
            r(2, 7, 12, 18, pal.cover)
            r(14, 7, 12, 18, pal.cover)

            val left = Path().apply {
                moveTo(ox + 3 * cell, oy + 8 * cell)
                lineTo(ox + 13 * cell, oy + 10 * cell)
                lineTo(ox + 13 * cell, oy + 24 * cell)
                lineTo(ox + 3 * cell, oy + 26 * cell)
                close()
            }
            val right = Path().apply {
                moveTo(ox + 15 * cell, oy + 10 * cell)
                lineTo(ox + 25 * cell, oy + 8 * cell)
                lineTo(ox + 25 * cell, oy + 26 * cell)
                lineTo(ox + 15 * cell, oy + 24 * cell)
                close()
            }
            // page edge thickness
            drawPath(left, pal.pagesDark)
            drawPath(right, pal.pagesDark)
            val leftIn = Path().apply {
                moveTo(ox + 3.5f * cell, oy + 8 * cell)
                lineTo(ox + 12.5f * cell, oy + 10 * cell)
                lineTo(ox + 12.5f * cell, oy + 23 * cell)
                lineTo(ox + 3.5f * cell, oy + 25 * cell)
                close()
            }
            val rightIn = Path().apply {
                moveTo(ox + 15.5f * cell, oy + 10 * cell)
                lineTo(ox + 24.5f * cell, oy + 8 * cell)
                lineTo(ox + 24.5f * cell, oy + 25 * cell)
                lineTo(ox + 15.5f * cell, oy + 23 * cell)
                close()
            }
            drawPath(leftIn, pal.pages)
            drawPath(rightIn, pal.pages)
            // spine + page gutter shading
            r(13, 9, 2, 16, pal.coverDark)
            r(14, 10, 1, 14, pal.trim)
            r(4, 9, 1, 15, pal.coverLight.copy(alpha = 0.35f))
            r(23, 9, 1, 15, pal.coverLight.copy(alpha = 0.35f))

            if (v == 3) {
                // Starfield pages: night sky, constellation lines, glowing stars
                for (page in 0..1) {
                    val bx = if (page == 0) 4 else 16
                    val dir = if (page == 0) 1 else -1
                    // star dots
                    r(bx + 1 * dir + (if (page == 0) 0 else 5), 11, 1, 1, Color.White)
                    r(bx + 3 * dir + (if (page == 0) 0 else 5), 14, 1, 1, pal.emblem)
                    r(bx + 1 * dir + (if (page == 0) 0 else 5), 17, 1, 1, pal.gem)
                    r(bx + 2 * dir + (if (page == 0) 0 else 5), 21, 1, 1, Color.White)
                    r(bx + 4 * dir + (if (page == 0) 0 else 5), 19, 1, 1, pal.emblem)
                    r(bx + 4 * dir + (if (page == 0) 0 else 5), 12, 1, 1, pal.trimLight)
                }
                // constellation lines
                line(7, 14, 10, 18, 1, pal.emblem.copy(alpha = 0.8f))
                line(19, 13, 22, 17, 1, pal.emblem.copy(alpha = 0.8f))
                line(20, 18, 23, 14, 1, pal.trimLight.copy(alpha = 0.8f))
                // glowing gold rim on the pages
                line(3, 8, 13, 10, 1, pal.trim)
                line(14, 10, 25, 8, 1, pal.trim)
            } else {
                // Hand-written rune lines on the pages
                for (page in 0..1) {
                    val x0 = if (page == 0) 5 else 17
                    for (row in 0 until 5) {
                        val y = 12 + row * 2
                        r(x0, y, 5, 1, pal.pagesDark)
                        if (row % 2 == 0) r(x0 + 1, y, 2, 1, pal.emblem.copy(alpha = 0.85f))
                    }
                    r(x0 + 1, 13, 3, 3, pal.trim.copy(alpha = 0.9f))
                }
                // glowing rune circle floating above the gutter
                r(13, 4, 2, 2, pal.gem)
                r(11, 6, 6, 1, pal.emblem)
                r(12, 3, 4, 1, pal.emblem)
            }
            // spine highlight
            r(13, 10, 1, 14, Color(0x33FFFFFF))
            if (glow) {
                val sparks = pal.emblem.copy(alpha = 0.6f + 0.4f * pulse)
                r(5, 5 + (pulse * 2).toInt(), 1, 1, sparks)
                r(22, 5, 1, 1, sparks)
                r(14, 2, 1, 1, pal.trimLight)
            }
            return@Canvas
        }

        // ---- closed book
        // drop shadow
        r(8, 26, 17, 1, Color(0x22000000))
        r(23, 6, 2, 21, Color(0x22000000))
        // back cover edge
        r(7, 5, 17, 21, pal.coverDark)
        // page block peeking on the right
        r(21, 6, 4, 19, pal.pages)
        r(23, 8, 1, 15, pal.pagesDark)
        r(24, 8, 1, 15, pal.pages)
        r(21, 24, 4, 1, pal.pagesDark)
        // front cover
        r(6, 4, 16, 21, pal.cover)
        // spine
        r(4, 4, 4, 21, pal.coverDark)
        r(4, 6, 4, 1, pal.trim)
        r(4, 13, 4, 1, pal.trim)
        r(4, 20, 4, 1, pal.trim)
        r(5, 5, 1, 19, pal.coverLight.copy(alpha = 0.45f))
        // cover highlight strip + shaded right edge
        r(8, 5, 2, 19, pal.coverLight)
        r(20, 5, 1, 19, pal.coverDark.copy(alpha = 0.55f))
        // gold corner trims
        r(9, 5, 4, 1, pal.trim)
        r(9, 23, 4, 1, pal.trim)
        r(19, 5, 2, 1, pal.trim)
        r(19, 23, 2, 1, pal.trim)
        r(9, 6, 1, 2, pal.trim)
        r(9, 21, 1, 2, pal.trim)
        r(20, 6, 1, 2, pal.trim)
        r(20, 21, 1, 2, pal.trim)
        // clasp
        r(19, 12, 5, 4, pal.trim)
        r(20, 13, 3, 2, pal.trim)
        r(21, 13, 1, 2, pal.trimLight)

        // cover emblem per variant
        when (v) {
            0 -> { // gold diamond + red gem
                r(13, 9, 2, 2, pal.trim)
                r(12, 11, 4, 2, pal.trim)
                r(11, 13, 6, 2, pal.trim)
                r(12, 15, 4, 2, pal.trim)
                r(13, 17, 2, 2, pal.trim)
                r(13, 12, 2, 4, pal.emblem)
                r(13, 13, 2, 2, pal.gem)
            }
            1 -> { // crescent moon + violet gem
                r(11, 10, 2, 7, pal.emblem)
                r(13, 10, 3, 2, pal.emblem)
                r(16, 12, 1, 2, pal.emblem)
                r(13, 15, 3, 2, pal.emblem)
                r(14, 12, 2, 2, pal.gem)
                r(17, 10, 1, 1, pal.trimLight)
                r(17, 15, 1, 1, pal.trimLight)
            }
            2 -> { // glowing rune circle
                r(12, 10, 4, 1, pal.emblem)
                r(12, 17, 4, 1, pal.emblem)
                r(11, 11, 1, 6, pal.emblem)
                r(16, 11, 1, 6, pal.emblem)
                r(13, 12, 2, 4, pal.emblem)
                r(13, 13, 2, 2, pal.gem)
                r(10, 9, 2, 1, pal.emblem); r(16, 9, 2, 1, pal.emblem)
                r(10, 18, 2, 1, pal.emblem); r(16, 18, 2, 1, pal.emblem)
                r(18, 8, 1, 1, pal.gem)
            }
            3 -> { // constellation
                r(11, 10, 2, 2, pal.emblem)
                r(14, 12, 2, 2, pal.trimLight)
                r(13, 15, 2, 2, pal.emblem)
                r(16, 9, 1, 1, pal.gem)
                r(11, 17, 1, 1, pal.trimLight)
                line(12, 11, 15, 13, 1, pal.trim)
                line(15, 13, 13, 16, 1, pal.trim)
                r(18, 10, 1, 1, pal.emblem)
            }
            4 -> { // golden tree
                r(13, 13, 2, 5, pal.trim)
                r(11, 10, 6, 3, pal.emblem)
                r(12, 9, 4, 1, pal.emblem)
                r(10, 12, 8, 1, pal.emblem)
                r(12, 15, 1, 1, pal.trim)
                r(15, 15, 1, 1, pal.trim)
                r(13, 10, 2, 2, pal.gem)
            }
            else -> { // azure compass star
                r(13, 9, 2, 9, pal.trimLight)
                r(9, 13, 9, 2, pal.trimLight)
                r(12, 12, 4, 4, pal.emblem)
                r(13, 13, 2, 2, pal.gem)
                r(11, 11, 1, 1, pal.trim)
                r(16, 11, 1, 1, pal.trim)
                r(11, 16, 1, 1, pal.trim)
                r(16, 16, 1, 1, pal.trim)
            }
        }
        // small top spine ornament
        r(11, 6, 6, 1, pal.trim)
        r(13, 6, 2, 1, pal.gem)
    }
}

/** In-run reveal animation shown when a book finishes studying and levels the Arrow skill. */
@Composable
fun SkillRevealOverlay(state: GameState, modifier: Modifier = Modifier) {
    val ms = state.revealMs
    if (ms <= 0f) return
    val total = 2200f
    val t = (1f - (ms / total)).coerceIn(0f, 1f) // 0 -> 1 over the animation lifetime
    val open = t > 0.30f
    val pop = when {
        t < 0.25f -> 0.6f + (t / 0.25f) * 0.5f
        t < 0.45f -> 1.1f - ((t - 0.25f) / 0.20f) * 0.1f
        else -> 1f
    }
    val alpha = if (t > 0.82f) ((1f - t) / 0.18f).coerceIn(0f, 1f) else 1f
    val nowMs = System.currentTimeMillis()
    androidx.compose.foundation.layout.Box(modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            // soft scrim + radial rays behind the book
            drawRect(Color(0x33202020).copy(alpha = 0.40f * alpha))
            val cx = size.width / 2f
            val cy = size.height * 0.44f
            val rays = 12
            for (i in 0 until rays) {
                val ang = (i * (Math.PI * 2 / rays) + t * 1.4).toFloat()
                val len = size.height * (0.30f + 0.06f * sin(nowMs * 0.01 + i).toFloat())
                val col = if (i % 2 == 0) Color(0xFFFFD54F) else Color(0xFF7FE7FF)
                drawLine(
                    col.copy(alpha = 0.35f * alpha),
                    Offset(cx, cy),
                    Offset(cx + kotlin.math.cos(ang).toFloat() * len, cy + kotlin.math.sin(ang).toFloat() * len * 0.72f),
                    strokeWidth = 4f
                )
            }
        }
        androidx.compose.foundation.layout.Column(
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            modifier = Modifier.padding(0.dp)
        ) {
            BookSprite(
                variant = state.revealVariant,
                open = open,
                glow = true,
                size = (128f * pop).dp,
                timeMs = nowMs
            )
            Spacer14()
            val title = if (state.revealMastered) "MASTERED! +120 COINS" else "ARROW FROM GOD  LV ${state.revealLevel}"
            PixelText(title, 11.sp, Color(0xFF535353).copy(alpha = alpha), align = androidx.compose.ui.text.style.TextAlign.Center)
            if (state.revealBookName.isNotBlank()) {
                PixelText(state.revealBookName.uppercase(), 7.sp, Color(0xFF9B9B9B).copy(alpha = alpha), align = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Spacer14() {
    androidx.compose.foundation.layout.Spacer(Modifier.height(10.dp))
}
