#!/bin/bash
# Tries out the family database on an empty Postgres of its own, and the function that sends the alerts. Needs Postgres 15 or
# newer and Node 22.18 or newer. Nothing here touches the real project.
set -euo pipefail
cd "$(dirname "$0")/.."
bin=$(ls -d /usr/lib/postgresql/*/bin 2>/dev/null | sort -V | tail -1)
[ -x "${bin:-}/initdb" ] || bin=$(dirname "$(command -v initdb)")
home=$(mktemp -d)
as=(); [ "$(id -u)" = 0 ] && { chown postgres "$home"; as=(runuser -u postgres --); }   # Postgres refuses to run as root
trap '"${as[@]}" "$bin/pg_ctl" -D "$home/data" -m immediate stop >/dev/null 2>&1 || true; rm -rf "$home"' EXIT
"${as[@]}" "$bin/initdb" -D "$home/data" -U postgres --auth=trust >/dev/null
"${as[@]}" "$bin/pg_ctl" -D "$home/data" -w -o "-c listen_addresses='' -k $home" -l "$home/log" start >/dev/null
sql() { "$bin/psql" -h "$home" -U postgres -d postgres -X -v ON_ERROR_STOP=1 -q -t -A "$@"; }
sql -f supabase/tests/stand_in.sql
for migration in supabase/migrations/*.sql; do sql -f "$migration"; done
sql -f supabase/tests/families.sql 2>&1 | sed -E 's/^psql:[^ ]+ NOTICE: +//' | grep -v '^$'
node --test --disable-warning=ExperimentalWarning supabase/functions/alert/handler.test.ts
