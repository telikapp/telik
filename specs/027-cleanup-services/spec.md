# Feature Specification: Cleanup of the services

**Feature Branch**: `andrewkomkov/cleanup-services`

**Created**: 2026-12-02

**Status**: Code done. Unit tests, release build and lint pass (`build.sh verify`). The TV check is open (tasks.md T040).

**Input**: The owner on 2026-12-02: "go over the whole app, simplify the code, remove dead parts and parts that waste
work". This branch covers the folders `ancs`, `mcp`, `remote`, `runtime`, `cloud`, `shortcuts`, `platform` and the
top-level files of the app package.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - No change of behavior (Priority: P1)

The user sees no difference. The services, the settings, the logs, the intents and the MCP tools work as before.

**Why this priority**: A cleanup that changes behavior is a defect.

**Independent Test**: The unit tests, the release build and lint pass. The lead uses the TV as usual.

**Acceptance Scenarios**:

1. **Given** the new build, **When** the user casts, uses the iPhone remote, the iPhone notifications, Shortcuts or
   the MCP server, **Then** each works as in the build before.

### Edge Cases

- A string that is not used in code: it goes from all three `values*/strings.xml` files.
- A thing that may be used by reflection or from native code stays.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The change MUST NOT change behavior, UI text, settings keys, log tags, public intents or the MCP tool
  schema.
- **FR-002**: The change MUST remove code, strings and checks with no effect.
- **FR-003**: The change MUST merge two copies of the same logic only when the result is shorter.
- **FR-004**: Each commit MUST hold one kind of change.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: `build.sh verify` exits with 0.
- **SC-002**: The diff removes more lines than it adds.

## Assumptions

- `minSdk` is 33, so checks for older API levels are dead.
