package com.example.dinorunner.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect

/** One character's pre-rendered native-resolution frames, cached once per process. */
class CharacterFrames(
    val idle: List<Bitmap>,
    val run: List<Bitmap>,
    val jump: Bitmap,
    val duck: List<Bitmap>,
    val dead: Bitmap,
    val idleFps: Float,
    val runFps: Float,
    val duckFps: Float,
    val nativeW: Int,
    val nativeH: Int,
    val duckNativeH: Int,
    val preScaled: Boolean = false, // external sheets are already drawn at their own pixel scale
    val displayHeight: Int = 0,
    val pivotX: Float = 0.5f,
    val pivotY: Float = 1f
) {
    val runCount: Int get() = run.size
    val duckCount: Int get() = duck.size
}

/**
 * Lazily pre-renders each character's frames once (first time it is previewed/equipped),
 * so the game loop only blits bitmaps. No per-frame allocation or decoding.
 */
object CharacterSprites {
    private val cache = HashMap<String, CharacterFrames>()
    private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }

    fun frames(spec: CharacterSpec): CharacterFrames =
        cache.getOrPut(spec.id) { build(spec) }

    fun clear() {
        cache.clear()
    }

    /** Renders a palette grid at 1 pixel per grid character (no scaling baked in). */
    fun renderGrid(grid: List<String>, palette: Map<Char, Int>): Bitmap {
        val h = grid.size
        val w = grid.maxOf { it.length }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint().apply { isAntiAlias = false; style = Paint.Style.FILL }
        for (y in grid.indices) {
            val row = grid[y]
            for (x in row.indices) {
                val ch = row[x]
                if (ch == '.') continue
                val color = palette[ch] ?: continue
                p.color = color
                c.drawRect(Rect(x, y, x + 1, y + 1), p)
            }
        }
        return bmp
    }

    private fun build(spec: CharacterSpec): CharacterFrames = when (spec.kind) {
        CharacterArtKind.DINO_SKIN -> buildDino(spec)
        CharacterArtKind.SHEET -> buildSheet(spec)
        else -> buildPainted(spec)
    }

    private fun buildDino(spec: CharacterSpec): CharacterFrames {
        val skin = SKINS.find { it.id == (spec.skinId ?: spec.id) } ?: SKINS.first()
        val pal = Sprites.paletteFor(skin)
        val run1 = renderGrid(Sprites.DINO_RUN1, pal)
        val run2 = renderGrid(Sprites.DINO_RUN2, pal)
        val blink = renderGrid(Sprites.DINO_IDLE_BLINK, pal)
        return CharacterFrames(
            idle = listOf(run1, blink, run2),
            run = listOf(run1, run2),
            jump = renderGrid(Sprites.DINO_JUMP, pal),
            duck = listOf(renderGrid(Sprites.DINO_DUCK1, pal), renderGrid(Sprites.DINO_DUCK2, pal)),
            dead = renderGrid(Sprites.DINO_DEAD, pal),
            idleFps = 3f,
            runFps = spec.runFps,
            duckFps = 10f,
            nativeW = 16,
            nativeH = 15,
            duckNativeH = 12
        )
    }

    private fun buildPainted(spec: CharacterSpec): CharacterFrames {
        val idle = (0 until 2).map { CharacterPainter.render(spec.kind, "idle", it) }
        val run = (0 until spec.runFrames.coerceAtLeast(1)).map { CharacterPainter.render(spec.kind, "run", it) }
        val duck = (0 until spec.duckFrames.coerceAtLeast(1)).map { CharacterPainter.render(spec.kind, "duck", it) }
        return CharacterFrames(
            idle = idle,
            run = run,
            jump = CharacterPainter.render(spec.kind, "jump", 0),
            duck = duck,
            dead = CharacterPainter.render(spec.kind, "dead", 0),
            idleFps = 4f,
            runFps = spec.runFps,
            duckFps = 8f,
            nativeW = CharacterPainter.W,
            nativeH = CharacterPainter.H,
            duckNativeH = CharacterPainter.DUCK_H
        )
    }

    private fun buildSheet(spec: CharacterSpec): CharacterFrames {
        val sheet = CharacterCatalog.sheetBitmap(spec.id) ?: transparent()
        val blank = transparent()

        fun extract(key: String): List<Bitmap> {
            val a = spec.sheetAnims[key] ?: return emptyList()
            val out = ArrayList<Bitmap>(a.count)
            for (i in 0 until a.count) {
                val sx = (a.start + i) * spec.frameW
                val sy = a.row * spec.frameH
                if (sx < 0 || sy < 0 || sx + spec.frameW > sheet.width || sy + spec.frameH > sheet.height) continue
                out.add(Bitmap.createBitmap(sheet, sx, sy, spec.frameW, spec.frameH))
            }
            return out
        }

        val run = extract("run").ifEmpty { listOf(blank) }
        val idle = extract("idle").ifEmpty { run }
        val duck = extract("duck").ifEmpty { run }
        val jump = extract("jump").firstOrNull() ?: run.first()
        val dead = extract("dead").firstOrNull() ?: jump
        return CharacterFrames(
            idle = idle,
            run = run,
            jump = jump,
            duck = duck,
            dead = dead,
            idleFps = spec.sheetAnims["idle"]?.fps ?: 6f,
            runFps = spec.sheetAnims["run"]?.fps ?: spec.runFps,
            duckFps = spec.sheetAnims["duck"]?.fps ?: 8f,
            nativeW = spec.frameW,
            nativeH = spec.frameH,
            duckNativeH = spec.frameH,
            preScaled = true,
            displayHeight = spec.displayHeight,
            pivotX = spec.pivotX,
            pivotY = spec.pivotY
        )
    }

    private fun transparent(): Bitmap {
        val b = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        b.eraseColor(0)
        return b
    }
}
