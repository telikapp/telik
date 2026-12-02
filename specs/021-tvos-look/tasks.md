# Tasks: tvOS look of the Home screen controls

- [x] T001 Remove the border of `glassPanel` in `launcher/ui/Glass.kt` (FR-001).
- [x] T002 [US1] Add `Control` to `launcher/ui/HomeScreen.kt` and use it in `Pill` and `ActionButton` (FR-002, FR-005).
- [x] T003 [US2] Round icon buttons and the artwork placeholder in `NowPlayingCard` (FR-003).
- [x] T004 [US3] Floating panel and `Control` cards in `NotificationList` (FR-004).
- [x] T008 [US3] The overlay panel of `ancs/NotificationPanel.kt` as a tvOS banner: corner 20 dp, dark material, gray capitals for the app name, a gray key hint.
- [x] T005 Unit tests, release build and lint pass with `build.sh verify`.
- [ ] T006 Check on the TV: screenshots of the top bar, the Now Playing card and the list show no frame lines and a
  white control in focus (SC-001). 2026-12-02: the top bar and the list checked on the dev build. The Now Playing card
  with the iPhone is still to check on the release.
- [ ] T007 Check on the TV: the owner accepts the look (SC-002).
