# Tasks: A cleaner top bar of the Home screen

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Phase 1: Shared logic

- [x] T001 Add the shared object with the pure rules `route` and `rows`. `launcher/HomeRole.kt`
- [x] T002 Add unit tests for `route` and `rows`. `launcher/HomeRoleTest.kt` in `app/src/test`

## Phase 2: Home screen (US1, US2)

- [x] T010 [US1] Remove the HDMI input buttons from the top bar. Keep the input tiles of Favorites. `launcher/ui/HomeScreen.kt`
- [x] T011 [US2] Remove the Home button, the menu and its state. Back closes edit mode and the menus. `launcher/ui/HomeScreen.kt`, `launcher/LauncherActivity.kt`
- [x] T012 [US2] Read the glass value each time the Home screen comes back to the front. `launcher/LauncherActivity.kt`

## Phase 3: Settings (US2)

- [x] T020 [US2] Add the page "Home screen" with three rows. `ui/TvScreens.kt`

## Phase 4: Finish

- [x] T030 Add the strings in three languages, the changelog (English and Russian) and the README lines.
- [x] T031 Unit tests, release build and lint pass (build.sh verify, exit 0).

## Phase 5: Checks on the TV

- [x] T040 [US1] Check on the TV: the top bar has no input button. It has no Home button. The other buttons keep their order. 2026-12-02: the top bar shows Telik settings, search, display settings, then the right group. No input and no Home button.
- [ ] T041 [US1] Check on the TV: an input in Favorites shows its tile, and OK opens the input.
- [ ] T042 [US2] Check on the TV: the page "Home screen" shows "Make Telik the default Home screen" only while another app is the default.
- [ ] T043 [US2] Check on the TV: the glass switch changes the Home screen at the first return.
- [ ] T044 [US2] Check on the TV: "Go back to the previous Home screen" turns Telik Home off. The row "make default" turns it on again.
- [ ] T045 [US2] Check on the TV: Back on the Home screen closes edit mode, the favorite menu and the app menu.
