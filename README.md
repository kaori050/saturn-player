# XX Player

[![Beta 0.1](https://img.shields.io/badge/version-0.1--beta-555)](https://github.com/kaori050/x-player-for-phone/releases/tag/v0.1-beta)
![Android 10+](https://img.shields.io/badge/Android-10%2B-777)
[![Android](https://github.com/kaori050/x-player-for-phone/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/kaori050/x-player-for-phone/actions/workflows/android.yml)

XX Player is a small, grey music player for Android. It keeps two libraries separate. One holds files you choose on your device. The other holds links to music you find online. Both share the same playback controls.

## Listening

- **My Music** scans a selected folder and its subfolders. Switch folders, refresh the list or pick a song to start a queue.
- **Albums** can follow a folder or keep an ordered selection from several folders.
- **Streaming** searches YouTube Music, SoundCloud or both. The player requests audio only and looks up a fresh stream when it prepares a track.
- **Favorites and playlists** store track details and page links locally. They do not download songs.
- **Background playback** uses Android media controls. Disconnecting headphones pauses playback.

The interface is currently in Russian. There is no app account, advertising SDK or analytics SDK. Online searches and playback send requests to the selected providers.

## Install Beta 0.1

Android 10 (API 29) or newer. The APK includes native decoders. The APE/WMA fallback requires a 64-bit ARM or x86 device and free cache space. Streaming requires internet access.

[Beta 0.1 release page](https://github.com/kaori050/x-player-for-phone/releases/tag/v0.1-beta) · [APK](https://github.com/kaori050/x-player-for-phone/releases/download/v0.1-beta/XX-Player-v0.1-beta.apk) · [SHA-256](https://github.com/kaori050/x-player-for-phone/releases/download/v0.1-beta/XX-Player-v0.1-beta.apk.sha256)

These links become available when the signed pre-release is published.

1. Download the APK from this repository's release page. Compare its SHA-256 with the checksum file.
2. Open it in your file manager. If prompted, allow that app to install unknown apps, install XX Player, then turn the permission off again.
3. Choose **Выбрать папку** for local files or **Стримминг** to search online.

## Build from source

Use JDK 21, Android SDK Platform 37.0, Build Tools 37.0.0 and the included Gradle wrapper. Set `ANDROID_HOME` to the SDK path or set `sdk.dir` in a local `local.properties`.

```sh
git clone https://github.com/kaori050/x-player-for-phone.git
cd x-player-for-phone
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleRelease
```

The unsigned release build is in `app/build/outputs/apk/release/`. Sign your own build with your own key. Android requires the original signing certificate for in-place updates. Use `./gradlew :app:installDebug` for development on an attached device without an existing release install.

The app uses Kotlin, Jetpack Compose, Material 3, AndroidX Media3, Nextlib, FFmpegKit, NewPipeExtractor and OkHttp. Dependencies come from Google Maven, Maven Central and JitPack.

## Known issues

- Online sources may change or restrict a track by region, account or request rate. Some audio formats and live streams are unavailable.
- File metadata can be missing. Refresh a folder after moving files. If permission is revoked, select the folder again.
- APE and WMA may take longer to start because a temporary FLAC file is created.
- Clearing app data removes local playlists and favorites. The original music files stay in place.

## Roadmap

Test more devices and audio formats, improve playback error messages and add playlist export. Report issues with your Android version, device and steps to reproduce. Omit private paths and signed stream URLs.

## License

XX Player is distributed under [GPL-3.0-only](LICENSE), without warranty. See [third-party notices and corresponding source](THIRD_PARTY.md) for libraries, native components and rebuild instructions.
