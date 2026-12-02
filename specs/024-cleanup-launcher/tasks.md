# Tasks: Cleanup of the launcher, battery, sleep, weather and screensaver code

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Phase 1: Dead code

- [ ] T001 Remove the unused `pillFocus` lambda. `launcher/ui/HomeScreen.kt`
- [ ] T002 Remove the unused parameter `fancy` of `BatteryPills` and of `ModalMenu`, and the unused parameter
  `onLongClick` of `Control` (each caller gave null). `launcher/ui/BatteryPills.kt`, `launcher/ui/HomeScreen.kt`
- [ ] T003 Remove the unused probe `TvListings.count`, `TvListings.log` and `countByPackage`. `launcher/TvListings.kt`
- [ ] T004 Remove the unused and the duplicate imports. `launcher/LauncherActivity.kt`, `launcher/TelikStatus.kt`,
  `launcher/ui/Glass.kt`, `launcher/ui/HomeScreen.kt`
- [ ] T005 Remove the strings `home_entry_input` and `home_fav_title` (plan D2). `res/values*/strings.xml`
- [ ] T006 Remove the constant `UNKNOWN`: the check `nibble > 10` covers 0xF. `battery/ProximityPairing.kt`

## Phase 2: Copies of one logic (plan D3)

- [ ] T010 One function for the live position of a media session. `launcher/NowPlaying.kt`
- [ ] T011 One function that reads Watch Next and the previews. `launcher/LauncherActivity.kt`
- [ ] T012 Make the set of installed packages once in `rebuild`. `launcher/LauncherActivity.kt`
- [ ] T013 One `Row` in `TileRow`. `launcher/ui/HomeScreen.kt`
- [ ] T014 One helper for the focus frame in `FocusTile`. `launcher/ui/HomeScreen.kt`

## Phase 3: Stale comments

- [ ] T020 Correct the comment of `glassPanel`: it has only a gradient fill and the user switch. `launcher/ui/Glass.kt`
- [ ] T021 Remove the stray comment above `WatchNextCard`, and correct the comment of `ATTENTION_DELAY_MS`.
  `launcher/ui/HomeScreen.kt`
- [ ] T022 Correct the comment of `TvListings`: it now only gives the permission state. `launcher/TvListings.kt`

## Phase 4: Verify

- [ ] T030 Unit tests, release build and lint pass (`build.sh verify`).
- [ ] T040 Check on the TV: compare the Home screen with the last release. Look at the top bar pills, the menus, the
  sleep timer, the notifications list and the screensaver.
