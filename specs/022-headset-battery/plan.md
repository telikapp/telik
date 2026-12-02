# Implementation Plan: Battery of headphones connected to the TV

**Branch**: `andrewkomkov/headset-battery` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## What the feature does

Headphones that are connected over Bluetooth classic send their level to Android (HFP, the Apple accessory
indicator). Android keeps the level per device and sends a broadcast when it changes. Telik listens to this broadcast
while the Home screen shows. The values go into the store of spec 020, and the Home screen shows one more pill.

## Technical Context

- Kotlin, Android API 33 to 37, the Bluetooth API of the platform. No new library.
- Test: JUnit 4 for the rules (`BatteryRulesTest`).
- Target: the Dahua TV of the check (MediaTek, Android 14).

## Constitution Check

| Principle | Result |
|-----------|--------|
| I. Everything on the TV | Pass: the level comes from the TV. |
| II. No protection bypass | Pass: the feature reads no video. |
| III. Privacy | Pass: the log holds the level and the device class. It holds no name and no address. |
| IV. Current tools | Pass: no new dependency. |
| V. Test and verify on the TV | Unit tests for the rules. The TV checks stay open in tasks.md. |
| VI. Do not disturb playback | Pass: Telik only listens. It does not connect and does not scan. |

## Decisions

### D1. The source of the level

- The broadcast `android.bluetooth.device.action.BATTERY_LEVEL_CHANGED` with the extra
  `android.bluetooth.device.extra.BATTERY_LEVEL` (int, 0 to 100, -1 is unknown) and `BluetoothDevice.EXTRA_DEVICE`.
- A first read when the Home screen shows: the A2DP and HEADSET profile proxies list the connected devices. Telik
  calls the hidden `BluetoothDevice.getBatteryLevel()` through reflection for each. A failure skips the first read.
- `ACTION_ACL_DISCONNECTED` and a profile change to "disconnected" remove the device.
- The receiver is exported, as in `headphones/HeadphonesController.kt`: the Bluetooth app is not the system uid.

### D2. Where it starts

`LauncherActivity.onStart` starts `battery/HeadsetBattery.kt` next to `AirPodsScanner`, when the battery switch is on.
`onStop` stops it. At the start Telik clears the old values, so a device that went away while the Home screen was
hidden does not stay. `HomeScreen.kt` does not change.

### D3. One pill for one product

The rules in `BatteryRules` match a connected device and a fresh BLE value by the family in the name:
"AirPods Max", "AirPods Pro" or "AirPods". A renamed device keeps the family in the name in most cases. When they
match:

- The BLE value gives left or right: the BLE pill shows. The connected device has no pill.
- Else (AirPods Max, or only the case): the pill of the connected device shows. The BLE pill goes.

The pill of a connected device uses the alias of the device, else its name. Its icon is the buds for "AirPods" and
"AirPods Pro", else the headphones. It has no charging mark, because Android gives only the level.

## Code

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

- `battery/BatteryRules.kt`: the connected devices in `Values`, the merge rule (D3).
- `battery/BatteryStore.kt`: two calls for the connected devices.
- `battery/HeadsetBattery.kt`: the receiver and the profile proxies (D1).
- `launcher/LauncherActivity.kt`: start and stop (D2).
