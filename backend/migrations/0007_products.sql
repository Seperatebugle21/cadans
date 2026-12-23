-- Products that people add, a sign for who still has something to do in a challenge, a code before an account is deleted,
-- and one place that says what waits for an admin. Run it after 0006_code.sql. What is stored already stays as it is.

-- ---------------------------------------------------------------- products

-- What everybody's app knows on top of its own list. Nothing here says who added it.
create sequence app.product_rev;
create table app.product (
    code text primary key check (code ~ '^[0-9]{8,14}$'),
    name text not null check (name = trim(name) and length(name) between 2 and 100 and name !~ '[[:cntrl:]]'),
    brand text check (brand = trim(brand) and length(brand) between 1 and 60 and brand !~ '[[:cntrl:]]'),
    per100 jsonb not null,
    serving numeric check (serving > 0 and serving <= 5000),
    -- Taken away again. The row stays, so that every app hears about it.
    gone boolean not null default false,
    -- Goes up with every change, so that an app only asks for what it does not have yet.
    rev bigint not null default nextval('app.product_rev')
);
create unique index product_changed on app.product (rev);

-- What waits for an admin. One at a time for every code.
create table app.product_ask (
    id bigint generated always as identity primary key,
    -- Only to keep one person from sending hundreds. An admin does not see it.
    user_id uuid references auth.users (id) on delete set null,
    code text not null,
    name text not null,
    brand text,
    per100 jsonb not null,
    serving numeric,
    created_at timestamptz not null default now(),
    closed_at timestamptz,
    agreed boolean
);
create unique index product_ask_open on app.product_ask (code) where closed_at is null;

-- Numbers per 100 g that can be true. The names are those of the app.
create function app.usable_food(per100 jsonb) returns boolean language plpgsql immutable set search_path = '' as $$
begin
    if jsonb_typeof(per100) is distinct from 'object' or not per100 ? 'Energy' or (select count(*) from jsonb_object_keys(per100)) > 60 then return false; end if;
    if exists (select from jsonb_each(per100) as n (name, amount) where n.name !~ '^[A-Za-z0-9]{2,30}$' or jsonb_typeof(n.amount) <> 'number') then return false; end if;
    return not exists (select from jsonb_each_text(per100) as n (name, amount) where n.amount::numeric < 0 or n.amount::numeric > case when n.name = 'Energy' then 900 when n.name in ('Protein', 'Carbs', 'Fat') then 100 else 100000 end)
        and coalesce((per100 ->> 'Protein')::numeric, 0) + coalesce((per100 ->> 'Carbs')::numeric, 0) + coalesce((per100 ->> 'Fat')::numeric, 0) <= 105;
end $$;

create function app.product_put(code text, name text, brand text, per100 jsonb, serving numeric) returns void language plpgsql set search_path = '' as $$
begin
    if not app.usable_food(per100) then raise exception 'not usable numbers' using errcode = '22023'; end if;
    insert into app.product as p (code, name, brand, per100, serving) values (product_put.code, trim(product_put.name), nullif(trim(product_put.brand), ''), product_put.per100, product_put.serving)
    on conflict on constraint product_pkey do update set name = excluded.name, brand = excluded.brand, per100 = excluded.per100, serving = excluded.serving, gone = false, rev = nextval('app.product_rev');
end $$;

-- 'added' for an admin, 'known' when everybody has it already, and otherwise 'asked'.
create function public.product_suggest(code text, name text, brand text, per100 jsonb, serving numeric) returns text
language plpgsql security definer set search_path = '' as $$
#variable_conflict use_column
declare
    me uuid := app.user_id();
begin
    if exists (select from app.moderator m where m.user_id = me) then
        perform app.product_put(product_suggest.code, product_suggest.name, product_suggest.brand, product_suggest.per100, product_suggest.serving);
        update app.product_ask a set closed_at = now(), agreed = true where a.code = product_suggest.code and a.closed_at is null;
        return 'added';
    end if;
    if exists (select from app.product p where p.code = product_suggest.code and not p.gone) then return 'known'; end if;
    perform app.limited('product', 40);
    if product_suggest.code !~ '^[0-9]{8,14}$' or length(trim(product_suggest.name)) not between 2 and 100 or product_suggest.name ~ '[[:cntrl:]]' or length(product_suggest.brand) > 60
        or product_suggest.brand ~ '[[:cntrl:]]' or product_suggest.serving <= 0 or product_suggest.serving > 5000 or not app.usable_food(product_suggest.per100) then
        raise exception 'not a usable product' using errcode = '22023';
    end if;
    -- The first one waits. The same person can still correct it.
    insert into app.product_ask as a (user_id, code, name, brand, per100, serving)
    values (me, product_suggest.code, trim(product_suggest.name), nullif(trim(product_suggest.brand), ''), product_suggest.per100, product_suggest.serving)
    on conflict (code) where closed_at is null do update set name = excluded.name, brand = excluded.brand, per100 = excluded.per100, serving = excluded.serving where a.user_id = me;
    return 'asked';
end $$;

-- Everything that changed after [after], five hundred at a time. It is the same for everybody, so nobody has to sign in for it.
create function public.products_since(after bigint) returns jsonb
language sql stable security definer set search_path = '' as $$
    select coalesce(jsonb_agg(jsonb_strip_nulls(to_jsonb(x)) order by x.rev), '[]') from (select * from app.product p where p.rev > after order by p.rev limit 500) x
$$;

create function public.admin_products() returns jsonb
language plpgsql stable security definer set search_path = '' as $$
begin
    perform app.moderator_id();
    return (select coalesce(jsonb_agg(jsonb_strip_nulls(jsonb_build_object('id', a.id, 'code', a.code, 'name', a.name, 'brand', a.brand, 'per100', a.per100, 'serving', a.serving, 'at', a.created_at)) order by a.id), '[]')
        from (select * from app.product_ask o where o.closed_at is null order by o.id limit 100) a);
end $$;

-- An admin can correct everything before it goes to everybody.
create function public.admin_product(ask bigint, agrees boolean, name text, brand text, per100 jsonb, serving numeric) returns void
language plpgsql security definer set search_path = '' as $$
declare
    wanted text;
begin
    perform app.moderator_id();
    update app.product_ask a set closed_at = now(), agreed = agrees where a.id = ask and a.closed_at is null returning a.code into wanted;
    if found and agrees then perform app.product_put(wanted, admin_product.name, admin_product.brand, admin_product.per100, admin_product.serving); end if;
end $$;

create function public.admin_product_remove(code text) returns void
language plpgsql security definer set search_path = '' as $$
begin
    perform app.moderator_id();
    update app.product p set gone = true, rev = nextval('app.product_rev') where p.code = admin_product_remove.code and not p.gone;
end $$;

-- ---------------------------------------------------------------- who still has something to do

-- "Anna did it already" and "You can do it": both are about one challenge and one day, and nobody gets the same one twice.
create table app.call (
    id bigint generated always as identity primary key,
    user_id uuid not null references app.member on delete cascade,
    actor uuid not null references app.member on delete cascade,
    challenge_id uuid not null references app.challenge on delete cascade,
    kind text not null check (kind in ('done', 'nudge')),
    -- One of a few sentences that the app has in every language. Free words would need somebody to watch over them.
    words integer not null default 0 check (words between 0 and 9),
    day date not null default current_date,
    created_at timestamptz not null default clock_timestamp(),
    -- For who muted the sender. The sender does not notice.
    hidden boolean not null default false,
    unique (user_id, actor, challenge_id, kind, day)
);
create index call_actor on app.call (actor, day);

create function app.call_out(person uuid, about uuid, sort text, words integer, day date) returns void language sql set search_path = '' as $$
    delete from app.call c where c.user_id = person and c.day < current_date - 3;
    insert into app.call (user_id, actor, challenge_id, kind, words, day, hidden)
    select person, auth.uid(), about, sort, words, day, app.blocked(person, auth.uid()) or exists (select from app.mute m where m.user_id = person and m.muted = auth.uid())
        -- Nobody is called more than twelve times a day, whatever the others do.
        or (select count(*) from app.call c where c.user_id = person and c.day >= current_date and c.kind = sort) >= 12
    where person <> auth.uid()
    on conflict do nothing
$$;

-- Whether [amount] is all that [day] asks. A week, a month or a contest has no goal for one day, so there any training counts.
create function app.enough(c app.challenge, day date, amount integer) returns boolean language sql immutable set search_path = '' as $$
    select amount > 0 and not extract(isodow from day)::integer = any (c.rest_days) and case
        when c.mode = 'each' and c.period = 'day' then amount >= least(coalesce(c.step_top, 2147483647), c.target + c.step::bigint * ((day - app.round_start(c, day)) / c.step_every))
        else c.measure <> 'steps' end
$$;

create function app.score_told() returns trigger language plpgsql set search_path = '' as $$
declare
    c app.challenge;
begin
    -- Only about today, wherever on earth somebody is.
    if new.day < (now() - interval '12 hours')::date or new.user_id is distinct from auth.uid() then return null; end if;
    select * into c from app.challenge o where o.id = new.challenge_id;
    if not app.enough(c, new.day, new.value + new.extra) or (tg_op = 'UPDATE' and app.enough(c, new.day, old.value + old.extra)) then return null; end if;
    perform app.call_out(p.user_id, c.id, 'done', 0, new.day) from app.participant p left join app.score s on (s.challenge_id, s.user_id, s.day) = (p.challenge_id, p.user_id, new.day)
    where p.challenge_id = c.id and p.joined and not app.enough(c, new.day, coalesce(s.value + s.extra, 0))
        and not exists (select from app.break b where b.challenge_id = c.id and b.user_id = p.user_id and b.state = 'yes' and new.day between b.first_day and b.last_day);
    return null;
end $$;
create trigger score_told after insert or update on app.score for each row execute function app.score_told();

-- Once a day for every person in every challenge. A second time changes nothing.
create function public.challenge_nudge(challenge uuid, person uuid, words integer) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.me();
begin
    if person = me or not app.in_challenge(challenge, me) or not app.in_challenge(challenge, person) or not app.shown(person) then raise exception 'not possible' using errcode = '42501'; end if;
    perform app.limited('nudge', 100);
    perform app.call_out(person, challenge, 'nudge', words, current_date);
end $$;

-- ---------------------------------------------------------------- what waits for an admin

create function app.desk() returns jsonb language sql stable set search_path = '' as $$
    select jsonb_build_object(
        'reports', (select count(*) from app.report r where r.closed_at is null),
        'appeals', (select count(*) from app.decision d where d.appeal is not null and d.appeal_answer is null),
        'feedback', (select count(*) from app.feedback f where f.closed_at is null),
        'products', (select count(*) from app.product_ask a where a.closed_at is null),
        -- Changes when something new comes in, and not when something is answered.
        'mark', concat_ws('-', (select max(r.id) from app.report r), (select max(d.id) from app.decision d where d.appeal is not null), (select max(f.id) from app.feedback f), (select max(a.id) from app.product_ask a)),
        'data_bytes', pg_database_size(current_database()),
        'file_bytes', (select coalesce(sum((o.metadata ->> 'size')::bigint), 0) from storage.objects o where o.bucket_id = 'media'))
$$;

alter function public.social_state() rename to social_state_6;
alter function public.social_state_6() set schema app;
create function public.social_state() returns jsonb
language sql stable security definer set search_path = '' as $$
    select app.social_state_6() || jsonb_build_object('level', public.server_level(),
        'calls', coalesce((select jsonb_agg(jsonb_build_object('id', c.id, 'kind', c.kind, 'name', m.name, 'challenge', c.challenge_id, 'words', c.words, 'day', c.day, 'at', c.created_at) order by c.id desc)
            from app.call c join app.member m on m.user_id = c.actor where c.user_id = auth.uid() and not c.hidden and c.day >= current_date - 1 and app.shown(c.actor)), '[]'),
        'nudged', coalesce((select jsonb_agg(jsonb_build_object('challenge', c.challenge_id, 'person', c.user_id)) from app.call c where c.actor = auth.uid() and c.kind = 'nudge' and c.day = current_date), '[]'),
        'desk', case when exists (select from app.moderator m where m.user_id = auth.uid()) then app.desk() end)
$$;

-- A few letters that change when there is something new. Asking for it costs next to nothing, so an open app can do it often.
create function public.news_mark() returns text
language sql stable security definer set search_path = '' as $$
    select concat_ws('/', (select max(n.id) from app.notice n where n.user_id = app.user_id()), (select max(c.id) from app.call c where c.user_id = app.user_id()),
        case when exists (select from app.moderator m where m.user_id = auth.uid()) then app.desk() ->> 'mark' end)
$$;

-- ---------------------------------------------------------------- deleting an account

create table app.leaving (
    user_id uuid primary key references auth.users (id) on delete cascade,
    asked_at timestamptz not null default now()
);

-- Whether a code from an e-mail opened this session in the last quarter of an hour.
create function app.fresh_code() returns boolean language sql stable set search_path = '' as $$
    select coalesce((select bool_or(w.way ->> 'method' = 'otp' and to_timestamp((w.way ->> 'timestamp')::bigint) > now() - interval '15 minutes')
        from jsonb_array_elements(case when jsonb_typeof(auth.jwt() -> 'amr') = 'array' then auth.jwt() -> 'amr' else '[]' end) as w (way)), false)
$$;

-- For who does not get the e-mail. Everybody has the right to leave, so after three days it also works without a code.
create function public.delete_later() returns timestamptz
language plpgsql security definer set search_path = '' as $$
declare
    since timestamptz;
begin
    insert into app.leaving as l (user_id) values (app.user_id())
    on conflict (user_id) do update set asked_at = case when l.asked_at < now() - interval '14 days' then now() else l.asked_at end returning l.asked_at into since;
    return since + interval '3 days';
end $$;

create or replace function public.delete_account() returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := app.user_id();
begin
    if not app.fresh_code() and not exists (select from app.leaving l where l.user_id = me and l.asked_at between now() - interval '14 days' and now() - interval '3 days')
        -- An account that was made by mistake a moment ago and that holds nothing yet.
        and not (exists (select from auth.users u where u.id = me and u.created_at > now() - interval '1 hour') and not exists (select from public.key_envelope k where k.user_id = me)) then
        raise exception 'a code is needed' using errcode = 'CDN09';
    end if;
    -- Otherwise the files would stay behind without an owner.
    if public.media_left(true) <> '[]' then raise exception 'remove the files first' using errcode = 'CDN07'; end if;
    delete from auth.users where id = me;
end $$;

-- ----------------------------------------------------------------

do $$
declare
    name text;
begin
    foreach name in array array['product', 'product_ask', 'call', 'leaving'] loop
        execute format('alter table app.%I enable row level security', name);
        execute format('revoke all on app.%I from public, anon, authenticated', name);
    end loop;
end $$;
revoke all on sequence app.product_rev from public, anon, authenticated;

create or replace function public.server_level() returns integer language sql immutable security definer set search_path = '' as $$ select 7 $$;

revoke execute on all functions in schema app from public, anon, authenticated;
revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
-- The list of products is the same for everybody, also without an account.
grant execute on function public.products_since(bigint) to anon;
-- The rules for files run as the person who asks.
grant execute on function app.may_send(text), app.may_open(text) to authenticated;
