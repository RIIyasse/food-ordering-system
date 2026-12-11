#!/usr/bin/env bash
# End-to-end check of the order saga through Debezium (PLAN-0004, task 6), on the cluster of up.sh, or on the
# docker-compose stacks with the services run from the IDE (infrastructure/start_cdc.sh).
# Every event of every step goes service -> outbox_event -> WAL -> Debezium -> Kafka -> next service, so each
# scenario passes only if the whole chain works:
#   1. order approved           PENDING -> PAID -> APPROVED, the price is taken from the credit
#   2. payment failed           PENDING -> CANCELLED (not enough credit), the credit does not change
#   3. restaurant rejected      PENDING -> PAID -> CANCELLING -> CANCELLED, the price is given back
#   4. customer sync            a new customer reaches order-service, which then accepts its orders (customer topic)
# It also checks that the connector is ready and that the outbox_event tables stay empty.
#
#   deploy/local/e2e-saga.sh       # kind
#   deploy/local/e2e-saga.sh ide   # docker compose + the four services run from the IDE
#
# Needs curl and jq, and kubectl (kind) or docker (ide). Uses the demo rows. Each run takes 100 of user_1's credit
# (500): five runs per database.
set -euo pipefail

TARGET=${1:-kind}
TIMEOUT=60 # seconds for one order to reach its final status

case "$TARGET" in
  kind)
    KUBECTL=(kubectl --context kind-food-ordering -n food-ordering)
    ORDERS_URL=http://localhost
    CUSTOMERS_URL=http://localhost
    sql() { "${KUBECTL[@]}" exec food-ordering-db-1 -c postgres -- psql -d food_ordering -tAc "$1"; }
    connector_ready() {
      [[ "$("${KUBECTL[@]}" get kafkaconnector outbox-connector \
        -o jsonpath='{.status.conditions[?(@.type=="Ready")].status}')" == True ]]
    }
    RESET="recreate the cluster (deploy/local/down.sh, then up.sh)"
    ;;
  ide)
    ORDERS_URL=http://localhost:8181
    CUSTOMERS_URL=http://localhost:8184
    sql() { docker exec postgres psql -U postgres -d postgres -tAc "$1"; }
    connector_ready() {
      [[ "$(curl -fsS http://localhost:8083/connectors/outbox-connector/status \
        | jq -r '.connector.state + "/" + (.tasks[0].state // "")')" == RUNNING/RUNNING ]]
    }
    RESET="drop the four schemas, start the services again, then run infrastructure/start_cdc.sh"
    ;;
  *) echo "usage: $0 [kind|ide]" >&2; exit 2 ;;
esac

CUSTOMER=d215b5f8-0249-4dc5-89a3-51fd148cfb41    # user_1, 500 of credit at the start
RESTAURANT=d215b5f8-0249-4dc5-89a3-51fd148cfb45  # restaurant_1, active
AVAILABLE=d215b5f8-0249-4dc5-89a3-51fd148cfb48   # product_2, 50.00, available
UNAVAILABLE=d215b5f8-0249-4dc5-89a3-51fd148cfb47 # product_1, 25.00, not available: the restaurant rejects

failures=0
pass() { printf '  \e[32mPASS\e[0m %s\n' "$*"; }
fail() { printf '  \e[31mFAIL\e[0m %s\n' "$*"; failures=$((failures + 1)); }
step() { printf '\n==> %s\n' "$*"; }

credit() { sql "SELECT total_credit_amount FROM payment.credit_entry WHERE customer_id = '$1'"; }

# create_order <customer> <product> <quantity> <unit price>: prints the tracking id.
create_order() {
  local total
  total=$(jq -n "$3 * $4")
  curl -fsS -X POST "$ORDERS_URL/orders" -H 'Content-Type: application/json' -d "$(jq -n \
    --arg c "$1" --arg r "$RESTAURANT" --arg p "$2" --argjson q "$3" --argjson u "$4" --argjson t "$total" \
    '{customerId: $c, restaurantId: $r, price: $t,
      items: [{productId: $p, quantity: $q, price: $u, subTotal: $t}],
      address: {street: "street_1", city: "Paris", postalCode: "75001"}}')" | jq -r .orderTrackingId
}

# wait_status <tracking id> <final status>: prints every status seen, in order, until the final one.
wait_status() {
  local seen="" status deadline=$((SECONDS + TIMEOUT))
  while ((SECONDS < deadline)); do
    status=$(curl -fsS "$ORDERS_URL/orders/$1" | jq -r .orderStatus)
    [[ "$seen" == *"$status" ]] || seen="${seen:+$seen }$status"
    [[ "$status" == "$2" ]] && break
    sleep 0.2
  done
  echo "$seen"
}

step "Platform"
if connector_ready; then
  pass "Debezium connector outbox-connector is ready"
else
  fail "Debezium connector outbox-connector is not ready"
fi

step "Scenario 1: order approved"
before=$(credit "$CUSTOMER")
# Each run takes 100 from user_1's 500: five runs per database. The other scenarios give nothing back to take.
if [[ $(jq -n "$before < 100") == true ]]; then
  echo "user_1 has $before of credit left, less than the 100 this check takes: $RESET" >&2
  exit 2
fi
id=$(create_order "$CUSTOMER" "$AVAILABLE" 2 50.00)
seen=$(wait_status "$id" APPROVED)
[[ "$seen" == *APPROVED ]] && pass "order $id: $seen" || fail "order $id: $seen (expected ... APPROVED)"
after=$(credit "$CUSTOMER")
[[ $(jq -n "$before - $after") == 100 ]] && pass "credit $before -> $after (100 taken)" \
  || fail "credit $before -> $after (expected 100 taken)"

step "Scenario 2: payment failed"
before=$(credit "$CUSTOMER")
id=$(create_order "$CUSTOMER" "$AVAILABLE" 20 50.00) # 1000, more than the credit
seen=$(wait_status "$id" CANCELLED)
[[ "$seen" == "PENDING CANCELLED" || "$seen" == CANCELLED ]] && pass "order $id: $seen" \
  || fail "order $id: $seen (expected PENDING CANCELLED)"
after=$(credit "$CUSTOMER")
[[ "$before" == "$after" ]] && pass "credit unchanged ($after)" || fail "credit $before -> $after (expected unchanged)"

step "Scenario 3: restaurant rejected, customer refunded"
before=$(credit "$CUSTOMER")
id=$(create_order "$CUSTOMER" "$UNAVAILABLE" 1 25.00)
seen=$(wait_status "$id" CANCELLED)
[[ "$seen" == *CANCELLED && "$seen" != "PENDING CANCELLED" ]] && pass "order $id: $seen" \
  || fail "order $id: $seen (expected PENDING PAID CANCELLING CANCELLED)"
after=$(credit "$CUSTOMER")
[[ "$before" == "$after" ]] && pass "credit back to $after (refunded)" || fail "credit $before -> $after (expected refunded)"

step "Scenario 4: customer sync"
username="e2e_$(date +%s)"
new=$(curl -fsS -X POST "$CUSTOMERS_URL/customers" -H 'Content-Type: application/json' \
  -d "{\"username\":\"$username\",\"firstName\":\"End\",\"lastName\":\"ToEnd\"}" | jq -r .customerId)
deadline=$((SECONDS + TIMEOUT)); id=""
while ((SECONDS < deadline)) && [[ -z "$id" ]]; do
  id=$(create_order "$new" "$AVAILABLE" 1 50.00 2>/dev/null) || { id=""; sleep 0.5; }
done
if [[ -n "$id" ]]; then
  # Only the customer event is checked: a new customer has no credit entry, and payment-service then fails the request
  # instead of answering FAILED, so this order stays PENDING (not part of ADR-0004).
  pass "customer $new reached order-service: order $id accepted"
else
  fail "customer $new never reached order-service"
fi

step "Outbox tables"
rows=$(sql 'SELECT (SELECT count(*) FROM customer.outbox_event) + (SELECT count(*) FROM "order".outbox_event)
                 + (SELECT count(*) FROM payment.outbox_event) + (SELECT count(*) FROM restaurant.outbox_event)')
[[ "$rows" == 0 ]] && pass "the four outbox_event tables are empty (insert + delete)" || fail "$rows rows left in outbox_event"

echo
if ((failures)); then echo "$failures check(s) failed"; exit 1; fi
echo "All checks passed"
