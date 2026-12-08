package com.ilyasse.foodordering.outbox

import com.ilyasse.foodordering.kafka.config.data.KafkaConfigData
import io.confluent.kafka.schemaregistry.avro.AvroSchema
import io.confluent.kafka.schemaregistry.avro.AvroSchemaProvider
import io.confluent.kafka.schemaregistry.client.SchemaRegistryClient
import io.confluent.kafka.schemaregistry.client.SchemaRegistryClientFactory
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig.AUTO_REGISTER_SCHEMAS
import io.confluent.kafka.serializers.AbstractKafkaSchemaSerDeConfig.VALUE_SUBJECT_NAME_STRATEGY
import io.confluent.kafka.serializers.KafkaAvroSerializer
import io.confluent.kafka.serializers.subject.TopicNameStrategy
import org.apache.avro.Schema
import org.apache.avro.specific.SpecificRecord
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.DisposableBean
import org.springframework.beans.factory.InitializingBean
import org.springframework.stereotype.Component

/** A topic a service writes events for, and the Avro schema of its records. Each service declares its own as beans. */
data class OutboxEventSchema(val topic: String, val schema: Schema)

/**
 * Turns the events into their final Kafka value: the Confluent Avro format, schema id included, as the Kafka producer
 * of the relays does.
 *
 * The events are serialized inside a database transaction, so the Schema Registry must not be needed there. Each
 * declared schema is registered once, at startup, and its id stays in the client's cache. The service does not start
 * when that fails. Writing an event never registers a schema: an undeclared one is refused.
 */
@Component
@ConditionalOnOutboxCdc
class OutboxEventSerializer(
    private val kafkaConfigData: KafkaConfigData,
    private val schemas: List<OutboxEventSchema>,
) : InitializingBean, DisposableBean {

    private val logger = LoggerFactory.getLogger(javaClass)

    private val config = mapOf(
        kafkaConfigData.schemaRegistryUrlKey to kafkaConfigData.schemaRegistryUrl,
        AUTO_REGISTER_SCHEMAS to false,
        // "<topic>-value", as the relays' producer ends up with. The default strategy asks the Schema Registry first.
        VALUE_SUBJECT_NAME_STRATEGY to TopicNameStrategy::class.java.name,
    )

    private val schemaRegistry: SchemaRegistryClient = SchemaRegistryClientFactory.newClient(
        kafkaConfigData.schemaRegistryUrl.split(",").map(String::trim),
        SCHEMA_CACHE_SIZE,
        listOf(AvroSchemaProvider()),
        config,
        emptyMap(),
    )

    private val serializer = KafkaAvroSerializer(schemaRegistry, config)

    override fun afterPropertiesSet() {
        schemas.forEach { (topic, schema) ->
            val subject = "$topic-value" // TopicNameStrategy
            try {
                val avroSchema = AvroSchema(schema)
                schemaRegistry.register(subject, avroSchema)
                // The lookup the serializer makes, so that its answer is cached too.
                val id = schemaRegistry.getId(subject, avroSchema)
                logger.info("Schema {} registered for subject {} with id {}", schema.fullName, subject, id)
            } catch (e: Exception) {
                throw IllegalStateException(
                    "Could not register the schema ${schema.fullName} for subject $subject at ${kafkaConfigData.schemaRegistryUrl}", e,
                )
            }
        }
    }

    fun serialize(topic: String, record: SpecificRecord): ByteArray = serializer.serialize(topic, record)

    override fun destroy() = serializer.close()

    private companion object {
        const val SCHEMA_CACHE_SIZE = 1000
    }
}
