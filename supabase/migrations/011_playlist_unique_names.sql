-- One M3U playlist per (category, name). Additive and non-destructive:
-- the index is only created when no duplicates exist; otherwise a notice lists them
-- so you can rename or remove them manually, then re-run this file.
do $$
begin
  if exists (
    select 1 from public.source_catalog
    where type = 'M3U / M3U8'
    group by category, lower(name)
    having count(*) > 1
  ) then
    raise notice 'Duplicate M3U playlists exist in source_catalog; unique index not created. Resolve duplicates and re-run.';
  else
    create unique index if not exists source_catalog_m3u_unique_idx
      on public.source_catalog (category, lower(name))
      where type = 'M3U / M3U8';
  end if;
end $$;
