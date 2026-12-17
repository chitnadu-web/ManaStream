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
Akashavani is licensed under GPL-3.0 (see `LICENSE`). Its plugin loader and `Plugin` base class are adapted from [Hikari](https://github.com/codegeasse1/hikari) (GPL-3.0) and the official [CloudStream Android application](https://github.com/recloudstream/cloudstream) (GPL-3.0). The pinned CloudStream API library source is in the `vendor/cloudstream` submodule.

CloudStream repositories are managed in the Supabase backend, not in the app. The Providers screen lists the backend catalogue; the app installs a provider's `.cs3` package as listed, loads it, and lets the user search, pick a stream and play it. The app does not verify checksums or provenance: review providers in the backend before enabling them. Not every plugin is guaranteed to work, because many depend on CloudStream application classes that are not provided here.
See the [CloudStream compatibility report](docs/cloudstream-compatibility.md) for the pinned runtime/API findings, build investigation and proposed in-app integration architecture.
