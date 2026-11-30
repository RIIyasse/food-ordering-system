package com.ilyasse.foodordering.payment.adapter.messaging.listener.kafka

import com.ilyasse.foodordering.kafka.consumer.KafkaConsumer
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentOrderStatus
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentRequestAvroModel
import com.ilyasse.foodordering.payment.adapter.messaging.mapper.toPaymentRequest
import com.ilyasse.foodordering.payment.application.usecase.paymentrequest.HandlePaymentRequestUseCase
import com.ilyasse.foodordering.payment.domain.exception.PaymentNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component

@Component
class PaymentRequestKafkaListener(
    private val handlePaymentRequestUseCase: HandlePaymentRequestUseCase,
) : KafkaConsumer<PaymentRequestAvroModel> {

    private val logger = LoggerFactory.getLogger(PaymentRequestKafkaListener::class.java)

    @KafkaListener(
        id = "\${kafka-consumer-config.payment-request-consumer-group-id}",
        topics = ["\${payment-service.payment-request-topic-name}"],
    )
    override fun receive(
        @Payload messages: List<PaymentRequestAvroModel>,
        @Header(KafkaHeaders.RECEIVED_KEY) keys: List<String>,
        @Header(KafkaHeaders.RECEIVED_PARTITION) partitions: List<Int>,
        @Header(KafkaHeaders.OFFSET) offsets: List<Long>,
    ) {
        logger.info(
            "{} number of payment requests received with keys:{}, partitions:{} and offsets: {}",
            messages.size, keys, partitions, offsets,
        )

        messages.forEach { message ->
            try {
                handlePaymentRequest(message)
            } catch (e: DataAccessException) {
                logger.logDuplicateOrRethrow(e, "PaymentRequestKafkaListener", message.orderId)
            } catch (e: PaymentNotFoundException) {
                // Nothing to cancel: the payment was never made.
                logger.error("No payment found for order id: {}", message.orderId, e)
            }
        }
    }

    private fun handlePaymentRequest(message: PaymentRequestAvroModel) {
        logger.info("Processing {} payment request for order id: {}", message.paymentOrderStatus, message.orderId)

        val paymentRequest = message.toPaymentRequest()

        when (message.paymentOrderStatus) {
            PaymentOrderStatus.PENDING -> handlePaymentRequestUseCase.completePayment(paymentRequest)
            // order-service asks for a refund once the restaurant rejected the paid order.
            PaymentOrderStatus.CANCELLED -> handlePaymentRequestUseCase.cancelPayment(paymentRequest)
            null -> logger.error("Payment request without status for order id: {}", message.orderId)
        }
    }
}
