# Tasks: Battery of the iPhone and the AirPods on the Home screen

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Phase 1: The pure logic

- [x] T001 [US2] Add the frame parser (plan D2). It reads the model, the three levels, the flags and the primary bud.
  `battery/ProximityPairing.kt`
- [x] T002 [US2] Add unit tests on sample frames: normal and flipped buds, unknown levels, charging, AirPods Max, an
  unknown model, a short frame and another type. `battery/ProximityPairingTest.kt` in `app/src/test`
- [x] T003 [US1] Add the rules: the age limit, the link state, the low limit and the pill parts (plan D1, D4).
  `battery/BatteryRules.kt`
- [x] T004 [US1] Add unit tests for the rules. `battery/BatteryRulesTest.kt` in `app/src/test`

## Phase 2: The Android part

- [x] T010 [US1] Read and follow the Battery Level of the iPhone after the ANCS subscriptions (plan D1).
  `battery/IphoneBattery.kt`, `ancs/IphoneLink.kt`
- [x] T011 [US2] Add the scan windows (plan D3): 8 seconds at start, then 8 seconds each 60 seconds. The scan runs
  only while the Home screen shows. `battery/AirPodsScanner.kt`, `AndroidManifest.xml`
- [x] T012 [US1] Add the pills next to the sleep pill (plan D4). `launcher/ui/BatteryPills.kt`,
  `launcher/ui/HomeScreen.kt`, `launcher/LauncherActivity.kt`
- [x] T013 [US1] Add the switch, off by default, that asks for `BLUETOOTH_SCAN` (plan D5). `Prefs.kt`, `ui/TvScreens.kt`
- [x] T020 Add the strings in three languages, the changelog (English and Russian) and the README lines.
- [x] T021 Unit tests, release build and lint pass (`build.sh verify`).

## Phase 3: Checks on the TV

- [ ] T040 [US1] (2026-12-02: the pill showed "iPhone 28%", and Battery Level gave 28. The owner compares it with the iPhone.) Check on the TV: with the iPhone linked, the iPhone pill shows the same number as the iPhone.
- [ ] T041 [US1] Check on the TV: a change of the iPhone charge shows in 1 minute or less. At 20% or less it is red.
- [ ] T042 [US1] Check on the TV: after the link goes, the iPhone pill goes away in 10 minutes.
- [ ] T043 [US2] (2026-12-02: the pill "AirPods L 20 R 40" with the charge mark showed in 20 s, L 20 in red. The case value was not in the frame.) Check on the TV: open the case of AirPods Pro 3. A pill with left, right and case shows in 10 seconds
  or less. The values match the iPhone. Put only the left bud in the case: the charging mark shows at L, not at R.
- [x] T044 [US2] Check on the TV: the log line `BatteryScan: model=0x....` gives the numbers of AirPods Pro 3 and
  AirPods Max. Add them to the table in `battery/ProximityPairing.kt`. 2026-12-02: 0x99A2 came from an encrypted short frame (see T050). The full frame of AirPods Pro 3 has 0x2027. The Max sent only short frames.
- [ ] T045 [US2] Check on the TV: AirPods Max show one number.
- [ ] T046 Check on the TV: open an app over the Home screen. Then `dumpsys bluetooth_manager` shows no scan of
  Telik. The switch off removes the AirPods pills.

## Fixes after the TV check (2026-12-02)

- [x] T050 Read only the full proximity frame (length 0x19, prefix 0x01) in `battery/ProximityPairing.kt`. The short frame (length 0x11, prefix 0x06) is encrypted and gave random pills. Add the model 0x2027 of AirPods Pro 3. Tests in `ProximityPairingTest.kt` use frames caught on the TV.
- [x] T051 The iPhone pill shows no charging mark: the Battery Service gives only the level (owner: no guess from a rising level), in `battery/BatteryRules.kt`.
- [ ] T052 Check on the TV: AirPods Max off the stand send a full frame, or only the encrypted short frame.
