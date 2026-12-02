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

## Fix after the TV check (2026-12-02)

On the TV the label did not come back after the timer ended. Cause: `weight(1f)` gives the pill row a minimum width
equal to its place, and `horizontalScroll` keeps that minimum. So the measured width of the pills was never less than
the place, and the rule always saw "does not fit" for the short form. Now `wrapContentWidth(Alignment.Start)` stands
before the measure, so it gives the true width of the pills. `TopBar.Fit` keeps the sizes. It takes the widest Telik
pill as the full width, so the result does not depend on the order of the layout callbacks. A JVM test cannot measure
Compose layout here, so the TV check covers the cause. The unit tests cover `Fit`.
