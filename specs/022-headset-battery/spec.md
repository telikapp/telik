# Feature Specification: Battery of headphones connected to the TV

**Feature Branch**: `andrewkomkov/headset-battery`

**Created**: 2026-12-02

**Status**: Code done. Unit tests, release build and lint pass (`build.sh verify`). The TV checks are open (tasks.md T040 to
T043).

**Input**: The owner has AirPods Max 2 (BLE model 0x202D). Their BLE frame is the short encrypted frame, so spec 020
shows no pill. Android knows the level: `dumpsys bluetooth_manager` on the TV lists "AirPods Max ... : 25". The
headset sends it over HFP (the Apple accessory indicator).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - The charge of connected headphones (Priority: P1)

The Home screen shows the charge of headphones that are connected to the TV over Bluetooth, for example
"AirPods Max 60%".

**Why this priority**: The AirPods Max of the owner show no charge on the Home screen now.

**Independent Test**: Connect AirPods Max to the TV, open the Home screen, and compare the number with the battery
widget of the iPhone.

**Acceptance Scenarios**:

1. **Given** headphones are connected to the TV and give a level, **When** the Home screen shows, **Then** a pill
   shows the name and the level.
2. **Given** the pill shows, **When** the level changes, **Then** the pill shows the new number.
3. **Given** the pill shows, **When** the headphones disconnect, **Then** the pill goes away.
4. **Given** the level is 20% or less, **When** the pill shows, **Then** the number is red.

---

### User Story 2 - One pill for one product (Priority: P2)

AirPods that are connected and also send a full BLE frame (spec 020) show one pill, not two.

**Why this priority**: Two pills for one product confuse the owner.

**Independent Test**: Connect AirPods Pro to the TV and open their case. One pill shows.

**Acceptance Scenarios**:

1. **Given** the BLE frame gives left and right, **When** the same AirPods are connected, **Then** only the BLE pill
   shows.
2. **Given** the BLE frame gives one level or only the case, **When** the same AirPods are connected, **Then** only
   the pill of the connected device shows.

### Edge Cases

- Android has the level -1 (unknown): no pill.
- The battery switch is off: no pill.
- Telik has no `BLUETOOTH_CONNECT` permission: Telik shows no pill and stays quiet.
- Two headphones are connected: two pills.
- The Home screen is not visible: Telik does not listen. When it shows again, Telik reads the levels again.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Telik MUST read the level of each connected audio device from the Bluetooth stack of Android.
- **FR-002**: The pill MUST show only while the device is connected.
- **FR-003**: A level of -1 (unknown) MUST show nothing. Telik MUST NOT guess a value.
- **FR-004**: One product MUST show one pill: the BLE pill when it has left and right, else the connected device.
- **FR-005**: Telik MUST use no permission other than `BLUETOOTH_CONNECT` for this, and it MUST NOT scan.
- **FR-006**: The log MUST hold only numbers, and no name or address of a device.
- **FR-007**: The pill shows only when the battery switch of spec 020 is on.

### Key Entities

- **Connected headset**: the key of the device (in memory only), the name and the level.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: The pill shows the same number as the iPhone battery widget, within 10%, 9 times of 10.
- **SC-002**: The pill goes away in 5 seconds or less after the headphones disconnect.

## Assumptions

- Android stores the level that the headset sends over HFP and sends the broadcast
  `android.bluetooth.device.action.BATTERY_LEVEL_CHANGED`.
- `BluetoothDevice.getBatteryLevel()` is hidden. Telik calls it through reflection, and a failure only skips the first
  read.
