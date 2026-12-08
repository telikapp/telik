# Implementation Plan: iPhone notifications that behave

**Branch**: `andrewkomkov/ancs-reliability` and the stack on it | **Date**: 2026-12-07 | **Spec**: [spec.md](spec.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## PR 1: reliability

- `ancs/Ancs.kt`: `Notification` gets `subtitle`. `getAttributes` asks for the subtitle, 128/128/512 bytes.
  `AttributeReader` takes the count of an answer from a function of the uid (`expected`), and drops an answer of an
  unknown uid. `utf8()` drops a cut sequence at the end. `Event.isModified`. New `Asks`: the asked uids with the action
  flag and the modified flag, the uid of the command in flight, at most 64.
- `ancs/IphoneLink.kt`: `Asks` in place of `asked`. `onCharacteristicWrite` of the Control Point with an error calls
  `Asks.written(false)`. The sync: from `CONNECTED`, the uids of `PreExisting` and new events go to `present`. A quiet
  time of 3 s ends it. Then `Listener.onSync(present)` gets the uids. `Listener.onModified(n)`.
- `ancs/NotificationStore.kt`: `keepIphone(uids)` gives the removed uids. `updateIphone(card)` keeps the time.
  `StoredNotification.text` holds the subtitle line and the message.
- `ancs/IphoneRules.kt`: `Panel.subtitle`. `PanelQueue.update(p)`.
- `ancs/IphoneNotifications.kt`: `onSync` removes the cards, the posts and the panels. `onModified`. `start()` and
  `stop()` cancel the iPhone posts (`NotificationManager.activeNotifications` with the tag of the channel).
- `ancs/NotificationPanel.kt`: the subtitle line.

## PR 2: grouping and the compact panel

- `ancs/IphoneRules.kt`: `Panel.count` and `PanelQueue.offer` merge by bundle and title. `showMs(p)`. `waiting` for
  the "+N" mark. The "more" panel goes away.
- `ancs/NotificationPanel.kt`: the one-line layout, the "+N" mark, `setIcon()` in place.
- `ancs/IphoneNotifications.kt`: the mode from `Prefs.IPHONE_PANEL` and the video check (an active media session in
  `STATE_PLAYING` from `MediaSessionManager.getActiveSessions`, and an app other than Telik in front from
  `RemoteState.foreground`).
- `Prefs.kt`, `ui/TvScreens.kt`, strings: the "Panel" setting.

## PR 3: calls and quiet notifications

- `res/xml/accessibility_service_config.xml`: `canRequestFilterKeyEvents`.
- `remote/input/RemoteAccessibilityService.kt`: `filterKeys(on)` sets `FLAG_REQUEST_FILTER_KEY_EVENTS` only while a
  call panel shows. Thus the keys do not go through Telik at other times. `onKeyEvent` asks
  `IphoneNotifications.onKey(event)`.
- `ancs/IphoneRules.kt`: `CallKeys`, the pure key rule (OK, long Back, short Back, other keys).
- `ancs/NotificationPanel.kt`: the window of a call panel is not focusable, and it has no back callback.
- `ancs/IphoneLink.kt`: silent `Added` events are asked too, with a silent flag.
- `Prefs.kt`, `ui/TvScreens.kt`, strings: "Only calls during video".

## Constitution Check

Telik needs no new permission. The filter of key events is a capability of the accessibility service of Telik. The log
holds the title and the text never (III). The rules have unit tests, the panels and the keys are checked on the TV (V). The checks
on the TV wait until the release 3.3.0 is on the TV, and they leave the video running (VI).
