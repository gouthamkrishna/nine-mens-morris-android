# Nine Men's Morris (Mills) — Android

A native Android implementation of **Nine Men's Morris** (Mills) built with **Kotlin** and **Jetpack Compose**, featuring a minimalistic flat UI.

## Features
- **Single Player vs AI (`Easy` / `Medium` / `Hard`):**
  - Choose difficulty and whether you play 1st or 2nd.
  - Powered by an alpha-beta pruning engine with mill, double-threat fork, mobility, and capture heuristics.
  - Smart **Undo** rolls back past the AI's reply to your previous decision point.
- **Local 2 Players (Pass & Play):** Play head-to-head on the same device.
- **Full Nine Men's Morris Rules:**
  - **Phase 1 (Placing):** 9 pieces per player placed alternately on the 24-point board.
  - **Phase 2 (Moving):** Slide pieces along board lines to adjacent empty intersections; break and reform mills to capture again.
  - **Phase 3 (Flying):** Per-player flying when reduced to 3 pieces (toggleable from the Home screen).
  - **Mill & Capture Protection:** Opponent pieces inside an existing mill are protected unless all opponent pieces are in mills.
  - **Win & Draw Conditions:** Win by reducing the opponent to 2 pieces (after placement) or leaving them with no legal moves; draw by threefold repetition or 50 full moves without capture.
- **Light, Dark & System Themes:** Minimalistic flat palettes with high-contrast pieces and persisted theme preference.
- **Swipeable Illustrated How-to-Play Manual:** 6-page bottom sheet with custom flat board graphics explaining every phase and rule.

## Building & Testing
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
