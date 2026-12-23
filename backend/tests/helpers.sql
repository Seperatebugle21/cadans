-- Runs against a migrated database and rolls everything back. Any failed check stops the script.
\set ON_ERROR_STOP on
begin;
-- What other local tests left behind. The rollback at the end brings it back.
delete from app.report;
delete from app.feedback;
delete from auth.users;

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

-- Somebody who typed a code from an e-mail a moment ago.
create function pg_temp.with_code(id text) returns void language sql as $$
    select set_config('request.jwt.claims', json_build_object('sub', id, 'role', 'authenticated', 'amr', json_build_array(json_build_object('method', 'otp', 'timestamp', extract(epoch from now())::bigint)))::text, true)
$$;

create function pg_temp.item(n int, clock text, body text default 'cipher') returns jsonb language sql as $$
    select jsonb_build_object('key', lpad(to_hex(n), 64, '0'), 'clock', clock, 'body', body)
$$;
grant execute on all functions in schema pg_temp to anon, authenticated;
