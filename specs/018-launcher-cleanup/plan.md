# Implementation Plan: A cleaner top bar of the Home screen

**Branch**: `andrewkomkov/launcher-cleanup` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## The change in short

Remove two kinds of buttons from the top bar. Move the logic of the old Home menu from `LauncherActivity` to a shared
object. A new page of the Telik settings calls that object.

## Constitution Check

| Principle | Result |
|-----------|--------|
| I. Everything on the TV | Pass: no other device. |
| II. No protection bypass | Pass: not related. |
| III. Privacy | Pass: no new data and no new logs. |
| IV. Current tools | Pass: no new dependency. |
| V. Test and verify on the TV | Unit tests for the choice of the system screen and for the rows. The TV checks stay open. |
| VI. Do not disturb playback | Pass: settings only. |

## Decisions

### D1. Shared object

`launcher/HomeRole.kt` holds `isDefault`, `requestIntent`, `restore`, `glass` and `setGlass`. The glass value stays
in the preferences `launcher_ui`, key `glass`, so the old value of the user stays. Two pure functions hold the rules.
`route` chooses the role dialog, the system Home settings or the chooser. `rows` gives the rows of the page.

### D2. Settings page

A new category `TvPage.LAUNCHER` under the Telik settings, after the power page. The page starts the request
with `rememberLauncherForActivityResult` and reads the default Home again on the result and on each resume.

### D3. Home screen

`HomeState.menuOpen`, the menu overlay and its callbacks go. The launcher reads the glass value in `onResume`.
`loadInputs`, `InputTile` and `openInput` stay for the Favorites row. The role request of the launcher goes, because
only the settings page starts it now.

## Code

Package `io.github.henry753951.airplayremote`, in `app/src/main/kotlin/`:

- `launcher/HomeRole.kt`: the shared object (new).
- `launcher/LauncherActivity.kt`, `launcher/ui/HomeScreen.kt`: remove the buttons and the menu.
- `ui/TvScreens.kt`: the page "Home screen".
- Strings in `values`, `values-ru` and `values-zh-rTW`.

Tests: `launcher/HomeRoleTest.kt`.
