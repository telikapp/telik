# Tasks: The iPhone link comes back after a Bluetooth restart

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

- [x] T001 [US1] Add `ancs/LinkRules.kt` with the adapter step, the open wait and the advertisement retry (FR-001 to
  FR-003).
- [x] T002 [US1] Unit tests in `ancs/LinkRulesTest.kt` in `app/src/test`.
- [x] T003 [US1] Listen to `ACTION_STATE_CHANGED` in `ancs/IphoneLink.kt`: close on off, open on on (FR-001).
- [x] T004 [US2] Try `open()` again from `NO_BLUETOOTH` in `ancs/IphoneLink.kt` (FR-002).
- [x] T005 [US1] Start the advertisement again after `onStartFailure` in `ancs/IphoneLink.kt` (FR-003).
- [x] T010 [US3] Leave a device with HID and without ANCS alone, ignore its address, take the next link
  (`ancs/LinkRules.kt`, `ancs/IphoneLink.kt`, FR-005). Unit tests in `LinkRulesTest.kt`.
- [x] T011 [US1] A new GATT client after a refused operation before the subscriptions passed (FR-006). Unit tests.
- [x] T013 [US1] Keep a link of the iPhone without ANCS. Wait for Service Changed and look again every 30 s. Remove
  the drop and the restart (FR-007).
- [x] T006 Changelog lines in English and Russian.
- [x] T007 Unit tests, release build and lint pass with `build.sh verify`. 2026-12-07: exit 0, `LinkRulesTest` 10 tests.
- [x] T008 [US1] Check on the TV: Bluetooth off and on. `dumpsys bluetooth_manager` shows the GATT server and the
  advertisement of Telik again (SC-001). 2026-12-07 at 18:02 and 18:08 with the dev build: the log shows
  `adapter: state=10`, then 12, then `start`. The dump shows the server and the advertisement.
- [x] T009 [US1] Check on the TV: after Bluetooth off and on, the iPhone link comes back with no manual step (SC-002).
  2026-12-07: Bluetooth on at 18:30:59, the link at 18:31:00. At 18:31:05 all subscriptions gave `status=0`. The
  notifications and the battery (42%) came. Before this check, the iPhone needed Bluetooth off and on one time. The
  drops of the old code caused that.
- [x] T012 [US3] Check on the TV: the remote shows `not an iPhone` once and keeps working. 2026-12-07 at 18:15 and
  18:22: the log shows one `not an iPhone: ignored=1`. The link of the remote stays up.
- [ ] T013 Catch the blocked operation (FR-008). Check on the TV: a start with the remote and the iPhone in the link gives no crash.
