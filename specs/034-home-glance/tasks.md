# Tasks: Large clock and widget tiles on the Home screen

- [x] T001 [US1] [US3] Add `ClockRules` with unit tests in `launcher/ui/ClockRulesTest.kt`.
- [x] T002 [US1] Show the clock in the title area and remove the time from the top bar (FR-001 to FR-004).
- [x] T003 [US1] Send Up from the first row to the card (FR-005). Checked on the TV with the Now Playing card.
- [x] T004 [US2] Add `BatteryRules.lowest` and `WidgetRules` with unit tests. Show the weather and battery tiles and remove
  the entries of the top bar (FR-006).
- [x] T005 [US3] Make the glow weaker at night (FR-007).
- [x] T006 Add the changelog lines in English and Russian.
- [x] T007 Unit tests, detekt, coverage limit, release build and lint pass. 2026-12-31: exit 0, 361 tests.
- [x] T008 Check on the TV by day: the clock, the two widgets beside three favorites, the forecast and the levels in the title
  area, Up from the battery tile, the scroll. 2026-12-31: screenshots, no crash. 24 focus moves: frame time 34 ms (50th
  percentile) and 44 ms (90th). The build before this feature: 36 ms and 48 ms.
- [x] T011 [US4] Add the Now Playing tile. Show the card only on focus. Unit tests for the progress.
- [x] T012 [US5] Add the sleep timer tile. Unit tests for the dial.
- [x] T013 The full gate passes with the live tiles. Check both tiles on the TV. 2026-12-31: exit 0, 363 tests. On the TV
  with a silent test media session: the artwork, OK, Up to the card, the next track, and the focus after the media ends.
  The timer: 30, 60, 90, off, and the focus after the tile goes away.
- [x] T014 [US6] Remove the white frame and add `FrameWatch` with unit tests. Check on the TV after a heavy app.
  2026-12-31: exit 0, 366 tests. Four returns from YouTube: no frame, the effects stay on.
- [x] T015 [US7] Put the first row at the bottom with `DockRules` and unit tests. Check Down, Up and Home on the TV.
  2026-12-31: screenshots. The art of the first app shows at the start.
- [x] T016 [US8] Draw the weather landscapes and their motion, with unit tests for the codes. Check on the TV.
  2026-12-31: all 14 scenes rendered on the TV hardware. Clouds at night seen on the Home screen: 257 frames in 5 seconds.
- [x] T017 [US8] Change the pictures with a cross-fade and show each picture one time. Check on a recording of the TV.
  2026-12-31: no empty screen and no picture two times. The full gate: exit 0, 371 tests.
- [x] T018 [US8] Draw the sky in the look of Apple Weather in place of the landscapes. All 14 scenes drawn on the Mac.
- [ ] T019 [US8] Check the new sky on the TV: the motion, the frame time and the rain on the edge of the tile.
- [ ] T009 Check on the TV: the night tone after 23:00, music from the iPhone, two or more
  battery devices, the widgets on a row of their own, 12-hour time, a long name.
- [ ] T010 The owner accepts the look (SC-002).
- [x] T020 [US7] One step for the title and the picture (`HomeHero.kt`, FR-019). Check on the TV with a screen recording.
  2027-01-01: in the recording the title and the picture fade together. Frame time: median 40-44 ms, as before.
