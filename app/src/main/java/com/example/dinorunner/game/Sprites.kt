package com.example.dinorunner.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

/**
 * Palette-indexed sprite grids (rows of strings). '.' = transparent, other chars map to colors.
 * Pre-rendered to Bitmaps once per skin and cached. Drawn with nearest-neighbor scaling.
 */
object Sprites {
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }

    // --- Dino palettes by skin id ---
    fun paletteFor(skin: SkinDef): Map<Char, Int> = mapOf(
        '#' to skin.body.toInt(),
        'o' to skin.belly.toInt(),
        'e' to skin.eye.toInt(),
        'x' to 0xFF222222.toInt(),
        'a' to 0xFF64B5F6.toInt() // aura
    )

    // 20x20-ish dino frames (run1, run2, jump, duck1, duck2, dead, idleBlink)
    val DINO_RUN1 = listOf(
        "........####....",
        ".......#eeee#...",
        ".......#eex#....",
        ".......#eeee##..",
        ".......######...",
        "......########..",
        ".#...###oo###...",
        ".#..########....",
        ".##.########....",
        "..#########.....",
        "..########......",
        "...######.......",
        "...##..##.......",
        "...#....#.......",
        "...#....##......"
    )
    val DINO_RUN2 = listOf(
        "........####....",
        ".......#eeee#...",
        ".......#eex#....",
        ".......#eeee##..",
        ".......######...",
        "......########..",
        ".#...###oo###...",
        ".#..########....",
        ".##.########....",
        "..#########.....",
        "..########......",
        "...######.......",
        "...##..##.......",
        "....#..#........",
        "...##..##......."
    )
    val DINO_JUMP = listOf(
        "........####....",
        ".......#eeee#...",
        ".......#eex#....",
        ".......#eeee##..",
        ".......######...",
        "......########..",
        ".#...###oo###...",
        ".##.########....",
        "..##########....",
        "..#########.....",
        "...########.....",
        "...##.##........",
        "...#...#........",
        "..##...##.......",
        "................"
    )
    val DINO_DUCK1 = listOf(
        "................",
        "................",
        "................",
        "................",
        "................",
        "##....########..",
        ".##.########ee#.",
        "..#########eex#.",
        "..###oo########.",
        "...##########...",
        "....##..##......",
        "....#....#......"
    )
    val DINO_DUCK2 = listOf(
        "................",
        "................",
        "................",
        "................",
        "................",
        "##....########..",
        ".##.########ee#.",
        "..#########eex#.",
        "..###oo########.",
        "...##########...",
        "....#...#.......",
        "...##..##......."
    )
    val DINO_DEAD = listOf(
        "........####....",
        ".......#eeee#...",
        ".......#exe#....",
        ".......#eeee##..",
        ".......######...",
        "......########..",
        ".#...###oo###...",
        ".#..########....",
        ".##.########....",
        "..#########.....",
        "..########......",
        "...######.......",
        "...##..##.......",
        "...#....#.......",
        "...#....##......"
    )
    val DINO_IDLE_BLINK = listOf(
        "........####....",
        ".......#eeee#...",
        ".......#ee-#....",
        ".......#eeee##..",
        ".......######...",
        "......########..",
        ".#...###oo###...",
        ".#..########....",
        ".##.########....",
        "..#########.....",
        "..########......",
        "...######.......",
        "...##..##.......",
        "...#....#.......",
        "...#....##......"
    )
    val DINO_AURA = listOf(
        "......aaaa......",
        "....aa....aa....",
        "...a........a...",
        "..a..........a..",
        "..a..........a..",
        "...a........a...",
        "....aa....aa....",
        "......aaaa......"
    )

    val CACTUS_SMALL = listOf(
        "...##...",
        "..####..",
        "..####..",
        "#.####.#",
        "#######.",
        "#.####..",
        "..####..",
        "..####..",
        "..####..",
        "..####.."
    )
    val CACTUS_LARGE = listOf(
        "...###...",
        "..#####..",
        "..#####..",
        "#.#####.#",
        "#########",
        "#########",
        "#.#####.#",
        "..#####..",
        "..#####..",
        "..#####..",
        "..#####..",
        "..#####.."
    )
    val BIRD1 = listOf(
        "......##........",
        ".....####.......",
        "....######......",
        "...#########....",
        "######oo#######.",
        "......####..##..",
        "......##........"
    )
    val BIRD2 = listOf(
        "......##........",
        "......####......",
        "......######....",
        "...#########....",
        "######oo#######.",
        "....####....##..",
        "..####.........."
    )

    val CLOUD = listOf(
        ".....####......",
        "...########....",
        "..##########...",
        ".############..",
        "##############.",
        "##############."
    )

    data class SpriteSet(
        val run1: Bitmap,
        val run2: Bitmap,
        val jump: Bitmap,
        val duck1: Bitmap,
        val duck2: Bitmap,
        val dead: Bitmap,
        val blink: Bitmap,
        val aura: Bitmap,
        val cactusSmall: Bitmap,
        val cactusLarge: Bitmap,
        val bird1: Bitmap,
        val bird2: Bitmap,
        val cloud: Bitmap
    )

    private val cache = mutableMapOf<String, SpriteSet>()

    fun get(skin: SkinDef): SpriteSet = cache.getOrPut(skin.id) {
        val pal = paletteFor(skin)
        val cactusPal = mapOf('#' to 0xFF5A7A52.toInt(), 'o' to 0xFF3F5A3A.toInt())
        val birdPal = mapOf('#' to 0xFF6A6A6A.toInt(), 'o' to 0xFFE0A040.toInt())
        val cloudPal = mapOf('#' to 0xFFDFE7EE.toInt())
        SpriteSet(
            run1 = render(DINO_RUN1, pal, 4),
            run2 = render(DINO_RUN2, pal, 4),
            jump = render(DINO_JUMP, pal, 4),
            duck1 = render(DINO_DUCK1, pal, 4),
            duck2 = render(DINO_DUCK2, pal, 4),
            dead = render(DINO_DEAD, pal, 4),
            blink = render(DINO_IDLE_BLINK, pal, 4),
            aura = render(DINO_AURA, pal, 4),
            cactusSmall = render(CACTUS_SMALL, cactusPal, 4),
            cactusLarge = render(CACTUS_LARGE, cactusPal, 4),
            bird1 = render(BIRD1, birdPal, 4),
            bird2 = render(BIRD2, birdPal, 4),
            cloud = render(CLOUD, cloudPal, 4)
        )
    }

    fun render(grid: List<String>, palette: Map<Char, Int>, scale: Int): Bitmap {
        val h = grid.size
        val w = grid.maxOf { it.length }
        val bmp = Bitmap.createBitmap(w * scale, h * scale, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
        for (y in grid.indices) {
            val row = grid[y]
            for (x in row.indices) {
                val ch = row[x]
                if (ch == '.') continue
                val color = palette[ch] ?: continue
                p.color = color
                c.drawRect(Rect(x * scale, y * scale, (x + 1) * scale, (y + 1) * scale), p)
            }
        }
        return bmp
    }

    fun draw(canvas: Canvas, bmp: Bitmap, dst: RectF) {
        canvas.drawBitmap(bmp, null, dst, paint)
    }
}
