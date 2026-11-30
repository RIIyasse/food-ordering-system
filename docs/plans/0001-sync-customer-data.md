---
id: PLAN-0001
title: Implement customer data sync from customer-service to order-service
implements: ../adr/0001-sync-customer-data.md
status: todo
created: 2026-11-26
updated: 2026-11-26
---

# PLAN-0001: Implement customer data sync

Implements [ADR-0001](../adr/0001-sync-customer-data.md).

## Tasks

### 1. infrastructure (Kafka model)
- [ ] Add a `customer` Avro schema (`CustomerAvroModel`: id, username, firstName/lastName if needed, event type).
- [ ] Create the customer topic in the Kafka setup.

### 2. customer-service
- [ ] Customer creation use case (REST endpoint + domain + persistence).
- [ ] `outbox` table and entity, written in the same transaction as the customer.
- [ ] Outbox publisher (scheduled job) using the infrastructure `kafka-producer`, marks rows as sent.
- [ ] Publish update and delete events.

### 3. order-service
- [ ] Input port in `order-application` (e.g. `HandleCustomerEventUseCase`, see the naming rules in `docs/order-service-flows.md`).
- [ ] Output port `CustomerRepository.save(customer)` + upsert implementation in `order-adapter-persistence`.
- [ ] Kafka listener in `order-adapter-messaging` consuming the customer topic and calling the input port.
- [ ] No change to the order creation flow.

### 4. Tests
- [ ] Consumer is idempotent (same event twice → one row).
- [ ] Outbox row and customer are committed or rolled back together.
- [ ] End to end: create customer → order creation succeeds for that customer.

## Notes

Decisions or findings made while implementing go here.
