# Akashavani source admin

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
5. Deploy `admin/index.html` as a static site. The Supabase project URL and publishable key in the page are public client settings; never put a service-role key in the page or Android app.

## Security

- RLS is enabled on `public.source_catalog`.
- Anonymous and authenticated clients can read enabled rows only.
- Authenticated users with the server-controlled `app_metadata.role = admin` claim can manage rows.
- Never grant admin based on user-editable `user_metadata`.
- Only add playlists and feeds you own or are authorised to use.

## App behaviour

The Android Source Manager fetches enabled catalogue rows from Supabase when opened and can refresh them manually. This first integration displays remote catalogue entries; it does not automatically turn arbitrary catalogue records into playable streams. Playback and feed parsing are separate features.
