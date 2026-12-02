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
- [x] T022 Merge `origin/main` after the Recent row fix (spec 014) is in it. Run T021 again.

## Phase 4: Agents (US4) - pull request 2

- [x] T030 [US4] Move `power` to a tool with no Android code and add `timer` and `cancel_timer`. `mcp/PowerTool.kt`, `mcp/TvTools.kt`
- [x] T031 [US4] Add unit tests: set, read, cancel, wrong values, TV in standby, no access, and 401 with no change of the timer. `mcp/PowerToolTest.kt` in `app/src/test`
- [x] T032 [US4] Update `docs/MCP.md` and the changelog.
- [x] T033 Unit tests, release build and lint pass on the Mac.

## Phase 5: Checks on the TV

Checked on 2026-12-02 with dev builds of 35cf0c3, e03785f and de4e672 (the timer code is the same in all three).
A timer of 2 minutes from the `power` tool replaced the 30 minutes of the remote in the short checks.
The checks of the screensaver, Apple Home and claude.ai ran later on 2026-12-02 with a release build of 1052359,
signed with the release key and installed over the real Telik (`dev.telik.tv`). The claude.ai connector and the Home
app talk to that package.

- [x] T040 [US1] The pill: position, focus from the other pills and from the tiles, 30, 60, 90, off, and the minutes.
  The check found that the top bar did not fit with the timer on. Spec 016 fixed it (#43, #44).
- [ ] T041 [US1] The TV goes to standby at the end with a video in YouTube, KinoPub, Apple TV and an HDMI input.
  YouTube, KinoPub and Apple TV pass: standby 0 to 1 s after the end. HDMI is open: no input had a signal. On the
  "No signal" screen of HDMI 3 the warning showed and the TV went to standby at the end. Open: HDMI with a signal.
  On 2026-12-02 all four HDMI inputs were disconnected and no CEC device was on the bus. The owner must connect a
  source.
- [ ] T042 [US2] The warning shows over the same apps and over the screensaver. The video continues for the full minute.
  YouTube, KinoPub and Apple TV pass: the session stays PLAYING and the position grows. The screensaver passes: with
  `AerialDream` running (`mWakefulness=Dreaming`), the warning window of Telik was on top with "47 s" and the OK and
  Back hint, and the TV went to standby 1 s before the end (`Going to sleep due to accessibility`). The screensaver was
  started by a short `screen_off_timeout` (15 s), then set back to 300000. Open: HDMI with a signal.
- [x] T043 [US2] OK adds 30 minutes and the video app does not get it. Back closes the warning. Play/pause and volume still work.
  YouTube, KinoPub and Apple TV. Apple TV blocks screenshots, so there the session state is the proof.
- [x] T044 [US3] Standby with the remote, Apple Home and the `power` tool clears the timer. A restart of the TV clears it.
  The power key, `power off` and a restart (boot count 7 to 8) clear it. Apple Home: with a timer of 30 minutes, the
  power button of the "Телик" accessory in the Home app on the Mac put the TV in standby, and after the wake-up the
  `power` tool read `sleep timer: off`.
- [x] T045 [US3] A forced crash of Telik or an update during a timer keeps it. `am crash` and `pm install -r`.
  Note: after a crash Android clears the preferred Home activity, so it asks for the Home app once.
- [x] T046 [US4] An agent sets, reads and cancels the timer, locally and through claude.ai. The Home screen shows the same.
  Local network passes, also 401 with no token and with a wrong token, and the timer does not change. claude.ai
  passes: a new Claude session with the claude.ai connector called `power` with `timer` 45, `status`, `cancel_timer`
  and `status`, and got `45 min left` and then `off`. The connector also read a timer of 60 minutes set over the local
  network, while the Home screen pill showed "60 мин". After the cancel the pill shows only its icon.
