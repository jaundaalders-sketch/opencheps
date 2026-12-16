# OpenCheps AI hardening work

## Working branch
- Branch: `ai/stability-hardening`
- Base: `feature/adaptive-board-classifier`
- Base commit: `748f95061645f047f537d853f8b3b15ccde3eee5`

## Baseline audit findings
1. `FenBuilder.build` always serializes castling rights and en-passant target as `-`, so Stockfish cannot recommend castling and en-passant correctly.
2. `MoveAnalyzer` detects rough move shapes, but does not validate legal movement or provide source/destination coordinates. It can accept invalid transitions based on shape alone.
3. `StockfishEngine.topMoves` blocks on `BufferedReader.readLine()` with no hard read timeout, despite a bounded think time. Engine start failure can leave a partially initialized process; no crash/restart recovery exists.
4. `ScreenCaptureService` uses deprecated `getParcelableExtra` on newer Android versions, has no one-shot MediaProjection token lifecycle guard, and calls `projection.registerCallback(..., null)`.
5. `rebuildArrowsForNewBounds` returns the old absolute screen coordinates, so arrows become misplaced if board bounds move or scale changes.
6. CI workflow currently triggers only on pushes to `main` and manual dispatch, not feature branches or pull requests. The current workflow run on main failed at Android SDK setup before Gradle/build steps.

## Agreed engineering guardrails
- Preserve `main` and `feature/adaptive-board-classifier`.
- Make all work on `ai/stability-hardening`.
- Prefer small, testable changes with regression tests.
- Do not claim runtime validation until installed and exercised on a physical Android device.
- Do not commit generated secrets, signing keys, or credentials.
