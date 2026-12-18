-- Allow only server-authorized administrators to manage access PINs.
-- Viewer clients continue to use the SECURITY DEFINER check_access RPC only.
alter table public.access_codes enable row level security;
alter table public.device_activations enable row level security;

drop policy if exists "Admins manage access codes" on public.access_codes;
create policy "Admins manage access codes"
  on public.access_codes
  for all
  to authenticated
  using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin')
  with check ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

drop policy if exists "Admins read device activations" on public.device_activations;
create policy "Admins read device activations"
  on public.device_activations
  for select
  to authenticated
  using ((auth.jwt() -> 'app_metadata' ->> 'role') = 'admin');

grant select, insert, update, delete on public.access_codes to authenticated;
grant select on public.device_activations to authenticated;

-- Keep direct viewer access blocked; check_access remains the only public validation path.
revoke all on public.access_codes from anon;
revoke all on public.device_activations from anon;
notify pgrst, 'reload schema';
