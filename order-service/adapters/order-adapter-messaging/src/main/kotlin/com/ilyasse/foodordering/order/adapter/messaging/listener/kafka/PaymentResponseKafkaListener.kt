package com.ilyasse.foodordering.order.adapter.messaging.listener.kafka

import com.ilyasse.foodordering.KafkaConsumer
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentResponseAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentStatus
import com.ilyasse.foodordering.order.application.messaging.paymentresponse.PaymentResponseMessageListener
import com.ilyasse.foodordering.order.adapter.messaging.mapper.OrderMessagingDataMapper
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component

@Component
class PaymentResponseKafkaListener(
    private val paymentResponseMessageListener: PaymentResponseMessageListener,
    private val orderMessagingDataMapper: OrderMessagingDataMapper
) : KafkaConsumer<PaymentResponseAvroModel> {

    @KafkaListener(
        id = "\${kafka-consumer-config.payment-consumer-group-id}",
        topics = ["\${order-service.payment-response-topic-name}"],
    )
    override fun receive(
        @Payload messages: List<PaymentResponseAvroModel>,
        @Header(KafkaHeaders.RECEIVED_KEY) keys: List<String>,
        @Header(KafkaHeaders.RECEIVED_PARTITION) partitions: List<Int>,
        @Header(KafkaHeaders.OFFSET) offsets: List<Long>
    ) {
        val logger = LoggerFactory.getLogger(PaymentResponseKafkaListener::class.java)
        logger.info("{} number of payment responses received with keys:{}, partitions:{} and offsets: {}",
            messages.size,
            keys.toString(),
            partitions.toString(),
            offsets.toString()
            )

        messages.forEach { message ->
            val paymentResponse = orderMessagingDataMapper.paymentResponseAvroModelToPaymentResponse(message)
            when (message.paymentStatus) {
                PaymentStatus.COMPLETED -> {
                    logger.info("Processing successful payment for order id: {}", message.orderId)
                    paymentResponseMessageListener.paymentCompleted(paymentResponse)
                }
                PaymentStatus.FAILED -> {
                    logger.info("Processing failed payment for order id: {}", message.orderId)
                    paymentResponseMessageListener.paymentFailed(paymentResponse)
                }
                // payment-service answers CANCELLED once it has given the price of a rejected order back.
                PaymentStatus.CANCELLED -> {
                    logger.info("Processing refunded payment for order id: {}", message.orderId)
                    paymentResponseMessageListener.paymentRefunded(paymentResponse)
                }
                null -> logger.error("Payment response without status for order id: {}", message.orderId)
            }
        }
    }
}