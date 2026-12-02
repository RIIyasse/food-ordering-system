-- Demo rows for the dev profile and the local cluster, never in production (classpath:db/seed-data is only
-- added to spring.flyway.locations by application-dev.yml).
-- Repeatable migration: Flyway runs it again only when this file changes; ON CONFLICT keeps the rows already there.
-- The customer ids are the same in customer-, order- and payment-service.

INSERT INTO payment.credit_entry(id, customer_id, total_credit_amount)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb21', 'd215b5f8-0249-4dc5-89a3-51fd148cfb41', 500.00)
    ON CONFLICT (id) DO NOTHING;
INSERT INTO payment.credit_history(id, customer_id, amount, type)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb23', 'd215b5f8-0249-4dc5-89a3-51fd148cfb41', 100.00, 'CREDIT')
    ON CONFLICT (id) DO NOTHING;
INSERT INTO payment.credit_history(id, customer_id, amount, type)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb24', 'd215b5f8-0249-4dc5-89a3-51fd148cfb41', 600.00, 'CREDIT')
    ON CONFLICT (id) DO NOTHING;
INSERT INTO payment.credit_history(id, customer_id, amount, type)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb25', 'd215b5f8-0249-4dc5-89a3-51fd148cfb41', 200.00, 'DEBIT')
    ON CONFLICT (id) DO NOTHING;

INSERT INTO payment.credit_entry(id, customer_id, total_credit_amount)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb22', 'd215b5f8-0249-4dc5-89a3-51fd148cfb43', 100.00)
    ON CONFLICT (id) DO NOTHING;
INSERT INTO payment.credit_history(id, customer_id, amount, type)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb26', 'd215b5f8-0249-4dc5-89a3-51fd148cfb43', 100.00, 'CREDIT')
    ON CONFLICT (id) DO NOTHING;
