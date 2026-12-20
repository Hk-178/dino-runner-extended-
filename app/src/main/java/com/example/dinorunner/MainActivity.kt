package com.example.dinorunner

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import com.example.dinorunner.game.pixelFrame
import com.example.dinorunner.game.PixelText
import com.example.dinorunner.game.PixelButton
import com.example.dinorunner.game.SKINS
import com.example.dinorunner.game.EnemyType
import com.example.dinorunner.game.Enemy
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.positionChanged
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.dinorunner.game.AchievementLogic
import com.example.dinorunner.game.Balance
import com.example.dinorunner.game.CharacterCatalog
import com.example.dinorunner.game.CharactersPanel
import com.example.dinorunner.game.CollectionPanel
import com.example.dinorunner.game.DinoUi
import com.example.dinorunner.game.GameAudio
import com.example.dinorunner.game.GameEngine
import com.example.dinorunner.game.GameOverOverlay
import com.example.dinorunner.game.GamePhase
import com.example.dinorunner.game.GameRepository
import com.example.dinorunner.game.GameState
import com.example.dinorunner.game.HomeScreen
import com.example.dinorunner.game.LoadoutPanel
import com.example.dinorunner.game.SpellCatalog
import com.example.dinorunner.game.PauseButton
import com.example.dinorunner.game.PauseMenu
import com.example.dinorunner.game.SettingsPanel
import com.example.dinorunner.game.ShopPanel
import com.example.dinorunner.game.SpriteGalleryPanel
import com.example.dinorunner.game.PlayerStore
import com.example.dinorunner.game.drawHud
import com.example.dinorunner.game.performHaptic
import com.example.dinorunner.game.renderGame
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.setBackgroundColor(android.graphics.Color.parseColor("#F7F7F7"))
        applyCutoutMode()
        hideSystemUi()

        ResourcesCompat.getFont(this, R.font.press_start_2p)?.let { DinoUi.typeface = it }

        val repo = GameRepository(applicationContext)
        val audio = GameAudio(applicationContext)
        val state = GameState()
        val playerStore = PlayerStore()
        val engine = GameEngine(audio) { /* saving is done from the UI layer */ }

        setContent {
            DinoRunnerApp(state = state, engine = engine, repo = repo, audio = audio, playerStore = playerStore)
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    private fun applyCutoutMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val lp = window.attributes
            lp.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            window.attributes = lp
        }
    }

    private fun hideSystemUi() {
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}

private enum class Overlay { NONE, PAUSE, SETTINGS, SHOP, COLLECTION, CHARACTERS, LOADOUT }

@Composable
fun DinoRunnerApp(
    state: GameState,
    engine: GameEngine,
    repo: GameRepository,
    audio: GameAudio,
    playerStore: PlayerStore
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var frameTick by remember { mutableLongStateOf(0L) }
    var overlay by remember { mutableStateOf(Overlay.NONE) }
    var debugOpen by remember { mutableStateOf(false) }
    val player by playerStore.state.collectAsState()

    // Display cutout (notch) insets. Read reactively so rotation updates them live.
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDir = LocalLayoutDirection.current
    val cutout = WindowInsets.displayCutout
    val cutLeft = cutout.getLeft(density, layoutDir).toFloat()
    val cutRight = cutout.getRight(density, layoutDir).toFloat()

    engine.hapticCallback = { performHaptic(view) }

    fun saveNow() {
        scope.launch { repo.save(state) }
    }

    fun commit() {
        playerStore.publishFrom(state)
        state.requestRedraw()
        saveNow()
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
        engine.syncAchievements(state, silent = true)
        playerStore.publishFrom(state)
        repo.save(state)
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

    // Game loop. Clamped variable timestep so movement is smooth at the display
    // refresh rate (90/120Hz) and input is applied with minimal latency.
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            if (state.phase != GamePhase.RUNNING && !state.hasActiveEffects()) {
                // Sleep until the game starts running; sync clock so first frame doesn't stutter.
                snapshotFlow { state.phase }.first { it == GamePhase.RUNNING || state.hasActiveEffects() }
                lastNs = withFrameNanos { it }
                // fall through to render one frame immediately
            }
            val now = withFrameNanos { it }
            if (lastNs == 0L) {
                lastNs = now
            }
            var dtNs = now - lastNs
            if (dtNs > 50_000_000L) dtNs = 50_000_000L // clamp big gaps (max 50ms)
            lastNs = now
            val dtSec = dtNs.toFloat() / 1_000_000_000f
            engine.update(state, dtSec)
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
        // ---- game canvas: full-bleed, draws edge-to-edge under the cutout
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

        // ---- UI layer: backgrounds/scrims stay full-bleed; only interactive/readable
        // items are padded clear of the display cutout.
        Box(modifier = Modifier.fillMaxSize()) {
            if (state.phase == GamePhase.RUNNING && overlay == Overlay.NONE) {
                // Touch zones: bottom half only. Left = duck (hold), Right = jump (on down).
                // Tracks each pointer ID separately; sliding out of zone ends action (no switch).
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(state) {
                            val active = mutableMapOf<Long, Int>() // pointerId -> 0=duck,1=jump
                            awaitEachGesture {
                                fun zoneFor(pos: androidx.compose.ui.geometry.Offset): Int? {
                                    if (pos.y < size.height / 2f) return null
                                    return if (pos.x < size.width / 2f) 0 else 1
                                }
                                fun applyDown(id: Long, z: Int) {
                                    active[id] = z
                                    if (z == 1) engine.onJumpPressed(state) else engine.onDuckPressed(state)
                                }
                                fun applyUp(id: Long) {
                                    when (active.remove(id)) {
                                        1 -> engine.onJumpReleased(state)
                                        0 -> engine.onDuckReleased(state)
                                        else -> {}
                                    }
                                }
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val z0 = zoneFor(down.position)
                                if (z0 != null) {
                                    applyDown(down.id.value, z0)
                                    down.consume()
                                }
                                while (true) {
                                    val event = awaitPointerEvent()
                                    for (change in event.changes) {
                                        val id = change.id.value
                                        if (change.changedToDown()) {
                                            val z = zoneFor(change.position)
                                            if (z != null) {
                                                applyDown(id, z)
                                                change.consume()
                                            }
                                        } else if (change.changedToUpIgnoreConsumed()) {
                                            if (active.containsKey(id)) {
                                                applyUp(id)
                                                change.consume()
                                            }
                                        } else if (change.pressed && active.containsKey(id)) {
                                            val z = active[id]
                                            val nowZone = zoneFor(change.position)
                                            if (nowZone != z) {
                                                applyUp(id)
                                                change.consume()
                                            }
                                        }
                                    }
                                    if (event.changes.none { it.pressed }) break
                                }
                                val ids = active.keys.toList()
                                for (id in ids) applyUp(id)
                            }
                        }
                )

                // Top-corner buttons (consume touches; placed above zone layer)
                PauseButton(
                    onClick = { pauseGame() },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(start = 16.dp, top = 12.dp)
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .windowInsetsPadding(WindowInsets.displayCutout)
                        .padding(end = 16.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val book = state.selectedBook()
                    val spellReady = book != null && (state.skill(book.skillId)?.learned == true)
                    if (spellReady) {
                        com.example.dinorunner.game.SkillButton(state, 46.dp) { engine.castSelectedSpell(state) }
                    }
                    if (state.invincibilityCount > 0 || state.invincibilityMs > 0f) {
                        com.example.dinorunner.game.InvButton(state, 46.dp) { engine.activateInvincibility(state) }
                    }
                }

                // Minimal touch hints for first few seconds of run
                if (state.runMs < 4500f) {
                    val alpha = if (state.runMs < 3000f) 0.35f else ((4500f - state.runMs) / 1500f * 0.35f).coerceIn(0f, 0.35f)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 24.dp, bottom = 4.dp)
                    ) {
                        PixelText("HOLD: DUCK", 7.sp, DinoUi.Dim.copy(alpha = alpha))
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 24.dp, bottom = 4.dp)
                    ) {
                        PixelText("TAP: JUMP", 7.sp, DinoUi.Dim.copy(alpha = alpha))
                    }
                }
            }

            if (overlay == Overlay.NONE) {
                when (state.phase) {
                    GamePhase.READY -> HomeScreen(
                        selectedDifficulty = state.settings.difficulty,
                        bestScore = state.bestForCurrent(),
                        titleUnlocked = AchievementLogic.allSetsComplete(state),
                        onToggleDifficulty = {
                            val order = Balance.Difficulty.entries
                            val cur = state.settings.difficulty
                            var idx = (order.indexOf(cur) + 1) % order.size
                            var next = order[idx]
                            val bestNormal = state.bestByDifficulty[Balance.Difficulty.NORMAL] ?: 0
                            val bestHard = state.bestByDifficulty[Balance.Difficulty.HARD] ?: 0
                            var guard = 0
                            while (!state.testUnlock && !Balance.isDifficultyUnlocked(next, bestNormal, bestHard) && guard < 8) {
                                idx = (idx + 1) % order.size
                                next = order[idx]
                                guard++
                            }
                            state.settings = state.settings.copy(difficulty = next)
                            state.speed = state.tuning().startSpeed
                            state.requestRedraw()
                            saveNow()
                        },
                        onPlay = {
                            engine.startOrRestart(state)
                            saveNow()
                        },
                        onCharacters = {
                            engine.syncAchievements(state, silent = true)
                            playerStore.publishFrom(state)
                            overlay = Overlay.CHARACTERS
                        },
                        onShop = { overlay = Overlay.SHOP; playerStore.publishFrom(state) },
                        onCollection = {
                            engine.syncAchievements(state, silent = true)
                            playerStore.publishFrom(state)
                            overlay = Overlay.COLLECTION
                        },
                        onLoadout = {
                            engine.syncAchievements(state, silent = true)
                            playerStore.publishFrom(state)
                            overlay = Overlay.LOADOUT
                        },
                        onSettings = { overlay = Overlay.SETTINGS },
                        onDebug = { debugOpen = !debugOpen },
                        equippedSpell = state.selectedSpell()?.name
                    )
                    GamePhase.GAME_OVER -> GameOverOverlay(
                        score = state.score,
                        best = state.bestForCurrent(),
                        coinsRun = state.coinsRun,
                        onRestart = {
                            engine.startOrRestart(state)
                            saveNow()
                        },
                        onHome = {
                            engine.goHome(state)
                            saveNow()
                        }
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
                    state = state,
                    onChange = { newSettings ->
                        state.settings = newSettings
                        saveNow()
                    },
                    onCheckUpdates = {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Hk-178/dino-runner-extended-/releases/latest"))
                        context.startActivity(intent)
                    },
                    onClose = { closePanel() }
                )
                Overlay.SHOP -> {
                    engine.ensureShopBooks(state)
                    ShopPanel(
                        player = player,
                        onBuyCharacter = { spec ->
                            engine.buyOrEquipCharacter(state, spec)
                            commit()
                        },
                        onBuyInvincibility = {
                            if (engine.buyInvincibility(state)) commit()
                        },
                        onBuyBook = { offer ->
                            val real = state.shopBooks.firstOrNull { it.id == offer.id }
                                ?: com.example.dinorunner.game.BookOffer(offer.id, offer.name, offer.price, offer.skillId, offer.variant)
                            if (engine.buyBook(state, real)) commit()
                        },
                        onClose = { closePanel() }
                    )
                }
                Overlay.COLLECTION -> CollectionPanel(
                    player = player,
                    onClaim = { id ->
                        engine.claimAchievement(state, id)
                        commit()
                    },
                    onClose = { closePanel() }
                )
                Overlay.LOADOUT -> LoadoutPanel(
                    player = player,
                    onEquip = { id ->
                        engine.equipBook(state, id)
                        commit()
                    },
                    onUpgrade = { id ->
                        engine.upgradeBook(state, id)
                        commit()
                    },
                    onClose = { closePanel() }
                )
                Overlay.CHARACTERS -> CharactersPanel(
                    player = player,
                    onBuyOrEquip = { spec ->
                        engine.buyOrEquipCharacter(state, spec)
                        commit()
                    },
                    onClose = { closePanel() }
                )
                Overlay.NONE -> {}
            }
        }

        if (debugOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.displayCutout)
                    .padding(top = 8.dp)
                    .pixelFrame(DinoUi.Paper.copy(alpha = 0.95f), DinoUi.Ink, 2.dp)
                    .padding(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PixelText("DEBUG", 8.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelButton("+500", { state.coinsBank += 500; state.uiTick++; saveNow() }, size = 7.sp, minWidth = 56.dp)
                        PixelButton("UNLOCK", {
                            for (c in CharacterCatalog.all) state.ownedSkins.add(c.id)
                            state.invincibilityCount += 5
                            for (def in SpellCatalog.all()) {
                                val sk = state.skills.firstOrNull { it.id == def.skillId }
                                    ?: com.example.dinorunner.game.SkillState(def.skillId).also { state.skills.add(it) }
                                sk.learned = true
                                sk.level = 5
                            }
                            engine.syncAchievements(state, silent = true)
                            state.uiTick++; saveNow()
                        }, size = 7.sp, minWidth = 70.dp)
                        PixelButton(if (state.debugHitboxes) "HITBOX ON" else "HITBOX", {
                            state.debugHitboxes = !state.debugHitboxes
                            state.uiTick++
                            state.requestRedraw()
                        }, size = 6.sp, minWidth = 56.dp)
                        PixelButton("CLOSE", { debugOpen = false }, size = 7.sp, minWidth = 56.dp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PixelButton("RAPTOR", { state.enemies.add(Enemy(EnemyType.RAPTOR, state.world.width + 60f, state.groundTop()-64f,72f,64f)); state.requestRedraw() }, size = 6.sp, minWidth = 60.dp)
                        PixelButton("BAT", { val y=state.groundTop()-110f; state.enemies.add(Enemy(EnemyType.BONE_BAT, state.world.width + 60f, y,56f,36f, baseY=y)); state.requestRedraw() }, size = 6.sp, minWidth = 50.dp)
                        PixelButton("ROCK", { state.enemies.add(Enemy(EnemyType.BOULDER, state.world.width + 60f, state.groundTop()-58f,58f,58f)); state.requestRedraw() }, size = 6.sp, minWidth = 50.dp)
                        PixelButton("HAWK", { state.enemies.add(Enemy(EnemyType.SKY_HAWK, state.world.width + 120f, 40f,64f,40f)); state.requestRedraw() }, size = 6.sp, minWidth = 50.dp)
                    }
                    PixelText("COMPLETE ACHIEVEMENT LEVEL", 6.sp, DinoUi.Dim)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (def in com.example.dinorunner.game.ACHIEVEMENTS) {
                            val short = when (def.id) {
                                "runner" -> "RUN"
                                "marathon" -> "MAR"
                                "collector" -> "COIN"
                                "bird_dodger" -> "BIRD"
                                "monster_hunter" -> "HUNT"
                                "unstoppable" -> "INV"
                                "speed_demon" -> "NITRO"
                                "archer" -> "ARW"
                                "scholar" -> "BOOK"
                                "skill_master" -> "SKILL"
                                "collector_chars" -> "CHARS"
                                else -> def.id.take(4).uppercase()
                            }
                            PixelButton(short, {
                                val p = state.achievementProgress(def.id)
                                val target = def.targets.getOrNull(p?.level ?: def.targets.size)
                                if (p != null && target != null) {
                                    p.progress = maxOf(p.progress, target)
                                    engine.syncAchievements(state)
                                    state.uiTick++
                                    state.requestRedraw()
                                    saveNow()
                                }
                            }, size = 6.sp, minWidth = 42.dp)
                        }
                    }
                }
            }
        }
    }
}