# Tasks: Quality gate, fixes of defects and test coverage

## Analysis

- [x] T001 Run detekt, Android Lint, clippy, clang-tidy and jscpd. Read all code of the repository (FR-001).
- [x] T002 Run SonarQube Community on the local computer (FR-007).
- [x] T003 Record the findings with their state in `research.md` (FR-002).

## US1: a device on the network cannot stop Telik

- [x] T010 Limits and tests of the Remote protocol in `remote/crates/atv-core/`.
- [x] T011 HomeKit pairing, limits and `HapServerTest.kt`.
- [x] T012 `SocketServer`, `DeadlineInput`, the Shortcuts server and the MCP server, with `SocketServerTest.kt`.
- [x] T013 OAuth registration, the origin of a request and the cloud tunnel, with tests.
- [x] T014 Pairing order in `telik_hk.c`, size checks in `telik_params.h`, UxPlay patch 0005, host tests.
- [x] T015 Launcher storage, crash guard, OK key, Home button, YouTube refresh.
- [x] T016 Notifications, playback clock, log, foreground start, screensaver, DMAP and DACP.
- [x] T017 HomePod sender: status line, resampler, reader threads, notification.

## US2: the gate

- [x] T020 detekt with a config and a baseline. A probe with an empty `catch` failed the task.
- [x] T021 Lint baseline, warnings are errors.
- [x] T022 clippy without warnings.
- [x] T023 Limits of the coverage: Kotlin 18%, Rust 62%. A limit of 40% failed the task.
- [x] T024 The checks are in `.github/workflows/build.yml`.
- [ ] T025 The workflow is green on GitHub. The first run found a memory leak in the hash code of `pair_ap`. A patch fixes it.

## US3: large files

- [x] T030 Divide `HomeScreen.kt`, `TvScreens.kt` and `MainScreen.kt`.
- [ ] T031 Divide `AirPlayService.kt` and `RaopSender.kt`. This needs checks with a TV and a HomePod.

## Documents

- [x] T040 `docs/ARCHITECTURE.md`, `THIRD_PARTY_NOTICES.md`, tasks of spec 032, changelog 26 in English and Russian.

## Checks

- [x] T050 Unit tests, release build and lint pass on the final code.
- [ ] T051 TV: Home opens, focus moves, menus open and close, settings open, the phone screens open.
- [ ] T052 TV and iPhone: pair HomeKit again, control the TV from the Home app, pair the iPhone remote.
- [ ] T053 TV: mirror an iPhone (H.264 and H.265), AirPlay video, stop during a start.
- [ ] T054 TV: an MCP agent connects, also through the tunnel. The local pages open by the IP address.
- [ ] T055 HomePod: the test tone and the sound of an app play.
