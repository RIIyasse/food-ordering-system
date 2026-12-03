package com.ilyasse.foodordering.order.application.port.output.messaging.payment

import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.concurrent.CompletableFuture

/**
 * Output port: sends a payment request (pay or refund) to payment-service. The send is asynchronous: the future completes with COMPLETED once the message
 * bus has the message, FAILED if it refused it, or STARTED if the message could not be sent at all (it stays in the
 * outbox for the next run). It never completes exceptionally.
 */
interface PaymentRequestPublisher {
    fun publish(paymentOutboxMessage: PaymentOutboxMessage): CompletableFuture<OutboxStatus>
}
