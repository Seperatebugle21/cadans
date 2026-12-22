-- Groups, posts, files, notices and the wider challenges. Anna, Bram and Cleo are adults, Emma is a minor, Fien moderates.
insert into auth.users (id, email) select ('00000000-0000-0000-0000-00000000000' || x)::uuid, x || '@test.invalid' from unnest(array['a', 'b', 'c', 'd', 'e', 'f']) x;
insert into app.moderator values ('00000000-0000-0000-0000-00000000000f');
create function pg_temp.id(who text) returns uuid language sql as $$ select ('00000000-0000-0000-0000-00000000000' || who)::uuid $$;
create function pg_temp.as_(who text) returns void language sql as $$ select pg_temp.become(pg_temp.id(who)::text) $$;
create function pg_temp.befriend(one text, other text) returns void language plpgsql as $$
declare
    code text;
begin
    perform pg_temp.as_(one);
    code := public.friend_code();
    perform pg_temp.as_(other);
    perform public.friend_ask(code);
    perform pg_temp.as_(one);
    perform public.friend_answer(pg_temp.id(other), true);
end $$;
create function pg_temp.post(body text, circle uuid default null, challenge uuid default null, media text default null) returns uuid language sql as $$
    select public.post_create(body, null, media, null, null, circle, challenge)
$$;
create function pg_temp.feed() returns text language sql as $$
    select coalesce(string_agg(x ->> 'body', ',' order by x ->> 'body'), '') from jsonb_array_elements(public.social_feed(null, null, null)) x
$$;
create function pg_temp.news() returns text language sql as $$
    select coalesce(string_agg(x ->> 'kind', ',' order by (x ->> 'id')::bigint), '') from jsonb_array_elements(public.social_state() -> 'notices') x where x ->> 'seen' = 'false'
$$;
create function pg_temp.file(who text, n int, ending text default 'jpg') returns text language sql as $$ select pg_temp.id(who) || '/00000000-0000-0000-0000-' || lpad(n::text, 12, '0') || '.' || ending $$;
create function pg_temp.opens(file text) returns boolean language sql as $$ select exists (select from storage.objects o where o.name = file) $$;
create temporary table kept (what text primary key, id uuid);
grant all on kept to authenticated;
create function pg_temp.keep(what text, id uuid) returns void language sql as $$ insert into kept values (what, id) on conflict (what) do update set id = excluded.id $$;
create function pg_temp.kept(what text) returns uuid language sql as $$ select k.id from kept k where k.what = kept.what $$;
grant execute on all functions in schema pg_temp to anon, authenticated;

set local role anon;
select pg_temp.refused('select public.social_feed(null, null, null)', 'anon reads no posts');
select pg_temp.refused('select public.group_create(''Team'', ''{}'')', 'anon makes no group');
select pg_temp.refused('insert into storage.objects (bucket_id, name) values (''media'', ''x/y.jpg'')', 'anon sends no files');

set local role authenticated;
select pg_temp.refused('select app.tell(null, ''comment'')', 'helpers are not reachable');
do $$ begin
    perform pg_temp.as_('a'); perform public.social_join('Anna', false);
    perform pg_temp.as_('b'); perform public.social_join('Bram', false);
    perform pg_temp.as_('c'); perform public.social_join('Cleo', false);
    perform pg_temp.as_('d'); perform public.social_join('Dirk', false);
    perform pg_temp.as_('e'); perform public.social_join('Emma', true);
end $$;
select pg_temp.befriend('a', 'b');
select pg_temp.befriend('a', 'c');
select pg_temp.befriend('a', 'e');
select pg_temp.as_('a');
select pg_temp.check(pg_temp.news() = 'friend_ask,friend_ask,friend_ask', 'who asks to be a friend is news');
select public.notices_seen((public.social_state() #>> '{notices,0,id}')::bigint);
select pg_temp.check(pg_temp.news() = '', 'until it is seen');
select pg_temp.as_('b');
select pg_temp.check(pg_temp.news() = 'friend_yes', 'and so is the answer');

-- Posts for friends.
select pg_temp.as_('a');
select pg_temp.keep('post', pg_temp.post('  Ran along the canal  '));
select pg_temp.refused('select pg_temp.post('''')', 'an empty post is refused');
select pg_temp.refused(format('select pg_temp.post(%L)', E'a\tb'), 'control characters are refused');
select pg_temp.post(E'Two\nlines');
select pg_temp.post('Again');
select pg_temp.post('Again');
select pg_temp.refused('select pg_temp.post(''Again'')', 'the same post a third time is spam');
select pg_temp.as_('b');
select pg_temp.check(pg_temp.feed() = E'Again,Again,Ran along the canal,Two\nlines', 'a friend reads posts');
select pg_temp.check(jsonb_array_length(public.social_feed((public.social_feed(null, null, null) #>> '{1,at}')::timestamptz, null, null)) = 2, 'older posts come after a moment');
select public.post_react(pg_temp.kept('post'), 'strong');
select public.post_react(pg_temp.kept('post'), 'heart');
select public.comment_add(pg_temp.kept('post'), ' Nice weather for it ');
select pg_temp.as_('c');
select public.comment_add(pg_temp.kept('post'), 'Next time I join');
select pg_temp.check(public.post_open(pg_temp.kept('post')) #>> '{talk,0,body}' = 'Nice weather for it' and public.post_open(pg_temp.kept('post')) -> 'reactions' = '{"heart": 1}', 'friends of the same person see what others say, and one reaction per person');
select public.comment_delete((public.post_open(pg_temp.kept('post')) #>> '{talk,0,id}')::bigint);
select public.post_delete(pg_temp.kept('post'));
select pg_temp.check((public.post_open(pg_temp.kept('post')) ->> 'comments')::int = 2, 'nobody removes what belongs to others');
select pg_temp.as_('e');
select public.comment_add(pg_temp.kept('post'), 'Hello from Emma');
select pg_temp.as_('b');
select pg_temp.check((public.post_open(pg_temp.kept('post')) ->> 'comments')::int = 2, 'somebody under 18 is not shown to people who are not friends');
select pg_temp.as_('d');
select pg_temp.check(pg_temp.feed() = '' and public.post_open(pg_temp.kept('post')) is null, 'a stranger sees nothing');
select pg_temp.refused(format('select public.comment_add(%L, ''Hi'')', pg_temp.kept('post')), 'and cannot comment');
select public.post_react(pg_temp.kept('post'), 'bravo');
select pg_temp.as_('a');
select pg_temp.check(public.post_open(pg_temp.kept('post')) -> 'reactions' = '{"heart": 1}' and (public.post_open(pg_temp.kept('post')) ->> 'comments')::int = 3, 'nor react, and the author sees all comments of friends');
select pg_temp.check(pg_temp.news() = 'reaction,comment,comment,comment', 'reactions and comments are news');
select public.comment_delete((public.post_open(pg_temp.kept('post')) #>> '{talk,1,id}')::bigint);
select pg_temp.check((public.post_open(pg_temp.kept('post')) ->> 'comments')::int = 2, 'the author can remove a comment');
select pg_temp.as_('b');
select public.person_mute(pg_temp.id('a'), true);
select pg_temp.check(pg_temp.feed() = '', 'muting hides posts');
select public.person_mute(pg_temp.id('a'), false);

-- Files.
select pg_temp.as_('a');
select pg_temp.refused(format('insert into storage.objects (bucket_id, name) values (''media'', %L)', pg_temp.file('b', 1)), 'nobody sends a file for somebody else');
select pg_temp.refused(format('insert into storage.objects (bucket_id, name) values (''media'', %L)', pg_temp.id('a') || '/../x.jpg'), 'or under another kind of name');
select pg_temp.refused(format('select pg_temp.post(''Look'', media => %L)', pg_temp.file('a', 9)), 'a post needs a file that exists');
insert into storage.objects (bucket_id, name, owner_id, metadata) values ('media', pg_temp.file('a', 1), pg_temp.id('a'), '{"mimetype": "image/jpeg"}'), ('media', pg_temp.file('a', 2, 'mp4'), pg_temp.id('a'), '{"mimetype": "video/mp4"}');
select pg_temp.as_('b');
select pg_temp.check(not pg_temp.opens(pg_temp.file('a', 1)), 'a file without a post is private');
select pg_temp.refused(format('select pg_temp.post(''Mine'', media => %L)', pg_temp.file('a', 1)), 'nobody uses the file of somebody else');
select pg_temp.as_('a');
select pg_temp.keep('photo', pg_temp.post('', media => pg_temp.file('a', 1)));
select pg_temp.as_('b');
select pg_temp.check(pg_temp.opens(pg_temp.file('a', 1)) and not pg_temp.opens(pg_temp.file('a', 2, 'mp4')), 'a friend opens the photo of a post, and nothing else');
select pg_temp.as_('d');
select pg_temp.check(not pg_temp.opens(pg_temp.file('a', 1)), 'a stranger does not');
select pg_temp.as_('e');
select pg_temp.refused(format('insert into storage.objects (bucket_id, name) values (''media'', %L)', pg_temp.file('e', 1)), 'under 18 there are no photos');
select pg_temp.as_('a');
select pg_temp.check(public.media_left(true) = jsonb_build_array(pg_temp.file('a', 1), pg_temp.file('a', 2, 'mp4')) and public.media_left(false) = '[]', 'a new file waits an hour for its post');
select pg_temp.refused('select public.delete_account()', 'an account goes after its files');

-- Groups.
select pg_temp.keep('group', public.group_create('Tuesday runners', array[pg_temp.id('b'), pg_temp.id('e')]));
select pg_temp.refused(format('select public.group_invite(%L, array[%L]::uuid[])', pg_temp.kept('group'), pg_temp.id('d')), 'only friends come into a group');
select pg_temp.keep('inside', pg_temp.post('Seven o''clock at the bridge', circle => pg_temp.kept('group')));
select pg_temp.as_('b');
select pg_temp.check(pg_temp.news() = 'friend_yes,group_invite' and public.post_open(pg_temp.kept('inside')) is null, 'an invitation shows no posts yet');
select pg_temp.refused(format('select pg_temp.post(''Hi'', circle => %L)', pg_temp.kept('group')), 'and allows none');
select pg_temp.refused(format('select public.group_invite(%L, array[%L]::uuid[])', pg_temp.kept('group'), pg_temp.id('a')), 'only an organizer invites');
select public.group_answer(pg_temp.kept('group'), true);
select pg_temp.check(jsonb_array_length(public.social_feed(null, pg_temp.kept('group'), null)) = 1, 'after joining they are there');
select pg_temp.keep('mine', pg_temp.post('I bring cake', circle => pg_temp.kept('group')));
select pg_temp.as_('c');
select pg_temp.check(pg_temp.feed() not like '%cake%' and public.social_state() -> 'groups' = '[]', 'others do not know about the group');
select public.group_answer(pg_temp.kept('group'), true);
select pg_temp.check(public.social_state() -> 'groups' = '[]', 'and cannot join without an invitation');
select pg_temp.as_('e');
select public.group_answer(pg_temp.kept('group'), true);
select pg_temp.as_('b');
select pg_temp.check((select count(*) from jsonb_array_elements(public.social_state() #> '{groups,0,people}') p where p ->> 'name' is null) = 1, 'somebody under 18 is nameless in a group too');
select pg_temp.refused(format('select public.group_rename(%L, ''Mine now'')', pg_temp.kept('group')), 'only an organizer changes the name');
select pg_temp.as_('a');
select public.post_delete(pg_temp.kept('mine'));
select pg_temp.check(jsonb_array_length(public.social_feed(null, pg_temp.kept('group'), null)) = 1, 'an organizer removes posts');
select public.group_answer(pg_temp.kept('group'), false);
select pg_temp.as_('b');
select pg_temp.check((public.social_state() #>> '{groups,0,organizer}')::boolean, 'when the organizer leaves, the next in line takes over');

-- Challenges.
select pg_temp.as_('a');
create function pg_temp.plan(more jsonb) returns jsonb language sql as $$
    select jsonb_build_object('measure', 'reps', 'what', 'Push-ups', 'mode', 'each', 'target', 100, 'starts', current_date - 3, 'period', 'day', 'periods', 90) || more
$$;
create function pg_temp.person(challenge uuid, who text) returns jsonb language sql as $$ select p from jsonb_array_elements(public.challenge_open(challenge) -> 'people') p where p ->> 'id' = pg_temp.id(who)::text $$;
create function pg_temp.enter(challenge uuid, day date, amount int, media text default null) returns void language sql as $$ select public.challenge_entry(challenge, day, amount, false, '', media) $$;
grant execute on all functions in schema pg_temp to authenticated;
select pg_temp.keep('reps', public.challenge_create(pg_temp.plan('{"rest_days": [7], "misses": 3, "breaks": "ask", "confirmations": 1}'), array[pg_temp.id('b'), pg_temp.id('c')]));
select pg_temp.refused(format('select public.challenge_create(%L, ''{}'')', pg_temp.plan('{"what": null}')), 'a challenge says what to do');
select pg_temp.refused(format('select public.challenge_create(%L, ''{}'')', pg_temp.plan('{"target": 900}')), 'and stays within what is sensible');
select pg_temp.keep('alone', public.challenge_create(pg_temp.plan('{"title": "Only me"}'), '{}'));
select pg_temp.check(public.challenge_open(pg_temp.kept('alone')) ->> 'title' = 'Only me', 'a challenge alone is possible');

-- A goal that goes up.
select pg_temp.keep('year', public.challenge_create(pg_temp.plan('{"target": 1, "step": 1, "periods": 365}'), array[pg_temp.id('b')]));
select pg_temp.check((select c @> '{"target": 1, "step": 1, "step_every": 1, "step_top": null}' from public.challenge_open(pg_temp.kept('year')) c), 'one more every day for a year');
select pg_temp.check((public.social_state() ->> 'level')::int >= 4 and exists (select from jsonb_array_elements(public.social_state() -> 'challenges') c where (c ->> 'step')::int = 1), 'and the app knows that the server can do this');
select pg_temp.refused(format('select public.challenge_create(%L, ''{}'')', pg_temp.plan('{"step": 5}')), 'the last day stays within what is sensible too');
select pg_temp.check(public.challenge_create(pg_temp.plan('{"step": 5, "step_top": 500}'), '{}') is not null, 'so it stops in time');
select pg_temp.check(public.challenge_create(pg_temp.plan('{"step": 25, "step_every": 7, "periods": 91}'), '{}') is not null, 'or goes up once a week');
select pg_temp.refused(format('select public.challenge_create(%L, ''{}'')', pg_temp.plan('{"step": 1, "step_top": 50}')), 'it never stops below where it starts');
select pg_temp.refused(format('select public.challenge_create(%L, ''{}'')', pg_temp.plan('{"step": 1, "periods": 7, "repeats": true}')), 'and has no second round');
select pg_temp.refused(format('select public.challenge_create(%L, array[%L]::uuid[])', pg_temp.plan('{"target": 1, "step": 1, "periods": 365}'), pg_temp.id('e')), 'with somebody under 18 the end is lower');
select pg_temp.enter(pg_temp.kept('reps'), current_date, 60);
select pg_temp.check((public.challenge_open(pg_temp.kept('reps')) ->> 'total')::int = 60, 'nobody has to confirm while nobody else joined');
select pg_temp.as_('b');
select public.challenge_answer(pg_temp.kept('reps'), true, null);
select pg_temp.check((public.challenge_open(pg_temp.kept('reps')) ->> 'waiting')::int = 1 and (public.challenge_open(pg_temp.kept('reps')) ->> 'total')::int = 0, 'after that a day waits for a confirmation');
select pg_temp.refused(format('select public.challenge_vote(%L, %L, current_date, true)', pg_temp.kept('reps'), pg_temp.id('b')), 'nobody confirms their own');
select public.challenge_vote(pg_temp.kept('reps'), pg_temp.id('a'), current_date, false);
select pg_temp.check(pg_temp.person(pg_temp.kept('reps'), 'a') #>> '{scores,0,state}' = 'refused', 'a friend can refuse');
select pg_temp.as_('a');
select pg_temp.check(pg_temp.news() like '%proof_no', 'and the person hears it');
select pg_temp.enter(pg_temp.kept('reps'), current_date, 100);
select pg_temp.as_('b');
select pg_temp.check(pg_temp.news() like '%proof', 'a new number asks again');
select public.challenge_vote(pg_temp.kept('reps'), pg_temp.id('a'), current_date, true);
select pg_temp.check((public.challenge_open(pg_temp.kept('reps')) ->> 'total')::int = 100 and (pg_temp.person(pg_temp.kept('reps'), 'a') #>> '{scores,0,by_hand}')::boolean, 'and counts once confirmed, marked as typed in');
select pg_temp.refused(format('select pg_temp.enter(%L, current_date - 9, 10)', pg_temp.kept('reps')), 'no days before the start');
select pg_temp.refused(format('select pg_temp.enter(%L, current_date, 3000)', pg_temp.kept('reps')), 'no impossible numbers');
select pg_temp.as_('d');
select pg_temp.refused(format('select pg_temp.enter(%L, current_date, 10)', pg_temp.kept('reps')), 'and nothing from outside');
select pg_temp.check(public.challenge_open(pg_temp.kept('reps')) is null, 'who is not invited sees nothing');

-- Breaks.
select pg_temp.as_('b');
select public.challenge_break(pg_temp.kept('reps'), current_date, current_date + 6, 'illness', 'The flu');
select pg_temp.check(pg_temp.person(pg_temp.kept('reps'), 'b') #>> '{breaks,0,state}' = 'asked', 'a break has to be approved');
select public.break_answer((pg_temp.person(pg_temp.kept('reps'), 'b') #>> '{breaks,0,id}')::bigint, true);
select pg_temp.check(pg_temp.person(pg_temp.kept('reps'), 'b') #>> '{breaks,0,state}' = 'asked', 'not by the person');
select pg_temp.as_('c');
select public.challenge_answer(pg_temp.kept('reps'), true, null);
select pg_temp.check(public.challenge_open(pg_temp.kept('reps')) #>> '{by}' = 'Anna' and not exists (select from jsonb_array_elements(public.challenge_open(pg_temp.kept('reps')) -> 'people') p where p -> 'breaks' <> '[]'), 'others do not see the request');
select pg_temp.as_('a');
select pg_temp.check(pg_temp.news() like '%break_ask' and pg_temp.person(pg_temp.kept('reps'), 'b') #>> '{breaks,0,reason}' = 'illness', 'who started the challenge does');
select public.break_answer((pg_temp.person(pg_temp.kept('reps'), 'b') #>> '{breaks,0,id}')::bigint, true);
select public.challenge_break(pg_temp.kept('reps'), current_date + 7, current_date + 8, 'holiday', '');
select pg_temp.as_('c');
select pg_temp.check((select count(*) from jsonb_array_elements(public.challenge_open(pg_temp.kept('reps')) -> 'people') p where p #>> '{breaks,0,state}' = 'yes' and p #>> '{breaks,0,reason}' is null) = 1, 'after that others see a break without the reason');
select public.break_answer(b.id, true) from generate_series(1, (select max(100)::int)) b (id);
select pg_temp.as_('a');
select pg_temp.check(pg_temp.news() like '%break_yes', 'anybody else answers for the person who started it');

-- Proof with a photo, teams and rounds.
select pg_temp.keep('proof', public.challenge_create(pg_temp.plan('{"measure": "done", "what": "Cold shower", "target": 1, "proof": "photo", "periods": 5}'), array[pg_temp.id('b')]));
select pg_temp.enter(pg_temp.kept('proof'), current_date, 1);
select pg_temp.check(pg_temp.person(pg_temp.kept('proof'), 'a') #>> '{scores,0,state}' = 'proof' and (public.challenge_open(pg_temp.kept('proof')) ->> 'total')::int = 0, 'without the photo it does not count');
select pg_temp.refused(format('select pg_temp.enter(%L, current_date, 1, %L)', pg_temp.kept('proof'), pg_temp.file('a', 2, 'mp4')), 'a video is not a photo');
reset role;
insert into storage.objects (bucket_id, name, owner_id, metadata) values ('media', pg_temp.file('a', 3), pg_temp.id('a'), '{"mimetype": "image/jpeg"}');
set local role authenticated;
select pg_temp.enter(pg_temp.kept('proof'), current_date, 1, pg_temp.file('a', 3));
select pg_temp.check((public.challenge_open(pg_temp.kept('proof')) ->> 'total')::int = 1, 'with it, it does');
select pg_temp.as_('b');
select pg_temp.check(not pg_temp.opens(pg_temp.file('a', 3)), 'an invited person cannot open the proof yet');
select public.challenge_answer(pg_temp.kept('proof'), true, null);
select pg_temp.check(pg_temp.opens(pg_temp.file('a', 3)), 'a participant can');
select pg_temp.as_('a');
select pg_temp.keep('teams', public.challenge_create(pg_temp.plan('{"mode": "most", "target": null, "teams": ["Reds", "Blues"], "period": "week", "periods": 1, "repeats": true, "starts": "2026-01-05"}') || jsonb_build_object('starts', current_date - 10), array[pg_temp.id('b')]));
select pg_temp.as_('b');
select public.challenge_answer(pg_temp.kept('teams'), true, 7);
select pg_temp.check(pg_temp.person(pg_temp.kept('teams'), 'b') ->> 'team' = '1', 'a team is one of the teams');
select pg_temp.enter(pg_temp.kept('teams'), current_date, 40);
select pg_temp.refused(format('select pg_temp.enter(%L, current_date - 7, 40)', pg_temp.kept('teams')), 'a round is closed three days after its end');
select public.challenge_stop(pg_temp.kept('teams'));
select pg_temp.check(public.challenge_open(pg_temp.kept('teams')) ->> 'stopped' is null, 'only who started it ends the rounds');
select pg_temp.as_('a');
select public.challenge_stop(pg_temp.kept('teams'));
select pg_temp.check((public.challenge_open(pg_temp.kept('teams')) ->> 'stopped')::date = current_date + 3, 'and the last round runs to its end');
select public.challenge_remove(pg_temp.kept('teams'), pg_temp.id('b'));
select pg_temp.check(pg_temp.person(pg_temp.kept('teams'), 'b') is null, 'who started it can remove somebody');
reset role;
do $$
declare
    c app.challenge;
begin
    c.starts := '2026-01-28'; c.period := 'month'; c.periods := 1; c.repeats := true;
    perform pg_temp.check(app.round_end(c, '2026-01-28') = '2026-02-27' and app.round_end(c, '2026-02-27') = '2026-02-27' and app.round_end(c, '2026-02-28') = '2026-03-27' and app.round_start(c, '2026-03-01') = '2026-02-28', 'rounds of a month follow the calendar');
    c.period := 'week'; c.periods := 2;
    perform pg_temp.check(app.round_end(c, '2026-02-10') = '2026-02-10' and app.round_end(c, '2026-02-11') = '2026-02-24' and app.round_start(c, '2026-02-20') = '2026-02-11', 'and rounds of weeks the weeks');
end $$;
set local role authenticated;

-- Reports about what somebody wrote.
select pg_temp.as_('b');
select pg_temp.refused(format('select public.content_report(%L, null, ''content'', '''')', pg_temp.kept('mine')), 'nobody reports a post that is gone');
select public.content_report(pg_temp.kept('photo'), null, 'content', 'Not nice');
select pg_temp.as_('f');
select pg_temp.check(public.moderation_state() #>> '{reports,0,media}' = pg_temp.file('a', 1) and pg_temp.opens(pg_temp.file('a', 1)) and not pg_temp.opens(pg_temp.file('a', 3)), 'a moderator opens a reported photo, and no other');
select public.moderate((public.moderation_state() #>> '{reports,0,id}')::bigint, 'removal', 'This photo shows somebody who did not agree', 0);
select pg_temp.as_('b');
select pg_temp.check(public.post_open(pg_temp.kept('photo')) is null and not pg_temp.opens(pg_temp.file('a', 1)), 'what a moderator removes is gone for friends');
select pg_temp.as_('a');
select public.decision_appeal((public.social_state() #>> '{decisions,0,id}')::bigint, 'That is me in the photo');
select pg_temp.as_('f');
select public.answer_appeal((public.moderation_state() #>> '{appeals,0,id}')::bigint, true, 'Sorry, we looked again');
select pg_temp.as_('b');
select pg_temp.check(public.post_open(pg_temp.kept('photo')) is not null, 'and comes back when that was wrong');

-- Blocking.
select public.person_block(pg_temp.id('a'), true);
select pg_temp.check(pg_temp.feed() = 'Hello' or pg_temp.feed() = '', 'after blocking there are no posts');
select pg_temp.check(not pg_temp.opens(pg_temp.file('a', 1)) and not exists (select from jsonb_array_elements(public.social_state() -> 'challenges') c where c ->> 'by' = 'Anna'), 'no photos and no challenges of the other');
reset role;
rollback;
