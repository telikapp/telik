# Implementation Plan: Cleanup of the services

**Branch**: `andrewkomkov/cleanup-services` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## What the change does

Small, safe edits in the area of this branch. No new behavior and no new dependency.

## Constitution Check

| Principle | Result |
|-----------|--------|
| I. Everything on the TV | Pass: no change. |
| II. No protection bypass | Pass: no change. |
| III. Privacy | Pass: the log lines stay the same. |
| IV. Current tools | Pass: no new dependency. |
| V. Test and verify on the TV | The unit tests, the release build and lint run. A short TV check stays open. |
| VI. Do not disturb playback | Pass: no install on the TV. |

## Decisions

### D1. How to find dead code

A word index of `app/src` (Kotlin, Java and XML) gives the number of uses of each name that the area declares. A
name with one use is a candidate. Overrides of platform callbacks are not dead. The constant tables of the ANCS and
AMS protocols stay: they document the protocol.

### D2. Dead version checks

`minSdk` is 33. Checks for API levels O, M, S and TIRAMISU are always true or always false. They go.

### D3. Duplicates

- `LocalNetworkAddress` has the same address filter two times. It is one function.

### D4. Waste

`AirPlayService.launchMainActivity()` made a new `Handler` for each call. It uses the main handler of the service.

### D5. Left as is

- The polling loop of `MainActivity` calls `MainViewModel.updateFromService()`. A change to flows is a large rewrite
  of the view model, which is outside this area.
- The ANCS and AMS constant tables (D1).
- `ancs/IphoneLink.kt`, `ancs/IphoneMedia.kt` and `ancs/Ams.kt`. The owner removes spec 019 (iPhone media). The lead
  deletes this code in another branch, so this branch does not edit these files.
