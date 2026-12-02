# Implementation Plan: iPhone media on the TV and Find iPhone

**Branch**: `andrewkomkov/iphone-media` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## What the feature does

Telik reads the Apple Media Service (AMS) of the iPhone over the Bluetooth LE link of spec 017. The Home screen shows
the iPhone track when the TV plays nothing. Play, Pause and Next go to the iPhone as AMS remote commands. "Find iPhone"
sends volume up 16 times and then play.

## Technical Context

- Kotlin, Android API 33 to 37, the Bluetooth LE API of the platform. No new library.
- Test: JUnit 4 for the byte formats and the rules (`AmsTest`). The link and the card are checked on the TV.
- Base: spec 017 phase 2 (`ancs/IphoneLink.kt`).

## Constitution Check

- I. Everything runs on the TV: yes. AMS is part of iOS. The iPhone gets no app.
- II. No protection bypass: Telik reads only the track names.
- III. Privacy: the title, the artist and the player name stay in memory. The log holds only ids and numbers.
- IV. Current tools: only the platform API.
- V. Test and verify on the TV: the byte formats have unit tests. The card and Find iPhone are checked on the TV.
- VI. Do not disturb playback: the TV media wins on the card. Find iPhone changes only the iPhone.

## Decisions

### D1. The same link and the same queue

AMS is on the same GATT client as ANCS. After discovery, `IphoneLink` queues the ANCS subscriptions first. Then, if
the AMS service is there, `IphoneMedia` queues its operations on the same queue:

1. Subscribe to Remote Command. The iPhone sends the list of the commands that it supports now.
2. Subscribe to Entity Update.
3. Write `[0, 0, 1, 2]` to Entity Update: Player with name, playback information and volume.
4. Write `[2, 0, 1, 2, 3]` to Entity Update: Track with artist, album, title and duration.

The AMS characteristics need encryption too. The ANCS subscription before them starts the pair, so AMS runs on an
encrypted link. The hooks in `IphoneLink` are small: a call after the ANCS subscriptions, a route of AMS changes and
reads, and a reset when the link goes away.

### D2. Long values

An Entity Update packet holds the value that fits into the MTU. The flag bit 0 says that the value is truncated. Then
`IphoneMedia` writes `[entity, attribute]` to Entity Attribute and reads it. The read gives the full value.

### D3. The data

`Ams.kt` holds the UUIDs, the commands and the parsers, with no Android code. `IphoneMedia` keeps one `Ams.Media` in a
`StateFlow`. The launcher runs in the same process as `AirPlayService`, so it reads the flow directly. An empty player
name means that no media app is active, and the flow then gives null.

### D4. The Home card

`LauncherActivity` gives the card the media of the TV first. With no TV media, it gives the iPhone media as a
`NowPlaying` with `iphone = true`. The card then shows "iPhone · <app>" in place of "Now Playing" and no art. OK on the
card opens nothing. Play or Pause sends Toggle Play Pause, and Next sends Next Track. Next shows only when the iPhone
lists it.

### D5. Find iPhone

AMS controls only the media player. Telik sends Volume Up 16 times (the iPhone has 16 volume steps), then Play. The
iPhone plays its last track at the full media volume. It is not the sound of Find My, and it needs a media app with a
last track (spec US3 limit). The button is in the iPhone section of the Telik settings. The Home card of the iPhone
media also has a "Find iPhone" button after Play or Pause and Next.

## Code

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

- `ancs/Ams.kt`: the UUIDs, the command ids, the Entity Update parser, the playback information parser, the `Media` value.
- `ancs/IphoneMedia.kt`: the AMS client on the queue of `IphoneLink`, the state flow, the commands and Find iPhone.
- `ancs/IphoneLink.kt`: the `queue` function and the small hooks of D1.
- `launcher/NowPlaying.kt`, `launcher/LauncherActivity.kt`, `launcher/ui/HomeScreen.kt`: the card (D4).
- `ui/TvScreens.kt`: the Find iPhone row (D5). `launcher/ui/HomeScreen.kt`: the Find iPhone button on the card.
