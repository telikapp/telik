# Tasks: Cleanup of the services

**Input**: [spec.md](spec.md), [plan.md](plan.md)

Paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Phase 1: Dead code

- [x] T001 Remove the unused `pendingRequest()`. `mcp/OAuthServer.kt`
- [x] T002 Remove the unused strings `notification_title`, `notification_text` and `stop_service` from the three
  `values*/strings.xml` files.
- [x] T003 Remove the version checks for API levels below 33 (plan D2). `MainActivity.kt`
- [x] T004 Remove the API level O check and the `Build` import. Inline the one-line wrappers `buildNotification()`
  and `shouldLaunchOnConnect()`. `runtime/AirPlayService.kt`
- [x] T005 Remove the API level M check and the `Build` import. `platform/LocalNetworkAddress.kt`

## Phase 2: Duplicates

- [x] T010 `close()` calls `dropClient()` (plan D3). `ancs/IphoneLink.kt`
- [x] T011 One `subscribe()` operation for ANCS and AMS (plan D3). `ancs/IphoneLink.kt`, `ancs/IphoneMedia.kt`
- [x] T012 One address filter `usable()` (plan D3). `platform/LocalNetworkAddress.kt`

## Phase 3: Waste and comments

- [x] T020 `launchMainActivity()` posts to the main handler of the service (plan D4). `runtime/AirPlayService.kt`
- [x] T021 Move the KDoc of `mediaKey()` from `isPlayer()` to `mediaKey()`. `remote/RemoteTvBridge.kt`

## Phase 4: Checks

- [ ] T030 Unit tests, release build and lint pass (`build.sh verify`).
- [ ] T040 Check on the TV: the AirPlay notification shows. The iPhone link connects and gets notifications and
  media. The iPhone remote pairing opens Telik. Shortcuts and MCP answer.
