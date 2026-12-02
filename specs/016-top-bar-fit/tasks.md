# Tasks: The top bar fits with a sleep timer

- [x] T001 Add the rule `TopBar.telikIconOnly` and its unit tests (FR-001 to FR-003). `launcher/TopBar.kt`
- [x] T002 Measure the top bar and use the rule for the Telik pill (FR-002, FR-004). `launcher/ui/HomeScreen.kt`
- [x] T003 Run the unit tests, the release build and lint on the Mac.
- [x] T004 The `android` job passes on the pull request. Run 46840481321.
- [x] T005 Check SC-002 on the TV. First check (e03785f): no pill is cut with the timer on, but the label did not
  come back when the timer ended (FR-003). See T006. Second check (de4e672): no pill is cut with 30 and 120 minutes,
  with the focus on the tiles and on the timer pill. The label comes back after the timer ends, also after a crash.
- [x] T006 Measure the true width of the pills (`wrapContentWidth`) and keep the sizes in `TopBar.Fit`, with unit
  tests for `Fit` (FR-003).
- [x] T007 Run the unit tests, the release build and lint on the Mac.
- [x] T008 The `android` job passes on the pull request of T006. Run 46875444639.
