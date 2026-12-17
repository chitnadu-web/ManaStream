# Akashavani Android app

Kotlin/Jetpack Compose Android app for mobile and Android TV.

## Included
- Compose navigation shell: Home, Live TV, Movies, Series, Sports, Providers and My List.
- Android TV Leanback launcher category and mobile launcher entry point.
- Media3 ExoPlayer and HLS dependencies.
- M3U/M3U8 Live TV playlists and XMLTV now/next programme matching.
- Supabase-managed source catalogues and a separate administrator dashboard.
- A viewer catalogue of centrally reviewed CloudStream providers. `.cs3` packages are downloaded only from reviewed, enabled records, verified against their registered SHA-256, and checked for a manifest before being stored privately.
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
The official [CloudStream Android application](https://github.com/recloudstream/cloudstream) is licensed under GPL-3.0. Akashavani includes the pinned CloudStream API library and its licence; corresponding source is available in the `vendor/cloudstream` submodule. Its `.cs3` loader remains coupled to CloudStream's Android application and is not included here. The current tests do not validate Android runtime loading.

The Supabase plugin catalogue is an administrator approval gate, not a sandbox. Only reviewed and enabled records are presented to viewers. A SHA-256 match verifies that downloaded bytes match the approved record; it does not prove that the code is safe or that its streams are authorised. Do not enable providers without reviewing their provenance, compatibility, license and content rights.

The provider screen initializes the API registry only when no providers are registered. It does not load or execute packages. Repository enablement is not exposed to the viewer approval check, so a separate backend policy change is required before enforcing that gate for execution.

See the [CloudStream compatibility report](docs/cloudstream-compatibility.md) for the pinned runtime/API findings, build investigation and proposed in-app integration architecture.
