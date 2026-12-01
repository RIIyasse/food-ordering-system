---
id: PLAN-0001
title: Implement customer data sync from customer-service to order-service
implements: ../adr/0001-sync-customer-data.md
status: in-progress
created: 2026-11-26
updated: 2026-12-01
---

# PLAN-0001: Implement customer data sync

Implements [ADR-0001](../adr/0001-sync-customer-data.md).

## Tasks

### 1. infrastructure (Kafka model)
- [x] Add a `customer` Avro schema (`CustomerAvroModel`: id, username, firstName, lastName, `customerEventType`,
  `createdAt`).
- [x] Create the customer topic in the Kafka setup (it already existed in `docker-compose/kafka`).

### 2. customer-service
- [x] Customer creation use case (REST endpoint + domain + persistence).
- [x] `outbox` table and entity, written in the same transaction as the customer.
- [x] Outbox publisher (scheduled job) using the infrastructure `kafka-producer`, marks rows as sent.
- [x] Publish update and delete events.

### 3. order-service
- [x] Input port in `order-application` (e.g. `HandleCustomerEventUseCase`, see the naming rules in `docs/order-service-flows.md`).
- [x] Output port `CustomerRepository.save(customer)` + upsert implementation in `order-adapter-persistence`.
- [x] Kafka listener in `order-adapter-messaging` consuming the customer topic and calling the input port.
- [x] No change to the order creation flow.

### 4. Tests
- [x] Consumer is idempotent (same event twice → one row): `CustomerSyncIT` (order-bootstrap).
- [x] Outbox row and customer are committed or rolled back together: `CustomerOutboxIT` (customer-bootstrap).
- [ ] End to end: create customer → order creation succeeds for that customer. Not automated: it needs Kafka and the
  restaurant schema; `CustomerSyncIT` covers the order-service half up to the customer check. Manual steps in the README.

## Notes

- **customer-service layout**: split into the same hexagonal modules as the other services (`customer-domain`,
  `customer-application`, `adapters/customer-adapter-{rest,persistence,messaging}`, `customer-bootstrap`, `customer-bom`).
  REST: `POST /customers` (201), `PUT /customers/{id}` (204), `DELETE /customers/{id}` (204).
- **Ordering**: the events are keyed by the customer id, so the events of one customer stay on one partition and are
  consumed in order. The relay reads the STARTED rows oldest first (`created_at`).
- **Delete**: a hard delete on both sides. The `DELETED` event carries the customer's last values.
- **Upsert**: one `INSERT ... ON CONFLICT (id) DO UPDATE` statement, so two copies of an event handled at the same time
  cannot both try to insert (tested).
- **customer-service has no consumer**: its bootstrap only registers the producer-side Kafka properties
  (`KafkaConfigData`, `KafkaProducerConfigData`), not the whole `kafka-config-data` package.
- **Known limits, same as the other outboxes**: a `FAILED` row is never retried, so that change never reaches
  order-service; nothing checks event versions, so a replayed old event would overwrite a newer copy. Both are worth a
  follow-up if they become a problem.
- The order-service consumer group key was renamed `customer-group-id` → `customer-consumer-group-id`, like the other
  listeners.
