package com.ilyasse.foodordering.kafka.producer.service

import org.apache.avro.specific.SpecificRecordBase
import org.springframework.kafka.support.SendResult
import java.io.Serializable
import java.util.function.BiConsumer

interface KafkaProducer<K : Serializable, V : SpecificRecordBase> {
    /**
     * Sends [message] to [topicName] without waiting for the broker.
     * [callback] is called once the send completes: with the result on success, or with the error (result null).
     */
    fun send(topicName: String, key: K, message: V, callback: BiConsumer<SendResult<K, V>?, Throwable?>)
}
