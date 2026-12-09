-- Debezium sends the customer events from outbox_event (ADR-0004): the polling relay, and its table, are gone.
-- A clean cut: the rows still waiting in customer_outbox are not sent.
DROP TABLE customer.customer_outbox;
DROP TYPE customer.outbox_status;
