# Tasks: Sleep timer

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Phase 1: The timer (US1, US3) - pull request 1

- [x] T001 [US1] Add the pure rules: choices, start, extend, cancel, end, retry, standby, save and restore. `sleep/SleepTimer.kt`
- [x] T002 [US1] Add unit tests: start, extend, cancel, end, retry, manual standby, restart of the TV, restart of Telik. `sleep/SleepTimerTest.kt` in `app/src/test`
- [x] T003 [US1] Add the Android part: clock, handler, storage, standby action, `ACTION_SCREEN_OFF`. `sleep/SleepTimerHost.kt`
- [x] T004 [US3] Restore the timer when the accessibility service connects. `remote/input/RemoteAccessibilityService.kt`
- [x] T005 [US1] Add the pill with the minutes, and the message when accessibility access is off. `launcher/LauncherActivity.kt`, `launcher/ui/HomeScreen.kt`

## Phase 2: The warning (US2) - pull request 1

- [x] T010 [US2] Add the warning window with the countdown, OK and Back. `sleep/SleepWarning.kt`

## Phase 3: Finish pull request 1

- [x] T020 Add the strings in three languages, the changelog (English and Russian) and the README lines.
- [x] T021 Unit tests, release build and lint pass on the Mac.
- [ ] T022 Merge `origin/main` after the Recent row fix (spec 014) is in it. Run T021 again.

## Phase 4: Agents (US4) - pull request 2

- [ ] T030 [US4] Move `power` to a tool with no Android code and add `timer` and `cancel_timer`. `mcp/PowerTool.kt`, `mcp/TvTools.kt`
- [ ] T031 [US4] Add unit tests: set, read, cancel, wrong values, TV in standby, no access, and 401 with no change of the timer. `mcp/PowerToolTest.kt` in `app/src/test`
- [ ] T032 [US4] Update `docs/MCP.md` and the changelog.
- [ ] T033 Unit tests, release build and lint pass on the Mac.

## Phase 5: Checks on the TV (open: the owner watches a series)

- [ ] T040 [US1] The pill: position, focus from the other pills and from the tiles, 30, 60, 90, off, and the minutes.
- [ ] T041 [US1] The TV goes to standby at the end with a video in YouTube, KinoPub, Apple TV and an HDMI input.
- [ ] T042 [US2] The warning shows over the same apps and over the screensaver. The video continues for the full minute.
- [ ] T043 [US2] OK adds 30 minutes and the video app does not get it. Back closes the warning. Play/pause and volume still work.
- [ ] T044 [US3] Standby with the remote, Apple Home and the `power` tool clears the timer. A restart of the TV clears it.
- [ ] T045 [US3] A forced crash of Telik or an update during a timer keeps it.
- [ ] T046 [US4] An agent sets, reads and cancels the timer, locally and through claude.ai. The Home screen shows the same.
