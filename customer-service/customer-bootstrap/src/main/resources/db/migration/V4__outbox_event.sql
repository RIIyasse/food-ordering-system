-- The events Debezium sends to Kafka (ADR-0004, rule 1). It reads the inserts from the WAL, so an event is inserted and
-- deleted in the same transaction and the table stays empty. Not used yet: the relay still sends customer_outbox.
CREATE TABLE customer.outbox_event
(
    id uuid NOT NULL,
    aggregatetype character varying NOT NULL, -- the topic
    aggregateid character varying NOT NULL,   -- the Kafka key: the customer id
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
        GRANT USAGE ON SCHEMA customer TO debezium;
        GRANT SELECT ON customer.outbox_event TO debezium;
    END IF;
END
$$;
