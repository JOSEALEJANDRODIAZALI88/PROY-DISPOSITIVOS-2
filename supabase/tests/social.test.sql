begin;
create extension if not exists pgtap with schema extensions;
set search_path = public, extensions;
select no_plan();
insert into auth.users(id,email) values
 ('10000000-0000-4000-8000-000000000001','social-a@pacefit.test'),
 ('20000000-0000-4000-8000-000000000002','social-b@pacefit.test'),
 ('30000000-0000-4000-8000-000000000003','social-c@pacefit.test'),
 ('40000000-0000-4000-8000-000000000004','social-d@pacefit.test');
insert into public.social_profiles(user_id,display_name) values
 ('10000000-0000-4000-8000-000000000001','Corredora A'),
 ('20000000-0000-4000-8000-000000000002','Corredor B'),
 ('30000000-0000-4000-8000-000000000003','Corredor C'),
 ('40000000-0000-4000-8000-000000000004','Corredor D');
select ok((select relrowsecurity from pg_class where oid='public.runner_live'::regclass),'presence RLS enabled');
select ok((select relrowsecurity from pg_class where oid='public.follows'::regclass),'follows RLS enabled');
select ok((select relrowsecurity from pg_class where oid='public.matches'::regclass),'matches RLS enabled');
select ok((select relrowsecurity from pg_class where oid='public.messages'::regclass),'messages RLS enabled');

set local role anon;
select throws_ok('select * from public.runner_live','42501',null,'anonymous cannot read live positions');
select throws_ok($$select public.publish_runner_position(0,0)$$,'42501',null,'anonymous cannot publish position');
select throws_ok($$select public.follow_user('20000000-0000-4000-8000-000000000002')$$,'42501',null,'anonymous cannot follow');
select throws_ok($$select public.send_moderated_message('10000000-0000-4000-8000-000000000001','00000000-0000-4000-8000-000000000000','Hola')$$,'42501',null,'anonymous cannot send messages');
reset role;

select set_config('request.jwt.claims','{"sub":"10000000-0000-4000-8000-000000000001","role":"authenticated"}',true);
set local role authenticated;
select lives_ok($$select * from public.publish_runner_position(-16.5006,-68.1506)$$,'A publishes position');
select is((select round(latitude::numeric,3) from public.runner_live where user_id='10000000-0000-4000-8000-000000000001'),-16.501::numeric,'latitude rounded to 3 decimals server-side');
select is((select round(longitude::numeric,3) from public.runner_live where user_id='10000000-0000-4000-8000-000000000001'),-68.151::numeric,'longitude rounded to 3 decimals server-side');
select throws_ok($$insert into public.runner_live(user_id,latitude,longitude) values('10000000-0000-4000-8000-000000000001',0,0)$$,'42501',null,'direct presence insert denied');
select throws_ok($$select public.publish_runner_position(91,0)$$,'P0001','Invalid position','invalid latitude rejected');
reset role;

select set_config('request.jwt.claims','{"sub":"20000000-0000-4000-8000-000000000002","role":"authenticated"}',true);
set local role authenticated;
select lives_ok($$select * from public.publish_runner_position(-16.505,-68.155)$$,'B publishes nearby position');
reset role;

select set_config('request.jwt.claims','{"sub":"30000000-0000-4000-8000-000000000003","role":"authenticated"}',true);
set local role authenticated;
select lives_ok($$select * from public.publish_runner_position(-16.600,-68.250)$$,'C publishes far position');
reset role;

select set_config('request.jwt.claims','{"sub":"10000000-0000-4000-8000-000000000001","role":"authenticated"}',true);
set local role authenticated;
select is((select count(*)::int from public.nearby_runners(-16.500,-68.150)),1,'nearby returns only runner inside 1500 m');
select is((select user_id from public.nearby_runners(-16.500,-68.150)),'20000000-0000-4000-8000-000000000002'::uuid,'nearby excludes self and far runner');
select ok((select distance_m from public.nearby_runners(-16.500,-68.150)) between 600 and 900,'distance is computed server-side');
reset role;
update public.runner_live set updated_at=now()-interval '61 seconds' where user_id='20000000-0000-4000-8000-000000000002';
select set_config('request.jwt.claims','{"sub":"10000000-0000-4000-8000-000000000001","role":"authenticated"}',true);
set local role authenticated;
select is((select count(*)::int from public.nearby_runners(-16.500,-68.150)),0,'expired position is hidden after 60 seconds');
reset role;
update public.runner_live set updated_at=now() where user_id='20000000-0000-4000-8000-000000000002';

select set_config('request.jwt.claims','{"sub":"10000000-0000-4000-8000-000000000001","role":"authenticated"}',true);
set local role authenticated;
select is((select status from public.follow_user('20000000-0000-4000-8000-000000000002')),'PENDING','A follow request starts pending');
select is((select count(*)::int from public.follows),1,'A sees own outgoing request');
select is((select direction from public.social_requests()),'OUTGOING','A sees outgoing request');
select throws_ok($$insert into public.follows(from_user,to_user,status) values('10000000-0000-4000-8000-000000000001','20000000-0000-4000-8000-000000000002','ACCEPTED')$$,'42501',null,'direct follow insert denied');
reset role;

select set_config('request.jwt.claims','{"sub":"20000000-0000-4000-8000-000000000002","role":"authenticated"}',true);
set local role authenticated;
select is((select direction from public.social_requests()),'INCOMING','B sees incoming request');
select is((select user_id from public.social_requests()),'10000000-0000-4000-8000-000000000001'::uuid,'incoming request identifies sender');
select is((select count(*)::int from public.my_matches()),0,'pending request does not create a match');
select lives_ok($$select * from public.respond_follow('10000000-0000-4000-8000-000000000001',false)$$,'B ignores request');
select is((select count(*)::int from public.my_matches()),0,'ignore does not create a match');
reset role;

select set_config('request.jwt.claims','{"sub":"10000000-0000-4000-8000-000000000001","role":"authenticated"}',true);
set local role authenticated;
select is((select count(*)::int from public.social_requests()),0,'sender cannot see ignored request');
select is((select count(*)::int from public.follows),0,'sender cannot read ignored row');
reset role;

select set_config('request.jwt.claims','{"sub":"30000000-0000-4000-8000-000000000003","role":"authenticated"}',true);
set local role authenticated;
select is((select status from public.follow_user('40000000-0000-4000-8000-000000000004')),'PENDING','C requests D');
reset role;
select set_config('request.jwt.claims','{"sub":"40000000-0000-4000-8000-000000000004","role":"authenticated"}',true);
set local role authenticated;
select lives_ok($$select * from public.respond_follow('30000000-0000-4000-8000-000000000003',true)$$,'D accepts C request');
select is((select status from public.follow_user('30000000-0000-4000-8000-000000000003')),'MATCHED','mutual follow creates match');
select is((select count(*)::int from public.my_matches()),1,'D sees one match');
select is((select display_name from public.my_matches()),'Corredor C','match returns the other public name');
select throws_ok($$insert into public.matches(user_a,user_b) values('30000000-0000-4000-8000-000000000003','40000000-0000-4000-8000-000000000004')$$,'42501',null,'direct match insert denied');
reset role;

select set_config('request.jwt.claims','{"sub":"30000000-0000-4000-8000-000000000003","role":"authenticated"}',true);
set local role authenticated;
select is((select count(*)::int from public.my_matches()),1,'C sees the same match');
select throws_ok($$select * from public.send_moderated_message('30000000-0000-4000-8000-000000000003',(select match_id from public.my_matches()),'Hola')$$,'42501',null,'authenticated cannot bypass AI moderation');
select throws_ok($$insert into public.messages(match_id,sender_id,body) values((select match_id from public.my_matches()),'30000000-0000-4000-8000-000000000003','Directo')$$,'42501',null,'direct message insert denied');
reset role;

set local role service_role;
select lives_ok($$select * from public.send_moderated_message('30000000-0000-4000-8000-000000000003',(select id from public.matches where user_a='30000000-0000-4000-8000-000000000003' and user_b='40000000-0000-4000-8000-000000000004'),'Hola, nos vemos en la ruta')$$,'trusted server inserts a moderated message');
select throws_ok($$select * from public.send_moderated_message('30000000-0000-4000-8000-000000000003',(select id from public.matches where user_a='30000000-0000-4000-8000-000000000003' and user_b='40000000-0000-4000-8000-000000000004'),'Mira https://ejemplo.test')$$,'P0001','Mensaje bloqueado por moderacion','server moderation blocks links');
reset role;

select set_config('request.jwt.claims','{"sub":"30000000-0000-4000-8000-000000000003","role":"authenticated"}',true);
set local role authenticated;
select is((select count(*)::int from public.messages),1,'participant reads own match messages');
reset role;

select set_config('request.jwt.claims','{"sub":"10000000-0000-4000-8000-000000000001","role":"authenticated"}',true);
set local role authenticated;
select is((select count(*)::int from public.messages),0,'outsider cannot read match messages');
reset role;
set local role service_role;
select throws_ok($$select * from public.send_moderated_message('10000000-0000-4000-8000-000000000001',(select id from public.matches where user_a='30000000-0000-4000-8000-000000000003' and user_b='40000000-0000-4000-8000-000000000004'),'Intruso')$$,'P0001','Match not found','outsider cannot send through the trusted function');
reset role;

select set_config('request.jwt.claims','{"sub":"30000000-0000-4000-8000-000000000003","role":"authenticated"}',true);
set local role authenticated;
select lives_ok($$select * from public.publish_runner_position(-16.000,-68.000)$$,'C publishes block-test position');

reset role;
select set_config('request.jwt.claims','{"sub":"40000000-0000-4000-8000-000000000004","role":"authenticated"}',true);
set local role authenticated;
select lives_ok($$select * from public.publish_runner_position(-16.001,-68.001)$$,'D publishes block-test position');
reset role;
select set_config('request.jwt.claims','{"sub":"30000000-0000-4000-8000-000000000003","role":"authenticated"}',true);
set local role authenticated;
select is((select count(*)::int from public.nearby_runners(-16.000,-68.000)),1,'D visible before block');
select lives_ok($$select public.block_user('40000000-0000-4000-8000-000000000004')$$,'C blocks D');
select is((select count(*)::int from public.my_matches()),0,'block deletes match');
select is((select count(*)::int from public.messages),0,'block deletes messages');
select is((select count(*)::int from public.runner_live),0,'block hides both live positions');
select is((select display_name from public.blocked_users()),'Corredor D','blocked list shows target');
select is((select count(*)::int from public.nearby_runners(-16.000,-68.000)),0,'blocked user is excluded from nearby');
reset role;

select set_config('request.jwt.claims','{"sub":"40000000-0000-4000-8000-000000000004","role":"authenticated"}',true);
set local role authenticated;
select is((select count(*)::int from public.nearby_runners(-16.000,-68.000)),0,'block works in both directions');
reset role;

select set_config('request.jwt.claims','{"sub":"30000000-0000-4000-8000-000000000003","role":"authenticated"}',true);
set local role authenticated;
select lives_ok($$select public.unblock_user('40000000-0000-4000-8000-000000000004')$$,'C unblocks D');
select is((select count(*)::int from public.blocked_users()),0,'unblock removes block row');
select is((select count(*)::int from public.my_matches()),0,'unblock does not restore deleted match');
reset role;

delete from auth.users where id='40000000-0000-4000-8000-000000000004';
select is((select count(*)::int from public.blocks where blocker_id='40000000-0000-4000-8000-000000000004' or blocked_id='40000000-0000-4000-8000-000000000004'),0,'account deletion cascades blocks');
select is((select count(*)::int from public.follows where from_user='40000000-0000-4000-8000-000000000004' or to_user='40000000-0000-4000-8000-000000000004'),0,'account deletion cascades follows');
select is((select count(*)::int from public.matches where user_a='40000000-0000-4000-8000-000000000004' or user_b='40000000-0000-4000-8000-000000000004'),0,'account deletion cascades matches');
select is((select count(*)::int from public.messages where sender_id='40000000-0000-4000-8000-000000000004'),0,'account deletion cascades messages');
select is((select count(*)::int from public.runner_live where user_id='40000000-0000-4000-8000-000000000004'),0,'account deletion cascades presence');
select * from finish();
rollback;
