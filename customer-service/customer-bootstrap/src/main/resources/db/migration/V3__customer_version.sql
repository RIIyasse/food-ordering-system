-- A version per customer (PLAN-0003 task 4): JPA's optimistic lock, and the version each customer event carries, so
-- order-service keeps the newest copy whatever order the events arrive in. Existing customers start at 0.
ALTER TABLE customer.customers ADD COLUMN version bigint NOT NULL DEFAULT 0;
