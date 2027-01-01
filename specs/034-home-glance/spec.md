# Feature Specification: Large clock and widget tiles on the Home screen

**Feature Branch**: `andrewkomkov/home-glance`
**Created**: 2026-12-31
**Status**: In progress
**Input**: Owner, 2026-12-31: "в плане дизайна - мб подчеркни чето из standbymode или там home view", then: "заставки не нужны -
я имел ввиду чтоб ты вдохновился и чето прям на экран самого телика добавил или немного дизайн сменил", and: "может виджеты сделаешь - типо живые плиточки размеров с плиточки аппок? -
чтоб они рядышком были", and: "да, делай таймер сна и сейчас играет".

## User Scenarios and Testing

### User Story 1 - Large clock (Priority: P1)

The right part of the title area shows the time in large digits, with the date above it, as StandBy on the iPhone. The
user reads it from the sofa. The small time in the top bar goes away.

**Independent Test**: Open the Home screen. The time and the date show at the right, over the tiles.

**Acceptance Scenarios**:

1. **Given** an app in focus, **When** its name is long, **Then** the name ends before the clock.
2. **Given** a card in the title area, **When** the Home screen opens, **Then** the card and the clock show side by side.
3. **Given** an app tile of the first row in focus and a card in the title area, **When** the user presses Up, **Then**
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

### User Story 4 - Now Playing tile (Priority: P1)

A tile shows the artwork, the title and the progress of the media that plays. It replaces the large card that took the
title area all the time.

**Independent Test**: Play music. The tile stands first after the favorites. Move to it, then press Up.

**Acceptance Scenarios**:

1. **Given** the tile in focus, **When** the user presses OK, **Then** the media pauses or continues.
2. **Given** the tile in focus, **When** the user looks at the title area, **Then** the card with the controls shows. Up
   gives the focus to the card.
3. **Given** the tile in focus, **When** the media ends, **Then** the first tile gets the focus.

### User Story 5 - Sleep timer tile (Priority: P1)

While the sleep timer runs, a tile shows the minutes that remain and a ring. The control of the top bar starts the timer.

**Independent Test**: Start the timer with the moon in the top bar. The tile shows 30.

**Acceptance Scenarios**:

1. **Given** the tile in focus, **When** the user presses OK, **Then** the timer goes to the next choice.
2. **Given** 90 minutes on the tile in focus, **When** the user presses OK, **Then** the timer stops, the tile goes away
   and the first tile gets the focus.

### User Story 6 - No white frame on the tile in focus (Priority: P1)

Owner, 2026-12-31: "выбранная плиточка - каким-то стремным белым цветом обведена". The plain look drew a white frame, and
it stayed until the Home screen started again. Now the tile in focus only grows, and the effects come back.

**Independent Test**: Open a heavy app, press Home and move the focus. The tile in focus grows and has no frame.

### User Story 7 - One row at the start (Priority: P1)

Owner, 2026-12-31: "при входе была только одна полоса видна аппок - и та внизу, а по нажатию вниз все остальные
появлялись - типо как в эпл тв". The first screen shows the art, the title area and one row at the bottom.

**Independent Test**: Press Home. Only the row of favorites and widgets shows, at the lower edge. Press Down.

**Acceptance Scenarios**:

1. **Given** the first screen, **When** the user presses Down, **Then** the page scrolls and the other rows show.
2. **Given** the other rows, **When** the user goes Up to the first row or presses Home, **Then** the first screen comes back.
3. **Given** widgets on a row of their own, **When** the first screen shows, **Then** both rows show at the bottom.

### User Story 8 - Weather on the whole screen (Priority: P2)

The owner moves the focus to the weather tile and the whole screen shows the weather as a moving sky.

1. **Given** rain, **When** the weather tile gets the focus, **Then** rain falls from the clouds behind the forecast.
2. **Given** the art of an app shows, **When** the focus goes to another app, **Then** the art changes smoothly.

## Requirements

- **FR-010**: The plain look shows the focus with growth only. This replaces the white frame of specs 001 and 005.
- **FR-011**: The plain look starts after three slow focus moves in a row. The first 4 seconds after a return to the Home
  screen do not count. Each return starts with the effects on.

- **FR-001**: The clock uses the 12-hour or 24-hour setting of the TV. The 12-hour time has no AM or PM mark.
- **FR-002**: The date shows the day of the week, the day and the month in the language of Telik.
- **FR-003**: The clock takes no focus and does not change its width when a digit changes.
- **FR-004**: A new minute recomposes only the clock.
- **FR-005**: Up from the first row of tiles gives the focus to the card of the title area, from each app tile.
- **FR-006**: The ring shows the lowest level of the compact entry (spec 023). It is green, and red at 20% or less. The
  tile shows three devices at most. The title area shows all of them.
- **FR-007**: The night is from 23:00 to 06:00 in the time zone of the TV.
- **FR-008**: The Now Playing tile and the timer tile stand before the weather and the battery. They come and go with no
  move of the rows below. Tiles past the fifth column scroll to the side.
- **FR-009**: The full ring of the timer is one hour.

- **FR-012**: The tiles of the first row end at the lower safe edge. No part of the next row shows.
- **FR-013**: The move mode keeps the small title area, so more rows show.
- **FR-014**: The art of the first app shows when the Home screen starts, also when the list of programs loads later than
  the focus. It stays while a widget or the top bar has the focus. The Now Playing tile shows the art of the media.
- **FR-015**: The weather tile in focus shows the sky on the whole screen for clear sky, some clouds, clouds, fog, rain,
  snow and a storm, by day and by night. The look follows Apple Weather: a deep sky, soft clouds at two depths, and rain
  and snow at three depths. Code draws it. The app has no picture files and no Apple artwork.
- **FR-016**: The sky moves only while it shows and the effects are on. The light of the storm comes one time in 7 seconds.
- **FR-018**: Rain breaks on the upper edge of the weather tile.
- **FR-019**: The title, the program line, the picture and the color change in one step, with one fade time. They wait
  for the picture for 0.7 s at most.
- **FR-017**: A picture changes to the next one with a cross-fade. The last picture stays until the next one is ready. A
  picture on the screen is not replaced by another size of itself, and an app does not show the same link two times.

## Success Criteria

- **SC-001**: The digits of the clock are at least two times as high as the digits of the old clock.
- **SC-002**: The owner accepts the look on the TV.

## Assumptions

- Telik uses the system font and no Apple artwork (spec 021).
- The screensaver does not change.
