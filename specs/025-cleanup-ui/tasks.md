# Tasks: Cleanup of the UI code

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/ui/`.

## Phase 1: Dead code (plan D1)

- [ ] T001 Remove `headphonesValue()` and `TelikRowIcon()`. `TvScreens.kt`
- [ ] T002 Remove `TvHealth` and the field `TvStatus.health`. `TvScreens.kt`
- [ ] T003 Remove the parameter `onLongClick` of `PlayerButton` and its long-press branch. `VideoControls.kt`
- [ ] T004 Remove the 9 dead strings from the three `values*/strings.xml` files.

## Phase 2: Duplicated logic (plan D2)

- [ ] T010 Replace `formatClock()` with `formatVideoTime()`. `TvNowPlaying.kt`
- [ ] T011 Replace the hand-made `ON_RESUME` observers with `LifecycleEventEffect`. `TvScreens.kt`, `SettingsScreen.kt`,
  `HomePodScreen.kt`
- [ ] T012 Use `tvDevice` in place of repeated `isTv()` calls. `MainScreen.kt`

## Phase 3: Waste (plan D3)

- [ ] T020 Cache the gradient brushes with `drawWithCache`. `TvScreens.kt` (`telikBackdrop`), `TvNowPlaying.kt`
- [ ] T021 Read the play position in `TvProgress` through a lambda. `TvNowPlaying.kt`

## Phase 4: Verify

- [ ] T030 Unit tests, release build and lint pass (`build.sh verify`).

## Phase 5: Checks on the TV

- [ ] T040 Check on the TV: each Telik settings page shows the same rows, and the remote and launcher pages update after
  a return from the system settings.
- [ ] T041 Check on the TV: an audio cast shows the clock, the progress bar and the tinted backdrop as before.
- [ ] T042 Check on the TV: the video player buttons react to OK and to a tap as before.
