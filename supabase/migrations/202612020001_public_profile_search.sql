create function public.search_public_profiles(p_name text)
returns table(user_id uuid, display_name text, photo_name text)
language sql stable security definer set search_path = '' as $$
  select p.user_id, p.display_name, p.photo_name
  from public.social_profiles p
  where auth.uid() is not null
    and p.user_id <> auth.uid()
    and p.is_public and p.deletion_requested_at is null
    and char_length(btrim(p_name)) between 2 and 60
    and strpos(lower(p.display_name), lower(btrim(p_name))) > 0
    and not private.blocked_pair(auth.uid(), p.user_id)
  order by lower(p.display_name), p.user_id
  limit 20;
$$;
revoke all on function public.search_public_profiles(text) from public, anon;
grant execute on function public.search_public_profiles(text) to authenticated;
