-- ADR-0004, expand step (PLAN-0004 task 5): the saga state moves out of order_outbox, the messages go to outbox_event.
-- order_outbox stays, unchanged, for the relay and for the previous release, until phase 3 drops it.

-- The approval responses restaurant-service gave: one per saga, which has one approval step (ADR-0004, rule 2). The
-- unique index stops two concurrent copies of one request, as order_outbox's did. The response is kept to answer a
-- request delivered again. Never updated: no outbox_status, attempts or processed_at.
CREATE TABLE restaurant.order_saga
(
    id uuid NOT NULL,
    saga_id uuid NOT NULL,
    type character varying NOT NULL,
    approval_status restaurant.approval_status NOT NULL,
    payload jsonb NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version integer NOT NULL,
    CONSTRAINT order_saga_pkey PRIMARY KEY (id)
);

CREATE UNIQUE INDEX restaurant_order_saga_type_saga_id
    ON restaurant.order_saga
    (type, saga_id);

-- The responses already given, whatever their outbox status: a request delivered again is answered from here. The
-- old unique index has approval_status and outbox_status in it, so a saga can have several rows: the oldest one wins.
INSERT INTO restaurant.order_saga (id, saga_id, type, approval_status, payload, created_at, version)
SELECT DISTINCT ON (type, saga_id) id, saga_id, type, approval_status, payload, created_at, 0
FROM restaurant.order_outbox
ORDER BY type, saga_id, created_at;

-- The events Debezium sends to Kafka (ADR-0004, rule 1): inserted and deleted in one transaction, so it stays empty.
CREATE TABLE restaurant.outbox_event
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
        GRANT USAGE ON SCHEMA restaurant TO debezium;
        GRANT SELECT ON restaurant.outbox_event TO debezium;
    END IF;
END
$$;
