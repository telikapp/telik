# Feature Specification: Quality gate, fixes of defects and test coverage

**Feature Branch**: `andrewkomkov/quality-gate`
**Created**: 2026-12-31
**Status**: In progress
**Input**: Owner, 2026-12-31: a traditional refactoring. Analyze 100% of the code, add a tool of the Sonar kind, add test
coverage and move the app toward a production-ready state.

<!-- STE deviation: the headings and the Given, When, Then form of the spec-kit template. -->

## User Scenarios and Testing

### User Story 1 - A device on the network cannot stop Telik (Priority: P1)

A device on the home network sends wrong or hostile data to a port of Telik. Telik closes this connection and continues
to work. The defects that the analysis finds and that a test can prove are fixed.

**Independent Test**: Each fixed defect has a unit test that fails on the old code.

**Acceptance Scenarios**:

1. **Given** the Remote receiver runs, **When** a client that is not paired sends a length that is too large, **Then**
   the receiver closes the connection and the process continues.

### User Story 2 - CI stops a decrease of quality (Priority: P1)

A pull request that adds a new static analysis finding or decreases the coverage below the limit fails in CI.

**Independent Test**: Add a new finding on a branch. The CI job fails.

### User Story 3 - The largest files are easy to change (Priority: P2)

The largest files are divided into parts with one purpose each. The behavior stays the same.

**Independent Test**: The unit tests, the release build and lint pass, and no test expectation changes.

## Requirements

- **FR-001**: The analysis MUST cover all Kotlin, Java, Rust, C and C++ code of the repository, without `third_party`.
- **FR-002**: `research.md` MUST record each confirmed finding and its state: fixed, open, or accepted with a reason.
- **FR-003**: CI MUST run detekt, Android Lint and clippy. Existing findings are in a baseline. A new finding fails CI.
- **FR-004**: CI MUST measure the coverage of Kotlin and Rust and fail below a limit. The limit is the measured value,
  rounded down. It only goes up.
- **FR-005**: Each fix of a defect MUST have a unit test, if the test can run without a TV.
- **FR-006**: Settings keys, pairing data, public intents and the MCP tool schema MUST stay compatible.
- **FR-007**: No code or data goes to an external analysis service without a decision of the owner.

## Success Criteria

- **SC-001**: No confirmed defect of the severity critical or high stays open without a recorded reason.
- **SC-002**: The coverage of Kotlin and Rust is higher than the baseline in `research.md`.
- **SC-003**: The unit tests, the release build and lint pass.

## Out of scope

- 100% coverage of the UI code. Compose screens and device behavior need a TV (constitution V).
- Code in `third_party`.
