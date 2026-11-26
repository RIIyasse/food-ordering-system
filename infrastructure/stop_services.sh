#!/usr/bin/env bash
# Stops the local infrastructure: every docker compose stack under docker-compose/.
# Containers and networks are removed; data stays in each stack's volumes/ folder.
# Usage: ./stop_services.sh             (from any directory)
set -euo pipefail

COMPOSE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/docker-compose"

# Reverse of the start order: Kafka first, the database last. Other stacks are stopped before these.
STACKS=()
for dir in "$COMPOSE_DIR"/*/; do
  name="$(basename "$dir")"
  [[ -f "$dir/docker-compose.yml" && "$name" != kafka && "$name" != postgresql ]] && STACKS+=("$name")
done
STACKS+=(kafka postgresql)

for stack in "${STACKS[@]}"; do
  [[ -f "$COMPOSE_DIR/$stack/docker-compose.yml" ]] || continue
  echo "==> Stopping $stack"
  (cd "$COMPOSE_DIR/$stack" && docker compose down)
done

echo
docker compose ls
