# Implementation Plan: The library of all apps for agents

**Branch**: `andrewkomkov/app-library` | **Date**: 2027-01-01 | **Spec**: [spec.md](spec.md)

## Layers found on the TV (2027-01-01, Android 14)

| Layer | What it gives | Use |
|-------|---------------|-----|
| TV Provider, Watch Next | KinoPub, Apple TV, YouTube: title, episode, position, link | yes |
| TV Provider, preview rows | KinoPub, Netflix, YouTube, Prime Video: suggestions and links | yes |
| Media sessions | The title and the position of what plays now. KinoPub gives no title | yes, the journal |
| Accessibility tree | KinoPub: full text and stable view ids. Netflix, Prime Video, YouTube: no text | yes, KinoPub |
| Usage statistics | The time in each app. Needs usage access from the owner | yes |
| Engage SDK | Apple TV publishes to Google Play services only | no reader for other apps |
| App shortcuts, MediaBrowser, AppFunctions | No media app on this TV has them | no |
| TV inputs (live channels, recordings) | Empty on this TV | no |
| Search provider of KinoPub | Needs the system permission GLOBAL_SEARCH | no |

## Design

- `library/LibraryModel.kt`: the entry, the title key, the join of the layers. Pure.
- `library/KinoPubReader.kt`: the steps through the app and the parser of its screens, behind the interface
  `AppScreen`. Pure. Rows that the screen edge cuts are joined from two pages.
- `library/WatchJournal.kt`: the rules of the journal. Pure.
- `library/LibraryStore.kt`: one JSON file in `noBackupFilesDir`.
- `mcp/LibraryTool.kt`: the tools `library` and `library_sync`. Pure, behind the interface `LibrarySource`.
- `mcp/TvLibrary.kt`: the Android side of both interfaces.

## Constitution Check

No account and no login (III, FR-005). No titles in the log (III, FR-007). Nothing starts while media plays (VI,
FR-003). The logic has unit tests, and the KinoPub screens are checked on the TV (V).
