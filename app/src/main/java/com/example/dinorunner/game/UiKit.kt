package com.example.dinorunner.game

import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dinorunner.R

/** Chrome-Dino palette: one ink colour on off-white paper. No gradients, no rounded corners. */
object DinoUi {
    val Ink = Color(0xFF535353)
    val Paper = Color(0xFFF7F7F7)
    val Dim = Color(0xFF9B9B9B)
    val Soft = Color(0xFFE6E6E6)
    val Scrim = Color(0xE6F7F7F7)

    /** Same pixel font for the canvas HUD; set once in MainActivity. */
    var typeface: Typeface = Typeface.MONOSPACE
}

val PixelFont = FontFamily(Font(R.font.press_start_2p))

/** Pixel border with notched corners, drawn in a single draw pass. */
fun Modifier.pixelFrame(fill: Color, border: Color, px: Dp = 3.dp): Modifier = this.drawBehind {
    val p = px.toPx()
    val w = size.width
    val h = size.height
    // non-overlapping rects, so translucent fills never double up
    drawRect(fill, Offset(p, p), Size(w - 2 * p, h - 2 * p))
    drawRect(border, Offset(p, 0f), Size(w - 2 * p, p))
    drawRect(border, Offset(p, h - p), Size(w - 2 * p, p))
    drawRect(border, Offset(0f, p), Size(p, h - 2 * p))
    drawRect(border, Offset(w - p, p), Size(p, h - 2 * p))
}

@Composable
fun PixelText(
    text: String,
    size: TextUnit = 10.sp,
    color: Color = DinoUi.Ink,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            color = color,
            fontSize = size,
            fontFamily = PixelFont,
            textAlign = align,
            lineHeight = size * 1.5f
        )
    )
}

@Composable
fun PixelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
    size: TextUnit = 10.sp,
    minWidth: Dp = 0.dp
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val dark = enabled && (filled != pressed) // pressing inverts the colours
    val fill = if (dark) DinoUi.Ink else DinoUi.Paper
    val fg = when {
        !enabled -> DinoUi.Dim
        dark -> DinoUi.Paper
        else -> DinoUi.Ink
    }
    val bd = if (enabled) DinoUi.Ink else DinoUi.Dim
    Box(
        modifier = modifier
            .graphicsLayer {
                val down = pressed && enabled
                scaleX = if (down) 0.96f else 1f
                scaleY = if (down) 0.96f else 1f
                translationY = if (down) 2f else 0f
            }
            .widthIn(min = minWidth)
            .pixelFrame(fill, bd)
            .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        PixelText(text, size, fg, align = TextAlign.Center)
    }
}

@Composable
fun PixelToggle(on: Boolean, onChange: (Boolean) -> Unit) {
    PixelButton(
        text = if (on) "ON" else "OFF",
        onClick = { onChange(!on) },
        filled = on,
        minWidth = 72.dp,
        size = 10.sp
    )
}

/** [-]  70%  [+] stepper, simpler and more reliable than a drag slider on a game screen. */
@Composable
fun PixelStepper(valueLabel: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        PixelButton("-", onMinus, size = 12.sp)
        PixelText(valueLabel, 10.sp, modifier = Modifier.widthIn(min = 72.dp), align = TextAlign.Center)
        PixelButton("+", onPlus, size = 12.sp)
    }
}

@Composable
fun PixelProgress(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
            .border(2.dp, DinoUi.Ink)
            .padding(2.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(DinoUi.Ink)
        )
    }
}

// ---------------------------------------------------------------- pixel icons

private val ARROW_UP = listOf(
    "....#....",
    "...###...",
    "..#####..",
    ".#######.",
    "#########",
    "...###...",
    "...###...",
    "...###..."
)

private val PAUSE_ICON = listOf(
    "###..###",
    "###..###",
    "###..###",
    "###..###",
    "###..###",
    "###..###",
    "###..###",
    "###..###"
)

enum class PixelIconKind { UP, DOWN, PAUSE }

private fun DrawScope.drawPixelGrid(rows: List<String>, color: Color, flipY: Boolean, box: Float) {
    val cols = rows[0].length
    val cell = box / maxOf(cols, rows.size)
    val ox = (size.width - cell * cols) / 2f
    val oy = (size.height - cell * rows.size) / 2f
    for (r in rows.indices) {
        val row = rows[if (flipY) rows.size - 1 - r else r]
        for (c in row.indices) {
            if (row[c] == '#') {
                drawRect(color, Offset(ox + c * cell, oy + r * cell), Size(cell, cell))
            }
        }
    }
}

@Composable
fun PixelIcon(kind: PixelIconKind, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val box = minOf(size.width, size.height)
        when (kind) {
            PixelIconKind.UP -> drawPixelGrid(ARROW_UP, color, false, box)
            PixelIconKind.DOWN -> drawPixelGrid(ARROW_UP, color, true, box)
            PixelIconKind.PAUSE -> drawPixelGrid(PAUSE_ICON, color, false, box)
        }
    }
}

// ---------------------------------------------------------------- game controls

/**
 * Press-and-hold button. Each button tracks its own pointer, so jump and duck
 * can be held at the same time. Release is also fired if the button leaves
 * composition while pressed (e.g. pause), so the dino never stays ducked.
 * Pressed visuals are read in draw phase only to avoid per-press recomposition.
 */
@Composable
fun HoldButton(
    kind: PixelIconKind,
    size: Dp,
    onPressed: () -> Unit,
    onReleased: () -> Unit
) {
    val buttonSize = size
    val pressedState = remember { mutableStateOf(false) }
    val press by rememberUpdatedState(onPressed)
    val release by rememberUpdatedState(onReleased)
    DisposableEffect(Unit) {
        onDispose { if (pressedState.value) release() }
    }
    Box(
        modifier = Modifier
            .size(size)
            .drawBehind {
                val pressed = pressedState.value
                val fill = if (pressed) DinoUi.Ink.copy(alpha = 0.9f) else DinoUi.Paper.copy(alpha = 0.6f)
                val border = DinoUi.Ink.copy(alpha = 0.85f)
                val p = 4.dp.toPx()
                val w = this.size.width
                val h = this.size.height
                drawRect(fill, Offset(p, p), Size(w - 2 * p, h - 2 * p))
                drawRect(border, Offset(p, 0f), Size(w - 2 * p, p))
                drawRect(border, Offset(p, h - p), Size(w - 2 * p, p))
                drawRect(border, Offset(0f, p), Size(p, h - 2 * p))
                drawRect(border, Offset(w - p, p), Size(p, h - 2 * p))
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    if (!pressedState.value) {
                        pressedState.value = true
                        LatencyProbe.onTouchDown(kind.name)
                        press()
                    }
                    waitForUpOrCancellation()
                    if (pressedState.value) {
                        pressedState.value = false
                        release()
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Read pressed state in draw phase only (no recomposition on press).
        Canvas(Modifier.size(buttonSize * 0.46f)) {
            val iconColor = if (pressedState.value) DinoUi.Paper else DinoUi.Ink
            val box = minOf(this.size.width, this.size.height)
            when (kind) {
                PixelIconKind.UP -> drawPixelGrid(ARROW_UP, iconColor, false, box)
                PixelIconKind.DOWN -> drawPixelGrid(ARROW_UP, iconColor, true, box)
                PixelIconKind.PAUSE -> drawPixelGrid(PAUSE_ICON, iconColor, false, box)
            }
        }
    }
}

@Composable
fun ControlButtons(
    state: GameState,
    onJumpPressed: () -> Unit,
    onJumpReleased: () -> Unit,
    onDuckPressed: () -> Unit,
    onDuckReleased: () -> Unit,
    onInvincibility: (() -> Unit)? = null,
    onSkill: (() -> Unit)? = null
) {
    val base = 76.dp * state.settings.buttonScale
    val small = base * 0.68f
    val book = state.selectedBook()
    val spellReady = book != null && (state.skill(book.skillId)?.learned == true)
    val showSkill = onSkill != null && spellReady
    val showInv = onInvincibility != null && (state.invincibilityCount > 0 || state.invincibilityMs > 0f)
    val align = if (state.settings.leftHanded) Alignment.Start else Alignment.End
    Column(horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showInv || showSkill) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (showSkill) {
                    SkillButton(state, small) { onSkill() }
                }
                if (showInv) {
                    InvButton(state, small) { if (onInvincibility != null) onInvincibility() }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp * state.settings.buttonScale)) {
            HoldButton(PixelIconKind.UP, base, onJumpPressed, onJumpReleased)
            HoldButton(PixelIconKind.DOWN, base, onDuckPressed, onDuckReleased)
        }
    }
}

@Composable
private fun InvButton(state: GameState, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val active = state.invincibilityMs > 0f
    Box(
        modifier = Modifier
            .size(size)
            .pixelFrame(if (active) DinoUi.Ink.copy(alpha = 0.85f) else DinoUi.Paper.copy(alpha = 0.7f), DinoUi.Ink.copy(alpha = 0.85f), 3.dp)
            .then(if (!active && state.invincibilityCount > 0) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (active) {
            val sec = (state.invincibilityMs / 1000f).toInt() + 1
            PixelText("${sec}s", 8.sp, DinoUi.Paper)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PixelText("INV", 7.sp)
                PixelText("x${state.invincibilityCount}", 7.sp, DinoUi.Dim)
            }
        }
    }
}

@Composable
private fun SkillButton(state: GameState, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val book = state.selectedBook() ?: return
    val lvl = state.bookLevel(book)
    val cd = state.spellCooldownMs
    val maxCd = SpellCatalog.cooldownMs(book.variant, lvl).coerceAtLeast(1f)
    val ready = cd <= 0f
    val spellColor = Color(SpellCatalog.forVariant(book.variant).color)
    val iconAlpha = if (ready) 1f else 0.28f
    Box(
        modifier = Modifier
            .size(size)
            .pixelFrame(
                if (ready) DinoUi.Paper.copy(alpha = 0.75f) else DinoUi.Soft.copy(alpha = 0.55f),
                DinoUi.Ink.copy(alpha = if (ready) 0.85f else 0.45f),
                3.dp
            )
            .then(if (ready) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                BookSprite(
                    variant = book.variant,
                    open = ready,
                    glow = ready,
                    size = if (size.value >= 50f) 28.dp else 22.dp,
                    glowColor = spellColor,
                    modifier = Modifier.drawBehind {
                        if (!ready) drawRect(Color.Black.copy(alpha = 0.08f))
                    }
                )
                if (!ready) {
                    // fade the icon while cooling down
                    androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                        drawRect(Color(0xFFF7F7F7).copy(alpha = 0.55f))
                    }
                }
            }
            PixelText("L$lvl", 6.sp, if (ready) DinoUi.Ink else DinoUi.Dim.copy(alpha = 0.7f))
        }
        if (!ready) {
            val frac = (cd / maxCd).coerceIn(0f, 1f)
            androidx.compose.foundation.Canvas(Modifier.matchParentSize().padding(4.dp)) {
                drawArc(
                    color = DinoUi.Ink.copy(alpha = 0.18f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = true
                )
                drawArc(
                    color = spellColor.copy(alpha = 0.45f),
                    startAngle = -90f,
                    sweepAngle = 360f * frac,
                    useCenter = true
                )
            }
            val secs = ((cd / 1000f) * 10f).toInt() / 10f
            val label = if (secs >= 1f) "${kotlin.math.ceil(cd / 1000f).toInt()}s" else String.format("%.1f", secs)
            Box(
                modifier = Modifier
                    .matchParentSize(),
                contentAlignment = Alignment.Center
            ) {
                PixelText(label, 8.sp, DinoUi.Ink.copy(alpha = 0.9f))
            }
        }
    }
}

@Composable
fun PauseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    Box(
        modifier = modifier
            .size(40.dp)
            .pixelFrame(
                if (pressed) DinoUi.Ink else DinoUi.Paper.copy(alpha = 0.6f),
                DinoUi.Ink.copy(alpha = 0.85f),
                3.dp
            )
            .clickable(interactionSource = src, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        PixelIcon(PixelIconKind.PAUSE, if (pressed) DinoUi.Paper else DinoUi.Ink, Modifier.size(16.dp))
    }
}

// ---------------------------------------------------------------- panels

@Composable
fun PanelScaffold(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DinoUi.Scrim)
            .pointerInput(Unit) { detectTapGestures { } }, // swallow taps behind the panel
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .fillMaxHeight(0.88f)
                    .pixelFrame(DinoUi.Paper, DinoUi.Ink)
                    .padding(18.dp)
            ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PixelText(title, 14.sp, modifier = Modifier.weight(1f))
                PixelButton("X", onClose, size = 10.sp)
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().height(3.dp).background(DinoUi.Ink))
            Spacer(Modifier.height(12.dp))
            content()
            }
        }
    }
}
