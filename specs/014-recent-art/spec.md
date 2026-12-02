# Feature Specification: Tile pictures match their labels

**Feature Branch**: `andrewkomkov/fix-recents-images`
**Created**: 2026-12-01
**Status**: Done. The check on the TV passed on 2026-12-02.
**Input**: The owner reports that the pictures in the Recent row of the Home screen do not match their labels.
The report does not name the cards.

## User Scenario: the picture and the label show one app (P1)

The user opens apps from Telik and returns to Home. The Recent row changes its order.

1. **Given** a Recent row A, B, C, **when** the user opens C, **then** the row is C, A, B, and each tile has the
   picture and the label of its own app.
2. **Given** a tile in focus, **when** another app takes the place of that tile, **then** the title area and the
   backdrop show the new app.
3. **Given** an app that shows on Home, **when** an update changes its picture, **then** the tile shows the new
   picture and Telik does not need a restart.

### Edge Cases

- A slow load of the picture of the earlier app ends after the tile changed its app.
- The picture of the new app does not load. The tile shows the label, not the earlier picture.
- A program in Continue watching gets its art after it has the focus.
- The first of two app installs ends while its tile has the focus.

## Requirements

- **FR-001**: A tile never shows the picture or the color of an earlier app. This rule applies to Favorites, Recent
  and the app grid, and to the backdrop color.
- **FR-002**: When the content of a tile in focus changes, the title area and the backdrop change with it.
  The focus stays in its place in the row. This rule applies to app, program and install tiles.
- **FR-003**: The picture of an app is loaded again when its main activity changes or when the app is updated.

## Success Criteria

- **SC-001**: Automated tests show FR-001 to FR-003. The tests for changed content fail with the old code.
- **SC-002**: On the TV, each tile in the Recent row matches its label after three apps are opened from that row.

## Assumptions

- The cause comes from the code and the tests. The TV was in use, so nobody reproduced the report on it.
- The order rules of Recent and Favorites do not change.
