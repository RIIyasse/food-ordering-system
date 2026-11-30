package com.ilyasse.foodordering.order.application.outbox

import com.ilyasse.foodordering.order.domain.exception.OrderDomainException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import tools.jackson.core.JacksonException
import tools.jackson.databind.ObjectMapper

/**
 * Owns the JSON format of the outbox payloads, both ways: the outboxes write requests with [serialize],
 * the Kafka publishers read them back with [deserialize].
 */
@Component
class OutboxPayloadSerializer(
    private val objectMapper: ObjectMapper,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun serialize(payload: Any): String =
        try {
            objectMapper.writeValueAsString(payload)
        } catch (e: JacksonException) {
            logger.error("Could not write {} to an outbox payload", payload::class.simpleName, e)
            throw OrderDomainException("Could not write ${payload::class.simpleName} to an outbox payload")
        }

    fun <T> deserialize(payload: String, type: Class<T>): T =
        try {
            objectMapper.readValue(payload, type)
        } catch (e: JacksonException) {
            logger.error("Could not read {} from the outbox payload", type.simpleName, e)
            throw OrderDomainException("Could not read ${type.simpleName} from the outbox payload")
        }
}
