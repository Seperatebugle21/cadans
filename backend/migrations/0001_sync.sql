-- Encrypted sync. The server stores ciphertext only: it cannot see what kind of record an item is.

create schema if not exists app;
revoke all on schema app from public;
grant usage on schema app to authenticated;

create table public.key_envelope (
    user_id uuid primary key default auth.uid() references auth.users (id) on delete cascade,
    salt text not null check (length(salt) between 16 and 64),
    rounds integer not null check (rounds between 100000 and 5000000),
    wrapped text not null check (length(wrapped) between 40 and 512),
    created_at timestamptz not null default now()
);

create table public.item (
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    key text not null check (key ~ '^[0-9a-f]{64}$'),
    clock text not null check (clock ~ '^[0-9]{15}-[0-9a-f]{4,8}-[0-9a-z]{8}$'),
    body text not null check (length(body) <= 262144),
    seq bigint not null,
    primary key (user_id, key)
);
create unique index item_seq on public.item (user_id, seq);

create table public.device (
    user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
    id uuid not null,
    name text not null check (length(name) between 1 and 80),
    platform text not null check (platform in ('ios', 'android')),
    created_at timestamptz not null default now(),
    last_seen timestamptz not null default now(),
    primary key (user_id, id)
);

-- One row per user. Locking it makes uploads of one user wait for each other, so sequence numbers
-- become visible in order and a download can never skip an item that commits late.
create table app.account (
    user_id uuid primary key references auth.users (id) on delete cascade,
    seq bigint not null default 0,
    bytes bigint not null default 0
);

alter table public.key_envelope enable row level security;
alter table public.item enable row level security;
alter table public.device enable row level security;
alter table app.account enable row level security;

create policy "own envelope" on public.key_envelope for select to authenticated using (user_id = (select auth.uid()));
create policy "create envelope once" on public.key_envelope for insert to authenticated with check (user_id = (select auth.uid()));
create policy "own items" on public.item for select to authenticated using (user_id = (select auth.uid()));
create policy "own devices" on public.device for select to authenticated using (user_id = (select auth.uid()));
create policy "remove own device" on public.device for delete to authenticated using (user_id = (select auth.uid()));

-- Everything else goes through the functions below. In particular an envelope can never be
-- replaced, because that would make existing data unreadable.
revoke all on public.key_envelope, public.item, public.device from anon, authenticated;
grant select, insert on public.key_envelope to authenticated;
grant select on public.item to authenticated;
grant select, delete on public.device to authenticated;

create function app.byte_limit() returns bigint language sql immutable as $$ select 20::bigint * 1024 * 1024 $$;

-- Stores newer versions and returns the keys that were refused because the server has a newer one.
create function public.push_items(items jsonb) returns jsonb
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := auth.uid();
    entry record;
    existing record;
    rejected jsonb := '[]';
    next_seq bigint;
    used bigint;
begin
    if me is null then
        raise exception 'not signed in' using errcode = '42501';
    end if;
    if jsonb_typeof(items) <> 'array' or jsonb_array_length(items) > 500 then
        raise exception 'expected at most 500 items' using errcode = '22023';
    end if;
    insert into app.account (user_id) values (me) on conflict do nothing;
    select a.seq, a.bytes into next_seq, used from app.account a where a.user_id = me for update;

    for entry in select * from jsonb_to_recordset(items) as t (key text, clock text, body text) loop
        select i.clock, length(i.body) as size into existing from public.item i where i.user_id = me and i.key = entry.key;
        -- Byte order, like the apps. Language-aware sorting may ignore the dashes.
        if found and existing.clock collate "C" > entry.clock collate "C" then
            rejected := rejected || to_jsonb(entry.key);
            continue;
        end if;
        -- The same version again: the reply to an earlier upload got lost.
        continue when found and existing.clock = entry.clock;
        next_seq := next_seq + 1;
        used := used + length(entry.body) - coalesce(existing.size, 0);
        insert into public.item (user_id, key, clock, body, seq) values (me, entry.key, entry.clock, entry.body, next_seq)
        on conflict (user_id, key) do update set clock = excluded.clock, body = excluded.body, seq = excluded.seq;
    end loop;

    if used > app.byte_limit() then
        raise exception 'storage is full' using errcode = 'CDN01';
    end if;
    update app.account set seq = next_seq, bytes = used where user_id = me;
    return rejected;
end $$;

create function public.pull_items(after_seq bigint, max_items integer)
returns table (key text, clock text, body text, seq bigint)
language sql stable security invoker set search_path = '' as $$
    select i.key, i.clock, i.body, i.seq from public.item i
    where i.user_id = (select auth.uid()) and i.seq > after_seq
    order by i.seq limit least(greatest(max_items, 1), 1000)
$$;

create function public.register_device(device_id uuid, device_name text, device_platform text) returns void
language plpgsql security definer set search_path = '' as $$
declare
    me uuid := auth.uid();
begin
    if me is null then
        raise exception 'not signed in' using errcode = '42501';
    end if;
    insert into public.device (user_id, id, name, platform)
    values (me, device_id, left(coalesce(nullif(trim(device_name), ''), 'Unknown'), 80), device_platform)
    on conflict (user_id, id) do update set name = excluded.name, last_seen = now();
    -- Keeps the list useful: only the twenty most recently used devices.
    delete from public.device d where d.user_id = me and d.id not in (
        select r.id from public.device r where r.user_id = me order by r.last_seen desc limit 20);
end $$;

-- Removes the account and, through the foreign keys, everything stored for it.
create function public.delete_account() returns void
language plpgsql security definer set search_path = '' as $$
begin
    if auth.uid() is null then
        raise exception 'not signed in' using errcode = '42501';
    end if;
    delete from auth.users where id = auth.uid();
end $$;

revoke execute on all functions in schema public from public, anon;
grant execute on function public.push_items(jsonb), public.pull_items(bigint, integer),
    public.register_device(uuid, text, text), public.delete_account() to authenticated;
