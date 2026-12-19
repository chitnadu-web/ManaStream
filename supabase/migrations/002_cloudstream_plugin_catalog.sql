-- Centrally approved CloudStream plugin catalogue.
-- Plugin binaries remain executable Android code and are installed by the Android client runtime.
create table if not exists public.cloudstream_plugin_catalog (
  id uuid primary key default gen_random_uuid(),
  repository_name text not null,
  internal_name text not null,
  display_name text not null,
  description text not null default '',
  language text not null default 'unspecified',
  version integer not null,
  api_version integer not null,
  download_url text not null,
  sha256 text not null,
  enabled boolean not null default false,
  reviewed boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint cloudstream_plugin_https_url check (download_url ~ '^https://'),
  constraint cloudstream_plugin_sha256 check (sha256 ~ '^[A-Fa-f0-9]{64}$'),
  constraint cloudstream_plugin_version_positive check (version >= 0 and api_version >= 0),
  constraint cloudstream_plugin_unique_version unique (internal_name, version)
);

create index if not exists cloudstream_plugin_enabled_idx
  on public.cloudstream_plugin_catalog (enabled, display_name);

alter table public.cloudstream_plugin_catalog enable row level security;

drop policy if exists "Public can read approved enabled plugins" on public.cloudstream_plugin_catalog;
create policy "Public can read approved enabled plugins"
  on public.cloudstream_plugin_catalog
  for select to anon, authenticated
  using (enabled = true and reviewed = true);

drop policy if exists "Admins can manage CloudStream plugins" on public.cloudstream_plugin_catalog;
create policy "Admins can manage CloudStream plugins"
  on public.cloudstream_plugin_catalog
  for all to authenticated
  using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
  with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

grant select on public.cloudstream_plugin_catalog to anon, authenticated;
grant insert, update, delete on public.cloudstream_plugin_catalog to authenticated;
