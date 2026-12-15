# Tasks: Remove the iPhone media and fix the iPhone link after an update

- [x] T001 [US1] Remove `ancs/Ams.kt`, `ancs/IphoneMedia.kt` and `AmsTest.kt`. Remove their calls in `ancs/IphoneLink.kt` (FR-001).
- [x] T002 [US1] Remove `iphoneApp` and `pick` from `launcher/NowPlaying.kt`, and the iPhone branches in `launcher/LauncherActivity.kt` (FR-001).
- [x] T003 [US1] Remove the Find iPhone button in `launcher/ui/HomeScreen.kt` and the item in `ui/TvScreens.kt`. Remove the strings in three languages, the README lines and the changelog lines (FR-001).
- [x] T004 [US1] Mark spec 019 as withdrawn.
- [x] T005 [US2] Restart the link 3 seconds after a drop for a missing ANCS in `ancs/IphoneLink.kt` (FR-002).
- [x] T006 [US3] `ShelfContent.topBar` in `launcher/ui/HomeScreen.kt` (FR-003).
- [x] T007 Unit tests, release build and lint pass with `build.sh verify`.
- [x] T008 Check on the TV: install the release over the old one. The iPhone pill comes back with no manual step (SC-001). 2026-12-02: the first fix (3 fast restarts) failed. The old link stayed up without ANCS. A manual off and on after 80 s worked. 2026-12-02 22:09: after T010, the release reconnected the iPhone with no manual step (log "no ANCS: open again (3)", then ANCS and the battery).
- [x] T010 [US2] After the 3 fast drops, open the link again every 30 s for 5 minutes in `ancs/IphoneLink.kt` (FR-002).
- [ ] T009 Check on the TV: the focus on the weather shows the forecast while music plays (SC-002).
