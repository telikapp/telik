# Tasks: iPhone notifications on the TV

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Phase 1: The prototype (US1) - pull request 1

Checked on 2026-12-02 on the TV of the check with the iPhone of the owner. The build was a dev build
(`dev.telik.tv.dev`) of 1052359 with the changes of this branch.

- [x] T001 [US1] Add the ANCS byte formats: UUIDs, the Notification Source parser, Get Notification Attributes,
  Perform Notification Action and the Data Source reader. `ancs/Ancs.kt`
- [x] T002 [US1] Add 10 unit tests: the parser, the flags, a large uid and both commands. The reader gets an answer
  in one packet and in three packets, an empty attribute and another command. `ancs/AncsTest.kt` in `app/src/test`
- [x] T003 [US1] Add the prototype: advertising, GATT server, GATT client on the same link, subscriptions, a toast.
  `ancs/AncsProbe.kt`
- [x] T004 [US1] Add the adb action `ANCS_PROBE` and the permission `BLUETOOTH_ADVERTISE`.
  `SettingsReceiver.kt`, `AndroidManifest.xml`
- [x] T005 [US1] Check the link on the TV. The iPhone listed "4K SMART TV" only after the name moved into the main
  packet (plan D1). The GATT client on the same link found ANCS. The first pair failed (`status 9`). The second pair
  went through the system dialog of the TV, and both subscriptions returned `status=0`.
- [x] T006 [US1] Check one notification on the TV. A Telegram message gave `event=0 flags=16 category=4`. The
  attributes came 60 ms later: the app id, a title of 14 characters and a message of 12 characters.
- [x] T007 Unit tests (`AncsTest`: 10 tests), release build and lint pass on the Mac.
- [x] T008a [US1] The owner saw the toast at the bottom of the TV.
- [ ] T008b [US1] The owner confirms that the Apple Watch still gets the notification.

## Phase 2: The feature - pull request 2

- [ ] T010 [US1] Add a foreground service of type `connectedDevice`. It keeps the advertising and the link while the
  feature is on (plan D5). Move the code of `ancs/AncsProbe.kt` into `ancs/AncsService.kt`.
- [ ] T011 [US1] Start the service at boot when the feature is on. `BootReceiver.kt`
- [ ] T013 [US1] Remove the toast and the adb action `ANCS_PROBE`.
- [ ] T012 [US1] Check on the TV: a restart of the TV and a restart of the iPhone bring the link back with no new pair
  (SC-003).
- [ ] T020 [US2] Add the panel: an overlay at the top right for 8 seconds with the app, the title and the text. It
  waits while the sleep timer warning shows (plan D6). `ancs/NotificationPanel.kt`
- [ ] T023 [US2] Show the app icon on the panel (plan D6). Add unit tests for the cache.
- [ ] T024 [US2] Also post each notification to the notification list of the TV (plan D6).
- [ ] T021 [US2] Add the queue: at most 3 panels in a row, then one panel with the count. Add unit tests.
  `ancs/PanelQueue.kt`
- [ ] T022 [US2] Check on the TV: a panel shows over YouTube, KinoPub and Apple TV in 2 seconds or less in 9 of 10
  tries (SC-001). The media session stays playing (SC-004).
- [ ] T030 [US3] OK sends the positive action and Back the negative action for a notification with actions (plan D6).
- [ ] T031 [US3] Check with a call: Back declines it, OK accepts it.
- [ ] T040 [US4] Add the settings of plan D7: the switch for the feature, the private mode and the list of apps.
  The feature is off by default. `Prefs.kt`, the settings screen
- [ ] T041 [US4] Add the names of common apps for the panel. Add unit tests.
- [ ] T042 [US4] Check on the TV: the private mode hides the text. An app that is off in the list shows no panel.
- [ ] T050 Add the strings in three languages, the changelog (English and Russian) and the README lines.
- [ ] T051 Unit tests, release build and lint pass on the Mac.
