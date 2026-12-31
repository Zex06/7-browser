# 7 Browser

7 Browser is a lightweight native Android web browser built with Kotlin, Jetpack Compose, Material 3, and Android WebView. It focuses on predictable navigation, clean tab isolation, and direct handoff to ZTDM when installed while remaining completely standalone.

Application ID: `com.zex.sevenbrowser`  
Version: `1.0.0`  
License: MIT

## Features

- Multi-tab browsing with a card-based tab switcher, live tab thumbnails, tab counter, and close-all confirmation
- Isolated incognito tabs that disable DOM storage, WebView disk cache, and cookies, and are excluded from history and saved sessions
- Unified address and search bar supporting Google, DuckDuckGo, Bing, and Brave Search
- Homepage with customizable website shortcuts, recently visited pages, and saved bookmarks
- Bookmark manager (add, edit, filter, delete) and date-grouped browsing history (search, remove entries, clear all)
- Back, forward, reload/stop, desktop site mode, find in page, page sharing, and file upload chooser
- Security controls including HTTPS status indicator, SSL warning dialog, per-origin camera/microphone/location permission prompts, JavaScript toggle, cookie and third-party cookie controls, Safe Browsing toggle, and clear browsing data
- Optional download handoff to ZTDM (`com.zex.ztdm`) using an explicit Android Intent, with automatic fallback to the built-in Android `DownloadManager` when ZTDM is not installed
- Adaptive layout with bottom navigation controls on compact phone screens and inline top navigation on wider screens
- Light, dark, and system themes plus adjustable page text scaling (75% to 175%)

## Screenshots

No device screenshots are bundled in this release. After installing on an Android 10+ device, capture views for the start page, active web viewport, tab switcher, bookmarks/history library, and settings screen.

## Architecture

7 Browser follows a single-activity MVVM layout:

- `data/` holds immutable models, `UrlUtils` (URL resolution and scheme validation), `SettingsStore` (`SharedPreferences` backed by `StateFlow`), and `BrowserDatabase` (WAL-mode SQLite for bookmarks, history, shortcuts, site permissions, and saved tabs).
- `web/WebViewPool.kt` maintains a bounded LRU pool of up to 6 live `WebView` instances with safe defaults (`allowFileAccess = false`, `MIXED_CONTENT_NEVER_ALLOW`, blocked `file:`/`javascript:`/`data:` navigation, and incognito isolation).
- `download/ZtdmBridge.kt` checks package visibility for `com.zex.ztdm` and sends download metadata via `com.zex.ztdm.action.ENQUEUE_DOWNLOAD`; `FallbackDownloader.kt` handles internal downloads when ZTDM is absent.
- `ui/` renders Jetpack Compose screens driven by `BrowserViewModel` state flows and one-shot `SharedFlow` events.

## Technology Stack

- Kotlin 2.0.21
- Android Gradle Plugin 8.5.2 (Gradle 8.8)
- Jetpack Compose (BOM 2024.10.01) and Material 3
- AndroidX Core, Activity Compose, Lifecycle ViewModel/Runtime Compose, WebKit
- Kotlin Coroutines and Flow
- Built-in Android SQLite (`SQLiteOpenHelper`) and `SharedPreferences`

## Requirements

- Android 10 (API 29) or newer
- Android Studio or JDK 17+ with Android SDK 35 to build from source

## Installation

1. Download the `7-browser-v1.0.0-release.apk` asset from the GitHub Releases page.
2. Enable **Install unknown apps** for your file manager or browser if prompted.
3. Open the APK file and confirm installation.

## Build Instructions

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug
```

To build a signed release APK, provide signing credentials through environment variables or an untracked `keystore.properties` file:

```properties
storeFile=/path/to/release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=YOUR_KEY_ALIAS
keyPassword=YOUR_KEY_PASSWORD
```

Then run:

```bash
./gradlew assembleRelease
```

The release APK is written to `app/build/outputs/apk/release/`.

## Usage

- Type a domain (`github.com`) or search query into the homepage or top address bar and press Go.
- Long-press a shortcut on the start page to remove it, or tap **Add shortcut** to pin a website.
- Tap the tab counter square to switch between standard and incognito tab groups.
- Tap the lock or warning icon beside a URL to inspect connection status and open site settings.
- Configure your default download handler in **Settings > Downloads** (`Ask each time`, `Send to ZTDM`, or `7 Browser only`).

## Compatibility

- Minimum SDK: API 29 (Android 10)
- Target / Compile SDK: API 35 (Android 15)
- ABI support: pure Kotlin/DEX APK (no custom native `.so` libraries), compatible with `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64`

## Known Limitations

- WebView rendering behavior depends on the Android System WebView version installed on the device.
- Multi-tab memory use is bounded by keeping at most 6 live `WebView` instances; older tabs reload their URL when revisited.
- Incognito mode shares WebView process memory while open; clearing cookies applies globally on Android WebView when cookie isolation is unavailable at the OS level.
- Download metadata transferred to ZTDM intentionally omits session cookies, so authenticated downloads requiring site cookies should use the built-in downloader.

## Contributing

Fork the repository, create a feature branch, run `./gradlew testDebugUnitTest lintDebug`, and open a pull request describing the change. Keep secrets, local SDK paths, and signing keys out of git.

## License

Licensed under the MIT License. See [LICENSE](LICENSE).

Third-party libraries used: AndroidX Compose, AndroidX Core/Activity/Lifecycle/WebKit (Apache License 2.0), Kotlin Standard Library and Coroutines (Apache License 2.0), and JUnit 4 (Eclipse Public License 1.0, test scope only).
