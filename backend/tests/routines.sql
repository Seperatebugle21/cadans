-- A routine that goes to a friend, and codes that work for five minutes.
insert into auth.users (id, email) select ('00000000-0000-0000-0000-00000000000' || x)::uuid, x || '@test.invalid' from unnest(array['a', 'b', 'c', 'd', 'e']) x;
create function pg_temp.id(who text) returns uuid language sql as $$ select ('00000000-0000-0000-0000-00000000000' || who)::uuid $$;
create function pg_temp.as_(who text) returns void language sql as $$ select pg_temp.become(pg_temp.id(who)::text) $$;
create function pg_temp.plan(name text default 'Push day', exercises integer default 2) returns jsonb language sql as $$
    select jsonb_build_object('name', name, 'exercises', (select coalesce(jsonb_agg(jsonb_build_object('id', 'x' || n, 'name', 'Exercise ' || n, 'sets', 3)), '[]') from generate_series(1, exercises) n))
$$;
create function pg_temp.got() returns text language sql as $$ select coalesce(string_agg((r ->> 'name') || ': ' || (r #>> '{body,name}'), ', '), '') from jsonb_array_elements(public.social_state() -> 'routines') r $$;
create function pg_temp.send(who text, body jsonb) returns void language sql as $$ select public.routine_send(array(select pg_temp.id(w) from regexp_split_to_table(who, '') w), body) $$;
create temp table note (code text, mark text);
grant all on note to authenticated;
grant execute on all functions in schema pg_temp to anon, authenticated;

set local role anon;
select pg_temp.refused('select pg_temp.send(''b'', pg_temp.plan())', 'a stranger sends nothing');
select pg_temp.refused('select public.routine_close(array[1])', 'and takes nothing away');
set local role authenticated;
select pg_temp.as_('a');
select pg_temp.refused('select pg_temp.send(''b'', pg_temp.plan())', 'nor does somebody who does not take part');
select public.social_join('Anna', false);
select pg_temp.as_('b'), public.social_join('Bram', false);
select pg_temp.as_('c'), public.social_join('Cleo', true);
select pg_temp.as_('d'), public.social_join('Dora', false);
select pg_temp.as_('e'), public.social_join('Emil', false);
reset role;
-- Emil only knows Anna. Dora does not want to see her.
insert into app.link (a, b, asked_by, accepted) select pg_temp.id('a'), pg_temp.id(x), pg_temp.id('a'), x <> 'e' from unnest(array['b', 'c', 'd', 'e']) x;
insert into app.mute (user_id, muted) values (pg_temp.id('d'), pg_temp.id('a'));
set local role authenticated;

select pg_temp.as_('b');
select pg_temp.check(public.social_state() -> 'routines' = '[]' and (public.social_state() ->> 'level')::int >= 8, 'nothing waits to begin with');
insert into note (mark) select public.news_mark();
select pg_temp.as_('a');
select pg_temp.refused('select * from app.routine', 'nobody reads the table itself');
select pg_temp.send('bcd', pg_temp.plan());
select pg_temp.check(pg_temp.got() = '', 'the sender does not get it back');
select pg_temp.as_('b');
select pg_temp.check(pg_temp.got() = 'Anna: Push day', 'a friend gets it, with who sent it');
select pg_temp.check(public.social_state() #> '{routines,0,body}' = pg_temp.plan() and public.social_state() #>> '{routines,0,person}' = pg_temp.id('a')::text, 'word for word');
select pg_temp.check(public.news_mark() <> n.mark, 'and an open app notices') from note n;
select pg_temp.as_('d');
select pg_temp.check(pg_temp.got() = '', 'who hides somebody gets nothing from them');

select pg_temp.as_('a');
select pg_temp.refused('select pg_temp.send(''e'', pg_temp.plan())', 'an open request is no friendship');
select pg_temp.refused('select pg_temp.send(''be'', pg_temp.plan(''Other''))', 'and one stranger stops the whole message');
select pg_temp.refused('select pg_temp.send(''a'', pg_temp.plan())', 'nobody sends to themselves');
select pg_temp.refused('select public.routine_send(array[]::uuid[], pg_temp.plan())', 'it needs somebody');
select pg_temp.refused('select public.routine_send(null, pg_temp.plan())', 'really');
select pg_temp.refused('select pg_temp.send(''b'', null)', 'and something to send');
select pg_temp.refused('select pg_temp.send(''b'', ''[]'')', 'that is a routine');
select pg_temp.refused('select pg_temp.send(''b'', pg_temp.plan('' ''))', 'with a name');
select pg_temp.refused('select pg_temp.send(''b'', pg_temp.plan(E''Push\nday''))', 'of one line');
select pg_temp.refused('select pg_temp.send(''b'', pg_temp.plan(repeat(''x'', 81)))', 'that is not a story');
select pg_temp.refused('select pg_temp.send(''b'', pg_temp.plan(''Empty'', 0))', 'with exercises');
select pg_temp.refused('select pg_temp.send(''b'', pg_temp.plan(''Long'', 61))', 'but not without end');
select pg_temp.refused('select pg_temp.send(''b'', pg_temp.plan() || jsonb_build_object(''more'', repeat(''x'', 21000)))', 'nor with a book in it');
select pg_temp.as_('b');
select pg_temp.check(pg_temp.got() = 'Anna: Push day', 'none of those arrived');

-- Again, and more of them.
select pg_temp.as_('a'), pg_temp.send('b', pg_temp.plan('Push day', 3));
select pg_temp.as_('b');
select pg_temp.check(pg_temp.got() = 'Anna: Push day' and jsonb_array_length(public.social_state() #> '{routines,0,body,exercises}') = 3, 'the same one again takes the place of the first');
select pg_temp.as_('c');
select pg_temp.check(jsonb_array_length(public.social_state() #> '{routines,0,body,exercises}') = 2, 'only for who it was sent to');
select pg_temp.as_('a'), pg_temp.send('b', pg_temp.plan('Day ' || n)) from generate_series(1, 6) n;
select pg_temp.as_('b');
select pg_temp.check(pg_temp.got() = 'Anna: Day 6, Anna: Day 5, Anna: Day 4, Anna: Day 3, Anna: Day 2', 'no more than five from one person wait');

-- Taking it over or not.
select pg_temp.as_('c'), public.routine_close(array(select r.id from generate_series(1, 1000) r (id)));
select pg_temp.check(pg_temp.got() = '', 'after an answer it is gone');
select pg_temp.as_('b');
select pg_temp.check(pg_temp.got() like 'Anna: Day 6%', 'but not for somebody else');
select public.routine_close(array[(public.social_state() #>> '{routines,0,id}')::bigint]);
select pg_temp.check(pg_temp.got() = 'Anna: Day 5, Anna: Day 4, Anna: Day 3, Anna: Day 2', 'and the others stay');
select public.routine_close(null);
select public.person_block(pg_temp.id('a'), true);
select pg_temp.check(pg_temp.got() = '', 'nothing stays from somebody who is blocked');
select pg_temp.as_('a');
select pg_temp.refused('select pg_temp.send(''b'', pg_temp.plan())', 'and nothing more comes');
select pg_temp.send('c', pg_temp.plan());
reset role;
update app.member set suspended_until = now() + interval '1 day' where user_id = pg_temp.id('a');
set local role authenticated;
select pg_temp.refused('select pg_temp.send(''c'', pg_temp.plan())', 'somebody who is suspended sends nothing');
select pg_temp.as_('c');
select pg_temp.check(pg_temp.got() = '', 'and what they sent is hidden');
reset role;
update app.member set suspended_until = null where user_id = pg_temp.id('a');
insert into app.tally (user_id, what, n) values (pg_temp.id('a'), 'routine', 50) on conflict (user_id, what, day) do update set n = 50;
set local role authenticated;
select pg_temp.as_('a');
select pg_temp.refused('select pg_temp.send(''c'', pg_temp.plan())', 'there is an end to it for one day');
select public.social_leave();
reset role;
select pg_temp.check((select count(*) from app.routine) = 0, 'and nothing stays behind of somebody who leaves');

-- Codes.
set local role authenticated;
select pg_temp.as_('b');
delete from note;
insert into note (code) select public.friend_code();
reset role;
select pg_temp.check((select i.expires_at = now() + interval '5 minutes' from app.invite i where i.user_id = pg_temp.id('b')), 'a code works for five minutes');
update app.invite set expires_at = now() - interval '1 second';
set local role authenticated;
select pg_temp.as_('e');
select pg_temp.refused(format('select public.friend_ask(%L)', code), 'and not any longer') from note;
select pg_temp.as_('b');
delete from note;
insert into note (code) select public.friend_code();
select pg_temp.as_('e'), public.friend_ask(code) from note;
select pg_temp.as_('b');
select pg_temp.check(public.social_state() -> 'friends' @> '[{"name": "Emil", "state": "asks"}]', 'the next one works again');
select count(public.friend_code()) from generate_series(1, 90);
select pg_temp.check(length(public.friend_code()) = 10, 'and somebody can make many of them on one day');
reset role;
