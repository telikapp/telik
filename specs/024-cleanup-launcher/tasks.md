# Tasks: Cleanup of the launcher, battery, sleep, weather and screensaver code

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Phase 1: Dead code

- [x] T001 Remove the unused `pillFocus` lambda. `launcher/ui/HomeScreen.kt`
- [x] T002 Remove the unused parameter `fancy` of `BatteryPills` and of `ModalMenu`, and the unused parameter
  `onLongClick` of `Control` (each caller gave null). `launcher/ui/BatteryPills.kt`, `launcher/ui/HomeScreen.kt`
- [x] T003 Remove the unused probe `TvListings.count`, `TvListings.log` and `countByPackage`. `launcher/TvListings.kt`
- [x] T004 Remove the unused and the duplicate imports. `launcher/LauncherActivity.kt`, `launcher/TelikStatus.kt`,
  `launcher/ui/Glass.kt`, `launcher/ui/HomeScreen.kt`
- [x] T005 Remove the strings `home_entry_input` and `home_fav_title` (plan D2). `res/values*/strings.xml`
- [x] T006 Remove the constant `UNKNOWN`: the check `nibble > 10` covers 0xF. `battery/ProximityPairing.kt`

## Phase 2: Copies of one logic (plan D3)

- [x] T010 One function for the live position of a media session. `launcher/NowPlaying.kt`
- [x] T011 One function that reads Watch Next and the previews. `launcher/LauncherActivity.kt`
- [x] T012 Make the set of installed packages once in `rebuild`. `launcher/LauncherActivity.kt`
- [x] T013 One `Row` in `TileRow`. `launcher/ui/HomeScreen.kt`
- [x] T014 One helper for the focus frame in `FocusTile`. `launcher/ui/HomeScreen.kt`

## Phase 3: Stale comments

- [x] T020 Correct the comment of `glassPanel`: it has only a gradient fill and the user switch. `launcher/ui/Glass.kt`
- [x] T021 Remove the stray comment above `WatchNextCard`, and correct the comment of `ATTENTION_DELAY_MS`.
  `launcher/ui/HomeScreen.kt`
- [x] T022 Correct the comment of `TvListings`: it now only gives the permission state. `launcher/TvListings.kt`

## Phase 4: Verify

- [x] T030 Unit tests, release build and lint pass (`build.sh verify`, 2026-12-02, exit 0).
- [ ] T040 Check on the TV: compare the Home screen with the last release. Look at the top bar pills, the menus, the
  sleep timer, the notifications list and the screensaver.
