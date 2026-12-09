---
id: PLAN-0004
title: Publish the outbox events with Debezium, service by service, then remove the polling relays
implements: ../adr/0004-outbox-cdc-debezium.md
status: in-progress
created: 2026-12-06
updated: 2026-12-09
---

# PLAN-0004: Publish the outbox events with Debezium, then remove the polling relays

Implements [ADR-0004](../adr/0004-outbox-cdc-debezium.md). How it works: [docs/outbox-cdc.md](../outbox-cdc.md).

Order: phase 0, phase 1 (customer-service, the pilot), phase 2 (order, payment, restaurant), phase 3. Each service
moves on its own. Its relay stays until Debezium sends its events, so nothing is ever without a sender.

## Tasks

### Phase 0: platform (kind)

#### 1. PostgreSQL ready for logical decoding
- [x] `deploy/local/postgresql/cluster.yaml`: `postgresql.parameters`: `wal_level: logical` (set explicitly),
      `max_slot_wal_keep_size: 512MB` (below the 1Gi volume), `max_replication_slots` and `max_wal_senders` big
      enough for one slot per database plus CloudNativePG's own.
- [x] A `debezium` role in `managed.roles` (`login: true`, `replication: true`), password from a `db-debezium` Secret
      created by `create-secrets.sh`.
- [x] Grants: `USAGE` on the schema and `SELECT` on `outbox_event` only, given by the Flyway migration that creates the
      table (its owner). customer-service: `V4__outbox_event.sql`; the three others: task 5.
- [x] A CloudNativePG `Publication` `outbox_publication` that lists the `outbox_event` tables (customer's for now). Debezium does not create
      it (`publication.autocreate.mode: disabled`), because the `debezium` user does not own the tables.

#### 2. Kafka Connect with Debezium
- [x] Image: Strimzi's Kafka image plus the Debezium PostgreSQL connector plugin (pinned version), built by
      `deploy/local/up.sh` and loaded with `kind load` (Strimzi's `build` needs a registry, kind has none).
- [x] `deploy/local/kafka/connect.yaml`: one `KafkaConnect` replica, `use-connector-resources: true`, small heap
      (`-Xmx384m`), internal topics with replication factor 1.
- [x] `deploy/local/kafka/connector-outbox.yaml`: one `KafkaConnector` (PostgreSQL connector, `plugin.name: pgoutput`,
      `slot.name: outbox_slot`, `publication.name: outbox_publication`, `table.include.list` of the `outbox_event`
      tables, `heartbeat.interval.ms: 10000`, `snapshot.mode: no_data`).
- [x] Outbox Event Router: `table.field.event.key: aggregateid`, `route.by.field: aggregatetype`,
      `route.topic.replacement: ${routedByValue}`, `table.fields.additional.placement:
      type:header:eventType,traceparent:header:traceparent`, value converter `io.debezium.converters.BinaryDataConverter`,
      key converter `StringConverter` (the keys stay the saga or customer id as a string).
- [x] Check that the delete of the same transaction produces no message (the Event Router drops it) and no tombstone.
- [x] README "Run on kind": Connect pod, connector status (`kubectl get kafkaconnector`), memory added.

### Phase 1: customer-service (pilot)

#### 3. Write the event to `outbox_event`
- [x] (done with task 1) `V4__outbox_event.sql`: table `customer.outbox_event` (rule 1 of the ADR), grant `SELECT` to `debezium`.
- [x] A shared writer in `infrastructure/outbox`: `OutboxEventWriter.write(aggregateType, aggregateId, type, record)`
      serializes the Avro record with `KafkaAvroSerializer` (topic = `aggregateType`, so the subject is unchanged),
      inserts it and deletes it, inside the caller's transaction (`MANDATORY` propagation).
- [x] Register the schemas at startup (one registration per schema, declared as an `OutboxEventSchema` bean) so that a
      write never waits for a first registration. The writer's serializer has `auto.register.schemas: false`.
- [x] Feature flag `outbox.publisher: relay | cdc-drain | cdc` (default `relay`). With `cdc`, the use case writes to
      `outbox_event` and the relay and cleaner beans are not created. `cdc-drain`: see the notes.

#### 4. Switch and check
- [x] Integration test with Testcontainers (PostgreSQL with `wal_level=logical`, Kafka, Schema Registry, Debezium
      Connect): a customer change reaches the `customer` topic with the same key, Avro schema id and payload as with
      the relay, and order-service's consumer accepts it
      (`CustomerCdcDeliveryIT`, `CustomerEventDeliveryIT`).
- [x] Test: Connect restarted during a burst. Every event arrives at least once and in commit order for each key.
- [x] Switch the local overlay to `cdc`, run `up.sh`, create and update a customer, check order-service's table.
- [x] Measure: delay commit → topic, database queries per second at rest, before and after.

### Phase 2: order, payment, restaurant (saga state out of the outbox tables)

Expand and contract, because the migrations must work with the previous release:

#### 5. Expand
- [ ] order-service `V4__saga_state_and_outbox_event.sql`: `order.outbox_event` with its grants to `debezium`; new tables `payment_saga`
      and `restaurant_approval_saga` with the saga columns (`id`, `saga_id`, `type`, `saga_status`, `order_status`,
      `version`, `created_at`); copy the open sagas. Same for payment-service (`payment_status`) and
      restaurant-service (`approval_status`).
      Payment-service and restaurant-service done: `V3__order_saga_and_outbox_event.sql`, tables
      `payment.order_saga` and `restaurant.order_saga` (see the notes).
- [ ] The saga steps and the request handlers write the saga state to the new tables and the message to
      `outbox_event` (via `OutboxEventWriter`) when the flag is `cdc`. Payment-service and restaurant-service done
      (`OrderSagaOutbox`). A compensation writes a new refund event; it no
      longer rewrites the payload of an existing row.
- [ ] The idempotency checks read the saga tables (`saga_status`, `payment_status`, `approval_status`), not
      `outbox_status`. Payment-service and restaurant-service done.
- [ ] Add the three `outbox_event` tables to the publication and to `table.include.list`. Payment-service's and restaurant-service's added.

#### 6. Tests
- [ ] `OrderSagaTest` and the saga steps' tests on the new tables.
- [ ] One end-to-end test per saga scenario of docs/saga.md (paid and approved, payment failed, restaurant rejected and
      refunded) through Debezium.
- [ ] `OrderSagaConcurrencyTest`: the same response twice still changes the saga once.

#### 7. Switch
- [ ] Flag `cdc` in the local overlay for the three services, then on GKE.
- [ ] Wait until no relay has a `STARTED` row left, then remove the old relay path.

### Phase 3: contract and documentation

#### 8. Remove the relays
- [ ] Remove the relays, cleaners, `OutboxSends`, `nextAttempt`, `OutboxRelayProperties`, the `outbox-scheduler-*`
      settings, the `outbox.publisher` flag, and `TwoRelays` with its tests.
- [ ] Migrations that drop `outbox_status`, `attempts`, `processed_at`, the `outbox_status` types and the old tables.
- [ ] README: remove `OUTBOX_RELAY_*` from "Configuration"; describe the connector.

#### 9. Operations
- [ ] Alerts: connector or task not `RUNNING`; slot lag (`pg_wal_lsn_diff(pg_current_wal_lsn(),
      confirmed_flush_lsn)`) above a threshold; slot `wal_status` = `lost`.
- [ ] Runbook in docs/outbox-cdc.md: restart a failed task; recreate a lost slot; replay events.
- [ ] Failover: enable failover slots (`slot.failover: true` in Debezium, CloudNativePG replica slot sync) before the
      production database has more than one instance.
- [ ] `overlays/gcp`: Connect and connector like local; measure the added cost.
- [ ] Update docs/saga.md (tables, "Kafka is down after the commit") and ADR index status.

## Notes

Decisions or findings made while implementing go here.

- After the database split (ADR-0003, later evolution), each service database gets its own connector, slot and
  publication (`<service>_outbox_slot`, `<service>_outbox_publication`). Until then, one `outbox_slot` and one
  `outbox_publication` cover the shared database.
- Task 1: `customer.outbox_event` was created in phase 0 instead of phase 1, because the grants, the publication and the
  connector checks of task 2 need a real table. Nothing writes to it yet.
- Task 1: the migrations grant only if the `debezium` role exists (docker-compose and the tests do not have it).
  `cluster.yaml` therefore creates the role when the database is created, before any migration can run.
- Task 1: the publication publishes inserts only (`publish: insert`), so the delete of the same transaction never
  reaches Debezium. On a new cluster it stays unapplied until customer-service's Flyway has created the table; the
  operator then applies it by itself (20 s in the check on kind).
- Task 1, open: `max_slot_wal_keep_size` is enforced at checkpoints, and `max_wal_size` is still PostgreSQL's 1GB, as
  large as the volume. Lower `max_wal_size` or enlarge the volume before GKE, where the volume size is a real limit
  (kind does not enforce it).
- Task 2: `up.sh` applies the connector last, after the publication is applied: a slot created before its publication
  cannot decode the WAL written in between. That is why `connector-outbox.yaml` is not in `kustomization.yaml`.
- Task 2: the Connect image must use the Kafka version the operator runs by default (4.3.2 for Strimzi 1.3.1).
- Task 2: the heartbeats are not bytes, so `BinaryDataConverter` needs a delegate converter (JSON) for them.
  `extended.headers.enabled: false` removes the `__debezium.context.*` headers: an event has `id`, `eventType` and
  `traceparent` only.
- Task 2, checked on kind with a scratch topic: key and bytes unchanged, no message for the delete or for a rolled-back
  transaction; Connect killed during 300 inserts: the 300 events arrived, in order. Connect used about 565 MiB.
- Task 3: `cdc` alone would leave the `STARTED` rows of the old table without a sender. `cdc-drain` is the step between:
  the new events go to `outbox_event`, and the relay still sends the old rows. On a database that already has events,
  switch `relay` → `cdc-drain` → `cdc` once no row is `STARTED`. Two events of one customer can then reach the topic out of order
  for a moment: order-service keeps the newest `version`. An unknown value stops the service at startup.
- Task 3: `auto.register.schemas` is `false` in every profile, not only `k8s`: the startup registers the declared schemas
  everywhere, so an undeclared one fails in development too. With `cdc`, the service does not start without the Schema
  Registry. The relays' producer is unchanged.
- Task 3: Confluent 8.4's default subject strategy (`AssociatedNameStrategy`) asks the Schema Registry at the first write.
  The writer uses `TopicNameStrategy`: same subject (`<topic>-value`), no request inside the transaction.
- Task 4: two tests instead of one, because two services cannot share a classpath. `CustomerCdcDeliveryIT` compares the
  bytes Debezium and the relay send (identical); order-service's `CustomerEventDeliveryIT` gives its Kafka listener such
  messages. Both services together: checked on kind. `OutboxCdcPlatform` (`common-test`) is ready for phase 2.
- Task 4, measured on kind (40 customers, one replica, warm JVM; delay from the HTTP response to the broker's append):

  | | relay | Debezium, default poll | Debezium, `poll.interval.ms: 50` |
  |---|---|---|---|
  | Delay, median / p95 | 523 / 944 ms | 379 / 660 ms | 50 / 90 ms |
  | Scans of `customer_outbox` per second at rest | 1 | 0 | 0 |
  | Transactions per second at rest, whole database | 9.1 | 7.0 | 7.3 |

  Debezium's default `poll.interval.ms` (500) was most of its delay: the connector now sets 50. The transactions left are
  mostly the three other services' relays.
- Task 4: `relay` → `cdc-drain` → `cdc` checked on kind with 5 rows waiting: all 10 customers created around the switch
  reached order-service.
- Task 4, open: an event written before the slot exists is never sent (`snapshot.mode: no_data`). On a new cluster,
  `up.sh` starts the connector after the services: create no customer before it prints "Ready". On GKE, deploy with
  `relay` first, and switch once the connector is `READY`.
- Task 5, payment-service: the saga table is `order_saga` (rule 2's renaming: `order_outbox` → `order_saga`). It keeps
  the response (`payload jsonb`): a request delivered again is answered with it, as before, by writing a new event. Its
  unique index `(type, saga_id, payment_status)` stops two concurrent copies, as `order_outbox`'s did. `V3` copies the
  responses already in `order_outbox`, the oldest per saga and status.
- Task 5, payment-service: the use case talks to a `PaymentResponseOutbox`. `OrderOutbox` (relay) and `OrderSagaOutbox`
  (`cdc`, `cdc-drain`) both look for an earlier answer in both tables. With `cdc`, a row of `order_outbox` counts in
  any outbox status: a `STARTED` row written by the previous release, or by an instance still on `relay` while the
  flag changes, is an answer the relay has not sent yet, and `order_saga` does not have it. Missing it would pay twice.
  With `relay`, the check of `order_outbox` is unchanged (`COMPLETED` only), plus `order_saga`.
- Task 5, payment-service, for phase 3: `order_outbox` rows written after `V3` are not in `order_saga`. The migration
  that drops `order_outbox` copies them first.
- Task 5, restaurant-service: the same as payment-service, with one response per saga (one approval step): the lookups
  and the unique index of `restaurant.order_saga` are `(type, saga_id)`, without `approval_status`. `V3` copies the
  oldest `order_outbox` row of each saga.
- Task 5, payment-service and restaurant-service, open: not yet checked on kind. A cluster that already runs must apply the new
  `outbox_publication` table and the new `table.include.list` without recreating the slot; check that CloudNativePG
  alters the publication in place.
- For task 6: `OrderSagaConcurrencyTest`, "an approval response handled twice", can fail on a loaded machine. The step reads
  the payment row after the point where the test holds both transactions, so the loser can get an `OrderDomainException`
  instead of the optimistic lock failure. The order is still approved once.
