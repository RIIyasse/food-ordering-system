-- Demo rows for the dev profile and the local cluster, never in production (classpath:db/seed-data is only
-- added to spring.flyway.locations by application-dev.yml).
-- Repeatable migration: Flyway runs it again only when this file changes; ON CONFLICT keeps the rows already there.
-- The customer ids are the same in customer-, order- and payment-service.

INSERT INTO customer.customers(id, username, first_name, last_name)
VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb41', 'user_1', 'First', 'User')
    ON CONFLICT (id) DO NOTHING;

INSERT INTO customer.customers(id, username, first_name, last_name)
VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb42', 'user_2', 'Second', 'User')
    ON CONFLICT (id) DO NOTHING;
