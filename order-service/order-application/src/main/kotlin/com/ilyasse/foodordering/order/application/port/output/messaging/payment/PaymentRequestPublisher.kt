package com.ilyasse.foodordering.order.application.port.output.messaging.payment

import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.function.BiConsumer


interface PaymentRequestPublisher {
    fun publish(
        paymentOutboxMessage: PaymentOutboxMessage,
        outboxCallback: BiConsumer<PaymentOutboxMessage, OutboxStatus>
    )
}