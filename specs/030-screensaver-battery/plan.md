# Implementation Plan: Battery on the screensaver

**Branch**: `andrewkomkov/screensaver-battery` | **Date**: 2026-12-07 | **Spec**: [spec.md](spec.md)

Stacked on `andrewkomkov/iphone-link-bt-restart` (spec 029): both change the changelog file 24.

## Changes

- `battery/BatteryRules.kt`: `segments()` gives the line as parts with a low flag. Unit tests in `BatteryRulesTest`.
- `screensaver/AerialDream.kt`: a `TextView` under the weather. While the screensaver runs and the setting is on, it
  collects `BatteryStore.values`, `IphoneLink.state` and a 30 s clock, as `LauncherActivity.batteries()` does.
- Strings: the setting text says "Home screen and screensaver" in three languages. Changelog in English and Russian.

## Constitution Check

No new permission and no new scan. The screensaver runs in the app process, so it reads the same memory store. The
check on the TV shows the line on the screensaver (V).
