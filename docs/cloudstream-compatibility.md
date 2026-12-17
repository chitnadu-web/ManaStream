# CloudStream runtime compatibility report

Reviewed upstream `recloudstream/cloudstream` at commit
[`e2ac19251ee31eafdab4f8242527f3e700e42fe6`](https://github.com/recloudstream/cloudstream/tree/e2ac19251ee31eafdab4f8242527f3e700e42fe6).

## Runtime and plugin interfaces

- [`PluginManager.kt`](https://github.com/recloudstream/cloudstream/blob/e2ac19251ee31eafdab4f8242527f3e700e42fe6/app/src/main/java/com/lagradost/cloudstream3/plugins/PluginManager.kt)
  is app-side runtime code. It recognizes `.cs3` and `.zip` files, marks the file read-only, constructs a `PathClassLoader` with the host application's classloader as its parent, reads `manifest.json`, loads `pluginClassName`, instantiates a `BasePlugin`, registers it, and calls its load hook. This runs provider code in the host process; it is not a sandbox.
- [`BasePlugin.kt`](https://github.com/recloudstream/cloudstream/blob/e2ac19251ee31eafdab4f8242527f3e700e42fe6/library/src/commonMain/kotlin/com/lagradost/cloudstream3/plugins/BasePlugin.kt)
  defines `registerMainAPI`, `registerExtractorAPI`, `load` and `beforeUnload`. The Android app's [`Plugin.kt`](https://github.com/recloudstream/cloudstream/blob/e2ac19251ee31eafdab4f8242527f3e700e42fe6/app/src/main/java/com/lagradost/cloudstream3/plugins/Plugin.kt)
  adds the `Context`-based load hook and optional plugin resources.
- The `.cs3` manifest is read from the package and includes `pluginClassName`; CloudStream uses package `version` and `requiresResources` values during loading. The plugin API version in repository metadata is not an adequate runtime compatibility check by itself.
- [`RepositoryManager.kt`](https://github.com/recloudstream/cloudstream/blob/e2ac19251ee31eafdab4f8242527f3e700e42fe6/app/src/main/java/com/lagradost/cloudstream3/plugins/RepositoryManager.kt)
  parses repository manifests with `name`, `description`, `manifestVersion` and `pluginLists`. Each plugin-list entry includes fields such as `url`, `internalName`, `name`, `version`, `apiVersion`, `language`, `fileSize` and `fileHash`. The official checksum format is `sha256-` followed by 64 hex characters. Its repository downloader accepts an optional expected hash and atomically moves the downloaded file into the extensions directory.
- [`MainAPI.kt`](https://github.com/recloudstream/cloudstream/blob/e2ac19251ee31eafdab4f8242527f3e700e42fe6/library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainAPI.kt)
  defines provider language and supported media types, home-page sections (`mainPage`/`getMainPage`), paginated and quick search, detail loading (`load`), and stream extraction (`loadLinks`). A loaded response can be a movie or series; series responses contain episodes whose `data` is passed to `loadLinks`. Extraction reports links and subtitles via callbacks and supports a provider-specific video interceptor.
- [`APIRepository.kt`](https://github.com/recloudstream/cloudstream/blob/e2ac19251ee31eafdab4f8242527f3e700e42fe6/app/src/main/java/com/lagradost/cloudstream3/ui/APIRepository.kt)
  wraps provider calls with timeouts, safe error conversion and home-page/search/detail/link orchestration. Akashavani should adapt these results rather than invoke arbitrary provider callbacks from Compose directly.
- The `library` module's [README](https://github.com/recloudstream/cloudstream/blob/e2ac19251ee31eafdab4f8242527f3e700e42fe6/library/README.md)
  describes it as the extension API surface. It does **not** contain the Android `.cs3` loader or host runtime.

## Akashavani comparison

| Area | Akashavani | Reviewed CloudStream revision | Consequence |
|---|---|---|---|
| Android app | One `:app` application; Compose `MainActivity`; app ID `com.manistream.app` | Runtime is inside CloudStream's Android `:app`; separate `:library` and `:shared` modules | Keep Akashavani's application and launcher; the runtime must be integrated into the same APK. The library artifact alone is insufficient. |
| Toolchain | AGP 8.7.3, Kotlin 2.0.21, compile/target SDK 35, Java 17 | AGP 9.5.3, Kotlin 2.4.0, compile SDK 37, target SDK 36, Java 17 toolchain | Gradle/plugin/Kotlin/Compose/SDK upgrades and dependency alignment are needed or a compatible upstream revision must be pinned. |
| Player | Media3 1.5.1; Live TV creates Akashavani-owned ExoPlayer instances | Media3 1.9.3 and CloudStream-specific playback and link handling | Adapt extracted links, headers, subtitles and interceptors into Akashavani's Media3 path; do not launch CloudStream's player/activity. A single shared player is still a separate implementation task. |
| Network/security | Cleartext traffic disabled; Supabase anon catalogue and admin RLS | CloudStream app manifest permits cleartext and includes broader app permissions | Do not copy upstream manifest permissions wholesale. Keep admin-approved sources, HTTPS enforcement and hash verification; assess individual provider requirements. |
| Lifecycle/context | No custom `Application` class or CloudStream globals | `CloudStreamApp` initializes a global context, persistent settings, image/network helpers and crash handling; runtime code also references app resources and `MainActivity` hooks | The runtime's application/lifecycle dependencies need an explicit Akashavani host bridge and regression coverage. Copying `PluginManager` alone will not compile or behave correctly. |
| TV/language | Leanback launcher; playlist language/group data and current Android TV layout | Provider language is an IETF BCP 47 tag; plugin providers declare supported TV types | Preserve current TV navigation and language categories in the adapter and provider UI. |

## Selected integration architecture

1. Keep the existing `:app`, `applicationId`, Akashavani `MainActivity`, Compose navigation and administrator site as the only installed product. Do not add a CloudStream launcher or a second APK.
2. Pin an upstream CloudStream revision and integrate its **app-side runtime dependency closure** together with the official API and shared modules. A future internal Gradle runtime module is appropriate only after the app-side globals/resources have been explicitly bridged; simply depending on `:library` is not runtime integration.
3. Keep provider execution behind a runtime host service. It must load only packages whose repository/provider records are administrator-approved, recheck approval at installation/update, verify the expected hash, validate the package manifest and supported API revision, and unload revoked/removed providers.
4. Have viewer screens call the runtime's provider/repository APIs. Map home sections and search results into Akashavani catalogue rows, `LoadResponse` into movie/series detail views, episodes into episode selection, and extracted links/subtitles into the existing Akashavani Media3 playback path.
5. Keep administrator authentication and approval in the existing separate Supabase-backed admin surface. A checksum is integrity protection, not a signature, publisher identity or code sandbox.
6. Preserve GPL-3.0 notices and make the corresponding source/build changes available when distributing a combined application.

## Current implementation boundary

Akashavani currently exposes approved provider metadata and can download a package after rechecking approval and verifying its SHA-256. It does not parse the `.cs3` package manifest, load provider code, call `MainAPI`, render provider media details, extract streams or play those streams. No runtime or playback claim should be made until those paths are implemented and tested on a device with an approved compatible provider.
