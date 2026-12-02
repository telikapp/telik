# Tasks: The top bar fits with a sleep timer

- [x] T001 Add the rule `TopBar.telikIconOnly` and its unit tests (FR-001 to FR-003). `launcher/TopBar.kt`
- [x] T002 Measure the top bar and use the rule for the Telik pill (FR-002, FR-004). `launcher/ui/HomeScreen.kt`
- [x] T003 Run the unit tests, the release build and lint on the Mac.
- [x] T004 The `android` job passes on the pull request. Run 46840481321.
- [ ] T005 Check SC-002 on the TV. First check (e03785f): no pill is cut with the timer on, but after a restart of
  Telik the label did not come back when the timer ended (FR-003). See T006.
- [ ] T006 Measure the true width of the pills (`wrapContentWidth`) and keep the sizes in `TopBar.Fit`, with unit
  tests for `Fit` (FR-003).
- [ ] T007 Run the unit tests, the release build and lint on the Mac. The `android` job passes.
