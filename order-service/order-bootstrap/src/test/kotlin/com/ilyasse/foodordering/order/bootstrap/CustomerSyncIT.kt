package com.ilyasse.foodordering.order.bootstrap

import com.ilyasse.foodordering.common.test.NoKafka
import com.ilyasse.foodordering.order.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.order.application.usecase.synccustomer.HandleCustomerEventUseCase
import com.ilyasse.foodordering.order.application.usecase.synccustomer.dto.CustomerSnapshot
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS

/**
 * order-service's copy of the customers, kept up to date from customer-service's events (ADR-0001), on a real
 * PostgreSQL. Kafka delivers at least once, so every event may come twice, even at the same time.
 *
 * The customer is looked up through [CustomerRepository.findCustomer], the check order creation makes.
 * Kafka is not involved: the listeners do not start, the tests call the use case.
 */
@SpringBootTest(
    properties = [
        NoKafka.BOOTSTRAP_SERVERS,
        NoKafka.SCHEMA_REGISTRY_URL,
        "kafka-consumer-config.auto-startup=false",
        "order-service.outbox-scheduler-initial-delay=3600000",
        "spring.ai.openai.api-key=not-used",
        "spring.jpa.show-sql=false",
        // The order migrations, plus an empty stand-in for the restaurant view that Hibernate validates.
        "spring.flyway.locations=classpath:db/migration,classpath:db/test-stubs",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Customer sync from customer-service")
class CustomerSyncIT {

    @Autowired
    private lateinit var handleCustomerEventUseCase: HandleCustomerEventUseCase

    @Autowired
    private lateinit var customerRepository: CustomerRepository

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    private val customerId = UUID.randomUUID()
    private val created = CustomerSnapshot(customerId, "new_user", "New", "User", version = 0)

    @Test
    fun `a created customer can place orders`() {
        handleCustomerEventUseCase.customerSaved(created)

        val customer = customerRepository.findCustomer(customerId)
        assertThat(customer).isNotNull
        assertThat(customer!!.username).isEqualTo("new_user")
    }

    @Test
    fun `an event delivered twice leaves one row`() {
        handleCustomerEventUseCase.customerSaved(created)
        handleCustomerEventUseCase.customerSaved(created)

        assertThat(rowCount()).isEqualTo(1)
    }

    @Test
    fun `an event delivered twice at the same time leaves one row and fails neither copy`() {
        val barrier = CyclicBarrier(2)
        val executor = Executors.newFixedThreadPool(2)
        val failures = try {
            List(2) {
                executor.submit<Throwable?> {
                    barrier.await(10, SECONDS)
                    runCatching { handleCustomerEventUseCase.customerSaved(created) }.exceptionOrNull()
                }
            }.mapNotNull { it.get(30, SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        assertThat(failures).isEmpty()
        assertThat(rowCount()).isEqualTo(1)
    }

    @Test
    fun `an updated customer replaces the copy`() {
        handleCustomerEventUseCase.customerSaved(created)

        handleCustomerEventUseCase.customerSaved(created.copy(username = "renamed", lastName = "Renamed", version = 1))

        val customer = customerRepository.findCustomer(customerId)!!
        assertThat(customer.username).isEqualTo("renamed")
        assertThat(customer.firstName).isEqualTo("New")
        assertThat(customer.lastName).isEqualTo("Renamed")
        assertThat(rowCount()).isEqualTo(1)
    }

    @Test
    fun `a deleted customer can no longer place orders, and a second delete changes nothing`() {
        handleCustomerEventUseCase.customerSaved(created)

        handleCustomerEventUseCase.customerDeleted(created.copy(version = 1))
        handleCustomerEventUseCase.customerDeleted(created.copy(version = 1))

        assertThat(customerRepository.findCustomer(customerId)).isNull()
        assertThat(rowCount()).isEqualTo(1) // kept, marked deleted
    }

    @Nested
    @DisplayName("Events arriving late (a retry, or two customer-service instances)")
    inner class LateEvents {

        @Test
        fun `an older update arriving after a newer one changes nothing`() {
            val ageChanged = created.copy(firstName = "Changed", version = 1)
            val lastNameChanged = ageChanged.copy(lastName = "Changed", version = 2)

            handleCustomerEventUseCase.customerSaved(lastNameChanged)
            handleCustomerEventUseCase.customerSaved(ageChanged)

            val customer = customerRepository.findCustomer(customerId)!!
            assertThat(customer.firstName).isEqualTo("Changed")
            assertThat(customer.lastName).isEqualTo("Changed")
        }

        @Test
        fun `an update arriving after the delete does not bring the customer back`() {
            handleCustomerEventUseCase.customerSaved(created)
            handleCustomerEventUseCase.customerDeleted(created.copy(version = 2))

            handleCustomerEventUseCase.customerSaved(created.copy(username = "late_update", version = 1))

            assertThat(customerRepository.findCustomer(customerId)).isNull()
        }

        @Test
        fun `a delete arriving before the customer is kept, so the late creation does not bring it back`() {
            handleCustomerEventUseCase.customerDeleted(created.copy(version = 1))

            handleCustomerEventUseCase.customerSaved(created)

            assertThat(customerRepository.findCustomer(customerId)).isNull()
            assertThat(rowCount()).isEqualTo(1)
        }
    }

    @Test
    fun `an update for a customer not replicated yet creates it`() {
        handleCustomerEventUseCase.customerSaved(created.copy(username = "updated_first"))

        assertThat(customerRepository.findCustomer(customerId)!!.username).isEqualTo("updated_first")
    }

    private fun rowCount(): Int =
        jdbcClient.sql("""SELECT count(*) FROM "order".customers WHERE id = ?""").param(customerId)
            .query(Int::class.java).single()

    companion object {
        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            // Same connection settings as application.yml: the order schema, and the enum columns bound as text.
            .withUrlParam("currentSchema", "order")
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
