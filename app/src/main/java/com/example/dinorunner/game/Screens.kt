package com.example.dinorunner.game

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun performHaptic(view: View) {
    // Non-blocking: post off the touch critical path so input is never delayed.
    try {
        view.post {
            try {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            } catch (_: Throwable) {
            }
        }
    } catch (_: Throwable) {
    }
}

/** Start screen shown over the idle dino. */
@Composable
fun HomeScreen(
    selectedDifficulty: Balance.Difficulty,
    bestScore: Int,
    titleUnlocked: Boolean = false,
    onToggleDifficulty: () -> Unit,
    onPlay: () -> Unit,
    onCharacters: () -> Unit,
    onShop: () -> Unit,
    onCollection: () -> Unit,
    onLoadout: () -> Unit,
    onSettings: () -> Unit,
    onDebug: () -> Unit = {},
    equippedSpell: String? = null
) {
    Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.displayCutout),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.pointerInput(Unit) {
                detectTapGestures(onLongPress = { onDebug() })
            }) {
                PixelText("DINO RUNNER", 26.sp, align = TextAlign.Center)
            }
            Spacer(Modifier.height(6.dp))
            PixelText("EXTENDED EDITION", 8.sp, DinoUi.Dim, align = TextAlign.Center)
            if (titleUnlocked) {
                Spacer(Modifier.height(6.dp))
                PixelText("TITLE: ${Balance.ACHIEVEMENT_TITLE}", 7.sp, Color(0xFF8D6E63), align = TextAlign.Center)
            }
            Spacer(Modifier.height(10.dp))
            PixelText("BEST ${selectedDifficulty.label}  ${bestScore.toString().padStart(5, '0')}", 8.sp, DinoUi.Dim, align = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelButton("PLAY", onPlay, filled = true, size = 16.sp, minWidth = 180.dp)
                PixelButton(selectedDifficulty.label, onToggleDifficulty, size = 8.sp, minWidth = 84.dp)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelButton("CHARACTERS", onCharacters, size = 8.sp, minWidth = 110.dp)
                PixelButton("SHOP", onShop, size = 8.sp, minWidth = 76.dp)
                PixelButton("COLLECTION", onCollection, size = 8.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelButton("LOADOUT", onLoadout, size = 8.sp, minWidth = 96.dp)
                PixelButton("SETTINGS", onSettings, size = 8.sp, minWidth = 96.dp)
            }
            Spacer(Modifier.height(6.dp))
            PixelText(
                if (equippedSpell != null) "BOOK: $equippedSpell" else "NO SPELL BOOK EQUIPPED",
                7.sp,
                DinoUi.Dim,
                align = TextAlign.Center
            )
        }
    }
}

@Composable
fun PauseMenu(
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onSettings: () -> Unit,
    onHome: () -> Unit
) {
    CenteredCard {
        PixelText("PAUSED", 18.sp, align = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        PixelButton("RESUME", onResume, filled = true, size = 11.sp, minWidth = 200.dp)
        Spacer(Modifier.height(10.dp))
        PixelButton("RESTART", onRestart, size = 11.sp, minWidth = 200.dp)
        Spacer(Modifier.height(10.dp))
        PixelButton("SETTINGS", onSettings, size = 11.sp, minWidth = 200.dp)
        Spacer(Modifier.height(10.dp))
        PixelButton("HOME", onHome, size = 11.sp, minWidth = 200.dp)
    }
}

@Composable
fun GameOverOverlay(
    score: Int,
    best: Int,
    coinsRun: Int,
    onRestart: () -> Unit,
    onHome: () -> Unit
) {
    CenteredCard {
        PixelText("GAME OVER", 18.sp, align = TextAlign.Center)
        Spacer(Modifier.height(14.dp))
        PixelText("SCORE  ${score.toString().padStart(5, '0')}", 11.sp)
        Spacer(Modifier.height(8.dp))
        PixelText("BEST   ${best.toString().padStart(5, '0')}", 11.sp, DinoUi.Dim)
        Spacer(Modifier.height(8.dp))
        PixelText("COINS  +$coinsRun", 11.sp)
        if (score > 0 && score >= best) {
            Spacer(Modifier.height(8.dp))
            PixelText("NEW BEST!", 10.sp)
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PixelButton("RETRY", onRestart, filled = true, size = 11.sp, minWidth = 110.dp)
            PixelButton("HOME", onHome, size = 11.sp, minWidth = 110.dp)
        }
    }
}

@Composable
fun SpriteGalleryPanel(onClose: () -> Unit) {
    PanelScaffold("SPRITES", onClose) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(androidx.compose.foundation.rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            for (skin in SKINS) {
                val set = Sprites.get(skin)
                PixelText(skin.name.uppercase(), 9.sp)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SpritePreview(set.run1); SpritePreview(set.run2); SpritePreview(set.jump); SpritePreview(set.duck1); SpritePreview(set.dead)
                }
            }
            Spacer(Modifier.height(6.dp))
            PixelText("OBSTACLES / FX", 9.sp)
            val demo = Sprites.get(SKINS.first())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SpritePreview(demo.cactusSmall); SpritePreview(demo.cactusLarge); SpritePreview(demo.bird1); SpritePreview(demo.bird2); SpritePreview(demo.cloud)
            }
        }
    }
}

@Composable
private fun SpritePreview(bmp: android.graphics.Bitmap) {
    androidx.compose.foundation.Canvas(Modifier.size(48.dp)) {
        drawIntoCanvas { c ->
            val p = android.graphics.Paint().apply { isFilterBitmap = false; isAntiAlias = false }
            val dst = android.graphics.RectF(0f, 0f, size.width, size.height)
            c.nativeCanvas.drawBitmap(bmp, null, dst, p)
        }
    }
}
@Composable
private fun CenteredCard(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DinoUi.Scrim)
            .pointerInput(Unit) { detectTapGestures { } },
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
                    .pixelFrame(DinoUi.Paper, DinoUi.Ink)
                    .padding(horizontal = 30.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                content()
            }
        }
    }
}
