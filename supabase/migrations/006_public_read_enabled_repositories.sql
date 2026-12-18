-- The app reads the repository list from the backend instead of hard-coding it.
-- Only enabled repositories are visible to the app; admins still manage all rows.
drop policy if exists "Public can read enabled CloudStream repositories" on public.cloudstream_repository_catalog;
create policy "Public can read enabled CloudStream repositories"
  on public.cloudstream_repository_catalog
  for select to anon, authenticated
  using (enabled = true);

grant select on public.cloudstream_repository_catalog to anon;
