# Nine Men's Morris (Mills) — Android

A native Android implementation of **Nine Men's Morris** (Mills) built with **Kotlin** and **Jetpack Compose**, featuring a minimalistic flat UI.

## Features (v1 — Local 2 Players)
- **Full Nine Men's Morris rules**:
  - **Phase 1 (Placing):** 9 pieces per player placed alternately on the 24-point board.
  - **Phase 2 (Moving):** Slide pieces along board lines to adjacent empty intersections; break and reform mills to capture again.
  - **Phase 3 (Flying):** Per-player flying when reduced to 3 pieces (toggleable from the Home screen).
  - **Mill & Capture Protection:** Opponent pieces inside an existing mill are protected unless all opponent pieces are in mills.
  - **Win & Draw Conditions:** Win by reducing the opponent to 2 pieces (after placement) or leaving them with no legal moves; draw by threefold repetition or 50 full moves without capture.
- **Minimalistic Flat UI:** High-contrast stone palette, interactive Compose `Canvas` board, active mill highlights, pulsing capture rings, piece pip counters, **Undo**, **Reset**, and an in-app **How to Play** sheet.
- **AI-Ready Engine:** Stateless pure-Kotlin engine (`NineMensMorrisEngine`) and `PlayerController` interface prepared for upcoming **Easy / Medium / Hard** AI opponents.

## Building & Testing
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
