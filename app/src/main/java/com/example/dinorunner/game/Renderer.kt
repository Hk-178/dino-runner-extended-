package com.example.dinorunner.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

private val spritePaint = android.graphics.Paint().apply { isFilterBitmap = false; isAntiAlias = false }
private val spriteDst = android.graphics.RectF()
private val hudPaint = android.graphics.Paint().apply {
    isAntiAlias = true
    textSize = 24f
    color = android.graphics.Color.WHITE
    typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
}
private val hudToastPaint = android.graphics.Paint().apply {
    isAntiAlias = true
    textSize = 34f
    color = android.graphics.Color.argb(240, 55, 55, 55)
    typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
    textAlign = android.graphics.Paint.Align.CENTER
}

fun DrawScope.renderGame(state: GameState) {
    val w = size.width
    val h = size.height
    state.ensureWorld(w, h)

    val night = state.nightFactor
    val skyTop = lerpColor(Color(0xFFF7F7F7), Color(0xFF0F1A2B), night)
    val skyBottom = lerpColor(Color(0xFFE8F1F8), Color(0xFF1B2E45), night)
    val groundColor = lerpColor(Color(0xFF8D8D8D), Color(0xFF9AA7B5), night)
    val groundFill = lerpColor(Color(0xFFEFE8D8), Color(0xFF1E2A22), night)
    val mountainFar = lerpColor(Color(0xFFD7DDE2), Color(0xFF223247), night)
    val mountainNear = lerpColor(Color(0xFFC2CAD2), Color(0xFF2D425C), night)

    // sky
    drawRect(color = skyBottom)
    drawRect(color = skyTop, size = Size(w, h * 0.55f))

    // stars & moon
    if (night > 0.01f) {
        val starAlpha = (night * 0.9f).coerceIn(0f, 1f)
        for (s in state.stars) {
            val tw = (sin((state.scoreAccum * 0.05f + s.phase).toDouble()).toFloat() * 0.3f + 0.7f)
            drawCircle(Color.White.copy(alpha = starAlpha * tw), radius = s.r, center = Offset(s.x % w, s.y))
        }
        // moon
        val mx = w * 0.82f
        val my = h * 0.18f
        drawCircle(Color(0xFFF4F1C9).copy(alpha = night), radius = 34f, center = Offset(mx, my))
        drawCircle(skyTop.copy(alpha = night), radius = 28f, center = Offset(mx + 14f, my - 6f))
    }

    // clouds
    val cloudColor = lerpColor(Color(0xFFDFE7EE), Color(0xFF6B7F95), night * 0.7f)
    for (c in state.clouds) drawCloud(c.x, c.y, c.scale, cloudColor)

    // INSANE storm build: darker sky tint / flicker
    if (state.thunderDark > 0f) {
        val warnFlicker = if (state.thunders.any { it.warnMs > 0f }) ((sin((state.scoreAccum * 0.2f).toDouble()).toFloat() * 0.5f + 0.5f) * 0.05f) else 0f
        drawRect(Color(0xFF0B1020).copy(alpha = (state.thunderDark + warnFlicker).coerceIn(0f, 0.35f)))
    }

    // far mountains
    drawMountains(w, h, state, mountainFar, 0.08f, 90f, 0.18f, MountainLayer.FAR)
    drawMountains(w, h, state, mountainNear, 0.16f, 60f, 0.30f, MountainLayer.NEAR)

    // ground
    val gy = state.groundTop()
    drawRect(groundFill, topLeft = Offset(0f, gy), size = Size(w, h - gy))
    drawLine(groundColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 3f)

    // ground details (parallax)
    drawGroundDetails(state, w, gy, groundColor)

    // coins
    for (c in state.coinsOnField) drawCoin(c)

    // powerups (pixel sprites) + rare diamonds
    for (p in state.powerUps) drawPowerUp(p, state)
    drawDiamonds(state)

    // obstacles
    for (o in state.obstacles) drawObstacle(o, night)

    // enemies
    for (e in state.enemies) drawEnemy(e, night)

    // spell effects behind the dino? laser is drawn from the dino body, so after the dino below.
    drawSpellGroundFx(state)

    // dino
    drawDino(state)
    drawSpellFrontFx(state)
    if (LatencyProbe.pendingDraw) {
        val d = state.dino
        if (!d.onGround || d.ducking) LatencyProbe.onDrawIfPending(if (d.ducking) "DUCK" else "JUMP")
    }

    // arrows
    drawArrows(state)

    // particles
    for (p in state.particles) {
        drawCircle(
            color = Color(p.color).copy(alpha = p.alpha * 0.9f),
            radius = p.size,
            center = Offset(p.x, p.y)
        )
    }

    // enemy edge warning
    drawEnemyWarning(state)
    // insane thunder strikes
    drawThunder(state)

    // thunder strike flash (2-3 frame style, fades ~150ms)
    if (state.thunderFlashMs > 0f) {
        val a = (state.thunderFlashMs / Balance.Thunder.FLASH_MS).coerceIn(0f, 1f)
        drawRect(Color.White.copy(alpha = (a * 0.82f).coerceIn(0f, 0.82f)))
    }

    // spell cast flash (colour of the cast book)
    if (state.spellFlashMs > 0f) {
        val a = (state.spellFlashMs / Balance.CAST_FLASH_MS).coerceIn(0f, 1f) * 0.32f
        drawRect(Color(state.spellFlashColor).copy(alpha = a))
    }

    // slow-motion cast beat: cool vignette bars + banner while the book is open
    if (state.castMs > 0f) {
        val t = (state.castMs / Balance.CAST_BANNER_MS).coerceIn(0f, 1f)
        val a = (t / 0.35f).coerceIn(0f, 1f) * 0.55f
        val bar = h * 0.075f
        drawRect(Color(0xFF0F1A2B).copy(alpha = a), topLeft = Offset(0f, 0f), size = Size(w, bar))
        drawRect(Color(0xFF0F1A2B).copy(alpha = a), topLeft = Offset(0f, h - bar), size = Size(w, bar))
        val slow = (state.castSlowMoMs / Balance.CAST_SLOWMO_MS).coerceIn(0f, 1f)
        if (slow > 0.05f) {
            drawRect(Color(0xFF7FE7FF).copy(alpha = 0.07f * slow))
        }
    }

    // hit flash
    if (state.flashMs > 0f) {
        val a = (state.flashMs / 200f).coerceIn(0f, 0.35f)
        drawRect(Color(0xFFFF4444).copy(alpha = a))
    }

    drawTopHud(state)
    drawCastBanner(state, w, h)
}

private fun DrawScope.drawGroundDetails(state: GameState, w: Float, gy: Float, color: Color) {
    val spacing = 80f
    // Scroll 1:1 with the obstacles so the ground never looks like it slides.
    var x = -(state.scroll % spacing)
    val c1 = color.copy(alpha = 0.6f)
    val c2 = color.copy(alpha = 0.35f)
    val c3 = color.copy(alpha = 0.25f)
    var i = (state.scroll / spacing).toInt()
    while (x < w + 40f) {
        val h1 = 6f + (i % 3) * 3f
        drawLine(c1, Offset(x, gy + 14f), Offset(x + 10f, gy + 14f), 2f)
        drawLine(c2, Offset(x + 24f, gy + 28f), Offset(x + 30f, gy + 28f), 2f)
        drawLine(c3, Offset(x + 50f, gy + 20f), Offset(x + 52f, gy + 20f + h1 * 0.2f), 2f)
        x += spacing
        i++
    }
}

private enum class MountainLayer { FAR, NEAR }

/** Mountain silhouettes are built once per size and only translated each frame. */
private object MountainCache {
    private const val STEP = 120f
    private const val PERIOD = 8
    private val peakTable = FloatArray(PERIOD) { sin(it * 0.8f) }
    private val slopeTable = FloatArray(PERIOD) { sin((it + 0.5f) * 0.6f) }
    var w = 0f
    var h = 0f
    var far: Path? = null
    var near: Path? = null
    val tile = STEP * PERIOD

    fun ensure(w: Float, h: Float, gy: Float) {
        if (this.w == w && this.h == h && far != null) return
        this.w = w
        this.h = h
        far = build(w, h, gy, 90f, 0.18f)
        near = build(w, h, gy, 60f, 0.30f)
    }

    private fun build(w: Float, h: Float, gy: Float, baseH: Float, amp: Float): Path {
        val baseY = gy - baseH
        val count = ((w + tile) / STEP).toInt() + 2
        val path = Path()
        path.moveTo(0f, gy)
        path.lineTo(0f, baseY)
        for (i in 0 until count) {
            val px = i * STEP
            val peak = baseY - peakTable[i % PERIOD] * amp * h - 30f
            path.lineTo(px + STEP * 0.5f, peak)
            path.lineTo(px + STEP, baseY - slopeTable[i % PERIOD] * amp * h * 0.4f)
        }
        path.lineTo(count * STEP, gy)
        path.close()
        return path
    }
}

private fun DrawScope.drawMountains(
    w: Float, h: Float, state: GameState, color: Color,
    parallax: Float, @Suppress("UNUSED_PARAMETER") baseH: Float, @Suppress("UNUSED_PARAMETER") amp: Float,
    layer: MountainLayer
) {
    MountainCache.ensure(w, h, state.groundTop())
    val path = (if (layer == MountainLayer.FAR) MountainCache.far else MountainCache.near) ?: return
    val shift = (state.scroll * parallax) % MountainCache.tile
    translate(left = -shift) { drawPath(path, color) }
}

private fun DrawScope.drawCloud(x: Float, y: Float, scale: Float, color: Color) {
    val s = 28f * scale
    drawCircle(color, radius = s, center = Offset(x, y))
    drawCircle(color, radius = s * 0.8f, center = Offset(x + s * 0.9f, y + s * 0.1f))
    drawCircle(color, radius = s * 0.65f, center = Offset(x - s * 0.8f, y + s * 0.2f))
    drawCircle(color, radius = s * 0.55f, center = Offset(x + s * 1.6f, y + s * 0.25f))
    drawRect(color, topLeft = Offset(x - s * 0.8f, y), size = Size(s * 2.6f, s * 0.7f))
}

private fun DrawScope.drawTopHud(state: GameState) {
    var x = 28f
    val y = 168f
    val oldSize = hudPaint.textSize
    hudPaint.textSize = 30f
    fun tag(label: String, sec: String, bg: Color) {
        val tw = hudPaint.measureText("$label $sec")
        drawRoundRect(bg.copy(alpha = 0.84f), topLeft = Offset(x, y - 28f), size = Size(tw + 26f, 40f), cornerRadius = CornerRadius(8f, 8f))
        drawContext.canvas.nativeCanvas.drawText("$label $sec", x + 13f, y, hudPaint)
        x += tw + 36f
    }
    for (ap in state.activePowers) {
        val sec = if (ap.remainingMs < 0) "∞" else "${(ap.remainingMs / 1000f).toInt() + 1}s"
        tag(powerLabel(ap.type), sec, Color(powerColor(ap.type)))
    }
    if (state.invincibilityMs > 0f) tag("INV", "${(state.invincibilityMs / 1000f).toInt() + 1}s", Color(0xFFFFD54F))
    if (state.nitroMs > 0f) tag("NITRO", "${(state.nitroMs / 1000f).toInt() + 1}s", Color(0xFFFF7043))
    hudPaint.textSize = oldSize
    if (state.toastMs > 0f && state.toastText.isNotEmpty()) {
        val alpha = ((state.toastMs / 400f).coerceIn(0f, 1f))
        hudToastPaint.alpha = (alpha * 240).toInt()
        drawContext.canvas.nativeCanvas.drawText(state.toastText, size.width / 2f, 132f, hudToastPaint)
        hudToastPaint.alpha = 240
    }
}

private fun DrawScope.drawEnemy(e: Enemy, night: Float) {
    val c = when (e.type) {
        EnemyType.RAPTOR -> lerpColor(Color(0xFF6D4C41), Color(0xFFBCAAA4), night)
        EnemyType.BONE_BAT -> lerpColor(Color(0xFF8D8D8D), Color(0xFFD7CCC8), night)
        EnemyType.BOULDER -> lerpColor(Color(0xFF7A6A58), Color(0xFFB0A090), night)
        EnemyType.SKY_HAWK -> lerpColor(Color(0xFF5D6D7E), Color(0xFFB0BEC5), night)
    }
    val eye = Color(0xFFFFF176)
    when (e.type) {
        EnemyType.RAPTOR -> {
            // body
            drawRoundRect(c, topLeft = Offset(e.x, e.y + 10f), size = Size(e.w, e.h - 10f), cornerRadius = CornerRadius(6f, 6f))
            // head
            drawRoundRect(c, topLeft = Offset(e.x + e.w - 18f, e.y), size = Size(22f, 24f), cornerRadius = CornerRadius(4f, 4f))
            // legs
            val leg = if (e.frame == 0) 6f else -6f
            drawRect(c, topLeft = Offset(e.x + 14f, e.y + e.h - 10f + leg), size = Size(6f, 10f))
            drawRect(c, topLeft = Offset(e.x + e.w - 26f, e.y + e.h - 10f - leg), size = Size(6f, 10f))
            drawCircle(eye, radius = 2.5f, center = Offset(e.x + e.w - 4f, e.y + 8f))
        }
        EnemyType.BONE_BAT -> {
            val wing = if (e.frame == 0) -8f else 8f
            drawOval(c, topLeft = Offset(e.x + 14f, e.y + 8f), size = Size(e.w - 28f, e.h - 10f))
            drawLine(c, Offset(e.x + 18f, e.y + e.h / 2f), Offset(e.x, e.y + e.h / 2f + wing), 3f)
            drawLine(c, Offset(e.x + e.w - 18f, e.y + e.h / 2f), Offset(e.x + e.w, e.y + e.h / 2f + wing), 3f)
            drawCircle(Color.Red, radius = 2f, center = Offset(e.x + e.w / 2f - 4f, e.y + e.h / 2f))
            drawCircle(Color.Red, radius = 2f, center = Offset(e.x + e.w / 2f + 4f, e.y + e.h / 2f))
        }
        EnemyType.BOULDER -> {
            drawCircle(c, radius = e.w / 2f, center = Offset(e.x + e.w / 2f, e.y + e.h / 2f))
            drawCircle(Color(0xFF5A4A3A), radius = e.w * 0.18f, center = Offset(e.x + e.w * 0.35f, e.y + e.h * 0.4f))
            drawCircle(Color(0xFF5A4A3A), radius = e.w * 0.12f, center = Offset(e.x + e.w * 0.65f, e.y + e.h * 0.65f))
        }
        EnemyType.SKY_HAWK -> {
            val wing = if (e.frame == 0) -10f else 10f
            drawOval(c, topLeft = Offset(e.x + 16f, e.y + 10f), size = Size(e.w - 32f, e.h - 14f))
            drawLine(c, Offset(e.x + 20f, e.y + e.h / 2f), Offset(e.x - 6f, e.y + e.h / 2f + wing), 3f)
            drawLine(c, Offset(e.x + e.w - 20f, e.y + e.h / 2f), Offset(e.x + e.w + 6f, e.y + e.h / 2f + wing), 3f)
            drawCircle(eye, radius = 2.5f, center = Offset(e.x + e.w - 20f, e.y + e.h / 2f - 2f))
        }
    }
}

private val castBannerPaint = android.graphics.Paint().apply {
    isAntiAlias = false
    textAlign = android.graphics.Paint.Align.CENTER
    textSize = 30f
}

private fun DrawScope.drawCastBanner(state: GameState, w: Float, h: Float) {
    if (state.castMs <= 0f || state.castName.isEmpty()) return
    val t = (state.castMs / Balance.CAST_BANNER_MS).coerceIn(0f, 1f)
    val appear = (t / 0.25f).coerceIn(0f, 1f)
    val alpha = (appear * 255f).toInt().coerceIn(0, 255)
    val cy = h * 0.24f
    val col = Color(state.castVariant.let { SpellCatalog.forVariant(it).color })
    val bw = 460f
    drawRoundRect(
        color = Color(0xF01B1B1B).copy(alpha = 0.82f * appear),
        topLeft = Offset(w / 2f - bw / 2f, cy - 34f),
        size = Size(bw, 68f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f)
    )
    drawRoundRect(
        color = col.copy(alpha = 0.9f * appear),
        topLeft = Offset(w / 2f - bw / 2f, cy - 34f),
        size = Size(bw, 68f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f, 8f),
        style = Stroke(3f)
    )
    castBannerPaint.typeface = DinoUi.typeface
    castBannerPaint.textSize = 22f
    castBannerPaint.color = col.toArgb()
    castBannerPaint.alpha = alpha
    drawContext.canvas.nativeCanvas.drawText(state.castName, w / 2f, cy - 2f, castBannerPaint)
    castBannerPaint.textSize = 12f
    castBannerPaint.color = Color(0xFFFFFFFF).toArgb()
    castBannerPaint.alpha = (alpha * 0.85f).toInt()
    drawContext.canvas.nativeCanvas.drawText("CAST!", w / 2f, cy + 22f, castBannerPaint)
    castBannerPaint.alpha = 255
}

private fun DrawScope.drawDiamonds(state: GameState) {
    for (d in state.diamondsOnField) {
        val bob = sin(d.bob) * 4f
        val cy = d.y + bob
        // sparkle halo so the rare diamond reads immediately
        drawCircle(Color(0xFF80DEEA).copy(alpha = 0.22f), radius = 26f, center = Offset(d.x, cy))
        PowerUpArt.drawDiamond(drawContext.canvas.nativeCanvas, d.x, cy, 34f)
        val tw = ((sin(d.bob * 2.1f) + 1f) * 0.5f)
        drawCircle(Color.White.copy(alpha = 0.5f + 0.5f * tw), radius = 2.5f, center = Offset(d.x + 12f, cy - 12f))
    }
}

/** Ground-level spell visuals: meteor shadows, warnings and expanding tidal rings. */
private fun DrawScope.drawSpellGroundFx(state: GameState) {
    // meteor ground shadows grow as the rock approaches
    for (m in state.meteors) {
        if (m.delayMs > 0f || m.impacted) continue
        val fall = (1f - (m.fallMs / Balance.METEOR_FALL_MS)).coerceIn(0f, 1f)
        val r = (1f - fall) * 12f + 12f
        drawOval(
            color = Color(0xFF1B0F0A).copy(alpha = 0.25f + 0.35f * fall),
            topLeft = Offset(m.x - r, m.groundY - r * 0.35f),
            size = Size(r * 2f, r * 0.7f)
        )
    }
    // tidal nova shockwave rings
    for (s in state.shockwaves) {
        val t = (1f - (s.lifeMs / s.maxLifeMs)).coerceIn(0f, 1f)
        val r = s.maxRadius * (0.25f + 0.75f * t)
        val a = (1f - t).coerceIn(0f, 1f)
        drawCircle(Color(0xFF40C4FF).copy(alpha = 0.25f * a), radius = r, center = Offset(s.cx, s.cy))
        drawCircle(Color(0xFFB3E5FC).copy(alpha = 0.85f * a), radius = r, center = Offset(s.cx, s.cy), style = Stroke(5f))
        drawCircle(Color(0xFF7FE7FF).copy(alpha = 0.55f * a), radius = r * 0.72f, center = Offset(s.cx, s.cy), style = Stroke(3f))
    }
    // enemy warning flashes during the laser's no-spawn field
    if (state.enemyBlockMs > 0f) {
        val d = state.dino
        val x = d.x + d.width
        val top = state.groundTop() - 40f
        val a = 0.3f + 0.2f * sin(state.scoreAccum * 0.4f).toFloat()
        drawLine(Color(0xFF4DD0E1).copy(alpha = a), Offset(x, top), Offset(size.width, top), 2f)
    }
}

/** Foreground spell visuals: meteors, lightning bolts, rune laser beam from the dino body. */
private fun DrawScope.drawSpellFrontFx(state: GameState) {
    val d = state.dino
    val bodyX = d.x + d.width * 0.60f
    val bodyY = d.y + d.height * 0.45f

    // Gravity float: hovering aura + magentic rings
    if (state.floatMs > 0f) {
        val pulse = (sin(state.scoreAccum * 0.18f).toFloat() + 1f) * 0.5f
        for (i in 0 until 3) {
            val rx = 46f + i * 18f + pulse * 6f
            drawOval(
                color = Color(0xFF7FE7FF).copy(alpha = 0.55f - i * 0.13f),
                topLeft = Offset(bodyX - rx, d.y + d.height + 14f + i * 8f),
                size = Size(rx * 2f, 12f + i * 4f),
                style = Stroke(2f)
            )
        }
        drawCircle(Color(0xFF7FE7FF).copy(alpha = 0.16f + 0.08f * pulse), radius = 62f, center = Offset(bodyX, bodyY))
    }

    // Rune laser beam: thick glowing cyan-white beam from the body to the right edge
    if (state.laserMs > 0f) {
        val k = (state.laserMs / Balance.LASER_BEAM_MS).coerceIn(0f, 1f)
        val grow = (1f - k).coerceIn(0f, 1f)
        val half = 16f * (0.4f + 0.6f * grow)
        val w = size.width
        drawRect(Color(0xFF4DD0E1).copy(alpha = 0.28f), Offset(bodyX, bodyY - half * 2f), Size(w - bodyX, half * 4f))
        drawRect(Color(0xFF80DEEA).copy(alpha = 0.65f), Offset(bodyX, bodyY - half), Size(w - bodyX, half * 2f))
        drawRect(Color(0xFFE0F7FA), Offset(bodyX, bodyY - half * 0.4f), Size(w - bodyX, half * 0.8f))
        // scan sparks along the beam
        for (i in 0 until 6) {
            val px = bodyX + 60f + ((state.scoreAccum * 900f + i * 173f) % (w - bodyX + 60f))
            drawCircle(Color.White, radius = 3f + (i % 3), center = Offset(px, bodyY))
        }
    }

    // Falling meteors + fiery impact puffs
    for (m in state.meteors) {
        if (m.delayMs > 0f) continue
        if (!m.impacted) {
            val fall = (1f - (m.fallMs / Balance.METEOR_FALL_MS)).coerceIn(0f, 1f)
            val ey = m.groundY - 18f
            val sy = m.groundY - 620f
            val cx = m.x + (1f - fall) * 140f
            val cy = sy + (ey - sy) * fall
            // trail
            for (i in 1..5) {
                val tt = (fall - i * 0.035f).coerceAtLeast(0f)
                val tx = m.x + (1f - tt) * 140f
                val ty = sy + (ey - sy) * tt
                drawCircle(Color(0xFFFF7043).copy(alpha = 0.35f - i * 0.05f), radius = 14f - i * 1.6f, center = Offset(tx, ty))
            }
            drawCircle(Color(0xFFFF7043), radius = 15f, center = Offset(cx, cy))
            drawCircle(Color(0xFFFFCC80), radius = 10f, center = Offset(cx - 3f, cy - 3f))
            drawCircle(Color(0xFFFFF59D), radius = 5f, center = Offset(cx - 5f, cy - 5f))
        } else {
            val t = (m.lifeMs / 300f).coerceIn(0f, 1f)
            val r = 26f + (1f - t) * 54f
            drawCircle(Color(0xFFFFB74D).copy(alpha = 0.65f * t), radius = r, center = Offset(m.x, m.groundY - 20f))
            drawCircle(Color(0xFFFF7043).copy(alpha = 0.8f * t), radius = r * 0.6f, center = Offset(m.x, m.groundY - 20f), style = Stroke(4f))
        }
    }

    // Jagged lightning bolts
    for (l in state.lightnings) {
        if (l.delayMs > 0f) continue
        val top = -10f
        if (!l.impacted) {
            val k = (1f - (l.strikeMs / Balance.Thunder.STRIKE_MS)).coerceIn(0f, 1f)
            val tipY = top + (l.targetY - top) * k
            drawBolt(l, top, tipY, 1f, 6f)
        } else {
            val t = (l.fadeMs / 200f).coerceIn(0f, 1f)
            drawBolt(l, top, l.targetY, t, 4f)
            val r = 26f + (1f - t) * 26f
            drawCircle(Color(0xFFB388FF).copy(alpha = 0.55f * t), radius = r, center = Offset(l.x, l.targetY))
            drawCircle(Color(0xFFEDE7F6).copy(alpha = 0.85f * t), radius = r * 0.5f, center = Offset(l.x, l.targetY), style = Stroke(3f))
        }
    }
}

private fun DrawScope.drawBolt(l: LightningFx, y0: Float, y1: Float, alpha: Float, width: Float) {
    if (y1 <= y0) return
    val segs = 9
    var px = l.x
    var py = y0
    var s = l.seed
    for (i in 1..segs) {
        s = s * 1103515245 + 12345
        val jitter = ((s ushr 8) % 41 - 20).toFloat() * (1f - i.toFloat() / (segs + 2))
        val ny = y0 + (y1 - y0) * i / segs
        val nx = l.x + jitter
        drawLine(Color(0xFFB388FF).copy(alpha = 0.45f * alpha), Offset(px, py), Offset(nx, ny), width * 3f)
        drawLine(Color(0xFFEDE7F6).copy(alpha = 0.95f * alpha), Offset(px, py), Offset(nx, ny), width)
        px = nx
        py = ny
    }
}

private fun DrawScope.drawArrows(state: GameState) {
    for (a in state.arrows) {
        if (a.hit) {
            val t = (a.hitMs / 150f).coerceIn(0f, 1f)
            val r = 10f + (1f - t) * 16f
            drawCircle(Color(0xFFFFF176).copy(alpha = 0.35f * t), radius = r, center = Offset(a.x, a.y))
            drawCircle(Color(0xFFFFFFFF).copy(alpha = 0.9f * t), radius = 4f + (1f - t) * 4f, center = Offset(a.x, a.y))
            continue
        }
        // Larger, brighter arrow with a glowing trail so shots read at speed.
        val tipY = a.y + 16f
        val tailY = a.y - 34f
        val glow = Color(0xFFFFD54F).copy(alpha = 0.28f)
        drawLine(glow, Offset(a.x, tailY - 30f), Offset(a.x, tipY), 16f)
        drawLine(Color(0xFFFFD54F), Offset(a.x, tailY), Offset(a.x, tipY), 6f)
        drawLine(Color(0xFFFFFDE7), Offset(a.x - 1.5f, tailY + 6f), Offset(a.x - 1.5f, tipY), 3f)
        // arrowhead
        drawLine(Color(0xFFFFF176), Offset(a.x, tipY), Offset(a.x - 12f, tipY - 18f), 5f)
        drawLine(Color(0xFFFFF176), Offset(a.x, tipY), Offset(a.x + 12f, tipY - 18f), 5f)
        drawLine(Color(0xFFFFFFFF), Offset(a.x, tipY), Offset(a.x - 5f, tipY - 8f), 2.5f)
        // fletching
        drawLine(Color(0xFFE6A700), Offset(a.x, tailY + 6f), Offset(a.x - 8f, tailY - 4f), 4f)
        drawLine(Color(0xFFE6A700), Offset(a.x, tailY + 6f), Offset(a.x + 8f, tailY - 4f), 4f)
        // sparkle
        val tw = (sin(a.y * 0.11f).toFloat() + 1f) * 0.5f
        drawCircle(Color.White.copy(alpha = 0.6f + 0.4f * tw), radius = 2.5f, center = Offset(a.x, tipY + 2f))
    }
}

private fun DrawScope.drawThunder(state: GameState) {
    val top = 0f
    val bottom = state.groundTop()

    // scorches (faint mark that fades)
    for (s in state.thunderScorches) {
        val a = ((s.lifeMs / s.maxLifeMs).coerceIn(0f, 1f)) * 0.35f
        drawRoundRect(Color(0xFF3A2A1A).copy(alpha = a), topLeft = Offset(s.x - 34f, bottom - 6f), size = Size(68f, 6f), cornerRadius = CornerRadius(2f,2f))
        drawRoundRect(Color(0xFF1A1208).copy(alpha = a * 0.6f), topLeft = Offset(s.x - 18f, bottom - 4f), size = Size(36f, 4f), cornerRadius = CornerRadius(2f,2f))
    }

    if (state.thunders.isEmpty()) return
    for (t in state.thunders) {
        val x = t.x
        if (t.warnMs > 0f) {
            val p = (t.warnMs / Balance.Thunder.WARN_MS).coerceIn(0f, 1f)
            val pulse = 0.45f + 0.55f * sin((1f - p) * 18f)
            val alpha = (0.22f + 0.55f * (1f - p) * pulse).coerceIn(0.15f, 0.9f)
            val warn = Color(0xFFFF5252).copy(alpha = alpha)
            val glow = Color(0xFFFFD54F).copy(alpha = alpha * 0.8f)
            // red flicker marker at strike spot
            drawRoundRect(warn.copy(alpha = alpha * 0.35f), topLeft = Offset(x - Balance.Thunder.BOLT_WIDTH * 0.8f, bottom - 10f), size = Size(Balance.Thunder.BOLT_WIDTH * 1.6f, 10f), cornerRadius = CornerRadius(2f,2f))
            drawLine(glow, Offset(x - 22f, bottom - 2f), Offset(x + 22f, bottom - 2f), strokeWidth = 3f)
            drawLine(glow, Offset(x, bottom - 26f), Offset(x, bottom - 2f), strokeWidth = 2f)
            // faint warning column
            drawRect(warn.copy(alpha = alpha * 0.08f), topLeft = Offset(x - Balance.Thunder.BOLT_WIDTH / 2f, top), size = Size(Balance.Thunder.BOLT_WIDTH, bottom - top))
            drawCircle(warn, radius = 8f + 3f * pulse, center = Offset(x, top + 28f))
        } else if (t.strikeMs > 0f) {
            val p = (t.strikeMs / Balance.Thunder.STRIKE_MS).coerceIn(0f, 1f)
            val a = (0.35f + 0.65f * p)
            val bolt = Color(0xFFFFF59D)
            val glow = Color(0xFF90CAF9)
            // outer glow column
            drawRect(glow.copy(alpha = 0.20f * a), topLeft = Offset(x - Balance.Thunder.BOLT_WIDTH * 1.1f, top), size = Size(Balance.Thunder.BOLT_WIDTH * 2.2f, bottom - top))
            // jagged bolt
            val seg = 8
            val step = (bottom - top) / seg
            var px = x
            var py = top
            val seed = (x.toInt() * 31)
            for (i in 0 until seg) {
                val wobble = ((seed + i * 17) % 5 - 2) * 10f
                val nx = if (i == seg - 1) x else x + wobble
                val ny = py + step
                drawLine(bolt.copy(alpha = a), Offset(px, py), Offset(nx, ny), strokeWidth = 10f)
                drawLine(glow.copy(alpha = a * 0.9f), Offset(px, py), Offset(nx, ny), strokeWidth = 6f)
                drawLine(Color.White.copy(alpha = a), Offset(px, py), Offset(nx, ny), strokeWidth = 3f)
                px = nx; py = ny
            }
            // impact shockwave ring + sparks
            drawCircle(Color(0xFFFFF9C4).copy(alpha = 0.22f * a), radius = 34f * (1.2f - p * 0.4f), center = Offset(x, bottom - 10f))
            drawCircle(Color.White.copy(alpha = 0.18f * a), radius = 18f * (1.2f - p * 0.4f), center = Offset(x, bottom - 10f))
            for (i in 0..5) {
                val sx = x + (i - 2.5f) * 16f
                val sy = bottom - 10f - (i % 3) * 14f * (1f - p + 0.3f)
                drawRect(Color(0xFFFFF176).copy(alpha = 0.55f * a), topLeft = Offset(sx, sy), size = Size(3f, 8f))
            }
        } else {
            // aftermath glow
            val p = (t.afterglowMs / Balance.Thunder.AFTERMATH_MS).coerceIn(0f, 1f)
            drawRoundRect(Color(0xFFFFF176).copy(alpha = 0.18f * p), topLeft = Offset(x - Balance.Thunder.BOLT_WIDTH, bottom - 18f), size = Size(Balance.Thunder.BOLT_WIDTH * 2f, 18f), cornerRadius = CornerRadius(4f,4f))
        }
    }
}

private fun DrawScope.drawEnemyWarning(state: GameState) {
    if (state.enemyWarnMs <= 0f) return
    val alpha = ((state.enemyWarnMs / 500f).coerceIn(0f, 1f) * 0.9f)
    val x = size.width - 46f
    val y = state.groundTop() - 90f
    drawRoundRect(Color(0xFFD84315).copy(alpha = alpha), topLeft = Offset(x, y), size = Size(28f, 28f), cornerRadius = CornerRadius(4f, 4f))
    val tp = android.graphics.Paint().apply {
        isAntiAlias = true
        textSize = 26f
        color = android.graphics.Color.WHITE
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        textAlign = android.graphics.Paint.Align.CENTER
    }
    drawContext.canvas.nativeCanvas.drawText("!", x + 14f, y + 22f, tp)
}

private fun DrawScope.drawDino(state: GameState) {
    val d = state.dino
    val spec = state.currentCharacter()
    val frames = CharacterSprites.frames(spec)
    val nowMs = System.currentTimeMillis()
    val bmp: android.graphics.Bitmap = when {
        d.dead -> frames.dead
        d.ducking -> {
            val list = frames.duck
            if (d.onGround) list[d.legFrame % list.size] else list.first()
        }
        !d.onGround -> frames.jump
        state.phase == GamePhase.READY -> {
            val list = frames.idle
            val step = (1000f / frames.idleFps.coerceAtLeast(1f)).toLong()
            list[((nowMs / step) % list.size).toInt()]
        }
        else -> {
            val list = frames.run
            list[d.legFrame % list.size]
        }
    }

    val left = d.x
    val top = d.y
    val right = d.x + d.width
    val bottom = d.y + d.height
    val cx = left + d.width / 2f
    val cy = top + d.height / 2f
    val pulse = (sin(nowMs * 0.012).toFloat() + 1f) * 0.5f

    // ---- under-sprite auras (any character): shield, invincibility, nitro
    if (state.invincibilityMs > 0f) {
        val a = 0.16f + 0.10f * pulse
        drawRoundRect(
            color = Color(0xFFFFD54F).copy(alpha = a),
            topLeft = Offset(left - 12f, top - 10f),
            size = Size(d.width + 24f, d.height + 20f),
            cornerRadius = CornerRadius(20f, 20f)
        )
        drawRoundRect(
            color = Color(0xFFFFF176).copy(alpha = 0.75f + 0.25f * pulse),
            topLeft = Offset(left - 12f, top - 10f),
            size = Size(d.width + 24f, d.height + 20f),
            cornerRadius = CornerRadius(20f, 20f),
            style = Stroke(width = 3f)
        )
    }
    if (state.hasPower(PowerUpType.SHIELD)) {
        drawRoundRect(
            color = Color(0xFF64B5F6).copy(alpha = 0.25f),
            topLeft = Offset(d.x - 8f, d.y - 8f),
            size = Size(d.width + 16f, d.height + 16f),
            cornerRadius = CornerRadius(18f, 18f)
        )
        drawRoundRect(
            color = Color(0xFF64B5F6).copy(alpha = 0.7f),
            topLeft = Offset(d.x - 8f, d.y - 8f),
            size = Size(d.width + 16f, d.height + 16f),
            cornerRadius = CornerRadius(18f, 18f),
            style = Stroke(width = 2.5f)
        )
    }
    if (state.nitroMs > 0f) {
        drawRoundRect(
            color = Color(0xFFFF7043).copy(alpha = 0.14f + 0.08f * pulse),
            topLeft = Offset(left - 18f, top - 8f),
            size = Size(d.width + 36f, d.height + 16f),
            cornerRadius = CornerRadius(16f, 16f)
        )
        // trailing flame streaks to the left of the character
        for (i in 0 until 5) {
            val fy = top + d.height * (0.25f + i * 0.14f)
            val len = 26f + 18f * ((sin(nowMs * 0.02 + i * 1.7).toFloat() + 1f) * 0.5f)
            val col = if (i % 2 == 0) Color(0xFFFFB74D) else Color(0xFFFF7043)
            drawLine(col.copy(alpha = 0.85f), Offset(left - 6f, fy), Offset(left - 6f - len, fy + 3f), strokeWidth = 4f)
            drawLine(Color(0xFFFFF59D).copy(alpha = 0.7f), Offset(left - 4f, fy), Offset(left - 4f - len * 0.55f, fy + 2f), strokeWidth = 2f)
        }
    }

    // ---- sprite: integer nearest-neighbor upscale for built-ins, feet anchored to hitbox bottom
    val dst = spriteDst
    if (!frames.preScaled) {
        val k = max(1, ((d.height + 6f) / bmp.height).roundToInt())
        val w = bmp.width * k
        val h = bmp.height * k
        dst.set(cx - w / 2f, bottom - h, cx + w / 2f, bottom)
    } else {
        val targetH = if (frames.displayHeight > 0) frames.displayHeight.toFloat() else d.height + 6f
        val targetW = targetH * bmp.width / bmp.height
        val ax = left + d.width * frames.pivotX
        val anchorY = bottom
        dst.set(ax - targetW * frames.pivotX, anchorY - targetH * frames.pivotY, ax + targetW * (1f - frames.pivotX), anchorY + targetH * (1f - frames.pivotY))
    }
    drawContext.canvas.nativeCanvas.drawBitmap(bmp, null, dst, spritePaint)

    // ---- over-sprite effects: nitro embers + invincibility sparkles
    if (state.nitroMs > 0f) {
        for (i in 0 until 4) {
            val t = ((nowMs + i * 170L) % 600L) / 600f
            val fx = left + d.width * (0.2f + i * 0.2f)
            val fy = top + d.height * (0.55f + 0.1f * sin(i * 2.1).toFloat()) - t * 22f
            drawCircle(Color(0xFFFFF59D).copy(alpha = (1f - t) * 0.8f), radius = 3f, center = Offset(fx, fy))
        }
    }
    if (state.invincibilityMs > 0f) {
        for (i in 0 until 6) {
            val ang = nowMs * 0.004f + i * (6.283f / 6f)
            val sx = cx + kotlin.math.cos(ang).toFloat() * (d.width * 0.62f + 6f)
            val sy = cy + sin(ang).toFloat() * (d.height * 0.60f + 4f)
            val tw = 0.5f + 0.5f * sin(nowMs * 0.02 + i * 1.3).toFloat()
            drawCircle(Color(0xFFFFF176).copy(alpha = 0.55f + 0.4f * tw), radius = 2.5f + tw * 1.5f, center = Offset(sx, sy))
        }
    }

    // ---- debug hitbox overlay: green = collision box, red = per-character hitbox, cyan = drawn sprite
    if (state.debugHitboxes) {
        drawRect(Color(0xFF43A047), Offset(left, top), Size(d.width, d.height), style = Stroke(2f))
        val hb = d.hitbox(spec)
        drawRect(Color(0xFFE53935), Offset(hb.left, hb.top), Size(hb.width, hb.height), style = Stroke(3f))
        drawRect(Color(0xFF00ACC1), Offset(dst.left, dst.top), Size(dst.width(), dst.height()), style = Stroke(2f))
    }
}

private fun DrawScope.drawObstacle(o: Obstacle, night: Float) {
    val cactus = lerpColor(Color(0xFF5A7A52), Color(0xFF7FA87A), night * 0.3f)
    val cactusDark = lerpColor(Color(0xFF3F5A3A), Color(0xFF5E7F5A), night * 0.3f)
    when (o.type) {
        ObstacleType.SMALL_CACTUS -> drawCactus(o.x, o.y, o.width, o.height, cactus, cactusDark)
        ObstacleType.LARGE_CACTUS -> drawCactus(o.x, o.y, o.width, o.height, cactus, cactusDark)
        ObstacleType.CACTUS_CLUSTER -> {
            val w1 = o.width * 0.32f
            val w2 = o.width * 0.36f
            val w3 = o.width * 0.28f
            drawCactus(o.x, o.y + o.height * 0.15f, w1, o.height * 0.85f, cactus, cactusDark)
            drawCactus(o.x + w1 - 4f, o.y, w2, o.height, cactus, cactusDark)
            drawCactus(o.x + w1 + w2 - 8f, o.y + o.height * 0.22f, w3, o.height * 0.78f, cactus, cactusDark)
        }
        ObstacleType.BIRD_LOW, ObstacleType.BIRD_MID, ObstacleType.BIRD_HIGH -> drawBird(o)
    }
}

private fun DrawScope.drawCactus(x: Float, y: Float, w: Float, h: Float, color: Color, dark: Color) {
    val trunkW = w * 0.38f
    val trunkX = x + (w - trunkW) / 2f
    // trunk
    drawRoundRect(color, topLeft = Offset(trunkX, y), size = Size(trunkW, h), cornerRadius = CornerRadius(6f, 6f))
    // left arm
    val armY = y + h * 0.35f
    val armH = h * 0.18f
    drawRoundRect(color, topLeft = Offset(x, armY), size = Size(w * 0.42f, armH), cornerRadius = CornerRadius(4f, 4f))
    drawRoundRect(color, topLeft = Offset(x, y + h * 0.18f), size = Size(trunkW * 0.7f, armY - (y + h * 0.18f) + armH), cornerRadius = CornerRadius(4f, 4f))
    // right arm
    val armY2 = y + h * 0.48f
    drawRoundRect(color, topLeft = Offset(trunkX + trunkW - w * 0.05f, armY2), size = Size(w * 0.45f, armH), cornerRadius = CornerRadius(4f, 4f))
    drawRoundRect(color, topLeft = Offset(x + w - trunkW * 0.7f, y + h * 0.28f), size = Size(trunkW * 0.7f, armY2 - (y + h * 0.28f) + armH), cornerRadius = CornerRadius(4f, 4f))
    // ribs
    drawLine(dark.copy(alpha = 0.4f), Offset(trunkX + trunkW * 0.5f, y + 6f), Offset(trunkX + trunkW * 0.5f, y + h - 4f), 1.5f)
}

private fun DrawScope.drawBird(o: Obstacle) {
    val x = o.x
    val y = o.y
    val w = o.width
    val h = o.height
    val body = Color(0xFF6A6A6A)
    val wing = Color(0xFF8A8A8A)
    // body
    drawOval(body, topLeft = Offset(x + w * 0.15f, y + h * 0.35f), size = Size(w * 0.65f, h * 0.4f))
    // head
    drawCircle(body, radius = h * 0.22f, center = Offset(x + w * 0.8f, y + h * 0.45f))
    // beak
    val beak = Path().apply {
        moveTo(x + w * 0.9f, y + h * 0.42f)
        lineTo(x + w + 8f, y + h * 0.48f)
        lineTo(x + w * 0.9f, y + h * 0.54f)
        close()
    }
    drawPath(beak, Color(0xFFE0A040))
    // eye
    drawCircle(Color.White, radius = 2.5f, center = Offset(x + w * 0.83f, y + h * 0.42f))
    // wing
    val wingPath = Path()
    if (o.wingFrame == 0) {
        wingPath.moveTo(x + w * 0.35f, y + h * 0.45f)
        wingPath.lineTo(x + w * 0.55f, y - 6f)
        wingPath.lineTo(x + w * 0.7f, y + h * 0.45f)
    } else {
        wingPath.moveTo(x + w * 0.35f, y + h * 0.55f)
        wingPath.lineTo(x + w * 0.55f, y + h + 6f)
        wingPath.lineTo(x + w * 0.7f, y + h * 0.55f)
    }
    wingPath.close()
    drawPath(wingPath, wing)
}

private fun DrawScope.drawCoin(c: CoinItem) {
    val bobY = c.y + sin(c.bob.toDouble()).toFloat() * 4f
    drawCircle(Color(0xFFFFD54F), radius = c.radius, center = Offset(c.x, bobY))
    drawCircle(Color(0xFFFFF176), radius = c.radius * 0.65f, center = Offset(c.x, bobY))
    drawCircle(Color(0xFFE6A700), radius = c.radius, center = Offset(c.x, bobY), style = Stroke(2f))
    // $ mark
    drawRect(Color(0xFFE6A700), topLeft = Offset(c.x - 2f, bobY - c.radius * 0.45f), size = Size(4f, c.radius * 0.9f))
}

private fun DrawScope.drawPowerUp(p: PowerUp, state: GameState) {
    val pulse = (sin(state.scoreAccum * 0.2).toFloat() * 0.06f + 1f)
    val cx = p.x + p.size / 2f
    val cy = p.y + p.size / 2f
    val color = Color(powerColor(p.type))
    drawCircle(color.copy(alpha = 0.22f), radius = p.size / 2f * pulse + 9f, center = Offset(cx, cy))
    // nearest-neighbour pixel sprite (same style as characters)
    PowerUpArt.draw(drawContext.canvas.nativeCanvas, p.type, cx, cy, p.size * 1.18f * pulse)
}

// HUD paints and strings are created once; per-frame work is just draw calls.
private object HudCache {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    var lastScore = -1
    var scoreStr = "00000"
    var lastHi = -1
    var hiStr = "HI 00000"
    var lastCoins = -1
    var coinStr = "0"
    var lastDiamonds = -1
    var diamondStr = "0"

    fun scoreText(score: Int): String {
        if (score != lastScore) {
            lastScore = score
            scoreStr = score.toString().padStart(5, '0')
        }
        return scoreStr
    }

    fun hiText(hi: Int): String {
        if (hi != lastHi) {
            lastHi = hi
            hiStr = "HI " + hi.toString().padStart(5, '0')
        }
        return hiStr
    }

    fun coinText(coins: Int): String {
        if (coins != lastCoins) {
            lastCoins = coins
            coinStr = coins.toString()
        }
        return coinStr
    }

    fun diamondText(diamonds: Int): String {
        if (diamonds != lastDiamonds) {
            lastDiamonds = diamonds
            diamondStr = diamonds.toString()
        }
        return diamondStr
    }
}

fun DrawScope.drawHud(state: GameState, insetLeft: Float, insetRight: Float) {
    val night = state.nightFactor
    val ink = lerpColor(Color(0xFF535353), Color(0xFFE8EEF5), night)
    val dim = ink.copy(alpha = 0.55f)
    val paint = HudCache.paint
    val nc = drawContext.canvas.nativeCanvas
    paint.typeface = DinoUi.typeface

    val pad = 16.dp.toPx()
    val centerY = 32.dp.toPx()          // lines up with the pause button
    val gap = 14.dp.toPx()

    // ---- score (top right), Chrome style: "HI 00000  00000"
    paint.textSize = 12.sp.toPx()
    paint.textAlign = android.graphics.Paint.Align.RIGHT
    val baseline = centerY + paint.textSize * 0.36f
    val right = size.width - insetRight - pad
    val scoreStr = HudCache.scoreText(state.score)
    val blinkHidden = state.phase == GamePhase.RUNNING &&
        state.milestoneBlinkMs > 0f && ((state.milestoneBlinkMs.toInt() / 100) % 2 == 0)
    if (!blinkHidden) {
        paint.color = ink.toArgb()
        nc.drawText(scoreStr, right, baseline, paint)
    }
    val scoreW = paint.measureText(scoreStr)
    paint.color = dim.toArgb()
    nc.drawText(HudCache.hiText(state.highScore), right - scoreW - gap, baseline, paint)

    // ---- coins (top left, after the pause button while a run is on)
    val running = state.phase == GamePhase.RUNNING || state.phase == GamePhase.PAUSED
    val left = insetLeft + pad + (if (running) 52.dp.toPx() else 0f)
    val coinR = 6.dp.toPx()
    drawCircle(Color(0xFFFFD54F), radius = coinR, center = Offset(left + coinR, centerY))
    drawCircle(Color(0xFFE6A700), radius = coinR, center = Offset(left + coinR, centerY), style = Stroke(2f))
    paint.textAlign = android.graphics.Paint.Align.LEFT
    paint.color = ink.toArgb()
    val coinsText = HudCache.coinText(state.coinsBank)
    val coinsX = left + coinR * 2f + 8.dp.toPx()
    nc.drawText(coinsText, coinsX, baseline, paint)
    var coinsEnd = coinsX + paint.measureText(coinsText)
    if (state.hasPower(PowerUpType.COIN_X2)) {
        paint.color = Color(0xFFFFB300).toArgb()
        val x2 = " x2"
        nc.drawText(x2, coinsEnd, baseline, paint)
        coinsEnd += paint.measureText(x2)
        paint.color = ink.toArgb()
    }
    // rare diamonds right after coins (pixel sprite + count)
    val diaX = coinsEnd + 16.dp.toPx()
    PowerUpArt.drawDiamond(nc, diaX + 9.dp.toPx(), centerY, 22.dp.toPx())
    paint.color = Color(0xFF00838F).toArgb()
    nc.drawText(HudCache.diamondText(state.diamonds), diaX + 22.dp.toPx(), baseline, paint)
    paint.color = ink.toArgb()


}

fun lerpColor(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha + (b.alpha - a.alpha) * f
    )
}
