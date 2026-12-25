# Unified provider catalogue for Vinodham

## Goal

Bring the Telugu channel catalogue, M3U playlists, official watch pages, and reviewed provider integrations into one Android TV browsing experience without mixing their underlying source formats.

## Important compatibility boundary

CloudStream repository manifests describe CloudStream extensions. Their plugin binaries are **not** directly installable in Vinodham and must not be treated as ordinary Android plugins. This project records repository metadata only. Each candidate provider must be inspected and, where appropriate, reimplemented as a native Vinodham source adapter. Never execute third-party plugin code inside the app without a separate security design and review.

## Unified content model

All source adapters should map authorised items into one app-level model:

- `id`: stable source-qualified identifier
- `title`, `description`, `posterUrl`, `backdropUrl`
- `contentType`: movie, series, live_tv, sports, documentary, anime, radio
- `language`: BCP-47 / ISO language code (te, hi, en, ta, kn, ml)
- `category`, `year`, `genres`
- `sourceId`, `sourceName`
- `playback`: authorised URL or native playback reference; never store scraped protected URLs
- `availability`: unverified, available, unavailable, blocked
- `rightsStatus`: unknown, authorised, restricted, prohibited
- `lastCheckedAt`

## Source groups

1. **Telugu channel directory** — consume the separate Vinodham Telugu channel dataset. Channel metadata and official watch-page links are not proof that a direct stream is available.
2. **M3U/M3U8** — parse playlists supplied by the admin and map channel metadata to the unified model. Keep playlist files separate by language/category.
3. **CloudStream repositories** — use `config/cloudstream-repositories.json` as a discovery and review registry only. Fetch manifests server-side or during an admin review, validate schema/HTTPS/host allowlists, deduplicate plugin IDs and versions, and store review results.
4. **Native provider adapters** — implement one adapter at a time after checking the provider's terms, licence, code, dependencies, endpoint security and rights.
5. **Official watch pages** — open the broadcaster's own page/app where direct playback is not authorised or technically supported.

## Unified Android TV catalogue

- One Home screen can mix rows/cards from Movies, Live TV, Sports and other types.
- Keep language filters (Telugu, Hindi, English, Tamil, Kannada, Malayalam) and content-type filters.
- Do not create one page per repository. Aggregate approved results across adapters and deduplicate by stable IDs / canonical metadata.
- Keep provider/source attribution visible in details and diagnostics.
- Exclude disabled, unreviewed, unauthorised, unavailable or blocked sources from playback results.
- Remote-first focus navigation, 10-foot typography and minimal clicks remain UI requirements.

## Review workflow

1. Add repository URL to the registry as disabled.
2. Fetch the manifest over HTTPS with timeouts and size limits.
3. Validate manifest structure and plugin metadata.
4. Inspect source code, dependencies, permissions and network destinations.
5. Determine whether the provider accesses authorised content and whether redistribution/use is permitted.
6. Implement a native adapter for permitted sources; do not bundle CloudStream plugin binaries.
7. Test playback and stability on Android TV / Fire TV targets.
8. Mark the individual adapter as approved only after evidence is recorded.

## References

- CloudStream's public repository index: https://www.cloudstream-app.com/en/blog/all-repos-list.html
- Official CloudStream extensions: https://github.com/recloudstream/extensions
- CNC Verse: https://github.com/NivinCNC/CNCVerse-Cloud-Stream-Extension
- Phisher: https://github.com/phisher98/cloudstream-extensions-phisher
- Megix / CSX: https://github.com/SaurabhKaperwan/CSX
- CS Karma: https://github.com/Kraptor123/Cs-Karma

The repository index is a discovery source, not a certification of safety, availability, legality, or playback success.
