package com.ilyasse.foodordering.order.bootstrap

import com.ilyasse.foodordering.common.test.HealthEndpointsIT

/** Makes sure that Kubernetes can probe order-service. */
class OrderHealthEndpointsIT : HealthEndpointsIT(
    application = OrderServiceApplication::class.java,
    schema = "order",
    // Plus the empty stand-in for the restaurant view, which Hibernate validates.
    flywayLocations = "classpath:db/migration,classpath:db/test-stubs",
    extraArguments = listOf(
        "--kafka-consumer-config.auto-startup=false",
        "--order-service.outbox-scheduler-initial-delay=3600000",
        "--spring.ai.openai.api-key=not-used",
    ),
)
