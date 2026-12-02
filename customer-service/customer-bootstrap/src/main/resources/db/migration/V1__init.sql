-- customer-service schema, version 1. Flyway runs this file once per database (see flyway_schema_history).
-- Never edit it once applied: add a V2__... file instead.

CREATE TABLE customer.customers
(
    id uuid NOT NULL,
    username character varying COLLATE pg_catalog."default" NOT NULL,
    first_name character varying COLLATE pg_catalog."default" NOT NULL,
    last_name character varying COLLATE pg_catalog."default" NOT NULL,
    CONSTRAINT customers_pkey PRIMARY KEY (id)
);

CREATE TYPE customer.outbox_status AS ENUM ('STARTED', 'COMPLETED', 'FAILED');

-- The customer events waiting to be sent to the customer topic, written in the transaction that changes the customer.
CREATE TABLE customer.customer_outbox
(
    id uuid NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE,
    payload jsonb NOT NULL,
    outbox_status customer.outbox_status NOT NULL,
    version integer NOT NULL,
    CONSTRAINT customer_outbox_pkey PRIMARY KEY (id)
);

-- The relay reads the STARTED rows oldest first.
CREATE INDEX "customer_outbox_status"
    ON customer.customer_outbox
    (outbox_status, created_at);
