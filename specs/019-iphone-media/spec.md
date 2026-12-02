# Feature Specification: iPhone media on the TV and Find iPhone

**Feature Branch**: `andrewkomkov/iphone-media`

**Created**: 2026-12-02

**Status**: Code done. Unit tests, release build and lint pass (`build.sh verify`). The TV checks in tasks.md are open.

**Input**: The lead on 2026-12-02: read the Apple Media Service (AMS) over the Bluetooth LE link of spec 017. Show what
plays on the iPhone on the Home screen, with play, pause and next. Add a "Find iPhone" button.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - See what plays on the iPhone (Priority: P1)

The iPhone plays music or a podcast. The TV plays nothing. The Now Playing card of the Home screen shows the iPhone
track. It shows the app of the player, the title, the artist and the state.

**Why this priority**: The link to the iPhone is already there for notifications. The card is the first use of the
media data.

**Independent Test**: Pair the iPhone (spec 017), play a song in Apple Music, and open the Home screen of Telik.

**Acceptance Scenarios**:

1. **Given** the iPhone plays and the TV plays nothing, **When** the Home screen opens, **Then** the card shows the
   iPhone app, the title and the artist.
2. **Given** the card shows the iPhone track, **When** the track changes on the iPhone, **Then** the card shows the
   new title in 2 seconds or less.
3. **Given** the TV plays a video, **When** the iPhone also plays, **Then** the card shows the media of the TV.
4. **Given** the iPhone pauses, **When** the Home screen shows, **Then** the card shows the paused state.

---

### User Story 2 - Control the iPhone player from the remote (Priority: P1)

On the card of the iPhone track, Play or Pause and Next work on the iPhone.

**Why this priority**: A card without control gives little value.

**Independent Test**: Select Pause on the card. The iPhone stops. Select Next. The iPhone plays the next track.

**Acceptance Scenarios**:

1. **Given** the iPhone plays, **When** the user selects Pause, **Then** the iPhone pauses.
2. **Given** the iPhone player supports Next, **When** the user selects Next, **Then** the iPhone plays the next track.
3. **Given** the iPhone player has no Next command, **When** the card shows, **Then** the Next button is hidden.

---

### User Story 3 - Find the iPhone (Priority: P2)

The owner cannot find the iPhone in the room. "Find iPhone" in the Telik settings makes the iPhone play loud. The
Home card of the iPhone media has the same button.

**Why this priority**: Useful, but it has a limit (see below).

**Independent Test**: Put the iPhone under a cushion. Select "Find iPhone" in the Telik settings.

**Acceptance Scenarios**:

1. **Given** the iPhone is connected and its media app has a last track, **When** the user selects "Find iPhone",
   **Then** the iPhone turns the media volume up and plays.
2. **Given** the iPhone is not connected, **When** the settings show, **Then** "Find iPhone" says that the iPhone is
   not connected and sends nothing.

**Limit**: AMS can control only the media player of the iPhone. "Find iPhone" is not the sound of the Find My app.
It needs a media app with a last track. A silent mode switch does not stop media, but a track that is paused at
volume 0 by another app can stay silent. The volume of the iPhone stays high after the search.

### Edge Cases

- The iPhone has no media app open: the player name is empty, and the card shows the media of the TV or nothing.
- A title is longer than the packet: the update has the flag Truncated, and Telik reads the full value.
- The link goes away: the iPhone card goes away at once.
- The feature of spec 017 is off: there is no link, so there is no iPhone card and no Find iPhone.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: Telik MUST read the player name, the playback state, the title, the artist and the album of the iPhone
  over the link of spec 017.
- **FR-002**: The Home screen MUST show the iPhone track in the Now Playing card when the TV plays nothing.
- **FR-003**: Play, Pause and Next on the card MUST control the iPhone. Next MUST show only when the iPhone supports it.
- **FR-004**: The settings MUST have "Find iPhone": volume up 16 times, then play. The Home card of the iPhone media
  MUST have the same button.
- **FR-005**: The log MUST hold only numbers and ids, never a title, an artist or a player name.
- **FR-006**: The feature MUST need no new switch: it works while the iPhone notifications of spec 017 are on.

### Key Entities

- **iPhone media**: the player name, the state (playing or paused), the title, the artist, the album, the duration,
  and the commands that the iPhone supports now.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A track change on the iPhone shows on the Home screen in 2 seconds or less, in 9 of 10 tries.
- **SC-002**: Pause on the card stops the iPhone in 1 second or less.
- **SC-003**: "Find iPhone" makes the iPhone audible from 5 m away when Music has a last track.

## Assumptions

- The iPhone gives AMS on the same encrypted link as ANCS. iOS shows AMS to a paired accessory.
- The Apple Watch keeps its own control of the iPhone player. AMS allows more than one client.
- AMS gives no artwork. The card shows no art for the iPhone.
