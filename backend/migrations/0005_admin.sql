-- For the people who run the app: what stands on their page inside the app itself, and help for somebody who is stuck.
-- Every function first asks whether the caller is in app.moderator, and every change to another account is written down.
-- Health data is not in here. It arrives encrypted, so nobody who runs the server can read it.

create table app.help (
    id bigint generated always as identity primary key,
    helper uuid references auth.users (id) on delete set null,
    user_id uuid not null references auth.users (id) on delete cascade,
    kind text not null check (kind in ('let_in', 'confirm', 'pause', 'resume')),
    created_at timestamptz not null default now()
);
create index help_user on app.help (user_id);
alter table app.help enable row level security;
revoke all on app.help from public, anon, authenticated;

-- Whoever sends a message chooses whether the address goes along. What came in before this file never shows one.
alter table app.feedback add column reply boolean not null default false;
drop function public.send_feedback(text, text, text);
create function public.send_feedback(kind text, message text, about text, reply boolean default false) returns void
language plpgsql security definer set search_path = '' as $$
begin
    perform app.limited('feedback', 5);
    insert into app.feedback (user_id, kind, message, about, reply) values (auth.uid(), send_feedback.kind, trim(send_feedback.message), send_feedback.about, send_feedback.reply);
end $$;

create function public.admin_state() returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare
    asked jsonb := public.moderation_state();
begin
    return asked || jsonb_build_object(
        'feedback', (select coalesce(jsonb_agg(f || jsonb_build_object('email', (select u.email from app.feedback o join auth.users u on u.id = o.user_id where o.id = (f ->> 'id')::bigint and o.reply)) order by (f ->> 'id')::bigint), '[]')
            from jsonb_array_elements(asked -> 'feedback') as f),
        'numbers', jsonb_build_object(
            'people', (select count(*) from auth.users),
            'fresh', (select count(*) from auth.users u where u.created_at > now() - interval '7 days'),
            'active', (select count(distinct d.user_id) from public.device d where d.last_seen > now() - interval '7 days'),
            'members', (select count(*) from app.member),
            'posts', (select count(*) from app.post p where p.removed_at is null),
            'challenges', (select count(*) from app.challenge),
            'files', (select count(*) from storage.objects o where o.bucket_id = 'media'),
            'file_bytes', (select coalesce(sum((o.metadata ->> 'size')::bigint), 0) from storage.objects o where o.bucket_id = 'media'),
            'data_bytes', pg_database_size(current_database())));
end $$;

-- Everybody with an account, newest first and fifty at a time. [search] is a part of the address or of the name, or the whole id.
create function public.admin_people(search text, skip integer) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare
    wanted text := lower(trim(coalesce(search, '')));
begin
    perform app.moderator_id();
    return (select coalesce(jsonb_agg(jsonb_strip_nulls(to_jsonb(x)) order by x.since desc, x.id), '[]') from (
        select u.id, u.email, m.name, m.minor, u.created_at as since, u.email_confirmed_at is not null as confirmed, u.raw_app_meta_data -> 'providers' as ways,
            greatest(u.last_sign_in_at, (select max(d.last_seen) from public.device d where d.user_id = u.id)) as seen,
            (select count(*) from public.device d where d.user_id = u.id) as devices,
            exists (select from public.key_envelope k where k.user_id = u.id) as locked,
            coalesce((select a.bytes from app.account a where a.user_id = u.id), 0) as bytes,
            case when m.suspended_until > now() then m.suspended_until end as paused,
            exists (select from app.moderator o where o.user_id = u.id) as helper,
            (select count(*) from app.report r where r.reported = u.id) as reports
        from auth.users u left join app.member m on m.user_id = u.id
        where wanted = '' or u.id::text = wanted or strpos(lower(coalesce(u.email, '')), wanted) > 0 or strpos(lower(coalesce(m.name, '')), wanted) > 0
        order by u.created_at desc, u.id limit 50 offset greatest(skip, 0)) x);
end $$;

-- For somebody who lost the recovery code and has no phone left that is signed in. What was stored can then not be opened by
-- anybody any more, so it goes away together with the key, and signing in makes a new key and a new code. Friends and
-- challenges stay. The other phones have to sign in again, because they would go on with the old key.
create function public.admin_let_in(person uuid) returns void
language plpgsql security definer set search_path = '' as $$
declare
    helper uuid := app.moderator_id();
begin
    -- Somebody who is signed in can look the code up in the app.
    if person = helper then raise exception 'not yourself' using errcode = '22023'; end if;
    if not exists (select from auth.users u where u.id = person) then raise exception 'no such account' using errcode = '22023'; end if;
    delete from public.item i where i.user_id = person;
    delete from public.key_envelope k where k.user_id = person;
    delete from public.device d where d.user_id = person;
    update app.account a set bytes = 0 where a.user_id = person;
    delete from auth.sessions s where s.user_id = person;
    insert into app.help (helper, user_id, kind) values (helper, person, 'let_in');
end $$;

-- For somebody whose message with the code never arrived.
create function public.admin_confirm(person uuid) returns void
language plpgsql security definer set search_path = '' as $$
declare
    helper uuid := app.moderator_id();
begin
    update auth.users u set email_confirmed_at = now() where u.id = person and u.email_confirmed_at is null;
    if found then insert into app.help (helper, user_id, kind) values (helper, person, 'confirm'); end if;
end $$;

-- Without a report. The person reads the reason and can object, like after a report. It only stops the part with friends.
create function public.admin_pause(person uuid, reason text, days integer) returns void
language plpgsql security definer set search_path = '' as $$
declare
    helper uuid := app.moderator_id();
    until timestamptz := now() + make_interval(days => least(greatest(days, 1), 3650));
begin
    if person = helper then raise exception 'not yourself' using errcode = '22023'; end if;
    update app.member m set suspended_until = greatest(m.suspended_until, until) where m.user_id = person;
    if not found then raise exception 'not taking part' using errcode = '22023'; end if;
    insert into app.decision (user_id, moderator, kind, reason, until) values (person, helper, 'suspension', trim(admin_pause.reason), until);
    delete from app.moment o where o.user_id = person;
    insert into app.help (helper, user_id, kind) values (helper, person, 'pause');
end $$;

create function public.admin_resume(person uuid) returns void
language plpgsql security definer set search_path = '' as $$
declare
    helper uuid := app.moderator_id();
begin
    update app.member m set suspended_until = null where m.user_id = person and m.suspended_until > now();
    if not found then return; end if;
    update app.decision d set until = now() where d.user_id = person and d.until > now();
    insert into app.help (helper, user_id, kind) values (helper, person, 'resume');
end $$;

create or replace function public.server_level() returns integer language sql immutable security definer set search_path = '' as $$ select 5 $$;

revoke execute on all functions in schema app from public, anon, authenticated;
revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
-- The rules for files run as the person who asks.
grant execute on function app.may_send(text), app.may_open(text) to authenticated;
