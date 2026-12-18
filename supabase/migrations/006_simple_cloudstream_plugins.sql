-- Simple CloudStream plugin list: the admin pastes a repository link, picks plugins,
-- and the app installs the picked plugins automatically.
create table if not exists public.cs_plugins (
  id uuid primary key default gen_random_uuid(),
  internal_name text not null unique,
  display_name text not null,
  description text not null default '',
  language text not null default '',
  version integer not null default 0,
  download_url text not null,
  repo_url text not null default '',
  tab text not null default 'Movies',
  enabled boolean not null default true,
  created_at timestamptz not null default now(),
  constraint cs_plugins_https check (download_url ~ '^https://'),
  constraint cs_plugins_tab check (tab in ('Movies', 'Series', 'Sports', 'Live TV'))
);

alter table public.cs_plugins enable row level security;

drop policy if exists "Public can read enabled plugins" on public.cs_plugins;
create policy "Public can read enabled plugins"
  on public.cs_plugins for select to anon, authenticated
  using (enabled = true);

drop policy if exists "Admins manage plugins" on public.cs_plugins;
create policy "Admins manage plugins"
  on public.cs_plugins for all to authenticated
  using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
  with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

grant select on public.cs_plugins to anon, authenticated;
grant insert, update, delete on public.cs_plugins to authenticated;
