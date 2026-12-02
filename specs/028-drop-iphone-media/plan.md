# Implementation Plan: Remove the iPhone media and fix the iPhone link after an update

**Branch**: `andrewkomkov/drop-iphone-media` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## Changes

- `ancs/IphoneLink.kt`: remove the calls to `IphoneMedia` and the `queue` function. After `cancelConnection` for a
  missing ANCS, post a restart (`close()` then `open()`) in 3 seconds while the status is `NO_ANCS`.
- `launcher/NowPlaying.kt`: remove `iphoneApp` and `pick`. `LauncherActivity.kt` takes only the TV media.
- `launcher/ui/HomeScreen.kt`: remove the Find iPhone button of the card. `ShelfContent.topBar` puts the focus title
  first while the top bar has the focus.
- `ui/TvScreens.kt`: remove the Find iPhone item.
- `specs/019-iphone-media/spec.md`: status Withdrawn.

## Constitution Check

The change removes a Bluetooth service client. Permissions, network use and log content stay the same.
