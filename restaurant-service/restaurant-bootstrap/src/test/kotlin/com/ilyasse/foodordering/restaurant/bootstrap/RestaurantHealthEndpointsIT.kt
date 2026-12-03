package com.ilyasse.foodordering.restaurant.bootstrap

import com.ilyasse.foodordering.common.test.HealthEndpointsIT

/** Makes sure that Kubernetes can probe restaurant-service, which has no REST API of its own. */
class RestaurantHealthEndpointsIT : HealthEndpointsIT(
    application = RestaurantServiceApplication::class.java,
    schema = "restaurant",
    extraArguments = listOf(
        "--kafka-consumer-config.auto-startup=false",
        "--restaurant-service.outbox-scheduler-initial-delay=3600000",
    ),
)
