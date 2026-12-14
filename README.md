# ManaStream Android starter (v0.1.0)

Independent Kotlin/Jetpack Compose Android app starter for Android mobile and Android TV launcher discovery.

## Included
- Compose navigation shell: Home, Live TV, Movies, Sports, Sources.
- Android TV Leanback launcher category and mobile launcher entry point.
- Media3 ExoPlayer and HLS dependencies.
- Basic M3U parser for user-supplied playlists.
- ManaStream-owned repository catalogue model with HTTPS and duplicate checks.
- Media/source domain models.
- GitHub Actions workflow to build a debug APK online without installing Android Studio locally.

## Not yet implemented
- Repository manifest downloader, parser and compatibility review workflow.
- Native source adapters for any CloudStream extension.
- XMLTV EPG, persistent Room storage, search, favourites, watch history and player screen.
- Automated tests and signed release APK.

## Build
See [ONLINE_BUILD_GUIDE.md](ONLINE_BUILD_GUIDE.md) for GitHub Actions instructions. For local builds, open this folder in Android Studio (JDK 17 recommended) and build the `app` debug variant.

## Repository and content policy
CloudStream extensions are not assumed compatible. Review each source's code, dependencies, licence and content rights before porting. Do not enable sources that bypass subscriptions/authentication or provide unauthorised copyrighted streams. Publicly reachable URLs do not by themselves grant redistribution rights.
