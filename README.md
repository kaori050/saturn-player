<p align="center">
  <img src="docs/saturn.png" alt="Saturn Player logo" width="228">
</p>
<h1 align="center">Saturn Player</h1>
<p align="center">A monochrome Android music player for your own folders and the tracks you find online.</p>
<p align="center">
  <a href="https://github.com/kaori050/saturn-player/releases/tag/v0.5-beta"><img alt="Beta 0.5" src="https://img.shields.io/badge/version-0.5--beta-333333"></a>
  <img alt="Android 10+" src="https://img.shields.io/badge/Android-10%2B-555555">
  <a href="https://github.com/kaori050/saturn-player/actions/workflows/android.yml"><img alt="Android build" src="https://github.com/kaori050/saturn-player/actions/workflows/android.yml/badge.svg?branch=main"></a>
  <a href="LICENSE"><img alt="GNU GPL v3 only" src="https://img.shields.io/badge/license-GPL--3.0--only-444444"></a>
</p>
<p align="center">
  <a href="https://github.com/kaori050/saturn-player/releases/download/v0.5-beta/Saturn-Player-v0.5-beta.apk"><img alt="Download Beta 0.5 APK" src="https://img.shields.io/badge/Download_APK-Beta_0.5-101010?style=for-the-badge"></a>
</p>

## About

Choose a folder, tap a track and keep browsing. The mini player stays at the bottom of the screen. Tap it to open the cover, drag around the lower edge to seek, or open the queue to decide what plays next.

Saturn Player keeps local files and online playlists separate. Both use the same playback service and sound settings. English is the default, with selectable interface languages and optional provider account authorization. There are no ads or analytics SDKs.

## Features

- Scan folders and subfolders through Android's file picker. Create an album from a folder or select individual tracks.
- Swipe the cover to skip a track. Double-tap to add a favorite.
- Drag tracks into a new order, remove them or save the queue.
- Use shuffle, repeat, track information, sharing and a sleep timer.
- Control playback from Android notifications and the lock screen.
- Follow the system theme or choose light or dark. Dark mode uses white labels throughout.
- See embedded artwork or provider thumbnails in track lists, the player, queue and system playback controls. A bounded memory cache shares images between screens.

- Six Now Playing layouts, a persisted quick appearance picker, hold-to-seek controls and a seekable mini player.
- Browse track tags by album, artist and genre, search across the local library and sort tracks independently per category.
- About shows library totals and links to the project's source, documentation and licenses.
- Optional Spotify and SoundCloud OAuth: register your own API applications with the redirect URI displayed in Settings. Credentials are encrypted by Android Keystore. Account authorization does not enable full Spotify audio or change the legacy streaming catalog. See [Spotify PKCE](https://developer.spotify.com/documentation/web-api/tutorials/code-pkce-flow) and [SoundCloud API](https://developers.soundcloud.com/docs/api/guide.html).

## Global themes

Beta 0.5 expands the six player layouts into app-wide design systems. Open Appearance from the library, Now Playing menu or equalizer. Choose Saturn, Material 3, Compact Disc, Turntable, Vinyl Sleeve or Classic; then choose System, Light or Dark independently. The selected style is saved locally, and changing the theme does not recreate the playback service. Material 3 and Vinyl Sleeve derive accent colors from available artwork. The Android workflow captures the library, album browser, Now Playing and equalizer for each style in the `player-screens` artifact.

The six styles now apply across the library, streaming, settings and playback screens.

## Screenshots

The following screenshots show Beta 0.3. [Twenty-four global-theme screenshots](https://github.com/kaori050/saturn-player/actions/runs/52853847712/artifacts/18284161799) are available from the Android 10 CI emulator.

<p align="center">
  <img src="docs/home.jpg" width="23%" alt="First launch">
  <img src="docs/library.jpg" width="23%" alt="Local library">
  <img src="docs/streaming.jpg" width="23%" alt="Streaming search">
  <img src="docs/mini.jpg" width="23%" alt="Mini player">
</p>
<p align="center">
  <img src="docs/player.jpg" width="23%" alt="Now Playing">
  <img src="docs/queue.jpg" width="23%" alt="Queue">
  <img src="docs/equalizer.jpg" width="23%" alt="Equalizer">
  <img src="docs/settings.jpg" width="23%" alt="Settings">
</p>

Captured on Android 10 using offline test tracks. The cyan square is a test image embedded in a FLAC file. The Saturn mark appears for missing or damaged covers.

## Download

[Universal APK](https://github.com/kaori050/saturn-player/releases/download/v0.5-beta/Saturn-Player-v0.5-beta.apk) · [SHA-256](https://github.com/kaori050/saturn-player/releases/download/v0.5-beta/Saturn-Player-v0.5-beta.apk.sha256) · [Release notes](https://github.com/kaori050/saturn-player/releases/tag/v0.5-beta)

## Installation

1. Download the APK and compare its SHA-256 with the checksum above.
2. Open the file. If prompted, allow your browser or file manager to install it.
3. Choose **Install** or **Update**. If you have an earlier official beta, leave it installed to keep your data.
4. Choose **Выбрать папку** to grant access to a folder, or **Стримминг** to search online.

## Equalizer

Open **⋮ → Эквалайзер** in Now Playing. Pick one of 25 presets or adjust ten bands between 31 Hz and 16 kHz in 0.5 dB steps. A/B lets you compare the processed sound with the original. You can import and export settings as JSON.

Advanced settings include parametric filters, preamp, bass, loudness compensation, stereo width, balance and mono. A linked peak limiter and optional automatic headroom help control peaks. The equalizer runs on decoded PCM in the playback service.

## Supported Audio Formats

MP3, FLAC, ALAC, Ogg Vorbis, Opus, WAV and AAC/M4A are supported through Media3 and native decoders. Compatible video containers can play as audio. APE and WMA use a temporary FLAC conversion on supported 64-bit devices. Codec support depends on the container and the file.

## Streaming

Search YouTube Music and SoundCloud together or choose one provider. The player requests audio and resolves a fresh stream when a track is prepared. Favorites and playlists store metadata and page links locally. Search, artwork and playback requests go to the corresponding services.

## Requirements

Android 10 (API 29) or later. Streaming needs an internet connection. Legacy format conversion requires free cache space and a 64-bit ARM or x86 device.

## Building from Source

Install JDK 21, Android SDK Platform 37.0 and Build Tools 37.0.0. Set `ANDROID_HOME` or define `sdk.dir` in `local.properties`.

```sh
git clone https://github.com/kaori050/saturn-player.git
cd saturn-player
./gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug :app:assembleRelease
```

Find the APKs in `app/build/outputs/apk/`. The local release build is unsigned. Only builds signed with the original release certificate can update the official installation.

## Roadmap

- Test more Bluetooth routes and audio formats on physical devices.
- Add playlist export and more interface languages.
- Improve feedback when an online source is unavailable.

## Known Issues

- Embedded artwork depends on the device's media reader. Missing or unreadable images use the Saturn logo. Older saved streams may lack artwork URLs.
- Online services may change their interfaces, limit requests or restrict playback by region.
- Refresh the folder after moving files. Select it again if Android revokes access.
- APE and WMA can take longer to start. Stereo controls require stereo input.
- Clearing app data removes saved playlists, favorites and presets.

## Credits

Built with Kotlin, Jetpack Compose, Material 3, AndroidX Media3, Nextlib, FFmpegKit, NewPipeExtractor and OkHttp. See [third-party notices and source links](THIRD_PARTY.md).

## License

Saturn Player is distributed under [GPL-3.0-only](LICENSE). See the [changelog](CHANGELOG.md) and [issue tracker](https://github.com/kaori050/saturn-player/issues).
