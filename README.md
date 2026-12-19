# Dino Runner (Extended Edition)

A Chrome-Dino-style endless runner for Android (landscape), built with **Kotlin + Jetpack Compose** (Canvas). No game engine, no third-party game libraries.

## Version
- **v1.3** (versionCode 4)

## Features
- **Core runner:** jump / duck / fast-fall (variable jump height), cacti clusters + 3-height birds, fair spawn gaps, speed ramp, day/night cycle, parallax background, particles/shake/milestone blink.
- **Difficulties:** CHILL / NORMAL / HARD / INSANE (separate best score per difficulty, coin multipliers 0.75x/1x/1.5x/2x). HARD unlocks at NORMAL 500, INSANE at HARD 1000.
- **Collectables & economy:** coins (saved), shop skins (8 palette skins), persistent DataStore save with schema migration.
- **Items (Shop > Items):** Invincibility (40 coins, stackable). In-run INV button consumes 1 for 5s ram-shield (destroys obstacles/enemies), last-1s warning blink.
- **Pickups:** Shield / Slow-mo / Double-jump / Magnet / **Nitro** (rare): 4s 1.5x speed + 2x score, obstacle-invincible, smooth ease-out.
- **Enemies:** Raptor, Bone Bat (sine), Rolling Boulder, Sky Hawk (dive, telegraphed) with edge warning; ram-kill with invincibility grants coins.
- **Skills (Arrow From God):** learned/leveled from magic books. Skill button (cooldown ring) rains arrows on visible enemies/birds. L1=3, L3=5, L5=8 (pierce), cooldown 5s (4s at L5).
- **Magic Books (Shop > Books):** 3 random mystical books (120c), refresh after runs; buy to Library, study over runs to reveal/level skill (maxed converts to coins).
- **Achievements:** leveled (5 levels, coin rewards 25/50/100/200/400) — Runner, Marathon, Collector, Bird Dodger, Monster Hunter, Unstoppable, Speed Demon, Archer, Scholar, Skill Master.
- **UX:** pause/resume, settings (sound/vibration/button size/left-right swap/difficulty), high scores, offline. v1.2 input/cutout fixes kept (low-latency touch, edge-to-edge, cutout-safe controls/HUD).

## Controls
- Bottom row: **JUMP (▲)** / **DUCK (▼)** (hold). Multi-touch supported.
- Above row (when available): **INV** (use invincibility) and **ARW** (Arrow From God skill, cooldown ring).
- Tap to start/restart. Pause button top-left.

## How to play
- Survive, collect coins, buy skins/items/books in Shop.
- Use INV to ram through danger for 5s. Pick up NITRO for speed/score burst (does not protect from enemies).
- Buy mystery books, run to study them, unlock/level the Arrow skill, then clear enemies/birds with ARW.
- Claim achievement levels in Achievements for coin rewards.

## Build
Requirements: Android SDK (API 36+), JDK 17+.
```bash
./gradlew assembleDebug
./gradlew assembleRelease
```
Release signing reads `DINO_KEYSTORE_PATH`, `DINO_KEYSTORE_PASSWORD`, `DINO_KEY_ALIAS`, `DINO_KEY_PASSWORD` from env or `~/.gradle/gradle.properties` (keystore is not in the repo).

## Project structure
- `app/src/main/java/com/example/dinorunner/MainActivity.kt` - activity, loop, input wiring
- `app/src/main/java/com/example/dinorunner/game/` - `GameState`, `GameEngine`, `Renderer`, `Balance`, `Sprites`, `Settings`, `Shop`, `Screens`, `UiKit`, `Audio`, `Particles`, `LatencyProbe`

## Credits / Licenses
- Font: **Press Start 2P** (CodeMan38) — SIL Open Font License 1.1 (`app/src/main/res/font/OFL.txt`).
- See `THIRD_PARTY_LICENSES.md`.

## Roadmap (ideas)
- More skills & enemy behaviors
- More character skins/variety (lion/cat/god/moonknight etc.)
- Extra biomes/music
