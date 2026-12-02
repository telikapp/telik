# Implementation Plan: The top bar fits with a sleep timer

**Spec**: [spec.md](spec.md)

## Cause

The pills of the top bar are in a row with `horizontalScroll`. The row gets the width that the timer pill and the clock
leave. With three inputs, the pills fit by 44 px of 1920. "30 min" makes the timer pill 129 px wider, so the row
scrolls: the focus brings the last pill into view and the first pill is cut.

## Changes

1. Add `TopBar.telikIconOnly` in `launcher/TopBar.kt`: a pure rule. Input: the width of the place, the width of the
   pills now, the form now, and the width of the label. When the label shows, hide it if the pills do not fit. When
   it is hidden, show it only if the pills with the label fit. This gives no loop (FR-003).
2. In `HomeScreen.kt`, measure the place (`onSizeChanged` before `horizontalScroll`), the pills (after it) and the
   Telik pill. Call the rule after each change.
3. Unit tests in `TopBarTest.kt` with the sizes of the TV of the check.
4. No new strings and no new dependency. The changelog of the next release gets the fix, as in spec 014.
