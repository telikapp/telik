# Feature Specification: Cleanup of the media code

**Feature Branch**: `andrewkomkov/cleanup-media`

**Created**: 2026-12-02

**Status**: Code done. Unit tests, release build and lint pass (`build.sh verify`). The TV checks are open (tasks.md
T040 to T042).

**Input**: The owner on 2026-12-02: "go over the whole app, simplify the code, remove dead parts and parts that waste
work. The behavior must stay the same."

**Scope**: The folders `audiooutput/`, `headphones/`, `playback/` and `airplay/` and their tests. Other agents clean the
other folders.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - The media features work as before (Priority: P1)

The owner uses AirPlay mirroring, AirPlay audio, the HomePod output and the AirPods button as before. Nothing in the
UI, the settings or the logs changes.

**Why this priority**: The cleanup has no value if it breaks a feature.

**Independent Test**: Mirror the iPhone to the TV, play music over AirPlay, send the TV sound to a HomePod.

**Acceptance Scenarios**:

1. **Given** the cleanup build, **When** the owner mirrors the iPhone, **Then** the picture shows as before.
2. **Given** the cleanup build, **When** the owner starts the HomePod output, **Then** the HomePod plays the TV sound.

## Requirements *(mandatory)*

- **FR-001**: No change of behavior. UI text, settings keys, log tags, public intents and the MCP tool schema stay
  the same.
- **FR-002**: Remove code that nothing calls: functions, fields, parameters and constants.
- **FR-003**: Remove work whose result nothing uses, and repeated allocations in per-frame or per-packet loops.
- **FR-004**: Fix comments that describe old code.

## Success Criteria *(mandatory)*

- **SC-001**: `build.sh verify` passes: unit tests, release build and lint.
- **SC-002**: The diff against `main` removes more lines than it adds.
