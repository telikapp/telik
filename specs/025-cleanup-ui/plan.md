# Implementation Plan: Cleanup of the UI code

**Branch**: `andrewkomkov/cleanup-ui` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## What the change does

Small and safe edits in `app/src/main/kotlin/io/github/henry753951/airplayremote/ui/`. Each edit keeps the behavior.
A name is dead only when a search over `app/src` (Kotlin, res, manifest and tests) finds no use.

## Constitution Check

| Principle | Result |
|-----------|--------|
| I. Everything on the TV | Pass: no new part. |
| II. No protection bypass | Pass: no video code changes. |
| III. Privacy | Pass: no log changes. |
| IV. Current tools | Pass: `LifecycleEventEffect` comes from lifecycle 2.9.4, which the app already uses. |
| V. Test and verify on the TV | `build.sh verify`. The TV checks stay open in tasks.md. |
| VI. Do not disturb playback | Pass: no install from this work. |

## Decisions

### D1. Dead code

- `headphonesValue()` and `TelikRowIcon()` in `TvScreens.kt` have no callers.
- `TvStatus.health` and the enum `TvHealth` are written but never read.
- `PlayerButton(onLongClick)` in `VideoControls.kt`: no caller gives it. Without it, the long-press branch never runs.
- Strings of removed screens: `tv_home_hint`, `tv_home_cast_sub`, `tv_home_remote_sub`, `tv_home_remote_off`,
  `tv_home_settings_sub`, `btn_stop`, `btn_ok`, `cd_cancel_download`, `setting_resolution_placeholder`.

### D2. Duplicated logic

- `formatClock()` in `TvNowPlaying.kt` gives the same text as `formatVideoTime()` in `VideoControls.kt`.
- Four screens add a lifecycle observer by hand to act on `ON_RESUME`. `LifecycleEventEffect` does the same in one
  call.
- `MainScreen` calls `isTv()` again where the value `tvDevice` is already there.

### D3. Waste

- `telikBackdrop()` and the backdrop of `TvNowPlaying` make new gradient brushes on each draw. `drawWithCache` keeps
  them until the size or the tint changes.
- `TvNowPlaying` reads the position (updated each 500 ms) in its own body, so the whole screen recomposes.
  `TvProgress` reads it through a lambda, so only the progress bar recomposes.

### Not changed

- `MainViewModel.addLog` writes the whole log file for each line. A change of the file format or of the trim is a
  change of behavior, so it stays.
- The poll of `updateFromService` is in `MainActivity.kt`, outside this area.
