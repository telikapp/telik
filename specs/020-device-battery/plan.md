# Implementation Plan: Battery of the iPhone and the AirPods on the Home screen

**Branch**: `andrewkomkov/device-battery` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## What the feature does

The iPhone gives its charge over the Bluetooth LE link of spec 017 (the standard Battery Service). AirPods send their
charge in a public advertising frame of Apple, and Telik reads it with a short scan while the Home screen shows. One
store keeps the last values, and the Home screen shows one pill per device.

## Technical Context

- Kotlin, Android API 33 to 37, the Bluetooth LE API of the platform. No new library.
- Test: JUnit 4 for the frame parser and the rules (`ProximityPairingTest`, `BatteryRulesTest`).
- Target: the Dahua TV of the check (MediaTek, Android 14).

## Constitution Check

| Principle | Result |
|-----------|--------|
| I. Everything on the TV | Pass: no app on the iPhone. AirPods need no pair. |
| II. No protection bypass | Pass: the feature reads no video. |
| III. Privacy | Pass: the log holds the model number and the levels. It holds no address. Values stay in memory. |
| IV. Current tools | Pass: no new dependency. |
| V. Test and verify on the TV | Unit tests for the parser and the rules. The TV checks stay open in tasks.md. |
| VI. Do not disturb playback | Pass: the scan runs only while the Home screen shows. |

## Decisions

### D1. The charge of the iPhone

iOS gives the Battery Service (0x180F, Battery Level 0x2A19) to a paired accessory. After the ANCS subscriptions,
`IphoneLink` queues one read and one notify subscription through its operation queue. The calls go to
`battery/IphoneBattery.kt`, so `IphoneLink.kt` gets only three short hooks: the queue, the read callback and the
changed callback. Another branch (AMS) also edits `IphoneLink.kt`.

iOS sends a notify only when the level changes. So the iPhone pill stays while the link is up. After the link goes,
the pill stays for 10 minutes (FR-005).

### D2. The charge of the AirPods

AirPods send the Apple manufacturer data (company id 0x004C) with the message type 0x07 ("proximity pairing"). The
decoding follows OpenPods and the furiousMAC continuity notes. Offsets are from the type byte:

| Byte | Content |
|------|---------|
| 0 | Type 0x07 |
| 1 | Length (0x19 for AirPods) |
| 3, 4 | Model number, little endian. The log shows it as `0x2014` and so on. |
| 5 | Status. Bit 0x20 set: the left bud is in the low nibble of byte 6. |
| 6 | Low nibble: bud A. High nibble: bud B. |
| 7 | High nibble: charging flags (0x1 bud A, 0x2 bud B, 0x4 case). Low nibble: the case. |

A level is 0 to 10 (times 10%). 0xF and other values above 10 mean "unknown". When bit 0x20 is clear, left and
right change places. AirPods Max have one battery in the place of the left bud. Its charging flag is 0x1.

Known models:

| Model number | Name |
|--------------|------|
| 0x2002 | AirPods |
| 0x200F | AirPods 2 |
| 0x2013 | AirPods 3 |
| 0x2019, 0x201B | AirPods 4 |
| 0x200E | AirPods Pro |
| 0x2014, 0x2024 | AirPods Pro 2 |
| 0x200A, 0x201F | AirPods Max |

The ids of AirPods Pro 3 and of a new AirPods Max are not public. An unknown model shows as "AirPods" with left, right
and case, and the log gives its number. The lead adds the numbers from the TV log (T044).

### D3. The scan

The scan has a filter for the Apple company id and the type 0x07, so the radio and the app see few frames. It runs
for 8 seconds when the Home screen shows, and then for 8 seconds each 60 seconds. It stops when the Home screen goes.
Android blocks an app that starts more than 5 scans in 30 seconds, so Telik skips a window after 4 starts in 30
seconds.
The mode is "balanced": in a window of 8 seconds the "low power" mode listens for about one second only. The duty is
about 3% of the time with the Home screen open.

Telik ignores a frame with a signal below -85 dBm (AirPods of a neighbor). Telik keeps one value per model.

The permission is `BLUETOOTH_SCAN` with `neverForLocation`. Android then hides some beacon frames. The TV check T043
confirms that Android delivers the type 0x07.

### D4. The Home screen

`HomeState` gets a list of pills. `launcher/ui/BatteryPills.kt` draws them. `HomeScreen.kt` gets one line next to
the sleep pill, because another branch adds a bell pill to the same row. The pills take no focus: they only show
values. Each level of 20% or less is red.

`LauncherActivity` joins the store, the link state and a clock of 30 seconds. `BatteryRules` computes the pills.

### D5. Settings

A switch "Battery of nearby Apple devices" in the iPhone section, off by default. It asks for `BLUETOOTH_SCAN`. The
iPhone pill also needs the iPhone notifications on (the link).

## Code

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

- `battery/ProximityPairing.kt`: the frame parser. No Android code.
- `battery/BatteryRules.kt`: the store state, the age limit, the low limit and the pill parts. No Android code.
- `battery/BatteryStore.kt`: the last values as a `StateFlow`.
- `battery/IphoneBattery.kt`: the GATT operations and the values from `IphoneLink`.
- `battery/AirPodsScanner.kt`: the scan windows.
- `launcher/ui/BatteryPills.kt`, `launcher/ui/HomeScreen.kt`, `launcher/LauncherActivity.kt`.
- `ui/TvScreens.kt`, `Prefs.kt`, `AndroidManifest.xml`.
