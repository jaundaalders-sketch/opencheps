# OpenCheps 2.0 (Android)

A clean-room Android chess-assistant foundation. This project is isolated in `opencheps2/`; the legacy application remains in `app/` and is not modified by this project.

## Architecture

- **app**: Android lifecycle, permission UX, foreground screen-capture service and future overlay.
- **chess-core**: immutable board model, FEN and UCI value types. Pure Kotlin/JVM, independently testable.
- **vision**: board geometry, per-square confidence contracts and position reconciliation interfaces.
- **engine**: Stockfish/UCI contract and validated principal-variation parsing.

## Non-negotiable correctness rules

1. Never silently accept a low-confidence board observation.
2. Never infer castling or en-passant rights from a still image.
3. Every position transition must be reconciled against legal chess rules.
4. Engine arrows must be derived from the current confirmed FEN and current board geometry.
5. Board geometry is calibrated once and tracked; re-detect only when confidence indicates the board moved.
6. Keep raw observations and confidence diagnostics available for reproducible tests.

## Build

From this directory:

```bash
gradle wrapper --gradle-version 8.9 --distribution-type bin
./gradlew test :app:assembleDebug
```

## Delivery milestones

- **M0 foundation**: modular Gradle project, core model, capture permission/service, CI.
- **M1 vision**: board localization and per-square recognition with labelled fixture tests.
- **M2 position tracking**: legal move reconciliation, ambiguity handling and recovery.
- **M3 engine**: bundled, checksum-verified Stockfish binaries and bounded UCI worker.
- **M4 overlay**: recalculated arrows, lifecycle-safe panel and screen-size adaptation.
- **M5 validation**: theme/device regression suite and long-game soak tests.

The alpha foundation is not yet a playable chess assistant. Vision, legal move reconciliation, Stockfish process integration and overlay are subsequent milestones.
