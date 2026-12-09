package com.ilyasse.foodordering.customer.bootstrap

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.CreateCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.DeleteCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.dto.DeleteCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.UpdateCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.dto.UpdateCustomerCommand
import com.ilyasse.foodordering.kafka.order.avro.model.CustomerAvroModel
import com.ilyasse.foodordering.outbox.OutboxEventWriter
import io.confluent.kafka.serializers.KafkaAvroDeserializer
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.transaction.IllegalTransactionStateException
import org.springframework.transaction.support.TransactionTemplate
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.util.UUID

/**
 * The customer use cases on a real PostgreSQL: each change writes its event to
 * `outbox_event`, and leaves nothing there. No Debezium here: a trigger copies the inserts to a table the tests read.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, // one test goes through the REST API
    properties = [
        "kafka-config.bootstrap-servers=localhost:9092", // never used
        "kafka-config.schema-registry-url=mock://customer-cdc-outbox", // Confluent's in-memory registry
        "spring.jpa.show-sql=false",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Customer changes and their outbox_event rows")
class CustomerCdcOutboxIT {

    @Autowired
    private lateinit var createCustomerUseCase: CreateCustomerUseCase

    @Autowired
    private lateinit var updateCustomerUseCase: UpdateCustomerUseCase

    @Autowired
    private lateinit var deleteCustomerUseCase: DeleteCustomerUseCase

    @Autowired
    private lateinit var outboxEventWriter: OutboxEventWriter

    @Autowired
    private lateinit var transactionTemplate: TransactionTemplate

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    @LocalServerPort
    private var port: Int = 0

    private data class Event(val topic: String, val key: String, val type: String, val value: CustomerAvroModel)

    @BeforeEach
    fun copyTheInserts() {
        jdbcClient.sql(
            """
            DROP TABLE IF EXISTS customer.inserted_event;
            CREATE TABLE customer.inserted_event (position serial, LIKE customer.outbox_event);
            CREATE OR REPLACE FUNCTION customer.copy_event() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN
                INSERT INTO customer.inserted_event (id, aggregatetype, aggregateid, type, payload, traceparent, created_at)
                VALUES (NEW.id, NEW.aggregatetype, NEW.aggregateid, NEW.type, NEW.payload, NEW.traceparent, NEW.created_at);
                RETURN NULL;
            END ${'$'}${'$'};
            CREATE OR REPLACE TRIGGER copy_event AFTER INSERT ON customer.outbox_event
                FOR EACH ROW EXECUTE FUNCTION customer.copy_event();
            """
        ).update()
    }

    @Test
    fun `each change writes its event to outbox_event, which stays empty`() {
        val customerId = createCustomer()
        updateCustomerUseCase.updateCustomer(UpdateCustomerCommand(customerId, "renamed", "First", "Last"))
        deleteCustomerUseCase.deleteCustomer(DeleteCustomerCommand(customerId))

        val events = insertedEvents()
        assertThat(events.map { it.type }).containsExactly("CREATED", "UPDATED", "DELETED")
        assertThat(events).allSatisfy {
            assertThat(it.topic).isEqualTo("customer")
            assertThat(it.key).isEqualTo(customerId.toString())
            assertThat(it.value.id).isEqualTo(customerId)
            assertThat(it.value.customerEventType.name).isEqualTo(it.type)
        }
        assertThat(events.map { it.value.version }).containsExactly(0L, 1L, 2L)
        assertThat(events.last().value.username).isEqualTo("renamed")
        assertThat(count("outbox_event")).isZero()
    }

    @Test
    fun `a customer created through the REST API writes its event`() {
        // JSON into a Kotlin class: needs Jackson's Kotlin module on the service's classpath.
        val request = HttpRequest.newBuilder(URI.create("http://localhost:$port/customers"))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString("""{"username":"rest_user","firstName":"Rest","lastName":"User"}"""))
            .build()

        val response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString())

        assertThat(response.statusCode()).isEqualTo(201)
        val events = insertedEvents()
        assertThat(events.map { it.type }).containsExactly("CREATED")
        assertThat(events.single().value.username).isEqualTo("rest_user")
        assertThat(response.body()).contains(events.single().key)
    }

    @Test
    fun `a change rolled back leaves neither the customer nor its event`() {
        val username = "user_${UUID.randomUUID()}"

        transactionTemplate.executeWithoutResult { transaction ->
            createCustomerUseCase.createCustomer(CreateCustomerCommand(username, "First", "Last"))
            transaction.setRollbackOnly()
        }

        assertThat(insertedEvents()).isEmpty()
        assertThat(
            jdbcClient.sql("SELECT count(*) FROM customer.customers WHERE username = ?").param(username)
                .query(Int::class.java).single()
        ).isZero()
    }

    @Test
    fun `an event cannot be written outside a transaction`() {
        val event = CustomerAvroModel()

        assertThatThrownBy { outboxEventWriter.write("customer", "key", "CREATED", event) }
            .isInstanceOf(IllegalTransactionStateException::class.java)
    }

    private fun createCustomer(): UUID =
        (createCustomerUseCase.createCustomer(CreateCustomerCommand("new_user", "First", "Last")) as Result.Ok).value.customerId

    private fun count(table: String): Int =
        jdbcClient.sql("SELECT count(*) FROM customer.$table").query(Int::class.java).single()

    private fun insertedEvents(): List<Event> =
        KafkaAvroDeserializer().use { deserializer ->
            deserializer.configure(
                mapOf("schema.registry.url" to "mock://customer-cdc-outbox", "specific.avro.reader" to true), false,
            )
            jdbcClient.sql("SELECT * FROM customer.inserted_event ORDER BY position").query { row, _ ->
                val topic = row.getString("aggregatetype")
                Event(
                    topic = topic,
                    key = row.getString("aggregateid"),
                    type = row.getString("type"),
                    value = deserializer.deserialize(topic, row.getBytes("payload")) as CustomerAvroModel,
                )
            }.list()
        }

    companion object {
        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            .withUrlParam("currentSchema", "customer")
            .withUrlParam("stringtype", "unspecified")

        @DynamicPropertySource
        @JvmStatic
        fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url", postgres::getJdbcUrl)
            registry.add("spring.datasource.username", postgres::getUsername)
            registry.add("spring.datasource.password", postgres::getPassword)
        }
    }
}
