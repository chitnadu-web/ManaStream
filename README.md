# Akashavani Android app

Kotlin/Jetpack Compose Android app for mobile and Android TV.

## Included
- Compose navigation shell: Home, Live TV, Movies, Series, Sports, Providers and My List.
- Android TV Leanback launcher category and mobile launcher entry point.
- Media3 ExoPlayer and HLS dependencies.
- M3U/M3U8 Live TV playlists and XMLTV now/next programme matching.
- Supabase-managed source catalogues and a separate administrator dashboard.
- A viewer catalogue of centrally reviewed CloudStream providers. `.cs3` packages are downloaded only from reviewed, enabled records and verified against their registered SHA-256 before being stored privately.
- Repository and extension metadata browsers, plus local and backend-managed sources, are available from the navigation menu.
- Akashavani-owned repository catalogue model with HTTPS and duplicate checks.
- Media/source domain models.
- GitHub Actions workflow to build a debug APK online without installing Android Studio locally.

## Not yet implemented
- CloudStream `.cs3` runtime integration. The current build verifies approved package checksums but does not load or execute provider code.
- Provider-driven search, catalogues, movie/series details, episodes and stream extraction.
- Device validation of trusted `.cs3` loading and playback through the Akashavani Media3 player.
- Persistent Room storage, favourites and watch history.
- Signed release APK and device validation of Android behavior.

## Build
See [ONLINE_BUILD_GUIDE.md](ONLINE_BUILD_GUIDE.md) for GitHub Actions instructions. For local builds, use JDK 17 and Android SDK 35, then run `./gradlew test` and `./gradlew assembleDebug`, or build the `app` debug variant in Android Studio.

## CloudStream integration and licensing
The official [CloudStream Android application](https://github.com/recloudstream/cloudstream) is licensed under GPL-3.0. Its `.cs3` loader is coupled to CloudStream's Android application and plugin API; this app currently has no embedded runtime. Any runtime integration must pin and preserve the upstream license/notices, provide the corresponding source and modifications as required by GPL-3.0, and be validated against compatible provider packages. The current checksum-verifier tests do not validate Android runtime loading.

The Supabase plugin catalogue is an administrator approval gate, not a sandbox. Only reviewed and enabled records are presented to viewers. A SHA-256 match verifies that downloaded bytes match the approved record; it does not prove that the code is safe or that its streams are authorised. Do not enable providers without reviewing their provenance, compatibility, license and content rights.

See the [CloudStream compatibility report](docs/cloudstream-compatibility.md) for the upstream runtime/API findings and the selected in-app integration architecture.
