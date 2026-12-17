
-- Add an administrator-managed repository state.
-- Disabled repositories must not be used for manifest discovery or refresh.
-- This does not change or revoke plugin approvals.

ALTER TABLE public.cloudstream_repository_catalog
  ADD COLUMN IF NOT EXISTS enabled BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN public.cloudstream_repository_catalog.enabled IS
  'When false, exclude this repository from manifest discovery and refresh; existing plugin approvals remain unchanged.';

CREATE INDEX IF NOT EXISTS cloudstream_repository_enabled_name_idx
  ON public.cloudstream_repository_catalog (enabled, name);
