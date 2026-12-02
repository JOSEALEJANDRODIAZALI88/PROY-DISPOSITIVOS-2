begin;
create extension if not exists pgtap with schema extensions;
set search_path = public, extensions;
select no_plan();
-- Synthetic GPS displacements; the production RPC accepts no distance or user id.
create function pg_temp.leg(sample_m integer, offset_s integer, request uuid)
returns table(cell_id text, week date, meters double precision)
language sql security invoker as $$
 select * from public.submit_zone_leg('0_0', degrees(sample_m / 6371000.0), 0,
   (extract(epoch from now())::bigint - offset_s)*1000, 12000, request)
$$;

insert into auth.users(id,email) values
 ('a0000000-0000-4000-8000-000000000001','zone-a@pacefit.test'),
 ('b0000000-0000-4000-8000-000000000002','zone-b@pacefit.test'),
 ('c0000000-0000-4000-8000-000000000003','zone-c@pacefit.test');
insert into public.social_profiles(user_id,display_name) values
 ('a0000000-0000-4000-8000-000000000001','Zona A'),
 ('b0000000-0000-4000-8000-000000000002','Zona B'),
 ('c0000000-0000-4000-8000-000000000003','Zona C');

select ok((select relrowsecurity from pg_class where oid='public.zone_scores'::regclass),'zone RLS enabled');
select ok((select relrowsecurity from pg_class where oid='private.zone_meter_requests'::regclass),'zone request RLS enabled');
select is(public.zone_week(), date_trunc('week', now() at time zone 'America/La_Paz')::date,'week starts on Monday in La Paz');

set local role anon;
select throws_ok($$select * from pg_temp.leg(10,60,'10000000-0000-4000-8000-000000000001')$$,'42501',null,'anon cannot add zone meters');
select throws_ok('select * from public.zone_scores','42501',null,'anon cannot read zone scores');
select throws_ok('select * from public.zone_owners','42501',null,'anon cannot read zone owners');
reset role;

select set_config('request.jwt.claims','{"sub":"a0000000-0000-4000-8000-000000000001","role":"authenticated"}',true);
set local role authenticated;
select is((select cell_id from pg_temp.leg(100,60,'a0000000-0000-4000-8000-000000000011')),'0_0','server accepts coarse cell and plausible displacement');
select is((select meters::numeric from public.zone_scores where user_id='a0000000-0000-4000-8000-000000000001' and cell_id='0_0'),100.0,'first leg credited');
select * from pg_temp.leg(100,60,'a0000000-0000-4000-8000-000000000011');
select is((select meters::numeric from public.zone_scores where user_id='a0000000-0000-4000-8000-000000000001' and cell_id='0_0'),100.0,'repeated request is idempotent');
select throws_ok($$insert into public.zone_scores(cell_id,user_id,week,meters) values('0_0','a0000000-0000-4000-8000-000000000001',public.zone_week(),999)$$,'42501',null,'direct insert denied');
select throws_ok($$update public.zone_scores set meters=999 where user_id='a0000000-0000-4000-8000-000000000001'$$,'42501',null,'direct update denied');
select throws_ok($$select * from pg_temp.leg(200,30,'a0000000-0000-4000-8000-000000000012')$$,'P0001','Invalid displacement','implausible speed rejected');
select throws_ok($$select * from pg_temp.leg(10,60,'a0000000-0000-4000-8000-000000000013')$$,'P0001','Overlapping interval','same time cannot be credited twice');
select throws_ok('select * from private.zone_meter_requests','42501',null,'authenticated cannot read private request ledger');
select set_config('request.jwt.claims','{"sub":"b0000000-0000-4000-8000-000000000002","role":"authenticated"}',true);
select * from pg_temp.leg(100,60,'b0000000-0000-4000-8000-000000000021');
select is((select count(*)::int from public.zone_owners where cell_id='0_0' and disputed),2,'tie is visible as disputed for both leaders');
select set_config('request.jwt.claims','{"sub":"c0000000-0000-4000-8000-000000000003","role":"authenticated"}',true);
select * from pg_temp.leg(20,60,'a0000000-0000-4000-8000-000000000011');
select is((select meters::numeric from public.zone_scores where user_id='c0000000-0000-4000-8000-000000000003' and cell_id='0_0'),20.0,'request identifiers are scoped per user');
select is((select meters::numeric from public.zone_scores where user_id='a0000000-0000-4000-8000-000000000001' and cell_id='0_0'),100.0,'other user shared request did not change owner');
select set_config('request.jwt.claims','{"sub":"b0000000-0000-4000-8000-000000000002","role":"authenticated"}',true);
select * from pg_temp.leg(50,30,'b0000000-0000-4000-8000-000000000022');
select is((select meters::numeric from public.zone_owners where cell_id='0_0' and not disputed),150.0,'new leader owns the cell');
select is((select count(*)::int from public.zone_owners where cell_id='0_0'),1,'only the leader remains in owners');

reset role;
insert into public.zone_scores(cell_id,user_id,week,meters)
 values('0_0','a0000000-0000-4000-8000-000000000001',public.zone_week()-7,999);
select set_config('request.jwt.claims','{"sub":"a0000000-0000-4000-8000-000000000001","role":"authenticated"}',true);
set local role authenticated;
select is((select meters::numeric from public.zone_weekly_ranking where user_id='a0000000-0000-4000-8000-000000000001'),100.0,'previous week is excluded from current ranking');
select is((select count(*)::int from public.zone_owners where cell_id='0_0' and week=public.zone_week()-7),0,'previous week is excluded from current owners');
reset role;

select * from finish();
rollback;
