# Feature Specification: Battery of the iPhone and the AirPods on the Home screen

**Feature Branch**: `andrewkomkov/device-battery`

**Created**: 2026-12-02

**Status**: Code done, unit tests, release build and lint pass (`build.sh verify`). The TV checks are open (tasks.md T040 to
T046).

**Input**: The owner on 2026-12-02: "the charge of the iPhone in the launcher, my iPhone is always flat. Maybe also the
charge of the AirPods: they lie near and send signals". The owner has an iPhone, AirPods Pro 3 (left, right, case) and
AirPods Max (one battery, no case).

## User Scenarios & Testing *(mandatory)*

### User Story 1 - The charge of the iPhone (Priority: P1)

The Home screen shows the charge of the iPhone in the top bar, for example "iPhone 42%". A low charge shows in red, so
the owner remembers to charge the iPhone.

**Why this priority**: The owner asked for this first.

**Independent Test**: Turn on the iPhone notifications and the battery switch, open the Home screen, and compare the
number with the iPhone.

**Acceptance Scenarios**:

1. **Given** the iPhone is linked (spec 017), **When** the Home screen opens, **Then** the top bar shows the charge of
   the iPhone.
2. **Given** the pill shows, **When** the charge of the iPhone changes, **Then** the pill shows the new number in
   1 minute or less.
3. **Given** the charge is 20% or less, **When** the pill shows, **Then** the number is red.

---

### User Story 2 - The charge of the AirPods (Priority: P2)

The Home screen shows the charge of AirPods near the TV: the left bud, the right bud and the case, or one number for
AirPods Max.

**Why this priority**: Useful, but the owner asked for it as an addition.

**Independent Test**: Open the case of the AirPods near the TV, open the Home screen, and compare with the iPhone.

**Acceptance Scenarios**:

1. **Given** AirPods are near and send their signal, **When** the Home screen shows, **Then** a pill shows, for
   example "AirPods L 80 R 75 case 30".
2. **Given** AirPods Max are near, **When** the Home screen shows, **Then** a pill shows one number, for example
   "AirPods Max 60%".
3. **Given** a pill shows, **When** no new value comes for 10 minutes, **Then** the pill goes away.

### Edge Cases

- The iPhone notifications are off: Telik has no link to the iPhone, so no iPhone pill shows.
- AirPods in a closed case send no signal: no pill, or the last value until it is 10 minutes old.
- AirPods of a neighbor: Telik ignores weak signals and keeps one pill per model.
- An unknown model of AirPods: the pill shows "AirPods" with the values, and the log gives the model number.
- The Home screen is not visible: Telik does not scan.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Telik MUST read the charge of the linked iPhone and follow its changes.
- **FR-002**: Telik MUST read the charge of AirPods near the TV from their Bluetooth signal, with no pair.
- **FR-003**: The Home screen MUST show one small pill per device in the top bar.
- **FR-004**: A charge of 20% or less MUST show in red.
- **FR-005**: A value older than 10 minutes MUST go away. The iPhone value stays while the link is up.
- **FR-006**: Telik MUST scan only while the Home screen is visible, and only in short windows.
- **FR-007**: The feature MUST be off by default. The switch is in the iPhone section of the settings.
- **FR-008**: The log MUST hold only model numbers and charge values, and no address of a device.

### Key Entities

- **Battery reading**: the device (iPhone or a model of AirPods), up to three levels, the charging flags and the time.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: The iPhone pill shows the same number as the iPhone, within 1%, 9 times of 10.
- **SC-002**: With the AirPods case open near the TV, the pill shows in 10 seconds or less after the Home screen opens.
- **SC-003**: The scan runs at most 8 seconds of each 60 seconds, and only while the Home screen shows.

## Assumptions

- iOS gives the standard Battery Service to a paired accessory on the link of spec 017.
- AirPods send the "proximity pairing" signal of Apple when the case opens or a bud is out. Open projects (OpenPods,
  CAPod) decode it.
- Android delivers this signal to an app with the scan permission marked "never for location".
