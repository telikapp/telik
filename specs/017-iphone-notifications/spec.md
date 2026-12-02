# Feature Specification: iPhone notifications on the TV

**Feature Branch**: `andrewkomkov/iphone-notifications`

**Created**: 2026-12-02

**Status**: Phase 1 done on the TV on 2026-12-02: the iPhone pairs from iOS Settings, and a Telegram notification
reached the TV 60 ms after the event (tasks.md T005, T006). Phase 2 (the feature) is open.

**Input**: The owner on 2026-12-02: "notification sync with the iPhone, like it syncs with the watch". The answer of
the check session: Apple Notification Center Service (ANCS) over Bluetooth LE, as Garmin and Pebble use it. The owner:
"go".

## User Scenarios & Testing *(mandatory)*

### User Story 1 - The TV and the iPhone pair one time (Priority: P1)

The owner pairs the iPhone with the TV one time in the Bluetooth settings of the iPhone and allows notifications.
Nothing is installed on the iPhone.

**Why this priority**: Without the link there is no feature. Phase 1 proves that the TV can get the notifications.

**Independent Test**: Turn the feature on in Telik, pair in iOS Settings > Bluetooth, and send a test message to the
iPhone. The TV log shows the app, the title and the text of the message.

**Acceptance Scenarios**:

1. **Given** the feature is on, **When** the owner opens iOS Settings > Bluetooth, **Then** the iPhone shows the TV
   as a device that can pair.
2. **Given** the owner pairs, **When** iOS asks to show notifications on the TV, **Then** the owner allows it one time.
3. **Given** the pair exists, **When** the TV or the iPhone restarts, **Then** the link comes back without a new pair.

---

### User Story 2 - A notification shows over any app (Priority: P1)

A new notification of the iPhone shows on the TV for a few seconds as a small panel over the video: the app, the title
and the text. The video continues.

**Why this priority**: This is the value for the user.

**Independent Test**: Play a video, send a message to the iPhone, and look at the TV.

**Acceptance Scenarios**:

1. **Given** a video plays, **When** a message comes to the iPhone, **Then** the panel shows in 2 seconds or less and
   the video continues.
2. **Given** the panel shows, **When** 8 seconds pass, **Then** the panel closes.
3. **Given** the panel shows, **When** the user presses Back, **Then** the panel closes and the app under it gets no
   key.

---

### User Story 3 - Answer from the remote (Priority: P2)

For a notification with actions, for example a call, OK runs the positive action (accept) and Back runs the negative
action (decline).

**Why this priority**: Useful for calls, but the panel alone gives most of the value.

**Independent Test**: Call the iPhone, press Back on the remote, and look at the iPhone.

**Acceptance Scenarios**:

1. **Given** a call notification shows, **When** the user presses Back, **Then** the iPhone declines the call.
2. **Given** a call notification shows, **When** the user presses OK, **Then** the iPhone accepts the call.

---

### User Story 4 - Privacy and filters (Priority: P2)

The owner chooses which apps show on the TV, and turns on a mode that shows only the app and the sender, without the
text.

**Why this priority**: The TV is a shared screen.

**Independent Test**: Turn on the private mode and send a message. The panel shows no text.

**Acceptance Scenarios**:

1. **Given** the private mode is on, **When** a message comes, **Then** the panel shows the app and the sender only.
2. **Given** an app is off in the filter, **When** its notification comes, **Then** no panel shows.

### User Story 5 - Read the notifications later on the Home screen (Priority: P2)

The Home screen of Telik has a bell with the number of unread notifications. OK on the bell opens a list at the right
side: the iPhone notifications first, then the notifications of the TV. Each card has the app icon, the app name, the
title, the text and the time.

**Why this priority**: A panel shows for 8 seconds only. The owner wants to read what came while away.

**Independent Test**: Send two messages to the iPhone, open the Home screen and press OK on the bell.

**Acceptance Scenarios**:

1. **Given** two new notifications, **When** the Home screen opens, **Then** the bell shows 2. With no notification, the bell is not there.
2. **Given** the list is open, **When** the user presses OK on a card, **Then** the card goes away. For an iPhone
   notification, the iPhone also removes it.
3. **Given** the private mode is on, **When** the list opens, **Then** the cards show no text.
4. **Given** the list is open, **When** the user presses Back, **Then** the list closes and the bell shows 0.

### Edge Cases

- The iPhone is out of Bluetooth range: no panel, and the link comes back when the iPhone is near again.
- Many notifications in a short time: the panels show one after the other, at most 3 in a row, then one panel with
  the count.
- The TV is in standby: no panel, and the TV does not wake up.
- Telik's sleep timer warning shows: the notification waits until the warning closes.
- Silent notifications and notifications that the iPhone marks as pre-existing at connect show no panel.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Telik MUST let the iPhone pair with the TV from iOS Settings > Bluetooth, with no app on the iPhone.
- **FR-002**: Telik MUST get the app, the title and the text of each new iPhone notification.
- **FR-003**: Telik MUST show a new notification as a panel over any app for 8 seconds, and MUST NOT stop the video.
- **FR-004**: Back MUST close the panel. For a notification with actions, OK MUST run the positive action and Back the
  negative action.
- **FR-005**: The owner MUST be able to turn the feature off, filter apps, and turn on the private mode.
- **FR-006**: Telik MUST keep the text of notifications in memory only. The log MUST hold no title and no text.
- **FR-007**: The feature MUST be off by default.
- **FR-008**: The Home screen MUST show a bell with the number of unread notifications and a list of the notifications
  of the iPhone and of the TV.

### Key Entities

- **Notification**: an id from the iPhone, the app, the category, the title, the text, and the actions it has.
- **Paired iPhone**: the Bluetooth device that the owner paired, and its state (near or away).

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: On the TV of the check, a message to the paired iPhone shows on the TV in 2 seconds or less, in 9 of 10
  tries.
- **SC-002**: The pair is made in 1 minute or less with no app on the iPhone.
- **SC-003**: After a restart of the TV, notifications show again with no action of the owner.
- **SC-004**: A video plays on through each panel (the media session stays playing).

## Assumptions

- The TV Bluetooth can advertise as an LE accessory. Checked on 2026-12-02: 16 advertising sets, GATT on.
- Android on the TV can use the link that the iPhone opened to read the ANCS service of the iPhone. Phase 1 proved
  this on 2026-12-02.
- The Apple Watch keeps getting its notifications: iOS sends them to more than one accessory.
- The range of Bluetooth (about 10 m) covers the room.
