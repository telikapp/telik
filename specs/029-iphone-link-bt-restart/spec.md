# Feature Specification: The iPhone link comes back after a Bluetooth restart

**Feature Branch**: `andrewkomkov/iphone-link-bt-restart`
**Created**: 2026-12-07
**Status**: Checked on the TV on 2026-12-07 with the dev build. Waits for the merge and a release.
**Input**: Owner, 2026-12-07: "Телек умеет показывать уведомления, но не подключает телефон по Bluetooth". The check
on the TV the same day: the Bluetooth stack of the TV crashed two times on 2026-12-05 at 17:48 (`SIGABRT` in
`bt_stack_manage`, HCI timeout) and the system started it again. After that, `dumpsys bluetooth_manager` showed no GATT
server and no advertisement of Telik, while `AirPlayService` ran since 2026-12-02. The iPhone did not see the TV.

## User Scenarios and Testing

### User Story 1 - The iPhone link survives a restart of Bluetooth (Priority: P1)

When Bluetooth of the TV goes off and on again (by the user, or by the system after a crash), Telik opens its GATT
server and its ANCS advertisement again. The iPhone connects again with no step in the Telik settings.

**Independent Test**: With the iPhone linked, turn Bluetooth of the TV off and on. In 30 seconds `dumpsys
bluetooth_manager` shows the GATT server of Telik and the ANCS solicitation, and the iPhone pill and the notifications
come back.

### User Story 3 - The remote of the TV does not take the place of the iPhone (Priority: P1)

The BLE remote of the TV (RC-28) is bonded and links to the GATT server of Telik too. Before this fix, Telik took it
for the iPhone: it looked for ANCS five times, dropped the link of the remote, and while the remote held the client it
ignored the iPhone. The TV check on 2026-12-07 showed it: a link at 18:09:47 with 8 services, among them HID (`1812`),
from `xx:8d:1b`. Now Telik leaves a device with HID and without ANCS alone and takes the next link.

**Independent Test**: With the remote linked, start the feature. The log shows `not an iPhone` once, the remote keeps
working, and the iPhone link comes.

### User Story 2 - The link opens when Bluetooth is ready late (Priority: P2)

When the feature starts while Bluetooth is off or not ready, Telik tries again later instead of staying in "No
Bluetooth".

## Requirements

- **FR-001**: `IphoneLink` listens to `BluetoothAdapter.ACTION_STATE_CHANGED` while the feature is on. Off or turning
  off: close the link, status `NO_BLUETOOTH`. On: close the old objects and open the link again.
- **FR-002**: When `open()` finds no adapter, Bluetooth off or no advertiser, it tries again after 2 s, 4 s, 8 s and so
  on, at most every 60 s.
- **FR-003**: A failed start of the advertisement tries again up to 5 times (1 s, 2 s, 3 s, 4 s). An advertisement that
  already runs and a missing chip feature get no new try.
- **FR-005**: A linked device with the HID service and without ANCS is not an iPhone. Telik closes its client, does not
  drop its link, ignores its address until the feature stops, and takes the next device linked to the server.
- **FR-006**: When a GATT operation is refused five times before the subscriptions passed, Telik opens a new GATT client
  on the same link, at most 3 times. The TV check on 2026-12-07 at 18:02: the first subscription got `status=133` while
  the link was encrypted, and then the client refused every operation.
- **FR-007**: A link of the iPhone without ANCS stays up. Telik waits for Service Changed and looks again every 30 s.
  This removes the drop and the restart of spec 017 plan D8 and spec 028 FR-002. In the TV check on 2026-12-07, iOS
  stopped to connect after 13 drops. Then the iPhone needed Bluetooth off and on. Apple says that ANCS is not always
  present, and that Service Changed tells when it comes.
- **FR-008**: An operation that Android blocks with a `SecurityException` does not stop Telik. Telik opens a new GATT
  client, at most 3 times at once, and then every 30 s. It closes an old client 2 s later than it opens the next one.
  The TV check on 2027-01-01: the remote linked first, then the iPhone, and Telik stopped 17 times in 31 seconds.
- **FR-004**: The log holds the adapter state and the error codes only.

## Success Criteria

- **SC-001**: After Bluetooth off and on, the GATT server and the advertisement of Telik are back in 10 seconds.
- **SC-002**: After Bluetooth off and on, the iPhone link is back (status `CONNECTED`) with no manual step.
