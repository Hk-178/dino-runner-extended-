package com.example.dinorunner.game

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class PreviewPose { IDLE, RUN, JUMP, DUCK }

private val previewPaint = android.graphics.Paint().apply { isFilterBitmap = false; isAntiAlias = false }
private val previewDst = android.graphics.RectF()

/**
 * v1.4 CHARACTERS showcase: large animated preview with arrows + horizontal swipe,
 * auto loop idle -> run -> jump -> duck on the game ground texture, plus status/action.
 * Shared by the Home > CHARACTERS screen and the Shop CHARACTERS tab.
 */
@Composable
fun CharactersPanel(
    state: GameState,
    onBuyOrEquip: (CharacterSpec) -> Unit,
    onClose: () -> Unit
) {
    state.uiTick
    PanelScaffold("CHARACTERS", onClose) {
        CharactersShowcase(state, onBuyOrEquip, Modifier.weight(1f, fill = true))
    }
}

@Composable
fun ColumnScope.CharactersShopTab(
    state: GameState,
    onBuyOrEquip: (CharacterSpec) -> Unit
) {
    CharactersShowcase(state, onBuyOrEquip, Modifier.weight(1f, fill = true))
}

@Composable
fun CharactersShowcase(
    state: GameState,
    onBuyOrEquip: (CharacterSpec) -> Unit,
    modifier: Modifier = Modifier
) {
    state.uiTick
    val all = CharacterCatalog.all
    // Open on the currently equipped character.
    var index by remember { mutableIntStateOf((all.indexOfFirst { it.id == state.settings.selectedSkin }).coerceAtLeast(0)) }
    var autoLoop by remember { mutableStateOf(true) }
    var previewMs by remember { mutableLongStateOf(0L) }
    val safeIndex = index.coerceIn(0, all.lastIndex)
    val spec = all[safeIndex]

    fun step(delta: Int) {
        index = (safeIndex + delta + all.size) % all.size
        previewMs = 0L
    }

    // Preview animation clock. Only runs while this screen is visible; the game loop is separate.
    LaunchedEffect(Unit) {
        var startNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (startNs == 0L) startNs = now
                previewMs = (now - startNs) / 1_000_000L
            }
        }
    }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PixelText("CHARACTERS ${state.ownedSkins.size}/${all.size}", 8.sp, DinoUi.Dim, modifier = Modifier.weight(1f))
            PixelButton(
                text = if (autoLoop) "LOOP ON" else "LOOP OFF",
                onClick = { autoLoop = !autoLoop },
                filled = autoLoop,
                size = 6.sp,
                minWidth = 88.dp
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = true),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PixelButton("<", { step(-1) }, size = 14.sp, minWidth = 46.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .pixelFrame(DinoUi.Paper, DinoUi.Ink, 2.dp)
                    .pointerInput(safeIndex) {
                        var total = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { total = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                total += dragAmount
                            },
                            onDragEnd = {
                                if (total < -90f) step(1) else if (total > 90f) step(-1)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                CharactersPreview(spec = spec, ms = previewMs, autoLoop = autoLoop)
                // Index dots
                Row(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (i in all.indices) {
                        Box(
                            Modifier
                                .width(if (i == safeIndex) 14.dp else 7.dp)
                                .height(4.dp)
                                .background(if (i == safeIndex) DinoUi.Ink else DinoUi.Dim.copy(alpha = 0.5f))
                        )
                    }
                }
            }
            PixelButton(">", { step(1) }, size = 14.sp, minWidth = 46.dp)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                PixelText(spec.name.uppercase(), 14.sp)
                Spacer(Modifier.height(4.dp))
                PixelText(spec.description.uppercase(), 7.sp, DinoUi.Dim)
                Spacer(Modifier.height(3.dp))
                val status = when {
                    state.settings.selectedSkin == spec.id -> "EQUIPPED"
                    state.ownedSkins.contains(spec.id) -> "OWNED"
                    spec.costsDiamonds && state.diamonds < spec.priceDiamonds ->
                        "LOCKED  ${spec.costLabel}  -  YOU HAVE ${state.diamonds}"
                    !spec.costsDiamonds && state.coinsBank < spec.price ->
                        "LOCKED  ${spec.costLabel}  -  YOU HAVE ${state.coinsBank}"
                    else -> "FOR SALE  ${spec.costLabel}"
                }
                val statusColor = if (state.settings.selectedSkin == spec.id) DinoUi.Ink else DinoUi.Dim
                PixelText(status, 7.sp, statusColor)
            }
            Spacer(Modifier.width(12.dp))
            val owned = state.ownedSkins.contains(spec.id)
            val equipped = state.settings.selectedSkin == spec.id
            val affordable = if (spec.costsDiamonds) state.diamonds >= spec.priceDiamonds else state.coinsBank >= spec.price
            PixelButton(
                text = when {
                    equipped -> "EQUIPPED"
                    owned -> "EQUIP"
                    affordable -> "BUY ${spec.costLabel}"
                    else -> "NEED ${spec.costLabel}"
                },
                onClick = { onBuyOrEquip(spec) },
                filled = !equipped && (owned || affordable),
                enabled = !equipped && (owned || affordable),
                size = 8.sp,
                minWidth = 170.dp
            )
        }
    }
}

@Composable
private fun CharactersPreview(spec: CharacterSpec, ms: Long, autoLoop: Boolean) {
    val frames = remember(spec.id) { CharacterSprites.frames(spec) }
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val groundY = h * 0.82f
        val cycle = ms % 4600L
        val pose: PreviewPose
        val localMs: Long
        if (!autoLoop) {
            pose = PreviewPose.RUN
            localMs = ms
        } else {
            when {
                cycle < 1000L -> { pose = PreviewPose.IDLE; localMs = cycle }
                cycle < 2600L -> { pose = PreviewPose.RUN; localMs = cycle - 1000L }
                cycle < 3600L -> { pose = PreviewPose.JUMP; localMs = cycle - 2600L }
                else -> { pose = PreviewPose.DUCK; localMs = cycle - 3600L }
            }
        }

        // Paper sky + game-like ground texture
        drawRect(DinoUi.Paper, Offset(0f, 0f), Size(w, h))
        // drifting pixel clouds
        val cloudShift = (ms * 0.02f) % (w + 160f)
        val cloudX = w - cloudShift
        drawRect(Color(0xFFE4E9EE), Offset(cloudX, h * 0.10f), Size(w * 0.10f, h * 0.045f))
        drawRect(Color(0xFFE4E9EE), Offset(cloudX + w * 0.025f, h * 0.07f), Size(w * 0.05f, h * 0.04f))
        val cloud2X = ((w * 0.55f - cloudShift * 0.6f + w + 160f) % (w + 160f)) - 80f
        drawRect(Color(0xFFEDF1F4), Offset(cloud2X, h * 0.20f), Size(w * 0.08f, h * 0.035f))
        // ground fill + horizon line (same palette as Renderer)
        drawRect(Color(0xFFEFE8D8), Offset(0f, groundY), Size(w, h - groundY))
        drawLine(DinoUi.Ink, Offset(0f, groundY), Offset(w, groundY), strokeWidth = 3f)
        val scroll = when (pose) {
            PreviewPose.RUN -> localMs * 0.55f
            PreviewPose.JUMP -> ms * 0.55f
            else -> 0f
        }
        val spacing = w * 0.16f
        var x = -(scroll % spacing)
        var i = (scroll / spacing).toInt()
        while (x < w + spacing) {
            drawLine(DinoUi.Dim, Offset(x, groundY + 14f), Offset(x + w * 0.045f, groundY + 14f), 2f)
            drawLine(DinoUi.Dim.copy(alpha = 0.6f), Offset(x + spacing * 0.4f, groundY + 26f), Offset(x + spacing * 0.4f + w * 0.03f, groundY + 26f), 2f)
            drawLine(DinoUi.Dim.copy(alpha = 0.45f), Offset(x + spacing * 0.7f, groundY + 20f), Offset(x + spacing * 0.7f, groundY + 20f + (6f + (i % 3) * 4f)), 2f)
            x += spacing
            i++
        }
        // little cactus silhouettes on the horizon for game texture
        drawCactusSilhouette(w * 0.10f, groundY, h * 0.14f, Color(0xFFC9D2C4))
        drawCactusSilhouette(w * 0.88f, groundY, h * 0.11f, Color(0xFFD5DCCF))

        // pick the animated frame
        val bmp: Bitmap
        val running: Boolean
        when (pose) {
            PreviewPose.IDLE -> {
                val step = (1000f / frames.idleFps.coerceAtLeast(1f)).toLong()
                bmp = frames.idle[((localMs / step) % frames.idle.size).toInt()]
                running = false
            }
            PreviewPose.RUN -> {
                val step = maxOf(30L, (1000f / frames.runFps.coerceAtLeast(1f)).toLong())
                bmp = frames.run[((localMs / step) % frames.run.size).toInt()]
                running = true
            }
            PreviewPose.JUMP -> {
                bmp = frames.jump
                running = false
            }
            PreviewPose.DUCK -> {
                val step = (1000f / frames.duckFps.coerceAtLeast(1f)).toLong()
                bmp = frames.duck[((localMs / step) % frames.duck.size).toInt()]
                running = false
            }
        }
        val lift = if (pose == PreviewPose.JUMP) h * (0.10f + 0.22f * sin((localMs / 1000f * Math.PI).toFloat())) else 0f
        val feetY = groundY - lift
        val groundCx = w * 0.5f

        // ground shadow (shrinks while jumping)
        val shadowScale = if (pose == PreviewPose.JUMP) (1f - lift / (h * 0.45f)).coerceIn(0.4f, 1f) else 1f
        drawOval(
            color = Color(0xFF535353).copy(alpha = 0.18f * shadowScale),
            topLeft = Offset(groundCx - w * 0.13f * shadowScale, groundY - 5f),
            size = Size(w * 0.26f * shadowScale, 10f)
        )
        // speed dust behind the runner
        if (running) {
            for (d in 0 until 4) {
                val p = ((localMs * 0.9f + d * 130f) % 520f) / 520f
                val dx = groundCx - w * 0.16f - p * w * 0.14f
                drawRect(
                    DinoUi.Dim.copy(alpha = (1f - p) * 0.55f),
                    Offset(dx, groundY - 4f - p * 14f),
                    Size(6f, 6f)
                )
            }
        }

        // integer nearest-neighbor upscale; bottom-center anchored to the ground line
        val dst = previewDst
        if (!frames.preScaled) {
            val maxK = minOf(w * 0.42f / bmp.width, (h * 0.62f) / bmp.height)
            val k = maxOf(1, floor(maxK).toInt())
            val dw = bmp.width * k.toFloat()
            val dh = bmp.height * k.toFloat()
            dst.set(groundCx - dw / 2f, feetY - dh + k, groundCx + dw / 2f, feetY + k)
        } else {
            val dh = h * 0.58f
            val dw = dh * bmp.width / bmp.height
            dst.set(groundCx - dw / 2f, feetY - dh, groundCx + dw / 2f, feetY)
        }
        drawContext.canvas.nativeCanvas.drawBitmap(bmp, null, dst, previewPaint)

        // Jump arc marker
        if (pose == PreviewPose.JUMP) {
            drawLine(DinoUi.Dim.copy(alpha = 0.35f), Offset(groundCx, feetY + 4f), Offset(groundCx, groundY - 2f), 1.5f)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCactusSilhouette(cx: Float, groundY: Float, height: Float, color: Color) {
    val tw = height * 0.26f
    drawRoundRect(color, Offset(cx - tw / 2f, groundY - height), Size(tw, height), androidx.compose.ui.geometry.CornerRadius(3f, 3f))
    drawRoundRect(color, Offset(cx - height * 0.32f, groundY - height * 0.62f), Size(height * 0.2f, height * 0.16f), androidx.compose.ui.geometry.CornerRadius(2f, 2f))
    drawRoundRect(color, Offset(cx - height * 0.32f, groundY - height * 0.80f), Size(height * 0.14f, height * 0.30f), androidx.compose.ui.geometry.CornerRadius(2f, 2f))
    drawRoundRect(color, Offset(cx + height * 0.12f, groundY - height * 0.52f), Size(height * 0.22f, height * 0.16f), androidx.compose.ui.geometry.CornerRadius(2f, 2f))
    drawRoundRect(color, Offset(cx + height * 0.20f, groundY - height * 0.72f), Size(height * 0.14f, height * 0.32f), androidx.compose.ui.geometry.CornerRadius(2f, 2f))
}
