-- Counts the sends of each outbox row (PLAN-0003 task 4). A send Kafka does not confirm leaves the row STARTED for the
-- next run and adds one attempt; after outbox-relay.max-attempts the row is FAILED and the relay stops sending it.
-- The default keeps the previous release working during a rolling update: its inserts get 0.

ALTER TABLE "order".payment_outbox ADD COLUMN attempts integer NOT NULL DEFAULT 0;

ALTER TABLE "order".restaurant_approval_outbox ADD COLUMN attempts integer NOT NULL DEFAULT 0;
