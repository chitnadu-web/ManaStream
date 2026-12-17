-- Admin-managed CloudStream repository metadata.
-- Adding a repository does not approve its executable provider packages.

-- Existing approved rows need repository/licence metadata that cannot be
-- inferred safely from the legacy catalogue columns.
do $$
begin
  if exists (
    select 1
    from public.cloudstream_plugin_catalog
    where reviewed or (enabled and not reviewed)
  ) then
    raise exception 'Migration 004 requires legacy reviewed/enabled plugin rows to be reconciled before applying it.';
  end if;
end;
$$;

create table if not exists public.cloudstream_repository_catalog (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  manifest_url text not null unique,
  description text not null default '',
  manifest_version integer not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

alter table public.cloudstream_repository_catalog
  drop constraint if exists cloudstream_repository_https_url,
  drop constraint if exists cloudstream_repository_manifest_version;

alter table public.cloudstream_repository_catalog
  add constraint cloudstream_repository_https_url check (
    manifest_url ~* '^https://(([a-z0-9]([a-z0-9-]*[a-z0-9])?)(\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)*|\[[0-9a-f:.]+\])(:[0-9]{1,5})?([/?#][^[:space:]]*)?$'
  ),
  add constraint cloudstream_repository_manifest_version check (manifest_version > 0);

alter table public.cloudstream_repository_catalog enable row level security;

-- Remove any pre-existing permissive policies before installing the sole admin policy.
do $$
declare
  existing_policy record;
begin
  for existing_policy in
    select policyname
    from pg_policies
    where schemaname = 'public'
      and tablename = 'cloudstream_repository_catalog'
  loop
    execute format(
      'drop policy %I on public.cloudstream_repository_catalog',
      existing_policy.policyname
    );
  end loop;
end;
$$;

create policy "Admins can manage CloudStream repositories"
  on public.cloudstream_repository_catalog
  for all to authenticated
  using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
  with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

grant select, insert, update, delete
  on public.cloudstream_repository_catalog to authenticated;

alter table public.cloudstream_plugin_catalog
  add column if not exists repository_id uuid
    references public.cloudstream_repository_catalog(id) on delete cascade,
  add column if not exists authors text not null default '',
  add column if not exists license text not null default '',
  add column if not exists license_url text not null default '';

create index if not exists cloudstream_plugin_repository_idx
  on public.cloudstream_plugin_catalog (repository_id, internal_name, version);

alter table public.cloudstream_plugin_catalog
  drop constraint if exists cloudstream_plugin_enabled_requires_review,
  drop constraint if exists cloudstream_plugin_review_requirements;

alter table public.cloudstream_plugin_catalog
  add constraint cloudstream_plugin_enabled_requires_review
    check (not enabled or reviewed),
  add constraint cloudstream_plugin_review_requirements
    check (
      not reviewed or (
        repository_id is not null
        and btrim(license) <> ''
        and license_url ~* '^https://'
      )
    );
