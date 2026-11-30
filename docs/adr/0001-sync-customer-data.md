---
id: ADR-0001
title: Replicate customer data from customer-service to order-service through Kafka events
status: proposed
services: [customer-service, order-service]
plan: ../plans/0001-sync-customer-data.md
created: 2026-11-26
updated: 2026-11-26
supersedes: —
superseded-by: —
---

# ADR-0001: Replicate customer data from customer-service to order-service through Kafka events

## Context

`customer-service` owns the customer data in its own database. When an order is created, `order-service` must check
that the customer exists (`CreateOrderTransaction.checkCustomer(customerId)`, formerly `OrderCreateHelper`). order-service already has its own
`customer` table for that check, but nothing keeps it in sync with customer-service.

Constraints the solution must satisfy:

- Order creation must keep working when customer-service is down.
- The customer check must be fast: it runs on every `POST /orders`.
- Each service owns its data: no service reads or writes another service's database.

## Decision

order-service keeps validating the customer against its **local** `customer` table. customer-service publishes
customer events to Kafka, and order-service consumes them to keep that table up to date
(event-carried state transfer / local read model).

### Diagram

```mermaid
sequenceDiagram
    autonumber
    actor U as Client
    participant CS as customer-service
    participant CDB as customer DB<br/>(customer + outbox)
    participant K as Kafka<br/>(customer topic)
    participant OS as order-service
    participant ODB as order DB<br/>(local customer table)

    rect rgba(127, 127, 127, 0.1)
    Note over U,ODB: Customer sync (asynchronous)
    U->>CS: create customer
    CS->>CDB: save customer + outbox row (same transaction)
    CS-->>U: 201 Created
    CS->>CDB: outbox publisher reads pending rows
    CS->>K: publish CustomerCreated
    CS->>CDB: mark outbox row as sent
    K->>OS: customer listener receives event
    OS->>ODB: upsert customer (id, username, ...)
    end

    rect rgba(127, 127, 127, 0.1)
    Note over U,ODB: Order creation (unchanged, no call to customer-service)
    U->>OS: POST /orders
    OS->>ODB: checkCustomer(customerId)
    alt customer found
        OS-->>U: 200 order created
    else not replicated yet
        OS-->>U: 4xx customer not found (client can retry)
    end
    end
```

Rules that come with this decision:

1. **Replicate only what order-service needs**: `id`, plus maybe `username` / status (active, blocked).
   The local table is a read-only projection: customer-service stays the owner and only the listener writes to it.
2. **Reliable publishing (Outbox pattern)**: customer-service writes the event to an `outbox` table in the same
   transaction as the customer; a scheduler (or Debezium CDC) publishes it to Kafka. Never "save then send".
3. **Idempotent consumer**: Kafka delivers at least once, so the listener upserts on `customer.id`.
4. **Full lifecycle**: `CustomerCreated`, `CustomerUpdated` and `CustomerDeleted` (or deactivated) are all published.

## Options considered

| Option | Verdict | Reason |
|---|---|---|
| Read customer-service's database directly | Rejected | Shared schema couples both services; customer-service can't evolve its tables; single point of failure. |
| Synchronous call (REST/gRPC) to customer-service | Rejected (for now) | Order creation would fail when customer-service is down (temporal coupling), adds latency, needs timeouts/retries/circuit breaker. |
| Local table without sync | Rejected | Data is never updated. |
| **Replicate via events** | **Chosen** | Satisfies all constraints above. |

## Consequences

**Positive**
- Order creation does not depend on customer-service availability.
- The customer check is a local database read.
- Data ownership stays clear: customer-service is the single source of truth.

**Negative / accepted trade-offs**
- **Eventual consistency**: an order placed milliseconds after signup may not find the customer yet. The order is
  rejected with a clear "customer not found" error and the client can retry.
- Customer data is duplicated (only the minimal fields).
- customer-service must maintain an outbox table and its publisher.
- A new Kafka topic and Avro schema to maintain and evolve compatibly.

## Possible later evolution

- Hybrid: if the customer is missing locally, fall back to a synchronous call to customer-service
  (with a Resilience4j circuit breaker) before rejecting the order. This would be a new ADR superseding or amending
  this one.
