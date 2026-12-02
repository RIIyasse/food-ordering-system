package com.ilyasse.foodordering.order.bootstrap

import com.ilyasse.foodordering.common.test.RestartKeepsDataIT

/** Makes sure that Flyway does not create the order schema again when a new order-service instance starts. */
class OrderRestartIT : RestartKeepsDataIT(
    application = OrderServiceApplication::class.java,
    schema = "order",
    table = "\"order\".customers",
    insertSql = """INSERT INTO "order".customers(id, username, first_name, last_name) VALUES (?, 'restart_user', 'Restart', 'User')""",
    // Plus the empty stand-in for the restaurant view, which Hibernate validates.
    flywayLocations = "classpath:db/migration,classpath:db/seed-data,classpath:db/test-stubs",
    extraArguments = listOf(
        "--kafka-consumer-config.auto-startup=false",
        "--order-service.outbox-scheduler-initial-delay=3600000",
        "--spring.ai.openai.api-key=not-used",
    ),
)
