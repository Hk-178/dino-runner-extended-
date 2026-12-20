package com.example.dinorunner.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Original code-drawn pixel sprites for pickups (shield / slow / double jump / magnet / nitro)
 * and the rare diamond currency, in the same 16px nearest-neighbour style as the characters.
 * Bitmaps are rendered lazily once at native resolution and cached; the game loop only blits.
 */
object PowerUpArt {
    private const val N = 16

    private val SHIELD_GRID = listOf(
        "................",
        "....OOOOOOOO....",
        "...OBBBBBBBBO...",
        "..OBAAAAAAAAO...",
        "..OBAWWGGWABO...",
        "..OBAWGGGGABO...",
        "..OBAWWGGWABO...",
        "..OBAAAAAAAAO...",
        "...OBAAAAAAO....",
        "...OBAAAAABO....",
        "....OBAAAABO....",
        "....OBAAAABO....",
        ".....OBAABO.....",
        ".....OBAABO.....",
        "......OAAO......",
        ".......OO......."
    )

    private val SLOW_GRID = listOf(
        "................",
        "..OOOOOOOOOOOO..",
        "..OBBBBBBBBBBO..",
        "..OACCCCCCCCAO..",
        "..OACCYYYYCCAO..",
        "...OACCYYCCAO...",
        "....OACYYCAO....",
        ".....OACCAO.....",
        "......OOOO......",
        ".....OACCAO.....",
        "....OACYYCAO....",
        "...OACCYYCCAO...",
        "..OACYYYYYYCAO..",
        "..OAAAAAAAAAAO..",
        "..OOOOOOOOOOOO..",
        "................"
    )

    private val DOUBLE_JUMP_GRID = listOf(
        ".......OO.......",
        "......OBBO......",
        ".....OBBBBO.....",
        "....OBBBBBBO....",
        "...OBBBBBBBBO...",
        "..OBBBOOOOBBBO..",
        "..OBBO....OBBO..",
        "...OO..OO..OO...",
        ".......OBO......",
        "......OBBBO.....",
        ".....OBBBBBO....",
        "....OBBBBBBBO...",
        "...OBBBOOOOBBBO.",
        "...OBBO....OBBO.",
        "....OO......OO..",
        "................"
    )

    private val MAGNET_GRID = listOf(
        "................",
        "..OOOO....OOOO..",
        ".OBBBBO..OBBBBO.",
        ".OAAAABOOBBAAAAO",
        "OAAAAAAOOAAAAAAO",
        "OAAAACCOOCAAAAAO",
        "OAAACCCOOCCCAAAO",
        "OAAACCOOOOCCAAAO",
        "OAAACCOOOOCCAAAO",
        "OAAACCOOOOCCAAAO",
        "OAAACCOOOOCCAAAO",
        ".OAACCOOOOCCAAO.",
        ".OOOOOOOOOOOOOO.",
        "..OOOOOOOOOOOO..",
        "................",
        "................"
    )

    private val NITRO_GRID = listOf(
        ".......OO.......",
        "......OYYO......",
        ".....OYYYO......",
        "....OYYWWYO.....",
        "....OYYWYYO.....",
        "...OYYYYYOO.....",
        "...OYYYYYOOO....",
        "..OYYYYYWWYYO...",
        "..OYYYYYYWYYYO..",
        "..OOYYYYYYYOO...",
        "...OOYYYYYOO....",
        "....OYYYYYO.....",
        "....OYYYYO......",
        ".....OYYO.......",
        ".....OYYO.......",
        "......OO........"
    )

    private val DIAMOND_GRID = listOf(
        "................",
        "......OOOO......",
        ".....OWBBWO.....",
        "....OWBAABWO....",
        "...OWBAAABABO...",
        "..OWBAAAAAAABO..",
        "..OBBAAAAAACCO..",
        "...OBBAAACCO....",
        "....OBBACCO.....",
        ".....OBACO......",
        "......OCO.......",
        ".......O........",
        "................",
        "................",
        "................",
        "................"
    )

    private val SHIELD_PAL = mapOf(
        'O' to 0xFF0D1B2A.toInt(), 'A' to 0xFF1E88E5.toInt(), 'B' to 0xFF64B5F6.toInt(),
        'W' to 0xFFFFFFFF.toInt(), 'G' to 0xFFFFD54F.toInt()
    )
    private val SLOW_PAL = mapOf(
        'O' to 0xFF2A1240.toInt(), 'A' to 0xFF7B3FA6.toInt(), 'B' to 0xFFB388FF.toInt(),
        'C' to 0xFF4A1E6E.toInt(), 'Y' to 0xFFFFD54F.toInt()
    )
    private val JUMP_PAL = mapOf(
        'O' to 0xFF103018.toInt(), 'B' to 0xFF66BB6A.toInt()
    )
    private val MAGNET_PAL = mapOf(
        'O' to 0xFF1A1A24.toInt(), 'A' to 0xFFE53935.toInt(), 'B' to 0xFFCFD8DC.toInt(),
        'C' to 0xFF8E1B1B.toInt()
    )
    private val NITRO_PAL = mapOf(
        'O' to 0xFF3A1206.toInt(), 'Y' to 0xFFFF7043.toInt(), 'W' to 0xFFFFF176.toInt()
    )
    private val COIN_X2_GRID = listOf(
        "................",
        "....OOOOOO......",
        "..OOYYYYYYOO....",
        ".OYYYYYYYYYYO...",
        ".OYYOYYYYOYYO...",
        "OYYYOOOYYYYYYO..",
        "OYYYYYOYYYYYYO..",
        "OYYYYOYYYYYYYO..",
        "OYYYOYYYYYYYYO..",
        "OYYOOOOOYYYYYO..",
        "OYYYYYYYYYYYYO..",
        ".OYYOYYOYYOYO...",
        ".OYYOOYOOYYOO...",
        "..OOYYYYYYOO....",
        "....OOOOOO......",
        "................"
    )
    private val COIN_X2_PAL = mapOf(
        'O' to 0xFF7A4A00.toInt(), 'Y' to 0xFFFFD54F.toInt()
    )
    private val DIAMOND_PAL = mapOf(
        'O' to 0xFF0A2A3A.toInt(), 'W' to 0xFFFFFFFF.toInt(), 'B' to 0xFF80DEEA.toInt(),
        'A' to 0xFF00BCD4.toInt(), 'C' to 0xFF006064.toInt()
    )

    private val cache = HashMap<String, Bitmap>()
    private val blitPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
    private val dst = RectF()

    private fun renderGrid(grid: List<String>, palette: Map<Char, Int>, key: String): Bitmap =
        cache.getOrPut(key) {
            val bmp = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
            for (y in 0 until N) {
                val row = grid.getOrElse(y) { "" }
                for (x in 0 until N) {
                    val col = palette[row.getOrNull(x) ?: '.'] ?: continue
                    p.color = col
                    c.drawRect(Rect(x, y, x + 1, y + 1), p)
                }
            }
            bmp
        }

    fun bitmap(type: PowerUpType): Bitmap = when (type) {
        PowerUpType.SHIELD -> renderGrid(SHIELD_GRID, SHIELD_PAL, "shield")
        PowerUpType.SLOW_MO -> renderGrid(SLOW_GRID, SLOW_PAL, "slow")
        PowerUpType.DOUBLE_JUMP -> renderGrid(DOUBLE_JUMP_GRID, JUMP_PAL, "jump")
        PowerUpType.MAGNET -> renderGrid(MAGNET_GRID, MAGNET_PAL, "magnet")
        PowerUpType.NITRO -> renderGrid(NITRO_GRID, NITRO_PAL, "nitro")
        PowerUpType.COIN_X2 -> renderGrid(COIN_X2_GRID, COIN_X2_PAL, "coinx2")
    }

    fun diamondBitmap(): Bitmap = renderGrid(DIAMOND_GRID, DIAMOND_PAL, "diamond")

    /** Draws a sprite centred on (cx, cy) with nearest-neighbour scaling; no allocations. */
    fun drawCentered(canvas: Canvas, bmp: Bitmap, cx: Float, cy: Float, sizePx: Float, alpha: Int = 255) {
        val half = sizePx / 2f
        dst.set(cx - half, cy - half, cx + half, cy + half)
        blitPaint.alpha = alpha.coerceIn(0, 255)
        canvas.drawBitmap(bmp, null, dst, blitPaint)
        blitPaint.alpha = 255
    }

    fun draw(canvas: Canvas, type: PowerUpType, cx: Float, cy: Float, sizePx: Float, alpha: Int = 255) {
        drawCentered(canvas, bitmap(type), cx, cy, sizePx, alpha)
    }

    fun drawDiamond(canvas: Canvas, cx: Float, cy: Float, sizePx: Float, alpha: Int = 255) {
        drawCentered(canvas, diamondBitmap(), cx, cy, sizePx, alpha)
    }

    fun nativeSize(): Int = N
}

/** Compose wrapper for showing a pixel pickup sprite in panels/buttons. */
@Composable
fun PowerUpSprite(type: PowerUpType, size: Dp, modifier: Modifier = Modifier) {
    ComposeCanvas(modifier.then(Modifier.size(size))) {
        drawIntoCanvas { c ->
            val side = minOf(this.size.width, this.size.height)
            PowerUpArt.draw(
                c.nativeCanvas, type,
                cx = this.size.width / 2f,
                cy = this.size.height / 2f,
                sizePx = side
            )
        }
    }
}

@Composable
fun DiamondSprite(size: Dp, modifier: Modifier = Modifier) {
    ComposeCanvas(modifier.then(Modifier.size(size))) {
        drawIntoCanvas { c ->
            val side = minOf(this.size.width, this.size.height)
            PowerUpArt.drawDiamond(c.nativeCanvas, this.size.width / 2f, this.size.height / 2f, side)
        }
    }
}

/** Small pixel diamond drawn straight in a Compose DrawScope (e.g. inline HUD/panel icons). */
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDiamondIcon(cx: Float, cy: Float, side: Float, alpha: Float = 1f) {
    val cell = side / PowerUpArt.nativeSize()
    val ox = cx - side / 2f
    val oy = cy - side / 2f
    val grid = listOf(
        "......OOOO......",
        ".....OWBBWO.....",
        "....OWBAABWO....",
        "...OWBAAABABO...",
        "..OWBAAAAAAABO..",
        "..OBBAAAAAACCO..",
        "...OBBAAACCO....",
        "....OBBACCO.....",
        ".....OBACO......",
        "......OCO.......",
        ".......O........"
    )
    val pal = mapOf(
        'O' to Color(0xFF0A2A3A), 'W' to Color.White, 'B' to Color(0xFF80DEEA),
        'A' to Color(0xFF00BCD4), 'C' to Color(0xFF006064)
    )
    for (y in grid.indices) {
        for (x in grid[y].indices) {
            val col = pal[grid[y][x]] ?: continue
            drawRect(col.copy(alpha = col.alpha * alpha), Offset(ox + x * cell, oy + (y + 2) * cell), Size(cell + 0.3f, cell + 0.3f))
        }
    }
}
