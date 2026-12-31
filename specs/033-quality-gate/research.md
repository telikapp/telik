# Research: analysis of the code, 2026-12-31

All Kotlin, Java, Rust, C and C++ files of the repository were read in six reviews (network, services, launcher and UI,
HomePod sender, native, Rust) and checked with the tools of [plan.md](plan.md). `third_party` was read only where Telik
gives it data from the network.

## Measurements

| Measure | Before | After |
| --- | --- | --- |
| Kotlin unit tests | 291 | 353 |
| Kotlin line coverage | 14.2% (2149 of 15098) | 18.6% (2839 of 15229) |
| Rust `atv-core` tests | 55 | 74 |
| Rust `atv-core` line coverage | 51.0% | 62.4% |
| Native host tests in CI | 0 | 3 |
| clippy warnings | 8 | 0 |
| Lines of `HomeScreen.kt`, `TvScreens.kt`, `MainScreen.kt` | 1552, 1737, 1224 | 472, 133, 640 |

The Kotlin number is low because Compose screens, the video renderer and the Android services are a large part of the
code, and a JVM test does not run them.

detekt gave 2768 findings with its default rules. The rules of `config/detekt.yml` leave 250 in the baseline. jscpd found
0.35% of duplicated code. clang-tidy found no defect.

SonarQube Community 26.12.0 ran on this computer after the fixes. Its default profile gave 6 issues. With all Kotlin and
Java rules it gave 923: 914 about style and size, 5 bugs, 4 vulnerabilities. It does not analyze Rust, C or C++.

| SonarQube issue | Decision |
| --- | --- |
| S3923 the same branches, `AirplayCrypto.kt` | Fixed |
| S5542 insecure cipher mode, two times | Not a defect: ChaCha20-Poly1305 is an authenticated cipher |
| S5332 clear text traffic | Accepted: AirPlay, DACP and HLS on the home network use HTTP |
| S5322 `BootReceiver` without a permission | Accepted: it only starts the receiver, as the Home screen does |
| S899 ignored result, four times | Accepted: the code reads the state after the wait, or the file can be absent |

## Findings

State: **F** fixed with a test, **f** fixed without a test (it needs a device or it is a small change), **O** open.

### Critical and high

| Finding | State |
| --- | --- |
| HomeKit: a client paired without the PIN (message 5 before the proof) | F |
| HomeKit: one request used all memory; no limit of clients or of wrong PIN codes | F |
| HomeKit: a normal user could change pairings; removed users stayed connected | F |
| HomeKit: events were sent on the main thread | f |
| Rust: a wrong OPACK length, depth or reference stopped the process or used all memory | F |
| Rust: a client could hold a connection and memory without an end; the accept loop stopped after an error | F |
| Native: pairing message 5 without message 3 stopped the app (`telik_hk.c`) | F |
| Native: SPS, PPS and packet sizes of the sender were not checked (`raop_rtp_mirror.c`) | F |
| Native: length of `ekey` and `eiv` was not checked (`raop_handlers.h`) | f |
| Shortcuts server: a silent or reset client stopped the app | F |
| Cloud tunnel: a stop during a read stopped the app | F |
| MCP: 20 registrations without a login disconnected the approved agent | F |
| MCP: the dialog could take an OK that was for the app below | f |
| Launcher: a write error or a damaged file stopped Home | F |
| Launcher: the crash guard cleared its count before Home was stable | f |

### Medium and low

| Finding | State |
| --- | --- |
| MCP: slow clients, no queue limit, DNS rebinding for the local pages | F |
| MCP: `wait for=text` changed the node ids of the agent | f |
| MCP: a second dialog replaces the first; no pause after a refusal | O |
| MCP: a used refresh token does not end its family; a busy port is not shown | O |
| Cloud tunnel: no retry after a failed start | f |
| iPhone notifications were lost after a restart of the iPhone | F |
| iPhone link: no GATT server gave an advertisement without a service | f |
| Song names, video addresses and remote messages in the log | F |
| The position of the music jumped back on a second "play" | F |
| A foreground start that the system refuses stopped the app | f |
| Stop waited up to 10 s for a `/play` request on the main thread | f |
| `HeadphonesController`: the receiver and the Bluetooth proxy stay registered; the pause between tries | O |
| `RemoteTvBridge`: notification access that comes later has no effect until a restart | O |
| Package manager calls on the main thread; repeated icon lookups | O |
| An old video that ends can stop the next one | O |
| A notification stays after the user turns the receiver off | O |
| OK was lost after a long press; the Home button left menus open | F |
| Overlays do not hold the focus; the backdrop can flicker; fast tile moves can be saved in the wrong order | O |
| YouTube: a refresh without a network counted as fresh for 3 hours | F |
| The log file was written in full for each line | F |
| Screensaver: endless requests without a network | F |
| Weather: no retry after an error; slow work in the composition of two screens | O |
| HomePod: a bad status line gave an endless loop | F |
| HomePod: sound from a 48 kHz source got later and later | F |
| HomePod: a stop before a reader thread started stopped the app | f |
| HomePod: the service could end before its notification | f |
| HomePod: a lost speaker is not seen; a stall uses up the buffer; the clock can leak on a stop | O |
| HomePod: the DSCP value is 0x2E and must be 0xB8; a failure of AirPlay 2 changes to AirPlay 1 without a message | O |
| HomePod: wrong lag in `AlacCodec` makes the packets larger (no loss of sound) | O |
| HomePod: the event channel accepts a repeated frame | O |
| Native: threads did not detach from the VM; a failed array stopped the app | f |
| Native: a codec in the error state was not released | f |
| Native: sound counters had 32 bits and wrapped after about 12 hours | f |
| Native: a repeated SETUP frees a key in use; a race of the decoder; HLS and buffered audio losses | O |
| `DmapParser` had no limit of depth; an IPv6 address gave a wrong URL | F |
| Rust `atv-cli` (a desktop tool, not in the APK): an open debug page, a key from a public id | O |
| Build: `applyUxplayPatches` failed on a tree that already had all patches | f |

The open findings need a TV, a HomePod or an iPhone to prove the change (constitution V), or they do not stop the app.
The repeated SETUP and the decoder race can stop the app. They need a sender that is on the home network and a change of
the ownership of the stream key, so they come first after this feature.
