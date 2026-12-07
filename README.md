# KMP Acestream

A cross-platform player for Ace Stream content, built with Kotlin Multiplatform and Compose Multiplatform. It runs on **Android**, **macOS** and **Windows**.

Playback is powered by the open-source [Outpace engine](https://github.com/outpace-stream/outpace-engine), which is bundled with the app and started locally on demand. No separate Ace Stream installation is required.

## Features

- Play content from a 40-character content ID or an `acestream://` link.
- Live timeline with rewind, ±10 s skip and a one-click return to the live edge.
- Import channel lists from JSON, M3U or plain text with links (paste or clipboard).
- Channel groups: create, rename, delete, reorder, and assign channels. Favorites and recent channels.
- Volume up to 150 %, full-screen playback, Picture-in-Picture on Android.
- Automatic reconnection (up to three attempts) when a stream drops, and channel logos when the list provides them.
- Each link shows a green tick once it has played, or a red cross with its number of failures.
- Two channels at once: add a second channel from the list with the `+` button; each pane has its own close button, and the second one starts muted.
- Cloudflare WARP status indicator (the app only checks it, it does not create a tunnel) with an optional warning before playing while it is off.
- Playback buffer indicator (buffer, network margin, stall count) with a configurable or automatic buffer size.
- Cast to a DLNA/UPnP smart TV, choosing video 1, video 2 or both (two TVs) in split view (opt-in in Settings; it makes the engine listen on the local network without authentication, so enable it only on trusted networks).
- Duplicate channels (same ID) are merged automatically.
- Interface in Spanish (default), English, French, German, Italian and Portuguese.
- Update notice with one-tap download (installed directly on Android).
- `acestream://` links open the app on Android, macOS and Windows.
- Export the library as JSON, and optionally share it across devices through a small [list server](server/README.md) on your home network (for example a Raspberry Pi).

## Downloads

Prebuilt packages are published on the [Releases](https://github.com/Frange/KMP_Acestream/releases) page:

| Platform | File |
|---|---|
| Windows | `KMP-Acestream-windows.zip` (extract and run `KMP Acestream.exe`) |
| macOS | `KMP-Acestream-macos.zip` (contains `KMP Acestream.app`) |
| Android | `KMP-Acestream-android.apk` |

The builds are not code-signed. On macOS you may need to run `xattr -cr "KMP Acestream.app"` before the first launch; on Windows, SmartScreen will ask for confirmation.

On Windows the app registers the `acestream://` scheme by itself; [`scripts/windows/register-acestream-protocol.reg`](scripts/windows/register-acestream-protocol.reg) is a manual fallback.

On macOS and Windows, [VLC](https://www.videolan.org/) (64-bit) must be installed, as it is used for video decoding.

## Building from source

Requirements: **JDK 21** (Gradle fails on newer JDKs such as 26).

| Platform | Command | Output |
|---|---|---|
| macOS | `./scripts/build-mac.sh` | `dist/main/app/KMP Acestream.app` |
| Windows | `scripts\build-windows.bat` | `dist\main\app\KMP Acestream\KMP Acestream.exe` |
| Android | `./gradlew :composeApp:assembleDebug` | `composeApp/build/outputs/apk/debug/` |

Pass `run` to the macOS and Windows scripts to launch the app after building.

### Releases

The GitHub Actions workflow in [`.github/workflows/build.yml`](.github/workflows/build.yml) builds all three platforms. Pushing a tag that starts with `v` (for example `v0.1.0`), or running the workflow manually with a version, publishes the packages to Releases.

## Project layout

- `composeApp/` – UI and platform code (`commonMain`, `androidMain`, `desktopMain`).
- `shared/` – engine API client and repository.
- `scripts/` – build scripts for macOS and Windows.
- `server/` – optional list server (single Python file) for sharing the channel list on a home network.

## License

KMP Acestream is free and open-source software, released under the **GNU Affero General Public License v3.0** (see [`LICENSE`](LICENSE)). You may use, study, modify and share it at no cost, provided derivative works remain under the same license. The AGPL was chosen to stay compatible with the components the app bundles (see below).

The application ships no channels, playlists or other content.

## Third-party software and licenses

### Outpace engine

The app bundles unmodified binaries of **Outpace engine v1.5.1**, which implements a subset of the Ace Stream HTTP API. It is started as a separate local process listening on `127.0.0.1:6878`.

- Source code: <https://github.com/outpace-stream/outpace-engine>
- License: **GNU Affero General Public License v3.0** (full text in [`composeApp/src/desktopMain/resources/LICENSE-outpace-AGPL-3.0`](composeApp/src/desktopMain/resources/LICENSE-outpace-AGPL-3.0))
- Bundled binaries:
  - macOS and Windows: `composeApp/src/desktopMain/resources/`
  - Android: `composeApp/src/androidMain/jniLibs/<abi>/liboutpace.so`

### Other components

| Component | Purpose | License |
|---|---|---|
| [VLC / libVLC](https://www.videolan.org/) | Desktop video decoding | LGPL-2.1+ / GPL-2.0+ |
| [vlcj](https://github.com/caprica/vlcj) | Java bindings for libVLC | GPL-3.0 |
| [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform) | UI toolkit | Apache-2.0 |

Review these licenses before redistributing the application.

## Disclaimer

This project is not affiliated with or endorsed by Outpace or Ace Stream; all trademarks belong to their respective owners. The application is a player only: it does not host, index or distribute any content, and users are responsible for the content they choose to play.
