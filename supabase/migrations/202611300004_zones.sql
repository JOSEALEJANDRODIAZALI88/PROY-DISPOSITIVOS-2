create table public.zone_scores (
  cell_id text not null check (cell_id ~ '^-?[0-9]+_-?[0-9]+$'),
  user_id uuid not null references auth.users(id) on delete cascade,
  week date not null,
  meters double precision not null check (meters > 0),
  updated_at timestamptz not null default now(),
  primary key (cell_id, user_id, week)
);
create index zone_scores_week on public.zone_scores(week);
create index zone_scores_user on public.zone_scores(user_id);

create table private.zone_meter_requests (
  request_id uuid not null,
  user_id uuid not null references auth.users(id) on delete cascade,
  cell_id text not null,
  meters double precision not null check (meters > 0 and meters <= 500),
  week date not null,
  created_at timestamptz not null default now(),
  primary key (user_id, request_id)
);

create function public.zone_week() returns date
language sql stable set search_path = '' as $$
  select date_trunc('week', now() at time zone 'America/La_Paz')::date;
$$;
revoke all on function public.zone_week() from public, anon, authenticated;
grant execute on function public.zone_week() to authenticated, service_role;

create function private.zone_cell(p_latitude double precision, p_longitude double precision) returns text
language sql immutable set search_path = '' as $$
  select floor(p_latitude / 0.001)::bigint::text || '_' || floor(p_longitude / 0.001)::bigint::text;
$$;
revoke all on function private.zone_cell(double precision, double precision) from public, anon, authenticated;

create function public.add_zone_meters(
  p_latitude double precision,
  p_longitude double precision,
  p_meters double precision,
  p_request_id uuid
) returns table(cell_id text, week date, meters double precision)
language plpgsql security definer set search_path = '' as $$
declare
  v_user uuid := auth.uid();
  v_cell text;
  v_week date := public.zone_week();
  v_total double precision;
begin
  if v_user is null then raise exception 'Unauthorized'; end if;
  if p_latitude is null or p_longitude is null or
     p_latitude not between -90 and 90 or p_longitude not between -180 and 180 then
    raise exception 'Invalid coordinates';
  end if;
  if p_meters is null or p_meters <= 0 or p_meters > 500 then
    raise exception 'Meters must be greater than 0 and at most 500';
  end if;
  if p_request_id is null then raise exception 'Missing request id'; end if;
  perform 1 from public.social_profiles
    where user_id = v_user and deletion_requested_at is null for update;
  if not found then raise exception 'Account unavailable'; end if;
  v_cell := private.zone_cell(p_latitude, p_longitude);
  insert into private.zone_meter_requests(request_id, user_id, cell_id, meters, week)
    values (p_request_id, v_user, v_cell, p_meters, v_week)
    on conflict (user_id, request_id) do nothing;
  if found then
    insert into public.zone_scores(cell_id, user_id, week, meters)
      values (v_cell, v_user, v_week, p_meters)
      on conflict on constraint zone_scores_pkey do update
        set meters = public.zone_scores.meters + excluded.meters, updated_at = now();
  end if;
  select z.meters into v_total from public.zone_scores z
    where z.cell_id = v_cell and z.user_id = v_user and z.week = v_week;
  return query select v_cell, v_week, coalesce(v_total, 0);
end $$;
revoke all on function public.add_zone_meters(double precision, double precision, double precision, uuid) from public, anon;
grant execute on function public.add_zone_meters(double precision, double precision, double precision, uuid) to authenticated;

create view public.zone_owners with (security_invoker = true) as
with ranked as (
  select z.cell_id, z.week, z.user_id, z.meters,
         max(z.meters) over (partition by z.cell_id) as top
  from public.zone_scores z
  where z.week = public.zone_week()
)
select r.cell_id, r.week, r.user_id, r.meters,
       (count(*) over (partition by r.cell_id) > 1) as disputed
from ranked r where r.meters = r.top;

create view public.zone_weekly_ranking with (security_invoker = true) as
select z.user_id, z.week, sum(z.meters) as meters, count(distinct z.cell_id) as cells
from public.zone_scores z
where z.week = public.zone_week()
group by z.user_id, z.week
order by meters desc, z.user_id;

alter table public.zone_scores enable row level security;
alter table private.zone_meter_requests enable row level security;
revoke all on public.zone_scores from anon, authenticated;
grant select on public.zone_scores to authenticated;
grant select on public.zone_owners to authenticated;
grant select on public.zone_weekly_ranking to authenticated;
grant all on public.zone_scores, private.zone_meter_requests to service_role;
grant usage on schema private to service_role;
create policy zone_scores_read on public.zone_scores for select to authenticated using (true);
