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

- [x] T010 [US1] `AirPlayService` holds the link while the feature is on (plan D5). `ancs/IphoneLink.kt` keeps the
  advertising and the link on one thread. 2026-12-02: the iPhone connected again 0.5 s after a restart of Telik.
- [ ] T011 [US1] Check that the link comes back after a reboot: `BootReceiver.kt` starts `AirPlayService`, and the
  service starts the link when the feature is on.
- [x] T013 [US1] Remove the toast and the adb action `ANCS_PROBE`. `ancs/AncsProbe.kt` is removed.
- [x] T014 [US1] A link with no ANCS (plan D8): look again five times with a clear of the GATT cache, drop the link,
  then show "Reconnect the iPhone" in the settings. Run each GATT operation after its callback returns, with a retry.
  2026-12-02: after Bluetooth off and on in iOS Settings, both subscriptions passed and notifications came.
- [ ] T012 [US1] Check on the TV: a restart of the TV and a restart of the iPhone bring the link back with no new pair
  (SC-003).
- [x] T020 [US2] Add the panel: an overlay at the top right for 8 seconds with the app, the title and the text. The
  sleep timer warning is at the top center, so both can show (plan D6). `ancs/NotificationPanel.kt`. 2026-12-02: the
  owner saw the panel. The owner found it too large, so the icon is now 36 dp and the panel 300 dp wide.
- [x] T023 [US2] Show the app icon on the panel (plan D6): App Store lookup with only the bundle id, a PNG cache in the
  app files, the panel draws again when the icon arrives. Unit tests for the lookup answer. 2026-12-02: the owner saw
  the Telegram icon.
- [x] T024 [US2] Also post each notification to the notification list of the TV (plan D6). 2026-12-02:
  `dumpsys notification` showed the notifications of Telik.
- [x] T021 [US2] Add the queue: at most 3 panels in a row, then one panel with the count. Unit tests in
  `IphoneRulesTest.kt`. `ancs/IphoneRules.kt`
- [ ] T025 [US2] Check if a notification of HIGH importance shows as a system heads-up on this TV. If it does, let the
  owner choose between it and the panel.
- [ ] T022 [US2] Check on the TV: a panel shows over YouTube, KinoPub and Apple TV in 2 seconds or less in 9 of 10
  tries (SC-001). The media session stays playing (SC-004).
- [ ] T030 [US3] OK sends the positive action and Back the negative action for a notification with actions (plan D6).
- [ ] T031 [US3] Check with a call: Back declines it, OK accepts it.
- [x] T040 [US4] Add the settings of plan D7: the switch for the feature, the private mode and the list of apps.
  The feature is off by default. `Prefs.kt`, the settings screen
- [x] T041 [US4] Add the names of common apps for the panel. Unit tests in `IphoneRulesTest.kt`.
- [ ] T042 [US4] Check on the TV: the private mode hides the text. An app that is off in the list shows no panel.
- [x] T060 [US5] Keep the iPhone notifications of this session in memory, with their time and a read flag. Read the
  TV notifications through the notification listener of Telik. `ancs/NotificationStore.kt`, `launcher/NowPlaying.kt`
- [x] T061 [US5] Add the bell to the top bar with the number of unread notifications. `launcher/ui/HomeScreen.kt`
- [x] T062 [US5] Add the list at the right side: OK removes a card (for an iPhone notification, also on the iPhone with
  the negative action), Back closes the list. `launcher/ui/NotificationList.kt`
- [ ] T063 [US5] Check on the TV: the count, the list, the private mode, and a card removed on the iPhone. 2026-12-02:
  the bell showed 7. OK opened the list: iPhone cards with icons first, then TV cards. OK on a TV card removed the
  notification (3 to 2 in `dumpsys notification`). Back closed the list, the focus went back to the bell, and the count
  went to 0. Still open: the private mode and a card removed on the iPhone.
- [x] T026 [US2] Only a positive action (a call) makes the panel take the keys. iOS gives most notifications a "Clear"
  action: on 2026-12-02 a news panel took the remote for 30 s. A uid shows a panel once per run: iOS sends some
  notifications again as new after a reconnect. Unit test in `IphoneRulesTest.kt`.
- [x] T050 Add the strings in three languages, the changelog (English and Russian) and the README lines.
- [x] T051 Unit tests, release build and lint pass on the Mac. 2026-12-02, `verify-017.log`, exit 0.
