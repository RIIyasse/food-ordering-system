#!/usr/bin/env bash
# Creates the secrets of the local cluster, which never go into git (ADR-0003, rule 7):
# - db-<service>: the database user of each service, with a random password. Kept if it already exists, so running
#   this again does not change a password PostgreSQL already has.
# - db-debezium: the same for Debezium's replication user (ADR-0004).
# - groq: GROQ_API_KEY for order-service, from deploy/local/.env (git-ignored). Without a key, order-service still
#   starts and creates orders, without interpreting their notes.
set -euo pipefail

NAMESPACE=food-ordering
cd "$(dirname "$0")"

create_db_secret() { # <secret name> <database user>
  if ! kubectl get secret "$1" -n "$NAMESPACE" >/dev/null 2>&1; then
    kubectl create secret generic "$1" -n "$NAMESPACE" --type=kubernetes.io/basic-auth \
      --from-literal=username="$2" \
      --from-literal=password="$(openssl rand -hex 24)"
    # CloudNativePG reloads the role's password when a Secret with this label changes.
    kubectl label secret "$1" -n "$NAMESPACE" cnpg.io/reload=true
  fi
}

for service in customer order payment restaurant; do
  create_db_secret "db-${service}-service" "${service}_service"
done
create_db_secret db-debezium debezium

GROQ_API_KEY=""
if [[ -f .env ]]; then
  # shellcheck disable=SC1091
  source .env
fi
kubectl create secret generic groq -n "$NAMESPACE" \
  --from-literal=GROQ_API_KEY="${GROQ_API_KEY:-not-set}" \
  --dry-run=client -o yaml | kubectl apply -f -
