# Implementation Plan: Stable Home screen layout

**Branch**: `andrewkomkov/home-layout` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## Summary

`launcher/ui/HomeScreen.kt`: a new `RoundControl` (48 dp `Control` with an optional badge) replaces `Pill` in the top
bar. `TopBar.kt` and its label fit go away, because no control changes its width. A `FitRow` layout places the battery
entries from the start and drops the entries that are too wide. The title area uses `Crossfade` on its kind of content.
`launcher/ui/BatteryPills.kt` gives the compact entry.

## Decisions

- D1: The badge is drawn outside the control (top end), so the growth of the focused control keeps it in place.
- D2: The unread badge is red, as on iOS. The sleep badge is gray.
- D3: `TopBar.kt` and `TopBarTest.kt` go away with the label fit of spec 016.
- D4: The pure rule for the compact AirPods text goes to `BatteryRules.compact` with a unit test.

## Constitution Check

The change adds a layout only. Permissions, network use and log content stay the same.
