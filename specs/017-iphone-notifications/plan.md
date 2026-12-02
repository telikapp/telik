# Implementation Plan: iPhone notifications on the TV

**Branch**: `andrewkomkov/iphone-notifications` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

## What the feature does

The TV acts as a Bluetooth LE accessory that asks for the Apple Notification Center Service (ANCS). The iPhone pairs
from iOS Settings > Bluetooth. Telik reads each new notification over ANCS and shows it as a panel over any app.
Phase 1 is a prototype that proves the link on the TV of the check. Phase 2 makes the feature.

## Technical Context

- Kotlin, Android API 33 to 37, the Bluetooth LE API of the platform. No new library.
- Test: JUnit 4 for the byte formats (`AncsTest`). The link, the pair and the panel are checked on the TV.
- Target: the Dahua TV of the check (MediaTek, Android 14). LE advertising: 16 sets, GATT on.

## Constitution Check

- I. Everything runs on the TV: yes. ANCS is part of iOS. The iPhone gets no app.
- II. No protection bypass: this feature reads no video.
- III. Privacy: the title and the text stay in memory. The log holds only the app id and the lengths (FR-006).
- IV. Current tools: the feature uses only the platform API. It adds no dependency.
- V. Test and verify on the TV: the byte formats have unit tests. The check of the link and the panel is on the TV.
- VI. Do not disturb playback: the panel is an overlay. It takes only OK and Back, and the video continues.

## Decisions

### D1. Advertising (checked in phase 1)

A legacy packet has 31 bytes. The name of the TV and the 128-bit ANCS solicitation do not fit together. iOS lists only
a device with a name. So the name goes into the main packet and the solicitation into the scan response. TX power is
high: with the default power a Mac in the next room did not get the name. With the solicitation in the main packet and
the name in the scan response, the iPhone did not list the TV.

### D2. The same link (checked in phase 1)

The iPhone opens the LE link. The GATT server callback of Telik gets the device, and `connectGatt` on that device
reuses the link. Discovery finds ANCS (10 services). The ANCS characteristics need encryption: the first subscription
starts the pair. The TV shows its system pairing dialog with the code, and the owner confirms on the TV and on the
iPhone.

Only an app with a system permission can confirm a pair. Telik keeps the system dialog.

### D3. Order of the subscriptions

Data Source first, then Notification Source, as the ANCS specification asks. One GATT operation at a time.

### D4. Notifications that show

Only an `EventID Added` event shows, and only when it has neither the flag `Silent` nor `PreExisting`. For each one, Telik asks the Control Point for the
app id, the title (64 bytes) and the message (256 bytes). The answer can come in more than one Data Source packet.

### D5. Phase 2: the host of the link

`AirPlayService` holds the link while the feature is on, as it holds the MCP server and the Siri Shortcuts endpoint.
It is a foreground service of type `connectedDevice` and starts at boot. A second service would add a second
notification and the same lifetime. The pair stays in the system, so after a restart the iPhone reconnects without a
new pair. After each disconnect, Telik starts the advertising again, and iOS reconnects to its paired accessory.

One thread holds all GATT calls and callbacks, so the operation queue needs no locks.

### D6. Phase 2: the panel

The prototype used a toast. Android writes the text of each toast to the system log (`dumpsys` ToastLog), so a toast
breaks FR-006. The feature uses no toast.

The panel is a window of the accessibility service, like the sleep timer warning (`SleepWarning`). It shows at the
top right for 8 seconds, with the app icon, the app name, the title and the text. The sleep timer warning shows at the
top center, so both can show at the same time.

The TV has a system notification panel (`TvNotificationPanel`). A notification of default importance did not show over
the screen on 2026-12-02. Phase 2 checks a notification of high importance (T025). If the TV shows it over the screen,
the owner chooses between it and the panel of Telik.

A panel without actions takes no keys: the video app keeps the remote, and the panel closes after 8 seconds. A panel
with actions (a call) takes OK and Back. OK sends `Perform Notification Action` positive, Back sends negative. It stays
until the iPhone removes the notification, at most 30 seconds.

ANCS gives the app id (the bundle id) and no icon. Telik gets the name and the icon from the public App Store lookup
one time per app and keeps them on the TV. The request sends only the bundle id. With no network, a table gives the
names of common apps, and the panel shows the first letter of the name in place of the icon. Telik also posts each
notification to the notification list of the TV, so the owner can read it later.

### D8. A link with no ANCS (checked on 2026-12-02)

When Telik starts while the iPhone is near, the link can already be there: the system of the TV keeps it. On such a link
the iPhone showed 8 services and no ANCS, also after a clear of the GATT cache. An app cannot end a link that the
system keeps. After the owner turned Bluetooth off and on in iOS Settings, the iPhone connected again by itself, and
ANCS came back. So Telik looks for ANCS five times, asks the system to drop the link, and then shows "Reconnect the
iPhone" in the settings with these steps. A start of Telik with the iPhone away, or a new link from the iPhone, has
ANCS.

### D7. Phase 2: settings

Telik gets a switch for the feature (off by default) and a switch for the private mode (app and title only). It also
gets a list of the apps that showed a notification, each with a switch. A small table gives the names of common apps.
For another app, the panel shows the app id.

## Code

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

- `ancs/Ancs.kt`: the UUIDs, the Notification Source parser, the Control Point commands and the Data Source reader.
  It has no Android code.
- `ancs/AncsProbe.kt`: phase 1 only. Advertising, GATT server and client, toast. Started from adb.
- `SettingsReceiver.kt`: the adb action `ANCS_PROBE`. The `cmd` extra is start, stop, positive or negative.
- Phase 2: `ancs/AncsService.kt`, `ancs/NotificationPanel.kt`, the settings rows and `Prefs` keys.

## Pull requests

1. Phase 1: the spec, the plan, the byte formats with tests and the prototype behind adb. No user-visible change.
2. Phase 2: the service, the panel and the settings, with the changelog.
