package com.example.dinorunner

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.dinorunner.game.AchievementsPanel
import com.example.dinorunner.game.ControlButtons
import com.example.dinorunner.game.DinoUi
import com.example.dinorunner.game.GameAudio
import com.example.dinorunner.game.GameEngine
import com.example.dinorunner.game.GameOverOverlay
import com.example.dinorunner.game.GamePhase
import com.example.dinorunner.game.GameRepository
import com.example.dinorunner.game.GameState
import com.example.dinorunner.game.HomeScreen
import com.example.dinorunner.game.PauseButton
import com.example.dinorunner.game.PauseMenu
import com.example.dinorunner.game.SettingsPanel
import com.example.dinorunner.game.ShopPanel
import com.example.dinorunner.game.drawHud
import com.example.dinorunner.game.performHaptic
import com.example.dinorunner.game.renderGame
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUi()

        ResourcesCompat.getFont(this, R.font.press_start_2p)?.let { DinoUi.typeface = it }

        val repo = GameRepository(applicationContext)
        val audio = GameAudio()
        val state = GameState()
        val engine = GameEngine(audio) { /* saving is done from the UI layer */ }

        setContent {
            DinoRunnerApp(state = state, engine = engine, repo = repo, audio = audio)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    private fun hideSystemUi() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}

private enum class Overlay { NONE, PAUSE, SETTINGS, SHOP, ACHIEVEMENTS }

@Composable
fun DinoRunnerApp(
    state: GameState,
    engine: GameEngine,
    repo: GameRepository,
    audio: GameAudio
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var frameTick by remember { mutableLongStateOf(0L) }
    var overlay by remember { mutableStateOf(Overlay.NONE) }

    // display cutout (notch) insets, so HUD text is never hidden
    val density = LocalDensity.current
    val layoutDir = LocalLayoutDirection.current
    val cutout = WindowInsets.displayCutout
    val cutLeft = cutout.getLeft(density, layoutDir).toFloat()
    val cutRight = cutout.getRight(density, layoutDir).toFloat()

    engine.hapticCallback = { performHaptic(view) }

    fun saveNow() {
        scope.launch { repo.save(state) }
    }

    fun closePanel() {
        overlay = if (state.phase == GamePhase.PAUSED) Overlay.PAUSE else Overlay.NONE
    }

    fun pauseGame() {
        if (state.phase == GamePhase.RUNNING) {
            engine.pause(state)
            overlay = Overlay.PAUSE
        }
    }

    // load saved data once
    LaunchedEffect(Unit) {
        repo.loadInto(state)
        audio.init()
        state.requestRedraw()
    }

    DisposableEffect(Unit) {
        onDispose { audio.release() }
    }

    // auto-pause + save when the app goes to the background
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        pauseGame()
        saveNow()
    }

    // Fixed-timestep loop. It sleeps completely while nothing is animating
    // (home, pause, menus), so the idle game costs ~0 CPU/GPU and battery.
    LaunchedEffect(Unit) {
        val stepNs = 1_000_000_000L / 60L
        var lastNs = 0L
        var acc = 0L
        while (true) {
            if (state.phase != GamePhase.RUNNING && !state.hasActiveEffects()) {
                snapshotFlow { state.phase }.first { it == GamePhase.RUNNING }
                lastNs = 0L
                acc = 0L
            }
            val now = withFrameNanos { it }
            if (lastNs == 0L) {
                lastNs = now
                continue
            }
            var delta = now - lastNs
            if (delta > 100_000_000L) delta = 100_000_000L // clamp big gaps
            lastNs = now
            acc += delta
            var steps = 0
            while (acc >= stepNs && steps < 5) {
                engine.update(state, 1f / 60f)
                acc -= stepNs
                steps++
            }
            frameTick = now
        }
    }

    // save on game over
    LaunchedEffect(state.phase) {
        if (state.phase == GamePhase.GAME_OVER) repo.save(state)
    }

    BackHandler(enabled = overlay != Overlay.NONE || state.phase == GamePhase.RUNNING) {
        when (overlay) {
            Overlay.NONE -> pauseGame()
            Overlay.PAUSE -> {
                overlay = Overlay.NONE
                engine.resume(state)
            }
            else -> closePanel()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DinoUi.Paper)
    ) {
        // ---- game canvas (only redraws when the loop ticks or a redraw is requested)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = frameTick
            val r = state.redrawTick
            if (t < 0L || r < 0) return@Canvas

            var shakeX = 0f
            var shakeY = 0f
            if (state.shakeMs > 0f) {
                val mag = state.shakeMag * (state.shakeMs / 350f)
                shakeX = ((t / 16_000_000L % 5) - 2) * mag * 0.3f
                shakeY = (((t / 16_000_000L + 2) % 5) - 2) * mag * 0.3f
            }
            withTransform({ translate(shakeX, shakeY) }) {
                renderGame(state)
                drawHud(state, cutLeft, cutRight)
            }
        }

        // ---- UI layer, kept clear of the display cutout
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
        ) {
            if (state.phase == GamePhase.RUNNING && overlay == Overlay.NONE) {
                PauseButton(
                    onClick = { pauseGame() },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 16.dp, top = 12.dp)
                )
                Box(
                    modifier = Modifier
                        .align(if (state.settings.leftHanded) Alignment.BottomStart else Alignment.BottomEnd)
                        .padding(start = 28.dp, end = 28.dp, bottom = 20.dp)
                ) {
                    ControlButtons(
                        state = state,
                        onJumpPressed = { engine.onJumpPressed(state) },
                        onJumpReleased = { engine.onJumpReleased(state) },
                        onDuckPressed = { engine.onDuckPressed(state) },
                        onDuckReleased = { engine.onDuckReleased(state) }
                    )
                }
            }

            if (overlay == Overlay.NONE) {
                when (state.phase) {
                    GamePhase.READY -> HomeScreen(
                        onPlay = {
                            engine.startOrRestart(state)
                            saveNow()
                        },
                        onShop = { overlay = Overlay.SHOP },
                        onAchievements = { overlay = Overlay.ACHIEVEMENTS },
                        onSettings = { overlay = Overlay.SETTINGS }
                    )
                    GamePhase.GAME_OVER -> GameOverOverlay(
                        score = state.score,
                        best = state.highScore,
                        coinsRun = state.coinsRun,
                        onRestart = {
                            engine.startOrRestart(state)
                            saveNow()
                        },
                        onHome = { engine.goHome(state) }
                    )
                    else -> {}
                }
            }

            when (overlay) {
                Overlay.PAUSE -> PauseMenu(
                    onResume = {
                        overlay = Overlay.NONE
                        engine.resume(state)
                    },
                    onRestart = {
                        overlay = Overlay.NONE
                        engine.startOrRestart(state)
                        saveNow()
                    },
                    onSettings = { overlay = Overlay.SETTINGS },
                    onHome = {
                        overlay = Overlay.NONE
                        engine.goHome(state)
                        saveNow()
                    }
                )
                Overlay.SETTINGS -> SettingsPanel(
                    settings = state.settings,
                    onChange = { newSettings ->
                        state.settings = newSettings
                        saveNow()
                    },
                    onClose = { closePanel() }
                )
                Overlay.SHOP -> ShopPanel(
                    state = state,
                    onBuy = { skin ->
                        engine.buySkin(state, skin)
                        state.uiTick++
                        state.requestRedraw()
                        saveNow()
                    },
                    onClose = { closePanel() }
                )
                Overlay.ACHIEVEMENTS -> AchievementsPanel(
                    state = state,
                    onClaim = { id ->
                        engine.claimMission(state, id)
                        state.uiTick++
                        saveNow()
                    },
                    onClose = { closePanel() }
                )
                else -> {}
            }
        }
    }
}
