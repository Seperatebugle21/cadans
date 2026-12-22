-- Runs against a migrated database and rolls everything back. Any failed check stops the script.
\set ON_ERROR_STOP on
begin;

create function pg_temp.check(ok boolean, message text) returns void language plpgsql as $$
begin
    if ok is not true then raise exception 'FAILED: %', message; end if;
    raise notice 'ok: %', message;
end $$;

create function pg_temp.refused(statement text, message text) returns void language plpgsql as $$
begin
    execute statement;
    raise exception 'FAILED (was allowed): %', message using errcode = 'XX000';
exception
    when internal_error then raise;
    when others then raise notice 'ok: % (%)', message, sqlstate;
end $$;

create function pg_temp.become(id text) returns void language sql as $$
    select set_config('request.jwt.claims', case when id = '' then '' else json_build_object('sub', id, 'role', 'authenticated')::text end, true)
$$;

create function pg_temp.item(n int, clock text, body text default 'cipher') returns jsonb language sql as $$
    select jsonb_build_object('key', lpad(to_hex(n), 64, '0'), 'clock', clock, 'body', body)
$$;
grant execute on all functions in schema pg_temp to anon, authenticated;

insert into auth.users (id, email) values
    ('00000000-0000-0000-0000-00000000000a', 'a@test.invalid'),
    ('00000000-0000-0000-0000-00000000000b', 'b@test.invalid');

-- Without signing in nothing is reachable.
set local role anon;
select pg_temp.refused('select * from public.item', 'anon cannot read items');
select pg_temp.refused('select * from public.key_envelope', 'anon cannot read envelopes');
select pg_temp.refused('select public.push_items(''[]'')', 'anon cannot upload');
select pg_temp.refused('select public.delete_account()', 'anon cannot delete accounts');

set local role authenticated;
select pg_temp.become('');
select pg_temp.refused('select public.push_items(''[]'')', 'a token without a user cannot upload');

-- Uploading, versions and idempotence.
select pg_temp.become('00000000-0000-0000-0000-00000000000a');
select pg_temp.check(public.push_items(jsonb_build_array(pg_temp.item(1, '000000000000010-0000-aaaaaaaa', 'v1'), pg_temp.item(2, '000000000000010-0001-aaaaaaaa'))) = '[]', 'new items are accepted');
select pg_temp.check((select array_agg(seq order by seq) from public.pull_items(0, 100)) = array[1, 2]::bigint[], 'items get rising numbers');
select pg_temp.check(public.push_items(jsonb_build_array(pg_temp.item(1, '000000000000010-0000-aaaaaaaa', 'v1'))) = '[]', 'the same version again is accepted');
select pg_temp.check((select max(seq) from public.pull_items(0, 100)) = 2, 'and does not get a new number');
select pg_temp.check(public.push_items(jsonb_build_array(pg_temp.item(1, '000000000000009-ffff-bbbbbbbb', 'old'))) = jsonb_build_array(lpad('1', 64, '0')), 'an older version is refused by key');
select pg_temp.check((select body from public.pull_items(0, 1)) = 'v1', 'and changes nothing');
select pg_temp.check(public.push_items(jsonb_build_array(pg_temp.item(1, '000000000000011-0000-bbbbbbbb', 'v2'))) = '[]', 'a newer version is accepted');
select pg_temp.check((select array_agg(body order by seq) from public.pull_items(2, 100)) = array['v2'], 'and shows up after the last seen number');

-- Bad input.
select pg_temp.refused($$select public.push_items('[{"key":"x","clock":"000000000000011-0000-bbbbbbbb","body":"b"}]')$$, 'a malformed key is refused');
select pg_temp.refused(format('select public.push_items(%L)', jsonb_build_array(pg_temp.item(9, 'zzz'))), 'a malformed clock is refused');
select pg_temp.refused(format('select public.push_items(%L)', jsonb_build_array(pg_temp.item(9, '000000000000011-0000-bbbbbbbb', repeat('x', 262145)))), 'an oversized item is refused');
select pg_temp.refused(format('select public.push_items(%L)', (select jsonb_agg(pg_temp.item(n, '000000000000011-0000-bbbbbbbb')) from generate_series(1, 501) n)), 'an oversized batch is refused');
select pg_temp.refused($$insert into public.item (key, clock, body, seq) values (repeat('a', 64), '000000000000011-0000-bbbbbbbb', 'b', 99)$$, 'direct writes are refused');
select pg_temp.refused('select * from app.account', 'usage counters are private');

-- The key envelope can be made once and never replaced.
insert into public.key_envelope (salt, rounds, wrapped) values (repeat('s', 24), 210000, repeat('w', 80));
select pg_temp.refused($$insert into public.key_envelope (salt, rounds, wrapped) values (repeat('s', 24), 210000, repeat('w', 80))$$, 'a second envelope is refused');
select pg_temp.refused($$update public.key_envelope set wrapped = repeat('x', 80)$$, 'an envelope cannot be replaced');
select pg_temp.refused($$delete from public.key_envelope$$, 'an envelope cannot be deleted by itself');

select public.register_device('00000000-0000-0000-0000-0000000000d1', '  ', 'ios');
select pg_temp.check((select name from public.device) = 'Unknown', 'a device gets a name');
select pg_temp.refused($$select public.register_device('00000000-0000-0000-0000-0000000000d2', 'x', 'toaster')$$, 'an unknown platform is refused');

-- Another user sees and changes nothing of the first.
select pg_temp.become('00000000-0000-0000-0000-00000000000b');
select pg_temp.check((select count(*) from public.item) = 0, 'items of others are invisible');
select pg_temp.check((select count(*) from public.pull_items(0, 100)) = 0, 'also through the function');
select pg_temp.check((select count(*) from public.key_envelope) = 0, 'envelopes of others are invisible');
select pg_temp.check((select count(*) from public.device) = 0, 'devices of others are invisible');
select pg_temp.refused($$insert into public.key_envelope (user_id, salt, rounds, wrapped) values ('00000000-0000-0000-0000-00000000000a', repeat('s', 24), 210000, repeat('w', 80))$$, 'no envelope for someone else');
delete from public.device;
select pg_temp.check(public.push_items(jsonb_build_array(pg_temp.item(1, '000000000000001-0000-cccccccc', 'mine'))) = '[]', 'equal keys of different users do not clash');

select pg_temp.become('00000000-0000-0000-0000-00000000000a');
select pg_temp.check((select count(*) from public.device) = 1, 'the first user still has the device');
select pg_temp.check((select body from public.item where key = lpad('1', 64, '0')) = 'v2', 'and the original item');

-- Storage limit: the whole batch is refused, and nothing is half stored.
reset role;
update app.account set bytes = app.byte_limit() - 10 where user_id = '00000000-0000-0000-0000-00000000000a';
set local role authenticated;
do $$
begin
    perform public.push_items(jsonb_build_array(jsonb_build_object('key', repeat('f', 64), 'clock', '000000000000020-0000-aaaaaaaa', 'body', repeat('x', 100))));
    raise exception 'FAILED: a full account could still upload';
exception when sqlstate 'CDN01' then raise notice 'ok: a full account gets its own error code';
end $$;
select pg_temp.check((select count(*) from public.item where key = repeat('f', 64)) = 0, 'nothing of the refused batch is stored');

-- Deleting the account removes everything of this user and nothing of the other.
select public.delete_account();
reset role;
select pg_temp.check((select count(*) from public.item) = 1 and (select count(*) from auth.users) = 1, 'only the deleted user is gone');
select pg_temp.check((select count(*) from public.key_envelope) + (select count(*) from public.device) = 0, 'with envelope and devices');
select pg_temp.check((select count(*) from app.account) = 1, 'and usage counters');

-- Guards against forgetting protection on a table that is added later.
select pg_temp.check((select count(*) from pg_class c join pg_namespace n on n.oid = c.relnamespace
    where n.nspname in ('public', 'app') and c.relkind = 'r' and not c.relrowsecurity) = 0, 'every table has row level security');
select pg_temp.check((select count(*) from pg_proc p join pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public' and p.prosecdef and not coalesce(p.proconfig, '{}') @> array['search_path=""']) = 0, 'every privileged function has a fixed search path');
select pg_temp.check((select count(*) from pg_proc p join pg_namespace n on n.oid = p.pronamespace
    where n.nspname = 'public' and has_function_privilege('anon', p.oid, 'execute')) = 0, 'no function is open to anonymous callers');

rollback;
