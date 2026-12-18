-- Per-PIN content assignment. A PIN with restricted = false keeps seeing everything (existing behaviour).
-- A restricted PIN only sees the playlists / repositories (source_catalog) and plugins (cs_plugins) assigned to it.
alter table public.access_codes add column if not exists restricted boolean not null default false;

create table if not exists public.access_code_sources (
  code text not null references public.access_codes(code) on delete cascade on update cascade,
  source_id uuid not null references public.source_catalog(id) on delete cascade,
  primary key (code, source_id)
);

create table if not exists public.access_code_plugins (
  code text not null references public.access_codes(code) on delete cascade on update cascade,
  plugin_id uuid not null references public.cs_plugins(id) on delete cascade,
  primary key (code, plugin_id)
);

alter table public.access_code_sources enable row level security;
alter table public.access_code_plugins enable row level security;

drop policy if exists "Admins manage code sources" on public.access_code_sources;
create policy "Admins manage code sources" on public.access_code_sources
  for all to authenticated
  using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
  with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

drop policy if exists "Admins manage code plugins" on public.access_code_plugins;
create policy "Admins manage code plugins" on public.access_code_plugins
  for all to authenticated
  using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
  with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

grant select, insert, update, delete on public.access_code_sources to authenticated;
grant select, insert, update, delete on public.access_code_plugins to authenticated;
revoke all on public.access_code_sources from anon;
revoke all on public.access_code_plugins from anon;

-- The app reads only its own PIN's assignment through this function.
create or replace function public.get_access_assignments(p_code text)
returns json
language plpgsql
security definer
set search_path = public
as $$
declare
  c public.access_codes%rowtype;
begin
  select * into c from public.access_codes where upper(code) = upper(trim(p_code));
  if not found or not c.enabled or (c.expires_at is not null and c.expires_at < now()) then
    return json_build_object('restricted', true, 'source_ids', '[]'::json, 'plugin_ids', '[]'::json);
  end if;
  return json_build_object(
    'restricted', c.restricted,
    'source_ids', coalesce((select json_agg(source_id) from public.access_code_sources where code = c.code), '[]'::json),
    'plugin_ids', coalesce((select json_agg(plugin_id) from public.access_code_plugins where code = c.code), '[]'::json)
  );
end;
$$;

revoke all on function public.get_access_assignments(text) from public;
grant execute on function public.get_access_assignments(text) to anon, authenticated;

notify pgrst, 'reload schema';
