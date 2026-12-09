-- ADR-0004, expand step (PLAN-0004 task 5): the saga state moves out of order_outbox, the messages go to outbox_event.
-- order_outbox stays, unchanged, for the relay and for the previous release, until phase 3 drops it.

-- The responses payment-service gave, one per saga and payment status (ADR-0004, rule 2). The unique index stops two
-- concurrent copies of one request, as order_outbox's did. The response is kept to answer a request delivered again.
-- Never updated: no outbox_status, attempts or processed_at.
CREATE TABLE payment.order_saga
(
    id uuid NOT NULL,
    saga_id uuid NOT NULL,
    type character varying NOT NULL,
    payment_status payment.payment_status NOT NULL,
    payload jsonb NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version integer NOT NULL,
    CONSTRAINT order_saga_pkey PRIMARY KEY (id)
);

CREATE UNIQUE INDEX payment_order_saga_type_saga_id_payment_status
    ON payment.order_saga
    (type, saga_id, payment_status);

-- The responses already given, whatever their outbox status: a request delivered again is answered from here. The
-- old unique index has outbox_status in it, so a saga can have two rows with one payment status: the oldest one wins.
INSERT INTO payment.order_saga (id, saga_id, type, payment_status, payload, created_at, version)
SELECT DISTINCT ON (type, saga_id, payment_status) id, saga_id, type, payment_status, payload, created_at, 0
FROM payment.order_outbox
ORDER BY type, saga_id, payment_status, created_at;

-- The events Debezium sends to Kafka (ADR-0004, rule 1): inserted and deleted in one transaction, so it stays empty.
CREATE TABLE payment.outbox_event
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
        GRANT USAGE ON SCHEMA payment TO debezium;
        GRANT SELECT ON payment.outbox_event TO debezium;
    END IF;
END
$$;
