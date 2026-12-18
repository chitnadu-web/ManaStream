-- Public storage bucket for uploaded M3U / M3U8 playlists.
-- Run in the Supabase SQL Editor.

insert into storage.buckets (id, name, public)
values ('playlists', 'playlists', true)
on conflict (id) do update set public = true;

drop policy if exists "Public read playlists" on storage.objects;
create policy "Public read playlists" on storage.objects
  for select using (bucket_id = 'playlists');

drop policy if exists "Admins manage playlists" on storage.objects;
create policy "Admins manage playlists" on storage.objects
  for all to authenticated
  using (bucket_id = 'playlists' and (auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
  with check (bucket_id = 'playlists' and (auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');
