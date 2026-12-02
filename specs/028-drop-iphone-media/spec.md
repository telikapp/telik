# Feature Specification: Remove the iPhone media and fix the iPhone link after an update

**Feature Branch**: `andrewkomkov/drop-iphone-media`
**Created**: 2026-12-02
**Status**: In progress
**Input**: Owner, 2026-12-02: "мне не нравится этот прикол с управлением плеера, он беспонтовый, убери фичу". The TV check
of the release on 2026-12-02 also showed that the iPhone link stayed down after the app update.

## User Scenarios and Testing

### User Story 1 - The Home screen shows only the media of the TV (Priority: P1)

The Now Playing card shows only what plays on the TV. Telik reads the Apple Media Service of the iPhone no longer. Find
iPhone goes away from the card and from the settings. Spec 019 is withdrawn.

**Independent Test**: Play music on the iPhone with nothing on the TV. The Home screen shows no card of the iPhone.

### User Story 2 - The iPhone link comes back after an app update (Priority: P1)

After an update, the system keeps the old link of the iPhone without ANCS. Telik drops the link (spec 017 plan D8). The
iPhone then stayed away. Now Telik also restarts its GATT server and its advertisement 3 seconds after the drop.

**Independent Test**: Install a new build over the old one. In 30 seconds the iPhone pill and the notifications come
back, with no change in the settings.

### User Story 3 - The forecast shows over the Now Playing card (Priority: P2)

While the top bar has the focus, the title area shows the focus title: the name of the control or the forecast of the
weather. This is also true when media plays.

## Requirements

- **FR-001**: Remove `ancs/Ams.kt`, `ancs/IphoneMedia.kt`, `AmsTest.kt`, the Find iPhone item, the card strings, and
  the README and changelog lines of spec 019.
- **FR-002**: 3 seconds after a drop for a missing ANCS, if the status is still `NO_ANCS`, close and open the link
  (spec 017 plan D8).
- **FR-003**: The focus in the top bar shows the focus title in the title area.

## Success Criteria

- **SC-001**: The release shows the iPhone pill after an update with no manual step.
- **SC-002**: The focus on the weather shows the forecast while music plays on the TV.
