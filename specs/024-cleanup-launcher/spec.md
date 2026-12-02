# Feature Specification: Cleanup of the launcher, battery, sleep, weather and screensaver code

**Feature Branch**: `andrewkomkov/cleanup-launcher`

**Created**: 2026-12-02

**Status**: Code done. Unit tests, release build and lint pass (`build.sh verify`). The TV check is open (tasks.md T040).

**Input**: The owner on 2026-12-02: go over the whole app, simplify the code, remove dead parts and parts that waste
work. The behavior must stay the same. This feature covers the packages `launcher`, `battery`, `sleep`, `weather` and
`screensaver`.

<!-- STE deviation: the headings and the Given, When, Then form of the spec-kit template. -->

## User Scenarios & Testing *(mandatory)*

### User Story 1 - The same app with less code (Priority: P1)

The owner uses the Home screen, the battery pills, the sleep timer, the weather and the screensaver as before. The code
behind them is shorter and has no dead parts.

**Why this priority**: This is the only request.

**Independent Test**: Run the unit tests, the release build and lint. Then use the Home screen on the TV and compare
with the last release.

**Acceptance Scenarios**:

1. **Given** the cleanup is in the build, **When** the owner uses the Home screen, **Then** each screen, text and
   action is the same as before.
2. **Given** the cleanup is in the build, **When** the unit tests run, **Then** they all pass with no change to a test
   expectation.

### Edge Cases

- A function looks dead but another package calls it: the grep goes over all of `app/src` before a removal.
- A string looks dead but a layout or the manifest uses it: the grep includes the `res` folders.
- A thing that is maybe dead stays.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The behavior MUST stay the same. UI text, settings keys, log tags, public intents and the MCP tool
  schema stay as they are.
- **FR-002**: Dead code MUST go: functions, parameters, imports and string resources with no use.
- **FR-003**: Duplicated logic MUST become one copy when the result is shorter and clearer.
- **FR-004**: A comment that describes old code MUST get a correction or go.
- **FR-005**: The change MUST touch only the five packages, their tests, and the strings that only these packages used.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: `build.sh verify` exits with 0: unit tests, release build and lint pass.
- **SC-002**: The diff against `main` removes more lines than it adds in `app/src`.

## Assumptions

- Other agents clean the other packages at the same time, so this feature does not touch their files.
