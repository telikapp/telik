# Feature Specification: The top bar fits with a sleep timer

**Feature Branch**: `andrewkomkov/top-row-fit`
**Created**: 2026-12-02
**Status**: In work. The TV check found that the label did not come back (FR-003). The fix is open.
**Input**: The TV check of spec 015 (T040) on 2026-12-02. The TV has three HDMI inputs. When the sleep timer runs, its
pill shows the minutes and gets wider. The pills on the left then do not fit: the label "Telik settings" is cut at the
left edge. While the timer pill has the focus, the Home pill is out of view.

## User Scenario: all pills stay in view (P1)

1. **Given** a TV with many inputs and no timer, **when** the user looks at the Home screen, **then** the top bar is as
   before: all pills have their labels.
2. **Given** the same TV, **when** the user sets the sleep timer, **then** the Telik pill shows only its icon, and all
   pills are in view. No pill is cut at an edge.
3. **Given** the Telik pill shows only its icon, **when** the timer ends or the user turns it off, **then** the label
   comes back.

### Edge Cases

- Even the short Telik pill does not fit (very many inputs): the pills scroll, as before.
- An agent sets a timer of 100 minutes or more: the timer pill is wider again. The same rule applies.

## Requirements

- **FR-001**: The pills keep all labels while they fit.
- **FR-002**: When the pills do not fit, the Telik pill shows only its icon first. Its name stays the content
  description of the icon.
- **FR-003**: The label comes back when it fits again. The bar does not switch between the two forms on its own.
- **FR-004**: The clock, the weather and the timer pill keep their places (spec 015 FR-001).

## Success Criteria

- **SC-001**: Unit tests show FR-001 to FR-003.
- **SC-002**: On the TV of the check, with the timer on, no pill of the top bar is cut, with the focus on the tiles and
  on the timer pill.

## Assumptions

- Of all labels, the label of the Telik pill is the least needed: its icon is the Telik gear, and Telik is the Home
  screen. The labels of the inputs tell the inputs apart, so they stay.
