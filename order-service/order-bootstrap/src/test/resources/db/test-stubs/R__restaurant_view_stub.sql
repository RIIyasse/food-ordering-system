-- Test only. order-service reads restaurant.order_restaurant_m_view, which restaurant-service's migrations create.
-- The order-service tests have no restaurant-service, but Hibernate validates RestaurantEntity at startup
-- (ddl-auto: validate): this empty view has the same columns and types as the real one.
CREATE SCHEMA IF NOT EXISTS restaurant;

CREATE MATERIALIZED VIEW IF NOT EXISTS restaurant.order_restaurant_m_view
AS
SELECT NULL::uuid AS restaurant_id,
       NULL::character varying AS restaurant_name,
       NULL::boolean AS restaurant_active,
       NULL::uuid AS product_id,
       NULL::character varying AS product_name,
       NULL::numeric(10,2) AS product_price,
       NULL::boolean AS product_available
WHERE false
WITH DATA;
