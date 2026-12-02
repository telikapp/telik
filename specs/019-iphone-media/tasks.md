# Tasks: iPhone media on the TV and Find iPhone

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Phase 1: The AMS client (US1, US2)

- [x] T001 [US1] Add the AMS byte formats: UUIDs, commands, the Entity Update parser, the playback information parser and
  the `Media` value. `ancs/Ams.kt`
- [x] T002 [US1] Add unit tests for the formats and the update of `Media`. `ancs/AmsTest.kt` in `app/src/test`
- [x] T003 [US1] Add the AMS client: subscriptions, the reads of truncated values, the state flow, the commands.
  `ancs/IphoneMedia.kt`
- [x] T004 [US1] Add the hooks in `ancs/IphoneLink.kt` (plan D1).

## Phase 2: The Home card (US1, US2)

- [x] T010 [US1] Show the iPhone track in the Now Playing card when the TV plays nothing (plan D4).
  `launcher/NowPlaying.kt`, `launcher/LauncherActivity.kt`, `launcher/ui/HomeScreen.kt`
- [x] T011 [US2] Play or Pause and Next on the card go to the iPhone.

## Phase 3: Find iPhone (US3)

- [x] T020 [US3] Add "Find iPhone" to the iPhone section of the Telik settings (plan D5). `ui/TvScreens.kt`
- [x] T021 [US3] Add the "Find iPhone" button to the Home card of the iPhone media. `launcher/ui/HomeScreen.kt`

## Phase 4: Finish

- [x] T030 Add the strings in three languages, the changelog (English and Russian) and the README lines.
- [x] T031 Unit tests, release build and lint pass (`build.sh verify`, exit 0).

## TV checks (the lead)

- [ ] T040 [US1] Check on the TV: play a song in Apple Music on the iPhone, with nothing on the TV. The Home card
  shows "iPhone · Music", the title and the artist. `adb logcat -s IphoneMedia` shows only numbers.
- [ ] T041 [US1] Check on the TV: change the track on the iPhone 10 times. The card shows the new title in 2 seconds
  or less in 9 of 10 tries (SC-001).
- [ ] T042 [US1] Check on the TV: play a video on the TV while the iPhone plays. The card shows the TV media.
- [ ] T043 [US2] Check on the TV: Pause, Play and Next on the card control the iPhone (SC-002).
- [ ] T044 [US1] Check on the TV: a podcast with a long title shows the full title (a truncated value, plan D2).
- [ ] T045 [US3] Check on the TV: pause Music at a low volume. Select "Find iPhone" in the settings. The iPhone plays
  loud (SC-003).
- [ ] T048 [US3] Check on the TV: the Home card of the iPhone media shows "Find iPhone". OK on it turns the iPhone up
  and plays.
- [ ] T049 [US3] Check on the TV: turn the iPhone notifications off. "Find iPhone" in the settings shows "Not
  connected", and OK sends nothing.
- [ ] T046 [US1] Check on the TV: turn Bluetooth off on the iPhone. The iPhone card goes away.
- [x] T047 [US1] Check on the TV: the notifications of spec 017 still come after the AMS subscriptions. 2026-12-02: after the AMS subscriptions (9 commands, player and track updates), two iPhone notifications came.