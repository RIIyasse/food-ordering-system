package com.ilyasse.foodordering.outbox

import org.apache.avro.specific.SpecificRecord
import org.slf4j.LoggerFactory
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Writes an event for Debezium to send (ADR-0004, rule 1): one row of the service's `outbox_event` table, inserted and
 * deleted at once. Debezium reads the insert from the WAL after the commit, so the table stays empty.
 *
 * The table has no schema in the SQL: each service's connection uses its own (`currentSchema`).
 */
@Component
@ConditionalOnOutboxCdc
class OutboxEventWriter(
    private val jdbcClient: JdbcClient,
    private val outboxEventSerializer: OutboxEventSerializer,
) {

    private val logger = LoggerFactory.getLogger(javaClass)

    /**
     * Sends [record] to the topic [aggregateType] with the key [aggregateId], once the caller's transaction commits.
     * [type] says what happened (the `eventType` header). MANDATORY: without the caller's transaction, the event could
     * be sent for a change that is then rolled back.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    fun write(aggregateType: String, aggregateId: String, type: String, record: SpecificRecord) {
        val id = UUID.randomUUID()
        jdbcClient.sql(
            """
            INSERT INTO outbox_event (id, aggregatetype, aggregateid, type, payload, created_at)
            VALUES (:id, :aggregateType, :aggregateId, :type, :payload, now())
            """
        )
            .param("id", id)
            .param("aggregateType", aggregateType)
            .param("aggregateId", aggregateId)
            .param("type", type)
            .param("payload", outboxEventSerializer.serialize(aggregateType, record))
            .update()
        jdbcClient.sql("DELETE FROM outbox_event WHERE id = :id").param("id", id).update()
        logger.info("{} event {} written for topic: {} with key: {}", type, id, aggregateType, aggregateId)
    }
}
