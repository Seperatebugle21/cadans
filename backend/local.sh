#!/usr/bin/env bash
# Starts the local backend, applies the migrations and runs the database tests.
# Usage: backend/local.sh up | test | down
set -euo pipefail
cd "$(dirname "$0")"

sql() { docker compose exec -T -e PGPASSWORD=local-test-only db psql -h localhost -U postgres -d postgres -v ON_ERROR_STOP=1 "$@"; }

case "${1:-}" in
  up)
    docker compose up -d --wait db
    # The service roles exist in the image without the password from the compose file.
    docker compose exec -T -e PGPASSWORD=local-test-only db psql -h localhost -U supabase_admin -d postgres -q \
      -c "alter role authenticator password 'local-test-only'" -c "alter role supabase_auth_admin password 'local-test-only'" \
      -c "alter role supabase_storage_admin password 'local-test-only'"
    docker compose up -d auth mail storage
    for _ in $(seq 60); do
      [ "$(sql -At -c "select to_regclass('auth.users') is not null and to_regclass('auth.flow_state') is not null and to_regprocedure('storage.allow_any_operation(text[])') is not null")" = t ] && break
      sleep 1
    done
    for file in migrations/*.sql; do sql -q -1 -f - < "$file"; done
    docker compose up -d rest gateway
    for _ in $(seq 60); do
      curl -fs -o /dev/null http://localhost:54321/auth/v1/health && curl -s -o /dev/null -w '%{http_code}' http://localhost:54321/rest/v1/ | grep -qE '^(200|401)$' && exit 0
      sleep 1
    done
    echo "The backend did not start" >&2
    docker compose logs --tail 40 >&2
    exit 1
    ;;
  test) for name in security social together admin code products routines; do cat tests/helpers.sql "tests/$name.sql" | sql -q -f -; done ;;
  down) docker compose down -v ;;
  *) echo "Usage: $0 up | test | down" >&2; exit 2 ;;
esac
