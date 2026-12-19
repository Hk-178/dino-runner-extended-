# DinoRunner

An extended Chrome-Dino-style endless runner for Android (landscape), built with Kotlin + Jetpack Compose.

## Features

- **Start screen** with quick access to play, shop, achievements, and settings
- **Shop & skins** – collect coins and unlock dino skins
- **Achievements** to track your runs
- **Power-ups** (shield, slow-motion, double jump, magnet)
- **Day/night cycle** with smooth transitions
- **Settings** for sound, vibration, control size, and left/right control swap
- Parallax background, particle effects, screen shake, and haptic feedback

## Controls

- **Jump** and **Duck** buttons at the **bottom-right** (swappable to the left in Settings).
- Hold Jump for a higher jump; press Duck mid-air to fast-fall.
- Tap anywhere to start/restart.

## Install

1. Download the APK from [`dist/`](dist/) (e.g. `DinoRunner-v1.2.apk`).
2. On your Android device, allow installs from unknown sources when prompted.
3. Install and play (landscape).

See [`dist/README.txt`](dist/README.txt) for the version, build date, and SHA-256 checksum.

## Build from source

**Requirements:** Android Studio (or Gradle CLI), JDK 17+ (JDK 21 recommended), Android SDK (compileSdk 37).

```bash
# Debug
./gradlew assembleDebug

# Release (requires signing config; see below)
./gradlew assembleRelease
```

### Release signing

Release signing reads these values from environment variables or Gradle properties (do **not** commit them):

- `DINO_KEYSTORE_PATH` – path to your `.jks`/`.keystore`
- `DINO_KEYSTORE_PASSWORD`
- `DINO_KEY_ALIAS`
- `DINO_KEY_PASSWORD`

Example (env vars):

```bash
export DINO_KEYSTORE_PATH=/path/to/your.keystore
export DINO_KEYSTORE_PASSWORD=...
export DINO_KEY_ALIAS=...
export DINO_KEY_PASSWORD=...
./gradlew assembleRelease
```

The signed APK is output to `app/build/outputs/apk/release/`.

## Project structure

Main files under `app/src/main/java/com/example/dinorunner/`:

- `MainActivity.kt` – activity entry, fullscreen/landscape setup, game loop wiring
- `game/GameEngine.kt` – fixed-timestep game logic (physics, spawning, collisions, scoring, power-ups)
- `game/GameState.kt` – game state, entities, constants
- `game/Renderer.kt` – Canvas rendering (dino, obstacles, world, HUD)
- `game/UiKit.kt` – reusable UI components/overlays
- `game/Screens.kt` – start/game-over/settings screens
- `game/Shop.kt` – shop & skins
- `game/Settings.kt` – settings and DataStore persistence
- `game/Audio.kt` – sound effects
- `game/Particles.kt` – particle effects

## Credits

- **Press Start 2P** font by CodeMan38 – licensed under the SIL Open Font License 1.1. See [`THIRD_PARTY_LICENSES`](THIRD_PARTY_LICENSES).

## Roadmap

- Pixel-art sprites
- More obstacle variety
- More skins and cosmetic unlocks
