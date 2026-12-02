# Tasks: Battery of headphones connected to the TV

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Phase 1: The pure logic

- [ ] T001 [US1] Keep the connected devices in `Values`. A level outside 0 to 100 removes the device (plan D3).
  `battery/BatteryRules.kt`
- [ ] T002 [US2] Merge a connected device and a BLE value of the same family into one pill (plan D3).
  `battery/BatteryRules.kt`
- [ ] T003 Add unit tests: a level, -1, disconnect, the merge with left and right, the merge with AirPods Max, and
  other headphones. `battery/BatteryRulesTest.kt` in `app/src/test`

## Phase 2: The Android part

- [ ] T010 [US1] Listen to the battery broadcast and the disconnects. Read the connected devices through the A2DP and
  HEADSET proxies (plan D1). `battery/HeadsetBattery.kt`, `battery/BatteryStore.kt`
- [ ] T011 [US1] Start and stop with the Home screen when the battery switch is on (plan D2).
  `launcher/LauncherActivity.kt`
- [ ] T020 Change the description of the battery switch in three languages. Add the changelog lines (English and
  Russian) and the README lines.
- [ ] T021 Unit tests, release build and lint pass (`build.sh verify`).

## Phase 3: Checks on the TV

- [ ] T040 [US1] Check on the TV: connect AirPods Max to the TV, the pill shows the same level as the iPhone battery
  widget.
- [ ] T041 [US1] Check on the TV: disconnect the AirPods Max. The pill goes away in 5 seconds or less.
- [ ] T042 [US2] Check on the TV: connect AirPods Pro 3 to the TV and open the case. Only one pill shows.
- [ ] T043 Check on the TV: the log line `BatteryHeadset:` holds only numbers. It shows no name and no address.
