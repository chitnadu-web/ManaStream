create table if not exists public.app_updates (
  id bigint generated always as identity primary key,
  version_code integer not null unique,
  version_name text not null,
  apk_url text not null check (apk_url ~* '^https://'),
  notes text not null default '',
  created_at timestamptz not null default now()
);

alter table public.app_updates enable row level security;

create policy "Anyone can read app updates" on public.app_updates
  for select using (true);

create policy "Admins manage app updates" on public.app_updates
  for all using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
  with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

grant select on public.app_updates to anon, authenticated;
grant insert, update, delete on public.app_updates to authenticated;

notify pgrst, 'reload schema';
