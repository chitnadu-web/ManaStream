-- Canonical playlist categories for Vinodham.
-- Existing rows are preserved; legacy values are normalised into General.
alter table public.source_catalog alter column category set default 'Telugu';
update public.source_catalog
set category = case lower(trim(category))
  when 'telugu' then 'Telugu' when 'hindi' then 'Hindi' when 'english' then 'English'
  when 'tamil' then 'Tamil' when 'kannada' then 'Kannada' when 'malayalam' then 'Malayalam'
  when 'sports' then 'Sports' else 'General' end;
alter table public.source_catalog drop constraint if exists source_catalog_category_check;
alter table public.source_catalog add constraint source_catalog_category_check
  check (category in ('Telugu','Hindi','English','Tamil','Kannada','Malayalam','Sports','General'));
create index if not exists source_catalog_enabled_category_idx
  on public.source_catalog (enabled, category, name);
