# Feature Specification: The iPhone link comes back after a Bluetooth restart

**Feature Branch**: `andrewkomkov/iphone-link-bt-restart`
**Created**: 2026-12-07
**Status**: In progress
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
- **FR-004**: The log holds the adapter state and the error codes only.

## Success Criteria

- **SC-001**: After Bluetooth off and on, the GATT server and the advertisement of Telik are back in 10 seconds.
- **SC-002**: After Bluetooth off and on, the iPhone link is back (status `CONNECTED`) with no manual step.
