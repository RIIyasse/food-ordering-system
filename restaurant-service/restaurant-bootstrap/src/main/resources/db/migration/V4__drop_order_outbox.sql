-- Debezium sends the approval responses from outbox_event and order_saga keeps them (ADR-0004): the polling relay,
-- and its table, are gone. A clean cut: the rows still waiting in order_outbox are not sent.
DROP TABLE restaurant.order_outbox;
DROP TYPE restaurant.outbox_status;
