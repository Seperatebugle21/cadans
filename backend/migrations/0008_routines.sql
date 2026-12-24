-- A routine for a friend, and codes for friends that work for five minutes. Run it after 0007_products.sql. What is
-- stored already stays as it is: a code that somebody made before this keeps the time it was given.

-- ---------------------------------------------------------------- codes

-- Long enough to scan it or to read it out, and too short to leave lying around.
alter table app.invite alter column expires_at set default now() + interval '5 minutes';

create or replace function public.friend_code() returns text
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
    alphabet constant text := '23456789ABCDEFGHJKMNPQRSTVWXYZ';
    random bytea := uuid_send(gen_random_uuid()) || uuid_send(gen_random_uuid());
    code text := '';
begin
    -- More than before, because a code is gone sooner.
    perform app.limited('code', 100);
    -- Skips the bytes of a UUID that are not random.
    for i in 0..4 loop
        code := code || substr(alphabet, get_byte(random, i) % 30 + 1, 1) || substr(alphabet, get_byte(random, 16 + i) % 30 + 1, 1);
    end loop;
    insert into app.invite (user_id, code_hash) values (me, sha256(convert_to(code, 'UTF8')))
    on conflict (user_id) do update set code_hash = excluded.code_hash, expires_at = excluded.expires_at;
    return code;
end $$;

-- ---------------------------------------------------------------- routines

-- Waits until the friend took it or said no, and then it is gone here.
create table app.routine (
    id bigint generated always as identity primary key,
    user_id uuid not null references app.member on delete cascade,
    actor uuid not null references app.member on delete cascade,
    body jsonb not null,
    created_at timestamptz not null default now()
);
create index routine_user on app.routine (user_id, id desc);
create index routine_actor on app.routine (actor);

-- A name and a list of exercises. The app that receives it checks the rest.
create function app.usable_routine(body jsonb) returns boolean language sql immutable set search_path = '' as $$
    select jsonb_typeof(body) is not distinct from 'object' and octet_length(body::text) <= 20000
        and jsonb_typeof(body -> 'name') is not distinct from 'string' and length(trim(body ->> 'name')) between 1 and 80 and body ->> 'name' !~ '[[:cntrl:]]'
        and jsonb_typeof(body -> 'exercises') is not distinct from 'array' and jsonb_array_length(body -> 'exercises') between 1 and 60
$$;

create function public.routine_send(people uuid[], body jsonb) returns void
language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
    me uuid := app.me();
begin
    if app.usable_routine(body) is not true then raise exception 'not a usable routine' using errcode = '22023'; end if;
    if coalesce(cardinality(people), 0) not between 1 and 50 then raise exception 'nobody to send it to' using errcode = '22023'; end if;
    if exists (select from unnest(people) as p (id) where not app.friends(me, p.id)) then
        raise exception 'only friends can get a routine' using errcode = '42501';
    end if;
    perform app.limited('routine', 50);
    delete from app.routine r where r.user_id = any (people) and (r.created_at < now() - interval '60 days'
        -- The same one again takes the place of the one before.
        or (r.actor = me and r.body ->> 'name' = routine_send.body ->> 'name'));
    -- Somebody who hides the sender does not get it, and the sender is not told.
    insert into app.routine (user_id, actor, body)
    select distinct p.id, me, routine_send.body from unnest(people) as p (id)
    where not exists (select from app.mute m where m.user_id = p.id and m.muted = me);
    -- One person cannot bury another under routines.
    delete from app.routine r where r.actor = me and r.user_id = any (people)
        and r.id not in (select k.id from app.routine k where k.actor = me and k.user_id = r.user_id order by k.id desc limit 5);
end $$;

-- After taking it over, or after a no. The sender does not hear which of the two.
create function public.routine_close(ids bigint[]) returns void
language sql security definer set search_path = '' as $$
    delete from app.routine r where r.user_id = app.user_id() and r.id = any (ids)
$$;

-- ---------------------------------------------------------------- what the app asks for

alter function public.social_state() rename to social_state_7;
alter function public.social_state_7() set schema app;
create function public.social_state() returns jsonb
language sql stable security definer set search_path = '' as $$
    select app.social_state_7() || jsonb_build_object('level', public.server_level(),
        'routines', coalesce((select jsonb_agg(jsonb_build_object('id', r.id, 'person', r.actor, 'name', r.name, 'at', r.created_at, 'body', r.body) order by r.id desc)
            from (select r.*, m.name from app.routine r join app.member m on m.user_id = r.actor
                where r.user_id = auth.uid() and app.friends(auth.uid(), r.actor) and app.shown(r.actor) order by r.id desc limit 20) r), '[]'))
$$;

create or replace function public.news_mark() returns text
language sql stable security definer set search_path = '' as $$
    select concat_ws('/', (select max(n.id) from app.notice n where n.user_id = app.user_id()), (select max(c.id) from app.call c where c.user_id = app.user_id()),
        'r' || (select max(r.id) from app.routine r where r.user_id = app.user_id()),
        case when exists (select from app.moderator m where m.user_id = auth.uid()) then app.desk() ->> 'mark' end)
$$;

-- ----------------------------------------------------------------

alter table app.routine enable row level security;
revoke all on app.routine from public, anon, authenticated;

create or replace function public.server_level() returns integer language sql immutable security definer set search_path = '' as $$ select 8 $$;

revoke execute on all functions in schema app from public, anon, authenticated;
revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
-- The list of products is the same for everybody, also without an account.
grant execute on function public.products_since(bigint) to anon;
-- The rules for files run as the person who asks.
grant execute on function app.may_send(text), app.may_open(text) to authenticated;
