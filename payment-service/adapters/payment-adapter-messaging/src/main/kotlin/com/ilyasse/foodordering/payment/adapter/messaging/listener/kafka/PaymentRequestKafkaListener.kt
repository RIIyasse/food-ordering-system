package com.ilyasse.foodordering.payment.adapter.messaging.listener.kafka

import com.ilyasse.foodordering.KafkaConsumer
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentOrderStatus
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentRequestAvroModel
import com.ilyasse.foodordering.payment.adapter.messaging.mapper.PaymentMessagingDataMapper
import com.ilyasse.foodordering.payment.application.exception.PaymentApplicationServiceException
import com.ilyasse.foodordering.payment.application.messaging.paymentrequest.PaymentRequestMessageListener
import com.ilyasse.foodordering.payment.domain.exception.PaymentNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component
import java.sql.SQLException

@Component
class PaymentRequestKafkaListener(
    private val paymentRequestMessageListener: PaymentRequestMessageListener,
    private val paymentMessagingDataMapper: PaymentMessagingDataMapper,
) : KafkaConsumer<PaymentRequestAvroModel> {

    private val logger = LoggerFactory.getLogger(PaymentRequestKafkaListener::class.java)

    @KafkaListener(
        id = "\${kafka-consumer-config.payment-consumer-group-id}",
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
                when (message.paymentOrderStatus) {
                    PaymentOrderStatus.PENDING -> {
                        logger.info("Processing payment for order id: {}", message.orderId)
                        paymentRequestMessageListener.completePayment(
                            paymentMessagingDataMapper.paymentRequestAvroModelToPaymentRequest(message),
                        )
                    }
                    PaymentOrderStatus.CANCELLED -> {
                        logger.info("Cancelling payment for order id: {}", message.orderId)
                        paymentRequestMessageListener.cancelPayment(
                            paymentMessagingDataMapper.paymentRequestAvroModelToPaymentRequest(message),
                        )
                    }
                    null -> logger.warn("Payment request without status for order id: {}", message.orderId)
                }
            } catch (e: DataAccessException) {
                val sqlState = (e.rootCause as? SQLException)?.sqlState
                // Another copy of the same request saved its outbox message first: this one is a duplicate.
                if (sqlState == UNIQUE_VIOLATION_SQL_STATE) {
                    logger.error(
                        "Caught unique constraint exception with sql state: {} in PaymentRequestKafkaListener for order id: {}",
                        sqlState, message.orderId,
                    )
                } else {
                    throw PaymentApplicationServiceException(
                        "Throwing DataAccessException in PaymentRequestKafkaListener: ${e.message}", e,
                    )
                }
            } catch (e: PaymentNotFoundException) {
                // Nothing to cancel: the payment was never made.
                logger.error("No payment found for order id: {}", message.orderId)
            }
        }
    }

    private companion object {
        /** SQLSTATE of a unique constraint violation (PostgreSQL's PSQLState.UNIQUE_VIOLATION). */
        const val UNIQUE_VIOLATION_SQL_STATE = "23505"
    }
}
