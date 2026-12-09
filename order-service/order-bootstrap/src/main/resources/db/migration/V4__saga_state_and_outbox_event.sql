-- ADR-0004: the saga state moves out of the outbox tables into payment_saga and restaurant_approval_saga, and the
-- requests go to outbox_event, which Debezium sends. The polling relays, and their tables, are gone.
-- A clean cut: the sagas still open in payment_outbox and restaurant_approval_outbox are not copied, and the requests
-- still waiting there are not sent.

-- One row per saga, updated as the saga moves (ADR-0004, rule 2). No outbox_status, attempts, processed_at or payload:
-- the messages are in outbox_event. The unique index stops two concurrent copies of one step; the version, an update
-- made from a stale copy.
CREATE TABLE "order".payment_saga
(
    id uuid NOT NULL,
    saga_id uuid NOT NULL,
    type character varying NOT NULL,
    saga_status "order".saga_status NOT NULL,
    order_status "order".order_status NOT NULL,
    version integer NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT payment_saga_pkey PRIMARY KEY (id)
);

CREATE UNIQUE INDEX payment_saga_type_saga_id ON "order".payment_saga (type, saga_id);

CREATE TABLE "order".restaurant_approval_saga
(
    id uuid NOT NULL,
    saga_id uuid NOT NULL,
    type character varying NOT NULL,
    saga_status "order".saga_status NOT NULL,
    order_status "order".order_status NOT NULL,
    version integer NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT restaurant_approval_saga_pkey PRIMARY KEY (id)
);

CREATE UNIQUE INDEX restaurant_approval_saga_type_saga_id ON "order".restaurant_approval_saga (type, saga_id);

-- The events Debezium sends to Kafka (ADR-0004, rule 1): inserted and deleted in one transaction, so it stays empty.
CREATE TABLE "order".outbox_event
(
    id uuid NOT NULL,
    aggregatetype character varying NOT NULL, -- the topic
    aggregateid character varying NOT NULL,   -- the Kafka key: the saga id
    type character varying NOT NULL,
    payload bytea NOT NULL,                   -- the final Avro message, schema id included
    traceparent character varying,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT outbox_event_pkey PRIMARY KEY (id)
);

-- The platform creates the debezium user (deploy/local/postgresql/cluster.yaml). It does not exist in docker-compose and
-- in the tests, which have no Debezium: nothing to grant there.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_catalog.pg_roles WHERE rolname = 'debezium') THEN
        GRANT USAGE ON SCHEMA "order" TO debezium;
        GRANT SELECT ON "order".outbox_event TO debezium;
    END IF;
END
$$;

DROP TABLE "order".payment_outbox;
DROP TABLE "order".restaurant_approval_outbox;
DROP TYPE "order".outbox_status;
