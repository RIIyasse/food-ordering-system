---
id: ADR-0002
title: Record every status change of an order in an order history table owned by order-service
status: proposed
services: [order-service]
plan: ../plans/0002-order-status-history.md
created: 2026-11-30
updated: 2026-11-30
supersedes: —
superseded-by: —
---

# ADR-0002: Record every status change of an order in an order history table owned by order-service

## Context

We want to answer "what happened to this order?": every step the order went through, which service caused it,
when, and why it failed. Today nothing keeps that history:

- **Rows are overwritten.** `"order".orders.order_status` goes PENDING → PAID → APPROVED in place; the saga status of
  the outbox rows (`payment_outbox`, `restaurant_approval_outbox`) is overwritten the same way.
- **Outbox rows are deleted.** The outbox cleaners of the three services delete the sent (`COMPLETED`) rows every
  midnight.
- **Kafka is not an archive.** All four saga topics are keyed by the saga id, so filtering them by that key shows the
  messages of one order, but only for the retention period (7 days by default), and `init-kafka` deletes and
  recreates the topics whenever the docker-compose stack starts.
- **Logs** are spread over three processes and only correlated by grepping the order or saga id.

Constraints the solution must satisfy:

- The history is never out of step with the order: a status change and its history entry are committed together,
  or neither is.
- A message delivered twice (Kafka delivers at least once) adds no second entry.
- Each service owns its data: no service writes another service's database.
- Reading the history is one request, not a cross-service investigation.

## Decision

order-service, which runs the saga and applies every status change, appends one row to a new
`"order".order_status_history` table **in the same transaction** as each change, and exposes the rows through
`GET /orders/{trackingId}/history`.

### Diagram

Each transition below is one history row: its event, the service whose answer caused it, and the order status
before and after.

```mermaid
stateDiagram-v2
    [*] --> PENDING: ORDER_CREATED (order-service)
    PENDING --> PAID: PAYMENT_COMPLETED (payment-service)
    PENDING --> CANCELLED: PAYMENT_FAILED (payment-service)
    PAID --> APPROVED: ORDER_APPROVED (restaurant-service)
    PAID --> CANCELLING: ORDER_REJECTED (restaurant-service)
    CANCELLING --> CANCELLED: PAYMENT_REFUNDED (payment-service)
    CANCELLING --> CANCELLED: REFUND_FAILED (payment-service)
    APPROVED --> [*]
    CANCELLED --> [*]
```

Where each row is written (all in `order-application`, inside the transaction that already saves the order):

| Event | Written by |
|---|---|
| `ORDER_CREATED` | `CreateOrderTransaction` |
| `PAYMENT_COMPLETED` | `PaymentSagaStep.process` |
| `PAYMENT_FAILED`, `PAYMENT_REFUNDED`, `REFUND_FAILED` | `PaymentSagaStep.compensate` |
| `ORDER_APPROVED` | `RestaurantApprovalSagaStep.process` |
| `ORDER_REJECTED` | `RestaurantApprovalSagaStep.compensate` |

Rules that come with this decision:

1. **Append only.** Rows are inserted, never updated or deleted, and no cleaner touches the table.
2. **One row per applied transition.** A duplicate response is already skipped by the saga step's check
   (`logAlreadyProcessed`) or rolled back by the outbox unique index / `@Version`; the history row is written in the
   same transaction, so it is skipped or rolled back with it.
3. **What a row holds:** `id`, `order_id`, `saga_id`, `event`, `source_service`, `from_status` (null for
   `ORDER_CREATED`), `to_status`, `failure_messages` and `occurred_at` (the time order-service applied the change).
4. **Domain first.** The row is built from what the saga step already has (the order before and after, the response);
   the history is an output port (`OrderHistoryRepository`), not a domain concern.
5. **Read side:** `GET /orders/{trackingId}/history` returns the rows of the order, oldest first, through a new use
   case named by the rules in `docs/order-service-flows.md`.

## Options considered

| Option | Verdict | Reason |
|---|---|---|
| Query the existing tables | Rejected | They only hold the latest state; outbox rows are deleted at midnight. |
| Read the Kafka topics (Kafka UI, filtered by saga id) | Kept for debugging, rejected as the history | Retention-bound and wiped by `init-kafka`; shows messages, not the state changes they caused. |
| **History table in order-service** | **Chosen** | Satisfies all constraints: same transaction as the change, idempotent with the saga, one owner, one request to read. |
| Audit consumer service storing every message of the four topics | Rejected (for now) | A new service to run; records messages rather than applied changes, so duplicates and ignored messages need filtering. Worth it only if a cross-service audit of raw messages is needed. |
| Distributed tracing (Micrometer Tracing + OpenTelemetry, Jaeger/Tempo) | Rejected as the history | Traces are sampled and short-lived. The outbox relays send from a scheduler thread, so one trace per order needs the trace context stored in each outbox row. A good complement for latency and debugging, see below. |

## Consequences

**Positive**
- One endpoint answers "what happened to this order", with the reason of every failure.
- The history can never disagree with the order: same transaction, same idempotency guards.
- No change to payment-service, restaurant-service or the Kafka messages.

**Negative / accepted trade-offs**
- The table only grows: it needs an archiving or partitioning policy once volumes matter.
- It records what order-service applied, not what happened inside the other services (the credit movements stay in
  `payment.credit_history`, the decision in `restaurant.order_approval`), and not the duplicates it ignored.
- One more insert in every saga transaction.

## Possible later evolution

- Add distributed tracing for timings and cross-service debugging, storing the `traceparent` in the outbox rows and
  sending it as a Kafka header so one trace covers the whole order.
- If a raw-message audit becomes necessary (compliance, replay), an audit consumer with its own consumer group on the
  four topics, in a new ADR.
- Move the table creation to Flyway with the rest of the schema when the planned migration happens.
