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
  started_ms bigint not null,
  duration_ms integer not null,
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

create index zone_requests_time on private.zone_meter_requests(user_id, started_ms);

create function public.submit_zone_leg(
  p_cell text, p_delta_lat double precision, p_delta_lng double precision,
  p_started bigint, p_duration integer,
  p_request_id uuid
) returns table(cell_id text, week date, meters double precision)
language plpgsql security definer set search_path = '' as $$
declare
  v_user uuid := auth.uid();
  v_lat integer;
  v_lng integer;
  v_meters double precision;
  v_now bigint := floor(extract(epoch from now()) * 1000)::bigint;
  v_week date := public.zone_week();
  v_total double precision;
begin
  if v_user is null then raise exception 'Unauthorized'; end if;
  if p_cell is null or p_cell !~ '^-?[0-9]{1,6}_-?[0-9]{1,6}$' then
    raise exception 'Invalid cell';
  end if;
  v_lat := split_part(p_cell,'_',1)::integer;
  v_lng := split_part(p_cell,'_',2)::integer;
  if v_lat not between -90000 and 90000 or v_lng not between -180000 and 179999
     or p_cell <> v_lat::text || '_' || v_lng::text then raise exception 'Invalid cell'; end if;
  if p_started is null or p_started not between 0 and v_now
     or p_duration is null or p_duration not between 1 and 15000
     or p_started + p_duration > v_now then raise exception 'Invalid interval'; end if;
  if p_delta_lat is null or p_delta_lat not between 0 and 0.002
     or p_delta_lng is null or p_delta_lng not between 0 and 180 then raise exception 'Invalid displacement'; end if;
  v_meters := 6371000 * sqrt(radians(p_delta_lat)^2 +
     (radians(p_delta_lng) * cos(radians((v_lat + 0.5) / 1000.0)))^2);
  if v_meters <= 0 or v_meters > p_duration * 0.0101 then
    raise exception 'Invalid displacement';
  end if;
  if p_request_id is null then raise exception 'Missing request id'; end if;
  perform 1 from public.social_profiles
    where user_id = v_user and deletion_requested_at is null for update;
  if not found then raise exception 'Account unavailable'; end if;
  if date_trunc('week', to_timestamp(p_started / 1000.0) at time zone 'America/La_Paz')::date <> v_week then
    return query select p_cell, v_week, 0::double precision;
    return;
  end if;
  if exists(select 1 from private.zone_meter_requests r where r.user_id=v_user
      and r.started_ms between p_started-15000 and p_started+p_duration
      and r.started_ms < p_started+p_duration and r.started_ms+r.duration_ms > p_started
      and r.request_id <> p_request_id) then raise exception 'Overlapping interval'; end if;
  insert into private.zone_meter_requests(request_id, user_id, cell_id, meters, week, started_ms, duration_ms)
     values (p_request_id, v_user, p_cell, v_meters, v_week,p_started,p_duration)
    on conflict (user_id, request_id) do nothing;
  if found then
    insert into public.zone_scores(cell_id, user_id, week, meters)
       values (p_cell, v_user, v_week, v_meters)
      on conflict on constraint zone_scores_pkey do update
        set meters = public.zone_scores.meters + excluded.meters, updated_at = now();
  end if;
  select z.meters into v_total from public.zone_scores z
     where z.cell_id = p_cell and z.user_id = v_user and z.week = v_week;
  return query select p_cell, v_week, coalesce(v_total, 0);
end $$;
revoke all on function public.submit_zone_leg(text,double precision,double precision,bigint,integer,uuid) from public, anon;
grant execute on function public.submit_zone_leg(text,double precision,double precision,bigint,integer,uuid) to authenticated;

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
revoke all on public.zone_owners, public.zone_weekly_ranking from public, anon, authenticated;
grant select on public.zone_owners to authenticated;
grant select on public.zone_weekly_ranking to authenticated;
grant all on public.zone_scores, private.zone_meter_requests to service_role;
grant usage on schema private to service_role;
create policy zone_scores_read on public.zone_scores for select to authenticated using (true);
