# Tasks: Tile pictures match their labels

- [x] T001 Add tests that fail with the old behavior: art after a key change, a late load, and changed content in focus.
- [x] T002 Load the art for each key separately in `rememberArt` (FR-001).
- [x] T003 Send `FocusInfo` again when the content of a tile in focus changes (FR-002).
- [x] T004 Use the package, the activity and the update time as the art key, with a unit test (FR-003).
- [x] T005 Run the unit tests, the release build and lint on the Mac.
- [x] T006 The `android` job passes on the pull request. Run 46742817201.
- [x] T007 Check SC-002 on the TV. 2026-12-02, dev build of 35cf0c3: four rounds, three apps opened from Recent.
  In each round the picture, the title and the backdrop of each tile match the app.
