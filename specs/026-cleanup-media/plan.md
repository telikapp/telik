# Implementation Plan: Cleanup of the media code

**Branch**: `andrewkomkov/cleanup-media` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## Approach

1. Find the names that each file declares. Search `app/src` (main, test, res) for each name. A name with no use
   outside its declaration is dead.
2. Read each file for duplicated code, work without a reader and allocations in hot loops.
3. Make small changes only. Leave a thing that is maybe in use.

## Constitution Check

| Principle | Result |
|-----------|--------|
| I. Everything on the TV | Pass: no new part. |
| II. No protection bypass | Pass: no change of the video path. |
| III. Privacy | Pass: no new log. |
| IV. Current tools | Pass: no new dependency. |
| V. Test and verify on the TV | The unit tests stay. The TV checks stay open in tasks.md. |
| VI. Do not disturb playback | Pass: the playback logic does not change. |

## Decisions

### D1. The logs of `RaopSender` stay

`RaopSender` sends about 60 log lines to `Listener.onLog`, and the only listener ignores them. Removal touches many
lines of code that came from AirBridge, and some counters feed only these logs. This is not a small change, so it
stays. A later change can remove it.

### D2. The tuning fields of `RaopSender` stay

`latencyMode`, `robustMode` and `alacOn` have no writer outside the class. They are tuning points of the ported code.
They stay.
