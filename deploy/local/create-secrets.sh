#!/usr/bin/env bash
# Creates the secrets of the local cluster, which never go into git (ADR-0003, rule 7):
# - db-<service>: the database user of each service, with a random password. Kept if it already exists, so running
#   this again does not change a password PostgreSQL already has.
# - groq: GROQ_API_KEY for order-service, from deploy/local/.env (git-ignored). Without a key, order-service still
#   starts and creates orders, without interpreting their notes.
set -euo pipefail

NAMESPACE=food-ordering
cd "$(dirname "$0")"

for service in customer order payment restaurant; do
  name="db-${service}-service"
  if ! kubectl get secret "$name" -n "$NAMESPACE" >/dev/null 2>&1; then
    kubectl create secret generic "$name" -n "$NAMESPACE" --type=kubernetes.io/basic-auth \
      --from-literal=username="${service}_service" \
      --from-literal=password="$(openssl rand -hex 24)"
    # CloudNativePG reloads the role's password when a Secret with this label changes.
    kubectl label secret "$name" -n "$NAMESPACE" cnpg.io/reload=true
  fi
done

GROQ_API_KEY=""
if [[ -f .env ]]; then
  # shellcheck disable=SC1091
  source .env
fi
kubectl create secret generic groq -n "$NAMESPACE" \
  --from-literal=GROQ_API_KEY="${GROQ_API_KEY:-not-set}" \
  --dry-run=client -o yaml | kubectl apply -f -
