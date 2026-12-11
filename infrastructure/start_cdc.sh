#!/usr/bin/env bash
# Starts Debezium on the docker-compose stacks (ADR-0004), so the services run from the IDE exchange their events.
# Run it after start_services.sh and after the four services have started once (their Flyway creates outbox_event).
# Safe to run again: it creates what is missing and updates the rest.
#
#   infrastructure/start_cdc.sh
#
# It does what kind does with deploy/local/postgresql (role, grants, publication) and up.sh (connector), in this order:
#   1. the debezium role, with the right to replicate and to read the four outbox_event tables
#   2. the publication outbox_publication: the inserts of the four outbox_event tables
#   3. the connector, from deploy/local/kafka/connector-outbox.yaml with the address and user of this database
# The publication comes before the connector: a slot created first cannot decode the WAL written in between.
#
# Needs docker, curl and jq.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CONNECTOR_FILE="$ROOT/deploy/local/kafka/connector-outbox.yaml"
CONNECT_URL=http://localhost:8083
DATABASE=postgres # POSTGRES_DB of docker-compose/postgresql/.env
DEBEZIUM_PASSWORD=debezium # local only
SCHEMAS=(customer order payment restaurant)

step() { printf '\n==> %s\n' "$*"; }
psql_exec() { docker exec -i postgres psql -U postgres -d "$DATABASE" -v ON_ERROR_STOP=1 -qtA "$@"; }

step "PostgreSQL"
[[ "$(psql_exec -c 'SHOW wal_level')" == logical ]] || {
  echo "wal_level is not logical: restart the stack (docker compose up -d in docker-compose/postgresql)" >&2; exit 1; }
for schema in "${SCHEMAS[@]}"; do
  [[ "$(psql_exec -c "SELECT to_regclass('\"$schema\".outbox_event') IS NOT NULL")" == t ]] || {
    echo "\"$schema\".outbox_event does not exist: start the $schema service once (its Flyway creates it)" >&2; exit 1; }
done
echo "wal_level = logical, the four outbox_event tables exist"

step "Role debezium and its grants"
tables=$(printf '"%s".outbox_event, ' "${SCHEMAS[@]}"); tables=${tables%, }
schemas=$(printf '"%s", ' "${SCHEMAS[@]}"); schemas=${schemas%, }
psql_exec <<SQL
DO \$\$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'debezium') THEN
        CREATE ROLE debezium LOGIN REPLICATION PASSWORD '$DEBEZIUM_PASSWORD';
    END IF;
END
\$\$;
-- The migrations grant these only when the role exists before they run: given here for a database migrated without it.
GRANT USAGE ON SCHEMA $schemas TO debezium;
GRANT SELECT ON $tables TO debezium;
SQL
echo "done"

step "Publication outbox_publication"
psql_exec <<SQL
DO \$\$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_publication WHERE pubname = 'outbox_publication') THEN
        ALTER PUBLICATION outbox_publication SET TABLE $tables;
    ELSE
        CREATE PUBLICATION outbox_publication FOR TABLE $tables WITH (publish = 'insert');
    END IF;
END
\$\$;
SQL
psql_exec -c "SELECT string_agg(schemaname || '.' || tablename, ', ') FROM pg_publication_tables WHERE pubname = 'outbox_publication'"

step "Kafka Connect"
for _ in $(seq 60); do curl -fs "$CONNECT_URL/connectors" >/dev/null && break; sleep 2; done
curl -fs "$CONNECT_URL/connectors" >/dev/null || {
  echo "Kafka Connect does not answer on $CONNECT_URL: is the cdc stack started (start_services.sh)?" >&2; exit 1; }
echo "answers on $CONNECT_URL"

step "Connector outbox-connector"
# The keys of spec.config in the YAML, one per line ("    key: value # comment"), as JSON strings.
config=$(awk '
  /^  config:/ { inside = 1; next }
  inside && /^    [A-Za-z]/ {
    line = $0; sub(/^    /, "", line); sub(/ +#.*$/, "", line)
    key = line; sub(/:.*/, "", key); value = line; sub(/^[^:]*: */, "", value)
    printf "%s\t%s\n", key, value
  }
  inside && /^  [^ ]/ { inside = 0 }' "$CONNECTOR_FILE" \
  | jq -Rn '[inputs | split("\t") | {(.[0]): .[1]}] | add')
class=$(sed -n 's/^  class: *\([^ ]*\).*/\1/p' "$CONNECTOR_FILE")
tasks=$(sed -n 's/^  tasksMax: *\([0-9]*\).*/\1/p' "$CONNECTOR_FILE")
# The cluster's values that differ here: this database, and the user instead of Strimzi's ${env:...} secrets.
config=$(jq --arg class "$class" --arg tasks "$tasks" --arg db "$DATABASE" --arg pw "$DEBEZIUM_PASSWORD" \
  '. + {"connector.class": $class, "tasks.max": $tasks, "database.hostname": "postgres", "database.port": "5432",
        "database.dbname": $db, "database.user": "debezium", "database.password": $pw}' <<<"$config")
curl -fsS -X PUT "$CONNECT_URL/connectors/outbox-connector/config" -H 'Content-Type: application/json' \
  -d "$config" >/dev/null

# Running once Debezium holds its replication slot.
for _ in $(seq 60); do
  [[ "$(psql_exec -c "SELECT count(*) FROM pg_replication_slots WHERE slot_name = 'outbox_slot' AND active")" == 1 ]] \
    && break
  sleep 2
done
status=$(curl -fsS "$CONNECT_URL/connectors/outbox-connector/status")
jq -r '"connector: \(.connector.state), task: \(.tasks[0].state // "none")"' <<<"$status"
if [[ "$(jq -r '.connector.state + "/" + (.tasks[0].state // "")' <<<"$status")" != RUNNING/RUNNING ]]; then
  jq -r '.tasks[0].trace // empty' <<<"$status" | head -20 >&2
  exit 1
fi
psql_exec -c "SELECT 'slot outbox_slot active: ' || active FROM pg_replication_slots WHERE slot_name = 'outbox_slot'"

echo
echo "Debezium sends the outbox events to Kafka. Check the whole system: deploy/local/e2e-saga.sh ide"
