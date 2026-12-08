#!/usr/bin/env bash
# Starts the whole system on a local kind cluster (ADR-0003, PLAN-0003 phase 1): the cluster, Envoy Gateway,
# PostgreSQL (CloudNativePG), Kafka and Kafka Connect (Strimzi) and the schema registry, then the four services built
# from this checkout, and the Debezium connector (ADR-0004).
# Safe to run again: it creates what is missing, rebuilds and reloads the images, and restarts the services.
#
#   deploy/local/up.sh               # everything
#   SKIP_BUILD=1 deploy/local/up.sh  # reuse the images already built (./gradlew bootBuildImage)
#
# Needs Docker (about 8 GB of RAM for the cluster), kind, kubectl, curl and openssl.
set -euo pipefail

CLUSTER=food-ordering
NAMESPACE=food-ordering
ENVOY_GATEWAY_VERSION=v1.10.0
CNPG_VERSION=1.30.2
STRIMZI_VERSION=1.3.1
SERVICES=(customer order payment restaurant)

ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
LOCAL="$ROOT/deploy/local"
KUBECTL=(kubectl --context "kind-$CLUSTER")

step() { printf '\n==> %s\n' "$*"; }

for tool in docker kind kubectl curl openssl; do
  command -v "$tool" >/dev/null || { echo "missing: $tool" >&2; exit 1; }
done

step "kind cluster $CLUSTER"
if kind get clusters | grep -qx "$CLUSTER"; then
  echo "already exists"
else
  kind create cluster --config "$LOCAL/kind-config.yaml"
fi

step "Operators: Envoy Gateway $ENVOY_GATEWAY_VERSION, CloudNativePG $CNPG_VERSION, Strimzi $STRIMZI_VERSION"
# Server-side apply: the CRDs are too large for the annotation a client-side apply writes.
"${KUBECTL[@]}" apply --server-side -f "$LOCAL/namespace.yaml"
"${KUBECTL[@]}" apply --server-side \
  -f "https://github.com/envoyproxy/gateway/releases/download/$ENVOY_GATEWAY_VERSION/install.yaml" >/dev/null
"${KUBECTL[@]}" apply --server-side \
  -f "https://github.com/cloudnative-pg/cloudnative-pg/releases/download/v$CNPG_VERSION/cnpg-$CNPG_VERSION.yaml" >/dev/null
# Strimzi watches only its own namespace: install it in the application's.
curl -fsSL "https://github.com/strimzi/strimzi-kafka-operator/releases/download/$STRIMZI_VERSION/strimzi-cluster-operator-$STRIMZI_VERSION.yaml" \
  | sed "s/namespace: myproject/namespace: $NAMESPACE/" \
  | "${KUBECTL[@]}" apply --server-side -n "$NAMESPACE" -f - >/dev/null
"${KUBECTL[@]}" wait --timeout=5m -n envoy-gateway-system deployment/envoy-gateway --for=condition=Available
"${KUBECTL[@]}" wait --timeout=5m -n cnpg-system deployment/cnpg-controller-manager --for=condition=Available
"${KUBECTL[@]}" wait --timeout=5m -n "$NAMESPACE" deployment/strimzi-cluster-operator --for=condition=Available

step "Secrets"
kubectl config use-context "kind-$CLUSTER" >/dev/null # create-secrets.sh uses the current context
"$LOCAL/create-secrets.sh"

step "Kafka Connect image (Strimzi + Debezium)"
CONNECT_IMAGE="$(sed -n 's/^  image: \([^ ]*\).*/\1/p' "$LOCAL/kafka/connect.yaml")"
docker build --build-arg STRIMZI_VERSION="$STRIMZI_VERSION" -t "$CONNECT_IMAGE" "$LOCAL/kafka/connect"
kind load docker-image --name "$CLUSTER" "$CONNECT_IMAGE"

step "Platform: gateway, PostgreSQL, Kafka, schema registry, Kafka Connect"
"${KUBECTL[@]}" apply -k "$LOCAL/envoy-gateway"
"${KUBECTL[@]}" apply -k "$LOCAL/postgresql"
"${KUBECTL[@]}" apply -k "$LOCAL/kafka"
# Long timeouts: the first run downloads the images, one after the other.
"${KUBECTL[@]}" wait --timeout=5m -n "$NAMESPACE" gateway/food-ordering --for=condition=Programmed
"${KUBECTL[@]}" wait --timeout=15m -n "$NAMESPACE" cluster.postgresql.cnpg.io/food-ordering-db --for=condition=Ready
"${KUBECTL[@]}" wait --timeout=15m -n "$NAMESPACE" kafka/kafka --for=condition=Ready
"${KUBECTL[@]}" wait --timeout=5m -n "$NAMESPACE" kafkatopic --all --for=condition=Ready
"${KUBECTL[@]}" wait --timeout=5m -n "$NAMESPACE" deployment/schema-registry --for=condition=Available
"${KUBECTL[@]}" wait --timeout=5m -n "$NAMESPACE" kafkaconnect/connect --for=condition=Ready

if [[ "${SKIP_BUILD:-}" != 1 ]]; then
  step "Images (bootBuildImage)"
  tasks=()
  for service in "${SERVICES[@]}"; do tasks+=(":$service-service:$service-bootstrap:bootBuildImage"); done
  (cd "$ROOT" && ./gradlew "${tasks[@]}")
fi

step "Load the images into the cluster"
for service in "${SERVICES[@]}"; do
  kind load docker-image --name "$CLUSTER" "com.ilyasse.foodordering/$service.service:1.0.0-SNAPSHOT"
done

step "Services"
# Same tag after a rebuild: restart the Deployments that already exist so they run the image just loaded.
existing=()
for service in "${SERVICES[@]}"; do
  if "${KUBECTL[@]}" get -n "$NAMESPACE" "deployment/$service-service" >/dev/null 2>&1; then
    existing+=("deployment/$service-service")
  fi
done
"${KUBECTL[@]}" apply -k "$ROOT/deploy/overlays/local"
if ((${#existing[@]})); then
  "${KUBECTL[@]}" rollout restart -n "$NAMESPACE" "${existing[@]}"
fi
# restaurant-service first: order-service restarts until restaurant-service's Flyway has created the view it reads.
for service in restaurant payment customer order; do
  "${KUBECTL[@]}" rollout status -n "$NAMESPACE" "deployment/$service-service" --timeout=10m
done

step "Debezium connector"
# After the services: the publication needs the outbox_event table, which customer-service's Flyway creates.
"${KUBECTL[@]}" wait --timeout=5m -n "$NAMESPACE" publication.postgresql.cnpg.io/outbox-publication \
  --for=jsonpath='{.status.applied}'=true
"${KUBECTL[@]}" apply -f "$LOCAL/kafka/connector-outbox.yaml"
"${KUBECTL[@]}" wait --timeout=5m -n "$NAMESPACE" kafkaconnector/outbox-connector --for=condition=Ready

step "Ready"
"${KUBECTL[@]}" get pods -n "$NAMESPACE"
cat <<'EOF'

customer-service: http://localhost/customers   order-service: http://localhost/orders
Check the whole saga: see "Run on local Kubernetes (kind)" in the README. Stop with deploy/local/down.sh.
EOF
