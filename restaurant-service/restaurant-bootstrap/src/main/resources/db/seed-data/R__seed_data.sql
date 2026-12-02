-- Demo rows for the dev profile and the local cluster, never in production (classpath:db/seed-data is only
-- added to spring.flyway.locations by application-dev.yml).
-- Repeatable migration: Flyway runs it again only when this file changes; ON CONFLICT keeps the rows already there.
-- The restaurant and product ids are the ones order requests use; the inserts into restaurant_products refresh
-- order_restaurant_m_view (trigger).

INSERT INTO restaurant.restaurants(id, name, active)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb45', 'restaurant_1', TRUE)
    ON CONFLICT (id) DO NOTHING;
INSERT INTO restaurant.restaurants(id, name, active)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb46', 'restaurant_2', FALSE)
    ON CONFLICT (id) DO NOTHING;

INSERT INTO restaurant.products(id, name, price, available)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb47', 'product_1', 25.00, FALSE)
    ON CONFLICT (id) DO NOTHING;
INSERT INTO restaurant.products(id, name, price, available)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb48', 'product_2', 50.00, TRUE)
    ON CONFLICT (id) DO NOTHING;
INSERT INTO restaurant.products(id, name, price, available)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb49', 'product_3', 20.00, FALSE)
    ON CONFLICT (id) DO NOTHING;
INSERT INTO restaurant.products(id, name, price, available)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb50', 'product_4', 40.00, TRUE)
    ON CONFLICT (id) DO NOTHING;

INSERT INTO restaurant.restaurant_products(id, restaurant_id, product_id)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb51', 'd215b5f8-0249-4dc5-89a3-51fd148cfb45', 'd215b5f8-0249-4dc5-89a3-51fd148cfb47')
    ON CONFLICT (id) DO NOTHING;
INSERT INTO restaurant.restaurant_products(id, restaurant_id, product_id)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb52', 'd215b5f8-0249-4dc5-89a3-51fd148cfb45', 'd215b5f8-0249-4dc5-89a3-51fd148cfb48')
    ON CONFLICT (id) DO NOTHING;
INSERT INTO restaurant.restaurant_products(id, restaurant_id, product_id)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb53', 'd215b5f8-0249-4dc5-89a3-51fd148cfb46', 'd215b5f8-0249-4dc5-89a3-51fd148cfb49')
    ON CONFLICT (id) DO NOTHING;
INSERT INTO restaurant.restaurant_products(id, restaurant_id, product_id)
    VALUES ('d215b5f8-0249-4dc5-89a3-51fd148cfb54', 'd215b5f8-0249-4dc5-89a3-51fd148cfb46', 'd215b5f8-0249-4dc5-89a3-51fd148cfb50')
    ON CONFLICT (id) DO NOTHING;
