# Implementation Plan: YouTube shelf from the owner's subscriptions

**Branch**: `andrewkomkov/catshark` | **Date**: 2026-12-07 | **Spec**: [spec.md](spec.md)

## Research

- YouTube Data API (`subscriptions.list mine=true`) needs OAuth with the sensitive scope `youtube.readonly`. Without a
  Google verification the app shows "unverified" and, in the Testing state, the refresh token ends after 7 days. It
  also needs a client id in the app. Rejected (constitution III: no account).
- The channel feed `feeds/videos.xml?channel_id=` answers without a key and gives the video id, title, date and a
  `hqdefault.jpg` thumbnail. `PosterCache.maxRes` already gives the 1280x720 art from it. Shorts have a `/shorts/`
  link.
- A handle page `youtube.com/@name` has `<link rel="canonical" href=".../channel/UC…">`. The cookie `SOCS=CAI` skips
  the consent page.

## Changes

- `launcher/YouTubeFeed.kt`: pure `YouTubeSubs` (parse the input, parse a feed, parse a channel page, pick videos,
  merge into the shelf map) with unit tests in `YouTubeSubsTest`. `YouTubeFeed` keeps the list and the resolved ids in
  private preferences and the last videos in a cache file, and refreshes over HTTPS.
- `launcher/LauncherActivity.kt`: reads the cached videos with the listings, refreshes when stale, and builds the shelf
  with `YouTubeSubs.shelf`.
- `mcp/TvTools.kt`: the tool `youtube_subscriptions`.
- `mcp/WebRoutes.kt`, `mcp/McpServer.kt`: the page `/youtube`, local only, with an Origin check on save.
- Changelog 25 in English and Russian.

## Constitution Check

No account, no key, no new permission (INTERNET is there). The log has counts only (III). Pure logic has unit tests,
the shelf is checked on the TV (V).
