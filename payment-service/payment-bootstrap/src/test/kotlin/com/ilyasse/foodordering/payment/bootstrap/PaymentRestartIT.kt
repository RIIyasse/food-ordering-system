package com.ilyasse.foodordering.payment.bootstrap

import com.ilyasse.foodordering.common.test.RestartKeepsDataIT

/** Makes sure that Flyway does not create the payment schema again when a new payment-service instance starts. */
class PaymentRestartIT : RestartKeepsDataIT(
    application = PaymentServiceApplication::class.java,
    schema = "payment",
    table = "payment.credit_entry",
    insertSql = "INSERT INTO payment.credit_entry(id, customer_id, total_credit_amount) VALUES (?, gen_random_uuid(), 10.00)",
    extraArguments = listOf(
        "--kafka-consumer-config.auto-startup=false",
        "--payment-service.outbox-scheduler-initial-delay=3600000",
    ),
)
