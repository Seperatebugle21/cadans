-- Groups, posts with a photo or a short video, comments, and challenges with any period, proof,
-- confirmation by others, breaks, teams and rounds. Run it after 0002_social.sql.
-- More error codes: CDN07 files have to be removed first, CDN08 not under 18.

-- ---------------------------------------------------------------- tables

create table app.circle (
    id uuid primary key default gen_random_uuid(),
    name text not null check (name = trim(name) and length(name) between 2 and 40 and name !~ '[[:cntrl:]]'),
    created_at timestamptz not null default now()
);

create table app.circle_member (
    circle_id uuid not null references app.circle on delete cascade,
    user_id uuid not null references app.member on delete cascade,
    organizer boolean not null default false,
    joined boolean not null default false,
    since timestamptz not null default now(),
    primary key (circle_id, user_id)
);
create index circle_member_user on app.circle_member (user_id);

create table app.post (
    id uuid primary key default gen_random_uuid(),
    author uuid not null references app.member on delete cascade,
    -- Without either of these the post is for all friends.
    circle_id uuid references app.circle on delete cascade,
    challenge_id uuid references app.challenge on delete cascade,
    body text not null default '' check (length(body) <= 1000 and body !~ '[\x01-\x09\x0B-\x1F\x7F]'),
    -- A workout, record or milestone that the person chose to show. Only the app gives it a meaning.
    card jsonb check (jsonb_typeof(card) = 'object' and length(card::text) <= 2000),
    media text,
    video boolean not null default false,
    width integer check (width between 1 and 8000),
    height integer check (height between 1 and 8000),
    created_at timestamptz not null default clock_timestamp(),
    -- Taken away by a moderator. An objection can bring it back.
    removed_at timestamptz,
    check (circle_id is null or challenge_id is null),
    check (body <> '' or card is not null or media is not null)
);
create index post_author on app.post (author, created_at desc);
create index post_circle on app.post (circle_id, created_at desc) where circle_id is not null;
create index post_challenge on app.post (challenge_id, created_at desc) where challenge_id is not null;
create index post_media on app.post (media) where media is not null;

create table app.reaction (
    post_id uuid not null references app.post on delete cascade,
    user_id uuid not null references app.member on delete cascade,
    kind text not null check (kind in ('bravo', 'strong', 'heart')),
    primary key (post_id, user_id)
);
create index reaction_user on app.reaction (user_id);

create table app.comment (
    id bigint generated always as identity primary key,
    post_id uuid not null references app.post on delete cascade,
    author uuid not null references app.member on delete cascade,
    body text not null check (length(body) between 1 and 500 and body !~ '[\x01-\x09\x0B-\x1F\x7F]'),
    created_at timestamptz not null default clock_timestamp(),
    removed_at timestamptz
);
create index comment_post on app.comment (post_id, id);
create index comment_author on app.comment (author);

create table app.notice (
    id bigint generated always as identity primary key,
    user_id uuid not null references app.member on delete cascade,
    kind text not null check (kind in ('friend_ask', 'friend_yes', 'group_invite', 'challenge_invite', 'reaction', 'comment', 'proof', 'proof_yes', 'proof_no', 'break_ask', 'break_yes', 'break_no')),
    actor uuid not null references app.member on delete cascade,
    post_id uuid references app.post on delete cascade,
    circle_id uuid references app.circle on delete cascade,
    challenge_id uuid references app.challenge on delete cascade,
    created_at timestamptz not null default clock_timestamp(),
    seen boolean not null default false
);
create index notice_user on app.notice (user_id, id desc);

alter table app.report add column post_id uuid references app.post on delete set null;
alter table app.report add column comment_id bigint references app.comment on delete set null;
-- What it said, because somebody can remove it after a report.
alter table app.report add column quote text;
alter table app.report add column media text;
alter table app.report drop constraint report_reason_check;
alter table app.report add constraint report_reason_check check (reason in ('name', 'harassment', 'minor', 'cheating', 'content', 'spam', 'other'));
alter table app.decision drop constraint decision_kind_check;
alter table app.decision add constraint decision_kind_check check (kind in ('warning', 'rename', 'suspension', 'removal'));

-- Challenges: any number of days, weeks or months, for an exercise or anything else that can be ticked off.
alter table app.challenge rename column weeks to periods;
alter table app.challenge drop constraint challenge_weeks_check;
alter table app.challenge drop constraint challenge_measure_check;
alter table app.challenge
    add column title text check (title = trim(title) and length(title) between 2 and 60 and title !~ '[[:cntrl:]]'),
    -- The exercise or habit for the measures 'reps' and 'done', in the person's own words.
    add column what text check (length(what) between 2 and 60 and what !~ '[[:cntrl:]]'),
    add column period text not null default 'week' check (period in ('day', 'week', 'month')),
    -- Days of the week without a goal, from 1 for Monday. Only when the goal is per day.
    add column rest_days integer[] not null default '{}' check (rest_days <@ array[1, 2, 3, 4, 5, 6, 7] and cardinality(rest_days) <= 6),
    -- After more missed periods than this somebody is out. Without a number missing has no consequence.
    add column misses integer check (misses between 0 and 60),
    add column breaks text not null default 'free' check (breaks in ('free', 'ask', 'none')),
    add column proof text not null default 'none' check (proof in ('none', 'photo', 'video', 'any')),
    add column confirmations integer not null default 0 check (confirmations between 0 and 3),
    add column teams text[] check (cardinality(teams) between 2 and 4),
    add column repeats boolean not null default false,
    add column stopped date,
    add column circle_id uuid references app.circle on delete set null,
    add constraint challenge_measure_check check (measure in ('workouts', 'minutes', 'steps', 'reps', 'done')),
    add constraint challenge_what_needed check ((measure in ('reps', 'done')) = (what is not null)),
    add constraint challenge_periods_most check (periods between 1 and case period when 'day' then 366 when 'week' then 53 else 12 end),
    add constraint challenge_rest_daily check (period = 'day' or rest_days = '{}'),
    add constraint challenge_teams_rank check (teams is null or mode = 'most'),
    -- The same day has to exist in every month.
    add constraint challenge_starts_monthly check (period <> 'month' or extract(day from starts) <= 28);

alter table app.participant drop column excused;
alter table app.participant add column team integer check (team between 0 and 3);

-- What the app measured is in value. What somebody entered for this challenge, or counted with the camera, is in extra.
alter table app.score add column extra integer not null default 0 check (extra between 0 and 5000);
alter table app.score add column camera boolean not null default false;
alter table app.score add column note text check (length(note) <= 200);
alter table app.score add column media text;
alter table app.score add column video boolean not null default false;
create index score_media on app.score (media) where media is not null;

create table app.vote (
    challenge_id uuid not null,
    user_id uuid not null,
    day date not null,
    voter uuid not null references app.member on delete cascade,
    agrees boolean not null,
    primary key (challenge_id, user_id, day, voter),
    foreign key (challenge_id, user_id, day) references app.score on delete cascade
);
create index vote_voter on app.vote (voter);

create table app.break (
    id bigint generated always as identity primary key,
    challenge_id uuid not null,
    user_id uuid not null,
    first_day date not null,
    last_day date not null,
    -- Only for the person and whoever answers. Others see that there is a break.
    reason text not null check (reason in ('rest', 'holiday', 'illness', 'injury', 'other')),
    note text not null default '' check (length(note) <= 200),
    state text not null default 'asked' check (state in ('asked', 'yes', 'no')),
    foreign key (challenge_id, user_id) references app.participant on delete cascade,
    check (last_day between first_day and first_day + 60)
);
create index break_person on app.break (challenge_id, user_id);

do $$
declare
    name text;
begin
    for name in select tablename from pg_tables where schemaname = 'app' loop
        execute format('alter table app.%I enable row level security', name);
        execute format('revoke all on app.%I from public, anon, authenticated', name);
    end loop;
end $$;

-- ---------------------------------------------------------------- who sees what

-- Whether the caller may see this person at all. Somebody under 18 is only there for friends.
create function app.shown(person uuid) returns boolean language sql stable set search_path = '' as $$
    select person = auth.uid() or (not app.blocked(auth.uid(), person) and exists (
        select from app.member m where m.user_id = person and coalesce(m.suspended_until <= now(), true) and (not m.minor or app.friends(auth.uid(), person))))
$$;

create function app.in_circle(circle uuid, person uuid) returns boolean language sql stable set search_path = '' as $$
    select exists (select from app.circle_member c where c.circle_id = circle and c.user_id = person and c.joined)
$$;

create function app.organizes(circle uuid, person uuid) returns boolean language sql stable set search_path = '' as $$
    select exists (select from app.circle_member c where c.circle_id = circle and c.user_id = person and c.joined and c.organizer)
$$;

create function app.in_challenge(challenge uuid, person uuid) returns boolean language sql stable set search_path = '' as $$
    select exists (select from app.participant p where p.challenge_id = challenge and p.user_id = person and p.joined)
$$;

create function app.sees(post uuid) returns boolean language sql stable set search_path = '' as $$
    select exists (select from app.post p where p.id = post and p.removed_at is null and app.shown(p.author) and case
        when p.circle_id is not null then app.in_circle(p.circle_id, auth.uid())
        when p.challenge_id is not null then app.in_challenge(p.challenge_id, auth.uid())
        else p.author = auth.uid() or app.friends(p.author, auth.uid()) end)
$$;

create or replace function app.known(other uuid) returns boolean language sql stable set search_path = '' as $$
    select exists (select from app.link l where l.a = least(auth.uid(), other) and l.b = greatest(auth.uid(), other))
        or exists (select from app.block b where b.blocker = auth.uid() and b.blocked = other)
        or exists (select from app.participant p join app.participant q using (challenge_id) where p.user_id = auth.uid() and q.user_id = other and p.joined and q.joined)
        or exists (select from app.circle_member p join app.circle_member q using (circle_id) where p.user_id = auth.uid() and q.user_id = other and (p.joined or q.organizer) and q.joined)
        or exists (select from app.comment c where c.author = other and c.removed_at is null and app.sees(c.post_id))
$$;

-- Tells somebody that the caller did something. The same news replaces the older one.
create function app.tell(person uuid, news text, post uuid default null, circle uuid default null, challenge uuid default null) returns void language sql set search_path = '' as $$
    delete from app.notice n where n.created_at < now() - interval '60 days' and n.user_id = person;
    delete from app.notice n where n.user_id = person and n.actor = auth.uid() and n.kind = news
        and (n.post_id, n.circle_id, n.challenge_id) is not distinct from (post, circle, challenge);
    insert into app.notice (user_id, kind, actor, post_id, circle_id, challenge_id)
    select person, news, auth.uid(), post, circle, challenge
    where person <> auth.uid() and not app.blocked(person, auth.uid()) and not exists (select from app.mute m where m.user_id = person and m.muted = auth.uid());
$$;

create function app.link_news() returns trigger language plpgsql set search_path = '' as $$
begin
    if new.accepted and (tg_op = 'INSERT' or not old.accepted) then
        perform app.tell(new.asked_by, 'friend_yes');
    elsif tg_op = 'INSERT' then
        perform app.tell(case when new.asked_by = new.a then new.b else new.a end, 'friend_ask');
    end if;
    return null;
end $$;
create trigger link_news after insert or update on app.link for each row execute function app.link_news();

create function public.notices_seen(until bigint) returns void
language sql security definer set search_path = '' as $$
    update app.notice n set seen = true where n.user_id = app.user_id() and n.id <= until and not n.seen
$$;

-- ---------------------------------------------------------------- groups

-- A group without an organizer gets the person who is in it longest. Without people it disappears.
create function app.circle_left() returns trigger language plpgsql set search_path = '' as $$
begin
    if not exists (select from app.circle_member c where c.circle_id = old.circle_id and c.joined) then
        delete from app.circle c where c.id = old.circle_id;
    elsif not exists (select from app.circle_member c where c.circle_id = old.circle_id and c.joined and c.organizer) then
        update app.circle_member c set organizer = true where (c.circle_id, c.user_id) =
            (select o.circle_id, o.user_id from app.circle_member o where o.circle_id = old.circle_id and o.joined order by o.since, o.user_id limit 1);
    end if;
    return null;
end $$;
create trigger circle_left after delete on app.circle_member for each row execute function app.circle_left();

create function public.group_invite(circle uuid, people uuid[]) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if not app.organizes(circle, me) then raise exception 'not an organizer' using errcode = '42501'; end if;
    if exists (select from unnest(people) as p (id) where not app.friends(me, p.id)) then
        raise exception 'only friends can be invited' using errcode = '42501';
    end if;
    perform app.tell(p.id, 'group_invite', circle => group_invite.circle) from unnest(people) as p (id)
    where not exists (select from app.circle_member c where c.circle_id = group_invite.circle and c.user_id = p.id);
    insert into app.circle_member (circle_id, user_id) select group_invite.circle, p.id from unnest(people) as p (id) on conflict do nothing;
    if (select count(*) from app.circle_member c where c.circle_id = group_invite.circle) > 50 then
        raise exception 'the group is full' using errcode = 'CDN05';
    end if;
end $$;

create function public.group_create(name text, people uuid[]) returns uuid
language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
    me uuid := app.me();
    made uuid;
begin
    perform app.limited('group', 5);
    insert into app.circle (name) values (trim(group_create.name)) returning id into made;
    insert into app.circle_member (circle_id, user_id, organizer, joined) values (made, me, true, true);
    perform public.group_invite(made, people);
    return made;
end $$;

-- Joins, declines or leaves.
create function public.group_answer(circle uuid, joins boolean) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if joins then
        update app.circle_member c set joined = true, since = now() where c.circle_id = circle and c.user_id = me and not c.joined;
    else
        delete from app.circle_member c where c.circle_id = circle and c.user_id = me;
    end if;
end $$;

create function public.group_rename(circle uuid, name text) returns void
language plpgsql security definer set search_path = '' as $$
begin
    if not app.organizes(circle, app.me()) then raise exception 'not an organizer' using errcode = '42501'; end if;
    update app.circle c set name = trim(group_rename.name) where c.id = circle;
end $$;

create function public.group_person(circle uuid, person uuid, change text) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if person = me or not app.organizes(circle, me) then raise exception 'not an organizer' using errcode = '42501'; end if;
    case change
        when 'remove' then
            delete from app.circle_member c where c.circle_id = circle and c.user_id = person;
            delete from app.post p where p.circle_id = circle and p.author = person;
        when 'organizer' then update app.circle_member c set organizer = true where c.circle_id = circle and c.user_id = person and c.joined;
        when 'member' then update app.circle_member c set organizer = false where c.circle_id = circle and c.user_id = person;
    end case;
end $$;

create or replace function public.person_block(person uuid, active boolean) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.user_id();
begin
    if not active then
        delete from app.block b where b.blocker = me and b.blocked = person;
        return;
    end if;
    if person = me or not app.known(person) then raise exception 'unknown person' using errcode = '22023'; end if;
    insert into app.block (blocker, blocked) values (me, person) on conflict do nothing;
    delete from app.link l where l.a = least(me, person) and l.b = greatest(me, person);
    delete from app.cheer c using app.moment o where o.id = c.moment_id and (o.user_id, c.user_id) in ((me, person), (person, me));
    delete from app.reaction r using app.post p where p.id = r.post_id and (p.author, r.user_id) in ((me, person), (person, me));
    delete from app.notice n where (n.user_id, n.actor) in ((me, person), (person, me));
    -- Nobody stays in a challenge or a group that belongs to the other.
    delete from app.participant p using app.challenge c where c.id = p.challenge_id and (c.owner, p.user_id) in ((me, person), (person, me));
    delete from app.circle_member c using app.circle_member o where o.circle_id = c.circle_id and o.organizer and o.joined and not c.organizer and (o.user_id, c.user_id) in ((me, person), (person, me));
end $$;

-- ---------------------------------------------------------------- photos and videos

-- Files are named "person/something.jpg". Nobody can open one without seeing the post or proof that it belongs to.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('media', 'media', false, 26214400, array['image/jpeg', 'video/mp4'])
on conflict (id) do update set public = false, file_size_limit = excluded.file_size_limit, allowed_mime_types = excluded.allowed_mime_types;

create function app.may_send(file text) returns boolean language sql stable security definer set search_path = '' as $$
    select split_part(file, '/', 1) = auth.uid()::text and file ~ '^[0-9a-f-]{36}/[0-9a-f-]{36}\.(jpg|mp4)$'
        and exists (select from app.member m where m.user_id = auth.uid() and not m.minor and coalesce(m.suspended_until <= now(), true))
        and (select count(*) from storage.objects o where o.bucket_id = 'media' and o.owner_id = auth.uid()::text) < 500
        and (select count(*) from storage.objects o where o.bucket_id = 'media' and o.owner_id = auth.uid()::text and o.created_at > now() - interval '1 day') < 30
$$;

create function app.may_open(file text) returns boolean language sql stable security definer set search_path = '' as $$
    select split_part(file, '/', 1) = auth.uid()::text
        or exists (select from app.post p where p.media = file and app.sees(p.id))
        or exists (select from app.score s where s.media = file and app.in_challenge(s.challenge_id, auth.uid()) and app.shown(s.user_id))
        or (exists (select from app.moderator m where m.user_id = auth.uid()) and exists (select from app.report r where r.media = file))
$$;

create policy "send own media" on storage.objects for insert to authenticated with check (bucket_id = 'media' and app.may_send(name));
create policy "open media of people you know" on storage.objects for select to authenticated using (bucket_id = 'media' and app.may_open(name));
create policy "remove own media" on storage.objects for delete to authenticated using (bucket_id = 'media' and split_part(name, '/', 1) = (select auth.uid())::text);

-- Checks a file that somebody wants to use, and says whether it is a video.
create function app.is_video(file text) returns boolean language plpgsql stable set search_path = '' as $$
declare
    kind text;
begin
    if (select m.minor from app.member m where m.user_id = auth.uid()) then raise exception 'not under 18' using errcode = 'CDN08'; end if;
    select o.metadata ->> 'mimetype' into kind from storage.objects o where o.bucket_id = 'media' and o.name = file and split_part(file, '/', 1) = auth.uid()::text;
    if not found then raise exception 'unknown file' using errcode = '22023'; end if;
    return kind = 'video/mp4';
end $$;

-- The caller's files that nothing uses any more, or all of them. The app removes them, because only the
-- storage service can. A file that was sent just now may still get its post.
create function public.media_left(everything boolean) returns jsonb
language sql stable security definer set search_path = '' as $$
    select coalesce(jsonb_agg(o.name), '[]') from storage.objects o
    where o.bucket_id = 'media' and split_part(o.name, '/', 1) = app.user_id()::text and (everything or (o.created_at < now() - interval '1 hour'
        and not exists (select from app.post p where p.media = o.name) and not exists (select from app.score s where s.media = o.name)))
$$;

create or replace function public.delete_account() returns void
language plpgsql security definer set search_path = '' as $$
begin
    if auth.uid() is null then raise exception 'not signed in' using errcode = '42501'; end if;
    -- Otherwise the files would stay behind without an owner.
    if public.media_left(true) <> '[]' then raise exception 'remove the files first' using errcode = 'CDN07'; end if;
    delete from auth.users where id = auth.uid();
end $$;

-- ---------------------------------------------------------------- posts

create function public.post_create(body text, card jsonb, media text, width integer, height integer, circle uuid, challenge uuid) returns uuid
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
    made uuid;
begin
    perform app.limited('post', 30);
    if circle is not null and not app.in_circle(circle, me) or challenge is not null and not app.in_challenge(challenge, me) then
        raise exception 'not in this group' using errcode = '42501';
    end if;
    -- The same words again and again are spam.
    if length(body) > 0 and (select count(*) from app.post p where p.author = me and p.body = trim(post_create.body) and p.created_at > now() - interval '1 day') >= 2 then
        raise exception 'the same again' using errcode = 'CDN05';
    end if;
    insert into app.post (author, circle_id, challenge_id, body, card, media, video, width, height)
    values (me, circle, challenge, trim(post_create.body), card, media, case when media is null then false else app.is_video(media) end, width, height) returning id into made;
    return made;
end $$;

create function app.may_remove(author uuid, circle uuid) returns boolean language sql stable set search_path = '' as $$
    select author = auth.uid() or (circle is not null and app.organizes(circle, auth.uid()))
$$;

create function public.post_delete(post uuid) returns void
language sql security definer set search_path = '' as $$
    delete from app.post p where p.id = post and app.may_remove(p.author, p.circle_id) and app.me() is not null
$$;

create function public.post_react(post uuid, kind text) returns void
language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
    me uuid := app.me();
begin
    if kind is null then
        delete from app.reaction r where r.post_id = post and r.user_id = me;
    elsif app.sees(post) then
        insert into app.reaction as r (post_id, user_id, kind) values (post, me, post_react.kind) on conflict (post_id, user_id) do update set kind = excluded.kind;
        perform app.tell(p.author, 'reaction', post => p.id) from app.post p where p.id = post;
    end if;
end $$;

create function public.comment_add(post uuid, body text) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    perform app.limited('comment', 200);
    if not app.sees(post) then raise exception 'unknown post' using errcode = '22023'; end if;
    if (select count(*) from app.comment c where c.author = me and c.body = trim(comment_add.body) and length(c.body) > 12 and c.created_at > now() - interval '1 day') >= 3 then
        raise exception 'the same again' using errcode = 'CDN05';
    end if;
    insert into app.comment (post_id, author, body) values (post, me, trim(comment_add.body));
    perform app.tell(p.author, 'comment', post => p.id) from app.post p where p.id = post;
end $$;

create function public.comment_delete(comment bigint) returns void
language sql security definer set search_path = '' as $$
    delete from app.comment c using app.post p where c.id = comment and p.id = c.post_id and (p.author = auth.uid() or app.may_remove(c.author, p.circle_id)) and app.me() is not null
$$;

create function app.post_json(p app.post) returns jsonb language sql stable set search_path = '' as $$
    select jsonb_build_object('id', p.id, 'person', p.author, 'name', (select m.name from app.member m where m.user_id = p.author), 'body', p.body, 'card', p.card,
        'media', p.media, 'video', p.video, 'width', p.width, 'height', p.height, 'at', p.created_at, 'circle', p.circle_id, 'challenge', p.challenge_id, 'mine', app.may_remove(p.author, p.circle_id),
        'reactions', coalesce((select jsonb_object_agg(r.kind, r.n) from (select r.kind, count(*) as n from app.reaction r where r.post_id = p.id group by r.kind) r), '{}'),
        'reacted', (select r.kind from app.reaction r where r.post_id = p.id and r.user_id = auth.uid()),
        'comments', (select count(*) from app.comment c where c.post_id = p.id and c.removed_at is null and app.shown(c.author)))
$$;

-- Twenty posts from before a moment: of friends, groups and challenges together, or of one group or challenge.
create function public.social_feed(before timestamptz, circle uuid, challenge uuid) returns jsonb
language sql stable security definer set search_path = '' as $$
with me as (select app.me() as id),
sources as (
    select me.id as author, null::uuid as circle_id, null::uuid as challenge_id from me where social_feed.circle is null and social_feed.challenge is null
    union all select case when l.a = me.id then l.b else l.a end, null, null from app.link l join me on me.id in (l.a, l.b) where l.accepted and social_feed.circle is null and social_feed.challenge is null
    union all select null, c.circle_id, null from app.circle_member c join me on me.id = c.user_id where c.joined and social_feed.challenge is null and (social_feed.circle is null or c.circle_id = social_feed.circle)
    union all select null, null, p.challenge_id from app.participant p join me on me.id = p.user_id where p.joined and social_feed.circle is null and (social_feed.challenge is null or p.challenge_id = social_feed.challenge)
),
found as (
    select p.* from sources s cross join lateral (
        select p.* from app.post p
        where p.created_at < coalesce(before, 'infinity') and p.removed_at is null and case
                when s.author is not null then p.author = s.author and p.circle_id is null and p.challenge_id is null
                when s.circle_id is not null then p.circle_id = s.circle_id
                else p.challenge_id = s.challenge_id end
            and app.shown(p.author) and not exists (select from app.mute u where u.user_id = auth.uid() and u.muted = p.author)
        order by p.created_at desc limit 20) p
    order by p.created_at desc limit 20
)
select coalesce(jsonb_agg(app.post_json(f::app.post) order by f.created_at desc), '[]') from found f
$$;

-- One post with everything said about it, or null when it is gone.
create function public.post_open(post uuid) returns jsonb
language sql stable security definer set search_path = '' as $$
    select app.post_json(p) || jsonb_build_object('talk', coalesce((
        select jsonb_agg(jsonb_build_object('id', c.id, 'person', c.author, 'name', m.name, 'body', c.body, 'at', c.created_at, 'mine', p.author = auth.uid() or app.may_remove(c.author, p.circle_id)) order by c.id)
        from (select * from app.comment c where c.post_id = p.id and c.removed_at is null and app.shown(c.author) order by c.id desc limit 200) c join app.member m on m.user_id = c.author), '[]'))
    from app.post p where p.id = post and app.me() is not null and app.sees(p.id)
$$;

create function public.content_report(post uuid, comment bigint, reason text, note text) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.user_id();
    done integer;
begin
    perform app.limited('report', 10);
    insert into app.report (reporter, reported, name, reason, note, minor, post_id, comment_id, quote, media)
    select me, m.user_id, m.name, content_report.reason, trim(content_report.note), m.minor or (select r.minor from app.member r where r.user_id = me), t.post_id, t.comment_id, t.body, t.media
    from (
        select p.author, p.id as post_id, null::bigint as comment_id, p.body, p.media from app.post p where p.id = post and comment is null and app.sees(p.id)
        union all
        select c.author, null, c.id, c.body, null from app.comment c where c.id = comment and c.removed_at is null and app.sees(c.post_id) and app.shown(c.author)
    ) t join app.member m on m.user_id = t.author where m.user_id <> me;
    get diagnostics done = row_count;
    if done = 0 then raise exception 'unknown post' using errcode = '22023'; end if;
end $$;

-- ---------------------------------------------------------------- challenges

create function app.steps(period text, n integer) returns interval language sql immutable set search_path = '' as $$
    select case period when 'day' then make_interval(days => n) when 'week' then make_interval(days => 7 * n) else make_interval(months => n) end
$$;

-- The last day of the round that a day belongs to. A challenge that does not repeat has one round.
create function app.round_end(c app.challenge, day date) returns date language sql immutable set search_path = '' as $$
    select (c.starts + app.steps(c.period, c.periods * (1 + case when c.repeats then greatest(0, case c.period
        when 'month' then ((extract(year from day) - extract(year from c.starts)) * 12 + extract(month from day) - extract(month from c.starts) - case when extract(day from day) < extract(day from c.starts) then 1 else 0 end)::integer
        when 'week' then (day - c.starts) / 7 else day - c.starts end) / c.periods else 0 end)))::date - 1
$$;

create function app.round_start(c app.challenge, day date) returns date language sql immutable set search_path = '' as $$
    select (app.round_end(c, day) + 1 - app.steps(c.period, c.periods))::date
$$;

create function app.ends(c app.challenge) returns date language sql immutable set search_path = '' as $$
    select least(coalesce(c.stopped, 'infinity'), case when c.repeats then 'infinity' else app.round_end(c, c.starts) end)
$$;

-- Three days to correct something after the end of a round. Then the result stands.
create function app.open_day(c app.challenge, day date) returns boolean language sql stable set search_path = '' as $$
    select day between c.starts and least(app.ends(c), current_date + 1) and current_date <= app.round_end(c, day) + 3
$$;

create function app.most_a_day(measure text) returns integer language sql immutable set search_path = '' as $$
    select case measure when 'workouts' then 3 when 'minutes' then 180 when 'steps' then 30000 when 'reps' then 2000 else 1 end
$$;

-- The highest goal for one person. Nobody is asked to train every day without rest.
create function app.most_goal(measure text, period text, minors boolean) returns integer language sql immutable set search_path = '' as $$
    select case measure || ' ' || period
        when 'workouts day' then 1 when 'workouts week' then case when minors then 5 else 6 end when 'workouts month' then case when minors then 22 else 26 end
        when 'minutes day' then case when minors then 90 else 120 end when 'minutes week' then case when minors then 600 else 900 end when 'minutes month' then case when minors then 2400 else 3600 end
        when 'steps day' then case when minors then 15000 else 25000 end when 'steps week' then case when minors then 100000 else 140000 end when 'steps month' then case when minors then 400000 else 600000 end
        when 'reps day' then case when minors then 150 else 500 end when 'reps week' then case when minors then 750 else 3000 end when 'reps month' then case when minors then 3000 else 13000 end
        when 'done day' then 1 when 'done week' then 7 else 28 end
$$;

create function app.invite_all(c app.challenge, people uuid[]) returns void language plpgsql set search_path = '' as $$
declare
    me uuid := auth.uid();
    minors boolean;
begin
    -- In a group everybody can be asked. Otherwise only friends.
    if exists (select from unnest(people) as p (id) where not app.friends(me, p.id) and not coalesce(app.in_circle(c.circle_id, p.id), false)) then
        raise exception 'only friends can be invited' using errcode = '42501';
    end if;
    perform app.tell(p.id, 'challenge_invite', challenge => c.id) from unnest(people) as p (id)
    where not exists (select from app.participant q where q.challenge_id = c.id and q.user_id = p.id);
    insert into app.participant (challenge_id, user_id, joined) select c.id, p.id, p.id = me from unnest(people || me) as p (id) on conflict do nothing;
    if (select count(*) from app.participant p where p.challenge_id = c.id) > 50 then raise exception 'too many people' using errcode = 'CDN05'; end if;
    select bool_or(m.minor) into minors from app.participant p join app.member m using (user_id) where p.challenge_id = c.id;
    -- No contest for the most and no photos with somebody under 18, and lower limits.
    if (minors and (c.mode = 'most' or c.proof <> 'none'))
        or (c.period = 'day' and c.measure in ('workouts', 'minutes') and c.rest_days = '{}')
        or (c.mode = 'each' and c.target > app.most_goal(c.measure, c.period, minors))
        or (c.mode = 'together' and c.target > app.most_goal(c.measure, c.period, minors)::bigint * c.periods * (select count(*) from app.participant p where p.challenge_id = c.id)) then
        raise exception 'not with this group' using errcode = 'CDN03';
    end if;
end $$;

drop function public.challenge_create(text, text, integer, date, integer, uuid[]);
create function public.challenge_create(plan jsonb, people uuid[]) returns uuid
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
    made app.challenge;
begin
    perform app.limited('challenge', 10);
    delete from app.challenge c where not exists (select from app.participant p where p.challenge_id = c.id);
    insert into app.challenge (owner, measure, what, title, mode, target, starts, period, periods, rest_days, misses, breaks, proof, confirmations, teams, repeats, circle_id)
    select me, p.measure, p.what, p.title, p.mode, p.target, p.starts, p.period, p.periods, coalesce(p.rest_days, '{}'), p.misses, coalesce(p.breaks, 'free'), coalesce(p.proof, 'none'), coalesce(p.confirmations, 0), p.teams, coalesce(p.repeats, false), p.circle
    from jsonb_to_record(plan) as p (measure text, what text, title text, mode text, target integer, starts date, period text, periods integer, rest_days integer[], misses integer, breaks text, proof text, confirmations integer, teams text[], repeats boolean, circle uuid)
    returning * into made;
    if made.starts not between current_date - 31 and current_date + 60 or exists (select from unnest(made.teams) as t (name) where length(trim(t.name)) not between 1 and 30 or t.name ~ '[[:cntrl:]]') then
        raise exception 'not a usable challenge' using errcode = '22023';
    end if;
    if made.circle_id is not null and not app.in_circle(made.circle_id, me) then raise exception 'not in this group' using errcode = '42501'; end if;
    perform app.invite_all(made, people);
    return made.id;
end $$;

create function public.challenge_invite(challenge uuid, people uuid[]) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
    c app.challenge;
begin
    select * into c from app.challenge o where o.id = challenge and o.owner = me;
    if not found then raise exception 'not the organizer' using errcode = '42501'; end if;
    perform app.invite_all(c, people);
end $$;

-- Joins, with a team when there are teams, or changes team, declines or leaves.
drop function public.challenge_answer(uuid, boolean);
create function public.challenge_answer(challenge uuid, joins boolean, team integer) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if joins then
        update app.participant p set joined = true, team = case when c.teams is null then null else least(greatest(coalesce(challenge_answer.team, 0), 0), cardinality(c.teams) - 1) end
        from app.challenge c where c.id = p.challenge_id and p.challenge_id = challenge and p.user_id = me;
    else
        delete from app.participant p where p.challenge_id = challenge and p.user_id = me;
        -- Without the person who started it, a challenge that nobody joined yet has no meaning.
        delete from app.challenge c where c.id = challenge and not exists (select from app.participant p where p.challenge_id = c.id and p.joined);
    end if;
end $$;

create function public.challenge_remove(challenge uuid, person uuid) returns void
language sql security definer set search_path = '' as $$
    delete from app.participant p using app.challenge c where c.id = p.challenge_id and p.challenge_id = challenge and p.user_id = person and c.owner = app.me() and person <> c.owner
$$;

-- No new round after this one.
create function public.challenge_stop(challenge uuid) returns void
language sql security definer set search_path = '' as $$
    update app.challenge c set stopped = app.round_end(c, greatest(current_date, c.starts)) where c.id = challenge and c.owner = app.me() and c.repeats and c.stopped is null
$$;

-- Something that changes has to be confirmed again.
create function app.score_changed() returns trigger language plpgsql set search_path = '' as $$
begin
    delete from app.vote v where (v.challenge_id, v.user_id, v.day) = (new.challenge_id, new.user_id, new.day);
    return null;
end $$;
create trigger score_changed after update on app.score for each row
    when ((old.value, old.extra, old.media) is distinct from (new.value, new.extra, new.media)) execute function app.score_changed();

create or replace function public.challenge_scores(items jsonb) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if jsonb_typeof(items) <> 'array' or jsonb_array_length(items) > 1000 then
        raise exception 'expected at most 1000 items' using errcode = '22023';
    end if;
    insert into app.score as s (challenge_id, user_id, day, value, by_hand)
    select p.challenge_id, me, t.day, t.value, t.by_hand
    from jsonb_to_recordset(items) as t (challenge uuid, day date, value integer, by_hand boolean)
    join app.participant p on p.challenge_id = t.challenge and p.user_id = me and p.joined
    join app.challenge c on c.id = p.challenge_id
    where app.open_day(c, t.day) and t.value <= app.most_a_day(c.measure) and c.measure not in ('reps', 'done')
    on conflict (challenge_id, user_id, day) do update set value = excluded.value, by_hand = excluded.by_hand where (s.value, s.by_hand) is distinct from (excluded.value, excluded.by_hand);
end $$;

-- What somebody enters for a day: a number, a tick, or proof for what the app measured.
create function public.challenge_entry(challenge uuid, day date, amount integer, camera boolean, note text, media text) returns void
language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
    me uuid := app.me();
    c app.challenge;
    moving boolean := false;
begin
    select o.* into c from app.challenge o where o.id = challenge and app.in_challenge(o.id, me);
    if not found or not app.open_day(c, day) or amount > app.most_a_day(c.measure) or (amount > 0 and c.measure not in ('reps', 'done')) then
        raise exception 'not a usable entry' using errcode = '22023';
    end if;
    if media is not null then
        moving := app.is_video(media);
        if c.proof = 'photo' and moving or c.proof = 'video' and not moving then raise exception 'the wrong kind of proof' using errcode = '22023'; end if;
    end if;
    insert into app.score as s (challenge_id, user_id, day, value, by_hand, extra, camera, note, media, video)
    values (challenge, me, challenge_entry.day, 0, false, amount, challenge_entry.camera, nullif(trim(challenge_entry.note), ''), challenge_entry.media, moving)
    on conflict (challenge_id, user_id, day) do update set extra = excluded.extra, camera = excluded.camera, note = excluded.note,
        media = coalesce(excluded.media, s.media), video = case when excluded.media is null then s.video else excluded.video end;
    if c.confirmations > 0 and (media is not null or c.proof = 'none') then
        perform app.tell(p.user_id, 'proof', challenge => c.id) from app.participant p where p.challenge_id = c.id and p.joined;
    end if;
end $$;

create function public.challenge_vote(challenge uuid, person uuid, day date, agrees boolean) returns void
language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
    me uuid := app.me();
begin
    if person = me or not app.in_challenge(challenge, me) or not app.shown(person) then raise exception 'not possible' using errcode = '42501'; end if;
    insert into app.vote as v (challenge_id, user_id, day, voter, agrees)
    select s.challenge_id, s.user_id, s.day, me, challenge_vote.agrees from app.score s join app.challenge c on c.id = s.challenge_id
    where s.challenge_id = challenge and s.user_id = person and s.day = challenge_vote.day and c.confirmations > 0 and app.open_day(c, s.day)
    on conflict (challenge_id, user_id, day, voter) do update set agrees = excluded.agrees;
    if found then perform app.tell(person, case when agrees then 'proof_yes' else 'proof_no' end, challenge => challenge); end if;
end $$;

-- Who answers for a break: the person who started the challenge, or anybody else when that is the one who asks.
create function app.answers(c app.challenge, asker uuid, person uuid) returns boolean language sql stable set search_path = '' as $$
    select person <> asker and app.in_challenge(c.id, person) and (person = c.owner or asker = c.owner or not app.in_challenge(c.id, c.owner))
$$;

drop function public.challenge_excuse(uuid, integer, boolean);
create function public.challenge_break(challenge uuid, first_day date, last_day date, reason text, note text) returns void
language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
    me uuid := app.me();
    c app.challenge;
    asks boolean;
begin
    perform app.limited('break', 20);
    select o.* into c from app.challenge o where o.id = challenge and app.in_challenge(o.id, me);
    if not found or c.breaks = 'none' or last_day < c.starts or first_day > app.ends(c) or not app.open_day(c, greatest(least(first_day, current_date), c.starts)) then
        raise exception 'not possible in this challenge' using errcode = '22023';
    end if;
    asks := c.breaks = 'ask' and exists (select from app.participant p where p.challenge_id = c.id and app.answers(c, me, p.user_id));
    insert into app.break (challenge_id, user_id, first_day, last_day, reason, note, state)
    values (c.id, me, challenge_break.first_day, challenge_break.last_day, challenge_break.reason, trim(challenge_break.note), case when asks then 'asked' else 'yes' end);
    if asks then perform app.tell(p.user_id, 'break_ask', challenge => c.id) from app.participant p where p.challenge_id = c.id and app.answers(c, me, p.user_id); end if;
end $$;

create function public.break_cancel(break bigint) returns void
language sql security definer set search_path = '' as $$
    delete from app.break b where b.id = break and b.user_id = app.me()
$$;

create function public.break_answer(break bigint, agrees boolean) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
    b app.break;
begin
    update app.break o set state = case when agrees then 'yes' else 'no' end from app.challenge c
    where o.id = break and c.id = o.challenge_id and o.state = 'asked' and app.answers(c, o.user_id, me) returning o.* into b;
    if found then perform app.tell(b.user_id, case when agrees then 'break_yes' else 'break_no' end, challenge => b.challenge_id); end if;
end $$;

-- Every day of everybody who joined, and whether it counts: 'counts', 'waiting' for others, 'refused', or 'proof' when that is missing.
create function app.entries(challenge uuid) returns table (user_id uuid, day date, value integer, extra integer, by_hand boolean, camera boolean, note text, media text, video boolean, state text, voted boolean)
language sql stable set search_path = '' as $$
    select s.user_id, s.day, least(s.value + s.extra, app.most_a_day(c.measure)), s.extra, s.by_hand or (s.extra > 0 and not s.camera), s.camera, s.note, s.media, s.video,
        case when c.proof <> 'none' and s.media is null then 'proof' when v.no > v.yes then 'refused' when v.yes < least(c.confirmations, n.joined - 1) then 'waiting' else 'counts' end, v.mine
    from app.challenge c join app.score s on s.challenge_id = c.id
    cross join (select count(*) as joined from app.participant p where p.challenge_id = entries.challenge and p.joined) n
    cross join lateral (select count(*) filter (where v.agrees) as yes, count(*) filter (where not v.agrees) as no, bool_or(v.agrees) filter (where v.voter = auth.uid()) as mine
        from app.vote v where v.challenge_id = s.challenge_id and v.user_id = s.user_id and v.day = s.day) v
    where c.id = entries.challenge and s.value + s.extra > 0
$$;

-- With [full] the days of everybody in this round and the one before, otherwise only those of the caller.
create function app.challenge_json(c app.challenge, inside boolean, complete boolean) returns jsonb language sql stable set search_path = '' as $$
with e as (select * from app.entries(c.id) e where e.day >= app.round_start(c, greatest(app.round_start(c, current_date) - 1, c.starts))),
now_ as (select app.round_start(c, least(greatest(current_date, c.starts), app.ends(c))) as first)
select jsonb_build_object('id', c.id, 'mine', c.owner = auth.uid(), 'by', (select m.name from app.member m where m.user_id = c.owner and app.shown(m.user_id)), 'measure', c.measure, 'what', c.what, 'title', c.title,
    'mode', c.mode, 'target', c.target, 'starts', c.starts, 'period', c.period, 'periods', c.periods, 'rest_days', c.rest_days, 'misses', c.misses, 'breaks', c.breaks, 'proof', c.proof, 'confirmations', c.confirmations,
    'teams', c.teams, 'repeats', c.repeats, 'stopped', c.stopped, 'circle', c.circle_id, 'joined', inside,
    'total', (select coalesce(sum(e.value), 0) from e, now_ where e.state = 'counts' and e.day >= now_.first),
    'waiting', (select count(*) from e where inside and e.state = 'waiting' and e.voted is null and e.user_id <> auth.uid() and app.shown(e.user_id)),
    'people', (select jsonb_agg(jsonb_build_object(
        -- Only friends see who somebody under 18 is.
        'id', case when app.shown(m.user_id) then m.user_id end, 'name', case when app.shown(m.user_id) then m.name end,
        'joined', q.joined, 'team', q.team,
        'total', case when inside then (select coalesce(sum(e.value), 0) from e, now_ where e.user_id = q.user_id and e.state = 'counts' and e.day >= now_.first) else 0 end,
        'breaks', case when inside then coalesce((select jsonb_agg(jsonb_strip_nulls(jsonb_build_object('id', b.id, 'from', b.first_day, 'to', b.last_day, 'state', b.state,
                'reason', case when b.user_id = auth.uid() or app.answers(c, b.user_id, auth.uid()) then b.reason end, 'note', case when b.user_id = auth.uid() or app.answers(c, b.user_id, auth.uid()) then b.note end)) order by b.first_day)
            from app.break b where b.challenge_id = c.id and b.user_id = q.user_id and (b.state = 'yes' or b.user_id = auth.uid() or app.answers(c, b.user_id, auth.uid()))), '[]') else '[]' end,
        'scores', case when inside and (complete or q.user_id = auth.uid()) then coalesce((select jsonb_agg(jsonb_strip_nulls(jsonb_build_object('day', e.day, 'value', e.value, 'extra', nullif(e.extra, 0), 'by_hand', e.by_hand, 'camera', nullif(e.camera, false),
                'state', nullif(e.state, 'counts'), 'voted', e.voted, 'note', case when app.shown(q.user_id) then e.note end, 'media', case when app.shown(q.user_id) then e.media end, 'video', nullif(e.video, false))) order by e.day)
            from e where e.user_id = q.user_id), '[]') else '[]' end
        ) order by q.user_id) from app.participant q join app.member m on m.user_id = q.user_id where q.challenge_id = c.id and not app.blocked(auth.uid(), q.user_id)))
$$;

create function public.challenge_open(challenge uuid) returns jsonb
language sql stable security definer set search_path = '' as $$
    select app.challenge_json(c, p.joined, true) from app.challenge c join app.participant p on p.challenge_id = c.id and p.user_id = app.me() where c.id = challenge
$$;

-- ---------------------------------------------------------------- everything the caller may see

create or replace function public.social_state() returns jsonb
language sql stable security definer set search_path = '' as $$
with me as (select * from app.member m where m.user_id = app.user_id()),
others as (
    select case when l.a = me.user_id then l.b else l.a end as id, l.accepted, l.asked_by from app.link l join me on me.user_id in (l.a, l.b)
)
select jsonb_build_object(
    'me', (select jsonb_build_object('id', me.user_id, 'name', me.name, 'minor', me.minor, 'shares', me.shares, 'suspended', coalesce(me.suspended_until > now(), false)) from me),
    'moderator', exists (select from app.moderator m where m.user_id = auth.uid()),
    'decisions', coalesce((select jsonb_agg(jsonb_build_object('id', d.id, 'kind', d.kind, 'reason', d.reason, 'until', d.until, 'appealed', d.appeal is not null, 'answer', d.appeal_answer, 'overturned', d.overturned) order by d.id desc)
        from app.decision d where d.user_id = auth.uid() and (not d.seen or d.until > now() or (d.appeal is not null and d.created_at > now() - interval '60 days'))), '[]'),
    'friends', coalesce((select jsonb_agg(jsonb_build_object('id', o.id, 'name', m.name, 'state', case when o.accepted then 'friend' when o.asked_by = auth.uid() then 'waiting' else 'asks' end,
        'muted', exists (select from app.mute u where u.user_id = auth.uid() and u.muted = o.id)) order by lower(m.name), o.id) from others o join app.member m on m.user_id = o.id), '[]'),
    'blocked', coalesce((select jsonb_agg(jsonb_build_object('id', b.blocked, 'name', m.name) order by lower(m.name)) from app.block b join app.member m on m.user_id = b.blocked where b.blocker = auth.uid()), '[]'),
    'notices', coalesce((select jsonb_agg(jsonb_build_object('id', x.id, 'kind', x.kind, 'name', x.name, 'post', x.post_id, 'circle', x.circle_id, 'challenge', x.challenge_id, 'at', x.created_at, 'seen', x.seen) order by x.id desc) from (
        select n.*, m.name from app.notice n join app.member m on m.user_id = n.actor where n.user_id = auth.uid() and app.shown(n.actor) order by n.id desc limit 50) x), '[]'),
    'groups', coalesce((select jsonb_agg(jsonb_build_object('id', c.id, 'name', c.name, 'organizer', mine.organizer, 'joined', mine.joined,
        'people', (select jsonb_agg(jsonb_build_object('id', case when app.shown(m.user_id) then m.user_id end, 'name', case when app.shown(m.user_id) then m.name end, 'organizer', o.organizer, 'joined', o.joined) order by o.organizer desc, o.since, o.user_id)
            from app.circle_member o join app.member m on m.user_id = o.user_id where o.circle_id = c.id and not app.blocked(auth.uid(), o.user_id))) order by lower(c.name), c.id)
        from app.circle c join app.circle_member mine on mine.circle_id = c.id and mine.user_id = auth.uid() where exists (select from me)), '[]'),
    'moments', coalesce((select jsonb_agg(to_jsonb(x) order by x.day desc, x.id desc) from (
        select o.id, o.user_id as person, m.name, o.kind, o.minutes, o.day, o.by_hand,
            (select count(*) from app.cheer c where c.moment_id = o.id) as cheers,
            exists (select from app.cheer c where c.moment_id = o.id and c.user_id = auth.uid()) as cheered
        from app.moment o join app.member m on m.user_id = o.user_id
        where o.day >= current_date - 14 and coalesce(m.suspended_until <= now(), true) and (o.user_id = auth.uid() or o.user_id in (select f.id from others f where f.accepted))
            and exists (select from me)
            and not exists (select from app.mute u where u.user_id = auth.uid() and u.muted = o.user_id)
        order by o.day desc, o.id desc limit 60) x), '[]'),
    'challenges', coalesce((select jsonb_agg(app.challenge_json(c, p.joined, false) order by c.starts desc, c.id) from app.challenge c join app.participant p on p.challenge_id = c.id and p.user_id = auth.uid()
        where exists (select from me) and app.ends(c) > current_date - 60), '[]')
)
$$;

-- ---------------------------------------------------------------- moderation

create or replace function public.moderation_state() returns jsonb
language plpgsql stable security definer set search_path = '' as $$
begin
    perform app.moderator_id();
    return jsonb_build_object(
        -- Anything with somebody under 18 comes first.
        'reports', coalesce((select jsonb_agg(jsonb_build_object('id', r.id, 'name', r.name, 'name_now', m.name, 'reason', r.reason, 'note', r.note, 'minor', r.minor, 'at', r.created_at,
            'quote', r.quote, 'media', r.media, 'removable', r.post_id is not null or r.comment_id is not null,
            'earlier', (select count(*) from app.report o where o.reported = r.reported and o.id < r.id), 'decisions', (select count(*) from app.decision d where d.user_id = r.reported),
            'gone', m.user_id is null) order by r.minor desc, r.id) from app.report r left join app.member m on m.user_id = r.reported where r.closed_at is null), '[]'),
        'appeals', coalesce((select jsonb_agg(jsonb_build_object('id', d.id, 'kind', d.kind, 'reason', d.reason, 'until', d.until, 'appeal', d.appeal, 'at', d.created_at,
            'quote', (select r.quote from app.report r where r.id = d.report_id), 'media', (select r.media from app.report r where r.id = d.report_id)) order by d.id)
            from app.decision d where d.appeal is not null and d.appeal_answer is null), '[]'),
        'feedback', coalesce((select jsonb_agg(jsonb_build_object('id', f.id, 'kind', f.kind, 'message', f.message, 'about', f.about, 'at', f.created_at) order by f.id)
            from app.feedback f where f.closed_at is null), '[]'));
end $$;

create or replace function public.moderate(report bigint, kind text, reason text, days integer) returns void
language plpgsql security definer set search_path = '' as $$
declare
    moderator uuid := app.moderator_id();
    r app.report;
    until timestamptz := case when kind = 'suspension' then now() + make_interval(days => least(greatest(days, 1), 3650)) end;
begin
    update app.report o set closed_at = now() where o.id = report and o.closed_at is null returning o.* into r;
    if r.reported is null or kind = '' then return; end if;
    insert into app.decision (report_id, user_id, moderator, kind, reason, until) values (report, r.reported, moderator, kind, trim(moderate.reason), until);
    update app.member m set name = case when kind = 'rename' then '???' else m.name end, suspended_until = greatest(m.suspended_until, until) where m.user_id = r.reported;
    if kind = 'suspension' then delete from app.moment o where o.user_id = r.reported; end if;
    if kind in ('removal', 'suspension') then
        update app.post p set removed_at = now() where p.id = r.post_id;
        update app.comment c set removed_at = now() where c.id = r.comment_id;
    end if;
end $$;

create or replace function public.answer_appeal(decision bigint, overturn boolean, answer text) returns void
language plpgsql security definer set search_path = '' as $$
declare
    person uuid;
    r app.report;
begin
    perform app.moderator_id();
    select o.* into r from app.decision d join app.report o on o.id = d.report_id where d.id = decision and d.appeal is not null and d.appeal_answer is null;
    update app.decision d set appeal_answer = trim(answer), overturned = overturn, until = case when overturn then null else d.until end, seen = false
    where d.id = decision and d.appeal is not null and d.appeal_answer is null returning d.user_id into person;
    update app.member m set suspended_until = (select max(d.until) from app.decision d where d.user_id = person and d.until > now()) where m.user_id = person;
    if overturn then
        update app.post p set removed_at = null where p.id = r.post_id;
        update app.comment c set removed_at = null where c.id = r.comment_id;
    end if;
end $$;

revoke execute on all functions in schema app from public, anon, authenticated;
revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
-- The rules for files run as the person who asks.
grant execute on function app.may_send(text), app.may_open(text) to authenticated;
