-- The key that a code by e-mail opens, letting somebody in without that code, and challenges in seconds.
insert into auth.users (id, email) select ('00000000-0000-0000-0000-00000000000' || x)::uuid, x || '@test.invalid' from unnest(array['a', 'b', 'c', 'f']) x;
insert into app.moderator values ('00000000-0000-0000-0000-00000000000f');
create function pg_temp.id(who text) returns uuid language sql as $$ select ('00000000-0000-0000-0000-00000000000' || who)::uuid $$;
-- Somebody who signed in with [way] so many minutes ago.
create function pg_temp.as_(who text, way text default 'password', minutes integer default 0) returns void language sql as $$
    select set_config('request.jwt.claims', json_build_object('sub', pg_temp.id(who), 'role', 'authenticated',
        'amr', json_build_array(json_build_object('method', way, 'timestamp', extract(epoch from now() - make_interval(mins => minutes))::bigint)))::text, true)
$$;
create function pg_temp.key(letter text) returns text language sql as $$ select encode(convert_to(repeat(letter, 32), 'UTF8'), 'base64') $$;
create function pg_temp.person(who text) returns jsonb language sql as $$ select x from jsonb_array_elements(public.admin_people(who || '@test.invalid', 0)) x $$;
grant execute on all functions in schema pg_temp to anon, authenticated;

set local role anon;
select pg_temp.refused('select public.key_open()', 'a stranger gets no key');
select pg_temp.refused('select public.key_kept()', 'and does not learn who has one');
select pg_temp.refused(format('select public.key_keep(%L, null)', pg_temp.key('x')), 'and leaves none');
set local role authenticated;
select pg_temp.as_('a', 'otp');
select pg_temp.check(not public.key_kept() and public.key_open() is null, 'nobody has a key to begin with');
select pg_temp.refused('select public.key_keep(''c2hvcnQ='', null)', 'something that is not a key is refused');
select pg_temp.refused('select public.key_keep(null, null)', 'and so is nothing');
select public.key_keep(pg_temp.key('a'), 'CODE-a');
select pg_temp.as_('b', 'otp');
select public.key_keep(pg_temp.key('b'), 'CODE-b');
select pg_temp.refused('select * from app.kept_key', 'nobody reads the keys directly');
select pg_temp.refused('select app.key_lock()', 'nor what they are locked with');
select pg_temp.refused('select * from vault.decrypted_secrets', 'not from where that is kept either');
select pg_temp.check(public.key_open() ->> 'key' = pg_temp.key('b'), 'a code from an e-mail opens only the own key');
select pg_temp.check(public.key_open() ->> 'code' = 'CODE-b', 'together with the recovery code');
select pg_temp.as_('a', 'otp', 14);
select pg_temp.check(public.key_open() ->> 'key' = pg_temp.key('a'), 'for a quarter of an hour');
select pg_temp.as_('a', 'otp', 16);
select pg_temp.check(public.key_kept() and public.key_open() is null, 'and not longer');
select pg_temp.as_('a', 'password');
select pg_temp.check(public.key_kept() and public.key_open() is null, 'a password alone opens nothing');
select pg_temp.as_('a', 'oauth');
select pg_temp.check(public.key_open() is null, 'and neither does an account of another company');
select pg_temp.become(pg_temp.id('a')::text);
select pg_temp.check(public.key_open() is null, 'nor a session that does not say how it was opened');
reset role;
select pg_temp.check((select bool_and(position(convert_to(pg_temp.key(chr(97 + (k.user_id = pg_temp.id('b'))::int)), 'UTF8') in k.locked) = 0) from app.kept_key k), 'the table itself does not show a key');

-- An admin lets somebody in one time, without losing anything.
set local role authenticated;
select public.push_items(jsonb_build_array(pg_temp.item(1, '000000000000010-0000-aaaaaaaa')));
select pg_temp.refused(format('select public.admin_let_in(%L)', pg_temp.id('b')), 'only an admin lets somebody in');
select pg_temp.as_('f');
select pg_temp.check(pg_temp.person('a') @> '{"kept": true}' and pg_temp.person('c') @> '{"kept": false}', 'an admin sees who gets in with an e-mail');
select public.key_keep(pg_temp.key('f'), 'CODE-f');
select pg_temp.refused(format('select public.admin_let_in(%L)', pg_temp.id('f')), 'and does not help the own account');
select pg_temp.check(public.key_open() is null, 'which stays closed');
select public.admin_let_in(pg_temp.id('a'));
select pg_temp.as_('b');
select pg_temp.check(public.key_open() is null, 'letting one person in opens nothing for another');
select pg_temp.as_('a');
select pg_temp.check(public.key_open() ->> 'key' = pg_temp.key('a'), 'who is let in needs no code');
select pg_temp.check(public.key_open() is null, 'one time');
select pg_temp.check((select count(*) from public.pull_items(0, 10)) = 1, 'and what was stored is still there');
reset role;
update app.kept_key set pass_until = now() - interval '1 minute' where user_id = pg_temp.id('a');
select pg_temp.check((select string_agg(h.kind, ' ') from app.help h) = 'let_in', 'the help is written down');
set local role authenticated;
select pg_temp.check(public.key_open() is null, 'and it does not stay possible for ever');

-- Back to the recovery code.
select public.key_forget();
select pg_temp.as_('a', 'otp');
select pg_temp.check(not public.key_kept() and public.key_open() is null, 'a key can be taken away again');
select pg_temp.as_('b', 'otp');
select pg_temp.check(public.key_open() ->> 'key' = pg_temp.key('b'), 'only the own one');
select public.key_keep(pg_temp.key('c'), 'CODE-c');
select pg_temp.check(public.key_open() ->> 'key' = pg_temp.key('c'), 'a new key takes the place of the old one');
select public.delete_account();
reset role;
select pg_temp.check(not exists (select from app.kept_key k where k.user_id = pg_temp.id('b')), 'the key goes together with the account');

-- Seconds.
create function pg_temp.plan(more jsonb) returns jsonb language sql as $$
    select jsonb_build_object('measure', 'reps', 'what', 'Plank', 'timed', true, 'mode', 'each', 'target', 60, 'starts', current_date, 'period', 'day', 'periods', 30) || more
$$;
create function pg_temp.start(more jsonb) returns uuid language sql as $$ select public.challenge_create(pg_temp.plan(more), '{}') $$;
create function pg_temp.mine(id uuid) returns jsonb language sql as $$ select c from jsonb_array_elements(public.social_state() -> 'challenges') c where c ->> 'id' = id::text $$;
grant execute on all functions in schema pg_temp to authenticated;
create temp table made (name text, id uuid);
grant all on made to authenticated;
set local role authenticated;
select pg_temp.as_('a');
select public.social_join('Anna', false);
insert into made select 'plank', pg_temp.start('{"target": 600}');
insert into made select 'pushups', pg_temp.start('{"what": "Push-ups", "timed": false, "target": 500}');
insert into made select 'old', public.challenge_create(pg_temp.plan('{"target": 20}') - 'timed', '{}');
select pg_temp.check((select pg_temp.mine(id) @> '{"measure": "reps", "timed": true, "target": 600}' from made where name = 'plank'), 'ten minutes a day, and an older app still reads what it is');
select pg_temp.check((select bool_and(pg_temp.mine(id) @> '{"timed": false}') from made where name in ('pushups', 'old')), 'push-ups are counted as before');
select pg_temp.refused('select pg_temp.start(''{"target": 601}'')', 'longer than that is too much');
select pg_temp.refused('select pg_temp.start(''{"timed": false, "target": 501}'')', 'and push-ups keep their own limit');
select pg_temp.refused('select pg_temp.start(''{"measure": "steps", "what": null, "target": 5000}'')', 'steps have no seconds');
select pg_temp.refused('select pg_temp.start(''{"target": 30, "step": 25}'')', 'a goal that goes up stays within the limit');
insert into made select 'grows', pg_temp.start('{"target": 30, "step": 5}');
select pg_temp.check((select pg_temp.mine(id) @> '{"timed": true, "step": 5}' from made where name = 'grows'), 'five seconds more every day');
select public.challenge_entry((select id from made where name = 'plank'), current_date, 95, false, null, null);
select pg_temp.check((select pg_temp.mine(id) ->> 'total' from made where name = 'plank') = '95', 'seconds are entered like anything else');
select pg_temp.refused(format('select public.challenge_entry(%L, current_date, 2001, false, null, null)', (select id from made where name = 'plank')), 'with a limit for one day');
select public.social_update('Anna', true, true);
select pg_temp.refused('select pg_temp.start(''{"target": 181}'')', 'the goal is lower under 18');
insert into made select 'young', pg_temp.start('{"target": 180}');
select pg_temp.check((public.social_state() ->> 'level')::int = 8, 'the app reads what the server can do');
rollback;
