# Tasks: Large clock and widget tiles on the Home screen

- [x] T001 [US1] [US3] Add `ClockRules` with unit tests in `launcher/ui/ClockRulesTest.kt`.
- [x] T002 [US1] Show the clock in the title area and remove the time from the top bar (FR-001 to FR-004).
- [ ] T003 [US1] Send Up from the first row to the card (FR-005). The code exists. The check needs music that plays.
- [x] T004 [US2] Add `BatteryRules.lowest` and `WidgetRules` with unit tests. Show the weather and battery tiles and remove
  the entries of the top bar (FR-006).
- [x] T005 [US3] Make the glow weaker at night (FR-007).
- [x] T006 Add the changelog lines in English and Russian.
- [x] T007 Unit tests, detekt, coverage limit, release build and lint pass. 2026-12-31: exit 0, 361 tests.
- [x] T008 Check on the TV by day: the clock, the two widgets beside three favorites, the forecast and the levels in the title
  area, Up from the battery tile, the scroll. 2026-12-31: screenshots, no crash. 24 focus moves: frame time 34 ms (50th
  percentile) and 44 ms (90th). The build before this feature: 36 ms and 48 ms.
- [ ] T009 Check on the TV: the night tone after 23:00, the card with music and Up from the last app tile, two or more
  battery devices, the widgets on a row of their own, 12-hour time, a long name.
- [ ] T010 The owner accepts the look (SC-002).
