# Tasks: YouTube shelf from the owner's subscriptions

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

- [x] T001 [US1] `YouTubeSubs.shelf`: YouTube takes no preview programs; subscription videos, else Watch Next (FR-001,
  FR-002). Unit tests in `launcher/YouTubeSubsTest.kt` in `app/src/test`.
- [x] T002 [US2] `YouTubeSubs` parsers: input lines, feed, channel page, pick (FR-003 to FR-005). Unit tests.
- [x] T003 [US2] `YouTubeFeed`: storage, cache file, refresh with handle resolution (FR-004, FR-005, FR-008).
- [x] T004 [US1] [US2] `LauncherActivity`: cached videos in the shelf, refresh when stale or after a change.
- [x] T005 [US2] MCP tool `youtube_subscriptions` (FR-006).
- [x] T006 [US2] Page `/youtube`, local only, with an Origin check (FR-007). Unit tests in `WebRoutesTest`.
- [x] T007 Changelog 25 in English and Russian.
- [x] T008 Unit tests, release build and lint pass with `build.sh verify`. 2026-12-07: exit 0, 261 tests, `YouTubeSubsTest`
  8 tests, `WebRoutesTest` 5 tests.
- [x] T011 Describe the tool and the page in `docs/MCP.md`.
- [x] T009 [US1] Check on the TV with an empty list: the YouTube backdrop shows Watch Next videos only (SC-001).
  2026-12-08, test copy `dev.telik.tv.dev` with YouTube in Favorites: the backdrop showed Watch Next videos
  of the owner. No video of the regional channels showed.
- [x] T010 [US2] Check on the TV with a list: the YouTube backdrop shows videos of the listed channels (SC-002).
  2026-12-08: the page `/youtube` saved 4 channels (3 handles, 1 id). The refresh read 4 of 4 feeds and kept 16
  videos in 3 s. The backdrop showed videos of these channels. The MCP tool listed the list, refused a text with no
  channel, removed one handle, and cleared the list. Then the backdrop showed Watch Next again.
- [x] T012 Release 3.4.0: version 25, tag `v3.4.0`.
- [x] T013 Renumber the feature folder from 031 to 032: 031 is also `031-iphone-notifications-ux`.
