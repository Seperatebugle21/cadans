-- Friends, challenges and moderation. Other people have to see this, so unlike the synced data the
-- server can read it. That is why it holds as little as possible: a chosen name and totals per day.
-- No table is reachable directly. Error codes: CDN02 suspended, CDN03 not with this group,
-- CDN04 unknown code, CDN05 too often, CDN06 not taking part.

create table app.member (
    user_id uuid primary key references auth.users (id) on delete cascade,
    name text not null check (name = trim(name) and length(name) between 2 and 30 and name !~ '[[:cntrl:]]'),
    minor boolean not null,
    shares boolean not null default false,
    suspended_until timestamptz,
    created_at timestamptz not null default now()
);

create table app.invite (
    user_id uuid primary key references app.member on delete cascade,
    code_hash bytea not null unique,
    expires_at timestamptz not null default now() + interval '7 days'
);

create table app.link (
    a uuid not null references app.member on delete cascade,
    b uuid not null references app.member on delete cascade,
    asked_by uuid not null,
    accepted boolean not null default false,
    primary key (a, b),
    check (a < b and asked_by in (a, b))
);
create index link_b on app.link (b);

create table app.block (
    blocker uuid not null references app.member on delete cascade,
    blocked uuid not null references app.member on delete cascade,
    primary key (blocker, blocked)
);
create index block_blocked on app.block (blocked);

create table app.mute (
    user_id uuid not null references app.member on delete cascade,
    muted uuid not null references app.member on delete cascade,
    primary key (user_id, muted)
);

create table app.moment (
    id bigint generated always as identity primary key,
    user_id uuid not null references app.member on delete cascade,
    key text not null check (length(key) between 8 and 64),
    kind text not null check (kind ~ '^[A-Za-z]{2,30}$'),
    minutes integer not null check (minutes between 1 and 1440),
    day date not null,
    by_hand boolean not null,
    unique (user_id, key)
);
create index moment_day on app.moment (day);

create table app.cheer (
    moment_id bigint not null references app.moment on delete cascade,
    user_id uuid not null references app.member on delete cascade,
    primary key (moment_id, user_id)
);

create table app.challenge (
    id uuid primary key default gen_random_uuid(),
    owner uuid references app.member on delete set null,
    measure text not null check (measure in ('workouts', 'minutes', 'steps')),
    mode text not null check (mode in ('each', 'together', 'most')),
    target integer check (target > 0),
    starts date not null,
    weeks integer not null check (weeks between 1 and 12),
    created_at timestamptz not null default now(),
    check ((mode = 'most') = (target is null))
);
create index challenge_owner on app.challenge (owner);

create table app.participant (
    challenge_id uuid not null references app.challenge on delete cascade,
    user_id uuid not null references app.member on delete cascade,
    joined boolean not null default false,
    -- Weeks without a goal, because of illness or a holiday. The reason stays with the person.
    excused integer[] not null default '{}' check (cardinality(excused) <= 12),
    primary key (challenge_id, user_id)
);
create index participant_user on app.participant (user_id);

create table app.score (
    challenge_id uuid not null,
    user_id uuid not null,
    day date not null,
    value integer not null check (value between 0 and 30000),
    by_hand boolean not null,
    primary key (challenge_id, user_id, day),
    foreign key (challenge_id, user_id) references app.participant on delete cascade
);

create table app.tally (
    user_id uuid not null references auth.users (id) on delete cascade,
    what text not null,
    day date not null default current_date,
    n integer not null default 0,
    primary key (user_id, what, day)
);

create table app.moderator (user_id uuid primary key references auth.users (id) on delete cascade);

create table app.report (
    id bigint generated always as identity primary key,
    reporter uuid references auth.users (id) on delete set null,
    reported uuid references auth.users (id) on delete set null,
    -- What the name was, because somebody can change it after a report.
    name text not null,
    reason text not null check (reason in ('name', 'harassment', 'minor', 'cheating', 'other')),
    note text not null check (length(note) <= 1000),
    minor boolean not null,
    created_at timestamptz not null default now(),
    closed_at timestamptz
);

create table app.decision (
    id bigint generated always as identity primary key,
    report_id bigint references app.report on delete set null,
    user_id uuid not null references auth.users (id) on delete cascade,
    moderator uuid references auth.users (id) on delete set null,
    kind text not null check (kind in ('warning', 'rename', 'suspension')),
    reason text not null check (length(reason) between 10 and 1000),
    until timestamptz,
    created_at timestamptz not null default now(),
    seen boolean not null default false,
    appeal text check (length(appeal) between 10 and 1000),
    appeal_answer text check (length(appeal_answer) between 10 and 1000),
    overturned boolean
);
create index decision_user on app.decision (user_id);

create table app.feedback (
    id bigint generated always as identity primary key,
    user_id uuid references auth.users (id) on delete cascade,
    kind text not null check (kind in ('problem', 'idea', 'other')),
    message text not null check (length(message) between 5 and 2000),
    about text not null check (length(about) <= 200),
    created_at timestamptz not null default now(),
    closed_at timestamptz
);

do $$
declare
    name text;
begin
    for name in select tablename from pg_tables where schemaname = 'app' loop
        execute format('alter table app.%I enable row level security', name);
        execute format('revoke all on app.%I from public, anon, authenticated', name);
    end loop;
end $$;

-- ---------------------------------------------------------------- helpers

create function app.user_id() returns uuid language plpgsql stable set search_path = '' as $$
begin
    if auth.uid() is null then raise exception 'not signed in' using errcode = '42501'; end if;
    return auth.uid();
end $$;

-- The caller, but only when taking part and not suspended.
create function app.me() returns uuid language plpgsql stable set search_path = '' as $$
declare
    until timestamptz;
begin
    select m.suspended_until into until from app.member m where m.user_id = app.user_id();
    if not found then raise exception 'not taking part' using errcode = 'CDN06'; end if;
    if until > now() then raise exception 'suspended' using errcode = 'CDN02'; end if;
    return auth.uid();
end $$;

create function app.limited(what text, most integer) returns void language plpgsql set search_path = '' as $$
#variable_conflict use_column
declare
    used integer;
begin
    insert into app.tally as t (user_id, what, n) values (app.user_id(), limited.what, 1)
    on conflict (user_id, what, day) do update set n = t.n + 1 returning n into used;
    if used > most then raise exception 'too often today' using errcode = 'CDN05'; end if;
    delete from app.tally t where t.user_id = auth.uid() and t.day < current_date;
end $$;

create function app.friends(one uuid, other uuid) returns boolean language sql stable set search_path = '' as $$
    select exists (select from app.link l where l.a = least(one, other) and l.b = greatest(one, other) and l.accepted)
$$;

create function app.blocked(one uuid, other uuid) returns boolean language sql stable set search_path = '' as $$
    select exists (select from app.block b where (b.blocker, b.blocked) in ((one, other), (other, one)))
$$;

-- Somebody the caller has something to do with. Others do not exist as far as the caller can tell.
create function app.known(other uuid) returns boolean language sql stable set search_path = '' as $$
    select exists (select from app.link l where l.a = least(auth.uid(), other) and l.b = greatest(auth.uid(), other))
        or exists (select from app.block b where b.blocker = auth.uid() and b.blocked = other)
        or exists (select from app.participant p join app.participant q using (challenge_id) where p.user_id = auth.uid() and q.user_id = other and p.joined and q.joined)
$$;

-- ---------------------------------------------------------------- taking part

create function public.social_join(name text, minor boolean) returns void
language plpgsql security definer set search_path = '' as $$
begin
    insert into app.member (user_id, name, minor) values (app.user_id(), trim(social_join.name), social_join.minor)
    on conflict (user_id) do nothing;
end $$;

create function public.social_update(name text, minor boolean, shares boolean) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    update app.member m set name = trim(social_update.name), minor = social_update.minor, shares = social_update.shares where m.user_id = me;
    if not shares then delete from app.moment o where o.user_id = me; end if;
end $$;

-- Removes everything social, but a suspension cannot be undone by leaving and coming back.
create function public.social_leave() returns void
language plpgsql security definer set search_path = '' as $$
begin
    delete from app.member m where m.user_id = app.me();
    delete from app.challenge c where not exists (select from app.participant p where p.challenge_id = c.id);
end $$;

-- ---------------------------------------------------------------- friends

-- There is no search. Somebody becomes a friend only by receiving a code outside the app, and the
-- person who made the code still has to agree.
create function public.friend_code() returns text
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
    alphabet constant text := '23456789ABCDEFGHJKMNPQRSTVWXYZ';
    random bytea := uuid_send(gen_random_uuid()) || uuid_send(gen_random_uuid());
    code text := '';
begin
    perform app.limited('code', 20);
    -- Skips the bytes of a UUID that are not random.
    for i in 0..4 loop
        code := code || substr(alphabet, get_byte(random, i) % 30 + 1, 1) || substr(alphabet, get_byte(random, 16 + i) % 30 + 1, 1);
    end loop;
    insert into app.invite (user_id, code_hash) values (me, sha256(convert_to(code, 'UTF8')))
    on conflict (user_id) do update set code_hash = excluded.code_hash, expires_at = excluded.expires_at;
    return code;
end $$;

create function public.friend_ask(code text) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
    other uuid;
begin
    delete from app.invite i where i.expires_at < now();
    select i.user_id into other from app.invite i
    where i.code_hash = sha256(convert_to(regexp_replace(upper(friend_ask.code), '[^0-9A-Z]', '', 'g'), 'UTF8'));
    -- The same answer for a wrong code and for somebody who blocked the caller.
    if other is null or other = me or app.blocked(me, other) then
        raise exception 'unknown code' using errcode = 'CDN04';
    end if;
    if (select count(*) from app.link l where me in (l.a, l.b)) >= 200 then
        raise exception 'too many friends' using errcode = 'CDN05';
    end if;
    insert into app.link as l (a, b, asked_by) values (least(me, other), greatest(me, other), me)
    on conflict (a, b) do update set accepted = l.accepted or l.asked_by <> me;
    delete from app.invite i where i.user_id = other;
end $$;

-- Counts attempts in a transaction of its own, because a refused attempt rolls everything back.
create function public.friend_attempt() returns void
language plpgsql security definer set search_path = '' as $$
begin
    perform app.me();
    perform app.limited('attempt', 20);
end $$;

create function public.friend_answer(person uuid, agrees boolean) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if agrees then
        update app.link l set accepted = true where l.a = least(me, person) and l.b = greatest(me, person) and l.asked_by = person;
    else
        delete from app.link l where l.a = least(me, person) and l.b = greatest(me, person);
        delete from app.cheer c using app.moment o where o.id = c.moment_id and (o.user_id, c.user_id) in ((me, person), (person, me));
    end if;
end $$;

create function public.person_block(person uuid, active boolean) returns void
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
    -- Nobody stays in a challenge that belongs to the other.
    delete from app.participant p using app.challenge c where c.id = p.challenge_id and (c.owner, p.user_id) in ((me, person), (person, me));
end $$;

create function public.person_mute(person uuid, active boolean) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if active and app.friends(me, person) then
        insert into app.mute (user_id, muted) values (me, person) on conflict do nothing;
    else
        delete from app.mute m where m.user_id = me and m.muted = person;
    end if;
end $$;

-- ---------------------------------------------------------------- what friends see

-- The app sends its whole list of the last two weeks, so something removed there disappears here.
create function public.share_moments(items jsonb) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if jsonb_typeof(items) <> 'array' or jsonb_array_length(items) > 100 then
        raise exception 'expected at most 100 items' using errcode = '22023';
    end if;
    if not (select m.shares from app.member m where m.user_id = me) then return; end if;
    delete from app.moment o where o.day < current_date - 21
        or (o.user_id = me and o.key not in (select t.key from jsonb_to_recordset(items) as t (key text)));
    insert into app.moment as o (user_id, key, kind, minutes, day, by_hand)
    select me, t.key, t.kind, t.minutes, t.day, t.by_hand
    from jsonb_to_recordset(items) as t (key text, kind text, minutes integer, day date, by_hand boolean)
    where t.day between current_date - 14 and current_date + 1
    on conflict (user_id, key) do update set kind = excluded.kind, minutes = excluded.minutes, day = excluded.day, by_hand = excluded.by_hand;
end $$;

create function public.cheer(moment bigint, active boolean) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if active then
        insert into app.cheer (moment_id, user_id)
        select o.id, me from app.moment o where o.id = moment and app.friends(me, o.user_id) on conflict do nothing;
    else
        delete from app.cheer c where c.moment_id = moment and c.user_id = me;
    end if;
end $$;

-- ---------------------------------------------------------------- challenges

create function public.challenge_create(measure text, mode text, target integer, starts date, weeks integer, people uuid[]) returns uuid
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
    made uuid;
    minors boolean;
    -- Per person and week. Nobody is asked to train every day without rest.
    most integer := case measure when 'workouts' then 6 when 'minutes' then 900 else 140000 end;
begin
    perform app.limited('challenge', 10);
    delete from app.challenge c where not exists (select from app.participant p where p.challenge_id = c.id);
    if starts not between current_date - 7 and current_date + 60 or cardinality(people) not between 1 and 19 then
        raise exception 'not a usable challenge' using errcode = '22023';
    end if;
    if exists (select from unnest(people) as p (id) where not app.friends(me, p.id)) then
        raise exception 'only friends can be invited' using errcode = '42501';
    end if;
    select bool_or(m.minor) into minors from app.member m where m.user_id = me or m.user_id = any (people);
    if minors then most := case measure when 'workouts' then 5 when 'minutes' then 600 else 100000 end; end if;
    -- No contest for the most with somebody under 18.
    if (minors and mode = 'most') or (mode = 'each' and target > most) or (mode = 'together' and target > most * weeks * (cardinality(people) + 1)) then
        raise exception 'not with this group' using errcode = 'CDN03';
    end if;
    insert into app.challenge (owner, measure, mode, target, starts, weeks) values (me, measure, mode, target, starts, weeks) returning id into made;
    insert into app.participant (challenge_id, user_id, joined) select made, p.id, p.id = me from (select me union select unnest(people)) as p (id);
    return made;
end $$;

create function public.challenge_answer(challenge uuid, joins boolean) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if joins then
        update app.participant p set joined = true where p.challenge_id = challenge and p.user_id = me;
    else
        delete from app.participant p where p.challenge_id = challenge and p.user_id = me;
        -- Without the person who started it, a challenge that nobody joined yet has no meaning.
        delete from app.challenge c where c.id = challenge and not exists (select from app.participant p where p.challenge_id = c.id and p.joined);
    end if;
end $$;

create function public.challenge_scores(items jsonb) returns void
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
    -- Three days to correct something after the end. Then the result stands.
    where t.day between c.starts and least(c.starts + c.weeks * 7 - 1, current_date + 1) and current_date <= c.starts + c.weeks * 7 + 3
        and t.value <= case c.measure when 'workouts' then 3 when 'minutes' then 180 else 30000 end
    on conflict (challenge_id, user_id, day) do update set value = excluded.value, by_hand = excluded.by_hand;
end $$;

create function public.challenge_excuse(challenge uuid, week integer, active boolean) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    update app.participant p set excused = case when active then array(select distinct unnest(p.excused || week) order by 1) else array_remove(p.excused, week) end
    from app.challenge c
    where c.id = p.challenge_id and p.challenge_id = challenge and p.user_id = me and p.joined and week between 0 and c.weeks - 1;
end $$;

-- ---------------------------------------------------------------- everything the caller may see

create function public.social_state() returns jsonb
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
    'moments', coalesce((select jsonb_agg(to_jsonb(x) - 'rank' order by x.day desc, x.id desc) from (
        select o.id, o.user_id as person, m.name, o.kind, o.minutes, o.day, o.by_hand,
            (select count(*) from app.cheer c where c.moment_id = o.id) as cheers,
            exists (select from app.cheer c where c.moment_id = o.id and c.user_id = auth.uid()) as cheered
        from app.moment o join app.member m on m.user_id = o.user_id
        where o.day >= current_date - 14 and coalesce(m.suspended_until <= now(), true) and (o.user_id = auth.uid() or o.user_id in (select f.id from others f where f.accepted))
            and exists (select from me)
            and not exists (select from app.mute u where u.user_id = auth.uid() and u.muted = o.user_id)
        order by o.day desc, o.id desc limit 60) x), '[]'),
    'challenges', coalesce((select jsonb_agg(jsonb_build_object('id', c.id, 'mine', c.owner = auth.uid(), 'by', (select m.name from app.member m where m.user_id = c.owner), 'measure', c.measure, 'mode', c.mode,
        'target', c.target, 'starts', c.starts, 'weeks', c.weeks, 'joined', p.joined,
        'total', (select coalesce(sum(s.value), 0) from app.score s where s.challenge_id = c.id),
        'people', (select jsonb_agg(jsonb_build_object(
            -- Only friends see who somebody under 18 is.
            'id', case when not m.minor or m.user_id = auth.uid() or app.friends(auth.uid(), m.user_id) then m.user_id end,
            'name', case when not m.minor or m.user_id = auth.uid() or app.friends(auth.uid(), m.user_id) then m.name end,
            'joined', q.joined, 'excused', q.excused,
            'scores', case when p.joined then coalesce((select jsonb_agg(jsonb_build_object('day', s.day, 'value', s.value, 'by_hand', s.by_hand) order by s.day) from app.score s where s.challenge_id = c.id and s.user_id = q.user_id and s.value > 0), '[]') else '[]' end
            ) order by q.user_id) from app.participant q join app.member m on m.user_id = q.user_id where q.challenge_id = c.id and not app.blocked(auth.uid(), q.user_id))
        ) order by c.starts desc, c.id) from app.challenge c join app.participant p on p.challenge_id = c.id and p.user_id = auth.uid()
        where exists (select from me) and c.starts + c.weeks * 7 > current_date - 60), '[]')
)
$$;

-- ---------------------------------------------------------------- reports, decisions and feedback

-- Works while suspended too, and also blocks the person when asked.
create function public.person_report(person uuid, reason text, note text) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.user_id();
begin
    if person = me or not app.known(person) then raise exception 'unknown person' using errcode = '22023'; end if;
    perform app.limited('report', 10);
    insert into app.report (reporter, reported, name, reason, note, minor)
    select me, person, m.name, person_report.reason, trim(person_report.note), m.minor or (select r.minor from app.member r where r.user_id = me) from app.member m where m.user_id = person;
end $$;

create function public.decision_seen(decision bigint) returns void
language sql security definer set search_path = '' as $$
    update app.decision d set seen = true where d.id = decision and d.user_id = app.user_id()
$$;

create function public.decision_appeal(decision bigint, note text) returns void
language sql security definer set search_path = '' as $$
    update app.decision d set appeal = trim(note) where d.id = decision and d.user_id = app.user_id() and d.appeal is null
$$;

create function public.send_feedback(kind text, message text, about text) returns void
language plpgsql security definer set search_path = '' as $$
begin
    perform app.limited('feedback', 5);
    insert into app.feedback (user_id, kind, message, about) values (auth.uid(), send_feedback.kind, trim(send_feedback.message), send_feedback.about);
end $$;

create function app.moderator_id() returns uuid language plpgsql stable set search_path = '' as $$
begin
    if not exists (select from app.moderator m where m.user_id = app.user_id()) then raise exception 'not a moderator' using errcode = '42501'; end if;
    return auth.uid();
end $$;

create function public.moderation_state() returns jsonb
language plpgsql stable security definer set search_path = '' as $$
begin
    perform app.moderator_id();
    return jsonb_build_object(
        -- Anything with somebody under 18 comes first.
        'reports', coalesce((select jsonb_agg(jsonb_build_object('id', r.id, 'name', r.name, 'name_now', m.name, 'reason', r.reason, 'note', r.note, 'minor', r.minor, 'at', r.created_at,
            'earlier', (select count(*) from app.report o where o.reported = r.reported and o.id < r.id), 'decisions', (select count(*) from app.decision d where d.user_id = r.reported),
            'gone', m.user_id is null) order by r.minor desc, r.id) from app.report r left join app.member m on m.user_id = r.reported where r.closed_at is null), '[]'),
        'appeals', coalesce((select jsonb_agg(jsonb_build_object('id', d.id, 'kind', d.kind, 'reason', d.reason, 'until', d.until, 'appeal', d.appeal, 'at', d.created_at) order by d.id)
            from app.decision d where d.appeal is not null and d.appeal_answer is null), '[]'),
        'feedback', coalesce((select jsonb_agg(jsonb_build_object('id', f.id, 'kind', f.kind, 'message', f.message, 'about', f.about, 'at', f.created_at) order by f.id)
            from app.feedback f where f.closed_at is null), '[]'));
end $$;

-- [kind] is empty when nothing is wrong. Every other decision is shown to the person with its reason.
create function public.moderate(report bigint, kind text, reason text, days integer) returns void
language plpgsql security definer set search_path = '' as $$
declare
    moderator uuid := app.moderator_id();
    person uuid;
    until timestamptz := case when kind = 'suspension' then now() + make_interval(days => least(greatest(days, 1), 3650)) end;
begin
    update app.report r set closed_at = now() where r.id = report and r.closed_at is null returning r.reported into person;
    if person is null or kind = '' then return; end if;
    insert into app.decision (report_id, user_id, moderator, kind, reason, until) values (report, person, moderator, kind, trim(reason), until);
    update app.member m set name = case when kind = 'rename' then '???' else m.name end, suspended_until = greatest(m.suspended_until, until) where m.user_id = person;
    if kind = 'suspension' then delete from app.moment o where o.user_id = person; end if;
end $$;

create function public.answer_appeal(decision bigint, overturn boolean, answer text) returns void
language plpgsql security definer set search_path = '' as $$
declare
    person uuid;
begin
    perform app.moderator_id();
    update app.decision d set appeal_answer = trim(answer), overturned = overturn, until = case when overturn then null else d.until end, seen = false
    where d.id = decision and d.appeal is not null and d.appeal_answer is null returning d.user_id into person;
    update app.member m set suspended_until = (select max(d.until) from app.decision d where d.user_id = person and d.until > now()) where m.user_id = person;
end $$;

create function public.close_feedback(feedback bigint) returns void
language plpgsql security definer set search_path = '' as $$
begin
    perform app.moderator_id();
    update app.feedback f set closed_at = now() where f.id = feedback;
end $$;

revoke execute on all functions in schema app from public, anon, authenticated;
revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
