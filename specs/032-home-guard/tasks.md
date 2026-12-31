# Tasks: Keep the Home screen when the crash guard trips

- [x] T001 [US1] `shouldDrop(failures, otherHomes)` and `otherHomes()` in `launcher/CrashGuard.kt` (FR-001).
- [x] T002 [US2] Repair the alias on the first frame in `launcher/CrashGuard.kt` (FR-002).
- [x] T003 [US3] `onEnd()` (since spec 033 `onStable()`) in `launcher/CrashGuard.kt`, called from `onDestroy` in `launcher/LauncherActivity.kt` (FR-003).
- [x] T004 Unit tests in `TileLayoutTest.kt`. Unit tests, release build and lint pass with `build.sh verify`.
- [ ] T005 Check on the TV: install the release, reboot, Home opens Telik (SC-001).
