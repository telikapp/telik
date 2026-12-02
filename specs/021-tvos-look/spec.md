# Feature Specification: tvOS look of the Home screen controls

**Feature Branch**: `andrewkomkov/tvos-look`
**Created**: 2026-12-02
**Status**: In progress
**Input**: Owner, 2026-12-02: "как-то все стало не по эппловски", "какие-то кнопки стремные - уведомления отстой",
"мб есть гайдлайны под эпл тв".

## User Scenarios & Testing

### User Story 1 - Controls look like tvOS (Priority: P1)

The owner moves the focus over the top bar, the Now Playing card and the attention row. Each control has no outline.
A control without focus is a soft translucent platter. The control in focus turns white with dark content and grows a
little, as buttons do on Apple TV.

**Independent Test**: Move the focus over each pill and button and compare with the Apple TV Settings app.

**Acceptance Scenarios**:

1. **Given** the Home screen, **When** no control has focus, **Then** no control shows a frame line.
2. **Given** a pill or a button, **When** it gets focus, **Then** it turns white, its icon and text turn dark, and it
   grows.

### User Story 2 - Now Playing card like the tvOS player (Priority: P1)

The card shows the artwork (or a music placeholder) and the title. Play or pause and next are round icon buttons.
Find iPhone is a button with an icon.

**Independent Test**: Play music on the iPhone. The card shows two round icon buttons and the Find iPhone button.

### User Story 3 - Notification list like a tvOS side panel (Priority: P2)

The list is a floating rounded panel on the right with a dark material, a bold title and cards without frames. The card
in focus turns white with dark text. The key hint is one quiet line at the bottom.

**Independent Test**: Open the list with the bell and move through the cards.

## Requirements

- **FR-001**: Glass panels have no outline stroke.
- **FR-002**: Pills, action buttons and menu buttons use one control style: a translucent platter without focus, white
  with dark content in focus, a growth of about 10 percent.
- **FR-003**: The Now Playing card shows round icon buttons for play or pause and next, and the artwork or a placeholder.
- **FR-004**: The notification list is a floating rounded panel. The card in focus is white with dark text.
- **FR-005**: The plain mode (effects off) keeps working: the control in focus is white without the animation.

## Success Criteria

- **SC-001**: On a screenshot of the Home screen, no control has a frame line.
- **SC-002**: The owner accepts the look on the TV.

## Assumptions

- The Apple Human Interface Guidelines for tvOS (focus and buttons) are the reference: a focused button gets a white
  platter and a lift. Telik uses no Apple fonts or Apple artwork.
