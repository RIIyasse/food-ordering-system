package com.ilyasse.foodordering.restaurant.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.apache.avro.specific.SpecificRecordBase
import org.slf4j.LoggerFactory
import java.util.UUID
import java.util.concurrent.CompletableFuture

private val logger = LoggerFactory.getLogger("com.ilyasse.foodordering.restaurant.adapter.messaging.publisher.kafka.OutboxKafkaSender")

/**
 * Sends the record of one outbox message to [topicName], keyed by [sagaId]. The future completes with COMPLETED once
 * Kafka acknowledges the record, FAILED if it does not.
 *
 * If [buildRecord] or the send itself throws (the schema registry is down, ...), it completes with STARTED: the
 * message was not sent, it stays STARTED in the outbox and the relay sends it again on its next run.
 */
internal fun <V : SpecificRecordBase> KafkaProducer<String, V>.sendOutboxMessage(
    topicName: String,
    sagaId: UUID,
    buildRecord: () -> V,
): CompletableFuture<OutboxStatus> =
    try {
        val record = buildRecord()
        send(topicName, sagaId.toString(), record).handle { result, throwable ->
            if (throwable == null) {
                val metadata = result.recordMetadata
                logger.info("{} with saga id: {} sent to topic: {} partition: {} offset: {}",
                    record.schema.name, sagaId, metadata.topic(), metadata.partition(), metadata.offset())
                OutboxStatus.COMPLETED
            } else {
                logger.error("Error while sending {} with saga id: {} to topic: {}",
                    record.schema.name, sagaId, topicName, throwable)
                OutboxStatus.FAILED
            }
        }
    } catch (e: Exception) {
        logger.error("Could not send the outbox message with saga id: {} to topic: {}", sagaId, topicName, e)
        CompletableFuture.completedFuture(OutboxStatus.STARTED)
    }
