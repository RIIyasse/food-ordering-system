package com.ilyasse.foodordering.kafka.producer.service

import com.ilyasse.foodordering.kafka.producer.exception.KafkaProducerException
import jakarta.annotation.PreDestroy
import org.apache.avro.specific.SpecificRecordBase
import org.apache.kafka.common.KafkaException
import org.slf4j.LoggerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.support.SendResult
import org.springframework.stereotype.Component
import java.io.Serializable
import java.util.concurrent.CompletableFuture
import java.util.function.BiConsumer

@Component
class KafkaProducerImpl<K : Serializable, V : SpecificRecordBase>(
    private val kafkaTemplate: KafkaTemplate<K, V>,
) : KafkaProducer<K, V> {

    private val logger = LoggerFactory.getLogger(KafkaProducerImpl::class.java)
    override fun send(
        topicName: String,
        key: K,
        message: V
    ): CompletableFuture<SendResult<K, V>> {
        logger.info("Sending message={} to topic={}", message, topicName)
        try {
            return kafkaTemplate.send(topicName, key, message)
        } catch (e: KafkaException) {
            logger.error("Error on kafka producer with key={}, message={} and exception={}", key, message, e.message)
            throw KafkaProducerException("Error on kafka producer with key=$key and message=$message", e)
        }
    }

    override fun send(topicName: String, key: K, message: V, callback: BiConsumer<SendResult<K, V>?, Throwable?>) {
        send(topicName, key, message).whenComplete(callback)
    }

    @PreDestroy
    fun close() {
        logger.info("Closing kafka producer!")
        kafkaTemplate.destroy()
    }
}
