# Implementation Plan: Tile pictures match their labels

**Spec**: [spec.md](spec.md)

## Causes

1. `rememberArt` uses `produceState`, which keeps its value when its key changes. It loads the art only when the value
   is null. The tiles of a row have no keys, so a new order gives a tile another app: the label changes and the art
   stays. The backdrop color has the same error. `PosterCache` already guards against it.
2. A tile sends `FocusInfo` only when it gets the focus. When its content changes later, the title area and the
   backdrop keep the old content.
3. `BannerCache` uses only the package name as its key. After an update, it gives the old art until the process ends.

## Changes

1. Add `rememberLoaded`: each key has its own state, and only the load for that key writes to it. Use it in `rememberArt`.
2. Add `ReportChange`: it sends the content of a tile again when the content changes while the tile has the focus.
   Use it for app, program and install tiles. The tiles stay without keys, so the focus keeps its place (FR-002).
3. Add `ArtKey` (package, activity, update time). Use it for the cache, the tiles and the backdrop.
4. Run the composable functions in JVM tests with the Compose runtime and an applier without nodes.
   This needs no new dependency and no TV (principles IV and V).
5. Add the fix to the changelog of the next release, not here: this pull request does not prepare a release.
