# Feature Specification: A cleaner top bar of the Home screen

**Feature Branch**: `andrewkomkov/launcher-cleanup`

**Created**: 2026-12-02

**Status**: Code done. The checks on the TV are open (tasks.md).

**Input**: The owner, 2026-12-02: "можешь убрать кнопки с hdmi выходами из лаунчера - я на пульте норм переключаюсь"
and "и то что щас в иконке Дом - можно в настройки телека убрать".

## User Scenarios & Testing *(mandatory)*

<!-- STE deviation: the Given, When, Then form of the spec-kit template. -->

### User Story 1 - No HDMI buttons in the top bar (Priority: P1)

The owner changes the HDMI input with the remote. The top bar of the Home screen has no input buttons.

**Why this priority**: This is the first request.

**Independent Test**: Open the Home screen on a TV with HDMI inputs. Look at the top bar.

**Acceptance Scenarios**:

1. **Given** a TV with HDMI inputs, **When** the Home screen opens, **Then** the top bar shows no input button.
2. **Given** an input in Favorites, **When** the Home screen opens, **Then** the Favorites row shows its tile.
3. **Given** that tile, **When** the user presses OK, **Then** the input opens.

---

### User Story 2 - The Home menu moves to the Telik settings (Priority: P1)

The top bar has no Home (house) button. The Telik settings get a page "Home screen" with the same actions.

**Why this priority**: This is the second request.

**Independent Test**: Open Telik settings, then "Home screen". Use each row. Go back to the Home screen.

**Acceptance Scenarios**:

1. **Given** the Home screen, **When** the user looks at the top bar, **Then** it has no Home button.
2. **Given** Telik is not the default Home screen, **When** the user opens the page, **Then** it shows "Make Telik the
   default Home screen". OK opens the system choice.
3. **Given** Telik is the default Home screen, **When** the user opens the page, **Then** that row is not there.
4. **Given** the page, **When** the user turns the glass effect off and goes back to the Home screen, **Then** the
   Home screen shows no glass.
5. **Given** the page, **When** the user selects "Go back to the previous Home screen", **Then** Telik Home is off
   and a message tells how to turn it on again.
6. **Given** edit mode or an app menu on the Home screen, **When** the user presses Back, **Then** it closes.

### Edge Cases

- The TV has no HDMI input: nothing changes. Favorites never had an input.
- An input in Favorites is gone from the TV: the Favorites row hides it, as before.
- Known limit: the long OK on an input button was the only way to add an input to Favorites. After this change, the
  user cannot add a new input to Favorites. The inputs that are in Favorites stay there and the user can move or
  remove them.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The top bar of the Home screen has no HDMI input buttons. It also has no Home button.
- **FR-002**: The other buttons of the top bar keep their order and look.
- **FR-003**: Inputs in Favorites keep their tiles, and OK opens the input.
- **FR-004**: The Telik settings have a page "Home screen" with three rows: make Telik the default Home screen
  (only when it is not), the glass effect switch, and go back to the previous Home screen.
- **FR-005**: The glass switch uses the value that the Home screen used before. The Home screen reads it each time
  it comes back to the front.
- **FR-006**: Back on the Home screen closes edit mode, the favorite menu and the app menu.
- **FR-007**: All new texts are in English, Russian and Traditional Chinese.

## Success Criteria *(mandatory)*

- **SC-001**: The top bar has zero input buttons and zero Home buttons on a TV with HDMI inputs.
- **SC-002**: The three actions of the old Home menu work from the Telik settings.
- **SC-003**: A change of the glass effect shows on the Home screen at the first return, with no restart.

## Assumptions

- The owner opens the Telik settings with the Telik button of the top bar. That button stays.
