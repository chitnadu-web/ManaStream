-- Akashavani remote source catalogue
-- Run this migration in the Supabase SQL Editor for project nwktssfkyqtxgqmthpwe.

create table if not exists public.source_catalog (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  url text not null,
  type text not null check (type in ('M3U / M3U8', 'JSON catalogue', 'XMLTV EPG')),
  category text not null default 'General',
  enabled boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint source_catalog_https_url check (url ~ '^https://')
);

create index if not exists source_catalog_enabled_idx
  on public.source_catalog (enabled, name);

alter table public.source_catalog enable row level security;

-- App users can read enabled entries only.
drop policy if exists "Public can read enabled sources" on public.source_catalog;
create policy "Public can read enabled sources"
  on public.source_catalog
  for select
  to anon, authenticated
  using (enabled = true);

-- Only authenticated users explicitly assigned admin in app_metadata can manage sources.
drop policy if exists "Admins can manage source catalogue" on public.source_catalog;
create policy "Admins can manage source catalogue"
  on public.source_catalog
  for all
  to authenticated
  using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
  with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

grant select on public.source_catalog to anon, authenticated;
grant insert, update, delete on public.source_catalog to authenticated;
