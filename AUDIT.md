# Achievement & Badge Audit — v1.4

Audit date: 2026-12-19. Scope: all v1.3 leveled achievements (10 × 5 levels) plus the new v1.4 "Character Collector" achievement added in Part 2.
Tracking/claim rules live in `AchievementLogic` (`GameState.kt`) and save encoding lives in `SaveCodec.kt`; both are shared by the engine and the JVM unit tests in `app/src/test/java/com/example/dinorunner/game/AchievementLogicTest.kt`.

## Per-achievement table

| Achievement | Level targets (L1–L5) | Tracked event (fires once per real occurrence) | Test performed | Result | Bug found / fixed |
|---|---|---|---|---|---|
| Runner | 300 / 700 / 1200 / 2000 / 3500 (best score in one run) | `updateScore`: current run score; `syncAchievements`: max best score across difficulties | Reached each target just below/at threshold in unit test; claims/rewards checked per tier; score reset/pause/background inspected | Pass | No double count; profile best is stored per difficulty and merged at game over/load. |
| Marathon | 2000 / 6000 / 15000 / 30000 / 60000 (lifetime distance) | `updateScore`: `speed*dt/10` accumulated into `totalDistance` | Unit test for each target; reviewed 60 Hz frame math (speed 430–520) | **Fixed** | **Bug:** `(speed*dt/10).toInt()` truncated every frame to 0 at 60 Hz below ~600 speed (and at 120 Hz until ~1200), so lifetime distance barely moved. **Fix:** fractional carry (`distanceCarry`) accumulates across frames; both 60/120 Hz count accurately. |
| Collector | 50 / 150 / 400 / 900 / 1800 (lifetime coins) | `grantCoins` on coin pickup, arrow kill, invincibility ram kill, book mastery bonus | Unit test for every target; checked all coin sources and shop/debug exclusions | **Fixed** | **Bug:** enemy-kill coins and the +120 mastered-book bonus were added to the bank but not to `totalCoinsCollected`, so Collector lagged behind coins earned. **Fix:** single `grantCoins` path updates bank, run coins, lifetime coins, mission and achievement together. |
| Bird Dodger | 10 / 30 / 70 / 150 / 300 (lifetime birds dodged) | `updateObstacles`: obstacle `passed` flag flips once when a bird clears the dino | Unit test targets; inspected pass/reset/removal and arrow pierce path | **Fixed** | **Bug:** achievement progress/toast only refreshed in `killDino`, so reaching a target mid-run did not toast until death. **Fix:** update immediately when a bird passes; `passed` flag prevents repeat on pause/resume/restart. |
| Monster Hunter | 5 / 15 / 40 / 90 / 180 (enemies killed) | Arrow hit removal and invincibility ram removal increment `totalEnemiesKilled` once per removed enemy | Unit test targets; inspected both kill paths and dead-enemy cleanup | Pass (with Collector fix) | No double count: enemy is removed inside the same loop iteration. Kill coins now flow through `grantCoins`. |
| Unstoppable | 1 / 5 / 15 / 35 / 70 (invincibility uses) | `activateInvincibility`: guards inventory, running phase and already-active timer; increments once on activation | Unit test targets; inspected double-tap/pause/resume | Pass | No double count: `invincibilityMs` and inventory decrement happen synchronously before any next touch. |
| Speed Demon | 1 / 5 / 15 / 35 / 70 (nitro uses) | `activatePower(NITRO)`: once per picked-up powerup, powerup removed immediately | Unit test targets; inspected pickup/remove and reset | Pass | No double count; active powerups are cleared on run reset. |
| Archer | 5 / 20 / 60 / 140 / 300 (arrows fired) | `useArrowSkill`: adds volley count (3/5/8) once per successful activation; cooldown set synchronously | Unit test targets; inspected empty-target, cooldown and multi-level volley behavior | Pass | No double count: cooldown prevents re-fire; empty target list returns before increment. |
| Scholar | 1 / 2 / 4 / 7 / 10 (books studied) | `revealBook`: increments `totalBooksStudied` once when a book reaches 80 study coins | Unit test targets; inspected study progress, persistence and reveal path | Pass | No double count per book: `studied` flag skips already-completed books. |
| Skill Master | 1 / 2 / 3 / 4 / 5 (skill levels) | `revealBook`: `totalSkillLevels` set from Arrow From God level after learn/upgrade | Unit test targets; inspected load migration (`decodeSkills` + `TOTAL_SKILL_LEVELS`) and mastery at L5 | Pass | L5 mastery does not raise level past 5; total stays at 5. |
| Character Collector (v1.4 Part 2) | 2 / 4 / 7 / 10 / 13 (characters owned) | `buyOrEquipCharacter`: owned count updated when a new character is bought; synced on load | Unit test targets; coins/reward checks; migrated 8 classic dino skins counted as owned | Pass | Added with dynamic `ACHIEVEMENTS` list so collection/set/title logic includes it automatically. |

## Cross-cutting checks and fixes

| Check | Test performed | Result | Bug found / fixed |
|---|---|---|---|
| Progress persistence after app kill | `SaveCodec` round-trip unit test; DataStore load/save code inspection; ON_PAUSE save hook; schema v4 migration save | Pass | Save now stores achievement history/notified flag; schema bumped 3 → 4 and old saves re-saved. |
| CLAIM once only / reward correct | Unit test loops every achievement × every tier, asserts reward, bank delta, level, date/stat, then taps claim again | Pass (7 tests, 0 failures) | **Bug:** old `claimAchievement` called `syncAchievements()` first, which could fire unrelated toasts. **Fix:** claim now uses pure `AchievementLogic.claim`; no re-sync side effects, no double reward. |
| Toast once per earned level, in-run, no pause | Unit test for threshold crossing/same value/lower value; engine `updateAchievement` inspected | **Fixed** | **Bug:** `updateAchievement` showed toast on every subsequent event while a badge was claimable (toast timer kept resetting). **Fix:** `notifiedLevel` persisted per achievement; toast fires once per newly reached tier, including mid-run without pausing. |
| 5-level set bonus + special frame | Unit test checks only 5th claim pays 500 set bonus once; collection reads `setBonusClaimed` | Pass | Legacy v1.3 saves already at level 5 receive the one-time bonus on next sync (`grantPendingSetBonuses`). |
| All sets complete title | Unit test verifies `allSetsComplete` only after every achievement reaches L5; home title wired to same predicate | Pass | Title "LEGEND OF THE RUN" shown on start screen only when all sets are complete. |
| Badge collection / earned date / stat at time | Code inspection + collection UI; claim unit test checks `earnedAt` and `earnedStat` for every tier | Pass | Legacy claimed badges without history show `EARLIER VERSION`; new claims store timestamp/stat. Unclaimed badges draw dark silhouette + "???". |
| Lifetime counters survive v1.1 → v1.4 | Inspected `PrefKeys` and `loadInto`: legacy `HIGH_SCORE`, `TOTAL_BIRDS`, `TOTAL_COINS`, `MISSIONS`, v1.3 counters all read with defaults; schema migration re-saves | Pass | No keys renamed or removed; v1.1 legacy high score migrates into NORMAL best, lifetime counters merge into achievements. |
| v1.3 3-field achievement string | Unit test decodes `runner:2:1200\|scholar:1:1` and re-encodes v2 format with dates/stats/notified/bonus fields | Pass | Old level 5 without bonus flag gets one-time set bonus. |
| Pause / resume / game over / background / restart | Code inspection: counters only increment on actual events; resetForRun does not touch lifetime totals; reset clears run flags; ON_PAUSE saves | Pass | No double counting found; `distanceCarry` is lifetime fractional carry and intentionally not reset. |

## Automated tests

Command (proot Ubuntu toolchain): `gradle testDebugUnitTest`

Result: **7 tests, 0 failures, 0 errors, 0 skipped** (`AchievementLogicTest`). Tests cover all achievement targets, monotonic progress, once-only toast announcements, once-only claim/reward, set bonus, title unlock, lifetime counter sync, legacy v1.3 decode, history/set-bonus round-trip and legacy maxed bonus migration.

Note: no adb device/emulator is connected in this environment, so on-device kill/relaunch persistence and on-device UI flows could not be executed here; JVM tests + Gradle debug/release builds were used instead.
