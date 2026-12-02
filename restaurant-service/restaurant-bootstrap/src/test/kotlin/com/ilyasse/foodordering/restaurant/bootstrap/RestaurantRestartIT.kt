package com.ilyasse.foodordering.restaurant.bootstrap

import com.ilyasse.foodordering.common.test.RestartKeepsDataIT

/** Makes sure that Flyway does not create the restaurant schema again when a new restaurant-service instance starts. */
class RestaurantRestartIT : RestartKeepsDataIT(
    application = RestaurantServiceApplication::class.java,
    schema = "restaurant",
    table = "restaurant.restaurants",
    insertSql = "INSERT INTO restaurant.restaurants(id, name, active) VALUES (?, 'restart_restaurant', TRUE)",
    extraArguments = listOf(
        "--kafka-consumer-config.auto-startup=false",
        "--restaurant-service.outbox-scheduler-initial-delay=3600000",
    ),
)
