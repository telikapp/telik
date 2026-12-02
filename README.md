<p align="center"><img src="https://telikapp.github.io/assets/mascot.svg" width="120" alt="Telik mascot"></p>

# Telik

Control Android TV with the built-in iPhone Apple TV Remote. Telik runs on the TV: no Apple TV box,
Homebridge, server or iPhone app.

[Website](https://telikapp.github.io/) · [Русский](README.ru.md) ·
[Download](https://github.com/telikapp/telik/releases/latest)

![Telik home screen](https://telikapp.github.io/assets/og.jpg)

## Features

- The Apple TV Remote in iPhone Control Center: touch area, click, back, TV button, play and pause.
- The iPhone keyboard for standard Android text fields, including Cyrillic. Apps that draw their own
  on-screen keyboard may not respond.
- AirPlay screen mirroring and audio from iPhone, iPad and Mac.
- One Telik screen that can also be the TV Home screen: search, settings, your apps,
  and cards for Screen Mirroring, the remote, headphones, the Home app and HomePod sound with their
  state. Hold OK on an app to move or hide it. Telik does not become the Home screen until you
  choose it.
- A sleep timer next to the clock: 30, 60 or 90 minutes. One minute before the end, a warning shows over the video,
  and OK adds 30 minutes.
- The Telik settings have a "Home screen" page: make Telik the Home screen, the glass effect, and a way back
  to the previous Home screen.
- iPhone notifications at the top right over any app, through Bluetooth like an Apple Watch. Nothing to
  install on the iPhone. Calls can be answered with OK and declined with Back.
- The battery of the iPhone and of AirPods near the TV in the Home screen top bar. A low charge shows in red.
- The battery of headphones connected to the TV over Bluetooth, for example AirPods Max.
  Off by default.
- The iPhone track on the Home screen when the TV plays nothing, with play, pause and next. Find iPhone plays
  the last track of the iPhone at full volume.
- A TV tile in Apple Home with power, volume and app inputs.
- Experimental TV audio output to a HomePod.
- A Headphones button on the home screen connects and disconnects AirPods. An optional setting connects them when the TV turns on. Needs network debugging on the TV.
- Optional control by AI agents such as Claude Code over MCP in the local network, with a token. Off by default.
  With a Cloudflare tunnel, Claude on the phone and on claude.ai connects too, after an OK on the TV.
  See [docs/MCP.md](docs/MCP.md).
- No root. After setup, only the Headphones button and the `debug` tool of agents use a local ADB connection. Services start after the TV boots.

## Limits

- Protected video such as Apple TV+ and Netflix is not available over AirPlay. Telik does not
  decrypt DRM. Use those apps on the TV.
- Screen mirroring and its sound use AirPlay 2 pairing and encryption. Multi-room audio is not available,
  because PTP needs ports 319 and 320, and an app without root cannot open them.
- AirPlay needs no code. Any device on your network can mirror to the TV.
- Senders that support only legacy AirPlay pairing cannot connect.
- Siri itself does not run on the TV. The side button starts Android voice search.
- Waking the TV from the iPhone needs a TV that keeps networking on in standby.
- An Android app cannot be made a system app without root, so it can be uninstalled.

Tested on a 32-bit Dahua 4K TV with Android 14 and an iPhone on iOS 27.2. Reports about other TVs
are welcome.

## Install

1. Install Telik on an Android TV 13+ device. Use one of these ways:
   - Open the direct link on the TV, for example in the Downloader app:
     `https://github.com/telikapp/telik/releases/latest/download/telik-armv7.apk`
   - Download `telik-*-armv7.apk` from [Releases](https://github.com/telikapp/telik/releases/latest).
   - Add Telik to [Obtainium](https://github.com/ImranR98/Obtainium). It installs the updates from Releases.

     [<img src="https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png" alt="Get it on Obtainium" height="54">](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/telikapp/telik)
2. Open Telik and allow accessibility access. It presses remote buttons and receives keyboard text.
3. On iPhone, open Control Center, tap the remote icon, choose Telik and enter the code from the TV.
4. For Apple Home, open **Home app** in Telik and scan the QR code.

Optional ADB commands for TVs that drop off the network in standby or refuse to wake:

```sh
adb shell pm grant dev.telik.tv android.permission.WRITE_SECURE_SETTINGS
adb shell appops set dev.telik.tv TURN_SCREEN_ON allow
adb shell dumpsys deviceidle whitelist +dev.telik.tv
```

The first command allows Telik to turn off `low_power_standby_enabled`, which can use more power in
standby.

To keep wireless debugging on after Wi-Fi drops and reboots, run the command below. Anyone on your network can then try to pair with the TV, so leave it off if you do not need it.

```sh
adb shell settings put global telik_keep_wireless_debugging 1
```

## Build

| Tool | Version |
| --- | --- |
| JDK | 21 |
| Rust | 1.98.0, target `armv7-linux-androideabi` |
| Android SDK platform | 37.0 |
| Android NDK | 27.0.12077973 |
| CMake | 3.22.1 |

```sh
git clone --recurse-submodules https://github.com/telikapp/telik.git
cd telik
rustup target add armv7-linux-androideabi
scripts/build-remote.sh
./gradlew :app:testDebugUnitTest :app:assembleRelease
```

Build from a path without spaces: the native dependencies do not support them.

## Credits and license

GPL-3.0. Telik is a fork of
[Android TV AirPlay Hub](https://github.com/henry753951/android-tv-airplay-hub) and builds on
[atv-core](https://github.com/corvofeng/atv-core), [UxPlay](https://github.com/FDH2/UxPlay) and the
protocol research in [pyatv](https://github.com/postlund/pyatv). See
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Telik is not affiliated with or endorsed by Apple or Google. Apple TV, AirPlay, HomePod, HomeKit,
iPhone and Siri are trademarks of Apple Inc. Android TV is a trademark of Google LLC.
