# Implementation Plan: tvOS look of the Home screen controls

**Branch**: `andrewkomkov/tvos-look` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## Summary

One new composable `Control` in `launcher/ui/HomeScreen.kt` wraps `FocusTile`. It keeps the key and long-press logic of
`FocusTile` and adds the focus colors: a platter of white at 14 percent without focus, white in focus, with the
content color passed to the content. `Pill`, `ActionButton` (and so `MenuButton`) use it. `glassPanel` in `Glass.kt`
loses its border.

## Decisions

- D1: The content color changes on focus, so a control recomposes on focus. This is a small part of the screen. The app
  tiles keep the draw-only focus of FR-018 of the launcher spec.
- D2: The capsule shape of a control also clips the focus highlight of `FocusTile`. The shadow stays off.
- D3: Now Playing: round icon controls of 52 dp (PlayArrow or Pause, SkipNext). Find iPhone is a capsule with an icon.
- D4: The notification list panel floats 24 dp from the edges with a corner of 28 dp. Its cards use `Control`.

## Constitution Check

Privacy, disk and build rules hold. No new permission and no new network use.
