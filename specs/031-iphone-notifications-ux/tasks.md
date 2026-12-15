# Tasks: iPhone notifications that behave

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`. Unit tests are in `app/src/test`.

## PR 1: reliability (US1)

- [x] T001 [US1] `Asks` and the reader by uid in `ancs/Ancs.kt` (FR-001, FR-002). Unit tests in `AncsTest.kt`.
- [x] T002 [US1] Subtitle, the new limits and the cut UTF-8 sequence in `ancs/Ancs.kt` (FR-005). Unit tests.
- [x] T003 [US1] Use `Asks`, the Control Point error and the sync in `ancs/IphoneLink.kt` (FR-001 to FR-003, FR-007).
- [x] T004 [US1] `keepIphone` and `updateIphone` in `ancs/NotificationStore.kt`, `PanelQueue.update` in
  `ancs/IphoneRules.kt`. Unit tests.
- [x] T005 [US1] `onSync`, `onModified` and the cleanup of the posts in `ancs/IphoneNotifications.kt` (FR-003, FR-004,
  FR-007). The subtitle in `ancs/NotificationPanel.kt` and in the list (FR-006).
- [x] T009 [US1] The burst after the subscription goes to the list only: `Ancs.Event.ask()` (FR-009). Unit test.
- [x] T028 [US1] The description of a settings row reads the row by a safe index in `ui/TvScreens.kt` (FR-015).
  Unit test in `ui/TvScreensTest.kt`. 2026-12-08 on the TV: the same MCP click with the focus on the last row, no
  stop.
- [x] T006 Changelog lines in English and Russian (`changelogs/25.txt`).
- [x] T007 Unit tests, release build and lint pass with `build.sh verify`. 2026-12-07: exit 0.
- [ ] T008 [US1] Check on the TV: the US1 test (SC-001). 2026-12-07 at 21:20 with the dev build, a part of it: the
  subscription gave 38 uids and `sync: present=38`. The answers came by uid, the Wallet answers had a subtitle (42
  bytes). The check stopped there: the owner needed the TV. 2026-12-08: after a deleted message and a new link,
  `sync: present=15` had no deleted uid. The settings toggle is not a drop: `stop()` clears the list. Still open: a
  drop from the iPhone side (Bluetooth off on the iPhone), then a cleared notification.

## PR 2: grouping and the compact panel (US2)

- [x] T010 [US2] Merge by app and title, `showMs`, "+N" in `ancs/IphoneRules.kt` (FR-010 to FR-012). Unit tests.
- [x] T011 [US2] The one-line layout, "+N", the icon in place in `ancs/NotificationPanel.kt` (FR-013, FR-014).
- [x] T012 [US2] The mode and the video check in `ancs/IphoneNotifications.kt`. The "Panel" setting (FR-013).
- [x] T013 Changelog lines, strings in three languages.
- [x] T014 Unit tests, release build and lint pass with `build.sh verify`. 2026-12-07: exit 0.
- [x] T015 [US2] Check on the TV: the US2 test (SC-002). 2026-12-08: 4 bot messages of one chat on Home gave one
  full panel "4 new". During a YouTube video, 3 messages gave one line "3 new", gone after 10 s. The video played on.

## PR 3: calls and quiet notifications (US3, US4)

- [x] T020 [US3] `CallKeys` in `ancs/IphoneRules.kt` (FR-020). Unit tests.
- [x] T021 [US3] The key filter of the accessibility service and the panel without focus (FR-020).
- [x] T022 [US4] Silent notifications to the list only (FR-021). "Only calls during video" (FR-022). Unit tests.
- [x] T023 Changelog lines, strings in three languages.
- [x] T024 Unit tests, release build and lint pass with `build.sh verify`. 2026-12-07: exit 0.
- [ ] T025 [US3] Check on the TV: the US3 test (SC-003).
- [ ] T026 [US4] Check on the TV: a silent notification and "Only calls during video". Note the flags that iOS gives
  under a Focus. 2026-12-08: "Only calls during video" on, a message during a video: no panel, a card in the list.
  A Telegram message with `disable_notification` came with flags 16 only: ANCS sees it as a usual one. Still open: a
  notification under a Focus.
- [x] T027 [US3] Check on the TV: the accessibility service of Telik stays on after the update. The update adds the
  capability `canRequestFilterKeyEvents`. 2026-12-08: the dev build of PR 2, then the update to PR 3. The service
  stayed on and bound, its capabilities went from 33 to 41.
- [x] T029 Release 3.4.0: version 25, tag `v3.4.0`. T008, T025 and T026 stay open: the owner skipped these TV checks for
  this release.
