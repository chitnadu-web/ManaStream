create table if not exists public.access_codes (
  code text primary key,
  note text not null default '',
  enabled boolean not null default true,
  expires_at timestamptz,
  max_devices integer not null default 1 check (max_devices > 0),
  created_at timestamptz not null default now()
);

create table if not exists public.device_activations (
  code text not null references public.access_codes(code) on delete cascade,
  device_id text not null,
  activated_at timestamptz not null default now(),
  primary key (code, device_id)
);

-- No policies: the tables are unreachable from the app. Manage them in the Supabase table editor.
alter table public.access_codes enable row level security;
alter table public.device_activations enable row level security;

create or replace function public.check_access(p_code text, p_device text)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
  c public.access_codes%rowtype;
  used integer;
begin
  select * into c from public.access_codes where upper(code) = upper(trim(p_code));
  if not found then return 'invalid'; end if;
  if not c.enabled then return 'disabled'; end if;
  if c.expires_at is not null and c.expires_at < now() then return 'expired'; end if;
  if exists (select 1 from public.device_activations where code = c.code and device_id = p_device) then
    return 'ok';
  end if;
  select count(*) into used from public.device_activations where code = c.code;
  if used >= c.max_devices then return 'device_limit'; end if;
  insert into public.device_activations (code, device_id) values (c.code, p_device);
  return 'ok';
end;
$$;

revoke all on function public.check_access(text, text) from public;
grant execute on function public.check_access(text, text) to anon, authenticated;

notify pgrst, 'reload schema';
