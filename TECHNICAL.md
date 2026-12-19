# Technical Notes

This document contains developer/build details. For the player-facing overview, see [README.md](README.md).

## Stack

- **Language:** Kotlin
- **UI/Rendering:** Jetpack Compose + Canvas (no game engine, no third-party game libraries)
- **Platform:** Android (landscape), min/target as configured in Gradle
- **Persistence:** Jetpack DataStore (Preferences), schema-versioned migrations

## Project structure

- `app/src/main/java/com/example/dinorunner/MainActivity.kt` — activity, game loop, input wiring, overlays, debug panel
- `app/src/main/java/com/example/dinorunner/game/`
  - `GameState.kt` — runtime state, entities, constants
  - `GameEngine.kt` — update loop, spawning, collisions, spells, economy, achievements
  - `Renderer.kt` — Canvas rendering (world, HUD, effects)
  - `Balance.kt` — tuning/constants
  - `Settings.kt` / `GameRepository` — DataStore load/save/migrations
  - `Shop.kt`, `Loadout.kt`, `Collection.kt`, `CharactersScreen.kt`, `Screens.kt`, `UiKit.kt` — UI
  - `SpellBooks.kt` — spell catalog/definitions
  - `CharacterCatalog.kt`, `CharacterPainter.kt`, `CharacterSprites.kt` — character roster and sprite rendering
  - `BookArt.kt`, `PowerUpArt.kt`, `Sprites.kt`, `Particles.kt`, `Audio.kt`, `LatencyProbe.kt`, `SaveCodec.kt`
- `app/src/test/java/com/example/dinorunner/game/` — JVM unit tests

## Build

Requirements: Android SDK (API 36+), JDK 17+.

```bash
./gradlew assembleDebug      # debug build
./gradlew assembleRelease    # signed release (needs keystore env below)
./gradlew assembleFulltest   # test build: unlocked content (achievements remain unearned)
./gradlew testDebugUnitTest  # JVM unit tests
```

Release signing reads these from environment variables or `~/.gradle/gradle.properties` (keystore is not in the repo):

- `DINO_KEYSTORE_PATH`
- `DINO_KEYSTORE_PASSWORD`
- `DINO_KEY_ALIAS`
- `DINO_KEY_PASSWORD`

## Build variants

| Variant | Purpose | Notes |
|---|---|---|
| `debug` | local development | normal progression |
| `release` | public release | signed, normal progression |
| `fulltest` | manual testing | separate app id `com.example.dinorunner.fulltest`, debug-signed, unlocked content; achievements/lifetime counters are not pre-earned |

## Gameplay systems (implementation summary)

- **Game loop:** frame-driven update in Compose (`withFrameNanos`), clamped dt (max 50 ms), mutable game state with explicit redraw ticks.
- **Physics/collision:** AABB-based hitboxes; character visuals are cosmetic (standard fair hitbox rules preserved).
- **Difficulty:** CHILL/NORMAL/HARD/INSANE tuning from `Balance.kt`; separate best score per difficulty.
- **Characters:** catalog-driven roster; built-in characters are code-drawn/cached bitmaps. External sheet loading support exists via `assets/characters/manifest.json`.
- **Spells:** 6 spell variants with cooldowns, level-based effects, diamond upgrades, and cast VFX/slow-motion window.
- **Save schema:** DataStore with migration; current schema includes v1.5 spell/diamond/selected-book fields.
- **Tests:** JVM tests cover achievement logic, book/shop variant behavior, and spell catalog/normalization.

## Adding a character (external sprite sheet)

External sprite sheets can be loaded without renderer changes:

1. Put the sheet PNG in `app/src/main/assets/characters/<sheet>.png` and a manifest at `app/src/main/assets/characters/manifest.json`.
2. The sheet must be a grid of equal `frameSize` cells.
3. Each animation defines `row`, `start`, `count`, and `fps`.

Example manifest:

```json
{
  "characters": [
    {
      "id": "my_character",
      "name": "My Character",
      "description": "Short flavour text shown under the preview.",
      "price": 600,
      "frameSize": [64, 64],
      "sheet": "my_character.png",
      "pivot": [0.5, 1.0],
      "hitbox": {
        "run":  [0.18, 0.08, 0.82, 0.92],
        "duck": [0.18, 0.08, 0.82, 0.92]
      },
      "animations": {
        "idle": { "row": 0, "start": 0, "count": 2, "fps": 4 },
        "run":  { "row": 0, "start": 0, "count": 4, "fps": 12 },
        "jump": { "row": 1, "start": 0, "count": 1, "fps": 1 },
        "duck": { "row": 1, "start": 1, "count": 2, "fps": 8 },
        "dead": { "row": 1, "start": 3, "count": 1, "fps": 1 }
      }
    }
  ]
}
```

Notes:
- Required: `id` (unique), `frameSize`, `sheet`, `animations.run`.
- Missing `idle`/`duck` fall back to `run`; missing `jump`/`dead` fall back to the first `run` frame.
- `hitbox.run` / `hitbox.duck` are `[left, top, right, bottom]` fractions (0..1) of the standard dino collision box.
- `pivot` is `[x,y]` anchor in frame space (`y=1.0` means feet on ground).
- Invalid entries are skipped with a `DinoAssets` log warning.

## Licenses / credits

- Font: **Press Start 2P** (CodeMan38) — SIL Open Font License 1.1 (`app/src/main/res/font/OFL.txt`).
- See [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
