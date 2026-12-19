# Dino Runner (Extended Edition)

A Chrome-Dino-style endless runner for Android (landscape), built with **Kotlin + Jetpack Compose** (Canvas). No game engine, no third-party game libraries.

## Version
- **v1.5** (versionCode 7)

## Features
- **Core runner:** jump / duck / fast-fall (variable jump height), cacti clusters + 3-height birds, fair spawn gaps, speed ramp, day/night cycle, parallax background, particles/shake/milestone blink.
- **Difficulties:** CHILL / NORMAL / HARD / INSANE (separate best score per difficulty, coin multipliers 0.75x/1x/1.5x/2x). HARD unlocks at NORMAL 500, INSANE at HARD 1000.
- **Collectables & economy:** coins (saved), persistent DataStore save with schema migration (v1.1 → v1.4 keeps lifetime counters and migrates old skins to characters).
- **Characters (v1.4, Home > CHARACTERS and Shop > CHARACTERS):** 13 playable characters — the 8 classic palette dinos (Classic free, Mint, Blaze, Royal, Ghost, Gold, Neon, Lava) plus 5 original hand-coded pixel-art characters (Tabby Cat, T-Rex, Knight, Moon Knight, Web Slinger). Big animated preview loops idle → run → jump → duck on the game ground texture, with left/right arrows + horizontal swipe, own/equip status and BUY/EQUIP. Running in-run frames are synced to world speed; invincibility aura, shield glow and nitro flame draw over any character. Cosmetic only (identical speed/jump/collision rules, standard fair hitbox).
- **Items (Shop > Items):** Invincibility (40 coins, stackable). In-run INV button consumes 1 for 5s ram-shield (destroys obstacles/enemies), last-1s warning blink.
- **Pickups:** Shield / Slow-mo / Double-jump / Magnet / **Nitro** (rare): 4s 1.5x speed + 2x score, obstacle-invincible, smooth ease-out. All five pickups and diamonds are drawn as 16x16 original pixel-art sprites (same nearest-neighbour style as the characters).
- **Enemies:** Raptor, Bone Bat (sine), Rolling Boulder, Sky Hawk (dive, telegraphed) with edge warning; ram-kill with invincibility grants coins.
- **Spell Books (v1.5, Shop > Books + Home > LOADOUT):** six distinct active spells, one per custom book cover: Red Tome = **Meteor Storm**, Purple Spellbook = **Chain Thunder**, Rune Book = **Rune Laser** (clears everything ahead from your body + blocks enemy spawns for 2s+), Starfield Atlas = **Gravity Float** (hover harmlessly over obstacles/enemies with a wide coin magnet), Emerald Grimoire = **Arrow Storm** (volley of large glowing arrows, pierce at L5), Azure Codex = **Tidal Nova** (shockwave blast + one-hit shield). Shop offers 3 unowned books (120c, refresh after each run). Every cast has a cooldown and triggers a brief slow-motion cast beat with book banner; the skill button shows the equipped book, its level and cooldown ring.
- **Diamonds & Upgrades (v1.5):** rare Diamond pickups drop during runs; spend them in **SPELL LOADOUT** to upgrade owned books L1→L5 (costs 2/4/7/11 diamonds). Each book's description, level effect, next-level effect and how-it-works text is shown in Loadout and Shop; the equipped book is shown on the Home screen.
- **Achievements:** 11 leveled achievements (5 levels each, coin rewards 25/50/100/200/400, set bonus 500 + set-complete frame). Runner, Marathon, Collector, Bird Dodger, Monster Hunter, Unstoppable, Speed Demon, Archer, Scholar, Skill Master, **Character Collector** (own 2/4/7/10/13 characters). In-run toast when a badge is earned, claim once only.
- **Collection & Achievements (v1.5, Home > COLLECTION):** achievements are merged into Collection (claim buttons on each row and in the badge detail card; the separate Achievements panel/button is gone). Badge counter x/55, 5 visibly distinct tier frames (Wood / Stone / Bronze / Silver / Gold), unclaimed dark silhouette + "???", detail card with name, how to earn, date earned and stat at the time. Completing all 5 levels of a set pays a one-time 500-coin bonus; completing every set unlocks the "LEGEND OF THE RUN" title on the start screen.
- **UX:** pause/resume, settings (sound/vibration/button size/left-right swap/difficulty), high scores, offline. v1.2 input/cutout fixes kept (low-latency touch, edge-to-edge, cutout-safe controls/HUD).

## Controls
- Bottom row: **JUMP (▲)** / **DUCK (▼)** (hold). Multi-touch supported.
- Above row (when available): **INV** (use invincibility) and the equipped **spell book** button (tap to cast its spell, cooldown ring).
- Tap to start/restart. Pause button top-left.

## How to play
- Survive, collect coins, buy characters/items/books in Shop.
- Use INV to ram through danger for 5s. Pick up NITRO for speed/score burst (does not protect from enemies).
- Buy spell books in Shop > Books, choose one in Home > Loadout, collect rare diamonds in runs, upgrade books L1–L5, then tap the book button in a run to cast its spell (each cast has a slow-motion beat).
- Claim achievement levels directly in Collection for coin rewards and collect badges.

## Build
Requirements: Android SDK (API 36+), JDK 17+.
```bash
./gradlew assembleDebug      # normal debug build
./gradlew assembleRelease    # normal signed release (needs keystore env below)
./gradlew assembleFulltest   # TEST-ONLY build: everything unlocked except achievements
./gradlew testDebugUnitTest  # JVM unit tests (achievements, badges, book variants, spell catalog)
```
Release signing reads `DINO_KEYSTORE_PATH`, `DINO_KEYSTORE_PASSWORD`, `DINO_KEY_ALIAS`, `DINO_KEY_PASSWORD` from env or `~/.gradle/gradle.properties` (keystore is not in the repo).

### Test build with everything unlocked (`fulltest`)
- Application id `com.example.dinorunner.fulltest` (installs next to the normal app, own save data), launcher label **DinoRunner TEST**; debug-signed.
- On load it grants 99,999 coins, 50 diamonds, all 13 characters owned, 99 invincibility items, all difficulties available, three owned books (Meteor Storm / Chain Thunder / Rune Laser at L1) and shop offers for the other three books.
- **Achievements are not granted or progressed by the unlock**: all 11 achievements stay at 0, lifetime counters are untouched and `collector_chars` ignores test-unlocked characters; use the debug panel (tap the title on Home) to complete achievement levels when testing the badge/claim flow.
- The normal `release` / `debug` builds have `FULL_UNLOCK = false` and behave identically to the real game.

## Adding a character (built-in or external sprite sheet)
Built-in characters live in `CharacterCatalog.kt` (`builtIns`, using `CharacterPainter.kt` for painted poses or the legacy `SKINS` grids) — add a `CharacterSpec`, bump/append the targets of `Balance.ACH_COLLECTOR_CHARS` if the roster size changes, and add an icon entry to `BADGE_ICONS` if needed. No renderer changes are required: `CharacterSprites` lazily renders and caches each character's frames once and `Renderer.drawDino` draws the active character.

External sprite sheets can be dropped in without touching code:
1. Put the sheet PNG in `app/src/main/assets/characters/<sheet>.png` and a `manifest.json` in `app/src/main/assets/characters/manifest.json`.
2. The sheet is a grid of equal `frameSize` cells; each animation names its `row`, starting column `start`, frame `count` and `fps`.
3. Format:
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
- Required: `id` (unique), `frameSize`, `sheet`, `animations.run`. Missing `idle`/`duck` fall back to `run`, `jump`/`dead` fall back to the first `run` frame. `fps` defaults to 10.
- `hitbox.run` / `hitbox.duck` are `[left, top, right, bottom]` fractions (0..1) of the standard dino collision box; omit them to keep the standard fair hitbox.
- `pivot` is the anchor inside a frame (0..1; `y = 1.0` means feet on the ground). `displayHeight` (pixels, optional) sets the drawn height; `0`/omitted fits the standard collision height.
- Loading happens once at start-up (`CharacterCatalog.loadExternal`). Invalid entries (missing sheet, frame outside sheet bounds, no `run`) are skipped with a `DinoAssets` log warning instead of crashing. Loaded characters appear in CHARACTERS with the same buy/equip flow.
- Sheets are packaged as-is (PNG); keep them small/optimized. Built-in characters ship as code/1x pixel grids, so the only asset weight added by external sheets is the sheet itself.

## Project structure
- `app/src/main/java/com/example/dinorunner/MainActivity.kt` - activity, loop, input wiring, overlays, debug panel
- `app/src/main/java/com/example/dinorunner/game/` - `GameState`, `GameEngine`, `Renderer`, `Balance`, `Sprites`, `Settings`, `Shop`, `Screens`, `UiKit`, `Audio`, `Particles`, `LatencyProbe`, `Collection`, `SaveCodec`, `CharacterCatalog`, `CharacterPainter`, `CharacterSprites`, `CharactersScreen`, `BookArt`
- `app/src/test/java/...` - JVM unit tests (`AchievementLogicTest`, `BookArtTest`)

## Credits / Licenses
- Font: **Press Start 2P** (CodeMan38) — SIL Open Font License 1.1 (`app/src/main/res/font/OFL.txt`).
- All character and book sprites are original code-drawn pixel art. Reference images supplied for direction were used only as visual guides and are not bundled or redistributed.
- See `THIRD_PARTY_LICENSES.md`.

## Roadmap (ideas)
- More skills & enemy behaviors
- More original characters and books
- Extra biomes/music
