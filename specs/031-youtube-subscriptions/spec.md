# Feature Specification: YouTube shelf from the owner's subscriptions

**Feature Branch**: `andrewkomkov/catshark`
**Created**: 2026-12-07
**Status**: Done, checked on the TV
**Input**: Owner, 2026-12-07: "на плитке YouTube фоном показывают странные картинки, каких-то сербских людей, бери из моих
подписок".

## Cause

The backdrop of a focused app tile is its Top Shelf (005 T058): the preview programs of the app channels in the TV
Provider. On the test TV the YouTube app (5.30.304) gives three channels: "Рекомендовано вам", "В тренде" and
"YouTube Music". Their programs are regional picks (Serbian series and music), not picks of the owner's account. All
three channels are not browsable, so the `channelShown` order does not remove them. The personal Watch Next items of
YouTube are not used, because `AppPreviews.withWatchNext` adds Watch Next only to apps with no preview programs. The
TV Provider has no subscriptions of YouTube.

## User Scenarios and Testing

### User Story 1 - No regional picks on the YouTube tile (Priority: P1)

The shelf of the YouTube tile never shows the preview channels of the YouTube app. With no subscription list, it shows
the owner's Watch Next items of YouTube.

**Independent Test**: Focus the YouTube tile with an empty list. The backdrop shows videos from "Continue watching" of
YouTube, not "Selo gori, a baba se češlja".

### User Story 2 - New videos of the subscriptions (Priority: P1)

The owner (or an agent) gives the list of subscribed channels once. Telik reads the public feed of each channel and
the YouTube shelf shows the newest videos of these channels.

**Independent Test**: Set the list to two channels with the `youtube_subscriptions` tool. After the refresh, the
backdrop of the YouTube tile shows the newest videos of the two channels.

## Requirements

- **FR-001**: The shelf of a YouTube package (`com.google.android.youtube.tv`, `com.google.android.youtube.googletv`)
  takes no preview programs of the TV Provider.
- **FR-002**: With subscription videos, the YouTube shelf shows them, newest first, at most 8, at most 2 of one
  channel. Without them, it shows the Watch Next items of YouTube, as for apps with no channels.
- **FR-003**: The list holds channel ids (`UC` and 22 characters) and handles (`@name`). Input lines can be a channel id,
  a channel link (`/channel/UC…`, `/@name`), a handle, or a row of `subscriptions.csv` from Google Takeout. Other lines
  are skipped. At most 200 channels.
- **FR-004**: Telik reads `https://www.youtube.com/feeds/videos.xml?channel_id=<id>` for each channel. No account, no
  API key. A handle is resolved to its id once from the channel page, and the id is kept.
- **FR-005**: The feeds refresh when Home opens, at most once every 3 hours, and at once after the list changes. A feed
  that fails keeps its last videos. Shorts are skipped: their art is vertical.
- **FR-006**: The MCP tool `youtube_subscriptions` reads, sets, adds and removes channels, and shows how many videos
  the last refresh found.
- **FR-007**: The local page `/youtube` of the agent server shows the list in one text field and saves it. It is not
  served through the tunnel. A save must come from the same origin.
- **FR-008**: The log has counts and HTTP status only, no channel names or video titles (005 FR-012).

## Success Criteria

- **SC-001**: With an empty list, the YouTube backdrop shows only Watch Next videos of the owner.
- **SC-002**: With a list, the YouTube backdrop shows videos of the listed channels only.
