# Feature Specification: Large clock and widget tiles on the Home screen

**Feature Branch**: `andrewkomkov/home-glance`
**Created**: 2026-12-31
**Status**: In progress
**Input**: Owner, 2026-12-31: "в плане дизайна - мб подчеркни чето из standbymode или там home view", then: "заставки не нужны -
я имел ввиду чтоб ты вдохновился и чето прям на экран самого телика добавил или немного дизайн сменил", and: "может виджеты сделаешь - типо живые плиточки размеров с плиточки аппок? -
чтоб они рядышком были".

## User Scenarios and Testing

### User Story 1 - Large clock (Priority: P1)

The right part of the title area shows the time in large digits, with the date above it, as StandBy on the iPhone. The
user reads it from the sofa. The small time in the top bar goes away.

**Independent Test**: Open the Home screen. The time and the date show at the right, over the tiles.

**Acceptance Scenarios**:

1. **Given** an app in focus, **When** its name is long, **Then** the name ends before the clock.
2. **Given** music that plays, **When** the Home screen opens, **Then** the Now Playing card and the clock show side by side.
3. **Given** the last tile of the first row in focus and a card in the title area, **When** the user presses Up, **Then**
   the card gets the focus.
4. **Given** a scrolled page, **When** a lower row has the focus, **Then** the clock scrolls away with the title area.

### User Story 2 - Widget tiles (Priority: P1)

Live tiles stand after the favorites, each as large as an app tile: the weather and the battery. They replace the
weather and the battery entries of the top bar. The battery tile has a ring for each device, as the widget of iOS.

**Independent Test**: Open the Home screen with the iPhone linked. The two tiles stand after the last favorite.

**Acceptance Scenarios**:

1. **Given** the weather tile, **When** it gets the focus, **Then** the title area shows the forecast for 5 days.
2. **Given** the battery tile, **When** it gets the focus, **Then** the title area shows each device and its levels.
3. **Given** favorites and widgets that need more than five columns, **When** the Home screen opens, **Then** the widgets
   have a row of their own under the favorites.
4. **Given** no weather or no battery level, **When** the Home screen opens, **Then** that tile does not show.

### User Story 3 - Night tone (Priority: P2)

At night the clock is red and the glow of the background is weaker, as the night mode of StandBy.

**Independent Test**: Set the time of the TV to 23:30. Open the Home screen.

## Requirements

- **FR-001**: The clock uses the 12-hour or 24-hour setting of the TV. The 12-hour time has no AM or PM mark.
- **FR-002**: The date shows the day of the week, the day and the month in the language of Telik.
- **FR-003**: The clock takes no focus and does not change its width when a digit changes.
- **FR-004**: A new minute recomposes only the clock.
- **FR-005**: Up from the first row of tiles gives the focus to the card of the title area, from each app tile.
- **FR-006**: The ring shows the lowest level of the compact entry (spec 023). It is green, and red at 20% or less. The
  tile shows three devices at most. The title area shows all of them.
- **FR-007**: The night is from 23:00 to 06:00 in the time zone of the TV.

## Success Criteria

- **SC-001**: The digits of the clock are at least two times as high as the digits of the old clock.
- **SC-002**: The owner accepts the look on the TV.

## Assumptions

- Telik uses the system font and no Apple artwork (spec 021).
- The screensaver does not change.
