# Nine Men's Morris (Mills) — Status, Context & Agent Handoff

> **Last Updated:** January 2, 2027  
> **Current Milestone:** Published to **Google Play Console Closed Testing** (`v1.0.0`, `versionCode = 1`)  
> **Next Milestone:** Complete closed testing (14 days / 12 opted-in testers if personal account), address tester feedback & Play Console pre-launch report findings, then ship Production release.

---

## 1. Quick Reference & External Resources

| Resource | Details |
| :--- | :--- |
| **App Display Name** | `Nine Men's Morris — Mills` (Launcher label: `Nine Men's Morris`) |
| **Application ID (Play Store)** | `com.ilastsolutions.ninemensmorris` *(immutable on Play Store)* |
| **Kotlin Namespace** | `com.ninemensmorris.app` *(intentional split from `applicationId`)* |
| **Current Play Release** | `versionName = "1.0.0"`, `versionCode = 1` (Closed Testing live) |
| **SDK Targets** | `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (Android 16 — required by Google Play since Aug 31, 2026) |
| **GitHub Repository** | `https://github.com/gouthamkrishna/nine-mens-morris-android` (`main` branch) |
| **GitHub Pages (Privacy Policy)** | `https://gouthamkrishna.github.io/nine-mens-morris-android/privacy-policy.html` (served from `main:/docs`, verified `HTTP 200`) |
| **Google Drive Project Folder** | `Nine Men's Morris` (ID: `1c6NGMhgxjv4M41cMtgRtzoEtPoDJRtbk`) |
| **Drive — Play Store Release Kit** | `Play Store Release` (ID: `1lgPr3Mh4mly-VMJxWLahDUw8lIKiXybp`) — contains `NineMensMorris-v1.0.0-release.aab` (2.3 MB), `NineMensMorris-v1.0.0-release.apk` (993 KB), private `upload-keystore.jks`, `keystore.properties`, `play-store-icon-512.png`, `feature-graphic-1024x500.png`, tablet screenshots |
| **Drive — Screenshots** | `Screenshots` (ID: `1p1R5k84SB-Cy2X8q4JDxuYqIZt012BES`) — 7 phone screenshots + `7-inch Tablet` (`13Kk3Ri8PXXWl5XAuV2i9kpUz2b0sQchv`) & `10-inch Tablet` (`1fsB8m_9GkLi31e3P8w7kHPDGRyUBHpLn`) subfolders |
| **Antigravity Project** | `Nine Men's Morris` (attached to GitHub repo & Drive folder) |

### Git Sync Note
- `origin/main` is at `d8777de` (*Prepare Play Store release: API 36, com.ilastsolutions.ninemensmorris, R8 shrinking, signing config, Privacy Policy*).
- Local `main` has `cb0a84c` (*Add 7-inch and 10-inch Play Store tablet screenshot captures*) + this `HANDOFF.md` commit waiting to be pushed on the next push.
- **Security invariant:** `release-signing/upload-keystore.jks` and `keystore.properties` are strictly gitignored (`.gitignore`) and stored ONLY in the user's private Google Drive `Play Store Release` folder. Never commit keystores or passwords to Git.

---

## 2. Architecture & Codebase Map

Pure native Android app (**Kotlin 2.0.21**, **Jetpack Compose BOM 2024.10.01**, **AGP 8.6.1**, **Gradle 8.9**, **Java 17**). Zero third-party runtime SDKs, zero network/analytics/ad libraries, zero Android permissions requested.

```text
app/src/main/
├── AndroidManifest.xml                  # Orientation unlocked for tablets/foldables; 0 permissions
├── res/                                 # Vector adaptive launcher icon, flat NoActionBar theme, strings
└── java/com/ninemensmorris/app/
    ├── MainActivity.kt                  # Edge-to-edge dynamic Light/Dark system bars, ThemePreferences sync
    ├── engine/
    │   ├── BoardTopology.kt             # Canonical 24 points (0..23), 16 mills, 32 edges, adjacencies
    │   ├── GameModels.kt                # Immutable GameState, GameAction, GameMode, AiDifficulty, PlayerController
    │   ├── NineMensMorrisEngine.kt      # Authoritative stateless rules engine (all 3 phases, captures, wins, draws)
    │   └── ai/
    │       ├── BitboardAiEngine.kt      # 24-bit bitboard Iterative Deepening Negamax (PVS) + 65k Zobrist TT
    │       └── NineMensMorrisAi.kt      # Easy / Medium / Hard calibration + plannedCapture support
    └── ui/
        ├── GameViewModel.kt             # StateFlow UI state, once-per-player Undo, O(1) history, AI coroutine lifecycle
        ├── theme/
        │   ├── Theme.kt                 # ThemeMode (SYSTEM/LIGHT/DARK) + FlatColors / LocalFlatColors
        │   └── ThemePreferences.kt      # SharedPreferences persistence for ThemeMode
        ├── components/
        │   ├── MorrisBoardCanvas.kt     # Interactive Compose Canvas board (0 FPS idle, 180ms slide, ghost capture ring)
        │   └── RulesBottomSheet.kt      # 6-page swipeable HorizontalPager manual with custom flat Canvas illustrations
        └── screens/
            ├── HomeScreen.kt            # Centered max-width 460dp layout: AI mode, Local 2P, Flying toggle, Theme selector
            └── GameScreen.kt            # Responsive 2-pane landscape tablet + centered portrait layout, confirm dialogs

app/src/test/java/com/ninemensmorris/app/
├── engine/NineMensMorrisEngineTest.kt   # 12 unit tests covering topology, all phases, mill protection, wins, draws
├── engine/ai/NineMensMorrisAiTest.kt    # 8 tests: bitboard-vs-engine equivalence, tactics, depth >= 6, Hard vs Easy, cancel
├── engine/ai/HardAiPlaytestTest.kt      # Full-game playtest logger (Medium challenger vs Hard 650ms)
├── ui/GameViewModelTest.kt              # 5 tests: zero-arg reflection ctor, placement, per-player Undo, themes, VsAi
└── ui/TabletScreenshotCaptureTest.kt    # 10 Robolectric Native Skia renders (5 x 7-inch + 5 x 10-inch tablets)

docs/
└── privacy-policy.html                  # GitHub Pages Privacy Policy (zero data collection)
```

---

## 3. Key Implemented Rules & Engineering Invariants

Future agents modifying the codebase should preserve these invariants:

1. **Nine Men's Morris Rules (`NineMensMorrisEngine.kt`)**
   - **Phase 1 (Placing):** 9 pieces/player placed alternately; players cannot lose by piece count while `unplaced > 0`.
   - **Phase 2 (Moving):** Slide along lines to adjacent empty points; breaking & reforming a mill triggers a fresh capture.
   - **Phase 3 (Flying):** Per-player (when `flyingEnabled && unplaced == 0 && onBoard == 3`); opponent still slides until they reach 3.
   - **Mill & Capture Protection:** Forming a mill (even a double mill in 1 move) grants **1 capture**. Opponent pieces inside a mill cannot be captured unless **all** opponent pieces on the board are inside mills.
   - **Win / Draw:** Win when opponent has `< 3` pieces (after placement) or `0` legal moves. Draw on **3-fold repetition** or **50 full moves (100 plies)** without capture after placement (status banner shows a countdown once `halfMovesWithoutCapture >= 60`).

2. **Bitboard AI Engine (`BitboardAiEngine.kt` & `NineMensMorrisAi.kt`)**
   - Board fits in two 24-bit `Int`s (`p1Bits`, `p2Bits`); packed 20-bit `Int` moves represent atomic `(Place/Move + optional Capture)` turns.
   - **Hard** (`maxDepth = 12`, `650 ms` time budget, `jitter = 0`): typically reaches **depth 8–12** (~2M nodes/sec on JVM), detects **exact double-mill shuttles**, actionable open mills, double-threat forks, and trapped pieces.
   - **PVS Root Tie-Break Invariant:** When `jitter == 0`, return `completedBestMove` directly (never sample moves with `score == alpha`, since PVS fail-low bounds can equal `alpha`). When `jitter > 0`, search with `alpha = bestScore - jitter - 1`.
   - **Capture Reuse:** `SearchResult.plannedCapture` is cached in `GameViewModel.pendingAiCapture` so AI mill turns execute the capture after a 460 ms visual pause with **0 ms redundant search**.
   - **Cooperative Cancellation:** `negamax` checks `isActiveCheck()` every 1,024 nodes and throws `CancellationException` on Undo/Reset/Back.

3. **Performance, Memory & R8 Safety**
   - **0 FPS Idle Redraws:** `MorrisBoardCanvas` runs its `Animatable` pulse loop *only* when `interactionEnabled && capturablePositions.isNotEmpty()`, and its 180 ms slide animation *only* once per move. Idle CPU/GPU is ~0%.
   - **Bounded History:** `GameViewModel.history` is capped at `MAX_HISTORY_SIZE = 8`; Undo is strictly **once per game per player** (`undoUsedOne` / `undoUsedTwo`), resetting on Restart/New Game.
   - **R8 Reflection Safety:** `GameViewModel` uses `@JvmOverloads constructor` + explicit keep rules in `app/proguard-rules.pro` for `GameViewModel.<init>()` and `ThemeMode` enum names (used in `SharedPreferences`).
   - **16 KB Page Size Compliance:** Verified `libandroidx.graphics.path.so` (`arm64-v8a` & `x86_64`) has `PT_LOAD p_align = 16384`.

4. **UI/UX Invariants**
   - **Responsive Layouts:** Landscape/wide (`maxWidth > maxHeight && maxWidth >= 600.dp`) uses a 2-pane split layout; portrait uses `widthIn(max = ...).fillMaxWidth()` (**note modifier order:** `widthIn` MUST precede `fillMaxWidth` / `fillMaxSize`).
   - **Dark Mode Elevation:** Active segmented pills (`1st/2nd`, `System/Light/Dark`) use `colors.surfaceElevated` (`#2C3442` in Dark) + `colors.surfaceElevatedBorder` (`#455064`) so selected tabs stand out clearly.
   - **Top Bar Centering:** `GameScreen` portrait top bar uses `Box(fillMaxWidth())` so the Phase badge stays optically centered despite 1 left icon vs 2 right icons.
   - **Safety:** Reset and Back show a flat confirmation dialog when `moveCount > 0 && !isGameOver`.

---

## 4. Build, Test & Release Commands

> **Cloud/CI Note:** `settings.gradle.kts` and `app/build.gradle.kts` (for Robolectric) prioritize Google's Maven Central mirror (`https://maven-central.storage-download.googleapis.com/maven2/`) ahead of `repo1.maven.org` to avoid HTTP 429 rate limits on shared cloud IPs.

```bash
# Run all 36 JVM + Robolectric tests (engine, bitboard AI, playtest, ViewModel, 10 tablet renders)
./gradlew testDebugUnitTest --no-daemon

# Build debug APK
./gradlew assembleDebug --no-daemon

# Build signed Play Store release AAB + release APK
# (Requires release-signing/upload-keystore.jks and keystore.properties restored from Drive)
./gradlew bundleRelease assembleRelease --no-daemon

# Verify signed release APK certificate
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

### Preparing Future Play Store Updates
1. Restore `upload-keystore.jks` → `release-signing/upload-keystore.jks` and `keystore.properties` → repo root (from Drive folder `1lgPr3Mh4mly-VMJxWLahDUw8lIKiXybp`), ensuring `storeFile=release-signing/upload-keystore.jks`.
2. Increment **`versionCode`** (e.g., `1 → 2`) and **`versionName`** (e.g., `"1.0.1"` or `"1.1.0"`) in `app/build.gradle.kts`.
3. Run `./gradlew testDebugUnitTest bundleRelease assembleRelease --no-daemon`.
4. Smoke-test `app-release.apk` on a real device, then upload `app-release.aab` to Play Console.

---

## 5. Recommended Next Steps After Closed Testing

1. **Push pending local commits** (`cb0a84c` + `HANDOFF.md`) to `origin/main` when ready.
2. **Monitor Play Console during the 14-day closed test**:
   - Check **Pre-launch report** (automated Firebase Test Lab crawls on real devices) for any layout, crash, or accessibility warnings.
   - Collect feedback from the 12+ closed testers (AI difficulty curve, touch accuracy, Dark/Light readability, tablet UX).
3. **Apply for Production Access** once the 14-day closed test finishes (bump `versionCode = 2` if any fixes were made during testing).
4. **Candidate Post-Launch Features (v1.1+)**:
   - Subtle, toggleable tactile wood/stone sound effects (Synthesized / lightweight OGGs, zero permissions).
   - Local match stats & streak tracking (Wins/Losses/Draws per AI difficulty in `SharedPreferences`).
   - Optional board coordinate labels (`a1–g7`) toggle for strategy players.
   - Additional classic variants (Six Men's Morris, Twelve Men's Morris / Morabaraba, or Lasker Morris) reusing the same board architecture.
