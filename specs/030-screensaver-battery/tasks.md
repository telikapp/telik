# Tasks: Battery on the screensaver

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

- [x] T001 [US1] Add `BatteryRules.segments()` (FR-001). Unit tests in `battery/BatteryRulesTest.kt` in `app/src/test`.
- [x] T002 [US1] Show the line under the weather in `screensaver/AerialDream.kt` (FR-001 to FR-004).
- [x] T003 Change the setting text in three languages. Add the changelog lines in English and Russian.
- [x] T004 Unit tests, release build and lint pass with `build.sh verify`. 2026-12-07: exit 0, `BatteryRulesTest` 24 tests.
- [x] T005 [US1] Check on the TV: start the screensaver with the iPhone linked. The line shows the iPhone level
  (SC-001). 2026-12-07 with the release 3.3.0: the line under the weather showed "iPhone 32%"
  (`release-3.3.0/dream-small.png`).
- [x] T006 Release 3.3.0: version 24, tag `v3.3.0`.
