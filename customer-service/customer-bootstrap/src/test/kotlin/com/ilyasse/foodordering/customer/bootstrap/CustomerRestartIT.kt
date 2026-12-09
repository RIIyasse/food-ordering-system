package com.ilyasse.foodordering.customer.bootstrap

import com.ilyasse.foodordering.common.test.RestartKeepsDataIT

/** Makes sure that Flyway does not create the customer schema again when a new customer-service instance starts. */
class CustomerRestartIT : RestartKeepsDataIT(
    application = CustomerServiceApplication::class.java,
    schema = "customer",
    table = "customer.customers",
    insertSql = "INSERT INTO customer.customers(id, username, first_name, last_name) VALUES (?, 'restart_user', 'Restart', 'User')",
)
