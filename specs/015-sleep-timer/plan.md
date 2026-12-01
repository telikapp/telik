# Implementation Plan: Sleep timer

**Branch**: `andrewkomkov/sleep-timer` | **Date**: 2026-12-01 | **Spec**: [spec.md](spec.md)

## Summary

One timer in the Telik process. A pure Kotlin class holds the rules. A thin Android part gives it the clock, the main
looper, the storage, the standby action and the warning window. The Home screen and the `power` tool use the same
object.

## Constitution Check

| Principle | Result |
|-----------|--------|
| I. Everything on the TV | Pass: no other device. |
| II. No protection bypass | Pass: the warning does not read the video. |
| III. Privacy | Pass: one end time and one boot number, in private storage. Logs have no user data. |
| IV. Current tools | Pass: no new dependency. |
| V. Test and verify on the TV | Unit tests for the rules. The TV checks stay open in tasks.md. |
| VI. Do not disturb playback | The warning does not pause the app. No check runs on the TV while the user watches. |

## Decisions

### D1. Where the timer runs

The accessibility service already keeps the Telik process alive, and only this service can do the standby action. So the
timer is a process object with a `Handler`, without a new service and without an exact alarm (that needs a
permission). While the screen is on, the CPU does not sleep, so the `Handler` is on time.

### D2. Standby

`RemoteAccessibilityService.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)`, as the TV tile of Apple Home and the
`power` tool. If it fails, the timer tries again each 5 seconds for one minute.

### D3. Reset and restore

- A receiver for `ACTION_SCREEN_OFF` clears the timer. It stays registered for the life of the process.
- Telik saves the end time (`SystemClock.elapsedRealtime`) and `Settings.Global.BOOT_COUNT`. It restores the timer when
  the accessibility service connects. Another boot count, an unknown boot count, an end time in the past or a TV in
  standby clears the saved timer. `elapsedRealtime` does not change when the user or the network changes the clock.

### D4. Warning window

- `TYPE_ACCESSIBILITY_OVERLAY` from the accessibility service. It needs no permission, not even the overlay access that
  Telik already has. The timer always needs this service.
- The window has the focus, so OK reaches it. A window does not pause the activity under it. A window without focus
  cannot get OK. The other way is the key filter of the accessibility service. It sees every key of every app, so it is
  a new sensitive capability, and Telik does not use it (FR-009).
- OK and Back act on the key up, and only after their key down. So the app under the window never gets half of a press.
- Android sends unused volume and media keys of any window to the system (`PhoneFallbackEventHandler`). The window does
  not consume them.

### D5. Home screen

A pill between the other pills and the weather. This part of the top bar does not scroll, so the minutes are always
visible there. On focus, the title area shows the name and the choices, as it shows the forecast for the weather. Each
OK goes to the next choice, so there is no menu.

### D6. Agents

The `power` tool gets the actions `timer` (with `minutes`) and `cancel_timer`. `status` adds the timer. `off` stays
immediate. The tool moves to `PowerTool.kt` as a function with no Android code, so the tests use the real tool behind
the real token check.

## Code

Package `io.github.henry753951.airplayremote`, in `app/src/main/kotlin/`:

- `sleep/SleepTimer.kt`: the rules (pure).
- `sleep/SleepTimerHost.kt`: the Android part and the one instance.
- `sleep/SleepWarning.kt`: the warning window.
- `launcher/LauncherActivity.kt`, `launcher/ui/HomeScreen.kt`: the state, the callback and the pill.
- `remote/input/RemoteAccessibilityService.kt`: restore after the service connects.
- `mcp/PowerTool.kt`, `mcp/TvTools.kt`: the tool (pull request 2).
- Strings in `values`, `values-ru` and `values-zh-rTW`.

Tests: `sleep/SleepTimerTest.kt`, `mcp/PowerToolTest.kt`.

## Pull requests

1. US1, US2 and US3 to `main`. It waits for the Recent row fix (spec 014). Then the branch takes `origin/main`.
2. US4, on top of 1.
