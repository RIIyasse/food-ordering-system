#!/usr/bin/env bash
# Starts the local infrastructure: every docker compose stack under docker-compose/.
# Usage: ./start_services.sh            (from any directory)
set -euo pipefail

COMPOSE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/docker-compose"

# Start order: the database first, then Kafka. Stacks added later are started after these.
STACKS=(postgresql kafka)
for dir in "$COMPOSE_DIR"/*/; do
  name="$(basename "$dir")"
  [[ -f "$dir/docker-compose.yml" && ! " ${STACKS[*]} " =~ " $name " ]] && STACKS+=("$name")
done

for stack in "${STACKS[@]}"; do
  [[ -f "$COMPOSE_DIR/$stack/docker-compose.yml" ]] || continue
  echo "==> Starting $stack"
  # Run from the stack's folder so its .env and relative volume paths resolve.
  (cd "$COMPOSE_DIR/$stack" && docker compose up -d)
done

echo
docker compose ls
