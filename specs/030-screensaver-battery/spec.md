# Feature Specification: Battery on the screensaver

**Feature Branch**: `andrewkomkov/screensaver-battery`
**Created**: 2026-12-07
**Status**: In progress
**Input**: Owner, 2026-12-07: "Ещё сделай чтоб и на заставку прикидывался уровень заряда".

## User Scenarios and Testing

### User Story 1 - The screensaver shows the battery (Priority: P1)

When the battery setting is on, the Telik screensaver shows the battery levels under the weather in the top right
corner. The levels are the same as the pills of the Home screen: the iPhone, AirPods and headphones. A low level shows
in red.

**Independent Test**: Turn on the battery setting, link the iPhone, and start the screensaver. The line under the
weather shows "iPhone 42%".

## Requirements

- **FR-001**: The screensaver shows the pills of spec 020 as one line of text under the weather: the name, then the
  levels of `BatteryRules.compact`. A level of 20% or less is red. A charging level has a bolt mark.
- **FR-002**: The line updates when a value changes, and every 30 seconds for old values (spec 020 FR-005).
- **FR-003**: With the battery setting off, or with no values, the line is empty.
- **FR-004**: The screensaver starts no new scan. The iPhone level comes from the link. AirPods levels stay from the
  last scan of the Home screen until they are 10 minutes old.

## Success Criteria

- **SC-001**: With the iPhone linked, the screensaver shows the same iPhone level as the Home screen.
