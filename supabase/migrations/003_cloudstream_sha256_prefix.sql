alter table public.cloudstream_plugin_catalog
  drop constraint if exists cloudstream_plugin_sha256;

alter table public.cloudstream_plugin_catalog
  add constraint cloudstream_plugin_sha256
  check (sha256 ~* '^(sha256-)?[a-f0-9]{64}$');
