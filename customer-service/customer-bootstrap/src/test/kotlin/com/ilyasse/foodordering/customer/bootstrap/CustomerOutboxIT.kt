package com.ilyasse.foodordering.customer.bootstrap

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.test.NoKafka
import com.ilyasse.foodordering.common.test.TwoRelays
import com.ilyasse.foodordering.customer.application.error.CustomerError
import com.ilyasse.foodordering.customer.application.outbox.CustomerEventType
import com.ilyasse.foodordering.customer.application.outbox.CustomerOutbox
import com.ilyasse.foodordering.customer.application.outbox.CustomerOutboxMessage
import com.ilyasse.foodordering.customer.application.outbox.CustomerOutboxRelay
import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerOutboxRepository
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.CreateCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.DeleteCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.dto.DeleteCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.UpdateCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.dto.UpdateCustomerCommand
import com.ilyasse.foodordering.outbox.OutboxRelayProperties
import com.ilyasse.foodordering.outbox.OutboxStatus
import jakarta.validation.ConstraintViolationException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.util.UUID
import java.util.concurrent.CompletableFuture

/**
 * The customer use cases on a real PostgreSQL: every change to a customer and the outbox row announcing it are
 * committed together, or not at all (ADR-0001, rule 2: never "save then send").
 *
 * Kafka is not involved: the outbox relay does not run on its own and the publisher is a mock.
 */
@SpringBootTest(
    properties = [
        NoKafka.BOOTSTRAP_SERVERS,
        NoKafka.SCHEMA_REGISTRY_URL,
        "customer-service.outbox-scheduler-initial-delay=3600000",
        "spring.jpa.show-sql=false",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Customer changes and their outbox rows")
class CustomerOutboxIT {

    @Autowired
    private lateinit var createCustomerUseCase: CreateCustomerUseCase

    @Autowired
    private lateinit var updateCustomerUseCase: UpdateCustomerUseCase

    @Autowired
    private lateinit var deleteCustomerUseCase: DeleteCustomerUseCase

    @Autowired
    private lateinit var customerOutbox: CustomerOutbox

    @Autowired
    private lateinit var customerOutboxRelay: CustomerOutboxRelay

    @Autowired
    private lateinit var customerRepository: CustomerRepository

    @Autowired
    private lateinit var outboxRelayProperties: OutboxRelayProperties

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    // A spy, so a test can make the outbox write fail after the customer was written.
    @MockitoSpyBean
    private lateinit var customerOutboxRepository: CustomerOutboxRepository

    // Stands in for the Kafka publisher.
    @MockitoBean
    private lateinit var customerEventPublisher: CustomerEventPublisher

    @Nested
    @DisplayName("Committed together")
    inner class CommittedTogether {

        @Test
        fun `creating, updating then deleting a customer leaves one outbox row per change, in order`() {
            val customerId = createCustomer()
            updateCustomerUseCase.updateCustomer(UpdateCustomerCommand(customerId, "renamed_${customerId}", "First", "Last"))
            deleteCustomerUseCase.deleteCustomer(DeleteCustomerCommand(customerId))

            assertThat(customerExists(customerId)).isFalse()
            val events = customerOutbox.findByOutboxStatus(OutboxStatus.STARTED).filter { it.payload.customerId == customerId }
            assertThat(events.map { it.payload.eventType })
                .containsExactly(CustomerEventType.CREATED, CustomerEventType.UPDATED, CustomerEventType.DELETED)
            // Each change gives the customer a newer version, which order-service compares with its copy's.
            assertThat(events.map { it.payload.version }).containsExactly(0L, 1L, 2L)
            assertThat(events.last().payload.username).isEqualTo("renamed_${customerId}")
        }

        @Test
        fun `the relay marks a row COMPLETED once the message bus acknowledged it`() {
            val customerId = createCustomer()
            whenever(customerEventPublisher.publish(any())).thenReturn(CompletableFuture.completedFuture(OutboxStatus.COMPLETED))

            customerOutboxRelay.processOutboxMessage()

            assertThat(outboxStatuses(customerId)).containsExactly(OutboxStatus.COMPLETED)
        }

        @Test
        fun `a change made from a stale copy of the customer fails, so two changes never share a version`() {
            val customerId = createCustomer()
            val first = customerRepository.findById(CustomerId(customerId))!!
            val stale = customerRepository.findById(CustomerId(customerId))!!
            first.update(username(), "First", "Last")
            customerRepository.save(first)

            stale.update(username(), "Stale", "Copy")
            assertThatThrownBy { customerRepository.save(stale) }
                .isInstanceOf(OptimisticLockingFailureException::class.java)
        }

        @Test
        fun `the relay sends a refused event again on its next run, and counts the attempts`() {
            val customerId = createCustomer()
            // The bus refuses the event once, then accepts it.
            whenever(customerEventPublisher.publish(any())).thenReturn(
                CompletableFuture.completedFuture(OutboxStatus.FAILED),
                CompletableFuture.completedFuture(OutboxStatus.COMPLETED),
            )

            customerOutboxRelay.processOutboxMessage()
            assertThat(outboxRows(customerId)).containsExactly(OutboxStatus.STARTED to 1)

            customerOutboxRelay.processOutboxMessage()
            assertThat(outboxRows(customerId)).containsExactly(OutboxStatus.COMPLETED to 2)
        }
    }

    @Nested
    @DisplayName("Expected failures, returned as errors")
    inner class ExpectedFailures {

        @Test
        fun `updating or deleting an unknown customer returns CustomerNotFound and writes nothing`() {
            val unknownId = UUID.randomUUID()
            val notFound = Result.Err(CustomerError.CustomerNotFound(unknownId))

            assertThat(updateCustomerUseCase.updateCustomer(UpdateCustomerCommand(unknownId, username(), "First", "Last")))
                .isEqualTo(notFound)
            assertThat(deleteCustomerUseCase.deleteCustomer(DeleteCustomerCommand(unknownId))).isEqualTo(notFound)

            assertThat(customerExists(unknownId)).isFalse()
            assertThat(outboxStatuses(unknownId)).isEmpty()
        }
    }

    @Nested
    @DisplayName("Rolled back together")
    inner class RolledBackTogether {

        @Test
        fun `a customer whose outbox row cannot be written is not created`() {
            val username = username()
            doThrow(DataAccessResourceFailureException("outbox down")).whenever(customerOutboxRepository).save(any())

            assertThatThrownBy { createCustomerUseCase.createCustomer(CreateCustomerCommand(username, "First", "Last")) }
                .isInstanceOf(DataAccessResourceFailureException::class.java)

            assertThat(customerIdsWithUsername(username)).isEmpty()
        }

        @Test
        fun `a customer whose outbox row cannot be written is not deleted`() {
            val customerId = createCustomer()
            doThrow(DataAccessResourceFailureException("outbox down")).whenever(customerOutboxRepository).save(any())

            assertThatThrownBy { deleteCustomerUseCase.deleteCustomer(DeleteCustomerCommand(customerId)) }
                .isInstanceOf(DataAccessResourceFailureException::class.java)

            assertThat(customerExists(customerId)).isTrue()
            assertThat(outboxStatuses(customerId)).containsExactly(OutboxStatus.STARTED) // only the CREATED row
        }

        @Test
        fun `an invalid command writes nothing`() {
            val firstName = "First_${UUID.randomUUID()}"

            assertThatThrownBy { createCustomerUseCase.createCustomer(CreateCustomerCommand("", firstName, "Last")) }
                .isInstanceOf(ConstraintViolationException::class.java)

            assertThat(
                jdbcClient.sql("SELECT count(*) FROM customer.customers WHERE first_name = ?").param(firstName)
                    .query(Int::class.java).single()
            ).isZero()
        }
    }

    private fun username() = "user_${UUID.randomUUID()}"

    private fun createCustomer(): UUID =
        (createCustomerUseCase.createCustomer(CreateCustomerCommand(username(), "First", "Last")) as Result.Ok).value.customerId

    private fun customerExists(customerId: UUID): Boolean =
        jdbcClient.sql("SELECT count(*) FROM customer.customers WHERE id = ?").param(customerId)
            .query(Int::class.java).single() == 1

    private fun customerIdsWithUsername(username: String): List<UUID> =
        jdbcClient.sql("SELECT id FROM customer.customers WHERE username = ?").param(username)
            .query(UUID::class.java).list().filterNotNull()

    private fun outboxRows(customerId: UUID): List<Pair<OutboxStatus, Int>> =
        jdbcClient.sql("SELECT outbox_status, attempts FROM customer.customer_outbox WHERE payload ->> 'customerId' = ?")
            .param(customerId.toString())
            .query { row, _ -> OutboxStatus.valueOf(row.getString("outbox_status")) to row.getInt("attempts") }
            .list()

    private fun outboxStatuses(customerId: UUID): List<OutboxStatus> =
        jdbcClient.sql("SELECT outbox_status FROM customer.customer_outbox WHERE payload ->> 'customerId' = ? ORDER BY created_at")
            .param(customerId.toString())
            .query { row, _ -> OutboxStatus.valueOf(row.getString("outbox_status")) }
            .list()

    @Nested
    @DisplayName("Two instances' outbox relays")
    inner class TwoInstances {

        /**
         * Two instances run the relay at the same time on its waiting rows, twice a batch: each relay takes a
         * batch of its own, and every row is sent once and marked COMPLETED (see TwoRelays).
         */
        @Test
        fun `send each event once`() {
            // The rows the other tests left waiting would take part of the batches.
            jdbcClient.sql("DELETE FROM customer.customer_outbox WHERE outbox_status = 'STARTED'").update()
            val customerIds = List(2 * outboxRelayProperties.batchSize) { createCustomer() }
            val twoRelays = TwoRelays()
            whenever(customerEventPublisher.publish(any())).thenAnswer {
                twoRelays.publish((it.arguments[0] as CustomerOutboxMessage).payload.customerId)
            }

            twoRelays.run { customerOutboxRelay.processOutboxMessage() }

            assertThat(twoRelays.sentIds()).containsExactlyInAnyOrderElementsOf(customerIds)
            assertThat(twoRelays.sentPerRelay()).containsExactly(outboxRelayProperties.batchSize, outboxRelayProperties.batchSize)
            assertThat(customerIds.flatMap(::outboxStatuses)).hasSize(customerIds.size).containsOnly(OutboxStatus.COMPLETED)
        }
    }

    companion object {
        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            // Same connection settings as application.yml: the customer schema, and the enum columns bound as text.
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
