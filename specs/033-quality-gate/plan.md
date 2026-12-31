# Implementation Plan: Quality gate, fixes of defects and test coverage

**Branch**: `andrewkomkov/quality-gate` | **Date**: 2026-12-31 | **Spec**: [spec.md](spec.md)

Kotlin paths are relative to `app/src/main/kotlin/io/github/henry753951/airplayremote/`.

## Tools

| Tool | Version | Use |
| --- | --- | --- |
| detekt CLI | 1.23.8 | CI, with `config/detekt.yml` and `config/detekt-baseline.xml` |
| Android Lint | of the Android Gradle plugin | CI, warnings are errors, `config/lint-baseline.xml` |
| Kover | 0.9.11 | CI, line coverage of the debug unit tests |
| clippy | of Rust 1.98.0 | CI, warnings are errors, no baseline |
| cargo-llvm-cov | 0.9.4 | CI, line coverage of `atv-core` |
| AddressSanitizer, UBSan | of the C compiler | CI, `scripts/test-native.sh` |
| SonarQube Community | 26.12.0 | one local run, not in CI (FR-007) |
| clang-tidy, jscpd | NDK 27, 4 | one local run |

The detekt CLI runs from a Gradle `JavaExec` task. The detekt Gradle plugin is not necessary for this.

## Fixes

- `platform/SocketServer.kt`: one TCP server with limits for `McpServer` and `ShortcutServer`. `DeadlineInput` gives
  one deadline to the whole request.
- `mcp/McpHttp.kt`: `origin()` tells the home network, the tunnel and a foreign name apart (DNS rebinding).
- `dev/tvhomekit/`: `HapServer` takes a `PairingStore`, so a test runs the server on the JVM.
- `launcher/`: `LayoutStore` survives read and write errors. `CrashGuard` counts a start as good after 10 s.
- `runtime/PlaybackClock.kt`, `ancs/ShownOnce.kt`, `launcher/ui/OkPress.kt`, `platform/LogBuffer.kt`,
  `platform/LogText.kt`, `screensaver/AerialRetry.kt`, `audiooutput/protocol/StereoResampler.kt`,
  `audiooutput/protocol/RtspHead.kt`: logic without Android classes, taken out of large classes and tested.
- `cpp/airplay2/telik_params.h` and `patches/UxPlay/0005-check-sender-sizes.patch`: size checks of the mirror packets.
- `remote/crates/atv-core/`: limits of OPACK, frames, connections and time.

## File split (US3)

Only top-level declarations move. `private` becomes `internal` when another file uses the declaration.

- `launcher/ui/HomeScreen.kt`: `HomeState`, `HomeTokens`, `HomeBackdrop`, `HomeTopBar`, `HomeOverlays`, `HomeTiles`,
  `HomeCards`, `HomeControls`.
- `ui/TvScreens.kt`: `TvTokens`, `TvHomeEntry`, `TvGuides`, `TvSettingsComponents`, `TvSettingsPages`,
  `TvConnectionSettings`, `TvRename`, `TvGrayscale`, `TvPairing`, `TvCastStage`.
- `ui/MainScreen.kt`: `OverviewContent`, `FullscreenVideo`, `NowPlayingContent`, `DebugOverlay`.

## Constitution Check

No new permission and no new network service. The logs lose titles and addresses (III). All new tools have an exact
version (IV). The behavior that needs a TV or an Apple device has open tasks (V).
