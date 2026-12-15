# Implementation Plan: Keep the Home screen when the crash guard trips

**Branch**: `andrewkomkov/home-guard` | **Date**: 2026-12-15 | **Spec**: [spec.md](spec.md)

## Changes

- `launcher/CrashGuard.kt`: `otherHomes()` counts the HOME activities of other packages with `priority >= 0`.
  `shouldDrop(failures, otherHomes)` is true only for `failures >= 3` and `otherHomes > 0`. `onFirstFrame()` turns the
  alias on when it is off and `otherHomes() == 0`. `onEnd()` sets the count to 0.
- `launcher/LauncherActivity.kt`: call `guard.onEnd()` in `onDestroy`.
- `TileLayoutTest.kt`: test the new rule.

## Constitution Check

No new permission. The app changes only its own component state.
