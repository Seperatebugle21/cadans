-- The functions for the people who run the app. Anna and Bram take part in friends, Cleo only has an account, Fien runs the app.
insert into auth.users (id, email, created_at) select ('00000000-0000-0000-0000-00000000000' || x)::uuid, x || '@test.invalid', now() - n * interval '3 days' from unnest(array['f', 'a', 'b', 'c']) with ordinality as t (x, n);
insert into app.moderator values ('00000000-0000-0000-0000-00000000000f');
create function pg_temp.id(who text) returns uuid language sql as $$ select ('00000000-0000-0000-0000-00000000000' || who)::uuid $$;
create function pg_temp.as_(who text) returns void language sql as $$ select pg_temp.become(pg_temp.id(who)::text) $$;
create function pg_temp.person(who text) returns jsonb language sql as $$ select x from jsonb_array_elements(public.admin_people(who || '@test.invalid', 0)) x $$;
create function pg_temp.lock_up() returns void language sql as $$
    insert into public.key_envelope (salt, rounds, wrapped) values (repeat('s', 24), 210000, repeat('w', 60));
    select public.push_items(jsonb_build_array(pg_temp.item(1, '000000000000010-0000-aaaaaaaa'), pg_temp.item(2, '000000000000010-0001-aaaaaaaa')));
$$;
grant execute on all functions in schema pg_temp to anon, authenticated;

-- Nobody else reaches any of it.
set local role anon;
select pg_temp.refused('select public.admin_state()', 'anon sees no reports');
select pg_temp.refused('select public.admin_people('''', 0)', 'anon sees no people');
set local role authenticated;
select pg_temp.as_('a');
select public.social_join('Anna', false);
select pg_temp.lock_up();
select public.register_device('11111111-1111-1111-1111-111111111111', 'Phone of Anna', 'ios');
select pg_temp.refused('select public.admin_state()', 'only an admin sees what is reported');
select pg_temp.refused('select public.admin_people('''', 0)', 'only an admin sees who has an account');
select pg_temp.refused(format('select public.admin_let_in(%L)', pg_temp.id('b')), 'only an admin wipes a key');
select pg_temp.refused(format('select public.admin_confirm(%L)', pg_temp.id('c')), 'only an admin confirms an address');
select pg_temp.refused(format('select public.admin_pause(%L, ''Because I say so myself'', 3)', pg_temp.id('b')), 'only an admin pauses somebody');
select pg_temp.refused(format('select public.admin_resume(%L)', pg_temp.id('a')), 'and only an admin ends that');
select pg_temp.refused('select * from app.help', 'nobody reads the log of the help');

-- Feedback, with the address only when somebody wants an answer.
select public.send_feedback('idea', 'A darker night', 'Cadans test');
select public.send_feedback('problem', 'The app does not open', 'Cadans test', true);
select pg_temp.as_('b');
select public.social_join('Bram', false);
select pg_temp.lock_up();

select pg_temp.as_('f');
select pg_temp.check(public.admin_state() #> '{feedback,0,email}' = 'null' and public.admin_state() #>> '{feedback,1,email}' = 'a@test.invalid', 'an address goes along only when the person chose that');
select pg_temp.check((select array_agg((public.admin_state() -> 'numbers' ->> x)::int) from unnest(array['people', 'fresh', 'active', 'members', 'posts']) x) = array[4, 2, 1, 2, 0], 'the numbers of the server are right');
select pg_temp.check((select string_agg(x ->> 'email', ' ' order by n) from jsonb_array_elements(public.admin_people('', 0)) with ordinality as t (x, n)) = 'f@test.invalid a@test.invalid b@test.invalid c@test.invalid', 'everybody with an account, newest first');
select pg_temp.check(public.admin_people('', 4) = '[]' and jsonb_array_length(public.admin_people('BRA', 0)) = 1 and public.admin_people('%', 0) = '[]', 'pages and searching by name or address');
select pg_temp.check(pg_temp.person('a') @> '{"name": "Anna", "minor": false, "locked": true, "confirmed": false, "devices": 1, "helper": false, "reports": 0}' and (pg_temp.person('a') ->> 'bytes')::int > 0, 'what the server knows about somebody');
select pg_temp.check(not pg_temp.person('a') ?| array['body', 'wrapped', 'salt', 'key'], 'and nothing of the encrypted data');
select pg_temp.check((select array_agg(x ->> 'email') from jsonb_array_elements(public.admin_people(pg_temp.id('c')::text, 0)) x) = array['c@test.invalid'], 'one person by id');
select pg_temp.check(pg_temp.person('c') @> '{"locked": false, "bytes": 0}' and not pg_temp.person('c') ? 'name', 'somebody without friends has no name here');

-- Letting somebody in who lost the code.
select pg_temp.refused(format('select public.admin_let_in(%L)', pg_temp.id('d')), 'an account that does not exist');
select pg_temp.refused(format('select public.admin_let_in(%L)', pg_temp.id('f')), 'an admin does not wipe the own key');
select public.admin_let_in(pg_temp.id('a'));
select pg_temp.check(pg_temp.person('a') @> '{"name": "Anna", "locked": false, "bytes": 0, "devices": 0}', 'the key is gone and the name stays');
select pg_temp.check(pg_temp.person('b') @> '{"locked": true}' and (pg_temp.person('b') ->> 'bytes')::int > 0, 'somebody else keeps the key and the data');
select pg_temp.as_('b');
select pg_temp.check((select count(*) from public.pull_items(0, 100)) = 2, 'and still reads it');
select pg_temp.as_('a');
select pg_temp.check((select count(*) from public.pull_items(0, 100)) = 0, 'the old data is gone, because no key opens it');
select pg_temp.lock_up();
select pg_temp.check((select min(seq) from public.pull_items(0, 100)) > 2, 'a new key and new data fit in its place, with numbers that go on');

-- An address by hand.
select pg_temp.as_('f');
select public.admin_confirm(pg_temp.id('c'));
select public.admin_confirm(pg_temp.id('c'));
select pg_temp.check(pg_temp.person('c') @> '{"confirmed": true}' and pg_temp.person('b') @> '{"confirmed": false}', 'an address is confirmed for one person');

-- A pause without a report, and the end of it.
select pg_temp.refused(format('select public.admin_pause(%L, ''short'', 3)', pg_temp.id('b')), 'a pause needs a reason');
select pg_temp.refused(format('select public.admin_pause(%L, ''Never took part at all'', 3)', pg_temp.id('c')), 'somebody who takes no part cannot be paused');
select pg_temp.refused(format('select public.admin_pause(%L, ''I pause myself here'', 3)', pg_temp.id('f')), 'nobody pauses the own account');
select public.admin_pause(pg_temp.id('b'), 'Sends the same message again and again', 3);
select pg_temp.check(pg_temp.person('b') ? 'paused', 'a pause shows');
select pg_temp.as_('b');
select pg_temp.refused('select public.friend_code()', 'somebody who is paused does nothing with friends');
select pg_temp.check(public.social_state() #>> '{decisions,0,reason}' = 'Sends the same message again and again', 'and reads why');
select pg_temp.check(public.push_items('[]') = '[]', 'the own data goes on');
select public.decision_appeal((public.social_state() #>> '{decisions,0,id}')::bigint, 'It was my little brother');
select pg_temp.as_('f');
select pg_temp.check(public.admin_state() #>> '{appeals,0,appeal}' = 'It was my little brother', 'an objection arrives without a report too');
select public.admin_resume(pg_temp.id('b'));
select public.admin_resume(pg_temp.id('b'));
select pg_temp.check(not pg_temp.person('b') ? 'paused', 'and an admin ends it');
select pg_temp.as_('b');
select pg_temp.check(length(public.friend_code()) > 0, 'after which everything works again');
select pg_temp.as_('a');
select pg_temp.check((public.social_state() ->> 'level')::int = 7, 'the app reads what the server can do');

reset role;
select pg_temp.check((select string_agg(h.kind, ' ' order by h.id) from app.help h where h.helper = pg_temp.id('f')) = 'let_in confirm pause resume', 'every kind of help is written down once');
delete from auth.users where id = pg_temp.id('f');
select pg_temp.check((select count(*) from app.help where helper is null) = 4, 'the log stays when an admin leaves');
rollback;
