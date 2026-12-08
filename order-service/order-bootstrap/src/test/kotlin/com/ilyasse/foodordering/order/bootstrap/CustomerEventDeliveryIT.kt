package com.ilyasse.foodordering.order.bootstrap

import com.ilyasse.foodordering.kafka.order.avro.model.CustomerAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.CustomerEventType
import com.ilyasse.foodordering.order.application.port.output.persistence.CustomerRepository
import io.confluent.kafka.serializers.KafkaAvroSerializer
import org.apache.kafka.clients.admin.Admin
import org.apache.kafka.clients.admin.NewTopic
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.common.serialization.ByteArraySerializer
import org.apache.kafka.common.serialization.StringSerializer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.kafka.ConfluentKafkaContainer
import org.testcontainers.postgresql.PostgreSQLContainer
import java.time.Duration
import java.time.Instant
import java.util.UUID

private const val SCHEMA_REGISTRY = "mock://customer-event-delivery"
private const val TOPIC = "customer"

/**
 * The customer topic's listener, with a real Kafka and PostgreSQL: it accepts the events as Debezium sends them (ADR-0004),
 * Avro bytes with the `id` and `eventType` headers, and the copies Debezium can send again after a restart.
 * customer-service's CustomerCdcDeliveryIT checks that Debezium sends such messages.
 */
@SpringBootTest(
    properties = [
        "kafka-config.schema-registry-url=$SCHEMA_REGISTRY", // Confluent's in-memory registry, shared with the test
        "order-service.outbox-scheduler-initial-delay=3600000",
        "spring.ai.openai.api-key=not-used",
        "spring.jpa.show-sql=false",
        "spring.flyway.locations=classpath:db/migration,classpath:db/test-stubs",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext // stops the listeners with the containers they use
@DisplayName("Customer events received from Debezium")
class CustomerEventDeliveryIT {

    @Autowired
    private lateinit var customerRepository: CustomerRepository

    private val customerId = UUID.randomUUID()

    @Test
    fun `the events update the copy of the customer, also when Debezium sends them again`() {
        send(CustomerEventType.CREATED, "new_user", version = 0)
        awaitUsername("new_user")

        send(CustomerEventType.UPDATED, "renamed", version = 1)
        awaitUsername("renamed")

        // Debezium starts again from an older position, then goes on.
        send(CustomerEventType.CREATED, "new_user", version = 0)
        send(CustomerEventType.UPDATED, "renamed", version = 1)
        send(CustomerEventType.UPDATED, "renamed_again", version = 2)
        awaitUsername("renamed_again")

        send(CustomerEventType.DELETED, "renamed_again", version = 3)
        awaitUsername(null)
    }

    private fun send(eventType: CustomerEventType, username: String, version: Long) {
        val event = CustomerAvroModel.newBuilder()
            .setId(customerId)
            .setUsername(username)
            .setFirstName("First")
            .setLastName("Last")
            .setCustomerEventType(eventType)
            .setCreatedAt(Instant.now())
            .setVersion(version)
            .build()
        val value = KafkaAvroSerializer().use {
            it.configure(mapOf("schema.registry.url" to SCHEMA_REGISTRY), false)
            it.serialize(TOPIC, event)
        }
        val record = ProducerRecord(TOPIC, customerId.toString(), value)
        record.headers().add("id", UUID.randomUUID().toString().toByteArray())
        record.headers().add("eventType", eventType.name.toByteArray())
        KafkaProducer(mapOf<String, Any>("bootstrap.servers" to kafka.bootstrapServers), StringSerializer(), ByteArraySerializer())
            .use { it.send(record).get() }
    }

    private fun awaitUsername(expected: String?) {
        val deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos()
        while (customerRepository.findCustomer(customerId)?.username != expected && System.nanoTime() < deadline) Thread.sleep(100)
        assertThat(customerRepository.findCustomer(customerId)?.username).isEqualTo(expected)
    }

    companion object {
        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            .withUrlParam("currentSchema", "order")
            .withUrlParam("stringtype", "unspecified")

        @Container
        @JvmStatic
        val kafka: ConfluentKafkaContainer = ConfluentKafkaContainer("confluentinc/cp-kafka:8.4.1")

        @DynamicPropertySource
        @JvmStatic
        fun platform(registry: DynamicPropertyRegistry) {
            // Before the listeners start: they would otherwise wait for their next metadata refresh to see the topics.
            Admin.create(mapOf<String, Any>("bootstrap.servers" to kafka.bootstrapServers)).use { admin ->
                admin.createTopics(
                    listOf(TOPIC, "payment-response", "restaurant-approval-response").map { NewTopic(it, 3, 1.toShort()) }
                ).all().get()
            }
            registry.add("spring.datasource.url", postgres::getJdbcUrl)
            registry.add("spring.datasource.username", postgres::getUsername)
            registry.add("spring.datasource.password", postgres::getPassword)
            registry.add("kafka-config.bootstrap-servers", kafka::getBootstrapServers)
        }
    }
}
