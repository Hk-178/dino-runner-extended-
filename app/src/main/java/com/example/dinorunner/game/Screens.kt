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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun performHaptic(view: View) {
    try {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    } catch (_: Throwable) {
    }
}

/** Start screen shown over the idle dino. */
@Composable
fun HomeScreen(
    onPlay: () -> Unit,
    onShop: () -> Unit,
    onAchievements: () -> Unit,
    onSettings: () -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PixelText("DINO RUNNER", 26.sp, align = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            PixelText("EXTENDED EDITION", 8.sp, DinoUi.Dim, align = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            PixelButton("PLAY", onPlay, filled = true, size = 16.sp, minWidth = 220.dp)
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PixelButton("SHOP", onShop, size = 9.sp, minWidth = 90.dp)
                PixelButton("ACHIEVEMENTS", onAchievements, size = 9.sp)
                PixelButton("SETTINGS", onSettings, size = 9.sp, minWidth = 90.dp)
            }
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
private fun CenteredCard(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DinoUi.Scrim)
            .pointerInput(Unit) { detectTapGestures { } },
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
