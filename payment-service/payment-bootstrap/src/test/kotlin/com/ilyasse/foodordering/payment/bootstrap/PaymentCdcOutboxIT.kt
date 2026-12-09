package com.ilyasse.foodordering.payment.bootstrap

import com.ilyasse.foodordering.common.domain.valueobject.PaymentOrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.common.test.NoKafka
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentResponseAvroModel
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutboxCleaner
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutboxRelay
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditEntryRepository
import com.ilyasse.foodordering.payment.application.usecase.paymentrequest.HandlePaymentRequestUseCase
import com.ilyasse.foodordering.payment.application.usecase.paymentrequest.dto.PaymentRequest
import io.confluent.kafka.serializers.KafkaAvroDeserializer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataAccessException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.math.BigDecimal
import java.sql.SQLException
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.time.Clock

/**
 * The payment requests with `outbox.publisher: cdc`, on a real PostgreSQL: each response is kept in order_saga, and its
 * message is written to `outbox_event`, which stays empty. A request delivered again moves the credit at most once.
 * No Debezium here: a trigger copies the inserts of `outbox_event` to a table the tests read.
 */
@SpringBootTest(
    properties = [
        NoKafka.BOOTSTRAP_SERVERS,
        "kafka-config.schema-registry-url=mock://payment-cdc-outbox", // Confluent's in-memory registry
        "kafka-consumer-config.auto-startup=false",
        "outbox.publisher=cdc",
        "spring.jpa.show-sql=false",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Payment requests and their outbox_event rows")
class PaymentCdcOutboxIT {

    @Autowired
    private lateinit var handlePaymentRequestUseCase: HandlePaymentRequestUseCase

    @Autowired
    private lateinit var relay: ObjectProvider<OrderOutboxRelay>

    @Autowired
    private lateinit var cleaner: ObjectProvider<OrderOutboxCleaner>

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    // A spy, so the race test can hold both transactions right after their "already answered?" check.
    @MockitoSpyBean
    private lateinit var creditEntryRepository: CreditEntryRepository

    private val customerId = UUID.randomUUID()
    private val sagaId = UUID.randomUUID()
    private val orderId = UUID.randomUUID()

    private data class Event(val topic: String, val key: String, val type: String, val value: PaymentResponseAvroModel)

    @BeforeEach
    fun setUp() {
        addCustomer(customerId, INITIAL_CREDIT)
        jdbcClient.sql(
            """
            CREATE TABLE IF NOT EXISTS payment.inserted_event (position serial, LIKE payment.outbox_event);
            CREATE OR REPLACE FUNCTION payment.copy_event() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN
                INSERT INTO payment.inserted_event (id, aggregatetype, aggregateid, type, payload, traceparent, created_at)
                VALUES (NEW.id, NEW.aggregatetype, NEW.aggregateid, NEW.type, NEW.payload, NEW.traceparent, NEW.created_at);
                RETURN NULL;
            END ${'$'}${'$'};
            CREATE OR REPLACE TRIGGER copy_event AFTER INSERT ON payment.outbox_event
                FOR EACH ROW EXECUTE FUNCTION payment.copy_event();
            """
        ).update()
    }

    @Test
    fun `a payment and its refund write their responses to order_saga and outbox_event, and nothing to order_outbox`() {
        handlePaymentRequestUseCase.completePayment(paymentRequest())
        handlePaymentRequestUseCase.cancelPayment(paymentRequest(PaymentOrderStatus.CANCELLED))

        val events = insertedEvents()
        assertThat(events.map { it.type }).containsExactly("COMPLETED", "CANCELLED")
        assertThat(events).allSatisfy {
            assertThat(it.topic).isEqualTo("payment-response")
            assertThat(it.key).isEqualTo(sagaId.toString())
            assertThat(it.value.sagaId).isEqualTo(sagaId)
            assertThat(it.value.orderId).isEqualTo(orderId)
            assertThat(it.value.paymentStatus.name).isEqualTo(it.type)
        }
        assertThat(sagaRows()).containsExactlyInAnyOrder(PaymentStatus.COMPLETED, PaymentStatus.CANCELLED)
        assertThat(credit()).isEqualByComparingTo(INITIAL_CREDIT)
        assertThat(count("outbox_event")).isZero()
        assertThat(count("order_outbox WHERE saga_id = '$sagaId'")).isZero()
    }

    @Test
    fun `a request delivered again writes the same response again without paying twice`() {
        handlePaymentRequestUseCase.completePayment(paymentRequest())
        handlePaymentRequestUseCase.completePayment(paymentRequest())

        val events = insertedEvents()
        assertThat(events).hasSize(2)
        assertThat(events.map { it.value.paymentId }.distinct()).hasSize(1)
        assertPaidOnce()
    }

    @Test
    fun `two copies of a request at the same time pay once, the second fails on order_saga's unique index`() {
        val barrier = CyclicBarrier(2)
        doAnswer { invocation ->
            barrier.await(10, SECONDS)
            invocation.callRealMethod()
        }.whenever(creditEntryRepository).findByCustomerId(any())

        val executor = Executors.newFixedThreadPool(2)
        val failures = try {
            List(2) { executor.submit<Throwable?> { runCatching { handlePaymentRequestUseCase.completePayment(paymentRequest()) }.exceptionOrNull() } }
                .mapNotNull { it.get(30, SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        assertThat(failures).hasSize(1)
        assertThat(failures.single()).isInstanceOf(DataIntegrityViolationException::class.java)
        assertThat(((failures.single() as DataAccessException).rootCause as? SQLException)?.sqlState).isEqualTo("23505")
        assertThat(insertedEvents()).hasSize(1)
        assertPaidOnce()
    }

    // The previous release, or an instance with the relay, answered: its row waits in order_outbox for the relay.
    @Test
    fun `a request answered in order_outbox and not sent yet is not paid twice`() {
        handlePaymentRequestUseCase.completePayment(paymentRequest())
        jdbcClient.sql(
            """
            INSERT INTO payment.order_outbox (id, saga_id, created_at, type, payload, outbox_status, payment_status, version)
            SELECT gen_random_uuid(), saga_id, created_at, type, payload, 'STARTED', payment_status, 0
            FROM payment.order_saga WHERE saga_id = ?
            """
        ).param(sagaId).update()
        jdbcClient.sql("DELETE FROM payment.order_saga WHERE saga_id = ?").param(sagaId).update()

        handlePaymentRequestUseCase.completePayment(paymentRequest())

        assertThat(insertedEvents()).hasSize(2)
        assertThat(sagaRows()).isEmpty()
        assertPaidOnceInCredit()
    }

    @Test
    fun `the relay and the cleaner do not exist`() {
        assertThat(relay.ifAvailable).isNull()
        assertThat(cleaner.ifAvailable).isNull()
    }

    private fun assertPaidOnce() {
        assertThat(sagaRows()).containsExactly(PaymentStatus.COMPLETED)
        assertPaidOnceInCredit()
    }

    private fun assertPaidOnceInCredit() {
        assertThat(credit()).isEqualByComparingTo(INITIAL_CREDIT - PRICE)
        assertThat(
            jdbcClient.sql("SELECT count(*) FROM payment.credit_history WHERE customer_id = ? AND type = 'DEBIT'")
                .param(customerId).query(Int::class.java).single()
        ).isEqualTo(1)
    }

    private fun addCustomer(customerId: UUID, credit: BigDecimal) {
        jdbcClient.sql("INSERT INTO payment.credit_entry(id, customer_id, total_credit_amount) VALUES (?, ?, ?)")
            .params(UUID.randomUUID(), customerId, credit)
            .update()
        jdbcClient.sql("INSERT INTO payment.credit_history(id, customer_id, amount, type) VALUES (?, ?, ?, 'CREDIT')")
            .params(UUID.randomUUID(), customerId, credit)
            .update()
    }

    private fun credit(): BigDecimal =
        jdbcClient.sql("SELECT total_credit_amount FROM payment.credit_entry WHERE customer_id = ?")
            .param(customerId).query(BigDecimal::class.java).single()

    private fun sagaRows(): List<PaymentStatus> =
        jdbcClient.sql("SELECT payment_status FROM payment.order_saga WHERE saga_id = ?")
            .param(sagaId)
            .query { row, _ -> PaymentStatus.valueOf(row.getString("payment_status")) }
            .list()

    private fun count(tableAndCondition: String): Int =
        jdbcClient.sql("SELECT count(*) FROM payment.$tableAndCondition").query(Int::class.java).single()

    /** The events of this test's saga, in insert order, read back as the consumers would. */
    private fun insertedEvents(): List<Event> =
        KafkaAvroDeserializer().use { deserializer ->
            deserializer.configure(
                mapOf("schema.registry.url" to "mock://payment-cdc-outbox", "specific.avro.reader" to true), false,
            )
            jdbcClient.sql("SELECT * FROM payment.inserted_event WHERE aggregateid = ? ORDER BY position")
                .param(sagaId.toString())
                .query { row, _ ->
                    val topic = row.getString("aggregatetype")
                    Event(
                        topic = topic,
                        key = row.getString("aggregateid"),
                        type = row.getString("type"),
                        value = deserializer.deserialize(topic, row.getBytes("payload")) as PaymentResponseAvroModel,
                    )
                }.list()
        }

    private fun paymentRequest(status: PaymentOrderStatus = PaymentOrderStatus.PENDING) = PaymentRequest(
        id = UUID.randomUUID(),
        sagaId = sagaId,
        orderId = orderId,
        customerId = customerId,
        price = PRICE,
        createdAt = Clock.System.now(),
        paymentOrderStatus = status,
    )

    companion object {
        private val INITIAL_CREDIT = BigDecimal("500.00")
        private val PRICE = BigDecimal("100.00")

        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            .withUrlParam("currentSchema", "payment")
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
