# Implementation Plan: Cleanup of the launcher, battery, sleep, weather and screensaver code

**Branch**: `andrewkomkov/cleanup-launcher` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## What the feature does

A cleanup pass with no change of behavior. It removes dead code, merges small copies of one logic, and corrects stale
comments in the packages `launcher`, `battery`, `sleep`, `weather` and `screensaver`.

## Technical Context

- Kotlin, Compose for the Home screen. The dependencies stay as they are.
- Test: the unit tests that exist. A cleanup adds no logic, so it adds no test.
- Build: `build.sh <worktree> verify` on nettop (unit tests, release build, lint).

## Constitution Check

| Principle | Result |
|-----------|--------|
| I. Everything on the TV | Pass: no new part. |
| II. No protection bypass | Pass: no change. |
| III. Privacy | Pass: the logs stay as they are. |
| IV. Current tools | Pass: no dependency change. |
| V. Test and verify on the TV | The unit tests stay green. One TV check stays open in tasks.md. |
| VI. Do not disturb playback | Pass: no install from this branch. |

## Decisions

### D1. How a thing counts as dead

A grep for the name goes over all of `app/src` (main, test, res). It finds only the declaration. Overrides of Android callbacks
are not dead. When a name is too common for a clear grep, the thing stays.

### D2. Strings

Two strings of the Home screen have no use: `home_entry_input` (the input pill that spec 018 removed) and
`home_fav_title` (the old title of the favorites row). They go from all three `values*/strings.xml` files. Other
unused strings belong to other packages, so their cleanup is for other branches.

### D3. Copies of one logic

- `NowPlayingWatcher` computes the live position of a session in two places. One private function does it.
- `LauncherActivity` reads Watch Next and the previews in `onResume` and after the permission answer. One function does
  it. It builds the state only when the lists change, as `onResume` did before.
- `LauncherActivity.rebuild` makes the set of installed packages four times. It makes it once.
- `TileRow` has two `Row` calls that differ only in the scroll modifier. One `Row` takes the modifier.
- `FocusTile` draws the same frame in three places. One helper draws it.

### D4. Out of scope

Allocations of `Brush` objects in the draw lambdas of the Home screen stay. Their colors change with each frame of an
animation, so a cache gives no gain. Main thread reads of the package manager in composition stay. They are rare.
A move to a coroutine changes the timing of the first frame.
