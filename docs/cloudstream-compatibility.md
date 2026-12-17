# CloudStream runtime compatibility report

Reviewed the pinned CloudStream 4.5.4 source at commit
[`91652da9203cd566648f1eaf27cac4e5f12c7a61`](https://github.com/recloudstream/cloudstream/tree/91652da9203cd566648f1eaf27cac4e5f12c7a61).

## Runtime and plugin interfaces

- [`PluginManager.kt`](https://github.com/recloudstream/cloudstream/blob/91652da9203cd566648f1eaf27cac4e5f12c7a61/app/src/main/java/com/lagradost/cloudstream3/plugins/PluginManager.kt)
  is app-side runtime code. It recognizes `.cs3` and `.zip` files, marks the file read-only, constructs a `PathClassLoader` with the host application's classloader as its parent, reads `manifest.json`, loads `pluginClassName`, instantiates a `BasePlugin`, registers it, and calls its load hook. This runs provider code in the host process; it is not a sandbox.
- [`BasePlugin.kt`](https://github.com/recloudstream/cloudstream/blob/91652da9203cd566648f1eaf27cac4e5f12c7a61/library/src/commonMain/kotlin/com/lagradost/cloudstream3/plugins/BasePlugin.kt)
  defines `registerMainAPI`, `registerExtractorAPI`, `load` and `beforeUnload`. The Android app's [`Plugin.kt`](https://github.com/recloudstream/cloudstream/blob/91652da9203cd566648f1eaf27cac4e5f12c7a61/app/src/main/java/com/lagradost/cloudstream3/plugins/Plugin.kt)
  adds the `Context`-based load hook and optional plugin resources.
- The `.cs3` manifest is read from the package and includes `pluginClassName`; CloudStream uses package `version` and `requiresResources` values during loading. The plugin API version in repository metadata is not an adequate runtime compatibility check by itself.
- [`RepositoryManager.kt`](https://github.com/recloudstream/cloudstream/blob/91652da9203cd566648f1eaf27cac4e5f12c7a61/app/src/main/java/com/lagradost/cloudstream3/plugins/RepositoryManager.kt)
  parses repository manifests with `name`, `description`, `manifestVersion` and `pluginLists`. Each plugin-list entry includes fields such as `url`, `internalName`, `name`, `version`, `apiVersion`, `language`, `fileSize` and `fileHash`. The official checksum format is `sha256-` followed by 64 hex characters. Its repository downloader accepts an optional expected hash and atomically moves the downloaded file into the extensions directory.
- [`MainAPI.kt`](https://github.com/recloudstream/cloudstream/blob/91652da9203cd566648f1eaf27cac4e5f12c7a61/library/src/commonMain/kotlin/com/lagradost/cloudstream3/MainAPI.kt)
  defines provider language and supported media types, home-page sections (`mainPage`/`getMainPage`), paginated and quick search, detail loading (`load`), and stream extraction (`loadLinks`). A loaded response can be a movie or series; series responses contain episodes whose `data` is passed to `loadLinks`. Extraction reports links and subtitles via callbacks and supports a provider-specific video interceptor.
- [`APIRepository.kt`](https://github.com/recloudstream/cloudstream/blob/91652da9203cd566648f1eaf27cac4e5f12c7a61/app/src/main/java/com/lagradost/cloudstream3/ui/APIRepository.kt)
  wraps provider calls with timeouts, safe error conversion and home-page/search/detail/link orchestration. Akashavani should adapt these results rather than invoke arbitrary provider callbacks from Compose directly.
- The `library` module supplies the extension API surface, but does **not** contain the Android `.cs3` loader or host runtime. The app-side `loadPlugin` function is private and the public loading paths include unapproved local or online plugin discovery, so they cannot be wired directly to the approval gate.

## Akashavani comparison

| Area | Akashavani | Reviewed CloudStream revision | Consequence |
|---|---|---|---|
| Android app | One `:app` application; Compose `MainActivity`; app ID `com.akashavani.app` | Runtime is inside CloudStream's Android `:app`; API is in `:library` | Keep Akashavani's application and launcher; the runtime must be integrated into the same APK. The library artifact alone is insufficient. |
| Toolchain | AGP 8.7.3, Kotlin 2.0.21, compile/target SDK 35, Java 17 | AGP 8.9.2, Kotlin 2.1.10, compile/target SDK 35 | Configure the upstream plugins, version catalogue and repositories, then validate dependency and ABI compatibility. |
| Player | Media3 1.5.1; Live TV creates Akashavani-owned ExoPlayer instances | Media3 1.6.1 and CloudStream-specific playback and link handling | Adapt extracted links, headers, subtitles and interceptors into Akashavani's Media3 path; do not launch CloudStream's player/activity. A single shared player is still a separate implementation task. |
| Network/security | Cleartext traffic disabled; Supabase anon catalogue and admin RLS | CloudStream app manifest permits cleartext and includes broader app permissions | Do not copy upstream manifest permissions wholesale. Keep admin-approved sources, HTTPS enforcement and hash verification; assess individual provider requirements. |
| Lifecycle/context | The provider screen initializes the API context and an empty registry; no loader is present | `AcraApplication` initializes global context and persistent settings; runtime code also references app resources and `MainActivity` hooks | The runtime's application/lifecycle dependencies need an explicit Akashavani host bridge and regression coverage. Copying `PluginManager` alone will not compile or behave correctly. |
| TV/language | Leanback launcher; playlist language/group data and current Android TV layout | Provider language is an IETF BCP 47 tag; plugin providers declare supported TV types | Preserve current TV navigation and language categories in the adapter and provider UI. |

## Selected integration architecture

1. Keep the existing `:app`, `applicationId`, Akashavani `MainActivity`, Compose navigation and administrator site as the only installed product. Do not add a CloudStream launcher or a second APK.
2. Integrate the pinned API module and isolate the app-side loader and its dependency closure behind an internal host bridge, preserving upstream package and binary signatures. Align the Gradle plugins and dependency catalogue, bridge the context, registries, settings and resource loading, and remove or disable the upstream automatic local/online loading entry points.
3. Keep provider execution behind a runtime host service. Before every load, obtain an authoritative record for both plugin approval and repository enablement, download to private storage, check SHA-256, validate the package manifest and compatibility, and make the package read-only before loading. Fail closed if approval cannot be established. Reconcile revocations during a session and stop the host process when required; unloading cannot reliably stop threads or undo actions by in-process code.
4. Have viewer screens call the runtime's provider APIs with cancellation and bounded timeouts. Map `MainAPI` home and search results into catalogue rows, `LoadResponse` into movie/series detail views, and episode data into `loadLinks`. Map `ExtractorLink` URLs, type, headers, referer and provider interceptor, plus `SubtitleFile` entries, to a lifecycle-managed Media3 player; support HLS, DASH and track selection without changing the existing Live TV path.
5. Keep administrator authentication and approval in the existing separate Supabase-backed admin surface. A checksum is integrity protection, not a signature, publisher identity or code sandbox.
6. Preserve GPL-3.0 notices and make the corresponding source/build changes available when distributing a combined application.

### Approval policy prerequisite

The public plugin policy in migration 002 checks `reviewed` and `enabled` on the plugin only. Migration 004 makes repository rows administrator-only, and migration 005 adds repository state without changing plugin approval or public visibility. Consequently an anonymous Android client cannot establish that an approved plugin's repository is enabled, and a repository disable alone does not revoke a plugin. A separately reviewed forward migration or trusted backend endpoint must expose a minimal eligibility result enforcing both conditions, without granting viewer access to admin controls. Migration 005 is not applied by this integration; deployment must be coordinated and verified separately.

### Build investigation

- The pinned upstream API module builds independently with `./gradlew -p vendor/cloudstream :library:assembleDebug` using Android SDK 35.
- Directly including that module without build changes fails because `com.codingfeline.buildkonfig` has no configured plugin version in the host build. The host now supplies the upstream plugin versions, `libs` catalogue, repositories and Dokka V2 mode. The build reports a Kotlin/AGP compatibility warning. Including the API does not supply the app-side loader or approval enforcement.
- The empty-registry API initialization is covered by a Robolectric test; it is not a device or provider execution test. A read-only catalogue request during this investigation returned no approved plugins. No approved package or connected Android device was available to verify provider execution, extraction or playback.

## Current implementation boundary

Akashavani exposes approved provider metadata and can download a package after rechecking approval and verifying its SHA-256. The provider screen initializes CloudStream's API context and empty registry and validates the package manifest using the pinned API's manifest model. It does not load provider code, call provider `MainAPI` methods, render provider media details, extract streams or play those streams. No provider execution or playback claim should be made until those paths are implemented and tested on a device with an approved compatible provider.
