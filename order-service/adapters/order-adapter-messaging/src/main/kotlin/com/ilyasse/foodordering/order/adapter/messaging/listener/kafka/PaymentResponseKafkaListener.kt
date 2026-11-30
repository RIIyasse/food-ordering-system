package com.ilyasse.foodordering.order.adapter.messaging.listener.kafka

import com.ilyasse.foodordering.kafka.consumer.KafkaConsumer
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentResponseAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentStatus
import com.ilyasse.foodordering.order.adapter.messaging.mapper.toPaymentResponse
import com.ilyasse.foodordering.order.application.saga.payment.HandlePaymentResponseUseCase
import com.ilyasse.foodordering.order.domain.exception.OrderNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component

@Component
class PaymentResponseKafkaListener(
    private val handlePaymentResponseUseCase: HandlePaymentResponseUseCase,
) : KafkaConsumer<PaymentResponseAvroModel> {
    val logger = LoggerFactory.getLogger(PaymentResponseKafkaListener::class.java)

    @KafkaListener(
        id = "\${kafka-consumer-config.payment-response-consumer-group-id}",
        topics = ["\${order-service.payment-response-topic-name}"],
    )
    override fun receive(
        @Payload messages: List<PaymentResponseAvroModel>,
        @Header(KafkaHeaders.RECEIVED_KEY) keys: List<String>,
        @Header(KafkaHeaders.RECEIVED_PARTITION) partitions: List<Int>,
        @Header(KafkaHeaders.OFFSET) offsets: List<Long>
    ) {
        logger.info(
            "{} number of payment responses received with keys:{}, partitions:{} and offsets: {}",
            messages.size,
            keys.toString(),
            partitions.toString(),
            offsets.toString()
        )

        messages.forEach { message ->
            try {
                handlePaymentResponse(message)
            } catch (e: DataAccessException) {
                logger.logDuplicateOrRethrow(e, "PaymentResponseKafkaListener", message.orderId)
            } catch (e: OrderNotFoundException) {
                logger.error("No order found for order id: {}", message.orderId, e)
            }
        }
    }

    private fun handlePaymentResponse(message: PaymentResponseAvroModel) {
        logger.info("Processing {} payment for order id: {}", message.paymentStatus, message.orderId)

        val paymentResponse = message.toPaymentResponse()

        when (message.paymentStatus) {
            PaymentStatus.COMPLETED -> handlePaymentResponseUseCase.paymentCompleted(paymentResponse)
            PaymentStatus.FAILED -> handlePaymentResponseUseCase.paymentFailed(paymentResponse)
            // payment-service answers CANCELLED once it has given the price of a rejected order back.
            PaymentStatus.CANCELLED -> handlePaymentResponseUseCase.paymentRefunded(paymentResponse)
            null -> logger.error("Payment response without status for order id: {}", message.orderId)
        }
    }

}