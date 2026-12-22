-- Four adults (a, b, c, d), a minor (e) and a moderator (f).
insert into auth.users (id, email) select ('00000000-0000-0000-0000-00000000000' || x)::uuid, x || '@test.invalid' from unnest(array['a', 'b', 'c', 'd', 'e', 'f']) x;
insert into app.moderator values ('00000000-0000-0000-0000-00000000000f');

create function pg_temp.id(who text) returns uuid language sql as $$ select ('00000000-0000-0000-0000-00000000000' || who)::uuid $$;
create function pg_temp.as_(who text) returns void language sql as $$ select pg_temp.become(pg_temp.id(who)::text) $$;
-- The calls of one person after another, as the apps make them.
create function pg_temp.befriend(one text, other text) returns void language plpgsql as $$
declare
    code text;
begin
    perform pg_temp.as_(one);
    code := public.friend_code();
    perform pg_temp.as_(other);
    perform public.friend_ask(lower(substr(code, 1, 5) || '-' || substr(code, 6)));
    perform pg_temp.as_(one);
    perform public.friend_answer(pg_temp.id(other), true);
end $$;
create function pg_temp.names(list text) returns text language sql as $$
    select coalesce(string_agg(x ->> 'name', ',' order by x ->> 'name'), '') from jsonb_array_elements(public.social_state() -> list) x
$$;
create function pg_temp.moment(key text, day date default current_date) returns jsonb language sql as $$
    select jsonb_build_array(jsonb_build_object('key', key, 'kind', 'Strength', 'minutes', 45, 'day', day, 'by_hand', false))
$$;
grant execute on all functions in schema pg_temp to anon, authenticated;

set local role anon;
select pg_temp.refused('select public.social_state()', 'anon sees nothing social');
select pg_temp.refused('select public.social_join(''Anna'', false)', 'anon cannot take part');
select pg_temp.refused('select public.moderation_state()', 'anon cannot moderate');

set local role authenticated;
select pg_temp.as_('a');
select pg_temp.refused('select * from app.member', 'tables are not reachable');
select pg_temp.refused('select app.limited(''x'', 5)', 'helpers are not reachable');
select pg_temp.check(public.social_state() -> 'me' = 'null', 'nobody takes part by itself');
select pg_temp.refused('select public.friend_code()', 'without taking part there is no code');
select pg_temp.refused('select public.social_join(''A'', false)', 'a name of one letter is refused');
select pg_temp.refused('select public.social_join(E''An\nna'', false)', 'a name with a line break is refused');
select public.social_join('  Anna ', false);
select public.social_join('Other', false);
select pg_temp.check(public.social_state() #>> '{me,name}' = 'Anna', 'a name is trimmed, and joining twice changes nothing');
select pg_temp.check((public.social_state() #>> '{me,shares}')::boolean is false, 'sharing starts switched off');
do $$ begin
    perform pg_temp.as_('b'); perform public.social_join('Bram', false);
    perform pg_temp.as_('c'); perform public.social_join('Cleo', false);
    perform pg_temp.as_('d'); perform public.social_join('Dirk', false);
    perform pg_temp.as_('e'); perform public.social_join('Emma', true);
end $$;

-- Friends.
create temporary table note (code text);
grant all on note to authenticated;
select pg_temp.as_('a');
insert into note select public.friend_code();
select pg_temp.refused(format('select public.friend_ask(%L)', code), 'your own code does nothing') from note;
select pg_temp.as_('b');
select pg_temp.refused('select public.friend_ask(''2222222222'')', 'an unknown code is refused');
select public.friend_ask(code) from note;
select pg_temp.check(public.social_state() #>> '{friends,0,state}' = 'waiting', 'a code only asks');
select public.friend_answer(pg_temp.id('a'), true);
select pg_temp.check(public.social_state() #>> '{friends,0,state}' = 'waiting', 'nobody can accept their own request');
select pg_temp.as_('c');
select pg_temp.refused(format('select public.friend_ask(%L)', code), 'a code works once') from note;
select pg_temp.check(pg_temp.names('friends') = '', 'others see nothing of it');
select pg_temp.as_('a');
select pg_temp.check(public.social_state() #>> '{friends,0,state}' = 'asks', 'the owner of the code sees who asks');
select public.friend_answer(pg_temp.id('b'), true);
select pg_temp.check(public.social_state() #>> '{friends,0,state}' = 'friend', 'and agrees');

-- What friends see.
select public.share_moments(pg_temp.moment('strength-1'));
select pg_temp.check(public.social_state() -> 'moments' = '[]', 'nothing is shared while sharing is off');
select public.social_update('Anna', false, true);
select public.share_moments(pg_temp.moment('strength-1') || pg_temp.moment('strength-2', current_date - 1) || pg_temp.moment('strength-3', current_date - 30));
select pg_temp.as_('c');
select pg_temp.check(public.social_state() -> 'moments' = '[]', 'a stranger sees no moments');
select public.cheer((select max(id) from generate_series(1, 5) id), true);
select pg_temp.as_('b');
select pg_temp.check(jsonb_array_length(public.social_state() -> 'moments') = 2, 'a friend sees the last two weeks');
select public.cheer((public.social_state() #>> '{moments,0,id}')::bigint, true);
select pg_temp.as_('a');
select pg_temp.check((public.social_state() #>> '{moments,0,cheers}')::int = 1, 'only the cheer of the friend counts');
select public.share_moments(pg_temp.moment('strength-2', current_date - 1));
select pg_temp.as_('b');
select pg_temp.check(jsonb_array_length(public.social_state() -> 'moments') = 1, 'what was removed in the app disappears');
select public.person_mute(pg_temp.id('a'), true);
select pg_temp.check(public.social_state() -> 'moments' = '[]' and public.social_state() #>> '{friends,0,muted}' = 'true', 'muting hides moments');
select public.person_mute(pg_temp.id('a'), false);
select pg_temp.as_('a');
select public.social_update('Anna', false, false);
select pg_temp.as_('b');
select pg_temp.check(public.social_state() -> 'moments' = '[]', 'switching sharing off removes everything');

-- Challenges.
select pg_temp.befriend('a', 'c');
select pg_temp.befriend('a', 'e');
select pg_temp.as_('a');
select pg_temp.refused(format('select public.challenge_create(''workouts'', ''each'', 3, current_date, 4, array[%L]::uuid[])', pg_temp.id('d')), 'only friends can be invited');
select pg_temp.refused(format('select public.challenge_create(''workouts'', ''each'', 7, current_date, 4, array[%L]::uuid[])', pg_temp.id('b')), 'a goal without a day of rest is refused');
select pg_temp.refused(format('select public.challenge_create(''minutes'', ''each'', 700, current_date, 4, array[%L]::uuid[])', pg_temp.id('e')), 'the limit is lower with somebody under 18');
select pg_temp.refused(format('select public.challenge_create(''steps'', ''most'', null, current_date, 4, array[%L]::uuid[])', pg_temp.id('e')), 'no contest for the most with somebody under 18');
select pg_temp.refused(format('select public.challenge_create(''steps'', ''each'', 50000, current_date, 13, array[%L]::uuid[])', pg_temp.id('b')), 'a challenge has an end');
create temporary table made (id uuid);
grant all on made to authenticated;
insert into made select public.challenge_create('workouts', 'each', 3, current_date - 1, 2, array[pg_temp.id('b'), pg_temp.id('c'), pg_temp.id('e')]);
create function pg_temp.scores(value int, day date) returns jsonb language sql as $$ select jsonb_build_array(jsonb_build_object('challenge', id, 'day', day, 'value', value, 'by_hand', true)) from made $$;
grant execute on all functions in schema pg_temp to authenticated;
select public.challenge_scores(pg_temp.scores(1, current_date) || pg_temp.scores(1, current_date - 5) || pg_temp.scores(9, current_date - 1));
select pg_temp.check((public.social_state() #>> '{challenges,0,total}')::int = 1, 'days outside the challenge and impossible numbers do not count');
select pg_temp.as_('b');
select pg_temp.check(public.social_state() #>> '{challenges,0,joined}' = 'false', 'an invitation is not taking part');
select pg_temp.check(not exists (select from jsonb_array_elements(public.social_state() #> '{challenges,0,people}') p where p -> 'scores' <> '[]'), 'and shows no results yet');
select public.challenge_scores(pg_temp.scores(1, current_date));
select pg_temp.check((public.social_state() #>> '{challenges,0,total}')::int = 1, 'without joining nothing counts');
select public.challenge_answer((select id from made), true);
select public.challenge_scores(pg_temp.scores(1, current_date));
select pg_temp.check((select count(*) from jsonb_array_elements(public.social_state() #> '{challenges,0,people}') p where p ->> 'name' is null and p ->> 'id' is null) = 1, 'somebody under 18 is nameless for people who are not friends');
select pg_temp.as_('a');
select pg_temp.check((select count(*) from jsonb_array_elements(public.social_state() #> '{challenges,0,people}') p where p ->> 'name' = 'Emma') = 1, 'but not for a friend');
select public.challenge_excuse((select id from made), 1, true);
select public.challenge_excuse((select id from made), 1, true);
select public.challenge_excuse((select id from made), 7, true);
select pg_temp.check((select p -> 'excused' from jsonb_array_elements(public.social_state() #> '{challenges,0,people}') p where p ->> 'name' = 'Anna') = '[1]', 'a week can be excused once, and only inside the challenge');
select pg_temp.as_('d');
select pg_temp.check(public.social_state() -> 'challenges' = '[]', 'others do not see the challenge');
select public.challenge_answer((select id from made), true);
select pg_temp.check(public.social_state() -> 'challenges' = '[]', 'and cannot join without an invitation');
select pg_temp.refused(format('select public.person_report(%L, ''name'', '''')', pg_temp.id('a')), 'a stranger cannot be reported or probed');

-- Blocking.
select pg_temp.as_('b');
select public.person_block(pg_temp.id('a'), true);
select pg_temp.check(pg_temp.names('friends') = '' and pg_temp.names('blocked') = 'Anna' and public.social_state() -> 'challenges' = '[]', 'blocking ends the friendship and leaves the challenge');
select pg_temp.as_('a');
select pg_temp.check(pg_temp.names('friends') = 'Cleo,Emma' and pg_temp.names('blocked') = '', 'the other is not told');
delete from note;
insert into note select public.friend_code();
select pg_temp.as_('b');
select pg_temp.refused(format('select public.friend_ask(%L)', code), 'a code does not work around a block') from note;
select public.person_block(pg_temp.id('a'), false);
select pg_temp.check(pg_temp.names('friends') = '', 'unblocking does not bring the friendship back');

-- Reports, decisions and appeals.
select pg_temp.as_('e');
select public.person_report(pg_temp.id('a'), 'harassment', 'Keeps sending requests');
select pg_temp.refused('select public.moderation_state()', 'only moderators see reports');
select pg_temp.refused('select public.moderate(1, '''', '''', 0)', 'only moderators decide');
select pg_temp.as_('f');
select pg_temp.check(public.moderation_state() #>> '{reports,0,name}' = 'Anna' and public.moderation_state() #>> '{reports,0,minor}' = 'true', 'a report shows who and that a minor is involved');
select pg_temp.refused(format('select public.moderate(%s, ''suspension'', ''short'', 7)', public.moderation_state() #>> '{reports,0,id}'), 'a decision needs a reason');
select public.moderate((public.moderation_state() #>> '{reports,0,id}')::bigint, 'suspension', 'Several unwanted requests to a minor', 7);
select pg_temp.check(public.moderation_state() -> 'reports' = '[]', 'a report is decided once');
select pg_temp.as_('a');
select pg_temp.refused('select public.friend_code()', 'a suspended person cannot do anything social');
select pg_temp.refused('select public.social_leave()', 'and cannot escape by leaving');
select pg_temp.check(public.social_state() #>> '{decisions,0,reason}' like 'Several%' and public.social_state() #>> '{me,suspended}' = 'true', 'but sees why and for how long');
select public.decision_seen((public.social_state() #>> '{decisions,0,id}')::bigint);
select pg_temp.check(jsonb_array_length(public.social_state() -> 'decisions') = 1, 'a suspension stays visible');
select public.decision_appeal((public.social_state() #>> '{decisions,0,id}')::bigint, 'It was my sister, we are in one family');
select pg_temp.as_('b');
select public.decision_appeal(id, 'Somebody else appeals') from generate_series(1, 5) id;
select pg_temp.as_('f');
select pg_temp.check(public.moderation_state() #>> '{appeals,0,appeal}' like 'It was my sister%', 'an appeal reaches the moderator, only from the person');
select public.answer_appeal((public.moderation_state() #>> '{appeals,0,id}')::bigint, true, 'You are right, we are sorry');
select pg_temp.as_('a');
select pg_temp.check(public.social_state() #>> '{me,suspended}' = 'false' and public.social_state() #>> '{decisions,0,overturned}' = 'true', 'a suspension that was wrong ends at once');
select pg_temp.check(length(public.friend_code()) = 10, 'and everything works again');

-- Feedback, limits and leaving.
select public.send_feedback('idea', 'A darker theme please', 'Android 0.1.0');
do $$ begin for i in 1..4 loop perform public.send_feedback('idea', 'Another idea', ''); end loop; end $$;
select pg_temp.refused('select public.send_feedback(''idea'', ''Another idea'', '''')', 'feedback has a daily limit');
select pg_temp.as_('f');
select pg_temp.check(jsonb_array_length(public.moderation_state() -> 'feedback') = 5, 'the moderator reads feedback');
select public.close_feedback((public.moderation_state() #>> '{feedback,0,id}')::bigint);
select pg_temp.check(jsonb_array_length(public.moderation_state() -> 'feedback') = 4, 'and closes it');
select pg_temp.as_('e');
select public.social_leave();
select pg_temp.as_('a');
select pg_temp.check(pg_temp.names('friends') = 'Cleo', 'who leaves disappears for friends');
select public.delete_account();
select pg_temp.as_('c');
select pg_temp.check(pg_temp.names('friends') = '' and public.social_state() #>> '{challenges,0,by}' is null, 'a deleted account leaves no name behind');
reset role;
select pg_temp.check((select count(*) from app.report where reported is null) = 1, 'a report no longer points to a deleted account');
rollback;
