# Third-party software

Saturn Player is licensed under [GNU GPL version 3 only](LICENSE). Upstream copyright and license terms continue to apply to their respective files. No music is bundled. Streaming providers are independent of this project.

## Corresponding source and rebuilding

Use the repository at the APK's release tag, including the Gradle wrapper, build scripts and workflows. Exact direct binary coordinates are in [app/build.gradle.kts](app/build.gradle.kts). The matching upstream source and build instructions are linked here.

- [NewPipeExtractor v0.27.1](https://github.com/TeamNewPipe/NewPipeExtractor/tree/v0.27.1), Team NewPipe and contributors, GPLv3. Includes [nanojson](https://github.com/TeamNewPipe/nanojson/tree/e9d656ddb49a412a5a0a5d5ef20ca7ef09549996), copyright 2011 The nanojson Authors, Apache 2.0, and uses [Mozilla Rhino 1.8.1](https://github.com/mozilla/rhino/releases), MPL 2.0.
- [Nextlib 1.11.1-0.19.0](https://github.com/anilbeesetti/nextlib/tree/v1.11.1-0.19.0), Anil Beesetti and contributors, GPLv3. Saturn Player modifies the names of Nextlib’s FFmpeg shared libraries and their dynamic references at build time (see IsolateNextlib in app/build.gradle.kts, 2026-12-16). Follow the build instructions at that tag for its bundled FFmpeg and supporting libraries.
- This program uses **FFmpegKit Min 8.1.7** and FFmpeg under LGPLv3. [Source for this Min build](https://github.com/ffmpegkit-maintained/ffmpeg/tree/ef697aa), [FFmpeg n8.1.2](https://github.com/FFmpeg/FFmpeg/tree/n8.1.2), [artifact mapping and rebuild commands](https://github.com/ffmpegkit-maintained/ffmpeg/blob/main/docs/CORRESPONDING-SOURCE.md). The native components are not modified by Saturn Player. To replace or relink them, build the matching AAR from source, substitute the Gradle dependency with your AAR and its runtime dependencies, rebuild and sign with your own key. Uninstall a differently signed version first, after backing up any data. Modification and reverse engineering for debugging such changes are permitted.
- [AndroidX and Compose](https://android.googlesource.com/platform/frameworks/support/), [Media3 1.11.1](https://github.com/androidx/media/tree/1.11.1), [Kotlin](https://github.com/JetBrains/kotlin), [coroutines](https://github.com/Kotlin/kotlinx.coroutines), [OkHttp](https://github.com/square/okhttp) and [Okio](https://github.com/square/okio) use Apache 2.0. Copyright belongs to their respective Android Open Source Project, JetBrains, Square and other contributors.

[License texts](app/src/main/assets/licenses/) are included in the APK. For the resolved module graph run `./gradlew :app:dependencies --configuration releaseRuntimeClasspath`. If a source link stops working, please open a repository issue with the release tag and dependency name.
