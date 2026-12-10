# Outbox with change data capture (Debezium)

How the services publish their events with Debezium, and what it changed compared with the polling relays they used
before.
Decision: [ADR-0004](adr/0004-outbox-cdc-debezium.md). Work: [PLAN-0004](plans/0004-outbox-cdc-debezium.md).

> Status: **in use** by the four services. The polling relays, their tables and their settings are removed
> (PLAN-0004, done 2026-12-10; end-to-end check: `deploy/local/e2e-saga.sh`). Open: alerts and runbook (PLAN-0005), failover slots and GKE (PLAN-0003).

## Why an outbox

A service must change its data **and** send a message. A database transaction cannot include Kafka. So the service
writes the message to an outbox table in the same transaction as its data. If the transaction commits, the message
exists. If it rolls back, the message does not exist. A second component then sends the message to Kafka.

The two methods below differ only in this second component.

## The polling relay (before, removed)

```mermaid
sequenceDiagram
    participant S as service
    participant DB as PostgreSQL
    participant R as relay (every second, in each replica)
    participant K as Kafka

    S->>DB: data + outbox row STARTED (one transaction)
    loop every second
        R->>DB: SELECT ... STARTED FOR UPDATE SKIP LOCKED (50 rows)
        R->>K: send the rows
        K-->>R: acknowledgements (wait up to 5 s, locks held)
        R->>DB: COMPLETED, or attempts + 1 (FAILED after 10)
    end
    Note over DB: a cleaner deletes the COMPLETED rows at midnight
```

## How Debezium works

### 1. PostgreSQL records every change in the WAL

PostgreSQL writes each change to the **write-ahead log (WAL)** before it changes the table. The WAL keeps the changes
in commit order. A transaction that rolls back never appears as committed, so Debezium never sees it.

### 2. Debezium connects as a replication client

Debezium runs as a connector in **Kafka Connect** (run by Strimzi here). It connects to PostgreSQL the same way a
replica does:

- A **replication slot** (`outbox_slot`) keeps Debezium's position in the WAL. PostgreSQL keeps the WAL that
  Debezium has not confirmed yet.
- The **`pgoutput`** plugin decodes the WAL into row changes (logical decoding). It is built into PostgreSQL.
- A **publication** (`outbox_publication`) limits the changes to the `outbox_event` tables. Debezium never sees the
  other tables.

### 3. Debezium reads an event

1. A service inserts a row in `outbox_event` and deletes it, in the same transaction as its data, then commits.
2. PostgreSQL **pushes** the insert to Debezium through the slot. Nobody polls the table.
3. Debezium builds a change record: the operation (`c` = create), the row values and the WAL position (LSN).
4. The delete of the same transaction is dropped. The table stays empty, but the WAL kept the insert.

### 4. Debezium sends the event to Kafka

1. The **Outbox Event Router** turns the record into a Kafka message:
   - `aggregatetype` selects the topic (`payment-request`, `customer`, ...).
   - `aggregateid` (the saga id or the customer id) becomes the **key**, so the events of one saga stay in order on
     one partition.
   - `payload` becomes the **value**. It is already the Avro message, with its Schema Registry id: Debezium sends the
     bytes unchanged.
   - `type` and `traceparent` become **headers**.
2. Kafka Connect sends the message to Kafka.
3. Once Kafka has acknowledged it, Kafka Connect saves the WAL position (its offset).
4. Debezium confirms that position to PostgreSQL, which can then remove the old WAL.

If Debezium stops, it starts again from the last saved position. It can send some events a second time, so the
consumers must stay idempotent (they are: saga status lookups, customer `version`).

```mermaid
sequenceDiagram
    participant S as service (any replica)
    participant DB as PostgreSQL
    participant D as Debezium (Kafka Connect)
    participant K as Kafka

    S->>DB: one transaction: saga state, INSERT and DELETE outbox_event, COMMIT
    DB-->>D: insert, through the replication slot (pgoutput)
    D->>D: Outbox Event Router: topic, key, value, headers
    D->>K: send
    K-->>D: acknowledged
    D->>DB: confirm the WAL position (the slot moves forward)
```

### What changed in the services

| Before | After |
|---|---|
| `payment_outbox` = saga state **and** message, updated in place | `payment_saga` = saga state; `outbox_event` = messages, insert only |
| JSON payload, converted to Avro by the relay | Avro bytes, serialized when the event is written |
| Relays, cleaners, `attempts`, `outbox-relay.*` settings | One shared `OutboxEventWriter` |
| `FAILED` rows show that delivery stopped | The connector status and the slot lag show it |

The outbox row can no longer be the saga state, because Debezium publishes every insert: a saga status change must
not send a message by itself. When the restaurant rejects an order, the saga writes a **new** refund event; it no
longer puts the old row back to `STARTED`.

## Two deployment scenarios

### Several replicas, one database

```
replica 1 ─┐
replica 2 ─┼─► one database ─► outbox_event ─► WAL ─► 1 connector ─► Kafka
replica 3 ─┘
```

- One connector, one slot, one publication.
- Debezium reads the WAL, not the replicas: each insert is sent once, whatever replica wrote it.
- Exact commit order across all replicas.
- With polling, every replica polls the same table: `SKIP LOCKED` is needed, there is lock contention, and the database
  gets one query per replica each second.

Debezium is clearly better here.

### One database per service

```
order replicas      ─► order DB      ─► connector order      ─┐
payment replicas    ─► payment DB    ─► connector payment    ─┼─► Kafka
restaurant replicas ─► restaurant DB ─► connector restaurant ─┘
```

- One connector, slot and publication per database, with unique names. One Kafka Connect cluster runs them all.
- Order is exact inside each database. There is no global order, and none is needed: one saga lives in one database
  and keeps its key.
- Each slot is watched on its own. A stopped connector fills only its own database's disk.

This is the common production layout: scenario 1 inside each service (its replicas share its database), scenario 2
between services (database per service). This project is in scenario 1 today (one shared instance, ADR-0003 rule 5),
and moves to scenario 2 when the databases are split.

## Pros and cons

| Subject | Polling relay | Debezium |
|---|---|---|
| Delay | Up to 1 s (median 0.5 s) | About 50 ms (`poll.interval.ms: 50`) |
| Database load at rest | One query per relay per replica each second | None (the WAL is streamed) |
| Locks | Row locks and a connection held while waiting for Kafka | None |
| Several replicas | Needs `SKIP LOCKED` | Nothing to do |
| Order | Order of the query | Exact commit order |
| Kafka down for a long time | `FAILED` after 10 attempts, repaired by hand | Retries until Kafka is back |
| Cleanup | Cleaner at midnight | None (insert + delete) |
| Code in the services | Relays, cleaners, attempts, tests in each service | One writer, configuration in the platform |
| Components to run | None more | Kafka Connect (0.5 to 1 GiB) |
| Database settings | None | `wal_level: logical`, replication user, publication, slot |
| Risk on the database | None | A stopped connector keeps the WAL: the disk can fill |
| Database failover | Nothing to do | The slot must be synced to the new primary |
| Tests | Call the scheduler | PostgreSQL + Kafka + Kafka Connect in Testcontainers |
| Where to look when it stops | `FAILED` rows in the service's table | Connector status, slot lag |

**Advantages of Debezium**
- Faster, and no load on the database at rest.
- Simpler services: no relay code.
- Exact order and no message given up.
- Safe with any number of replicas.

**Disadvantages of Debezium**
- More infrastructure to run and to pay for.
- The WAL can fill the disk if the connector stops: `max_slot_wal_keep_size` and an alert are mandatory.
- The slot needs configuration to survive a failover.
- Harder tests.
- The saga state must move out of the outbox tables in three services.

**When to keep polling:** a small cluster where cost matters most, low volume, and a delay of one second is fine.
**When to use Debezium:** several replicas, more volume, low delay needed, or several services that each repeat the
relay code.

## Operating it

- **Connector state:** `kubectl -n food-ordering get kafkaconnector outbox-connector`. A failed task restarts with
  the annotation `strimzi.io/restart-task`.
- **Slot lag:** run this in the database. A growing value means Debezium is not confirming.
  ```sql
  SELECT slot_name, active, wal_status,
         pg_size_pretty(pg_wal_lsn_diff(pg_current_wal_lsn(), confirmed_flush_lsn)) AS lag
  FROM pg_replication_slots;
  ```
- **`wal_status = lost`:** the slot passed `max_slot_wal_keep_size`. The events in the lost WAL were not sent.
  Recreate the slot, then replay these events from the services' data (runbook: PLAN-0005, task 5).
