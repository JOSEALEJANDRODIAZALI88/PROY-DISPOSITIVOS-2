-- Consent-based public profile photo. Only identity/name/activity are ever exposed;
-- no health data, private routes or coordinates are added here. Forward-only.
alter table public.social_profiles
  add column photo_name text,
  add column is_public boolean not null default false,
  add column photo_updated_at timestamptz,
  add constraint social_profiles_photo_name_fmt check (photo_name ~ '^[0-9a-f-]{36}\.jpg$');

-- Definer view: the migration role owns it, so the filter below is the only gate.
-- The base table keeps profile_self (owner-only SELECT); this is the public projection.
create view public.public_profiles with (security_invoker = false) as
select sp.user_id,
       sp.display_name,
       sp.photo_name,
       sp.photo_updated_at,
       coalesce(sum(e.points), 0)::bigint as total_points,
       count(e.id)::bigint as entries_count
  from public.social_profiles sp
  left join public.city_entries e on e.owner_id = sp.user_id
 where sp.is_public and sp.deletion_requested_at is null
 group by sp.user_id, sp.display_name, sp.photo_name, sp.photo_updated_at;
alter view public.public_profiles owner to current_user;
revoke all on public.public_profiles from public, anon, authenticated;
grant select on public.public_profiles to authenticated;

-- Visibility + photo metadata are a server-serialized decision, never a direct write.
-- The caller cannot pass a user id, points, health values or a storage path.
create function public.update_social_profile_visibility(p_is_public boolean, p_has_photo boolean)
returns void
language plpgsql security definer set search_path = '' as $$
declare v_deleting timestamptz;
begin
  if auth.uid() is null then raise exception 'Unauthorized'; end if;
  if p_is_public is null or p_has_photo is null then raise exception 'Invalid visibility'; end if;

  -- Same lock order as acceptance/deletion: Auth row first, then the profile row.
  perform 1 from auth.users where id = auth.uid() for update;
  if not found then raise exception 'Unauthorized'; end if;
  if exists (select 1 from private.account_deletion_receipts where owner_id = auth.uid())
    then raise exception 'Deletion pending'; end if;

  select deletion_requested_at into v_deleting from public.social_profiles
   where user_id = auth.uid() for update;
  if not found then raise exception 'Unauthorized'; end if;
  if v_deleting is not null then raise exception 'Deletion pending'; end if;

  update public.social_profiles
     set is_public = p_is_public,
         photo_name = case when p_has_photo then user_id::text || '.jpg' else null end,
         photo_updated_at = case when p_has_photo then now() else null end
   where user_id = auth.uid();
end $$;
revoke all on function public.update_social_profile_visibility(boolean,boolean) from public, anon, authenticated;
grant execute on function public.update_social_profile_visibility(boolean,boolean) to authenticated;

-- Private bucket: uploads only through the JWT-validated Edge function; SELECT is
-- either the owner's own object or a photo already published in an active profile.
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values ('profile-photos','profile-photos',false,2097152,array['image/jpeg'])
on conflict (id) do update set public = false, file_size_limit = 2097152,
  allowed_mime_types = array['image/jpeg'];

create policy profile_photo_read on storage.objects for select to authenticated using (
  bucket_id = 'profile-photos' and (
    name = ((select auth.uid())::text || '.jpg')
    or exists (select 1 from public.public_profiles pp where pp.photo_name = name)
  )
);

-- Service-side guard: even service_role writes must use a real UUID.jpg owned by an
-- active profile. No insert/update/delete policy exists for clients on this bucket.
create function private.guard_profile_photo_write() returns trigger
language plpgsql security definer set search_path = '' as $$
declare v_owner uuid; v_deleting timestamptz;
begin
  if new.bucket_id is distinct from 'profile-photos' then return new; end if;
  if new.name !~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.jpg$'
    then raise exception 'Invalid photo path'; end if;
  v_owner := left(new.name, 36)::uuid;

  select deletion_requested_at into v_deleting from public.social_profiles
   where user_id = v_owner for update;
  if not found or v_deleting is not null then raise exception 'Account unavailable'; end if;
  if exists (select 1 from private.account_deletion_receipts where owner_id = v_owner)
    then raise exception 'Account unavailable'; end if;
  return new;
end $$;
revoke all on function private.guard_profile_photo_write() from public, anon, authenticated;
create trigger guard_profile_photo_write before insert or update on storage.objects
for each row execute function private.guard_profile_photo_write();
