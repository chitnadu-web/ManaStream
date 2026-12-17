# Akashavani admin

Static admin UI: open `admin/index.html` locally or deploy the `admin/` folder to a static host (for example GitHub Pages or Render Static Site).
Run the approval-control tests with `node --test admin/admin.test.cjs`.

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
5. The remote Supabase project has migrations `001_source_catalog.sql` through `004_cloudstream_repository_management.sql` applied. Keep these migration files checked in as the schema history; **do not run migration 004 again**.
6. `005_cloudstream_repository_enable_disable.sql` is prepared as a forward migration but has **not** been applied. Do not execute it until separately reviewed and approved.
7. Deploy `admin/index.html` as a static site. The Supabase project URL and publishable key in the page are public client settings; never put a service-role key in the page or Android app.

## CloudStream repository and plugin catalogues

`public.cloudstream_repository_catalog` is RLS-protected and manageable only by authenticated administrators. Migration 004 links plugin records to repositories with `repository_id` (`ON DELETE CASCADE`) and adds `authors`, `license`, and `license_url` to `public.cloudstream_plugin_catalog`. A reviewed plugin must have a repository link, a non-empty licence value, and an HTTPS licence/notice URL. Enabling an unreviewed plugin is rejected by a database constraint.

Migration 005 adds repository `enabled` state with a default of `false`. Adding the column also initializes existing repository rows to disabled. The intended behavior is to stop manifest discovery and refresh while disabled; this state does not disable or revoke already-approved plugin versions. Repository enablement must be enforced by the admin discovery/refresh client. Migration 005 does not alter plugin approvals or the existing repository deletion cascade.

The CloudStream plugin section stores centrally approved plugin-version metadata in `public.cloudstream_plugin_catalog`:
- repository label and provider internal/display names
- plugin version and CloudStream API version
- HTTPS `.cs3` download URL
- SHA-256 checksum
- repository link and licence/notice details
- reviewed and enabled flags

New plugin rows are disabled and unreviewed. Public/authenticated clients can read only rows where both `enabled` and `reviewed` are true. Only users with the server-controlled `app_metadata.role = admin` claim can manage rows.

The dashboard validates HTTPS URLs and SHA-256 values (64 hexadecimal characters, optionally prefixed with `sha256-`) before registration. The checksum must be calculated from the exact binary at the supplied download URL. Re-check it whenever a binary changes.

Register an approval repository before registering a plugin. To approve a legacy plugin missing repository or licence details, select its repository and enter its licence and HTTPS notice URL in the registration form, then use that plugin's approval button. Repository enable/disable controls appear only after migration 005 is separately approved and applied.

**Important:** repository metadata is not plugin approval. The Android app downloads and verifies approved `.cs3` packages but does not load or execute them. The pinned CloudStream source is not an integrated runtime. Do not enable plugins unless their provenance, licence, compatibility and stream rights have been reviewed.

## Security

- RLS is enabled on `source_catalog`, `cloudstream_repository_catalog`, and `cloudstream_plugin_catalog`.
- The repository table is restricted to authenticated administrators. Public/authenticated clients can read reviewed+enabled plugin records.
- `source_catalog` continues to serve M3U/XMLTV sources. It still permits legacy `CloudStream repository` rows, which are governed by its enabled-source public-read policy until those legacy rows and client paths are reconciled.
- Authenticated users with the server-controlled `app_metadata.role = admin` claim can manage records.
- Never grant admin based on user-editable `user_metadata`.
- Never place a Supabase service-role key in browser code or the Android APK.
- Only add playlists, feeds and providers you own or are authorised to use.

## App behaviour

The Android app fetches enabled M3U/EPG source entries and matches XMLTV now/next programmes to playlist channel IDs. The provider catalogue reads reviewed+enabled plugin records and rechecks approval and SHA-256 before storing a package privately. The Android repository browser reads enabled repository entries from `source_catalog`, as well as local saved sources. The admin-only repository catalogue is separate: its enable/disable setting does not control this legacy viewer discovery path.
