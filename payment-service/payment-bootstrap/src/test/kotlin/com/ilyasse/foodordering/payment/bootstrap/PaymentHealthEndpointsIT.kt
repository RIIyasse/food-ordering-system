package com.ilyasse.foodordering.payment.bootstrap

import com.ilyasse.foodordering.common.test.HealthEndpointsIT

/** Makes sure that Kubernetes can probe payment-service, which has no REST API of its own. */
class PaymentHealthEndpointsIT : HealthEndpointsIT(
    application = PaymentServiceApplication::class.java,
    schema = "payment",
    extraArguments = listOf(
        "--kafka-consumer-config.auto-startup=false",
        "--payment-service.outbox-scheduler-initial-delay=3600000",
    ),
)
