# Tasks: Stable Home screen layout

- [x] T001 [US1] `RoundControl` with a badge, and the top bar with fixed controls in `launcher/ui/HomeScreen.kt` (FR-001, FR-002, FR-004).
- [x] T002 [US1] Remove `launcher/TopBar.kt` and `TopBarTest.kt` (plan D3).
- [x] T003 [US2] `FitRow` for the status and the compact battery entry in `launcher/ui/BatteryPills.kt`. `BatteryRules.compact` with a test (FR-003, plan D4).
- [x] T004 [US3] Cross-fade of the title area (FR-005).
- [x] T005 Unit tests, release build and lint pass with `build.sh verify`.
- [ ] T006 Check on the TV: SC-001 with screenshots. 2026-12-02: the dev build shows three round controls at the left, the bell with a red badge and the sleep control at the right. The focus turns each one white. The battery entries and the change of state are still to check on the release.
- [ ] T007 Check on the TV: the owner accepts the layout (SC-002).
