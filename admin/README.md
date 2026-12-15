# Akashavani admin

Static admin UI: open `admin/index.html` locally or deploy the `admin/` folder to a static host (for example GitHub Pages or Render Static Site).

## Supabase setup

1. Create an account in Supabase Auth (or invite the intended administrator).
2. Confirm the email if email confirmation is enabled.
3. In the Supabase SQL Editor, replace the placeholder email below with that exact account email and run:

```sql
update auth.users
set raw_app_meta_data =
  coalesce(raw_app_meta_data, '{}'::jsonb) || '{"role":"admin"}'::jsonb
where email = 'YOUR_ADMIN_EMAIL';
```

4. Sign out and sign back in to refresh the JWT. The dashboard checks `app_metadata.role = admin`.
5. Run migrations in order: `001_source_catalog.sql`, `002_cloudstream_plugin_catalog.sql`, then `003_cloudstream_sha256_prefix.sql`.
6. Deploy `admin/index.html` as a static site. The Supabase project URL and publishable key in the page are public client settings; never put a service-role key in the page or Android app.

## Central CloudStream plugin catalogue

The CloudStream plugin section stores centrally approved plugin-version metadata in `public.cloudstream_plugin_catalog`:
- repository label and provider internal/display names
- plugin version and CloudStream API version
- HTTPS `.cs3` download URL
- SHA-256 checksum
- reviewed and enabled flags

New rows are disabled and unreviewed. An administrator must use **Review & enable** to publish a plugin version to clients. Public/authenticated clients can read only rows where both `enabled` and `reviewed` are true. Only users with the server-controlled `app_metadata.role = admin` claim can manage rows.

The dashboard validates HTTPS URLs and SHA-256 values (64 hexadecimal characters, optionally prefixed with `sha256-`) before registration. The checksum must be calculated from the exact binary at the supplied download URL. Re-check it whenever a binary changes.

**Important:** this is the central approval/metadata layer, not a CloudStream plugin execution service. The current Android viewer reads only reviewed and enabled records and can download a `.cs3` package into private app storage after checking its SHA-256 checksum. It does not install, load or execute the package; a compatible CloudStream runtime and client-side provider integration are still required before approved providers can run. Do not enable plugins unless their provenance, licence, compatibility and stream rights have been reviewed.

## Security

- RLS is enabled on both catalogue tables.
- Anonymous and authenticated clients can read enabled M3U/EPG/repository sources and reviewed+enabled plugin records only.
- Authenticated users with the server-controlled `app_metadata.role = admin` claim can manage records.
- Never grant admin based on user-editable `user_metadata`.
- Never place a Supabase service-role key in browser code or the Android APK.
- Only add playlists, feeds and providers you own or are authorised to use.

## App behaviour

The Android app fetches enabled M3U/EPG source entries and matches XMLTV now/next programmes to playlist channel IDs. The viewer provider catalogue reads the separately managed reviewed+enabled plugin records and verifies downloads against the recorded SHA-256. It does not execute provider packages.
