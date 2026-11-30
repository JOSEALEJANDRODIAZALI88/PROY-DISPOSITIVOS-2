create table public.runner_live (
  user_id uuid primary key references auth.users(id) on delete cascade,
  latitude double precision not null check (latitude between -90 and 90),
  longitude double precision not null check (longitude between -180 and 180),
  updated_at timestamptz not null default now()
);
create index runner_live_fresh on public.runner_live(updated_at);

create table public.blocks (
  blocker_id uuid not null references auth.users(id) on delete cascade,
  blocked_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (blocker_id, blocked_id),
  check (blocker_id <> blocked_id)
);
create index blocks_blocked on public.blocks(blocked_id);

create table public.follows (
  from_user uuid not null references auth.users(id) on delete cascade,
  to_user uuid not null references auth.users(id) on delete cascade,
  status text not null default 'PENDING' check (status in ('PENDING', 'ACCEPTED', 'IGNORED')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  primary key (from_user, to_user),
  check (from_user <> to_user)
);
create index follows_incoming on public.follows(to_user, status);

create table public.matches (
  id uuid primary key default gen_random_uuid(),
  user_a uuid not null references auth.users(id) on delete cascade,
  user_b uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  unique (user_a, user_b),
  check (user_a < user_b)
);
create index matches_other on public.matches(user_b);

create table public.messages (
  id uuid primary key default gen_random_uuid(),
  match_id uuid not null references public.matches(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 500),
  created_at timestamptz not null default now()
);
create index messages_match_time on public.messages(match_id, created_at, id);

alter table public.runner_live enable row level security;
alter table public.blocks enable row level security;
alter table public.follows enable row level security;
alter table public.matches enable row level security;
alter table public.messages enable row level security;

revoke all on public.runner_live, public.blocks, public.follows, public.matches, public.messages
  from public, anon, authenticated;
grant select on public.runner_live, public.blocks, public.follows, public.matches, public.messages
  to authenticated;
grant all on public.runner_live, public.blocks, public.follows, public.matches, public.messages
  to service_role;

create policy runner_live_self on public.runner_live for select to authenticated
using (user_id = (select auth.uid()));
create policy blocks_self on public.blocks for select to authenticated
using (blocker_id = (select auth.uid()));
create policy follows_participant on public.follows for select to authenticated
using ((from_user = (select auth.uid()) and status <> 'IGNORED') or to_user = (select auth.uid()));
create policy matches_participant on public.matches for select to authenticated
using ((select auth.uid()) in (user_a, user_b));
create policy messages_participant on public.messages for select to authenticated
using (exists (
  select 1 from public.matches m
  where m.id = messages.match_id and (select auth.uid()) in (m.user_a, m.user_b)
));

create function private.active_social_user(p_user uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select p_user is not null and exists(
    select 1 from public.social_profiles where user_id = p_user and deletion_requested_at is null
  );
$$;
revoke all on function private.active_social_user(uuid) from public, anon, authenticated;

create function private.blocked_pair(p_a uuid, p_b uuid) returns boolean
language sql stable security definer set search_path = '' as $$
  select exists(
    select 1 from public.blocks
    where (blocker_id = p_a and blocked_id = p_b) or (blocker_id = p_b and blocked_id = p_a)
  );
$$;
revoke all on function private.blocked_pair(uuid, uuid) from public, anon, authenticated;

create function private.ensure_match(p_a uuid, p_b uuid) returns uuid
language plpgsql security definer set search_path = '' as $$
declare v_low uuid; v_high uuid; v_id uuid;
begin
  if p_a is null or p_b is null or p_a = p_b then raise exception 'Invalid pair'; end if;
  if not private.active_social_user(p_a) or not private.active_social_user(p_b) then
    raise exception 'Account unavailable';
  end if;
  if private.blocked_pair(p_a, p_b) then raise exception 'Blocked'; end if;
  if p_a < p_b then v_low := p_a; v_high := p_b; else v_low := p_b; v_high := p_a; end if;
  insert into public.matches(user_a, user_b) values(v_low, v_high)
  on conflict(user_a, user_b) do update set user_a = excluded.user_a
  returning id into v_id;
  return v_id;
end $$;
revoke all on function private.ensure_match(uuid, uuid) from public, anon, authenticated;

create function private.message_allowed(p_body text) returns boolean
language sql immutable set search_path = '' as $$
  select char_length(btrim(p_body)) between 1 and 500
    and btrim(p_body) !~ '[[:cntrl:]]'
    and btrim(p_body) !~* '(https?://|www\\.)'
    and btrim(p_body) !~* '[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}'
    and btrim(p_body) !~ '(\\+?[0-9][0-9 ()-]{6,}[0-9])';
$$;
revoke all on function private.message_allowed(text) from public, anon, authenticated;

create function public.publish_runner_position(p_latitude double precision, p_longitude double precision)
returns table(latitude double precision, longitude double precision, expires_at timestamptz)
language plpgsql security definer set search_path = '' as $$
declare v_user uuid := auth.uid(); v_lat double precision; v_lng double precision;
begin
  if v_user is null then raise exception 'Unauthorized'; end if;
  if p_latitude is null or p_longitude is null then raise exception 'Missing position'; end if;
  if p_latitude not between -90 and 90 or p_longitude not between -180 and 180 then
    raise exception 'Invalid position';
  end if;
  if not private.active_social_user(v_user) then raise exception 'Account unavailable'; end if;
  v_lat := round(p_latitude::numeric, 3)::double precision;
  v_lng := round(p_longitude::numeric, 3)::double precision;
  insert into public.runner_live(user_id, latitude, longitude, updated_at)
  values(v_user, v_lat, v_lng, now())
  on conflict(user_id) do update set latitude = excluded.latitude, longitude = excluded.longitude,
    updated_at = excluded.updated_at;
  return query select v_lat, v_lng, now() + interval '60 seconds';
end $$;
revoke all on function public.publish_runner_position(double precision, double precision) from public, anon;
grant execute on function public.publish_runner_position(double precision, double precision) to authenticated;

create function public.clear_runner_position() returns void
language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is null then raise exception 'Unauthorized'; end if;
  delete from public.runner_live where user_id = auth.uid();
end $$;
revoke all on function public.clear_runner_position() from public, anon;
grant execute on function public.clear_runner_position() to authenticated;

create function public.nearby_runners(p_latitude double precision, p_longitude double precision)
returns table(user_id uuid, display_name text, distance_m double precision,
  latitude double precision, longitude double precision, updated_at timestamptz)
language plpgsql security definer set search_path = '' as $$
declare v_me uuid := auth.uid();
begin
  if v_me is null then raise exception 'Unauthorized'; end if;
  if p_latitude is null or p_longitude is null then raise exception 'Missing position'; end if;
  if p_latitude not between -90 and 90 or p_longitude not between -180 and 180 then
    raise exception 'Invalid position';
  end if;
  if not private.active_social_user(v_me) then raise exception 'Account unavailable'; end if;
  return query
  select s.user_id, s.display_name, s.distance_m, s.latitude, s.longitude, s.updated_at
  from (
    select r.user_id, p.display_name,
      6371000 * 2 * asin(sqrt(
        power(sin(radians(r.latitude - p_latitude) / 2), 2) +
        cos(radians(p_latitude)) * cos(radians(r.latitude)) *
        power(sin(radians(r.longitude - p_longitude) / 2), 2)
      )) as distance_m,
      r.latitude, r.longitude, r.updated_at
    from public.runner_live r
    join public.social_profiles p on p.user_id = r.user_id and p.deletion_requested_at is null
    where r.user_id <> v_me
      and r.updated_at > now() - interval '60 seconds'
      and not private.blocked_pair(v_me, r.user_id)
  ) s
  where s.distance_m <= 1500
  order by s.distance_m, s.user_id
  limit 100;
end $$;
revoke all on function public.nearby_runners(double precision, double precision) from public, anon;
grant execute on function public.nearby_runners(double precision, double precision) to authenticated;

create function public.follow_user(p_target uuid) returns table(status text, match_id uuid)
language plpgsql security definer set search_path = '' as $$
declare v_me uuid := auth.uid(); v_reverse text; v_match uuid;
begin
  if v_me is null then raise exception 'Unauthorized'; end if;
  if p_target is null or p_target = v_me then raise exception 'Invalid target'; end if;
  if not private.active_social_user(v_me) or not private.active_social_user(p_target) then
    raise exception 'Account unavailable';
  end if;
  if private.blocked_pair(v_me, p_target) then raise exception 'Blocked'; end if;
  select f.status into v_reverse from public.follows f
    where f.from_user = p_target and f.to_user = v_me for update;
  if v_reverse in ('PENDING', 'ACCEPTED') then
    insert into public.follows(from_user, to_user, status, updated_at)
    values(v_me, p_target, 'ACCEPTED', now())
    on conflict(from_user, to_user) do update set status = 'ACCEPTED', updated_at = now();
    update public.follows set status = 'ACCEPTED', updated_at = now()
      where from_user = p_target and to_user = v_me and public.follows.status = 'PENDING';
    v_match := private.ensure_match(v_me, p_target);
    return query select 'MATCHED'::text, v_match;
  else
    insert into public.follows(from_user, to_user, status, updated_at)
    values(v_me, p_target, 'PENDING', now())
    on conflict(from_user, to_user) do update set status = 'PENDING', updated_at = now();
    return query select 'PENDING'::text, null::uuid;
  end if;
end $$;
revoke all on function public.follow_user(uuid) from public, anon;
grant execute on function public.follow_user(uuid) to authenticated;

create function public.respond_follow(p_from uuid, p_accept boolean) returns table(match_id uuid)
language plpgsql security definer set search_path = '' as $$
declare v_me uuid := auth.uid(); v_match uuid;
begin
  if v_me is null then raise exception 'Unauthorized'; end if;
  if p_from is null or p_from = v_me then raise exception 'Invalid target'; end if;
  if not private.active_social_user(v_me) then raise exception 'Account unavailable'; end if;
  perform 1 from public.follows where from_user = p_from and to_user = v_me and status = 'PENDING' for update;
  if not found then raise exception 'Request not found'; end if;
  if not p_accept then
    update public.follows set status = 'IGNORED', updated_at = now()
      where from_user = p_from and to_user = v_me;
    return query select null::uuid;
    return;
  end if;
  update public.follows set status = 'ACCEPTED', updated_at = now()
    where from_user = p_from and to_user = v_me;
  if exists(select 1 from public.follows where from_user = v_me and to_user = p_from and status = 'ACCEPTED') then
    v_match := private.ensure_match(v_me, p_from);
  end if;
  return query select v_match;
end $$;
revoke all on function public.respond_follow(uuid, boolean) from public, anon;
grant execute on function public.respond_follow(uuid, boolean) to authenticated;

create function public.social_requests()
returns table(direction text, user_id uuid, display_name text, status text, created_at timestamptz)
language plpgsql security definer set search_path = '' as $$
declare v_me uuid := auth.uid();
begin
  if v_me is null then raise exception 'Unauthorized'; end if;
  if not private.active_social_user(v_me) then raise exception 'Account unavailable'; end if;
  return query
  select q.direction, q.user_id, q.display_name, q.status, q.created_at
  from (
    select 'INCOMING'::text as direction, f.from_user as user_id, p.display_name, f.status, f.created_at
    from public.follows f join public.social_profiles p on p.user_id = f.from_user
    where f.to_user = v_me and f.status = 'PENDING'
      and p.deletion_requested_at is null and not private.blocked_pair(v_me, f.from_user)
    union all
    select 'OUTGOING'::text, f.to_user, p.display_name, f.status, f.created_at
    from public.follows f join public.social_profiles p on p.user_id = f.to_user
    where f.from_user = v_me and f.status = 'PENDING'
      and p.deletion_requested_at is null and not private.blocked_pair(v_me, f.to_user)
  ) q
  order by q.created_at, q.user_id;
end $$;
revoke all on function public.social_requests() from public, anon;
grant execute on function public.social_requests() to authenticated;

create function public.my_matches()
returns table(match_id uuid, user_id uuid, display_name text, created_at timestamptz)
language plpgsql security definer set search_path = '' as $$
declare v_me uuid := auth.uid();
begin
  if v_me is null then raise exception 'Unauthorized'; end if;
  if not private.active_social_user(v_me) then raise exception 'Account unavailable'; end if;
  return query
  select m.id, case when m.user_a = v_me then m.user_b else m.user_a end,
    p.display_name, m.created_at
  from public.matches m
  join public.social_profiles p on p.user_id = case when m.user_a = v_me then m.user_b else m.user_a end
  where v_me in (m.user_a, m.user_b) and p.deletion_requested_at is null
    and not private.blocked_pair(v_me, p.user_id)
  order by m.created_at desc, m.id;
end $$;
revoke all on function public.my_matches() from public, anon;
grant execute on function public.my_matches() to authenticated;

create function public.blocked_users()
returns table(user_id uuid, display_name text)
language plpgsql security definer set search_path = '' as $$
declare v_me uuid := auth.uid();
begin
  if v_me is null then raise exception 'Unauthorized'; end if;
  return query
  select b.blocked_id, p.display_name
  from public.blocks b left join public.social_profiles p on p.user_id = b.blocked_id
  where b.blocker_id = v_me
  order by p.display_name nulls last, b.blocked_id;
end $$;
revoke all on function public.blocked_users() from public, anon;
grant execute on function public.blocked_users() to authenticated;

create function public.block_user(p_target uuid) returns void
language plpgsql security definer set search_path = '' as $$
declare v_me uuid := auth.uid();
begin
  if v_me is null then raise exception 'Unauthorized'; end if;
  if p_target is null or p_target = v_me then raise exception 'Invalid target'; end if;
  if not private.active_social_user(v_me) then raise exception 'Account unavailable'; end if;
  insert into public.blocks(blocker_id, blocked_id) values(v_me, p_target)
  on conflict(blocker_id, blocked_id) do nothing;
  delete from public.follows
    where (from_user = v_me and to_user = p_target) or (from_user = p_target and to_user = v_me);
  delete from public.matches
    where (user_a = least(v_me, p_target) and user_b = greatest(v_me, p_target));
  delete from public.runner_live where user_id in (v_me, p_target);
end $$;
revoke all on function public.block_user(uuid) from public, anon;
grant execute on function public.block_user(uuid) to authenticated;

create function public.unblock_user(p_target uuid) returns void
language plpgsql security definer set search_path = '' as $$
begin
  if auth.uid() is null then raise exception 'Unauthorized'; end if;
  delete from public.blocks where blocker_id = auth.uid() and blocked_id = p_target;
end $$;
revoke all on function public.unblock_user(uuid) from public, anon;
grant execute on function public.unblock_user(uuid) to authenticated;

create function public.send_message(p_match_id uuid, p_body text)
returns table(id uuid, created_at timestamptz)
language plpgsql security definer set search_path = '' as $$
declare v_me uuid := auth.uid(); v_body text; v_new_id uuid; v_created timestamptz;
begin
  if v_me is null then raise exception 'Unauthorized'; end if;
  if not private.active_social_user(v_me) then raise exception 'Account unavailable'; end if;
  perform 1 from public.matches m
    where m.id = p_match_id and v_me in (m.user_a, m.user_b) for update;
  if not found then raise exception 'Match not found'; end if;
  v_body := btrim(p_body);
  if not private.message_allowed(v_body) then raise exception 'Mensaje bloqueado por moderacion'; end if;
  insert into public.messages(match_id, sender_id, body)
  values(p_match_id, v_me, v_body) returning messages.id, messages.created_at into v_new_id, v_created;
  return query select v_new_id, v_created;
end $$;
revoke all on function public.send_message(uuid, text) from public, anon;
grant execute on function public.send_message(uuid, text) to authenticated;
