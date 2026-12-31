# Implementation Plan: Large clock and widget tiles on the Home screen

**Branch**: `andrewkomkov/home-glance` | **Date**: 2026-12-31 | **Spec**: [spec.md](spec.md)

## Summary

Paths are in `app/src/main/kotlin/io/github/henry753951/airplayremote/launcher/ui/`.

- `HomeClock.kt` (new): the clock block. `ClockRules.kt` (new): the pure rules for the text and the night.
- `HomeWidgets.kt` and `WidgetRules.kt` (new): the weather tile, the battery tile and their pure rules.
- `HomeLiveWidgets.kt` (new): the Now Playing tile and the sleep timer tile.
- `HomeTopBar.kt`: the clock and the weather go away.
- `HomeScreen.kt`: the title area is a row of the content and the clock.
- `HomeTiles.kt`: `TileRow` gets an action for Up.
- `HomeBackdrop.kt`: a weaker glow at night.
- `BatteryPills.kt` goes away. `BatteryRules.lowest` gives the level of a ring.

## Decisions

- D1: The clock is a sibling of the content of the title area, so the cross-fade of the content does not touch it.
- D2: The clock narrows the cards, so the focus search from the right tiles misses them. The first row sends Up to the
  title area. With nothing to focus there, the normal search runs.
- D3: One `State` holds the time. Only the clock and a derived night flag read it (FR-004).
- D4: The night goes by the time, not by a sensor: the test TV reports no light sensor.
- D5: apksim on the Mac cannot run the release build: its native code is 32-bit only. The checks run on the TV.
- D6: A widget in focus shows its details in the title area also over the Now Playing card, as the top bar does.
- D7: OK on the weather or the battery does nothing, as OK on the old weather control.
- D8: The Now Playing card stays, but only while the tile or the card has the focus. It keeps "open the app" and "next".
- D9: The Now Playing tile stays 1.5 s after the media ends, because a player can have no title between two tracks.

## Constitution Check

The change adds no network use, no permission and no log line. The check on a real TV stays an open task.
