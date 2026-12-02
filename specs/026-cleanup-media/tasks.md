# Tasks: Cleanup of the media code

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Phase 1: Dead code

- [x] T001 Remove the unused helpers `toHex`, `fromHex`, the X25519 and Ed25519 functions and the unused TLV8
  constants. `audiooutput/protocol/AirplayCrypto.kt`
- [x] T002 Remove the unused property `deviceName`. `audiooutput/protocol/RaopSender.kt`
- [x] T003 Remove the unused field `genre`. `playback/audio/TrackInfo.kt`
- [x] T004 Remove the write-only field `lastNano`. `audiooutput/protocol/AudioMasterClock.kt`

## Phase 2: Waste

- [x] T010 Remove the `onLog` parameter that no caller gives, the read timing that only fed it, the unused
  `measuredRateHz()` and `lastClockNano`. Use one `AudioTimestamp` for all reads. `audiooutput/PlaybackCapture.kt`
- [x] T011 Use one `MediaCodec.BufferInfo` for all output drains. Make `colorInfo` a local value: nothing reads the
  property. `playback/renderer/VideoRenderer.kt`
- [x] T012 Remove the attribute lookups in `_initGl`: `_render` does them again on the first frame. Merge the two
  branches of `_consumeAndDraw`. `playback/renderer/VideoPipeline.kt`
- [x] T013 Use one `DatagramPacket` for all receives. `airplay/discovery/UsbMdnsAdvertiser.kt`
- [x] T014 Merge the two copies of the lock release in `releaseSession`. Remove the second
  `@Suppress("DEPRECATION")` inside `onStartCommand`. `audiooutput/HomePodOutputService.kt`

## Phase 3: Comments

- [x] T020 Fix the comments that name `AudioCapture` (the class is `PlaybackCapture`) and the UI chips of
  `LatencyMode` (no UI sets it). `audiooutput/protocol/RaopSender.kt`

## Phase 4: Build

- [x] T030 Unit tests, release build and lint pass (`build.sh verify`).

## Phase 5: Checks on the TV

- [ ] T040 Check on the TV: mirror the iPhone. The picture shows, and the fullscreen toggle keeps the picture.
- [ ] T041 Check on the TV: send the TV sound to a HomePod with capture, then with the test tone.
- [ ] T042 Check on the TV: play music over AirPlay. The title and the artist show on the Now Playing screen.
