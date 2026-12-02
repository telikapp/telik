# Feature Specification: Stable Home screen layout

**Feature Branch**: `andrewkomkov/home-layout`
**Created**: 2026-12-02
**Status**: In progress
**Input**: Owner, 2026-12-02: "переработай на 100 процентов, масштабно, чтоб без переполнений, непонятных сдвигов".

## User Scenarios & Testing

### User Story 1 - The top bar keeps its layout (Priority: P1)

The top bar has a fixed set of round controls. At the left: Telik settings, search and display settings. At the right:
the bell and the sleep timer. Each control has the same size in every state. A count (unread notifications, minutes of
the sleep timer) shows as a small badge on the control, so the control keeps its size. The name of the control in focus
shows in the title area.

**Independent Test**: Post a notification, start the sleep timer, link the iPhone, open the AirPods case. All controls
stay at their places.

**Acceptance Scenarios**:

1. **Given** any state, **Then** the bell and the sleep control show at the same place.
2. **Given** a status that is too wide, **Then** the battery entries at the end drop out whole.

### User Story 2 - Battery status is compact (Priority: P1)

A battery entry is an icon and the numbers, without the device name. AirPods show one number when both buds are within
10 percent. Else they show left and right. The top bar shows the case level only for a case alone.

### User Story 3 - The title area changes smoothly (Priority: P2)

The title area keeps one height. A change between the focus title, the Now Playing card, a hint and a problem is a
cross-fade.

## Requirements

- **FR-001**: Top bar controls are round, 48 dp, icon only. A count is a badge and keeps the size of the control.
- **FR-002**: The bell always shows. An empty list shows the text "No notifications". This replaces the rule of spec
  017 US5 that hid the bell.
- **FR-003**: Status entries (battery, weather, clock) use only the width that is left. Battery entries drop whole from
  the end.
- **FR-004**: The focus on a top bar control shows its name in the title area.
- **FR-005**: The title area has a fixed height and cross-fades between its kinds of content.

## Success Criteria

- **SC-001**: In the TV check of US1, the screenshots before and after each change show the controls at the same
  places.
- **SC-002**: The owner accepts the layout.
