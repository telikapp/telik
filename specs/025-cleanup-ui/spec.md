# Feature Specification: Cleanup of the UI code

**Feature Branch**: `andrewkomkov/cleanup-ui`

**Created**: 2026-12-02

**Status**: Code done. Unit tests, release build and lint pass (`build.sh verify`). The TV checks are open (tasks.md T040
to T042).

**Input**: The owner on 2026-12-02: "go over the whole app, simplify the code, remove dead parts and parts that waste
work. The behavior must stay the same." This spec covers the folder `ui/` and its tests.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - The app does the same as before (Priority: P1)

The viewer sees no change. The screens, the texts, the settings and the keys of the remote work as before.

**Why this priority**: The cleanup must not change behavior.

**Independent Test**: Open the Telik settings, a guide, the speakers page and an audio cast on the TV. Compare with the
last release.

**Acceptance Scenarios**:

1. **Given** the new build, **When** the viewer opens each settings page, **Then** the rows and the texts are the same.
2. **Given** an audio cast, **When** the now-playing screen shows, **Then** the clock, the cover and the backdrop are
   the same.

### User Story 2 - Less code and less work (Priority: P2)

The folder `ui/` has no dead code, fewer copies of the same logic and less work in draw and recomposition.

**Independent Test**: `git diff --stat origin/main` shows fewer lines. `build.sh verify` passes.

## Requirements *(mandatory)*

- **FR-001**: No change of behavior: UI text, settings keys, log tags, public intents and the MCP tool schema stay the
  same.
- **FR-002**: Remove functions, parameters, classes and string resources in the area that nothing uses.
- **FR-003**: Merge two copies of the same logic only when the result is shorter and clearer.
- **FR-004**: Remove repeated allocations in draw code and wide recompositions that a lambda read can avoid.

## Success Criteria *(mandatory)*

- **SC-001**: `build.sh verify` exits with 0.
- **SC-002**: The diff removes more lines than it adds in `app/src/main`.

## Assumptions

- Dead strings of other areas (launcher, runtime) stay. The cleanup of those areas removes them.
