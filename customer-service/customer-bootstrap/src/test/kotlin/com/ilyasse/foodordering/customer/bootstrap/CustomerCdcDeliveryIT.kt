package com.ilyasse.foodordering.customer.bootstrap

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.common.test.OutboxCdcPlatform
import com.ilyasse.foodordering.customer.application.outbox.CustomerEventPayload
import com.ilyasse.foodordering.customer.application.outbox.CustomerEventType
import com.ilyasse.foodordering.customer.application.outbox.CustomerOutbox
import com.ilyasse.foodordering.customer.application.outbox.CustomerOutboxRelay
import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventRecorder
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.CreateCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.DeleteCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.dto.DeleteCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.UpdateCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.dto.UpdateCustomerCommand
import com.ilyasse.foodordering.kafka.order.avro.model.CustomerAvroModel
import io.confluent.kafka.serializers.KafkaAvroDeserializer
import org.apache.kafka.clients.admin.Admin
import org.apache.kafka.clients.admin.NewTopic
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.common.TopicPartition
import org.apache.kafka.common.serialization.ByteArrayDeserializer
import org.apache.kafka.common.serialization.StringDeserializer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.annotation.DirtiesContext
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.transaction.support.TransactionTemplate
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS

/**
 * The customer events from the use cases to the customer topic, through Debezium and the connector the cluster runs
 * (ADR-0004). Runs with `cdc-drain`, where the relay exists too, to compare what the two send.
 */
@SpringBootTest(
    properties = [
        "outbox.publisher=cdc-drain",
        "customer-service.outbox-scheduler-initial-delay=3600000", // the test runs the relay itself
        "spring.jpa.show-sql=false",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DirtiesContext // closes the context with the containers it uses
@DisplayName("Customer events sent by Debezium")
class CustomerCdcDeliveryIT {

    @Autowired
    private lateinit var createCustomerUseCase: CreateCustomerUseCase

    @Autowired
    private lateinit var updateCustomerUseCase: UpdateCustomerUseCase

    @Autowired
    private lateinit var deleteCustomerUseCase: DeleteCustomerUseCase

    @Autowired
    private lateinit var cdcRecorder: CustomerEventRecorder // the @Primary one

    @Autowired
    private lateinit var customerOutbox: CustomerOutbox

    @Autowired
    private lateinit var customerOutboxRelay: CustomerOutboxRelay

    @Autowired
    private lateinit var transactionTemplate: TransactionTemplate

    private lateinit var consumer: KafkaConsumer<String, ByteArray>

    /** Reads the topic from its current end: each test sees only its own events. */
    @BeforeEach
    fun startReading() {
        createTopic()
        platform.startConnector()
        consumer = KafkaConsumer(
            mapOf("bootstrap.servers" to platform.bootstrapServers), StringDeserializer(), ByteArrayDeserializer(),
        )
        val partitions = List(PARTITIONS) { TopicPartition(TOPIC, it) }
        consumer.assign(partitions)
        consumer.seekToEnd(partitions)
        partitions.forEach { consumer.position(it) } // seekToEnd is lazy: this makes it happen now
    }

    @AfterEach
    fun stopReading() = consumer.close()

    @Test
    fun `each change reaches the topic once, in order, and the delete of the outbox row sends nothing`() {
        val customerId = createCustomer()
        update(customerId, "renamed")
        deleteCustomerUseCase.deleteCustomer(DeleteCustomerCommand(customerId))

        val records = poll { it.size >= 3 } + pollFor(Duration.ofSeconds(2)) // nothing more comes

        assertThat(records).hasSize(3).allSatisfy { assertThat(it.key()).isEqualTo(customerId.toString()) }
        assertThat(records.map { it.header("eventType") }).containsExactly("CREATED", "UPDATED", "DELETED")
        val events = deserialize(records)
        assertThat(events.map { it.customerEventType.name }).containsExactly("CREATED", "UPDATED", "DELETED")
        assertThat(events.map { it.version }).containsExactly(0L, 1L, 2L)
        assertThat(events.map { it.username }).containsExactly("new_user", "renamed", "renamed")
    }

    @Test
    fun `a change rolled back sends nothing`() {
        transactionTemplate.executeWithoutResult { transaction ->
            createCustomer()
            transaction.setRollbackOnly()
        }
        val committed = createCustomer()

        assertThat(poll { it.isNotEmpty() }.map { it.key() }).containsExactly(committed.toString())
    }

    @Test
    fun `Debezium and the relay send the same key, partition, schema id and payload`() {
        val payload = CustomerEventPayload(
            customerId = UUID.randomUUID(),
            username = "user_é",
            firstName = "First",
            lastName = "Last",
            eventType = CustomerEventType.UPDATED,
            createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS),
            version = 7,
        )

        customerOutbox.record(payload)
        customerOutboxRelay.processOutboxMessage()
        val fromRelay = poll { it.isNotEmpty() }.single()
        transactionTemplate.executeWithoutResult { cdcRecorder.record(payload) }
        val fromDebezium = poll { it.isNotEmpty() }.single()

        assertThat(fromDebezium.header("eventType")).isEqualTo("UPDATED") // only Debezium adds it
        assertThat(fromRelay.headers().lastHeader("eventType")).isNull()
        assertThat(fromDebezium.key()).isEqualTo(fromRelay.key())
        assertThat(fromDebezium.partition()).isEqualTo(fromRelay.partition())
        assertThat(fromDebezium.value()).isEqualTo(fromRelay.value()) // the schema id is its first bytes
    }

    @Test
    fun `Kafka Connect killed during a burst loses no event and keeps the order of each customer`() {
        val customers = List(CUSTOMERS) { createCustomer() }
        val keys = customers.map { it.toString() }.toSet()
        val writers = Executors.newFixedThreadPool(CUSTOMERS)
        val beforeTheKill: List<ConsumerRecord<String, ByteArray>>
        try {
            val burst = customers.map { customerId ->
                writers.submit {
                    repeat(UPDATES) {
                        update(customerId, "update_${it + 1}")
                        Thread.sleep(20) // the burst outlasts the kill
                    }
                }
            }
            beforeTheKill = poll { it.size >= 3 * CUSTOMERS } // Debezium is sending the burst
            platform.killConnect()
            assertThat(burst).allMatch { !it.isDone } // still writing while nothing sends
            burst.forEach { it.get(60, SECONDS) }
        } finally {
            writers.shutdownNow()
        }
        platform.restartConnect()

        // Debezium starts again from its last saved position: it also sends the other tests' events again.
        val versions = { records: List<ConsumerRecord<String, ByteArray>> ->
            val own = (beforeTheKill + records).filter { it.key() in keys }
            own.zip(deserialize(own)).groupBy({ it.first.key() }, { it.second.version })
        }
        val received = versions(poll(Duration.ofMinutes(1)) { records ->
            versions(records).values.sumOf { it.distinct().size } >= CUSTOMERS * (UPDATES + 1)
        })

        // At least once: an event can come twice. The first copies are in commit order, none is missing.
        assertThat(received.mapValues { it.value.distinct() }).isEqualTo(keys.associateWith { (0L..UPDATES).toList() })
    }

    private fun createCustomer(): UUID =
        (createCustomerUseCase.createCustomer(CreateCustomerCommand("new_user", "First", "Last")) as Result.Ok).value.customerId

    private fun update(customerId: UUID, username: String) {
        val result = updateCustomerUseCase.updateCustomer(UpdateCustomerCommand(customerId, username, "First", "Last"))
        check(result is Result.Ok) { "Customer $customerId not updated: $result" }
    }

    /** Reads until [enough], and fails after [timeout]. */
    private fun poll(
        timeout: Duration = Duration.ofSeconds(30),
        enough: (List<ConsumerRecord<String, ByteArray>>) -> Boolean,
    ): List<ConsumerRecord<String, ByteArray>> {
        val deadline = System.nanoTime() + timeout.toNanos()
        val records = mutableListOf<ConsumerRecord<String, ByteArray>>()
        while (!enough(records)) {
            check(System.nanoTime() < deadline) { "Only ${records.size} events after $timeout" }
            records += consumer.poll(Duration.ofMillis(200))
        }
        return records
    }

    private fun pollFor(duration: Duration): List<ConsumerRecord<String, ByteArray>> {
        val deadline = System.nanoTime() + duration.toNanos()
        return buildList { while (System.nanoTime() < deadline) addAll(consumer.poll(Duration.ofMillis(200))) }
    }

    private fun ConsumerRecord<String, ByteArray>.header(name: String): String? =
        headers().lastHeader(name)?.value()?.decodeToString()

    private fun deserialize(records: List<ConsumerRecord<String, ByteArray>>): List<CustomerAvroModel> =
        KafkaAvroDeserializer().use { deserializer ->
            deserializer.configure(
                mapOf("schema.registry.url" to platform.schemaRegistryUrl, "specific.avro.reader" to true), false,
            )
            records.map { deserializer.deserialize(TOPIC, it.value()) as CustomerAvroModel }
        }

    private fun createTopic() {
        Admin.create(mapOf<String, Any>("bootstrap.servers" to platform.bootstrapServers)).use { admin ->
            if (TOPIC !in admin.listTopics().names().get()) {
                admin.createTopics(listOf(NewTopic(TOPIC, PARTITIONS, 1.toShort()))).all().get()
            }
        }
    }

    companion object {
        private const val TOPIC = "customer"
        private const val PARTITIONS = 3
        private const val CUSTOMERS = 5
        private const val UPDATES = 150

        @Container
        @JvmStatic
        val platform = OutboxCdcPlatform(schema = "customer")

        @DynamicPropertySource
        @JvmStatic
        fun platformProperties(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url") { platform.postgres.jdbcUrl }
            registry.add("spring.datasource.username") { platform.postgres.username }
            registry.add("spring.datasource.password") { platform.postgres.password }
            registry.add("kafka-config.bootstrap-servers") { platform.bootstrapServers }
            registry.add("kafka-config.schema-registry-url") { platform.schemaRegistryUrl }
        }
    }
}
