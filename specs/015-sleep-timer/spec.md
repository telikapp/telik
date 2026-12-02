# Feature Specification: Sleep timer

**Feature Branch**: `andrewkomkov/sleep-timer`, then `andrewkomkov/sleep-timer-mcp`

**Created**: 2026-12-01

**Status**: In progress. All checks on the TV passed except HDMI with a signal (T041, T042): the TV of the check
has no source on its HDMI inputs (tasks.md).

**Input**: The coordinator task of 2026-12-01: "a sleep timer: 30, 60 or 90 minutes or off, with the remote. The Home
screen shows the minutes that remain. A warning over the video one minute before. One press adds 30 minutes. Then the
same timer for agents."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - The TV goes to standby after the chosen time (Priority: P1)

The user sets 30, 60 or 90 minutes on the Home screen, opens a video app and falls asleep. The TV goes to standby.

**Why this priority**: This is the feature.

**Independent Test**: Set 30 minutes, open a video app, and wait.

**Acceptance Scenarios**:

1. **Given** no timer, **When** the user presses OK on the timer button, **Then** the timer runs for 30 minutes. More
   presses choose 60, 90 and off.
2. **Given** a running timer, **When** the user looks at the top of the Home screen, **Then** it shows the minutes that
   remain.
3. **Given** 47 minutes that remain, **When** the user presses OK, **Then** the timer gets the next larger choice, 60.
4. **Given** another app plays video, **When** the time ends, **Then** the TV goes to standby.
5. **Given** accessibility access is off, **When** the user presses OK on the timer button, **Then** no timer starts.
   Telik says what is missing and opens the accessibility settings.

---

### User Story 2 - A warning one minute before (Priority: P1)

One minute before standby, a small warning with a countdown shows over the video. The video continues. A user who
still watches presses OK one time and gets 30 more minutes.

**Why this priority**: Without the warning, the TV turns off in the middle of a film.

**Independent Test**: Wait for the warning over a video that plays. Press OK.

**Acceptance Scenarios**:

1. **Given** a video that plays, **When** one minute remains, **Then** the warning shows and the video continues.
2. **Given** the warning, **When** the user presses OK, **Then** the timer gets 30 more minutes, the warning goes away,
   and the video app does not get the press.
3. **Given** the warning, **When** the user presses Back, **Then** the warning goes away and the timer continues.
4. **Given** the warning, **When** the user does nothing, **Then** the TV goes to standby at the end of the minute.

---

### User Story 3 - An old timer never turns the TV off (Priority: P1)

A timer is for one evening. Standby and a restart of the TV end it.

**Why this priority**: A TV that turns off the next evening looks broken.

**Independent Test**: Set a timer, turn the TV off and on, and look at the Home screen. Do the same with a restart.

**Acceptance Scenarios**:

1. **Given** a running timer, **When** the TV goes to standby for any reason, **Then** the timer is off.
2. **Given** a running timer, **When** the TV restarts, **Then** the timer is off.
3. **Given** a running timer, **When** only Telik restarts (a crash or an update), **Then** the timer continues.

---

### User Story 4 - An agent uses the same timer (Priority: P2)

The user says to an agent "turn the TV off in an hour". The agent sets the timer. It can also read and cancel it.

**Why this priority**: It needs the timer of US1.

**Independent Test**: Set, read and cancel the timer with the `power` tool. Compare with the Home screen.

**Acceptance Scenarios**:

1. **Given** agent control is on, **When** the agent sets 60 minutes, **Then** the Home screen shows 60 minutes.
2. **Given** a timer from the Home screen, **When** the agent asks for the status, **Then** it gets the minutes that
   remain.
3. **Given** a running timer, **When** the agent cancels it, **Then** the timer is off on the Home screen too.
4. **Given** a request without a valid token, **When** it tries to set, read or cancel the timer, **Then** the server
   answers 401 and the timer does not change.

### Edge Cases

- The accessibility service is away when the time ends: Telik tries again each 5 seconds for one minute. Then it ends
  the timer.
- The TV is already in standby when the time ends: the timer ends and nothing else happens.
- The user holds OK when the warning appears: only a full new press counts. The warning ignores the end of the old one.
- The warning cannot show: Telik tries again each second. The timer does not depend on it.
- The screensaver shows: it is not standby, so the timer continues.
- The agent sets the timer while the TV is in standby: it gets an error.
- Limit: the TV goes to standby and wakes while Telik is not running. Telik cannot see it, so the timer continues.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The top of the Home screen has one timer button next to the weather and the clock. There is no new
  screen, row or menu.
- **FR-002**: Each OK chooses the first of 30, 60 and 90 minutes that is larger than the time that remains. After 90
  it turns the timer off.
- **FR-003**: The button shows the minutes that remain, rounded up. Without a timer it shows only an icon. Its focus
  shows the name and the choices in the title area, when that area is free.
- **FR-004**: The timer runs while any app is open. At the end, Telik uses its existing standby action.
- **FR-005**: One minute before the end, a warning with a countdown shows over any app. It does not pause the video.
- **FR-006**: One OK on the warning adds 30 minutes. Back closes the warning, and it does not return before the timer
  changes. Media and volume keys keep their work.
- **FR-007**: Standby for any reason ends the timer. A timer from before a restart of the TV never continues.
- **FR-008**: A timer continues after a restart of the Telik process in the same TV session, if its end is in the
  future and the TV is on.
- **FR-009**: The timer adds no permission, no accessibility capability and no root.
- **FR-010**: All new texts are in English, Russian and Traditional Chinese.
- **FR-011**: The `power` tool sets the timer from 1 to 480 minutes, reads it and cancels it. `status` keeps the power
  state and adds the timer. `on` and `off` do not change.
- **FR-012**: The token rules of specs 011 and 012 do not change.

### Key Entities

- **Timer**: the end time and the TV session (boot) in which the user set it. There is at most one timer.

## Success Criteria *(mandatory)*

- **SC-001**: One press on the button sets 30 minutes. Four presses show all choices and end with the timer off.
- **SC-002**: The TV goes to standby at most 5 seconds after the end time, with a video app open.
- **SC-003**: The video continues through the full minute of the warning.
- **SC-004**: After standby or a restart, zero old timers turn the TV off.
- **SC-005**: A timer that the agent sets and the timer on the Home screen are always the same.

## Assumptions

- The user gave Telik accessibility access. The standby action needs it today too.
- The warning takes the remote focus for at most one minute, because one OK must reach it. Android does not pause an
  app for this. A video app can still react on its own to the lost focus, so the TV checks include several apps.
- Arrow keys do not reach the video app while the warning shows. Back gives them back.
