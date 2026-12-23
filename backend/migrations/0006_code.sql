-- A new phone gets in with a code by e-mail instead of the recovery code, and a challenge can count seconds.
-- Run it after 0005_admin.sql. What is stored already stays as it is.

create extension if not exists supabase_vault cascade;

-- The key to somebody's data, for who gets in with a code by e-mail. It is locked with a secret that Supabase keeps apart
-- from the tables, so a copy of the tables alone opens nothing. Whoever runs the server can open it: docs/SECURITY.md.
create table app.kept_key (
    user_id uuid primary key references auth.users (id) on delete cascade,
    locked bytea not null,
    -- An admin can let somebody in one time without a code, for when the e-mail does not arrive.
    pass_until timestamptz,
    created_at timestamptz not null default now()
);
alter table app.kept_key enable row level security;
revoke all on app.kept_key from public, anon, authenticated;

do $$ begin perform vault.create_secret(encode(extensions.gen_random_bytes(32), 'hex'), 'cadans_kept_keys', 'Locks the keys in app.kept_key. Never change or remove it.'); end $$;
create function app.key_lock() returns text language sql stable set search_path = '' as $$
    select s.decrypted_secret from vault.decrypted_secrets s where s.name = 'cadans_kept_keys'
$$;

-- [code] is the recovery code, so that a phone that gets in with an e-mail can show it as well.
create function public.key_keep(key text, code text) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.user_id();
begin
    if octet_length(decode(key_keep.key, 'base64')) is distinct from 32 or length(key_keep.code) > 40 then raise exception 'not a key' using errcode = '22023'; end if;
    insert into app.kept_key as k (user_id, locked)
    values (me, extensions.pgp_sym_encrypt(jsonb_build_object('key', key_keep.key, 'code', key_keep.code)::text, app.key_lock(), 'cipher-algo=aes256'))
    on conflict (user_id) do update set locked = excluded.locked, created_at = now();
end $$;

create function public.key_forget() returns void
language sql security definer set search_path = '' as $$ delete from app.kept_key k where k.user_id = app.user_id() $$;

create function public.key_kept() returns boolean
language sql stable security definer set search_path = '' as $$ select exists (select from app.kept_key k where k.user_id = app.user_id()) $$;

-- Only for a session that a code from an e-mail opened in the last quarter of an hour. A password or an account of another
-- company is not enough. Null when a code is still needed.
create function public.key_open() returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.user_id();
    ways jsonb := auth.jwt() -> 'amr';
    kept app.kept_key;
begin
    select * into kept from app.kept_key k where k.user_id = me for update;
    if not found then return null; end if;
    if jsonb_typeof(ways) is distinct from 'array' or not exists (
        select from jsonb_array_elements(ways) as w (way)
        where w.way ->> 'method' = 'otp' and to_timestamp((w.way ->> 'timestamp')::bigint) > now() - interval '15 minutes') then
        if kept.pass_until is null or kept.pass_until < now() then return null; end if;
        update app.kept_key k set pass_until = null where k.user_id = me;
    end if;
    return extensions.pgp_sym_decrypt(kept.locked, app.key_lock())::jsonb;
end $$;

-- Letting somebody in no longer costs anything when the server keeps the key: it opens one time without a code.
alter function public.admin_let_in(uuid) rename to admin_let_in_5;
alter function public.admin_let_in_5(uuid) set schema app;
create function public.admin_let_in(person uuid) returns void
language plpgsql security definer set search_path = '' as $$
declare
    helper uuid := app.moderator_id();
begin
    update app.kept_key k set pass_until = now() + interval '1 day' where k.user_id = person and person <> helper;
    if found then insert into app.help (helper, user_id, kind) values (helper, person, 'let_in');
    else perform app.admin_let_in_5(person); end if;
end $$;

alter function public.admin_people(text, integer) rename to admin_people_5;
alter function public.admin_people_5(text, integer) set schema app;
create function public.admin_people(search text, skip integer) returns jsonb
language sql stable security definer set search_path = '' as $$
    select coalesce(jsonb_agg(t.p || jsonb_build_object('kept', exists (select from app.kept_key k where k.user_id = (t.p ->> 'id')::uuid)) order by t.n), '[]')
    from jsonb_array_elements(app.admin_people_5(search, skip)) with ordinality as t (p, n)
$$;

-- Something that is held, like a plank, counts in seconds. It stays a kind of 'reps', so that an older app still reads it.
alter table app.challenge add column timed boolean not null default false, add constraint challenge_timed check (not timed or measure = 'reps');
create function app.counted(c app.challenge) returns text language sql immutable set search_path = '' as $$ select case when c.timed then 'seconds' else c.measure end $$;

create or replace function app.most_a_day(measure text) returns integer language sql immutable set search_path = '' as $$
    select case measure when 'workouts' then 3 when 'minutes' then 180 when 'steps' then 30000 when 'reps' then 2000 when 'seconds' then 2000 else 1 end
$$;

create or replace function app.most_goal(measure text, period text, minors boolean) returns integer language sql immutable set search_path = '' as $$
    select case measure || ' ' || period
        when 'workouts day' then 1 when 'workouts week' then case when minors then 5 else 6 end when 'workouts month' then case when minors then 22 else 26 end
        when 'minutes day' then case when minors then 90 else 120 end when 'minutes week' then case when minors then 600 else 900 end when 'minutes month' then case when minors then 2400 else 3600 end
        when 'steps day' then case when minors then 15000 else 25000 end when 'steps week' then case when minors then 100000 else 140000 end when 'steps month' then case when minors then 400000 else 600000 end
        when 'reps day' then case when minors then 150 else 500 end when 'reps week' then case when minors then 750 else 3000 end when 'reps month' then case when minors then 3000 else 13000 end
        when 'seconds day' then case when minors then 180 else 600 end when 'seconds week' then case when minors then 900 else 3600 end when 'seconds month' then case when minors then 3600 else 15600 end
        when 'done day' then 1 when 'done week' then 7 else 28 end
$$;

create or replace function app.invite_all(c app.challenge, people uuid[]) returns void language plpgsql set search_path = '' as $$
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
    -- No contest for the most and no photos with somebody under 18, and lower limits. A goal that goes up stays within them until the end.
    if (minors and (c.mode = 'most' or c.proof <> 'none'))
        or (c.period = 'day' and c.measure in ('workouts', 'minutes') and c.rest_days = '{}')
        or (c.mode = 'each' and app.last_goal(c) > app.most_goal(app.counted(c), c.period, minors))
        or (c.mode = 'together' and c.target > app.most_goal(app.counted(c), c.period, minors)::bigint * c.periods * (select count(*) from app.participant p where p.challenge_id = c.id)) then
        raise exception 'not with this group' using errcode = 'CDN03';
    end if;
end $$;

create or replace function public.challenge_create(plan jsonb, people uuid[]) returns uuid
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
    made app.challenge;
begin
    perform app.limited('challenge', 10);
    delete from app.challenge c where not exists (select from app.participant p where p.challenge_id = c.id);
    insert into app.challenge (owner, measure, what, title, mode, target, starts, period, periods, rest_days, misses, breaks, proof, confirmations, teams, repeats, circle_id, step, step_every, step_top, timed)
    select me, p.measure, p.what, p.title, p.mode, p.target, p.starts, p.period, p.periods, coalesce(p.rest_days, '{}'), p.misses, coalesce(p.breaks, 'free'), coalesce(p.proof, 'none'), coalesce(p.confirmations, 0), p.teams, coalesce(p.repeats, false), p.circle,
        coalesce(p.step, 0), coalesce(p.step_every, 1), p.step_top, coalesce(p.timed, false)
    from jsonb_to_record(plan) as p (measure text, what text, title text, mode text, target integer, starts date, period text, periods integer, rest_days integer[], misses integer, breaks text, proof text, confirmations integer, teams text[], repeats boolean, circle uuid,
        step integer, step_every integer, step_top integer, timed boolean)
    returning * into made;
    if made.starts not between current_date - 31 and current_date + 60 or exists (select from unnest(made.teams) as t (name) where length(trim(t.name)) not between 1 and 30 or t.name ~ '[[:cntrl:]]') then
        raise exception 'not a usable challenge' using errcode = '22023';
    end if;
    if made.circle_id is not null and not app.in_circle(made.circle_id, me) then raise exception 'not in this group' using errcode = '42501'; end if;
    perform app.invite_all(made, people);
    return made.id;
end $$;

alter function app.challenge_json(app.challenge, boolean, boolean) rename to challenge_json_4;
create function app.challenge_json(c app.challenge, inside boolean, complete boolean) returns jsonb language sql stable set search_path = '' as $$
    select app.challenge_json_4(c, inside, complete) || jsonb_build_object('timed', c.timed)
$$;

create or replace function public.server_level() returns integer language sql immutable security definer set search_path = '' as $$ select 6 $$;

revoke execute on all functions in schema app from public, anon, authenticated;
revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
-- The rules for files run as the person who asks.
grant execute on function app.may_send(text), app.may_open(text) to authenticated;
