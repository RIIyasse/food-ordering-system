---
id: ADR-0004
title: Publish the outbox events with change data capture (Debezium) instead of polling relays
status: accepted
services: [customer-service, order-service, payment-service, restaurant-service]
plan: ../plans/0004-outbox-cdc-debezium.md
created: 2026-12-06
updated: 2026-12-10
supersedes: —
superseded-by: —
---

# ADR-0004: Publish the outbox events with change data capture (Debezium) instead of polling relays

## Context

Each service writes its messages to an outbox table in the same transaction as its data. Polling relays then send them
to Kafka (`customer_outbox`, `order."payment_outbox"`, `order."restaurant_approval_outbox"`, `payment.order_outbox`,
`restaurant.order_outbox`). How it works today (PLAN-0003, task 4):

- Every second, each relay of each replica claims up to 50 `STARTED` rows (`FOR UPDATE SKIP LOCKED`), sends them,
  waits up to 5 s for Kafka's acknowledgements, and records `COMPLETED`, or another attempt.
- While it waits, the run holds the row locks and one database connection.
- After 10 failed attempts a row is `FAILED` and is never sent again. Someone must look at it.
- The payloads are JSON (`jsonb`). The Kafka publishers turn them into Avro only when they send them.
- Cleaners delete the sent rows at midnight.
- The relays, cleaners, attempts and their tests are repeated in the four services (9 relay and cleaner classes).

**The outbox rows are also saga state.** order-service finds a saga by its `payment_outbox` /
`restaurant_approval_outbox` row in the `saga_status` it expects. This makes the steps idempotent. A row is updated in
place as the saga moves: when the restaurant rejects an order, the payment row gets the refund payload and goes back
to `STARTED` (docs/saga.md). payment-service and restaurant-service use the status columns of their outbox table the
same way (`payment_status`, `approval_status` in the unique indexes).

Constraints:

- The consumers already accept the same message twice (saga status lookups, customer `version`).
- The topics carry Avro records registered in the Confluent Schema Registry. The consumers must not change.
- The local cluster runs Strimzi and CloudNativePG (ADR-0003). The first GKE deployment must stay cheap.
- Today the four services share one PostgreSQL instance (ADR-0003, rule 5). Later each service gets its own database.
- No real users yet, and the data can be recreated: the switch is a clean cut, not a rolling update. The relays, their
  tables and their code are removed in the change that moves to Debezium; no release runs both, and the migrations
  do not have to work with the previous release's code. (Changed on 2026-12-09: the first plan kept both behind a
  feature flag, which was too much code for this project. See PLAN-0004, notes.)

## Decision

Replace the polling relays with **Debezium's PostgreSQL connector**, run by **Strimzi Kafka Connect**. Debezium reads
the inserts of one **append-only `outbox_event` table per service** from the write-ahead log (WAL), and its
**Outbox Event Router** sends each one to its topic. The saga state stays in the services' own tables, which are no
longer outbox tables.

### Diagram

```mermaid
flowchart LR
    subgraph svc[order-service, N replicas]
        S[saga step]
    end
    subgraph db[PostgreSQL]
        ST[payment_saga /<br/>restaurant_approval_saga<br/>saga state, updated]
        OE[outbox_event<br/>insert + delete]
        WAL[[WAL]]
    end
    subgraph connect[Strimzi Kafka Connect]
        DBZ[Debezium<br/>PostgreSQL connector]
        ER[Outbox Event Router]
    end
    K[[Kafka topics<br/>payment-request,<br/>restaurant-approval-request]]

    S -- one transaction --> ST
    S -- one transaction --> OE
    OE --> WAL
    WAL -- replication slot<br/>pgoutput --> DBZ
    DBZ --> ER --> K
```

Rules that come with this decision:

1. **The outbox table only receives inserts.** Columns: `id`, `aggregatetype` (selects the topic), `aggregateid` (the
   Kafka key: the saga id, or the customer id), `type`, `payload bytea`, `traceparent`, `created_at`. A service inserts
   the event and deletes it in the same transaction. The WAL keeps the insert, so the table stays empty: no cleaner.
2. **Saga state lives in its own tables**: `payment_outbox` and `restaurant_approval_outbox` become `payment_saga` and
   `restaurant_approval_saga`, without `outbox_status`, `attempts` and `processed_at`. The same applies to
   payment-service and restaurant-service. A change of the saga state writes a **new** event. It never makes an
   existing event "pending" again.
3. **The payload is the final Avro message**: the service serializes it with the Confluent Avro serializer (schema id
   included) when it writes the event. Debezium sends the bytes unchanged (`BinaryDataConverter`). The topics and the
   consumers do not change.
4. **One connector per database**, with its own replication slot and publication, which lists only the `outbox_event`
   tables. While the four services share one database, one connector reads the four `outbox_event` tables. After the
   database split, there is one connector per service database.
5. **The database is configured for it**: `wal_level: logical`, a `debezium` user with the `REPLICATION` attribute
   and `SELECT` on the outbox tables only, a publication declared on the platform side (CloudNativePG `Publication`),
   `max_slot_wal_keep_size` to protect the disk, and a heartbeat so that a quiet outbox does not hold the WAL.
6. **At least once, as before**: Debezium can send an event again after a restart. The consumers stay idempotent.
7. **The connectors are watched**: an alert on the connector state (`KafkaConnector` status) and on the slot lag
   (`pg_replication_slots`). These replace the `FAILED` rows as the signal that delivery has stopped.

## Options considered

| Option | Verdict | Reason |
|---|---|---|
| **Debezium PostgreSQL connector on Strimzi Kafka Connect + Outbox Event Router** | **Chosen** | No relay in the services; commit order; no locks; safe with any number of replicas; Strimzi is already in the cluster. |
| Keep the polling relays (today) | Rejected as the target; **kept until the migration ends** | Works and is tested, but duplicated in every service, polls every second, holds locks while it waits for Kafka, and gives up after 10 attempts. |
| Polling relay woken by `LISTEN/NOTIFY` | Rejected | Lowers the delay, but keeps the relay code, the locks, the attempts and the cleaners. |
| Debezium Server (standalone, no Kafka Connect) | Rejected (for now) | One less component to learn, but Strimzi already runs Kafka Connect as a Kubernetes resource (`KafkaConnector`). Worth it only without Strimzi (managed Kafka in production). |
| `pg_logical_emit_message` instead of an outbox table | Rejected (for now) | No table at all, but the Event Router does not route these messages; a custom transform is needed. |
| Debezium converts the JSON payload (`table.expand.json.payload` + AvroConverter) | Rejected | Debezium generates its own Avro schemas, which differ from `PaymentRequestAvroModel` and the other models: the consumers break. |
| Keep the outbox tables as they are and capture their updates | Rejected | Each change of the saga state would publish a message. Saga state and messages must be separate. |

## Consequences

**Positive**
- The services lose their relays, cleaners, `attempts` columns and `outbox-relay.*` settings. Writing an event is one
  insert.
- Messages leave about 50 ms after the commit (measured, PLAN-0004 task 4), in commit order, without polling
  queries or row locks.
- Any number of replicas: Debezium reads the WAL once, whatever instance wrote the row.
- Delivery does not stop after 10 attempts: Debezium retries until Kafka accepts the event.
- The `traceparent` travels as a Kafka header, as ADR-0002 planned for tracing.
- The saga state is no longer mixed with the messages, which makes `docs/saga.md` simpler.

**Negative / accepted trade-offs**
- One more component to run: Kafka Connect, about 0.5 to 1 GiB of memory, which adds cost on GKE (ADR-0003 amendment).
- A stopped connector keeps the WAL on the database disk. `max_slot_wal_keep_size` limits it, but then the slot is
  lost and the events in the lost WAL must be replayed by hand.
- With failover, the logical slot must exist on the new primary (PostgreSQL 17+ failover slots, CloudNativePG
  configuration). Until it is configured, a failover loses the slot.
- The services serialize Avro inside the database transaction: the Schema Registry must answer at write time. The
  serializer caches the schema ids, and the schemas are registered at startup.
- Integration tests need PostgreSQL, Kafka and Kafka Connect with Debezium (Testcontainers), instead of calling a
  scheduler.
- A problem is visible in the connector status and metrics, not in a row status of the service's table.
- Large migration: three services store saga state in their outbox tables.

## Possible later evolution

- Debezium Server, or the managed Kafka's own connectors, if production moves away from Strimzi.
- An incremental snapshot (Debezium signal table) to replay the events of a time range after an incident.
- Expose the connector and slot metrics to the monitoring stack of PLAN-0003, phase 4.
