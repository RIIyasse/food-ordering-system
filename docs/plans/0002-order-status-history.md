---
id: PLAN-0002
title: Implement the order status history and its endpoint
implements: ../adr/0002-order-status-history.md
status: todo
created: 2026-11-30
updated: 2026-11-30
---

# PLAN-0002: Implement the order status history

Implements [ADR-0002](../adr/0002-order-status-history.md).

## Tasks

### 1. Schema (order-bootstrap)
- [ ] `order_history_event` enum type: `ORDER_CREATED`, `PAYMENT_COMPLETED`, `PAYMENT_FAILED`, `ORDER_APPROVED`,
      `ORDER_REJECTED`, `PAYMENT_REFUNDED`, `REFUND_FAILED`.
- [ ] `"order".order_status_history` table in a new Flyway migration (`db/migration/V2__order_status_history.sql`):
      `id`, `order_id` (FK to `orders`), `saga_id`, `event`, `source_service`, `from_status` (nullable), `to_status`,
      `failure_messages` (jsonb), `occurred_at`.
- [ ] Index on `(order_id, occurred_at)`.

### 2. order-application
- [ ] `OrderHistoryEntry` model and `OrderHistoryEvent` enum.
- [ ] Output port `OrderHistoryRepository` (`save(entry)`, `findByOrderId(orderId)`).
- [ ] Append a row in `CreateOrderTransaction` (`ORDER_CREATED`).
- [ ] Append a row in `PaymentSagaStep.process` / `compensate` and `RestaurantApprovalSagaStep.process` /
      `compensate`, after the order is saved and before the transaction ends, only on the path that applies a change
      (never in the `logAlreadyProcessed` branch).
- [ ] Input port + service for the read side (e.g. `TrackOrderHistoryUseCase`, see the naming rules in
      `docs/order-service-flows.md`): tracking id → order → history rows, oldest first.

### 3. order-adapter-persistence
- [ ] `OrderStatusHistoryEntity` + JPA repository + mapper + `OrderHistoryRepositoryImpl`, same layout as the
      outbox adapters.

### 4. order-adapter-rest
- [ ] `GET /orders/{trackingId}/history` in `OrderController`, 404 for an unknown tracking id.

### 5. Tests
- [ ] Unit (`OrderSagaTest` style): each saga step appends exactly one row with the right event, statuses and
      failure messages; a duplicate response appends none.
- [ ] Integration (Testcontainers, `OrderSagaConcurrencyTest` style): two copies of a response handled at the same
      time leave one row; a rolled-back step leaves none.
- [ ] REST: the endpoint returns the rows in order, and 404 for an unknown tracking id.
- [ ] End to end (happy path and the two failure scenarios): the history reads
      `ORDER_CREATED → PAYMENT_COMPLETED → ORDER_APPROVED`, `ORDER_CREATED → PAYMENT_FAILED`, and
      `ORDER_CREATED → PAYMENT_COMPLETED → ORDER_REJECTED → PAYMENT_REFUNDED`.

### 6. Docs
- [ ] Add the table and the endpoint to `docs/order-service-flows.md` and `docs/saga.md`.
- [ ] Set ADR-0002 to `accepted` and update the index.

## Notes

Decisions or findings made while implementing go here.
