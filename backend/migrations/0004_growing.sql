-- Challenges with a goal that goes up: one push-up on the first day, two on the second, and so on for a year.
-- Run it after 0003_together.sql. Challenges that exist already stay as they are.

alter table app.challenge
    -- How much the goal goes up, after how many days, weeks or months it does so again, and where it stops.
    add column step integer not null default 0 check (step between 0 and 100000),
    add column step_every integer not null default 1 check (step_every between 1 and 366),
    add column step_top integer,
    -- Only for a goal that everybody has for themselves. A second round would start at the bottom again.
    add constraint challenge_step_each check (step = 0 or (mode = 'each' and not repeats)),
    add constraint challenge_step_top check (step_top is null or (step > 0 and step_top >= target));

-- The highest goal that a challenge gets to.
create function app.last_goal(c app.challenge) returns bigint language sql immutable set search_path = '' as $$
    select greatest(c.target, least(coalesce(c.step_top, 2147483647), c.target + c.step::bigint * ((c.periods - 1) / c.step_every)))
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
        or (c.mode = 'each' and app.last_goal(c) > app.most_goal(c.measure, c.period, minors))
        or (c.mode = 'together' and c.target > app.most_goal(c.measure, c.period, minors)::bigint * c.periods * (select count(*) from app.participant p where p.challenge_id = c.id)) then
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
    insert into app.challenge (owner, measure, what, title, mode, target, starts, period, periods, rest_days, misses, breaks, proof, confirmations, teams, repeats, circle_id, step, step_every, step_top)
    select me, p.measure, p.what, p.title, p.mode, p.target, p.starts, p.period, p.periods, coalesce(p.rest_days, '{}'), p.misses, coalesce(p.breaks, 'free'), coalesce(p.proof, 'none'), coalesce(p.confirmations, 0), p.teams, coalesce(p.repeats, false), p.circle,
        coalesce(p.step, 0), coalesce(p.step_every, 1), p.step_top
    from jsonb_to_record(plan) as p (measure text, what text, title text, mode text, target integer, starts date, period text, periods integer, rest_days integer[], misses integer, breaks text, proof text, confirmations integer, teams text[], repeats boolean, circle uuid,
        step integer, step_every integer, step_top integer)
    returning * into made;
    if made.starts not between current_date - 31 and current_date + 60 or exists (select from unnest(made.teams) as t (name) where length(trim(t.name)) not between 1 and 30 or t.name ~ '[[:cntrl:]]') then
        raise exception 'not a usable challenge' using errcode = '22023';
    end if;
    if made.circle_id is not null and not app.in_circle(made.circle_id, me) then raise exception 'not in this group' using errcode = '42501'; end if;
    perform app.invite_all(made, people);
    return made.id;
end $$;

-- What was there stays the same function under another name, and gets the new part.
alter function app.challenge_json(app.challenge, boolean, boolean) rename to challenge_json_3;
create function app.challenge_json(c app.challenge, inside boolean, complete boolean) returns jsonb language sql stable set search_path = '' as $$
    select app.challenge_json_3(c, inside, complete) || jsonb_build_object('step', c.step, 'step_every', c.step_every, 'step_top', c.step_top)
$$;

-- The app asks what the server can do, so that it does not offer what an older server would forget.
create function public.server_level() returns integer language sql immutable security definer set search_path = '' as $$ select 4 $$;
alter function public.social_state() rename to social_state_3;
alter function public.social_state_3() set schema app;
create function public.social_state() returns jsonb
language sql stable security definer set search_path = '' as $$
    select app.social_state_3() || jsonb_build_object('level', public.server_level())
$$;

revoke execute on all functions in schema app from public, anon, authenticated;
revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
-- The rules for files run as the person who asks.
grant execute on function app.may_send(text), app.may_open(text) to authenticated;
